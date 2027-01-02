package com.partspicker.app

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

/**
 * A row in the home table. Either a real saved part (isEmpty = false, partId set),
 * or a saved Location that has no parts in it yet (isEmpty = true, partId null).
 */
private data class ListRow(
    val partId: String?,
    val partNumber: String,
    val variant: String,
    val location: String,
    val extra: Int,
    val isEmpty: Boolean
)

/**
 * Builds every row (real parts + empty saved locations), then sorts the WHOLE list by
 * location using natural order (so "13A0101" < "13A0102" < "13A0201" < "13A102",
 * not plain string order). The home screen then groups this single sorted list into
 * "13A" / "13B" / "13C"-style sections for display.
 */
private fun buildRows(parts: List<Part>, locations: List<LocationItem>, savedParts: List<SavedPart>, query: String): Pair<List<ListRow>, Boolean> {
    val q = query.trim().lowercase()
    val qKey = PartsLogic.canonicalKey(query)
    // Build the lookup once. A linear savedParts scan for every inventory row made
    // opening and filtering large catalogues quadratic.
    val savedByPartNumber = savedParts.associateBy { it.partNumber.lowercase() }
    val matchingParts = parts.filter { part ->
        val saved = savedByPartNumber[part.partNumber.lowercase()]
        q.isEmpty() || PartsLogic.partKey(part.partNumber).contains(qKey) || PartsLogic.locationKey(part.location).contains(qKey) ||
            saved?.name?.contains(q, true) == true || saved?.model?.contains(q, true) == true ||
            saved?.variant?.contains(q, true) == true || saved?.price?.contains(q, true) == true
    }

    val usedLower = parts.map { it.location.lowercase() }.toHashSet()
    val emptyRows = locations
        .filter { it.value.lowercase() !in usedLower }
        .filter { q.isEmpty() || it.value.lowercase().contains(q) }
        .map { ListRow(null, "", "", it.value, 0, true) }

    if (q.isNotEmpty()) {
        val partRows = matchingParts.map { ListRow(it.id, it.partNumber, it.variant, it.location, 0, false) }
        val all = (partRows + emptyRows).sortedWith(compareBy(PartsLogic.naturalOrder) { it.location })
        return all to false
    }

    val counts = HashMap<String, Int>()
    val firsts = LinkedHashMap<String, Part>()
    for (p in parts) {
        val k = p.location.lowercase()
        val existing = firsts[k]
        if (existing == null) {
            firsts[k] = p
        } else {
            counts[k] = (counts[k] ?: 0) + 1
        }
    }
    val partRows = firsts.values.map { ListRow(it.id, it.partNumber, it.variant, it.location, counts[it.location.lowercase()] ?: 0, false) }
    val all = (partRows + emptyRows).sortedWith(compareBy(PartsLogic.naturalOrder) { it.location })
    return all to true
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MainScreen(
    vm: PartsViewModel,
    listState: LazyListState,
    onOpenSettings: () -> Unit,
    onOpenDatabase: () -> Unit,
    onEditPart: (String) -> Unit,
    onOpenLocations: () -> Unit
) {
    var showModelCodes by remember { mutableStateOf(false) }
    val c = LocalAppColors.current
    val context = LocalContext.current
    val scrollScope = rememberCoroutineScope()
    rememberPartCatalogLoaded()
    var sortMode by remember { mutableStateOf("Location") }
    var ascending by remember { mutableStateOf(true) }
    var sortMenu by remember { mutableStateOf(false) }
    var searchText by remember { mutableStateOf(vm.searchQuery) }
    LaunchedEffect(vm.searchQuery) { if (searchText != vm.searchQuery) searchText = vm.searchQuery }
    LaunchedEffect(searchText) {
        delay(120)
        if (vm.searchQuery != searchText) vm.searchQuery = searchText
    }
    val (inventoryRows, grouped) = remember(vm.parts, vm.locations, vm.savedParts, vm.searchQuery) { buildRows(vm.parts, vm.locations, vm.savedParts, vm.searchQuery) }
    val totalPartCount = remember(vm.parts, vm.savedParts) {
        (vm.savedParts.asSequence().map { it.partNumber } + vm.parts.asSequence().map { it.partNumber })
            .map { it.trim().replace(Regex("\\\\s+"), "").uppercase() }
            .filter { it.isNotEmpty() }
            .toSet()
            .size
    }
    val query = vm.searchQuery.trim()
    val queryKey = PartsLogic.canonicalKey(query)
    val searching = searchText.isNotBlank()
    val savedByPartNumber = remember(vm.savedParts) { vm.savedParts.associateBy { it.partNumber.lowercase() } }
    val partById = remember(vm.parts) { vm.parts.associateBy { it.id } }
    val assignedPartNumbers = remember(vm.parts) { vm.parts.mapTo(HashSet()) { it.partNumber.lowercase() } }
    val baseRows = (inventoryRows + vm.savedParts.filterNot { saved -> saved.partNumber.lowercase() in assignedPartNumbers }
        .filter { saved -> query.isBlank() || PartsLogic.partKey(saved.partNumber).contains(queryKey) || saved.name.contains(query, true) || saved.model.contains(query, true) || saved.variant.contains(query, true) || saved.price.contains(query, true) }
        .map { saved -> ListRow(null, saved.partNumber, "", "", 0, false) })
        .filter { row -> searching || row.isEmpty || row.location.isNotBlank() }
    val rows = remember(baseRows, savedByPartNumber, partById, sortMode, ascending) {
        val comparator = Comparator<ListRow> { a, b ->
            val savedA = savedByPartNumber[a.partNumber.lowercase()]
            val savedB = savedByPartNumber[b.partNumber.lowercase()]
            val result = when (sortMode) {
                "Name" -> savedA?.name.orEmpty().compareTo(savedB?.name.orEmpty(), true)
                "Import time" -> (savedA?.addedAt ?: 0L).compareTo(savedB?.addedAt ?: 0L)
                "Recently updated" -> {
                    fun activity(row: ListRow): Long = row.partId?.let { id -> partById[id]?.activityAt }
                        ?: savedByPartNumber[row.partNumber.lowercase()]?.activityAt ?: 0L
                    activity(a).compareTo(activity(b))
                }
                "Part number" -> PartsLogic.naturalOrder.compare(a.partNumber, b.partNumber)
                else -> PartsLogic.naturalOrder.compare(a.location, b.location)
            }
            if (ascending) result else -result
        }
        baseRows.sortedWith(comparator)
    }
    val sections = remember(rows, sortMode) {
        if (sortMode == "Recently updated") mapOf("RECENTLY UPDATED" to rows.filterNot { it.isEmpty })
        else rows.groupBy { PartsLogic.sectionKeyOf(it.location) }
    }
    val dupCount = remember(vm.parts, vm.ignoredDups) {
        PartsLogic.findDuplicates(vm.parts, vm.ignoredDups).size
    }
    val partFocus = remember { FocusRequester() }
    // One shared horizontal offset keeps every table row aligned with its header.
    val tableScrollState = rememberScrollState()
    LaunchedEffect(vm.focusPartTick) {
        if (vm.focusPartTick > 0) {
            try { partFocus.requestFocus() } catch (_: Exception) { }
        }
    }
    LaunchedEffect(vm.locationEntryTick) {
        if (vm.locationEntryTick > 0) {
            val entryIndex = (if (vm.updateInfo != null) 1 else 0) + 3 + if (dupCount > 0) 1 else 0
            listState.animateScrollToItem(entryIndex)
            try { partFocus.requestFocus() } catch (_: Exception) { }
        }
    }
    LaunchedEffect(vm.formSuccess) {
        if (vm.formSuccess.isNotBlank()) {
            Toast.makeText(context, vm.formSuccess, Toast.LENGTH_SHORT).show()
        }
    }
    LaunchedEffect(Unit) {
        vm.checkForUpdate(BuildConfig.VERSION_NAME)
    }

    // While searching, the page collapses to just the search bar and the results.
    // Offer an external image lookup only when the current search has no local result.
    val showGoogleImageSearch = searching && rows.isEmpty()

    val countLabel = when {
        rows.isEmpty() -> ""
        grouped -> "${rows.size} location${if (rows.size == 1) "" else "s"} · ${vm.parts.size} part${if (vm.parts.size == 1) "" else "s"}"
        sortMode == "Recently updated" -> "${rows.size} recently saved or edited entries"
        else -> "${rows.size} of ${vm.parts.size} shown"
    }

    // The glass nav refracts whatever is recorded here (see Glass.kt). The nav itself is a
    // sibling of this box, not a child, so it never ends up inside its own backdrop.
    val glassBackdrop = rememberGlassBackdrop()

    Box(Modifier.fillMaxWidth().fillMaxHeight().background(c.bg)) {
        Box(
            Modifier.fillMaxSize().background(c.bg).glassBackdropSource(glassBackdrop)
        ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            if (!searching) {
                vm.updateInfo?.let { info ->
                    item(key = "banner") {
                        UpdateBanner(
                            info = info,
                            onUpdate = {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.url)))
                            },
                            onDismiss = vm::dismissUpdateBanner
                        )
                    }
                }

                item(key = "title") {
                    Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 30.dp, bottom = 6.dp)) {
                        Row(
                            Modifier.fillMaxWidth().padding(bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Eyebrow("Inventory")
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                // Tapping the version checks for an update.
                                Text(
                                    "v${BuildConfig.VERSION_NAME}",
                                    Modifier
                                        .clip(PillShape)
                                        .clickable {
                                            vm.checkForUpdateNow(BuildConfig.VERSION_NAME) { msg ->
                                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    color = c.muted,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Box(
                                    Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(c.surface2)
                                        .clickable(role = Role.Button, onClick = onOpenSettings),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.Settings, contentDescription = "Settings", tint = c.text, modifier = Modifier.size(22.dp))
                                }
                            }
                        }
                        Text(
                            "Parts Picker",
                            color = c.text,
                            fontSize = 38.sp,
                            lineHeight = 40.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-2).sp
                        )
                    }
                }
            }

            // Stable key so the search field keeps focus (and the keyboard stays up) while the
            // items above it appear/disappear.
            stickyHeader(key = "search") {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(c.bg)
                        .padding(start = 16.dp, end = 16.dp, top = if (searching) 16.dp else 12.dp, bottom = 12.dp)
                ) {
                    PillField(
                        value = searchText,
                        onValueChange = { searchText = it },
                        placeholder = "Search part number or location",
                        modifier = Modifier.fillMaxWidth().lift(PillShape, 3.dp),
                        height = 52.dp,
                        fontSize = 16.sp,
                        background = c.surface,
                        leading = {
                            Icon(Icons.Filled.Search, null, tint = c.muted, modifier = Modifier.size(22.dp))
                        },
                        trailing = when {
                            showGoogleImageSearch -> {
                                {
                                    Box(
                                        Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .clickable(role = Role.Button) {
                                                val imageSearchUri = Uri.parse(
                                                    "https://www.google.com/search?tbm=isch&q=${Uri.encode(query)}"
                                                )
                                                try {
                                                    context.startActivity(Intent(Intent.ACTION_VIEW, imageSearchUri))
                                                } catch (_: Exception) {
                                                    Toast.makeText(context, "No browser available to open Google Images.", Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("G", color = c.accent, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
                                    }
                                }
                            }
                            searchText.isNotEmpty() -> {
                                {
                                    IconBtn(
                                        icon = Icons.Filled.Close,
                                        desc = "Clear search",
                                        onClick = { searchText = ""; vm.searchQuery = "" },
                                        tint = c.muted,
                                        size = 48.dp
                                    )
                                }
                            }
                            else -> null
                        }
                    )
                }
            }

            if (!searching) {
                item(key = "bento") { Bento(totalPartCount, vm.locations.size, vm.modelCodes.size, onOpenDatabase, onOpenLocations) { showModelCodes = true } }

                if (dupCount > 0) {
                    item(key = "dup") { DupAlert(dupCount) { vm.showDupView = true } }
                }

                item(key = "entry") { EntryCard(vm, partFocus) }
            }

            item(key = "count") {
                Text(
                    countLabel,
                    Modifier.padding(start = 22.dp, end = 22.dp, bottom = 10.dp),
                    color = c.text,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            if (!searching) {
                item(key = "sort-controls") {
                    Box(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 8.dp)) {
                        Box {
                            Text("Sort: $sortMode  ▾", Modifier.clip(PillShape).clickable { sortMenu = true }.background(c.surface2).padding(horizontal = 14.dp, vertical = 10.dp), color = c.text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                                listOf("Location", "Part number", "Name", "Import time", "Recently updated").forEach { option ->
                                    DropdownMenuItem(text = { Text(if (option == "Import time") "Recently saved" else option) }, onClick = { sortMode = option; ascending = option != "Recently updated"; sortMenu = false })
                                }
                            }
                        }
                    }
                }
            }
            item(key = "thead") { TableHeader(tableScrollState) }

            if (sections.isEmpty()) {
                item(key = "empty") {
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        Box(
                            Modifier.fillMaxWidth().background(c.surface).padding(horizontal = 18.dp, vertical = 44.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                if (vm.parts.isEmpty() && vm.locations.isEmpty()) "No parts saved yet. Add a part above to start your inventory." else "No matches. Try another part number or location.",
                                color = c.muted,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            sections.forEach { (sectionKey, sectionRows) ->
                item(key = "section:${sectionKey}") { SectionHeaderRow(sectionKey) }
                itemsIndexed(sectionRows, key = { _, r -> if (r.partId != null) "part:${r.partId}" else if (r.isEmpty) "empty:${r.location.lowercase()}" else "saved:${r.partNumber.lowercase()}" }) { index, r ->
                    PartRow(
                        row = r,
                        model = if (r.isEmpty) "" else PartsLogic.modelFor(r.partNumber, vm.modelCodes),
                        savedParts = vm.savedParts,
                        showBadge = grouped && sortMode != "Recently updated",
                        showDivider = index != sectionRows.lastIndex,
                        tableScrollState = tableScrollState,
                        onClick = { if (r.partNumber.isNotBlank()) onEditPart(r.partNumber) else if (r.location.isNotBlank()) vm.openLocSheet(r.location) }
                    )
                }
            }

            item(key = "tail") {
                Box(Modifier.padding(horizontal = 16.dp)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(12.dp)
                            .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
                            .background(c.surface)
                    )
                }
            }
        }
        if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 18.dp, bottom = 22.dp)
            ) {
                IconBtn(
                    icon = Icons.Filled.ArrowUpward,
                    desc = "Scroll to top",
                    onClick = { scrollScope.launch { listState.animateScrollToItem(0) } },
                    tint = c.onAccent,
                    background = c.accent,
                    size = 52.dp
                )
            }
        }
        }

    }
    if (showModelCodes) ModelCodesSheet(vm) { showModelCodes = false }
}

