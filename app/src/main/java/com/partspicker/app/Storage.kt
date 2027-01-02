package com.partspicker.app

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

class Storage(context: Context) {
    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        context.getSharedPreferences("parts_picker", Context.MODE_PRIVATE)

    init {
        // Remove legacy Google Sheets configuration and its encrypted token when upgrading.
        prefs.edit()
            .remove("partsPickerSheetLinks")
            .remove("partsPickerScriptUrl")
            .remove("partsPickerScriptToken")
            .apply()
        context.getSharedPreferences("parts_picker_secrets", Context.MODE_PRIVATE)
            .edit().clear().apply()
    }

    private fun <T> readArray(key: String, parse: (JSONObject) -> T): List<T>? {
        val raw = prefs.getString(key, null) ?: return null
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { parse(arr.getJSONObject(it)) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun writeArray(key: String, items: List<JSONObject>) {
        prefs.edit().putString(key, JSONArray(items).toString()).apply()
    }

    fun loadSavedParts(): List<SavedPart> = readArray(KEY_PART_DATABASE) {
        SavedPart(
            partNumber = it.getString("partNumber"),
            name = it.optString("name", ""),
            price = it.optString("price", ""),
            model = it.optString("model", ""),
            variant = it.optString("variant", ""),
            rawBarcodeValue = it.optString("rawBarcodeValue", ""),
            addedAt = it.optLong("addedAt", 0L),
            editedAt = it.optLong("editedAt", 0L),
            lastUsedAt = it.optLong("lastUsedAt", 0L),
            usageCount = it.optInt("usageCount", 0)
        )
    } ?: emptyList()

    fun saveSavedParts(list: List<SavedPart>) = writeArray(KEY_PART_DATABASE, list.map {
        JSONObject().put("partNumber", it.partNumber).put("name", it.name)
            .put("price", it.price).put("model", it.model).put("variant", it.variant).put("rawBarcodeValue", it.rawBarcodeValue).put("addedAt", it.addedAt)
            .put("editedAt", it.editedAt).put("lastUsedAt", it.lastUsedAt)
            .put("usageCount", it.usageCount)
    })

    fun loadParts(): List<Part>? = readArray(KEY_PARTS) {
        Part(
            it.getString("id"),
            it.getString("partNumber"),
            it.getString("location"),
            it.optString("variant", ""),
            it.optLong("addedAt", 0L),
            it.optLong("editedAt", 0L)
        )
    }

    fun saveParts(list: List<Part>) = writeArray(KEY_PARTS, list.map {
        JSONObject()
            .put("id", it.id)
            .put("partNumber", it.partNumber)
            .put("location", it.location)
            .put("variant", it.variant)
            .put("addedAt", it.addedAt)
            .put("editedAt", it.editedAt)
    })

    fun loadLocations(): List<LocationItem>? = readArray(KEY_LOCATIONS) {
        LocationItem(it.getString("id"), it.getString("value"), it.optString("group", "Other locations"), it.optBoolean("singlePartOnly", false))
    }

    fun saveLocations(list: List<LocationItem>) = writeArray(KEY_LOCATIONS, list.map {
        JSONObject().put("id", it.id).put("value", it.value).put("group", it.group).put("singlePartOnly", it.singlePartOnly)
    })

    fun loadModelCodes(): List<ModelCode> = readArray(KEY_MODELS) {
        ModelCode(it.getString("id"), it.getString("code"), it.getString("model"))
    } ?: emptyList()

    fun saveModelCodes(list: List<ModelCode>) = writeArray(KEY_MODELS, list.map {
        JSONObject().put("id", it.id).put("code", it.code).put("model", it.model)
    })

    fun loadIgnored(): List<String> {
        val raw = prefs.getString(KEY_IGNORED, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { arr.getString(it) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveIgnored(list: List<String>) {
        prefs.edit().putString(KEY_IGNORED, JSONArray(list).toString()).apply()
    }

    fun loadTheme(): ThemeMode =
        ThemeMode.values().firstOrNull { it.name == prefs.getString(KEY_THEME, null) } ?: ThemeMode.AUTO

    fun saveTheme(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.name).apply()
    }

    /** How see-through the floating nav bar is (0 = nearly solid, 1 = clearest). */
    fun loadNavTransparency(): Float =
        prefs.getString(KEY_NAV_GLASS, null)?.toFloatOrNull()?.coerceIn(0f, 1f) ?: 0.5f

    fun saveNavTransparency(value: Float) {
        prefs.edit().putString(KEY_NAV_GLASS, value.toString()).apply()
    }

    /** Exports all saved parts data, the separate part catalogue, and appearance preferences. */
    fun exportBundle(): String {
        val values = listOf(
            KEY_PARTS, KEY_PART_DATABASE, KEY_LOCATIONS, KEY_MODELS, KEY_IGNORED, KEY_THEME, KEY_NAV_GLASS
        ).mapNotNull { key -> prefs.getString(key, null)?.let { key to it } }.toMap().toMutableMap()
        values[KEY_PART_CATALOG] = PartCatalog.exportRaw(appContext)
        return BackupCodec.exportBundle(values)
    }

    /** Validates the entire file before committing any preference or catalogue changes. */
    fun importBundle(json: String) {
        val values = BackupCodec.parseImport(json)
        values[KEY_PART_CATALOG]?.let { PartCatalog.restoreRaw(appContext, it) }
        val editor = prefs.edit()
        values.filterKeys { it != KEY_PART_CATALOG }.forEach { (key, value) -> editor.putString(key, value) }
        check(editor.commit()) { "Could not save the restored app data." }
    }

    companion object {
        const val KEY_PARTS = "partsPickerData"
        const val KEY_PART_DATABASE = "partsPickerDatabase"
        const val KEY_LOCATIONS = "partsPickerLocations"
        const val KEY_MODELS = "partsPickerModelCodes"
        const val KEY_IGNORED = "partsPickerIgnoredDuplicates"
        const val KEY_THEME = "partsPickerTheme"
        const val KEY_NAV_GLASS = "partsPickerNavGlass"
        const val KEY_PART_CATALOG = "partsPickerSavedPartCatalog"
    }
}
