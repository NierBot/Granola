package com.example.data

import androidx.room.withTransaction
import com.example.data.local.AppSettingsEntity
import com.example.data.local.ComponentEntity
import com.example.data.local.FormulaIngredientEntity
import com.example.data.local.LedgerEntryEntity
import com.example.data.local.OrderEntity
import com.example.data.local.OrderLineItemEntity
import com.example.data.local.ProductEntity
import com.example.data.local.PromoPackBonusComponentEntity
import com.example.data.local.PromoPackEntity
import com.example.data.local.PromoPackProductEntity
import com.example.data.local.StockMovementEntity
import com.example.data.local.WardaDatabase
import com.example.domain.AppLanguage
import com.example.domain.AppSettings
import com.example.domain.ComponentCategory
import com.example.domain.ComponentItem
import com.example.domain.CustomerOrder
import com.example.domain.FinanceCalculator
import com.example.domain.FormulaIngredientDetail
import com.example.domain.LedgerRowKind
import com.example.domain.MeasurementUnit
import com.example.domain.OrderLineItem
import com.example.domain.OrderStatusStage
import com.example.domain.ProductFormula
import com.example.domain.PromoPackBonusQty
import com.example.domain.PromoPackDetail
import com.example.domain.PromoPackProductQty
import com.example.domain.StockActionResult
import com.example.domain.StockAdjustmentMode
import com.example.domain.StockMovementReason
import com.example.domain.StockMovementRecord
import com.example.domain.StockShortage
import com.example.domain.UnifiedLedgerRow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class WardaRepository(private val db: WardaDatabase) {
    private val dao = db.wardaDao()

    val settingsFlow: Flow<AppSettings> = dao.observeSettings().map { entity ->
        if (entity == null) {
            AppSettings()
        } else {
            AppSettings(
                language = AppLanguage.fromCode(entity.languageCode),
                isDarkTheme = entity.isDarkTheme,
                sampleDataSeeded = entity.sampleDataSeeded,
                sampleDataCleared = entity.sampleDataCleared,
                nextOrderNumber = entity.nextOrderNumber
            )
        }
    }

    val componentsFlow: Flow<List<ComponentItem>> = dao.observeComponents().map { list ->
        list.map { it.toDomain() }
    }

    val productsFlow: Flow<List<ProductFormula>> = combine(
        dao.observeProducts(),
        dao.observeFormulaIngredients(),
        componentsFlow
    ) { products, formulaRows, components ->
        val compById = components.associateBy { it.id }
        val ingByProduct = formulaRows.groupBy { it.productId }
        products.map { p ->
            val details = ingByProduct[p.id].orEmpty().mapNotNull { row ->
                val comp = compById[row.componentId] ?: return@mapNotNull null
                FormulaIngredientDetail(component = comp, quantityPerPack = row.quantityPerPack)
            }
            ProductFormula(
                id = p.id,
                name = p.name,
                sellPriceMillimes = p.sellPriceMillimes,
                overheadPerPackMillimes = p.overheadPerPackMillimes,
                ingredients = details
            )
        }
    }

    val promoPacksFlow: Flow<List<PromoPackDetail>> = combine(
        dao.observePromoPacks(),
        dao.observePromoPackProducts(),
        dao.observePromoPackBonusComponents(),
        productsFlow,
        componentsFlow
    ) { promos, promoProds, promoBonus, products, components ->
        val prodById = products.associateBy { it.id }
        val compById = components.associateBy { it.id }
        val prodsByPromo = promoProds.groupBy { it.promoId }
        val bonusByPromo = promoBonus.groupBy { it.promoId }

        promos.map { promo ->
            val pList = prodsByPromo[promo.id].orEmpty().mapNotNull { row ->
                val prod = prodById[row.productId] ?: return@mapNotNull null
                PromoPackProductQty(product = prod, quantity = row.quantity)
            }
            val bList = bonusByPromo[promo.id].orEmpty().mapNotNull { row ->
                val comp = compById[row.componentId] ?: return@mapNotNull null
                PromoPackBonusQty(component = comp, quantity = row.quantity)
            }
            PromoPackDetail(
                id = promo.id,
                title = promo.title,
                description = promo.description,
                promoPriceMillimes = promo.promoPriceMillimes,
                regularValueOverrideMillimes = promo.regularValueOverrideMillimes,
                products = pList,
                bonusComponents = bList
            )
        }
    }

    val ordersFlow: Flow<List<CustomerOrder>> = dao.observeOrdersWithLineItems().map { list ->
        list.map { rel ->
            CustomerOrder(
                id = rel.order.id,
                orderCode = rel.order.orderCode,
                createdAtEpochMs = rel.order.createdAtEpochMs,
                customerName = rel.order.customerName,
                instagramHandle = rel.order.instagramHandle,
                phone = rel.order.phone,
                cityAddress = rel.order.cityAddress,
                itemsSummary = rel.order.itemsSummary,
                notes = rel.order.notes,
                subtotalMillimes = rel.order.subtotalMillimes,
                packCostSnapshotMillimes = rel.order.packCostSnapshotMillimes,
                clientFeeMillimes = rel.order.clientFeeMillimes,
                courierCostMillimes = rel.order.courierCostMillimes,
                discountMillimes = rel.order.discountMillimes,
                isBaking = rel.order.isBaking,
                isPacked = rel.order.isPacked,
                isDelivered = rel.order.isDelivered,
                isPaid = rel.order.isPaid,
                stockDeducted = rel.order.stockDeducted,
                lineItems = rel.lineItems.map { li ->
                    OrderLineItem(
                        id = li.id,
                        productId = li.productId,
                        promoId = li.promoId,
                        label = li.label,
                        quantity = li.quantity,
                        unitSellSnapshotMillimes = li.unitSellSnapshotMillimes,
                        unitCostSnapshotMillimes = li.unitCostSnapshotMillimes
                    )
                }
            )
        }
    }

    val unifiedLedgerFlow: Flow<List<UnifiedLedgerRow>> = combine(
        ordersFlow,
        dao.observeManualLedgerEntries()
    ) { orders, manualEntries ->
        val orderRows = orders.map { order ->
            val fin = order.financials
            val firstName = order.customerName.trim().substringBefore(" ").ifEmpty { order.customerName }
            UnifiedLedgerRow(
                uniqueKey = "order_${order.id}",
                sourceId = order.id,
                kind = LedgerRowKind.ORDER,
                title = "${order.orderCode} • $firstName",
                createdAtEpochMs = order.createdAtEpochMs,
                paid = order.isPaid,
                revenueMillimes = fin.totalClientPaysMillimes,
                costMillimes = fin.totalCostsMillimes
            )
        }
        val manualRows = manualEntries.map { m ->
            UnifiedLedgerRow(
                uniqueKey = "manual_${m.id}",
                sourceId = m.id,
                kind = if (m.kind == "MANUAL_INCOME") LedgerRowKind.MANUAL_INCOME else LedgerRowKind.MANUAL_EXPENSE,
                title = m.title,
                createdAtEpochMs = m.createdAtEpochMs,
                paid = m.paid,
                revenueMillimes = m.revenueMillimes,
                costMillimes = m.costMillimes
            )
        }
        (orderRows + manualRows).sortedByDescending { it.createdAtEpochMs }
    }

    val stockMovementsFlow: Flow<List<StockMovementRecord>> = dao.observeStockMovements().map { list ->
        list.map { m ->
            StockMovementRecord(
                id = m.id,
                componentId = m.componentId,
                componentName = m.componentNameSnapshot,
                unit = MeasurementUnit.fromSymbol(m.unitSnapshot),
                orderId = m.orderId,
                deltaQty = m.deltaQty,
                balanceAfter = m.balanceAfter,
                reason = StockMovementReason.entries.firstOrNull { it.code == m.reason }
                    ?: StockMovementReason.MANUAL_ADJUST,
                createdAtEpochMs = m.createdAtEpochMs
            )
        }
    }

    suspend fun ensureInitialized() {
        db.withTransaction {
            val current = dao.getSettings()
            if (current == null) {
                dao.upsertSettings(AppSettingsEntity())
                seedSampleDataInternal(preserveLang = AppLanguage.EN, preserveDark = false)
            } else if (!current.sampleDataSeeded && !current.sampleDataCleared) {
                seedSampleDataInternal(
                    preserveLang = AppLanguage.fromCode(current.languageCode),
                    preserveDark = current.isDarkTheme
                )
            }
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        db.withTransaction {
            val current = dao.getSettings() ?: AppSettingsEntity()
            dao.upsertSettings(current.copy(languageCode = language.code))
        }
    }

    suspend fun toggleDarkTheme(isDark: Boolean) {
        db.withTransaction {
            val current = dao.getSettings() ?: AppSettingsEntity()
            dao.upsertSettings(current.copy(isDarkTheme = isDark))
        }
    }

    suspend fun clearAllSampleData() {
        db.withTransaction {
            val current = dao.getSettings() ?: AppSettingsEntity()
            clearTablesInternal()
            dao.upsertSettings(
                current.copy(
                    sampleDataSeeded = false,
                    sampleDataCleared = true,
                    nextOrderNumber = 101
                )
            )
        }
    }

    suspend fun restoreSampleData() {
        db.withTransaction {
            val current = dao.getSettings() ?: AppSettingsEntity()
            clearTablesInternal()
            seedSampleDataInternal(
                preserveLang = AppLanguage.fromCode(current.languageCode),
                preserveDark = current.isDarkTheme
            )
        }
    }

    private suspend fun clearTablesInternal() {
        dao.deleteAllOrderLineItems()
        dao.deleteAllOrders()
        dao.deleteAllStockMovements()
        dao.deleteAllLedgerEntries()
        dao.deleteAllPromoPackProducts()
        dao.deleteAllPromoPackBonusComponents()
        dao.deleteAllPromoPacks()
        dao.deleteAllFormulaIngredients()
        dao.deleteAllProducts()
        dao.deleteAllComponents()
    }

    // Order CRUD & Status
    suspend fun saveOrder(
        existingOrderId: Long?,
        customerName: String,
        instagramHandle: String,
        phone: String,
        cityAddress: String,
        itemsSummary: String,
        notes: String,
        subtotalMillimes: Long,
        packCostSnapshotMillimes: Long,
        clientFeeMillimes: Long,
        courierCostMillimes: Long,
        discountMillimes: Long,
        lineItems: List<OrderLineItem>
    ) {
        db.withTransaction {
            val now = System.currentTimeMillis()
            if (existingOrderId != null) {
                val existing = dao.getOrderWithLineItems(existingOrderId)?.order ?: return@withTransaction
                dao.updateOrder(
                    existing.copy(
                        customerName = customerName.trim(),
                        instagramHandle = instagramHandle.trim(),
                        phone = phone.trim(),
                        cityAddress = cityAddress.trim(),
                        itemsSummary = itemsSummary.trim(),
                        notes = notes.trim(),
                        subtotalMillimes = subtotalMillimes,
                        packCostSnapshotMillimes = packCostSnapshotMillimes,
                        clientFeeMillimes = clientFeeMillimes,
                        courierCostMillimes = courierCostMillimes,
                        discountMillimes = discountMillimes
                    )
                )
                dao.clearOrderLineItems(existingOrderId)
                if (lineItems.isNotEmpty()) {
                    dao.insertOrderLineItems(lineItems.map { it.toEntity(existingOrderId) })
                }
            } else {
                val settings = dao.getSettings() ?: AppSettingsEntity()
                val orderNum = settings.nextOrderNumber
                val orderCode = "#W-$orderNum"
                val newId = dao.insertOrder(
                    OrderEntity(
                        orderCode = orderCode,
                        createdAtEpochMs = now,
                        customerName = customerName.trim(),
                        instagramHandle = instagramHandle.trim(),
                        phone = phone.trim(),
                        cityAddress = cityAddress.trim(),
                        itemsSummary = itemsSummary.trim(),
                        notes = notes.trim(),
                        subtotalMillimes = subtotalMillimes,
                        packCostSnapshotMillimes = packCostSnapshotMillimes,
                        clientFeeMillimes = clientFeeMillimes,
                        courierCostMillimes = courierCostMillimes,
                        discountMillimes = discountMillimes,
                        isBaking = true,
                        isPacked = false,
                        isDelivered = false,
                        isPaid = false,
                        stockDeducted = false
                    )
                )
                if (lineItems.isNotEmpty()) {
                    dao.insertOrderLineItems(lineItems.map { it.toEntity(newId) })
                }
                dao.upsertSettings(settings.copy(nextOrderNumber = orderNum + 1))
            }
        }
    }

    suspend fun toggleOrderStage(orderId: Long, stage: OrderStatusStage) {
        db.withTransaction {
            val existing = dao.getOrderWithLineItems(orderId)?.order ?: return@withTransaction
            val updated = when (stage) {
                OrderStatusStage.BAKING -> existing.copy(isBaking = !existing.isBaking)
                OrderStatusStage.PACKED -> existing.copy(isPacked = !existing.isPacked)
                OrderStatusStage.DELIVERED -> existing.copy(isDelivered = !existing.isDelivered)
                OrderStatusStage.PAID -> existing.copy(isPaid = !existing.isPaid)
            }
            dao.updateOrder(updated)
        }
    }

    suspend fun deleteOrder(orderId: Long) {
        db.withTransaction {
            dao.deleteOrderById(orderId)
        }
    }

    /**
     * Transaction-safe, idempotent stock deduction for an order.
     * Prevents duplicate deductions and checks shortages before committing unless allowNegative is true.
     */
    suspend fun deductStockForOrder(orderId: Long, allowNegative: Boolean = false): StockActionResult {
        return db.withTransaction {
            val rel = dao.getOrderWithLineItems(orderId)
                ?: return@withTransaction StockActionResult.Error("Order not found")
            val order = rel.order
            if (order.stockDeducted) {
                return@withTransaction StockActionResult.Success // Idempotent guard
            }

            val requiredByComponent = computeRequiredComponentsForOrder(rel.lineItems)
            if (requiredByComponent.isEmpty()) {
                dao.updateOrder(order.copy(stockDeducted = true))
                return@withTransaction StockActionResult.Success
            }

            val components = dao.getAllComponents().associateBy { it.id }
            val shortages = mutableListOf<StockShortage>()
            for ((compId, neededQty) in requiredByComponent) {
                val comp = components[compId] ?: continue
                if (comp.quantityOnHand < neededQty) {
                    shortages.add(
                        StockShortage(
                            componentName = comp.name,
                            unit = MeasurementUnit.fromSymbol(comp.unit),
                            needed = neededQty,
                            available = comp.quantityOnHand
                        )
                    )
                }
            }

            if (shortages.isNotEmpty() && !allowNegative) {
                return@withTransaction StockActionResult.InsufficientStock(shortages)
            }

            val now = System.currentTimeMillis()
            val movements = mutableListOf<StockMovementEntity>()
            for ((compId, neededQty) in requiredByComponent) {
                val comp = components[compId] ?: continue
                if (neededQty <= 0) continue
                val newQty = (comp.quantityOnHand - neededQty).coerceAtLeast(0)
                val actualDelta = newQty - comp.quantityOnHand
                dao.updateComponent(comp.copy(quantityOnHand = newQty))
                movements.add(
                    StockMovementEntity(
                        componentId = comp.id,
                        componentNameSnapshot = comp.name,
                        unitSnapshot = comp.unit,
                        orderId = order.id,
                        deltaQty = actualDelta,
                        balanceAfter = newQty,
                        reason = StockMovementReason.ORDER_DEDUCT.code,
                        createdAtEpochMs = now
                    )
                )
            }
            if (movements.isNotEmpty()) {
                dao.insertStockMovements(movements)
            }
            dao.updateOrder(order.copy(stockDeducted = true))
            StockActionResult.Success
        }
    }

    /**
     * Transaction-safe, idempotent stock restoration for an order.
     * Restores the exact component quantities previously deducted for this orderId.
     */
    suspend fun restoreStockForOrder(orderId: Long): StockActionResult {
        return db.withTransaction {
            val rel = dao.getOrderWithLineItems(orderId)
                ?: return@withTransaction StockActionResult.Error("Order not found")
            val order = rel.order
            if (!order.stockDeducted) {
                return@withTransaction StockActionResult.Success // Idempotent guard
            }

            val existingMovements = dao.getMovementsForOrder(orderId)
            val netDeltaByComp = mutableMapOf<Long, Int>()
            for (m in existingMovements) {
                netDeltaByComp[m.componentId] = (netDeltaByComp[m.componentId] ?: 0) + m.deltaQty
            }

            val components = dao.getAllComponents().associateBy { it.id }
            val now = System.currentTimeMillis()
            val restoreMovements = mutableListOf<StockMovementEntity>()

            for ((compId, netDelta) in netDeltaByComp) {
                if (netDelta < 0) {
                    val restoreQty = -netDelta
                    val comp = components[compId] ?: continue
                    val newQty = comp.quantityOnHand + restoreQty
                    dao.updateComponent(comp.copy(quantityOnHand = newQty))
                    restoreMovements.add(
                        StockMovementEntity(
                            componentId = comp.id,
                            componentNameSnapshot = comp.name,
                            unitSnapshot = comp.unit,
                            orderId = order.id,
                            deltaQty = restoreQty,
                            balanceAfter = newQty,
                            reason = StockMovementReason.ORDER_RESTORE.code,
                            createdAtEpochMs = now
                        )
                    )
                }
            }
            if (restoreMovements.isNotEmpty()) {
                dao.insertStockMovements(restoreMovements)
            }
            dao.updateOrder(order.copy(stockDeducted = false))
            StockActionResult.Success
        }
    }

    private suspend fun computeRequiredComponentsForOrder(
        lineItems: List<OrderLineItemEntity>
    ): Map<Long, Int> {
        val result = mutableMapOf<Long, Int>()
        for (item in lineItems) {
            if (item.quantity <= 0) continue
            if (item.productId != null) {
                val ingredients = dao.getFormulaIngredientsForProduct(item.productId)
                for (ing in ingredients) {
                    result[ing.componentId] = (result[ing.componentId] ?: 0) + (ing.quantityPerPack * item.quantity)
                }
            } else if (item.promoId != null) {
                val promoProducts = dao.getPromoPackProducts(item.promoId)
                for (pp in promoProducts) {
                    val ingredients = dao.getFormulaIngredientsForProduct(pp.productId)
                    for (ing in ingredients) {
                        val qty = ing.quantityPerPack * pp.quantity * item.quantity
                        result[ing.componentId] = (result[ing.componentId] ?: 0) + qty
                    }
                }
                val bonus = dao.getPromoPackBonusComponents(item.promoId)
                for (b in bonus) {
                    result[b.componentId] = (result[b.componentId] ?: 0) + (b.quantity * item.quantity)
                }
            }
        }
        return result
    }

    // Component CRUD & Stock Adjustments
    suspend fun saveComponent(
        existingId: Long?,
        name: String,
        category: ComponentCategory,
        unit: MeasurementUnit,
        packSize: Int,
        packPriceMillimes: Long,
        quantityOnHand: Int,
        manualAlertThreshold: Int?
    ) {
        db.withTransaction {
            val now = System.currentTimeMillis()
            if (existingId != null) {
                val existing = dao.getComponentById(existingId) ?: return@withTransaction
                val delta = quantityOnHand - existing.quantityOnHand
                dao.updateComponent(
                    existing.copy(
                        name = name.trim(),
                        category = category.key,
                        unit = unit.symbol,
                        packSize = packSize,
                        packPriceMillimes = packPriceMillimes,
                        quantityOnHand = quantityOnHand,
                        manualAlertThreshold = manualAlertThreshold
                    )
                )
                if (delta != 0) {
                    dao.insertStockMovement(
                        StockMovementEntity(
                            componentId = existingId,
                            componentNameSnapshot = name.trim(),
                            unitSnapshot = unit.symbol,
                            deltaQty = delta,
                            balanceAfter = quantityOnHand,
                            reason = StockMovementReason.SET_EXACT.code,
                            createdAtEpochMs = now
                        )
                    )
                }
            } else {
                val newId = dao.insertComponent(
                    ComponentEntity(
                        name = name.trim(),
                        category = category.key,
                        unit = unit.symbol,
                        packSize = packSize,
                        packPriceMillimes = packPriceMillimes,
                        quantityOnHand = quantityOnHand,
                        manualAlertThreshold = manualAlertThreshold,
                        createdAtEpochMs = now
                    )
                )
                if (quantityOnHand > 0) {
                    dao.insertStockMovement(
                        StockMovementEntity(
                            componentId = newId,
                            componentNameSnapshot = name.trim(),
                            unitSnapshot = unit.symbol,
                            deltaQty = quantityOnHand,
                            balanceAfter = quantityOnHand,
                            reason = StockMovementReason.SET_EXACT.code,
                            createdAtEpochMs = now
                        )
                    )
                }
            }
        }
    }

    suspend fun adjustComponentStock(
        componentId: Long,
        mode: StockAdjustmentMode,
        value: Int
    ) {
        db.withTransaction {
            val comp = dao.getComponentById(componentId) ?: return@withTransaction
            val newQty = when (mode) {
                StockAdjustmentMode.PLUS_PACK -> comp.quantityOnHand + comp.packSize
                StockAdjustmentMode.DELTA -> (comp.quantityOnHand + value).coerceAtLeast(0)
                StockAdjustmentMode.SET_EXACT -> value.coerceAtLeast(0)
            }
            val delta = newQty - comp.quantityOnHand
            dao.updateComponent(comp.copy(quantityOnHand = newQty))
            if (delta != 0) {
                val reason = when (mode) {
                    StockAdjustmentMode.PLUS_PACK -> StockMovementReason.PURCHASE_PACK
                    StockAdjustmentMode.DELTA -> StockMovementReason.MANUAL_ADJUST
                    StockAdjustmentMode.SET_EXACT -> StockMovementReason.SET_EXACT
                }
                dao.insertStockMovement(
                    StockMovementEntity(
                        componentId = comp.id,
                        componentNameSnapshot = comp.name,
                        unitSnapshot = comp.unit,
                        deltaQty = delta,
                        balanceAfter = newQty,
                        reason = reason.code,
                        createdAtEpochMs = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    suspend fun deleteComponent(componentId: Long) {
        db.withTransaction {
            dao.deleteComponentById(componentId)
        }
    }

    // Product Formula CRUD
    suspend fun saveProductFormula(
        existingId: Long?,
        name: String,
        sellPriceMillimes: Long,
        overheadPerPackMillimes: Long,
        ingredients: List<Pair<Long, Int>> // componentId to quantityPerPack
    ) {
        db.withTransaction {
            val productId = if (existingId != null) {
                dao.updateProduct(
                    ProductEntity(
                        id = existingId,
                        name = name.trim(),
                        sellPriceMillimes = sellPriceMillimes,
                        overheadPerPackMillimes = overheadPerPackMillimes
                    )
                )
                dao.clearFormulaIngredients(existingId)
                existingId
            } else {
                dao.insertProduct(
                    ProductEntity(
                        name = name.trim(),
                        sellPriceMillimes = sellPriceMillimes,
                        overheadPerPackMillimes = overheadPerPackMillimes
                    )
                )
            }
            if (ingredients.isNotEmpty()) {
                dao.insertFormulaIngredients(
                    ingredients.map { (compId, qty) ->
                        FormulaIngredientEntity(
                            productId = productId,
                            componentId = compId,
                            quantityPerPack = qty
                        )
                    }
                )
            }
        }
    }

    suspend fun deleteProductFormula(productId: Long) {
        db.withTransaction {
            dao.deleteProductById(productId)
        }
    }

    // Promo Pack CRUD
    suspend fun savePromoPack(
        existingId: Long?,
        title: String,
        description: String,
        promoPriceMillimes: Long,
        regularValueOverrideMillimes: Long?,
        products: List<Pair<Long, Int>>,
        bonusComponents: List<Pair<Long, Int>>
    ) {
        db.withTransaction {
            val promoId = if (existingId != null) {
                dao.updatePromoPack(
                    PromoPackEntity(
                        id = existingId,
                        title = title.trim(),
                        description = description.trim(),
                        promoPriceMillimes = promoPriceMillimes,
                        regularValueOverrideMillimes = regularValueOverrideMillimes
                    )
                )
                dao.clearPromoPackProducts(existingId)
                dao.clearPromoPackBonusComponents(existingId)
                existingId
            } else {
                dao.insertPromoPack(
                    PromoPackEntity(
                        title = title.trim(),
                        description = description.trim(),
                        promoPriceMillimes = promoPriceMillimes,
                        regularValueOverrideMillimes = regularValueOverrideMillimes
                    )
                )
            }
            if (products.isNotEmpty()) {
                dao.insertPromoPackProducts(
                    products.map { (prodId, qty) ->
                        PromoPackProductEntity(promoId = promoId, productId = prodId, quantity = qty)
                    }
                )
            }
            if (bonusComponents.isNotEmpty()) {
                dao.insertPromoPackBonusComponents(
                    bonusComponents.map { (compId, qty) ->
                        PromoPackBonusComponentEntity(promoId = promoId, componentId = compId, quantity = qty)
                    }
                )
            }
        }
    }

    suspend fun deletePromoPack(promoId: Long) {
        db.withTransaction {
            dao.deletePromoPackById(promoId)
        }
    }

    // Manual Ledger Entries
    suspend fun addManualLedgerEntry(
        isIncome: Boolean,
        amountMillimes: Long,
        title: String
    ) {
        db.withTransaction {
            dao.insertLedgerEntry(
                LedgerEntryEntity(
                    kind = if (isIncome) "MANUAL_INCOME" else "MANUAL_EXPENSE",
                    title = title.trim(),
                    revenueMillimes = if (isIncome) amountMillimes else 0L,
                    costMillimes = if (isIncome) 0L else amountMillimes,
                    paid = true,
                    createdAtEpochMs = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun deleteManualLedgerEntry(id: Long) {
        db.withTransaction {
            dao.deleteLedgerEntryById(id)
        }
    }

    // Initial Sample Data Seeding
    private suspend fun seedSampleDataInternal(
        preserveLang: AppLanguage,
        preserveDark: Boolean
    ) {
        val now = System.currentTimeMillis()
        val hourMs = 3_600_000L
        val dayMs = 86_400_000L

        // 1. Components
        val honeyId = dao.insertComponent(
            ComponentEntity(
                name = "Wildflower Honey",
                category = ComponentCategory.INGREDIENT.key,
                unit = MeasurementUnit.GRAMS.symbol,
                packSize = 1000,
                packPriceMillimes = 120_000L,
                quantityOnHand = 450,
                manualAlertThreshold = 500,
                createdAtEpochMs = now - 10 * dayMs
            )
        )
        val pouchId = dao.insertComponent(
            ComponentEntity(
                name = "Kraft Zip Pouches 300g",
                category = ComponentCategory.PACKAGING.key,
                unit = MeasurementUnit.PIECES.symbol,
                packSize = 50,
                packPriceMillimes = 110_000L,
                quantityOnHand = 14,
                manualAlertThreshold = 20,
                createdAtEpochMs = now - 9 * dayMs
            )
        )
        val oatsId = dao.insertComponent(
            ComponentEntity(
                name = "Rolled Oats",
                category = ComponentCategory.INGREDIENT.key,
                unit = MeasurementUnit.GRAMS.symbol,
                packSize = 5000,
                packPriceMillimes = 115_000L,
                quantityOnHand = 4200,
                manualAlertThreshold = null,
                createdAtEpochMs = now - 8 * dayMs
            )
        )
        val almondsId = dao.insertComponent(
            ComponentEntity(
                name = "Toasted Almonds",
                category = ComponentCategory.INGREDIENT.key,
                unit = MeasurementUnit.GRAMS.symbol,
                packSize = 1000,
                packPriceMillimes = 95_000L,
                quantityOnHand = 1350,
                manualAlertThreshold = 400,
                createdAtEpochMs = now - 7 * dayMs
            )
        )
        val pistachioId = dao.insertComponent(
            ComponentEntity(
                name = "Roasted Pistachio",
                category = ComponentCategory.INGREDIENT.key,
                unit = MeasurementUnit.GRAMS.symbol,
                packSize = 500,
                packPriceMillimes = 130_000L,
                quantityOnHand = 380,
                manualAlertThreshold = 200,
                createdAtEpochMs = now - 6 * dayMs
            )
        )
        val spoonId = dao.insertComponent(
            ComponentEntity(
                name = "Wooden Tasting Spoons",
                category = ComponentCategory.OTHER.key,
                unit = MeasurementUnit.PIECES.symbol,
                packSize = 100,
                packPriceMillimes = 45_000L,
                quantityOnHand = 68,
                manualAlertThreshold = null,
                createdAtEpochMs = now - 5 * dayMs
            )
        )
        val giftBoxId = dao.insertComponent(
            ComponentEntity(
                name = "Kraft Gift Box + Ribbon",
                category = ComponentCategory.PACKAGING.key,
                unit = MeasurementUnit.PIECES.symbol,
                packSize = 25,
                packPriceMillimes = 125_000L,
                quantityOnHand = 18,
                manualAlertThreshold = 5,
                createdAtEpochMs = now - 4 * dayMs
            )
        )

        // 2. Product Formulas
        val classicId = dao.insertProduct(
            ProductEntity(
                name = "Classic Honey Almond 300g",
                sellPriceMillimes = 75_000L,
                overheadPerPackMillimes = 3_000L,
                createdAtEpochMs = now - 10 * dayMs
            )
        )
        dao.insertFormulaIngredients(
            listOf(
                FormulaIngredientEntity(classicId, oatsId, 180),
                FormulaIngredientEntity(classicId, honeyId, 70),
                FormulaIngredientEntity(classicId, almondsId, 50),
                FormulaIngredientEntity(classicId, pouchId, 1)
            )
        )

        val pistachioPackId = dao.insertProduct(
            ProductEntity(
                name = "Pistachio Rose 300g",
                sellPriceMillimes = 95_000L,
                overheadPerPackMillimes = 4_000L,
                createdAtEpochMs = now - 10 * dayMs
            )
        )
        dao.insertFormulaIngredients(
            listOf(
                FormulaIngredientEntity(pistachioPackId, oatsId, 170),
                FormulaIngredientEntity(pistachioPackId, honeyId, 65),
                FormulaIngredientEntity(pistachioPackId, pistachioId, 65),
                FormulaIngredientEntity(pistachioPackId, pouchId, 1)
            )
        )

        // 3. Promo Packs
        val duoPromoId = dao.insertPromoPack(
            PromoPackEntity(
                title = "Duo Crunch Bundle",
                description = "Weekend breakfast duo with free wooden tasting spoon",
                promoPriceMillimes = 135_000L,
                regularValueOverrideMillimes = 155_000L,
                createdAtEpochMs = now - 5 * dayMs
            )
        )
        dao.insertPromoPackProducts(
            listOf(PromoPackProductEntity(duoPromoId, classicId, 2))
        )
        dao.insertPromoPackBonusComponents(
            listOf(PromoPackBonusComponentEntity(duoPromoId, spoonId, 1))
        )

        val trioPromoId = dao.insertPromoPack(
            PromoPackEntity(
                title = "Morning Trio Gift Box",
                description = "Artisanal gift box featuring Classic Honey & Pistachio Rose",
                promoPriceMillimes = 215_000L,
                regularValueOverrideMillimes = 255_000L,
                createdAtEpochMs = now - 4 * dayMs
            )
        )
        dao.insertPromoPackProducts(
            listOf(
                PromoPackProductEntity(trioPromoId, classicId, 2),
                PromoPackProductEntity(trioPromoId, pistachioPackId, 1)
            )
        )
        dao.insertPromoPackBonusComponents(
            listOf(
                PromoPackBonusComponentEntity(trioPromoId, giftBoxId, 1),
                PromoPackBonusComponentEntity(trioPromoId, spoonId, 1)
            )
        )

        // 4. Orders
        val order104Id = dao.insertOrder(
            OrderEntity(
                orderCode = "#W-104",
                createdAtEpochMs = now - 2 * hourMs,
                customerName = "Salma Benali",
                instagramHandle = "@salma.eats",
                phone = "06 61 42 18 90",
                cityAddress = "Casablanca, Maarif",
                itemsSummary = "2× Classic Honey Almond 300g, 1× Duo Crunch Bundle",
                notes = "Extra toasted almonds, deliver after 17:00",
                subtotalMillimes = 285_000L,
                packCostSnapshotMillimes = 90_000L,
                clientFeeMillimes = 25_000L,
                courierCostMillimes = 25_000L,
                discountMillimes = 10_000L,
                isBaking = true,
                isPacked = true,
                isDelivered = false,
                isPaid = false,
                stockDeducted = true
            )
        )
        dao.insertOrderLineItems(
            listOf(
                OrderLineItemEntity(
                    orderId = order104Id,
                    productId = classicId,
                    label = "Classic Honey Almond 300g",
                    quantity = 2,
                    unitSellSnapshotMillimes = 75_000L,
                    unitCostSnapshotMillimes = 22_490L
                ),
                OrderLineItemEntity(
                    orderId = order104Id,
                    promoId = duoPromoId,
                    label = "Duo Crunch Bundle",
                    quantity = 1,
                    unitSellSnapshotMillimes = 135_000L,
                    unitCostSnapshotMillimes = 45_430L
                )
            )
        )
        // Record corresponding deduction movements so Restore Stock works seamlessly
        dao.insertStockMovements(
            listOf(
                StockMovementEntity(componentId = oatsId, componentNameSnapshot = "Rolled Oats", unitSnapshot = "g", orderId = order104Id, deltaQty = -720, balanceAfter = 4200, reason = StockMovementReason.ORDER_DEDUCT.code, createdAtEpochMs = now - 2 * hourMs),
                StockMovementEntity(componentId = honeyId, componentNameSnapshot = "Wildflower Honey", unitSnapshot = "g", orderId = order104Id, deltaQty = -280, balanceAfter = 450, reason = StockMovementReason.ORDER_DEDUCT.code, createdAtEpochMs = now - 2 * hourMs),
                StockMovementEntity(componentId = almondsId, componentNameSnapshot = "Toasted Almonds", unitSnapshot = "g", orderId = order104Id, deltaQty = -200, balanceAfter = 1350, reason = StockMovementReason.ORDER_DEDUCT.code, createdAtEpochMs = now - 2 * hourMs),
                StockMovementEntity(componentId = pouchId, componentNameSnapshot = "Kraft Zip Pouches 300g", unitSnapshot = "pcs", orderId = order104Id, deltaQty = -4, balanceAfter = 14, reason = StockMovementReason.ORDER_DEDUCT.code, createdAtEpochMs = now - 2 * hourMs),
                StockMovementEntity(componentId = spoonId, componentNameSnapshot = "Wooden Tasting Spoons", unitSnapshot = "pcs", orderId = order104Id, deltaQty = -1, balanceAfter = 68, reason = StockMovementReason.ORDER_DEDUCT.code, createdAtEpochMs = now - 2 * hourMs)
            )
        )

        val order103Id = dao.insertOrder(
            OrderEntity(
                orderCode = "#W-103",
                createdAtEpochMs = now - 4 * hourMs,
                customerName = "Youssef El Amrani",
                instagramHandle = "@youssef.fit",
                phone = "06 70 88 12 04",
                cityAddress = "Rabat, Agdal",
                itemsSummary = "1× Pistachio Rose 300g, 1× Morning Trio Gift Box",
                notes = "Include wooden spoon gift",
                subtotalMillimes = 310_000L,
                packCostSnapshotMillimes = 118_000L,
                clientFeeMillimes = 35_000L,
                courierCostMillimes = 35_000L,
                discountMillimes = 0L,
                isBaking = true,
                isPacked = false,
                isDelivered = false,
                isPaid = false,
                stockDeducted = false
            )
        )
        dao.insertOrderLineItems(
            listOf(
                OrderLineItemEntity(
                    orderId = order103Id,
                    productId = pistachioPackId,
                    label = "Pistachio Rose 300g",
                    quantity = 1,
                    unitSellSnapshotMillimes = 95_000L,
                    unitCostSnapshotMillimes = 34_805L
                ),
                OrderLineItemEntity(
                    orderId = order103Id,
                    promoId = trioPromoId,
                    label = "Morning Trio Gift Box",
                    quantity = 1,
                    unitSellSnapshotMillimes = 215_000L,
                    unitCostSnapshotMillimes = 85_235L
                )
            )
        )

        val order102Id = dao.insertOrder(
            OrderEntity(
                orderCode = "#W-102",
                createdAtEpochMs = now - dayMs,
                customerName = "Nadia Tazi",
                instagramHandle = "@nadia.kitchen",
                phone = "06 55 29 73 11",
                cityAddress = "Marrakech, Gueliz",
                itemsSummary = "3× Classic Honey Almond 300g",
                notes = "Repeat customer — cash on delivery collected",
                subtotalMillimes = 225_000L,
                packCostSnapshotMillimes = 68_000L,
                clientFeeMillimes = 35_000L,
                courierCostMillimes = 35_000L,
                discountMillimes = 15_000L,
                isBaking = true,
                isPacked = true,
                isDelivered = true,
                isPaid = true,
                stockDeducted = true
            )
        )
        dao.insertOrderLineItems(
            listOf(
                OrderLineItemEntity(
                    orderId = order102Id,
                    productId = classicId,
                    label = "Classic Honey Almond 300g",
                    quantity = 3,
                    unitSellSnapshotMillimes = 75_000L,
                    unitCostSnapshotMillimes = 22_490L
                )
            )
        )
        dao.insertStockMovements(
            listOf(
                StockMovementEntity(componentId = oatsId, componentNameSnapshot = "Rolled Oats", unitSnapshot = "g", orderId = order102Id, deltaQty = -540, balanceAfter = 4920, reason = StockMovementReason.ORDER_DEDUCT.code, createdAtEpochMs = now - dayMs),
                StockMovementEntity(componentId = honeyId, componentNameSnapshot = "Wildflower Honey", unitSnapshot = "g", orderId = order102Id, deltaQty = -210, balanceAfter = 730, reason = StockMovementReason.ORDER_DEDUCT.code, createdAtEpochMs = now - dayMs),
                StockMovementEntity(componentId = almondsId, componentNameSnapshot = "Toasted Almonds", unitSnapshot = "g", orderId = order102Id, deltaQty = -150, balanceAfter = 1550, reason = StockMovementReason.ORDER_DEDUCT.code, createdAtEpochMs = now - dayMs),
                StockMovementEntity(componentId = pouchId, componentNameSnapshot = "Kraft Zip Pouches 300g", unitSnapshot = "pcs", orderId = order102Id, deltaQty = -3, balanceAfter = 18, reason = StockMovementReason.ORDER_DEDUCT.code, createdAtEpochMs = now - dayMs)
            )
        )

        // 5. Manual Ledger Entries
        dao.insertLedgerEntry(
            LedgerEntryEntity(
                kind = "MANUAL_EXPENSE",
                title = "Instagram Ads Boost",
                revenueMillimes = 0L,
                costMillimes = 150_000L,
                paid = true,
                createdAtEpochMs = now - 3 * dayMs
            )
        )
        dao.insertLedgerEntry(
            LedgerEntryEntity(
                kind = "MANUAL_INCOME",
                title = "Anfa Market Stall Sales",
                revenueMillimes = 1_645_000L,
                costMillimes = 590_000L,
                paid = true,
                createdAtEpochMs = now - 12 * dayMs
            )
        )

        dao.upsertSettings(
            AppSettingsEntity(
                id = 1,
                languageCode = preserveLang.code,
                isDarkTheme = preserveDark,
                sampleDataSeeded = true,
                sampleDataCleared = false,
                nextOrderNumber = 105
            )
        )
    }

    private fun ComponentEntity.toDomain(): ComponentItem = ComponentItem(
        id = id,
        name = name,
        category = ComponentCategory.fromKey(category),
        unit = MeasurementUnit.fromSymbol(unit),
        packSize = packSize,
        packPriceMillimes = packPriceMillimes,
        quantityOnHand = quantityOnHand,
        manualAlertThreshold = manualAlertThreshold
    )

    private fun OrderLineItem.toEntity(orderId: Long): OrderLineItemEntity = OrderLineItemEntity(
        orderId = orderId,
        productId = productId,
        promoId = promoId,
        label = label,
        quantity = quantity,
        unitSellSnapshotMillimes = unitSellSnapshotMillimes,
        unitCostSnapshotMillimes = unitCostSnapshotMillimes
    )
}
