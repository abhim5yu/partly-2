package com.partspicker.app

import org.json.JSONArray
import org.json.JSONObject

/**
 * Validates manual backups before Storage writes anything.
 */
object BackupCodec {
    private val exportKeys = setOf(
        Storage.KEY_PARTS,
        Storage.KEY_PART_DATABASE,
        Storage.KEY_LOCATIONS,
        Storage.KEY_MODELS,
        Storage.KEY_IGNORED,
        Storage.KEY_THEME,
        Storage.KEY_NAV_GLASS,
        Storage.KEY_PART_CATALOG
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
                    Storage.KEY_IGNORED -> validateStrings(value)
                    Storage.KEY_PART_CATALOG -> validatePartCatalog(value)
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
            validatePartAssignments(output)
            return output
        } catch (e: IllegalArgumentException) {
            throw e
        } catch (e: Exception) {
            throw IllegalArgumentException("This backup file is invalid.", e)
        }
    }

    private fun validatePartCatalog(raw: String) {
        raw.lineSequence().forEach { line ->
            if (line.isNotEmpty()) {
                val separator = line.indexOf('\\t')
                require(separator > 0) { "Backup contains an invalid part catalogue entry." }
            }
        }
    }

    private fun normalize(value: String): String =
        value.trim().uppercase().replace(Regex("\\s+"), "")

    private fun validatePartAssignments(values: Map<String, String>) {
        val rawParts = values[Storage.KEY_PARTS] ?: return
        val rawLocations = values[Storage.KEY_LOCATIONS] ?: return
        val partRows = JSONArray(rawParts)
        val locationRows = JSONArray(rawLocations)
        val restrictedLocations = buildSet {
            for (i in 0 until locationRows.length()) {
                val item = locationRows.getJSONObject(i)
                if (item.optBoolean("singlePartOnly", false)) add(normalize(item.getString("value")))
            }
        }
        val assignments = HashSet<String>()
        val occupants = HashMap<String, String>()
        for (i in 0 until partRows.length()) {
            val item = partRows.getJSONObject(i)
            val pn = normalize(item.getString("partNumber"))
            val loc = normalize(item.getString("location"))
            require(assignments.add("$pn|$loc")) {
                "Backup contains the same part number more than once in one location."
            }
            if (loc in restrictedLocations) {
                val previous = occupants.putIfAbsent(loc, pn)
                require(previous == null || previous == pn) {
                    "Backup has more than one part number in a One Part Only location."
                }
            }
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
