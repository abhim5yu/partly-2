package com.partspicker.app.catalog

/**
 * Conservative identity normalization.
 *
 * Whitespace and letter case are presentation differences. Punctuation is retained because
 * punctuation can distinguish real manufacturer part numbers. The original value is always
 * stored separately and must never be replaced with this key.
 */
object PartNumberNormalizer {
    fun canonicalize(raw: String): String =
        raw.trim().uppercase().filterNot(Char::isWhitespace)

    fun isPlausible(raw: String): Boolean {
        val value = raw.trim()
        if (value.length !in 2..64) return false
        if (value.startsWith("http", ignoreCase = true) || "://" in value) return false
        if (value.any { it.isISOControl() }) return false
        return value.any(Char::isLetterOrDigit) &&
            value.all { it.isLetterOrDigit() || it in "-_./" }
    }
}
