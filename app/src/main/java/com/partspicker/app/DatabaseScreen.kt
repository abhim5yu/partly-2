package com.partspicker.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun DatabaseScreen(vm: PartsViewModel, onBack: () -> Unit, onScan: () -> Unit) {
    val c = LocalAppColors.current
    var query by remember { mutableStateOf("") }
    var newPartNumber by remember { mutableStateOf("") }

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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PillField(
                    value = newPartNumber,
                    onValueChange = { newPartNumber = it },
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
                        if (vm.addDatabasePart(newPartNumber)) newPartNumber = ""
                    },
                    height = 58.dp,
                    horizontalPadding = 24.dp
                )
            }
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
                    var expanded by remember(part.partNumber) { mutableStateOf(false) }
                    var pn by remember(part.partNumber, part.name) { mutableStateOf(part.partNumber) }
                    var name by remember(part.partNumber, part.name) { mutableStateOf(part.name) }

                    val partLocations = vm.parts
                        .filter { it.partNumber.equals(part.partNumber, true) }
                        .map { it.location }
                        .distinctBy { it.lowercase() }

                    Column(
                        Modifier
                            .padding(horizontal = 16.dp)
                            .fillMaxWidth()
                            .clip(Radius)
                            .background(c.surface2)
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
                            Text(
                                if (expanded) "Close" else "Details",
                                color = c.accent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (expanded) {
                            Column(
                                Modifier.fillMaxWidth().padding(top = 2.dp),
                                verticalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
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
                                    height = 50.dp,
                                    mono = true,
                                    fontSize = 15.sp
                                )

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
                                    height = 50.dp,
                                    fontSize = 15.sp,
                                    forceUppercase = false
                                )

                                Text(
                                    "LOCATION${if (partLocations.size == 1) "" else "S"}",
                                    color = c.muted,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                                Text(
                                    partLocations.takeIf { it.isNotEmpty() }?.joinToString(" · ")
                                        ?: "No location assigned",
                                    color = c.text,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    PillButton(
                                        text = "Save",
                                        onClick = {
                                            if (vm.updateDatabasePart(part.partNumber, pn, name)) {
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
                                        color = c.muted,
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
