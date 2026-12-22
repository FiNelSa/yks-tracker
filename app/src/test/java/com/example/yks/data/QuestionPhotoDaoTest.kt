package com.example.yks.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class QuestionPhotoDaoTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun loggedQuestionPhotosCanBeReadUpdatedAndClearedAndUnlogClearsThem() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, AppDb::class.java).allowMainThreadQueries().build()
        try {
            val dao = db.dao()
            val exam = dao.insertExam(Exam(type = "TYT", date = 100, label = "Mock"))
            dao.insertResults(listOf(
                QuestionResult(examId = exam, sectionId = "math", number = 1, outcome = Outcome.WRONG, review = Review.LOGGED, photoPath = "/photos/a.jpg"),
                QuestionResult(examId = exam, sectionId = "math", number = 2, outcome = Outcome.WRONG, review = Review.LOGGED),
                QuestionResult(examId = exam, sectionId = "math", number = 3, outcome = Outcome.WRONG, review = Review.LOGGED, photoPath = "/photos/c.jpg"),
                QuestionResult(examId = exam, sectionId = "math", number = 4, outcome = Outcome.CORRECT, review = Review.NONE)
            ))

            val rows = dao.logged()
            assertEquals(listOf("/photos/a.jpg", null, "/photos/c.jpg"), rows.map { it.photoPath })
            assertEquals(listOf("/photos/a.jpg", "/photos/c.jpg"), dao.photoPathsForExam(exam).sorted())

            val first = rows.first { it.number == 1 }
            dao.setQuestionPhoto(first.id, "/photos/new.jpg")
            assertEquals("/photos/new.jpg", dao.logged().first { it.id == first.id }.photoPath)

            dao.unlog(first.id)
            assertNull(dao.logged().firstOrNull { it.id == first.id })
            assertEquals(listOf("/photos/c.jpg"), dao.photoPathsForExam(exam))

            val second = rows.first { it.number == 2 }
            dao.setQuestionPhoto(second.id, "/photos/b.jpg")
            dao.unlog(second.id)
            assertEquals(listOf("/photos/c.jpg"), dao.photoPathsForExam(exam))
        } finally {
            db.close()
        }
    }
}
