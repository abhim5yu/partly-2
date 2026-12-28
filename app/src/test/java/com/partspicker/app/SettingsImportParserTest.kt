package com.partspicker.app

import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsImportParserTest {
    @Test
    fun parsesPipeSeparatedPartNumberLocationNameAndPrice() {
        val row = parseAiImportText("86511-CC0 | A0102 | Front bumper assembly | 1250").single()

        assertEquals("86511-CC0", row.partNumber)
        assertEquals("A0102", row.location)
        assertEquals("Front bumper assembly", row.partName)
        assertEquals("1250", row.price)
    }

    @Test
    fun parsesCommaSeparatedPartNumberLocationAndName() {
        val row = parseAiImportText("86511-CC0, A0102, Front bumper assembly").single()

        assertEquals("86511-CC0", row.partNumber)
        assertEquals("A0102", row.location)
        assertEquals("Front bumper assembly", row.partName)
    }

    @Test
    fun parsesJsonFieldsWithoutDependingOnKeyCapitalization() {
        val row = parseAiImportText(
            """{"parts":[{"partNumber":"86511-CC0","partLOCATION":"A0102","PARTNAME":"Front bumper assembly"}]}"""
        ).single()

        assertEquals("86511-CC0", row.partNumber)
        assertEquals("A0102", row.location)
        assertEquals("Front bumper assembly", row.partName)
    }
}
