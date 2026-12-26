package com.example.yks.ui
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val CardColor = Color(0xFF141414)
private val DigitColor = Color(0xFFDDDDDD)
private val LabelColor = Color(0xFF9A9A9A)

private object TopHalf : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rectangle(Rect(0f, 0f, size.width, size.height / 2f))
}
private object BottomHalf : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rectangle(Rect(0f, size.height / 2f, size.width, size.height))
}

private class Face(val digitSp: TextUnit, val labelSp: TextUnit, val topLeft: String, val topRight: String, val bottomLeft: String, val bottomRight: String)

@Composable
private fun CardFace(value: String, f: Face) {
    val look = LocalLook.current
    val hueNorm = ((look.hue % 360f) + 360f) % 360f
    val cardTint = Color.hsv(hueNorm, if (look.bgTint < 0.12f) 0.08f else 0.36f, if (look.dark) 0.11f else 0.14f)
    val digitTint = Color.hsv(hueNorm, if (look.bgTint < 0.12f) 0.03f else 0.08f, 0.96f)
    val labelTint = look.accent.copy(alpha = 0.80f)
    Box(Modifier.fillMaxSize().background(cardTint)) {
        Text(value, Modifier.align(Alignment.Center), color = digitTint, fontSize = f.digitSp, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
        val pad = 18.dp
        Text(f.topLeft, Modifier.align(Alignment.TopStart).padding(pad), color = labelTint, fontSize = f.labelSp)
        Text(f.topRight, Modifier.align(Alignment.TopEnd).padding(pad), color = labelTint, fontSize = f.labelSp)
        Text(f.bottomLeft, Modifier.align(Alignment.BottomStart).padding(pad), color = labelTint, fontSize = f.labelSp)
        Text(f.bottomRight, Modifier.align(Alignment.BottomEnd).padding(pad), color = digitTint, fontSize = f.labelSp * 1.15f)
    }
}

/** One split-flap card: when [value] changes the old number folds down and the new one drops into place. */
@Composable
fun FlipCard(value: String, modifier: Modifier = Modifier, topLeft: String = "", topRight: String = "", bottomLeft: String = "", bottomRight: String = "") {
    var old by remember { mutableStateOf(value) }
    var new by remember { mutableStateOf(value) }
    val p = remember { Animatable(1f) }
    LaunchedEffect(value) {
        if (value != new) { new = value; p.snapTo(0f); p.animateTo(1f, tween(650, easing = LinearEasing)); old = value }
    }
    BoxWithConstraints(modifier.clip(RoundedCornerShape(24.dp))) {
        val d = LocalDensity.current
        val base = minOf(maxWidth, maxHeight)
        val f = remember(maxWidth, maxHeight, topLeft, topRight, bottomLeft, bottomRight, d.density, d.fontScale) {
            Face(with(d) { minOf(maxWidth * 0.55f, maxHeight * 0.68f).toSp() }, with(d) { (base * 0.075f).toSp() }, topLeft, topRight, bottomLeft, bottomRight)
        }
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().clip(TopHalf)) { CardFace(new, f) }       // new number, top half
            Box(Modifier.fillMaxSize().clip(BottomHalf)) { CardFace(old, f) }    // old number, bottom half
            Box(Modifier.fillMaxSize().graphicsLayer {
                val progress = p.value
                alpha = if (progress < 0.5f) 1f else 0f
                rotationX = -180f * progress
                cameraDistance = 14f * density
            }.clip(TopHalf)) { CardFace(old, f) }
            Box(Modifier.fillMaxSize().graphicsLayer {
                val progress = p.value
                alpha = if (progress >= 0.5f) 1f else 0f
                rotationX = 180f * (1f - progress)
                cameraDistance = 14f * density
            }.clip(BottomHalf)) { CardFace(new, f) }
            Box(Modifier.fillMaxWidth().height(1.5.dp).align(Alignment.Center).background(Color.Black))
        }
    }
}

/** Idle clock like the flip clock in your screenshot. Start studying opens the full-screen study timer. */
@Composable
fun ClockScreen(use24h: Boolean, todaySeconds: Long, daysToYks: Long = 0L, onStart: () -> Unit) {
    val locale = if (LocalLang.current == Lang.TR) Locale("tr") else Locale.ENGLISH
    val dateFormatter = remember(locale) { DateTimeFormatter.ofPattern("MMM d", locale) }
    val weekdayFormatter = remember(locale) { DateTimeFormatter.ofPattern("EEEE", locale) }
    val view = LocalView.current
    DisposableEffect(view) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(1000L - now % 1000L) } }
    val z = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault())
    val h12 = if (z.hour % 12 == 0) 12 else z.hour % 12
    BoxWithConstraints(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
        val cardW = minOf((maxWidth - 16.dp) / 2, (maxHeight - 140.dp) * 0.82f).coerceAtLeast(120.dp)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                FlipCard("%02d".format(if (use24h) z.hour else h12), Modifier.size(cardW, cardW / 0.82f),
                    topLeft = z.format(dateFormatter),
                    bottomLeft = if (use24h) "" else if (z.hour < 12) "AM" else "PM")
                FlipCard("%02d".format(z.minute), Modifier.size(cardW, cardW / 0.82f),
                    topRight = z.format(weekdayFormatter), bottomRight = "%02d".format(z.second))
            }
            Spacer(Modifier.height(20.dp))
            Button(onStart, Modifier.height(52.dp), shape = RoundedCornerShape(50)) { Text(tr("Start studying")) }
            Spacer(Modifier.height(8.dp))
            Text("${tr("Today")}: ${durText(todaySeconds)}", style = MaterialTheme.typography.bodyMedium)
            if (daysToYks > 0L) {
                Text("${tr("YKS countdown")}: $daysToYks ${tr("days left")}", style = MaterialTheme.typography.bodySmall, color = LocalLook.current.label2)
            }
        }
    }
}

/** Menu icon for the Clock tab (the core icon set has no clock). */
val ClockIcon: ImageVector by lazy {
    ImageVector.Builder("Clock", 24.dp, 24.dp, 24f, 24f).path(
        stroke = SolidColor(Color.Black), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round
    ) {
        moveTo(12f, 3f); arcTo(9f, 9f, 0f, true, true, 12f, 21f); arcTo(9f, 9f, 0f, true, true, 12f, 3f); close()
        moveTo(12f, 7f); verticalLineTo(12f); lineTo(15.5f, 14f)
    }.build()
}
