package com.example.yks

import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.example.yks.data.ExamType
import com.example.yks.data.Outcome
import com.example.yks.data.QuestionPhotos
import com.example.yks.data.QuestionResult
import com.example.yks.data.Review
import com.example.yks.ui.ExamState
import com.example.yks.ui.InputMode
import com.example.yks.ui.Slot
import com.example.yks.ui.encodeExamState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class AppViewModelTest {
    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("yks", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun restoresInProgressExamFromPrefs() {
        val saved = ExamState(InputMode.SWIPE, 6).apply {
            mode = InputMode.OPTIC
            answers[1] = Outcome.WRONG
            examType = ExamType.AYT_SAY
            name = "mid-exam"
        }
        app.getSharedPreferences("yks", Context.MODE_PRIVATE).edit()
            .putString("mode", InputMode.OPTIC.name)
            .putString("examState", encodeExamState(saved))
            .commit()

        val vm = AppViewModel(app)

        assertEquals(Outcome.WRONG, vm.exam.answers[1])
        assertEquals(InputMode.OPTIC, vm.exam.mode)
        assertEquals(ExamType.AYT_SAY, vm.exam.examType)
        assertEquals("mid-exam", vm.exam.name)
    }

    @Test
    fun changesToExamAreWrittenBackToPrefs() {
        val vm = AppViewModel(app)
        vm.exam.name = "live"
        vm.exam.examType = ExamType.AYT_SAY
        vm.exam.answers[0] = Outcome.CORRECT
        androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
        shadowOf(Looper.getMainLooper()).idle()

        val restored = ExamState(InputMode.SWIPE, 6)
        com.example.yks.ui.decodeExamState(
            app.getSharedPreferences("yks", Context.MODE_PRIVATE).getString("examState", null),
            restored
        )
        assertEquals("live", restored.name)
        assertEquals(ExamType.AYT_SAY, restored.examType)
        assertEquals(Outcome.CORRECT, restored.answers[0])
    }

    @Test
    fun switchingExamTypeAsksBeforeErasingAnswers() {
        val vm = AppViewModel(app)
        vm.exam.answers[0] = Outcome.CORRECT

        vm.changeExamType(ExamType.AYT_SAY)
        assertEquals(ExamType.TYT, vm.exam.examType)
        assertEquals(Outcome.CORRECT, vm.exam.answers[0])
        assertEquals(ExamType.AYT_SAY, vm.pendingExamType)

        vm.confirmExamType()
        assertEquals(ExamType.AYT_SAY, vm.exam.examType)
        assertEquals(List(80) { null }, vm.exam.answers.toList())
        assertNull(vm.pendingExamType)
    }

    @Test
    fun switchingExamTypeWithNothingAnsweredNeedsNoConfirmation() {
        val vm = AppViewModel(app)
        vm.changeExamType(ExamType.AYT_SAY)
        assertEquals(ExamType.AYT_SAY, vm.exam.examType)
        assertNull(vm.pendingExamType)
    }

    @Test
    fun savedExamsKeepTheirType() {
        val vm = AppViewModel(app)
        vm.saveExam("AYT mock", ExamType.AYT_SAY, listOf(loggedQuestion("amath", null)))
        waitUntil { vm.exams.isNotEmpty() }
        assertEquals(ExamType.AYT_SAY, vm.exams.single().type)
    }

    @Test
    fun importRestoresPhotosAndSettingsButOnlyAfterConfirming() {
        val vm = AppViewModel(app)
        val backedUp = photo("q_backed_up.jpg")
        vm.saveExam("Backed up", ExamType.TYT, listOf(loggedQuestion("math", backedUp)))
        waitUntil { vm.loggedRows.size == 1 }
        vm.updateDailyQuestionGoal(250)
        val file = Uri.fromFile(File(app.cacheDir, "backup.zip"))
        vm.exportBackup(file)
        waitUntil { vm.backupStatus != null }
        assertEquals("Backup saved.", vm.backupStatus)

        vm.deleteExam(vm.exams.single())
        waitUntil { vm.exams.isEmpty() && !backedUp.exists() }
        val newer = photo("q_newer.jpg")
        vm.saveExam("Newer", ExamType.TYT, listOf(loggedQuestion("math", newer)))
        waitUntil { vm.loggedRows.size == 1 }
        vm.updateDailyQuestionGoal(100)
        val inProgress = photo("q_in_progress.jpg")
        vm.exam.photos[0] = inProgress.absolutePath

        vm.importBackup(file)
        waitUntil { vm.pendingImport != null }
        assertEquals("Newer", vm.exams.single().label)
        assertEquals(100, vm.dailyQuestionGoal)

        vm.confirmImport()
        waitUntil { vm.backupStatus == "Backup restored." && vm.loggedRows.singleOrNull()?.label == "Backed up" }
        assertEquals(backedUp.absolutePath, vm.loggedRows.single().photoPath)
        assertEquals("q_backed_up.jpg", backedUp.readText())
        assertEquals(250, vm.dailyQuestionGoal)
        assertFalse("photo of a replaced exam", newer.exists())
        assertTrue("photo of the exam being entered", inProgress.exists())
    }

    @Test
    fun savedExamCanBeRenamedAndMovedToAnotherDayWhileOpen() {
        val vm = AppViewModel(app)
        vm.saveExam("Tpyo", ExamType.TYT, listOf(loggedQuestion("math", null)))
        waitUntil { vm.exams.isNotEmpty() }
        vm.openExam(vm.exams.single())
        val time = Instant.ofEpochMilli(vm.exams.single().date).atZone(ZoneId.systemDefault()).toLocalTime()

        vm.updateExam(vm.exams.single(), "Typo", LocalDate.of(2026, 12, 1))
        waitUntil { vm.exams.single().label == "Typo" }

        assertEquals(LocalDate.of(2026, 12, 1).atTime(time), Instant.ofEpochMilli(vm.exams.single().date).atZone(ZoneId.systemDefault()).toLocalDateTime())
        assertEquals("the exam stays open", "Typo", vm.title)
    }

    @Test
    fun mistakesMoveBetweenToReviewSkippedAndLearnedWithoutLosingTheirPhoto() {
        val vm = AppViewModel(app)
        val photo = photo("q_learned.jpg")
        val skipped = Slot("math", "math", 2) to QuestionResult(examId = 0, sectionId = "math", number = 2, outcome = Outcome.BLANK, review = Review.SKIPPED)
        vm.saveExam("Mock", ExamType.TYT, listOf(loggedQuestion("math", photo), skipped))
        waitUntil { vm.mistakes.size == 2 }
        assertEquals(listOf(1), vm.loggedRows.map { it.number })

        vm.setReview(vm.mistakes.first { it.review == Review.SKIPPED }, Review.LOGGED)
        waitUntil { vm.loggedRows.size == 2 }

        vm.setReview(vm.mistakes.first { it.number == 1 }, Review.LEARNED)
        waitUntil { vm.loggedRows.map { it.number } == listOf(2) }
        val learned = vm.mistakes.single { it.review == Review.LEARNED }
        assertEquals(photo.absolutePath, learned.photoPath)
        assertTrue(photo.exists())
    }

    private fun photo(name: String) = File(QuestionPhotos.dir(app), name).apply { writeText(name) }

    private fun loggedQuestion(sectionId: String, photo: File?) = Slot(sectionId, sectionId, 1) to QuestionResult(
        examId = 0, sectionId = sectionId, number = 1, outcome = Outcome.WRONG, review = Review.LOGGED, photoPath = photo?.absolutePath
    )

    /** The view model works on background threads and reports back on the main looper. */
    private fun waitUntil(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 10_000
        while (!condition()) {
            if (System.currentTimeMillis() > deadline) throw AssertionError("Timed out")
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
    }
}
