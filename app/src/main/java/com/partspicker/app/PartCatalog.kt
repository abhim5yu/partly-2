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


    /**
     * Imports a CSV file with part-number and part-name columns into the on-device catalogue.
     * Accepts headers such as "part_number,part_name" or "Part Number,Description".
     * No network requests or usage credits are involved.
     */
    fun importCsv(ctx: Context, csv: String): Triple<Int, Int, Int> {
        val rows = parseCsvRows(csv)
        if (rows.isEmpty()) return Triple(0, 0, 0)

        fun headerKey(value: String) = value.trim().lowercase()
            .replace(Regex("[^a-z0-9]+"), "_").trim('_')

        val first = rows.first().map(::headerKey)
        val pnHeaders = setOf("part_number", "partnumber", "part_no", "partno", "oem_number", "oem_no", "sku")
        val nameHeaders = setOf("part_name", "partname", "name", "description", "part_description")
        val pnCol = first.indexOfFirst { it in pnHeaders }
        val nameCol = first.indexOfFirst { it in nameHeaders }
        val hasHeader = pnCol >= 0 && nameCol >= 0
        val partIndex = if (hasHeader) pnCol else 0
        val nameIndex = if (hasHeader) nameCol else 1
        val dataRows = if (hasHeader) rows.drop(1) else rows

        val pairs = dataRows.mapNotNull { row ->
            val pn = row.getOrNull(partIndex)?.trim().orEmpty()
            val name = row.getOrNull(nameIndex)?.trim().orEmpty()
            if (pn.isBlank() || name.isBlank()) null else pn to name
        }
        return import(ctx, pairs)
    }

    /** Small RFC-4180-style CSV reader supporting quoted commas and escaped quotes. */
    private fun parseCsvRows(input: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            when {
                ch == '"' && quoted && i + 1 < input.length && input[i + 1] == '"' -> {
                    cell.append('"'); i++
                }
                ch == '"' -> quoted = !quoted
                ch == ',' && !quoted -> {
                    row.add(cell.toString()); cell.setLength(0)
                }
                (ch == '\\n' || ch == '\\r') && !quoted -> {
                    if (ch == '\\r' && i + 1 < input.length && input[i + 1] == '\\n') i++
                    row.add(cell.toString()); cell.setLength(0)
                    if (row.any { it.isNotBlank() }) rows.add(row.toList())
                    row.clear()
                }
                else -> cell.append(ch)
            }
            i++
        }
        row.add(cell.toString())
        if (row.any { it.isNotBlank() }) rows.add(row.toList())
        return rows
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
