package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Schedule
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.domain.FinanceCalculator
import com.example.domain.LedgerPeriod
import com.example.domain.LedgerRowKind
import com.example.domain.UnifiedLedgerRow
import com.example.localization.LocalWardaStrings
import com.example.ui.components.WardaConfirmDialog
import com.example.ui.theme.MonoMediumStyle
import java.util.Calendar

@Composable
fun ProfitLedgerScreen(
    ledgerRows: List<UnifiedLedgerRow>,
    activePeriod: LedgerPeriod,
    showManualModal: Boolean,
    onPeriodChange: (LedgerPeriod) -> Unit,
    onDismissModal: () -> Unit,
    onAddManualEntry: (isIncome: Boolean, amountMillimes: Long, title: String) -> Unit,
    onDeleteManualEntry: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalWardaStrings.current
    var pendingDeleteRow by remember { mutableStateOf<UnifiedLedgerRow?>(null) }

    val filteredRows = remember(ledgerRows, activePeriod) {
        val now = System.currentTimeMillis()
        val startOfToday = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val dayMs = 86_400_000L

        ledgerRows.filter { row ->
            when (activePeriod) {
                LedgerPeriod.TODAY -> row.createdAtEpochMs >= startOfToday
                LedgerPeriod.DAYS_7 -> row.createdAtEpochMs >= now - 7L * dayMs
                LedgerPeriod.DAYS_30 -> row.createdAtEpochMs >= now - 30L * dayMs
                LedgerPeriod.ALL_TIME -> true
            }
        }
    }

    val kpis = remember(filteredRows) {
        var collected = 0L
        var pending = 0L
        var totalRev = 0L
        var totalCost = 0L
        filteredRows.forEach { row ->
            totalRev += row.revenueMillimes
            totalCost += row.costMillimes
            if (row.paid) collected += row.netMillimes else pending += row.netMillimes
        }
        Quad(collected, pending, totalRev, totalCost)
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
            // Time Period Filter Pills
            item(key = "period_filters") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val periods = listOf(
                        LedgerPeriod.TODAY to s.pToday,
                        LedgerPeriod.DAYS_7 to s.p7d,
                        LedgerPeriod.DAYS_30 to s.p30d,
                        LedgerPeriod.ALL_TIME to s.pAll
                    )
                    periods.forEach { (period, label) ->
                        FilterPill(
                            label = label,
                            selected = activePeriod == period,
                            onClick = { onPeriodChange(period) },
                            tag = "ledger_period_${period.name.lowercase()}"
                        )
                    }
                }
            }

            // 2x2 Summary KPI Cards
            item(key = "kpi_grid") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LedgerKpiCard(
                            label = s.kpiCollected,
                            value = "${FinanceCalculator.formatMad(kpis.first)} ${s.currency}",
                            icon = Icons.Filled.Payments,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        LedgerKpiCard(
                            label = s.kpiPending,
                            value = "${FinanceCalculator.formatMad(kpis.second)} ${s.currency}",
                            icon = Icons.Filled.Schedule,
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LedgerKpiCard(
                            label = s.kpiRevenue,
                            value = "${FinanceCalculator.formatMad(kpis.third)} ${s.currency}",
                            icon = Icons.AutoMirrored.Filled.TrendingUp,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            iconTint = MaterialTheme.colorScheme.primary,
                            shadowElevation = 1.dp,
                            modifier = Modifier.weight(1f)
                        )
                        LedgerKpiCard(
                            label = s.kpiCosts,
                            value = "${FinanceCalculator.formatMad(kpis.fourth)} ${s.currency}",
                            icon = Icons.Filled.Receipt,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            iconTint = MaterialTheme.colorScheme.error,
                            shadowElevation = 1.dp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Unified Profit Table
            item(key = "unified_table") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = MaterialTheme.shapes.large,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        // Table Header Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = s.tableTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${filteredRows.size} ${s.entriesCountLabel}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Column Labels
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = s.colItem,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(5f)
                            )
                            Text(
                                text = s.colRev,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(2f)
                            )
                            Text(
                                text = s.colCost,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(2f)
                            )
                            Text(
                                text = s.colNet,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(3f)
                            )
                        }

                        if (filteredRows.isEmpty()) {
                            Text(
                                text = s.emptyLedgerMsg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp)
                            )
                        } else {
                            filteredRows.forEachIndexed { idx, row ->
                                if (idx > 0) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    )
                                }
                                LedgerTableRow(
                                    row = row,
                                    onRequestDelete = { pendingDeleteRow = row }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDeleteRow?.let { target ->
        WardaConfirmDialog(
            title = s.confirmDeleteEntryTitle,
            message = s.confirmDeleteEntryMsg,
            confirmLabel = s.delete,
            isDestructive = true,
            onConfirm = {
                onDeleteManualEntry(target.sourceId)
                pendingDeleteRow = null
            },
            onDismiss = { pendingDeleteRow = null }
        )
    }

    if (showManualModal) {
        ManualLedgerEntrySheet(
            onDismiss = onDismissModal,
            onSave = onAddManualEntry
        )
    }
}

