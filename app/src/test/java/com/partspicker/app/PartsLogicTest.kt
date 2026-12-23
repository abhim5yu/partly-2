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
