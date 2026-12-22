package com.partspicker.app

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class UpdateInfo(val version: String, val url: String)

class PartsViewModel(app: Application) : AndroidViewModel(app) {
    private val storage = Storage(app)
    private val sheetsRepository = SheetsRepository()
    private val updateRepository = UpdateRepository()

    var parts by mutableStateOf<List<Part>>(emptyList()); private set
    var savedParts by mutableStateOf<List<SavedPart>>(emptyList()); private set
    var locations by mutableStateOf<List<LocationItem>>(emptyList()); private set
    var modelCodes by mutableStateOf<List<ModelCode>>(emptyList()); private set
    var sheetLinks by mutableStateOf<List<SheetLink>>(emptyList()); private set
    var ignoredDups by mutableStateOf<List<String>>(emptyList()); private set
    var themeMode by mutableStateOf(ThemeMode.AUTO); private set
    var navTransparency by mutableFloatStateOf(0.5f); private set

    var searchQuery by mutableStateOf("")
    var partNumberInput by mutableStateOf("")
    var databasePartInput by mutableStateOf("")
    var pendingScannedRawValue by mutableStateOf("")
    var scanReviewMessage by mutableStateOf("")
    var locationInput by mutableStateOf("")
    var locationLocked by mutableStateOf(false)
    var formError by mutableStateOf("")
    var focusPartTick by mutableIntStateOf(0); private set

    var pendingDup by mutableStateOf<PendingDup?>(null); private set
    var pendingConflict by mutableStateOf<PendingConflict?>(null); private set
    var showDupView by mutableStateOf(false)
    var locSheetKey by mutableStateOf<String?>(null); private set
    var locSheetConfirming by mutableStateOf(false); private set
    var locArmedPartId by mutableStateOf<String?>(null); private set
    var editingPartId by mutableStateOf<String?>(null)
    var sheetError by mutableStateOf("")
    var backupStatus by mutableStateOf("")

    // --- Google Sheets (through the pasted Apps Script) ---
    var scriptUrl by mutableStateOf(""); private set
    var scriptToken by mutableStateOf(""); private set

    /** null = not checked yet, true = the script answered fine, false = there's a connection problem. */
    var scriptOk by mutableStateOf<Boolean?>(null); private set
    var scriptNote by mutableStateOf(""); private set
    var sheetData by mutableStateOf<SheetData?>(null); private set
    var sheetDataFor by mutableStateOf<String?>(null); private set
    var sheetLoading by mutableStateOf(false); private set
    var addingToSheet by mutableStateOf(false); private set
    var sheetOpStatus by mutableStateOf(""); private set
    var sheetOpFailed by mutableStateOf(false); private set
    var lastAddedRow by mutableIntStateOf(-1); private set

    var updateInfo by mutableStateOf<UpdateInfo?>(null); private set
    private var updateCheckStarted = false

