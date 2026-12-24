package com.partspicker.app.catalog

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CatalogPartEntity::class,
        PartAliasEntity::class,
        PartInterchangeEntity::class,
        PartFitmentEntity::class,
        PartPriceEntity::class,
        PartMediaEntity::class,
        FieldProvenanceEntity::class,
        EnrichmentJobEntity::class,
        ImportBatchEntity::class,
        ImportRowIssueEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class PartsCatalogDatabase : RoomDatabase() {
    abstract fun catalogDao(): CatalogDao

    companion object {
        @Volatile private var instance: PartsCatalogDatabase? = null

        fun getInstance(context: Context): PartsCatalogDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PartsCatalogDatabase::class.java,
                    "parts_catalog.db"
                ).build().also { instance = it }
            }
    }
}
