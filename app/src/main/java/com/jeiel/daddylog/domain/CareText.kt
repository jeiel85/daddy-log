package com.jeiel.daddylog.domain

import com.jeiel.daddylog.data.Care

private const val WEEKDAYS = "일월화수목금토"

/** "매일 2번", "3일마다", "월·수·금", "할 때마다". */
fun Care.scheduleText(): String {
    val often = when {
        weekdays == 127 -> "매일"
        weekdays != 0 -> WEEKDAYS.filterIndexed { i, _ -> weekdays and (1 shl i) != 0 }.toList().joinToString("·")
        everyDays <= 0 -> return "할 때마다"
        everyDays == 1 -> "매일"
        else -> "${everyDays}일마다"
    }
    return if (perDay > 1) "$often ${perDay}번" else often
}

/** "142일째". 언제부터인지 모르거나 아직 시작하지 않았으면 비어 있다. */
fun Care.dayCount(date: String): String = if (startDate.isEmpty() || date < startDate) "" else "${Days.between(startDate, date) + 1}일째"

/** "18알 남음, 1월 9일까지". [today]는 셈한 날이다. */
fun Left.text(unit: String, today: String): String = when {
    count == 0 -> "남은 것 없음"
    days >= LogBook.LONG -> "$count$unit 남음"
    days == 0 -> "$count$unit 남음, 오늘 쓰기에 모자람"
    else -> "$count$unit 남음, ${Days.monthDay(Days.plus(today, days - 1))}까지"
}
