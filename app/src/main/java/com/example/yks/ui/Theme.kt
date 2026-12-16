package com.example.yks.ui
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import kotlinx.coroutines.delay
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The whole palette comes from one hue (0..360) plus a dark switch, so Settings can offer any colour. */
class Look(val hue: Float, val dark: Boolean) {
    val accent = Color.hsv(hue, if (dark) 0.55f else 0.75f, if (dark) 1f else 0.80f)
    val accent2 = Color.hsv((hue + 60f) % 360f, 0.6f, 0.95f)
    val bgTop = Color.hsv(hue, if (dark) 0.55f else 0.16f, if (dark) 0.17f else 1f)
    val bgBottom = Color.hsv((hue + 40f) % 360f, if (dark) 0.5f else 0.30f, if (dark) 0.09f else 0.92f)
    val glassHi = Color.White.copy(alpha = if (dark) 0.15f else 0.72f)
    val glassLo = Color.White.copy(alpha = if (dark) 0.05f else 0.36f)
    val edge = Color.White.copy(alpha = if (dark) 0.30f else 0.95f)
    val text = if (dark) Color(0xFFF2F2F7) else Color(0xFF1B1B20)
    val solid = if (dark) Color.hsv(hue, 0.35f, 0.20f) else Color.White
}
val LocalLook = compositionLocalOf { Look(210f, false) }
/** True on tablets / wide windows (>= 600dp): screens switch to side-by-side layouts. */
val LocalWide = compositionLocalOf { false }

@Composable
fun AppTheme(hue: Float, dark: Boolean, lang: Lang, content: @Composable () -> Unit) {
    val look = remember(hue, dark) { Look(hue, dark) }
    val scheme = if (dark) darkColorScheme(primary = look.accent, onPrimary = Color.Black, background = Color.Transparent,
        surface = Color.Transparent, onSurface = look.text, onBackground = look.text)
    else lightColorScheme(primary = look.accent, onPrimary = Color.White, background = Color.Transparent,
        surface = Color.Transparent, onSurface = look.text, onBackground = look.text)
    val backgroundBrush = remember(look) { Brush.verticalGradient(listOf(look.bgTop, look.bgBottom)) }
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalLook provides look, LocalContentColor provides look.text, LocalLang provides lang) {
            Box(Modifier.fillMaxSize()
                .background(backgroundBrush)
                .drawWithCache {
                    val r = size.width * 0.8f
                    val c1 = Offset(size.width * 0.9f, size.height * 0.12f)
                    val c2 = Offset(size.width * 0.1f, size.height * 0.85f)
                    val glow1 = Brush.radialGradient(listOf(look.accent.copy(alpha = 0.35f), Color.Transparent), c1, r)
                    val glow2 = Brush.radialGradient(listOf(look.accent2.copy(alpha = 0.30f), Color.Transparent), c2, r)
                    onDrawBehind {
                        drawCircle(glow1, r, c1)
                        drawCircle(glow2, r, c2)
                    }
                }) { content() }
        }
    }
}

/** Frosted-glass surface: translucent gradient + bright rim. Springs down a little while pressed. */
@Composable
fun Glass(modifier: Modifier = Modifier, radius: Dp = 24.dp, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val look = LocalLook.current
    val shape = RoundedCornerShape(radius)
    val fillBrush = remember(look) { Brush.linearGradient(listOf(look.glassHi, look.glassLo)) }
    val edgeBrush = remember(look) { Brush.linearGradient(listOf(look.edge, look.edge.copy(alpha = 0.08f))) }
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val sc by animateFloatAsState(if (pressed) 0.97f else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "press")
    Column(modifier.graphicsLayer { scaleX = sc; scaleY = sc }.clip(shape)
        .background(fillBrush)
        .border(1.dp, edgeBrush, shape)
        .then(if (onClick != null) Modifier.clickable(interactionSource = src, indication = null, onClick = onClick) else Modifier),
        content = content)
}

/** Fade + rise on first show; index staggers a list (capped so long lists don't lag). */
@Composable
fun Modifier.appear(index: Int = 0): Modifier {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(index.coerceAtMost(8) * 45L); shown = true }
    val a by animateFloatAsState(if (shown) 1f else 0f, tween(380, easing = FastOutSlowInEasing), label = "appear")
    return this.graphicsLayer { alpha = a; translationY = (1f - a) * 48f }
}

/** Number that counts up from 0 when it appears and re-animates when the value changes. */
@Composable
fun CountUp(value: Double, prefix: String = "", style: TextStyle = MaterialTheme.typography.displaySmall) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(value) { a.animateTo(value.toFloat(), tween(900, easing = FastOutSlowInEasing)) }
    Text(prefix + "%.2f".format(a.value), style = style)
}

/** Progress bar that fills smoothly. */
@Composable
fun AnimBar(progress: Float, modifier: Modifier = Modifier) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(progress) { a.animateTo(progress, tween(700, easing = FastOutSlowInEasing)) }
    LinearProgressIndicator({ a.value.coerceIn(0f, 1f) }, modifier)
}

/** YouTube-style placeholder: a soft grey fill with a light sweep moving across it. */
@Composable
fun Modifier.shimmer(): Modifier {
    val look = LocalLook.current
    val t = rememberInfiniteTransition(label = "shimmer")
    val x by t.animateFloat(-400f, 1200f, infiniteRepeatable(tween(1300, easing = LinearEasing)), label = "x")
    val base = look.text.copy(alpha = if (look.dark) 0.10f else 0.08f)
    val hi = look.text.copy(alpha = if (look.dark) 0.22f else 0.16f)
    return this.background(Brush.linearGradient(listOf(base, hi, base), start = Offset(x, 0f), end = Offset(x + 400f, 200f)))
}

@Composable
fun SkeletonBlock(modifier: Modifier, radius: Dp = 12.dp) = Box(modifier.clip(RoundedCornerShape(radius)).shimmer())

/** Placeholder shaped like the Stats screen. */
@Composable
fun StatsSkeleton() {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SkeletonBlock(Modifier.fillMaxWidth().height(130.dp), 24.dp)
        SkeletonBlock(Modifier.fillMaxWidth(0.6f).height(18.dp))
        repeat(4) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                SkeletonBlock(Modifier.width(130.dp).height(14.dp)); SkeletonBlock(Modifier.width(70.dp).height(14.dp))
            }
        }
        SkeletonBlock(Modifier.width(80.dp).height(18.dp))
        repeat(3) { SkeletonBlock(Modifier.fillMaxWidth().height(64.dp), 24.dp) }
    }
}

/** Placeholder for any list of cards (Topics, Logged questions). */
@Composable
fun ListSkeleton(count: Int = 7, rowHeight: Dp = 64.dp) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SkeletonBlock(Modifier.width(60.dp).height(18.dp))
        repeat(count) { SkeletonBlock(Modifier.fillMaxWidth().height(rowHeight), 24.dp) }
    }
}
