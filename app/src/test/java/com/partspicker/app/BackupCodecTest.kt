package com.partspicker.app

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupCodecTest {
    @Test(expected = IllegalArgumentException::class)
    fun invalidArrayRejectsWholeBackup() {
        val invalid = JSONObject()
            .put(Storage.KEY_PARTS, "[]")
            .put(Storage.KEY_LOCATIONS, "not-json")

        BackupCodec.parseImport(invalid.toString())
    }

    @Test
    fun validPartialBackupIsAccepted() {
        val backup = JSONObject().put(Storage.KEY_PARTS, "[]")

        assertEquals(mapOf(Storage.KEY_PARTS to "[]"), BackupCodec.parseImport(backup.toString()))
    }

    @Test
    fun separatePartCatalogueIsIncludedAndRestored() {
        val catalogue = "86511A0000\\tFRONT BUMPER\\n86512A0000\\tREAR BUMPER\\n"
        val backup = JSONObject()
            .put(Storage.KEY_PARTS, "[]")
            .put(Storage.KEY_PART_CATALOG, catalogue)

        assertEquals(
            mapOf(Storage.KEY_PARTS to "[]", Storage.KEY_PART_CATALOG to catalogue),
            BackupCodec.parseImport(backup.toString())
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun malformedPartCatalogueRejectsWholeBackup() {
        val backup = JSONObject()
            .put(Storage.KEY_PARTS, "[]")
            .put(Storage.KEY_PART_CATALOG, "missing-separator")

        BackupCodec.parseImport(backup.toString())
    }
}
