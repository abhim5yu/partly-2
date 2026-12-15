package com.partspicker.app

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun DatabaseScreen(vm: PartsViewModel, onBack: () -> Unit, onScan: () -> Unit) {
    val c = LocalAppColors.current
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var query by remember { mutableStateOf("") }
    var catalogueImportStatus by remember { mutableStateOf("") }
    val importCatalogueLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            catalogueImportStatus = try {
                val csv = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader()?.use { it.readText() }
                    ?: throw IllegalStateException("Could not read the selected file.")
                val (added, updated, skipped) = PartCatalog.importCsv(context, csv)
                vm.savedParts.forEach { vm.resolvePartName(it.partNumber) }
                "Catalogue imported: $added added, $updated updated, $skipped skipped."
            } catch (e: Exception) {
                "Import failed: ${e.message ?: "Could not read CSV."}"
            }
        }
    }

    val matches = vm.savedParts
        .filter {
            query.isBlank() ||
                it.partNumber.contains(query, true) ||
                it.name.contains(query, true) ||
                vm.parts.any { part ->
                    part.partNumber.equals(it.partNumber, true) &&
                        part.location.contains(query, true)
                }
        }
        .sortedByDescending { it.activityAt }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .imePadding()
    ) {
        // Header, search and new-entry form remain stationary.
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Back",
                Modifier
                    .clip(PillShape)
                    .clickable(onClick = onBack)
                    .padding(end = 18.dp, top = 8.dp, bottom = 8.dp),
                color = c.accent,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                "Database",
                Modifier.weight(1f),
                color = c.text,
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.8).sp
            )
            Text(
                "Scan",
                Modifier
                    .clip(PillShape)
                    .clickable(onClick = onScan)
                    .padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
                color = c.accent,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        PillField(
            value = query,
            onValueChange = { query = it },
            placeholder = "Search database",
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .fillMaxWidth()
                .lift(PillShape, 3.dp),
            height = 58.dp,
            fontSize = 16.sp,
            background = c.surface,
            forceUppercase = false,
            leading = {
                Icon(
                    Icons.Filled.Search,
                    contentDescription = null,
                    tint = c.muted,
                    modifier = Modifier.size(21.dp)
                )
            }
        )

        Column(
            Modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .fillMaxWidth()
                .lift(RadiusXl)
                .clip(RadiusXl)
                .background(c.surface)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionLabel("New database entry")
            if (vm.pendingScannedRawValue.isNotBlank()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(Radius)
                        .background(c.surface2)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        "SCANNED DATA — REVIEW",
                        color = c.muted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        vm.pendingScannedRawValue,
                        color = c.text,
                        fontSize = 12.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (vm.scanReviewMessage.isNotBlank()) {
                Text(
                    vm.scanReviewMessage,
                    color = c.muted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PillField(
                    value = vm.databasePartInput,
                    onValueChange = { vm.onDatabasePartInputChanged(it) },
                    placeholder = "Part number",
                    modifier = Modifier.weight(1f),
                    height = 58.dp,
                    mono = true,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )
                PillButton(
                    text = "Add",
                    onClick = {
                        if (vm.addDatabasePart(vm.databasePartInput)) vm.databasePartInput = ""
                    },
                    height = 58.dp,
                    horizontalPadding = 24.dp
                )
            }
            Text(
                "Import part catalogue CSV",
                Modifier
                    .clip(PillShape)
                    .clickable {
                        importCatalogueLauncher.launch(
                            arrayOf("text/*", "application/vnd.ms-excel", "application/csv")
                        )
                    }
                    .padding(vertical = 4.dp),
                color = c.accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            if (catalogueImportStatus.isNotBlank()) {
                Text(
                    catalogueImportStatus,
                    color = c.muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Text(
                "Open free Kia catalogue (manual VIN lookup)",
                Modifier
                    .clip(PillShape)
                    .clickable { uriHandler.openUri("https://solocatalog.com/kia-epc") }
                    .padding(vertical = 4.dp),
                color = c.accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        // Only this bottom-sheet area scrolls; the entry form stays visible.
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = 10.dp)
                .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                .background(c.surface)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 18.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "database-list-heading") {
                    Column(
                        Modifier.padding(horizontal = 22.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            "${matches.size} saved part${if (matches.size == 1) "" else "s"}",
                            color = c.text,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            "Tap a part number to view and edit its details.",
                            color = c.muted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                if (matches.isEmpty()) {
                    item(key = "database-empty") {
                        Box(
                            Modifier
                                .padding(horizontal = 16.dp)
                                .fillMaxWidth()
                                .clip(RadiusXl)
                                .background(c.surface2)
                                .padding(horizontal = 20.dp, vertical = 36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                if (query.isBlank()) "No parts saved yet." else "No matching parts.",
                                color = c.muted,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                items(matches, key = { it.partNumber.uppercase() }) { part ->
                    val partRows = vm.parts
                        .filter { it.partNumber.equals(part.partNumber, true) }
                    val locationValues = partRows
                        .map { it.location }
                        .distinctBy { it.lowercase() }

                    var expanded by remember(part.partNumber) { mutableStateOf(false) }
                    var pn by remember(part.partNumber, part.name) { mutableStateOf(part.partNumber) }
                    var name by remember(part.partNumber, part.name) { mutableStateOf(part.name) }
                    var location by remember(part.partNumber, locationValues) {
                        mutableStateOf(locationValues.joinToString(" · "))
                    }

                    Column(
                        Modifier
                            .padding(horizontal = 16.dp)
                            .fillMaxWidth()
                            .clip(Radius)
                            .background(c.bg)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { expanded = !expanded }
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                part.partNumber,
                                Modifier.weight(1f),
                                color = c.text,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = if (expanded) {
                                    Icons.Filled.KeyboardArrowUp
                                } else {
                                    Icons.Filled.KeyboardArrowDown
                                },
                                contentDescription = if (expanded) "Collapse details" else "Expand details",
                                tint = c.muted.copy(alpha = 0.8f),
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        if (expanded) {
                            Column(
                                Modifier.fillMaxWidth().padding(top = 2.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        "PART NUMBER",
                                        color = c.muted,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp
                                    )
                                    PillField(
                                        value = pn,
                                        onValueChange = { value ->
                                            pn = value
                                            if (name.isBlank()) vm.resolvePartName(value)?.let { name = it }
                                        },
                                        placeholder = "Part number",
                                        modifier = Modifier.fillMaxWidth(),
                                        height = 58.dp,
                                        mono = true,
                                        fontSize = 15.sp,
                                        background = c.surface2
                                    )
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        "PART NAME",
                                        color = c.muted,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp
                                    )
                                    PillField(
                                        value = name,
                                        onValueChange = { name = it },
                                        placeholder = "Part name",
                                        modifier = Modifier.fillMaxWidth(),
                                        height = 58.dp,
                                        fontSize = 15.sp,
                                        background = c.surface2,
                                        forceUppercase = false
                                    )
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        "LOCATION",
                                        color = c.muted,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp
                                    )
                                    PillField(
                                        value = location,
                                        onValueChange = { location = it },
                                        placeholder = "Location",
                                        modifier = Modifier.fillMaxWidth(),
                                        height = 58.dp,
                                        fontSize = 15.sp,
                                        background = c.surface2,
                                        fontWeight = FontWeight.Normal,
                                        forceUppercase = false
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    PillButton(
                                        text = "Save",
                                        onClick = {
                                            if (vm.updateDatabasePart(part.partNumber, pn, name)) {
                                                val newLocations = location.split(" · ").map { it.trim() }
                                                if (newLocations.size == locationValues.size &&
                                                    newLocations.none { it.isEmpty() }
                                                ) {
                                                    partRows.forEach { row ->
                                                        val oldLocationIndex = locationValues.indexOfFirst {
                                                            it.equals(row.location, true)
                                                        }
                                                        if (oldLocationIndex >= 0) {
                                                            vm.updatePart(
                                                                row.id,
                                                                pn,
                                                                newLocations[oldLocationIndex],
                                                                row.variant
                                                            )
                                                        }
                                                    }
                                                }
                                                expanded = false
                                            }
                                        },
                                        height = 44.dp,
                                        fontSize = 14.sp,
                                        horizontalPadding = 22.dp
                                    )
                                    Text(
                                        "Delete if unused",
                                        Modifier
                                            .clip(PillShape)
                                            .clickable {
                                                vm.deleteDatabasePart(part.partNumber)
                                                expanded = false
                                            }
                                            .padding(horizontal = 8.dp, vertical = 12.dp),
                                        color = c.accent.copy(alpha = 0.72f),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
