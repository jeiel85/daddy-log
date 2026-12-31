package com.jeiel.daddylog.notification

import com.jeiel.daddylog.domain.LogBook
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import android.app.AlarmManager
import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.jeiel.daddylog.data.Angle
import com.jeiel.daddylog.data.Care
import com.jeiel.daddylog.data.Check
import com.jeiel.daddylog.data.LogData
import com.jeiel.daddylog.data.Photo
import com.jeiel.daddylog.data.Settings
import com.jeiel.daddylog.domain.Days
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class RemindersTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val alarms = shadowOf(context.getSystemService(AlarmManager::class.java))
    private val settings = Settings()
    private val today = "2026-12-31"
    private val now = Days.at(today, "12:00")
    private val pill = Care(3, "피나스테리드", dose = "1mg", startDate = "2026-01-01", perDay = 2, times = "08:00,21:00")
    private val data = LogData(cares = listOf(pill))
    private fun scheduled() = alarms.scheduledAlarms.map { it.triggerAtMs }.sorted()

    @Test
    fun eachTimeOfDayRingsNextWhenItIsStillAhead() {
        Reminders.sync(context, data, settings, now)
        assertEquals(listOf(Days.at(today, "21:00"), Days.at("2027-01-01", "08:00")), scheduled())
        // 저녁 것까지 이미 했으면 내일로 넘어간다.
        Reminders.sync(context, data.copy(checks = listOf(Check(3, today, 2))), settings, now)
        assertEquals(listOf(Days.at("2027-01-01", "08:00"), Days.at("2027-01-01", "21:00")), scheduled())
        Reminders.sync(context, data.copy(cares = listOf(pill.copy(endDate = today))), settings, now)
        assertEquals(emptyList<Long>(), scheduled())
    }

    @Test
    fun aLateAlarmIsNotLostWhenTheAppIsOpenedJustAfterItsTime() {
        Reminders.sync(context, data, settings, Days.at(today, "20:00"))
        Reminders.sync(context, data, settings, Days.at(today, "21:05"))
        assertEquals(listOf(Days.at(today, "21:00"), Days.at("2027-01-01", "08:00")), scheduled())
        // 시각을 오늘 더 늦게로 바꾸면 바로 새로 잡힌다.
        Reminders.sync(context, data.copy(cares = listOf(pill.copy(times = "08:00,22:00"))), settings, Days.at(today, "21:06"))
        assertEquals(listOf(Days.at(today, "22:00"), Days.at("2027-01-01", "08:00")), scheduled())
    }

    @Test
    fun photoDayRingsForAFewDaysAndStops() {
        fun plan(last: String, s: Settings = settings) = Reminders.plan(LogData(photos = listOf(Photo(1, last, Angle.FRONT, "a.jpg"))), s, now)[Reminders.PHOTO]
        assertEquals(Days.at("2027-01-10", "10:00"), plan("2026-12-11"))
        assertEquals(Days.at("2027-01-01", "10:00"), plan("2026-12-01"))
        assertNull(plan("2026-10-01"))
        assertNull(plan("2026-12-11", settings.copy(photoRemind = false)))
    }

    @Test
    fun textHidesTheNameUnlessAskedAndIsSkippedWhenDone() {
        val evening = Reminders.code(3, 2)
        assertEquals(ReminderText("챙길 시간이에요", "눌러서 확인해 주세요", 3, 2), Reminders.text(evening, data, settings, today))
        assertEquals("피나스테리드 1mg", Reminders.text(evening, data, settings.copy(discreet = false), today)!!.title)
        assertEquals(ReminderText("챙길 시간이에요", "눌러서 확인해 주세요", 3, 2), Reminders.text(evening, data.copy(checks = listOf(Check(3, today, 1))), settings, today))
        assertNull(Reminders.text(evening, data.copy(checks = listOf(Check(3, today, 2))), settings, today))
        assertNull(Reminders.text(evening, LogData(), settings, today))
        val low = data.copy(cares = listOf(pill.copy(stock = 6, stockDate = today)))
        assertEquals("6알 남음, 1월 2일까지", Reminders.text(evening, low, settings, today)!!.body)
    }

    @Test
    fun photoOnlyUsersAreAskedForNotificationsToo() {
        val photos = LogBook(LogData(photos = listOf(Photo(date = "2026-12-01", angle = Angle.FRONT, file = "a.jpg"))), "2026-12-31")
        assertTrue(Reminders.needed(photos, Settings()))
        assertFalse(Reminders.needed(photos, Settings(photoRemind = false)))
        assertFalse(Reminders.needed(LogBook(LogData(), "2026-12-31"), Settings()))
    }
}
