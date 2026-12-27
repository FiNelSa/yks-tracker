package com.example.yks.ui

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.yks.data.Outcome
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class ExamFlowTest {
    private val tyt = slots("tr" to 40, "hist" to 20, "math" to 40, "phy" to 20)
    private val ayt = slots("amath" to 40, "aphy" to 40)
    private fun slots(vararg lessons: Pair<String, Int>) = lessons.flatMap { (id, n) -> (1..n).map { Slot(id, id, it) } }

    /** Compose hands a crash to the thread's handler, which would close the app. */
    private var crash: Throwable? = null
    private fun drawFrames() {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
        crash?.let { throw AssertionError("The app would have closed", it) }
    }

    @Before
    fun catchCrashes() = Thread.currentThread().setUncaughtExceptionHandler { _, e -> crash = e }

    @After
    fun restoreHandler() { Thread.currentThread().uncaughtExceptionHandler = null }

    /** Shows the optic form with each of the [sheets] in turn, the way switching the exam type does. */
    private fun switchThrough(vararg sheets: List<Slot>) {
        val st = ExamState(InputMode.OPTIC, sheets[0].size)
        var shown by mutableStateOf(sheets[0])
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent { ExamFlow(shown, st) { _, _, _ -> } }
        drawFrames()
        for (sheet in sheets.drop(1)) {
            st.answers[0] = Outcome.CORRECT
            shown = sheet
            st.resize(sheet.size)
            drawFrames()
        }
    }

    @Test
    fun switchingTheExamTypeKeepsTheOpticFormOpen() = switchThrough(ayt, tyt, ayt, tyt)

    @Test
    fun questionsOnScreenMayBePastTheEndOfTheNewSheet() = switchThrough(tyt, slots("amath" to 1), tyt)
}
