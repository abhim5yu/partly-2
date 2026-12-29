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
    fun savedLocationGroupsRenderInterpolatedRangeNames() {
        val locations = listOf("13A0101A", "13A0101B", "13A0102A", "13A0102B")
            .mapIndexed { index, value -> LocationItem(index.toString(), value, "range") }

        val groups = PartsLogic.autoGroupLocations(locations)

        assertEquals("13A0101 – 13A0102 (A-B)", groups.single().first)
        assertEquals(4, groups.single().second.size)
    }

    @Test
    fun singleValidSuffixLocationGetsItsOwnGroup() {
        val location = LocationItem("single", "13E010108E1", "range")

        val groups = PartsLogic.autoGroupLocations(listOf(location))

        assertEquals("13E010108 (E1)", groups.single().first)
        assertEquals(listOf(location), groups.single().second)
    }

    @Test
    fun numberedSuffixLocationsAreSortedNaturally() {
        val locations = listOf("13E010206E2", "13E010206E1")
            .mapIndexed { index, value -> LocationItem(index.toString(), value, "range") }

        val groups = PartsLogic.autoGroupLocations(locations)

        assertEquals("13E010206 (E1-E2)", groups.single().first)
        assertEquals(listOf("13E010206E1", "13E010206E2"), groups.single().second.map { it.value })
    }

    @Test
    fun adjacentBasesGroupEvenWhenSuffixCountsDiffer() {
        val values = listOf(
            "13E010206E1", "13E010206E2",
            "13E010207E1", "13E010207E2", "13E010207E3",
            "13E010208E1", "13E010208E2"
        )
        val locations = values.mapIndexed { index, value ->
            LocationItem(index.toString(), value, "range")
        }

        val groups = PartsLogic.autoGroupLocations(locations)

        assertEquals(1, groups.size)
        assertEquals("13E010206 – 13E010208 (E1-E3)", groups.single().first)
        assertEquals(7, groups.single().second.size)
    }

    @Test
    fun locationSequenceHandlesLetterAndNumberBoundaries() {
        assertEquals("13A010102A", PartsLogic.nextLocationAfter("13A010101Z"))
        assertEquals("13A010101Z", PartsLogic.prevLocationBefore("13A010102A"))
        assertEquals("13A010100", PartsLogic.prevLocationBefore("13A010101"))
        assertEquals("13A010101", PartsLogic.nextLocationAfter("13A010100"))
    }

    @Test
    fun locationSequenceLeavesUnsupportedValuesUnchangedWhenSteppingBack() {
        assertEquals("SHELF-A", PartsLogic.prevLocationBefore("SHELF-A"))
        assertEquals("", PartsLogic.nextLocationAfter(""))
        assertEquals("", PartsLogic.prevLocationBefore(""))
    }

    @Test
    fun rangeGenerationRejectsDescendingAndOversizedRanges() {
        val descending = PartsLogic.computeRangeCodes("13A0103", "13A0101", "", "")
        val oversized = PartsLogic.computeRangeCodes("13A0000", "13A2001", "", "")

        assertEquals(null, descending.codes)
        assertTrue(descending.error.orEmpty().contains("higher"))
        assertEquals(null, oversized.codes)
        assertTrue(oversized.error.orEmpty().contains("max"))
    }

    @Test
    fun numberedSuffixRangeGeneratesEverySuffixForEveryBase() {
        val result = PartsLogic.computeRangeCodes("13E010206", "13E010207", "E1", "E3")

        assertEquals(
            listOf(
                "13E010206E1", "13E010206E2", "13E010206E3",
                "13E010207E1", "13E010207E2", "13E010207E3"
            ),
            result.codes
        )
        assertEquals(null, result.error)
    }

    @Test
    fun locationGroupingBreaksAtMissingBaseNumbers() {
        val locations = listOf("13E010206E1", "13E010208E1")
            .mapIndexed { index, value -> LocationItem(index.toString(), value, "range") }

        val groups = PartsLogic.autoGroupLocations(locations)

        assertEquals(2, groups.size)
        assertEquals("13E010206 (E1)", groups[0].first)
        assertEquals("13E010208 (E1)", groups[1].first)
    }

    @Test
    fun duplicateDetectionIsCaseInsensitiveAndLocationAware() {
        val parts = listOf(
            Part("1", "PN-1", "13A01"),
            Part("2", "pn-1", "13B01"),
            Part("3", "PN-1", "13a01")
        )

        val duplicates = PartsLogic.findDuplicates(parts, emptyList())

        assertEquals(1, duplicates.size)
        assertEquals(listOf("13A01", "13B01"), duplicates.single().locations)
    }

    @Test
    fun bulkModelParserSkipsMalformedLinesWithoutDroppingValidRows() {
        val result = PartsLogic.parseBulkModelLines(
            "PN100 Model One\ninvalid\nPN200, Model Two"
        )

        assertEquals(listOf("PN100" to "Model One", "PN200" to "Model Two"), result.rows)
        assertEquals(1, result.skipped)
    }

    @Test
    fun canonicalDuplicateKeysIgnoreCaseAndWhitespaceButPreservePunctuation() {
        assertEquals(PartsLogic.partKey(" pn - 1 "), PartsLogic.partKey("PN-1"))
        assertTrue(PartsLogic.partKey("PN-1") != PartsLogic.partKey("PN1"))
        assertEquals(PartsLogic.locationKey(" 13a 01 "), PartsLogic.locationKey("13A01"))
    }

    @Test
    fun assignmentDuplicateDetectionUsesCanonicalPartAndLocationKeys() {
        val parts = listOf(Part("1", "PN-1", "13A01"), Part("2", " pn-1 ", "13a 01"))
        assertTrue(PartsLogic.hasDuplicateAssignments(parts))
        assertTrue(PartsLogic.hasAssignment(parts, "Pn-1", "13A 01"))
        assertFalse(PartsLogic.hasAssignment(parts, "PN-1", "13A01", setOf("1", "2")))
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
