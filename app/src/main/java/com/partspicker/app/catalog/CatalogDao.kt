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

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAliases(aliases: List<PartAliasEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFitments(fitments: List<PartFitmentEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertInterchanges(interchanges: List<PartInterchangeEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPrices(prices: List<PartPriceEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMedia(media: List<PartMediaEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertProvenance(records: List<FieldProvenanceEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertJobs(jobs: List<EnrichmentJobEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertImportBatch(batch: ImportBatchEntity)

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
