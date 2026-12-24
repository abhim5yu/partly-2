package com.partspicker.app

import com.partspicker.app.catalog.PartNumberNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PartNumberNormalizerTest {
    @Test fun trimsAndNormalizesCaseAndWhitespace() {
        assertEquals("86511-A0000", PartNumberNormalizer.canonicalize(" 86511-a0000 "))
        assertEquals("86511-A0000", PartNumberNormalizer.canonicalize("86511 -A0000").replace(" ", ""))
    }

    @Test fun retainsPunctuationThatMayBeMeaningful() {
        assertTrue(
            PartNumberNormalizer.canonicalize("86511-A0000") !=
                PartNumberNormalizer.canonicalize("86511A0000")
        )
    }

    @Test fun rejectsUrlsAndControlCharacters() {
        assertFalse(PartNumberNormalizer.isPlausible("https://example.com/part"))
        assertFalse(PartNumberNormalizer.isPlausible("PN\n123"))
    }

    @Test fun acceptsManufacturerStylePartNumbers() {
        assertTrue(PartNumberNormalizer.isPlausible("86511-A0000"))
        assertTrue(PartNumberNormalizer.isPlausible("ABC_123.4"))
    }
}
