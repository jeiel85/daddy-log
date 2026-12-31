package com.jeiel.daddylog.domain

object Times {
    private val PATTERN = Regex("""([01]\d|2[0-3]):[0-5]\d""")
    fun isValid(time: String): Boolean = PATTERN.matches(time)
    fun format(hour: Int, minute: Int): String = hour.toString().padStart(2, '0') + ":" + minute.toString().padStart(2, '0')

    /** 하루 [count]번일 때 처음 채워 두는 시각. */
    fun starters(count: Int): List<String> = when (count) { 1 -> listOf("09:00"); 2 -> listOf("08:00", "21:00"); else -> listOf("08:00", "14:00", "21:00") }
}
