package com.example.ui.screens.summary

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.WaterfallChart
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.EmployeeRecord
import com.example.data.model.LedgerTransaction
import com.example.data.model.PaymentContribution
import com.example.data.model.PayrollRecord
import com.example.ui.components.CashFlowBreakevenProjectionCard
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFinFlowThemePreset
import com.example.ui.viewmodel.LedgerDashboardData
import com.example.ui.viewmodel.LedgerViewModel
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

@Composable
fun SummarySectionCard(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    trailing: (@Composable () -> Unit)? = null,
    testTag: String? = null,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (icon != null) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(iconTint.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (trailing != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    trailing()
                }
            }
            content()
        }
    }
}

@Composable
fun SummaryOverviewView(
    snapshot: SummaryAnalyticsSnapshot,
    periodLabel: String,
    onNavigateTab: (SummaryDashboardTab) -> Unit,
    dashboardData: LedgerDashboardData? = null,
    payrollRecords: List<PayrollRecord> = emptyList(),
    employees: List<EmployeeRecord> = emptyList()
) {
    val preset = LocalFinFlowThemePreset.current
    val heroColors = if (snapshot.netProfit >= 0.0) preset.incomeHeroGradient else preset.expenseHeroGradient
    val incomeColor = SummaryChartPalette.income
    val expenseColor = SummaryChartPalette.expense
    val netColor = SummaryChartPalette.netLine

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 1. Hero Executive Card: Net Profit + Financial Health Gauge
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("summary_overview_hero_card"),
            shape = RoundedCornerShape(26.dp),
            shadowElevation = 4.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.linearGradient(heroColors))
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "RESULTADO NETO • ${periodLabel.uppercase(Locale("es", "MX"))}",
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                                fontWeight = FontWeight.Bold,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                            Text(
                                text = "${if (snapshot.netProfit >= 0) "+" else "-"}$${LedgerViewModel.formatAmount(abs(snapshot.netProfit))}",
                                style = MaterialTheme.typography.headlineLarge,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color.White.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "Margen ${String.format(Locale.US, "%.1f", snapshot.netMarginPercent)}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                snapshot.netDeltaPercent?.let { d ->
                                    val up = d >= 0.0
                                    Text(
                                        text = "${if (up) "▲" else "▼"} ${String.format(Locale.US, "%.1f", abs(d))}% vs ant.",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFamily,
                                        color = if (up) Color(0xFF6EE7B7) else Color(0xFFFCA5A5)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        FinancialHealthGauge(
                            score = snapshot.health.score,
                            statusLabel = snapshot.health.statusLabel,
                            sizeDp = 94.dp
                        )
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.14f))

                    // Health Breakdown Mini Bars
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HeroScorePill("Margen", "${snapshot.health.marginPoints}/40", Modifier.weight(1f))
                        HeroScorePill("Liquidez", "${snapshot.health.liquidityPoints}/25", Modifier.weight(1f))
                        HeroScorePill("Control", "${snapshot.health.pendingControlPoints}/20", Modifier.weight(1f))
                        HeroScorePill("Ritmo", "${snapshot.health.consistencyPoints}/15", Modifier.weight(1f))
                    }
                }
            }
        }

        // 2. Bento KPI 2x2 Grid with Inline Sparklines
        val incomeSpark = remember(snapshot.periodTimeSeries) { snapshot.periodTimeSeries.map { it.income } }
        val expenseSpark = remember(snapshot.periodTimeSeries) { snapshot.periodTimeSeries.map { it.expense } }
        val netSpark = remember(snapshot.periodTimeSeries) { snapshot.periodTimeSeries.map { it.net } }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BentoKpiCard(
                label = "Entradas",
                value = "$${LedgerViewModel.formatAmount(snapshot.totalIncome)}",
                caption = "${snapshot.incomes.size} movimientos",
                accent = incomeColor,
                icon = Icons.Default.TrendingUp,
                deltaPercent = snapshot.incomeDeltaPercent,
                invertDelta = false,
                sparklineValues = incomeSpark,
                onClick = { onNavigateTab(SummaryDashboardTab.INCOME) },
                modifier = Modifier.weight(1f),
                testTag = "summary_kpi_income"
            )
            BentoKpiCard(
                label = "Salidas",
                value = "$${LedgerViewModel.formatAmount(snapshot.totalExpense)}",
                caption = "${snapshot.expenses.size} movimientos",
                accent = expenseColor,
                icon = Icons.Default.TrendingDown,
                deltaPercent = snapshot.expenseDeltaPercent,
                invertDelta = true,
                sparklineValues = expenseSpark,
                onClick = { onNavigateTab(SummaryDashboardTab.EXPENSES) },
                modifier = Modifier.weight(1f),
                testTag = "summary_kpi_expense"
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BentoKpiCard(
                label = "Efectivo en cajas",
                value = "$${LedgerViewModel.formatAmount(snapshot.liquidCashTotal)}",
                caption = snapshot.cashRunwayDays?.let { "~$it días de operación" } ?: "Disponible hoy",
                accent = netColor,
                icon = Icons.Default.AccountBalanceWallet,
                deltaPercent = null,
                invertDelta = false,
                sparklineValues = emptyList(),
                onClick = { onNavigateTab(SummaryDashboardTab.BALANCE) },
                modifier = Modifier.weight(1f),
                testTag = "summary_kpi_cash"
            )
            BentoKpiCard(
                label = "Por liquidar",
                value = "$${LedgerViewModel.formatAmount(snapshot.pendingExpensesTotal)}",
                caption = if (snapshot.pendingExpensesCount > 0) "${snapshot.pendingExpensesCount} gasto(s) pend." else "Al corriente",
                accent = if (snapshot.pendingExpensesTotal > 0.01) SummaryChartPalette.warning else incomeColor,
                icon = Icons.Default.WarningAmber,
                deltaPercent = null,
                invertDelta = true,
                sparklineValues = netSpark,
                onClick = { onNavigateTab(SummaryDashboardTab.EXPENSES) },
                modifier = Modifier.weight(1f),
                testTag = "summary_kpi_pending"
            )
        }

        // 2.5 Positive Cash-Flow & Pending Payments Coverage Projection Chart
        if (dashboardData != null) {
            CashFlowBreakevenProjectionCard(
                data = dashboardData,
                payrollRecords = payrollRecords,
                employees = employees
            )
        }

        // 3. Smart Data Insights Horizontal Strip
        if (snapshot.insights.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lightbulb,
                        contentDescription = null,
                        tint = SummaryChartPalette.warning,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Diagnóstico inteligente",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    snapshot.insights.forEach { insight ->
                        InsightHighlightCard(
                            insight = insight,
                            onClick = {
                                insight.targetTab?.let(onNavigateTab)
                            }
                        )
                    }
                }
            }
        }

        // 4. Compact Cashflow Preview Chart
        var previewSelected by remember(snapshot.periodTimeSeries) {
            mutableIntStateOf((snapshot.periodTimeSeries.size - 1).coerceAtLeast(0))
        }
        val activePoint = snapshot.periodTimeSeries.getOrNull(previewSelected)
        SummarySectionCard(
            title = "Pulso financiero",
            subtitle = activePoint?.let { "${it.fullLabel} • Neto ${SummaryAnalyticsEngine.formatCompactCurrency(it.net)}" } ?: periodLabel,
            icon = Icons.Default.ShowChart,
            iconTint = incomeColor,
            trailing = {
                Text(
                    text = "Ver flujo →",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onNavigateTab(SummaryDashboardTab.CASHFLOW) }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
            },
            testTag = "summary_overview_pulse_card"
        ) {
            if (snapshot.periodTimeSeries.isEmpty() || (snapshot.totalIncome <= 0.0 && snapshot.totalExpense <= 0.0)) {
                SummaryEmptyHint("Sin movimientos suficientes para graficar en este periodo.")
            } else {
                InteractiveCashflowCanvas(
                    buckets = snapshot.periodTimeSeries,
                    selectedIndex = previewSelected,
                    onSelectIndex = { previewSelected = it },
                    displayMode = MultiSeriesChartMode.AREA,
                    showIncome = true,
                    showExpense = true,
                    showContributions = false,
                    showNetOverlay = true
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    ChartLegendDot("Ingresos", incomeColor)
                    ChartLegendDot("Gastos", expenseColor)
                    ChartLegendDot("Neto (línea)", netColor)
                }
            }
        }

        // 5. Quick Navigation Bento Row to specialized views
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickJumpTile(
                title = "Top Ingresos",
                subtitle = snapshot.incomeByPos.firstOrNull()?.name ?: "Sin datos",
                accent = incomeColor,
                onClick = { onNavigateTab(SummaryDashboardTab.INCOME) },
                modifier = Modifier.weight(1f)
            )
            QuickJumpTile(
                title = "Mayor Gasto",
                subtitle = snapshot.expensesByCategory.firstOrNull()?.name ?: "Sin datos",
                accent = expenseColor,
                onClick = { onNavigateTab(SummaryDashboardTab.EXPENSES) },
                modifier = Modifier.weight(1f)
            )
            QuickJumpTile(
                title = "Planes",
                subtitle = "${(snapshot.plansCompletionFraction * 100f).toInt()}% cubierto",
                accent = SummaryChartPalette.contribution,
                onClick = { onNavigateTab(SummaryDashboardTab.BALANCE) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun HeroScorePill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = Color.White.copy(alpha = 0.11f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
    }
}

@Composable
private fun BentoKpiCard(
    label: String,
    value: String,
    caption: String,
    accent: Color,
    icon: ImageVector,
    deltaPercent: Double?,
    invertDelta: Boolean,
    sparklineValues: List<Double>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
                if (deltaPercent != null) {
                    DeltaTrendBadge(deltaPercent = deltaPercent, invertColorMeaning = invertDelta)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = caption,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (sparklineValues.size >= 2) {
                MiniSparkline(
                    values = sparklineValues,
                    color = accent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                )
            }
        }
    }
}

