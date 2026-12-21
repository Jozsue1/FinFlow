package com.example.ui.screens.summary

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.example.data.model.PaymentStatus
import com.example.ui.components.formatQuantityMax2Decimals
import com.example.ui.components.roundQuantity2Decimals
import com.example.ui.components.translateUnitToSpanish
import com.example.ui.components.translateUnitsInText
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.viewmodel.LedgerViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun SummaryIncomeView(
    snapshot: SummaryAnalyticsSnapshot,
    onSelectTransaction: (LedgerTransaction) -> Unit
) {
    val incomeColor = SummaryChartPalette.income
    var groupByPos by rememberSaveable { mutableStateOf(true) }
    var expandedCategories by rememberSaveable { mutableStateOf(setOf<String>()) }
    var expandedPosKeys by rememberSaveable { mutableStateOf(setOf<String>()) }

    val donutItems = if (groupByPos) snapshot.incomeByPos else snapshot.incomeByCategory

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 1. Commercial KPI Strip
        SummarySectionCard(
            title = "Rendimiento comercial",
            subtitle = "${snapshot.incomes.size} entradas registradas",
            icon = Icons.Default.TrendingUp,
            iconTint = incomeColor,
            trailing = {
                DeltaTrendBadge(deltaPercent = snapshot.incomeDeltaPercent)
            },
            testTag = "summary_income_kpi_card"
        ) {
            Text(
                text = "$${LedgerViewModel.formatAmount(snapshot.totalIncome)}",
                style = MaterialTheme.typography.headlineMedium,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.ExtraBold,
                color = incomeColor
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MiniStatBox(
                    label = "Ticket prom.",
                    value = SummaryAnalyticsEngine.formatCompactCurrency(snapshot.averageIncomeTicket),
                    accent = incomeColor,
                    modifier = Modifier.weight(1f)
                )
                MiniStatBox(
                    label = "Gorditas",
                    value = if (snapshot.totalGorditasSold > 0L) snapshot.totalGorditasSold.toString() else "—",
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                MiniStatBox(
                    label = "Prom./pz",
                    value = if (snapshot.averagePricePerGordita > 0.0) {
                        "$${String.format(Locale.US, "%.1f", snapshot.averagePricePerGordita)}"
                    } else "—",
                    accent = SummaryChartPalette.netLine,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 2. Interactive Donut Distribution
        SummarySectionCard(
            title = "Composición de ingresos",
            subtitle = "Toca una sección para inspeccionar su participación",
            icon = Icons.Default.PieChart,
            iconTint = incomeColor,
            trailing = {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                ) {
                    Row(modifier = Modifier.padding(2.dp)) {
                        listOf(true to "PdV", false to "Cat.").forEach { (isPos, label) ->
                            val sel = groupByPos == isPos
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (sel) incomeColor else Color.Transparent)
                                    .clickable { groupByPos = isPos }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                    color = if (sel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            testTag = "summary_income_donut_card"
        ) {
            if (donutItems.isEmpty()) {
                SummaryEmptyHint("Sin entradas registradas en este periodo.")
            } else {
                InteractiveDonutChart(
                    items = donutItems,
                    totalAmount = snapshot.totalIncome,
                    centerTitle = "Total Entradas"
                )
            }
        }

        // 3. Pareto Ranked Sources
        if (snapshot.incomeByPos.isNotEmpty()) {
            SummarySectionCard(
                title = "Ranking de fuentes",
                subtitle = "Participación y cambio vs periodo anterior",
                icon = Icons.Default.Storefront,
                iconTint = MaterialTheme.colorScheme.primary,
                testTag = "summary_income_ranking_card"
            ) {
                val colors = SummaryChartPalette.categoricalSeries()
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    snapshot.incomeByPos.take(8).forEachIndexed { idx, item ->
                        RankedParetoRow(
                            rank = idx + 1,
                            name = item.name,
                            amount = item.amount,
                            shareFraction = item.shareFraction,
                            metaText = "${item.txCount} mov.",
                            deltaPercent = item.deltaPercent,
                            barColor = colors[idx % colors.size],
                            invertDelta = false
                        )
                    }
                }
            }
        }

        // 4. Hierarchical Drill-Down (Categoría -> Punto de Venta -> Movimientos)
        SummarySectionCard(
            title = "Detalle por categoría",
            subtitle = "Despliega hasta ver y editar cada registro",
            icon = Icons.Default.Payments,
            iconTint = incomeColor,
            testTag = "summary_sources_of_income_card"
        ) {
            if (snapshot.incomeByCategory.isEmpty()) {
                SummaryEmptyHint("Sin entradas en el filtro actual.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    snapshot.incomeByCategory.forEach { cat ->
                        val isExpanded = cat.name in expandedCategories
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                            border = BorderStroke(
                                1.dp,
                                if (isExpanded) incomeColor.copy(alpha = 0.5f)
                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            expandedCategories = if (isExpanded) expandedCategories - cat.name else expandedCategories + cat.name
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                        .testTag("income_category_row_${cat.name}"),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = cat.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${(cat.shareFraction * 100f).roundToInt()}% • ${cat.txCount} registros",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "$${LedgerViewModel.formatAmount(cat.amount)}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = incomeColor
                                        )
                                        Icon(
                                            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = if (isExpanded) "Contraer" else "Desplegar",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                AnimatedVisibility(visible = isExpanded) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                        if (cat.subGroups.isNotEmpty()) {
                                            cat.subGroups.forEach { pos ->
                                                val key = "${cat.name}::${pos.name}"
                                                val isPosExp = key in expandedPosKeys
                                                DrilldownSubGroupCard(
                                                    title = pos.name,
                                                    subtitle = if (pos.quantitySum > 0.0) {
                                                        "${pos.quantitySum.toLong()} gorditas • ${pos.txCount} mov."
                                                    } else "${pos.txCount} mov.",
                                                    amount = pos.amount,
                                                    accentColor = incomeColor,
                                                    isExpanded = isPosExp,
                                                    icon = Icons.Default.Storefront,
                                                    onToggle = {
                                                        expandedPosKeys = if (isPosExp) expandedPosKeys - key else expandedPosKeys + key
                                                    }
                                                ) {
                                                    pos.transactions.forEach { tx ->
                                                        SummaryTxRow(
                                                            tx = tx,
                                                            isIncome = true,
                                                            onClick = { onSelectTransaction(tx) }
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            cat.transactions.forEach { tx ->
                                                SummaryTxRow(
                                                    tx = tx,
                                                    isIncome = true,
                                                    onClick = { onSelectTransaction(tx) }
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
        }
    }
}

@Composable
fun SummaryExpensesView(
    snapshot: SummaryAnalyticsSnapshot,
    onSelectTransaction: (LedgerTransaction) -> Unit,
    onMarkAsPaid: (String) -> Unit
) {
    val expenseColor = SummaryChartPalette.expense
    val warningColor = SummaryChartPalette.warning
    val incomeColor = SummaryChartPalette.income
    var expandedCategories by rememberSaveable { mutableStateOf(setOf<String>()) }
    var expandedProductKeys by rememberSaveable { mutableStateOf(setOf<String>()) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 1. Cost Efficiency & Paid vs Pending Card
        SummarySectionCard(
            title = "Control de costos",
            subtitle = "${snapshot.expenses.size} salidas registradas",
            icon = Icons.Default.TrendingDown,
            iconTint = expenseColor,
            trailing = {
                DeltaTrendBadge(deltaPercent = snapshot.expenseDeltaPercent, invertColorMeaning = true)
            },
            testTag = "summary_expenses_kpi_card"
        ) {
            Text(
                text = "$${LedgerViewModel.formatAmount(snapshot.totalExpense)}",
                style = MaterialTheme.typography.headlineMedium,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.ExtraBold,
                color = expenseColor
            )
            StackedProportionBar(
                segments = listOf(
                    snapshot.paidExpensesTotal to expenseColor,
                    snapshot.pendingExpensesTotal to warningColor
                ),
                height = 10.dp
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ChartLegendDot("Pagado: ${SummaryAnalyticsEngine.formatCompactCurrency(snapshot.paidExpensesTotal)}", expenseColor)
                ChartLegendDot("Pendiente: ${SummaryAnalyticsEngine.formatCompactCurrency(snapshot.pendingExpensesTotal)}", warningColor)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MiniStatBox(
                    label = "% vs Ingreso",
                    value = if (snapshot.totalIncome > 0.0) "${String.format(Locale.US, "%.1f", snapshot.expenseRatioPercent)}%" else "—",
                    accent = if (snapshot.expenseRatioPercent > 85.0) expenseColor else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                MiniStatBox(
                    label = "Nómina",
                    value = SummaryAnalyticsEngine.formatCompactCurrency(snapshot.payrollTotal),
                    accent = SummaryChartPalette.contribution,
                    modifier = Modifier.weight(1f)
                )
                MiniStatBox(
                    label = "% Nómina",
                    value = if (snapshot.totalIncome > 0.0) "${String.format(Locale.US, "%.0f", snapshot.payrollRatioPercent)}%" else "—",
                    accent = if (snapshot.payrollRatioPercent > 35.0) warningColor else incomeColor,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 2. Interactive Donut by Expense Category
        SummarySectionCard(
            title = "Distribución por categoría",
            subtitle = "Identifica dónde se concentra el gasto",
            icon = Icons.Default.PieChart,
            iconTint = expenseColor,
            testTag = "summary_expenses_donut_card"
        ) {
            if (snapshot.expensesByCategory.isEmpty()) {
                SummaryEmptyHint("Sin salidas registradas en este periodo.")
            } else {
                InteractiveDonutChart(
                    items = snapshot.expensesByCategory,
                    totalAmount = snapshot.totalExpense,
                    centerTitle = "Total Salidas"
                )
            }
        }

        // 3. Top Products / Concepts Ranking
        if (snapshot.topProducts.isNotEmpty()) {
            SummarySectionCard(
                title = "Mayores conceptos de gasto",
                subtitle = "Top productos y servicios del periodo",
                icon = Icons.Default.Inventory2,
                iconTint = warningColor,
                testTag = "summary_expenses_top_products_card"
            ) {
                val colors = SummaryChartPalette.categoricalSeries()
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    snapshot.topProducts.forEachIndexed { idx, prod ->
                        val meta = buildString {
                            if (prod.quantitySum > 0.0 && prod.unitLabel.isNotBlank()) {
                                val r = roundQuantity2Decimals(prod.quantitySum)
                                append("${formatQuantityMax2Decimals(r)} ${translateUnitToSpanish(prod.unitLabel, r)} • ")
                            }
                            append("${prod.txCount} mov.")
                        }
                        RankedParetoRow(
                            rank = idx + 1,
                            name = prod.name,
                            amount = prod.amount,
                            shareFraction = prod.shareOfTotal,
                            metaText = meta,
                            deltaPercent = null,
                            barColor = colors[(idx + 2) % colors.size],
                            invertDelta = true
                        )
                    }
                }
            }
        }

        // 4. Hierarchical Drill-Down (Categoría -> Producto / Nómina -> Movimientos)
        SummarySectionCard(
            title = "Detalle de salidas",
            subtitle = "Toca un gasto para editar o marcarlo como pagado",
            icon = Icons.Default.ReceiptLong,
            iconTint = expenseColor,
            testTag = "summary_outflow_distribution_card"
        ) {
            if (snapshot.expensesByCategory.isEmpty()) {
                SummaryEmptyHint("Sin salidas en el filtro actual.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    snapshot.expensesByCategory.forEach { cat ->
                        val isExpanded = cat.name in expandedCategories
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                            border = BorderStroke(
                                1.dp,
                                if (isExpanded) expenseColor.copy(alpha = 0.5f)
                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            expandedCategories = if (isExpanded) expandedCategories - cat.name else expandedCategories + cat.name
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                        .testTag("expense_category_row_${cat.name}"),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = cat.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${(cat.shareFraction * 100f).roundToInt()}% • ${cat.txCount} registros",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "$${LedgerViewModel.formatAmount(cat.amount)}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = expenseColor
                                        )
                                        Icon(
                                            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = if (isExpanded) "Contraer" else "Desplegar",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                AnimatedVisibility(visible = isExpanded) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                        cat.subGroups.forEach { prod ->
                                            val key = "${cat.name}::${prod.name}"
                                            val isProdExp = key in expandedProductKeys
                                            DrilldownSubGroupCard(
                                                title = prod.name,
                                                subtitle = "${prod.txCount} mov.",
                                                amount = prod.amount,
                                                accentColor = expenseColor,
                                                isExpanded = isProdExp,
                                                icon = Icons.Default.Inventory2,
                                                onToggle = {
                                                    expandedProductKeys = if (isProdExp) expandedProductKeys - key else expandedProductKeys + key
                                                }
                                            ) {
                                                prod.transactions.forEach { tx ->
                                                    SummaryTxRow(
                                                        tx = tx,
                                                        isIncome = false,
                                                        onClick = { onSelectTransaction(tx) },
                                                        onQuickMarkPaid = if (tx.paymentStatus == PaymentStatus.PENDING.name && tx.id.isNotBlank()) {
                                                            { onMarkAsPaid(tx.id) }
                                                        } else null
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
            }
        }
    }
}

@Composable
fun SummaryBalanceView(
    snapshot: SummaryAnalyticsSnapshot,
    periodLabel: String
) {
    val incomeColor = SummaryChartPalette.income
    val expenseColor = SummaryChartPalette.expense
    val contributionColor = SummaryChartPalette.contribution
    val warningColor = SummaryChartPalette.warning
    val netColor = SummaryChartPalette.netLine

    val totalAssets = snapshot.liquidCashTotal + snapshot.loanedMoneyTotal
    val totalLiabilities = snapshot.totalPendingLiabilitiesAllTime + snapshot.plansRemainingTotal

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 1. Simplified Balance Sheet Card
        SummarySectionCard(
            title = "Balance general operativo",
            subtitle = "Activos disponibles menos obligaciones activas",
            icon = Icons.Default.AccountBalance,
            iconTint = netColor,
            testTag = "summary_balance_sheet_card"
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = (if (snapshot.netOperatingEquity >= 0) incomeColor else expenseColor).copy(alpha = 0.10f),
                border = BorderStroke(
                    1.dp,
                    (if (snapshot.netOperatingEquity >= 0) incomeColor else expenseColor).copy(alpha = 0.35f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "PATRIMONIO OPERATIVO NETO",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${if (snapshot.netOperatingEquity >= 0) "+" else "-"}$${LedgerViewModel.formatAmount(abs(snapshot.netOperatingEquity))}",
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (snapshot.netOperatingEquity >= 0) incomeColor else expenseColor
                        )
                    }
                    snapshot.liquidityCoverageRatio?.let { ratio ->
                        val pct = (ratio * 100.0).roundToInt()
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "$pct%",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (ratio >= 1.0) incomeColor else warningColor
                                )
                                Text(
                                    text = "Cobertura",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            BalanceLineItem("Efectivo en cajas y cuentas", snapshot.liquidCashTotal, incomeColor, isAsset = true)
            BalanceLineItem("Préstamos activos por recuperar", snapshot.loanedMoneyTotal, netColor, isAsset = true)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            BalanceLineItem("Gastos pendientes acumulados", snapshot.totalPendingLiabilitiesAllTime, warningColor, isAsset = false)
            BalanceLineItem("Planes del periodo por cubrir", snapshot.plansRemainingTotal, expenseColor, isAsset = false)

            StackedProportionBar(
                segments = listOf(
                    totalAssets.coerceAtLeast(0.0) to incomeColor,
                    totalLiabilities.coerceAtLeast(0.0) to expenseColor
                ),
                height = 10.dp
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ChartLegendDot("Activos: ${SummaryAnalyticsEngine.formatCompactCurrency(totalAssets)}", incomeColor)
                ChartLegendDot("Obligaciones: ${SummaryAnalyticsEngine.formatCompactCurrency(totalLiabilities)}", expenseColor)
            }
        }

        // 2. Accounts & Cajas Breakdown
        SummarySectionCard(
            title = "Cuentas y cajas",
            subtitle = "${snapshot.cashAccountsSummary.accounts.size} cuenta(s) configurada(s)",
            icon = Icons.Default.AccountBalanceWallet,
            iconTint = MaterialTheme.colorScheme.primary,
            testTag = "summary_balance_accounts_card"
        ) {
            val accounts = snapshot.cashAccountsSummary.accounts
            if (accounts.isEmpty()) {
                SummaryEmptyHint("No hay cuentas registradas todavía.")
            } else {
                val maxBal = accounts.maxOfOrNull { abs(it.availableBalance) }?.coerceAtLeast(1.0) ?: 1.0
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    accounts.forEach { acc ->
                        val ratio = (abs(acc.availableBalance) / maxBal).toFloat().coerceIn(0f, 1f)
                        val color = if (acc.availableBalance >= 0.0) incomeColor else expenseColor
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = acc.account.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "$${LedgerViewModel.formatAmount(acc.availableBalance)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = color
                                )
                            }
                            LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = color,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // 3. Payment Plans Progress in Period
        SummarySectionCard(
            title = "Planes de pago del periodo",
            subtitle = "$periodLabel • ${snapshot.periodPlans.size} cuenta(s)",
            icon = Icons.Default.CheckCircle,
            iconTint = contributionColor,
            trailing = {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = contributionColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "${(snapshot.plansCompletionFraction * 100f).toInt()}% cubierto",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = contributionColor,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            },
            testTag = "summary_period_accounts_chart_card"
        ) {
            if (snapshot.periodPlans.isEmpty()) {
                SummaryEmptyHint("No hay planes de pago con vencimiento en $periodLabel.")
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MiniStatBox("Programado", SummaryAnalyticsEngine.formatCompactCurrency(snapshot.plansScheduledTotal), contributionColor, Modifier.weight(1f))
                    MiniStatBox("Aportado", SummaryAnalyticsEngine.formatCompactCurrency(snapshot.plansContributedTotal), incomeColor, Modifier.weight(1f))
                    MiniStatBox("Por cubrir", SummaryAnalyticsEngine.formatCompactCurrency(snapshot.plansRemainingTotal), warningColor, Modifier.weight(1f))
                }
                LinearProgressIndicator(
                    progress = { snapshot.plansCompletionFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp)),
                    color = incomeColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    snapshot.periodPlans.take(8).forEach { planUi ->
                        val frac = if (planUi.plan.totalAmount > 0.0) {
                            (planUi.paidAmount / planUi.plan.totalAmount).toFloat().coerceIn(0f, 1f)
                        } else 0f
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = planUi.plan.displayLabel.ifBlank { planUi.plan.name },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                LinearProgressIndicator(
                                    progress = { frac },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp)
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                    color = if (frac >= 0.99f) incomeColor else contributionColor,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            }
                            Text(
                                text = "${(frac * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = if (frac >= 0.99f) incomeColor else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // 4. Payroll Receipts Summary (only when present)
        if (snapshot.periodPayrollRecords.isNotEmpty()) {
            val fmt = remember { SimpleDateFormat("dd MMM", Locale("es", "MX")) }
            SummarySectionCard(
                title = "Recibos de nómina emitidos",
                subtitle = "${snapshot.periodPayrollRecords.size} recibo(s) en $periodLabel",
                icon = Icons.Default.Badge,
                iconTint = contributionColor,
                trailing = {
                    Text(
                        text = "$${LedgerViewModel.formatAmount(snapshot.periodPayrollRecordsTotal)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = contributionColor
                    )
                },
                testTag = "summary_balance_payroll_card"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    snapshot.periodPayrollRecords.take(8).forEach { rec ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rec.employeeName.ifBlank { "Empleado" },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = fmt.format(Date(rec.paidAtMillis)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "$${LedgerViewModel.formatAmount(rec.netPay)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BalanceLineItem(label: String, amount: Double, color: Color, isAsset: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "${if (isAsset) "+" else "-"}$${LedgerViewModel.formatAmount(abs(amount))}",
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

@Composable
private fun RankedParetoRow(
    rank: Int,
    name: String,
    amount: Double,
    shareFraction: Float,
    metaText: String,
    deltaPercent: Double?,
    barColor: Color,
    invertDelta: Boolean
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = barColor.copy(alpha = 0.14f)
            ) {
                Text(
                    text = "#$rank",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    color = barColor,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${(shareFraction * 100f).roundToInt()}% • $metaText",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "$${LedgerViewModel.formatAmount(amount)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                )
                if (deltaPercent != null) {
                    DeltaTrendBadge(deltaPercent = deltaPercent, invertColorMeaning = invertDelta)
                }
            }
        }
        LinearProgressIndicator(
            progress = { shareFraction.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = barColor,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    }
}

@Composable
private fun DrilldownSubGroupCard(
    title: String,
    subtitle: String,
    amount: Double,
    accentColor: Color,
    isExpanded: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "$${LedgerViewModel.formatAmount(amount)}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (isExpanded) "Contraer" else "Desplegar",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    content()
                }
            }
        }
    }
}

@Composable
private fun SummaryTxRow(
    tx: LedgerTransaction,
    isIncome: Boolean,
    onClick: () -> Unit,
    onQuickMarkPaid: (() -> Unit)? = null
) {
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale("es", "MX")) }
    val dateLabel = remember(tx.dateMillis) { dateFmt.format(Date(tx.dateMillis)) }
    val title = remember(tx, isIncome) {
        when {
            !isIncome && LedgerViewModel.isPayrollTransaction(tx) -> "Nómina"
            tx.reason.isNotBlank() -> translateUnitsInText(tx.reason)
            isIncome -> tx.posName.ifBlank { tx.category.ifBlank { "Ingreso" } }
            else -> tx.productName.ifBlank { tx.category.ifBlank { "Gasto" } }
        }
    }
    val sub = remember(tx, isIncome, dateLabel) {
        buildString {
            append(dateLabel)
            if (isIncome && tx.gorditasSold > 0) append(" • ${tx.gorditasSold} gorditas")
            else if (!isIncome && tx.productQuantity > 0.0 && tx.productUnit.isNotBlank()) {
                val r = roundQuantity2Decimals(tx.productQuantity)
                append(" • ${formatQuantityMax2Decimals(r)} ${translateUnitToSpanish(tx.productUnit, r)}")
            }
            if (tx.details.isNotBlank()) append(" • ${translateUnitsInText(tx.details)}")
        }
    }

    val amountColor = if (isIncome) SummaryChartPalette.income else SummaryChartPalette.expense
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("summary_tx_item_${tx.id}")
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${if (isIncome) "+" else "-"}$${LedgerViewModel.formatAmount(tx.amount)}",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = amountColor
                    )
                    if (!isIncome && tx.paymentStatus == PaymentStatus.PENDING.name) {
                        Text(
                            text = "Pendiente",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = SummaryChartPalette.warning,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            if (onQuickMarkPaid != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onQuickMarkPaid,
                        modifier = Modifier.testTag("summary_mark_paid_${tx.id}")
                    ) {
                        Text(
                            text = "Marcar como pagado",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
