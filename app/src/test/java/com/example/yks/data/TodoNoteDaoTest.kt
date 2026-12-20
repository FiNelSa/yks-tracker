package com.example.yks.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class TodoNoteDaoTest {
    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun notesCanBeCreatedEditedCompletedAndDeleted() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, AppDb::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val id = db.dao().insertTodoNote(TodoNote(header = "Study plan", body = "Read chapter 1"))
            val saved = db.dao().todoNotes().single()
            assertEquals(id, saved.id)
            assertFalse(saved.done)

            db.dao().updateTodoNote(saved.copy(header = "Updated plan", body = "Review chapter 2"))
            db.dao().setTodoNoteDone(id, true)
            val updated = db.dao().todoNotes().single()
            assertEquals("Updated plan", updated.header)
            assertEquals("Review chapter 2", updated.body)
            assertTrue(updated.done)

            db.dao().deleteTodoNote(updated)
            assertTrue(db.dao().todoNotes().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun migrationAddsNotesAndPreservesExistingExams() = runBlocking {
        val name = "todo-migration.db"
        context.deleteDatabase(name)
        val oldDb = object : SQLiteOpenHelper(context, name, null, 3) {
            override fun onCreate(db: SQLiteDatabase) {
                db.execSQL("CREATE TABLE `Exam` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `type` TEXT NOT NULL, `date` INTEGER NOT NULL, `label` TEXT NOT NULL)")
                db.execSQL("CREATE TABLE `QuestionResult` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `examId` INTEGER NOT NULL, `sectionId` TEXT NOT NULL, `number` INTEGER NOT NULL, `outcome` TEXT NOT NULL, `review` TEXT NOT NULL, `topicId` TEXT, `reason` TEXT)")
                db.execSQL("CREATE INDEX `index_QuestionResult_examId` ON `QuestionResult` (`examId`)")
                db.execSQL("CREATE TABLE `TopicProgress` (`topicId` TEXT NOT NULL, `done` INTEGER NOT NULL, PRIMARY KEY(`topicId`))")
                db.execSQL("CREATE TABLE `StudySession` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `startMs` INTEGER NOT NULL, `endMs` INTEGER NOT NULL)")
                db.execSQL("INSERT INTO `Exam` (`id`, `type`, `date`, `label`) VALUES (1, 'TYT', 1000, 'Saved exam')")
            }

            override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        oldDb.writableDatabase
        oldDb.close()

        val db = Room.databaseBuilder(context, AppDb::class.java, name)
            .addMigrations(MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
            .allowMainThreadQueries()
            .build()
        try {
            assertEquals("Saved exam", db.dao().examSectionStats().single().label)
            assertTrue(db.dao().todoNotes().isEmpty())
        } finally {
            db.close()
            context.deleteDatabase(name)
        }
    }
}
