package com.partspicker.app

data class Part(val id: String, val partNumber: String, val location: String, val variant: String = "")

/** A canonical part-number record shared by Database and every location entry. */
data class SavedPart(
    val partNumber: String,
    val name: String = "",
    val rawBarcodeValue: String = "",
    val addedAt: Long = System.currentTimeMillis(),
    val editedAt: Long = 0L,
    val lastUsedAt: Long = 0L,
    val usageCount: Int = 0
) {
    val activityAt: Long get() = maxOf(addedAt, editedAt, lastUsedAt)
}

data class LocationItem(val id: String, val value: String, val group: String)

data class ModelCode(val id: String, val code: String, val model: String)

/** Locally saved OEM bumper/trim fitment record. */
data class BumperEntry(
    val id: String,
    val make: String,
    val model: String,
    val yearRange: String,
    val generation: String,
    val chassisCode: String,
    val trim: String,
    val pieceType: String,
    val partNumber: String,
    val finish: String,
    val sensorHoles: String,
    val frontCamera: Boolean,
    val fogLamp: String,
    val drl: Boolean,
    val skidPlate: Boolean,
    val accentCutouts: Boolean,
    val towHookCap: Boolean,
    val notes: String,
    val photoUri: String = ""
)

/**
 * One input box for a sheet: its display name, which sheet column (1 = A, 2 = B, ...) it
 * fills, and a stable id used to track it (never shown anywhere in the UI).
 *
 * gx/gy/gw/gh are the box's place on the 5-column grid: column, row, width and height in
 * cells. gx = -1 / gw = 0 means "not placed yet" — [laidOut] gives it a spot.
 */
data class SheetField(
    val label: String,
    val col: Int,
    val id: String = PartsLogic.makeId(),
    val gx: Int = -1,
    val gy: Int = 0,
    val gw: Int = 0,
    val gh: Int = 1
)

/** A Google Sheet shown in the Sheets section (Sheet1, Sheet2, etc.) plus its input boxes. */
data class SheetLink(
    val id: String,
    val name: String,
    val url: String,
    val fields: List<SheetField> = emptyList()
)

/** The latest contents of a Google Sheet as plain text cells (row 0 = header row). */
data class SheetData(val title: String, val tab: String, val values: List<List<String>>)

data class DuplicateGroup(val partNumber: String, val locations: List<String>)

data class PendingDup(val partNumber: String, val location: String, val elsewhere: List<String>)

data class PendingConflict(val partNumber: String, val location: String, val existingPartNumber: String)

enum class ThemeMode { AUTO, LIGHT, DARK }
