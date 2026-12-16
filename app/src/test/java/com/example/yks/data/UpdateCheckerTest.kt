package com.example.yks.data

import org.junit.Assert.assertEquals
import org.junit.Test

class UpdateCheckerTest {
    @Test
    fun matchingReleaseTagIsUpToDate() {
        val result = evaluateUpdate("0.1", LatestRelease("v0.1", "https://example.com/release"))

        assertEquals(UpdateCheckResult.UpToDate, result)
    }

    @Test
    fun newerNumericReleaseIsAvailable() {
        val result = evaluateUpdate("0.9", LatestRelease("v0.10", "https://example.com/release"))

        assertEquals(
            UpdateCheckResult.UpdateAvailable("0.10", "https://example.com/release"),
            result
        )
    }

    @Test
    fun trailingZeroVersionSegmentsDoNotCreateAnUpdate() {
        val result = evaluateUpdate("0.1", LatestRelease("v0.1.0", "https://example.com/release"))

        assertEquals(UpdateCheckResult.UpToDate, result)
    }

    @Test
    fun malformedReleaseVersionIsNotReportedAsUpToDate() {
        val result = evaluateUpdate("0.1", LatestRelease("vNext", "https://example.com/release"))

        assertEquals(UpdateCheckResult.InvalidVersion, result)
    }
}
