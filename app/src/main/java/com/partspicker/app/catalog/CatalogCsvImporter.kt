package com.partspicker.app.catalog

import androidx.room.withTransaction
import java.io.BufferedReader
import java.io.StringReader
import java.math.BigDecimal
import java.util.UUID

data class CatalogCsvRow(
    val rowNumber: Int,
    val partNumber: String,
    val name: String?,
    val brand: String?,
    val manufacturerCode: String?,
    val make: String?,
    val model: String?,
    val yearFrom: Int?,
    val yearTo: Int?,
    val chassis: String?,
    val trim: String?,
    val priceMinor: Long?,
    val currency: String,
    val sourceUrl: String?,
    val raw: String
)

data class CatalogCsvIssue(val rowNumber: Int, val raw: String, val code: String, val message: String)

data class CatalogCsvParseResult(
    val rows: List<CatalogCsvRow>,
    val issues: List<CatalogCsvIssue>,
    val headers: List<String>
)

/**
 * CSV import contract:
 * Required column: part_number (also accepts part number, partnumber, or oem number).
 * Optional columns: name, brand, manufacturer_code, make, model, year_from, year_to,
 * chassis, trim, price, currency.
 *
 * Existing non-empty catalog values are never overwritten by imports.
 */
object CatalogCsvParser {
    private val headerAliases = mapOf(
        "partnumber" to "part_number",
        "partno" to "part_number",
        "oemnumber" to "part_number",
        "oempartnumber" to "part_number",
        "part_number" to "part_number",
        "partname" to "name",
        "part_name" to "name",
        "manufacturer" to "brand",
        "manufacturer" to "brand",
        "manufacturername" to "brand",
        "manufacturer_code" to "manufacturer_code",
        "yearfrom" to "year_from",
        "yearto" to "year_to",
        "sourceurl" to "source_url",
        "source_url" to "source_url"
    )

    fun parse(csv: String): CatalogCsvParseResult {
        val records = parseRecords(BufferedReader(StringReader(csv)))
        if (records.isEmpty()) return CatalogCsvParseResult(emptyList(), emptyList(), emptyList())

        val headers = records.first().cells.map { normalizeHeader(it) }
        val partIndex = headers.indexOf("part_number")
        require(partIndex >= 0) { "CSV must contain a part_number column." }

        fun value(cells: List<String>, key: String): String? {
            val index = headers.indexOf(key)
            return cells.getOrNull(index)?.trim()?.takeIf { it.isNotEmpty() }
        }

        val rows = mutableListOf<CatalogCsvRow>()
        val issues = mutableListOf<CatalogCsvIssue>()
        records.drop(1).forEachIndexed { index, record ->
            val raw = record.cells.joinToString(",")
            val pn = value(record.cells, "part_number")
            if (record.cells.all { it.isBlank() }) return@forEachIndexed
            if (pn == null) {
                issues += CatalogCsvIssue(record.rowNumber, raw, "MISSING_PART_NUMBER", "Part number is blank.")
                return@forEachIndexed
            }
            if (!PartNumberNormalizer.isPlausible(pn)) {
                issues += CatalogCsvIssue(record.rowNumber, raw, "INVALID_PART_NUMBER", "Part number contains unsupported characters.")
                return@forEachIndexed
            }

            fun year(key: String): Int? {
                val text = value(record.cells, key) ?: return null
                return text.toIntOrNull()?.takeIf { it in 1900..2200 }
            }
            val from = year("year_from")
            val to = year("year_to")
            if (from != null && to != null && to < from) {
                issues += CatalogCsvIssue(record.rowNumber, raw, "INVALID_YEAR_RANGE", "year_to must be greater than or equal to year_from.")
                return@forEachIndexed
            }

            val priceText = value(record.cells, "price")
            val priceMinor = if (priceText == null) null else {
                val parsed = priceText.replace(",", "").removePrefix("₹").trim().toBigDecimalOrNull()
                if (parsed == null || parsed <= BigDecimal.ZERO) {
                    issues += CatalogCsvIssue(record.rowNumber, raw, "INVALID_PRICE", "Price must be a positive decimal amount.")
                    return@forEachIndexed
                }
                try {
                    parsed.movePointRight(2).setScale(0, java.math.RoundingMode.UNNECESSARY).longValueExact()
                } catch (_: Exception) {
                    issues += CatalogCsvIssue(record.rowNumber, raw, "INVALID_PRICE", "Price supports up to two decimal places.")
                    return@forEachIndexed
                }
            }

            val make = value(record.cells, "make")
            val model = value(record.cells, "model")
            if ((make == null) != (model == null)) {
                issues += CatalogCsvIssue(record.rowNumber, raw, "INCOMPLETE_FITMENT", "Provide both make and model, or leave both blank.")
                return@forEachIndexed
            }

            rows += CatalogCsvRow(
                rowNumber = record.rowNumber,
                partNumber = pn,
                name = value(record.cells, "name"),
                brand = value(record.cells, "brand"),
                manufacturerCode = value(record.cells, "manufacturer_code"),
                make = make,
                model = model,
                yearFrom = from,
                yearTo = to,
                chassis = value(record.cells, "chassis"),
                trim = value(record.cells, "trim"),
                priceMinor = priceMinor,
                currency = (value(record.cells, "currency") ?: "INR").uppercase(),
                sourceUrl = value(record.cells, "source_url"),
                raw = raw
            )
        }
        return CatalogCsvParseResult(rows, issues, headers)
    }

