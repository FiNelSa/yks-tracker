package com.example.yks.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class RadialMenuGeometryTest {
    @Test
    fun selectedItemCanBeAlignedAtTheTopAfterRotation() {
        assertEquals(-90f, radialItemAngle(index = 2, itemCount = 6, rotationDegrees = -120f), 0.001f)
    }

    @Test
    fun selectedIndexWrapsForClockwiseAndCounterclockwiseRotations() {
        assertEquals(1, radialSelectedIndex(itemCount = 6, rotationDegrees = -60f))
        assertEquals(5, radialSelectedIndex(itemCount = 6, rotationDegrees = 60f))
        assertEquals(1, radialSelectedIndex(itemCount = 6, rotationDegrees = 300f))
    }
}
