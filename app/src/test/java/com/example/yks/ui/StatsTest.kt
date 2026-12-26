package com.example.yks.ui

import com.example.yks.data.ExamType
import org.junit.Assert.assertEquals
import org.junit.Test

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
                NetSummary(ExamType.TYT, latest = 60.0, best = 90.0, average = 75.0, count = 2),
                NetSummary(ExamType.AYT_SAY, latest = 30.0, best = 50.0, average = 40.0, count = 2)
            ),
            netSummaries(newestFirst)
        )
    }
}
