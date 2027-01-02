package com.partspicker.app

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import java.io.File

/**
 * The app's saved part-number -> part-name catalogue, stored separately from SharedPreferences.
 */
object PartCatalog {
    /** part number (UPPERCASE, no spaces) -> name */
    var names by mutableStateOf<Map<String, String>>(emptyMap())
        private set
    private var loaded = false

    private fun file(ctx: Context) = File(ctx.applicationContext.filesDir, "part_catalog.tsv")

    fun ensureLoaded(ctx: Context) {
        if (loaded) return
        loaded = true
        val f = file(ctx)
        if (!f.exists()) return
        val m = LinkedHashMap<String, String>()
        try {
            f.forEachLine { line ->
                val i = line.indexOf('\\t')
                if (i > 0) m[line.substring(0, i)] = line.substring(i + 1)
            }
        } catch (_: Exception) {
        }
        names = m
    }

    private fun key(raw: String) = raw.trim().uppercase().replace(Regex("\\s+"), "")

    /** Returns the complete separately stored catalogue for inclusion in a manual backup. */
    fun exportRaw(ctx: Context): String {
        ensureLoaded(ctx)
        return try {
            val f = file(ctx)
            if (f.exists()) f.readText() else serialize(names)
        } catch (error: Exception) {
            throw IllegalStateException("Could not read the saved part catalogue.", error)
        }
    }

    /** Replaces the saved catalogue after the backup has been fully validated. */
    fun restoreRaw(ctx: Context, raw: String) {
        val restored = LinkedHashMap<String, String>()
        raw.lineSequence().forEach { line ->
            if (line.isNotEmpty()) {
                val separator = line.indexOf('\\t')
                require(separator > 0) { "Backup contains an invalid part catalogue entry." }
                restored[line.substring(0, separator)] = line.substring(separator + 1)
            }
        }

        val destination = file(ctx)
        val temporary = File(destination.parentFile, destination.name + ".restore")
        try {
            temporary.writeText(raw)
            if (destination.exists() && !destination.delete()) {
                throw IllegalStateException("Could not replace the saved part catalogue.")
            }
            if (!temporary.renameTo(destination)) {
                throw IllegalStateException("Could not finish restoring the saved part catalogue.")
            }
            names = restored
            loaded = true
        } finally {
            if (temporary.exists()) temporary.delete()
        }
    }

    private fun serialize(entries: Map<String, String>): String =
        entries.entries.joinToString(separator = "", postfix = "") { (partNumber, name) ->
            "$partNumber\\t$name\\n"
        }

    /**
     * Adds/updates parts from (part number, name) pairs.
     * Returns (new, updated, skipped).
     */
    fun import(ctx: Context, pairs: List<Pair<String, String>>): Triple<Int, Int, Int> {
        ensureLoaded(ctx)
        val m = LinkedHashMap(names)
        var added = 0
        var updated = 0
        var skipped = 0
        for ((rawPn, rawName) in pairs) {
            val pn = key(rawPn)
            if (pn.isEmpty()) { skipped++; continue }
            val name = rawName.trim().replace('\\t', ' ').replace('\\n', ' ')
            val old = m[pn]
            when {
                old == null -> { m[pn] = name; added++ }
                name.isNotEmpty() && name != old -> { m[pn] = name; updated++ }
            }
        }
        names = m
        try {
            file(ctx).writeText(serialize(m))
        } catch (_: Exception) {
        }
        return Triple(added, updated, skipped)
    }

    fun nameFor(partNumber: String): String? = names[key(partNumber)]?.takeIf { it.isNotBlank() }

    /** Matches that start with the text first, then ones that contain it. */
    fun search(query: String, limit: Int = 8): List<Pair<String, String>> {
        val s = key(query)
        if (s.isEmpty()) return emptyList()
        val starts = ArrayList<Pair<String, String>>()
        val contains = ArrayList<Pair<String, String>>()
        for ((k, v) in names) {
            if (k.startsWith(s)) {
                starts.add(k to v)
                if (starts.size >= limit) break
            } else if (contains.size < limit && k.contains(s)) {
                contains.add(k to v)
            }
        }
        return (starts + contains).take(limit)
    }
}

/** Loads the saved catalogue the first time it's needed. */
@Composable
fun rememberPartCatalogLoaded() {
    val ctx = LocalContext.current
    remember(ctx) { PartCatalog.ensureLoaded(ctx); true }
}
