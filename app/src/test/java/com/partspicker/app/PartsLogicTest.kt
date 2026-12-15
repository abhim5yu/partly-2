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


class PartNameLookupTest {
    @Test
    fun findsSavedNameIgnoringPartNumberCaseAndSpaces() {
        val saved = listOf(SavedPart(partNumber = "KIA 123-ABC", name = "Front bumper"))
        assertEquals("Front bumper", PartNameLookup.findName("kia 123-abc", saved, emptyMap()))
    }

    @Test
    fun usesLocalCatalogueWhenSavedNameIsBlank() {
        val saved = listOf(SavedPart(partNumber = "KIA123", name = ""))
        assertEquals("Oil filter", PartNameLookup.findName("kia 123", saved, mapOf("KIA123" to "Oil filter")))
    }

    @Test
    fun prefersExistingSavedNameOverCatalogueName() {
        val saved = listOf(SavedPart(partNumber = "KIA123", name = "Manual name"))
        assertEquals("Manual name", PartNameLookup.findName("KIA123", saved, mapOf("KIA123" to "Catalogue name")))
    }

    @Test
    fun returnsNullWhenNoLocalMatchExists() {
        assertEquals(null, PartNameLookup.findName("UNKNOWN", emptyList(), emptyMap()))
    }
}
