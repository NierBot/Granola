package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Remove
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.ComponentItem
import com.example.domain.FinanceCalculator
import com.example.domain.ProductFormula
import com.example.domain.PromoPackDetail
import com.example.localization.LocalWardaStrings
import com.example.ui.components.WardaConfirmDialog
import com.example.ui.theme.MonoMediumStyle

@Composable
fun PromoPacksScreen(
    promos: List<PromoPackDetail>,
    products: List<ProductFormula>,
    components: List<ComponentItem>,
    showEditorModal: Boolean,
    editingPromo: PromoPackDetail?,
    onCopyPromoPost: (PromoPackDetail) -> Unit,
    onOpenEditPromo: (PromoPackDetail) -> Unit,
    onDismissEditor: () -> Unit,
    onSavePromo: (
        existingId: Long?,
        title: String,
        description: String,
        promoPriceMillimes: Long,
        regularValueOverrideMillimes: Long?,
        products: List<Pair<Long, Int>>,
        bonusComponents: List<Pair<Long, Int>>
    ) -> Unit,
    onDeletePromo: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalWardaStrings.current
    var deleteTarget by remember { mutableStateOf<PromoPackDetail?>(null) }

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
            if (promos.isEmpty()) {
                item(key = "empty_promos") {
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
                                imageVector = Icons.Filled.CardGiftcard,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = s.emptyPromosMsg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(promos, key = { it.id }) { promo ->
                    PromoCard(
                        promo = promo,
                        onCopyPost = { onCopyPromoPost(promo) },
                        onEdit = { onOpenEditPromo(promo) },
                        onRequestDelete = { deleteTarget = promo }
                    )
                }
            }
        }
    }

    deleteTarget?.let { target ->
        WardaConfirmDialog(
            title = "${s.confirmDeletePromoTitle} (${target.title})",
            message = s.confirmDeletePromoMsg,
            confirmLabel = s.delete,
            isDestructive = true,
            onConfirm = {
                onDeletePromo(target.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }

    if (showEditorModal) {
        PromoEditorSheet(
            editing = editingPromo,
            products = products,
            components = components,
            onDismiss = onDismissEditor,
            onSave = onSavePromo
        )
    }
}

@Composable
private fun PromoCard(
    promo: PromoPackDetail,
    onCopyPost: () -> Unit,
    onEdit: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val s = LocalWardaStrings.current
    var expanded by remember(promo.id) { mutableStateOf(false) }
    var simN by remember(promo.id) { mutableIntStateOf(2) }

    val regularVal = promo.computedRegularValueMillimes
    val savings = promo.savingsMillimes
    val savingsPct = promo.savingsPercent
    val profit = promo.netProfitMillimes
    val belowCost = profit < 0

    val packsText = promo.products.joinToString(", ") { "${it.quantity}× ${it.product.name}" }
    val bonusText = promo.bonusComponents.joinToString(", ") { "${it.quantity}× ${it.component.name}" }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = MaterialTheme.shapes.large,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("promo_card_${promo.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = promo.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (promo.description.isNotBlank()) {
                        Text(
                            text = promo.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${FinanceCalculator.formatMadCompact(promo.promoPriceMillimes)} ${s.currency}",
                        style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("edit_promo_${promo.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = s.edit,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(
                            onClick = onRequestDelete,
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("delete_promo_${promo.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = s.delete,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Packs & Bonus Box
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (packsText.isNotBlank()) {
                        Text(
                            text = packsText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (bonusText.isNotBlank()) {
                        Text(
                            text = bonusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            // 3 Metric Tiles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PromoMetricBox(
                    label = s.regularVal,
                    value = "${FinanceCalculator.formatMadCompact(regularVal)} ${s.currency}",
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    strikethrough = true,
                    modifier = Modifier.weight(1f)
                )
                PromoMetricBox(
                    label = s.clientSaves,
                    value = "${FinanceCalculator.formatMadCompact(savings)} ${s.currency} ($savingsPct%)",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    labelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f)
                )
                PromoMetricBox(
                    label = s.netProfit,
                    value = "${FinanceCalculator.formatMadCompact(profit, showPlus = true)} ${s.currency}",
                    containerColor = if (belowCost) MaterialTheme.colorScheme.errorContainer
                    else MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = if (belowCost) MaterialTheme.colorScheme.onErrorContainer
                    else MaterialTheme.colorScheme.onSecondaryContainer,
                    labelColor = if (belowCost) MaterialTheme.colorScheme.onErrorContainer
                    else MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.weight(1f)
                )
            }

            // Max Buildable & Simulate Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${s.maxPromos}: ${promo.maxBuildable}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { expanded = !expanded }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("promo_toggle_sim_${promo.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = s.leftoversToggle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Expandable N Sold & Leftovers Simulator
            AnimatedVisibility(visible = expanded) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val totalCostStr = FinanceCalculator.formatMadCompact(promo.totalCostMillimes * simN)
                            val totalProfitStr = FinanceCalculator.formatMadCompact(profit * simN, showPlus = true)
                            Text(
                                text = s.simulatingSold(simN, totalCostStr, totalProfitStr),
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .clickable { if (simN > 1) simN-- }
                                        .testTag("promo_sim_dec_${promo.id}")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Filled.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .clickable { simN++ }
                                        .testTag("promo_sim_inc_${promo.id}")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Filled.Add,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Real component stock impact for N sold
                        if (promo.aggregatedComponentRequirements.isNotEmpty()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            promo.aggregatedComponentRequirements.forEach { (comp, reqPerBundle) ->
                                val used = reqPerBundle * simN
                                val rem = comp.quantityOnHand - used
                                val uStr = s.unitLabel(comp.unit)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = comp.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "-$used$uStr • ${if (rem < 0) "${s.shortage} ($rem)" else "$rem$uStr"}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = if (rem < 0) MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Copy IG Promo Post Button
            Button(
                onClick = onCopyPost,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("copy_promo_${promo.id}")
            ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text(s.copyPost, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun PromoMetricBox(
    label: String,
    value: String,
    containerColor: Color,
    contentColor: Color,
    labelColor: Color,
    strikethrough: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        shape = MaterialTheme.shapes.small,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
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
                style = MonoMediumStyle.copy(
                    textDecoration = if (strikethrough) TextDecoration.LineThrough else TextDecoration.None
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PromoEditorSheet(
    editing: PromoPackDetail?,
    products: List<ProductFormula>,
    components: List<ComponentItem>,
    onDismiss: () -> Unit,
    onSave: (
        existingId: Long?,
        title: String,
        description: String,
        promoPriceMillimes: Long,
        regularValueOverrideMillimes: Long?,
        products: List<Pair<Long, Int>>,
        bonusComponents: List<Pair<Long, Int>>
    ) -> Unit
) {
    val s = LocalWardaStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember(editing) { mutableStateOf(editing?.title ?: "") }
    var desc by remember(editing) { mutableStateOf(editing?.description ?: "") }
    var promoPriceStr by remember(editing) {
        mutableStateOf(
            if (editing != null) FinanceCalculator.formatMadCompact(editing.promoPriceMillimes) else "135"
        )
    }
    var regularOverrideStr by remember(editing) {
        mutableStateOf(
            editing?.regularValueOverrideMillimes?.let { FinanceCalculator.formatMadCompact(it) } ?: ""
        )
    }

    val prodQty = remember(editing) {
        mutableStateMapOf<Long, Int>().apply {
            editing?.products?.forEach { put(it.product.id, it.quantity) }
        }
    }
    val bonusQty = remember(editing) {
        mutableStateMapOf<Long, Int>().apply {
            editing?.bonusComponents?.forEach { put(it.component.id, it.quantity) }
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
                    text = if (editing == null) s.newPromo else s.editPromo,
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
                value = title,
                onValueChange = { title = it },
                label = { Text(s.promoTitleLbl) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = desc,
                onValueChange = { desc = it },
                label = { Text(s.promoDescLbl) },
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = promoPriceStr,
                    onValueChange = { promoPriceStr = it },
                    label = { Text(s.promoPriceLbl) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    textStyle = MonoMediumStyle,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = regularOverrideStr,
                    onValueChange = { regularOverrideStr = it },
                    label = { Text(s.promoRegularOverrideLbl) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    textStyle = MonoMediumStyle,
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = s.promoProductsLbl,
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
                        val q = prodQty[prod.id] ?: 0
                        PromoStepperRow(
                            title = prod.name,
                            subtitle = "${FinanceCalculator.formatMadCompact(prod.sellPriceMillimes)} ${s.currency}",
                            qty = q,
                            onDec = { if (q > 0) prodQty[prod.id] = q - 1 },
                            onInc = { prodQty[prod.id] = q + 1 }
                        )
                    }
                }
            }

            Text(
                text = s.promoBonusLbl,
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
                    components.forEach { comp ->
                        val q = bonusQty[comp.id] ?: 0
                        PromoStepperRow(
                            title = comp.name,
                            subtitle = s.unitLabel(comp.unit),
                            qty = q,
                            onDec = { if (q > 0) bonusQty[comp.id] = q - 1 },
                            onInc = { bonusQty[comp.id] = q + 1 }
                        )
                    }
                }
            }

            Button(
                onClick = {
                    val priceM = FinanceCalculator.parseMadInputToMillimes(promoPriceStr)
                    val regM = if (regularOverrideStr.isBlank()) null
                    else FinanceCalculator.parseMadInputToMillimes(regularOverrideStr)
                    val prodsList = prodQty.entries.filter { it.value > 0 }.map { it.key to it.value }
                    val bonusList = bonusQty.entries.filter { it.value > 0 }.map { it.key to it.value }

                    when {
                        title.isBlank() || prodsList.isEmpty() -> errorMsg = s.validationRequired
                        priceM == null || priceM <= 0L -> errorMsg = s.validationPositiveNumber
                        regularOverrideStr.isNotBlank() && regM == null -> errorMsg = s.validationPositiveNumber
                        else -> onSave(editing?.id, title, desc, priceM, regM, prodsList, bonusList)
                    }
                },
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_promo_button")
            ) {
                Text(s.savePromo, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun PromoStepperRow(
    title: String,
    subtitle: String,
    qty: Int,
    onDec: () -> Unit,
    onInc: () -> Unit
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
                color = MaterialTheme.colorScheme.onSurface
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
                    .clickable(onClick = onDec)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
            Text(text = qty.toString(), style = MonoMediumStyle)
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = CircleShape,
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onInc)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
