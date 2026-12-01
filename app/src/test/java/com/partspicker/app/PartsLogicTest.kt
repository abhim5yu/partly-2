package com.partspicker.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PartsLogicTest {
    @Test
    fun locationSequenceStepsForwardAndBackward() {
        assertEquals("13A010101B", PartsLogic.nextLocationAfter("13A010101A"))
        assertEquals("13A010100Z", PartsLogic.prevLocationBefore("13A010101A"))
    }

    @Test
    fun naturalSortComparesNumericSegmentsByValue() {
        assertTrue(PartsLogic.naturalCompare("13A0102", "13A0010") > 0)
        assertTrue(PartsLogic.naturalCompare("13A0102", "13A01010") < 0)
    }

    @Test
    fun rangeGenerationPreservesLeadingZeros() {
        val result = PartsLogic.computeRangeCodes("13A0101", "13A0103", "", "")

        assertEquals(listOf("13A0101", "13A0102", "13A0103"), result.codes)
        assertEquals(null, result.error)
    }

    @Test
    fun duplicateDetectionHonorsIgnoredPartNumbers() {
        val parts = listOf(
            Part("1", "PN-1", "13A01"),
            Part("2", "pn-1", "13B01"),
            Part("3", "PN-2", "13A02")
        )

        assertEquals(1, PartsLogic.findDuplicates(parts, emptyList()).size)
        assertTrue(PartsLogic.findDuplicates(parts, listOf("pn-1")).isEmpty())
        assertFalse(PartsLogic.findDuplicates(parts, emptyList()).isEmpty())
    }

    @Test
    fun googleSheetLinksParseSpreadsheetAndTabIds() {
        val link = "https://docs.google.com/spreadsheets/d/1AbC_23/edit#gid=42"

        assertEquals("1AbC_23", sheetIdOf(link))
        assertEquals("42", sheetGidOf(link))
        assertEquals(27, colIndex("AA"))
        assertEquals("AA", colLetter(27))
    }
}