@Composable
private fun UpdateBanner(info: UpdateInfo, onUpdate: () -> Unit, onDismiss: () -> Unit) {
    val c = LocalAppColors.current
    Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .lift(Radius, 3.dp)
                .clip(Radius)
                .background(c.accent)
                .padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    if (info.sourceLabel == "Release") "Update available — v${info.version}" else "GitHub ${info.sourceLabel}: ${info.version}",
                    color = c.onAccent, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold
                )
                Text(
                    if (info.sourceLabel == "Release") "A newer build is ready on GitHub" else "Preview only — open the PR page; ZIP source archives are not installable APKs",
                    color = c.onAccent.copy(alpha = 0.8f), fontSize = 12.sp, fontWeight = FontWeight.Medium
                )
            }
            PillButton(
                if (info.sourceLabel == "Release") "Update" else "Open PR",
                onClick = onUpdate,
                container = c.ink, content = c.onInk,
                height = 38.dp, fontSize = 13.sp, horizontalPadding = 16.dp
            )
            IconBtn(Icons.Filled.Close, "Dismiss", onDismiss, tint = c.onAccent, background = c.accent.copy(alpha = 0.001f), size = 32.dp)
        }
    }
}

@Composable
private fun SectionHeaderRow(sectionKey: String) {
    val c = LocalAppColors.current
    Box(Modifier.padding(horizontal = 16.dp)) {
        Box(Modifier.fillMaxWidth().background(c.surface).padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 6.dp)) {
            Text(
                sectionKey,
                color = c.accent, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp
            )
        }
    }
}

