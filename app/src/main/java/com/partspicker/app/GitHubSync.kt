package com.partspicker.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import org.json.JSONObject
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.UnknownHostException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.io.IOException
import java.io.OutputStreamWriter
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec

private const val GITHUB_CLIENT_ID = "Ov23lieGF54taylyQ4Dp"
private const val SYNC_URL = "https://partly-parts-sync.abhim-parts-picker.workers.dev/sync"

class GitHubSync(context: Context) {
    private val prefs = context.getSharedPreferences("github_sync_secure", Context.MODE_PRIVATE)
    private val alias = "partly_github_oauth_v1"

    private fun key(): javax.crypto.SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? javax.crypto.SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }

    fun token(): String? = try {
        val packed = Base64.decode(prefs.getString("token", null), Base64.NO_WRAP)
        val iv = packed.copyOfRange(0, 12)
        val encrypted = packed.copyOfRange(12, packed.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        String(cipher.doFinal(encrypted), Charsets.UTF_8)
    } catch (_: Exception) { null }

    fun saveToken(value: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val packed = cipher.iv + cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        check(prefs.edit().putString("token", Base64.encodeToString(packed, Base64.NO_WRAP)).commit())
    }

    fun clearToken() { prefs.edit().remove("token").apply() }

    private suspend fun request(url: String, method: String, body: JSONObject? = null, bearer: String? = null): JSONObject {
        var lastNetworkError: IOException? = null
        for (attempt in 0 until 3) {
            try {
                val connection = URL(url).openConnection() as HttpURLConnection
                try {
                    connection.requestMethod = method
                    connection.connectTimeout = 15000
                    connection.readTimeout = 20000
                    connection.setRequestProperty("Accept", "application/json")
                    connection.setRequestProperty("Content-Type", "application/json")
                    connection.setRequestProperty("User-Agent", "PartsPicker-Android")
                    if (bearer != null) connection.setRequestProperty("Authorization", "Bearer $bearer")
                    if (body != null) {
                        connection.doOutput = true
                        OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { it.write(body.toString()) }
                    }
                    val code = connection.responseCode
                    val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                    val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    val json = if (text.isBlank()) JSONObject() else JSONObject(text)
                    if (code !in 200..299) {
                        throw IllegalStateException(json.optString("error_description", json.optString("error", "Cloudflare request failed (HTTP $code).")))
                    }
                    return json
                } finally { connection.disconnect() }
            } catch (e: UnknownHostException) {
                lastNetworkError = e
            } catch (e: ConnectException) {
                lastNetworkError = e
            } catch (e: NoRouteToHostException) {
                lastNetworkError = e
            } catch (e: SocketTimeoutException) {
                if (method == "GET") lastNetworkError = e else throw IllegalStateException("Cloudflare connection timed out. Check your network and retry.", e)
            } catch (e: IllegalStateException) {
                throw e
            } catch (e: IOException) {
                if (method == "GET") lastNetworkError = e else throw IllegalStateException("Network request failed before a response was received. Check your connection and retry.", e)
            }
            if (attempt < 2) delay(500L shl attempt)
        }
        when (lastNetworkError) {
            is UnknownHostException -> throw IllegalStateException("Cannot resolve partly-parts-sync.abhim-parts-picker.workers.dev. Check your internet connection or Private DNS, then retry. Your local parts were not changed.", lastNetworkError)
            is ConnectException, is NoRouteToHostException -> throw IllegalStateException("Cannot connect to the Parts Picker sync service. Check your network and retry. Your local parts were not changed.", lastNetworkError)
            is SocketTimeoutException -> throw IllegalStateException("The Parts Picker sync service timed out. Your local parts were not changed.", lastNetworkError)
            else -> throw IllegalStateException("Network unavailable. Your local parts were not changed.", lastNetworkError)
        }
    }

    suspend fun signIn(onCode: (String, String) -> Unit): String = withContext(Dispatchers.IO) {
        val body = JSONObject().put("client_id", GITHUB_CLIENT_ID).put("scope", "repo")
        val device = request("https://partly-parts-sync.abhim-parts-picker.workers.dev/oauth/device", "POST", body)
        val deviceCode = device.getString("device_code")
        val userCode = device.getString("user_code")
        val verification = device.optString("verification_uri", "https://github.com/login/device")
        withContext(Dispatchers.Main) { onCode(userCode, verification) }
        var interval = device.optInt("interval", 5).coerceAtLeast(5)
        val expires = System.currentTimeMillis() + device.optLong("expires_in", 900) * 1000L
        while (System.currentTimeMillis() < expires) {
            delay(interval * 1000L)
            try {
                val result = request("https://partly-parts-sync.abhim-parts-picker.workers.dev/oauth/token", "POST",
                    JSONObject().put("client_id", GITHUB_CLIENT_ID).put("device_code", deviceCode)
                        .put("grant_type", "urn:ietf:params:oauth:grant-type:device_code"))
                val token = result.optString("access_token")
                if (token.isNotBlank()) return@withContext token
                when (result.optString("error")) {
                    "authorization_pending" -> Unit
                    "slow_down" -> interval += 5
                    "access_denied" -> throw IllegalStateException("GitHub authorization was denied.")
                    "expired_token" -> throw IllegalStateException("GitHub sign-in code expired. Try again.")
                    else -> throw IllegalStateException(result.optString("error_description", "GitHub sign-in failed."))
                }
            } catch (e: IllegalStateException) {
                if (e.message?.contains("authorization_pending") == true) continue
                if (e.message?.contains("slow_down") == true) { interval += 5; continue }
                throw e
            }
        }
        throw IllegalStateException("GitHub sign-in code expired. Try again.")
    }

    suspend fun username(token: String): String = withContext(Dispatchers.IO) {
        request("https://partly-parts-sync.abhim-parts-picker.workers.dev/oauth/user", "GET", bearer = token).getString("login")
    }

    suspend fun upload(token: String, parts: List<SavedPart>): String = withContext(Dispatchers.IO) {
        if (parts.isEmpty()) return@withContext "No saved parts to upload."
        val remote = remotePartNumbers(token)
        val pending = parts.filter { it.partNumber.trim().uppercase() !in remote }
        if (pending.isEmpty()) {
            return@withContext "All ${parts.size} saved parts are already in GitHub. No duplicates uploaded."
        }
        val batch = pending.take(5000)
        val records = JSONArray()
        batch.forEach { p -> records.put(JSONObject()
            .put("partNumber", p.partNumber).put("name", p.name).put("price", p.price)
            .put("model", p.model).put("variant", p.variant).put("rawBarcodeValue", p.rawBarcodeValue)
            .put("addedAt", p.addedAt).put("editedAt", p.editedAt).put("lastUsedAt", p.lastUsedAt)
            .put("usageCount", p.usageCount)) }
        val response = request(SYNC_URL, "POST", JSONObject().put("parts", records), token)
        val uploaded = response.optInt("count", batch.size)
        val remaining = (pending.size - batch.size).coerceAtLeast(0)
        if (remaining > 0) {
            "Uploaded $uploaded new parts. $remaining parts remain. Tap Upload to send the next batch; your device data stays untouched."
        } else {
            "Uploaded $uploaded new parts. All ${parts.size} saved parts are now in GitHub."
        }
    }

    suspend fun remotePartNumbers(token: String): Set<String> = withContext(Dispatchers.IO) {
        val response = request(SYNC_URL, "GET", bearer = token)
        val records = response.optJSONArray("parts") ?: JSONArray()
        buildSet { for (i in 0 until records.length()) {
            val pn = records.optJSONObject(i)?.optString("partNumber").orEmpty().trim()
            if (pn.isNotBlank()) add(pn.uppercase())
        } }
    }
}
