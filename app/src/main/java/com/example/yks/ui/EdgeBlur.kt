package com.example.yks.ui

import android.os.Build
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.withSaveLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.round

/** Where a screen's content starts: below the status bar and the title island. Content scrolls up behind both. */
val LocalTopRoom = compositionLocalOf { 72.dp }

@Composable
private fun navigationBar(): Dp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

/** Space after the last item, so it can scroll clear of the menu button and the blurred edge. */
@Composable
fun bottomRoom(): Dp = 112.dp + navigationBar()

/** One stop of the blur gradient: [radius] is reached [at] this part of the way from the sharp side to the border. */
private class BlurStop(val radius: Dp, val at: Float, val scale: Float)

/**
 * Each stop doubles the blur of the one before, along radius = 32dp * at^2.2: it starts unnoticeably and grows slowly.
 * Strong blur is drawn at a reduced [BlurStop.scale], because a blurred picture needs few pixels.
 */
private val BLUR_STOPS = listOf(
    BlurStop(0.75.dp, 0.18f, 1f), BlurStop(1.5.dp, 0.25f, 1f), BlurStop(3.dp, 0.34f, 0.5f),
    BlurStop(6.dp, 0.47f, 0.25f), BlurStop(12.dp, 0.64f, 0.125f), BlurStop(24.dp, 0.88f, 0.125f)
)

/** How far the soft blur at the top takes to grow. */
private val SOFT_REACH = 56.dp

/**
 * Content melts into a blur towards the top and bottom of the screen. The gradient is cross-faded from [BLUR_STOPS],
 * because one blur would begin with a visible line. Before Android 12 there is no blur, so content fades out instead.
 *
 * This runs on every frame of a scroll, so each edge draws the content only once and builds all its blurs from that
 * picture. The layers are recorded once per size; Android refreshes them when the content behind them moves.
 * The bottom blur gets stronger all the way. The top one is soft: it is complete after [SOFT_REACH] and stays like that,
 * so the content is still seen passing behind the title. Set [top] just below the lowest control floating over the list.
 */
@Composable
fun Modifier.blurEdges(top: Dp = LocalTopRoom.current + 8.dp): Modifier {
    val bottom = 136.dp + navigationBar()
    return drawWithCache {
        val content = obtainGraphicsLayer()
        val from = round(top.toPx().coerceAtMost(size.height * 0.75f))
        val to = round(size.height - bottom.toPx().coerceAtMost((size.height - from) / 2))
        val drawTop = blurredEdge(content, sharpY = from, borderY = 0f, soft = true)
        val drawBottom = blurredEdge(content, sharpY = to, borderY = size.height, soft = false)
        onDrawWithContent {
            content.record { this@onDrawWithContent.drawContent() }
            clipRect(top = from, bottom = to) { drawLayer(content) }
            drawTop()
            drawBottom()
        }
    }
}

