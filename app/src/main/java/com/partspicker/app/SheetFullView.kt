package com.partspicker.app

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val ROWNUM_W = 44.dp
private val COL_W = 120.dp
private val FIRST_COL_W = 140.dp

/** (row number in the sheet, cells) */
private typealias SheetRowData = Pair<Int, List<String>>

/** 1 -> A, 2 -> B, 27 -> AA */
private fun letterOf(n: Int): String {
    var x = n
    val sb = StringBuilder()
    while (x > 0) {
        val r = (x - 1) % 26
        sb.insert(0, 'A' + r)
        x = (x - 1) / 26
    }
    return sb.toString()
}

/**
 * The whole sheet, read-only, in the app's own style: every column and every row that has
 * something in it, refreshed from Google when it opens. Swipe sideways for more columns.
 *
 * Save parts to app: choose the part-number column and the part-name column and the app keeps
 * them as its own part list (see PartCatalog.kt) for the Home dropdown.
 *
 * Pick mode (tick button, top right): tap the first row, then the last row to select a range.
 * From there you can save the range as one long image, or open "Take parts" — a separate
 * checklist of just those rows where you tap each part to mark it taken. Nothing here ever
 * writes to the sheet.
 */
@Composable
fun FullSheetScreen(vm: PartsViewModel, sheet: SheetLink, onClose: () -> Unit) {
    val c = LocalAppColors.current
    val context = LocalContext.current
    val hScroll = rememberScrollState()
    val scope = rememberCoroutineScope()

    var pickMode by remember { mutableStateOf(false) }
    var showImport by remember { mutableStateOf(false) }
    var from by remember { mutableStateOf<Int?>(null) }
    var to by remember { mutableStateOf<Int?>(null) }
    var taking by remember { mutableStateOf<List<SheetRowData>?>(null) }
    var pending by remember { mutableStateOf<List<SheetRowData>>(emptyList()) }

    BackHandler {
        when {
            taking != null -> taking = null
            pickMode -> { pickMode = false; from = null; to = null }
            else -> onClose()
        }
    }
    LaunchedEffect(sheet.id) { vm.loadSheet(sheet) }

    val data = if (vm.sheetDataFor == sheet.id) vm.sheetData else null
    val values = data?.values.orEmpty()
    val colCount = values.maxOfOrNull { it.size } ?: 0
    val header = values.firstOrNull().orEmpty()
    // (row number in the sheet, cells) for every non-blank row below the header
    val body = remember(values) {
        values.drop(1).mapIndexedNotNull { i, r -> if (r.any { it.isNotBlank() }) (i + 2) to r else null }
    }
    fun colW(i: Int) = if (i == 0) FIRST_COL_W else COL_W

    val lo = from?.let { f -> minOf(f, to ?: f) }
    val hi = from?.let { f -> maxOf(f, to ?: f) }
    val selected: List<SheetRowData> = remember(body, lo, hi) {
        if (lo == null || hi == null) emptyList() else body.filter { it.first in lo..hi }
    }

    val saveImage = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/png")
    ) { uri: Uri? ->
        if (uri != null) {
            val rowsToDraw = pending
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    try {
                        val bmp = renderSheetImage(sheet.name, header, rowsToDraw, colCount)
                        try {
                            val output = context.contentResolver.openOutputStream(uri)
                                ?: throw IllegalStateException("Could not open the selected file.")
                            output.use {
                                if (!bmp.compress(Bitmap.CompressFormat.PNG, 100, it)) {
                                    throw IllegalStateException("PNG encoding failed.")
                                }
                            }
                        } finally {
                            bmp.recycle()
                        }
                        true
                    } catch (_: Exception) {
                        false
                    } catch (_: OutOfMemoryError) {
                        false
                    }
                }
                Toast.makeText(
                    context,
                    if (ok) "Image saved." else "Couldn't save the image.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val takingRows = taking
    if (takingRows != null) {
        TakePartsScreen(
            title = sheet.name,
            header = header,
            colCount = colCount,
            rows = takingRows,
            onBack = { taking = null },
            onDone = { taking = null; pickMode = false; from = null; to = null }
        )
        return
    }

    val onTapRow: (Int) -> Unit = { r ->
        if (from == null || to != null) { from = r; to = null } else { to = r }
    }

    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 10.dp, end = 14.dp, top = 10.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBtn(Icons.AutoMirrored.Filled.ArrowBack, "Back", onClose, tint = c.text)
            Column(Modifier.weight(1f).padding(start = 6.dp)) {
                Eyebrow(if (pickMode) "Pick parts" else "Full sheet")
                Text(
                    sheet.name,
                    color = c.text, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-1).sp, maxLines = 1
                )
            }
            IconBtn(
                Icons.Filled.Check, "Pick parts",
                { pickMode = !pickMode; if (!pickMode) { from = null; to = null } },
                tint = if (pickMode) c.onAccent else c.muted,
                background = if (pickMode) c.accent else c.surface2
            )
            Box(Modifier.width(8.dp))
            IconBtn(Icons.Filled.Refresh, "Refresh", { vm.loadSheet(sheet) }, tint = c.muted, background = c.surface2)
            Box(Modifier.width(8.dp))
            IconBtn(
                Icons.AutoMirrored.Filled.OpenInNew, "Open in Google Sheets",
                {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(sheet.url)))
                    } catch (_: ActivityNotFoundException) {
                        Toast.makeText(context, "Couldn't open that link.", Toast.LENGTH_SHORT).show()
                    }
                },
                tint = c.muted, background = c.surface2
            )
        }
        if (vm.sheetLoading) {
            LinearProgressIndicator(Modifier.fillMaxWidth(), color = c.accent, trackColor = c.surface2)
        }

        if (!pickMode && data != null && colCount > 0) {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PillButton(
                    if (showImport) "Close" else "Save parts to app",
                    onClick = { showImport = !showImport },
                    container = c.surface2, content = c.text,
                    height = 40.dp, fontSize = 13.sp, horizontalPadding = 16.dp
                )
            }
            if (showImport) {
                ImportPartsCard(header = header, colCount = colCount, rows = body)
            }
        }

        if (pickMode) {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    when {
                        lo == null -> "Tap the first row"
                        to == null -> "Row $lo selected · tap the last row"
                        else -> "Rows $lo–$hi · ${selected.size} to pick"
                    },
                    Modifier.weight(1f),
                    color = c.text, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold
                )
                PillButton(
                    "Image",
                    onClick = {
                        pending = selected
                        val name = sheet.name.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').ifEmpty { "sheet" }
                        saveImage.launch("${name}_rows_${lo}-${hi}.png")
                    },
                    enabled = selected.isNotEmpty(),
                    container = c.surface2, content = c.text,
                    height = 40.dp, fontSize = 13.sp, horizontalPadding = 16.dp
                )
                PillButton(
                    "Take parts",
                    onClick = { taking = selected },
                    enabled = selected.isNotEmpty(),
                    height = 40.dp, fontSize = 13.sp, horizontalPadding = 16.dp
                )
            }
        }

        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                .navigationBarsPadding()
        ) {
            Column(Modifier.fillMaxSize().clip(RoundedCornerShape(28.dp)).background(c.surface)) {
                if (data == null || colCount == 0) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            when {
                                vm.scriptUrl.isBlank() -> "Not connected yet."
                                vm.sheetLoading -> "Loading the sheet…"
                                vm.sheetOpFailed -> vm.sheetOpStatus
                                else -> "No data yet — tap refresh."
                            },
                            Modifier.padding(24.dp),
                            color = c.muted, fontWeight = FontWeight.Medium
                        )
                    }
                } else {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(hScroll).padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "#",
                            Modifier.width(ROWNUM_W).padding(start = 10.dp),
                            color = c.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp
                        )
                        for (i in 0 until colCount) {
                            Text(
                                header.getOrNull(i).orEmpty().uppercase(),
                                Modifier.width(colW(i)).padding(horizontal = 10.dp),
                                color = c.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    HorizontalDivider(color = c.line)

                    if (body.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Nothing filled in yet.", color = c.muted, fontWeight = FontWeight.Medium)
                        }
                    } else {
                        LazyColumn(Modifier.fillMaxSize()) {
                            itemsIndexed(body, key = { _, p -> p.first }) { _, pair ->
                                val rowNum = pair.first
                                val cells = pair.second
                                val inRange = lo != null && hi != null && rowNum in lo..hi
                                Column {
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = pickMode) { onTapRow(rowNum) }
                                            .horizontalScroll(hScroll)
                                            .background(
                                                when {
                                                    inRange -> c.accent.copy(alpha = 0.18f)
                                                    rowNum == vm.lastAddedRow -> c.accent.copy(alpha = 0.16f)
                                                    else -> Color.Transparent
                                                }
                                            )
                                            .padding(vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            rowNum.toString(),
                                            Modifier.width(ROWNUM_W).padding(start = 10.dp),
                                            color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold
                                        )
                                        for (i in 0 until colCount) {
                                            val v = cells.getOrNull(i).orEmpty()
                                            Text(
                                                if (v.isEmpty()) "—" else v,
                                                Modifier.width(colW(i)).padding(horizontal = 10.dp),
                                                color = if (v.isEmpty()) c.muted else c.text,
                                                fontFamily = if (i == 0) FontFamily.Monospace else FontFamily.Default,
                                                fontWeight = if (i == 0) FontWeight.Bold else FontWeight.SemiBold,
                                                fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    HorizontalDivider(color = c.line)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** One tappable chip per sheet column (A · Header). Exactly one can be chosen. */
@Composable
private fun ColumnChips(header: List<String>, colCount: Int, chosen: Int, onChoose: (Int) -> Unit) {
    val c = LocalAppColors.current
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for (i in 0 until colCount) {
            val on = i == chosen
            Box(
                Modifier
                    .height(36.dp)
                    .clip(PillShape)
                    .background(if (on) c.accent else c.surface2)
                    .clickable { onChoose(i) }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    letterOf(i + 1) + " · " + header.getOrNull(i).orEmpty().ifBlank { "column" },
                    color = if (on) c.onAccent else c.text,
                    fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1
                )
            }
        }
    }
}

/**
 * Pull the part numbers and names out of the sheet into the app's own list. Defaults to column B
 * for the part number and C for the name. Existing parts are kept; new ones are added and
 * changed names are updated. Nothing is written to the sheet.
 */
@Composable
private fun ImportPartsCard(header: List<String>, colCount: Int, rows: List<SheetRowData>) {
    val c = LocalAppColors.current
    val context = LocalContext.current
    var pnCol by remember(colCount) { mutableStateOf(if (colCount >= 3) 1 else 0) }
    var nameCol by remember(colCount) {
        mutableStateOf(if (colCount >= 3) 2 else minOf(1, maxOf(0, colCount - 1)))
    }
    var status by remember { mutableStateOf("") }
    var failed by remember { mutableStateOf(false) }

    Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(Radius)
                .background(c.surface)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SectionLabel("Part number column")
            ColumnChips(header, colCount, pnCol) { pnCol = it; status = "" }
            SectionLabel("Part name column")
            ColumnChips(header, colCount, nameCol) { nameCol = it; status = "" }
            StatusText(status, if (failed) c.error else c.success)
            PillButton(
                "Save ${rows.size} parts to app",
                onClick = {
                    if (pnCol == nameCol) {
                        failed = true
                        status = "Pick two different columns."
                    } else {
                        val pairs = rows.map { (_, cells) ->
                            cells.getOrNull(pnCol).orEmpty() to cells.getOrNull(nameCol).orEmpty()
                        }
                        val (added, updated, skipped) = PartCatalog.import(context, pairs)
                        failed = false
                        status = "$added new, $updated updated" +
                            (if (skipped > 0) ", $skipped skipped" else "") +
                            " · ${PartCatalog.names.size} parts in the app"
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = rows.isNotEmpty()
            )
        }
    }
}

/**
 * The picked rows as their own checklist, separate from the sheet. Choose which columns to
 * show with the chips (default: B and C, the part number and name); the first chosen column is
 * the big line, the second is the name under it. Tap a row to mark it taken (tap again to undo).
 * Marks live only on this screen — "Done" leaves and forgets them.
 */
@Composable
private fun TakePartsScreen(
    title: String,
    header: List<String>,
    colCount: Int,
    rows: List<SheetRowData>,
    onBack: () -> Unit,
    onDone: () -> Unit
) {
    val c = LocalAppColors.current
    var marked by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var shown by remember(colCount) {
        mutableStateOf<Set<Int>>(
            if (colCount >= 3) setOf(1, 2) else (0 until colCount).take(2).toSet()
        )
    }
    val shownCols = shown.sorted()

    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 10.dp, end = 14.dp, top = 10.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBtn(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack, tint = c.text)
            Column(Modifier.weight(1f).padding(start = 6.dp)) {
                Eyebrow("Take parts")
                Text(
                    title,
                    color = c.text, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-1).sp, maxLines = 1
                )
            }
        }
        Text(
            "${marked.size} / ${rows.size} taken",
            Modifier.padding(start = 22.dp, end = 22.dp, bottom = 8.dp),
            color = c.text, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold
        )
        LinearProgressIndicator(
            progress = { if (rows.isEmpty()) 0f else marked.size.toFloat() / rows.size },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            color = c.accent,
            trackColor = c.surface2
        )

        // which columns to show
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (i in 0 until colCount) {
                val on = i in shown
                Box(
                    Modifier
                        .height(36.dp)
                        .clip(PillShape)
                        .background(if (on) c.accent else c.surface2)
                        .clickable {
                            shown = if (on) {
                                if (shown.size > 1) shown - i else shown
                            } else shown + i
                        }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        letterOf(i + 1) + " · " + header.getOrNull(i).orEmpty().ifBlank { "column" },
                        color = if (on) c.onAccent else c.text,
                        fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1
                    )
                }
            }
        }

        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(rows, key = { it.first }) { (rowNum, cells) ->
                val done = rowNum in marked
                val vals = shownCols.map { cells.getOrNull(it).orEmpty().trim() }
                val main = vals.getOrNull(0).orEmpty().ifEmpty { "—" }
                val second = vals.getOrNull(1).orEmpty()
                val extra = vals.drop(2).filter { it.isNotEmpty() }.joinToString(" · ")
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(if (done) c.surface2 else c.surface)
                        .clickable { marked = if (done) marked - rowNum else marked + rowNum }
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (done) c.accent else c.surface2),
                        contentAlignment = Alignment.Center
                    ) {
                        if (done) Icon(Icons.Filled.Check, null, tint = c.onAccent, modifier = Modifier.size(20.dp))
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            main,
                            color = if (done) c.muted else c.text,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 20.sp,
                            textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        if (second.isNotEmpty()) {
                            Text(
                                second,
                                color = if (done) c.muted else c.text.copy(alpha = 0.85f),
                                fontSize = 15.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp,
                                maxLines = 2, overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (extra.isNotEmpty()) {
                            Text(
                                extra,
                                color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                                maxLines = 2, overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PillButton(
                "Reset",
                onClick = { marked = emptySet() },
                modifier = Modifier.weight(1f),
                container = c.surface2, content = c.text
            )
            PillButton("Done", onClick = onDone, modifier = Modifier.weight(1f))
        }
    }
}

/**
 * Draws the picked rows (every column) as one tall PNG on a plain white page, so it reads the
 * same whatever the app theme is. Very large ranges are scaled down to stay within memory.
 */
private fun renderSheetImage(
    title: String,
    header: List<String>,
    rows: List<SheetRowData>,
    colCount: Int
): Bitmap {
    val numW = 90f
    val firstW = 320f
    val otherW = 260f
    val titleH = 110f
    val headH = 80f
    val rowH = 84f
    val pad = 24f

    var width = numW
    for (i in 0 until colCount) width += if (i == 0) firstW else otherW
    val height = titleH + headH + rows.size * rowH + pad
    val s = minOf(1f, kotlin.math.sqrt(36_000_000f / (width * height)))

    val bmp = Bitmap.createBitmap(
        maxOf(1, (width * s).toInt()),
        maxOf(1, (height * s).toInt()),
        Bitmap.Config.ARGB_8888
    )
    val cv = Canvas(bmp)
    cv.scale(s, s)
    cv.drawColor(0xFFFFFFFF.toInt())

    val ink = 0xFF1B1814.toInt()
    val muted = 0xFF8A8378.toInt()
    val line = 0xFFE3DED4.toInt()
    val headBg = 0xFFF4F1EA.toInt()
    val p = Paint(Paint.ANTI_ALIAS_FLAG)

    fun fit(t: String, w: Float): String {
        if (p.measureText(t) <= w) return t
        val n = p.breakText(t, true, maxOf(0f, w - p.measureText("…")), null)
        return t.take(n) + "…"
    }

    val range = if (rows.isEmpty()) "" else "  ·  rows ${rows.first().first}–${rows.last().first}"
    p.typeface = Typeface.DEFAULT_BOLD
    p.textSize = 40f
    p.color = ink
    cv.drawText(fit(title + range, width - 2 * pad), pad, 70f, p)

    p.style = Paint.Style.FILL
    p.color = headBg
    cv.drawRect(0f, titleH, width, titleH + headH, p)
    p.color = muted
    p.textSize = 24f
    cv.drawText("#", pad, titleH + 50f, p)
    var x = numW
    for (i in 0 until colCount) {
        val w = if (i == 0) firstW else otherW
        cv.drawText(fit(header.getOrNull(i).orEmpty().uppercase(), w - 32f), x + 16f, titleH + 50f, p)
        x += w
    }

    rows.forEachIndexed { k, (rowNum, cells) ->
        val y0 = titleH + headH + k * rowH
        val base = y0 + rowH / 2f + 11f
        p.typeface = Typeface.DEFAULT
        p.textSize = 24f
        p.color = muted
        cv.drawText(rowNum.toString(), pad, base, p)
        var cx = numW
        for (i in 0 until colCount) {
            val w = if (i == 0) firstW else otherW
            val v = cells.getOrNull(i).orEmpty().ifEmpty { "—" }
            p.typeface = if (i == 0) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            p.textSize = 30f
            p.color = if (v == "—") muted else ink
            cv.drawText(fit(v, w - 32f), cx + 16f, base, p)
            cx += w
        }
        p.color = line
        cv.drawRect(0f, y0 + rowH - 1.5f, width, y0 + rowH, p)
    }
    return bmp
}
