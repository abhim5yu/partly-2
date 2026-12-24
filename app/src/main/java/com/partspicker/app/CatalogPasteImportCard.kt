package com.partspicker.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.partspicker.app.catalog.CatalogCsvImporter
import com.partspicker.app.catalog.CatalogCsvParser
import com.partspicker.app.catalog.PartsCatalogDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private const val CATALOG_SEARCH_PROMPT = """
Find accurate information for this automotive part number: [PART NUMBER].
Return ONLY valid JSON using this exact structure:
{
  "part_number": "[exact part number]",
  "part_name": "[specific part name]",
  "brand": "[OEM or manufacturer]",
  "price": null,
  "currency": "INR",
  "make": "[vehicle make]",
  "model": "[vehicle model]",
  "year_from": null,
  "year_to": null,
  "chassis": null,
  "trim": null,
  "source_url": "[direct source URL]"
}
Use null when information cannot be verified. Do not guess prices, model fitment,
year ranges, chassis codes, or variants. If multiple verified fitments exist,
return a JSON array with one object per fitment. Separate OEM part manufacturer
from vehicle make. Prefer official OEM/catalogue sources and show the source URL.
"""

/** Converts copied JSON search results or a pasted tabular result into the catalog CSV contract. */
private object CatalogPasteParser {
    private val columns = listOf(
        "part_number", "name", "brand", "manufacturer_code", "make", "model",
        "year_from", "year_to", "chassis", "trim", "price", "currency", "source_url"
    )

    fun toCsv(raw: String): String {
        val text = raw.trim().removePrefix("﻿")
        require(text.isNotBlank()) { "Paste search results first." }
        val unfenced = text
            .removePrefix("```json").removePrefix("```JSON")
            .removePrefix("```").removeSuffix("```").trim()
        if (unfenced.startsWith("{") || unfenced.startsWith("[")) {
            val records = when {
                unfenced.startsWith("[") -> JSONArray(unfenced).objects()
                else -> {
                    val root = JSONObject(unfenced)
                    val nested = listOf("parts", "items", "results", "fitments")
                        .firstNotNullOfOrNull { key -> root.optJSONArray(key) }
                    if (nested != null) nested.objects() else listOf(root)
                }
            }
            require(records.isNotEmpty()) { "No part records found in the JSON." }
            val header = columns.joinToString(",")
            return (listOf(header) + records.map { item ->
                val values = columns.map { column ->
                    val aliases = when (column) {
                        "part_number" -> listOf("part_number", "part number", "partnumber", "oem_number")
                        "name" -> listOf("part_name", "name", "description")
                        "brand" -> listOf("brand", "manufacturer", "oem")
                        "manufacturer_code" -> listOf("manufacturer_code", "maker_code")
                        "make" -> listOf("make", "vehicle_make")
                        "model" -> listOf("model", "vehicle_model")
                        "year_from" -> listOf("year_from", "year_start")
                        "year_to" -> listOf("year_to", "year_end")
                        "chassis" -> listOf("chassis", "chassis_code")
                        "trim" -> listOf("trim", "variant", "vehicle_variant")
                        "price" -> listOf("price", "price_inr", "amount")
                        "currency" -> listOf("currency")
                        "source_url" -> listOf("source_url", "source", "url")
                        else -> listOf(column)
                    }
                    val value = aliases.firstNotNullOfOrNull { key ->
                        item.opt(key).takeUnless { it == null || it == JSONObject.NULL }
                    }?.toString().orEmpty()
                    csvCell(value)
                }.joinToString(",")
                values
            }).joinToString("\n")
        }
        if (text.contains('\t')) {
            val rows = text.lines().filter { it.isNotBlank() }.map { line ->
                line.split('\t').joinToString(",") { csvCell(it.trim()) }
            }
            return rows.joinToString("\n")
        }
        return unfenced
    }

    fun preview(csv: String): Pair<List<String>, Int> {
        val parsed = CatalogCsvParser.parse(csv)
        return parsed.headers to parsed.rows.size
    }

    fun sampleRows(csv: String): List<String> =
        CatalogCsvParser.parse(csv).rows.take(3).map { row ->
            listOfNotNull(
                row.partNumber,
                row.name,
                listOfNotNull(row.make, row.model, row.trim).joinToString(" ").takeIf { it.isNotBlank() },
                row.priceMinor?.let { "₹" + java.math.BigDecimal.valueOf(it, 2).toPlainString() }
            ).joinToString("  ·  ")
        }

    private fun csvCell(value: String): String =
        "\"" + value.replace("\"", "\"\"") + "\""

    private fun JSONArray.objects(): List<JSONObject> =
        (0 until length()).mapNotNull { optJSONObject(it) }
}

