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
