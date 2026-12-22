package com.example.yks.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

internal data class LatestRelease(val tag: String, val apkUrl: String)

sealed class UpdateCheckResult {
    object Checking : UpdateCheckResult()
    object UpToDate : UpdateCheckResult()
    object InvalidVersion : UpdateCheckResult()
    data class Failed(val message: String? = null) : UpdateCheckResult()
    data class Downloading(val percent: Int? = null) : UpdateCheckResult()
    data class UpdateAvailable(val version: String, val apkUrl: String) : UpdateCheckResult()
}

internal fun evaluateUpdate(currentVersion: String, latestRelease: LatestRelease): UpdateCheckResult {
    val current = parseVersion(currentVersion) ?: return UpdateCheckResult.InvalidVersion
    val latest = parseVersion(latestRelease.tag) ?: return UpdateCheckResult.InvalidVersion

    val segmentCount = maxOf(current.size, latest.size)
    for (index in 0 until segmentCount) {
        val currentPart = current.getOrElse(index) { 0 }
        val latestPart = latest.getOrElse(index) { 0 }
        if (latestPart > currentPart) {
            return UpdateCheckResult.UpdateAvailable(
                version = latestRelease.tag.removePrefix("v").removePrefix("V"),
                apkUrl = latestRelease.apkUrl
            )
        }
        if (latestPart < currentPart) return UpdateCheckResult.UpToDate
    }

    return UpdateCheckResult.UpToDate
}

internal suspend fun fetchLatestRelease(): LatestRelease = withContext(Dispatchers.IO) {
    val connection = URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection
    connection.requestMethod = "GET"
    connection.connectTimeout = REQUEST_TIMEOUT_MS
    connection.readTimeout = REQUEST_TIMEOUT_MS
    connection.setRequestProperty("Accept", "application/vnd.github+json")
    connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")

    try {
        if (connection.responseCode !in 200..299) {
            throw IOException("GitHub release request failed with HTTP ${connection.responseCode}")
        }

        val release = connection.inputStream.bufferedReader(Charsets.UTF_8).use {
            JSONObject(it.readText())
        }
        val tag = release.optString("tag_name")
        val apkUrl = release.optJSONArray("assets")?.let { assets ->
            (0 until assets.length()).mapNotNull { index ->
                assets.optJSONObject(index)?.let { asset ->
                    val name = asset.optString("name")
                    val url = asset.optString("browser_download_url")
                    if (name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()) url else null
                }
            }.firstOrNull()
        } ?: ""
        if (tag.isBlank() || apkUrl.isBlank()) {
            throw IOException("GitHub latest release response is missing tag_name or an APK asset")
        }
        LatestRelease(tag, apkUrl)
    } finally {
        connection.disconnect()
    }
}

private fun parseVersion(version: String): List<Int>? {
    val normalized = version.removePrefix("v").removePrefix("V")
    if (normalized.isBlank()) return null
    val parts = normalized.split(".")
    if (parts.any { part -> part.isEmpty() || part.any { !it.isDigit() } }) return null
    return parts.map { it.toIntOrNull() ?: return null }
}

private const val LATEST_RELEASE_API = "https://api.github.com/repos/FiNelSa/yks-tracker/releases/latest"
private const val REQUEST_TIMEOUT_MS = 8_000
