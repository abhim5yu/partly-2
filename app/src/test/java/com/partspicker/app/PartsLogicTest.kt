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
        assertTrue(PartsLogic.naturalCompare("13A2", "13A10") < 0)
        assertTrue(PartsLogic.naturalCompare("13A10", "13A2") > 0)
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


class UpdateVersionComparisonTest {
    @Test fun olderReleaseIsNotAnUpdate() {
        assertFalse(isNewerVersion("v1.2.128", "1.2.129"))
    }

    @Test fun newerReleaseIsAnUpdate() {
        assertTrue(isNewerVersion("v1.2.130", "1.2.129"))
    }

    @Test fun equalVersionsAreNotAnUpdate() {
        assertFalse(isNewerVersion("1.2.129", "v1.2.129"))
    }

    @Test fun numericSegmentsAreComparedByValue() {
        assertTrue(isNewerVersion("1.2.130", "1.2.99"))
    }

    @Test fun missingTrailingSegmentsAreZero() {
        assertFalse(isNewerVersion("1.2", "1.2.0"))
    }

    @Test fun invalidVersionIsNotAnUpdate() {
        assertFalse(isNewerVersion("latest", "1.2.129"))
    }
}


class RemoteEndpointValidationTest {
    @Test
    fun appsScriptEndpointMustBeCanonicalHttpsDeployment() {
        assertTrue(isAllowedAppsScriptUrl("https://script.google.com/macros/s/AKfycbx123/exec"))
        assertFalse(isAllowedAppsScriptUrl("http://script.google.com/macros/s/AKfycbx123/exec"))
        assertFalse(isAllowedAppsScriptUrl("https://evil.example/macros/s/AKfycbx123/exec"))
        assertFalse(isAllowedAppsScriptUrl("https://script.google.com.evil.example/macros/s/AKfycbx123/exec"))
        assertFalse(isAllowedAppsScriptUrl("https://script.google.com/macros/s/AKfycbx123/exec?token=secret"))
    }

    @Test
    fun spreadsheetLinksMustUseHttpsGoogleSheetsHost() {
        assertTrue(isValidGoogleSheetsUrl("https://docs.google.com/spreadsheets/d/abc_123/edit#gid=42"))
        assertFalse(isValidGoogleSheetsUrl("http://docs.google.com/spreadsheets/d/abc_123/edit"))
        assertFalse(isValidGoogleSheetsUrl("https://evil.example/spreadsheets/d/abc_123/edit"))
        assertFalse(isValidGoogleSheetsUrl("https://docs.google.com.evil.example/spreadsheets/d/abc_123/edit"))
    }
}
