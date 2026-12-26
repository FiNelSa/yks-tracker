package com.example.yks.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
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
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** Curated Apple-inspired accent presets users can pick from (or fine-tune with sliders). */
data class ColorPreset(val name: String, val accentHue: Float, val bgHue: Float, val bgTint: Float)

val APPLE_COLOR_PRESETS = listOf(
    ColorPreset("Ocean", 211f, 224f, 0.48f),
    ColorPreset("Indigo", 238f, 260f, 0.50f),
    ColorPreset("Iris", 272f, 298f, 0.45f),
    ColorPreset("Rose", 344f, 16f, 0.42f),
    ColorPreset("Coral", 18f, 38f, 0.45f),
    ColorPreset("Mint", 156f, 184f, 0.46f),
    ColorPreset("Teal", 188f, 212f, 0.46f),
    ColorPreset("Slate", 215f, 220f, 0.08f)
)

/**
 * Apple Liquid Glass + Inset Grouped theme tokens.
 * Users can customize [hue], [bgHue], [bgTint] (0..1), [glassOpacity] (0..1), and [dark].
 */
@Immutable
class Look(
    val hue: Float,
    val dark: Boolean,
    val bgHue: Float = (hue + 28f) % 360f,
    val bgTint: Float = 0.45f,
    val glassOpacity: Float = 0.55f
) {
    private val clampedTint = bgTint.coerceIn(0f, 1f)
    private val clampedGlass = glassOpacity.coerceIn(0f, 1f)

    val accent = Color.hsv(
        ((hue % 360f) + 360f) % 360f,
        if (clampedTint < 0.12f) (if (dark) 0.14f else 0.22f) else (if (dark) 0.62f else 0.84f),
        if (dark) 0.98f else 0.80f
    )
    val accent2 = Color.hsv(
        ((bgHue % 360f) + 360f) % 360f,
        if (clampedTint < 0.12f) (if (dark) 0.16f else 0.20f) else (if (dark) 0.58f else 0.72f),
        if (dark) 0.92f else 0.86f
    )
    val onAccent = if (accent.luminance() > 0.52f) Color(0xFF0A0A0D) else Color.White

    // Neutral Apple systemGroupedBackground blended gently with the user's chosen tint.
    private val neutralTop = if (dark) Color(0xFF0B0B0F) else Color(0xFFF2F2F7)
    private val neutralBottom = if (dark) Color(0xFF000000) else Color(0xFFE9E9F0)
    private val tintedTop = Color.hsv(((hue % 360f) + 360f) % 360f, if (dark) 0.46f else 0.14f, if (dark) 0.13f else 0.98f)
    private val tintedBottom = Color.hsv(((bgHue % 360f) + 360f) % 360f, if (dark) 0.48f else 0.20f, if (dark) 0.06f else 0.92f)

    val bgTop = lerp(neutralTop, tintedTop, clampedTint)
    val bgBottom = lerp(neutralBottom, tintedBottom, clampedTint)

    // Functional-layer Liquid Glass fills (clear -> regular -> frosted/high-contrast).
    val glassHi = if (dark) {
        Color(0xFF2C2C32).copy(alpha = 0.26f + 0.50f * clampedGlass)
    } else {
        Color.White.copy(alpha = 0.34f + 0.52f * clampedGlass)
    }
    val glassLo = if (dark) {
        Color(0xFF18181D).copy(alpha = 0.16f + 0.52f * clampedGlass)
    } else {
        Color.White.copy(alpha = 0.20f + 0.54f * clampedGlass)
    }

    // Content-layer standard material (Apple secondarySystemGroupedBackground).
    val cellBg = if (dark) {
        Color(0xFF1C1C1E).copy(alpha = 0.72f + 0.22f * clampedGlass)
    } else {
        Color.White.copy(alpha = 0.76f + 0.20f * clampedGlass)
    }

    val edge = Color.White.copy(alpha = if (dark) (0.28f + 0.22f * clampedGlass) else (0.72f + 0.26f * clampedGlass))
    val text = if (dark) Color(0xFFF5F5F7) else Color(0xFF111114)
    val label2 = if (dark) Color(0xFFEBEBF5).copy(alpha = 0.64f) else Color(0xFF3C3C43).copy(alpha = 0.73f)
    val separator = if (dark) Color(0xFFEBEBF5).copy(alpha = 0.16f) else Color(0xFF3C3C43).copy(alpha = 0.14f)
    val fill = if (dark) Color(0xFF787880).copy(alpha = 0.28f) else Color(0xFF787880).copy(alpha = 0.12f)
    val solid = if (dark) Color(0xFF1C1C1E) else Color.White
    /** Selected chips and tonal buttons. */
    val selected = accent.copy(alpha = if (dark) 0.40f else 0.34f).compositeOver(solid)
    val danger = if (dark) Color(0xFFFF453A) else Color(0xFFD70015)
    val success = if (dark) Color(0xFF30D158) else Color(0xFF1E8E3E)
}

