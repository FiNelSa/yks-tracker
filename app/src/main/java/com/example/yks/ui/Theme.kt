package com.example.yks.ui
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import kotlinx.coroutines.delay
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.saveable.rememberSaveable

/** The whole palette comes from one hue (0..360) plus a dark switch, so Settings can offer any colour. */
@Immutable
class Look(val hue: Float, val dark: Boolean) {
    val accent = Color.hsv(hue, if (dark) 0.55f else 0.75f, if (dark) 1f else 0.80f)
    val accent2 = Color.hsv((hue + 60f) % 360f, 0.6f, 0.95f)
    val bgTop = Color.hsv(hue, if (dark) 0.55f else 0.16f, if (dark) 0.17f else 1f)
    val bgBottom = Color.hsv((hue + 40f) % 360f, if (dark) 0.5f else 0.30f, if (dark) 0.09f else 0.92f)
    val glassHi = Color.White.copy(alpha = if (dark) 0.045f else 0.20f)
    val glassLo = Color.White.copy(alpha = if (dark) 0.010f else 0.06f)
    val edge = Color.White.copy(alpha = if (dark) 0.50f else 0.95f)
    val text = if (dark) Color(0xFFF2F2F7) else Color(0xFF1B1B20)
    val solid = if (dark) Color.hsv(hue, 0.35f, 0.20f) else Color.White
}
val LocalLook = compositionLocalOf { Look(210f, false) }
/** True on tablets / wide windows (>= 600dp): screens switch to side-by-side layouts. */
val LocalWide = compositionLocalOf { false }

@Composable
fun AppTheme(hue: Float, dark: Boolean, lang: Lang, content: @Composable () -> Unit) {
    val shownHue by animateFloatAsState(hue, spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow), label = "hue")
    val look = remember(shownHue, dark) { Look(shownHue, dark) }
    val scheme = remember(look, dark) {
        if (dark) darkColorScheme(primary = look.accent, onPrimary = Color.Black, background = Color.Transparent,
            surface = Color.Transparent, onSurface = look.text, onBackground = look.text)
        else lightColorScheme(primary = look.accent, onPrimary = Color.White, background = Color.Transparent,
            surface = Color.Transparent, onSurface = look.text, onBackground = look.text)
    }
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

/**
 * Apple Liquid Glass surface: clear tinted body, lens-like inner shading, bright specular rim,
 * diagonal sheen that brightens on touch, soft drop shadow and a springy squish while pressed.
 */
@Composable
fun Glass(modifier: Modifier = Modifier, radius: Dp = 24.dp, onClick: (() -> Unit)? = null, solid: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    if (onClick == null) {
        GlassSurface(modifier, radius, solid, press = null, clickModifier = Modifier, content = content)
    } else {
        val src = remember { MutableInteractionSource() }
        val pressed by src.collectIsPressedAsState()
        val press = animateFloatAsState(if (pressed) 1f else 0f, spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMedium), label = "press")
        GlassSurface(modifier, radius, solid, press = press,
            clickModifier = Modifier.clickable(interactionSource = src, indication = null, onClick = onClick), content = content)
    }
}

