package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CategoryType
import com.example.data.model.LedgerTransaction
import com.example.data.model.PaymentContribution
import com.example.data.model.PaymentPlan
import com.example.data.model.PaymentStatus
import com.example.data.model.PayrollRecord
import com.example.data.model.TransactionType
import com.example.ui.components.CenteredSelectionPopupDialog
import com.example.ui.components.MonthlyReportPdfDialog
import com.example.ui.components.MonthlyReportPdfGenerator
import com.example.ui.components.PopupSelectorOption
import com.example.ui.components.translateUnitToSpanish
import com.example.ui.components.translateUnitsInText
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.TerracottaExpense
import com.example.ui.theme.isDarkThemeActive
import com.example.ui.viewmodel.DateRangePreset
import com.example.ui.viewmodel.LedgerDashboardData
import com.example.ui.viewmodel.LedgerViewModel
import com.example.ui.viewmodel.PaymentPlanUiModel
import com.example.ui.viewmodel.SummaryFilterState
import com.example.ui.viewmodel.SummaryTypeFilter
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val IncomeGreen: Color
    @Composable get() = if (isDarkThemeActive) Color(0xFF52B793) else Color(0xFF16A34A)
private val ExpenseRed: Color
    @Composable get() = if (isDarkThemeActive) Color(0xFFDF7E7E) else TerracottaExpense