/** Prepares the strip between [sharpY] and [borderY] and returns what draws it. */
private fun CacheDrawScope.blurredEdge(content: GraphicsLayer, sharpY: Float, borderY: Float, soft: Boolean): DrawScope.() -> Unit {
    val stops = when {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S -> emptyList()
        soft -> BLUR_STOPS.dropLast(2)   // the strongest blurs are only a haze, and nothing seems to move
        else -> BLUR_STOPS
    }
    val strip = Rect(0f, minOf(sharpY, borderY), size.width, maxOf(sharpY, borderY))
    val reach = if (soft) (SOFT_REACH.toPx() / strip.height).coerceAtMost(1f) else 1f   // the part of the way where the blur grows
    val at = listOf(0f) + stops.map { it.at * reach }   // the first one is the sharp content
    fun y(part: Float) = round(sharpY + (borderY - sharpY) * part)
    fun scaled(width: Float, height: Float, scale: Float) = IntSize(ceil(width * scale).toInt(), ceil(height * scale).toInt())

    // A stop is visible between its two neighbours.
    val zones = at.indices.map { i ->
        val before = y(at.getOrElse(i - 1) { 0f })
        val after = y(at.getOrElse(i + 1) { 1f })
        Rect(0f, minOf(before, after), size.width, maxOf(before, after))
    }

    // The strip at full size, then at a half, a quarter and an eighth, each made from the one before.
    val pictures = HashMap<Float, GraphicsLayer>()
    fun picture(scale: Float): GraphicsLayer = pictures[scale] ?: run {
        val larger = if (scale == 1f) null else picture(scale * 2)
        obtainGraphicsLayer().apply {
            compositingStrategy = CompositingStrategy.Offscreen   // keeps the pixels, so drawing it again is cheap
            record(size = scaled(strip.width, strip.height, scale)) {
                if (larger == null) translate(top = -strip.top) { drawLayer(content) }
                else scale(0.5f, Offset.Zero) { drawLayer(larger) }
            }
        }.also { pictures[scale] = it }
    }

    val sharp = picture(1f)
    val blurs = stops.mapIndexed { i, stop ->
        val zone = zones[i + 1]
        val top = strip.top + floor((zone.top - strip.top) / 8f) * 8f   // lands on a whole pixel at every scale
        val source = picture(stop.scale)
        val radius = stop.radius.toPx() * stop.scale
        val layer = obtainGraphicsLayer().apply {
            renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
            record(size = scaled(zone.width, zone.bottom - top, stop.scale)) {
                translate(top = (strip.top - top) * stop.scale) { drawLayer(source) }
            }
        }
        Triple(layer, top, 1f / stop.scale)
    }

    fun DrawScope.drawStop(i: Int) = clipRect(top = zones[i].top, bottom = zones[i].bottom) {
        if (i == 0) translate(top = strip.top) { drawLayer(sharp) }
        else blurs[i - 1].let { (layer, top, zoom) -> translate(top = top) { scale(zoom, Offset.Zero) { drawLayer(layer) } } }
    }

    // Every second stop shares a mask, because their zones only touch. The two masks add up to 1 everywhere, so nothing
    // shows through twice.
    fun mask(first: Int) = Brush.verticalGradient(
        *(at + 1f).mapIndexed { i, part ->
            part to if (minOf(i, at.lastIndex) % 2 == first && (stops.isNotEmpty() || i == 0)) Color.Black else Color.Transparent
        }.toTypedArray(),
        startY = sharpY, endY = borderY
    )
    val masks = listOf(mask(0), mask(1))
    // Dimmed just as gradually, so the title and the menu stay readable on fully transparent glass.
    val (some, more, end) = when {
        !soft -> listOf(0.94f, 0.7f, 0.45f)
        stops.isEmpty() -> listOf(0.7f, 0.3f, 0f)   // without blur, the controls are only readable with nothing behind them
        else -> listOf(0.8f, 0.42f, 0.35f)
    }
    val dim = Brush.verticalGradient(
        0f to Color.Black, 0.3f * reach to Color.Black.copy(alpha = some), 0.6f * reach to Color.Black.copy(alpha = more), reach to Color.Black.copy(alpha = end),
        startY = sharpY, endY = borderY
    )
    fun DrawScope.drawEverySecond(first: Int) {
        for (i in first..at.lastIndex step 2) drawStop(i)
        drawRect(masks[first], strip.topLeft, strip.size, blendMode = BlendMode.DstIn)
    }
    val plain = Paint()
    val plus = Paint().apply { blendMode = BlendMode.Plus }
    return {
        clipRect(top = strip.top, bottom = strip.bottom) {
            drawContext.canvas.withSaveLayer(strip, plain) {
                drawEverySecond(0)
                if (stops.isNotEmpty()) drawContext.canvas.withSaveLayer(strip, plus) { drawEverySecond(1) }
                drawRect(dim, strip.topLeft, strip.size, blendMode = BlendMode.DstIn)
            }
        }
    }
}