@Composable
private fun GlassSurface(modifier: Modifier, radius: Dp, solid: Boolean, press: State<Float>?, clickModifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val look = LocalLook.current
    val dark = look.dark
    val shape = remember(radius) { RoundedCornerShape(radius) }
    val pressModifier = if (press != null) Modifier.graphicsLayer {
        val sc = 1f - 0.03f * press.value
        scaleX = sc; scaleY = sc
    } else Modifier
    val overlayModifier = if (press != null) Modifier.drawWithCache {
        // Static cache; read press in draw phase so the press spring doesn't rebuild the static layers.
        val w = size.width; val h = size.height
        val corner = CornerRadius(radius.toPx())
        onDrawBehind {
            val p = press.value
            val glow = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = (if (dark) 0.025f else 0.07f) + 0.10f * p), Color.Transparent))
            val sheen = Brush.linearGradient(
                listOf(Color.White.copy(alpha = (if (dark) 0.07f else 0.18f) + 0.18f * p),
                    Color.Transparent, Color.White.copy(alpha = if (dark) 0.015f else 0.06f)),
                start = Offset(0f, 0f), end = Offset(w, h))
            drawRoundRect(glow, cornerRadius = corner)
            drawRoundRect(sheen, cornerRadius = corner)
        }
    } else Modifier.drawWithCache {
        val w = size.width; val h = size.height
        val corner = CornerRadius(radius.toPx())
        val glow = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = if (dark) 0.025f else 0.07f), Color.Transparent))
        val sheen = Brush.linearGradient(
            listOf(Color.White.copy(alpha = if (dark) 0.07f else 0.18f),
                Color.Transparent, Color.White.copy(alpha = if (dark) 0.015f else 0.06f)),
            start = Offset(0f, 0f), end = Offset(w, h))
        onDrawBehind {
            drawRoundRect(glow, cornerRadius = corner)
            drawRoundRect(sheen, cornerRadius = corner)
        }
    }
    Column(modifier
        .then(pressModifier)
        .shadow(if (dark) 10.dp else 6.dp, shape, clip = false,
            ambientColor = look.accent.copy(alpha = 0.25f), spotColor = Color.Black.copy(alpha = 0.25f))
        .clip(shape)
        .drawWithCache {
            val w = size.width; val h = size.height
            val corner = CornerRadius(radius.toPx())
            val body: Brush = if (solid) SolidColor(look.solid) else Brush.verticalGradient(listOf(look.glassHi, look.glassLo))
            val tint = Brush.radialGradient(
                listOf(look.accent.copy(alpha = if (dark) 0.07f else 0.05f), Color.Transparent),
                center = Offset(w * 0.15f, 0f), radius = w * 0.9f)
            onDrawBehind {
                drawRoundRect(body, cornerRadius = corner)
                drawRoundRect(tint, cornerRadius = corner)
            }
        }
        .then(overlayModifier)
        .drawWithCache {
            val w = size.width; val h = size.height
            val r = radius.toPx()
            val shadeW = 1.8.dp.toPx()
            val rimW = 1.25.dp.toPx()
            val innerShade = Brush.verticalGradient(
                listOf(Color.Transparent, Color.Black.copy(alpha = if (dark) 0.38f else 0.10f)))
            val rim = Brush.linearGradient(
                0f to Color.White.copy(alpha = look.edge.alpha),
                0.28f to Color.White.copy(alpha = 0.08f),
                0.62f to Color.White.copy(alpha = 0.10f),
                1f to Color.White.copy(alpha = look.edge.alpha * 0.75f),
                start = Offset(0f, 0f), end = Offset(w, h))
            onDrawBehind {
                drawRoundRect(innerShade, topLeft = Offset(shadeW, shadeW),
                    size = Size(w - shadeW * 2, h - shadeW * 2),
                    cornerRadius = CornerRadius((r - shadeW).coerceAtLeast(0f)), style = Stroke(shadeW))
                drawRoundRect(rim, topLeft = Offset(rimW / 2, rimW / 2),
                    size = Size(w - rimW, h - rimW),
                    cornerRadius = CornerRadius((r - rimW / 2).coerceAtLeast(0f)), style = Stroke(rimW))
            }
        }
        .then(clickModifier),
        content = content)
}

/** Fade + rise on first show; index staggers a list (capped so long lists don't lag). Saved per list key, so scrolling never replays it. */
@Composable
fun Modifier.appear(index: Int = 0): Modifier {
    var shown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(index.coerceAtMost(8) * 35L); shown = true }
    val a by animateFloatAsState(if (shown) 1f else 0f, tween(320, easing = FastOutSlowInEasing), label = "appear")
    return this.graphicsLayer { alpha = a; translationY = (1f - a) * 32f }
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
    val x = t.animateFloat(-400f, 1200f, infiniteRepeatable(tween(1300, easing = LinearEasing)), label = "x")
    val base = look.text.copy(alpha = if (look.dark) 0.10f else 0.08f)
    val hi = look.text.copy(alpha = if (look.dark) 0.22f else 0.16f)
    // Read the animation in the draw phase so the skeleton never recomposes per frame.
    return this.drawBehind {
        val px = x.value
        drawRect(Brush.linearGradient(listOf(base, hi, base), start = Offset(px, 0f), end = Offset(px + 400f, 200f)))
    }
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
