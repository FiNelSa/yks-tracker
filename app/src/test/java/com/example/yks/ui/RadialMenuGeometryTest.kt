package com.example.yks.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class RadialMenuGeometryTest {
    @Test
    fun selectedItemCanBeAlignedAtTheTopAfterRotation() {
        assertEquals(-135f, radialItemAngle(index = 2, itemCount = 6, rotationDegrees = -120f), 0.001f)
    }

    @Test
    fun selectedItemSitsInTheVisibleCornerQuadrant() {
        val offset = radialItemOffset(index = 2, itemCount = 6, rotationDegrees = -120f, radius = 60f)

        assertEquals(-42.426f, offset.x, 0.01f)
        assertEquals(-42.426f, offset.y, 0.01f)
    }

    @Test
    fun backdropExtendsFromCornerToShowOneQuarterOfTheCircle() {
        val geometry = radialBackdropGeometry(visibleSize = 88f)

        assertEquals(88f, geometry.visibleSize, 0f)
        assertEquals(176f, geometry.circleSize, 0f)
        assertEquals(44f, geometry.offsetFromViewport, 0f)
    }

    @Test
    fun selectedIndexWrapsForClockwiseAndCounterclockwiseRotations() {
        assertEquals(1, radialSelectedIndex(itemCount = 6, rotationDegrees = -60f))
        assertEquals(5, radialSelectedIndex(itemCount = 6, rotationDegrees = 60f))
        assertEquals(1, radialSelectedIndex(itemCount = 6, rotationDegrees = 300f))
    }
}
