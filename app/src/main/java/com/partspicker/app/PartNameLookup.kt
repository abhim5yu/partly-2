package com.partspicker.app

/** Local-only part-name resolution. No network calls, API keys, or usage credits. */
internal object PartNameLookup {
    fun normalize(value: String): String =
        value.trim().uppercase().replace(Regex("\\s+"), "")

    fun findName(
        partNumber: String,
        savedParts: List<SavedPart>,
        catalogueNames: Map<String, String>
    ): String? {
        val key = normalize(partNumber)
        if (key.isEmpty()) return null

        val savedName = savedParts.firstOrNull { normalize(it.partNumber) == key }
            ?.name?.trim()?.takeIf { it.isNotEmpty() }
        if (savedName != null) return savedName

        return catalogueNames.entries.firstOrNull { normalize(it.key) == key }
            ?.value?.trim()?.takeIf { it.isNotEmpty() }
    }
}
