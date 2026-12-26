package com.example.yks.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class BackupManagerTest {
    @Test
    fun roundTripsFullPayload() {
        val original = BackupPayload(
            version = BACKUP_VERSION,
            exportedAt = 1_700_000_000_000L,
            exams = listOf(Exam(id = 1L, type = "AYT_SAY", date = 1_700_000_000_000L, label = "AYT 1")),
            results = listOf(
                QuestionResult(
                    id = 10L,
                    examId = 1L,
                    sectionId = "amath",
                    number = 5,
                    outcome = Outcome.WRONG,
                    review = Review.LOGGED,
                    topicId = "amath:Derivatives",
                    reason = "Careless error",
                    photoPath = "/photos/a.jpg"
                )
            ),
            topics = listOf(TopicProgress("amath:Derivatives", true)),
            sessions = listOf(StudySession(id = 2L, startMs = 1000L, endMs = 61000L, lesson = "AYT|Matematik")),
            notes = listOf(TodoNote(id = 3L, header = "Review", body = "Check chain rule", done = true, createdAt = 500L)),
            solved = listOf(SolvedQuestion(day = 20000L, lesson = "AYT|Matematik", count = 45)),
            settings = BackupSettings(
                hue = 344f, bgHue = 16f, bgTint = 0.42f, glassOpacity = 0.3f, dark = true, lang = "TR", cur = "classic",
                clock24 = true, mode = "OPTIC", dailyQuestionGoal = 250, dailyStudyMinutesGoal = 300, yksDateEpochDay = 20989L
            )
        )

        val decoded = BackupManager.decode(BackupManager.encode(original))
        assertEquals(original, decoded)
    }

    private val empty = BackupPayload(
        exams = emptyList(), results = emptyList(), topics = emptyList(),
        sessions = emptyList(), notes = emptyList(), solved = emptyList()
    )

    @Test
    fun backupFileCarriesThePhotos() {
        val photo = File.createTempFile("photo", ".jpg").apply { writeText("photo bytes") }
        val out = ByteArrayOutputStream()
        BackupManager.write(out, empty, listOf(photo))

        val photos = mutableMapOf<String, String>()
        val decoded = BackupManager.read(out.toByteArray().inputStream()) { name, content ->
            photos[name] = content.readBytes().decodeToString()
        }

        assertEquals(empty, decoded)
        assertEquals(mapOf(photo.name to "photo bytes"), photos)
    }

    @Test
    fun version1JsonBackupsAreStillReadable() {
        val v1 = """{"version":1,"exportedAt":5,"exams":[{"id":1,"type":"TYT","date":2,"label":"Old"}]}"""
        val decoded = BackupManager.read(v1.byteInputStream())
        assertEquals("Old", decoded.exams.single().label)
        assertNull(decoded.settings)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsZipWithoutBackupData() {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { it.putNextEntry(ZipEntry("holiday.jpg")) }
        BackupManager.read(out.toByteArray().inputStream())
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnsupportedVersion() {
        BackupManager.decode("""{"version":99}""")
    }
}
