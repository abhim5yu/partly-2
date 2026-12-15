package com.partspicker.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Encrypts the Apps Script token with a key that never leaves Android Keystore. */
class SecretStorage(context: Context) {
    private val prefs = context.getSharedPreferences("parts_picker_secrets", Context.MODE_PRIVATE)

    fun loadToken(legacyToken: String?): String {
        val encrypted = prefs.getString(TOKEN_KEY, null)
        if (encrypted != null) {
            return try {
                decrypt(encrypted)
            } catch (_: Exception) {
                prefs.edit().remove(TOKEN_KEY).apply()
                ""
            }
        }

        if (legacyToken.isNullOrBlank()) return ""
        return try {
            saveToken(legacyToken)
            legacyToken
        } catch (_: Exception) {
            // Keep the old value usable if this device cannot access Android Keystore.
            legacyToken
        }
    }

    fun hasStoredToken(): Boolean = prefs.contains(TOKEN_KEY)

    /** SoloCatalog credential, encrypted with Android Keystore and separate from the Sheets token. */
    fun loadSoloCatalogKey(): String = try {
        prefs.getString(SOLO_CATALOG_KEY, null)?.let(::decrypt) ?: ""
    } catch (_: Exception) {
        prefs.edit().remove(SOLO_CATALOG_KEY).apply()
        ""
    }

    fun saveSoloCatalogKey(value: String) {
        if (value.isBlank()) prefs.edit().remove(SOLO_CATALOG_KEY).apply()
        else prefs.edit().putString(SOLO_CATALOG_KEY, encrypt(value.trim())).apply()
    }

    fun saveToken(value: String) {
        if (value.isBlank()) {
            prefs.edit().remove(TOKEN_KEY).apply()
        } else {
            prefs.edit().putString(TOKEN_KEY, encrypt(value)).apply()
        }
    }

    private fun encrypt(value: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.iv + cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        return PREFIX + Base64.encodeToString(encrypted, Base64.NO_WRAP)
    }

    private fun decrypt(value: String): String {
        require(value.startsWith(PREFIX)) { "Unsupported encrypted token format." }
        val bytes = Base64.decode(value.removePrefix(PREFIX), Base64.NO_WRAP)
        require(bytes.size > IV_LENGTH) { "Invalid encrypted token." }
        val iv = bytes.copyOfRange(0, IV_LENGTH)
        val payload = bytes.copyOfRange(IV_LENGTH, bytes.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(payload), Charsets.UTF_8)
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val TOKEN_KEY = "appsScriptToken"
        const val SOLO_CATALOG_KEY = "soloCatalogApiKey"
        const val KEY_ALIAS = "parts_picker_apps_script_token"
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val PREFIX = "v1:"
        const val IV_LENGTH = 12
    }
}