    private data class CsvRecord(val rowNumber: Int, val cells: List<String>)

    private fun normalizeHeader(value: String): String {
        val cleaned = value.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
        return headerAliases[cleaned.replace("_", "")] ?: headerAliases[cleaned] ?: cleaned
    }

    /** RFC-4180 style parser supporting escaped quotes and quoted newlines. */
    private fun parseRecords(reader: BufferedReader): List<CsvRecord> {
        val result = mutableListOf<CsvRecord>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var rowNumber = 1
        var recordStart = 1
        while (true) {
            val code = reader.read()
            if (code == -1) break
            val ch = code.toChar()
            when {
                quoted && ch == '"' -> {
                    reader.mark(1)
                    if (reader.read() == '"'.code) cell.append('"')
                    else {
                        quoted = false
                        reader.reset()
                    }
                }
                !quoted && ch == '"' && cell.isEmpty() -> quoted = true
                !quoted && ch == ',' -> {
                    row += cell.toString()
                    cell.clear()
                }
                !quoted && (ch == '\n' || ch == '\r') -> {
                    if (ch == '\r') {
                        reader.mark(1)
                        if (reader.read() != '\n'.code) reader.reset()
                    }
                    row += cell.toString()
                    result += CsvRecord(recordStart, row)
                    row = mutableListOf()
                    cell.clear()
                    rowNumber++
                    recordStart = rowNumber
                }
                else -> {
                    cell.append(ch)
                    if (ch == '\n') rowNumber++
                }
            }
        }
        require(!quoted) { "CSV contains an unterminated quoted field." }
        if (cell.isNotEmpty() || row.isNotEmpty()) {
            row += cell.toString()
            result += CsvRecord(recordStart, row)
        }
        return result
    }
}

