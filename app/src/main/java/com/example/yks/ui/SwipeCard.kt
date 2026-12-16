package com.example.yks.ui
import androidx.compose.animation.core.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import kotlinx.coroutines.launch

enum class Dir { UP, LEFT, RIGHT }

/** Drag with tilt; past 35% of the card it flies off then fires onSwipe, otherwise it springs back. New cards pop in. */
@Composable
fun SwipeCard(key: Any, allowed: Set<Dir>, onSwipe: (Dir) -> Unit, content: @Composable () -> Unit) {
    var off by remember(key) { mutableStateOf(Offset.Zero) }
    var busy by remember(key) { mutableStateOf(false) }
    var w by remember { mutableStateOf(1) }; var h by remember { mutableStateOf(1) }
    val scope = rememberCoroutineScope()
    val enter = remember(key) { Animatable(0.9f) }
    LaunchedEffect(key) { enter.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) }
    Box(Modifier.onSizeChanged { w = it.width; h = it.height }
        .graphicsLayer {
            scaleX = enter.value; scaleY = enter.value
            alpha = ((enter.value - 0.9f) * 10f).coerceIn(0.3f, 1f)
            translationX = off.x; translationY = off.y; rotationZ = off.x / 40f
        }
        .pointerInput(key) {
            detectDragGestures(
                onDrag = { c, d -> if (!busy) { c.consume(); off += d } },
                onDragEnd = {
                    if (!busy) {
                        val d = when {
                            off.y < -h * .35f && Dir.UP in allowed -> Dir.UP
                            off.x > w * .35f && Dir.RIGHT in allowed -> Dir.RIGHT
                            off.x < -w * .35f && Dir.LEFT in allowed -> Dir.LEFT
                            else -> null
                        }
                        val start = off
                        busy = d != null
                        scope.launch {
                            if (d != null) {
                                val t = when (d) { Dir.UP -> Offset(0f, -h * 1.6f); Dir.LEFT -> Offset(-w * 1.6f, 0f); Dir.RIGHT -> Offset(w * 1.6f, 0f) }
                                animate(Offset.VectorConverter, start, t, animationSpec = tween(170)) { v, _ -> off = v }
                                onSwipe(d)
                            } else animate(Offset.VectorConverter, start, Offset.Zero,
                                animationSpec = spring(Spring.DampingRatioMediumBouncy)) { v, _ -> off = v }
                        }
                    }
                })
        }) { content() }
}
