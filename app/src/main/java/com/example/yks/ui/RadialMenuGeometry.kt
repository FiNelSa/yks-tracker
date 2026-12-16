package com.example.yks.ui

import androidx.compose.ui.geometry.Offset
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

internal data class RadialOffset(val x: Float, val y: Float)

internal fun radialMagnifierSourceCenter(pointerPosition: Offset, isPressed: Boolean): Offset =
    if (isPressed) pointerPosition else Offset.Unspecified

internal data class RadialBackdropGeometry(
    val visibleSize: Float,
    val circleSize: Float,
    val centerInset: Float,
    val contentOffset: Float,
)

private const val MAX_RELEASE_VELOCITY_AGE_MILLIS = 100L

internal fun radialItemAngle(index: Int, itemCount: Int, rotationDegrees: Float): Float {
    require(itemCount > 0)
    require(index in 0 until itemCount)
    return rotationDegrees + index * (360f / itemCount) - 135f
}

internal fun radialItemOffset(index: Int, itemCount: Int, rotationDegrees: Float, radius: Float): RadialOffset {
    val angle = radialItemAngle(index, itemCount, rotationDegrees) * PI / 180.0
    return RadialOffset((cos(angle) * radius).toFloat(), (sin(angle) * radius).toFloat())
}

internal fun radialBackdropGeometry(visibleSize: Float, circleSize: Float): RadialBackdropGeometry {
    require(visibleSize > 0f)
    require(circleSize >= visibleSize)
    val centerInset = visibleSize - circleSize / 2f
    return RadialBackdropGeometry(
        visibleSize = visibleSize,
        circleSize = circleSize,
        centerInset = centerInset,
        contentOffset = (circleSize - visibleSize) / 2f
    )
}

internal fun radialSelectedIndex(itemCount: Int, rotationDegrees: Float): Int {
    require(itemCount > 0)
    val nearestSlot = (-rotationDegrees / (360f / itemCount)).roundToInt()
    return ((nearestSlot % itemCount) + itemCount) % itemCount
}

internal fun radialAngularVelocityDegreesPerSecond(
    previousAngle: Float,
    currentAngle: Float,
    elapsedMillis: Long
): Float {
    require(elapsedMillis > 0)
    return radialAngleDelta(previousAngle, currentAngle) * 1000f / elapsedMillis
}

internal fun radialAngleDelta(previousAngle: Float, currentAngle: Float): Float {
    var delta = currentAngle - previousAngle
    if (delta > 180f) delta -= 360f
    if (delta < -180f) delta += 360f
    return delta
}

internal fun radialCoastDegrees(angularVelocity: Float, itemCount: Int): Float {
    require(itemCount > 0)
    if (abs(angularVelocity) < 260f) return 0f
    val maximumCoast = 2f * 360f / itemCount
    return (angularVelocity * 0.2f).coerceIn(-maximumCoast, maximumCoast)
}

internal fun radialReleaseVelocity(angularVelocity: Float, sampleAgeMillis: Long): Float {
    require(sampleAgeMillis >= 0L)
    return if (sampleAgeMillis <= MAX_RELEASE_VELOCITY_AGE_MILLIS) angularVelocity else 0f
}

internal fun radialCrossedSlotCount(
    fromRotationDegrees: Float,
    toRotationDegrees: Float,
    itemCount: Int
): Int {
    require(itemCount > 0)
    val slotSize = 360f / itemCount
    val fromSlot = (-fromRotationDegrees / slotSize).roundToInt()
    val toSlot = (-toRotationDegrees / slotSize).roundToInt()
    return abs(toSlot - fromSlot)
}
