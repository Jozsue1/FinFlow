package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalCarWash
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.LedgerTransaction
import com.example.data.model.PaymentContribution
import com.example.data.model.SuautoInstallmentEntry
import com.example.data.model.SuautoInstallmentLiveRow
import com.example.data.model.SuautoStatementCatalog
import com.example.data.model.SuautoVehicleLiveSummary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.viewmodel.PaymentPlanUiModel
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class VehicleHistoryTab {
    PAYMENTS,
    FUEL,
    OTHER_EXPENSES
}

enum class VehiclePaymentBadgeKind {
    PAID,
    PARTIAL,
    EXTRA
}

@Immutable
data class VehiclePaymentHistoryItem(
    val id: String,
    val badgeCode: String,
    val title: String,
    val subtitle: String,
    val amount: Double,
    val dateMillis: Long,
    val statusLabel: String,
    val badgeKind: VehiclePaymentBadgeKind,
    val suautoRow: SuautoInstallmentLiveRow? = null,
    val planId: String? = null
)

fun buildVehiclePaymentHistory(
    suautoSummary: SuautoVehicleLiveSummary?,
    linkedPlans: List<PaymentPlanUiModel>,
    shortDateFormat: SimpleDateFormat
): List<VehiclePaymentHistoryItem> {
    if (suautoSummary != null) {
        val entries = mutableListOf<VehiclePaymentHistoryItem>()

        // 1. Live & statement monthly installments
        suautoSummary.rows.forEach { row ->
            val entry = row.entry
            val linked = row.linkedPlanUi
            val liveContributions = linked?.contributions.orEmpty()
                .filter { it.amount > 0.0 }
                .sortedByDescending { it.dateMillis }

            if (row.isPaid) {
                val paidMillis = linked?.plan?.paidAtMillis?.takeIf { it > 0L }
                    ?: liveContributions.firstOrNull()?.dateMillis
                    ?: entry.paidDateMillis
                val dateLabel = if (linked?.plan?.paidAtMillis != null && linked.plan.paidAtMillis > 0L && !entry.isPaidInStatement) {
                    shortDateFormat.format(Date(paidMillis))
                } else {
                    entry.paidDateLabel ?: shortDateFormat.format(Date(paidMillis))
                }
                val accountTag = linked?.plan?.paidFromAccountName
                    ?.takeIf {
                        it.isNotBlank() &&
                            linked.plan.paidFromAccountId != PaymentContribution.DIRECT_PAID_ACCOUNT_ID
                    }
                val detailMeta = buildString {
                    append(dateLabel)
                    if (accountTag != null) {
                        append(" • ")
                        append(accountTag)
                    } else if (liveContributions.size > 1) {
                        append(" • ")
                        append("${liveContributions.size} abonos")
                    } else if (entry.promoTag.isNotBlank()) {
                        append(" • ")
                        append(entry.promoTag)
                    }
                }
                entries.add(
                    VehiclePaymentHistoryItem(
                        id = "suauto_paid_${entry.installmentNumber}",
                        badgeCode = "#${entry.installmentNumber}",
                        title = "Mensualidad #${entry.installmentNumber}/${entry.actoNumber}",
                        subtitle = detailMeta,
                        amount = entry.consolidatedMonthlyTotal,
                        dateMillis = paidMillis,
                        statusLabel = "Pagada",
                        badgeKind = VehiclePaymentBadgeKind.PAID,
                        suautoRow = row,
                        planId = linked?.plan?.id
                    )
                )
            } else if (liveContributions.isNotEmpty()) {
                // Show each real partial contribution registered in Pagos so progress is visible immediately
                liveContributions.forEachIndexed { idx, contrib ->
                    val acct = contrib.accountName.takeIf { it.isNotBlank() }
                    val meta = buildString {
                        append(shortDateFormat.format(Date(contrib.dateMillis)))
                        if (acct != null) {
                            append(" • ")
                            append(acct)
                        }
                    }
                    entries.add(
                        VehiclePaymentHistoryItem(
                            id = "suauto_abono_${entry.installmentNumber}_${contrib.id.ifBlank { idx.toString() }}",
                            badgeCode = "#${entry.installmentNumber}",
                            title = "Abono #${entry.installmentNumber}/${entry.actoNumber}",
                            subtitle = meta,
                            amount = contrib.amount,
                            dateMillis = contrib.dateMillis,
                            statusLabel = "Abono",
                            badgeKind = VehiclePaymentBadgeKind.PARTIAL,
                            suautoRow = row,
                            planId = linked?.plan?.id
                        )
                    )
                }
            } else if (entry.prepaidAppliedInStatement > 0.0) {
                val prepayMillis = SuautoInstallmentEntry.calendarNoonMillis(2026, 12, 3)
                entries.add(
                    VehiclePaymentHistoryItem(
                        id = "suauto_prepay_${entry.installmentNumber}",
                        badgeCode = "#${entry.installmentNumber}",
                        title = "Anticipo #${entry.installmentNumber}/${entry.actoNumber}",
                        subtitle = "03/12/26 • Seguro Auto",
                        amount = entry.prepaidAppliedInStatement,
                        dateMillis = prepayMillis,
                        statusLabel = "Anticipo",
                        badgeKind = VehiclePaymentBadgeKind.PARTIAL,
                        suautoRow = row,
                        planId = linked?.plan?.id
                    )
                )
            }
        }

        // 2. Extraordinary Adjudication Payment (00/421)
        val adjudicationMillis = SuautoInstallmentEntry.calendarNoonMillis(2025, 12, 1)
        entries.add(
            VehiclePaymentHistoryItem(
                id = "suauto_adjudicacion_00_421",
                badgeCode = "00",
                title = "Adjudicación 00/421",
                subtitle = "01/12/25 • Cuota Auto",
                amount = suautoSummary.pagoExtraordinarioAdjudicacion,
                dateMillis = adjudicationMillis,
                statusLabel = "Extra",
                badgeKind = VehiclePaymentBadgeKind.EXTRA
            )
        )

        return entries.sortedWith(
            compareByDescending<VehiclePaymentHistoryItem> { it.dateMillis }
                .thenByDescending { it.suautoRow?.entry?.installmentNumber ?: 0 }
        )
    }

    // Generic linked payment plans (non-SUAUTO vehicles)
    val genericItems = mutableListOf<VehiclePaymentHistoryItem>()
    linkedPlans.forEachIndexed { idx, planUi ->
        val settled = planUi.isMarkedAsPaid || planUi.plan.status.equals("PAID", ignoreCase = true)
        val num = if (planUi.plan.installmentNumber > 0L) planUi.plan.installmentNumber else (idx + 1).toLong()
        val contribs = planUi.contributions.filter { it.amount > 0.0 }

        if (settled) {
            val paidMillis = planUi.plan.paidAtMillis?.takeIf { it > 0L }
                ?: contribs.maxOfOrNull { it.dateMillis }
                ?: planUi.plan.dueDateMillis
            val accountTag = planUi.plan.paidFromAccountName
                .takeIf {
                    it.isNotBlank() &&
                        planUi.plan.paidFromAccountId != PaymentContribution.DIRECT_PAID_ACCOUNT_ID
                }
            genericItems.add(
                VehiclePaymentHistoryItem(
                    id = "plan_paid_${planUi.plan.id}",
                    badgeCode = "#$num",
                    title = planUi.plan.displayLabel.ifBlank { planUi.plan.name },
                    subtitle = buildString {
                        append(shortDateFormat.format(Date(paidMillis)))
                        if (accountTag != null) append(" • $accountTag")
                    },
                    amount = planUi.plan.totalAmount,
                    dateMillis = paidMillis,
                    statusLabel = "Pagada",
                    badgeKind = VehiclePaymentBadgeKind.PAID,
                    planId = planUi.plan.id
                )
            )
        } else if (contribs.isNotEmpty()) {
            contribs.forEachIndexed { cIdx, contrib ->
                genericItems.add(
                    VehiclePaymentHistoryItem(
                        id = "plan_contrib_${planUi.plan.id}_${contrib.id.ifBlank { cIdx.toString() }}",
                        badgeCode = "#$num",
                        title = "Abono • ${planUi.plan.displayLabel.ifBlank { planUi.plan.name }}",
                        subtitle = buildString {
                            append(shortDateFormat.format(Date(contrib.dateMillis)))
                            if (contrib.accountName.isNotBlank()) append(" • ${contrib.accountName}")
                        },
                        amount = contrib.amount,
                        dateMillis = contrib.dateMillis,
                        statusLabel = "Abono",
                        badgeKind = VehiclePaymentBadgeKind.PARTIAL,
                        planId = planUi.plan.id
                    )
                )
            }
        }
    }

    return genericItems.sortedByDescending { it.dateMillis }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VehicleHistoryHubCard(
    paymentHistory: List<VehiclePaymentHistoryItem>,
    fuelLoads: List<LedgerTransaction>,
    otherVehicleExpenses: List<LedgerTransaction> = emptyList(),
    totalPaidAmount: Double,
    totalFuelAmount: Double,
    totalOtherVehicleAmount: Double = 0.0,
    emerald: Color,
    copper: Color,
    cobalt: Color = MaterialTheme.colorScheme.primary,
    gold: Color,
    isDark: Boolean,
    currencyFormatter: NumberFormat,
    preciseCurrencyFormatter: NumberFormat,
    shortDateFormat: SimpleDateFormat,
    onAddFuelLoad: () -> Unit,
    onAddVehicleExpense: () -> Unit = onAddFuelLoad,
    onSelectFuelTransaction: (LedgerTransaction) -> Unit,
    onSelectPaymentHistoryItem: (VehiclePaymentHistoryItem) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    var selectedTab by rememberSaveable { mutableStateOf(VehicleHistoryTab.PAYMENTS) }
    var showFullHistorySheet by remember { mutableStateOf(false) }

    val previewLimit = 4

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vehicle_history_hub_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
        border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = if (isDark) 0.45f else 0.7f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val activeAccent = when (selectedTab) {
                VehicleHistoryTab.PAYMENTS -> emerald
                VehicleHistoryTab.FUEL -> copper
                VehicleHistoryTab.OTHER_EXPENSES -> cobalt
            }
            val activeTotal = when (selectedTab) {
                VehicleHistoryTab.PAYMENTS -> currencyFormatter.format(totalPaidAmount)
                VehicleHistoryTab.FUEL -> currencyFormatter.format(totalFuelAmount)
                VehicleHistoryTab.OTHER_EXPENSES -> currencyFormatter.format(totalOtherVehicleAmount)
            }

            // Header + Live Total Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = activeAccent.copy(alpha = 0.14f),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = activeAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        text = "HISTORIAL",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.6.sp
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = activeAccent.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, activeAccent.copy(alpha = 0.28f))
                ) {
                    Text(
                        text = activeTotal,
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.ExtraBold,
                        color = activeAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Sleek 3-Segment Switcher (Pagos | Cargas | Gastos) with 48.dp touch targets
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    HistorySegmentPill(
                        label = "Pagos",
                        count = paymentHistory.size,
                        selected = selectedTab == VehicleHistoryTab.PAYMENTS,
                        accentColor = emerald,
                        onClick = { selectedTab = VehicleHistoryTab.PAYMENTS },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vehicle_history_tab_payments")
                    )
                    HistorySegmentPill(
                        label = "Cargas",
                        count = fuelLoads.size,
                        selected = selectedTab == VehicleHistoryTab.FUEL,
                        accentColor = copper,
                        onClick = { selectedTab = VehicleHistoryTab.FUEL },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vehicle_history_tab_fuel")
                    )
                    HistorySegmentPill(
                        label = "Gastos",
                        count = otherVehicleExpenses.size,
                        selected = selectedTab == VehicleHistoryTab.OTHER_EXPENSES,
                        accentColor = cobalt,
                        onClick = { selectedTab = VehicleHistoryTab.OTHER_EXPENSES },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vehicle_history_tab_other")
                    )
                }
            }

            // Compact Dense Ledger Preview (max 4 rows)
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "vehicle_history_tab_content"
            ) { tab ->
                when (tab) {
                    VehicleHistoryTab.PAYMENTS -> {
                        if (paymentHistory.isEmpty()) {
                            CompactEmptyHistoryStrip(
                                icon = Icons.Rounded.ReceiptLong,
                                label = "Sin pagos registrados",
                                accentColor = emerald
                            )
                        } else {
                            val visible = paymentHistory.take(previewLimit)
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = colorScheme.surfaceContainerLow.copy(alpha = if (isDark) 0.55f else 0.7f),
                                border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.35f))
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    visible.forEachIndexed { index, item ->
                                        CompactPaymentHistoryRow(
                                            item = item,
                                            emerald = emerald,
                                            gold = gold,
                                            primary = colorScheme.primary,
                                            preciseCurrencyFormatter = preciseCurrencyFormatter,
                                            onClick = { onSelectPaymentHistoryItem(item) }
                                        )
                                        if (index < visible.lastIndex) {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(horizontal = 12.dp),
                                                color = colorScheme.outlineVariant.copy(alpha = 0.35f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    VehicleHistoryTab.FUEL -> {
                        if (fuelLoads.isEmpty()) {
                            CompactEmptyHistoryStrip(
                                icon = Icons.Rounded.LocalGasStation,
                                label = "Sin cargas registradas",
                                accentColor = copper,
                                actionLabel = "Cargar",
                                onAction = onAddFuelLoad
                            )
                        } else {
                            val visible = fuelLoads.take(previewLimit)
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = colorScheme.surfaceContainerLow.copy(alpha = if (isDark) 0.55f else 0.7f),
                                border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.35f))
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    visible.forEachIndexed { index, tx ->
                                        CompactFuelHistoryRow(
                                            tx = tx,
                                            copper = copper,
                                            preciseCurrencyFormatter = preciseCurrencyFormatter,
                                            shortDateFormat = shortDateFormat,
                                            onClick = { onSelectFuelTransaction(tx) }
                                        )
                                        if (index < visible.lastIndex) {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(horizontal = 12.dp),
                                                color = colorScheme.outlineVariant.copy(alpha = 0.35f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    VehicleHistoryTab.OTHER_EXPENSES -> {
                        if (otherVehicleExpenses.isEmpty()) {
                            CompactEmptyHistoryStrip(
                                icon = Icons.Rounded.LocalCarWash,
                                label = "Sin gastos de cuidado aún",
                                accentColor = cobalt,
                                actionLabel = "Gasto",
                                onAction = onAddVehicleExpense
                            )
                        } else {
                            val visible = otherVehicleExpenses.take(previewLimit)
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = colorScheme.surfaceContainerLow.copy(alpha = if (isDark) 0.55f else 0.7f),
                                border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.35f))
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    visible.forEachIndexed { index, tx ->
                                        CompactVehicleOtherExpenseRow(
                                            tx = tx,
                                            cobalt = cobalt,
                                            preciseCurrencyFormatter = preciseCurrencyFormatter,
                                            shortDateFormat = shortDateFormat,
                                            onClick = { onSelectFuelTransaction(tx) }
                                        )
                                        if (index < visible.lastIndex) {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(horizontal = 12.dp),
                                                color = colorScheme.outlineVariant.copy(alpha = 0.35f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Compact Footer Action ("Ver todo (N)") when there are more rows than the compact preview
            val activeCount = when (selectedTab) {
                VehicleHistoryTab.PAYMENTS -> paymentHistory.size
                VehicleHistoryTab.FUEL -> fuelLoads.size
                VehicleHistoryTab.OTHER_EXPENSES -> otherVehicleExpenses.size
            }
            if (activeCount > previewLimit) {
                Surface(
                    onClick = { showFullHistorySheet = true },
                    shape = RoundedCornerShape(12.dp),
                    color = colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("vehicle_history_view_all_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when (selectedTab) {
                                VehicleHistoryTab.PAYMENTS -> "Ver los $activeCount pagos"
                                VehicleHistoryTab.FUEL -> "Ver las $activeCount cargas"
                                VehicleHistoryTab.OTHER_EXPENSES -> "Ver los $activeCount gastos"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
        }
    }

    // Full Chronological Ledger Sheet
    if (showFullHistorySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showFullHistorySheet = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = when (selectedTab) {
                                VehicleHistoryTab.PAYMENTS -> "Historial de Pagos"
                                VehicleHistoryTab.FUEL -> "Historial de Cargas"
                                VehicleHistoryTab.OTHER_EXPENSES -> "Gastos del Vehículo"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = when (selectedTab) {
                                VehicleHistoryTab.PAYMENTS -> "${paymentHistory.size} movimientos • ${preciseCurrencyFormatter.format(totalPaidAmount)}"
                                VehicleHistoryTab.FUEL -> "${fuelLoads.size} cargas • ${preciseCurrencyFormatter.format(totalFuelAmount)}"
                                VehicleHistoryTab.OTHER_EXPENSES -> "${otherVehicleExpenses.size} gastos • ${preciseCurrencyFormatter.format(totalOtherVehicleAmount)}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFamily,
                            color = colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(
                        onClick = { showFullHistorySheet = false },
                        modifier = Modifier.testTag("vehicle_history_sheet_close")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar historial",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Quick Tab Switch inside Sheet
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        HistorySegmentPill(
                            label = "Pagos",
                            count = paymentHistory.size,
                            selected = selectedTab == VehicleHistoryTab.PAYMENTS,
                            accentColor = emerald,
                            onClick = { selectedTab = VehicleHistoryTab.PAYMENTS },
                            modifier = Modifier.weight(1f)
                        )
                        HistorySegmentPill(
                            label = "Cargas",
                            count = fuelLoads.size,
                            selected = selectedTab == VehicleHistoryTab.FUEL,
                            accentColor = copper,
                            onClick = { selectedTab = VehicleHistoryTab.FUEL },
                            modifier = Modifier.weight(1f)
                        )
                        HistorySegmentPill(
                            label = "Gastos",
                            count = otherVehicleExpenses.size,
                            selected = selectedTab == VehicleHistoryTab.OTHER_EXPENSES,
                            accentColor = cobalt,
                            onClick = { selectedTab = VehicleHistoryTab.OTHER_EXPENSES },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    when (selectedTab) {
                        VehicleHistoryTab.PAYMENTS -> {
                            itemsIndexed(paymentHistory, key = { _, it -> it.id }) { idx, item ->
                                CompactPaymentHistoryRow(
                                    item = item,
                                    emerald = emerald,
                                    gold = gold,
                                    primary = colorScheme.primary,
                                    preciseCurrencyFormatter = preciseCurrencyFormatter,
                                    onClick = {
                                        showFullHistorySheet = false
                                        onSelectPaymentHistoryItem(item)
                                    }
                                )
                                if (idx < paymentHistory.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                        color = colorScheme.outlineVariant.copy(alpha = 0.35f)
                                    )
                                }
                            }
                        }

                        VehicleHistoryTab.FUEL -> {
                            itemsIndexed(fuelLoads, key = { _, it -> it.id }) { idx, tx ->
                                CompactFuelHistoryRow(
                                    tx = tx,
                                    copper = copper,
                                    preciseCurrencyFormatter = preciseCurrencyFormatter,
                                    shortDateFormat = shortDateFormat,
                                    onClick = {
                                        showFullHistorySheet = false
                                        onSelectFuelTransaction(tx)
                                    }
                                )
                                if (idx < fuelLoads.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                        color = colorScheme.outlineVariant.copy(alpha = 0.35f)
                                    )
                                }
                            }
                        }

                        VehicleHistoryTab.OTHER_EXPENSES -> {
                            itemsIndexed(otherVehicleExpenses, key = { _, it -> it.id }) { idx, tx ->
                                CompactVehicleOtherExpenseRow(
                                    tx = tx,
                                    cobalt = cobalt,
                                    preciseCurrencyFormatter = preciseCurrencyFormatter,
                                    shortDateFormat = shortDateFormat,
                                    onClick = {
                                        showFullHistorySheet = false
                                        onSelectFuelTransaction(tx)
                                    }
                                )
                                if (idx < otherVehicleExpenses.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                        color = colorScheme.outlineVariant.copy(alpha = 0.35f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistorySegmentPill(
    label: String,
    count: Int,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(11.dp),
        color = if (selected) colorScheme.surface else Color.Transparent,
        shadowElevation = if (selected) 2.dp else 0.dp,
        border = if (selected) BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)) else null,
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = if (selected) colorScheme.onSurface else colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(4.dp))
            Surface(
                shape = CircleShape,
                color = if (selected) accentColor.copy(alpha = 0.16f) else colorScheme.outlineVariant.copy(alpha = 0.32f)
            ) {
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 10.sp,
                    color = if (selected) accentColor else colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun CompactPaymentHistoryRow(
    item: VehiclePaymentHistoryItem,
    emerald: Color,
    gold: Color,
    primary: Color,
    preciseCurrencyFormatter: NumberFormat,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val badgeAccent = when (item.badgeKind) {
        VehiclePaymentBadgeKind.PAID -> emerald
        VehiclePaymentBadgeKind.PARTIAL -> gold
        VehiclePaymentBadgeKind.EXTRA -> primary
    }
    val statusIcon = when (item.badgeKind) {
        VehiclePaymentBadgeKind.PAID -> Icons.Rounded.CheckCircle
        VehiclePaymentBadgeKind.PARTIAL -> Icons.Rounded.Schedule
        VehiclePaymentBadgeKind.EXTRA -> Icons.Rounded.Star
    }

    val isInteractive = item.suautoRow != null || item.planId != null
    val rowModifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 52.dp)
        .let { base -> if (isInteractive) base.clickable(onClick = onClick) else base }
        .padding(horizontal = 12.dp, vertical = 8.dp)
        .testTag("vehicle_payment_history_item_${item.id}")

    Row(
        modifier = rowModifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = badgeAccent.copy(alpha = 0.14f),
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = item.badgeCode,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 10.sp,
                        color = badgeAccent,
                        maxLines = 1
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = null,
                        tint = badgeAccent,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 11.sp,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = preciseCurrencyFormatter.format(item.amount),
                style = MaterialTheme.typography.labelLarge,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.ExtraBold,
                color = badgeAccent
            )
            Text(
                text = item.statusLabel,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CompactFuelHistoryRow(
    tx: LedgerTransaction,
    copper: Color,
    preciseCurrencyFormatter: NumberFormat,
    shortDateFormat: SimpleDateFormat,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val title = tx.reason.ifBlank { tx.productName.ifBlank { tx.category.ifBlank { "Gasolina" } } }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .testTag("vehicle_fuel_item_${tx.id}"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(copper.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocalGasStation,
                    contentDescription = null,
                    tint = copper,
                    modifier = Modifier.size(16.dp)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = shortDateFormat.format(Date(tx.dateMillis)),
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 11.sp,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }

        Text(
            text = preciseCurrencyFormatter.format(tx.amount),
            style = MaterialTheme.typography.labelLarge,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.ExtraBold,
            color = copper
        )
    }
}

@Composable
private fun CompactVehicleOtherExpenseRow(
    tx: LedgerTransaction,
    cobalt: Color,
    preciseCurrencyFormatter: NumberFormat,
    shortDateFormat: SimpleDateFormat,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val title = tx.reason.ifBlank { tx.productName.ifBlank { tx.category.ifBlank { "Vehículo" } } }
    val normalized = remember(tx.reason, tx.productName, tx.details) {
        "${tx.reason} ${tx.productName} ${tx.details}".lowercase(Locale.ROOT)
    }
    val rowIcon = when {
        normalized.contains("lavad") ||
            normalized.contains("encerad") ||
            normalized.contains("pulid") ||
            normalized.contains("aspirad") ||
            normalized.contains("car wash") ||
            normalized.contains("carwash") ||
            normalized.contains("estetica") ||
            normalized.contains("estética") -> Icons.Rounded.LocalCarWash
        normalized.contains("taller") ||
            normalized.contains("mecan") ||
            normalized.contains("mecán") ||
            normalized.contains("aceite") ||
            normalized.contains("afinac") ||
            normalized.contains("freno") ||
            normalized.contains("llanta") ||
            normalized.contains("servic") ||
            normalized.contains("mantenim") ||
            normalized.contains("bater") ||
            normalized.contains("balata") ||
            normalized.contains("refacc") ||
            normalized.contains("verific") -> Icons.Rounded.Build
        else -> Icons.Rounded.DirectionsCar
    }
    val subtitle = buildString {
        append(shortDateFormat.format(Date(tx.dateMillis)))
        if (tx.category.isNotBlank()) {
            append(" • ")
            append(tx.category)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .testTag("vehicle_other_expense_item_${tx.id}"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(cobalt.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = rowIcon,
                    contentDescription = null,
                    tint = cobalt,
                    modifier = Modifier.size(16.dp)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 11.sp,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Text(
            text = preciseCurrencyFormatter.format(tx.amount),
            style = MaterialTheme.typography.labelLarge,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.ExtraBold,
            color = cobalt
        )
    }
}

@Composable
private fun CompactEmptyHistoryStrip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accentColor: Color,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor.copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onSurfaceVariant
                )
            }

            if (actionLabel != null && onAction != null) {
                Surface(
                    onClick = onAction,
                    shape = CircleShape,
                    color = accentColor.copy(alpha = 0.14f),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = accentColor
                        )
                    }
                }
            }
        }
    }
}
