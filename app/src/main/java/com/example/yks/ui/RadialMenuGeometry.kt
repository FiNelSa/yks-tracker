package com.example.yks.ui

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

internal data class RadialOffset(val x: Float, val y: Float)

internal data class RadialBackdropGeometry(
    val visibleSize: Float,
    val circleSize: Float,
    val offsetFromViewport: Float
)

internal fun radialItemAngle(index: Int, itemCount: Int, rotationDegrees: Float): Float {
    require(itemCount > 0)
    require(index in 0 until itemCount)
    return rotationDegrees + index * (360f / itemCount) - 135f
}

internal fun radialItemOffset(index: Int, itemCount: Int, rotationDegrees: Float, radius: Float): RadialOffset {
    val angle = radialItemAngle(index, itemCount, rotationDegrees) * PI / 180.0
    return RadialOffset((cos(angle) * radius).toFloat(), (sin(angle) * radius).toFloat())
}

internal fun radialBackdropGeometry(visibleSize: Float): RadialBackdropGeometry =
    RadialBackdropGeometry(
        visibleSize = visibleSize,
        circleSize = visibleSize * 2f,
        offsetFromViewport = visibleSize / 2f
    )

internal fun radialSelectedIndex(itemCount: Int, rotationDegrees: Float): Int {
    require(itemCount > 0)
    val nearestSlot = (-rotationDegrees / (360f / itemCount)).roundToInt()
    return ((nearestSlot % itemCount) + itemCount) % itemCount
}
