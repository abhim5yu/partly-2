package com.partspicker.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatabaseScreen(vm: PartsViewModel, onBack: () -> Unit, onScan: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var newPartNumber by remember { mutableStateOf("") }
    val matches = vm.savedParts
        .filter { query.isBlank() || it.partNumber.contains(query, true) || it.name.contains(query, true) }
        .sortedByDescending { it.activityAt }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Database") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } },
                actions = { TextButton(onClick = onScan) { Text("Scan") } }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("Search database") }, singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(newPartNumber, { newPartNumber = it }, Modifier.weight(1f), label = { Text("Part number") }, singleLine = true)
                Button(onClick = { if (vm.addDatabasePart(newPartNumber)) newPartNumber = "" }) { Text("Add") }
            }
            Text("Tap a part to use it on Home. Edit its name below.", style = MaterialTheme.typography.bodySmall)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(matches, key = { it.partNumber.uppercase() }) { part ->
                    var editing by remember(part.partNumber) { mutableStateOf(false) }
                    var pn by remember(part.partNumber, part.name) { mutableStateOf(part.partNumber) }
                    var name by remember(part.partNumber, part.name) { mutableStateOf(part.name) }
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f).clickable { vm.useDatabasePart(part.partNumber) }) {
                                    Text(part.partNumber, style = MaterialTheme.typography.titleMedium)
                                    if (part.name.isNotBlank()) Text(part.name, style = MaterialTheme.typography.bodyMedium)
                                    if (part.rawBarcodeValue.isNotBlank()) Text("Scanned: ${part.rawBarcodeValue}", style = MaterialTheme.typography.bodySmall)
                                }
                                TextButton(onClick = { vm.useDatabasePart(part.partNumber); onBack() }) { Text("Use") }
                                TextButton(onClick = { editing = !editing }) { Text(if (editing) "Close" else "Edit") }
                            }
                            if (editing) {
                                OutlinedTextField(pn, { pn = it }, Modifier.fillMaxWidth(), label = { Text("Part number") }, singleLine = true)
                                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Part name (optional)") }, singleLine = true)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { if (vm.updateDatabasePart(part.partNumber, pn, name)) editing = false }) { Text("Save") }
                                    TextButton(onClick = { vm.deleteDatabasePart(part.partNumber); editing = false }) { Text("Delete if unused") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
