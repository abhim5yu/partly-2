package com.partspicker.app.catalog

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface CatalogDao {
    @Query("SELECT * FROM parts WHERE canonicalPartNumber = :canonical LIMIT 1")
    suspend fun findPart(canonical: String): CatalogPartEntity?

    @Query("SELECT * FROM parts WHERE canonicalPartNumber LIKE :prefix || '%' ORDER BY canonicalPartNumber LIMIT :limit")
    suspend fun searchParts(prefix: String, limit: Int = 50): List<CatalogPartEntity>

    @Query("SELECT * FROM parts WHERE id = :partId LIMIT 1")
    suspend fun getPart(partId: String): CatalogPartEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPart(part: CatalogPartEntity)

    @Query("""
        UPDATE parts SET
            name = CASE WHEN name IS NULL OR name = '' THEN :name ELSE name END,
            brand = CASE WHEN brand IS NULL OR brand = '' THEN :brand ELSE brand END,
            manufacturerCode = CASE WHEN manufacturerCode IS NULL OR manufacturerCode = '' THEN :manufacturerCode ELSE manufacturerCode END,
            updatedAt = :updatedAt
        WHERE id = :partId
    """)
    suspend fun fillMissingPartDetails(
        partId: String,
        name: String?,
        brand: String?,
        manufacturerCode: String?,
        updatedAt: Long
    )

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAliases(aliases: List<PartAliasEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFitments(fitments: List<PartFitmentEntity>)

    @Query("SELECT EXISTS(SELECT 1 FROM part_fitments WHERE partId = :partId AND make = :make AND model = :model AND yearFrom IS :yearFrom AND yearTo IS :yearTo AND chassis IS :chassis AND trim IS :trim)")
    suspend fun fitmentExists(partId: String, make: String, model: String, yearFrom: Int?, yearTo: Int?, chassis: String?, trim: String?): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertInterchanges(interchanges: List<PartInterchangeEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPrices(prices: List<PartPriceEntity>)

    @Query("SELECT EXISTS(SELECT 1 FROM part_prices WHERE partId = :partId AND amountMinor = :amountMinor AND currency = :currency AND source = :source)")
    suspend fun priceExists(partId: String, amountMinor: Long, currency: String, source: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMedia(media: List<PartMediaEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertProvenance(records: List<FieldProvenanceEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertJobs(jobs: List<EnrichmentJobEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertImportBatch(batch: ImportBatchEntity)

    @Query("""
        UPDATE import_batches SET status = :status, totalRows = :totalRows,
            importedRows = :importedRows, skippedRows = :skippedRows, completedAt = :completedAt
        WHERE id = :batchId
    """)
    suspend fun finishImportBatch(
        batchId: String,
        status: String,
        totalRows: Int,
        importedRows: Int,
        skippedRows: Int,
        completedAt: Long
    )

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertImportIssues(issues: List<ImportRowIssueEntity>)

    @Query("SELECT * FROM part_fitments WHERE partId = :partId ORDER BY make, model, yearFrom")
    suspend fun fitmentsFor(partId: String): List<PartFitmentEntity>

    @Query("SELECT * FROM part_prices WHERE partId = :partId ORDER BY observedAt DESC")
    suspend fun pricesFor(partId: String): List<PartPriceEntity>

    @Transaction
    suspend fun insertPartWithAliases(part: CatalogPartEntity, aliases: List<PartAliasEntity>) {
        insertPart(part)
        if (aliases.isNotEmpty()) insertAliases(aliases)
    }
}
