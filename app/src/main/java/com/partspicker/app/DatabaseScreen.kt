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
                it.name.contains(query, true)
        }
        .sortedByDescending { it.activityAt }

    Box(
        Modifier
            .fillMaxSize()
            .background(c.bg)
    ) {
        LazyColumn(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .statusBarsPadding()
                .imePadding(),
            contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "database-header") {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 2.dp),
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
            }

            item(key = "database-search") {
                PillField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Search database",
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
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
            }

            item(key = "database-add") {
                Column(
                    Modifier
                        .padding(horizontal = 16.dp)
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
            }

            item(key = "database-hint") {
                Text(
                    "Tap a part to use it on Home. Edit its name below.",
                    Modifier.padding(horizontal = 22.dp),
                    color = c.muted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            item(key = "database-count") {
                Text(
                    "${matches.size} saved part${if (matches.size == 1) "" else "s"}",
                    Modifier.padding(horizontal = 22.dp, vertical = 1.dp),
                    color = c.text,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            if (matches.isEmpty()) {
                item(key = "database-empty") {
                    Box(
                        Modifier
                            .padding(horizontal = 16.dp)
                            .fillMaxWidth()
                            .clip(RadiusXl)
                            .background(c.surface)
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
                var editing by remember(part.partNumber) { mutableStateOf(false) }
                var pn by remember(part.partNumber, part.name) { mutableStateOf(part.partNumber) }
                var name by remember(part.partNumber, part.name) { mutableStateOf(part.name) }

                Column(
                    Modifier
                        .padding(horizontal = 16.dp)
                        .fillMaxWidth()
                        .clip(Radius)
                        .background(c.surface2)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { vm.useDatabasePart(part.partNumber) }
                                .padding(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                part.partNumber,
                                color = c.text,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (part.name.isNotBlank()) {
                                Text(
                                    part.name,
                                    color = c.muted,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (part.rawBarcodeValue.isNotBlank()) {
                                Text(
                                    "Scanned: ${part.rawBarcodeValue}",
                                    color = c.muted,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Text(
                            "Use",
                            Modifier
                                .clip(PillShape)
                                .clickable {
                                    vm.useDatabasePart(part.partNumber)
                                    onBack()
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            color = c.accent,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (editing) "Close" else "Edit",
                            Modifier
                                .clip(PillShape)
                                .clickable { editing = !editing }
                                .padding(start = 6.dp, end = 2.dp, top = 10.dp, bottom = 10.dp),
                            color = c.accent,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (editing) {
                        PillField(
                            value = pn,
                            onValueChange = { pn = it },
                            placeholder = "Part number",
                            modifier = Modifier.fillMaxWidth(),
                            height = 52.dp,
                            mono = true,
                            fontSize = 15.sp
                        )
                        PillField(
                            value = name,
                            onValueChange = { name = it },
                            placeholder = "Part name (optional)",
                            modifier = Modifier.fillMaxWidth(),
                            height = 52.dp,
                            fontSize = 15.sp,
                            forceUppercase = false
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PillButton(
                                text = "Save",
                                onClick = {
                                    if (vm.updateDatabasePart(part.partNumber, pn, name)) editing = false
                                },
                                height = 46.dp,
                                fontSize = 14.sp,
                                horizontalPadding = 22.dp
                            )
                            Text(
                                "Delete if unused",
                                Modifier
                                    .clip(PillShape)
                                    .clickable {
                                        vm.deleteDatabasePart(part.partNumber)
                                        editing = false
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