    init {
        parts = storage.loadParts() ?: emptyList()
        savedParts = storage.loadSavedParts()
        if (savedParts.isEmpty() && parts.isNotEmpty()) {
            val now = System.currentTimeMillis()
            savedParts = parts.distinctBy { it.partNumber.trim().uppercase() }.map { SavedPart(it.partNumber, addedAt = now) }
            storage.saveSavedParts(savedParts)
        }

        locations = storage.loadLocations() ?: run {
            val derived = parts.map { it.location }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase() }
                .map { LocationItem(PartsLogic.makeId(), it, "Other locations") }
            storage.saveLocations(derived)
            derived
        }
        modelCodes = storage.loadModelCodes()
        sheetLinks = storage.loadSheetLinks()
        ignoredDups = storage.loadIgnored()
        themeMode = storage.loadTheme()
        navTransparency = storage.loadNavTransparency()
        scriptUrl = storage.loadScriptUrl()
        scriptToken = storage.loadScriptToken()
    }

    fun setTheme(mode: ThemeMode) {
        themeMode = mode
        storage.saveTheme(mode)
    }

    /**
     * Live-updates the nav bar transparency while the slider is dragged (not saved yet).
     * @JvmName avoids a JVM clash with the property's own (private) setter.
     */
    @JvmName("applyNavTransparency")
    fun setNavTransparency(value: Float) {
        navTransparency = value.coerceIn(0f, 1f)
    }

    /** Saves the nav bar transparency once the slider is released. */
    fun saveNavTransparency() {
        storage.saveNavTransparency(navTransparency)
    }

    /**
     * Checks the GitHub "latest release" API once per app session and, if its tag
     * differs from the currently installed version, surfaces an update banner.
     * Fails silently (no network, rate-limited, etc.) — this is a nice-to-have, not
     * something that should ever interrupt using the app.
     */
    fun checkForUpdate(currentVersion: String) {
        if (updateCheckStarted) return
        updateCheckStarted = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val (tag, htmlUrl) = updateRepository.fetchLatestRelease()
                if (isNewerVersion(tag, currentVersion)) {
                    withContext(Dispatchers.Main) {
                        updateInfo = UpdateInfo(tag, htmlUrl)
                    }
                }
            } catch (_: Exception) {
                // No connectivity, rate-limited, or no releases yet — just skip it.
            }
        }
    }

    /**
     * Tapping the version number: checks every single time and reports the outcome via
     * [onResult] (shown as a toast). A newer version also raises the update banner.
     */
    fun checkForUpdateNow(currentVersion: String, onResult: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val message = try {
                val (tag, htmlUrl) = updateRepository.fetchLatestRelease()
                if (isNewerVersion(tag, currentVersion)) {
                    withContext(Dispatchers.Main) { updateInfo = UpdateInfo(tag, htmlUrl) }
                    "Update available — v$tag"
                } else {
                    "You're up to date (v$currentVersion)"
                }
            } catch (_: Exception) {
                "Couldn't check for updates"
            }
            withContext(Dispatchers.Main) { onResult(message) }
        }
    }

    fun dismissUpdateBanner() { updateInfo = null }

    /** A sensible default name for the next sheet link: "Sheet1", "Sheet2", ... */
    fun suggestNextSheetName(): String {
        var n = sheetLinks.size + 1
        val used = sheetLinks.map { it.name.lowercase() }.toHashSet()
        while ("sheet$n".lowercase() in used) n++
        return "Sheet$n"
    }

    fun addSheetLink(name: String, url: String): Boolean {
        val n = name.trim().ifEmpty { suggestNextSheetName() }
        val u = url.trim()
        if (u.isEmpty()) {
            sheetError = "Paste a Google Sheets link."
            return false
        }
        if (!isValidGoogleSheetsUrl(u)) {
            sheetError = "Use a valid HTTPS Google Sheets link."
            return false
        }
        sheetError = ""
        val id = PartsLogic.makeId()
        val autoName = name.trim().isEmpty()
        sheetLinks = sheetLinks + SheetLink(id, n, u)
        storage.saveSheetLinks(sheetLinks)

        // Google Sheets exposes the document title in its HTML page title when
        // the link is accessible. Fetch it in the background so adding stays fast.
        if (autoName) {
            viewModelScope.launch(Dispatchers.IO) {
                val fetchedName = fetchGoogleSheetTitle(u)
                if (!fetchedName.isNullOrBlank()) {
                    withContext(Dispatchers.Main) {
                        val current = sheetLinks.firstOrNull { it.id == id } ?: return@withContext
                        // Do not overwrite a name the user has already edited.
                        if (current.name == n) {
                            sheetLinks = sheetLinks.map {
                                if (it.id == id) it.copy(name = fetchedName) else it
                            }
                            storage.saveSheetLinks(sheetLinks)
                        }
                    }
                }
            }
        }
        return true
    }

    private fun fetchGoogleSheetTitle(url: String): String? {
        return try {
            val connection = java.net.URL(url).openConnection() as java.net.HttpURLConnection
            connection.instanceFollowRedirects = true
            connection.connectTimeout = 10000
            connection.readTimeout = 10000
            connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36")
            try {
                val html = connection.inputStream.bufferedReader().use { it.readText() }
                val rawTitle = Regex("(?is)<title[^>]*>\\s*(.*?)\\s*</title>")
                    .find(html)?.groupValues?.getOrNull(1) ?: return null
                val title = rawTitle
                    .replace(Regex("(?i)\\s*[-|–]\\s*Google Sheets\\s*$"), "")
                    .replace("&amp;", "&")
                    .replace("&quot;", "\\\"")
                    .replace("&#39;", "'")
                    .replace("&lt;", "<")
                    .replace("&gt;", ">")
                    .trim()
                title.takeIf { it.isNotBlank() && !it.equals("Google Sheets", true) }
            } finally {
                connection.disconnect()
            }
        } catch (_: Exception) {
            null
        }
    }

    fun updateSheetLink(id: String, name: String, url: String) {
        val n = name.trim()
        val u = url.trim()
        if (n.isEmpty() || !isValidGoogleSheetsUrl(u)) {
            sheetError = "Use a valid HTTPS Google Sheets link."
            return
        }
        sheetError = ""
        sheetLinks = sheetLinks.map { if (it.id == id) it.copy(name = n, url = u) else it }
        storage.saveSheetLinks(sheetLinks)
    }

    fun deleteSheetLink(id: String) {
        sheetLinks = sheetLinks.filter { it.id != id }
        storage.saveSheetLinks(sheetLinks)
    }

    /** Replaces the input boxes (name, column and grid position) of one sheet. */
    fun updateSheetFields(id: String, fields: List<SheetField>) {
        sheetLinks = sheetLinks.map { if (it.id == id) it.copy(fields = fields) else it }
        storage.saveSheetLinks(sheetLinks)
    }

    // ---------------- Google Sheets bridge ----------------

    /**
     * Saves a new/changed Apps Script web-app URL. Only the link changes — sheets, boxes and
     * layouts are left exactly as they are. The connection is re-tested straight away.
     */
    fun saveScriptUrl(url: String) {
        val candidate = url.trim()
        if (!isAllowedAppsScriptUrl(candidate)) {
            scriptOk = false
            scriptNote = "Use the HTTPS web-app URL from script.google.com."
            return
        }
        scriptUrl = candidate
        storage.saveScriptUrl(scriptUrl)
        scriptOk = null
        scriptNote = ""
        testScript()
    }

    /** Creates the private token the first time it's needed; the same one is baked into the copied script. */
    fun ensureScriptToken(): String {
        if (scriptToken.isBlank()) {
            scriptToken = UUID.randomUUID().toString().replace("-", "")
            storage.saveScriptToken(scriptToken)
        }
        return scriptToken
    }

    private fun noteScript(ok: Boolean, note: String) {
        scriptOk = ok
        scriptNote = note
    }

    /** Network failures and a wrong token mean the connection is broken; sheet-level errors don't. */
    private fun isConnectionProblem(e: Exception): Boolean {
        if (e is java.io.IOException) return true
        val m = e.message.orEmpty()
        return m.startsWith("Wrong token") || m.contains("didn't answer properly")
    }

    /**
     * Quick health check of the Google connection (the status dot). Asks the script for a sheet
     * that doesn't exist: any JSON answer other than "Wrong token" proves the script is reachable
     * and the token matches. Nothing is read or written.
     */
    fun testScript() {
        if (scriptUrl.isBlank()) {
            noteScript(false, "Not connected yet.")
            return
        }
        val token = scriptToken
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val res = callScript(mapOf("token" to token, "action" to "read", "id" to "", "gid" to ""))
                val err = res.optString("error", "")
                withContext(Dispatchers.Main) {
                    if (err.startsWith("Wrong token")) {
                        noteScript(false, "The script's token doesn't match. Tap Copy script, paste it into your script again and redeploy.")
                    } else {
                        noteScript(true, "")
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { noteScript(false, friendlyError(e)) }
            }
        }
    }

    private fun reportSheetOp(text: String, failed: Boolean) {
        sheetOpStatus = text
        sheetOpFailed = failed
    }

    private fun friendlyError(e: Exception): String = when (e) {
        is java.net.UnknownHostException,
        is java.net.ConnectException,
        is java.net.SocketTimeoutException -> "Couldn't reach Google. Check your internet connection."
        else -> e.message?.takeIf { it.isNotBlank() } ?: "Something went wrong."
    }

    /** Calls the Apps Script transport. Blocking — call off the main thread. */
    private fun callScript(params: Map<String, String>): JSONObject =
        sheetsRepository.call(scriptUrl, params)

    /** First time a sheet loads with no boxes yet: make one per header cell (up to 5). */
    private fun seedFieldsIfNeeded(sheetId: String, values: List<List<String>>) {
        val current = sheetLinks.firstOrNull { it.id == sheetId } ?: return
        if (current.fields.isNotEmpty()) return
        val header = values.firstOrNull() ?: return
        val defaults = header.withIndex()
            .filter { it.value.isNotBlank() }
            .take(5)
            .map { SheetField(it.value.trim(), it.index + 1) }
        if (defaults.isNotEmpty()) updateSheetFields(sheetId, defaults)
    }

    /** Fetches the latest contents of a sheet from Google. */
    fun loadSheet(sheet: SheetLink, keepStatus: Boolean = false) {
        if (sheetDataFor != sheet.id) {
            sheetData = null
            lastAddedRow = -1
        }
        if (!keepStatus) reportSheetOp("", false)
        if (scriptUrl.isBlank()) {
            reportSheetOp("Connect Google first (Sheets screen → status dot).", true)
            return
        }
        val id = sheetIdOf(sheet.url)
        if (id == null) {
            reportSheetOp("That doesn't look like a Google Sheets link.", true)
            return
        }
        sheetLoading = true
        val gid = sheetGidOf(sheet.url) ?: ""
        val token = scriptToken
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val res = callScript(mapOf("token" to token, "action" to "read", "id" to id, "gid" to gid))
                if (!res.optBoolean("ok")) throw IllegalStateException(res.optString("error", "Unknown error"))
                val arr = res.getJSONArray("values")
                val values = List(arr.length()) { r ->
                    val row = arr.getJSONArray(r)
                    List(row.length()) { col -> row.optString(col, "") }
                }
                val data = SheetData(res.optString("title", ""), res.optString("tab", ""), values)
                withContext(Dispatchers.Main) {
                    sheetData = data
                    sheetDataFor = sheet.id
                    sheetLoading = false
                    noteScript(true, "")
                    seedFieldsIfNeeded(sheet.id, values)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    sheetLoading = false
                    if (isConnectionProblem(e)) noteScript(false, friendlyError(e)) else noteScript(true, "")
                    reportSheetOp(friendlyError(e), true)
                }
            }
        }
    }

    /**
     * Writes one entry (a value per input box, in order) into the first empty row of the
     * sheet, then reloads the sheet. [onResult] tells the screen whether it worked.
     */
    fun addToSheet(sheet: SheetLink, values: List<String>, onResult: (Boolean) -> Unit) {
        // Guard at the state owner as well as in the UI: rapid taps cannot start two writes.
        if (addingToSheet) return
        if (scriptUrl.isBlank()) {
            reportSheetOp("Connect Google first (Sheets screen → status dot).", true)
            onResult(false)
            return
        }
        val id = sheetIdOf(sheet.url)
        if (id == null) {
            reportSheetOp("That doesn't look like a Google Sheets link.", true)
            onResult(false)
            return
        }
        if (sheet.fields.isEmpty()) {
            reportSheetOp("Add at least one box first (pencil icon).", true)
            onResult(false)
            return
        }
        if (values.all { it.isBlank() }) {
            reportSheetOp("Fill in at least one box.", true)
            onResult(false)
            return
        }
        addingToSheet = true
        reportSheetOp("", false)
        val token = scriptToken
        val gid = sheetGidOf(sheet.url) ?: ""
        val cols = JSONArray(sheet.fields.map { it.col }).toString()
        val vals = JSONArray(values.map { it.trim() }).toString()
        val fingerprintSource = "$id|$gid|$cols|$vals"
        val fingerprint = java.security.MessageDigest.getInstance("SHA-256")
            .digest(fingerprintSource.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val pending = storage.loadPendingSheetRequest()
        val requestId = if (pending?.first == fingerprint) {
            pending.second
        } else {
            UUID.randomUUID().toString().also { storage.savePendingSheetRequest(fingerprint, it) }
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val res = callScript(
                    mapOf(
                        "token" to token, "action" to "add", "id" to id, "gid" to gid,
                        "cols" to cols, "vals" to vals, "requestId" to requestId
                    )
                )
                if (!res.optBoolean("ok")) throw IllegalStateException(res.optString("error", "Unknown error"))
                val row = res.optInt("row", -1)
                withContext(Dispatchers.Main) {
                    addingToSheet = false
                    storage.clearPendingSheetRequest()
                    lastAddedRow = row
                    noteScript(true, "")
                    reportSheetOp("Added to row $row.", false)
                    onResult(true)
                    loadSheet(sheet, keepStatus = true)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    addingToSheet = false
                    if (isConnectionProblem(e)) noteScript(false, friendlyError(e)) else noteScript(true, "")
                    reportSheetOp(friendlyError(e), true)
                    onResult(false)
                }
            }
        }
    }

    /**
     * Writes one value into a single cell on its own fresh row — e.g. a date heading
     * dropped in before the next batch of stock-take entries. [col] is 1-based (A = 1).
     * That row is then off-limits to the next [addToSheet] call too, same as any other
     * row with something in it.
     */
    fun addNote(sheet: SheetLink, col: Int, text: String, onResult: (Boolean) -> Unit) {
        if (scriptUrl.isBlank()) {
            reportSheetOp("Connect Google first (Sheets screen → status dot).", true)
            onResult(false)
            return
        }
        val id = sheetIdOf(sheet.url)
        if (id == null) {
            reportSheetOp("That doesn't look like a Google Sheets link.", true)
            onResult(false)
            return
        }
        val value = text.trim()
        if (col <= 0 || value.isEmpty()) {
            reportSheetOp("Pick a column and type something to add.", true)
            onResult(false)
            return
        }
        addingToSheet = true
        reportSheetOp("", false)
        val token = scriptToken
        val gid = sheetGidOf(sheet.url) ?: ""
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val res = callScript(
                    mapOf(
                        "token" to token, "action" to "note", "id" to id, "gid" to gid,
                        "col" to col.toString(), "text" to value
                    )
                )
                if (!res.optBoolean("ok")) throw IllegalStateException(res.optString("error", "Unknown error"))
                val row = res.optInt("row", -1)
                withContext(Dispatchers.Main) {
                    addingToSheet = false
                    lastAddedRow = row
                    noteScript(true, "")
                    reportSheetOp("Added to row $row.", false)
                    onResult(true)
                    loadSheet(sheet, keepStatus = true)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    addingToSheet = false
                    if (isConnectionProblem(e)) noteScript(false, friendlyError(e)) else noteScript(true, "")
                    reportSheetOp(friendlyError(e), true)
                    onResult(false)
                }
            }
        }
    }

    /**
     * Rewrites the boxed cells of a row that already exists in the sheet (tap a row to edit
     * it), instead of finding a new free row the way [addToSheet] does. An emptied box
     * clears that cell; formulas are still never touched.
     */
    fun updateSheetRow(sheet: SheetLink, row: Int, values: List<String>, onResult: (Boolean) -> Unit) {
        if (scriptUrl.isBlank()) {
            reportSheetOp("Connect Google first (Sheets screen → status dot).", true)
            onResult(false)
            return
        }
        val id = sheetIdOf(sheet.url)
        if (id == null) {
            reportSheetOp("That doesn't look like a Google Sheets link.", true)
            onResult(false)
            return
        }
        if (sheet.fields.isEmpty()) {
            onResult(false)
            return
        }
        addingToSheet = true
        reportSheetOp("", false)
        val token = scriptToken
        val gid = sheetGidOf(sheet.url) ?: ""
        val cols = JSONArray(sheet.fields.map { it.col }).toString()
        val vals = JSONArray(values.map { it.trim() }).toString()
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val res = callScript(
                    mapOf(
                        "token" to token, "action" to "update", "id" to id, "gid" to gid,
                        "row" to row.toString(), "cols" to cols, "vals" to vals
                    )
                )
                if (!res.optBoolean("ok")) throw IllegalStateException(res.optString("error", "Unknown error"))
                withContext(Dispatchers.Main) {
                    addingToSheet = false
                    noteScript(true, "")
                    reportSheetOp("Row $row updated.", false)
                    onResult(true)
                    loadSheet(sheet, keepStatus = true)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    addingToSheet = false
                    if (isConnectionProblem(e)) noteScript(false, friendlyError(e)) else noteScript(true, "")
                    reportSheetOp(friendlyError(e), true)
                    onResult(false)
                }
            }
        }
    }

    /**
     * Bridges a sheet entry into the app's own part database: upserts [partNumber] at
     * [location], and adds [location] to Saved locations if it's new. Used right after a
     * successful [addToSheet] when the sheet has boxes that look like a part number and a
     * location, so one tap fills in both the Google Sheet and the app's own inventory. No
     * conflict dialogs here — unlike [addPart], this is a fast bulk stock-take path, not the
     * main Add-part form.
     */
    fun addPartFromSheet(partNumber: String, location: String) {
        val pn = partNumber.trim()
        val loc = location.trim()
        if (pn.isEmpty() || loc.isEmpty()) return
        val existing = parts.firstOrNull { it.location.equals(loc, ignoreCase = true) }
        parts = if (existing != null) {
            parts.map { if (it.id == existing.id) it.copy(partNumber = pn) else it }
        } else {
            parts + Part(PartsLogic.makeId(), pn, loc)
        }
        storage.saveParts(parts)
        upsertDatabasePart(pn, markUsed = true)
        if (locations.none { it.value.equals(loc, ignoreCase = true) }) {
            locations = locations + LocationItem(PartsLogic.makeId(), loc, "Other locations")
            storage.saveLocations(locations)
        }
    }

    /**
     * Public version of the home screen's next-location logic, for the sheet's location box:
     * steps to the next Saved location after [current] if it is one, else increments the
     * location code itself (same rule [stepLocationNext] uses on the home screen).
     */
    fun nextLocationSuggestion(current: String): String = suggestNextLocation(current)


    // ---------------- Canonical part database ----------------

    private fun partKey(value: String) = value.trim().uppercase().replace(Regex("\\s+"), "")

    private fun upsertDatabasePart(partNumber: String, rawBarcodeValue: String = "", markUsed: Boolean = false) {
        val pn = partNumber.trim()
        if (pn.isEmpty()) return
        val key = partKey(pn)
        val now = System.currentTimeMillis()
        val existing = savedParts.firstOrNull { partKey(it.partNumber) == key }
        savedParts = if (existing == null) {
            savedParts + SavedPart(pn, rawBarcodeValue = rawBarcodeValue, addedAt = now,
                lastUsedAt = if (markUsed) now else 0L, usageCount = if (markUsed) 1 else 0)
        } else savedParts.map { item ->
            if (partKey(item.partNumber) == key) item.copy(
                rawBarcodeValue = rawBarcodeValue.ifBlank { item.rawBarcodeValue },
                lastUsedAt = if (markUsed) now else item.lastUsedAt,
                usageCount = if (markUsed) item.usageCount + 1 else item.usageCount
            ) else item
        }
        storage.saveSavedParts(savedParts)
    }

    fun addDatabasePart(partNumber: String, rawBarcodeValue: String = pendingScannedRawValue): Boolean {
        val pn = partNumber.trim()
        if (!isPlausiblePartNumber(pn)) {
            scanReviewMessage = "Enter a valid part number before adding."
            return false
        }
        val duplicate = savedParts.any { partKey(it.partNumber) == partKey(pn) }
        upsertDatabasePart(pn, rawBarcodeValue = rawBarcodeValue, markUsed = false)
        pendingScannedRawValue = ""
        scanReviewMessage = if (duplicate) "Existing part updated." else "Part added."
        return true
    }

    fun onDatabasePartInputChanged(value: String) {
        databasePartInput = value
        if (pendingScannedRawValue.isNotBlank() && value.trim() != partNumberInput.trim()) {
            pendingScannedRawValue = ""
            scanReviewMessage = "Edited manually. Original scan data was detached."
        }
    }

    private fun isPlausiblePartNumber(value: String): Boolean {
        if (value.length !in 2..64) return false
        if (value.startsWith("http", true) || value.contains("://")) return false
        if (value.any { it.isWhitespace() || it.isISOControl() }) return false
        return value.any { it.isLetterOrDigit() } &&
            value.all { it.isLetterOrDigit() || it in "-_./" }
    }

    /**
     * Parses a scanned payload into a proposed part number without saving it.
     * The user must confirm it with the Database screen's Add button.
     */
    fun saveScannedValue(rawValue: String): Boolean {
        val raw = rawValue.trim()
        if (raw.isEmpty()) return false

        val proposed = extractScannedPartNumber(raw)
        if (proposed.isEmpty()) return false

        if (!isPlausiblePartNumber(proposed)) {
            scanReviewMessage = "Barcode detected, but no reliable part number could be identified."
            return false
        }
        databasePartInput = proposed
        partNumberInput = proposed
        pendingScannedRawValue = raw
        scanReviewMessage = "Review the extracted part number before adding."
        return true
    }

    private fun extractScannedPartNumber(raw: String): String {
        val gs1Match = Regex("""^(?:\]C1)?(?:\(01\)|01)(\d{14})""")
            .find(raw)
            ?.groupValues
            ?.getOrNull(1)
        if (!gs1Match.isNullOrBlank()) return gs1Match

        val segments = raw
            .replace(Regex("[\\u001D\\u001E\\u001F\\r\\n\\t|/]+"), " ")
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }

        if (segments.isEmpty()) return ""
        val prefixedPart = segments.firstOrNull {
            it.matches(Regex("(?i)(?:1P|P)[A-Z0-9][A-Z0-9._-]*"))
        }
        if (prefixedPart != null) {
            return prefixedPart.replaceFirst(Regex("(?i)^1?P"), "")
        }

        val first = segments.first()
        if (first.startsWith("http://", true) ||
            first.startsWith("https://", true) ||
            first.startsWith("www.", true) ||
            first.startsWith("mailto:", true) ||
            first.contains("@")
        ) return ""

        return first.takeIf { isPlausiblePartNumber(it) }.orEmpty()
    }

    fun updateDatabasePart(oldPartNumber: String, newPartNumber: String, name: String): Boolean {
        val oldKey = partKey(oldPartNumber)
        val pn = newPartNumber.trim()
        if (pn.isEmpty()) return false
        val newKey = partKey(pn)
        if (savedParts.any { partKey(it.partNumber) == newKey && partKey(it.partNumber) != oldKey }) return false
        val now = System.currentTimeMillis()
        if (savedParts.none { partKey(it.partNumber) == oldKey }) return false
        savedParts = savedParts.map { if (partKey(it.partNumber) == oldKey) it.copy(partNumber = pn, name = name.trim(), editedAt = now) else it }
        parts = parts.map { if (partKey(it.partNumber) == oldKey) it.copy(partNumber = pn) else it }
        storage.saveSavedParts(savedParts)
        storage.saveParts(parts)
        return true
    }

    fun useDatabasePart(partNumber: String) {
        val pn = partNumber.trim()
        if (pn.isEmpty()) return
        upsertDatabasePart(pn, markUsed = true)
        partNumberInput = pn
    }

    fun deleteDatabasePart(partNumber: String) {
        val key = partKey(partNumber)
        if (parts.any { partKey(it.partNumber) == key }) return
        savedParts = savedParts.filterNot { partKey(it.partNumber) == key }
        storage.saveSavedParts(savedParts)
    }

    // ---------------- Parts ----------------

    fun addPart() {
        val pn = partNumberInput.trim()
        val loc = locationInput.trim()
        if (pn.isEmpty() || loc.isEmpty()) {
            formError = "Enter both a part number and a location."
            return
        }
        formError = ""

        val elsewhere = parts
            .filter { it.partNumber.equals(pn, true) && !it.location.equals(loc, true) }
            .map { it.location }
            .distinctBy { it.lowercase() }
        // When the location is locked, don't interrupt with "this part is already
        // elsewhere, add it here too?" either — just add it straight away, same as
        // the existing-part-at-this-location prompt below.
        if (elsewhere.isNotEmpty() && !locationLocked) {
            pendingDup = PendingDup(pn, loc, elsewhere)
            return
        }
        continueAdd(pn, loc)
    }

    private fun continueAdd(pn: String, loc: String) {
        val existing = parts.firstOrNull { it.location.equals(loc, true) }
        // When the location is locked, the user is deliberately adding several parts
        // to the same location in a row — skip the "already has a part here" prompt
        // and just add it straight away instead of asking every time.
        if (existing != null && !locationLocked) {
            pendingConflict = PendingConflict(pn, loc, existing.partNumber)
            return
        }
        finalizeAdd(pn, loc)
    }

    private fun finalizeAdd(pn: String, loc: String) {
        upsertDatabasePart(pn, markUsed = true)
        parts = parts + Part(PartsLogic.makeId(), pn, loc)
        storage.saveParts(parts)
        resetFormAfterAdd(loc)
    }

    /**
     * Next-location suggestion after an add. If the just-used location is one of the
     * Saved locations, step to the next entry in that saved list (spreadsheet-style:
     * press Enter, move to the next saved row). If it isn't a saved location (or it's
     * the last one in the list), fall back to incrementing the location code itself.
     */
    private fun suggestNextLocation(current: String): String {
        val idx = locations.indexOfFirst { it.value.equals(current, ignoreCase = true) }
        if (idx != -1) {
            locations.getOrNull(idx + 1)?.let { return it.value }
        }
        return PartsLogic.nextLocationAfter(current)
    }

    /** Mirror of [suggestNextLocation], stepping back instead of forward. */
    private fun suggestPrevLocation(current: String): String {
        val idx = locations.indexOfFirst { it.value.equals(current, ignoreCase = true) }
        if (idx > 0) {
            locations.getOrNull(idx - 1)?.let { return it.value }
        }
        return PartsLogic.prevLocationBefore(current)
    }

    /** Manually step the Location field forward, via the arrow button — doesn't add a part. */
    fun stepLocationNext() {
        val cur = locationInput.trim()
        if (cur.isEmpty()) return
        locationInput = suggestNextLocation(cur)
    }

    /** Manually step the Location field back, via the arrow button — doesn't add a part. */
    fun stepLocationPrev() {
        val cur = locationInput.trim()
        if (cur.isEmpty()) return
        locationInput = suggestPrevLocation(cur)
    }

    private fun resetFormAfterAdd(loc: String) {
        partNumberInput = ""
        // When the location is locked, keep it as-is so multiple parts can be
        // added to the same location in a row without retyping it.
        locationInput = if (locationLocked) loc else suggestNextLocation(loc)
        focusPartTick++
    }

    fun cancelDupAdd() { pendingDup = null }

    fun confirmDupAdd() {
        val p = pendingDup ?: return
        pendingDup = null
        continueAdd(p.partNumber, p.location)
    }

    fun cancelConflict() { pendingConflict = null }

    fun conflictAddAnyway() {
        val p = pendingConflict ?: return
        pendingConflict = null
        finalizeAdd(p.partNumber, p.location)
    }

    fun conflictReplace() {
        val p = pendingConflict ?: return
        pendingConflict = null
        val existing = parts.firstOrNull { it.location.equals(p.location, true) }
        if (existing != null) {
            parts = parts.map { if (it.id == existing.id) it.copy(partNumber = p.partNumber) else it }
            storage.saveParts(parts)
            upsertDatabasePart(p.partNumber, markUsed = true)
        }
        resetFormAfterAdd(p.location)
    }

    fun openLocSheet(location: String) {
        locSheetKey = location.lowercase()
        locSheetConfirming = false
        locArmedPartId = null
        editingPartId = null
    }

    fun closeLocSheet() {
        locSheetKey = null
        locSheetConfirming = false
        locArmedPartId = null
        editingPartId = null
    }

    fun onLocDeleteTap() {
        if (!locSheetConfirming) {
            locSheetConfirming = true
            locArmedPartId = null
            return
        }
        val key = locSheetKey ?: return
        parts = parts.filter { it.location.lowercase() != key }
        storage.saveParts(parts)
        closeLocSheet()
    }

    fun onLocPartDeleteTap(id: String) {
        locSheetConfirming = false
        if (locArmedPartId != id) {
            locArmedPartId = id
            return
        }
        locArmedPartId = null
        parts = parts.filter { it.id != id }
        storage.saveParts(parts)
    }

    /** Toggles inline-edit mode for a part row inside the Location sheet. */
    fun startEditingPart(id: String) {
        locArmedPartId = null
        editingPartId = if (editingPartId == id) null else id
    }

    fun stopEditingPart() { editingPartId = null }

    /** Saves edits made to a part (part number, location, variant) from the Location sheet. */
    fun updatePart(id: String, partNumber: String, location: String, variant: String) {
        val pn = partNumber.trim()
        val loc = location.trim()
        if (pn.isEmpty() || loc.isEmpty()) return
        parts = parts.map { if (it.id == id) it.copy(partNumber = pn, location = loc, variant = variant.trim()) else it }
        storage.saveParts(parts)
        upsertDatabasePart(pn, markUsed = true)
        editingPartId = null
        // If the part moved to a different location, the sheet should now reflect that.
        locSheetKey = loc.lowercase()
    }

    fun ignoreDuplicate(key: String) {
        if (key !in ignoredDups) {
            ignoredDups = ignoredDups + key
            storage.saveIgnored(ignoredDups)
        }
    }

    fun restoreIgnored() {
        ignoredDups = emptyList()
        storage.saveIgnored(ignoredDups)
    }

    /**
     * Resolves a duplicate group: keeps [partNumber] only at [keepLocation] and removes
     * every other entry of that same part number from all its other locations.
     */
    fun resolveDuplicateToLocation(partNumber: String, keepLocation: String) {
        val pnLower = partNumber.lowercase()
        val keepLower = keepLocation.lowercase()
        parts = parts.filter { !(it.partNumber.lowercase() == pnLower && it.location.lowercase() != keepLower) }
        storage.saveParts(parts)
    }

    fun addModelCode(code: String, model: String): String? {
        val c = code.trim()
        val m = model.trim()
        if (c.isEmpty() || m.isEmpty()) return "Enter both a code and a model."
        if (modelCodes.any { it.code.equals(c, true) }) return "That code already exists — edit it instead."
        modelCodes = modelCodes + ModelCode(PartsLogic.makeId(), c, m)
        storage.saveModelCodes(modelCodes)
        return null
    }

    fun updateModelCode(id: String, code: String, model: String): Boolean {
        val c = code.trim()
        val m = model.trim()
        if (c.isEmpty() || m.isEmpty()) return false
        if (modelCodes.any { it.id != id && it.code.equals(c, true) }) return false
        modelCodes = modelCodes.map { if (it.id == id) it.copy(code = c, model = m) else it }
        storage.saveModelCodes(modelCodes)
        return true
    }

    fun deleteModelCode(id: String) {
        modelCodes = modelCodes.filter { it.id != id }
        storage.saveModelCodes(modelCodes)
    }

    fun addBulkModelCodes(rows: List<Pair<String, String>>): Pair<Int, Int> {
        var added = 0
        var updated = 0
        var list = modelCodes
        rows.forEach { (code, model) ->
            val existing = list.firstOrNull { it.code.equals(code, true) }
            if (existing != null) {
                list = list.map { if (it.id == existing.id) it.copy(model = model) else it }
                updated++
            } else {
                list = list + ModelCode(PartsLogic.makeId(), code, model)
                added++
            }
        }
        modelCodes = list
        storage.saveModelCodes(list)
        return added to updated
    }

    data class AiImportResult(
        val partsAdded: Int,
        val namesUpdated: Int,
        val locationsAdded: Int,
        val newLocations: Int
    )

    /**
     * Merges AI-imported rows into the canonical part database and location inventory.
     * Existing location assignments are preserved; a blank name never erases a saved name.
     */
    fun importAiParts(rows: List<AiImportRow>): AiImportResult {
        fun key(value: String) = value.trim().uppercase().replace(Regex("\\s+"), "")
        val partList = parts.toMutableList()
        val savedList = savedParts.toMutableList()
        val locationList = locations.toMutableList()
        var partsAdded = 0
        var namesUpdated = 0
        var locationsAdded = 0
        var newLocations = 0
        rows.forEach { row ->
            val pn = row.partNumber.trim()
            if (pn.isBlank()) return@forEach
            val pnKey = key(pn)
            val existingSavedIndex = savedList.indexOfFirst { key(it.partNumber) == pnKey }
            if (existingSavedIndex < 0) {
                savedList.add(SavedPart(partNumber = pn, name = row.partName.trim()))
                partsAdded++
            } else if (row.partName.isNotBlank() && savedList[existingSavedIndex].name != row.partName.trim()) {
                savedList[existingSavedIndex] = savedList[existingSavedIndex].copy(
                    name = row.partName.trim(), editedAt = System.currentTimeMillis()
                )
                namesUpdated++
            }
            val loc = row.location.trim()
            if (loc.isNotBlank()) {
                if (locationList.none { it.value.equals(loc, ignoreCase = true) }) {
                    locationList.add(LocationItem(PartsLogic.makeId(), loc, "Other locations"))
                    newLocations++
                }
                val assignmentExists = partList.any {
                    key(it.partNumber) == pnKey && it.location.equals(loc, ignoreCase = true)
                }
                if (!assignmentExists) {
                    partList.add(Part(PartsLogic.makeId(), pn, loc))
                    locationsAdded++
                }
            }
        }
        if (partsAdded > 0 || namesUpdated > 0) {
            savedParts = savedList
            storage.saveSavedParts(savedParts)
        }
        if (locationsAdded > 0) {
            parts = partList
            storage.saveParts(parts)
        }
        if (newLocations > 0) {
            locations = locationList
            storage.saveLocations(locations)
        }
        return AiImportResult(partsAdded, namesUpdated, locationsAdded, newLocations)
    }

    fun addLocations(codes: List<String>, group: String): Pair<Int, Int> {
        val existing = locations.map { it.value.lowercase() }.toHashSet()
        val fresh = ArrayList<LocationItem>()
        var skipped = 0
        codes.forEach { code ->
            if (!existing.add(code.lowercase())) {
                skipped++
            } else {
                fresh.add(LocationItem(PartsLogic.makeId(), code, group))
            }
        }
        locations = locations + fresh
        storage.saveLocations(locations)
        return fresh.size to skipped
    }

    fun deleteLocation(id: String) {
        locations = locations.filter { it.id != id }
        storage.saveLocations(locations)
    }

    fun deleteLocationGroup(group: String) {
        locations = locations.filterNot { it.group.ifEmpty { "Other locations" } == group }
        storage.saveLocations(locations)
    }

    fun deleteLocations(ids: Set<String>) {
        locations = locations.filterNot { it.id in ids }
        storage.saveLocations(locations)
    }

    fun exportBackup(uri: Uri) {
        try {
            val output = getApplication<Application>().contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("Could not create the backup file.")
            output.use { it.write(storage.exportBundle().toByteArray()) }
            backupStatus = "Backup saved."
        } catch (e: Exception) {
            backupStatus = "Export failed: ${e.message}"
        }
    }

    fun importBackup(uri: Uri) {
        try {
            val text = getApplication<Application>().contentResolver.openInputStream(uri)
                ?.bufferedReader()?.use { it.readText() } ?: return
            storage.importBundle(text)
            parts = storage.loadParts() ?: emptyList()
            savedParts = storage.loadSavedParts()
            locations = storage.loadLocations() ?: emptyList()
            modelCodes = storage.loadModelCodes()
            ignoredDups = storage.loadIgnored()
            themeMode = storage.loadTheme()
            navTransparency = storage.loadNavTransparency()
            // Google Sheets links and credentials are intentionally left unchanged.
            backupStatus = "Backup restored."
        } catch (e: Exception) {
            backupStatus = "Restore failed: ${e.message}"
        }
    }
}
