package com.example.yks.ui

import com.example.yks.data.ExamType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class StatsTest {
    private fun exam(id: Long, type: ExamType, correct: Int) =
        ExamStat(id, "Mock $id", id, listOf(SectionStat("Math", 40, correct, 0, 0)), type)

    @Test
    fun tytAndAytNetsAreSummarisedSeparately() {
        val newestFirst = listOf(
            exam(4, ExamType.AYT_SAY, 30), exam(3, ExamType.TYT, 60), exam(2, ExamType.TYT, 90), exam(1, ExamType.AYT_SAY, 50)
        )
        assertEquals(
            listOf(
                NetSummary(ExamType.TYT, latest = 60.0, best = 90.0, average = 75.0, count = 2, history = listOf(newestFirst[2], newestFirst[1])),
                NetSummary(ExamType.AYT_SAY, latest = 30.0, best = 50.0, average = 40.0, count = 2, history = listOf(newestFirst[3], newestFirst[0]))
            ),
            netSummaries(newestFirst)
        )
    }

    @Test
    fun historyHoldsTheTwelveNewestExamsOldestFirst() {
        val newestFirst = (20L downTo 1L).map { exam(it, ExamType.TYT, it.toInt()) }
        assertEquals((9L..20L).toList(), netSummaries(newestFirst).single().history.map { it.id })
    }

    @Test
    fun weeksRunMondayToSundayAcrossTheNewYear() {
        val perDay = mapOf(
            LocalDate.of(2026, 11, 8) to 100L,   // Sunday before the oldest week
            LocalDate.of(2026, 12, 27) to 2L,    // Sunday
            LocalDate.of(2026, 12, 28) to 1L,    // Monday
            LocalDate.of(2027, 1, 2) to 4L
        )
        val weeks = weeklyTotals(perDay, today = LocalDate.of(2027, 1, 2))

        assertEquals(LocalDate.of(2026, 11, 9), weeks.first().first)
        assertEquals(LocalDate.of(2026, 12, 28), weeks.last().first)
        assertEquals(listOf(0L, 0L, 0L, 0L, 0L, 0L, 2L, 5L), weeks.map { it.second })
    }
}
