package com.jeiel.daddylog.domain

import com.jeiel.daddylog.data.Angle
import com.jeiel.daddylog.data.Care
import com.jeiel.daddylog.data.CareKind
import com.jeiel.daddylog.data.Check
import com.jeiel.daddylog.data.LogData
import com.jeiel.daddylog.data.Photo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogBookTest {
    private val today = "2026-12-31" // 목요일
    private val pill = Care(1, "약", startDate = "2026-12-01")
    private fun book(care: Care, vararg checks: Pair<String, Int>) = LogBook(LogData(cares = listOf(care), checks = checks.map { Check(care.id, it.first, it.second) }), today)

    @Test
    fun schedules() {
        assertFalse(pill.isDueOn("2026-11-30"))
        assertTrue(pill.isDueOn("2026-12-01"))
        assertFalse(pill.copy(endDate = "2026-12-10").isDueOn("2026-12-11"))
        assertEquals(listOf("2026-12-01", "2026-12-04", "2026-12-07"), Days.range("2026-12-01", "2026-12-09").filter { pill.copy(everyDays = 3).isDueOn(it) })
        // 월(2)·목(16)
        assertEquals(listOf("2026-12-28", "2026-12-31"), Days.range("2026-12-26", "2027-01-02").filter { pill.copy(everyDays = 0, weekdays = 2 + 16).isDueOn(it) })
        assertFalse(pill.copy(everyDays = 0).isDueOn(today))
        assertEquals(listOf("매일", "매일 2번", "3일마다", "월·목", "할 때마다"), listOf(pill, pill.copy(perDay = 2), pill.copy(everyDays = 3), pill.copy(everyDays = 0, weekdays = 18), pill.copy(everyDays = 0)).map { it.scheduleText() })
    }

    @Test
    fun dayShowsWhatIsDueAndWhatWasDone() {
        val free = Care(2, "병원", CareKind.CLINIC, everyDays = 0)
        val stopped = Care(3, "샴푸", CareKind.SHAMPOO, startDate = "2026-01-01", endDate = "2026-06-01")
        val book = LogBook(LogData(cares = listOf(pill, free, stopped), checks = listOf(Check(3, "2026-12-30", 1))), today)
        assertEquals(listOf(CareDay(pill, 0, 1), CareDay(free, 0, 0)), book.day(today))
        assertEquals(listOf(CareDay(pill, 0, 1), CareDay(free, 0, 0), CareDay(stopped, 1, 0)), book.day("2026-12-30"))
        assertEquals(emptyList<CareDay>(), book.day("2025-01-01").filter { it.care != free })
    }

    @Test
    fun todayCountsOnlyOnceItIsDone() {
        val week = pill.copy(startDate = "2026-12-28")
        assertEquals(Rate(2, 3), book(week, "2026-12-28" to 1, "2026-12-30" to 1).rate(week))
        assertEquals(Rate(3, 4), book(week, "2026-12-28" to 1, "2026-12-30" to 1, today to 1).rate(week))
        assertNull(book(pill.copy(startDate = today)).rate(pill.copy(startDate = today)))
        // 하루 두 번인데 세 번 눌러도 두 번까지만 센다.
        val twice = week.copy(perDay = 2)
        assertEquals(Rate(3, 6), book(twice, "2026-12-28" to 3, "2026-12-29" to 1).rate(twice))
        // 언제부터인지 모르면 처음 표시한 날부터 센다.
        val unknown = pill.copy(startDate = "")
        assertEquals(Rate(1, 2), book(unknown, "2026-12-29" to 1).rate(unknown))
        assertNull(book(unknown).rate(unknown))
    }

    @Test
    fun stockRunsDownWithEachCheck() {
        val counted = pill.copy(stock = 10, stockDate = "2026-12-29")
        assertEquals(Left(10, 10), book(counted).left(counted))
        assertEquals(Left(8, 8), book(counted, "2026-12-29" to 1, "2026-12-30" to 1, "2026-12-01" to 1).left(counted))
        // 오늘 것을 이미 먹었으면 남은 8알은 내일부터 8일 간다.
        assertEquals(Left(7, 8), book(counted, "2026-12-29" to 1, "2026-12-30" to 1, today to 1).left(counted))
        assertEquals(Left(0, 0), book(counted, "2026-12-29" to 99).left(counted))
        val twice = counted.copy(perDay = 2, perTime = 2)
        assertEquals(Left(10, 2), book(twice).left(twice))
        val everyOther = counted.copy(everyDays = 2, startDate = "2026-12-31")
        assertEquals(Left(10, 20), book(everyOther).left(everyOther))
        assertNull(book(pill).left(pill))
        assertEquals(listOf(counted.copy(stock = 7)), book(counted.copy(stock = 7)).runningOut.map { it.first })
        assertEquals(emptyList<Any>(), book(counted).runningOut)
    }

    @Test
    fun photosByAngle() {
        val data = LogData(photos = listOf(Photo(1, "2026-10-01", Angle.FRONT, "a.jpg"), Photo(2, "2026-11-28", Angle.CROWN, "b.jpg")))
        val book = LogBook(data, today)
        assertEquals("2026-12-28", book.nextPhotoDate(30))
        assertFalse(Angle.SIDE in book.angles)
        assertTrue(Angle.SIDE in LogBook(LogData(photos = listOf(Photo(1, today, Angle.SIDE, "a.jpg"))), today).angles)
        assertNull(LogBook(LogData(), today).nextPhotoDate(30))
    }

    @Test
    fun wordsForTime() {
        assertEquals(listOf("같은 날", "9일", "3달 12일", "1년", "1년 2달"), listOf("2026-12-31" to "2026-12-31", "2026-12-01" to "2026-12-10", "2026-09-19" to "2026-12-31", "2025-12-31" to "2026-12-31", "2025-10-10" to "2026-12-31").map { Days.span(it.first, it.second) })
        assertEquals(listOf("오전 12:05", "오전 8:30", "오후 12:00", "오후 9:00"), listOf("00:05", "08:30", "12:00", "21:00").map(Days::clock))
        assertEquals("31일째", pill.dayCount(today))
        assertEquals(emptyList<String>(), Days.range("2026-12-02", "2026-12-01"))
    }
}