/** Floating glass navigation for Settings; inventory tools are opened from the home dashboard. */
@Composable
fun NavDock(onSettings: () -> Unit, modifier: Modifier = Modifier) {
    val minimalDock = isMinimalDockPreset()
    GlassPill(modifier.navigationBarsPadding().padding(bottom = 18.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            GlassButton("Settings", Icons.Filled.Settings, onSettings, showLabel = !minimalDock)
        }
    }
}

/** Single-button glass dock (used for "Back" on the Settings screen). */
@Composable
fun Dock(label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    GlassPill(modifier.navigationBarsPadding().padding(bottom = 18.dp)) {
        GlassButton(label, icon, onClick)
    }
}

@Composable
private fun DupAlert(count: Int, onClick: () -> Unit) {
    val c = LocalAppColors.current
    Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .lift(Radius)
                .clip(Radius)
                .background(c.surface)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(start = 12.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(c.accent),
                contentAlignment = Alignment.Center
            ) {
                Text("!", color = c.onAccent, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "${count} duplicate${if (count == 1) "" else "s"} found",
                    color = c.text, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold
                )
                Text(
                    "Same part number in more than one location",
                    color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium
                )
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = c.muted, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun Bento(parts: Int, locations: Int, models: Int, onParts: () -> Unit, onLocations: () -> Unit, onModels: () -> Unit) {
    val c = LocalAppColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp)
            .height(128.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .lift(Radius)
                .clip(Radius)
                .background(c.ink)
                .clickable(role = Role.Button, onClick = onParts)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Parts on file", color = c.onInk.copy(alpha = 0.72f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(
                parts.toString(),
                color = c.onInk,
                fontSize = 48.sp,
                lineHeight = 50.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-2.5).sp,
                maxLines = 1
            )
        }
        SmallTile(locations.toString(), "Locations", c.surface, Modifier.weight(1f).fillMaxHeight(), onLocations)
        SmallTile(models.toString(), "Model codes", c.surface2, Modifier.weight(1f).fillMaxHeight(), onModels)
    }
}

