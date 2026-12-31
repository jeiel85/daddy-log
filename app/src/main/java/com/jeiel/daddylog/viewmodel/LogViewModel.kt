package com.jeiel.daddylog.viewmodel

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jeiel.daddylog.LogApp
import com.jeiel.daddylog.data.Angle
import com.jeiel.daddylog.data.Care
import com.jeiel.daddylog.data.LogData
import com.jeiel.daddylog.data.Note
import com.jeiel.daddylog.data.OpenedBackup
import com.jeiel.daddylog.data.Photo
import com.jeiel.daddylog.data.PhotoImages
import com.jeiel.daddylog.data.Settings
import com.jeiel.daddylog.domain.BackupFormatException
import com.jeiel.daddylog.domain.Days
import com.jeiel.daddylog.domain.LogBook
import com.jeiel.daddylog.report.ComparePicture
import com.jeiel.daddylog.report.VisitReport
import com.jeiel.daddylog.ui.components.FilePhotoLoader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

class LogViewModel(application: Application) : AndroidViewModel(application), LogActions {
    private val app = application as LogApp
    private val repository = app.repository
    private val today = MutableStateFlow(Days.today())

    /** 처음 읽는 동안은 null이다. 빈 기록과 구별해 첫 화면이 깜빡이지 않게 한다. */
    val book: StateFlow<LogBook?> = combine(repository.data, today, ::LogBook)
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val settings: StateFlow<Settings> = app.settings.settings
    val photos = FilePhotoLoader(app.store)

    private val noticeChannel = Channel<Notice>(Channel.BUFFERED)
    val notices = noticeChannel.receiveAsFlow()

    val picked = MutableStateFlow<List<Picked>?>(null)
    val restoreRequest = MutableStateFlow<OpenedBackup?>(null)