val LocalLook = compositionLocalOf { Look(211f, false) }
/** True on tablets / wide windows (>= 600dp): screens switch to side-by-side layouts. */
val LocalWide = compositionLocalOf { false }

/** Space a full-width control at the bottom leaves free for the phone's menu button; [inset] is its distance from the screen edge. */
@Composable
fun menuGap(inset: Dp): Dp = if (LocalWide.current) 0.dp else 104.dp - inset

/** Apple iOS-inspired type scale with crisp weights and balanced tracking. */
private val AppTypography = Typography(
    displaySmall = TextStyle(fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp, fontFeatureSettings = "tnum"),
    headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
    titleMedium = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    bodyLarge = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp)
)

@Composable
fun AppTheme(
    hue: Float,
    dark: Boolean,
    lang: Lang,
    bgHue: Float = (hue + 28f) % 360f,
    bgTint: Float = 0.45f,
    glassOpacity: Float = 0.55f,
    content: @Composable () -> Unit
) {
    val shownHue by animateFloatAsState(hue, spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow), label = "hue")
    val shownBgHue by animateFloatAsState(bgHue, spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow), label = "bgHue")
    val look = remember(shownHue, dark, shownBgHue, bgTint, glassOpacity) {
        Look(shownHue, dark, shownBgHue, bgTint, glassOpacity)
    }
    val scheme = remember(look, dark) {
        if (dark) darkColorScheme(
            primary = look.accent,
            onPrimary = look.onAccent,
            secondary = look.accent2,
            secondaryContainer = look.selected,
            onSecondaryContainer = look.text,
            background = Color.Transparent,
            surface = look.solid,
            surfaceVariant = look.fill,
            onSurface = look.text,
            onSurfaceVariant = look.label2,
            onBackground = look.text,
            outline = look.separator,
            error = look.danger
        ) else lightColorScheme(
            primary = look.accent,
            onPrimary = look.onAccent,
            secondary = look.accent2,
            secondaryContainer = look.selected,
            onSecondaryContainer = look.text,
            background = Color.Transparent,
            surface = look.solid,
            surfaceVariant = look.fill,
            onSurface = look.text,
            onSurfaceVariant = look.label2,
            onBackground = look.text,
            outline = look.separator,
            error = look.danger
        )
    }
    val backgroundBrush = remember(look) { Brush.verticalGradient(listOf(look.bgTop, look.bgBottom)) }
    MaterialTheme(colorScheme = scheme, typography = AppTypography) {
        CompositionLocalProvider(LocalLook provides look, LocalContentColor provides look.text, LocalLang provides lang) {
            Box(
                Modifier.fillMaxSize()
                    .background(backgroundBrush)
                    .drawWithCache {
                        val glowAlpha = 0.14f + 0.24f * look.bgTint.coerceIn(0f, 1f)
                        val r1 = size.width * 0.85f
                        val r2 = size.width * 0.90f
                        val c1 = Offset(size.width * 0.92f, size.height * 0.08f)
                        val c2 = Offset(size.width * 0.08f, size.height * 0.88f)
                        val glow1 = Brush.radialGradient(listOf(look.accent.copy(alpha = glowAlpha), Color.Transparent), c1, r1)
                        val glow2 = Brush.radialGradient(listOf(look.accent2.copy(alpha = glowAlpha * 0.82f), Color.Transparent), c2, r2)
                        onDrawBehind {
                            drawCircle(glow1, r1, c1)
                            drawCircle(glow2, r2, c2)
                        }
                    }
            ) { content() }
        }
    }
}

/**
 * Apple Liquid Glass surface (functional layer): translucent tinted body, top specular catchlight,
 * diagonal sheen that responds to press, hairline rim highlight, soft elevation shadow, and spring squish.
 */
@Composable
fun Glass(
    modifier: Modifier = Modifier,
    radius: Dp = 24.dp,
    onClick: (() -> Unit)? = null,
    solid: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    if (onClick == null) {
        GlassSurface(modifier, radius, solid, press = null, clickModifier = Modifier, content = content)
    } else {
        val src = remember { MutableInteractionSource() }
        val pressed by src.collectIsPressedAsState()
        val press = animateFloatAsState(if (pressed) 1f else 0f, spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMedium), label = "press")
        GlassSurface(
            modifier, radius, solid, press = press,
            clickModifier = Modifier.clickable(interactionSource = src, indication = null, onClick = onClick),
            content = content
        )
    }
}

