package com.jeiel.daddylog.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class Settings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    /** 휴대폰의 화면 잠금으로 앱을 잠근다. */
    val appLock: Boolean = false,
    /** 며칠마다 사진을 찍을지. */
    val photoEvery: Int = 30,
    val photoRemind: Boolean = true,
    /** 알림에 약 이름을 보이지 않는다. 다른 사람이 화면을 볼 수 있어 처음에는 켜 둔다. */
    val discreet: Boolean = true,
    val lastBackupAt: Long = 0,
    val lastChangeAt: Long = 0,
) {
    val needsBackup: Boolean get() = lastChangeAt > lastBackupAt
}

class SettingsStore private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val flow: MutableStateFlow<Settings>
    val settings: StateFlow<Settings> get() = flow

    init {
        // 1.0은 PIN을 글자 그대로 저장했다. PIN을 쓰던 사람은 휴대폰 잠금으로 바꿔 계속 잠그고, 저장된 PIN은 지운다.
        val old = context.getSharedPreferences("scalp_care_prefs", Context.MODE_PRIVATE)
        if (!old.getString("app_pin", "").isNullOrEmpty()) prefs.edit(commit = true) { putBoolean("appLock", true) }
        if (old.all.isNotEmpty()) old.edit(commit = true) { clear() }
        flow = MutableStateFlow(read())
    }

    @Synchronized
    fun update(change: (Settings) -> Settings) {
        val next = change(flow.value)
        prefs.edit {
            putString("theme", next.theme.name)
            putBoolean("appLock", next.appLock)
            putInt("photoEvery", next.photoEvery)
            putBoolean("photoRemind", next.photoRemind)
            putBoolean("discreet", next.discreet)
            putLong("lastBackupAt", next.lastBackupAt)
            putLong("lastChangeAt", next.lastChangeAt)
        }
        flow.value = next
    }

    private fun read() = Settings(
        theme = ThemeMode.entries.firstOrNull { it.name == prefs.getString("theme", null) } ?: ThemeMode.SYSTEM,
        appLock = prefs.getBoolean("appLock", false),
        photoEvery = prefs.getInt("photoEvery", 30),
        photoRemind = prefs.getBoolean("photoRemind", true),
        discreet = prefs.getBoolean("discreet", true),
        lastBackupAt = prefs.getLong("lastBackupAt", 0),
        lastChangeAt = prefs.getLong("lastChangeAt", 0),
    )

    companion object {
        @Volatile
        private var instance: SettingsStore? = null

        fun get(context: Context): SettingsStore = instance ?: synchronized(this) { instance ?: open(context).also { instance = it } }

        /** 저장된 것을 새로 읽는다. 앱은 [get]을 쓴다. */
        fun open(context: Context) = SettingsStore(context.applicationContext)
    }
}
