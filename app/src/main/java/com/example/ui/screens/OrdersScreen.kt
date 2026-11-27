package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.OutdoorGrill
import androidx.compose.material.icons.filled.AllInbox
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.CustomerOrder
import com.example.domain.FinanceCalculator
import com.example.domain.OrderFilter
import com.example.domain.OrderLineItem
import com.example.domain.OrderStatusStage
import com.example.domain.ProductFormula
import com.example.domain.PromoPackDetail
import com.example.localization.LocalWardaStrings
import com.example.ui.components.WardaConfirmDialog
import com.example.ui.theme.MonoMediumStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OrdersScreen(
    orders: List<CustomerOrder>,
    products: List<ProductFormula>,
    promos: List<PromoPackDetail>,
    searchQuery: String,
    activeFilter: OrderFilter,
    showEditorModal: Boolean,
    editingOrder: CustomerOrder?,
    onSearchChange: (String) -> Unit,
    onFilterChange: (OrderFilter) -> Unit,
    onToggleStage: (Long, OrderStatusStage) -> Unit,
    onToggleStock: (CustomerOrder) -> Unit,
    onCopyDm: (CustomerOrder) -> Unit,
    onOpenNewOrder: () -> Unit,
    onOpenEditOrder: (CustomerOrder) -> Unit,
    onDismissEditor: () -> Unit,
    onSaveOrder: (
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
    ) -> Unit,
    onDeleteOrder: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalWardaStrings.current
    var pendingDeleteOrder by remember { mutableStateOf<CustomerOrder?>(null) }

    val activeCount = remember(orders) { orders.count { !it.isCompleted } }
    val unpaidCount = remember(orders) { orders.count { !it.isPaid } }
    val totalEstProfit = remember(orders) { orders.sumOf { it.financials.netProfitMillimes } }

    val filteredOrders = remember(orders, activeFilter, searchQuery) {
        val q = searchQuery.trim().lowercase()
        orders.filter { o ->
            val matchesFilter = when (activeFilter) {
                OrderFilter.ALL -> true
                OrderFilter.IN_PROGRESS -> !o.isCompleted
                OrderFilter.BAKING -> o.isBaking && !o.isPacked
                OrderFilter.UNPAID -> !o.isPaid
                OrderFilter.COMPLETED -> o.isCompleted
            }
            val matchesSearch = q.isEmpty() ||
                o.customerName.lowercase().contains(q) ||
                o.instagramHandle.lowercase().contains(q) ||
                o.orderCode.lowercase().contains(q) ||
                o.cityAddress.lowercase().contains(q)
            matchesFilter && matchesSearch
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Quick Glance Summary Strip
            item(key = "summary_strip") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SummaryPulseCard(
                        label = s.pulseActive,
                        value = activeCount.toString(),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryPulseCard(
                        label = s.pulseUnpaid,
                        value = unpaidCount.toString(),
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        labelColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryPulseCard(
                        label = s.pulseProfit,
                        value = "${FinanceCalculator.formatMadCompact(totalEstProfit)} ${s.currency}",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        labelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Search & Filter Section
            item(key = "search_and_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = {
                            Text(
                                text = s.searchPlaceholder,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = s.close
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = CircleShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("orders_search_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val filterItems = listOf(
                            OrderFilter.ALL to "${s.filterAll} (${orders.size})",
                            OrderFilter.IN_PROGRESS to s.filterProgress,
                            OrderFilter.BAKING to s.filterBaking,
                            OrderFilter.UNPAID to s.filterUnpaid,
                            OrderFilter.COMPLETED to s.filterCompleted
                        )
                        filterItems.forEach { (filter, label) ->
                            val selected = activeFilter == filter
                            FilterPill(
                                label = label,
                                selected = selected,
                                onClick = { onFilterChange(filter) },
                                tag = "order_filter_${filter.name.lowercase()}"
                            )
                        }
                    }
                }
            }

            // Orders Feed or Empty State
            if (filteredOrders.isEmpty()) {
                item(key = "empty_orders") {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SearchOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = s.emptyOrdersMsg,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            if (orders.isEmpty()) {
                                Text(
                                    text = s.emptyOrdersHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            } else {
                items(filteredOrders, key = { it.id }) { order ->
                    OrderCard(
                        order = order,
                        onToggleStage = { stage -> onToggleStage(order.id, stage) },
                        onToggleStock = { onToggleStock(order) },
                        onCopyDm = { onCopyDm(order) },
                        onEdit = { onOpenEditOrder(order) },
                        onRequestDelete = { pendingDeleteOrder = order }
                    )
                }
            }
        }
    }

    pendingDeleteOrder?.let { target ->
        WardaConfirmDialog(
            title = "${s.confirmDeleteOrderTitle} (${target.orderCode})",
            message = s.confirmDeleteOrderMsg,
            confirmLabel = s.delete,
            isDestructive = true,
            onConfirm = {
                onDeleteOrder(target.id)
                pendingDeleteOrder = null
            },
            onDismiss = { pendingDeleteOrder = null }
        )
    }

    if (showEditorModal) {
        OrderEditorSheet(
            editingOrder = editingOrder,
            products = products,
            promos = promos,
            onDismiss = onDismissEditor,
            onSave = onSaveOrder
        )
    }
}

@Composable
private fun SummaryPulseCard(
    label: String,
    value: String,
    containerColor: Color,
    contentColor: Color,
    labelColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        shape = MaterialTheme.shapes.small,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surfaceContainerLow,
        shape = CircleShape,
        modifier = modifier
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(tag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrderCard(
    order: CustomerOrder,
    onToggleStage: (OrderStatusStage) -> Unit,
    onToggleStock: () -> Unit,
    onCopyDm: () -> Unit,
    onEdit: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val s = LocalWardaStrings.current
    val fin = order.financials
    val profitColor = if (fin.netProfitMillimes >= 0) MaterialTheme.colorScheme.secondary
    else MaterialTheme.colorScheme.error

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = MaterialTheme.shapes.large,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("order_card_${order.orderCode}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = order.orderCode,
                            style = MonoMediumStyle,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = s.formatRelativeTime(order.createdAtEpochMs),
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = order.customerName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${order.instagramHandle} • ${order.cityAddress}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = CircleShape,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onEdit)
                            .testTag("edit_order_${order.orderCode}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "${s.edit} ${order.orderCode}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = CircleShape,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onRequestDelete)
                            .testTag("delete_order_${order.orderCode}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "${s.delete} ${order.orderCode}",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Items & Notes Box
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = order.itemsSummary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (order.notes.isNotBlank()) {
                        Text(
                            text = order.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 4 Interactive Status Chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StageChip(
                    label = s.baking,
                    icon = Icons.Filled.OutdoorGrill,
                    active = order.isBaking,
                    onClick = { onToggleStage(OrderStatusStage.BAKING) },
                    tag = "stage_baking_${order.orderCode}"
                )
                StageChip(
                    label = s.packed,
                    icon = Icons.Filled.AllInbox,
                    active = order.isPacked,
                    onClick = { onToggleStage(OrderStatusStage.PACKED) },
                    tag = "stage_packed_${order.orderCode}"
                )
                StageChip(
                    label = s.delivered,
                    icon = Icons.Filled.LocalShipping,
                    active = order.isDelivered,
                    onClick = { onToggleStage(OrderStatusStage.DELIVERED) },
                    tag = "stage_delivered_${order.orderCode}"
                )
                StageChip(
                    label = s.paid,
                    icon = Icons.Filled.Payments,
                    active = order.isPaid,
                    onClick = { onToggleStage(OrderStatusStage.PAID) },
                    tag = "stage_paid_${order.orderCode}"
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            // Financials
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = s.clientPays,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${FinanceCalculator.formatMadCompact(fin.totalClientPaysMillimes)} ${s.currency}",
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = s.netProfit,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${FinanceCalculator.formatMadCompact(fin.netProfitMillimes, showPlus = true)} ${s.currency}",
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        color = profitColor
                    )
                }
            }

            // Action Buttons (Deduct/Restore Stock & Copy IG DM)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val stockBg = if (order.stockDeducted) MaterialTheme.colorScheme.tertiaryContainer
                else MaterialTheme.colorScheme.secondaryContainer
                val stockFg = if (order.stockDeducted) MaterialTheme.colorScheme.onTertiaryContainer
                else MaterialTheme.colorScheme.onSecondaryContainer

                Button(
                    onClick = onToggleStock,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = stockBg,
                        contentColor = stockFg
                    ),
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("toggle_stock_${order.orderCode}")
                ) {
                    Icon(
                        imageVector = if (order.stockDeducted) Icons.AutoMirrored.Filled.Undo else Icons.Filled.Inventory2,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(
                        text = if (order.stockDeducted) s.restoreStock else s.deductStock,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = onCopyDm,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("copy_dm_${order.orderCode}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(
                        text = s.copyDm,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun StageChip(
    label: String,
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        color = if (active) MaterialTheme.colorScheme.secondaryContainer
        else MaterialTheme.colorScheme.surfaceContainer,
        shape = CircleShape,
        modifier = Modifier
            .clip(CircleShape)
            .clickable(role = Role.Checkbox, onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) MaterialTheme.colorScheme.onSecondaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (active) MaterialTheme.colorScheme.onSecondaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OrderEditorSheet(
    editingOrder: CustomerOrder?,
    products: List<ProductFormula>,
    promos: List<PromoPackDetail>,
    onDismiss: () -> Unit,
    onSave: (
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
    ) -> Unit
) {
    val s = LocalWardaStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember(editingOrder) { mutableStateOf(editingOrder?.customerName ?: "") }
    var handle by remember(editingOrder) { mutableStateOf(editingOrder?.instagramHandle ?: "") }
    var phone by remember(editingOrder) { mutableStateOf(editingOrder?.phone ?: "") }
    var city by remember(editingOrder) { mutableStateOf(editingOrder?.cityAddress ?: "") }
    var itemsSummary by remember(editingOrder) { mutableStateOf(editingOrder?.itemsSummary ?: "") }
    var subtotalStr by remember(editingOrder) {
        mutableStateOf(
            if (editingOrder != null) FinanceCalculator.formatMadCompact(editingOrder.subtotalMillimes)
            else "180"
        )
    }
    var packCostStr by remember(editingOrder) {
        mutableStateOf(
            if (editingOrder != null) FinanceCalculator.formatMadCompact(editingOrder.packCostSnapshotMillimes)
            else "88"
        )
    }
    var clientFeeStr by remember(editingOrder) {
        mutableStateOf(
            if (editingOrder != null) FinanceCalculator.formatMadCompact(editingOrder.clientFeeMillimes)
            else "25"
        )
    }
    var courierCostStr by remember(editingOrder) {
        mutableStateOf(
            if (editingOrder != null) FinanceCalculator.formatMadCompact(editingOrder.courierCostMillimes)
            else "25"
        )
    }
    var discountStr by remember(editingOrder) {
        mutableStateOf(
            if (editingOrder != null) FinanceCalculator.formatMadCompact(editingOrder.discountMillimes)
            else "0"
        )
    }
    var notes by remember(editingOrder) { mutableStateOf(editingOrder?.notes ?: "") }

    // Catalog quantities for structured OrderLineItems + automatic calculation
    val selectedProdQty = remember(editingOrder) {
        mutableStateMapOf<Long, Int>().apply {
            editingOrder?.lineItems?.forEach { li ->
                if (li.productId != null && li.quantity > 0) put(li.productId, li.quantity)
            }
        }
    }
    val selectedPromoQty = remember(editingOrder) {
        mutableStateMapOf<Long, Int>().apply {
            editingOrder?.lineItems?.forEach { li ->
                if (li.promoId != null && li.quantity > 0) put(li.promoId, li.quantity)
            }
        }
    }

    fun syncFromCatalog() {
        val parts = mutableListOf<String>()
        var sub = 0L
        var cost = 0L
        products.forEach { p ->
            val q = selectedProdQty[p.id] ?: 0
            if (q > 0) {
                parts.add("${q}× ${p.name}")
                sub += p.sellPriceMillimes * q
                cost += p.unitTotalCostMillimes * q
            }
        }
        promos.forEach { pr ->
            val q = selectedPromoQty[pr.id] ?: 0
            if (q > 0) {
                parts.add("${q}× ${pr.title}")
                sub += pr.promoPriceMillimes * q
                cost += pr.totalCostMillimes * q
            }
        }
        if (parts.isNotEmpty()) {
            itemsSummary = parts.joinToString(", ")
            subtotalStr = FinanceCalculator.formatMadCompact(sub)
            packCostStr = FinanceCalculator.formatMadCompact(cost)
        }
    }

    var validationError by remember { mutableStateOf<String?>(null) }

    val subM = FinanceCalculator.parseMadInputToMillimes(subtotalStr) ?: 0L
    val costM = FinanceCalculator.parseMadInputToMillimes(packCostStr) ?: 0L
    val feeM = FinanceCalculator.parseMadInputToMillimes(clientFeeStr) ?: 0L
    val courierM = FinanceCalculator.parseMadInputToMillimes(courierCostStr) ?: 0L
    val discM = FinanceCalculator.parseMadInputToMillimes(discountStr) ?: 0L
    val preview = FinanceCalculator.calculateOrderFinancials(subM, costM, feeM, courierM, discM)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = editingOrder?.orderCode ?: s.newOrder,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = s.close)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            if (validationError != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(s.lblName) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("order_field_name")
                )
                OutlinedTextField(
                    value = handle,
                    onValueChange = { handle = it },
                    label = { Text(s.lblHandle) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("order_field_handle")
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(s.lblPhone) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = city,
                    onValueChange = { city = it },
                    label = { Text(s.lblCity) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("order_field_city")
                )
            }

            // Quick-pick from Catalog (Products & Promos) for automatic cost & stock linking
            if (products.isNotEmpty() || promos.isNotEmpty()) {
                Text(
                    text = s.lblPickCatalog,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        products.forEach { prod ->
                            val q = selectedProdQty[prod.id] ?: 0
                            CatalogStepperRow(
                                title = prod.name,
                                subtitle = "${FinanceCalculator.formatMadCompact(prod.sellPriceMillimes)} ${s.currency}",
                                quantity = q,
                                onDecrement = {
                                    if (q > 0) {
                                        selectedProdQty[prod.id] = q - 1
                                        syncFromCatalog()
                                    }
                                },
                                onIncrement = {
                                    selectedProdQty[prod.id] = q + 1
                                    syncFromCatalog()
                                }
                            )
                        }
                        promos.forEach { promo ->
                            val q = selectedPromoQty[promo.id] ?: 0
                            CatalogStepperRow(
                                title = promo.title,
                                subtitle = "${FinanceCalculator.formatMadCompact(promo.promoPriceMillimes)} ${s.currency}",
                                quantity = q,
                                onDecrement = {
                                    if (q > 0) {
                                        selectedPromoQty[promo.id] = q - 1
                                        syncFromCatalog()
                                    }
                                },
                                onIncrement = {
                                    selectedPromoQty[promo.id] = q + 1
                                    syncFromCatalog()
                                }
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = itemsSummary,
                onValueChange = { itemsSummary = it },
                label = { Text(s.lblItems) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("order_field_items")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = subtotalStr,
                    onValueChange = { subtotalStr = it },
                    label = { Text(s.lblSubtotal) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    textStyle = MonoMediumStyle,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = packCostStr,
                    onValueChange = { packCostStr = it },
                    label = { Text(s.lblPackCost) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    textStyle = MonoMediumStyle,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = clientFeeStr,
                    onValueChange = { clientFeeStr = it },
                    label = { Text(s.lblClientFee) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    textStyle = MonoMediumStyle,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = courierCostStr,
                    onValueChange = { courierCostStr = it },
                    label = { Text(s.lblCourierCost) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    textStyle = MonoMediumStyle,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = discountStr,
                    onValueChange = { discountStr = it },
                    label = { Text(s.lblDiscount) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    textStyle = MonoMediumStyle,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(s.lblNotes) },
                modifier = Modifier.fillMaxWidth()
            )

            // Live Financial Preview
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = s.lblTotalPays,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${FinanceCalculator.formatMadCompact(preview.totalClientPaysMillimes)} ${s.currency}",
                            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = s.lblEstProfit,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${FinanceCalculator.formatMadCompact(preview.netProfitMillimes, showPlus = true)} ${s.currency}",
                            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                            color = if (preview.netProfitMillimes >= 0) MaterialTheme.colorScheme.secondary
                            else MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Button(
                onClick = {
                    val parsedSub = FinanceCalculator.parseMadInputToMillimes(subtotalStr)
                    val parsedCost = FinanceCalculator.parseMadInputToMillimes(packCostStr)
                    val parsedFee = FinanceCalculator.parseMadInputToMillimes(clientFeeStr)
                    val parsedCourier = FinanceCalculator.parseMadInputToMillimes(courierCostStr)
                    val parsedDisc = FinanceCalculator.parseMadInputToMillimes(discountStr)

                    when {
                        name.isBlank() || handle.isBlank() || city.isBlank() || itemsSummary.isBlank() -> {
                            validationError = s.validationRequired
                        }
                        parsedSub == null || parsedCost == null || parsedFee == null ||
                            parsedCourier == null || parsedDisc == null -> {
                            validationError = s.validationPositiveNumber
                        }
                        else -> {
                            val lineItems = buildList {
                                products.forEach { p ->
                                    val q = selectedProdQty[p.id] ?: 0
                                    if (q > 0) {
                                        add(
                                            OrderLineItem(
                                                productId = p.id,
                                                label = p.name,
                                                quantity = q,
                                                unitSellSnapshotMillimes = p.sellPriceMillimes,
                                                unitCostSnapshotMillimes = p.unitTotalCostMillimes
                                            )
                                        )
                                    }
                                }
                                promos.forEach { pr ->
                                    val q = selectedPromoQty[pr.id] ?: 0
                                    if (q > 0) {
                                        add(
                                            OrderLineItem(
                                                promoId = pr.id,
                                                label = pr.title,
                                                quantity = q,
                                                unitSellSnapshotMillimes = pr.promoPriceMillimes,
                                                unitCostSnapshotMillimes = pr.totalCostMillimes
                                            )
                                        )
                                    }
                                }
                            }
                            onSave(
                                editingOrder?.id,
                                name,
                                if (handle.trim().startsWith("@")) handle else "@${handle.trim()}",
                                phone,
                                city,
                                itemsSummary,
                                notes,
                                parsedSub,
                                parsedCost,
                                parsedFee,
                                parsedCourier,
                                parsedDisc,
                                lineItems
                            )
                        }
                    }
                },
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_order_button")
            ) {
                Text(s.saveOrder, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun CatalogStepperRow(
    title: String,
    subtitle: String,
    quantity: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = CircleShape,
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDecrement)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Remove,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = quantity.toString(),
                style = MonoMediumStyle,
                color = MaterialTheme.colorScheme.onSurface
            )
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = CircleShape,
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onIncrement)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