@Composable
private fun GlassSurface(
    modifier: Modifier,
    radius: Dp,
    solid: Boolean,
    press: State<Float>?,
    clickModifier: Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val look = LocalLook.current
    val dark = look.dark
    val shape = remember(radius) { RoundedCornerShape(radius) }
    val pressModifier = if (press != null) Modifier.graphicsLayer {
        val sc = 1f - 0.025f * press.value
        scaleX = sc; scaleY = sc
    } else Modifier
    val overlayModifier = if (press != null) Modifier.drawWithCache {
        val w = size.width; val h = size.height
        val corner = CornerRadius(radius.toPx())
        onDrawBehind {
            val p = press.value
            val glow = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = (if (dark) 0.05f else 0.16f) + 0.12f * p), Color.Transparent),
                endY = h * 0.45f
            )
            val sheen = Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = (if (dark) 0.08f else 0.22f) + 0.16f * p),
                    Color.Transparent,
                    Color.White.copy(alpha = if (dark) 0.02f else 0.08f)
                ),
                start = Offset(0f, 0f), end = Offset(w, h)
            )
            drawRoundRect(glow, cornerRadius = corner)
            drawRoundRect(sheen, cornerRadius = corner)
        }
    } else Modifier.drawWithCache {
        val w = size.width; val h = size.height
        val corner = CornerRadius(radius.toPx())
        val glow = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = if (dark) 0.05f else 0.18f), Color.Transparent),
            endY = h * 0.45f
        )
        val sheen = Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = if (dark) 0.08f else 0.22f),
                Color.Transparent,
                Color.White.copy(alpha = if (dark) 0.02f else 0.08f)
            ),
            start = Offset(0f, 0f), end = Offset(w, h)
        )
        onDrawBehind {
            drawRoundRect(glow, cornerRadius = corner)
            drawRoundRect(sheen, cornerRadius = corner)
        }
    }
    Column(
        modifier
            .then(pressModifier)
            .shadow(
                if (dark) 12.dp else 8.dp,
                shape,
                clip = false,
                ambientColor = look.accent.copy(alpha = if (dark) 0.20f else 0.16f),
                spotColor = Color.Black.copy(alpha = if (dark) 0.42f else 0.16f)
            )
            .clip(shape)
            .drawWithCache {
                val w = size.width
                val corner = CornerRadius(radius.toPx())
                val body: Brush = if (solid) SolidColor(look.cellBg) else Brush.verticalGradient(listOf(look.glassHi, look.glassLo))
                val tint = Brush.radialGradient(
                    listOf(look.accent.copy(alpha = if (dark) 0.06f else 0.04f), Color.Transparent),
                    center = Offset(w * 0.18f, 0f), radius = w * 0.95f
                )
                onDrawBehind {
                    drawRoundRect(body, cornerRadius = corner)
                    if (!solid) drawRoundRect(tint, cornerRadius = corner)
                }
            }
            .then(overlayModifier)
            .drawWithCache {
                val w = size.width; val h = size.height
                val r = radius.toPx()
                val shadeW = 1.2.dp.toPx()
                val rimW = 1.dp.toPx()
                val innerShade = Brush.verticalGradient(
                    listOf(Color.Transparent, Color.Black.copy(alpha = if (dark) 0.30f else 0.07f))
                )
                val rim = Brush.linearGradient(
                    0f to Color.White.copy(alpha = look.edge.alpha),
                    0.35f to Color.White.copy(alpha = look.edge.alpha * 0.18f),
                    0.68f to Color.White.copy(alpha = look.edge.alpha * 0.14f),
                    1f to Color.White.copy(alpha = look.edge.alpha * 0.65f),
                    start = Offset(0f, 0f), end = Offset(w, h)
                )
                onDrawBehind {
                    drawRoundRect(
                        innerShade,
                        topLeft = Offset(shadeW, shadeW),
                        size = Size(w - shadeW * 2, h - shadeW * 2),
                        cornerRadius = CornerRadius((r - shadeW).coerceAtLeast(0f)),
                        style = Stroke(shadeW)
                    )
                    drawRoundRect(
                        rim,
                        topLeft = Offset(rimW / 2, rimW / 2),
                        size = Size(w - rimW, h - rimW),
                        cornerRadius = CornerRadius((r - rimW / 2).coerceAtLeast(0f)),
                        style = Stroke(rimW)
                    )
                }
            }
            .then(clickModifier),
        content = content
    )
}

/**
 * Inset-grouped content card (content layer): cleaner, quieter surface with subtle border
 * so Liquid Glass stays reserved for floating navigation and controls.
 */
