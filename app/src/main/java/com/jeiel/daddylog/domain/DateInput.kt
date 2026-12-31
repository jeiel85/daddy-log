package com.jeiel.daddylog.domain

object DateInput {
    private val PATTERN = Regex("""\d{4}-\d{2}-\d{2}""")

    /** "YYYY-MM-DD" 형식이면서 실제 달력에 있는 날짜인지 확인한다 (2026-13-45, 2026-02-30 거부). */
    fun isValid(value: String): Boolean {
        if (!PATTERN.matches(value)) return false
        val (year, month, day) = value.split("-").map { it.toInt() }
        if (year < 1 || month !in 1..12) return false
        return day in 1..daysInMonth(year, month)
    }

    private val FULL = Regex("""(\d{4}|\d{2})\s*[년.\-/]\s*(\d{1,2})\s*[월.\-/]\s*(\d{1,2})\s*[일.]?(?:\s.*)?""")
    private val MONTH_DAY = Regex("""(\d{1,2})\s*[월.\-/]\s*(\d{1,2})\s*[일.]?""")

    /**
     * 손으로 적은 날짜를 YYYY-MM-DD로 바꾼다. "20240315", "240315", "2024.3.15", "3/15", "3월 15일", "어제"를 읽는다.
     * 연도가 없으면 [today]의 연도로 본다. 달력에 없는 날짜는 null.
     */
    fun parseLoose(raw: String, today: String): String? {
        val text = raw.trim()
        when (text) {
            "오늘" -> return today
            "어제" -> return Days.plus(today, -1)
            "그제", "그저께" -> return Days.plus(today, -2)
            "내일" -> return Days.plus(today, 1)
            "모레" -> return Days.plus(today, 2)
        }
        val digits = text.takeIf { it.isNotEmpty() && it.all { c -> c in '0'..'9' } }
        val parts = when {
            digits?.length == 8 -> listOf(digits.substring(0, 4), digits.substring(4, 6), digits.substring(6))
            digits?.length == 6 -> listOf(digits.substring(0, 2), digits.substring(2, 4), digits.substring(4))
            digits != null -> return null
            else -> FULL.matchEntire(text)?.groupValues?.drop(1)
                ?: MONTH_DAY.matchEntire(text)?.let { listOf(today.take(4)) + it.groupValues.drop(1) }
                ?: return null
        }
        val year = parts[0].toInt().let { short ->
            // 두 자리 연도는 내년까지는 2000년대, 그 뒤는 1900년대로 본다("78" → 1978).
            if (parts[0].length == 4) short else if (short <= today.take(4).toInt() % 100 + 1) 2000 + short else 1900 + short
        }
        return Days.format(year, parts[1].toInt(), parts[2].toInt()).takeIf(::isValid)
    }

    fun isLeapYear(year: Int): Boolean = (year % 4 == 0 && year % 100 != 0) || year % 400 == 0

    fun daysInMonth(year: Int, month: Int): Int = when (month) {
        2 -> if (isLeapYear(year)) 29 else 28
        4, 6, 9, 11 -> 30
        else -> 31
    }
}

/** 현지 숫자(예: ٣)를 0-9로 바꾼다. 1.0은 날짜를 기기 언어의 숫자로 저장했다. */
fun asciiDigits(text: String): String =
    text.map { c -> if (c.code < 128) c else Character.digit(c, 10).let { if (it >= 0) '0' + it else c } }.joinToString("")
