package com.partspicker.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AppSheets(vm: PartsViewModel) {
    if (vm.showDupView) DupViewSheet(vm)
    vm.pendingDup?.let { DupAddSheet(vm, it) }
    vm.pendingConflict?.let { ConflictSheet(vm, it) }
    if (vm.locSheetKey != null) LocationSheet(vm)
}

@Composable
private fun DupAddSheet(vm: PartsViewModel, p: PendingDup) {
    val c = LocalAppColors.current
    AppSheet(onDismiss = vm::cancelDupAdd) {
        Column(
            Modifier.padding(start = 4.dp, end = 4.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("This part is already saved:", color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            PartNumberText(p.partNumber, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            Text(
                "Do you want to add it to \"${p.location}\" too?",
                color = c.text, fontSize = 16.sp, fontWeight = FontWeight.Bold
            )
        }
        ChipRow(p.elsewhere, Modifier.padding(start = 4.dp, end = 4.dp, bottom = 20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton("Cancel", vm::cancelDupAdd, Modifier.weight(1f), container = c.surface2, content = c.text)
            PillButton("Add here", vm::confirmDupAdd, Modifier.weight(1f))
        }
    }
}

/**
 * Shown when the Location box already holds a different part number than the one
 * being typed in. Shows the two parts stacked (what's already there vs. what's
 * incoming) so it's visually obvious which is which, then three plain, full-width
 * actions instead of a cramped three-across row.
 */
@Composable
private fun ConflictSheet(vm: PartsViewModel, p: PendingConflict) {
    val c = LocalAppColors.current
    AppSheet(onDismiss = vm::cancelConflict) {
        Text(
            "This location already has a different part",
            Modifier.padding(start = 4.dp, end = 4.dp, bottom = 2.dp),
            color = c.text, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp
        )
        Text(
            p.location,
            Modifier.padding(start = 4.dp, end = 4.dp, bottom = 16.dp),
            color = c.muted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold
        )

        Column(
            Modifier
                .fillMaxWidth()
                .clip(Radius)
                .background(c.surface2)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ConflictPartRow(label = "Already saved here", partNumber = p.existingPartNumber, dotColor = c.muted)
            HorizontalDivider(color = c.line)
            ConflictPartRow(label = "You're adding", partNumber = p.partNumber, dotColor = c.accent)
        }

        Column(Modifier.padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton(
                "Replace — keep only \"${p.partNumber}\" here",
                vm::conflictReplace,
                Modifier.fillMaxWidth(),
                container = c.error, content = Color.White,
                fontSize = 14.sp
            )
            if (!p.isRestricted) {
                PillButton(
                    "Keep both parts in this location",
                    vm::conflictAddAnyway,
                    Modifier.fillMaxWidth(),
                    container = c.surface2, content = c.text,
                    fontSize = 14.sp
                )
            }
            PillButton(
                "Cancel",
                vm::cancelConflict,
                Modifier.fillMaxWidth(),
                container = Color.Transparent, content = c.muted,
                fontSize = 14.sp
            )
        }
    }
}

@Composable
private fun ConflictPartRow(label: String, partNumber: String, dotColor: Color) {
    val c = LocalAppColors.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(dotColor))
        Column {
            Text(label, color = c.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            PartNumberText(
                partNumber,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp
            )
        }
    }
}

@Composable
private fun DupViewSheet(vm: PartsViewModel) {
    val c = LocalAppColors.current
    val groups = PartsLogic.findDuplicates(vm.parts, vm.ignoredDups)
    val hidden = PartsLogic.findDuplicates(vm.parts, vm.ignoredDups, includeIgnored = true).size - groups.size

    AppSheet(onDismiss = { vm.showDupView = false }) {
        Row(
            Modifier.fillMaxWidth().padding(bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "Duplicates",
                Modifier.padding(horizontal = 4.dp),
                color = c.text, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.9).sp
            )
            IconBtn(Icons.Filled.Close, "Close", { vm.showDupView = false }, background = c.surface2)
        }

        if (groups.isEmpty()) {
            Text("No duplicates.", Modifier.padding(6.dp), color = c.muted, fontSize = 14.sp)
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            groups.forEach { g ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .lift(Radius, 3.dp)
                        .clip(Radius)
                        .background(c.surface)
                        .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PartNumberText(
                            g.partNumber,
                            Modifier.weight(1f),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            maxLines = 2
                        )
                        Text("${g.locations.size} locations", color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        PillButton(
                            "Ignore",
                            onClick = { vm.ignoreDuplicate(g.partNumber.lowercase()) },
                            container = c.surface2, content = c.text,
                            height = 38.dp, fontSize = 13.sp, horizontalPadding = 16.dp
                        )
                    }
                    Text(
                        "Tap the location to keep — it'll be removed from the rest.",
                        Modifier.padding(top = 10.dp),
                        color = c.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold
                    )
                    DuplicateLocationChips(
                        partNumber = g.partNumber,
                        locations = g.locations,
                        vm = vm,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        }
        if (hidden > 0) {
            PillButton(
                "Restore $hidden ignored",
                onClick = vm::restoreIgnored,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                container = Color.Transparent, content = c.muted,
                height = 44.dp, fontSize = 14.sp
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DuplicateLocationChips(
    partNumber: String,
    locations: List<String>,
    vm: PartsViewModel,
    modifier: Modifier = Modifier
) {
    val c = LocalAppColors.current
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        locations.forEach { loc ->
            Text(
                loc,
                Modifier
                    .clip(PillShape)
                    .background(c.surface2)
                    .clickable { vm.resolveDuplicateToLocation(partNumber, loc) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                color = c.text,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
        }
    }
}

@Composable
private fun LocationSheet(vm: PartsViewModel) {
    val c = LocalAppColors.current
    val key = vm.locSheetKey ?: return
    val list = vm.parts.filter { PartsLogic.locationKey(it.location) == PartsLogic.locationKey(key) }
    val locItem = vm.locations.firstOrNull { PartsLogic.locationKey(it.value) == PartsLogic.locationKey(key) }
    if (list.isEmpty() && locItem == null) {
        LaunchedEffect(Unit) { vm.closeLocSheet() }
        return
    }
    val displayName = (list.firstOrNull()?.location ?: locItem?.value ?: key).replace(Regex("\\s+"), "")
    val n = list.size
    val confirming = vm.locSheetConfirming
    val warn = when {
        confirming && n == 1 -> "Are you sure? This part will be permanently deleted."
        confirming && n > 1 -> "Are you sure? All $n parts at this location will be permanently deleted."
        n > 1 -> "Deleting this location removes all $n parts listed here."
        else -> ""
    }

    AppSheet(onDismiss = vm::closeLocSheet) {
        Column(Modifier.padding(start = 6.dp, end = 6.dp, bottom = 14.dp)) {
            Eyebrow("Location", Modifier.padding(bottom = 6.dp))
            Text(
                displayName,
                color = c.text, fontSize = 30.sp, lineHeight = 32.sp,
                fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp
            )
            Row(
                Modifier.fillMaxWidth().padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    if (n > 0) "$n part${if (n == 1) "" else "s"}" else "Empty",
                    Modifier.clip(PillShape).background(c.surface2).padding(horizontal = 12.dp, vertical = 5.dp),
                    color = c.text, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold
                )
                IconBtn(
                    Icons.Filled.Edit,
                    "Use this location for a new part",
                    onClick = vm::useLocationForNewPart,
                    tint = c.accent,
                    background = c.surface2,
                    size = 44.dp
                )
            }
        }



        if (n > 0) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                list.asReversed().forEach { p ->
                    if (vm.editingPartId == p.id) {
                        EditPartRow(vm, p)
                    } else {
                        val armed = vm.locArmedPartId == p.id
                        val model = PartsLogic.modelFor(p.partNumber, vm.modelCodes)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .lift(Radius, 3.dp)
                                .clip(Radius)
                                .background(c.surface)
                                .padding(start = 18.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(Modifier.weight(1f)) {
                                PartNumberText(
                                    p.partNumber,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp
                                )
                                if (p.variant.isNotEmpty()) {
                                    Text(p.variant, color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            if (model.isNotEmpty()) {
                                Text(model, color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                            }
                            IconBtn(
                                Icons.Filled.Edit, "Edit part ${p.partNumber}",
                                onClick = { vm.startEditingPart(p.id) },
                                tint = c.muted, background = c.surface2, size = 40.dp
                            )
                            Row(
                                Modifier
                                    .heightIn(min = 40.dp)
                                    .widthIn(min = 40.dp)
                                    .clip(PillShape)
                                    .background(if (armed) c.error else Color.Transparent)
                                    .clickable { vm.onLocPartDeleteTap(p.id) }
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (armed) {
                                    Text("Delete?", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                } else {
                                    Icon(Icons.Filled.Delete, "Delete part ${p.partNumber}", tint = c.muted, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Text(
                "No parts saved at this location yet.",
                Modifier.padding(bottom = 16.dp),
                color = c.muted, fontSize = 14.sp, fontWeight = FontWeight.Medium
            )
        }

        if (warn.isNotEmpty()) {
            Text(
                warn,
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .clip(Radius)
                    .background(c.surface2)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                color = c.error, fontSize = 14.sp, fontWeight = FontWeight.Bold, lineHeight = 19.sp
            )
        }

        if (vm.editingPartId == null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton("Cancel", vm::closeLocSheet, Modifier.weight(1f), container = c.surface2, content = c.text)
            if (n > 0) {
                PillButton(
                    if (confirming) "Confirm delete" else "Delete location",
                    vm::onLocDeleteTap,
                    Modifier.weight(1.4f),
                    container = c.error, content = Color.White
                )
            } else {
                PillButton(
                    "Delete location",
                    onClick = {
                        locItem?.let { vm.deleteLocation(it.id) }
                        vm.closeLocSheet()
                    },
                    modifier = Modifier.weight(1.4f),
                    container = c.error, content = Color.White
                )
            }
        }
    }
}

@Composable
private fun EditPartRow(vm: PartsViewModel, p: Part) {
    val c = LocalAppColors.current
    val saved = vm.savedParts.firstOrNull { it.partNumber.equals(p.partNumber, true) }
    var pn by remember(p.id) { mutableStateOf(p.partNumber) }
    var loc by remember(p.id) { mutableStateOf(p.location) }
    var name by remember(p.id) { mutableStateOf(saved?.name.orEmpty()) }
    var model by remember(p.id) { mutableStateOf(saved?.model.orEmpty()) }
    var variant by remember(p.id) { mutableStateOf(saved?.variant ?: p.variant) }
    var price by remember(p.id) { mutableStateOf(saved?.price.orEmpty()) }
    var saveError by remember(p.id) { mutableStateOf("") }

    Column(
        Modifier
            .fillMaxWidth()
            .lift(Radius, 3.dp)
            .clip(Radius)
            .background(c.surface2)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SectionLabel("PART NUMBER")
        PillField(pn, { pn = it }, "Part number", Modifier.fillMaxWidth(), mono = true, height = 50.dp)
        SectionLabel("PART NAME")
        PillField(name, { name = it }, "Part name", Modifier.fillMaxWidth(), height = 50.dp, forceUppercase = false)
        SectionLabel("VEHICLE MODEL")
        PillField(model, { model = it }, "Model", Modifier.fillMaxWidth(), height = 50.dp, forceUppercase = false)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SectionLabel("VARIANT / TRIM")
                PillField(variant, { variant = it }, "Variant", Modifier.fillMaxWidth(), height = 50.dp, forceUppercase = false)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SectionLabel("PRICE")
                PillField(price, { price = it }, "Price", Modifier.fillMaxWidth(), height = 50.dp, forceUppercase = false)
            }
        }
        SectionLabel("LOCATION")
        PillField(loc, { loc = it }, "Location", Modifier.fillMaxWidth(), height = 50.dp, forceUppercase = false)

        if (saveError.isNotBlank()) {
            Text(saveError, color = c.error, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton(
                "Cancel",
                onClick = vm::stopEditingPart,
                modifier = Modifier.weight(1f),
                container = c.surface,
                content = c.text
            )
            PillButton(
                "Save",
                onClick = {
                    saveError = if (pn.isBlank() || loc.isBlank()) {
                        "Part number and location are required."
                    } else if (!vm.updateLocationPartDetails(p.id, p.partNumber, pn, loc, name, price, model, variant)) {
                        "Could not save. Check for duplicate part numbers or location restrictions."
                    } else ""
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}
