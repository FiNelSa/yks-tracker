package com.example.yks.ui

import android.os.Build
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.withSaveLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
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

/**
 * Content melts into a blur towards the top and bottom of the screen. The gradient is cross-faded from [BLUR_STOPS],
 * because one blur would begin with a visible line. Before Android 12 there is no blur, so content fades out instead.
 */
@Composable
fun Modifier.blurEdges(): Modifier {
    val top = LocalTopRoom.current + 20.dp
    val bottom = 136.dp + navigationBar()
    val content = rememberGraphicsLayer()
    val topLayers = BLUR_STOPS.map { rememberGraphicsLayer() }
    val bottomLayers = BLUR_STOPS.map { rememberGraphicsLayer() }
    return drawWithContent {
        content.record { this@drawWithContent.drawContent() }
        val from = round(top.toPx().coerceAtMost(size.height / 2))
        val to = round(size.height - bottom.toPx().coerceAtMost(size.height / 2))
        clipRect(top = from, bottom = to) { drawLayer(content) }
        drawEdge(content, topLayers, sharpY = from, borderY = 0f)
        drawEdge(content, bottomLayers, sharpY = to, borderY = size.height)
    }
}

private fun ContentDrawScope.drawEdge(content: GraphicsLayer, layers: List<GraphicsLayer>, sharpY: Float, borderY: Float) {
    val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val at = listOf(0f) + if (canBlur) BLUR_STOPS.map { it.at } else listOf(1f)   // the first one is the sharp content
    fun y(part: Float) = round(sharpY + (borderY - sharpY) * part)

    // A stop is visible between its two neighbours. The masks add up to 1 everywhere, so nothing shows through twice.
    fun masked(stop: Int, draw: (Rect) -> Unit) {
        val before = at.getOrElse(stop - 1) { 0f }
        val after = at.getOrElse(stop + 1) { 1f }
        val zone = Rect(0f, minOf(y(before), y(after)), size.width, maxOf(y(before), y(after)))
        val mask = Brush.verticalGradient(
            before to if (stop == 0) Color.Black else Color.Transparent,
            at[stop] to Color.Black,
            after to if (stop == at.lastIndex) Color.Black else Color.Transparent,
            startY = sharpY, endY = borderY
        )
        clipRect(top = zone.top, bottom = zone.bottom) {
            drawContext.canvas.withSaveLayer(zone, Paint().apply { blendMode = BlendMode.Plus }) {
                draw(zone)
                drawRect(mask, zone.topLeft, zone.size, blendMode = BlendMode.DstIn)
            }
        }
    }

    val strip = Rect(0f, minOf(sharpY, borderY), size.width, maxOf(sharpY, borderY))
    drawContext.canvas.withSaveLayer(strip, Paint()) {
        masked(0) { drawLayer(content) }
        if (canBlur) BLUR_STOPS.forEachIndexed { i, stop ->
            masked(i + 1) { zone ->
                val layer = layers[i]
                val radius = stop.radius.toPx() * stop.scale
                layer.renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
                layer.record(size = IntSize(ceil(size.width * stop.scale).toInt(), ceil(zone.height * stop.scale).toInt())) {
                    scale(stop.scale, Offset.Zero) { translate(top = -zone.top) { drawLayer(content) } }
                }
                translate(top = zone.top) { scale(1f / stop.scale, Offset.Zero) { drawLayer(layer) } }
            }
        }
        // Dimmed just as gradually, so the title and the menu stay readable on fully transparent glass.
        val dim = Brush.verticalGradient(
            0f to Color.Black, 0.3f to Color.Black.copy(alpha = 0.94f), 0.6f to Color.Black.copy(alpha = 0.7f), 1f to Color.Black.copy(alpha = 0.45f),
            startY = sharpY, endY = borderY
        )
        drawRect(dim, strip.topLeft, strip.size, blendMode = BlendMode.DstIn)
    }
}
