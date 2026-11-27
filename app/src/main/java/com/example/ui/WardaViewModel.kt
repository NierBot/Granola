package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.WardaRepository
import com.example.data.local.WardaDatabase
import com.example.domain.AppLanguage
import com.example.domain.AppSettings
import com.example.domain.ComponentCategory
import com.example.domain.ComponentItem
import com.example.domain.CustomerOrder
import com.example.domain.LedgerPeriod
import com.example.domain.MeasurementUnit
import com.example.domain.OrderFilter
import com.example.domain.OrderLineItem
import com.example.domain.OrderStatusStage
import com.example.domain.ProductFormula
import com.example.domain.PromoPackDetail
import com.example.domain.StockActionResult
import com.example.domain.StockAdjustmentMode
import com.example.domain.StockFilter
import com.example.domain.StockMovementRecord
import com.example.domain.StockShortage
import com.example.domain.UnifiedLedgerRow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiEvent {
    data class ShowMessage(val messageKey: String, val detail: String = "") : UiEvent
    data class ShowShortageDialog(
        val orderId: Long,
        val orderCode: String,
        val shortages: List<StockShortage>
    ) : UiEvent
}

data class MainUiState(
    val isLoading: Boolean = true,
    val settings: AppSettings = AppSettings(),
    val orders: List<CustomerOrder> = emptyList(),
    val components: List<ComponentItem> = emptyList(),
    val products: List<ProductFormula> = emptyList(),
    val promos: List<PromoPackDetail> = emptyList(),
    val ledgerRows: List<UnifiedLedgerRow> = emptyList(),
    val stockMovements: List<StockMovementRecord> = emptyList(),
    // Screen UI filter states
    val orderSearchQuery: String = "",
    val orderFilter: OrderFilter = OrderFilter.ALL,
    val stockFilter: StockFilter = StockFilter.ALL,
    val ledgerPeriod: LedgerPeriod = LedgerPeriod.DAYS_7,
    val selectedProductId: Long? = null,
    val batchSize: Int = 4
) {
    val lowStockCount: Int
        get() = components.count { it.isLowStock }

    val activeProduct: ProductFormula?
        get() = products.firstOrNull { it.id == selectedProductId } ?: products.firstOrNull()
}

class WardaViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = WardaRepository(WardaDatabase.getInstance(application))

    private val _isLoading = MutableStateFlow(true)
    private val _orderSearch = MutableStateFlow("")
    private val _orderFilter = MutableStateFlow(OrderFilter.ALL)
    private val _stockFilter = MutableStateFlow(StockFilter.ALL)
    private val _ledgerPeriod = MutableStateFlow(LedgerPeriod.DAYS_7)
    private val _selectedProductId = MutableStateFlow<Long?>(null)
    private val _batchSize = MutableStateFlow(4)

    private val _events = MutableSharedFlow<UiEvent>()
    val events = _events.asSharedFlow()

    private val dataFlow = combine(
        repository.settingsFlow,
        repository.ordersFlow,
        repository.componentsFlow,
        repository.productsFlow,
        repository.promoPacksFlow
    ) { settings, orders, components, products, promos ->
        DataBundle(settings, orders, components, products, promos)
    }

    private val filterFlow = combine(
        combine(_orderSearch, _orderFilter, _stockFilter) { search, orderF, stockF ->
            Triple(search, orderF, stockF)
        },
        combine(_ledgerPeriod, _selectedProductId, _batchSize) { period, prodId, batch ->
            Triple(period, prodId, batch)
        }
    ) { left, right ->
        FilterBundle(
            orderSearch = left.first,
            orderFilter = left.second,
            stockFilter = left.third,
            ledgerPeriod = right.first,
            selectedProductId = right.second,
            batchSize = right.third
        )
    }

    val uiState: StateFlow<MainUiState> = combine(
        _isLoading,
        dataFlow,
        repository.unifiedLedgerFlow,
        repository.stockMovementsFlow,
        filterFlow
    ) { loading, data, ledger, movements, filters ->
        MainUiState(
            isLoading = loading,
            settings = data.settings,
            orders = data.orders,
            components = data.components,
            products = data.products,
            promos = data.promos,
            ledgerRows = ledger,
            stockMovements = movements,
            orderSearchQuery = filters.orderSearch,
            orderFilter = filters.orderFilter,
            stockFilter = filters.stockFilter,
            ledgerPeriod = filters.ledgerPeriod,
            selectedProductId = filters.selectedProductId,
            batchSize = filters.batchSize
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
            _isLoading.value = false
        }
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch {
            repository.setLanguage(lang)
        }
    }

    fun toggleDarkTheme() {
        val current = uiState.value.settings.isDarkTheme
        viewModelScope.launch {
            repository.toggleDarkTheme(!current)
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAllSampleData()
            _events.emit(UiEvent.ShowMessage("data_cleared"))
        }
    }

    fun restoreSampleData() {
        viewModelScope.launch {
            repository.restoreSampleData()
            _events.emit(UiEvent.ShowMessage("sample_restored"))
        }
    }

    // Orders filters & actions
    fun updateOrderSearch(query: String) {
        _orderSearch.value = query
    }

    fun setOrderFilter(filter: OrderFilter) {
        _orderFilter.value = filter
    }

    fun toggleOrderStage(orderId: Long, stage: OrderStatusStage) {
        viewModelScope.launch {
            repository.toggleOrderStage(orderId, stage)
        }
    }

    fun toggleOrderStock(order: CustomerOrder, allowNegative: Boolean = false) {
        viewModelScope.launch {
            if (order.stockDeducted) {
                when (val res = repository.restoreStockForOrder(order.id)) {
                    is StockActionResult.Success ->
                        _events.emit(UiEvent.ShowMessage("stock_restored", order.orderCode))
                    is StockActionResult.Error ->
                        _events.emit(UiEvent.ShowMessage("error", res.message))
                    is StockActionResult.InsufficientStock -> Unit
                }
            } else {
                when (val res = repository.deductStockForOrder(order.id, allowNegative)) {
                    is StockActionResult.Success ->
                        _events.emit(UiEvent.ShowMessage("stock_deducted", order.orderCode))
                    is StockActionResult.InsufficientStock ->
                        _events.emit(UiEvent.ShowShortageDialog(order.id, order.orderCode, res.shortages))
                    is StockActionResult.Error ->
                        _events.emit(UiEvent.ShowMessage("error", res.message))
                }
            }
        }
    }

    fun saveOrder(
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
        viewModelScope.launch {
            repository.saveOrder(
                existingOrderId = existingOrderId,
                customerName = customerName,
                instagramHandle = instagramHandle,
                phone = phone,
                cityAddress = cityAddress,
                itemsSummary = itemsSummary,
                notes = notes,
                subtotalMillimes = subtotalMillimes,
                packCostSnapshotMillimes = packCostSnapshotMillimes,
                clientFeeMillimes = clientFeeMillimes,
                courierCostMillimes = courierCostMillimes,
                discountMillimes = discountMillimes,
                lineItems = lineItems
            )
        }
    }

    fun deleteOrder(orderId: Long) {
        viewModelScope.launch {
            repository.deleteOrder(orderId)
        }
    }

    // Stock filters & actions
    fun setStockFilter(filter: StockFilter) {
        _stockFilter.value = filter
    }

    fun adjustComponentStock(componentId: Long, mode: StockAdjustmentMode, value: Int) {
        viewModelScope.launch {
            repository.adjustComponentStock(componentId, mode, value)
            _events.emit(UiEvent.ShowMessage("stock_updated"))
        }
    }

    fun saveComponent(
        existingId: Long?,
        name: String,
        category: ComponentCategory,
        unit: MeasurementUnit,
        packSize: Int,
        packPriceMillimes: Long,
        quantityOnHand: Int,
        manualAlertThreshold: Int?
    ) {
        viewModelScope.launch {
            repository.saveComponent(
                existingId = existingId,
                name = name,
                category = category,
                unit = unit,
                packSize = packSize,
                packPriceMillimes = packPriceMillimes,
                quantityOnHand = quantityOnHand,
                manualAlertThreshold = manualAlertThreshold
            )
        }
    }

    fun deleteComponent(componentId: Long) {
        viewModelScope.launch {
            repository.deleteComponent(componentId)
        }
    }

    // Ledger
    fun setLedgerPeriod(period: LedgerPeriod) {
        _ledgerPeriod.value = period
    }

    fun addManualLedgerEntry(isIncome: Boolean, amountMillimes: Long, title: String) {
        viewModelScope.launch {
            repository.addManualLedgerEntry(isIncome, amountMillimes, title)
        }
    }

    fun deleteManualLedgerEntry(entryId: Long) {
        viewModelScope.launch {
            repository.deleteManualLedgerEntry(entryId)
        }
    }

    // Pack Calculator
    fun selectProduct(productId: Long) {
        _selectedProductId.value = productId
    }

    fun incrementBatch() {
        _batchSize.value = (_batchSize.value + 1).coerceAtMost(500)
    }

    fun decrementBatch() {
        if (_batchSize.value > 1) {
            _batchSize.value -= 1
        }
    }

    fun saveProductFormula(
        existingId: Long?,
        name: String,
        sellPriceMillimes: Long,
        overheadPerPackMillimes: Long,
        ingredients: List<Pair<Long, Int>>
    ) {
        viewModelScope.launch {
            repository.saveProductFormula(
                existingId = existingId,
                name = name,
                sellPriceMillimes = sellPriceMillimes,
                overheadPerPackMillimes = overheadPerPackMillimes,
                ingredients = ingredients
            )
        }
    }

    fun deleteProductFormula(productId: Long) {
        viewModelScope.launch {
            repository.deleteProductFormula(productId)
        }
    }

    // Promo Packs
    fun savePromoPack(
        existingId: Long?,
        title: String,
        description: String,
        promoPriceMillimes: Long,
        regularValueOverrideMillimes: Long?,
        products: List<Pair<Long, Int>>,
        bonusComponents: List<Pair<Long, Int>>
    ) {
        viewModelScope.launch {
            repository.savePromoPack(
                existingId = existingId,
                title = title,
                description = description,
                promoPriceMillimes = promoPriceMillimes,
                regularValueOverrideMillimes = regularValueOverrideMillimes,
                products = products,
                bonusComponents = bonusComponents
            )
        }
    }

    fun deletePromoPack(promoId: Long) {
        viewModelScope.launch {
            repository.deletePromoPack(promoId)
        }
    }

    private data class DataBundle(
        val settings: AppSettings,
        val orders: List<CustomerOrder>,
        val components: List<ComponentItem>,
        val products: List<ProductFormula>,
        val promos: List<PromoPackDetail>
    )

    private data class FilterBundle(
        val orderSearch: String,
        val orderFilter: OrderFilter,
        val stockFilter: StockFilter,
        val ledgerPeriod: LedgerPeriod,
        val selectedProductId: Long?,
        val batchSize: Int
    )
}
