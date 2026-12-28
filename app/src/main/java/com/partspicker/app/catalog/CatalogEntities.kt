package com.partspicker.app.catalog

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "parts",
    indices = [Index(value = ["canonicalPartNumber"], unique = true), Index("brand")]
)
data class CatalogPartEntity(
    @PrimaryKey val id: String,
    val rawPartNumber: String,
    val canonicalPartNumber: String,
    val name: String? = null,
    val brand: String? = null,
    val manufacturerCode: String? = null,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "part_aliases",
    foreignKeys = [ForeignKey(
        entity = CatalogPartEntity::class,
        parentColumns = ["id"],
        childColumns = ["partId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("partId"), Index(value = ["normalizedAlias"], unique = true)]
)
data class PartAliasEntity(
    @PrimaryKey val id: String,
    val partId: String,
    val rawAlias: String,
    val normalizedAlias: String,
    val aliasType: String,
    val source: String? = null
)

@Entity(
    tableName = "part_interchanges",
    foreignKeys = [
        ForeignKey(entity = CatalogPartEntity::class, parentColumns = ["id"], childColumns = ["fromPartId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = CatalogPartEntity::class, parentColumns = ["id"], childColumns = ["toPartId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("fromPartId"), Index("toPartId"), Index(value = ["fromPartId", "toPartId", "relationType"], unique = true)]
)
data class PartInterchangeEntity(
    @PrimaryKey val id: String,
    val fromPartId: String,
    val toPartId: String,
    /** Use explicit values such as SUPERSESSION or INTERCHANGEABLE; never infer equivalence from formatting. */
    val relationType: String,
    val source: String,
    val confidence: Float? = null,
    val verified: Boolean = false
)

@Entity(
    tableName = "part_fitments",
    foreignKeys = [ForeignKey(entity = CatalogPartEntity::class, parentColumns = ["id"], childColumns = ["partId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("partId"), Index("make"), Index("model"), Index("chassis")]
)
data class PartFitmentEntity(
    @PrimaryKey val id: String,
    val partId: String,
    val make: String,
    val model: String,
    val yearFrom: Int? = null,
    val yearTo: Int? = null,
    val chassis: String? = null,
    val trim: String? = null,
    val engine: String? = null,
    val fitmentStatus: String = "UNVERIFIED",
    val source: String? = null,
    val notes: String? = null
)

@Entity(
    tableName = "part_prices",
    foreignKeys = [ForeignKey(entity = CatalogPartEntity::class, parentColumns = ["id"], childColumns = ["partId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("partId"), Index("observedAt")]
)
data class PartPriceEntity(
    @PrimaryKey val id: String,
    val partId: String,
    /** Integer minor units: paise for INR. */
    val amountMinor: Long,
    val currency: String = "INR",
    val priceType: String = "LIST",
    val source: String,
    val observedAt: Long
)

@Entity(
    tableName = "part_media",
    foreignKeys = [ForeignKey(entity = CatalogPartEntity::class, parentColumns = ["id"], childColumns = ["partId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("partId"), Index(value = ["sha256"], unique = true)]
)
data class PartMediaEntity(
    @PrimaryKey val id: String,
    val partId: String,
    val localUri: String,
    val sha256: String,
    val mimeType: String? = null,
    val source: String? = null,
    val createdAt: Long
)

@Entity(
    tableName = "field_provenance",
    foreignKeys = [ForeignKey(entity = CatalogPartEntity::class, parentColumns = ["id"], childColumns = ["partId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("partId"), Index(value = ["partId", "fieldName"])]
)
data class FieldProvenanceEntity(
    @PrimaryKey val id: String,
    val partId: String,
    val fieldName: String,
    val sourceType: String,
    val sourceReference: String? = null,
    val confidence: Float? = null,
    val verified: Boolean = false,
    val capturedAt: Long
)

@Entity(
    tableName = "enrichment_jobs",
    foreignKeys = [ForeignKey(entity = CatalogPartEntity::class, parentColumns = ["id"], childColumns = ["partId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("partId"), Index(value = ["status", "nextRunAt"]), Index(value = ["partId", "fieldName", "tier"], unique = true)]
)
data class EnrichmentJobEntity(
    @PrimaryKey val id: String,
    val partId: String,
    val fieldName: String,
    val tier: String,
    val status: String = "PENDING",
    val attempts: Int = 0,
    val nextRunAt: Long = 0L,
    val lastError: String? = null,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "import_batches", indices = [Index("status"), Index("createdAt")])
data class ImportBatchEntity(
    @PrimaryKey val id: String,
    val sourceName: String,
    val fileName: String,
    val status: String = "PENDING",
    val totalRows: Int = 0,
    val importedRows: Int = 0,
    val skippedRows: Int = 0,
    val createdAt: Long,
    val completedAt: Long? = null
)

@Entity(
    tableName = "import_row_issues",
    foreignKeys = [ForeignKey(entity = ImportBatchEntity::class, parentColumns = ["id"], childColumns = ["batchId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("batchId"), Index(value = ["batchId", "rowNumber"])]
)
data class ImportRowIssueEntity(
    @PrimaryKey val id: String,
    val batchId: String,
    val rowNumber: Int,
    val rawRow: String,
    val issueCode: String,
    val message: String,
    val createdAt: Long
)