private val SPANISH_MONTHS = listOf(
    "Enero",
    "Febrero",
    "Marzo",
    "Abril",
    "Mayo",
    "Junio",
    "Julio",
    "Agosto",
    "Septiembre",
    "Octubre",
    "Noviembre",
    "Diciembre"
)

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
    var selectedMonth by rememberSaveable { mutableIntStateOf(nowCalendar.get(Calendar.MONTH)) }
    var selectedYear by rememberSaveable { mutableIntStateOf(nowCalendar.get(Calendar.YEAR)) }

    var monthDropdownExpanded by remember { mutableStateOf(false) }
    var yearDropdownExpanded by remember { mutableStateOf(false) }

    val availableYears = remember(data.allTransactions, data.paymentPlans) {
        val years = mutableSetOf(
            nowCalendar.get(Calendar.YEAR) - 1,
            nowCalendar.get(Calendar.YEAR),
            nowCalendar.get(Calendar.YEAR) + 1
        )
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

    val isAllMonthsSelected = selectedMonth == -1

    val periodTransactions = remember(data.allTransactions, selectedMonth, selectedYear, isAllMonthsSelected) {
        val cal = Calendar.getInstance(Locale("es", "MX"))
        data.allTransactions.filter { tx ->
            cal.timeInMillis = tx.dateMillis
            (isAllMonthsSelected || cal.get(Calendar.MONTH) == selectedMonth) &&
                cal.get(Calendar.YEAR) == selectedYear
        }.sortedByDescending { it.dateMillis }
    }

    val periodIncomes = remember(periodTransactions) {
        periodTransactions.filter { it.type == TransactionType.INCOME.name }
    }

    val periodExpenses = remember(periodTransactions) {
        periodTransactions.filter { it.type == TransactionType.EXPENSE.name }
    }

    val totalInflows = remember(periodIncomes) {
        periodIncomes.sumOf { it.amount }
    }

    val totalOutflows = remember(periodExpenses) {
        periodExpenses.sumOf { it.amount }
    }

    val periodPaymentPlans = remember(data.paymentPlans, selectedMonth, selectedYear, isAllMonthsSelected) {
        val cal = Calendar.getInstance(Locale("es", "MX"))
        data.paymentPlans.filter { planUi ->
            cal.timeInMillis = planUi.plan.dueDateMillis
            (isAllMonthsSelected || cal.get(Calendar.MONTH) == selectedMonth) &&
                cal.get(Calendar.YEAR) == selectedYear
        }.sortedBy { it.plan.dueDateMillis }
    }

    val monthName = if (isAllMonthsSelected) "Todos" else SPANISH_MONTHS.getOrElse(selectedMonth) { "Mes" }
    var showMonthlyReportPdfDialog by rememberSaveable { mutableStateOf(false) }

    if (showMonthlyReportPdfDialog) {
        val pdfPayload = remember(
            monthName,
            selectedYear,
            selectedMonth,
            periodIncomes,
            periodExpenses,
            data.incomeTransactions,
            data.expenseTransactions,
            data.paymentPlans,
            data.completedPaymentPlans,
            data.cashAccountsSummary.accounts,
            data.cashAccountsSummary.totalLoanedMoney,
            payrollRecords
        ) {
            MonthlyReportPdfGenerator.PdfReportPayload(
                monthName = monthName,
                year = selectedYear,
                monthIndex = selectedMonth,
                incomes = periodIncomes,
                expenses = periodExpenses,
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
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .testTag("summary_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Top of the page: dropdown-style selectors for "Month" and "Year" + Compact Report Image Button
            item(key = "summary_period_selectors") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Month Selector
                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedTextField(
                            value = monthName,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Mes") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.CalendarMonth,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = "Seleccionar mes"
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { monthDropdownExpanded = true }
                                .testTag("summary_month_dropdown")
                        )
                    }

                    if (monthDropdownExpanded) {
                        CenteredSelectionPopupDialog(
                            title = "Seleccionar Mes",
                            subtitle = "Filtra el reporte por mes o año completo",
                            headerIcon = Icons.Default.CalendarMonth,
                            accentColor = MaterialTheme.colorScheme.primary,
                            options = buildList {
                                add(
                                    PopupSelectorOption(
                                        value = -1,
                                        label = "Todos",
                                        subtitle = "Resumen anual completo",
                                        icon = Icons.Default.CalendarMonth,
                                        isSelected = selectedMonth == -1,
                                        testTag = "summary_month_option_all"
                                    )
                                )
                                SPANISH_MONTHS.forEachIndexed { index, label ->
                                    add(
                                        PopupSelectorOption(
                                            value = index,
                                            label = label,
                                            icon = Icons.Default.CalendarMonth,
                                            isSelected = index == selectedMonth,
                                            testTag = "summary_month_option_$index"
                                        )
                                    )
                                }
                            },
                            onSelectOption = { monthIdx ->
                                selectedMonth = monthIdx
                                monthDropdownExpanded = false
                            },
                            onDismiss = { monthDropdownExpanded = false },
                            testTag = "summary_month_popup_dialog"
                        )
                    }

                    // Year Selector
                    Box(modifier = Modifier.weight(0.72f)) {
                        OutlinedTextField(
                            value = selectedYear.toString(),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Año") },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = "Seleccionar año"
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { yearDropdownExpanded = true }
                                .testTag("summary_year_dropdown")
                        )
                    }

                    if (yearDropdownExpanded) {
                        CenteredSelectionPopupDialog(
                            title = "Seleccionar Año",
                            subtitle = "Año fiscal del resumen",
                            headerIcon = Icons.Default.CalendarMonth,
                            accentColor = MaterialTheme.colorScheme.primary,
                            options = availableYears.map { year ->
                                PopupSelectorOption(
                                    value = year,
                                    label = year.toString(),
                                    icon = Icons.Default.CalendarMonth,
                                    isSelected = year == selectedYear,
                                    testTag = "summary_year_option_$year"
                                )
                            },
                            onSelectOption = { year ->
                                selectedYear = year
                                yearDropdownExpanded = false
                            },
                            onDismiss = { yearDropdownExpanded = false },
                            testTag = "summary_year_popup_dialog"
                        )
                    }

                    // Compact Button to Trigger Printable Monthly PDF Report
                    Surface(
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .height(54.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showMonthlyReportPdfDialog = true }
                            .testTag("generate_monthly_report_pdf_button"),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PictureAsPdf,
                                contentDescription = "Generar reporte mensual en PDF",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "PDF",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            // 2. Directly below: Card showing "Total de Entradas | Total de Salidas"
            item(key = "summary_inflows_outflows_card") {
                TotalInflowsOutflowsCard(
                    totalInflows = totalInflows,
                    totalOutflows = totalOutflows
                )
            }

            // 3. Underneath: Card for "Fuentes de Ingreso" (hierarchical dropdowns: Category -> Point of Sale -> Transactions sorted by date)
            item(key = "summary_sources_of_income_card") {
                SourcesOfIncomeCard(
                    incomes = periodIncomes,
                    onSelectTransaction = onSelectTransaction
                )
            }

            // 4. Underneath: Card for "Distribución de Salidas" (hierarchical dropdowns: Category -> Product -> Transactions sorted by date)
            item(key = "summary_outflow_distribution_card") {
                OutflowDistributionCard(
                    expenses = periodExpenses,
                    onSelectTransaction = onSelectTransaction
                )
            }

            // 5. "Resumen de Cuentas del Periodo" (charts only, no item list)
            item(key = "summary_period_account_chart_card") {
                PeriodAccountSummaryChartCard(
                    periodPlans = periodPaymentPlans,
                    monthName = monthName,
                    year = selectedYear
                )
            }

            // 6. Unified Combined Chart: Ingresos, Gastos y Aportaciones
            item(key = "summary_unified_financial_chart_card") {
                val allContributions = remember(data.paymentPlans, data.completedPaymentPlans) {
                    (data.paymentPlans + data.completedPaymentPlans)
                        .flatMap { it.contributions }
                        .distinctBy { it.id }
                }
                UnifiedFinancialComparisonChartCard(
                    incomeTransactions = data.incomeTransactions,
                    expenseTransactions = data.expenseTransactions,
                    contributions = allContributions,
                    selectedMonth = selectedMonth,
                    selectedYear = selectedYear,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun TotalInflowsOutflowsCard(
    totalInflows: Double,
    totalOutflows: Double
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("summary_inflows_outflows_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 18.dp, horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Total Inflows
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.TrendingUp,
                        contentDescription = null,
                        tint = IncomeGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Total de Entradas",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "$${LedgerViewModel.formatAmount(totalInflows)}",
                    style = MaterialTheme.typography.headlineSmall,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.ExtraBold,
                    color = IncomeGreen,
                    modifier = Modifier.testTag("summary_total_inflows_value")
                )
            }

            VerticalDivider(
                modifier = Modifier
                    .height(52.dp)
                    .padding(horizontal = 8.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )

            // Total Outflows
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.TrendingDown,
                        contentDescription = null,
                        tint = ExpenseRed,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Total de Salidas",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "$${LedgerViewModel.formatAmount(totalOutflows)}",
                    style = MaterialTheme.typography.headlineSmall,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.ExtraBold,
                    color = ExpenseRed,
                    modifier = Modifier.testTag("summary_total_outflows_value")
                )
            }
        }
    }
}

@Composable
private fun SourcesOfIncomeCard(
    incomes: List<LedgerTransaction>,
    onSelectTransaction: (LedgerTransaction) -> Unit
) {
    // Group incomes by normalized category name (e.g. "Ventas", other income categories)
    val categoriesList = remember(incomes) {
        incomes
            .groupBy { tx ->
                val isSale = tx.categoryType == CategoryType.POS.name ||
                    tx.posName.isNotBlank() ||
                    tx.category.equals("Venta", ignoreCase = true) ||
                    tx.category.equals("Ventas", ignoreCase = true)
                if (isSale) "Ventas" else tx.category.ifBlank { "Otros Ingresos" }
            }
            .map { (catName, txList) -> catName to txList }
            .sortedByDescending { (_, txList) -> txList.sumOf { it.amount } }
    }

    val totalIncomesAmount = remember(incomes) { incomes.sumOf { it.amount } }
    var isSectionExpanded by rememberSaveable { mutableStateOf(false) }
    var expandedCategories by rememberSaveable { mutableStateOf(setOf<String>()) }
    var expandedPosKeys by rememberSaveable { mutableStateOf(setOf<String>()) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isSectionExpanded) 180f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "sources_income_chevron"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("summary_sources_of_income_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isSectionExpanded) 1.3.dp else 1.dp,
            color = if (isSectionExpanded) IncomeGreen.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isSectionExpanded = !isSectionExpanded }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("summary_sources_of_income_toggle"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Payments,
                        contentDescription = null,
                        tint = IncomeGreen,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Fuentes de Ingreso",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "$${LedgerViewModel.formatAmount(totalIncomesAmount)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.ExtraBold,
                        color = IncomeGreen
                    )
                    Icon(
                        imageVector = Icons.Default.ExpandMore,
                        contentDescription = if (isSectionExpanded) "Contraer fuentes de ingreso" else "Desplegar fuentes de ingreso",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(22.dp)
                            .rotate(chevronRotation)
                    )
                }
            }

            AnimatedVisibility(
                visible = isSectionExpanded,
                enter = expandVertically(animationSpec = tween(220, easing = FastOutSlowInEasing)) + fadeIn(tween(180)),
                exit = shrinkVertically(animationSpec = tween(200, easing = FastOutSlowInEasing)) + fadeOut(tween(140))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    if (categoriesList.isEmpty()) {
                        Text(
                            text = "Sin entradas registradas en este periodo.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                categoriesList.forEach { (categoryName, categoryTransactions) ->
                    val categoryTotal = categoryTransactions.sumOf { it.amount }
                    val isCategoryExpanded = categoryName in expandedCategories
                    val isSaleCategory = categoryName == "Ventas" ||
                        categoryTransactions.any { it.posName.isNotBlank() || it.categoryType == CategoryType.POS.name }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isCategoryExpanded) {
                                IncomeGreen.copy(alpha = 0.5f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // Level 1: Category Row (e.g., "Ventas     $10,000.00")
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        expandedCategories = if (isCategoryExpanded) {
                                            expandedCategories - categoryName
                                        } else {
                                            expandedCategories + categoryName
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                                    .testTag("income_category_row_$categoryName"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = categoryName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "$${LedgerViewModel.formatAmount(categoryTotal)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = IncomeGreen
                                    )
                                    Icon(
                                        imageVector = if (isCategoryExpanded) {
                                            Icons.Default.ExpandLess
                                        } else {
                                            Icons.Default.ExpandMore
                                        },
                                        contentDescription = if (isCategoryExpanded) "Contraer" else "Desplegar",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            // Level 2: Point of Sale dropdowns (for Sales) OR direct transactions sorted by date
                            AnimatedVisibility(visible = isCategoryExpanded) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                                    if (isSaleCategory) {
                                        val byPos = categoryTransactions
                                            .groupBy { tx -> tx.posName.ifBlank { "Punto de Venta General" } }
                                            .map { (posName, posTxList) -> posName to posTxList }
                                            .sortedByDescending { (_, posTxList) -> posTxList.sumOf { it.amount } }

                                        byPos.forEach { (posName, posTransactions) ->
                                            val posKey = "${categoryName}::$posName"
                                            val isPosExpanded = posKey in expandedPosKeys
                                            val posTotal = posTransactions.sumOf { it.amount }
                                            val sortedPosTx = posTransactions.sortedByDescending { it.dateMillis }

                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.surface,
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(modifier = Modifier.fillMaxWidth()) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clickable {
                                                                expandedPosKeys = if (isPosExpanded) {
                                                                    expandedPosKeys - posKey
                                                                } else {
                                                                    expandedPosKeys + posKey
                                                                }
                                                            }
                                                            .padding(horizontal = 12.dp, vertical = 10.dp)
                                                            .testTag("income_pos_row_$posName"),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                            modifier = Modifier.weight(1f)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.Storefront,
                                                                contentDescription = null,
                                                                tint = MaterialTheme.colorScheme.primary,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                            Text(
                                                                text = posName,
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = MaterialTheme.colorScheme.onSurface
                                                            )
                                                        }

                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            Text(
                                                                text = "$${LedgerViewModel.formatAmount(posTotal)}",
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                fontFamily = JetBrainsMonoFamily,
                                                                fontWeight = FontWeight.Bold,
                                                                color = IncomeGreen
                                                            )
                                                            Icon(
                                                                imageVector = if (isPosExpanded) {
                                                                    Icons.Default.ExpandLess
                                                                } else {
                                                                    Icons.Default.ExpandMore
                                                                },
                                                                contentDescription = if (isPosExpanded) "Contraer" else "Desplegar",
                                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        }
                                                    }

                                                    // Level 3: Individual transactions sorted by date
                                                    AnimatedVisibility(visible = isPosExpanded) {
                                                        Column(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                                            sortedPosTx.forEach { tx ->
                                                                CompactTransactionRecordRow(
                                                                    transaction = tx,
                                                                    isIncome = true,
                                                                    onClick = { onSelectTransaction(tx) }
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    } else {
                                        val sortedTx = categoryTransactions.sortedByDescending { it.dateMillis }
                                        sortedTx.forEach { tx ->
                                            CompactTransactionRecordRow(
                                                transaction = tx,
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
}

private fun isPayrollTransaction(tx: LedgerTransaction): Boolean {
    val catNorm = LedgerViewModel.normalizePatternText(tx.category)
    val prodNorm = LedgerViewModel.normalizePatternText(tx.productName)
    val reasonNorm = LedgerViewModel.normalizePatternText(tx.reason)
    val payrollKeywords = listOf(
        "nomina",
        "nominas",
        "pago nomina",
        "pago de nomina",
        "adelanto de nomina",
        "adelanto nomina",
        "sueldo",
        "sueldos"
    )
    return payrollKeywords.any { kw ->
        catNorm == kw ||
            catNorm.startsWith("$kw ") ||
            prodNorm == kw ||
            prodNorm.startsWith("$kw ") ||
            prodNorm.startsWith("$kw:") ||
            reasonNorm == kw ||
            reasonNorm.startsWith("$kw ") ||
            reasonNorm.startsWith("$kw:") ||
            reasonNorm.startsWith("$kw -")
    }
}

@Composable
private fun OutflowDistributionCard(
    expenses: List<LedgerTransaction>,
    onSelectTransaction: (LedgerTransaction) -> Unit
) {
    // Group expenses by category (consolidating all payroll movements into "Nómina")
    val categoriesList = remember(expenses) {
        expenses
            .groupBy { tx ->
                when {
                    isPayrollTransaction(tx) -> "Nómina"
                    tx.categoryType == CategoryType.INVESTMENT.name ||
                        tx.category.equals("Inversión", ignoreCase = true) ||
                        tx.category.equals("Inversion", ignoreCase = true) -> "Inversión"
                    else -> tx.category.ifBlank { "Otros Gastos" }
                }
            }
            .map { (catName, txList) -> catName to txList }
            .sortedByDescending { (_, txList) -> txList.sumOf { it.amount } }
    }

    val totalExpensesAmount = remember(expenses) { expenses.sumOf { it.amount } }
    var isSectionExpanded by rememberSaveable { mutableStateOf(false) }
    var expandedExpenseCategories by rememberSaveable { mutableStateOf(setOf<String>()) }
    var expandedProductKeys by rememberSaveable { mutableStateOf(setOf<String>()) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isSectionExpanded) 180f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "outflow_distribution_chevron"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("summary_outflow_distribution_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isSectionExpanded) 1.3.dp else 1.dp,
            color = if (isSectionExpanded) ExpenseRed.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isSectionExpanded = !isSectionExpanded }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("summary_outflow_distribution_toggle"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.PieChart,
                        contentDescription = null,
                        tint = ExpenseRed,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Distribución de Salidas",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "$${LedgerViewModel.formatAmount(totalExpensesAmount)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.ExtraBold,
                        color = ExpenseRed
                    )
                    Icon(
                        imageVector = Icons.Default.ExpandMore,
                        contentDescription = if (isSectionExpanded) "Contraer distribución de salidas" else "Desplegar distribución de salidas",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(22.dp)
                            .rotate(chevronRotation)
                    )
                }
            }

            AnimatedVisibility(
                visible = isSectionExpanded,
                enter = expandVertically(animationSpec = tween(220, easing = FastOutSlowInEasing)) + fadeIn(tween(180)),
                exit = shrinkVertically(animationSpec = tween(200, easing = FastOutSlowInEasing)) + fadeOut(tween(140))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    if (categoriesList.isEmpty()) {
                        Text(
                            text = "Sin salidas registradas en este periodo.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                categoriesList.forEach { (categoryName, categoryTransactions) ->
                    val categoryTotal = categoryTransactions.sumOf { it.amount }
                    val isCategoryExpanded = categoryName in expandedExpenseCategories

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isCategoryExpanded) {
                                ExpenseRed.copy(alpha = 0.5f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // Level 1: Expense Category Row (e.g., "Inversión     $4,500.00")
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        expandedExpenseCategories = if (isCategoryExpanded) {
                                            expandedExpenseCategories - categoryName
                                        } else {
                                            expandedExpenseCategories + categoryName
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                                    .testTag("expense_category_row_$categoryName"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = categoryName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "$${LedgerViewModel.formatAmount(categoryTotal)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = ExpenseRed
                                    )
                                    Icon(
                                        imageVector = if (isCategoryExpanded) {
                                            Icons.Default.ExpandLess
                                        } else {
                                            Icons.Default.ExpandMore
                                        },
                                        contentDescription = if (isCategoryExpanded) "Contraer" else "Desplegar",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            // Level 2: Products / Concepts with activity during that period
                            AnimatedVisibility(visible = isCategoryExpanded) {
                                val byProductOrConcept = categoryTransactions
                                    .groupBy { tx ->
                                        if (categoryName == "Nómina" || isPayrollTransaction(tx)) {
                                            "Nómina"
                                        } else {
                                            tx.productName.ifBlank { tx.reason.ifBlank { "General" } }
                                        }
                                    }
                                    .map { (prodName, prodTxList) -> prodName to prodTxList }
                                    .sortedByDescending { (_, prodTxList) -> prodTxList.sumOf { it.amount } }

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                                    byProductOrConcept.forEach { (productName, productTransactions) ->
                                        val productKey = "${categoryName}::$productName"
                                        val isProductExpanded = productKey in expandedProductKeys
                                        val productTotal = productTransactions.sumOf { it.amount }
                                        val sortedProductTx = productTransactions.sortedByDescending { it.dateMillis }

                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.fillMaxWidth()) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable {
                                                            expandedProductKeys = if (isProductExpanded) {
                                                                expandedProductKeys - productKey
                                                            } else {
                                                                expandedProductKeys + productKey
                                                            }
                                                        }
                                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                                        .testTag("expense_product_row_$productName"),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Inventory2,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.secondary,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Text(
                                                            text = productName,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                    }

                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Text(
                                                            text = "$${LedgerViewModel.formatAmount(productTotal)}",
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontFamily = JetBrainsMonoFamily,
                                                            fontWeight = FontWeight.Bold,
                                                            color = ExpenseRed
                                                        )
                                                        Icon(
                                                            imageVector = if (isProductExpanded) {
                                                                Icons.Default.ExpandLess
                                                            } else {
                                                                Icons.Default.ExpandMore
                                                            },
                                                            contentDescription = if (isProductExpanded) "Contraer" else "Desplegar",
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }

                                                // Level 3: Individual records sorted by date
                                                AnimatedVisibility(visible = isProductExpanded) {
                                                    Column(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                                        sortedProductTx.forEach { tx ->
                                                            CompactTransactionRecordRow(
                                                                transaction = tx,
                                                                isIncome = false,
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
                }
            }
        }
    }
}

@Composable
private fun CompactTransactionRecordRow(
    transaction: LedgerTransaction,
    isIncome: Boolean,
    onClick: () -> Unit
) {
    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy", Locale("es", "MX")) }
    val dateLabel = remember(transaction.dateMillis) {
        dateFormatter.format(Date(transaction.dateMillis))
    }

    val subtitleText = remember(transaction) {
        buildString {
            append(dateLabel)
            if (isIncome && transaction.gorditasSold > 0) {
                append(" • ${transaction.gorditasSold} gorditas")
            } else if (!isIncome && transaction.productQuantity > 0.0 && transaction.productUnit.isNotBlank()) {
                val roundedQty = com.example.ui.components.roundQuantity2Decimals(transaction.productQuantity)
                val unitEs = translateUnitToSpanish(transaction.productUnit, roundedQty)
                append(" • ${com.example.ui.components.formatQuantityMax2Decimals(roundedQty)} $unitEs")
            }
            if (transaction.details.isNotBlank()) {
                append(" • ${translateUnitsInText(transaction.details)}")
            }
        }
    }

    val primaryTitle = remember(transaction, isIncome) {
        if (!isIncome && isPayrollTransaction(transaction)) {
            "Nómina"
        } else if (transaction.reason.isNotBlank()) {
            translateUnitsInText(transaction.reason)
        } else if (isIncome) {
            transaction.posName.ifBlank { transaction.category.ifBlank { "Ingreso" } }
        } else {
            transaction.productName.ifBlank { transaction.category.ifBlank { "Gasto" } }
        }
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .testTag("summary_tx_item_${transaction.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = primaryTitle,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${if (isIncome) "+" else "-"}$${LedgerViewModel.formatAmount(transaction.amount)}",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    color = if (isIncome) IncomeGreen else ExpenseRed
                )
                if (!isIncome && transaction.paymentStatus == PaymentStatus.PENDING.name) {
                    Text(
                        text = "Pendiente",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        softWrap = false,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun PeriodAccountSummaryChartCard(
    periodPlans: List<PaymentPlanUiModel>,
    monthName: String,
    year: Int
) {
    val totalScheduled = remember(periodPlans) {
        periodPlans.sumOf { it.plan.totalAmount }
    }
    val totalContributed = remember(periodPlans) {
        periodPlans.sumOf { it.paidAmount }
    }
    val totalRemaining = remember(totalScheduled, totalContributed) {
        (totalScheduled - totalContributed).coerceAtLeast(0.0)
    }
    val completionFraction = remember(totalScheduled, totalContributed) {
        if (totalScheduled > 0.0) {
            (totalContributed / totalScheduled).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }
    }
    val completionPercent = (completionFraction * 100f).toInt()

    val primaryColor = MaterialTheme.colorScheme.primary
    val greenColor = IncomeGreen
    val remainingColor = MaterialTheme.colorScheme.tertiary

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("summary_period_accounts_chart_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountBalanceWallet,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "Resumen de Cuentas del Periodo",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$monthName $year • ${periodPlans.size} cuenta(s)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "$completionPercent% cubierto",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            if (periodPlans.isEmpty()) {
                Text(
                    text = "No hay cuentas programadas para $monthName $year.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                // Visual Progress Bar Chart (Programado vs Aportado vs Restante)
                val maxVal = maxOf(totalScheduled, 1.0)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .padding(top = 8.dp, bottom = 4.dp)
                ) {
                    val slotWidth = size.width / 3f
                    val barWidth = (slotWidth * 0.48f).coerceAtMost(64.dp.toPx())

                    val bars = listOf(
                        Triple(totalScheduled, primaryColor, 0),
                        Triple(totalContributed, greenColor, 1),
                        Triple(totalRemaining, remainingColor, 2)
                    )

                    bars.forEach { (amount, color, index) ->
                        val centerX = index * slotWidth + slotWidth / 2f
                        val ratio = (amount / maxVal).toFloat().coerceIn(0.04f, 1f)
                        val barHeight = size.height * ratio

                        drawRoundRect(
                            color = color,
                            topLeft = Offset(centerX - barWidth / 2f, size.height - barHeight),
                            size = Size(barWidth, barHeight),
                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                        )
                    }
                }

                // Labels under the 3 bars
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    ChartMetricColumn(
                        label = "Total Programado",
                        amount = totalScheduled,
                        color = primaryColor
                    )
                    ChartMetricColumn(
                        label = "Total Aportado",
                        amount = totalContributed,
                        color = greenColor
                    )
                    ChartMetricColumn(
                        label = "Por Cubrir",
                        amount = totalRemaining,
                        color = remainingColor
                    )
                }

                // Overall stacked progress bar
                LinearProgressIndicator(
                    progress = { completionFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp)),
                    color = greenColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }
        }
    }
}

private data class UnifiedMonthlyBucket(
    val shortLabel: String,
    val fullLabel: String,
    val month: Int,
    val year: Int,
    val income: Double,
    val expense: Double,
    val contributions: Double
) {
    val netBalance: Double
        get() = income - expense
}

private enum class UnifiedChartDisplayMode(val label: String) {
    AREA("Área"),
    BAR("Barras")
}

private enum class UnifiedChartHorizon(val label: String) {
    LAST_6_MONTHS("6M"),
    LAST_12_MONTHS("12M"),
    CURRENT_YEAR("Año")
}

@Composable
private fun UnifiedFinancialComparisonChartCard(
    incomeTransactions: List<LedgerTransaction>,
    expenseTransactions: List<LedgerTransaction>,
    contributions: List<PaymentContribution>,
    selectedMonth: Int,
    selectedYear: Int,
    modifier: Modifier = Modifier
) {
    val isDark = isDarkThemeActive
    val incomeColor = if (isDark) Color(0xFF34D399) else Color(0xFF059669)
    val expenseColor = if (isDark) Color(0xFFF87171) else TerracottaExpense
    val contributionColor = if (isDark) Color(0xFF818CF8) else Color(0xFF4F46E5)

    var displayMode by rememberSaveable { mutableStateOf(UnifiedChartDisplayMode.AREA) }
    var timeHorizon by rememberSaveable { mutableStateOf(UnifiedChartHorizon.LAST_6_MONTHS) }

    var showIncomeSeries by rememberSaveable { mutableStateOf(true) }
    var showExpenseSeries by rememberSaveable { mutableStateOf(true) }
    var showContributionSeries by rememberSaveable { mutableStateOf(true) }

    val buckets = remember(
        incomeTransactions,
        expenseTransactions,
        contributions,
        selectedMonth,
        selectedYear,
        timeHorizon
    ) {
        val cal = Calendar.getInstance(Locale("es", "MX"))
        val shortMonths = listOf("Ene", "Feb", "Mar", "Abr", "May", "Jun", "Jul", "Ago", "Sep", "Oct", "Nov", "Dic")

        val anchorMonth = if (selectedMonth in 0..11) selectedMonth else 11
        val monthPairs: List<Pair<Int, Int>> = if (selectedMonth == -1) {
            (0..11).map { m -> selectedYear to m }
        } else {
            when (timeHorizon) {
                UnifiedChartHorizon.LAST_6_MONTHS -> {
                    (5 downTo 0).map { offset ->
                        val targetCal = Calendar.getInstance(Locale("es", "MX")).apply {
                            set(Calendar.YEAR, selectedYear)
                            set(Calendar.MONTH, anchorMonth)
                            set(Calendar.DAY_OF_MONTH, 1)
                            add(Calendar.MONTH, -offset)
                        }
                        targetCal.get(Calendar.YEAR) to targetCal.get(Calendar.MONTH)
                    }
                }
                UnifiedChartHorizon.LAST_12_MONTHS -> {
                    (11 downTo 0).map { offset ->
                        val targetCal = Calendar.getInstance(Locale("es", "MX")).apply {
                            set(Calendar.YEAR, selectedYear)
                            set(Calendar.MONTH, anchorMonth)
                            set(Calendar.DAY_OF_MONTH, 1)
                            add(Calendar.MONTH, -offset)
                        }
                        targetCal.get(Calendar.YEAR) to targetCal.get(Calendar.MONTH)
                    }
                }
                UnifiedChartHorizon.CURRENT_YEAR -> {
                    (0..11).map { m -> selectedYear to m }
                }
            }
        }

        monthPairs.map { (y, m) ->
            val incSum = incomeTransactions.sumOf { tx ->
                cal.timeInMillis = tx.dateMillis
                if (cal.get(Calendar.MONTH) == m && cal.get(Calendar.YEAR) == y) tx.amount else 0.0
            }
            val expSum = expenseTransactions.sumOf { tx ->
                cal.timeInMillis = tx.dateMillis
                if (cal.get(Calendar.MONTH) == m && cal.get(Calendar.YEAR) == y) tx.amount else 0.0
            }
            val contribSum = contributions.sumOf { c ->
                cal.timeInMillis = c.dateMillis
                if (cal.get(Calendar.MONTH) == m && cal.get(Calendar.YEAR) == y) c.amount else 0.0
            }

            UnifiedMonthlyBucket(
                shortLabel = shortMonths.getOrElse(m) { "Mes" },
                fullLabel = "${SPANISH_MONTHS.getOrElse(m) { "Mes" }} $y",
                month = m,
                year = y,
                income = incSum,
                expense = expSum,
                contributions = contribSum
            )
        }
    }

    val defaultIndex = remember(buckets, selectedMonth, selectedYear) {
        val matchIdx = buckets.indexOfLast { it.month == selectedMonth && it.year == selectedYear }
        if (matchIdx >= 0) matchIdx else (buckets.size - 1).coerceAtLeast(0)
    }

    var selectedBucketIndex by remember(buckets, defaultIndex) {
        mutableIntStateOf(defaultIndex)
    }

    val safeSelectedIndex = selectedBucketIndex.coerceIn(0, (buckets.size - 1).coerceAtLeast(0))
    val activeBucket = buckets.getOrNull(safeSelectedIndex)

    val animProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "unified_chart_progress"
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("summary_unified_financial_chart_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Minimal Executive Header: Title + Icon-Only Mode Switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (displayMode == UnifiedChartDisplayMode.AREA) {
                            Icons.Default.ShowChart
                        } else {
                            Icons.Default.BarChart
                        },
                        contentDescription = "Gráfica Unificada",
                        tint = incomeColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Gráfica Unificada",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UnifiedChartDisplayMode.entries.forEach { mode ->
                            val isSelected = displayMode == mode
                            Box(
                                modifier = Modifier
                                    .size(width = 36.dp, height = 30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) incomeColor else Color.Transparent)
                                    .clickable { displayMode = mode }
                                    .testTag("unified_chart_mode_${mode.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (mode == UnifiedChartDisplayMode.AREA) {
                                        Icons.Default.ShowChart
                                    } else {
                                        Icons.Default.BarChart
                                    },
                                    contentDescription = mode.label,
                                    tint = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 2. Slim Bar: Compact Horizon Segmented Pills + Active Month Net Balance
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ) {
                    Row(
                        modifier = Modifier.padding(2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        UnifiedChartHorizon.entries.forEach { horizon ->
                            val isSelected = timeHorizon == horizon
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent
                                    )
                                    .clickable { timeHorizon = horizon }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                                    .testTag("unified_chart_horizon_${horizon.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = horizon.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }

                if (activeBucket != null) {
                    val net = activeBucket.netBalance
                    val isPositiveNet = net >= 0.0
                    val netColor = if (isPositiveNet) incomeColor else expenseColor
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.testTag("unified_chart_tooltip_card")
                    ) {
                        Text(
                            text = "${activeBucket.shortLabel} ${activeBucket.year}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = netColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "${if (isPositiveNet) "+" else "-"}$${LedgerViewModel.formatAmount(kotlin.math.abs(net))}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.ExtraBold,
                                color = netColor,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            // 3. Unified Interactive Legend + Active Month Readout (Tap to toggle series)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UnifiedSeriesMetricChip(
                    label = "Ingresos",
                    amount = activeBucket?.income ?: 0.0,
                    color = incomeColor,
                    enabled = showIncomeSeries,
                    onClick = {
                        if (!showIncomeSeries || showExpenseSeries || showContributionSeries) {
                            showIncomeSeries = !showIncomeSeries
                        }
                    },
                    testTag = "unified_series_toggle_income",
                    modifier = Modifier.weight(1f)
                )
                UnifiedSeriesMetricChip(
                    label = "Gastos",
                    amount = activeBucket?.expense ?: 0.0,
                    color = expenseColor,
                    enabled = showExpenseSeries,
                    onClick = {
                        if (!showExpenseSeries || showIncomeSeries || showContributionSeries) {
                            showExpenseSeries = !showExpenseSeries
                        }
                    },
                    testTag = "unified_series_toggle_expense",
                    modifier = Modifier.weight(1f)
                )
                UnifiedSeriesMetricChip(
                    label = "Aportes",
                    amount = activeBucket?.contributions ?: 0.0,
                    color = contributionColor,
                    enabled = showContributionSeries,
                    onClick = {
                        if (!showContributionSeries || showIncomeSeries || showExpenseSeries) {
                            showContributionSeries = !showContributionSeries
                        }
                    },
                    testTag = "unified_series_toggle_contributions",
                    modifier = Modifier.weight(1f)
                )
            }

            // 4. Clean Cartesian Area / Grouped Bar Canvas
            UnifiedRechartsCanvas(
                buckets = buckets,
                selectedIndex = safeSelectedIndex,
                onSelectIndex = { selectedBucketIndex = it },
                displayMode = displayMode,
                showIncome = showIncomeSeries,
                showExpense = showExpenseSeries,
                showContributions = showContributionSeries,
                incomeColor = incomeColor,
                expenseColor = expenseColor,
                contributionColor = contributionColor,
                animProgress = animProgress,
                isDark = isDark
            )
        }
    }
}

@Composable
private fun UnifiedSeriesMetricChip(
    label: String,
    amount: Double,
    color: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        color = if (enabled) color.copy(alpha = 0.09f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
        border = BorderStroke(
            width = 1.dp,
            color = if (enabled) color.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (enabled) color else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (enabled) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (enabled) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = formatUnifiedCompactCurrency(amount),
                style = MaterialTheme.typography.labelLarge,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.ExtraBold,
                color = if (enabled) color else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun UnifiedRechartsCanvas(
    buckets: List<UnifiedMonthlyBucket>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    displayMode: UnifiedChartDisplayMode,
    showIncome: Boolean,
    showExpense: Boolean,
    showContributions: Boolean,
    incomeColor: Color,
    expenseColor: Color,
    contributionColor: Color,
    animProgress: Float,
    isDark: Boolean
) {
    val textMeasurer = rememberTextMeasurer()
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.35f else 0.55f)
    val axisLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val activeLabelColor = MaterialTheme.colorScheme.primary
    val surfaceColor = MaterialTheme.colorScheme.surface

    val maxValRaw = remember(buckets, showIncome, showExpense, showContributions) {
        buckets.maxOfOrNull { b ->
            var m = 0.0
            if (showIncome) m = maxOf(m, b.income)
            if (showExpense) m = maxOf(m, b.expense)
            if (showContributions) m = maxOf(m, b.contributions)
            m
        } ?: 0.0
    }
    val yMax = remember(maxValRaw) { calculateUnifiedNiceCeiling(maxValRaw) }

    val yTicks = remember(yMax) {
        val step = yMax / 4.0
        (0..4).map { i -> step * i }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(235.dp)
            .padding(top = 4.dp)
            .testTag("unified_recharts_canvas")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(buckets.size) {
                    if (buckets.isEmpty()) return@pointerInput
                    detectTapGestures { offset ->
                        val leftPad = 52.dp.toPx()
                        val rightPad = 14.dp.toPx()
                        val plotWidth = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                        val relX = (offset.x - leftPad).coerceIn(0f, plotWidth)
                        val stepX = if (buckets.size > 1) plotWidth / (buckets.size - 1) else plotWidth
                        val idx = if (buckets.size > 1) {
                            (relX / stepX).roundToInt().coerceIn(0, buckets.size - 1)
                        } else {
                            0
                        }
                        onSelectIndex(idx)
                    }
                }
                .pointerInput(buckets.size) {
                    if (buckets.isEmpty()) return@pointerInput
                    detectHorizontalDragGestures { change, _ ->
                        val leftPad = 52.dp.toPx()
                        val rightPad = 14.dp.toPx()
                        val plotWidth = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                        val relX = (change.position.x - leftPad).coerceIn(0f, plotWidth)
                        val stepX = if (buckets.size > 1) plotWidth / (buckets.size - 1) else plotWidth
                        val idx = if (buckets.size > 1) {
                            (relX / stepX).roundToInt().coerceIn(0, buckets.size - 1)
                        } else {
                            0
                        }
                        onSelectIndex(idx)
                    }
                }
        ) {
            val leftPad = 52.dp.toPx()
            val rightPad = 14.dp.toPx()
            val topPad = 14.dp.toPx()
            val bottomPad = 30.dp.toPx()

            val plotWidth = (size.width - leftPad - rightPad).coerceAtLeast(1f)
            val plotHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)
            val baselineY = topPad + plotHeight

            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

            // 1. Recharts CartesianGrid horizontal dashed lines & Y-axis compact currency labels
            yTicks.forEach { tickValue ->
                val ratio = if (yMax > 0) (tickValue / yMax).toFloat().coerceIn(0f, 1f) else 0f
                val y = baselineY - ratio * plotHeight

                drawLine(
                    color = gridColor,
                    start = Offset(leftPad, y),
                    end = Offset(leftPad + plotWidth, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = if (tickValue > 0.0) dashEffect else null
                )

                val labelText = formatUnifiedCompactCurrency(tickValue)
                val layoutResult = textMeasurer.measure(
                    text = labelText,
                    style = TextStyle(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = JetBrainsMonoFamily,
                        color = axisLabelColor
                    )
                )
                drawText(
                    textLayoutResult = layoutResult,
                    topLeft = Offset(
                        x = (leftPad - layoutResult.size.width - 6.dp.toPx()).coerceAtLeast(0f),
                        y = y - layoutResult.size.height / 2f
                    )
                )
            }

            if (buckets.isEmpty()) return@Canvas

            val n = buckets.size
            val xCoords = (0 until n).map { idx ->
                if (n == 1) {
                    leftPad + plotWidth / 2f
                } else if (displayMode == UnifiedChartDisplayMode.BAR) {
                    val slotWidth = plotWidth / n
                    leftPad + slotWidth * idx + slotWidth / 2f
                } else {
                    leftPad + (plotWidth / (n - 1)) * idx
                }
            }

            fun computeYCoords(selector: (UnifiedMonthlyBucket) -> Double): List<Float> {
                return buckets.map { b ->
                    val ratio = if (yMax > 0) (selector(b) / yMax).toFloat().coerceIn(0f, 1f) else 0f
                    baselineY - (ratio * plotHeight * animProgress)
                }
            }

            val incomeY = computeYCoords { it.income }
            val expenseY = computeYCoords { it.expense }
            val contribY = computeYCoords { it.contributions }

            // 2. Vertical Reference Line for Selected Month (Recharts ReferenceLine)
            val selIdx = selectedIndex.coerceIn(0, n - 1)
            val selX = xCoords[selIdx]
            drawLine(
                color = activeLabelColor.copy(alpha = 0.45f),
                start = Offset(selX, topPad),
                end = Offset(selX, baselineY),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = dashEffect
            )

            // 3. Draw Series in Area Mode or Grouped Bar Mode
            if (displayMode == UnifiedChartDisplayMode.AREA) {
                fun drawSmoothSeries(yCoords: List<Float>, seriesColor: Color, fillAlphaTop: Float) {
                    val strokePath = Path()
                    val fillPath = Path()

                    if (n == 1) {
                        val x = xCoords[0]
                        val y = yCoords[0]
                        drawLine(
                            color = seriesColor,
                            start = Offset(leftPad, y),
                            end = Offset(leftPad + plotWidth, y),
                            strokeWidth = 2.5.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    } else {
                        strokePath.moveTo(xCoords[0], yCoords[0])
                        fillPath.moveTo(xCoords[0], baselineY)
                        fillPath.lineTo(xCoords[0], yCoords[0])

                        for (i in 0 until n - 1) {
                            val x0 = xCoords[i]
                            val y0 = yCoords[i]
                            val x1 = xCoords[i + 1]
                            val y1 = yCoords[i + 1]
                            val controlX1 = x0 + (x1 - x0) * 0.45f
                            val controlX2 = x1 - (x1 - x0) * 0.45f

                            strokePath.cubicTo(controlX1, y0, controlX2, y1, x1, y1)
                            fillPath.cubicTo(controlX1, y0, controlX2, y1, x1, y1)
                        }

                        fillPath.lineTo(xCoords[n - 1], baselineY)
                        fillPath.close()

                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    seriesColor.copy(alpha = fillAlphaTop),
                                    seriesColor.copy(alpha = 0.01f)
                                ),
                                startY = topPad,
                                endY = baselineY
                            )
                        )

                        drawPath(
                            path = strokePath,
                            color = seriesColor,
                            style = Stroke(
                                width = 2.6.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }

                    // Draw Recharts data dots and active dot
                    for (i in 0 until n) {
                        val cx = xCoords[i]
                        val cy = yCoords[i]
                        val isSelected = i == selIdx

                        if (isSelected) {
                            drawCircle(
                                color = seriesColor.copy(alpha = 0.25f),
                                radius = 9.dp.toPx(),
                                center = Offset(cx, cy)
                            )
                            drawCircle(
                                color = surfaceColor,
                                radius = 5.5.dp.toPx(),
                                center = Offset(cx, cy)
                            )
                            drawCircle(
                                color = seriesColor,
                                radius = 4.dp.toPx(),
                                center = Offset(cx, cy)
                            )
                        } else {
                            drawCircle(
                                color = surfaceColor,
                                radius = 3.5.dp.toPx(),
                                center = Offset(cx, cy)
                            )
                            drawCircle(
                                color = seriesColor,
                                radius = 2.3.dp.toPx(),
                                center = Offset(cx, cy)
                            )
                        }
                    }
                }

                // Render from back to front so all enabled series remain crisp and legible
                if (showContributions) {
                    drawSmoothSeries(contribY, contributionColor, if (isDark) 0.24f else 0.16f)
                }
                if (showExpense) {
                    drawSmoothSeries(expenseY, expenseColor, if (isDark) 0.26f else 0.18f)
                }
                if (showIncome) {
                    drawSmoothSeries(incomeY, incomeColor, if (isDark) 0.32f else 0.22f)
                }
            } else {
                // Grouped Bar Mode (Recharts BarChart)
                val activeSeriesList = buildList {
                    if (showIncome) add(incomeY to incomeColor)
                    if (showExpense) add(expenseY to expenseColor)
                    if (showContributions) add(contribY to contributionColor)
                }
                val seriesCount = activeSeriesList.size.coerceAtLeast(1)
                val slotWidth = plotWidth / n
                val groupHighlightWidth = (slotWidth * 0.82f).coerceAtMost(54.dp.toPx())
                val barSpacing = 2.5.dp.toPx()
                val singleBarWidth = ((groupHighlightWidth - barSpacing * (seriesCount - 1)) / seriesCount)
                    .coerceIn(4.dp.toPx(), 18.dp.toPx())
                val totalBarsWidth = singleBarWidth * seriesCount + barSpacing * (seriesCount - 1)

                for (i in 0 until n) {
                    val groupCenterX = xCoords[i]
                    val isSelected = i == selIdx

                    if (isSelected) {
                        drawRoundRect(
                            color = activeLabelColor.copy(alpha = if (isDark) 0.12f else 0.08f),
                            topLeft = Offset(groupCenterX - groupHighlightWidth / 2f, topPad),
                            size = Size(groupHighlightWidth, plotHeight),
                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                        )
                    }

                    val startX = groupCenterX - totalBarsWidth / 2f
                    activeSeriesList.forEachIndexed { sIdx, (yList, sColor) ->
                        val topY = yList[i]
                        val rawBarHeight = (baselineY - topY).coerceAtLeast(3.dp.toPx())
                        val barLeft = startX + sIdx * (singleBarWidth + barSpacing)

                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = if (isSelected) {
                                    listOf(sColor, sColor.copy(alpha = 0.82f))
                                } else {
                                    listOf(sColor.copy(alpha = 0.78f), sColor.copy(alpha = 0.45f))
                                },
                                startY = topY,
                                endY = baselineY
                            ),
                            topLeft = Offset(barLeft, baselineY - rawBarHeight),
                            size = Size(singleBarWidth, rawBarHeight),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                }
            }

            // 4. XAxis Month Labels
            val labelStride = if (n > 8) 2 else 1
            for (i in 0 until n) {
                val isSelected = i == selIdx
                if (i % labelStride != 0 && !isSelected && i != n - 1) continue

                val bucket = buckets[i]
                val labelLayout = textMeasurer.measure(
                    text = bucket.shortLabel,
                    style = TextStyle(
                        fontSize = 10.sp,
                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                        color = if (isSelected) activeLabelColor else axisLabelColor
                    )
                )
                val labelX = (xCoords[i] - labelLayout.size.width / 2f)
                    .coerceIn(leftPad - 8.dp.toPx(), size.width - labelLayout.size.width)
                drawText(
                    textLayoutResult = labelLayout,
                    topLeft = Offset(
                        x = labelX,
                        y = baselineY + 8.dp.toPx()
                    )
                )
            }
        }
    }
}

private fun calculateUnifiedNiceCeiling(maxVal: Double): Double {
    if (maxVal <= 100.0) return 100.0
    val magnitude = Math.pow(10.0, kotlin.math.floor(kotlin.math.log10(maxVal)))
    val normalized = maxVal / magnitude
    val niceMultiplier = when {
        normalized <= 1.0 -> 1.0
        normalized <= 2.0 -> 2.0
        normalized <= 5.0 -> 5.0
        else -> 10.0
    }
    return niceMultiplier * magnitude
}

private fun formatUnifiedCompactCurrency(amount: Double): String {
    return when {
        amount >= 1_000_000.0 -> String.format(Locale.US, "$%.1fM", amount / 1_000_000.0)
        amount >= 1_000.0 -> {
            val k = amount / 1_000.0
            if (k % 1.0 == 0.0) String.format(Locale.US, "$%.0fk", k)
            else String.format(Locale.US, "$%.1fk", k)
        }
        else -> String.format(Locale.US, "$%.0f", amount)
    }
}

@Composable
private fun ChartMetricColumn(
    label: String,
    amount: Double,
    color: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "$${LedgerViewModel.formatAmount(amount)}",
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}
