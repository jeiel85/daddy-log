package com.jeiel.daddylog.viewmodel

import android.net.Uri
import com.jeiel.daddylog.data.Angle
import com.jeiel.daddylog.data.Care
import com.jeiel.daddylog.data.Note
import com.jeiel.daddylog.data.Photo
import com.jeiel.daddylog.data.Settings
import java.io.File

/** 화면 아래에 잠깐 뜨는 알림. [undo]가 있으면 되돌리기 단추가 붙고, 누르지 않고 사라지면 [gone]을 부른다. */
class Notice(val text: String, val undo: (() -> Unit)? = null, val gone: (() -> Unit)? = null)

/** 갤러리에서 고른 사진 한 장. [date]는 사진에 적힌 날이고, 없으면 비어 있다. */
data class Picked(val file: File, val date: String)

/** 화면이 부탁할 수 있는 일. 저장이 실패하면 done을 부르지 않고 알림을 띄운 뒤 failed를 부른다. */
interface LogActions {
    fun setCount(care: Care, date: String, count: Int)
    fun saveCare(care: Care, done: () -> Unit, failed: () -> Unit)
    fun stopCare(care: Care)
    fun deleteCare(care: Care)
    fun saveNote(note: Note, done: () -> Unit, failed: () -> Unit)

    /** 카메라가 찍은 파일을 바로 세우고 줄인다. 되면 true. */
    fun prepareShot(file: File, done: (Boolean) -> Unit)
    /** [photo]의 파일 이름은 비워 둔다. [file]을 사진 폴더로 옮긴 뒤 채운다. */
    fun savePhoto(file: File, photo: Photo, done: () -> Unit, failed: () -> Unit)
    fun updatePhoto(photo: Photo)
    fun deletePhoto(photo: Photo)
    fun pickPhotos(uris: List<Uri>)
    fun importPhotos(angle: Angle, dates: List<String>, done: () -> Unit, failed: () -> Unit)
    fun closeImport()

    fun exportCompare(uri: Uri, before: Photo, after: Photo)
    fun exportReport(uri: Uri)
    fun createBackup(uri: Uri)
    fun openBackup(uri: Uri)
    fun confirmRestore()
    fun cancelRestore()
    fun clearAll()
    fun updateSettings(change: (Settings) -> Settings)
    fun notify(text: String)
}
