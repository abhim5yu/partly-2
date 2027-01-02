package com.partspicker.app

import android.app.Application
import android.net.Uri
import android.net.ConnectivityManager
import android.net.Network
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class UpdateInfo(val version: String, val url: String, val sourceLabel: String = "Release")

class PartsViewModel(app: Application) : AndroidViewModel(app) {
    private val storage = Storage(app)
    private val updateRepository = UpdateRepository()
    private val githubSync = GitHubSync(app)
    private var autoSyncStarted = false

    // Serialize location snapshots and skip stale writes when the switch is tapped rapidly.
    private val locationSaveMutex = Mutex()
    @Volatile private var locationSaveVersion = 0L

    var parts by mutableStateOf<List<Part>>(emptyList()); private set
    var savedParts by mutableStateOf<List<SavedPart>>(emptyList()); private set
    var locations by mutableStateOf<List<LocationItem>>(emptyList()); private set
    var modelCodes by mutableStateOf<List<ModelCode>>(emptyList()); private set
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
    var formSuccess by mutableStateOf("")
    var focusPartTick by mutableIntStateOf(0); private set
    var locationEntryTick by mutableIntStateOf(0); private set

    var pendingDup by mutableStateOf<PendingDup?>(null); private set
    var pendingConflict by mutableStateOf<PendingConflict?>(null); private set
    var showDupView by mutableStateOf(false)
    var locSheetKey by mutableStateOf<String?>(null); private set
    var locSheetConfirming by mutableStateOf(false); private set
    var locArmedPartId by mutableStateOf<String?>(null); private set
    var editingPartId by mutableStateOf<String?>(null)
    var databaseEditTarget by mutableStateOf<String?>(null)
    var backupStatus by mutableStateOf("")
    var githubSyncStatus by mutableStateOf("")
    var githubUsername by mutableStateOf("")
    var githubDeviceCode by mutableStateOf("")
    var githubVerificationUrl by mutableStateOf("")
    var githubSyncBusy by mutableStateOf(false)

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
        ignoredDups = storage.loadIgnored()
        themeMode = storage.loadTheme()
        navTransparency = storage.loadNavTransparency()
        viewModelScope.launch(Dispatchers.IO) {
            val token = githubSync.token()
            if (!token.isNullOrBlank()) {
                try {
                    val username = githubSync.username(token)
                    withContext(Dispatchers.Main) { githubUsername = username }
                    autoSync()
                } catch (_: Exception) {
                    githubSync.clearToken()
                    withContext(Dispatchers.Main) { githubUsername = ""; githubSyncStatus = "GitHub session expired. Sign in again." }
                }
            }
        }
        try {
            val connectivity = app.getSystemService(Application.CONNECTIVITY_SERVICE) as ConnectivityManager
            connectivity.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) { autoSync() }
            })
        } catch (_: Exception) { }
    }

    private fun autoSync() {
        if (autoSyncStarted) return
        autoSyncStarted = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val token = githubSync.token() ?: return@launch
                val snapshot = withContext(Dispatchers.Main) { savedParts }
                if (snapshot.isNotEmpty()) {
                    val message = githubSync.upload(token, snapshot)
                    withContext(Dispatchers.Main) { githubSyncStatus = message }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { githubSyncStatus = "Auto-sync pending: " + (e.message ?: "network unavailable") }
            } finally { autoSyncStarted = false }
        }
    }

    fun startGitHubSignIn() {
        if (githubSyncBusy) return
        githubSyncBusy = true
        githubSyncStatus = "Waiting for GitHub authorization…"
        viewModelScope.launch {
            try {
                val token = githubSync.signIn { code, url ->
                    githubDeviceCode = code
                    githubVerificationUrl = url
                    githubSyncStatus = "Enter this code on GitHub to authorize Parts Picker."
                }
                withContext(Dispatchers.IO) { githubSync.saveToken(token) }
                githubUsername = withContext(Dispatchers.IO) { githubSync.username(token) }
                githubDeviceCode = ""
                githubSyncStatus = "Signed in as @" + githubUsername + "."
                autoSync()
            } catch (e: Exception) { githubSyncStatus = e.message ?: "GitHub sign-in failed." }
            finally { githubSyncBusy = false }
        }
    }

    fun signOutGitHub() {
        githubSync.clearToken(); githubUsername = ""; githubDeviceCode = ""
        githubSyncStatus = "Signed out. GitHub data was not deleted."
    }

    fun uploadToGitHub() {
        if (githubSyncBusy) return
        githubSyncBusy = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val token = githubSync.token() ?: throw IllegalStateException("Sign in to GitHub first.")
                val snapshot = withContext(Dispatchers.Main) { savedParts }
                val message = githubSync.upload(token, snapshot)
                withContext(Dispatchers.Main) { githubSyncStatus = message }
            } catch (e: Exception) { withContext(Dispatchers.Main) { githubSyncStatus = e.message ?: "Upload failed." } }
            finally { withContext(Dispatchers.Main) { githubSyncBusy = false } }
        }
    }

    fun removeSyncedPartsFromDevice() {
        if (githubSyncBusy) return
        githubSyncBusy = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val token = githubSync.token() ?: throw IllegalStateException("Sign in to GitHub first.")
                val remote = githubSync.remotePartNumbers(token)
                val current = withContext(Dispatchers.Main) { savedParts }
                val remaining = current.filterNot { it.partNumber.trim().uppercase() in remote }
                storage.saveSavedParts(remaining)
                withContext(Dispatchers.Main) {
                    savedParts = remaining
                    githubSyncStatus = "Removed " + (current.size - remaining.size) + " GitHub-synced parts from this device. GitHub data and locations were kept."
                }
            } catch (e: Exception) { withContext(Dispatchers.Main) { githubSyncStatus = e.message ?: "Could not read GitHub data." } }
            finally { withContext(Dispatchers.Main) { githubSyncBusy = false } }
        }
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
            val releaseResult = runCatching { updateRepository.fetchLatestRelease() }
            val prResult = runCatching { updateRepository.fetchLatestOpenPullRequest() }
            val release = releaseResult.getOrNull()
            val pr = prResult.getOrNull()
            val updateError = releaseResult.exceptionOrNull() ?: prResult.exceptionOrNull()
            val message = when {
                release != null && isNewerVersion(release.first, currentVersion) -> {
                    withContext(Dispatchers.Main) { updateInfo = UpdateInfo(release.first, release.second) }
                    "Release update available — v${release.first}" + (pr?.let { " · PR also available: ${it.first}" } ?: "")
                }
                pr != null -> {
                    withContext(Dispatchers.Main) { updateInfo = UpdateInfo(pr.first, pr.second, "Pull request preview") }
                    (if (release == null) "No published release found." else "Release is current (v$currentVersion).") + " PR preview available: ${pr.first}"
                }
                release != null -> "You're up to date (v$currentVersion)"
                else -> "Couldn't check GitHub updates: " + (updateError?.message ?: "The update service returned no usable response.")
            }
            withContext(Dispatchers.Main) { onResult(message) }
        }
    }

    fun dismissUpdateBanner() { updateInfo = null }

    // ---------------- Canonical part database ----------------

    private fun partKey(value: String) = PartsLogic.partKey(value)
    private fun locationKey(value: String) = PartsLogic.locationKey(value)

    private fun upsertDatabasePart(partNumber: String, rawBarcodeValue: String = "", markUsed: Boolean = false, name: String = "", price: String = "", model: String = "", variant: String = "") {
        val pn = partNumber.trim()
        if (pn.isEmpty()) return
        val key = partKey(pn)
        val now = System.currentTimeMillis()
        val matching = savedParts.filter { partKey(it.partNumber) == key }
        val existing = matching.firstOrNull()
        if (existing == null) {
            savedParts = savedParts + SavedPart(pn, name = name.trim(), price = price.trim(),
                model = model.trim(), variant = variant.trim(), rawBarcodeValue = rawBarcodeValue,
                addedAt = now, editedAt = if (name.isNotBlank() || price.isNotBlank() || model.isNotBlank() || variant.isNotBlank()) now else 0L,
                lastUsedAt = if (markUsed) now else 0L, usageCount = if (markUsed) 1 else 0)
        } else {
            // Collapse legacy canonical duplicates without losing populated fields or usage history.
            val merged = matching.drop(1).fold(existing) { kept, duplicate -> kept.copy(
                name = kept.name.ifBlank { duplicate.name }, price = kept.price.ifBlank { duplicate.price },
                model = kept.model.ifBlank { duplicate.model }, variant = kept.variant.ifBlank { duplicate.variant },
                rawBarcodeValue = kept.rawBarcodeValue.ifBlank { duplicate.rawBarcodeValue },
                addedAt = minOf(kept.addedAt, duplicate.addedAt), editedAt = maxOf(kept.editedAt, duplicate.editedAt),
                lastUsedAt = maxOf(kept.lastUsedAt, duplicate.lastUsedAt), usageCount = kept.usageCount + duplicate.usageCount
            ) }
            savedParts = savedParts.filterNot { partKey(it.partNumber) == key } + merged.copy(
                partNumber = existing.partNumber, name = name.trim().ifBlank { merged.name },
                price = price.trim().ifBlank { merged.price }, model = model.trim().ifBlank { merged.model },
                variant = variant.trim().ifBlank { merged.variant },
                rawBarcodeValue = rawBarcodeValue.ifBlank { merged.rawBarcodeValue },
                editedAt = if (name.isNotBlank() || price.isNotBlank() || model.isNotBlank() || variant.isNotBlank()) now else merged.editedAt,
                lastUsedAt = if (markUsed) now else merged.lastUsedAt,
                usageCount = merged.usageCount + if (markUsed) 1 else 0
            )
        }
        storage.saveSavedParts(savedParts)
        autoSync()
    }

    fun addDatabasePart(partNumber: String, rawBarcodeValue: String = pendingScannedRawValue, name: String = "", price: String = "", model: String = "", variant: String = ""): Boolean {
        val pn = partNumber.trim()
        if (!isPlausiblePartNumber(pn)) {
            scanReviewMessage = "Enter a valid part number before adding."
            return false
        }
        val duplicate = savedParts.any { partKey(it.partNumber) == partKey(pn) }
        upsertDatabasePart(pn, rawBarcodeValue = rawBarcodeValue, markUsed = false, name = name, price = price, model = model, variant = variant)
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

    fun updateDatabasePartWithLocations(
        oldPartNumber: String, newPartNumber: String, name: String, price: String,
        model: String, variant: String, locationChanges: List<Pair<String, String>>,
        replaceRestrictedConflict: Boolean = false
    ): DatabaseEditResult {
        val oldKey = partKey(oldPartNumber)
        val pn = newPartNumber.trim().uppercase()
        val newKey = partKey(pn)
        if (!isPlausiblePartNumber(pn)) return DatabaseEditResult(error = "Enter a valid part number.")
        if (savedParts.none { partKey(it.partNumber) == oldKey }) return DatabaseEditResult(error = "Saved part was not found.")
        if (savedParts.any { partKey(it.partNumber) == newKey && partKey(it.partNumber) != oldKey }) return DatabaseEditResult(error = "That part number is already in the database.")
        val targets = parts.filter { partKey(it.partNumber) == oldKey }
        val targetIds = targets.map { it.id }.toSet()
        val locationMap = locationChanges.associate { locationKey(it.first) to it.second.trim().uppercase() }
        // Blank entries explicitly mean "detach this location". Validate uniqueness
        // only among locations that remain assigned.
        val remainingLocations = locationMap.values.filter { it.isNotBlank() }
        if (remainingLocations.map { locationKey(it) }.distinct().size != remainingLocations.size) {
            return DatabaseEditResult(error = "Each non-empty location must be unique.")
        }
        // Blank location values detach inventory assignments without deleting the
        // canonical SavedPart record (name, price, model and variant stay intact).
        val proposed = if (targets.isEmpty()) {
            val newLocation = locationChanges.firstOrNull()?.second?.trim()?.uppercase().orEmpty()
            if (newLocation.isBlank()) emptyList()
            else listOf(Part(PartsLogic.makeId(), pn, newLocation, variant.trim()))
        } else targets.mapNotNull { row ->
            val nextLocation = locationMap[locationKey(row.location)] ?: row.location
            if (nextLocation.isBlank()) null
            else row.copy(partNumber = pn, location = nextLocation, variant = variant.trim())
        }
        if (PartsLogic.hasDuplicateAssignments(proposed)) {
            return DatabaseEditResult(error = "These changes would create duplicate part entries in the same location.")
        }
        val unaffected = parts.filterNot { it.id in targetIds }
        if (proposed.any { PartsLogic.hasAssignment(unaffected, it.partNumber, it.location) }) {
            return DatabaseEditResult(error = "This part number already exists in one of these locations.")
        }
        val restrictedConflicts = proposed.mapNotNull { target ->
            val restricted = locations.firstOrNull { locationKey(it.value) == locationKey(target.location) }?.singlePartOnly == true
            if (!restricted) null else unaffected.firstOrNull {
                locationKey(it.location) == locationKey(target.location) && partKey(it.partNumber) != newKey
            }?.let { target.location to it.partNumber }
        }
        if (restrictedConflicts.isNotEmpty() && !replaceRestrictedConflict) {
            val (loc, existing) = restrictedConflicts.first()
            return DatabaseEditResult(conflictLocation = loc, existingPartNumber = existing)
        }
        val now = System.currentTimeMillis()
        val replaced = if (replaceRestrictedConflict) restrictedConflicts.map { locationKey(it.first) }.toSet() else emptySet()
        parts = unaffected.filterNot { replaced.contains(locationKey(it.location)) } +
            proposed.map { it.copy(editedAt = now) }
        savedParts = savedParts.map { saved ->
            if (partKey(saved.partNumber) == oldKey) saved.copy(
                partNumber = pn, name = name.trim(), price = price.trim(),
                model = model.trim(), variant = variant.trim(), editedAt = now
            ) else saved
        }
        storage.saveSavedParts(savedParts)
        storage.saveParts(parts)
        val addedLocations = proposed.map { it.location }.filter { candidate ->
            locations.none { locationKey(it.value) == locationKey(candidate) }
        }.distinctBy { locationKey(it) }.map { LocationItem(PartsLogic.makeId(), it, "Other locations") }
        if (addedLocations.isNotEmpty()) {
            locations = locations + addedLocations
            storage.saveLocations(locations)
        }
        return DatabaseEditResult(saved = true)
    }

    fun buildAiLookupPrompt(batchSize: Int = 50): String {
        val numbers = savedParts.asSequence()
            .filter { it.name.isBlank() || it.model.isBlank() || it.variant.isBlank() }
            .map { it.partNumber.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { partKey(it) }
            .toList()
            .shuffled()
            .take(batchSize.coerceIn(1, 100))
        if (numbers.isEmpty()) return ""
        return """Identify these automotive spare-part numbers. Research carefully; do not guess.
For each number return its exact original partnumber, part name, vehicle model, variant/trim, and estimated price in INR.
Use reliable catalogue or seller sources where possible. If uncertain, leave that field empty. Never invent fitment or price.
Return ONLY valid JSON:
[{"partnumber":"...","name":"...","model":"...","variant":"...","price":"..."}]
Do not change, omit, or invent part numbers.

PART NUMBERS:
${org.json.JSONArray(numbers).toString(2)}"""
    }

    fun importAiLookupResults(raw: String): String {
        val cleaned = raw.trim()
            .replace("\\[", "[")
            .replace("\\]", "]")
            .replace("```json", "", ignoreCase = true)
            .replace("```", "")
            .trim()
        val start = cleaned.indexOf('[')
        val end = cleaned.lastIndexOf(']')
        if (start < 0 || end < start) return "No JSON array found."
        val rows = try { org.json.JSONArray(cleaned.substring(start, end + 1)) }
            catch (_: Exception) {
                return "Invalid JSON. Remove any text outside the [ ... ] array and try again."
            }
        var updated = 0
        var skipped = 0
        val now = System.currentTimeMillis()
        val records = savedParts.associateBy { partKey(it.partNumber) }.toMutableMap()
        for (i in 0 until rows.length()) {
            val obj = rows.optJSONObject(i)
            if (obj == null) { skipped++; continue }
            val pn = obj.optString("partnumber", obj.optString("partNumber", "")).trim()
            val key = partKey(pn)
            val old = records[key]
            if (key.isBlank() || old == null) { skipped++; continue }
            fun field(a: String, b: String = "", c: String = ""): String {
                for (k in listOf(a, b, c)) if (k.isNotBlank()) {
                    val v = obj.optString(k, "").trim()
                    if (v.isNotBlank() && !v.equals("null", true)) return v
                }
                return ""
            }
            val next = old.copy(
                name = field("name", "partname", "partName").ifBlank { old.name },
                model = field("model", "vehicleModel", "vehicle_model").ifBlank { old.model },
                variant = field("variant", "trim").ifBlank { old.variant },
                price = field("price", "estimatedPrice", "estimated_price").ifBlank { old.price },
                editedAt = now
            )
            if (next != old) { records[key] = next; updated++ } else skipped++
        }
        if (updated > 0) {
            savedParts = savedParts.map { records[partKey(it.partNumber)] ?: it }
            storage.saveSavedParts(savedParts)
        }
        return "Updated $updated · skipped $skipped. Locations and part numbers preserved."
    }

    fun useDatabasePart(partNumber: String) {
        val pn = partNumber.trim()
        if (pn.isEmpty()) return
        upsertDatabasePart(pn, markUsed = true)
        partNumberInput = pn
    }

    /** Removes location assignments only. The canonical part record and its details remain saved. */
    fun clearDatabasePartLocations(partNumber: String): Boolean {
        val key = partKey(partNumber)
        if (savedParts.none { partKey(it.partNumber) == key }) return false
        val before = parts.size
        parts = parts.filterNot { partKey(it.partNumber) == key }
        if (parts.size == before) return false
        storage.saveParts(parts)
        return true
    }

    fun deleteDatabasePart(partNumber: String) {
        val key = partKey(partNumber)
        if (parts.any { partKey(it.partNumber) == key }) return
        savedParts = savedParts.filterNot { partKey(it.partNumber) == key }
        storage.saveSavedParts(savedParts)
    }

    // ---------------- Parts ----------------

    fun addPart() {
        formSuccess = ""
        val pn = partNumberInput.trim()
        val loc = locationInput.trim()
        if (pn.isEmpty() || loc.isEmpty()) {
            formError = "Enter both a part number and a location."
            return
        }
        formError = ""

        if (parts.any { partKey(it.partNumber) == partKey(pn) && locationKey(it.location) == locationKey(loc) }) {
            formError = "This part number is already in this location."
            return
        }

        val restricted = locations.firstOrNull { locationKey(it.value) == locationKey(loc) }?.singlePartOnly == true
        val occupant = parts.firstOrNull {
            locationKey(it.location) == locationKey(loc) && partKey(it.partNumber) != partKey(pn)
        }
        // A one-part location must offer replacement confirmation even when the
        // location field is locked. Never silently reject or bypass this conflict.
        if (restricted && occupant != null) {
            pendingConflict = PendingConflict(pn, loc, occupant.partNumber, isRestricted = true)
            return
        }

        val elsewhere = parts
            .filter { partKey(it.partNumber) == partKey(pn) && locationKey(it.location) != locationKey(loc) }
            .map { it.location }
            .distinctBy { locationKey(it) }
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
        if (parts.any { partKey(it.partNumber) == partKey(pn) && locationKey(it.location) == locationKey(loc) }) {
            formError = "This part number is already in this location."
            return
        }
        val existing = parts.firstOrNull { locationKey(it.location) == locationKey(loc) && partKey(it.partNumber) != partKey(pn) }
        val restricted = locations.firstOrNull { locationKey(it.value) == locationKey(loc) }?.singlePartOnly == true
        // Locked fields may skip the ordinary conflict prompt, but never the
        // confirmation required to replace a part in a one-part-only location.
        if (existing != null && (restricted || !locationLocked)) {
            pendingConflict = PendingConflict(pn, loc, existing.partNumber, isRestricted = restricted)
            return
        }
        finalizeAdd(pn, loc)
    }

    private fun finalizeAdd(pn: String, loc: String) {
        if (parts.any { partKey(it.partNumber) == partKey(pn) && locationKey(it.location) == locationKey(loc) }) {
            formError = "This part number is already in this location."
            return
        }
        val restricted = locations.firstOrNull { locationKey(it.value) == locationKey(loc) }?.singlePartOnly == true
        val occupant = parts.firstOrNull { locationKey(it.location) == locationKey(loc) && partKey(it.partNumber) != partKey(pn) }
        if (restricted && occupant != null) {
            formError = "This location allows only one part number (${occupant.partNumber})."
            return
        }
        upsertDatabasePart(pn, markUsed = true)
        parts = parts + Part(PartsLogic.makeId(), pn, loc)
        storage.saveParts(parts)
        formError = ""
        formSuccess = "Added $pn to $loc."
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
        val existing = parts.filter { locationKey(it.location) == locationKey(p.location) }
        val conflicting = existing.firstOrNull { partKey(it.partNumber) != partKey(p.partNumber) }
        if (conflicting == null) {
            pendingConflict = null
            formError = "This location has changed. Check the entry and try again."
            return
        }
        if (PartsLogic.hasAssignment(parts, p.partNumber, p.location)) {
            pendingConflict = null
            formError = "This part number is already in this location."
            return
        }
        if (p.isRestricted && existing.any { partKey(it.partNumber) != partKey(conflicting.partNumber) }) {
            pendingConflict = null
            formError = "This location contains multiple part numbers. Resolve that conflict before replacing."
            return
        }
        pendingConflict = null
        val conflictingKey = partKey(conflicting.partNumber)
        val now = System.currentTimeMillis()
        parts = parts.map { row ->
            if (locationKey(row.location) == locationKey(p.location) && partKey(row.partNumber) == conflictingKey) {
                row.copy(partNumber = p.partNumber, editedAt = now)
            } else row
        }
        storage.saveParts(parts)
        upsertDatabasePart(p.partNumber, markUsed = true)
        formError = ""
        formSuccess = "Added ${p.partNumber} to ${p.location}."
        resetFormAfterAdd(p.location)
    }

    fun openLocSheet(location: String) {
        locSheetKey = location.lowercase()
        locSheetConfirming = false
        locArmedPartId = null
        editingPartId = null
    }

    /** Sends a selected saved location to the home entry form for adding a part. */
    fun useLocationForNewPart() {
        val key = locSheetKey ?: return
        val location = locations.firstOrNull { locationKey(it.value) == key }?.value
            ?: parts.firstOrNull { locationKey(it.location) == key }?.location
            ?: key
        locationInput = location.replace(Regex("\\s+"), "")
        locationLocked = true
        partNumberInput = ""
        formError = ""
        searchQuery = ""
        closeLocSheet()
        locationEntryTick++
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
        parts = parts.filter { locationKey(it.location) != locationKey(key) }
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
    fun updatePart(id: String, partNumber: String, location: String, variant: String): Boolean {
        val pn = partNumber.trim()
        val loc = location.trim()
        if (pn.isEmpty() || loc.isEmpty()) return false
        val restricted = locations.firstOrNull { locationKey(it.value) == locationKey(loc) }?.singlePartOnly == true
        if (PartsLogic.hasAssignment(parts, pn, loc, setOf(id))) return false
        val conflict = parts.firstOrNull {
            it.id != id && locationKey(it.location) == locationKey(loc) && partKey(it.partNumber) != partKey(pn)
        }
        if (restricted && conflict != null) return false
        parts = parts.map { if (it.id == id) it.copy(partNumber = pn, location = loc, variant = variant.trim(), editedAt = System.currentTimeMillis()) else it }
        storage.saveParts(parts)
        upsertDatabasePart(pn, markUsed = true)
        editingPartId = null
        // If the part moved to a different location, the sheet should now reflect that.
        locSheetKey = loc.lowercase()
        return true
    }

    /** Atomically saves the full part record and this location assignment. */
    fun updateLocationPartDetails(
        id: String,
        oldPartNumber: String,
        newPartNumber: String,
        location: String,
        name: String,
        price: String,
        model: String,
        variant: String
    ): Boolean {
        val oldKey = partKey(oldPartNumber)
        val newPn = newPartNumber.trim().uppercase()
        val newKey = partKey(newPn)
        val newLoc = location.trim().uppercase()
        if (!isPlausiblePartNumber(newPn) || newLoc.isBlank()) return false
        if (savedParts.any { partKey(it.partNumber) == newKey && partKey(it.partNumber) != oldKey }) return false
        val target = parts.firstOrNull { it.id == id } ?: return false
        if (partKey(target.partNumber) != oldKey) return false

        // Renaming a canonical part also renames its other location assignments.
        // Validate the complete resulting set, not only the row currently being edited.
        val affectedIds = parts.filter { partKey(it.partNumber) == oldKey }.map { it.id }.toSet()
        val proposed = parts.filter { it.id in affectedIds }.map { row ->
            if (row.id == id) row.copy(partNumber = newPn, location = newLoc)
            else row.copy(partNumber = newPn)
        }
        val unaffected = parts.filterNot { it.id in affectedIds }
        if (PartsLogic.hasDuplicateAssignments(proposed) ||
            proposed.any { PartsLogic.hasAssignment(unaffected, it.partNumber, it.location) }) return false
        if (proposed.any { row ->
                locations.firstOrNull { locationKey(it.value) == locationKey(row.location) }?.singlePartOnly == true &&
                    PartsLogic.hasLocationPartConflict(unaffected, row.partNumber, row.location)
            }) return false

        val now = System.currentTimeMillis()
        savedParts = savedParts.map {
            if (partKey(it.partNumber) == oldKey) it.copy(
                partNumber = newPn, name = name.trim(), price = price.trim(),
                model = model.trim(), variant = variant.trim(), editedAt = now
            ) else it
        }
        parts = parts.map { row -> proposed.firstOrNull { it.id == row.id }?.copy(
            variant = variant.trim(), editedAt = now
        ) ?: row }
        storage.saveSavedParts(savedParts)
        storage.saveParts(parts)
        locSheetKey = newLoc.lowercase()
        editingPartId = null
        return true
    }

    /** Applies the one-part-number rule to every location in a group. */
    fun setLocationGroupSinglePart(ids: Set<String>, enabled: Boolean): Boolean {
        if (ids.isEmpty()) return false

        // Validate all selected locations in one pass over the parts list.
        if (enabled) {
            val selectedLocationKeys = locations
                .asSequence()
                .filter { it.id in ids }
                .map { locationKey(it.value) }
                .toSet()
            val partKeysByLocation = parts
                .asSequence()
                .filter { locationKey(it.location) in selectedLocationKeys }
                .groupBy { locationKey(it.location) }
            val hasConflict = partKeysByLocation.values.any { occupants ->
                occupants.asSequence().map { partKey(it.partNumber) }.distinct().take(2).count() > 1
            }
            if (hasConflict) return false
        }

        // Optimistic update: Compose sees the new switch state immediately.
        val updatedLocations = locations.map { item ->
            if (item.id in ids) item.copy(singlePartOnly = enabled) else item
        }
        locations = updatedLocations

        // Persist only the newest snapshot. The mutex prevents concurrent writes from
        // completing out of order if the user toggles the switch repeatedly.
        val saveVersion = ++locationSaveVersion
        viewModelScope.launch(Dispatchers.IO) {
            locationSaveMutex.withLock {
                if (saveVersion == locationSaveVersion) {
                    storage.saveLocations(updatedLocations)
                }
            }
        }
        return true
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
        val newLocations: Int,
        val conflictsSkipped: Int
    )

    /**
     * Merges AI-imported rows into the canonical part database and location inventory.
     * Existing location assignments are preserved; a blank name never erases a saved name.
     */
    suspend fun importAiParts(rows: List<AiImportRow>): AiImportResult {
        data class ImportSnapshot(
            val parts: List<Part>,
            val savedParts: List<SavedPart>,
            val locations: List<LocationItem>,
            val result: AiImportResult
        )

        // Snapshot Compose state on Main, then do indexing, merging and disk writes off Main.
        val currentParts = parts
        val currentSavedParts = savedParts
        val currentLocations = locations

        val snapshot = withContext(Dispatchers.IO) {
            fun key(value: String) = value.trim().uppercase().replace(Regex("\\s+"), "")
            val partList = currentParts.toMutableList()
            val savedList = currentSavedParts.toMutableList()
            val locationList = currentLocations.toMutableList()

            val savedIndex = HashMap<String, Int>(savedList.size * 2)
            savedList.forEachIndexed { index, item -> savedIndex.putIfAbsent(key(item.partNumber), index) }
            val assignments = HashSet<String>(partList.size * 2)
            val occupiedLocations = HashSet<String>(partList.size * 2)
            partList.forEach { item ->
                val pnKey = key(item.partNumber)
                val locKey = locationKey(item.location)
                assignments.add("$pnKey|$locKey")
                occupiedLocations.add(locKey)
            }
            val locationIndex = HashMap<String, Int>(locationList.size * 2)
            locationList.forEachIndexed { index, item -> locationIndex.putIfAbsent(locationKey(item.value), index) }

            var partsAdded = 0
            var namesUpdated = 0
            var locationsAdded = 0
            var newLocations = 0
            var conflictsSkipped = 0

            rows.forEach { row ->
                val pn = row.partNumber.trim()
                if (pn.isBlank()) return@forEach
                val pnKey = key(pn)
                val existingSavedIndex = savedIndex[pnKey]
                if (existingSavedIndex == null) {
                    savedIndex[pnKey] = savedList.size
                    savedList.add(SavedPart(partNumber = pn, name = row.partName.trim(), price = row.price.trim(), model = row.model.trim(), variant = row.variant.trim()))
                    partsAdded++
                } else {
                    val old = savedList[existingSavedIndex]
                    if ((row.partName.isNotBlank() && old.name != row.partName.trim()) ||
                        (row.price.isNotBlank() && old.price != row.price.trim()) ||
                        (row.model.isNotBlank() && old.model != row.model.trim()) ||
                        (row.variant.isNotBlank() && old.variant != row.variant.trim())) {
                        savedList[existingSavedIndex] = old.copy(
                            name = row.partName.trim().ifBlank { old.name },
                            price = row.price.trim().ifBlank { old.price },
                            model = row.model.trim().ifBlank { old.model },
                            variant = row.variant.trim().ifBlank { old.variant },
                            editedAt = System.currentTimeMillis()
                        )
                        namesUpdated++
                    }
                }

                val loc = row.location.trim()
                if (loc.isNotBlank()) {
                    val locKey = locationKey(loc)
                    if (locationIndex[locKey] == null) {
                        locationIndex[locKey] = locationList.size
                        locationList.add(LocationItem(PartsLogic.makeId(), loc, "Other locations"))
                        newLocations++
                    }
                    val assignmentKey = "$pnKey|$locKey"
                    if (assignmentKey !in assignments) {
                        val restricted = locationList[locationIndex.getValue(locKey)].singlePartOnly
                        if (restricted && locKey in occupiedLocations) {
                            conflictsSkipped++
                        } else {
                            partList.add(Part(PartsLogic.makeId(), pn, loc))
                            assignments.add(assignmentKey)
                            occupiedLocations.add(locKey)
                            locationsAdded++
                        }
                    }
                }
            }

            if (partsAdded > 0 || namesUpdated > 0) storage.saveSavedParts(savedList)
            if (locationsAdded > 0) storage.saveParts(partList)
            if (newLocations > 0) storage.saveLocations(locationList)

            ImportSnapshot(
                partList, savedList, locationList,
                AiImportResult(partsAdded, namesUpdated, locationsAdded, newLocations, conflictsSkipped)
            )
        }

        if (snapshot.result.partsAdded > 0 || snapshot.result.namesUpdated > 0) { savedParts = snapshot.savedParts; autoSync() }
        if (snapshot.result.locationsAdded > 0) parts = snapshot.parts
        if (snapshot.result.newLocations > 0) locations = snapshot.locations
        return snapshot.result
    }

    fun addLocations(codes: List<String>, group: String): Pair<Int, Int> {
        val existing = locations.map { locationKey(it.value) }.toHashSet()
        val fresh = ArrayList<LocationItem>()
        var skipped = 0
        codes.forEach { code ->
            if (!existing.add(locationKey(code))) {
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
            backupStatus = "Backup restored."
        } catch (e: Exception) {
            backupStatus = "Restore failed: ${e.message}"
        }
    }
}
