package com.partspicker.app.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogCsvParserTest {
    @Test
    fun parsesAliasesAndOptionalFields() {
        val result = CatalogCsvParser.parse(
            "Part Number,Part Name,Manufacturer,Make,Model,Year From,Year To,Price\n" +
                "86511-CC000,Front bumper,Hyundai,Kia,Sonet,2020,2024,1250.50\n"
        )
        assertEquals(1, result.rows.size)
        val row = result.rows.single()
        assertEquals("86511-CC000", row.partNumber)
        assertEquals("Front bumper", row.name)
        assertEquals("Hyundai", row.brand)
        assertEquals("Kia", row.make)
        assertEquals("Sonet", row.model)
        assertEquals(125050L, row.priceMinor)
        assertTrue(result.issues.isEmpty())
    }

    @Test
    fun supportsQuotedCommasQuotesAndNewlines() {
        val result = CatalogCsvParser.parse(
            "part_number,name,brand\n" +
                "ABC-1,\"Bumper, front\",\"Brand \"\"A\"\"\"\n" +
                "ABC-2,\"Multi\nline name\",Brand\n"
        )
        assertEquals(2, result.rows.size)
        assertEquals("Bumper, front", result.rows[0].name)
        assertEquals("Brand \"A\"", result.rows[0].brand)
        assertEquals("Multi\nline name", result.rows[1].name)
    }

    @Test
    fun reportsInvalidRowsWithoutDiscardingValidRows() {
        val result = CatalogCsvParser.parse(
            "part_number,year_from,year_to\n" +
                "GOOD-1,2020,2024\n" +
                ",2020,2024\n" +
                "BAD-1,2025,2020\n"
        )
        assertEquals(1, result.rows.size)
        assertEquals(2, result.issues.size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun requiresPartNumberColumn() {
        CatalogCsvParser.parse("name,brand\nBumper,Brand\n")
    }

    @Test
    fun preservesPunctuationInCanonicalPartNumber() {
        assertEquals("86511-CC000", PartNumberNormalizer.canonicalize(" 86511-CC000 "))
    }
}
