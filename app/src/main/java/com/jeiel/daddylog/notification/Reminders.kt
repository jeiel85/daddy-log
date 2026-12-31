package com.jeiel.daddylog.notification

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import com.jeiel.daddylog.LogApp
import com.jeiel.daddylog.MainActivity
import com.jeiel.daddylog.R
import com.jeiel.daddylog.data.LogData
import com.jeiel.daddylog.data.Settings
import com.jeiel.daddylog.domain.Days
import com.jeiel.daddylog.domain.LogBook
import com.jeiel.daddylog.domain.isDueOn
import com.jeiel.daddylog.domain.text
import kotlinx.coroutines.launch

/** 알림의 글. [careId]가 있으면 '했어요' 단추가 붙는다. */
data class ReminderText(val title: String, val body: String, val careId: Long? = null, val slot: Int = 0)

/** 알람 번호는 챙기기 id × 10 + 그날 몇 번째인지(1부터). 1은 사진 찍을 날이다. */
object Reminders {
    const val CHANNEL_ID = "care"
    const val PHOTO = 1
    private const val EXTRA_CODE = "id"
    private const val EXTRA_DATE = "date"
    private const val HOUR = 3_600_000L
    private const val PHOTO_TIME = "10:00"

    fun code(careId: Long, slot: Int): Int = careId.toInt() * 10 + slot

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(CHANNEL_ID, "챙길 시간 알림", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "정해 둔 시각과 사진 찍을 날을 알려 줍니다"
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** 지금 기록과 설정대로라면 다음에 울려야 할 알람(번호 → 시각). */
    fun plan(data: LogData, settings: Settings, now: Long): Map<Int, Long> = buildMap {
        val today = Days.ofMillis(now)
        val book = LogBook(data, today)
        book.active.forEach { care ->
            care.timeList.take(9).forEachIndexed { i, time ->
                val slot = i + 1
                val next = (0..366).asSequence().map { Days.plus(today, it) }.firstOrNull { date ->
                    care.isDueOn(date) && Days.at(date, time) > now && !(date == today && book.done(care, today) >= slot)
                }
                if (next != null) put(code(care.id, slot), Days.at(next, time))
            }
        }
        if (settings.photoRemind) book.nextPhotoDate(settings.photoEvery)?.let { due ->
            // 날이 이미 지났으면 다음 날 아침에 한 번 더 알린다.
            val date = if (Days.at(due, PHOTO_TIME) > now) due else Days.plus(today, 1)
            // 지난 지 사흘이 넘으면 그만 알린다. 앱을 열면 '오늘'에 보인다.
            if (Days.between(due, date) <= 3) put(PHOTO, Days.at(date, PHOTO_TIME))
        }
    }

    /** 알릴 것이 있는지. 약 시각이 없어도 사진 찍을 날은 알린다. */
    fun needed(book: LogBook, settings: Settings): Boolean =
        book.active.any { it.times.isNotEmpty() } || (settings.photoRemind && book.lastPhotoDate != null)

    /** 예약된 알람을 기록에 맞춘다. */
    @Synchronized
    fun sync(context: Context, data: LogData, settings: Settings, now: Long = System.currentTimeMillis()) {
        val prefs = context.getSharedPreferences("alarms", Context.MODE_PRIVATE)
        val before = prefs.all.mapNotNull { (key, value) -> key.toIntOrNull()?.let { it to (value as Long) } }.toMap()
        val plan = plan(data, settings, now)
        // 비정확 알람은 정한 시각보다 늦게 올 수 있다. 시각이 막 지난 알람을 내일로 다시 잡으면 오늘 알림이 사라지므로 잠시 그대로 둔다.
        val waiting = before.filter { (code, at) -> at <= now && now - at < HOUR && plan[code]?.let { Days.ofMillis(it) != Days.ofMillis(now) } == true }
        (before.keys - plan.keys).forEach { cancel(context, it) }
        val next = plan - waiting.keys
        next.forEach { (code, at) -> schedule(context, code, at) }
        prefs.edit { clear(); (next + waiting).forEach { (code, at) -> putLong(code.toString(), at) } }
    }

    fun forget(context: Context, code: Int) = context.getSharedPreferences("alarms", Context.MODE_PRIVATE).edit { remove(code.toString()) }

    private fun pending(context: Context, code: Int): PendingIntent = PendingIntent.getBroadcast(
        context, code, Intent(context, AlarmReceiver::class.java).putExtra(EXTRA_CODE, code), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun schedule(context: Context, code: Int, at: Long) =
        // 정확한 알람 권한이 필요 없는 비정확 알람이다. 정한 시각 전후로 울린다.
        context.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(context, code))

    private fun cancel(context: Context, code: Int) {
        val intent = pending(context, code)
        context.getSystemService(AlarmManager::class.java).cancel(intent)
        intent.cancel()
    }

    /** 울릴 때 기록을 다시 읽어 글을 만든다. 그사이 했거나, 껐거나, 그만둔 것이면 null. */
    fun text(code: Int, data: LogData, settings: Settings, today: String): ReminderText? {
        val book = LogBook(data, today)
        if (code == PHOTO) {
            val due = book.nextPhotoDate(settings.photoEvery) ?: return null
            if (!settings.photoRemind || due > today) return null
            val since = Days.between(book.lastPhotoDate!!, today)
            return ReminderText("사진 찍을 때가 됐어요", "지난 사진을 찍은 지 ${since}일 됐어요")
        }
        val slot = code % 10
        val care = book.care((code / 10).toLong())?.takeIf { it.isActive && it.timeList.size >= slot && it.isDueOn(today) } ?: return null
        if (book.done(care, today) >= slot) return null
        val left = book.left(care)?.takeIf { it.days <= LogBook.SOON }
        val name = if (settings.discreet) "챙길 시간이에요" else listOf(care.name, care.dose).filter { it.isNotBlank() }.joinToString(" ")
        val body = left?.let { it.text(care.kind.unit, today) } ?: if (settings.discreet) "눌러서 확인해 주세요" else "챙길 시간이에요"
        return ReminderText(name, body, care.id, slot)
    }

    @SuppressLint("MissingPermission")
    fun show(context: Context, code: Int, text: ReminderText, today: String) {
        createChannel(context)
        val open = PendingIntent.getActivity(
            context, code, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification).setContentTitle(text.title).setContentText(text.body).setContentIntent(open).setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(NotificationCompat.Builder(context, CHANNEL_ID).setSmallIcon(R.drawable.ic_notification).setContentTitle("알림이 있어요").build())
        if (text.careId != null) {
            val done = PendingIntent.getBroadcast(
                context, code, Intent(context, DoneReceiver::class.java).putExtra(EXTRA_CODE, code).putExtra(EXTRA_DATE, today),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, "했어요", done)
        }
        val manager = NotificationManagerCompat.from(context)
        if (manager.areNotificationsEnabled()) manager.notify(code, builder.build()) else Log.i("Reminders", "알림이 꺼져 있어 $code 를 보이지 않음")
    }

    /** 앱 안에서 이미 한 것의 알림은 치운다. */
    fun clearDone(context: Context, data: LogData, today: String) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val book = LogBook(data, today)
        manager.activeNotifications.filter { it.id >= 10 }.forEach {
            val care = book.care((it.id / 10).toLong())
            if (care == null || book.done(care, today) >= it.id % 10) manager.cancel(it.id)
        }
        if (book.lastPhotoDate == today) manager.cancel(PHOTO)
    }