@Composable
private fun InsightHighlightCard(
    insight: FinancialInsightItem,
    onClick: () -> Unit
) {
    val toneColor = when (insight.tone) {
        InsightTone.POSITIVE -> SummaryChartPalette.income
        InsightTone.WARNING -> SummaryChartPalette.warning
        InsightTone.NEGATIVE -> SummaryChartPalette.expense
        InsightTone.NEUTRAL -> SummaryChartPalette.netLine
    }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, toneColor.copy(alpha = 0.35f)),
        modifier = Modifier
            .width(248.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = insight.title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = toneColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = insight.metricBadge,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = toneColor,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = insight.body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickJumpTile(
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    maxLines = 1
                )
                Icon(
                    imageVector = Icons.Default.ArrowForward,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ChartLegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun SummaryEmptyHint(message: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = Icons.Default.AutoGraph,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(32.dp)
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private enum class CashflowHorizonOption(val label: String) {
    PERIOD("Periodo"),
    LAST_6M("6M"),
    LAST_12M("12M")
}

@Composable
fun SummaryCashflowView(
    snapshot: SummaryAnalyticsSnapshot,
    allIncomes: List<LedgerTransaction>,
    allExpenses: List<LedgerTransaction>,
    allContributions: List<PaymentContribution>,
    selectedYear: Int,
    selectedMonth: Int,
    dashboardData: LedgerDashboardData? = null,
    payrollRecords: List<PayrollRecord> = emptyList(),
    employees: List<EmployeeRecord> = emptyList()
) {
    val incomeColor = SummaryChartPalette.income
    val expenseColor = SummaryChartPalette.expense
    val contributionColor = SummaryChartPalette.contribution
    val netColor = SummaryChartPalette.netLine

    var chartMode by rememberSaveable { mutableStateOf(MultiSeriesChartMode.AREA) }
    var horizon by rememberSaveable { mutableStateOf(CashflowHorizonOption.PERIOD) }
    var showInc by rememberSaveable { mutableStateOf(true) }
    var showExp by rememberSaveable { mutableStateOf(true) }
    var showContrib by rememberSaveable { mutableStateOf(true) }
    var showNet by rememberSaveable { mutableStateOf(false) }

    val activeSeries = remember(snapshot.periodTimeSeries, allIncomes, allExpenses, allContributions, horizon, selectedYear, selectedMonth) {
        when (horizon) {
            CashflowHorizonOption.PERIOD -> snapshot.periodTimeSeries
            CashflowHorizonOption.LAST_6M, CashflowHorizonOption.LAST_12M -> {
                val monthsBack = if (horizon == CashflowHorizonOption.LAST_6M) 5 else 11
                val anchorM = if (selectedMonth in 0..11) selectedMonth else Calendar.getInstance().get(Calendar.MONTH)
                val cal = Calendar.getInstance(Locale("es", "MX"))
                (monthsBack downTo 0).map { offset ->
                    val target = Calendar.getInstance(Locale("es", "MX")).apply {
                        set(Calendar.YEAR, selectedYear)
                        set(Calendar.MONTH, anchorM)
                        set(Calendar.DAY_OF_MONTH, 1)
                        add(Calendar.MONTH, -offset)
                    }
                    val y = target.get(Calendar.YEAR)
                    val m = target.get(Calendar.MONTH)
                    val inc = allIncomes.sumOf { tx ->
                        cal.timeInMillis = tx.dateMillis
                        if (cal.get(Calendar.YEAR) == y && cal.get(Calendar.MONTH) == m) tx.amount else 0.0
                    }
                    val exp = allExpenses.sumOf { tx ->
                        cal.timeInMillis = tx.dateMillis
                        if (cal.get(Calendar.YEAR) == y && cal.get(Calendar.MONTH) == m) tx.amount else 0.0
                    }
                    val con = allContributions.sumOf { c ->
                        cal.timeInMillis = c.dateMillis
                        if (cal.get(Calendar.YEAR) == y && cal.get(Calendar.MONTH) == m) c.amount else 0.0
                    }
                    SeriesPointBucket(
                        shortLabel = SummaryAnalyticsEngine.SHORT_MONTHS.getOrElse(m) { "Mes" },
                        fullLabel = "${SummaryAnalyticsEngine.SPANISH_MONTHS.getOrElse(m) { "Mes" }} $y",
                        income = inc,
                        expense = exp,
                        contributions = con
                    )
                }
            }
        }
    }

    var selectedIdx by remember(activeSeries) {
        mutableIntStateOf((activeSeries.size - 1).coerceAtLeast(0))
    }
    val activeBucket = activeSeries.getOrNull(selectedIdx.coerceIn(0, (activeSeries.size - 1).coerceAtLeast(0)))

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 0. Positive Cash-Flow & Pending Payments Coverage Projection
        if (dashboardData != null) {
            CashFlowBreakevenProjectionCard(
                data = dashboardData,
                payrollRecords = payrollRecords,
                employees = employees
            )
        }

        // 1. Multi-series interactive trend card
        SummarySectionCard(
            title = "Evolución de flujo",
            subtitle = activeBucket?.fullLabel ?: "Comparativa de series",
            icon = if (chartMode == MultiSeriesChartMode.AREA) Icons.Default.ShowChart else Icons.Default.BarChart,
            iconTint = incomeColor,
            trailing = {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                ) {
                    Row(modifier = Modifier.padding(2.dp)) {
                        MultiSeriesChartMode.entries.forEach { m ->
                            val sel = chartMode == m
                            Box(
                                modifier = Modifier
                                    .size(width = 36.dp, height = 32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (sel) incomeColor else Color.Transparent)
                                    .clickable { chartMode = m },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (m == MultiSeriesChartMode.AREA) Icons.Default.ShowChart else Icons.Default.BarChart,
                                    contentDescription = m.label,
                                    tint = if (sel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            },
            testTag = "summary_cashflow_trend_card"
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ) {
                    Row(modifier = Modifier.padding(2.dp)) {
                        CashflowHorizonOption.entries.forEach { opt ->
                            val sel = horizon == opt
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (sel) MaterialTheme.colorScheme.surface else Color.Transparent)
                                    .clickable { horizon = opt }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = opt.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (sel) FontWeight.ExtraBold else FontWeight.Medium,
                                    color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                if (activeBucket != null) {
                    val isPos = activeBucket.net >= 0.0
                    val c = if (isPos) incomeColor else expenseColor
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = c.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "Neto ${if (isPos) "+" else "-"}${SummaryAnalyticsEngine.formatCompactCurrency(abs(activeBucket.net))}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = c,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SeriesToggleChip("Ingresos", activeBucket?.income ?: 0.0, incomeColor, showInc) {
                    if (!showInc || showExp || showContrib || showNet) showInc = !showInc
                }
                SeriesToggleChip("Gastos", activeBucket?.expense ?: 0.0, expenseColor, showExp) {
                    if (!showExp || showInc || showContrib || showNet) showExp = !showExp
                }
                SeriesToggleChip("Aportes", activeBucket?.contributions ?: 0.0, contributionColor, showContrib) {
                    if (!showContrib || showInc || showExp || showNet) showContrib = !showContrib
                }
                SeriesToggleChip("Neto", activeBucket?.net ?: 0.0, netColor, showNet) {
                    if (!showNet || showInc || showExp || showContrib) showNet = !showNet
                }
            }

            if (activeSeries.isEmpty()) {
                SummaryEmptyHint("Sin datos en el horizonte seleccionado.")
            } else {
                InteractiveCashflowCanvas(
                    buckets = activeSeries,
                    selectedIndex = selectedIdx.coerceIn(0, (activeSeries.size - 1).coerceAtLeast(0)),
                    onSelectIndex = { selectedIdx = it },
                    displayMode = chartMode,
                    showIncome = showInc,
                    showExpense = showExp,
                    showContributions = showContrib,
                    showNetOverlay = showNet
                )
            }
        }

        // 2. Waterfall Accounting Bridge Chart
        SummarySectionCard(
            title = "Puente de utilidad (Cascada)",
            subtitle = "Cómo tus entradas se convierten en resultado neto",
            icon = Icons.Default.WaterfallChart,
            iconTint = netColor,
            testTag = "summary_cashflow_waterfall_card"
        ) {
            if (snapshot.totalIncome <= 0.0 && snapshot.totalExpense <= 0.0) {
                SummaryEmptyHint("Registra entradas o salidas para generar el puente contable.")
            } else {
                InteractiveWaterfallChart(steps = snapshot.waterfallSteps)
            }
        }

        // 3. Run-Rate & Projection Card
        SummarySectionCard(
            title = "Ritmo y proyección de cierre",
            subtitle = "Promedio sobre ${snapshot.window.elapsedDays} de ${snapshot.window.daysCount} días",
            icon = Icons.Default.Speed,
            iconTint = SummaryChartPalette.contribution,
            testTag = "summary_cashflow_projection_card"
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MiniStatBox("Ingreso diario", SummaryAnalyticsEngine.formatCompactCurrency(snapshot.dailyAvgIncome), incomeColor, Modifier.weight(1f))
                MiniStatBox("Gasto diario", SummaryAnalyticsEngine.formatCompactCurrency(snapshot.dailyAvgExpense), expenseColor, Modifier.weight(1f))
                MiniStatBox(
                    "Proyección neta",
                    SummaryAnalyticsEngine.formatCompactCurrency(snapshot.projectedNet),
                    if (snapshot.projectedNet >= 0) netColor else expenseColor,
                    Modifier.weight(1f)
                )
            }
            val progressRatio = (snapshot.window.elapsedDays.toFloat() / snapshot.window.daysCount.coerceAtLeast(1)).coerceIn(0f, 1f)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Avance del periodo",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${(progressRatio * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold
                    )
                }
                LinearProgressIndicator(
                    progress = { progressRatio },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }
        }

        // 4. Day-of-Week Activity Pattern
        SummarySectionCard(
            title = "Comportamiento por día",
            subtitle = "Toca un día para ver su venta vs gasto acumulado",
            icon = Icons.Default.BarChart,
            iconTint = SummaryChartPalette.warning,
            testTag = "summary_cashflow_weekday_card"
        ) {
            DayOfWeekActivityChart(weekdays = snapshot.weekdayActivity)
        }
    }
}

@Composable
private fun SeriesToggleChip(
    label: String,
    amount: Double,
    color: Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (enabled) color.copy(alpha = 0.11f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
        border = BorderStroke(1.dp, if (enabled) color.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (enabled) color else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
            )
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                )
                Text(
                    text = SummaryAnalyticsEngine.formatCompactCurrency(amount),
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    color = if (enabled) color else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                )
            }
        }
    }
}

@Composable
fun MiniStatBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.22f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
