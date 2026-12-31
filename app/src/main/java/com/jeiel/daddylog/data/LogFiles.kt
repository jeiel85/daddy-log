package com.jeiel.daddylog.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.UUID

/** 풀어 놓은 백업. 되살리기로 정하기 전까지는 지금 기록을 건드리지 않는다. */
class OpenedBackup(val name: String, val data: LogData, val folder: File)

/** 사용자가 고른 파일을 읽고 쓴다. */
class LogFiles(private val context: Context, private val store: PhotoFileStore) {
    private val resolver = context.contentResolver
    private val restoreFolder = File(context.cacheDir, "restore")

    fun write(uri: Uri, bytes: ByteArray) = (resolver.openOutputStream(uri, "wt") ?: throw IOException("파일을 열 수 없어요")).use { it.write(bytes) }

    /** 백업을 쓰고 다시 읽어 온전한지 확인한다. 파일이 없어 담지 못한 사진 수를 돌려준다. */
    fun writeBackup(uri: Uri, data: LogData, now: Long): Int {
        val missing = BackupZip.write(resolver.openOutputStream(uri, "wt") ?: throw IOException("파일을 열 수 없어요"), data, store, now)
        val written = open(uri)
        discard()
        if (written.data.photos.size != data.photos.size - missing || written.data.checks.size != data.checks.size) throw IOException("저장한 백업이 원본과 달라요")
        return missing
    }

    fun open(uri: Uri): OpenedBackup {
        discard()
        if (!restoreFolder.mkdirs()) throw IOException("백업을 풀 자리를 만들지 못했어요")
        val input = resolver.openInputStream(uri) ?: throw IOException("파일을 열 수 없어요")
        return try {
            OpenedBackup(displayName(uri), input.use { BackupZip.read(it, restoreFolder) }, restoreFolder)
        } catch (e: Exception) {
            discard()
            throw e
        }
    }

    /** 푼 사진을 새 이름으로 사진 폴더에 옮기고, 그 이름으로 고친 기록을 돌려준다. */
    fun adopt(backup: OpenedBackup): LogData {
        val photos = backup.data.photos.map { photo ->
            val file = File(backup.folder, photo.file).inputStream().use(store::importStream)
            photo.copy(file = file.name)
        }
        return backup.data.copy(photos = photos)
    }

    fun discard() { restoreFolder.deleteRecursively() }

    fun read(uri: Uri): ByteArray = (resolver.openInputStream(uri) ?: throw IOException("파일을 열 수 없어요")).use { stream ->
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        while (true) {
            val n = stream.read(buffer)
            if (n < 0) break
            out.write(buffer, 0, n)
            if (out.size() > MAX_BYTES) throw IOException("파일이 너무 커요")
        }
        out.toByteArray()
    }

    /** 카메라가 찍은 것을 받아 둘 자리. */
    fun captureFile(): File = File(context.cacheDir, "shots").apply { mkdirs() }.let { File(it, "${UUID.randomUUID()}.jpg") }

    fun clearCaptures() { File(context.cacheDir, "shots").deleteRecursively() }

    private fun displayName(uri: Uri): String = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/') ?: "백업 파일"

    private companion object { const val MAX_BYTES = 60 * 1024 * 1024 }
}
