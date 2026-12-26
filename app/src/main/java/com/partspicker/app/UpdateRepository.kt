package com.partspicker.app

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Reads public release and open-PR metadata. ZIP source archives are not installable APKs. */
class UpdateRepository {
    fun fetchLatestRelease(): Pair<String, String> {
        val url = URL("https://api.github.com/repos/abhim5yu/partly-2/releases/latest")
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "GET"
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.connectTimeout = 8000
            connection.readTimeout = 8000
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val tag = json.optString("tag_name", "").removePrefix("v").removePrefix("V")
            val page = json.optString(
                "html_url",
                "https://github.com/abhim5yu/partly-2/releases"
            )
            return tag to page
        } finally {
            connection.disconnect()
        }
    }
    fun fetchLatestOpenPullRequest(): Pair<String, String>? {
        val url = URL("https://api.github.com/repos/abhim5yu/partly-2/pulls?state=open&sort=updated&direction=desc&per_page=1")
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "GET"
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.connectTimeout = 8000
            connection.readTimeout = 8000
            val array = org.json.JSONArray(connection.inputStream.bufferedReader().use { it.readText() })
            if (array.length() == 0) return null
            val pr = array.getJSONObject(0)
            return pr.optString("title", "Open pull request") to pr.optString("html_url", "https://github.com/abhim5yu/partly-2/pulls")
        } finally { connection.disconnect() }
    }

}

/**
 * Returns true only when [latest] is numerically newer than [current].
 * Release tags may have a leading "v"; missing trailing components are treated as zero.
 * Invalid/non-numeric versions are not offered as updates.
 */
internal fun isNewerVersion(latest: String, current: String): Boolean {
    fun parts(value: String): List<Int>? {
        val normalized = value.trim().removePrefix("v").removePrefix("V")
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
    return false
}
