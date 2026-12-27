package com.example.yks.ui

import com.example.yks.data.LoggedRow
import com.example.yks.data.Outcome
import com.example.yks.data.Review
import com.example.yks.data.Section
import com.example.yks.data.Topic
import com.example.yks.data.lessonSection
import org.junit.Assert.assertEquals
import org.junit.Test

class MistakesTest {
    private fun row(id: Long, lesson: String) = LoggedRow(id, "Mock", 0, lesson, id.toInt(), Outcome.WRONG, Review.LOGGED)

    @Test
    fun lessonsAreCountedWithTheMostMistakesFirst() {
        val rows = listOf(row(1, "phy"), row(2, "math"), row(3, "math"), row(4, "chem"), row(5, "math"), row(6, "chem"))
        assertEquals(listOf("math" to 3, "chem" to 2, "phy" to 1), lessonCounts(rows))
    }

    @Test
    fun wrongAndBlankQuestionsAreCountedPerTopicAlsoAfterTheyAreLearned() {
        val rows = listOf(
            row(1, "math").copy(topicId = "math:Sets"),
            row(2, "math").copy(topicId = "math:Sets", review = Review.LEARNED),
            row(3, "math").copy(topicId = "math:Sets", outcome = Outcome.BLANK),
            row(4, "phy").copy(topicId = "phy:Optics"),
            row(5, "phy")
        )
        assertEquals(mapOf("math:Sets" to MistakeCount(2, 1), "phy:Optics" to MistakeCount(1, 0)), topicMistakes(rows))
    }

    @Test
    fun aLessonListsItsTopicsWithTheMostMistakesFirst() {
        val section = Section("math", "Math", 40, listOf(Topic("a", "Sets"), Topic("b", "Numbers"), Topic("c", "Logic")))
        val counts = mapOf("b" to MistakeCount(3, 0), "a" to MistakeCount(1, 1), "other" to MistakeCount(9, 0))
        assertEquals(listOf("Numbers" to MistakeCount(3, 0), "Sets" to MistakeCount(1, 1)), section.mistakes(counts))
        assertEquals(MistakeCount(4, 1), section.mistakeTotal(counts))
    }

    @Test
    fun everyLessonOfTheQuestionCounterBelongsToASubject() {
        assertEquals("tr", lessonSection("TYT|Türkçe"))
        assertEquals("bio", lessonSection("TYT|Biyoloji"))
        assertEquals("amath", lessonSection("AYT|Matematik"))
        assertEquals("abio", lessonSection("AYT|Biyoloji"))
        assertEquals(null, lessonSection("PARAGRAPH"))
    }
}
