package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.data.model.PayrollRecord
import com.example.data.model.TransactionType
import com.example.ui.components.LiquidGlassVariant
import com.example.ui.components.LocalLiquidGlassButtonsEnabled
import com.example.ui.components.MonthlyReportPdfDialog
import com.example.ui.components.MonthlyReportPdfGenerator
import com.example.ui.components.liquidGlassIfEnabled
import com.example.ui.screens.summary.ActiveSummaryFiltersBar
import com.example.ui.screens.summary.SummaryAnalyticsEngine
import com.example.ui.screens.summary.SummaryBalanceView
import com.example.ui.screens.summary.SummaryCashflowView
import com.example.ui.screens.summary.SummaryDashboardTab
import com.example.ui.screens.summary.SummaryExpensesView
import com.example.ui.screens.summary.SummaryFilterBottomSheet
import com.example.ui.screens.summary.SummaryIncomeView
import com.example.ui.screens.summary.SummaryLocalFilters
import com.example.ui.screens.summary.SummaryMovementFilter
import com.example.ui.screens.summary.SummaryOverviewView
import com.example.ui.screens.summary.SummaryPeriodMode
import com.example.ui.screens.summary.SummaryStatusFilter
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.viewmodel.DateRangePreset
import com.example.ui.viewmodel.LedgerDashboardData
import com.example.ui.viewmodel.SummaryFilterState
import com.example.ui.viewmodel.SummaryTypeFilter
import java.util.Calendar
import java.util.Locale

