package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.ComponentCategory
import com.example.domain.ComponentItem
import com.example.domain.FinanceCalculator
import com.example.domain.MeasurementUnit
import com.example.domain.StockAdjustmentMode
import com.example.domain.StockFilter
import com.example.localization.LocalWardaStrings
import com.example.ui.components.WardaConfirmDialog
import com.example.ui.theme.MonoMediumStyle

@Composable
fun ComponentsStockScreen(
    components: List<ComponentItem>,
    activeFilter: StockFilter,
    showEditorModal: Boolean,
    editingComponent: ComponentItem?,
    onFilterChange: (StockFilter) -> Unit,
    onAdjustStock: (componentId: Long, mode: StockAdjustmentMode, value: Int) -> Unit,
    onOpenEditComponent: (ComponentItem) -> Unit,
    onDismissEditor: () -> Unit,
    onSaveComponent: (
        existingId: Long?,
        name: String,
        category: ComponentCategory,
        unit: MeasurementUnit,
        packSize: Int,
        packPriceMillimes: Long,
        quantityOnHand: Int,
        manualAlertThreshold: Int?
    ) -> Unit,
    onDeleteComponent: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalWardaStrings.current
    var qtyTarget by remember { mutableStateOf<ComponentItem?>(null) }
    var deleteTarget by remember { mutableStateOf<ComponentItem?>(null) }

    val lowCount = remember(components) { components.count { it.isLowStock } }
    val filtered = remember(components, activeFilter) {
        components.filter { c ->
            when (activeFilter) {
                StockFilter.ALL -> true
                StockFilter.LOW_ALERTS -> c.isLowStock
                StockFilter.INGREDIENT -> c.category == ComponentCategory.INGREDIENT
                StockFilter.PACKAGING -> c.category == ComponentCategory.PACKAGING
                StockFilter.OTHER -> c.category == ComponentCategory.OTHER
            }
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Manual Low-Stock Alerts Banner
            if (lowCount > 0) {
                item(key = "low_stock_banner") {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.extraLarge,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("low_stock_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Warning,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Column {
                                    Text(
                                        text = s.alertTitle(lowCount),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Text(
                                        text = s.alertSub,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                            Button(
                                onClick = { onFilterChange(StockFilter.LOW_ALERTS) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                ),
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("banner_filter_alerts_button")
                            ) {
                                Text(s.viewAlerts, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            // Category & Low-Alert Filter Pills
            item(key = "stock_filters") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val filters = listOf(
                        StockFilter.ALL to s.catAll,
                        StockFilter.LOW_ALERTS to s.catLow,
                        StockFilter.INGREDIENT to s.catIng,
                        StockFilter.PACKAGING to s.catPack,
                        StockFilter.OTHER to s.catOther
                    )
                    filters.forEach { (f, label) ->
                        FilterPill(
                            label = label,
                            selected = activeFilter == f,
                            onClick = { onFilterChange(f) },
                            tag = "stock_filter_${f.name.lowercase()}"
                        )
                    }
                }
            }

            // Stock List or Empty State
            if (filtered.isEmpty()) {
                item(key = "empty_stock") {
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
                                imageVector = Icons.Filled.Inventory2,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = s.emptyStockMsg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { comp ->
                    StockComponentCard(
                        component = comp,
                        onModifyQty = { qtyTarget = comp },
                        onEdit = { onOpenEditComponent(comp) },
                        onRequestDelete = { deleteTarget = comp }
                    )
                }
            }
        }
    }

    qtyTarget?.let { target ->
        // Keep reading latest state for target if updated
        val liveTarget = components.firstOrNull { it.id == target.id } ?: target
        ModifyQuantitySheet(
            component = liveTarget,
            onDismiss = { qtyTarget = null },
            onAdjust = { mode, value ->
                onAdjustStock(liveTarget.id, mode, value)
                qtyTarget = null
            }
        )
    }

    deleteTarget?.let { target ->
        WardaConfirmDialog(
            title = "${s.confirmDeleteCompTitle} (${target.name})",
            message = s.confirmDeleteCompMsg,
            confirmLabel = s.delete,
            isDestructive = true,
            onConfirm = {
                onDeleteComponent(target.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }

    if (showEditorModal) {
        ComponentEditorSheet(
            editing = editingComponent,
            onDismiss = onDismissEditor,
            onSave = onSaveComponent
        )
    }
}

@Composable
private fun StockComponentCard(
    component: ComponentItem,
    onModifyQty: () -> Unit,
    onEdit: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val s = LocalWardaStrings.current
    val low = component.isLowStock
    val unitStr = s.unitLabel(component.unit)

    Surface(
        color = if (low) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
        else MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = MaterialTheme.shapes.large,
        border = if (low) BorderStroke(1.dp, MaterialTheme.colorScheme.error) else null,
        shadowElevation = if (low) 0.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("stock_card_${component.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = s.categoryLabel(component.category),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = component.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "${component.quantityOnHand} $unitStr",
                    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                    color = if (low) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val packPriceStr = FinanceCalculator.formatMadCompact(component.packPriceMillimes)
                Text(
                    text = "${component.packSize}$unitStr / $packPriceStr ${s.currency} (${component.unitCostMadFormatted}/$unitStr)",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                val alertText = if (component.manualAlertThreshold != null) {
                    "${s.manualAlert}: ≤ ${component.manualAlertThreshold} $unitStr"
                } else {
                    s.noAlert
                }
                Text(
                    text = alertText,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = if (low) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = CircleShape,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onEdit)
                            .testTag("edit_comp_${component.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = s.edit,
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
                            .testTag("delete_comp_${component.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = s.delete,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Button(
                    onClick = onModifyQty,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("modify_qty_${component.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(s.modifyQty, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModifyQuantitySheet(
    component: ComponentItem,
    onDismiss: () -> Unit,
    onAdjust: (StockAdjustmentMode, Int) -> Unit
) {
    val s = LocalWardaStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val unitStr = s.unitLabel(component.unit)

    var deltaStr by remember { mutableStateOf("") }
    var exactStr by remember(component) { mutableStateOf(component.quantityOnHand.toString()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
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
                    text = component.name,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = s.close)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            Text(
                text = "${s.currentLabel}: ${component.quantityOnHand} $unitStr • ${s.packLabel}: ${component.packSize} $unitStr",
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Option 1: +1 Bought Pack
            Button(
                onClick = { onAdjust(StockAdjustmentMode.PLUS_PACK, component.packSize) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                ),
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("btn_plus_pack")
            ) {
                Icon(Icons.Filled.AddBox, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text(
                    text = "${s.plusBoughtPack} (+${component.packSize} $unitStr)",
                    style = MaterialTheme.typography.labelLarge
                )
            }

            // Option 2: Delta +/-
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = deltaStr,
                        onValueChange = { deltaStr = it },
                        placeholder = { Text(s.deltaPlaceholder, style = MaterialTheme.typography.bodySmall) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        textStyle = MonoMediumStyle,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val d = deltaStr.trim().toIntOrNull()
                            if (d != null && d != 0) onAdjust(StockAdjustmentMode.DELTA, d)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        shape = CircleShape,
                        modifier = Modifier.testTag("btn_apply_delta")
                    ) {
                        Text(s.applyDelta, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            // Option 3: Set Exact
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = exactStr,
                        onValueChange = { exactStr = it },
                        placeholder = { Text(s.exactPlaceholder, style = MaterialTheme.typography.bodySmall) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        textStyle = MonoMediumStyle,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val ex = exactStr.trim().toIntOrNull()
                            if (ex != null && ex >= 0) onAdjust(StockAdjustmentMode.SET_EXACT, ex)
                        },
                        shape = CircleShape,
                        modifier = Modifier.testTag("btn_set_exact")
                    ) {
                        Text(s.setExact, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ComponentEditorSheet(
    editing: ComponentItem?,
    onDismiss: () -> Unit,
    onSave: (
        existingId: Long?,
        name: String,
        category: ComponentCategory,
        unit: MeasurementUnit,
        packSize: Int,
        packPriceMillimes: Long,
        quantityOnHand: Int,
        manualAlertThreshold: Int?
    ) -> Unit
) {
    val s = LocalWardaStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember(editing) { mutableStateOf(editing?.name ?: "") }
    var category by remember(editing) { mutableStateOf(editing?.category ?: ComponentCategory.INGREDIENT) }
    var unit by remember(editing) { mutableStateOf(editing?.unit ?: MeasurementUnit.GRAMS) }
    var packSizeStr by remember(editing) { mutableStateOf(editing?.packSize?.toString() ?: "1000") }
    var packPriceStr by remember(editing) {
        mutableStateOf(
            if (editing != null) FinanceCalculator.formatMadCompact(editing.packPriceMillimes) else "100"
        )
    }
    var qtyStr by remember(editing) { mutableStateOf(editing?.quantityOnHand?.toString() ?: "0") }
    var alertStr by remember(editing) { mutableStateOf(editing?.manualAlertThreshold?.toString() ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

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
                    text = if (editing == null) s.addComp else s.editComp,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = s.close)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            if (errorMsg != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(s.compNameLbl) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("comp_name_input")
            )

            Text(
                text = s.compCategoryLbl,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ComponentCategory.entries.forEach { cat ->
                    FilterPill(
                        label = s.categoryLabel(cat),
                        selected = category == cat,
                        onClick = { category = cat },
                        tag = "comp_cat_${cat.key.lowercase()}"
                    )
                }
            }

            Text(
                text = s.compUnitLbl,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MeasurementUnit.entries.forEach { u ->
                    FilterPill(
                        label = s.unitLabel(u),
                        selected = unit == u,
                        onClick = { unit = u },
                        tag = "comp_unit_${u.symbol}"
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = packSizeStr,
                    onValueChange = { packSizeStr = it },
                    label = { Text(s.compPackSizeLbl) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    textStyle = MonoMediumStyle,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = packPriceStr,
                    onValueChange = { packPriceStr = it },
                    label = { Text(s.compPackPriceLbl) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    textStyle = MonoMediumStyle,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = qtyStr,
                    onValueChange = { qtyStr = it },
                    label = { Text(s.compQtyLbl) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    textStyle = MonoMediumStyle,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = alertStr,
                    onValueChange = { alertStr = it },
                    label = { Text(s.compAlertThresholdLbl) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    textStyle = MonoMediumStyle,
                    modifier = Modifier.weight(1f)
                )
            }

            Button(
                onClick = {
                    val pSize = packSizeStr.trim().toIntOrNull()
                    val pPrice = FinanceCalculator.parseMadInputToMillimes(packPriceStr)
                    val qty = qtyStr.trim().toIntOrNull()
                    val alert = if (alertStr.isBlank()) null else alertStr.trim().toIntOrNull()

                    when {
                        name.isBlank() -> errorMsg = s.validationRequired
                        pSize == null || pSize <= 0 || pPrice == null || qty == null || qty < 0 -> {
                            errorMsg = s.validationPositiveNumber
                        }
                        alertStr.isNotBlank() && (alert == null || alert < 0) -> {
                            errorMsg = s.validationPositiveNumber
                        }
                        else -> {
                            onSave(editing?.id, name, category, unit, pSize, pPrice, qty, alert)
                        }
                    }
                },
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_component_button")
            ) {
                Text(s.saveComp, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
