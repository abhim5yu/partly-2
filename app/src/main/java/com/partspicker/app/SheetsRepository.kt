package com.partspicker.app

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** HTTP transport for the Google Apps Script bridge. Calls are made from Dispatchers.IO. */
class SheetsRepository {
    fun call(scriptUrl: String, params: Map<String, String>): JSONObject {
        val base = scriptUrl.trim()
        if (base.isEmpty()) throw IllegalStateException("Connect Google first.")

        val body = params.entries.joinToString("&") {
            URLEncoder.encode(it.key, "UTF-8") + "=" + URLEncoder.encode(it.value, "UTF-8")
        }
        val endpoint = URL(base)
        require(endpoint.protocol.equals("https", ignoreCase = true)) {
            "Use a secure HTTPS Google Apps Script URL."
        }
        val connection = endpoint.openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15000
            connection.readTimeout = 60000
            connection.instanceFollowRedirects = true
            connection.doOutput = true
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty(
                "Content-Type",
                "application/x-www-form-urlencoded; charset=UTF-8"
            )
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader()?.use { it.readText() } ?: ""
            return try {
                JSONObject(response)
            } catch (e: Exception) {
                throw IllegalStateException(
                    "The script didn't answer properly. Copy the latest script from the app, redeploy it, and check access is set to Anyone."
                )
            }
        } finally {
            connection.disconnect()
        }
    }
}
