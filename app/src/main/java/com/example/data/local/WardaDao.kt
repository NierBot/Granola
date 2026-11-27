package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WardaDao {
    // Settings
    @Query("SELECT * FROM app_settings WHERE id = 1")
    fun observeSettings(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1")
    suspend fun getSettings(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: AppSettingsEntity)

    // Components
    @Query("SELECT * FROM components ORDER BY createdAtEpochMs ASC, id ASC")
    fun observeComponents(): Flow<List<ComponentEntity>>

    @Query("SELECT * FROM components ORDER BY createdAtEpochMs ASC, id ASC")
    suspend fun getAllComponents(): List<ComponentEntity>

    @Query("SELECT * FROM components WHERE id = :id")
    suspend fun getComponentById(id: Long): ComponentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertComponent(component: ComponentEntity): Long

    @Update
    suspend fun updateComponent(component: ComponentEntity)

    @Query("DELETE FROM components WHERE id = :id")
    suspend fun deleteComponentById(id: Long)

    // Products & Formulas
    @Query("SELECT * FROM products ORDER BY id ASC")
    fun observeProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products ORDER BY id ASC")
    suspend fun getAllProducts(): List<ProductEntity>

    @Query("SELECT * FROM formula_ingredients")
    fun observeFormulaIngredients(): Flow<List<FormulaIngredientEntity>>

    @Query("SELECT * FROM formula_ingredients WHERE productId = :productId")
    suspend fun getFormulaIngredientsForProduct(productId: Long): List<FormulaIngredientEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProduct(product: ProductEntity): Long

    @Update
    suspend fun updateProduct(product: ProductEntity)

    @Query("DELETE FROM products WHERE id = :id")
    suspend fun deleteProductById(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFormulaIngredients(items: List<FormulaIngredientEntity>)

    @Query("DELETE FROM formula_ingredients WHERE productId = :productId")
    suspend fun clearFormulaIngredients(productId: Long)

    // Promo Packs
    @Query("SELECT * FROM promo_packs ORDER BY id ASC")
    fun observePromoPacks(): Flow<List<PromoPackEntity>>

    @Query("SELECT * FROM promo_pack_products")
    fun observePromoPackProducts(): Flow<List<PromoPackProductEntity>>

    @Query("SELECT * FROM promo_pack_bonus_components")
    fun observePromoPackBonusComponents(): Flow<List<PromoPackBonusComponentEntity>>

    @Query("SELECT * FROM promo_pack_products WHERE promoId = :promoId")
    suspend fun getPromoPackProducts(promoId: Long): List<PromoPackProductEntity>

    @Query("SELECT * FROM promo_pack_bonus_components WHERE promoId = :promoId")
    suspend fun getPromoPackBonusComponents(promoId: Long): List<PromoPackBonusComponentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPromoPack(promo: PromoPackEntity): Long

    @Update
    suspend fun updatePromoPack(promo: PromoPackEntity)

    @Query("DELETE FROM promo_packs WHERE id = :id")
    suspend fun deletePromoPackById(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPromoPackProducts(items: List<PromoPackProductEntity>)

    @Query("DELETE FROM promo_pack_products WHERE promoId = :promoId")
    suspend fun clearPromoPackProducts(promoId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPromoPackBonusComponents(items: List<PromoPackBonusComponentEntity>)

    @Query("DELETE FROM promo_pack_bonus_components WHERE promoId = :promoId")
    suspend fun clearPromoPackBonusComponents(promoId: Long)

    // Orders & Line Items
    @Transaction
    @Query("SELECT * FROM orders ORDER BY createdAtEpochMs DESC, id DESC")
    fun observeOrdersWithLineItems(): Flow<List<OrderWithLineItems>>

    @Transaction
    @Query("SELECT * FROM orders WHERE id = :orderId")
    suspend fun getOrderWithLineItems(orderId: Long): OrderWithLineItems?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrder(order: OrderEntity): Long

    @Update
    suspend fun updateOrder(order: OrderEntity)

    @Query("DELETE FROM orders WHERE id = :orderId")
    suspend fun deleteOrderById(orderId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrderLineItems(items: List<OrderLineItemEntity>)

    @Query("DELETE FROM order_line_items WHERE orderId = :orderId")
    suspend fun clearOrderLineItems(orderId: Long)

    // Stock Movements
    @Query("SELECT * FROM stock_movements ORDER BY createdAtEpochMs DESC, id DESC LIMIT 100")
    fun observeStockMovements(): Flow<List<StockMovementEntity>>

    @Query("SELECT * FROM stock_movements WHERE orderId = :orderId")
    suspend fun getMovementsForOrder(orderId: Long): List<StockMovementEntity>

    @Insert
    suspend fun insertStockMovement(movement: StockMovementEntity)

    @Insert
    suspend fun insertStockMovements(movements: List<StockMovementEntity>)

    // Manual Ledger Entries
    @Query("SELECT * FROM ledger_entries ORDER BY createdAtEpochMs DESC, id DESC")
    fun observeManualLedgerEntries(): Flow<List<LedgerEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLedgerEntry(entry: LedgerEntryEntity): Long

    @Query("DELETE FROM ledger_entries WHERE id = :id")
    suspend fun deleteLedgerEntryById(id: Long)

    // Clear all user/sample data tables
    @Query("DELETE FROM order_line_items")
    suspend fun deleteAllOrderLineItems()

    @Query("DELETE FROM orders")
    suspend fun deleteAllOrders()

    @Query("DELETE FROM stock_movements")
    suspend fun deleteAllStockMovements()

    @Query("DELETE FROM ledger_entries")
    suspend fun deleteAllLedgerEntries()

    @Query("DELETE FROM promo_pack_products")
    suspend fun deleteAllPromoPackProducts()

    @Query("DELETE FROM promo_pack_bonus_components")
    suspend fun deleteAllPromoPackBonusComponents()

    @Query("DELETE FROM promo_packs")
    suspend fun deleteAllPromoPacks()

    @Query("DELETE FROM formula_ingredients")
    suspend fun deleteAllFormulaIngredients()

    @Query("DELETE FROM products")
    suspend fun deleteAllProducts()

    @Query("DELETE FROM components")
    suspend fun deleteAllComponents()
}
