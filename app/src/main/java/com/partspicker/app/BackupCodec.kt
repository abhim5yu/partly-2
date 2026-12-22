package com.partspicker.app

import org.json.JSONArray
import org.json.JSONObject

/**
 * Validates manual backups before Storage writes anything.
 * Google Sheets links and credentials are intentionally not portable backup data.
 */
object BackupCodec {
    private val exportKeys = setOf(
        Storage.KEY_PARTS,
        Storage.KEY_PART_DATABASE,
        Storage.KEY_LOCATIONS,
        Storage.KEY_MODELS,
        Storage.KEY_BUMPERS,
        Storage.KEY_IGNORED,
        Storage.KEY_THEME,
        Storage.KEY_NAV_GLASS
    )

    fun exportBundle(values: Map<String, String>): String {
        val output = JSONObject()
        exportKeys.forEach { key -> values[key]?.let { output.put(key, it) } }
        return output.toString(2)
    }

    fun parseImport(json: String): Map<String, String> {
        try {
            val input = JSONObject(json)
            val output = linkedMapOf<String, String>()

            exportKeys.forEach { key ->
                if (!input.has(key) || input.isNull(key)) return@forEach
                val value = input.getString(key)
                when (key) {
                    Storage.KEY_PARTS -> validateObjects(value, "id", "partNumber", "location")
                    Storage.KEY_PART_DATABASE -> validateObjects(value, "partNumber")
                    Storage.KEY_LOCATIONS -> validateObjects(value, "id", "value")
                    Storage.KEY_MODELS -> validateObjects(value, "id", "code", "model")
                    Storage.KEY_BUMPERS -> validateObjects(value, "id", "make", "model", "partNumber")
                    Storage.KEY_IGNORED -> validateStrings(value)
                    Storage.KEY_THEME -> require(ThemeMode.values().any { it.name == value }) {
                        "Invalid theme setting."
                    }
                    Storage.KEY_NAV_GLASS -> {
                        val transparency = value.toFloatOrNull()
                        require(transparency != null && transparency.isFinite() && transparency in 0f..1f) {
                            "Invalid navigation transparency."
                        }
                    }
                }
                output[key] = value
            }

            require(output.isNotEmpty()) { "This backup contains no supported data." }
            return output
        } catch (e: IllegalArgumentException) {
            throw e
        } catch (e: Exception) {
            throw IllegalArgumentException("This backup file is invalid.", e)
        }
    }

    private fun validateObjects(raw: String, vararg required: String) {
        val array = JSONArray(raw)
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index)
                ?: throw IllegalArgumentException("Backup contains an invalid data entry.")
            required.forEach { key ->
                require(item.has(key) && !item.isNull(key) && item.opt(key) is String && item.optString(key).isNotBlank()) {
                    "Backup contains an incomplete data entry."
                }
            }
        }
    }

    private fun validateStrings(raw: String) {
        val array = JSONArray(raw)
        for (index in 0 until array.length()) {
            require(array.opt(index) is String) { "Backup contains an invalid ignored-item entry." }
        }
    }
}