@Composable
fun AppleCard(
    modifier: Modifier = Modifier,
    radius: Dp = 20.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val look = LocalLook.current
    val shape = remember(radius) { RoundedCornerShape(radius) }
    val clickMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    Column(
        modifier
            .shadow(
                if (look.dark) 6.dp else 3.dp,
                shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = if (look.dark) 0.25f else 0.06f),
                spotColor = Color.Black.copy(alpha = if (look.dark) 0.30f else 0.08f)
            )
            .clip(shape)
            .background(look.cellBg)
            .drawWithCache {
                val r = radius.toPx()
                val stroke = 0.75.dp.toPx()
                val borderColor = if (look.dark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.05f)
                onDrawBehind {
                    drawRoundRect(
                        borderColor,
                        topLeft = Offset(stroke / 2, stroke / 2),
                        size = Size(size.width - stroke, size.height - stroke),
                        cornerRadius = CornerRadius((r - stroke / 2).coerceAtLeast(0f)),
                        style = Stroke(stroke)
                    )
                }
            }
            .then(clickMod),
        content = content
    )
}

/** Subtle uppercase section header used above inset-grouped cards (iOS Settings / Health style). */
@Composable
fun AppleSectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(LocalLang.current.locale),
        modifier = modifier.padding(start = 12.dp, top = 4.dp, bottom = 2.dp),
        style = MaterialTheme.typography.labelSmall,
        color = LocalLook.current.label2,
        letterSpacing = 0.6.sp
    )
}

/** Thin hairline divider aligned inside inset-grouped cards. */
@Composable
fun AppleDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 0.6.dp,
        color = LocalLook.current.separator
    )
}

/** Capsule progress bar with smooth fill animation. */
@Composable
fun AppleProgressBar(progress: Float, modifier: Modifier = Modifier, height: Dp = 8.dp, color: Color = LocalLook.current.accent) {
    val look = LocalLook.current
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), tween(600, easing = FastOutSlowInEasing), label = "bar")
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(look.fill)
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(animated)
                .clip(CircleShape)
                .background(color)
        )
    }
}

/** Fade + rise on first show; index staggers a list (capped so long lists don't lag). Saved per list key, so scrolling never replays it. */
@Composable
fun Modifier.appear(index: Int = 0): Modifier {
    var shown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(index.coerceAtMost(8) * 35L); shown = true }
    val a by animateFloatAsState(if (shown) 1f else 0f, tween(300, easing = FastOutSlowInEasing), label = "appear")
    return this.graphicsLayer { alpha = a; translationY = (1f - a) * 24f }
}

/** Number that counts up from 0 when it appears and re-animates when the value changes. */
@Composable
fun CountUp(value: Double, prefix: String = "", style: TextStyle = MaterialTheme.typography.displaySmall) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(value) { a.animateTo(value.toFloat(), tween(750, easing = FastOutSlowInEasing)) }
    Text(prefix + num(a.value.toDouble()), style = style)
}

/** Progress bar that fills smoothly. */
@Composable
fun AnimBar(progress: Float, modifier: Modifier = Modifier) {
    AppleProgressBar(progress = progress, modifier = modifier)
}

/** Placeholder shimmer sweep moving across skeleton blocks. */
@Composable
fun Modifier.shimmer(): Modifier {
    val look = LocalLook.current
    val t = rememberInfiniteTransition(label = "shimmer")
    val x = t.animateFloat(-400f, 1200f, infiniteRepeatable(tween(1300, easing = LinearEasing)), label = "x")
    val base = look.text.copy(alpha = if (look.dark) 0.10f else 0.08f)
    val hi = look.text.copy(alpha = if (look.dark) 0.22f else 0.16f)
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
    Column(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = LocalTopRoom.current), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SkeletonBlock(Modifier.fillMaxWidth().height(130.dp), 20.dp)
        SkeletonBlock(Modifier.fillMaxWidth(0.5f).height(16.dp), 8.dp)
        repeat(4) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                SkeletonBlock(Modifier.width(130.dp).height(14.dp), 7.dp)
                SkeletonBlock(Modifier.width(70.dp).height(14.dp), 7.dp)
            }
        }
        SkeletonBlock(Modifier.width(80.dp).height(16.dp), 8.dp)
        repeat(3) { SkeletonBlock(Modifier.fillMaxWidth().height(64.dp), 20.dp) }
    }
}

/** Placeholder for any list of cards (Topics, Logged questions). */
@Composable
fun ListSkeleton(count: Int = 7, rowHeight: Dp = 64.dp) {
    Column(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = LocalTopRoom.current), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SkeletonBlock(Modifier.width(80.dp).height(16.dp), 8.dp)
        repeat(count) { SkeletonBlock(Modifier.fillMaxWidth().height(rowHeight), 20.dp) }
    }
}
