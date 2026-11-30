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
 * The app's own part-number -> part-name list, built from a company sheet (Full sheet view >
 * Save parts to app). Used by the Home part-number dropdown and to show the name next to a
 * saved part. Kept in its own small file so it needs no ViewModel/Storage changes.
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
                val i = line.indexOf('\t')
                if (i > 0) m[line.substring(0, i)] = line.substring(i + 1)
            }
        } catch (_: Exception) {
        }
        names = m
    }

    private fun key(raw: String) = raw.trim().uppercase().replace(Regex("\\s+"), "")

    /**
     * Adds/updates parts from (part number, name) pairs and saves the list.
     * Returns (new, updated, skipped). Rows with no part number are skipped; a blank name never
     * overwrites an existing one.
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
            val name = rawName.trim().replace('\t', ' ').replace('\n', ' ')
            val old = m[pn]
            when {
                old == null -> { m[pn] = name; added++ }
                name.isNotEmpty() && name != old -> { m[pn] = name; updated++ }
            }
        }
        names = m
        try {
            file(ctx).bufferedWriter().use { w ->
                for ((k, v) in m) { w.write(k); w.write("\t"); w.write(v); w.newLine() }
            }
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

/** Loads the saved catalog the first time it's needed. Call once near the top of a screen. */
@Composable
fun rememberPartCatalogLoaded() {
    val ctx = LocalContext.current
    remember(ctx) { PartCatalog.ensureLoaded(ctx); true }
}
