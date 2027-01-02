package com.partspicker.app

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Reads public release and open-PR metadata. ZIP source archives are not installable APKs. */
class UpdateRepository {
    private fun get(url: String): String {
        var lastNetworkError: java.io.IOException? = null
        for (attempt in 0 until 3) {
            try {
                val connection = URL(url).openConnection() as HttpURLConnection
                try {
                    connection.requestMethod = "GET"
                    connection.setRequestProperty("Accept", "application/vnd.github+json")
                    connection.connectTimeout = 10000
                    connection.readTimeout = 10000
                    val code = connection.responseCode
                    val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                    val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    if (code !in 200..299) throw IllegalStateException("Update check failed (HTTP $code).")
                    return body
                } finally { connection.disconnect() }
            } catch (e: java.net.UnknownHostException) {
                lastNetworkError = e
            } catch (e: java.net.ConnectException) {
                lastNetworkError = e
            } catch (e: java.net.NoRouteToHostException) {
                lastNetworkError = e
            } catch (e: java.net.SocketTimeoutException) {
                lastNetworkError = e
            } catch (e: java.io.IOException) {
                lastNetworkError = e
            }
            if (attempt < 2) {
                try { Thread.sleep(500L shl attempt) } catch (e: InterruptedException) {
                    Thread.currentThread().interrupt()
                    throw IllegalStateException("Update check was interrupted.", e)
                }
            }
        }
        if (lastNetworkError is java.net.UnknownHostException) {
            throw IllegalStateException("Cannot resolve the Parts Picker Cloudflare hostname. Check your internet connection or Private DNS.", lastNetworkError)
        }
        throw IllegalStateException("Could not reach the Parts Picker update service. Check your network and retry.", lastNetworkError)
    }

    fun fetchLatestRelease(): Pair<String, String> {
        val json = JSONObject(get("https://partly-parts-sync.abhim-parts-picker.workers.dev/public/latest-release"))
        val tag = json.optString("tag_name", "").removePrefix("v").removePrefix("V")
        val page = json.optString("html_url", "https://github.com/abhim5yu/partly-2/releases")
        return tag to page
    }

    fun fetchLatestOpenPullRequest(): Pair<String, String>? {
        val array = org.json.JSONArray(get("https://partly-parts-sync.abhim-parts-picker.workers.dev/public/latest-pr"))
        if (array.length() == 0) return null
        val pr = array.getJSONObject(0)
        return pr.optString("title", "Open pull request") to pr.optString("html_url", "https://github.com/abhim5yu/partly-2/pulls")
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
