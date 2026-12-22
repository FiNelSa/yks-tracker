package com.example.yks.data

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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
            solved = listOf(SolvedQuestion(day = 20000L, lesson = "AYT|Matematik", count = 45))
        )

        val decoded = BackupManager.decode(BackupManager.encode(original))
        assertEquals(original, decoded)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnsupportedVersion() {
        BackupManager.decode("""{"version":99}""")
    }
}
