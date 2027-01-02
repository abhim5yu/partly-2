package com.partspicker.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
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

private data class PendingDatabaseEdit(val oldPartNumber: String, val newPartNumber: String, val name: String, val price: String, val model: String, val variant: String, val changes: List<Pair<String, String>>, val location: String, val existingPartNumber: String)

@Composable
fun DatabaseScreen(vm: PartsViewModel, onBack: () -> Unit, onScan: () -> Unit) {
    val c = LocalAppColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var aiLocation by remember { mutableStateOf("") }
    var aiPrompt by remember { mutableStateOf("") }
    var aiResult by remember { mutableStateOf("") }
    var aiStatus by remember { mutableStateOf("") }
    var showNewEntry by rememberSaveable { mutableStateOf(false) }
    var query by remember(vm.databaseEditTarget) { mutableStateOf(vm.databaseEditTarget.orEmpty()) }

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
        Row(
            Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Filled.ArrowBack,
                contentDescription = "Back",
                tint = c.text,
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                    .clickable(role = Role.Button, onClick = onBack).padding(10.dp)
            )
            Text(
                "Database",
                Modifier.weight(1f).padding(start = 8.dp),
                color = c.text,
                fontSize = 27.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.8).sp
            )
            Row(
                Modifier.clip(PillShape).background(c.surface).clickable { showNewEntry = !showNewEntry }
                    .padding(horizontal = 16.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Text(if (showNewEntry) "−" else "+", color = c.accent, fontSize = 23.sp, fontWeight = FontWeight.Medium)
                Text(if (showNewEntry) "Close" else "New", color = c.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        PillField(
            value = query,
            onValueChange = { query = it },
            placeholder = "Search database",
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .fillMaxWidth()
                .lift(PillShape, 3.dp),
            height = 52.dp,
            fontSize = 15.sp,
            background = c.surface,
            forceUppercase = false,
            trailing = {
                Icon(
                    Icons.Filled.QrCodeScanner,
                    contentDescription = "Scan part number",
                    tint = c.accent,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button, onClick = onScan).padding(9.dp)
                )
            },
            leading = {
                Icon(
                    Icons.Filled.Search,
                    contentDescription = null,
                    tint = c.muted,
                    modifier = Modifier.size(21.dp)
                )
            }
        )

        if (showNewEntry) {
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

            var newPartName by rememberSaveable { mutableStateOf("") }
            var newPartPrice by rememberSaveable { mutableStateOf("") }
            var newPartModel by rememberSaveable { mutableStateOf("") }
            var newPartVariant by rememberSaveable { mutableStateOf("") }

            PillField(
                value = newPartName, onValueChange = { newPartName = it },
                placeholder = "Part name", modifier = Modifier.fillMaxWidth(),
                height = 50.dp, fontSize = 14.sp, background = c.surface2
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillField(
                    value = newPartModel, onValueChange = { newPartModel = it },
                    placeholder = "Vehicle model", modifier = Modifier.weight(1f),
                    height = 50.dp, fontSize = 13.sp, background = c.surface2,
                    forceUppercase = false
                )
                PillField(
                    value = newPartVariant, onValueChange = { newPartVariant = it },
                    placeholder = "Variant / trim", modifier = Modifier.weight(1f),
                    height = 50.dp, fontSize = 13.sp, background = c.surface2,
                    forceUppercase = false
                )
            }
            PillField(
                value = newPartPrice, onValueChange = { newPartPrice = it },
                placeholder = "Price (₹)", modifier = Modifier.fillMaxWidth(),
                height = 50.dp, fontSize = 14.sp, background = c.surface2,
                forceUppercase = false
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PillField(
                    value = vm.databasePartInput,
                    onValueChange = { vm.onDatabasePartInputChanged(it) },
                    placeholder = "Part number",
                    modifier = Modifier.weight(1f),
                    height = 52.dp,
                    mono = true,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                PillButton(
                    text = "Add",
                    onClick = {
                        if (vm.addDatabasePart(vm.databasePartInput, name = newPartName, price = newPartPrice, model = newPartModel, variant = newPartVariant)) {
                            vm.databasePartInput = ""
                            newPartName = ""
                            newPartPrice = ""
                            newPartModel = ""
                            newPartVariant = ""
                            Toast.makeText(context, vm.scanReviewMessage, Toast.LENGTH_SHORT).show()
                            showNewEntry = false
                        } else {
                            Toast.makeText(context, vm.scanReviewMessage, Toast.LENGTH_SHORT).show()
                        }
                    },
                    height = 58.dp,
                    horizontalPadding = 24.dp
                )
            }
        }
        }

        // The database list and expanded edit cards share one scroll container.
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = 10.dp)
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(c.surface)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "ai-part-lookup") {
                    var aiExpanded by remember { mutableStateOf(false) }
                    Column(
                        Modifier.padding(horizontal = 16.dp).fillMaxWidth()
                            .clip(Radius).background(c.surface2).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                .clickable { aiExpanded = !aiExpanded }.padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("AI PART LOOKUP", color = c.text, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                                Text("Find and name parts with missing details", color = c.muted, fontSize = 11.sp)
                            }
                            Icon(
                                imageVector = if (aiExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                contentDescription = if (aiExpanded) "Collapse AI lookup" else "Expand AI lookup",
                                tint = c.muted,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        if (aiExpanded) {
                            Text("Randomly selects up to 50 parts with no saved name.", color = c.muted, fontSize = 11.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                PillButton(text = "Generate prompt", onClick = {
                                    aiPrompt = vm.buildAiLookupPrompt()
                                    aiStatus = if (aiPrompt.isBlank()) "No unnamed parts found." else "Prompt ready. Copy it into your AI app."
                                }, height = 40.dp, horizontalPadding = 12.dp)
                                if (aiPrompt.isNotBlank()) PillButton(text = "Copy prompt", onClick = {
                                    clipboard.setText(AnnotatedString(aiPrompt))
                                    aiStatus = "Prompt copied."
                                }, height = 40.dp, horizontalPadding = 12.dp)
                            }
                            if (aiPrompt.isNotBlank()) {
                                Text("Prompt ready · up to 50 part numbers", color = c.muted, fontSize = 11.sp)
                            }
                            OutlinedTextField(
                                value = aiResult, onValueChange = { aiResult = it },
                                modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 3,
                                label = { Text("Paste AI JSON response") }
                            )
                            PillButton(text = "Import results", onClick = {
                                aiStatus = vm.importAiLookupResults(aiResult)
                                Toast.makeText(context, aiStatus, Toast.LENGTH_LONG).show()
                            }, height = 40.dp, horizontalPadding = 16.dp)
                            if (aiStatus.isNotBlank()) Text(aiStatus, color = c.muted, fontSize = 11.sp)
                        }
                    }
                }

                item(key = "vehicle-model-browser") {
                    var expandedFamily by rememberSaveable { mutableStateOf("") }
                    var expandedModel by rememberSaveable { mutableStateOf("") }
                    Column(
                        Modifier.padding(horizontal = 16.dp).fillMaxWidth()
                            .clip(Radius).background(c.surface2).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Text("VEHICLE MODEL INDEX", color = c.text, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp)
                        Text("Browse saved part numbers by model and variant.", color = c.muted, fontSize = 11.sp)
                        KiaCatalog.families.forEach { (family, modelNames) ->
                            val familyCount = matches.count { it.model in modelNames }
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp))
                                    .clickable { expandedFamily = if (expandedFamily == family) "" else family; expandedModel = "" }
                                    .padding(vertical = 7.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(family, Modifier.weight(1f), color = c.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text("${familyCount} parts", color = c.muted, fontSize = 11.sp)
                                Icon(if (expandedFamily == family) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                    contentDescription = null, tint = c.muted)
                            }
                            if (expandedFamily == family) {
                                modelNames.forEach { modelName ->
                                    val modelParts = matches.filter { it.model == modelName }
                                    Column(Modifier.fillMaxWidth().padding(start = 10.dp)) {
                                        Row(
                                            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                                                .clickable { expandedModel = if (expandedModel == modelName) "" else modelName }
                                                .padding(vertical = 7.dp, horizontal = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(modelName, Modifier.weight(1f), color = c.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            Text("${modelParts.size}", color = c.muted, fontSize = 11.sp)
                                            Icon(if (expandedModel == modelName) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                                contentDescription = null, tint = c.muted, modifier = Modifier.size(18.dp))
                                        }
                                        if (expandedModel == modelName) {
                                            val byVariant = modelParts.groupBy { it.variant.ifBlank { "Unspecified variant" } }
                                            if (byVariant.isEmpty()) {
                                                Text("No parts assigned.", Modifier.padding(start = 8.dp, bottom = 6.dp), color = c.muted, fontSize = 11.sp)
                                            } else byVariant.forEach { (trim, saved) ->
                                                Text(trim, Modifier.padding(start = 10.dp, top = 3.dp), color = c.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                                saved.forEach { savedPart ->
                                                    Text(savedPart.partNumber, Modifier.padding(start = 20.dp, top = 2.dp, bottom = 2.dp),
                                                        color = c.muted, fontSize = 11.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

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

                    var expanded by remember(part.partNumber, vm.databaseEditTarget, query) { mutableStateOf(part.partNumber.equals(vm.databaseEditTarget, true) || (query.isNotBlank() && (part.partNumber.contains(query, true) || part.name.contains(query, true)))) }
                    var pn by remember(part.partNumber, part.name) { mutableStateOf(part.partNumber) }
                    var name by remember(part.partNumber, part.name) { mutableStateOf(part.name) }
                    var price by remember(part.partNumber, part.price) { mutableStateOf(part.price) }
                    var model by remember(part.partNumber, part.model) { mutableStateOf(part.model) }
                    var variant by remember(part.partNumber, part.variant) { mutableStateOf(part.variant) }
                    var location by remember(part.partNumber, locationValues) {
                        mutableStateOf(locationValues.joinToString(" · "))
                    }
                    var editError by remember(part.partNumber) { mutableStateOf("") }
                    var isEditing by remember(part.partNumber, vm.databaseEditTarget) { mutableStateOf(true) }
                    var pendingEdit by remember(part.partNumber) { mutableStateOf<PendingDatabaseEdit?>(null) }

                    Column(
                        Modifier
                            .padding(horizontal = 16.dp)
                            .fillMaxWidth()
                            .clip(Radius)
                            .background(c.bg)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { expanded = !expanded }
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(part.partNumber, color = c.text, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(listOf(part.name, part.model).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "No part details" }, color = c.muted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            if (locationValues.isNotEmpty()) {
                                Row(
                                    Modifier.clip(RoundedCornerShape(10.dp)).background(c.surface2).padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text("⌖", color = c.accent, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                    Text(locationValues.joinToString(" · "), color = c.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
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
                                Modifier.fillMaxWidth().padding(top = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text("PART NAME", color = c.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                    PillField(
                                        value = name,
                                        onValueChange = { name = it },
                                        placeholder = "Part name",
                                        modifier = Modifier.fillMaxWidth(),
                                        height = 52.dp,
                                        fontSize = 15.sp,
                                        background = c.surface2,
                                        readOnly = !isEditing
                                    )
                                }

                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(Modifier.weight(1.15f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text("PART NUMBER", color = c.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        PillField(
                                            value = pn, onValueChange = { pn = it }, placeholder = "Part number",
                                            modifier = Modifier.fillMaxWidth(), height = 50.dp, mono = true,
                                            fontSize = 12.sp, horizontalPadding = 9.dp, background = c.surface2,
                                            readOnly = !isEditing
                                        )
                                    }
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text("LOCATION", color = c.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        PillField(
                                            value = location, onValueChange = { location = it }, placeholder = "Location",
                                            modifier = Modifier.fillMaxWidth(), height = 50.dp,
                                            fontSize = 12.sp, horizontalPadding = 9.dp, background = c.surface2,
                                            readOnly = !isEditing
                                        )
                                        val locationOccupants = if (location.isBlank()) emptyList() else vm.parts
                                            .filter { it.location.equals(location.trim(), ignoreCase = true) && !it.partNumber.equals(part.partNumber, ignoreCase = true) }
                                            .map { it.partNumber }.distinct()
                                        if (locationOccupants.isNotEmpty()) {
                                            Text("Already in this location: ${locationOccupants.joinToString(", ")}",
                                                color = c.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                        } else if (location.isNotBlank()) {
                                            Text("No other part is assigned to this location.", color = c.muted, fontSize = 11.sp)
                                        }
                                    }
                                    Column(Modifier.weight(0.72f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text("PRICE", color = c.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        PillField(
                                            value = price, onValueChange = { price = it }, placeholder = "₹ Price",
                                            modifier = Modifier.fillMaxWidth(), height = 50.dp,
                                            fontSize = 12.sp, horizontalPadding = 8.dp, background = c.surface2,
                                            forceUppercase = false, readOnly = !isEditing
                                        )
                                    }
                                }

                                var modelMenuExpanded by remember(part.partNumber) { mutableStateOf(false) }
                                var variantMenuExpanded by remember(part.partNumber) { mutableStateOf(false) }
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text("VEHICLE MODEL", color = c.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp)
                                    Box {
                                        PillField(
                                            value = model, onValueChange = { model = it; variant = "" }, placeholder = "Select Kia model",
                                            modifier = Modifier.fillMaxWidth().clickable(enabled = isEditing) { modelMenuExpanded = true },
                                            height = 52.dp, fontSize = 15.sp, background = c.surface2,
                                            forceUppercase = false, readOnly = true,
                                            trailing = {
                                                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Choose vehicle model",
                                                    tint = c.muted, modifier = Modifier.size(22.dp))
                                            }
                                        )
                                        androidx.compose.material3.DropdownMenu(
                                            expanded = modelMenuExpanded && isEditing,
                                            onDismissRequest = { modelMenuExpanded = false },
                                            modifier = Modifier.heightIn(max = 320.dp)
                                        ) {
                                            KiaCatalog.models.keys.forEach { option ->
                                                androidx.compose.material3.DropdownMenuItem(
                                                    text = { Text(option) },
                                                    onClick = { model = option; variant = ""; modelMenuExpanded = false }
                                                )
                                            }
                                        }
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text("VARIANT / TRIM", color = c.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp)
                                    Box {
                                        PillField(
                                            value = variant, onValueChange = { variant = it }, placeholder = "Select variant",
                                            modifier = Modifier.fillMaxWidth().clickable(enabled = isEditing && model.isNotBlank()) { variantMenuExpanded = true },
                                            height = 52.dp, fontSize = 15.sp, background = c.surface2,
                                            forceUppercase = false, readOnly = true,
                                            trailing = {
                                                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Choose vehicle variant",
                                                    tint = if (model.isBlank()) c.muted.copy(alpha = 0.45f) else c.muted,
                                                    modifier = Modifier.size(22.dp))
                                            }
                                        )
                                        androidx.compose.material3.DropdownMenu(
                                            expanded = variantMenuExpanded && isEditing,
                                            onDismissRequest = { variantMenuExpanded = false },
                                            modifier = Modifier.heightIn(max = 320.dp)
                                        ) {
                                            KiaCatalog.models[model]?.forEach { option ->
                                                androidx.compose.material3.DropdownMenuItem(
                                                    text = { Text(option) },
                                                    onClick = { variant = option; variantMenuExpanded = false }
                                                )
                                            }
                                        }
                                    }
                                }
                                if (editError.isNotBlank()) {
                                    Text(editError, color = c.error, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    if (!isEditing) {
                                        PillButton(
                                            text = "Edit",
                                            onClick = { isEditing = true },
                                            height = 44.dp,
                                            fontSize = 14.sp,
                                            horizontalPadding = 22.dp
                                        )
                                    } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PillButton(
                                        text = "Cancel",
                                        onClick = {
                                            pn = part.partNumber
                                            name = part.name
                                            price = part.price
                                            model = part.model
                                            variant = part.variant
                                            location = locationValues.joinToString(" · ")
                                            editError = ""
                                            isEditing = false
                                        },
                                        height = 44.dp,
                                        fontSize = 14.sp,
                                        horizontalPadding = 14.dp,
                                        container = c.surface2,
                                        content = c.text
                                    )
                                    PillButton(
                                        text = "Save Changes",
                                        onClick = {
                                            editError = ""
                                            val newLocations = when {
                                                locationValues.isEmpty() -> if (location.isBlank()) emptyList() else listOf(location.trim())
                                                location.isBlank() -> List(locationValues.size) { "" }
                                                else -> location.split('·').map { it.trim() }
                                            }
                                            if (locationValues.isNotEmpty() && newLocations.size != locationValues.size) {
                                                editError = "Keep one location value per existing assignment, separated by ·. Leave a value blank to remove that assignment."
                                            } else if (newLocations.filter { it.isNotBlank() }.distinctBy { it.replace(Regex("\\s+"), "").uppercase() }.size != newLocations.count { it.isNotBlank() }) {
                                                editError = "Each non-empty location must be unique."
                                            } else {
                                                val changes = if (locationValues.isEmpty()) newLocations.map { "" to it } else locationValues.zip(newLocations)
                                                val result = vm.updateDatabasePartWithLocations(part.partNumber, pn, name, price, model, variant, changes)
                                                when {
                                                    result.saved -> {
                                                        editError = ""
                                                        Toast.makeText(context, "Changes saved.", Toast.LENGTH_SHORT).show()
                                                        isEditing = false
                                                        expanded = false
                                                        vm.databaseEditTarget = null
                                                    }
                                                    result.conflictLocation.isNotBlank() -> pendingEdit = PendingDatabaseEdit(
                                                        part.partNumber, pn, name, price, model, variant, changes,
                                                        result.conflictLocation, result.existingPartNumber
                                                    )
                                                    else -> editError = result.error.ifBlank { "Could not save these changes." }
                                                }
                                            }
                                        },
                                        height = 44.dp,
                                        fontSize = 14.sp,
                                        horizontalPadding = 22.dp
                                    )
                                    }
                                    Text(
                                        if (locationValues.isEmpty()) "No location assigned" else "Clear location",
                                        Modifier
                                            .clip(PillShape)
                                            .clickable(enabled = locationValues.isNotEmpty()) {
                                                if (vm.clearDatabasePartLocations(part.partNumber)) {
                                                    location = ""
                                                    editError = ""
                                                    Toast.makeText(context, "Location cleared. Part details are still saved.", Toast.LENGTH_SHORT).show()
                                                } else {
                                                    editError = "No saved location assignment was found."
                                                }
                                            }
                                            .padding(horizontal = 8.dp, vertical = 12.dp),
                                        color = if (locationValues.isEmpty()) c.muted else c.accent,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                    pendingEdit?.let { pending ->
                        AlertDialog(
                            onDismissRequest = { pendingEdit = null },
                            title = { Text("Replace the part in this location?") },
                            text = { Text("${pending.location} already contains ${pending.existingPartNumber}. Replace it with ${pending.newPartNumber}? The existing assignment will be removed.") },
                            confirmButton = {
                                TextButton(onClick = {
                                    val result = vm.updateDatabasePartWithLocations(
                                        pending.oldPartNumber, pending.newPartNumber, pending.name,
                                        pending.price, pending.model, pending.variant, pending.changes,
                                        replaceRestrictedConflict = true
                                    )
                                    pendingEdit = null
                                    if (result.saved) {
                                        Toast.makeText(context, "Changes saved. Existing assignment replaced.", Toast.LENGTH_SHORT).show()
                                        isEditing = false
                                        expanded = false
                                        vm.databaseEditTarget = null
                                    } else editError = result.error.ifBlank { "The location changed. Review the entry and try again." }
                                }) { Text("Replace") }
                            },
                            dismissButton = { TextButton(onClick = { pendingEdit = null }) { Text("Cancel") } }
                        )
                    }
                }
            }
        }
    }
}
