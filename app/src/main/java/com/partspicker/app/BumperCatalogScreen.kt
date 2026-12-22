package com.partspicker.app

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private fun emptyBumperEntry() = BumperEntry(
    id = PartsLogic.makeId(), make = "", model = "", yearRange = "", generation = "Pre-Facelift",
    chassisCode = "", trim = "", pieceType = "Front Upper", partNumber = "", finish = "Primed",
    sensorHoles = "None", frontCamera = false, fogLamp = "None", drl = false,
    skidPlate = false, accentCutouts = false, towHookCap = false, notes = ""
)

@Composable
fun BumperCatalogScreen(vm: PartsViewModel, onBack: () -> Unit) {
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var generationFilter by rememberSaveable { mutableStateOf("All") }
    var pieceFilter by rememberSaveable { mutableStateOf("All") }
    var sensorsOnly by rememberSaveable { mutableStateOf(false) }
    val c = LocalAppColors.current
    val current = vm.bumperEntries.firstOrNull { it.id == editing }
    val formEntry = remember(editing, current) { current ?: emptyBumperEntry() }

    BackHandler(enabled = editing != null) { editing = null }

    if (editing != null) {
        BumperEntryForm(
            initial = formEntry,
            onCancel = { editing = null },
            onSave = { vm.saveBumperEntry(it); editing = null },
            onDelete = { vm.deleteBumperEntry(it); editing = null }
        )
        return
    }

    val q = query.trim()
    val results = remember(vm.bumperEntries, q, generationFilter, pieceFilter, sensorsOnly) {
        vm.bumperEntries.filter { b ->
            val searchable = listOf(b.make, b.model, b.trim, b.partNumber, b.partNumber.substringBeforeLast('-', b.partNumber), b.chassisCode, b.notes)
                .any { it.contains(q, true) }
            searchable &&
                (generationFilter == "All" || b.generation == generationFilter) &&
                (pieceFilter == "All" || b.pieceType.contains(pieceFilter, true)) &&
                (!sensorsOnly || b.sensorHoles != "None")
        }.sortedWith(compareBy<BumperEntry> { it.make }.thenBy { it.model }.thenBy { it.partNumber })
    }

    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBtn(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack, tint = c.text)
            Text("Bumper Catalog", Modifier.weight(1f).padding(start = 8.dp), color = c.text, fontSize = 27.sp, fontWeight = FontWeight.ExtraBold)
            PillButton("+ Add", { editing = "new" }, container = c.accent, content = c.onAccent)
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PillField(query, { query = it }, "Search model, trim, part number or prefix", Modifier.fillMaxWidth(), forceUppercase = false)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("All", "Pre-Facelift", "Facelift").forEach { option ->
                    FilterChip(selected = generationFilter == option, onClick = { generationFilter = option }, label = { Text(option, fontSize = 11.sp) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("All", "Upper", "Lower").forEach { option ->
                    FilterChip(selected = pieceFilter == option, onClick = { pieceFilter = option }, label = { Text(option, fontSize = 11.sp) })
                }
                FilterChip(selected = sensorsOnly, onClick = { sensorsOnly = !sensorsOnly }, label = { Text("Has sensors", fontSize = 11.sp) })
            }
            Text("${results.size} bumper record${if (results.size == 1) "" else "s"}", color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            if (results.isEmpty()) {
                Text("No matching bumper records. Add an entry to build your fitment catalog.", Modifier.padding(vertical = 24.dp), color = c.muted)
            }
            results.forEach { b ->
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.surface).clickable { editing = b.id }.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text(b.partNumber, color = c.text, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    Text("${b.make} ${b.model} · ${b.yearRange} · ${b.chassisCode}", color = c.text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(listOf(b.trim, b.generation, b.pieceType, b.finish).filter { it.isNotBlank() }.joinToString(" · "), color = c.muted, fontSize = 12.sp)
                    Text("${b.sensorHoles} sensors · ${b.fogLamp} fog · Camera ${if (b.frontCamera) "Yes" else "No"}", color = c.muted, fontSize = 12.sp)
                    val extras = listOfNotNull(if (b.drl) "DRL" else null, if (b.skidPlate) "Skid plate" else null, if (b.accentCutouts) "Accent cutouts" else null, if (b.towHookCap) "Tow-hook cap" else null)
                    if (extras.isNotEmpty()) Text(extras.joinToString(" · "), color = c.muted, fontSize = 12.sp)
                    if (b.notes.isNotBlank()) Text(b.notes, color = c.text, fontSize = 13.sp)
                    if (b.photoUri.isNotBlank()) Text("Photo reference attached", color = c.accent, fontSize = 11.sp)
                    HorizontalDivider(color = c.line)
                    Text("Tap to edit", color = c.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun BumperEntryForm(initial: BumperEntry, onCancel: () -> Unit, onSave: (BumperEntry) -> Unit, onDelete: (String) -> Unit) {
    val c = LocalAppColors.current
    var make by remember(initial.id) { mutableStateOf(initial.make) }
    var model by remember(initial.id) { mutableStateOf(initial.model) }
    var years by remember(initial.id) { mutableStateOf(initial.yearRange) }
    var generation by remember(initial.id) { mutableStateOf(initial.generation) }
    var chassis by remember(initial.id) { mutableStateOf(initial.chassisCode) }
    var trim by remember(initial.id) { mutableStateOf(initial.trim) }
    var piece by remember(initial.id) { mutableStateOf(initial.pieceType) }
    var pn by remember(initial.id) { mutableStateOf(initial.partNumber) }
    var finish by remember(initial.id) { mutableStateOf(initial.finish) }
    var sensors by remember(initial.id) { mutableStateOf(initial.sensorHoles) }
    var camera by remember(initial.id) { mutableStateOf(initial.frontCamera) }
    var fog by remember(initial.id) { mutableStateOf(initial.fogLamp) }
    var drl by remember(initial.id) { mutableStateOf(initial.drl) }
    var skid by remember(initial.id) { mutableStateOf(initial.skidPlate) }
    var accent by remember(initial.id) { mutableStateOf(initial.accentCutouts) }
    var tow by remember(initial.id) { mutableStateOf(initial.towHookCap) }
    var notes by remember(initial.id) { mutableStateOf(initial.notes) }
    var photoUri by remember(initial.id) { mutableStateOf(initial.photoUri) }
    val context = LocalContext.current
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) { }
            photoUri = uri.toString()
        }
    }

    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Bumper details", Modifier.weight(1f), color = c.text, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
            PillButton("Cancel", onCancel, container = c.surface2, content = c.text)
        }
        PillField(make, { make = it }, "Brand / Make", Modifier.fillMaxWidth(), forceUppercase = false)
        PillField(model, { model = it }, "Vehicle model", Modifier.fillMaxWidth(), forceUppercase = false)
        PillField(years, { years = it }, "Year range (e.g. 2020–2023)", Modifier.fillMaxWidth(), forceUppercase = false)
        ChoiceRow("Generation", generation, listOf("Pre-Facelift", "Facelift")) { generation = it }
        PillField(chassis, { chassis = it }, "Chassis / model code", Modifier.fillMaxWidth(), forceUppercase = false)
        PillField(trim, { trim = it }, "Trim / variant", Modifier.fillMaxWidth(), forceUppercase = false)
        ChoiceRow("Piece type", piece, listOf("Front Upper", "Front Lower", "Rear Upper", "Rear Lower", "Skid Plate", "Grille", "Fog Bezel")) { piece = it }
        PillField(pn, { pn = it.uppercase() }, "Full OEM part number", Modifier.fillMaxWidth(), mono = true)
        if (pn.contains("-")) Text("Prefix: ${pn.substringBeforeLast('-')}   ·   Suffix: ${pn.substringAfterLast('-')}", color = c.muted, fontSize = 12.sp)
        ChoiceRow("Finish", finish, listOf("Primed", "Textured Matte Black", "Unpainted")) { finish = it }
        ChoiceRow("Front parking sensors", sensors, listOf("None", "2 Holes", "4 Holes")) { sensors = it }
        ChoiceRow("Fog lamp cutouts", fog, listOf("None", "Round", "Projector")) { fog = it }
        ToggleRow("Front camera mount", camera) { camera = it }
        ToggleRow("DRL cutouts", drl) { drl = it }
        ToggleRow("Skid plate cutouts", skid) { skid = it }
        ToggleRow("Accent cutouts", accent) { accent = it }
        ToggleRow("Towing hook cap included", tow) { tow = it }
        PillField(notes, { notes = it }, "Notes / visual reference", Modifier.fillMaxWidth(), forceUppercase = false)
        PillButton(if (photoUri.isBlank()) "Attach photo reference" else "Change attached photo", { photoPicker.launch(arrayOf("image/*")) }, Modifier.fillMaxWidth(), container = c.surface2, content = c.text)
        if (photoUri.isNotBlank()) Text("Photo saved with this entry", color = c.muted, fontSize = 11.sp)
        PillButton("Save bumper entry", {
            onSave(initial.copy(make = make, model = model, yearRange = years, generation = generation, chassisCode = chassis, trim = trim, pieceType = piece, partNumber = pn, finish = finish, sensorHoles = sensors, frontCamera = camera, fogLamp = fog, drl = drl, skidPlate = skid, accentCutouts = accent, towHookCap = tow, notes = notes, photoUri = photoUri))
        }, Modifier.fillMaxWidth())
        if (initial.partNumber.isNotBlank()) PillButton("Delete entry", { onDelete(initial.id) }, Modifier.fillMaxWidth(), container = c.surface2, content = c.error)
    }
}

@Composable
private fun ChoiceRow(label: String, selected: String, choices: List<String>, onSelect: (String) -> Unit) {
    val c = LocalAppColors.current
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, color = c.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            choices.forEach { value ->
                FilterChip(selected = selected == value, onClick = { onSelect(value) }, label = { Text(value, fontSize = 10.sp) })
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = LocalAppColors.current
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface).clickable { onChange(!checked) }.padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = c.text, fontSize = 13.sp)
        FilterChip(selected = checked, onClick = { onChange(!checked) }, label = { Text(if (checked) "Yes" else "No") })
    }
}
