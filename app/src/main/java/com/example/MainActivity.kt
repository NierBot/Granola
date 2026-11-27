package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.domain.ComponentItem
import com.example.domain.CustomerOrder
import com.example.domain.FinanceCalculator
import com.example.domain.PromoPackDetail
import com.example.domain.StockShortage
import com.example.localization.LocalWardaStrings
import com.example.localization.LocalizationRegistry
import com.example.ui.UiEvent
import com.example.ui.WardaViewModel
import com.example.ui.components.StockHistorySheet
import com.example.ui.components.StockShortageDialog
import com.example.ui.components.WardaBottomBar
import com.example.ui.components.WardaConfirmDialog
import com.example.ui.components.WardaRoute
import com.example.ui.components.WardaTopBar
import com.example.ui.screens.ComponentsStockScreen
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.PackCalculatorScreen
import com.example.ui.screens.ProfitLedgerScreen
import com.example.ui.screens.PromoPacksScreen
import com.example.ui.theme.WardaTheme
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WardaAppRoot()
        }
    }
}

@Composable
fun WardaAppRoot(
    viewModel: WardaViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalizationRegistry.forLanguage(state.settings.language)
    val layoutDir = if (strings.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val context = LocalContext.current

    var toastMessage by remember { mutableStateOf<String?>(null) }
    var shortagePrompt by remember { mutableStateOf<Triple<Long, String, List<StockShortage>>?>(null) }
    var showStockHistory by remember { mutableStateOf(false) }
    var showClearDataConfirm by remember { mutableStateOf(false) }

    // Modal triggers managed cleanly by active route
    var showOrderModal by remember { mutableStateOf(false) }
    var editingOrder by remember { mutableStateOf<CustomerOrder?>(null) }
    var showManualLedgerModal by remember { mutableStateOf(false) }
    var showComponentModal by remember { mutableStateOf(false) }
    var editingComponent by remember { mutableStateOf<ComponentItem?>(null) }
    var showPromoModal by remember { mutableStateOf(false) }
    var editingPromo by remember { mutableStateOf<PromoPackDetail?>(null) }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2400)
            toastMessage = null
        }
    }

    LaunchedEffect(viewModel, strings) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> {
                    toastMessage = when (event.messageKey) {
                        "stock_deducted" -> "${strings.stockDeducted} (${event.detail})"
                        "stock_restored" -> "${strings.stockRestored} (${event.detail})"
                        "stock_updated" -> strings.stockUpdatedMsg
                        "data_cleared" -> strings.dataClearedMsg
                        "sample_restored" -> strings.sampleDataRestoredMsg
                        else -> event.detail.ifBlank { event.messageKey }
                    }
                }
                is UiEvent.ShowShortageDialog -> {
                    shortagePrompt = Triple(event.orderId, event.orderCode, event.shortages)
                }
            }
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRouteStr = backStackEntry?.destination?.route ?: WardaRoute.ORDERS.route
    val currentRoute = WardaRoute.entries.firstOrNull { it.route == currentRouteStr } ?: WardaRoute.ORDERS

    val subtitle = when (currentRoute) {
        WardaRoute.ORDERS -> strings.subOrders
        WardaRoute.LEDGER -> strings.subLedger
        WardaRoute.STOCK -> strings.subStock
        WardaRoute.PACKS -> strings.subPacks
        WardaRoute.PROMOS -> strings.subPromos
    }

    WardaTheme(darkTheme = state.settings.isDarkTheme) {
        CompositionLocalProvider(
            LocalWardaStrings provides strings,
            LocalLayoutDirection provides layoutDir
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    topBar = {
                        WardaTopBar(
                            subtitle = subtitle,
                            currentLanguage = state.settings.language,
                            isDarkTheme = state.settings.isDarkTheme,
                            onSelectLanguage = viewModel::setLanguage,
                            onToggleTheme = viewModel::toggleDarkTheme,
                            onOpenStockHistory = { showStockHistory = true },
                            onRequestClearData = { showClearDataConfirm = true },
                            onRestoreSampleData = viewModel::restoreSampleData
                        )
                    },
                    bottomBar = {
                        WardaBottomBar(
                            currentRoute = currentRoute,
                            lowStockCount = state.lowStockCount,
                            onNavigate = { target ->
                                if (currentRoute != target) {
                                    navController.navigate(target.route) {
                                        popUpTo(navController.graph.startDestinationId) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            }
                        )
                    },
                    floatingActionButton = {
                        when (currentRoute) {
                            WardaRoute.ORDERS -> ExtendedFloatingActionButton(
                                onClick = {
                                    editingOrder = null
                                    showOrderModal = true
                                },
                                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                                text = { Text(strings.newOrder) },
                                shape = CircleShape,
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.testTag("fab_new_order")
                            )
                            WardaRoute.LEDGER -> ExtendedFloatingActionButton(
                                onClick = { showManualLedgerModal = true },
                                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                                text = { Text(strings.addEntry) },
                                shape = CircleShape,
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.testTag("fab_add_entry")
                            )
                            WardaRoute.STOCK -> ExtendedFloatingActionButton(
                                onClick = {
                                    editingComponent = null
                                    showComponentModal = true
                                },
                                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                                text = { Text(strings.addComp) },
                                shape = CircleShape,
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.testTag("fab_add_component")
                            )
                            WardaRoute.PROMOS -> ExtendedFloatingActionButton(
                                onClick = {
                                    editingPromo = null
                                    showPromoModal = true
                                },
                                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                                text = { Text(strings.newPromo) },
                                shape = CircleShape,
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.testTag("fab_new_promo")
                            )
                            WardaRoute.PACKS -> Unit
                        }
                    }
                ) { innerPadding ->
                    if (state.isLoading) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = strings.loading,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        NavHost(
                            navController = navController,
                            startDestination = WardaRoute.ORDERS.route,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            composable(WardaRoute.ORDERS.route) {
                                OrdersScreen(
                                    orders = state.orders,
                                    products = state.products,
                                    promos = state.promos,
                                    searchQuery = state.orderSearchQuery,
                                    activeFilter = state.orderFilter,
                                    showEditorModal = showOrderModal,
                                    editingOrder = editingOrder,
                                    onSearchChange = viewModel::updateOrderSearch,
                                    onFilterChange = viewModel::setOrderFilter,
                                    onToggleStage = viewModel::toggleOrderStage,
                                    onToggleStock = { order -> viewModel.toggleOrderStock(order) },
                                    onCopyDm = { order ->
                                        val totalStr = FinanceCalculator.formatMadCompact(
                                            order.financials.totalClientPaysMillimes
                                        )
                                        val dm = strings.buildIgDmMessage(order, totalStr)
                                        copyToClipboard(context, "Warda IG DM", dm)
                                        toastMessage = strings.dmCopied
                                    },
                                    onOpenNewOrder = {
                                        editingOrder = null
                                        showOrderModal = true
                                    },
                                    onOpenEditOrder = { order ->
                                        editingOrder = order
                                        showOrderModal = true
                                    },
                                    onDismissEditor = { showOrderModal = false },
                                    onSaveOrder = { id, name, handle, phone, city, items, notes, sub, cost, fee, courier, disc, lineItems ->
                                        viewModel.saveOrder(
                                            id, name, handle, phone, city, items, notes,
                                            sub, cost, fee, courier, disc, lineItems
                                        )
                                        showOrderModal = false
                                    },
                                    onDeleteOrder = viewModel::deleteOrder
                                )
                            }

                            composable(WardaRoute.LEDGER.route) {
                                ProfitLedgerScreen(
                                    ledgerRows = state.ledgerRows,
                                    activePeriod = state.ledgerPeriod,
                                    showManualModal = showManualLedgerModal,
                                    onPeriodChange = viewModel::setLedgerPeriod,
                                    onDismissModal = { showManualLedgerModal = false },
                                    onAddManualEntry = { isIncome, amt, title ->
                                        viewModel.addManualLedgerEntry(isIncome, amt, title)
                                        showManualLedgerModal = false
                                    },
                                    onDeleteManualEntry = viewModel::deleteManualLedgerEntry
                                )
                            }

                            composable(WardaRoute.STOCK.route) {
                                ComponentsStockScreen(
                                    components = state.components,
                                    activeFilter = state.stockFilter,
                                    showEditorModal = showComponentModal,
                                    editingComponent = editingComponent,
                                    onFilterChange = viewModel::setStockFilter,
                                    onAdjustStock = viewModel::adjustComponentStock,
                                    onOpenEditComponent = { comp ->
                                        editingComponent = comp
                                        showComponentModal = true
                                    },
                                    onDismissEditor = { showComponentModal = false },
                                    onSaveComponent = { id, name, cat, unit, pSize, pPrice, qty, alert ->
                                        viewModel.saveComponent(id, name, cat, unit, pSize, pPrice, qty, alert)
                                        showComponentModal = false
                                    },
                                    onDeleteComponent = viewModel::deleteComponent
                                )
                            }

                            composable(WardaRoute.PACKS.route) {
                                PackCalculatorScreen(
                                    products = state.products,
                                    components = state.components,
                                    activeProduct = state.activeProduct,
                                    batchSize = state.batchSize,
                                    onSelectProduct = viewModel::selectProduct,
                                    onIncrementBatch = viewModel::incrementBatch,
                                    onDecrementBatch = viewModel::decrementBatch,
                                    onSaveFormula = viewModel::saveProductFormula,
                                    onDeleteFormula = viewModel::deleteProductFormula
                                )
                            }

                            composable(WardaRoute.PROMOS.route) {
                                PromoPacksScreen(
                                    promos = state.promos,
                                    products = state.products,
                                    components = state.components,
                                    showEditorModal = showPromoModal,
                                    editingPromo = editingPromo,
                                    onCopyPromoPost = { promo ->
                                        val promoStr = FinanceCalculator.formatMadCompact(promo.promoPriceMillimes)
                                        val regStr = FinanceCalculator.formatMadCompact(promo.computedRegularValueMillimes)
                                        val packsPart = promo.products.joinToString(", ") { "${it.quantity}× ${it.product.name}" }
                                        val bonusPart = promo.bonusComponents.joinToString(", ") { "${it.quantity}× ${it.component.name}" }
                                        val includes = listOf(packsPart, bonusPart).filter { it.isNotBlank() }.joinToString(" + ")
                                        val txt = strings.buildIgPromoPost(promo, promoStr, regStr, includes)
                                        copyToClipboard(context, "Warda IG Promo", txt)
                                        toastMessage = strings.postCopied
                                    },
                                    onOpenEditPromo = { promo ->
                                        editingPromo = promo
                                        showPromoModal = true
                                    },
                                    onDismissEditor = { showPromoModal = false },
                                    onSavePromo = { id, title, desc, price, reg, prods, bonus ->
                                        viewModel.savePromoPack(id, title, desc, price, reg, prods, bonus)
                                        showPromoModal = false
                                    },
                                    onDeletePromo = viewModel::deletePromoPack
                                )
                            }
                        }
                    }
                }

                // Stitch-style inverseSurface Toast overlay
                AnimatedVisibility(
                    visible = toastMessage != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 100.dp, start = 24.dp, end = 24.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.inverseSurface,
                        shape = MaterialTheme.shapes.large,
                        shadowElevation = 6.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = toastMessage.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.inverseOnSurface
                            )
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.inversePrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            shortagePrompt?.let { (orderId, orderCode, shortages) ->
                StockShortageDialog(
                    orderCode = orderCode,
                    shortages = shortages,
                    onDeductAnyway = {
                        state.orders.firstOrNull { it.id == orderId }?.let { target ->
                            viewModel.toggleOrderStock(target, allowNegative = true)
                        }
                        shortagePrompt = null
                    },
                    onDismiss = { shortagePrompt = null }
                )
            }

            if (showStockHistory) {
                StockHistorySheet(
                    movements = state.stockMovements,
                    onDismiss = { showStockHistory = false }
                )
            }

            if (showClearDataConfirm) {
                WardaConfirmDialog(
                    title = strings.confirmClearDataTitle,
                    message = strings.confirmClearDataMsg,
                    confirmLabel = strings.delete,
                    isDestructive = true,
                    onConfirm = {
                        viewModel.clearAllData()
                        showClearDataConfirm = false
                    },
                    onDismiss = { showClearDataConfirm = false }
                )
            }
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
}