@Composable
fun CatalogPasteImportCard() {
    val colors = LocalAppColors.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var expanded by remember { mutableStateOf(false) }
    var pastedText by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    val prepared = remember(pastedText) {
        runCatching {
            val csv = CatalogPasteParser.toCsv(pastedText)
            val (headers, count) = CatalogPasteParser.preview(csv)
            Triple(csv, headers, count)
        }.getOrNull()
    }

    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(18.dp)).background(colors.surface)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("IMPORT SEARCH RESULTS", color = colors.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text("Paste part details", color = colors.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            Text(
                if (expanded) "Close" else "Open",
                Modifier.clip(RoundedCornerShape(20.dp)).background(colors.surface2)
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                color = colors.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
            )
        }
        if (!expanded) {
            Text(
                "Copy structured results from Google and import reviewed rows into the local catalog.",
                color = colors.muted, fontSize = 12.sp
            )
            Text(
                "Open importer",
                Modifier.clip(RoundedCornerShape(12.dp)).background(colors.surface2)
                    .clickable { expanded = true }
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                color = colors.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
            )
        } else {
            Text(
                "Search prompt: replace [PART NUMBER] with the OEM number. Ask Google for JSON only.",
                color = colors.muted, fontSize = 12.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(
                    text = "Copy search prompt",
                    onClick = { clipboard.setText(AnnotatedString(CATALOG_SEARCH_PROMPT)); status = "Prompt copied. Replace [PART NUMBER] before searching." },
                    height = 42.dp, horizontalPadding = 12.dp, fontSize = 12.sp
                )
                PillButton(
                    text = "Paste",
                    onClick = { pastedText = clipboard.getText()?.text.orEmpty(); status = if (pastedText.isBlank()) "Clipboard is empty." else "" },
                    height = 42.dp, horizontalPadding = 16.dp, fontSize = 12.sp
                )
            }
            BasicTextField(
                value = pastedText,
                onValueChange = { pastedText = it; status = "" },
                modifier = Modifier.fillMaxWidth().heightIn(min = 132.dp, max = 220.dp)
                    .clip(RoundedCornerShape(12.dp)).background(colors.surface2).padding(12.dp),
                textStyle = androidx.compose.ui.text.TextStyle(
                    color = colors.text, fontSize = 12.sp, lineHeight = 18.sp,
                    fontFamily = FontFamily.Monospace
                ),
                decorationBox = { inner ->
                    Column {
                        if (pastedText.isBlank()) Text(
                            "Paste JSON, JSON array, CSV or tab-separated rows here…",
                            color = colors.muted, fontSize = 12.sp
                        )
                        inner()
                    }
                }
            )
            if (prepared != null) {
                Text(
                    "${prepared.third} valid row(s) · ${prepared.second.size} columns",
                    color = colors.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold
                )
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    prepared.second.forEach { column ->
                        Text(
                            column,
                            Modifier.clip(RoundedCornerShape(8.dp)).background(colors.surface2)
                                .padding(horizontal = 9.dp, vertical = 6.dp),
                            color = colors.muted, fontSize = 10.sp, fontFamily = FontFamily.Monospace
                        )
                    }
                }
                CatalogPasteParser.sampleRows(prepared.first).forEachIndexed { index, sample ->
                    Text("${index + 1}. $sample", color = colors.text, fontSize = 11.sp, maxLines = 2)
                }
                Text(
                    "Rows with invalid part numbers or prices will be skipped and recorded. Vehicle fitment is saved as unverified.",
                    color = colors.muted, fontSize = 11.sp
                )
            } else if (pastedText.isNotBlank()) {
                Text("Could not read this format. Use JSON with part_number, or a CSV/TSV table with a part number column.", color = colors.error, fontSize = 12.sp)
            }
            if (status.isNotBlank()) Text(status, color = colors.muted, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(
                    text = if (busy) "Importing…" else "Import rows",
                    onClick = {
                        val csv = prepared?.first ?: return@PillButton
                        if (busy || prepared.third == 0) return@PillButton
                        busy = true
                        status = "Importing catalog rows…"
                        scope.launch {
                            try {
                                val result = withContext(Dispatchers.IO) {
                                    CatalogCsvImporter(
                                        PartsCatalogDatabase.getInstance(context)
                                    ).import(csv, sourceName = "Google search paste", fileName = "pasted-search-results")
                                }
                                status = "Imported ${result.importedRows}; skipped ${result.skippedRows}."
                                pastedText = ""
                            } catch (error: Exception) {
                                status = "Import failed: ${error.message ?: "Invalid data."}"
                            } finally {
                                busy = false
                            }
                        }
                    },
                    height = 44.dp, horizontalPadding = 18.dp, fontSize = 13.sp
                )
                PillButton(
                    text = "Clear",
                    onClick = { pastedText = ""; status = "" },
                    height = 44.dp, horizontalPadding = 16.dp, fontSize = 13.sp
                )
            }
        }
    }
}