    fun codeOf(intent: Intent): Int = intent.getIntExtra(EXTRA_CODE, 0)
    fun dateOf(intent: Intent): String = intent.getStringExtra(EXTRA_DATE).orEmpty()
}

/** 브로드캐스트가 끝나기 전에 일을 마친다. */
private fun BroadcastReceiver.work(context: Context, block: suspend (LogApp) -> Unit) {
    val app = context.applicationContext as LogApp
    val pending = goAsync()
    app.scope.launch {
        try {
            block(app)
        } catch (e: Exception) {
            // 수신기에는 보여 줄 화면이 없다. 다음에 앱을 열면 다시 맞춘다.
            Log.e("Reminders", "알림을 처리하지 못함", e)
        } finally {
            pending.finish()
        }
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = work(context) { app ->
        val code = Reminders.codeOf(intent)
        val today = Days.today()
        Reminders.text(code, app.repository.snapshot(), app.settings.settings.value, today)?.let { Reminders.show(app, code, it, today) }
        Reminders.forget(app, code)
        app.syncOutside()
    }
}

/** 알림의 '했어요'. 앱을 열지 않고 적는다. 자정을 넘겨 눌러도 알림이 울린 날에 적는다. */
class DoneReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = work(context) { app ->
        val code = Reminders.codeOf(intent)
        app.repository.reach((code / 10).toLong(), Reminders.dateOf(intent), code % 10)
        NotificationManagerCompat.from(app).cancel(code)
        app.changed()
    }
}

/** 재부팅과 앱 업데이트로 사라진 알람을 다시 예약한다. */
class ReminderRestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        work(context) { it.syncOutside() }
    }
}
