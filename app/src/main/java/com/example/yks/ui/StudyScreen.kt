package com.example.yks.ui
import android.app.Activity
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val BarColor = Color(0xFF141414)
private val BarText = Color(0xFFDDDDDD)

/**
 * Distraction-free study timer: pure black, system bars hidden, only hours / minutes (+ seconds) of the running session.
 * Hours above minutes in portrait, side by side in landscape and on tablets. Pause with a tap, stop by holding.
 */
@Composable
fun StudyScreen(running: Boolean, studyStart: Long, studyBase: Long, onPause: () -> Unit, onResume: () -> Unit, onStop: () -> Unit) {
    val activity = LocalContext.current as Activity
    val view = LocalView.current
    DisposableEffect(Unit) {
        val w = activity.window
        val bars = WindowCompat.getInsetsController(w, w.decorView)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE   // swipe from an edge peeks at them
        bars.hide(WindowInsetsCompat.Type.systemBars())
        view.keepScreenOn = true
        val oldCutout = if (Build.VERSION.SDK_INT >= 28) w.attributes.layoutInDisplayCutoutMode else 0
        if (Build.VERSION.SDK_INT >= 28) w.attributes = w.attributes.apply { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }
        onDispose {
            bars.show(WindowInsetsCompat.Type.systemBars()); view.keepScreenOn = false
            if (Build.VERSION.SDK_INT >= 28) w.attributes = w.attributes.apply { layoutInDisplayCutoutMode = oldCutout }
        }
    }
    BackHandler(true) { }    // Back does nothing during a session; hold Stop to leave

    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(1000L - now % 1000L) } }
    val elapsed = studyBase + if (running) ((now - studyStart) / 1000).coerceAtLeast(0) else 0L
    val h = "%02d".format(elapsed / 3600); val m = "%02d".format(elapsed % 3600 / 60); val s = "%02d".format(elapsed % 60)

    val look = LocalLook.current
    val bg = Color.hsv(((look.hue % 360f) + 360f) % 360f, if (look.dark) 0.40f else 0.12f, 0.04f)
    val barBg = Color.hsv(((look.hue % 360f) + 360f) % 360f, 0.35f, 0.13f)
    Box(Modifier.fillMaxSize().background(bg).displayCutoutPadding().padding(16.dp)) {
        Column(Modifier.fillMaxSize()) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val paused = if (running) "" else tr("Paused")
                if (maxWidth > maxHeight) Row(Modifier.fillMaxSize(), Arrangement.spacedBy(16.dp)) {
                    FlipCard(h, Modifier.weight(1f).fillMaxHeight(), topLeft = paused)
                    FlipCard(m, Modifier.weight(1f).fillMaxHeight(), bottomRight = s)
                } else Column(Modifier.fillMaxSize(), Arrangement.spacedBy(16.dp)) {
                    FlipCard(h, Modifier.weight(1f).fillMaxWidth(), topLeft = paused)
                    FlipCard(m, Modifier.weight(1f).fillMaxWidth(), bottomRight = s)
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth().height(54.dp), Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(27.dp)).background(barBg)
                        .clickable { if (running) onPause() else onResume() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(tr(if (running) "Pause" else "Resume"), color = Color(0xFFF2F2F7))
                }
                HoldToStop(Modifier.weight(1.6f).fillMaxHeight(), barBg, onStop)
            }
        }
    }
}

/** Stop only fires after a full second of holding; the bar fills while you hold, and letting go cancels. */
@Composable
private fun HoldToStop(modifier: Modifier, barBg: Color, onStop: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    Box(modifier.clip(RoundedCornerShape(27.dp)).background(barBg).pointerInput(Unit) {
        detectTapGestures(onPress = {
            val job = scope.launch { progress.animateTo(1f, tween(1000, easing = LinearEasing)); onStop() }
            tryAwaitRelease()
            job.cancel(); scope.launch { progress.snapTo(0f) }
        })
    }, contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxHeight().fillMaxWidth().graphicsLayer {
            scaleX = progress.value
            transformOrigin = TransformOrigin(0f, 0.5f)
        }.background(Color(0xFF9E2A2B)).align(Alignment.CenterStart))
        Text(tr("Hold to stop"), color = Color(0xFFF2F2F7))
    }
}
