package com.example.yks.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class StudyStreaksTest {
    private val zone = ZoneId.of("UTC")

    @Test
    fun countsConsecutiveActiveDaysEndingTodayOrYesterday() {
        val today = LocalDate.of(2026, 12, 22)
        val sessions = listOf(
            StudySession(startMs = today.minusDays(2).atStartOfDay(zone).toInstant().toEpochMilli(), endMs = today.minusDays(2).atStartOfDay(zone).plusMinutes(30).toInstant().toEpochMilli()),
            StudySession(startMs = today.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(), endMs = today.minusDays(1).atStartOfDay(zone).plusMinutes(20).toInstant().toEpochMilli())
        )
        val solved = listOf(SolvedQuestion(day = today.minusDays(3).toEpochDay(), lesson = "TYT|Türkçe", count = 20))

        // Today not active yet, streak still counts back from yesterday (3 days).
        assertEquals(3, studyStreakDays(sessions, solved, today, zone))

        val withToday = solved + SolvedQuestion(day = today.toEpochDay(), lesson = "PARAGRAPH", count = 10)
        assertEquals(4, studyStreakDays(sessions, withToday, today, zone))
    }

    @Test
    fun returnsZeroWhenLastActivityIsTooOld() {
        val today = LocalDate.of(2026, 12, 22)
        val solved = listOf(SolvedQuestion(day = today.minusDays(3).toEpochDay(), lesson = "TYT|Türkçe", count = 10))
        assertEquals(0, studyStreakDays(emptyList(), solved, today, zone))
    }

    @Test
    fun countdownComputesNonNegativeDays() {
        val today = LocalDate.of(2026, 12, 22)
        assertEquals(180L, daysUntilYks(LocalDate.of(2027, 6, 20), today))
        assertEquals(0L, daysUntilYks(today.minusDays(1), today))
        assertEquals(LocalDate.of(2027, 6, 20), defaultYksDate(today))
    }
}
