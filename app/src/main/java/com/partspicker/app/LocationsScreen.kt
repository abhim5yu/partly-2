package com.partspicker.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun LocationsScreen(vm: PartsViewModel, onBack: () -> Unit) {
    val c = LocalAppColors.current
    val scheme = MaterialTheme.colorScheme
    var rangeOpen by remember { mutableStateOf(true) }
    var start by remember { mutableStateOf("") }
    var end by remember { mutableStateOf("") }
    var endManuallyEdited by remember { mutableStateOf(false) }
    var letterA by remember { mutableStateOf("") }
    var letterB by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var locationRuleStatus by remember { mutableStateOf("") }
    val openGroups = remember { mutableStateMapOf<String, Boolean>() }
    val groups = remember(vm.locations) { PartsLogic.autoGroupLocations(vm.locations) }
    val result = remember(start, end, letterA, letterB) {
        if (start.isBlank() && end.isBlank()) null
        else PartsLogic.computeRangeCodes(start.trim(), end.trim(), letterA.trim(), letterB.trim())
    }
    val codes = result?.codes
    val preview = codes?.let {
        val sample = if (it.size <= 4) it.joinToString(", ") else "${it[0]}, ${it[1]}, … , ${it.last()}"
        "${it.size} location${if (it.size == 1) "" else "s"}: $sample"
    }.orEmpty()
    val backdrop = rememberGlassBackdrop()

    Box(Modifier.fillMaxSize().background(c.bg)) {
        Box(Modifier.fillMaxSize().background(c.bg).glassBackdropSource(backdrop)) {
            LazyColumn(
                modifier = Modifier.align(Alignment.TopCenter).widthIn(max = 560.dp).fillMaxWidth()
                    .fillMaxHeight().padding(top = 28.dp).windowInsetsPadding(WindowInsets.navigationBars),
                contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "locations-title") {
                    Column(Modifier.padding(horizontal = 22.dp, vertical = 8.dp)) {
                        Eyebrow("Inventory")
                        Text("Locations", color = c.text, fontSize = 38.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1.5).sp)
                        Text("${vm.locations.size} saved locations", color = c.muted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
                item(key = "add-range") {
                    Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp)).background(c.surface).padding(14.dp)) {
                        Row(Modifier.fillMaxWidth().clickable { rangeOpen = !rangeOpen }.padding(6.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Add a location range", color = c.text, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                            Text(if (rangeOpen) "−" else "+", color = c.accent, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        }
                        if (rangeOpen) {
                            RangeInput("From", "13A010101", start) {
                                start = it
                                if (!endManuallyEdited) end = it
                                status = ""
                            }
                            RangeInput("To", "13A010101", end) {
                                end = it
                                endManuallyEdited = true
                                status = ""
                            }
                            Column(
                                Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SectionLabel("Optional suffix range")
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text("Start suffix", color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        PillField(letterA, { letterA = it.filter { ch -> ch.isLetterOrDigit() }.take(4).uppercase(); status = "" }, "A or E1",
                                            Modifier.fillMaxWidth(), lettersOnly = true, centered = true,
                                            background = c.surface, horizontalPadding = 0.dp)
                                    }
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text("End suffix", color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        PillField(letterB, { letterB = it.filter { ch -> ch.isLetterOrDigit() }.take(4).uppercase(); status = "" }, "E or E3",
                                            Modifier.fillMaxWidth(), lettersOnly = true, centered = true,
                                            background = c.surface, horizontalPadding = 0.dp)
                                    }
                                }
                                Text(
                                    "Creates each numbered location with every suffix in the range, e.g. A–E or E1–E3. Leave both blank for number-only locations.",
                                    color = c.muted, fontSize = 12.sp, lineHeight = 17.sp
                                )
                            }
                            if (preview.isNotBlank()) Text(preview, color = c.muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 4.dp))
                            result?.error?.let { Text(it, color = c.error, fontSize = 12.sp) }
                            if (status.isNotBlank()) Text(status, color = c.success, fontSize = 12.sp)
                            PillButton("Add range", onClick = {
                                val generated = codes ?: return@PillButton
                                val group = start.trim() + " – " + end.trim() +
                                    if (letterA.isNotBlank() && letterB.isNotBlank()) " (${letterA.trim()}-${letterB.trim()})" else ""
                                val (added, skipped) = vm.addLocations(generated, group)
                                start = ""; end = ""; endManuallyEdited = false; letterA = ""; letterB = ""
                                status = "$added added" + if (skipped > 0) ", $skipped already existed." else "."
                            }, modifier = Modifier.fillMaxWidth(), enabled = codes != null)
                        }
                    }
                }
                item(key = "saved-locations-heading") {
                    Column {
                        SectionLabel("Saved locations", Modifier.padding(start = 22.dp, top = 4.dp, bottom = 2.dp))
                        if (locationRuleStatus.isNotBlank()) {
                            Text(locationRuleStatus, Modifier.padding(horizontal = 22.dp, vertical = 4.dp), color = c.error, fontSize = 12.sp)
                        }
                        if (vm.locations.isEmpty()) Text("No locations saved yet.", Modifier.padding(horizontal = 22.dp), color = c.muted, fontSize = 14.sp)
                    }
                }
                items(groups, key = { it.first }) { (name, items) ->
                    val expanded = openGroups[name] ?: false
                    var confirmRangeDelete by remember(name) { mutableStateOf(false) }
                    Column(
                        Modifier.padding(horizontal = 16.dp).fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(scheme.surfaceContainerHigh)
                    ) {
                        Row(
                            Modifier.fillMaxWidth().clickable { openGroups[name] = !expanded }
                                .padding(start = 18.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(if (expanded) "−" else "+", color = c.accent, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Column(
                                Modifier.weight(1f).padding(start = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(name, color = scheme.onSurface, fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("(${items.size} locations)", color = scheme.onSurfaceVariant, fontSize = 11.sp)
                                    Row(
                                        Modifier.heightIn(min = 48.dp).clip(CircleShape)
                                            .background(scheme.errorContainer.copy(alpha = 0.25f))
                                            .clickable { confirmRangeDelete = true }
                                            .padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Outlined.Delete, contentDescription = null,
                                            tint = scheme.onErrorContainer, modifier = Modifier.size(15.dp))
                                        Text("Delete", color = scheme.onErrorContainer, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("One part only", color = scheme.onSurfaceVariant, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                Switch(
                                    checked = items.all { it.singlePartOnly },
                                    onCheckedChange = { enabled ->
                                        if (!vm.setLocationGroupSinglePart(items.map { it.id }.toSet(), enabled)) {
                                            locationRuleStatus = "Cannot enable this group: at least one location already contains different part numbers."
                                        } else {
                                            locationRuleStatus = ""
                                        }
                                    }
                                )
                            }
                        }
                        if (expanded) {
                            val locationGroups = items.groupBy { loc ->
                                if (loc.value.length > 3) loc.value.dropLast(3) else loc.value
                            }.toList()
                            locationGroups.forEachIndexed { groupIndex, (prefix, locations) ->
                                Column(
                                    Modifier.padding(horizontal = 12.dp, vertical = 6.dp).fillMaxWidth()
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(scheme.surfaceContainer)
                                ) {
                                    locations.forEachIndexed { index, loc ->
                                        var confirmLocationDelete by remember(loc.id) { mutableStateOf(false) }
                                        Row(
                                            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                                .padding(horizontal = 16.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            val formattedCode: AnnotatedString = buildAnnotatedString {
                                                val splitAt = loc.value.length.coerceAtLeast(3) - 3
                                                val prefixText = loc.value.take(splitAt)
                                                val suffixText = loc.value.drop(splitAt)
                                                pushStyle(SpanStyle(color = scheme.onSurfaceVariant, fontWeight = FontWeight.Normal))
                                                append(prefixText)
                                                pop()
                                                pushStyle(SpanStyle(color = scheme.onSurface, fontWeight = FontWeight.SemiBold))
                                                append(suffixText)
                                                pop()
                                            }
                                            Text(
                                                formattedCode,
                                                Modifier.weight(1f),
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontSize = 14.sp,
                                                    fontFeatureSettings = "tnum"
                                                )
                                            )
                                            IconButton(
                                                onClick = { confirmLocationDelete = true },
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(Icons.Outlined.Delete, contentDescription = "Delete ${loc.value}",
                                                    tint = scheme.onSurfaceVariant)
                                            }
                                        }
                                        if (index < locations.lastIndex) {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(horizontal = 16.dp),
                                                thickness = 1.dp,
                                                color = scheme.outlineVariant.copy(alpha = 0.4f)
                                            )
                                        }
                                        if (confirmLocationDelete) AlertDialog(
                                            onDismissRequest = { confirmLocationDelete = false },
                                            title = { Text("Delete location?") },
                                            text = { Text("Remove ${loc.value} from saved locations? Parts assigned here will remain in inventory.") },
                                            confirmButton = {
                                                TextButton(onClick = {
                                                    confirmLocationDelete = false
                                                    vm.deleteLocation(loc.id)
                                                }) { Text("Delete") }
                                            },
                                            dismissButton = { TextButton(onClick = { confirmLocationDelete = false }) { Text("Cancel") } }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (confirmRangeDelete) AlertDialog(
                        onDismissRequest = { confirmRangeDelete = false },
                        title = { Text("Delete this entire range?") },
                        text = { Text("This removes all ${items.size} saved locations in “$name”. Parts assigned to these locations are not deleted; their location text remains in the inventory.") },
                        confirmButton = {
                            TextButton(onClick = {
                                confirmRangeDelete = false
                                vm.deleteLocations(items.map { it.id }.toSet())
                                openGroups.remove(name)
                            }) { Text("Delete range") }
                        },
                        dismissButton = { TextButton(onClick = { confirmRangeDelete = false }) { Text("Cancel") } }
                    )
                }
            }
        }
        CompositionLocalProvider(LocalGlassBackdrop provides backdrop) {
            Dock("Back", Icons.AutoMirrored.Filled.ArrowBack, onBack, Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun RangeInput(
    label: String, placeholder: String, value: String, onValue: (String) -> Unit
) {
    val c = LocalAppColors.current
    Column(Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(18.dp)).background(c.surface2).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)) {
        SectionLabel(label)
        PillField(value, onValue, placeholder, Modifier.fillMaxWidth(), mono = true, fontWeight = FontWeight.Bold, background = c.surface)
    }
}
