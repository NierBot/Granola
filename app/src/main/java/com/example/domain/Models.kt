package com.example.domain

enum class AppLanguage(val code: String) {
    EN("en"),
    FR("fr"),
    AR("ar");

    companion object {
        fun fromCode(code: String): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: EN
    }
}

enum class ComponentCategory(val key: String) {
    INGREDIENT("Ingredient"),
    PACKAGING("Packaging"),
    OTHER("Other");

    companion object {
        fun fromKey(key: String): ComponentCategory =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: OTHER
    }
}

enum class MeasurementUnit(val symbol: String) {
    GRAMS("g"),
    MILLILITERS("ml"),
    PIECES("pcs");

    companion object {
        fun fromSymbol(symbol: String): MeasurementUnit =
            entries.firstOrNull { it.symbol.equals(symbol, ignoreCase = true) } ?: PIECES
    }
}

enum class StockAdjustmentMode {
    PLUS_PACK,
    DELTA,
    SET_EXACT
}

enum class StockMovementReason(val code: String) {
    PURCHASE_PACK("PURCHASE_PACK"),
    MANUAL_ADJUST("MANUAL_ADJUST"),
    SET_EXACT("SET_EXACT"),
    ORDER_DEDUCT("ORDER_DEDUCT"),
    ORDER_RESTORE("ORDER_RESTORE"),
    INITIAL_SEED("INITIAL_SEED")
}

enum class OrderStatusStage {
    BAKING,
    PACKED,
    DELIVERED,
    PAID
}

enum class OrderFilter {
    ALL,
    IN_PROGRESS,
    BAKING,
    UNPAID,
    COMPLETED
}

enum class StockFilter {
    ALL,
    LOW_ALERTS,
    INGREDIENT,
    PACKAGING,
    OTHER
}

enum class LedgerPeriod {
    TODAY,
    DAYS_7,
    DAYS_30,
    ALL_TIME
}

data class ComponentItem(
    val id: Long,
    val name: String,
    val category: ComponentCategory,
    val unit: MeasurementUnit,
    val packSize: Int,
    val packPriceMillimes: Long,
    val quantityOnHand: Int,
    val manualAlertThreshold: Int?
) {
    val isLowStock: Boolean
        get() = manualAlertThreshold != null && quantityOnHand <= manualAlertThreshold

    val unitCostMadFormatted: String
        get() = FinanceCalculator.componentUnitCostMad(packPriceMillimes, packSize)
            .setScale(3, java.math.RoundingMode.HALF_UP)
            .toPlainString()
}

data class FormulaIngredientDetail(
    val component: ComponentItem,
    val quantityPerPack: Int
)

data class ProductFormula(
    val id: Long,
    val name: String,
    val sellPriceMillimes: Long,
    val overheadPerPackMillimes: Long,
    val ingredients: List<FormulaIngredientDetail>
) {
    val unitComponentCostMillimes: Long
        get() = ingredients.sumOf {
            FinanceCalculator.componentLineCostMillimes(
                quantityUsed = it.quantityPerPack,
                packPriceMillimes = it.component.packPriceMillimes,
                packSize = it.component.packSize
            )
        }

    val unitTotalCostMillimes: Long
        get() = unitComponentCostMillimes + overheadPerPackMillimes

    val limitingIngredient: FormulaIngredientDetail?
        get() = ingredients.minByOrNull {
            if (it.quantityPerPack <= 0) Int.MAX_VALUE else it.component.quantityOnHand.coerceAtLeast(0) / it.quantityPerPack
        }

    val maxBuildableNow: Int
        get() = FinanceCalculator.calculateMaxBuildable(
            ingredients.map { it.component.quantityOnHand to it.quantityPerPack }
        )
}

data class PromoPackProductQty(
    val product: ProductFormula,
    val quantity: Int
)

data class PromoPackBonusQty(
    val component: ComponentItem,
    val quantity: Int
)

