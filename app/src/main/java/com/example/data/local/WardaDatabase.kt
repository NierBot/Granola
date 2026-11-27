package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ComponentEntity::class,
        ProductEntity::class,
        FormulaIngredientEntity::class,
        PromoPackEntity::class,
        PromoPackProductEntity::class,
        PromoPackBonusComponentEntity::class,
        OrderEntity::class,
        OrderLineItemEntity::class,
        StockMovementEntity::class,
        LedgerEntryEntity::class,
        AppSettingsEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class WardaDatabase : RoomDatabase() {
    abstract fun wardaDao(): WardaDao

    companion object {
        @Volatile
        private var INSTANCE: WardaDatabase? = null

        fun getInstance(context: Context): WardaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WardaDatabase::class.java,
                    "warda_crunshy.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
