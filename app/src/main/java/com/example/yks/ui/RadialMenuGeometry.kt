package com.example.yks.ui

import kotlin.math.roundToInt

internal fun radialItemAngle(index: Int, itemCount: Int, rotationDegrees: Float): Float {
    require(itemCount > 0)
    require(index in 0 until itemCount)
    return rotationDegrees + index * (360f / itemCount) - 90f
}

internal fun radialSelectedIndex(itemCount: Int, rotationDegrees: Float): Int {
    require(itemCount > 0)
    val nearestSlot = (-rotationDegrees / (360f / itemCount)).roundToInt()
    return ((nearestSlot % itemCount) + itemCount) % itemCount
}
