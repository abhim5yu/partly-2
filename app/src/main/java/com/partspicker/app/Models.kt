package com.partspicker.app

import androidx.compose.runtime.Immutable

data class Part(val id: String, val partNumber: String, val location: String, val variant: String = "", val addedAt: Long = System.currentTimeMillis(), val editedAt: Long = 0L) { val activityAt: Long get() = maxOf(addedAt, editedAt) }

data class DatabaseEditResult(val saved: Boolean = false, val conflictLocation: String = "", val existingPartNumber: String = "", val error: String = "")

/** A canonical part-number record shared by Database and every location entry. */
data class SavedPart(
    val partNumber: String,
    val name: String = "",
    val price: String = "",
    val model: String = "",
    val variant: String = "",
    val rawBarcodeValue: String = "",
    val addedAt: Long = System.currentTimeMillis(),
    val editedAt: Long = 0L,
    val lastUsedAt: Long = 0L,
    val usageCount: Int = 0
) {
    val activityAt: Long get() = maxOf(addedAt, editedAt, lastUsedAt)
}

@Immutable
data class LocationItem(val id: String, val value: String, val group: String, val singlePartOnly: Boolean = false)

data class ModelCode(val id: String, val code: String, val model: String)

data class DuplicateGroup(val partNumber: String, val locations: List<String>)

data class PendingDup(val partNumber: String, val location: String, val elsewhere: List<String>)

data class PendingConflict(
    val partNumber: String,
    val location: String,
    val existingPartNumber: String,
    val isRestricted: Boolean = false
)

enum class ThemeMode { AUTO, LIGHT, DARK }


/** Built-in Kia model and trim catalog used by the database's vehicle selector. */
object KiaCatalog {
    val models: Map<String, List<String>> = linkedMapOf(
        "SELTOS" to listOf("HTE", "HTE(O)", "HTK", "HTK(O)", "HTX", "HTX(A)", "GTX", "GTX(A)", "GTX(O)", "X-Line", "X-Line(A)", "X-Line(O)"),
        "SONET" to listOf("HTE", "HTE(O)", "HTK", "HTK(O)", "HTK+", "HTK+(O)", "HTX", "GTX+", "X-Line"),
        "SYROS" to listOf("HTE", "HTE(O)", "HTK EX", "HTK+", "HTK+(O)", "HTX", "HTX(O)"),
        "SYROS EV" to listOf("HTK", "HTK Plus", "HTX", "HTK Plus ER", "HTX ER", "HTX Plus ER", "X-Line ER"),
        "SORENTO" to listOf("HTE", "HTE(O)", "HTK", "HTK(A)", "HTX", "HTX(A)"),
        "CARENS" to listOf("Premium(O) · Petrol", "Premium(O) · CNG", "Premium(O) · Diesel Manual"),
        "CARENS CLAVIS" to listOf("HTE", "HTE(O)", "HTK", "HTK+", "HTK+(O)", "HTX", "HTX+"),
        "CARENS CLAVIS EV" to listOf("HTK Plus", "HTX", "HTX ER", "HTX Plus ER"),
        "CARNIVAL" to listOf("Limousine Plus · Diesel Automatic"),
        "EV6" to listOf("GT-Line AWD"),
        "EV9" to listOf("GT-Line AWD")
    )

    /** EV derivatives remain grouped under their parent vehicle families. */
    val families: Map<String, List<String>> = linkedMapOf(
        "SELTOS" to listOf("SELTOS"),
        "SONET" to listOf("SONET"),
        "SYROS" to listOf("SYROS", "SYROS EV"),
        "SORENTO" to listOf("SORENTO"),
        "CARENS" to listOf("CARENS"),
        "CARENS CLAVIS" to listOf("CARENS CLAVIS", "CARENS CLAVIS EV"),
        "CARNIVAL" to listOf("CARNIVAL"),
        "EV6" to listOf("EV6"),
        "EV9" to listOf("EV9")
    )
}