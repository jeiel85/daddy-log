package com.jeiel.daddylog.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 기록 날짜(yyyy-MM-dd) 계산.
 * 기존 설치본이 기기 기본 로캘로 만든 날짜 키와 일치해야 하므로(DAO가 날짜 문자열을 정확히 비교) 기본 로캘을 그대로 쓴다.
 * 오늘 날짜와 날짜 선택기 결과가 같은 규칙으로 만들어지도록 이 객체 한 곳에서만 포맷한다.
 */
object RecordDates {
    fun format(date: Date): String = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(date)

    fun format(year: Int, month1Based: Int, day: Int): String =
        String.format(Locale.getDefault(), "%04d-%02d-%02d", year, month1Based, day)

    fun today(): String = format(Date())

    /**
     * 앱이 자정을 넘겨 다시 보일 때 선택 날짜를 정한다.
     * 사용자가 '오늘'을 보고 있었으면 새 오늘로 옮기고, 직접 고른 다른 날짜는 그대로 둔다.
     */
    fun selectedAfterResume(selected: String, previousToday: String, currentToday: String): String =
        if (selected == previousToday && currentToday != previousToday) currentToday else selected
}
