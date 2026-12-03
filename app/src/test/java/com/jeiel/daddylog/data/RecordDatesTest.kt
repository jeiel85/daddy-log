package com.jeiel.daddylog.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class RecordDatesTest {

    @Test
    fun selectedAfterResume_movesTodayViewAcrossMidnight() {
        assertEquals("2026-12-04", RecordDates.selectedAfterResume("2026-12-03", "2026-12-03", "2026-12-04"))
    }

    @Test
    fun selectedAfterResume_keepsUserPickedPastDate() {
        assertEquals("2026-11-20", RecordDates.selectedAfterResume("2026-11-20", "2026-12-03", "2026-12-04"))
    }

    @Test
    fun selectedAfterResume_sameDay_keepsSelection() {
        assertEquals("2026-12-03", RecordDates.selectedAfterResume("2026-12-03", "2026-12-03", "2026-12-03"))
    }

    @Test
    fun format_pickerAndTodayProduceSameKeyInAnyLocale() {
        val original = Locale.getDefault()
        try {
            for (tag in listOf("ko-KR", "en-US", "ar-EG")) {
                Locale.setDefault(Locale.forLanguageTag(tag))
                val cal = Calendar.getInstance().apply { set(2026, Calendar.JANUARY, 5) }
                assertEquals(tag, RecordDates.format(cal.time), RecordDates.format(2026, 1, 5))
            }
            Locale.setDefault(Locale.KOREA)
            assertEquals("2026-01-05", RecordDates.format(2026, 1, 5))
        } finally {
            Locale.setDefault(original)
        }
    }
}
