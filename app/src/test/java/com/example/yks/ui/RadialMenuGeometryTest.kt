package com.example.yks.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class RadialMenuGeometryTest {
    @Test
    fun dockMagnificationPeaksAtTheFingerAndFadesOut() {
        assertEquals(1f, dockInfluence(0f, 100f), 0.001f)
        assertEquals(0.5f, dockInfluence(50f, 100f), 0.001f)
        assertEquals(0f, dockInfluence(150f, 100f), 0.001f)
        assertEquals(-10f, dockShift(-150f, 100f, 10f), 0.001f)
        assertEquals(2f, dockAngleBetween(179f, -179f), 0.001f)
    }

    @Test
    fun selectedItemCanBeAlignedAtTheTopAfterRotation() {
        assertEquals(-135f, radialItemAngle(index = 2, itemCount = 7, rotationDegrees = -102.85714f), 0.001f)
    }

    @Test
    fun selectedItemSitsInTheVisibleCornerQuadrant() {
        val (x, y) = radialItemOffset(index = 2, itemCount = 7, rotationDegrees = -102.85714f, radius = 80f)

        assertEquals(-56.569f, x, 0.01f)
        assertEquals(-56.569f, y, 0.01f)
    }

    @Test
    fun oversizedBackdropAndHubShareTheirCenterInsideTheCornerViewport() {
        val geometry = radialBackdropGeometry(visibleSize = 176f, circleSize = 240f)

        assertEquals(176f, geometry.visibleSize, 0f)
        assertEquals(240f, geometry.circleSize, 0f)
        assertEquals(56f, geometry.centerInset, 0f)
        val hubCenter = geometry.visibleSize - geometry.centerInset
        val childCenteringOffset = (geometry.visibleSize - geometry.circleSize) / 2f
        val backdropCenter = geometry.contentOffset + childCenteringOffset + geometry.circleSize / 2f
        assertEquals(hubCenter, backdropCenter, 0f)
    }

    @Test
    fun releaseVelocityWrapsAcrossTheAngleBoundary() {
        assertEquals(125f, radialAngularVelocityDegreesPerSecond(179f, -179f, 16L), 0.01f)
        assertEquals(-125f, radialAngularVelocityDegreesPerSecond(-179f, 179f, 16L), 0.01f)
    }

    @Test
    fun angularDeltaUsesTheShortestPathAcrossTheAngleBoundary() {
        assertEquals(2f, radialAngleDelta(179f, -179f), 0.001f)
        assertEquals(-2f, radialAngleDelta(-179f, 179f), 0.001f)
    }

    @Test
    fun fastReleaseCoastsByAtMostTwoSlotsAndSlowReleaseDoesNotCoast() {
        assertEquals(0f, radialCoastDegrees(angularVelocity = 200f, itemCount = 7), 0f)
        assertEquals(60f, radialCoastDegrees(angularVelocity = 300f, itemCount = 7), 0.01f)
        assertEquals(102.857f, radialCoastDegrees(angularVelocity = 1000f, itemCount = 7), 0.01f)
        assertEquals(-102.857f, radialCoastDegrees(angularVelocity = -1000f, itemCount = 7), 0.01f)
    }

    @Test
    fun releaseVelocityExpiresAfterAStationaryPause() {
        assertEquals(300f, radialReleaseVelocity(300f, sampleAgeMillis = 100L), 0f)
        assertEquals(0f, radialReleaseVelocity(300f, sampleAgeMillis = 101L), 0f)
    }

    @Test
    fun everySlotPassedDuringAFloatyCoastCanTriggerAClick() {
        assertEquals(2, radialCrossedSlotCount(0f, -108f, itemCount = 7))
        assertEquals(2, radialCrossedSlotCount(-108f, 0f, itemCount = 7))
    }

    @Test
    fun atRestOnlyTabsInsideTheVisibleCornerBoxAreRendered() {
        val visible = (0 until 9).filter { i ->
            radialItemVisible(radialItemOffset(i, itemCount = 9, rotationDegrees = 0f, radius = 90f), wheelCenter = 120f, visibleSize = 176f)
        }
        assertEquals(listOf(0, 1, 2, 7, 8), visible)
    }

    @Test
    fun selectedIndexWrapsForClockwiseAndCounterclockwiseRotations() {
        assertEquals(1, radialSelectedIndex(itemCount = 6, rotationDegrees = -60f))
        assertEquals(5, radialSelectedIndex(itemCount = 6, rotationDegrees = 60f))
        assertEquals(1, radialSelectedIndex(itemCount = 6, rotationDegrees = 300f))
    }
}
