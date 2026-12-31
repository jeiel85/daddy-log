package com.jeiel.daddylog.domain

import java.util.Calendar
import java.util.TimeZone

/** YYYY-MM-DD 문자열 날짜 계산. minSdk 24에는 java.time이 없어 필요한 만큼만 직접 센다. */
object Days {
    private const val WEEKDAYS = "일월화수목금토"

    // String.format은 기기 언어에 따라 아라비아 숫자가 아닌 숫자를 쓸 수 있다.
    fun format(year: Int, month: Int, day: Int): String =
        year.toString().padStart(4, '0') + "-" + month.toString().padStart(2, '0') + "-" + day.toString().padStart(2, '0')

    fun ofMillis(millis: Long, zone: TimeZone = TimeZone.getDefault()): String =
        Calendar.getInstance(zone).run {
            timeInMillis = millis
            format(get(Calendar.YEAR), get(Calendar.MONTH) + 1, get(Calendar.DAY_OF_MONTH))
        }

    fun today(): String = ofMillis(System.currentTimeMillis())

    private fun utc(date: String): Calendar {
        val (y, m, d) = date.split("-").map { it.toInt() }
        return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { clear(); set(y, m - 1, d) }
    }

    /** 날짜 선택 창(Material)이 쓰는 UTC 자정. */
    fun toUtcMillis(date: String): Long = utc(date).timeInMillis

    fun fromUtcMillis(millis: Long): String = ofMillis(millis, TimeZone.getTimeZone("UTC"))

    fun plus(date: String, days: Int): String = fromUtcMillis(toUtcMillis(date) + days * 86_400_000L)

    /** [from]에서 [to]까지의 날수. 같은 날이면 0. */
    fun between(from: String, to: String): Int = ((toUtcMillis(to) - toUtcMillis(from)) / 86_400_000L).toInt()

    /** 일요일이 0, 토요일이 6. */
    fun weekdayIndex(date: String): Int = utc(date).get(Calendar.DAY_OF_WEEK) - 1

    fun weekday(date: String): Char = WEEKDAYS[weekdayIndex(date)]

    /** [from]부터 [to]까지(둘 다 포함). [to]가 앞이면 비어 있다. */
    fun range(from: String, to: String): List<String> = (0..between(from, to)).map { plus(from, it) }

    /** "3달 12일", "9일". 두 사진 사이처럼 지난 시간을 보일 때 쓴다. */
    fun span(from: String, to: String): String {
        var months = 0
        while (plusMonths(from, months + 1) <= to) months++
        val days = between(plusMonths(from, months), to)
        return listOfNotNull(if (months >= 12) "${months / 12}년" else null, if (months % 12 > 0) "${months % 12}달" else null, if (days > 0 && months < 12) "${days}일" else null)
            .joinToString(" ").ifEmpty { "같은 날" }
    }

    /** 그날 [time]("08:30"). 기기 시간대. */
    fun at(date: String, time: String, zone: TimeZone = TimeZone.getDefault()): Long {
        val (y, m, d) = date.split("-").map { it.toInt() }
        val (h, min) = time.split(":").map { it.toInt() }
        return Calendar.getInstance(zone).apply { clear(); set(y, m - 1, d, h, min, 0) }.timeInMillis
    }

    /** "오전 8:30". */
    fun clock(time: String): String {
        val (h, m) = time.split(":").map { it.toInt() }
        return (if (h < 12) "오전 " else "오후 ") + (if (h % 12 == 0) 12 else h % 12) + ":" + m.toString().padStart(2, '0')
    }

    /** [months]달 뒤 같은 날. 그달에 그날이 없으면 말일. */
    fun plusMonths(date: String, months: Int): String {
        val (y, m, d) = date.split("-").map { it.toInt() }
        val index = y * 12 + (m - 1) + months
        val year = index.floorDiv(12)
        val month = index.mod(12) + 1
        return format(year, month, minOf(d, DateInput.daysInMonth(year, month)))
    }

    fun long(date: String): String {
        if (!DateInput.isValid(date)) return "날짜 모름"
        val (y, m, d) = date.split("-").map { it.toInt() }
        return "${y}년 ${m}월 ${d}일 ${weekday(date)}요일"
    }

    fun monthDay(date: String): String {
        val (_, m, d) = date.split("-").map { it.toInt() }
        return "${m}월 ${d}일"
    }

    /** "2024.3.15". 날짜를 모르면 "날짜 모름". */
    fun dotted(date: String): String {
        if (!DateInput.isValid(date)) return "날짜 모름"
        val (y, m, d) = date.split("-").map { it.toInt() }
        return "$y.$m.$d"
    }
}
