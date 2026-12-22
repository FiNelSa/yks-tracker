package com.example.yks.ui

import com.example.yks.data.SolvedQuestion
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class QuestionsTest {
    @Test
    fun totalsAndDailyBreakdownIgnoreZeroRows() {
        val d1 = LocalDate.of(2026, 12, 18); val d2 = d1.plusDays(1)
        val rows = listOf(
            SolvedQuestion(d1.toEpochDay(), "TYT|Türkçe", 20),
            SolvedQuestion(d1.toEpochDay(), "PARAGRAPH", 10),
            SolvedQuestion(d2.toEpochDay(), "TYT|Türkçe", 15),
            SolvedQuestion(d2.toEpochDay(), "TYT|Matematik", 0)
        )
        assertEquals(mapOf("TYT|Türkçe" to 35, "PARAGRAPH" to 10), solvedTotals(rows))
        assertEquals(
            mapOf(d1 to mapOf("TYT|Türkçe" to 20, "PARAGRAPH" to 10), d2 to mapOf("TYT|Türkçe" to 15)),
            solvedPerDay(rows)
        )
    }
}
