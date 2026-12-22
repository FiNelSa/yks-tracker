package com.example.yks.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Opens a database created at each historical schema version and migrates it to the current one. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class MigrationTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private val allMigrations = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)

    @Test
    fun everyOldVersionMigratesToCurrentVersionKeepingItsData() = runBlocking {
        for (oldVersion in 1..6) {
            val name = "migration-$oldVersion.db"
            context.deleteDatabase(name)
            createLegacyDatabase(name, oldVersion)

            val db = Room.databaseBuilder(context, AppDb::class.java, name)
                .addMigrations(*allMigrations)
                .allowMainThreadQueries()
                .build()
            try {
                val dao = db.dao()
                val stats = dao.examSectionStats().single()
                assertEquals("v$oldVersion: exam label", "Saved exam", stats.label)
                assertEquals("v$oldVersion: saved question", 1, stats.correct)
                assertEquals("v$oldVersion: saved question", 1, stats.total)

                if (oldVersion >= 2) assertEquals("v$oldVersion: topic", listOf("topic-1"), dao.doneTopics())

                val sessions = dao.sessions()
                if (oldVersion >= 3) {
                    assertEquals("v$oldVersion: session", 1, sessions.size)
                    assertEquals("v$oldVersion: session lesson", if (oldVersion >= 5) "TYT|Matematik" else "", sessions.single().lesson)
                } else {
                    assertTrue("v$oldVersion: session table exists", sessions.isEmpty())
                }

                if (oldVersion >= 4) {
                    val notes = dao.todoNotes()
                    assertEquals("v$oldVersion: note", 1, notes.size)
                    assertEquals("v$oldVersion: note body", "Review chapter 2", notes.single().body)
                } else {
                    assertTrue("v$oldVersion: notes table exists", dao.todoNotes().isEmpty())
                }

                // The v6 table must exist and be writable after every migration chain.
                dao.setSolvedQuestion(SolvedQuestion(day = 1, lesson = "TYT|Matematik", count = 5))
                assertEquals("v$oldVersion: solved", 5, dao.solvedQuestions().single().count)
            } finally {
                db.close()
                context.deleteDatabase(name)
            }
        }
    }

    @Test
    fun v6LoggedQuestionsSurvivePhotoMigrationWithNoPhoto() = runBlocking {
        val name = "migration-6-photo.db"
        context.deleteDatabase(name)
        createLegacyDatabase(name, 6, withLoggedQuestion = true)

        val db = Room.databaseBuilder(context, AppDb::class.java, name)
            .addMigrations(*allMigrations)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.dao()
            val row = dao.logged().single()
            assertEquals("Saved exam", row.label)
            assertEquals("math", row.sectionId)
            assertEquals(7, row.number)
            assertNull(row.photoPath)

            dao.setQuestionPhoto(row.id, "/photos/example.jpg")
            assertEquals("/photos/example.jpg", dao.logged().single().photoPath)
        } finally {
            db.close()
            context.deleteDatabase(name)
        }
    }

    private fun createLegacyDatabase(name: String, version: Int, withLoggedQuestion: Boolean = false) {
        val helper = object : SQLiteOpenHelper(context, name, null, version) {
            override fun onCreate(db: SQLiteDatabase) {
                db.execSQL("CREATE TABLE `Exam` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `type` TEXT NOT NULL, `date` INTEGER NOT NULL, `label` TEXT NOT NULL)")
                db.execSQL("CREATE TABLE `QuestionResult` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `examId` INTEGER NOT NULL, `sectionId` TEXT NOT NULL, `number` INTEGER NOT NULL, `outcome` TEXT NOT NULL, `review` TEXT NOT NULL, `topicId` TEXT, `reason` TEXT)")
                db.execSQL("CREATE INDEX `index_QuestionResult_examId` ON `QuestionResult` (`examId`)")
                if (version >= 2) {
                    db.execSQL("CREATE TABLE `TopicProgress` (`topicId` TEXT NOT NULL, `done` INTEGER NOT NULL, PRIMARY KEY(`topicId`))")
                }
                if (version >= 5) {
                    db.execSQL("CREATE TABLE `StudySession` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `startMs` INTEGER NOT NULL, `endMs` INTEGER NOT NULL, `lesson` TEXT NOT NULL)")
                } else if (version >= 3) {
                    db.execSQL("CREATE TABLE `StudySession` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `startMs` INTEGER NOT NULL, `endMs` INTEGER NOT NULL)")
                }
                if (version >= 4) {
                    db.execSQL("CREATE TABLE `TodoNote` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `header` TEXT NOT NULL, `body` TEXT NOT NULL, `done` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
                }
                if (version >= 6) {
                    db.execSQL("CREATE TABLE `SolvedQuestion` (`day` INTEGER NOT NULL, `lesson` TEXT NOT NULL, `count` INTEGER NOT NULL, PRIMARY KEY(`day`, `lesson`))")
                }

                db.execSQL("INSERT INTO `Exam` (`id`, `type`, `date`, `label`) VALUES (1, 'TYT', 1000, 'Saved exam')")
                db.execSQL("INSERT INTO `QuestionResult` (`examId`, `sectionId`, `number`, `outcome`, `review`, `topicId`, `reason`) VALUES (1, 'math', 1, 'CORRECT', 'NONE', NULL, NULL)")
                if (withLoggedQuestion) {
                    db.execSQL("INSERT INTO `QuestionResult` (`examId`, `sectionId`, `number`, `outcome`, `review`, `topicId`, `reason`) VALUES (1, 'math', 7, 'WRONG', 'LOGGED', NULL, NULL)")
                }
                if (version >= 2) db.execSQL("INSERT INTO `TopicProgress` (`topicId`, `done`) VALUES ('topic-1', 1)")
                if (version >= 5) db.execSQL("INSERT INTO `StudySession` (`startMs`, `endMs`, `lesson`) VALUES (10, 20, 'TYT|Matematik')")
                else if (version >= 3) db.execSQL("INSERT INTO `StudySession` (`startMs`, `endMs`) VALUES (10, 20)")
                if (version >= 4) db.execSQL("INSERT INTO `TodoNote` (`header`, `body`, `done`, `createdAt`) VALUES ('Plan', 'Review chapter 2', 0, 50)")
            }

            override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        helper.writableDatabase.use { }
        helper.close()
    }
}
