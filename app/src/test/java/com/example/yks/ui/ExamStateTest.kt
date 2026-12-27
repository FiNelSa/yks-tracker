package com.example.yks.ui

import com.example.yks.data.Outcome.BLANK
import com.example.yks.data.Outcome.CORRECT
import com.example.yks.data.Outcome.WRONG
import com.example.yks.data.Review
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExamStateTest {
    private fun answered() = ExamState(n = 4).apply {
        answers[0] = WRONG; answers[1] = CORRECT; answers[2] = BLANK; answers[3] = WRONG
    }

    @Test
    fun reviewGoesThroughWrongAndBlankQuestionsInOrder() {
        val st = answered()
        assertEquals(listOf(0, 2, 3), st.toReview())
        assertEquals(0, st.nextToReview())
        st.review(0, Review.LOGGED); st.review(2, Review.SKIPPED); st.review(3, Review.LOGGED)
        assertNull(st.nextToReview())
    }

    @Test
    fun undoReopensTheQuestionReviewedLastAndHandsBackItsPhoto() {
        val st = answered()
        st.review(0, Review.LOGGED); st.photos[0] = "/q0.jpg"
        st.review(2, Review.SKIPPED)

        assertNull(st.undoReview())
        assertEquals(2, st.nextToReview())
        assertEquals("/q0.jpg", st.undoReview())
        assertEquals(0, st.nextToReview())
        assertTrue(st.photos.isEmpty())
        assertNull("nothing left to undo", st.undoReview())
    }

    @Test
    fun undoForgetsTheTopicPickedForTheQuestion() {
        val st = answered()
        st.review(0, Review.LOGGED); st.topicIds[0] = "math:Sets"; st.reasons[0] = "Careless error"
        st.undoReview()
        assertTrue(st.topicIds.isEmpty())
        assertTrue(st.reasons.isEmpty())
    }

    @Test
    fun editingAnswersKeepsReviewsExceptForQuestionsThatAreNowCorrect() {
        val st = answered()
        st.review(0, Review.LOGGED); st.photos[0] = "/q0.jpg"
        st.review(2, Review.LOGGED); st.photos[2] = "/q2.jpg"
        st.editing = true
        st.answers[0] = CORRECT
        st.answers[1] = WRONG

        assertEquals(listOf("/q0.jpg"), st.finishAnswers())

        assertFalse(st.editing)
        assertEquals(mapOf(2 to Review.LOGGED), st.reviews.toMap())
        assertEquals(mapOf(2 to "/q2.jpg"), st.photos.toMap())
        assertEquals("the question that became wrong is asked next", 1, st.nextToReview())
    }

    @Test
    fun fillingTheRestNeverOverwritesAnAnswer() {
        val st = ExamState(n = 4).apply { answers[1] = WRONG }
        st.fillEmpty(listOf(0, 1, 2), CORRECT)
        assertEquals(listOf(CORRECT, WRONG, CORRECT, null), st.answers.toList())
    }

    @Test
    fun startingOverLeavesEditMode() {
        val st = answered().apply { editing = true; review(0, Review.LOGGED) }
        st.reset()
        assertFalse(st.editing)
        assertTrue(st.reviewed.isEmpty())
    }
}
