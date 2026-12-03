package com.jeiel.daddylog.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 기록 날짜(yyyy-MM-dd) 계산. 저장 키로 쓰므로 기기 언어와 무관하게 ASCII 숫자로 만든다. */
object RecordDates {
    fun format(date: Date): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)

    fun format(year: Int, month1Based: Int, day: Int): String =
        String.format(Locale.US, "%04d-%02d-%02d", year, month1Based, day)

    fun today(): String = format(Date())

    /**
     * 앱이 자정을 넘겨 다시 보일 때 선택 날짜를 정한다.
     * 사용자가 '오늘'을 보고 있었으면 새 오늘로 옮기고, 직접 고른 다른 날짜는 그대로 둔다.
     */
    fun selectedAfterResume(selected: String, previousToday: String, currentToday: String): String =
        if (selected == previousToday && currentToday != previousToday) currentToday else selected
}
