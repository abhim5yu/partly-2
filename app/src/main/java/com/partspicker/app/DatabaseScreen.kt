package com.partspicker.app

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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun DatabaseScreen(vm: PartsViewModel, onBack: () -> Unit, onScan: () -> Unit) {
    val c = LocalAppColors.current
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var filtersExpanded by remember { mutableStateOf(false) }
    var emptyLocationsOnly by remember { mutableStateOf(false) }
    var multiplePartsLocationsOnly by remember { mutableStateOf(false) }
    var hasNameOnly by remember { mutableStateOf(false) }
    var sortByPartNumber by remember { mutableStateOf(false) }
    var fromDate by remember { mutableStateOf("") }
    var toDate by remember { mutableStateOf("") }

    val partsPerLocation = remember(vm.parts) {
        vm.parts.groupBy { it.location.trim().uppercase() }
            .mapValues { (_, rows) -> rows.map { it.partNumber.trim().uppercase() }.distinct().size }
    }
    fun dateStart(value: String): Long? = try {
        LocalDate.parse(value.trim()).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    } catch (_: Exception) { null }
    fun dateEnd(value: String): Long? = try {
        LocalDate.parse(value.trim()).plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() - 1
    } catch (_: Exception) { null }

    val startMillis = dateStart(fromDate)
    val endMillis = dateEnd(toDate)
    val matches = vm.savedParts
        .filter { saved ->
            val assignedRows = vm.parts.filter { it.partNumber.equals(saved.partNumber, true) }
            val queryMatch = query.isBlank() ||
                saved.partNumber.contains(query, true) ||
                saved.name.contains(query, true) ||
                assignedRows.any { it.location.contains(query, true) }
            val emptyLocationMatch = !emptyLocationsOnly || assignedRows.isEmpty()
            val multipleLocationMatch = !multiplePartsLocationsOnly ||
                assignedRows.any { (partsPerLocation[it.location.trim().uppercase()] ?: 0) > 1 }
            val nameMatch = !hasNameOnly || saved.name.isNotBlank()
            val dateMatch = (startMillis == null || saved.addedAt >= startMillis) &&
                (endMillis == null || saved.addedAt <= endMillis)
            queryMatch && emptyLocationMatch && multipleLocationMatch && nameMatch && dateMatch
        }
        .let { rows ->
            if (sortByPartNumber) rows.sortedWith { a, b -> PartsLogic.naturalOrder.compare(a.partNumber, b.partNumber) }
            else rows.sortedByDescending { it.activityAt }
        }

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
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClick = onBack)
                    .padding(horizontal = 10.dp),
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
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClick = onScan)
                    .padding(horizontal = 10.dp),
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

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Filters & sorting", color = c.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(if (filtersExpanded) "Hide" else "Show", Modifier.clip(PillShape)
                .clickable { filtersExpanded = !filtersExpanded }.padding(horizontal = 12.dp, vertical = 8.dp),
                color = c.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        if (filtersExpanded) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(Radius).background(c.surface2).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(emptyLocationsOnly, { emptyLocationsOnly = !emptyLocationsOnly }, label = { Text("Empty locations") })
                    FilterChip(multiplePartsLocationsOnly, { multiplePartsLocationsOnly = !multiplePartsLocationsOnly }, label = { Text("Multiple parts / location") })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(hasNameOnly, { hasNameOnly = !hasNameOnly }, label = { Text("Has part name") })
                    FilterChip(sortByPartNumber, { sortByPartNumber = !sortByPartNumber }, label = { Text(if (sortByPartNumber) "Part number: 1–10" else "Sort: Recent") })
                }
                Text("Input date range (YYYY-MM-DD)", color = c.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillField(fromDate, { fromDate = it.take(10) }, "From date", Modifier.weight(1f), height = 48.dp, fontSize = 13.sp, forceUppercase = false)
                    PillField(toDate, { toDate = it.take(10) }, "To date", Modifier.weight(1f), height = 48.dp, fontSize = 13.sp, forceUppercase = false)
                }
                Text("Invalid dates are ignored. Part number sorting uses natural numeric order.", color = c.muted, fontSize = 11.sp)
            }
        }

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
                        if (vm.addDatabasePart(vm.databasePartInput)) {
                            vm.databasePartInput = ""
                            Toast.makeText(context, vm.scanReviewMessage, Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, vm.scanReviewMessage, Toast.LENGTH_SHORT).show()
                        }
                    },
                    height = 58.dp,
                    horizontalPadding = 24.dp
                )
            }
        }

        CatalogPasteImportCard()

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
                    var editError by remember(part.partNumber) { mutableStateOf("") }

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
                                        onValueChange = { pn = it },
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

                                if (editError.isNotBlank()) {
                                    Text(editError, color = c.error, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    PillButton(
                                        text = "Save",
                                        onClick = {
                                            editError = ""
                                            val newLocations = if (location.isBlank()) emptyList()
                                                else location.split(" · ").map { it.trim() }
                                            if (newLocations.size != locationValues.size || newLocations.any { it.isBlank() }) {
                                                editError = "Keep the same number of locations, separated by ·. Edit each location in place."
                                            } else if (newLocations.distinctBy { it.lowercase() }.size != newLocations.size) {
                                                editError = "Each location must be unique."
                                            } else if (!vm.updateDatabasePart(part.partNumber, pn, name)) {
                                                editError = "Could not save. Check the part number is valid and not already in use."
                                            } else {
                                                partRows.forEach { row ->
                                                    val oldLocationIndex = locationValues.indexOfFirst {
                                                        it.equals(row.location, true)
                                                    }
                                                    if (oldLocationIndex >= 0) {
                                                        if (!vm.updatePart(row.id, pn, newLocations[oldLocationIndex], row.variant)) {
                                                            editError = "A location is restricted to a different part number."
                                                            return@forEach
                                                        }
                                                    }
                                                }
                                                if (editError.isNotBlank()) return@PillButton
                                                editError = ""
                                                Toast.makeText(context, "Changes saved.", Toast.LENGTH_SHORT).show()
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
                                                if (vm.parts.any { it.partNumber.equals(part.partNumber, true) }) {
                                                    editError = "This part is assigned to a location. Remove its inventory assignments before deleting it."
                                                } else {
                                                    vm.deleteDatabasePart(part.partNumber)
                                                    Toast.makeText(context, "Part deleted.", Toast.LENGTH_SHORT).show()
                                                    expanded = false
                                                }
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
