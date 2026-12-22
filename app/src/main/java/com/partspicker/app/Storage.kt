package com.partspicker.app

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

class Storage(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("parts_picker", Context.MODE_PRIVATE)
    private val secretStorage = SecretStorage(context)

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
            rawBarcodeValue = it.optString("rawBarcodeValue", ""),
            addedAt = it.optLong("addedAt", 0L),
            editedAt = it.optLong("editedAt", 0L),
            lastUsedAt = it.optLong("lastUsedAt", 0L),
            usageCount = it.optInt("usageCount", 0)
        )
    } ?: emptyList()

    fun saveSavedParts(list: List<SavedPart>) = writeArray(KEY_PART_DATABASE, list.map {
        JSONObject().put("partNumber", it.partNumber).put("name", it.name)
            .put("rawBarcodeValue", it.rawBarcodeValue).put("addedAt", it.addedAt)
            .put("editedAt", it.editedAt).put("lastUsedAt", it.lastUsedAt)
            .put("usageCount", it.usageCount)
    })

    fun loadParts(): List<Part>? = readArray(KEY_PARTS) {
        Part(
            it.getString("id"),
            it.getString("partNumber"),
            it.getString("location"),
            it.optString("variant", "")
        )
    }

    fun saveParts(list: List<Part>) = writeArray(KEY_PARTS, list.map {
        JSONObject()
            .put("id", it.id)
            .put("partNumber", it.partNumber)
            .put("location", it.location)
            .put("variant", it.variant)
    })

    fun loadLocations(): List<LocationItem>? = readArray(KEY_LOCATIONS) {
        LocationItem(it.getString("id"), it.getString("value"), it.optString("group", "Other locations"))
    }

    fun saveLocations(list: List<LocationItem>) = writeArray(KEY_LOCATIONS, list.map {
        JSONObject().put("id", it.id).put("value", it.value).put("group", it.group)
    })

    fun loadModelCodes(): List<ModelCode> = readArray(KEY_MODELS) {
        ModelCode(it.getString("id"), it.getString("code"), it.getString("model"))
    } ?: emptyList()

    fun saveModelCodes(list: List<ModelCode>) = writeArray(KEY_MODELS, list.map {
        JSONObject().put("id", it.id).put("code", it.code).put("model", it.model)
    })

    /**
     * Google Sheets used for stock taking — "Sheet1", "Sheet2", etc. — with their input boxes.
     * Box layouts saved before the grid became 8 x 10 (no "gv" marker) were laid out on the old
     * 5-column grid, so they're treated as not placed and get a fresh automatic layout.
     */
    fun loadSheetLinks(): List<SheetLink> = readArray(KEY_SHEETS) { o ->
        val fa = o.optJSONArray("fields")
        val fields = if (fa == null) emptyList() else List(fa.length()) { i ->
            val f = fa.getJSONObject(i)
            val currentGrid = f.has("gv")
            SheetField(
                label = f.optString("label", ""),
                col = f.optInt("col", 1),
                id = f.optString("id", PartsLogic.makeId()),
                gx = if (currentGrid) f.optInt("gx", -1) else -1,
                gy = if (currentGrid) f.optInt("gy", 0) else 0,
                gw = if (currentGrid) f.optInt("gw", 0) else 0,
                gh = if (currentGrid) f.optInt("gh", 1) else 1
            )
        }
        SheetLink(o.getString("id"), o.getString("name"), o.getString("url"), fields)
    } ?: emptyList()

    fun saveSheetLinks(list: List<SheetLink>) = writeArray(KEY_SHEETS, list.map { s ->
        JSONObject()
            .put("id", s.id)
            .put("name", s.name)
            .put("url", s.url)
            .put("fields", JSONArray(s.fields.map { f ->
                JSONObject()
                    .put("label", f.label)
                    .put("col", f.col)
                    .put("id", f.id)
                    .put("gv", GRID_VERSION)
                    .put("gx", f.gx)
                    .put("gy", f.gy)
                    .put("gw", f.gw)
                    .put("gh", f.gh)
            }))
    })


    fun loadBumperEntries(): List<BumperEntry> = readArray(KEY_BUMPERS) { o ->
        BumperEntry(
            id = o.getString("id"), make = o.optString("make"), model = o.optString("model"),
            yearRange = o.optString("yearRange"), generation = o.optString("generation"),
            chassisCode = o.optString("chassisCode"), trim = o.optString("trim"),
            pieceType = o.optString("pieceType"), partNumber = o.optString("partNumber"),
            finish = o.optString("finish"), sensorHoles = o.optString("sensorHoles"),
            frontCamera = o.optBoolean("frontCamera"), fogLamp = o.optString("fogLamp"),
            drl = o.optBoolean("drl"), skidPlate = o.optBoolean("skidPlate"),
            accentCutouts = o.optBoolean("accentCutouts"), towHookCap = o.optBoolean("towHookCap"),
            notes = o.optString("notes"), photoUri = o.optString("photoUri")
        )
    } ?: emptyList()

    fun saveBumperEntries(list: List<BumperEntry>) = writeArray(KEY_BUMPERS, list.map { b ->
        JSONObject().put("id", b.id).put("make", b.make).put("model", b.model)
            .put("yearRange", b.yearRange).put("generation", b.generation)
            .put("chassisCode", b.chassisCode).put("trim", b.trim)
            .put("pieceType", b.pieceType).put("partNumber", b.partNumber)
            .put("finish", b.finish).put("sensorHoles", b.sensorHoles)
            .put("frontCamera", b.frontCamera).put("fogLamp", b.fogLamp)
            .put("drl", b.drl).put("skidPlate", b.skidPlate)
            .put("accentCutouts", b.accentCutouts).put("towHookCap", b.towHookCap)
            .put("notes", b.notes).put("photoUri", b.photoUri)
    })

    /** The Google Apps Script web-app URL that lets the app read/write the sheets. */
    fun loadScriptUrl(): String = prefs.getString(KEY_SCRIPT_URL, "") ?: ""

    fun saveScriptUrl(value: String) {
        prefs.edit().putString(KEY_SCRIPT_URL, value).apply()
    }

    /** Private token shared between the app and the pasted script; encrypted at rest. */
    fun loadScriptToken(): String {
        val legacy = prefs.getString(KEY_SCRIPT_TOKEN, null)
        val token = secretStorage.loadToken(legacy)
        if (secretStorage.hasStoredToken()) prefs.edit().remove(KEY_SCRIPT_TOKEN).apply()
        return token
    }

    fun saveScriptToken(value: String) {
        secretStorage.saveToken(value)
        prefs.edit().remove(KEY_SCRIPT_TOKEN).apply()
    }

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

    /** Exports local parts data and preferences, never Google Sheets connection details. */
    fun exportBundle(): String {
        val values = listOf(
            KEY_PARTS, KEY_PART_DATABASE, KEY_LOCATIONS, KEY_MODELS, KEY_BUMPERS, KEY_IGNORED, KEY_THEME, KEY_NAV_GLASS
        ).mapNotNull { key -> prefs.getString(key, null)?.let { key to it } }.toMap()
        return BackupCodec.exportBundle(values)
    }

    /** Validates the entire file before committing any preference changes. */
    fun importBundle(json: String) {
        val values = BackupCodec.parseImport(json)
        val editor = prefs.edit()
        values.forEach { (key, value) -> editor.putString(key, value) }
        editor.apply()
    }

    companion object {
        const val KEY_PARTS = "partsPickerData"
        const val KEY_PART_DATABASE = "partsPickerDatabase"
        const val KEY_LOCATIONS = "partsPickerLocations"
        const val KEY_MODELS = "partsPickerModelCodes"
        const val KEY_BUMPERS = "partsPickerBumperCatalog"
        const val KEY_SHEETS = "partsPickerSheetLinks"
        const val KEY_IGNORED = "partsPickerIgnoredDuplicates"
        const val KEY_THEME = "partsPickerTheme"
        const val KEY_NAV_GLASS = "partsPickerNavGlass"
        const val KEY_SCRIPT_URL = "partsPickerScriptUrl"
        const val KEY_SCRIPT_TOKEN = "partsPickerScriptToken"

        /** Bump when the box grid's size changes (2 = 8 columns x 10 rows). */
        const val GRID_VERSION = 2
    }
}
