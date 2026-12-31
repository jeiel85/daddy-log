package com.jeiel.daddylog

import android.app.Application
import com.jeiel.daddylog.data.AppDatabase
import com.jeiel.daddylog.data.LogFiles
import com.jeiel.daddylog.data.LogRepository
import com.jeiel.daddylog.data.PhotoFileStore
import com.jeiel.daddylog.data.SettingsStore
import com.jeiel.daddylog.domain.Days
import com.jeiel.daddylog.notification.Reminders
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.sync.Mutex
import java.io.File

class LogApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val repository by lazy { LogRepository(AppDatabase.get(this)) }
    val settings by lazy { SettingsStore.get(this) }
    val store by lazy { PhotoFileStore(File(filesDir, "hair_photos")) }
    val files by lazy { LogFiles(this, store) }

    /** 사진 파일과 기록을 함께 바꾸는 일(저장, 지우기, 되살리기)이 서로 끼어들지 않게 한다. */
    val photoLock = Mutex()

    /** 기록이 바뀐 뒤 부른다. */
    suspend fun changed() {
        settings.update { it.copy(lastChangeAt = System.currentTimeMillis()) }
        syncOutside()
    }

    /** 앱 밖에 보이는 알림을 기록에 맞춘다. */
    suspend fun syncOutside() {
        val data = repository.snapshot()
        Reminders.sync(this, data, settings.settings.value)
        Reminders.clearDone(this, data, Days.today())
    }
}
