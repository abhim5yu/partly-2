package com.partspicker.app

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject

private data class KiaModelEntry(val name: String, val code: String)
private data class KiaCatalogPart(
    val modelCode: String,
    val variant: String,
    val partNumber: String,
    val partName: String,
    val category: String,
    val source: String
)

private val kiaModels = listOf(
    KiaModelEntry("Sonet", "CC"),
    KiaModelEntry("Seltos", "Q6"),
    KiaModelEntry("Syros", "GW"),
    KiaModelEntry("Carnival", "DP"),
    KiaModelEntry("New Carnival", "R0"),
    KiaModelEntry("Carens", "DY"),
    KiaModelEntry("EV6", "EV"),
    KiaModelEntry("Carens Clavis", "DY700"),
    KiaModelEntry("New Seltos", "BM"),
    KiaModelEntry("Sorento", "GB")
)

private const val KIA_CATALOG_PREFS = "parts_picker"
private const val KIA_CATALOG_KEY = "kia_oem_catalogue_v1"

private fun loadKiaParts(context: Context): List<KiaCatalogPart> {
    val raw = context.getSharedPreferences(KIA_CATALOG_PREFS, Context.MODE_PRIVATE)
        .getString(KIA_CATALOG_KEY, null) ?: return emptyList()
    return try {
        val array = JSONArray(raw)
        List(array.length()) { index ->
            val row = array.getJSONObject(index)
            KiaCatalogPart(
                row.optString("modelCode"),
                row.optString("variant"),
                row.optString("partNumber"),
                row.optString("partName"),
                row.optString("category"),
                row.optString("source")
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun saveKiaParts(context: Context, parts: List<KiaCatalogPart>) {
    val array = JSONArray()
    parts.forEach { part ->
        array.put(
            JSONObject()
                .put("modelCode", part.modelCode)
                .put("variant", part.variant)
                .put("partNumber", part.partNumber)
                .put("partName", part.partName)
                .put("category", part.category)
                .put("source", part.source)
        )
    }
    context.getSharedPreferences(KIA_CATALOG_PREFS, Context.MODE_PRIVATE)
        .edit().putString(KIA_CATALOG_KEY, array.toString()).apply()
}

@Composable
fun KiaCatalogueScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val colors = LocalAppColors.current
    val parts = remember {
        mutableStateListOf<KiaCatalogPart>().apply { addAll(loadKiaParts(context)) }
    }
    var selectedCode by rememberSaveable { mutableStateOf("CC") }
    var variant by rememberSaveable { mutableStateOf("") }
    var importText by rememberSaveable { mutableStateOf("") }
    var search by rememberSaveable { mutableStateOf("") }
    var status by rememberSaveable { mutableStateOf("") }

    val selectedModel = kiaModels.first { it.code == selectedCode }
    val visibleParts = parts.filter { part ->
        part.modelCode == selectedCode &&
            (search.isBlank() ||
                part.partNumber.contains(search, ignoreCase = true) ||
                part.partName.contains(search, ignoreCase = true) ||
                part.category.contains(search, ignoreCase = true) ||
                part.variant.contains(search, ignoreCase = true))
    }

    Column(Modifier.fillMaxSize().background(colors.bg).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) {
            Text(
                "Back",
                Modifier.clip(RoundedCornerShape(18.dp)).clickable(onClick = onBack).padding(10.dp),
                color = colors.accent,
                fontWeight = FontWeight.SemiBold
            )
            Column(Modifier.weight(1f)) {
                Text("Kia catalogue", color = colors.text, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("\${parts.size} imported records", color = colors.muted, style = MaterialTheme.typography.bodySmall)
            }
        }

        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            kiaModels.forEach { model ->
                FilterChip(
                    selected = selectedCode == model.code,
                    onClick = { selectedCode = model.code; search = ""; status = "" },
                    label = { Text("\${model.name} · \${model.code}") }
                )
            }
        }

        Text(
            "Model codes are the identifiers you supplied. OEM catalogue mapping still needs verification.",
            Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
            color = colors.muted,
            style = MaterialTheme.typography.bodySmall
        )

        Card(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = colors.surface)
        ) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Import parts for \${selectedModel.name}", color = colors.text, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = variant,
                    onValueChange = { variant = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Variant (optional)") },
                    placeholder = { Text("Example: GTX+") }
                )
                OutlinedTextField(
                    value = importText,
                    onValueChange = { importText = it },
                    modifier = Modifier.fillMaxWidth().height(142.dp),
                    label = { Text("Catalogue rows") },
                    placeholder = { Text("OEM number | Part name | Category | Variant | Source URL") },
                    minLines = 4
                )
                Text(
                    "One part per line. Use | between fields. Imported records remain unverified until checked against an OEM catalogue.",
                    color = colors.muted,
                    style = MaterialTheme.typography.bodySmall
                )
                Button(
                    onClick = {
                        var added = 0
                        var updated = 0
                        var skipped = 0
                        importText.lineSequence().filter { it.isNotBlank() }.forEach { line ->
                            val fields = line.split('|').map { it.trim() }
                            if (fields.size < 3 || fields[0].isBlank() || fields[1].isBlank() || fields[2].isBlank()) {
                                skipped++
                            } else {
                                val record = KiaCatalogPart(
                                    modelCode = selectedCode,
                                    variant = fields.getOrNull(3)?.takeIf { it.isNotBlank() } ?: variant.trim(),
                                    partNumber = fields[0].uppercase().replace(" ", ""),
                                    partName = fields[1],
                                    category = fields[2],
                                    source = fields.getOrNull(4).orEmpty()
                                )
                                val index = parts.indexOfFirst {
                                    it.modelCode == record.modelCode &&
                                        it.partNumber.equals(record.partNumber, true) &&
                                        it.variant.equals(record.variant, true)
                                }
                                if (index >= 0) {
                                    parts[index] = record
                                    updated++
                                } else {
                                    parts.add(record)
                                    added++
                                }
                            }
                        }
                        saveKiaParts(context, parts.toList())
                        status = "Added $added · updated $updated · skipped $skipped"
                        Toast.makeText(context, status, Toast.LENGTH_SHORT).show()
                        importText = ""
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = importText.isNotBlank()
                ) { Text("Import catalogue rows") }
                if (status.isNotBlank()) {
                    Text(status, color = colors.accent, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
            singleLine = true,
            label = { Text("Search \${selectedModel.name} parts") }
        )

        Text(
            "\${visibleParts.size} parts for \${selectedModel.name}",
            Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
            color = colors.text,
            fontWeight = FontWeight.Bold
        )

        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (visibleParts.isEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = colors.surface)) {
                        Text(
                            "No catalogue records imported for \${selectedModel.name} yet.",
                            Modifier.fillMaxWidth().padding(20.dp),
                            color = colors.muted
                        )
                    }
                }
            }
            items(visibleParts, key = { "\${it.modelCode}:\${it.partNumber}:\${it.variant}" }) { part ->
                Card(colors = CardDefaults.cardColors(containerColor = colors.surface)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(part.partNumber, color = colors.text, fontWeight = FontWeight.Bold)
                        Text(part.partName, color = colors.text)
                        Text(
                            listOf(part.category, part.variant).filter { it.isNotBlank() }.joinToString(" · "),
                            color = colors.muted,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            "Source: \${part.source.ifBlank { "Not supplied" }} · Unverified",
                            color = colors.muted,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }
    }
}
