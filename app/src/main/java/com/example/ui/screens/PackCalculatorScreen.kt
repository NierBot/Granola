package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PrecisionManufacturing
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.ComponentItem
import com.example.domain.FinanceCalculator
import com.example.domain.ProductFormula
import com.example.localization.LocalWardaStrings
import com.example.ui.components.WardaConfirmDialog
import com.example.ui.theme.MonoMediumStyle

@Composable
fun PackCalculatorScreen(
    products: List<ProductFormula>,
    components: List<ComponentItem>,
    activeProduct: ProductFormula?,
    batchSize: Int,
    onSelectProduct: (Long) -> Unit,
    onIncrementBatch: () -> Unit,
    onDecrementBatch: () -> Unit,
    onSaveFormula: (
        existingId: Long?,
        name: String,
        sellPriceMillimes: Long,
        overheadPerPackMillimes: Long,
        ingredients: List<Pair<Long, Int>>
    ) -> Unit,
    onDeleteFormula: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalWardaStrings.current
    var showFormulaModal by remember { mutableStateOf(false) }
    var editingFormula by remember { mutableStateOf<ProductFormula?>(null) }
    var deleteTarget by remember { mutableStateOf<ProductFormula?>(null) }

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
            // Pack Formula Selector Chips + Add Formula Chip
            item(key = "pack_selector") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    products.forEach { prod ->
                        FilterPill(
                            label = prod.name,
                            selected = activeProduct?.id == prod.id,
                            onClick = { onSelectProduct(prod.id) },
                            tag = "pack_chip_${prod.id}"
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = CircleShape,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                editingFormula = null
                                showFormulaModal = true
                            }
                            .testTag("add_formula_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = s.newFormula,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            if (activeProduct == null) {
                item(key = "empty_formulas") {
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
                                imageVector = Icons.Filled.Calculate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = s.emptyFormulasMsg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                val unitCost = activeProduct.unitTotalCostMillimes
                val batchCost = unitCost * batchSize
                val batchProfit = (activeProduct.sellPriceMillimes - unitCost) * batchSize
                val marginPct = FinanceCalculator.calculateMarginPercent(
                    activeProduct.sellPriceMillimes,
                    unitCost
                )
                val limitingName = activeProduct.limitingIngredient?.component?.name ?: "-"

                // Batch Simulator Card
                item(key = "batch_simulator") {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        shape = MaterialTheme.shapes.large,
                        shadowElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = activeProduct.name,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    val sellStr = FinanceCalculator.formatMadCompact(activeProduct.sellPriceMillimes)
                                    val ovStr = FinanceCalculator.formatMadCompact(activeProduct.overheadPerPackMillimes)
                                    Text(
                                        text = "${s.sellLabel}: $sellStr ${s.currency} • ${s.overheadLabel}: $ovStr ${s.currency}${s.perPackSuffix}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    IconButton(
                                        onClick = {
                                            editingFormula = activeProduct
                                            showFormulaModal = true
                                        },
                                        modifier = Modifier.testTag("edit_formula_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = s.edit,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { deleteTarget = activeProduct },
                                        modifier = Modifier.testTag("delete_formula_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = s.delete,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            // Batch Stepper Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = CircleShape
                                ) {
                                    Row(
                                        modifier = Modifier.padding(4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                            shape = CircleShape,
                                            shadowElevation = 1.dp,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .clickable(onClick = onDecrementBatch)
                                                .testTag("pack_step_minus")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Filled.Remove,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }

                                        Text(
                                            text = batchSize.toString(),
                                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier
                                                .padding(horizontal = 6.dp)
                                                .testTag("pack_batch_n")
                                        )

                                        Surface(
                                            color = MaterialTheme.colorScheme.primary,
                                            shape = CircleShape,
                                            shadowElevation = 1.dp,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .clickable(onClick = onIncrementBatch)
                                                .testTag("pack_step_plus")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Filled.Add,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 3 KPIs
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PackKpiBox(
                                    label = s.unitCost,
                                    value = "${FinanceCalculator.formatMad(unitCost, 1)} ${s.currency}",
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                PackKpiBox(
                                    label = s.totalProfit,
                                    value = "${FinanceCalculator.formatMad(batchProfit, 0, showPlus = true)} ${s.currency}",
                                    containerColor = if (batchProfit >= 0) MaterialTheme.colorScheme.secondaryContainer
                                    else MaterialTheme.colorScheme.errorContainer,
                                    contentColor = if (batchProfit >= 0) MaterialTheme.colorScheme.onSecondaryContainer
                                    else MaterialTheme.colorScheme.onErrorContainer,
                                    labelColor = if (batchProfit >= 0) MaterialTheme.colorScheme.onSecondaryContainer
                                    else MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                PackKpiBox(
                                    label = s.marginPct,
                                    value = "${marginPct.toPlainString()}%",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    labelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            // Max Buildable Now
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PrecisionManufacturing,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = s.maxBuildable,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Text(
                                        text = "${activeProduct.maxBuildableNow} ${s.packsUnit} ($limitingName)",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Leftover Breakdown Table
                item(key = "leftover_table") {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        shape = MaterialTheme.shapes.large,
                        shadowElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = s.leftoverTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${FinanceCalculator.formatMad(batchCost, 1)} ${s.currency}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = s.colComponent,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(4f)
                                )
                                Text(
                                    text = s.colUsedPacks,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(3f)
                                )
                                Text(
                                    text = s.colLeftRem,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(3f)
                                )
                                Text(
                                    text = s.colCost,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(2f)
                                )
                            }

                            activeProduct.ingredients.forEachIndexed { idx, ing ->
                                if (idx > 0) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    )
                                }
                                val calc = FinanceCalculator.calculateLeftoverRow(
                                    perPackQty = ing.quantityPerPack,
                                    batchSize = batchSize,
                                    packSize = ing.component.packSize,
                                    packPriceMillimes = ing.component.packPriceMillimes,
                                    currentStock = ing.component.quantityOnHand
                                )
                                val uStr = s.unitLabel(ing.component.unit)

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(4f)) {
                                        Text(
                                            text = ing.component.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${ing.quantityPerPack}$uStr${s.perPackSuffix}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(3f),
                                        horizontalAlignment = Alignment.End
                                    ) {
                                        Text(
                                            text = "${calc.usedQty}$uStr",
                                            style = MonoMediumStyle,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${calc.packsOpened} ${s.pkShort}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(3f),
                                        horizontalAlignment = Alignment.End
                                    ) {
                                        Text(
                                            text = "${calc.leftoverInOpenedPack}$uStr",
                                            style = MonoMediumStyle,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (calc.isShortage) "${s.shortage} (${calc.remainingStock})"
                                            else "${calc.remainingStock}$uStr",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            color = if (calc.isShortage) MaterialTheme.colorScheme.error
                                            else MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    Text(
                                        text = FinanceCalculator.formatMad(calc.lineCostMillimes, 1),
                                        style = MonoMediumStyle,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.weight(2f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        WardaConfirmDialog(
            title = "${s.confirmDeleteFormulaTitle} (${target.name})",
            message = s.confirmDeleteFormulaMsg,
            confirmLabel = s.delete,
            isDestructive = true,
            onConfirm = {
                onDeleteFormula(target.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }

    if (showFormulaModal) {
        FormulaEditorSheet(
            editing = editingFormula,
            components = components,
            onDismiss = { showFormulaModal = false },
            onSave = { existingId, name, sellM, ovM, ings ->
                onSaveFormula(existingId, name, sellM, ovM, ings)
                showFormulaModal = false
            }
        )
    }
}

@Composable
private fun PackKpiBox(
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
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FormulaEditorSheet(
    editing: ProductFormula?,
    components: List<ComponentItem>,
    onDismiss: () -> Unit,
    onSave: (
        existingId: Long?,
        name: String,
        sellPriceMillimes: Long,
        overheadPerPackMillimes: Long,
        ingredients: List<Pair<Long, Int>>
    ) -> Unit
) {
    val s = LocalWardaStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember(editing) { mutableStateOf(editing?.name ?: "") }
    var sellStr by remember(editing) {
        mutableStateOf(
            if (editing != null) FinanceCalculator.formatMadCompact(editing.sellPriceMillimes) else "80"
        )
    }
    var overheadStr by remember(editing) {
        mutableStateOf(
            if (editing != null) FinanceCalculator.formatMadCompact(editing.overheadPerPackMillimes) else "3"
        )
    }

    val compQtyInputs = remember(editing) {
        mutableStateMapOf<Long, String>().apply {
            editing?.ingredients?.forEach { ing ->
                put(ing.component.id, ing.quantityPerPack.toString())
            }
        }
    }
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
                    text = if (editing == null) s.newFormula else s.editFormula,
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
                label = { Text(s.formulaNameLbl) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = sellStr,
                    onValueChange = { sellStr = it },
                    label = { Text(s.formulaSellLbl) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    textStyle = MonoMediumStyle,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = overheadStr,
                    onValueChange = { overheadStr = it },
                    label = { Text(s.formulaOverheadLbl) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    textStyle = MonoMediumStyle,
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = s.formulaIngredientsLbl,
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
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    components.forEach { comp ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = comp.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${s.categoryLabel(comp.category)} (${s.unitLabel(comp.unit)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedTextField(
                                value = compQtyInputs[comp.id] ?: "",
                                onValueChange = { compQtyInputs[comp.id] = it },
                                placeholder = { Text("0") },
                                suffix = { Text(s.unitLabel(comp.unit), style = MaterialTheme.typography.bodySmall) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                textStyle = MonoMediumStyle,
                                modifier = Modifier.widthIn(min = 100.dp, max = 120.dp)
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val sellM = FinanceCalculator.parseMadInputToMillimes(sellStr)
                    val ovM = FinanceCalculator.parseMadInputToMillimes(overheadStr)
                    val ingPairs = components.mapNotNull { c ->
                        val raw = compQtyInputs[c.id]?.trim().orEmpty()
                        if (raw.isEmpty()) null else {
                            val q = raw.toIntOrNull()
                            if (q != null && q > 0) c.id to q else null
                        }
                    }
                    when {
                        name.isBlank() || ingPairs.isEmpty() -> errorMsg = s.validationRequired
                        sellM == null || sellM <= 0L || ovM == null -> errorMsg = s.validationPositiveNumber
                        else -> onSave(editing?.id, name, sellM, ovM, ingPairs)
                    }
                },
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_formula_button")
            ) {
                Text(s.saveFormula, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
