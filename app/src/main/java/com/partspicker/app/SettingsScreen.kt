package com.partspicker.app

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Checkbox
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SettingsScreen(
    vm: PartsViewModel,
    onBack: () -> Unit,
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {}
) {
    val c = LocalAppColors.current
    var backupOpen by remember { mutableStateOf(false) }
    var confirmRestore by remember { mutableStateOf(false) }
    var aiImportOpen by remember { mutableStateOf(false) }

    // The Back dock refracts whatever is recorded here (see Glass.kt). The dock is a sibling of
    // this box, so it never ends up inside its own backdrop.
    val glassBackdrop = rememberGlassBackdrop()

    Box(Modifier.fillMaxWidth().fillMaxHeight().background(c.bg)) {
        Box(Modifier.fillMaxSize().background(c.bg).glassBackdropSource(glassBackdrop)) {
        LazyColumn(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .fillMaxHeight()
                .statusBarsPadding()
                .imePadding(),
            contentPadding = PaddingValues(bottom = 184.dp)
        ) {
            item {
                Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 24.dp, bottom = 4.dp)) {
                    Eyebrow("Preferences", Modifier.padding(bottom = 10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        IconBtn(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack, tint = c.text, background = c.surface2, size = 42.dp)
                        Text(
                            "Settings",
                            color = c.text, fontSize = 40.sp, lineHeight = 40.sp,
                            fontWeight = FontWeight.ExtraBold, letterSpacing = (-2).sp
                        )
                    }
                }
            }

            item { SettingsLabel("Appearance", first = true, compact = true) }
            item {
                Row(
                    Modifier
                        .padding(horizontal = 16.dp)
                        .fillMaxWidth()
                        .clip(PillShape)
                        .background(c.surface2)
                        .padding(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ThemeMode.values().forEach { m ->
                        val selected = m == vm.themeMode
                        Box(
                            Modifier
                                .weight(1f)
                                .height(44.dp)
                                .then(if (selected) Modifier.lift(PillShape, 2.dp) else Modifier)
                                .clip(PillShape)
                                .background(if (selected) c.surface else Color.Transparent)
                                .clickable { vm.setTheme(m) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                m.name.lowercase().replaceFirstChar { it.uppercase() },
                                color = if (selected) c.text else c.muted,
                                fontSize = 14.sp, fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            item { SettingsLabel("GitHub sync", compact = true) }
            item {
                Column(
                    Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RadiusXl)
                        .background(c.surface).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        if (vm.githubUsername.isBlank()) "Connect your GitHub account" else "Connected as @${vm.githubUsername}",
                        color = c.text, fontSize = 15.sp, fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Part details sync to your own users/<username>.json file. Locations stay on this device.",
                        color = c.muted, fontSize = 12.sp
                    )
                    if (vm.githubUsername.isBlank()) {
                        PillButton("Sign in with GitHub", onClick = vm::startGitHubSignIn, modifier = Modifier.fillMaxWidth())
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PillButton("Upload to GitHub", onClick = vm::uploadToGitHub, modifier = Modifier.weight(1f))
                            PillButton("Remove from Device", onClick = vm::removeSyncedPartsFromDevice, modifier = Modifier.weight(1f), container = c.surface2, content = c.text)
                        }
                        TextButton(onClick = vm::signOutGitHub) { Text("Sign out") }
                    }
                    if (vm.githubDeviceCode.isNotBlank()) {
                        Text("Open ${vm.githubVerificationUrl} and enter:", color = c.text, fontSize = 12.sp)
                        Text(vm.githubDeviceCode, color = c.text, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 3.sp)
                    }
                    if (vm.githubSyncBusy) Text("Working…", color = c.muted, fontSize = 12.sp)
                    if (vm.githubSyncStatus.isNotBlank()) Text(vm.githubSyncStatus, color = c.muted, fontSize = 12.sp)
                }
            }

            item { SettingsLabel("AI Import", compact = true) }
            item { AiImportCard(vm, open = aiImportOpen, onToggle = { aiImportOpen = !aiImportOpen }) }

            item { SettingsLabel("Backup & restore", compact = true) }
            item {
                CollapsibleCard(title = "Export or restore a backup", open = backupOpen, onToggle = { backupOpen = !backupOpen }) {
                    Text(
                        "Save a backup file before reinstalling or updating the app, so your parts and locations are never lost.",
                        color = c.muted, fontSize = 13.sp, fontWeight = FontWeight.Medium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Export backup", onClick = onExportBackup, modifier = Modifier.weight(1f), container = c.surface2, content = c.text)
                        PillButton("Restore backup", onClick = { confirmRestore = true }, modifier = Modifier.weight(1f))
                    }
                    StatusText(vm.backupStatus, if (vm.backupStatus.contains("failed", ignoreCase = true)) c.error else c.success)
                }
            }

            item { SettingsLabel("About", compact = true) }
            item { AboutCard() }
        }
        }

    }

    if (confirmRestore) {
        AlertDialog(
            onDismissRequest = { confirmRestore = false },
            title = { Text("Restore backup?") },
            text = { Text("Restoring replaces your current parts, saved locations, model codes, and appearance preferences with the backup. Export a backup of your current data first if you may need it.") },
            confirmButton = {
                TextButton(onClick = { confirmRestore = false; onImportBackup() }) {
                    Text("Choose backup")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRestore = false }) { Text("Cancel") }
            }
        )
    }

}

@Composable
private fun AiImportCard(vm: PartsViewModel, open: Boolean, onToggle: () -> Unit) {
    val c = LocalAppColors.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var importText by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var showPreview by remember { mutableStateOf(false) }
    var importInProgress by remember { mutableStateOf(false) }
    val importFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) scope.launch {
            status = "Reading file…"
            showPreview = false
            try {
                val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
                val pdf = mime == "application/pdf" || uri.lastPathSegment.orEmpty().substringAfterLast(".", "").equals("pdf", true)
                val content = withContext(Dispatchers.IO) {
                    if (pdf) extractPdfTextWithOcr(context, uri)
                    else context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }
                if (content.isNullOrBlank()) status = if (pdf) "No readable text found in this PDF." else "The selected file is empty or unreadable."
                else {
                    importText = content
                    status = if (pdf) "PDF scanned. Review the detected rows." else "File loaded. Review the detected rows."
                }
            } catch (error: Exception) {
                status = "Could not read file: ${error.localizedMessage ?: "unknown error"}"
            }
        }
    }
    var rows by remember { mutableStateOf<List<AiImportRow>>(emptyList()) }
    var parsing by remember { mutableStateOf(false) }
    LaunchedEffect(importText) {
        if (importText.isBlank()) {
            rows = emptyList()
            parsing = false
        } else {
            parsing = true
            val source = importText
            val parsed = withContext(Dispatchers.Default) { parseAiImportText(source) }
            if (source == importText) rows = parsed
            parsing = false
        }
    }
    val validRows = remember(rows) { rows.filter { it.partNumber.isNotBlank() } }

    Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RadiusXl).background(c.surface).lift(RadiusXl)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onToggle).padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text("AI Import", color = c.text, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                Text("Import JSON, CSV, text or PDF", color = c.muted, fontSize = 12.sp)
            }
            Box(Modifier.size(26.dp).clip(CircleShape).background(if (open) c.accent else c.surface2), contentAlignment = Alignment.Center) {
                Text(if (open) "–" else "+", color = if (open) c.onAccent else c.muted, fontSize = 16.sp)
            }
        }
        if (open) {
            Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                var customPrompt by remember { mutableStateOf(AI_IMPORT_PROMPT) }
                Text("AI PROMPT", color = c.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                val promptScroll = rememberScrollState()
                Box(Modifier.fillMaxWidth().heightIn(min = 76.dp, max = 104.dp).clip(Radius).background(c.surface2).padding(10.dp).verticalScroll(promptScroll)) {
                    BasicTextField(value = customPrompt, onValueChange = { customPrompt = it },
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = androidx.compose.ui.text.TextStyle(color = c.text, fontSize = 13.sp, lineHeight = 19.sp),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(c.accent),
                        decorationBox = { inner -> Box {
                            if (customPrompt.isEmpty()) Text("Write your own AI extraction prompt…", color = c.muted, fontSize = 13.sp)
                            inner()
                        } })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Copy prompt", onClick = {
                        if (customPrompt.isNotBlank()) {
                            clipboard.setText(AnnotatedString(customPrompt))
                            status = "Your prompt copied. Paste it with your image into an AI tool."
                        } else status = "Enter a prompt before copying."
                    }, modifier = Modifier.weight(1f), enabled = customPrompt.isNotBlank())
                }
                val horizontal = rememberScrollState()
                val vertical = rememberScrollState()
                Box(Modifier.fillMaxWidth().heightIn(min = 110.dp, max = 145.dp).clip(Radius).background(c.surface2).padding(10.dp)) {
                    if (importText.length > 12000) {
                        Column(Modifier.fillMaxWidth().verticalScroll(vertical)) {
                            Text("Large import loaded", color = c.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("${importText.length} characters. The full file is retained for parsing; only this short preview is displayed to keep the screen responsive.", color = c.muted, fontSize = 12.sp)
                            Text(importText.take(700).replace("\\n", " ") + "…", color = c.muted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        }
                    } else {
                        BasicTextField(value = importText, onValueChange = { importText = it; status = ""; showPreview = false },
                            modifier = Modifier.fillMaxWidth().horizontalScroll(horizontal).verticalScroll(vertical),
                            textStyle = androidx.compose.ui.text.TextStyle(color = c.text, fontSize = 13.sp, lineHeight = 19.sp, fontFamily = FontFamily.Monospace),
                            cursorBrush = androidx.compose.ui.graphics.SolidColor(c.accent),
                            decorationBox = { inner -> Box {
                                if (importText.isEmpty()) Text("Paste AI-generated JSON or partnumber | location text here…", color = c.muted, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                                inner()
                            } })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Choose file", onClick = {
                        importFilePicker.launch(arrayOf("application/json", "text/plain", "text/csv", "application/pdf", "text/xml", "application/xml", "*/*"))
                    }, modifier = Modifier.weight(1f))
                    PillButton("Paste text", onClick = {
                        val pasted = clipboard.getText()?.text.orEmpty()
                        if (pasted.isNotBlank()) {
                            importText = pasted
                            status = ""
                            showPreview = false
                        } else status = "Clipboard is empty."
                    }, modifier = Modifier.weight(1f), container = c.surface2, content = c.text)
                }
                PillButton("Clear import", onClick = { importText = ""; status = ""; showPreview = false },
                    modifier = Modifier.fillMaxWidth(), container = c.surface2, content = c.text)
                Text(if (parsing) "Preparing import rows…" else "${validRows.size} valid rows • ${rows.size} detected • ${rows.size - validRows.size} invalid", color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                PillButton("Review import", onClick = { showPreview = validRows.isNotEmpty(); status = if (validRows.isEmpty()) "No valid import rows found." else "" },
                    modifier = Modifier.fillMaxWidth(), enabled = validRows.isNotEmpty() && !parsing && !importInProgress)
                if (status.isNotBlank()) Text(status, color = c.success, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }

    if (showPreview) {
        var editedRows by remember(validRows) { mutableStateOf(validRows.toList()) }
        val existingPartKeys = remember(vm.savedParts, vm.parts) {
            (vm.savedParts.map { it.partNumber } + vm.parts.map { it.partNumber })
                .map { it.trim().uppercase().filterNot(Char::isWhitespace) }.toSet()
        }
        val newRowIndices = remember(editedRows, existingPartKeys) {
            editedRows.indices.filter { index ->
                editedRows[index].partNumber.trim().uppercase().filterNot(Char::isWhitespace) !in existingPartKeys
            }.toSet()
        }
        var selected by remember(validRows, existingPartKeys) { mutableStateOf(newRowIndices) }
        val locationContents = remember(vm.parts) { vm.parts.groupBy { it.location.trim().replace(Regex("\\\\s+"), "").lowercase() } }
        val horizontal = rememberScrollState()
        Dialog(onDismissRequest = { showPreview = false },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            Column(Modifier.fillMaxSize().windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.safeDrawing).background(c.bg)) {
                Column(Modifier.weight(1f).fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text("Review import", color = c.text, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
                            Text("${selected.size} selected • ${newRowIndices.size} new • ${editedRows.size - newRowIndices.size} already in app", color = c.muted, fontSize = 11.sp)
                            PillButton(
                                if (selected == newRowIndices) "Deselect all" else "Select new",
                                onClick = {
                                    selected = if (selected == newRowIndices) emptySet() else newRowIndices
                                },
                                container = c.surface2, content = c.text,
                                height = 32.dp, fontSize = 12.sp, horizontalPadding = 12.dp
                            )
                        }
                        PillButton("Close", onClick = { showPreview = false }, container = c.surface2, content = c.text, height = 40.dp)
                    }
                    Row(Modifier.fillMaxWidth().horizontalScroll(horizontal).padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("PART NUMBER", Modifier.width(174.dp).padding(horizontal = 8.dp), color = c.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text("LOCATION", Modifier.width(142.dp).padding(horizontal = 8.dp), color = c.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text("PART NAME", Modifier.width(150.dp).padding(horizontal = 8.dp), color = c.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text("MODEL", Modifier.width(150.dp).padding(horizontal = 8.dp), color = c.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text("VARIANT / TRIM", Modifier.width(150.dp).padding(horizontal = 8.dp), color = c.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text("PRICE", Modifier.width(90.dp).padding(horizontal = 8.dp), color = c.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text("SELECT", Modifier.width(66.dp).padding(horizontal = 8.dp), color = c.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    HorizontalDivider(color = c.line)
                    LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(bottom = 12.dp)) {
                        itemsIndexed(editedRows) { index, row ->
                            val rowKey = row.partNumber.trim().uppercase().filterNot(Char::isWhitespace)
                            val alreadyExists = rowKey in existingPartKeys
                            val rowTextColor = if (alreadyExists) c.muted else c.text
                            val occupants = row.location.trim().takeIf { it.isNotBlank() }?.let { locationContents[it.lowercase()].orEmpty() }
                                .orEmpty().map { it.partNumber }.distinct().filterNot { it.equals(row.partNumber, ignoreCase = true) }
                            Row(Modifier.fillMaxWidth().horizontalScroll(horizontal).padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.width(174.dp).padding(horizontal = 8.dp)) {
                                    BasicTextField(value = row.partNumber, onValueChange = { value ->
                                        editedRows = editedRows.toMutableList().also { it[index] = row.copy(partNumber = value) }
                                    }, modifier = Modifier.fillMaxWidth(),
                                        textStyle = androidx.compose.ui.text.TextStyle(color = rowTextColor, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace),
                                        cursorBrush = androidx.compose.ui.graphics.SolidColor(c.accent))
                                    if (alreadyExists) Text("ALREADY IN APP", color = c.muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    if (occupants.isNotEmpty()) Text(occupants.joinToString(", "), color = c.muted, fontSize = 10.sp, lineHeight = 13.sp)
                                }
                                BasicTextField(value = row.location, onValueChange = { value ->
                                    editedRows = editedRows.toMutableList().also { it[index] = row.copy(location = value) }
                                }, modifier = Modifier.width(142.dp).padding(horizontal = 8.dp),
                                    textStyle = androidx.compose.ui.text.TextStyle(color = rowTextColor, fontSize = 12.sp, fontFamily = FontFamily.Monospace),
                                    cursorBrush = androidx.compose.ui.graphics.SolidColor(c.accent))
                                BasicTextField(value = row.partName, onValueChange = { value ->
                                    editedRows = editedRows.toMutableList().also { it[index] = row.copy(partName = value) }
                                }, modifier = Modifier.width(150.dp).padding(horizontal = 8.dp),
                                    textStyle = androidx.compose.ui.text.TextStyle(color = rowTextColor, fontSize = 12.sp),
                                    cursorBrush = androidx.compose.ui.graphics.SolidColor(c.accent))
                                BasicTextField(value = row.model, onValueChange = { value ->
                                    editedRows = editedRows.toMutableList().also { it[index] = row.copy(model = value) }
                                }, modifier = Modifier.width(150.dp).padding(horizontal = 8.dp),
                                    textStyle = androidx.compose.ui.text.TextStyle(color = rowTextColor, fontSize = 12.sp),
                                    cursorBrush = androidx.compose.ui.graphics.SolidColor(c.accent))
                                BasicTextField(value = row.variant, onValueChange = { value ->
                                    editedRows = editedRows.toMutableList().also { it[index] = row.copy(variant = value) }
                                }, modifier = Modifier.width(150.dp).padding(horizontal = 8.dp),
                                    textStyle = androidx.compose.ui.text.TextStyle(color = rowTextColor, fontSize = 12.sp),
                                    cursorBrush = androidx.compose.ui.graphics.SolidColor(c.accent))
                                BasicTextField(value = row.price, onValueChange = { value ->
                                    editedRows = editedRows.toMutableList().also { it[index] = row.copy(price = value) }
                                }, modifier = Modifier.width(90.dp).padding(horizontal = 8.dp),
                                    textStyle = androidx.compose.ui.text.TextStyle(color = rowTextColor, fontSize = 12.sp),
                                    cursorBrush = androidx.compose.ui.graphics.SolidColor(c.accent))
                                val isSelected = index in selected
                                Box(
                                    Modifier.width(66.dp).padding(horizontal = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        Modifier.size(28.dp)
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(if (isSelected) c.accent else c.surface2)
                                            .clickable {
                                                selected = if (isSelected) selected - index else selected + index
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isSelected) Icons.Filled.Check else Icons.Filled.Close,
                                            contentDescription = if (isSelected) "Selected" else "Not selected",
                                            tint = if (isSelected) c.onAccent else c.muted,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = c.line)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().background(c.surface).imePadding().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton("Cancel", onClick = { showPreview = false }, modifier = Modifier.weight(1f), container = c.surface2, content = c.text)
                    PillButton(if (importInProgress) "Importing…" else "Import ${selected.size}", onClick = {
                        val chosenRows = editedRows.filterIndexed { index, _ -> index in selected }
                        importInProgress = true
                        scope.launch {
                            try {
                                val result = vm.importAiParts(chosenRows)
                                status = "${result.partsAdded} parts added, ${result.namesUpdated} names updated, ${result.locationsAdded} location assignments added, ${result.newLocations} locations created." +
                                    if (result.conflictsSkipped > 0) " ${result.conflictsSkipped} assignments skipped because those locations allow only one part number." else ""
                                importText = ""
                                showPreview = false
                            } catch (error: Exception) {
                                status = "Import failed: ${error.localizedMessage ?: "unknown error"}"
                            } finally {
                                importInProgress = false
                            }
                        }
                    }, modifier = Modifier.weight(1f),
                        enabled = !importInProgress && selected.isNotEmpty() && editedRows.filterIndexed { index, row -> index in selected }.all { it.partNumber.isNotBlank() })
                }
            }
        }
    }
}

private const val AI_IMPORT_PROMPT = """Extract every part record from the attached handwritten image.

Return ONLY valid JSON, with no Markdown fences, headings, or commentary, in this exact structure:
{
  "parts": [
    {
      "partNumber": "exact part number",
      "partName": "part name",
      "location": "location code",
      "model": "exact vehicle model",
      "variant": "exact variant or trim",
      "price": "part amount"
    }
  ]
}

Rules:
1. Remove all counting/line numbers, dates, and quantities. Do not treat them as part numbers or part names.
2. Extract every part number exactly as written. Never guess, correct, or omit a record.
3. Extract the part name when it is visible beside the part number.
4. If a part name is not shown, try to identify it using the part number. Search reliable manufacturer catalogues, official parts databases, or trusted supplier catalogues when available. Match the exact part number, including its manufacturer or product context where possible.
5. Do not invent or assume a part name. If the exact part number cannot be matched confidently to a reliable source, use an empty string for partName.
6. Format every location as XXL XX XX XXL¹-¹⁰, keeping the trailing number from 1 to 10 attached to the final block as a normal number (for example, "13E 01 01 04E2" or "13E 01 01 03E3").
7. When a row only shows the final block (for example, 04E3 or 05E3), carry down the XXL XX XX prefix from the location above it.
8. For blank locations, carry down the full location from the entry directly above it.
9. For entries at the top of the list that have no location written above them, use an empty string for location. Do not invent a location.
10. Preserve the original order and include one JSON object per part.
11. Extract the part amount exactly as printed. Do not add a currency symbol unless it appears in the source.
12. Identify the exact vehicle model and variant/trim from reliable catalogue sources using the exact part number. Do not infer fitment. If either cannot be verified, use an empty string.
13. Use strings for all six fields. Use an empty string when a value is unavailable.
14. Do not add fields, notes, confidence markers, sources, or explanations. Output only the JSON object shown above."""

data class AiImportRow(
    val partNumber: String,
    val location: String,
    val partName: String,
    val price: String = "",
    val model: String = "",
    val variant: String = ""
)

private fun extractPdfTextWithOcr(context: android.content.Context, uri: android.net.Uri): String {
    val file = File.createTempFile("partly-import-", ".pdf", context.cacheDir)
    val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        } ?: return ""
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                val pages = mutableListOf<String>()
                for (index in 0 until renderer.pageCount) {
                    renderer.openPage(index).use { page ->
                        val scale = minOf(2.0, 1800.0 / maxOf(page.width, page.height).toDouble()).coerceAtLeast(1.0)
                        val bitmap = Bitmap.createBitmap((page.width * scale).toInt(), (page.height * scale).toInt(), Bitmap.Config.ARGB_8888)
                        try {
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            pages += Tasks.await(recognizer.process(InputImage.fromBitmap(bitmap, 0))).text
                        } finally { bitmap.recycle() }
                    }
                }
                return pages.joinToString("\n")
            }
        }
    } finally {
        recognizer.close()
        file.delete()
    }
}
internal fun parseAiImportText(text: String): List<AiImportRow> {
    fun value(obj: org.json.JSONObject, vararg keys: String): String {
        val wanted = keys.map { it.lowercase() }.toSet()
        val actualKey = obj.keys().asSequence().firstOrNull { it.lowercase() in wanted } ?: return ""
        return if (obj.isNull(actualKey)) "" else obj.opt(actualKey).toString().trim()
    }

    var fromJsonArray: ((org.json.JSONArray) -> List<AiImportRow>)? = null

    fun fromJsonValue(obj: org.json.JSONObject): List<AiImportRow> {
        // Accept either one object or a wrapper containing an array of rows.
        listOf("parts", "items", "rows", "data").forEach { key ->
            val nested = obj.opt(key)
            if (nested is org.json.JSONArray) return fromJsonArray?.invoke(nested).orEmpty()
        }
        val pn = value(obj, "partnumber", "part_number", "partNumber", "partNo", "part_no", "pn")
        val loc = value(obj, "partLocation", "part_location", "partlocation", "location", "locationCode", "location_code", "loc")
        if (pn.isBlank()) return emptyList()
        return listOf(AiImportRow(
            pn, loc,
            value(obj, "partName", "part_name", "partname", "name"),
            value(obj, "price", "partAmount", "part_amt", "amount"),
            value(obj, "model", "vehicleModel", "vehicle_model"),
            value(obj, "variant", "trim", "vehicleVariant", "vehicle_variant")
        ))
    }

    fromJsonArray = { array ->
        val result = mutableListOf<AiImportRow>()
        for (index in 0 until array.length()) {
            when (val item = array.opt(index)) {
                is org.json.JSONObject -> result += fromJsonValue(item)
                is org.json.JSONArray -> {
                    val pn = item.optString(0).trim()
                    val loc = item.optString(1).trim()
                    if (pn.isNotBlank()) result += AiImportRow(
                        pn, loc, item.optString(2).trim(), item.optString(3).trim(),
                        item.optString(4).trim(), item.optString(5).trim()
                    )
                }
                is String -> result += parseAiImportText(item)
            }
        }
        result
    }

    // JSON is preferred: accept a single object, an array, or { "parts": [...] }.
    val jsonText = text.trim().removePrefix("\uFEFF")
        .removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
    if (jsonText.startsWith("{") || jsonText.startsWith("[")) {
        try {
            when (val json = org.json.JSONTokener(jsonText).nextValue()) {
                is org.json.JSONObject -> {
                    val parsed = fromJsonValue(json)
                    if (parsed.isNotEmpty()) return parsed
                }
                is org.json.JSONArray -> {
                    val parsed = fromJsonArray(json)
                    if (parsed.isNotEmpty()) return parsed
                }
            }
        } catch (_: Exception) {
            // Fall back to the requested plain-text partnumber | location format.
        }
    }

    // Also accept the exact plain-text format produced by the default AI prompt.
    return text.lineSequence().mapNotNull { raw ->
        val line = raw.trim().removePrefix("\uFEFF")
            .removePrefix("```").removeSuffix("```").trim()
        if (line.isBlank() || line.startsWith("#") || line.startsWith("- ") ||
            line.startsWith("* ")) return@mapNotNull null

        val content = line.trim().trim('|').trim()
        if (content.equals("partnumber", true) || content.equals("part number", true) ||
            content.equals("partnumber | location", true) ||
            content.equals("part number | location", true)) return@mapNotNull null

        if (content.startsWith("partnumber |", true) ||
            content.startsWith("part number |", true) ||
            content.startsWith("partnumber,", true) ||
            content.startsWith("part number,", true)) return@mapNotNull null

        // Supported order: part number, location, part name, price, model, variant.
        // Pipe, tab, and comma-delimited AI output all map to the same fields.
        val fields = when {
            '|' in content -> content.split('|', limit = 6)
            '\t' in content -> content.split('\t', limit = 6)
            ',' in content -> content.split(',', limit = 6)
            Regex("\\s{2,}").containsMatchIn(content) -> content.split(Regex("\\s{2,}"), limit = 4)
            else -> listOf(content)
        }.map { it.trim() }
        val pn = fields.getOrNull(0).orEmpty()
        val loc = fields.getOrNull(1).orEmpty()
        val partName = fields.getOrNull(2).orEmpty()
        val price = fields.getOrNull(3).orEmpty()
        val model = fields.getOrNull(4).orEmpty()
        val variant = fields.getOrNull(5).orEmpty()
        if (pn.isBlank() || !pn.all { it.isLetterOrDigit() || it in "-_./" }) return@mapNotNull null
        AiImportRow(
            partNumber = pn,
            location = loc.replace(Regex("\\s+"), ""),
            partName = partName,
            price = price,
            model = model,
            variant = variant
        )
    }.toList()
}

@Composable
private fun SettingsLabel(text: String, first: Boolean = false, compact: Boolean = false) {
    SectionLabel(text, Modifier.padding(start = 22.dp, end = 22.dp, top = when { first -> 6.dp; compact -> 20.dp; else -> 28.dp }, bottom = 8.dp))
}

/** Small round button with a ⇄ arrow, used to swap the code and model values. */
@Composable
private fun SwapButton(onClick: () -> Unit, background: Color, size: Dp = 40.dp) {
    val c = LocalAppColors.current
    Box(
        Modifier
            .size(size.coerceAtLeast(48.dp))
            .clip(CircleShape)
            .background(background)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text("⇄", color = c.accent, fontSize = 18.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold)
    }
}

/** A card with a tap-to-expand header; body only composes while open. */
@Composable
private fun CollapsibleCard(
    title: String,
    open: Boolean,
    onToggle: () -> Unit,
    body: @Composable () -> Unit
) {
    val c = LocalAppColors.current
    Column(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .lift(RadiusXl)
            .clip(RadiusXl)
            .background(c.surface)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClick = onToggle)
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, color = c.text, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
            Box(
                Modifier.size(26.dp).clip(CircleShape).background(if (open) c.accent else c.surface2),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (open) "–" else "+",
                    color = if (open) c.onAccent else c.muted,
                    fontSize = 16.sp, lineHeight = 16.sp
                )
            }
        }
        if (open) {
            Column(
                Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                body()
            }
        }
    }
}

@Composable
private fun RangeGroup(
    label: String,
    placeholder: String,
    code: String,
    onCode: (String) -> Unit,
    letterA: String,
    onLetterA: (String) -> Unit,
    letterB: String,
    onLetterB: (String) -> Unit
) {
    val c = LocalAppColors.current
    Column(
        Modifier.fillMaxWidth().clip(Radius).background(c.surface2).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SectionLabel(label, Modifier.padding(start = 4.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillField(
                value = code, onValueChange = onCode, placeholder = placeholder,
                modifier = Modifier.weight(1f), mono = true, fontWeight = FontWeight.Bold,
                background = c.surface
            )
            PillField(
                value = letterA, onValueChange = { onLetterA(it.take(1)) }, placeholder = "A",
                modifier = Modifier.width52(), lettersOnly = true, centered = true,
                fontWeight = FontWeight.Bold, background = c.surface, horizontalPadding = 0.dp
            )
            Text("–", color = c.muted)
            PillField(
                value = letterB, onValueChange = { onLetterB(it.take(1)) }, placeholder = "E",
                modifier = Modifier.width52(), lettersOnly = true, centered = true,
                fontWeight = FontWeight.Bold, background = c.surface, horizontalPadding = 0.dp
            )
        }
    }
}

private fun Modifier.width52(): Modifier = this.then(Modifier.widthIn(min = 52.dp, max = 52.dp))

@Composable
private fun GroupHeader(name: String, count: Int, open: Boolean, onToggle: () -> Unit) {
    val c = LocalAppColors.current
    val shape: Shape = if (open) RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp) else Radius
    Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = if (open) 0.dp else 8.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(shape)
                .background(c.surface)
                .clickable(onClick = onToggle)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(26.dp).clip(CircleShape).background(if (open) c.accent else c.surface2),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (open) "–" else "+",
                    color = if (open) c.onAccent else c.muted,
                    fontSize = 16.sp, lineHeight = 16.sp
                )
            }
            Text(
                name,
                Modifier.padding(start = 12.dp, end = 6.dp).weight(1f, fill = false),
                color = c.text, fontWeight = FontWeight.ExtraBold, maxLines = 1
            )
            Text("($count)", color = c.muted, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun LocationRow(loc: LocationItem, last: Boolean, onDelete: () -> Unit) {
    val c = LocalAppColors.current
    var confirmDelete by remember(loc.id) { mutableStateOf(false) }
    val shape: Shape = if (last) RoundedCornerShape(bottomStart = 22.dp, bottomEnd = 22.dp) else RoundedCornerShape(0.dp)
    Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = if (last) 8.dp else 0.dp)) {
        Column(Modifier.fillMaxWidth().clip(shape).background(c.surface).padding(horizontal = 8.dp)) {
            HorizontalDivider(color = c.line)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(start = 10.dp, end = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(loc.value, Modifier.weight(1f), color = c.text, fontWeight = FontWeight.SemiBold)
                IconBtn(Icons.Filled.Close, "Delete location", { confirmDelete = true }, tint = c.error)
            }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Remove " + loc.value + "?") },
            text = { Text("This removes the saved location from your location list. Parts already assigned to this location are not deleted.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
    }
}
@Composable
fun ModelCodesSheet(vm: PartsViewModel, onDismiss: () -> Unit) {
    val c = LocalAppColors.current
    val clipboard = LocalClipboardManager.current
    var code by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var bulk by remember { mutableStateOf("") }
    var bulkStatus by remember { mutableStateOf("") }
    var bulkOpen by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<String?>(null) }

    val obsidian = Color(0xFF0E0E10)
    val charcoal = Color(0xFF18181B)
    val border = Color(0xFF2A2A30)
    val hairline = Color(0xFF222226)
    val alabaster = Color(0xFFF4F4F6)
    val slate = Color(0xFF8E8E98)
    val coral = Color(0xFFFF6B4A)
    val badge = Color(0xFF232329)
    val count = vm.modelCodes.size
    val bulkResult = remember(bulk) { if (bulk.isBlank()) null else PartsLogic.parseBulkModelLines(bulk) }
    val bulkRows = bulkResult?.rows ?: emptyList()
    val bulkPreview = if (bulkRows.isNotEmpty()) {
        "${bulkRows.size} lines ready" + if ((bulkResult?.skipped ?: 0) > 0) " • ${bulkResult?.skipped} skipped" else ""
    } else ""
    
    AppSheet(onDismiss = onDismiss) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(obsidian)
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Text("Model codes", color = alabaster, fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.7).sp)
                Box(Modifier.clip(CircleShape).background(Color(0xFF1E1E24)).padding(horizontal = 10.dp, vertical = 5.dp)) {
                    Text("$count codes", color = slate, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(
                    Modifier.weight(1f),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).background(charcoal)
                            .clickable(role = Role.Button, onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) { Text("×", color = alabaster, fontSize = 25.sp, lineHeight = 25.sp) }
                }
            }

            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(charcoal)
                    .then(Modifier)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(Modifier.weight(0.35f).padding(start = 3.dp)) {
                    Text("CODE", color = slate, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    BasicTextField(
                        value = code, onValueChange = { code = it; error = "" },
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(color = alabaster, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(coral),
                        decorationBox = { inner -> Box {
                            if (code.isEmpty()) Text("e.g. Q6", color = slate, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                            inner()
                        } }
                    )
                }
                Box(Modifier.width(1.dp).height(38.dp).background(border))
                Column(Modifier.weight(0.65f).padding(start = 3.dp)) {
                    Text("MODEL NAME", color = slate, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    BasicTextField(
                        value = model, onValueChange = { model = it; error = "" },
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(color = alabaster, fontSize = 14.sp, fontWeight = FontWeight.Medium),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(coral),
                        decorationBox = { inner -> Box {
                            if (model.isEmpty()) Text("e.g. SONET", color = slate, fontSize = 13.sp)
                            inner()
                        } }
                    )
                }
                Box(
                    Modifier.clip(RoundedCornerShape(10.dp)).background(coral)
                        .clickable(role = Role.Button) {
                            val err = vm.addModelCode(code, model)
                            error = err ?: ""
                            if (err == null) { code = ""; model = "" }
                        }.padding(horizontal = 15.dp, vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) { Text("Add", color = Color(0xFF0E0E10), fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(11.dp)).background(badge)
                        .clickable(role = Role.Button) { bulkOpen = true },
                    contentAlignment = Alignment.Center
                ) { Text("▤", color = alabaster, fontSize = 19.sp) }
            }
            if (error.isNotBlank()) Text(error, Modifier.padding(top = 7.dp, start = 4.dp), color = coral, fontSize = 11.sp)

            Row(
                Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("SAVED MODEL CODES", color = slate, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
            }
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp),
                contentPadding = PaddingValues(bottom = 10.dp)
            ) {
                itemsIndexed(vm.modelCodes, key = { _, item -> item.id }) { index, item ->
                    ModelCodeRowSwiss(
                        m = item,
                        highlighted = index == 0,
                        editing = editingId == item.id,
                        onEdit = { editingId = item.id },
                        onCancel = { editingId = null },
                        onSave = { newCode, newModel ->
                            if (vm.updateModelCode(item.id, newCode, newModel)) editingId = null
                            else error = "That code already exists or the values are invalid."
                        },
                        onDelete = { vm.deleteModelCode(item.id) },
                        colors = listOf(obsidian, charcoal, border, hairline, alabaster, slate, coral, badge)
                    )
                }
                if (vm.modelCodes.isEmpty()) {
                    item {
                        Text("No model codes saved yet.", Modifier.padding(vertical = 18.dp), color = slate, fontSize = 13.sp)
                    }
                }
            }
        }
    }

    if (bulkOpen) {
        Dialog(onDismissRequest = { bulkOpen = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                    .background(charcoal).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Paste model codes", color = alabaster, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text("×", Modifier.clickable { bulkOpen = false }.padding(6.dp), color = slate, fontSize = 24.sp)
                }
                Box(Modifier.fillMaxWidth().heightIn(min = 130.dp, max = 220.dp).clip(RoundedCornerShape(12.dp)).background(badge).padding(12.dp)) {
                    BasicTextField(
                        value = bulk, onValueChange = { bulk = it; bulkStatus = "" },
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = androidx.compose.ui.text.TextStyle(color = alabaster, fontSize = 13.sp, lineHeight = 19.sp, fontFamily = FontFamily.Monospace),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(coral),
                        decorationBox = { inner -> Box {
                            if (bulk.isEmpty()) Text("Q6, SONET\nAB - ALPHA\nDX: DELTA-X", color = slate, fontSize = 13.sp, lineHeight = 19.sp, fontFamily = FontFamily.Monospace)
                            inner()
                        } }
                    )
                }
                if (bulkPreview.isNotBlank()) Text(bulkPreview, color = slate, fontSize = 12.sp)
                if (bulkStatus.isNotBlank()) Text(bulkStatus, color = coral, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f).height(42.dp).clip(RoundedCornerShape(10.dp)).background(badge)
                        .clickable { bulk = clipboard.getText()?.text.orEmpty(); bulkStatus = if (bulk.isBlank()) "Clipboard is empty." else "" },
                        contentAlignment = Alignment.Center) {
                        Text("Paste clipboard", color = alabaster, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(Modifier.weight(1f).height(42.dp).clip(RoundedCornerShape(10.dp)).background(coral)
                        .clickable {
                            if (bulkRows.isNotEmpty()) {
                                val (added, updated) = vm.addBulkModelCodes(bulkRows)
                                bulk = ""
                                bulkStatus = "$added added" + if (updated > 0) ", $updated updated." else "."
                                bulkOpen = false
                            } else bulkStatus = "No valid code/model lines found."
                        }, contentAlignment = Alignment.Center) {
                        Text("Add codes", color = obsidian, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun ModelCodeRowSwiss(
    m: ModelCode,
    highlighted: Boolean,
    editing: Boolean,
    onEdit: () -> Unit,
    onCancel: () -> Unit,
    onSave: (String, String) -> Unit,
    onDelete: () -> Unit,
    colors: List<Color>
) {
    val alabaster = colors[4]
    val slate = colors[5]
    val coral = colors[6]
    val badge = colors[7]
    var editCode by remember(editing) { mutableStateOf(m.code) }
    var editModel by remember(editing) { mutableStateOf(m.model) }

    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            if (editing) {
                BasicTextField(
                    value = editCode, onValueChange = { editCode = it },
                    modifier = Modifier.width(48.dp).clip(RoundedCornerShape(8.dp)).background(badge).padding(6.dp),
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(color = coral, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(coral)
                )
                BasicTextField(
                    value = editModel, onValueChange = { editModel = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(color = alabaster, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(coral)
                )
                Text("✓", Modifier.size(40.dp).clickable { onSave(editCode, editModel) }.padding(10.dp), color = coral)
                Text("×", Modifier.size(40.dp).clickable(onClick = onCancel).padding(10.dp), color = slate)
            } else {
                Box(
                    Modifier.width(48.dp).height(34.dp).clip(RoundedCornerShape(8.dp)).background(badge),
                    contentAlignment = Alignment.Center
                ) {
                    Text(m.code, color = if (highlighted) coral else alabaster, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, maxLines = 1)
                }
                Text(
                    m.model.uppercase(), Modifier.weight(1f),
                    color = alabaster, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1
                )
                Box(Modifier.size(40.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onEdit), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit", tint = slate, modifier = Modifier.size(17.dp))
                }
                Box(Modifier.size(40.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onDelete), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Close, contentDescription = "Delete", tint = slate, modifier = Modifier.size(18.dp))
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF222226)))
    }
}