private data class Quad(val first: Long, val second: Long, val third: Long, val fourth: Long)

@Composable
private fun LedgerKpiCard(
    label: String,
    value: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    iconTint: Color,
    shadowElevation: androidx.compose.ui.unit.Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        shape = MaterialTheme.shapes.large,
        shadowElevation = shadowElevation,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LedgerTableRow(
    row: UnifiedLedgerRow,
    onRequestDelete: () -> Unit
) {
    val s = LocalWardaStrings.current
    val net = row.netMillimes
    val netColor = if (net >= 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(5f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = row.title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = s.formatRelativeTime(row.createdAtEpochMs),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val (badgeBg, badgeFg, badgeText) = when (row.kind) {
                    LedgerRowKind.ORDER -> if (row.paid) {
                        Triple(
                            MaterialTheme.colorScheme.secondaryContainer,
                            MaterialTheme.colorScheme.onSecondaryContainer,
                            s.paid
                        )
                    } else {
                        Triple(
                            MaterialTheme.colorScheme.tertiaryContainer,
                            MaterialTheme.colorScheme.onTertiaryContainer,
                            s.unpaid
                        )
                    }
                    else -> Triple(
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                        MaterialTheme.colorScheme.onSurfaceVariant,
                        s.manual
                    )
                }
                Surface(
                    color = badgeBg,
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }
        }

        Text(
            text = FinanceCalculator.formatMadCompact(row.revenueMillimes),
            style = MonoMediumStyle,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(2f)
        )
        Text(
            text = FinanceCalculator.formatMadCompact(row.costMillimes),
            style = MonoMediumStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(2f)
        )
        Row(
            modifier = Modifier.weight(3f),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = FinanceCalculator.formatMadCompact(net, showPlus = true),
                style = MonoMediumStyle,
                color = netColor,
                textAlign = TextAlign.End
            )
            if (row.kind != LedgerRowKind.ORDER) {
                IconButton(
                    onClick = onRequestDelete,
                    modifier = Modifier
                        .size(28.dp)
                        .testTag("delete_ledger_${row.sourceId}")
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManualLedgerEntrySheet(
    onDismiss: () -> Unit,
    onSave: (isIncome: Boolean, amountMillimes: Long, title: String) -> Unit
) {
    val s = LocalWardaStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var isIncome by remember { mutableStateOf(false) }
    var amountStr by remember { mutableStateOf("120") }
    var description by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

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
                    text = s.manualEntryTitle,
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

            Text(
                text = s.entryType,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterPill(
                    label = s.expense,
                    selected = !isIncome,
                    onClick = { isIncome = false },
                    tag = "ledger_type_expense",
                    modifier = Modifier.weight(1f)
                )
                FilterPill(
                    label = s.extraIncome,
                    selected = isIncome,
                    onClick = { isIncome = true },
                    tag = "ledger_type_income",
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = amountStr,
                onValueChange = { amountStr = it },
                label = { Text(s.amountMad) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                textStyle = MonoMediumStyle,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ledger_amount_input")
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text(s.description) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ledger_desc_input")
            )

            Button(
                onClick = {
                    val amt = FinanceCalculator.parseMadInputToMillimes(amountStr)
                    when {
                        description.isBlank() -> errorMsg = s.validationRequired
                        amt == null || amt <= 0L -> errorMsg = s.validationPositiveNumber
                        else -> onSave(isIncome, amt, description)
                    }
                },
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_ledger_entry_button")
            ) {
                Text(s.saveEntry, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