    init {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                app.photoLock.withLock {
                    app.files.clearCaptures()
                    app.files.discard()
                    app.store.cleanupTempFiles()
                    app.store.deleteUnused(repository.snapshot().photos.map { it.file }.toSet())
                }
                app.syncOutside()
            }.onFailure { Log.e(TAG, "앱을 여는 정리를 마치지 못함", it) }
        }
    }

    /** 앱을 열어 둔 채 날이 바뀌면 오늘을 다시 정한다. */
    fun refreshToday() { today.value = Days.today() }

    private fun work(failure: String, onFailure: () -> Unit = {}, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, failure, e)
                noticeChannel.send(Notice(if (e is BackupFormatException) e.message.orEmpty() else failure))
                onFailure()
            } catch (e: OutOfMemoryError) {
                // 아주 큰 사진을 고르면 메모리가 모자랄 수 있다. 앱을 죽이지 않고 알린다.
                Log.e(TAG, failure, e)
                noticeChannel.send(Notice("사진이 너무 커서 처리하지 못했어요"))
                onFailure()
            }
        }
    }

    /** 기록을 바꾸는 일. 끝나면 알림을 맞춘다. */
    private fun write(failure: String = "저장하지 못했어요", onFailure: () -> Unit = {}, block: suspend () -> Unit) =
        work(failure, onFailure) {
            block()
            withContext(Dispatchers.IO) { app.changed() }
        }

    private suspend fun say(text: String, undo: (() -> Unit)? = null, gone: (() -> Unit)? = null) = noticeChannel.send(Notice(text, undo, gone))
    private suspend fun <T> io(block: suspend () -> T): T = withContext(Dispatchers.IO) { block() }

    override fun setCount(care: Care, date: String, count: Int) = write { repository.setCount(care.id, date, count) }

    override fun saveCare(care: Care, done: () -> Unit, failed: () -> Unit) = write(onFailure = failed) { repository.saveCare(care); done() }

    override fun stopCare(care: Care) = write {
        repository.saveCare(care.copy(endDate = today.value))
        say("${care.name}을(를) 그만둔 것으로 옮겼어요", { write("되돌리지 못했어요") { repository.saveCare(care) } })
    }

    override fun deleteCare(care: Care) = write("지우지 못했어요") {
        val removed = repository.deleteCare(care)
        say("${care.name}의 기록을 지웠어요", { write("되돌리지 못했어요") { repository.putBack(removed) } })
    }

    override fun saveNote(note: Note, done: () -> Unit, failed: () -> Unit) = write(onFailure = failed) { repository.saveNote(note); done() }

    override fun prepareShot(file: File, done: (Boolean) -> Unit) = work("사진을 처리하지 못했어요", { done(false) }) {
        io { file.writeBytes(PhotoImages.clean(file.readBytes())) }
        done(true)
    }

    override fun savePhoto(file: File, photo: Photo, done: () -> Unit, failed: () -> Unit) = write("사진을 저장하지 못했어요", failed) {
        io { app.photoLock.withLock { store(photo) { app.store.importStream(file.inputStream()) } } }
        file.delete()
        done()
    }

    /** 파일을 먼저 두고 기록을 적는다. 기록에 실패하면 파일도 치운다. */
    private suspend fun store(photo: Photo, make: () -> File) {
        val saved = make()
        try {
            repository.addPhoto(photo.copy(file = saved.name))
        } catch (e: Exception) {
            saved.delete()
            throw e
        }
    }

    override fun updatePhoto(photo: Photo) = write { repository.updatePhoto(photo) }

    override fun deletePhoto(photo: Photo) = write("지우지 못했어요") {
        repository.deletePhoto(photo)
        // 되돌릴 수 있는 동안만 파일을 남겨 둔다. 그사이 앱이 꺼지면 다음에 열 때 지운다.
        say("사진을 지웠어요", { write("되돌리지 못했어요") { repository.addPhoto(photo) } }) {
            app.scope.launch { app.photoLock.withLock { if (repository.snapshot().photos.none { it.file == photo.file }) app.store.file(photo.file).delete() } }
        }
    }

    override fun pickPhotos(uris: List<Uri>) = work("사진을 읽지 못했어요") {
        var failed = 0
        val list = io {
            uris.mapNotNull { uri ->
                runCatching {
                    val bytes = app.files.read(uri)
                    Picked(app.files.captureFile().apply { writeBytes(PhotoImages.clean(bytes)) }, PhotoImages.takenOn(bytes).orEmpty())
                }.onFailure { Log.w(TAG, "고른 사진을 읽지 못함", it); failed++ }.getOrNull()
            }
        }
        if (list.isNotEmpty()) picked.value = list.sortedBy { it.date.ifEmpty { "9999" } }
        if (failed > 0) say("사진 ${failed}장은 읽을 수 없었어요")
    }

    override fun importPhotos(angle: Angle, dates: List<String>, done: () -> Unit, failed: () -> Unit) {
        val list = picked.value ?: return
        write("사진을 저장하지 못했어요", failed) {
            io {
                app.photoLock.withLock {
                    val files = mutableListOf<File>()
                    try {
                        list.forEach { files += app.store.importStream(it.file.inputStream()) }
                        repository.addPhotos(files.mapIndexed { i, file -> Photo(date = dates[i], angle = angle, file = file.name) })
                    } catch (e: Exception) {
                        files.forEach { it.delete() }
                        throw e
                    }
                }
            }
            closeImport()
            say("사진 ${list.size}장을 ${angle.label}에 넣었어요")
            done()
        }
    }

    override fun closeImport() {
        picked.value?.forEach { it.file.delete() }
        picked.value = null
    }

    override fun exportCompare(uri: Uri, before: Photo, after: Photo) = work("그림을 만들지 못했어요") {
        io { app.files.write(uri, ComparePicture.jpeg(app, before, after) { PhotoImages.load(app.store.file(it.file), 1600) }) }
        say("비교한 그림을 저장했어요")
    }

    override fun exportReport(uri: Uri) = work("PDF를 만들지 못했어요") {
        io { app.files.write(uri, VisitReport.pdf(app, LogBook(repository.snapshot(), today.value)) { PhotoImages.load(app.store.file(it.file), 1000) }) }
        say("진료용 기록을 PDF로 저장했어요")
    }

    override fun createBackup(uri: Uri) = work("백업하지 못했어요. 저장할 자리가 넉넉한지 봐 주세요") {
        val now = System.currentTimeMillis()
        val missing = io { app.photoLock.withLock { app.files.writeBackup(uri, repository.snapshot(), now) } }
        app.settings.update { it.copy(lastBackupAt = now) }
        say(if (missing == 0) "백업했어요" else "백업했어요. 파일이 사라진 사진 ${missing}장은 담지 못했어요")
    }

    override fun openBackup(uri: Uri) = work("백업 파일을 읽지 못했어요") { restoreRequest.value = io { app.photoLock.withLock { app.files.open(uri) } } }

    override fun confirmRestore() {
        val backup = restoreRequest.value ?: return
        restoreRequest.value = null
        write("되살리지 못했어요. 기록은 그대로예요") {
            io {
                app.photoLock.withLock {
                    // 새 사진을 먼저 들여놓고 기록을 바꾼 다음 옛 사진을 지운다. 중간에 실패해도 지금 기록은 온전하다.
                    val before = repository.snapshot()
                    try {
                        repository.replaceAll(app.files.adopt(backup))
                    } catch (e: Exception) {
                        app.store.deleteUnused(before.photos.map { it.file }.toSet())
                        throw e
                    } finally {
                        app.files.discard()
                    }
                    app.store.deleteUnused(repository.snapshot().photos.map { it.file }.toSet())
                }
            }
            say("사진 ${backup.data.photos.size}장과 기록을 되살렸어요")
        }
    }

    override fun cancelRestore() {
        // 확인을 눌러 닫힌 창도 이것을 부른다. 되살리는 중이면 풀어 둔 파일을 지우지 않는다.
        if (restoreRequest.value == null) return
        restoreRequest.value = null
        app.scope.launch { app.photoLock.withLock { app.files.discard() } }
    }

    override fun clearAll() = write("지우지 못했어요") {
        io {
            app.photoLock.withLock {
                repository.replaceAll(LogData())
                app.store.deleteAll()
            }
        }
        photos.clear()
        say("기록과 사진을 모두 지웠어요")
    }

    override fun updateSettings(change: (Settings) -> Settings) {
        app.settings.update(change)
        work("알림을 바꾸지 못했어요") { io { app.syncOutside() } }
    }

    override fun notify(text: String) { noticeChannel.trySend(Notice(text)) }

    private companion object { const val TAG = "Log" }
}