@Composable
private fun SmallTile(
    num: String,
    label: String,
    bg: androidx.compose.ui.graphics.Color,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val c = LocalAppColors.current
    Column(
        modifier
            .fillMaxWidth()
            .clip(Radius)
            .background(bg)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(num, color = c.text, fontSize = 38.sp, lineHeight = 40.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1.5).sp, maxLines = 1)
        Text(label, color = c.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun EntryCard(vm: PartsViewModel, partFocus: FocusRequester) {
    val c = LocalAppColors.current
    val locFocus = remember { FocusRequester() }
    var locFocused by remember { mutableStateOf(false) }
    var dismissed by remember { mutableStateOf(false) }
    var pnFocused by remember { mutableStateOf(false) }
    var pnDismissed by remember { mutableStateOf(false) }
    var autoFilledLocation by remember { mutableStateOf("") }
    var autoFilledPartNumber by remember { mutableStateOf("") }

    val query = vm.locationInput.trim()
    val matches = remember(query, vm.locations) {
        if (query.isEmpty()) emptyList()
        else vm.locations.filter { it.value.contains(query, ignoreCase = true) }.take(50)
    }
    val showSuggestions = locFocused && query.isNotEmpty() && !dismissed

    // Part-number suggestions from the app's own part list (saved from a sheet).
    val pnMatches = if (pnFocused && !pnDismissed) {
        val q = vm.partNumberInput.trim()
        val databaseMatches = vm.savedParts
            .filter { q.isNotEmpty() && (it.partNumber.contains(q, true) || it.name.contains(q, true)) }
            .sortedByDescending { it.activityAt }
            .take(8)
            .map { it.partNumber to it.name }
        (databaseMatches + PartCatalog.search(vm.partNumberInput)).distinctBy { it.first.uppercase() }.take(8)
    } else emptyList()
    val pnExact = pnMatches.size == 1 &&
        pnMatches[0].first == vm.partNumberInput.trim().uppercase().replace(" ", "")
    val showPnSuggestions = pnMatches.isNotEmpty() && !pnExact

    Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 22.dp)) {
        Column(
            Modifier
                .fillMaxWidth()
                .lift(RadiusXl)
                .clip(RadiusXl)
                .background(c.surface)
                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Preserve the existing Home Screen part number and location fields, plus their Add part, Previous location, Next location, and Lock buttons. Keep these controls and their behaviour unchanged during the redesign; the rest of the Home Screen may still be redesigned.
            SectionLabel("New entry", Modifier.padding(horizontal = 4.dp))

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillField(
                    value = vm.partNumberInput,
                    onValueChange = { value ->
                        vm.partNumberInput = value
                        pnDismissed = false
                        val typedPartNumber = value.trim()
                        val matchingLocations = vm.parts
                            .filter { it.partNumber.equals(typedPartNumber, ignoreCase = true) }
                            .map { it.location }
                            .distinctBy { it.lowercase() }
                        if (typedPartNumber.isNotEmpty() && matchingLocations.isNotEmpty()) {
                            vm.locationInput = matchingLocations.first()
                            autoFilledLocation = matchingLocations.first()
                        } else if (autoFilledLocation.isNotEmpty() &&
                            vm.locationInput.equals(autoFilledLocation, ignoreCase = true)
                        ) {
                            vm.locationInput = ""
                            autoFilledLocation = ""
                        }
                    },
                    placeholder = "Part number",
                    modifier = Modifier.weight(1f),
                    height = 52.dp,
                    mono = true,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    imeAction = if (vm.locationInput.isNotBlank()) ImeAction.Done else ImeAction.Next,
                    onImeAction = {
                        if (vm.locationInput.isNotBlank()) vm.addPart() else locFocus.requestFocus()
                    },
                    focusRequester = partFocus,
                    onFocusChange = { pnFocused = it }
                )
                PillButton("Add part", onClick = { vm.addPart() })
            }

            if (showPnSuggestions) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .clip(Radius)
                        .background(c.surface2)
                        .verticalScroll(rememberScrollState())
                        .padding(6.dp)
                ) {
                    pnMatches.forEach { (pn, name) ->
                        val savedLocations = vm.parts
                            .filter { it.partNumber.equals(pn, ignoreCase = true) }
                            .map { it.location }
                            .distinctBy { it.trim().uppercase() }
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clip(RadiusS)
                                .clickable {
                                    vm.useDatabasePart(pn)
                                    pnDismissed = true
                                    try { locFocus.requestFocus() } catch (_: Exception) { }
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            PartNumberText(
                                pn,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp
                            )
                            if (savedLocations.isNotEmpty()) {
                                Text(
                                    savedLocations.joinToString(" · "),
                                    color = c.muted,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (name.isNotBlank()) {
                                Text(
                                    name,
                                    color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.Normal,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconBtn(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    desc = "Previous location",
                    onClick = { vm.stepLocationPrev() },
                    tint = c.muted,
                    background = c.surface2,
                    size = 52.dp
                )
                PillField(
                    value = vm.locationInput,
                    onValueChange = { value ->
                        val normalizedValue = value.uppercase()
                        vm.locationInput = normalizedValue
                        dismissed = false
                        val typedLocation = normalizedValue.trim()
                        val matchingPartNumbers = vm.parts
                            .filter { it.location.equals(typedLocation, ignoreCase = true) }
                            .map { it.partNumber }
                            .distinctBy { it.trim().uppercase().replace(Regex("\\s+"), "") }
                        if (typedLocation.isNotEmpty() && matchingPartNumbers.isNotEmpty()) {
                            vm.partNumberInput = matchingPartNumbers.first()
                            autoFilledPartNumber = matchingPartNumbers.first()
                            pnDismissed = true
                        } else if (autoFilledPartNumber.isNotEmpty() &&
                            vm.partNumberInput.equals(autoFilledPartNumber, ignoreCase = true)
                        ) {
                            vm.partNumberInput = ""
                            autoFilledPartNumber = ""
                            pnDismissed = false
                        }
                    },
                    placeholder = "Location",
                    modifier = Modifier.weight(1f),
                    imeAction = ImeAction.Done,
                    onImeAction = { vm.addPart() },
                    focusRequester = locFocus,
                    onFocusChange = { locFocused = it }
                )
                IconBtn(
                    icon = Icons.AutoMirrored.Filled.ArrowForward,
                    desc = "Next location",
                    onClick = { vm.stepLocationNext() },
                    tint = c.muted,
                    background = c.surface2,
                    size = 52.dp
                )
                IconBtn(
                    icon = if (vm.locationLocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                    desc = if (vm.locationLocked) "Location locked — stays after adding" else "Location unlocked — advances after adding",
                    onClick = { vm.locationLocked = !vm.locationLocked },
                    tint = if (vm.locationLocked) c.onAccent else c.muted,
                    background = if (vm.locationLocked) c.accent else c.surface2,
                    size = 52.dp
                )
            }

            Text(
                "Known part numbers and locations can fill the other field automatically. " +
                    if (vm.locationLocked) "Location is locked and stays after adding." else "Location is unlocked and advances after adding.",
                Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                color = c.muted,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )

            StatusText(vm.formError, c.error)
            StatusText(vm.formSuccess, c.accent)

            if (showSuggestions) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp)
                        .clip(Radius)
                        .background(c.surface2)
                        .verticalScroll(rememberScrollState())
                        .padding(6.dp)
                ) {
                    if (matches.isEmpty()) {
                        Text("No matching locations", Modifier.padding(14.dp), color = c.muted, fontSize = 14.sp)
                    } else {
                        matches.forEach { l ->
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 46.dp)
                                    .clip(RadiusS)
                                    .clickable {
                                        vm.locationInput = l.value
                                        dismissed = true
                                    }
                                    .padding(horizontal = 14.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(l.value, color = c.text, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

private val TABLE_WIDTH = 850.dp

@Composable
private fun TableHeader(scrollState: ScrollState) {
    val c = LocalAppColors.current
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val compact = LocalConfiguration.current.screenWidthDp < 600
    val tableWidth = if (compact) 420.dp else TABLE_WIDTH
    val locationWidth = if (compact) 104.dp else 120.dp
    val partNumberWidth = if (compact) 148.dp else 160.dp
    val nameWidth = if (compact) (tableWidth - locationWidth - partNumberWidth - 32.dp).coerceAtLeast(70.dp) else 210.dp
    Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp).horizontalScroll(scrollState)) {
        Column(
            Modifier.width(tableWidth)
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(c.surface)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(vertical = 16.dp, horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SectionLabel("Location", Modifier.width(locationWidth))
                SectionLabel("Part number", Modifier.width(partNumberWidth))
                SectionLabel("Part name", Modifier.width(nameWidth))
                if (!compact) {
                    SectionLabel("Model", Modifier.width(250.dp))
                    SectionLabel("Price", Modifier.width(100.dp))
                }
            }
            HorizontalDivider(color = c.line)
        }
    }
}

@Composable
private fun PartRow(
    row: ListRow,
    model: String,
    savedParts: List<SavedPart>,
    showBadge: Boolean,
    showDivider: Boolean,
    tableScrollState: ScrollState,
    onClick: () -> Unit
) {
    val c = LocalAppColors.current
    val compact = LocalConfiguration.current.screenWidthDp < 600
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val tableWidth = if (compact) 420.dp else TABLE_WIDTH
    val locationWidth = if (compact && LocalConfiguration.current.screenWidthDp < 380) 82.dp else if (compact) 100.dp else 120.dp
    val partNumberWidth = if (compact && LocalConfiguration.current.screenWidthDp < 380) 112.dp else if (compact) 132.dp else 160.dp
    val nameWidth = if (compact) (tableWidth - locationWidth - partNumberWidth - 32.dp).coerceAtLeast(70.dp) else 210.dp
    val savedDetail = if (row.isEmpty) null else savedParts.firstOrNull { it.partNumber.equals(row.partNumber, true) }
    val partName = savedDetail?.name?.takeIf { it.isNotBlank() }
        ?: if (row.isEmpty) null else PartCatalog.nameFor(row.partNumber)
    val modelAndVariant = listOf(
        savedDetail?.model?.ifBlank { model }.orEmpty(),
        savedDetail?.variant?.ifBlank { row.variant }.orEmpty()
    ).filter { it.isNotBlank() }.joinToString(" · ")
    val price = if (row.isEmpty) "" else savedDetail?.price.orEmpty()

    Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp).horizontalScroll(tableScrollState)) {
        Column(
            Modifier.width(tableWidth).background(c.surface).clickable(onClick = onClick)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    row.location.replace(Regex("\\s+"), "").uppercase().ifBlank { "—" },
                    Modifier.width(locationWidth).clip(RadiusS).background(c.surface2)
                        .padding(horizontal = 9.dp, vertical = 7.dp),
                    color = if (row.isEmpty) c.muted else c.accent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Column(
                    Modifier.width(partNumberWidth),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (row.isEmpty) {
                        Text("Empty", color = c.muted, fontStyle = FontStyle.Italic,
                            fontWeight = FontWeight.Medium, fontSize = 13.sp, maxLines = 1)
                    } else {
                        PartNumberText(
                            row.partNumber,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (compact) 13.sp else 15.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subline = listOfNotNull(
                            row.variant.takeIf { it.isNotBlank() },
                            if (showBadge && row.extra > 0) "+${row.extra}" else null
                        ).joinToString(" · ")
                        if (subline.isNotBlank()) Text(
                            subline, color = c.muted, fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Column(
                    Modifier.width(nameWidth),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        (partName ?: "—").replace("\n", " ").replace("\r", " ").trim(),
                        Modifier.horizontalScroll(rememberScrollState()),
                        color = if (partName != null) c.muted else c.muted.copy(alpha = 0.65f),
                        fontWeight = FontWeight.Medium,
                        fontSize = if (compact) 11.sp else 12.sp,
                        lineHeight = 15.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Visible
                    )
                    if (compact && modelAndVariant.isNotBlank()) {
                        Text(modelAndVariant, color = c.muted.copy(alpha = 0.8f),
                            fontSize = 10.sp, lineHeight = 13.sp, maxLines = 1, softWrap = false,
                            overflow = TextOverflow.Ellipsis)
                    }
                    if (compact && price.isNotBlank()) {
                        Text("₹$price", color = c.muted, fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                    }
                }
                if (!compact) {
                    Text(
                        modelAndVariant.ifBlank { "—" }.replace("\n", " ").replace("\r", " ").trim(),
                        Modifier.width(250.dp).padding(horizontal = 8.dp),
                        color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        lineHeight = 16.sp, maxLines = 3, overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        price.ifBlank { "—" },
                        Modifier.width(100.dp).padding(horizontal = 6.dp),
                        color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        textAlign = androidx.compose.ui.text.style.TextAlign.End,
                        style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (showDivider) HorizontalDivider(color = c.line)
        }
    }
}

