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
class ExamTypeTest {
    @Test
    fun examTypeIsStoredAndReadBack() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        val db = Room.inMemoryDatabaseBuilder(context, AppDb::class.java).allowMainThreadQueries().build()
        try {
            val dao = db.dao()
            val ayt = dao.insertExam(Exam(type = ExamType.AYT_SAY.code, date = 1, label = "AYT mock 1"))
            val tyt = dao.insertExam(Exam(type = ExamType.TYT.code, date = 2, label = "TYT mock 1"))

            assertEquals("AYT_SAY", dao.examType(ayt))
            assertEquals("TYT", dao.examType(tyt))
            assertNull(dao.examType(999))
        } finally {
            db.close()
        }
    }
}
