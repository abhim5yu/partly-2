package com.partspicker.app

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
}
