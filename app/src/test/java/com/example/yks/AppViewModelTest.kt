package com.example.yks

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.example.yks.data.ExamType
import com.example.yks.data.Outcome
import com.example.yks.ui.ExamState
import com.example.yks.ui.InputMode
import com.example.yks.ui.encodeExamState
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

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
}