@Composable
fun SummaryScreen(
    data: LedgerDashboardData,
    filterState: SummaryFilterState,
    onUpdateDatePreset: (DateRangePreset) -> Unit,
    onUpdateCustomDateRange: (Long?, Long?) -> Unit,
    onUpdateTypeFilter: (SummaryTypeFilter) -> Unit,
    onToggleCategoryFilter: (String) -> Unit,
    onUpdateSearchQuery: (String) -> Unit,
    onClearFilters: () -> Unit,
    onMarkAsPaid: (String) -> Unit,
    onDeleteTransaction: (LedgerTransaction) -> Unit,
    onSelectTransaction: (LedgerTransaction) -> Unit = {},
    payrollRecords: List<PayrollRecord> = emptyList(),
    modifier: Modifier = Modifier
) {
    val nowCalendar = remember { Calendar.getInstance(Locale("es", "MX")) }
    val defaultMonth = remember { nowCalendar.get(Calendar.MONTH) }
    val defaultYear = remember { nowCalendar.get(Calendar.YEAR) }

    var activeTabName by rememberSaveable { mutableStateOf(SummaryDashboardTab.OVERVIEW.name) }
    val activeTab = remember(activeTabName) {
        SummaryDashboardTab.entries.find { it.name == activeTabName } ?: SummaryDashboardTab.OVERVIEW
    }

    var periodModeName by rememberSaveable { mutableStateOf(SummaryPeriodMode.MONTH.name) }
    var selectedMonth by rememberSaveable { mutableStateOf(defaultMonth) }
    var selectedYear by rememberSaveable { mutableStateOf(defaultYear) }
    var customStartMillis by rememberSaveable { mutableStateOf<Long?>(null) }
    var customEndMillis by rememberSaveable { mutableStateOf<Long?>(null) }
    var movementFilterName by rememberSaveable { mutableStateOf(SummaryMovementFilter.ALL.name) }
    var statusFilterName by rememberSaveable { mutableStateOf(SummaryStatusFilter.ALL.name) }
    var selectedCategoriesCsv by rememberSaveable { mutableStateOf("") }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val filters = remember(
        periodModeName,
        selectedMonth,
        selectedYear,
        customStartMillis,
        customEndMillis,
        movementFilterName,
        statusFilterName,
        selectedCategoriesCsv,
        searchQuery
    ) {
        SummaryLocalFilters(
            periodMode = SummaryPeriodMode.entries.find { it.name == periodModeName } ?: SummaryPeriodMode.MONTH,
            selectedMonth = selectedMonth,
            selectedYear = selectedYear,
            customStartMillis = customStartMillis,
            customEndMillis = customEndMillis,
            movementFilter = SummaryMovementFilter.entries.find { it.name == movementFilterName } ?: SummaryMovementFilter.ALL,
            statusFilter = SummaryStatusFilter.entries.find { it.name == statusFilterName } ?: SummaryStatusFilter.ALL,
            selectedCategories = selectedCategoriesCsv.split("||").filter { it.isNotBlank() }.toSet(),
            searchQuery = searchQuery
        )
    }

    fun applyFilters(next: SummaryLocalFilters) {
        periodModeName = next.periodMode.name
        selectedMonth = next.selectedMonth
        selectedYear = next.selectedYear
        customStartMillis = next.customStartMillis
        customEndMillis = next.customEndMillis
        movementFilterName = next.movementFilter.name
        statusFilterName = next.statusFilter.name
        selectedCategoriesCsv = next.selectedCategories.joinToString("||")
        searchQuery = next.searchQuery
    }

    var showFilterSheet by rememberSaveable { mutableStateOf(false) }
    var showMonthlyReportPdfDialog by rememberSaveable { mutableStateOf(false) }

    val availableYears = remember(data.allTransactions, data.paymentPlans) {
        val years = mutableSetOf(defaultYear - 1, defaultYear, defaultYear + 1)
        val cal = Calendar.getInstance(Locale("es", "MX"))
        data.allTransactions.forEach { tx ->
            cal.timeInMillis = tx.dateMillis
            years.add(cal.get(Calendar.YEAR))
        }
        data.paymentPlans.forEach { planUi ->
            cal.timeInMillis = planUi.plan.dueDateMillis
            years.add(cal.get(Calendar.YEAR))
        }
        years.sortedDescending()
    }

    val snapshot = remember(data, payrollRecords, filters) {
        SummaryAnalyticsEngine.compute(
            data = data,
            payrollRecords = payrollRecords,
            filters = filters
        )
    }

    val allContributions = remember(data.paymentPlans, data.completedPaymentPlans) {
        (data.paymentPlans + data.completedPaymentPlans)
            .flatMap { it.contributions }
            .distinctBy { it.id }
    }

    val activePeriodLabel = remember(filters) {
        filters.activePeriodLabel(SummaryAnalyticsEngine.SPANISH_MONTHS)
    }

    val listState = rememberLazyListState()
    LaunchedEffect(activeTab) {
        listState.animateScrollToItem(0)
    }

    if (showFilterSheet) {
        SummaryFilterBottomSheet(
            currentFilters = filters,
            availableYears = availableYears,
            availableCategories = snapshot.availableCategories,
            matchingCountPreview = { draft ->
                SummaryAnalyticsEngine.compute(
                    data = data,
                    payrollRecords = payrollRecords,
                    filters = draft
                ).filteredTransactions.size
            },
            onApply = { applied ->
                applyFilters(applied)
                showFilterSheet = false
            },
            onDismiss = { showFilterSheet = false }
        )
    }

    if (showMonthlyReportPdfDialog) {
        val pdfMonthName = filters.pdfMonthName(SummaryAnalyticsEngine.SPANISH_MONTHS)
        val pdfMonthIndex = filters.pdfMonthIndex()
        val pdfIncomes = remember(snapshot.incomes, data.incomeTransactions, pdfMonthIndex, selectedYear) {
            if (filters.periodMode == SummaryPeriodMode.MONTH || filters.periodMode == SummaryPeriodMode.FULL_YEAR) {
                val cal = Calendar.getInstance(Locale("es", "MX"))
                data.incomeTransactions.filter { tx ->
                    cal.timeInMillis = tx.dateMillis
                    (pdfMonthIndex == -1 || cal.get(Calendar.MONTH) == pdfMonthIndex) &&
                        cal.get(Calendar.YEAR) == selectedYear
                }.sortedByDescending { it.dateMillis }
            } else {
                snapshot.incomes
            }
        }
        val pdfExpenses = remember(snapshot.expenses, data.expenseTransactions, pdfMonthIndex, selectedYear) {
            if (filters.periodMode == SummaryPeriodMode.MONTH || filters.periodMode == SummaryPeriodMode.FULL_YEAR) {
                val cal = Calendar.getInstance(Locale("es", "MX"))
                data.expenseTransactions.filter { tx ->
                    cal.timeInMillis = tx.dateMillis
                    (pdfMonthIndex == -1 || cal.get(Calendar.MONTH) == pdfMonthIndex) &&
                        cal.get(Calendar.YEAR) == selectedYear
                }.sortedByDescending { it.dateMillis }
            } else {
                snapshot.expenses
            }
        }
        val pdfPayload = remember(
            pdfMonthName,
            selectedYear,
            pdfMonthIndex,
            pdfIncomes,
            pdfExpenses,
            data.incomeTransactions,
            data.expenseTransactions,
            data.paymentPlans,
            data.completedPaymentPlans,
            data.cashAccountsSummary.accounts,
            data.cashAccountsSummary.totalLoanedMoney,
            payrollRecords
        ) {
            MonthlyReportPdfGenerator.PdfReportPayload(
                monthName = pdfMonthName,
                year = selectedYear,
                monthIndex = pdfMonthIndex,
                incomes = pdfIncomes.filter { it.type == TransactionType.INCOME.name },
                expenses = pdfExpenses.filter { it.type == TransactionType.EXPENSE.name },
                allPaymentPlans = (data.paymentPlans + data.completedPaymentPlans).distinctBy { it.plan.id },
                accounts = data.cashAccountsSummary.accounts,
                payrollRecords = payrollRecords,
                allExpenseTransactions = data.expenseTransactions,
                allIncomeTransactions = data.incomeTransactions,
                totalLoanedMoney = data.cashAccountsSummary.totalLoanedMoney
            )
        }
        MonthlyReportPdfDialog(
            payload = pdfPayload,
            onDismiss = { showMonthlyReportPdfDialog = false }
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .widthIn(max = 780.dp)
                .fillMaxSize()
                .testTag("summary_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 10.dp,
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Sleek Executive Header with hidden Filter button (with badge) & PDF action
            item(key = "summary_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activePeriodLabel,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${snapshot.filteredTransactions.size} mov. analizados • Salud ${snapshot.health.score}/100",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Compact Filter Button (all filters hidden inside sheet)
                        val activeFilterCount = filters.activeExtraFiltersCount
                        val isGlassOn = LocalLiquidGlassButtonsEnabled.current
                        Box {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (activeFilterCount > 0) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isGlassOn) 0.78f else 1f)
                                } else {
                                    MaterialTheme.colorScheme.surface.copy(alpha = if (isGlassOn) 0.72f else 1f)
                                },
                                border = if (isGlassOn) null else BorderStroke(
                                    width = 1.dp,
                                    color = if (activeFilterCount > 0) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .liquidGlassIfEnabled(
                                        shape = RoundedCornerShape(14.dp),
                                        tintColor = MaterialTheme.colorScheme.primary,
                                        variant = if (activeFilterCount > 0) LiquidGlassVariant.TINTED_PILL else LiquidGlassVariant.FROSTED,
                                        elevation = 5.dp
                                    )
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { showFilterSheet = true }
                                    .testTag("summary_open_filters_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FilterList,
                                        contentDescription = "Abrir filtros del resumen",
                                        tint = if (activeFilterCount > 0) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Filtros",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (activeFilterCount > 0) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                            if (activeFilterCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 4.dp, y = (-4).dp)
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = activeFilterCount.coerceAtMost(9).toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                        }

                        // Compact PDF Report Button (48.dp minimum touch target)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = if (isGlassOn) 0.72f else 1f),
                            border = if (isGlassOn) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .size(48.dp)
                                .liquidGlassIfEnabled(
                                    shape = RoundedCornerShape(14.dp),
                                    tintColor = MaterialTheme.colorScheme.primary,
                                    variant = LiquidGlassVariant.FROSTED,
                                    elevation = 5.dp
                                )
                        ) {
                            IconButton(
                                onClick = { showMonthlyReportPdfDialog = true },
                                modifier = Modifier.testTag("generate_monthly_report_pdf_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PictureAsPdf,
                                    contentDescription = "Generar reporte mensual en PDF",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 2. Dismissible Active Filters Strip (only rendered when non-default filters exist)
            if (filters.hasNonDefaultFilters) {
                item(key = "summary_active_filters_strip") {
                    ActiveSummaryFiltersBar(
                        filters = filters,
                        onRemoveCategory = { cat ->
                            applyFilters(filters.copy(selectedCategories = filters.selectedCategories - cat))
                        },
                        onClearMovement = {
                            applyFilters(filters.copy(movementFilter = SummaryMovementFilter.ALL))
                        },
                        onClearStatus = {
                            applyFilters(filters.copy(statusFilter = SummaryStatusFilter.ALL))
                        },
                        onClearSearch = {
                            applyFilters(filters.copy(searchQuery = ""))
                        },
                        onResetPeriod = {
                            applyFilters(
                                filters.copy(
                                    periodMode = SummaryPeriodMode.MONTH,
                                    selectedMonth = defaultMonth,
                                    selectedYear = defaultYear,
                                    customStartMillis = null,
                                    customEndMillis = null
                                )
                            )
                        },
                        onClearAll = {
                            applyFilters(
                                SummaryLocalFilters(
                                    selectedMonth = defaultMonth,
                                    selectedYear = defaultYear
                                )
                            )
                        }
                    )
                }
            }

            // 3. Multi-View Segmented Pill Navigation (5 distinct specialized dashboards)
            item(key = "summary_view_tabs") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SummaryDashboardTab.entries.forEach { tab ->
                        val isSelected = activeTab == tab
                        val icon = when (tab) {
                            SummaryDashboardTab.OVERVIEW -> Icons.Default.Dashboard
                            SummaryDashboardTab.CASHFLOW -> Icons.Default.ShowChart
                            SummaryDashboardTab.INCOME -> Icons.Default.TrendingUp
                            SummaryDashboardTab.EXPENSES -> Icons.Default.TrendingDown
                            SummaryDashboardTab.BALANCE -> Icons.Default.AccountBalance
                        }
                        val isGlassTab = LocalLiquidGlassButtonsEnabled.current
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary.copy(alpha = if (isGlassTab) 0.78f else 1f)
                            } else {
                                MaterialTheme.colorScheme.surface.copy(alpha = if (isGlassTab) 0.72f else 1f)
                            },
                            border = if (isGlassTab && isSelected) null else BorderStroke(
                                width = 1.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                                }
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .then(
                                    if (isSelected) {
                                        Modifier.liquidGlassIfEnabled(
                                            shape = RoundedCornerShape(14.dp),
                                            tintColor = MaterialTheme.colorScheme.primary,
                                            variant = LiquidGlassVariant.PRIMARY,
                                            elevation = 6.dp
                                        )
                                    } else {
                                        Modifier.liquidGlassIfEnabled(
                                            shape = RoundedCornerShape(14.dp),
                                            tintColor = MaterialTheme.colorScheme.primary,
                                            variant = LiquidGlassVariant.FROSTED,
                                            elevation = 2.dp
                                        )
                                    }
                                )
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { activeTabName = tab.name }
                                .testTag(tab.testTag)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // 4. Active Analytical View with smooth AnimatedContent transition
            item(key = "summary_active_view_body") {
                AnimatedContent(
                    targetState = activeTab,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(160))
                    },
                    label = "summary_tab_content"
                ) { tab ->
                    when (tab) {
                        SummaryDashboardTab.OVERVIEW -> SummaryOverviewView(
                            snapshot = snapshot,
                            periodLabel = activePeriodLabel,
                            onNavigateTab = { target -> activeTabName = target.name }
                        )
                        SummaryDashboardTab.CASHFLOW -> SummaryCashflowView(
                            snapshot = snapshot,
                            allIncomes = data.incomeTransactions,
                            allExpenses = data.expenseTransactions,
                            allContributions = allContributions,
                            selectedYear = selectedYear,
                            selectedMonth = selectedMonth
                        )
                        SummaryDashboardTab.INCOME -> SummaryIncomeView(
                            snapshot = snapshot,
                            onSelectTransaction = onSelectTransaction
                        )
                        SummaryDashboardTab.EXPENSES -> SummaryExpensesView(
                            snapshot = snapshot,
                            onSelectTransaction = onSelectTransaction,
                            onMarkAsPaid = onMarkAsPaid
                        )
                        SummaryDashboardTab.BALANCE -> SummaryBalanceView(
                            snapshot = snapshot,
                            periodLabel = activePeriodLabel
                        )
                    }
                }
            }
        }
    }
}
