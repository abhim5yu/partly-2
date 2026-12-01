package com.partspicker.app

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Reads the latest public GitHub release. */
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
}
