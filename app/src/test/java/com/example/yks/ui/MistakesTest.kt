package com.example.yks.ui

import com.example.yks.data.LoggedRow
import com.example.yks.data.Outcome
import com.example.yks.data.Review
import org.junit.Assert.assertEquals
import org.junit.Test

class MistakesTest {
    private fun row(id: Long, lesson: String) = LoggedRow(id, "Mock", 0, lesson, id.toInt(), Outcome.WRONG, Review.LOGGED)

    @Test
    fun lessonsAreCountedWithTheMostMistakesFirst() {
        val rows = listOf(row(1, "phy"), row(2, "math"), row(3, "math"), row(4, "chem"), row(5, "math"), row(6, "chem"))
        assertEquals(listOf("math" to 3, "chem" to 2, "phy" to 1), lessonCounts(rows))
    }
}