/** Executes a parsed CSV import atomically and keeps row-level failures for review. */
class CatalogCsvImporter(private val database: PartsCatalogDatabase) {
    suspend fun import(
        csv: String,
        sourceName: String = "CSV",
        fileName: String = "catalog.csv"
    ): CatalogImportSummary {
        val parsed = CatalogCsvParser.parse(csv)
        val dao = database.catalogDao()
        val batchId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        var imported = 0
        var skipped = parsed.issues.size

        database.withTransaction {
            dao.insertImportBatch(
                ImportBatchEntity(
                    id = batchId,
                    sourceName = sourceName,
                    fileName = fileName,
                    status = "PROCESSING",
                    totalRows = parsed.rows.size + parsed.issues.size,
                    createdAt = now
                )
            )

            parsed.rows.forEach { row ->
                val canonical = PartNumberNormalizer.canonicalize(row.partNumber)
                val existing = dao.findPart(canonical)
                val part = if (existing == null) {
                    CatalogPartEntity(
                        id = UUID.randomUUID().toString(),
                        rawPartNumber = row.partNumber,
                        canonicalPartNumber = canonical,
                        name = row.name,
                        brand = row.brand,
                        manufacturerCode = row.manufacturerCode,
                        createdAt = now,
                        updatedAt = now
                    ).also { dao.insertPart(it) }
                } else {
                    dao.fillMissingPartDetails(
                        existing.id, row.name, row.brand, row.manufacturerCode, now
                    )
                    existing.copy(
                        name = existing.name ?: row.name,
                        brand = existing.brand ?: row.brand,
                        manufacturerCode = existing.manufacturerCode ?: row.manufacturerCode,
                        updatedAt = now
                    )
                }

                val make = row.make
                val model = row.model
                if (make != null && model != null && !dao.fitmentExists(
                        part.id, make, model, row.yearFrom, row.yearTo, row.chassis, row.trim
                    )) {
                    dao.insertFitments(
                        listOf(
                            PartFitmentEntity(
                                id = UUID.randomUUID().toString(),
                                partId = part.id,
                                make = make,
                                model = model,
                                yearFrom = row.yearFrom,
                                yearTo = row.yearTo,
                                chassis = row.chassis,
                                trim = row.trim,
                                fitmentStatus = "UNVERIFIED",
                                source = row.sourceUrl ?: sourceName
                            )
                        )
                    )
                }
                row.priceMinor?.let { amount ->
                    val priceSource = row.sourceUrl ?: sourceName
                    if (!dao.priceExists(part.id, amount, row.currency, priceSource)) {
                        dao.insertPrices(
                            listOf(
                                PartPriceEntity(
                                    id = UUID.randomUUID().toString(),
                                    partId = part.id,
                                    amountMinor = amount,
                                    currency = row.currency,
                                    priceType = "IMPORTED",
                                    source = priceSource,
                                    observedAt = now
                                )
                            )
                        )
                    }
                }
                dao.insertProvenance(
                    listOf(
                        FieldProvenanceEntity(
                            id = UUID.randomUUID().toString(),
                            partId = part.id,
                            fieldName = "part_number",
                            sourceType = "CSV_IMPORT",
                            sourceReference = row.sourceUrl ?: fileName,
                            confidence = 1f,
                            verified = false,
                            capturedAt = now
                        )
                    )
                )
                imported++
            }

            val issues = parsed.issues.map {
                ImportRowIssueEntity(
                    id = UUID.randomUUID().toString(),
                    batchId = batchId,
                    rowNumber = it.rowNumber,
                    rawRow = it.raw,
                    issueCode = it.code,
                    message = it.message,
                    createdAt = now
                )
            }
            if (issues.isNotEmpty()) dao.insertImportIssues(issues)
            dao.finishImportBatch(
                batchId = batchId,
                status = if (skipped == 0) "COMPLETED" else "COMPLETED_WITH_ISSUES",
                totalRows = parsed.rows.size + parsed.issues.size,
                importedRows = imported,
                skippedRows = skipped,
                completedAt = System.currentTimeMillis()
            )
        }

        return CatalogImportSummary(
            batchId = batchId,
            importedRows = imported,
            skippedRows = skipped,
            issues = parsed.issues
        )
    }
}

data class CatalogImportSummary(
    val batchId: String,
    val importedRows: Int,
    val skippedRows: Int,
    val issues: List<CatalogCsvIssue>
)
