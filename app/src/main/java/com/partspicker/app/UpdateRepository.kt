package com.partspicker.app

import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

/** Reads published stable and PR-preview GitHub releases. */
class UpdateRepository {
    fun fetchLatestRelease(): Pair<String, String> {
        val url = URL("https://api.github.com/repos/abhim5yu/partly-2/releases?per_page=30")
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "GET"
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            connection.connectTimeout = 10000
            connection.readTimeout = 10000
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val releases = JSONArray(body)
            var selectedVersion = ""
            var selectedUrl = "https://github.com/abhim5yu/partly-2/releases"
            var selectedTime = ""
            for (i in 0 until releases.length()) {
                val release = releases.getJSONObject(i)
                if (release.optBoolean("draft", false)) continue
                val tag = release.optString("tag_name", "")
                val version = tag.removePrefix("v").removePrefix("V")
                if (!hasNumericVersion(version)) continue
                val published = release.optString("published_at", "")
                if (selectedVersion.isEmpty() || published > selectedTime) {
                    selectedVersion = version
                    selectedTime = published
                    selectedUrl = release.optString("html_url", selectedUrl)
                }
            }
            if (selectedVersion.isEmpty()) throw IllegalStateException("No published releases")
            return selectedVersion to selectedUrl
        } finally {
            connection.disconnect()
        }
    }
}

private fun hasNumericVersion(value: String): Boolean {
    val core = value.substringBefore('-').substringBefore('+')
    val segments = core.split(".")
    return segments.isNotEmpty() && segments.all { part -> part.isNotEmpty() && part.all(Char::isDigit) }
}

/** Compares numeric version cores; suffixes such as -pr18 identify preview builds. */
internal fun isNewerVersion(latest: String, current: String): Boolean {
    fun parts(value: String): List<Int>? {
        val normalized = value.trim().removePrefix("v").removePrefix("V")
            .substringBefore('-').substringBefore('+')
        if (normalized.isEmpty()) return null
        val segments = normalized.split(".")
        if (segments.any { it.isEmpty() || it.any { ch -> !ch.isDigit() } }) return null
        return segments.map { it.toIntOrNull() ?: return null }
    }

    val latestParts = parts(latest) ?: return false
    val currentParts = parts(current) ?: return false
    for (i in 0 until maxOf(latestParts.size, currentParts.size)) {
        val a = latestParts.getOrElse(i) { 0 }
        val b = currentParts.getOrElse(i) { 0 }
        if (a != b) return a > b
    }
    // For the same numeric version, a preview is not newer than its stable counterpart.
    return false
}
