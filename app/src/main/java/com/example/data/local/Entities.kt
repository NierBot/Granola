package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "components")
data class ComponentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val category: String,
    val unit: String,
    val packSize: Int,
    val packPriceMillimes: Long,
    val quantityOnHand: Int,
    val manualAlertThreshold: Int? = null,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val sellPriceMillimes: Long,
    val overheadPerPackMillimes: Long,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "formula_ingredients",
    primaryKeys = ["productId", "componentId"],
    foreignKeys = [
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ComponentEntity::class,
            parentColumns = ["id"],
            childColumns = ["componentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("componentId")]
)
data class FormulaIngredientEntity(
    val productId: Long,
    val componentId: Long,
    val quantityPerPack: Int
)

@Entity(tableName = "promo_packs")
data class PromoPackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val description: String,
    val promoPriceMillimes: Long,
    val regularValueOverrideMillimes: Long? = null,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "promo_pack_products",
    primaryKeys = ["promoId", "productId"],
    foreignKeys = [
        ForeignKey(
            entity = PromoPackEntity::class,
            parentColumns = ["id"],
            childColumns = ["promoId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("productId")]
)
data class PromoPackProductEntity(
    val promoId: Long,
    val productId: Long,
    val quantity: Int
)

@Entity(
    tableName = "promo_pack_bonus_components",
    primaryKeys = ["promoId", "componentId"],
    foreignKeys = [
        ForeignKey(
            entity = PromoPackEntity::class,
            parentColumns = ["id"],
            childColumns = ["promoId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ComponentEntity::class,
            parentColumns = ["id"],
            childColumns = ["componentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("componentId")]
)
data class PromoPackBonusComponentEntity(
    val promoId: Long,
    val componentId: Long,
    val quantity: Int
)

@Entity(tableName = "orders")
data class OrderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val orderCode: String,
    val createdAtEpochMs: Long,
    val customerName: String,
    val instagramHandle: String,
    val phone: String,
    val cityAddress: String,
    val itemsSummary: String,
    val notes: String,
    val subtotalMillimes: Long,
    val packCostSnapshotMillimes: Long,
    val clientFeeMillimes: Long,
    val courierCostMillimes: Long,
    val discountMillimes: Long,
    val isBaking: Boolean,
    val isPacked: Boolean,
    val isDelivered: Boolean,
    val isPaid: Boolean,
    val stockDeducted: Boolean
)

@Entity(
    tableName = "order_line_items",
    foreignKeys = [
        ForeignKey(
            entity = OrderEntity::class,
            parentColumns = ["id"],
            childColumns = ["orderId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("orderId")]
)
data class OrderLineItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val orderId: Long,
    val productId: Long? = null,
    val promoId: Long? = null,
    val label: String,
    val quantity: Int,
    val unitSellSnapshotMillimes: Long,
    val unitCostSnapshotMillimes: Long
)

@Entity(
    tableName = "stock_movements",
    foreignKeys = [
        ForeignKey(
            entity = ComponentEntity::class,
            parentColumns = ["id"],
            childColumns = ["componentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("componentId"), Index("orderId")]
)
data class StockMovementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val componentId: Long,
    val componentNameSnapshot: String,
    val unitSnapshot: String,
    val orderId: Long? = null,
    val deltaQty: Int,
    val balanceAfter: Int,
    val reason: String,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "ledger_entries")
data class LedgerEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val kind: String, // MANUAL_INCOME or MANUAL_EXPENSE
    val title: String,
    val revenueMillimes: Long,
    val costMillimes: Long,
    val paid: Boolean = true,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val languageCode: String = "en",
    val isDarkTheme: Boolean = false,
    val sampleDataSeeded: Boolean = false,
    val sampleDataCleared: Boolean = false,
    val nextOrderNumber: Int = 105
)

data class OrderWithLineItems(
    @Embedded val order: OrderEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "orderId"
    )
    val lineItems: List<OrderLineItemEntity>
)
