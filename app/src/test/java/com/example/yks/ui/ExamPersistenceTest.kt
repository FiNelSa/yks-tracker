package com.example.yks.ui

import com.example.yks.data.ExamType
import com.example.yks.data.Outcome
import com.example.yks.data.Review
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class ExamPersistenceTest {
    private fun state() = ExamState(InputMode.SWIPE, 6)

    @Test
    fun roundTripsEveryField() {
        val st = state()
        st.answers[0] = Outcome.CORRECT
        st.answers[2] = Outcome.WRONG
        st.answers[5] = Outcome.BLANK
        st.reviews[2] = Review.LOGGED
        st.reviews[5] = Review.SKIPPED
        st.reviewed += listOf(5, 2)
        st.confirmed = true
        st.name = "TYT mock 3"
        st.mode = InputMode.OPTIC
        st.examType = ExamType.AYT_SAY
        st.photos[2] = "/photos/q2.jpg"

        val restored = state()
        decodeExamState(encodeExamState(st), restored)

        assertEquals(st.answers.toList(), restored.answers.toList())
        assertEquals(st.reviews.toMap(), restored.reviews.toMap())
        assertEquals(listOf(5, 2), restored.reviewed.toList())
        assertTrue(restored.confirmed)
        assertEquals("TYT mock 3", restored.name)
        assertEquals(InputMode.OPTIC, restored.mode)
        assertEquals(ExamType.AYT_SAY, restored.examType)
        assertEquals(mapOf(2 to "/photos/q2.jpg"), restored.photos.toMap())
    }

    @Test
    fun unknownOrStalePhotoIndicesAreDroppedOnDecode() {
        val st = state()
        decodeExamState("""{"photos":{"1":"/photos/ok.jpg","99":"/photos/stale.jpg","x":"/photos/bad.jpg"}}""", st)

        assertEquals(mapOf(1 to "/photos/ok.jpg"), st.photos.toMap())
    }

    @Test
    fun examHalfEnteredInAnOlderVersionKeepsItsReviews() {
        val st = state()
        decodeExamState("""{"answers":["WRONG","CORRECT","BLANK","WRONG"],"reviews":{"0":"LOGGED","2":"SKIPPED"},"ri":2}""", st)

        assertEquals(mapOf(0 to Review.LOGGED, 2 to Review.SKIPPED), st.reviews.toMap())
        assertEquals(listOf(0, 2), st.reviewed.toList())
    }

    @Test
    fun resetClearsPendingPhotos() {
        val st = state()
        st.answers[0] = Outcome.WRONG
        st.reviews[0] = Review.LOGGED
        st.photos[0] = "/photos/q0.jpg"

        st.reset()

        assertTrue(st.photos.isEmpty())
        assertTrue(st.reviews.isEmpty())
    }

    @Test
    fun corruptOrEmptyBlobLeavesStateUntouched() {
        val st = state()
        st.answers[0] = Outcome.WRONG
        st.name = "keep"

        decodeExamState("{not json", st)
        decodeExamState(null, st)
        decodeExamState("", st)

        assertEquals(Outcome.WRONG, st.answers[0])
        assertEquals("keep", st.name)
    }

    @Test
    fun unknownValuesFallBackInsteadOfCrashing() {
        val st = state()
        decodeExamState(
            """{"answers":["CORRECT","BOGUS",null],"reviews":{"1":"NOPE"},"mode":"WEIRD","examType":"XYZ","ri":99,"reviewed":[99,"x"]}""",
            st
        )

        assertEquals(Outcome.CORRECT, st.answers[0])
        assertNull(st.answers[1])
        assertTrue(st.reviews.isEmpty())
        assertEquals(InputMode.SWIPE, st.mode)
        assertEquals(ExamType.TYT, st.examType)
        assertTrue(st.reviewed.isEmpty())
    }
}