data class PromoPackDetail(
    val id: Long,
    val title: String,
    val description: String,
    val promoPriceMillimes: Long,
    val regularValueOverrideMillimes: Long?,
    val products: List<PromoPackProductQty>,
    val bonusComponents: List<PromoPackBonusQty>
) {
    val computedRegularValueMillimes: Long
        get() = regularValueOverrideMillimes ?: products.sumOf { it.product.sellPriceMillimes * it.quantity }

    val totalCostMillimes: Long
        get() {
            val packsCost = products.sumOf { it.product.unitTotalCostMillimes * it.quantity }
            val bonusCost = bonusComponents.sumOf {
                FinanceCalculator.componentLineCostMillimes(
                    quantityUsed = it.quantity,
                    packPriceMillimes = it.component.packPriceMillimes,
                    packSize = it.component.packSize
                )
            }
            return packsCost + bonusCost
        }

    val savingsMillimes: Long
        get() = maxOf(0L, computedRegularValueMillimes - promoPriceMillimes)

    val savingsPercent: Int
        get() = if (computedRegularValueMillimes <= 0L) 0 else {
            ((savingsMillimes * 100.0) / computedRegularValueMillimes.toDouble()).toInt()
        }

    val netProfitMillimes: Long
        get() = promoPriceMillimes - totalCostMillimes

    /** Total component requirements for 1 promo pack, aggregated across included products & bonus items. */
    val aggregatedComponentRequirements: List<Pair<ComponentItem, Int>>
        get() {
            val map = linkedMapOf<Long, Pair<ComponentItem, Int>>()
            for (pq in products) {
                for (ing in pq.product.ingredients) {
                    val needed = ing.quantityPerPack * pq.quantity
                    val existing = map[ing.component.id]
                    map[ing.component.id] = if (existing == null) {
                        ing.component to needed
                    } else {
                        ing.component to (existing.second + needed)
                    }
                }
            }
            for (bc in bonusComponents) {
                val existing = map[bc.component.id]
                map[bc.component.id] = if (existing == null) {
                    bc.component to bc.quantity
                } else {
                    bc.component to (existing.second + bc.quantity)
                }
            }
            return map.values.toList()
        }

    val maxBuildable: Int
        get() = FinanceCalculator.calculateMaxBuildable(
            aggregatedComponentRequirements.map { (comp, req) -> comp.quantityOnHand to req }
        )
}

data class OrderLineItem(
    val id: Long = 0L,
    val productId: Long? = null,
    val promoId: Long? = null,
    val label: String,
    val quantity: Int,
    val unitSellSnapshotMillimes: Long,
    val unitCostSnapshotMillimes: Long
)

data class CustomerOrder(
    val id: Long,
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
    val stockDeducted: Boolean,
    val lineItems: List<OrderLineItem> = emptyList()
) {
    val financials: FinanceCalculator.OrderFinancials
        get() = FinanceCalculator.calculateOrderFinancials(
            subtotalMillimes = subtotalMillimes,
            packCostMillimes = packCostSnapshotMillimes,
            clientFeeMillimes = clientFeeMillimes,
            courierCostMillimes = courierCostMillimes,
            discountMillimes = discountMillimes
        )

    val isCompleted: Boolean
        get() = isDelivered && isPaid
}

enum class LedgerRowKind {
    ORDER,
    MANUAL_INCOME,
    MANUAL_EXPENSE
}

data class UnifiedLedgerRow(
    val uniqueKey: String,
    val sourceId: Long,
    val kind: LedgerRowKind,
    val title: String,
    val createdAtEpochMs: Long,
    val paid: Boolean,
    val revenueMillimes: Long,
    val costMillimes: Long
) {
    val netMillimes: Long get() = revenueMillimes - costMillimes
}

data class StockMovementRecord(
    val id: Long,
    val componentId: Long,
    val componentName: String,
    val unit: MeasurementUnit,
    val orderId: Long?,
    val deltaQty: Int,
    val balanceAfter: Int,
    val reason: StockMovementReason,
    val createdAtEpochMs: Long
)

sealed interface StockActionResult {
    data object Success : StockActionResult
    data class InsufficientStock(val shortages: List<StockShortage>) : StockActionResult
    data class Error(val message: String) : StockActionResult
}

data class StockShortage(
    val componentName: String,
    val unit: MeasurementUnit,
    val needed: Int,
    val available: Int
)

data class AppSettings(
    val language: AppLanguage = AppLanguage.EN,
    val isDarkTheme: Boolean = false,
    val sampleDataSeeded: Boolean = false,
    val sampleDataCleared: Boolean = false,
    val nextOrderNumber: Int = 105
)
