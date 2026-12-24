package com.partspicker.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatabaseScreen(vm: PartsViewModel, onBack: () -> Unit, onScan: () -> Unit) {
    val c = LocalAppColors.current
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var filterMenuExpanded by remember { mutableStateOf(false) }
    var datePickerOpen by remember { mutableStateOf(false) }
    var emptyLocationsOnly by remember { mutableStateOf(false) }
    var multiplePartsLocationsOnly by remember { mutableStateOf(false) }
    var hasNameOnly by remember { mutableStateOf(false) }
    var selectedStartMillis by remember { mutableStateOf<Long?>(null) }
    var selectedEndMillis by remember { mutableStateOf<Long?>(null) }
    var sortOrder by remember { mutableStateOf("time_desc") }
    val dateRangeState = rememberDateRangePickerState(
        initialSelectedStartDateMillis = selectedStartMillis,
        initialSelectedEndDateMillis = selectedEndMillis
    )
    val dateFormatter = remember { DateTimeFormatter.ofPattern("dd MMM yyyy") }
    fun formatDate(millis: Long?): String = millis?.let {
        Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate().format(dateFormatter)
    } ?: ""
    val activeFilterCount = listOf(emptyLocationsOnly, multiplePartsLocationsOnly, hasNameOnly,
        selectedStartMillis != null || selectedEndMillis != null).count { it }
    val startMillis = selectedStartMillis?.let {
        Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
            .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }
    val endMillis = selectedEndMillis?.let {
        Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().plusDays(1)
            .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() - 1
    }
    val partsPerLocation = remember(vm.parts) {
        vm.parts.groupBy { it.location.trim().uppercase() }
            .mapValues { (_, rows) -> rows.map { it.partNumber.trim().uppercase() }.distinct().size }
    }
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
            when (sortOrder) {
                "time_asc" -> rows.sortedBy { it.activityAt }
                "part_asc" -> rows.sortedWith { a, b -> PartsLogic.naturalOrder.compare(a.partNumber, b.partNumber) }
                "part_desc" -> rows.sortedWith { a, b -> PartsLogic.naturalOrder.compare(b.partNumber, a.partNumber) }
                "location_asc" -> rows.sortedBy { part -> vm.parts.filter { it.partNumber.equals(part.partNumber, true) }.minOfOrNull { it.location.lowercase() } ?: "" }
                "location_desc" -> rows.sortedByDescending { part -> vm.parts.filter { it.partNumber.equals(part.partNumber, true) }.minOfOrNull { it.location.lowercase() } ?: "" }
                else -> rows.sortedByDescending { it.activityAt }
            }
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
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box {
                Surface(onClick = { filterMenuExpanded = true }, shape = RoundedCornerShape(50),
                    color = c.surface2, contentColor = c.text,
                    border = androidx.compose.foundation.BorderStroke(1.dp, c.muted.copy(alpha = 0.22f))) {
                    Row(Modifier.height(42.dp).padding(horizontal = 13.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Icon(Icons.Filled.Tune, null, tint = c.accent, modifier = Modifier.size(18.dp))
                        Text(if (activeFilterCount > 0) "Filter & Sort ($activeFilterCount)" else "Filter & Sort",
                            fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Icon(Icons.Filled.ArrowDropDown, null, tint = c.muted, modifier = Modifier.size(19.dp))
                    }
                }
                DropdownMenu(filterMenuExpanded, { filterMenuExpanded = false },
                    modifier = Modifier.background(c.surface2, RoundedCornerShape(16.dp))) {
                    Text("FILTERS", Modifier.padding(start = 16.dp, top = 8.dp, bottom = 4.dp),
                        color = c.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    @Composable fun filterItem(label: String, checked: Boolean, toggle: () -> Unit) {
                        DropdownMenuItem(text = { Text(label, fontSize = 13.sp, color = c.text) },
                            onClick = toggle,
                            trailingIcon = if (checked) ({ Icon(Icons.Filled.Check, null, tint = c.accent) }) else null)
                    }
                    filterItem("Empty locations", emptyLocationsOnly) { emptyLocationsOnly = !emptyLocationsOnly }
                    filterItem("Multiple parts / location", multiplePartsLocationsOnly) { multiplePartsLocationsOnly = !multiplePartsLocationsOnly }
                    filterItem("Has part name", hasNameOnly) { hasNameOnly = !hasNameOnly }
                    DropdownMenuItem(text = { Text("Date range...", fontSize = 13.sp, color = c.text) },
                        onClick = { filterMenuExpanded = false; datePickerOpen = true },
                        trailingIcon = { Icon(Icons.Filled.DateRange, null, tint = c.accent) })
                    HorizontalDivider(color = Color(0xFF3A342C))
                    Text("SORT ORDER", Modifier.padding(start = 16.dp, top = 8.dp, bottom = 4.dp),
                        color = c.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    listOf("time_desc" to "Time: Newest first (Desc)", "time_asc" to "Time: Oldest first (Asc)",
                        "part_asc" to "Part number: A–Z (Asc)", "part_desc" to "Part number: Z–A (Desc)",
                        "location_asc" to "Location: A–Z (Asc)", "location_desc" to "Location: Z–A (Desc)").forEach { (key, label) ->
                        DropdownMenuItem(
                            text = { Text(label, fontSize = 12.sp, color = if (sortOrder == key) c.accent else c.text,
                                fontWeight = if (sortOrder == key) FontWeight.Bold else FontWeight.Normal) },
                            onClick = { sortOrder = key; filterMenuExpanded = false },
                            trailingIcon = if (sortOrder == key) ({ Icon(Icons.Filled.RadioButtonChecked, null, tint = c.accent, modifier = Modifier.size(18.dp)) }) else null)
                    }
                    if (activeFilterCount > 0) {
                        HorizontalDivider(color = Color(0xFF3A342C))
                        DropdownMenuItem(text = { Text("Reset filters", color = c.accent, fontWeight = FontWeight.Bold) },
                            onClick = {
                                emptyLocationsOnly = false; multiplePartsLocationsOnly = false; hasNameOnly = false
                                selectedStartMillis = null; selectedEndMillis = null; dateRangeState.setSelection(null, null); filterMenuExpanded = false
                            })
                    }
                }
            }
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (emptyLocationsOnly) InputChip(true, { emptyLocationsOnly = false },
                    label = { Text("Empty locations", fontSize = 11.sp) },
                    trailingIcon = { Icon(Icons.Filled.Close, null, modifier = Modifier.size(14.dp)) })
                if (multiplePartsLocationsOnly) InputChip(true, { multiplePartsLocationsOnly = false },
                    label = { Text("Multiple parts / location", fontSize = 11.sp) },
                    trailingIcon = { Icon(Icons.Filled.Close, null, modifier = Modifier.size(14.dp)) })
                if (hasNameOnly) InputChip(true, { hasNameOnly = false },
                    label = { Text("Has part name", fontSize = 11.sp) },
                    trailingIcon = { Icon(Icons.Filled.Close, null, modifier = Modifier.size(14.dp)) })
                if (selectedStartMillis != null || selectedEndMillis != null) {
                    val dateLabel = listOf(formatDate(selectedStartMillis), formatDate(selectedEndMillis))
                        .filter { it.isNotBlank() }.joinToString(" – ")
                    InputChip(true, { selectedStartMillis = null; selectedEndMillis = null; dateRangeState.setSelection(null, null) },
                        label = { Text(dateLabel, fontSize = 11.sp) },
                        trailingIcon = { Icon(Icons.Filled.Close, null, modifier = Modifier.size(14.dp)) })
                }
            }
        }
        if (datePickerOpen) {
            DatePickerDialog(onDismissRequest = { datePickerOpen = false },
                confirmButton = { TextButton(onClick = {
                    selectedStartMillis = dateRangeState.selectedStartDateMillis
                    selectedEndMillis = dateRangeState.selectedEndDateMillis
                    datePickerOpen = false
                }) { Text("Apply", color = c.accent) } },
                dismissButton = { TextButton(onClick = { datePickerOpen = false }) { Text("Cancel", color = c.muted) } },
                colors = DatePickerDefaults.colors(containerColor = c.surface2)) {
                DateRangePicker(state = dateRangeState, title = {
                    Text("Filter by input date", Modifier.padding(start = 24.dp, top = 16.dp))
                }, showModeToggle = false)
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
