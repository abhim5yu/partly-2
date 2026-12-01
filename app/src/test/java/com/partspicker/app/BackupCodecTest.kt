package com.partspicker.app

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCodecTest {
    @Test
    fun exportExcludesGoogleSheetsConnectionDetails() {
        val backup = JSONObject(
            BackupCodec.exportBundle(
                mapOf(
                    Storage.KEY_PARTS to "[]",
                    Storage.KEY_SHEETS to "[]",
                    Storage.KEY_SCRIPT_URL to "https://script.google.com/macros/s/example/exec",
                    Storage.KEY_SCRIPT_TOKEN to "private-token"
                )
            )
        )

        assertTrue(backup.has(Storage.KEY_PARTS))
        assertFalse(backup.has(Storage.KEY_SHEETS))
        assertFalse(backup.has(Storage.KEY_SCRIPT_URL))
        assertFalse(backup.has(Storage.KEY_SCRIPT_TOKEN))
    }

    @Test
    fun importIgnoresConnectionDetailsFromOlderBackups() {
        val oldBackup = JSONObject()
            .put(Storage.KEY_PARTS, "[]")
            .put(Storage.KEY_SHEETS, "[]")
            .put(Storage.KEY_SCRIPT_URL, "https://example.com")
            .put(Storage.KEY_SCRIPT_TOKEN, "old-token")

        val restored = BackupCodec.parseImport(oldBackup.toString())

        assertEquals(setOf(Storage.KEY_PARTS), restored.keys)
    }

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
}
