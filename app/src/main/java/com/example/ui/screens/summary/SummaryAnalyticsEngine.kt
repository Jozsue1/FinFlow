package com.example.ui.screens.summary

import com.example.data.model.CategoryType
import com.example.data.model.LedgerTransaction
import com.example.data.model.PaymentContribution
import com.example.data.model.PaymentPlan
import com.example.data.model.PaymentStatus
import com.example.data.model.PayrollRecord
import com.example.data.model.TransactionType
import com.example.ui.viewmodel.CashAccountsSummaryUiModel
import com.example.ui.viewmodel.LedgerDashboardData
import com.example.ui.viewmodel.LedgerViewModel
import com.example.ui.viewmodel.PaymentPlanUiModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class SummaryDashboardTab(val label: String, val testTag: String) {
    OVERVIEW("Resumen", "summary_tab_overview"),
    CASHFLOW("Flujo", "summary_tab_cashflow"),
    INCOME("Ingresos", "summary_tab_income"),
    EXPENSES("Gastos", "summary_tab_expenses"),
    BALANCE("Balance", "summary_tab_balance")
}

enum class SummaryPeriodMode(val label: String) {
    MONTH("Mes"),
    QUARTER("Trimestre"),
    LAST_7_DAYS("7 días"),
    LAST_30_DAYS("30 días"),
    LAST_90_DAYS("90 días"),
    FULL_YEAR("Año"),
    CUSTOM("Rango")
}

enum class SummaryStatusFilter(val label: String) {
    ALL("Todos"),
    PAID("Pagados"),
    PENDING("Pendientes")
}

enum class SummaryMovementFilter(val label: String) {
    ALL("Todos"),
    INCOME_ONLY("Entradas"),
    EXPENSE_ONLY("Salidas")
}

data class SummaryLocalFilters(
    val periodMode: SummaryPeriodMode = SummaryPeriodMode.MONTH,
    val selectedMonth: Int = Calendar.getInstance(Locale("es", "MX")).get(Calendar.MONTH),
    val selectedYear: Int = Calendar.getInstance(Locale("es", "MX")).get(Calendar.YEAR),
    val customStartMillis: Long? = null,
    val customEndMillis: Long? = null,
    val movementFilter: SummaryMovementFilter = SummaryMovementFilter.ALL,
    val statusFilter: SummaryStatusFilter = SummaryStatusFilter.ALL,
    val selectedCategories: Set<String> = emptySet(),
    val searchQuery: String = ""
) {
    val activeExtraFiltersCount: Int
        get() {
            var count = 0
            if (periodMode != SummaryPeriodMode.MONTH) count++
            if (movementFilter != SummaryMovementFilter.ALL) count++
            if (statusFilter != SummaryStatusFilter.ALL) count++
            if (selectedCategories.isNotEmpty()) count += selectedCategories.size
            if (searchQuery.isNotBlank()) count++
            return count
        }

    val hasNonDefaultFilters: Boolean
        get() = activeExtraFiltersCount > 0

    fun activePeriodLabel(spanishMonths: List<String>): String {
        val sdf = SimpleDateFormat("dd MMM", Locale("es", "MX"))
        return when (periodMode) {
            SummaryPeriodMode.MONTH -> {
                if (selectedMonth == -1) "Todo $selectedYear"
                else "${spanishMonths.getOrElse(selectedMonth) { "Mes" }} $selectedYear"
            }
            SummaryPeriodMode.QUARTER -> {
                val m = if (selectedMonth in 0..11) selectedMonth else Calendar.getInstance().get(Calendar.MONTH)
                val q = (m / 3) + 1
                "T$q $selectedYear"
            }
            SummaryPeriodMode.LAST_7_DAYS -> "Últimos 7 días"
            SummaryPeriodMode.LAST_30_DAYS -> "Últimos 30 días"
            SummaryPeriodMode.LAST_90_DAYS -> "Últimos 90 días"
            SummaryPeriodMode.FULL_YEAR -> "Año $selectedYear"
            SummaryPeriodMode.CUSTOM -> {
                val s = customStartMillis?.let { sdf.format(Date(it)) } ?: "Inicio"
                val e = customEndMillis?.let { sdf.format(Date(it)) } ?: "Hoy"
                "$s – $e"
            }
        }
    }

    fun pdfMonthName(spanishMonths: List<String>): String =
        if (periodMode == SummaryPeriodMode.FULL_YEAR || selectedMonth == -1) "Todos"
        else spanishMonths.getOrElse(selectedMonth) { "Mes" }

    fun pdfMonthIndex(): Int =
        if (periodMode == SummaryPeriodMode.FULL_YEAR) -1 else selectedMonth
}

data class PeriodWindow(
    val startMillis: Long,
    val endMillis: Long,
    val prevStartMillis: Long,
    val prevEndMillis: Long,
    val daysCount: Int,
    val elapsedDays: Int
)

data class CategoryBreakdownItem(
    val name: String,
    val amount: Double,
    val shareFraction: Float,
    val txCount: Int,
    val previousAmount: Double,
    val deltaPercent: Double?,
    val transactions: List<LedgerTransaction>,
    val subGroups: List<SubGroupBreakdownItem> = emptyList()
)

data class SubGroupBreakdownItem(
    val name: String,
    val amount: Double,
    val shareOfParent: Float,
    val shareOfTotal: Float,
    val txCount: Int,
    val quantitySum: Double = 0.0,
    val unitLabel: String = "",
    val transactions: List<LedgerTransaction>
)

data class SeriesPointBucket(
    val shortLabel: String,
    val fullLabel: String,
    val income: Double,
    val expense: Double,
    val contributions: Double
) {
    val net: Double get() = income - expense
}

data class WeekdayActivityBucket(
    val dayIndex: Int, // 0=Lun .. 6=Dom
    val shortLabel: String,
    val fullLabel: String,
    val income: Double,
    val expense: Double,
    val incomeCount: Int,
    val expenseCount: Int
) {
    val net: Double get() = income - expense
}

enum class InsightTone {
    POSITIVE,
    WARNING,
    NEGATIVE,
    NEUTRAL
}

data class FinancialInsightItem(
    val id: String,
    val title: String,
    val body: String,
    val metricBadge: String,
    val tone: InsightTone,
    val targetTab: SummaryDashboardTab? = null
)

data class WaterfallStep(
    val label: String,
    val value: Double,
    val isTotal: Boolean = false,
    val isNegative: Boolean = false
)

data class SummaryHealthBreakdown(
    val score: Int,
    val statusLabel: String,
    val marginPoints: Int,
    val liquidityPoints: Int,
    val pendingControlPoints: Int,
    val consistencyPoints: Int
)

data class SummaryAnalyticsSnapshot(
    val window: PeriodWindow,
    val filteredTransactions: List<LedgerTransaction>,
    val incomes: List<LedgerTransaction>,
    val expenses: List<LedgerTransaction>,
    val totalIncome: Double,
    val totalExpense: Double,
    val netProfit: Double,
    val netMarginPercent: Double,
    val prevIncome: Double,
    val prevExpense: Double,
    val prevNetProfit: Double,
    val incomeDeltaPercent: Double?,
    val expenseDeltaPercent: Double?,
    val netDeltaPercent: Double?,
    val paidExpensesTotal: Double,
    val pendingExpensesTotal: Double,
    val pendingExpensesCount: Int,
    val payrollTotal: Double,
    val payrollRatioPercent: Double,
    val expenseRatioPercent: Double,
    val operatingInvestmentsTotal: Double,
    val otherExpensesTotal: Double,
    val totalGorditasSold: Long,
    val averageIncomeTicket: Double,
    val averagePricePerGordita: Double,
    val dailyAvgIncome: Double,
    val dailyAvgExpense: Double,
    val projectedIncome: Double,
    val projectedExpense: Double,
    val projectedNet: Double,
    val cashRunwayDays: Int?,
    val incomeByCategory: List<CategoryBreakdownItem>,
    val incomeByPos: List<CategoryBreakdownItem>,
    val expensesByCategory: List<CategoryBreakdownItem>,
    val topProducts: List<SubGroupBreakdownItem>,
    val weekdayActivity: List<WeekdayActivityBucket>,
    val periodTimeSeries: List<SeriesPointBucket>,
    val waterfallSteps: List<WaterfallStep>,
    val periodPlans: List<PaymentPlanUiModel>,
    val plansScheduledTotal: Double,
    val plansContributedTotal: Double,
    val plansRemainingTotal: Double,
    val plansCompletionFraction: Float,
    val periodContributionsTotal: Double,
    val periodPayrollRecords: List<PayrollRecord>,
    val periodPayrollRecordsTotal: Double,
    val liquidCashTotal: Double,
    val loanedMoneyTotal: Double,
    val totalPendingLiabilitiesAllTime: Double,
    val netOperatingEquity: Double,
    val liquidityCoverageRatio: Double?,
    val health: SummaryHealthBreakdown,
    val insights: List<FinancialInsightItem>,
    val availableCategories: List<String>,
    val cashAccountsSummary: CashAccountsSummaryUiModel
)

object SummaryAnalyticsEngine {

    val SPANISH_MONTHS = listOf(
        "Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
        "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre"
    )

    val SHORT_MONTHS = listOf(
        "Ene", "Feb", "Mar", "Abr", "May", "Jun",
        "Jul", "Ago", "Sep", "Oct", "Nov", "Dic"
    )

    private const val DAY_MS = 86_400_000L

    fun normalizeIncomeCategory(tx: LedgerTransaction): String {
        val isSale = tx.categoryType == CategoryType.POS.name ||
            tx.posName.isNotBlank() ||
            tx.category.equals("Venta", ignoreCase = true) ||
            tx.category.equals("Ventas", ignoreCase = true)
        return if (isSale) "Ventas" else tx.category.ifBlank { "Otros Ingresos" }
    }

    fun normalizeExpenseCategory(tx: LedgerTransaction): String = when {
        LedgerViewModel.isPayrollTransaction(tx) -> "Nómina"
        tx.categoryType == CategoryType.INVESTMENT.name ||
            tx.category.equals("Inversión", ignoreCase = true) ||
            tx.category.equals("Inversion", ignoreCase = true) -> "Inversión"
        else -> tx.category.ifBlank { "Otros Gastos" }
    }

    fun computePeriodWindow(filters: SummaryLocalFilters, nowMillis: Long = System.currentTimeMillis()): PeriodWindow {
        val cal = Calendar.getInstance(Locale("es", "MX"))

        fun startOfDay(ms: Long): Long {
            cal.timeInMillis = ms
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            return cal.timeInMillis
        }

        fun endOfDay(ms: Long): Long {
            cal.timeInMillis = ms
            cal.set(Calendar.HOUR_OF_DAY, 23)
            cal.set(Calendar.MINUTE, 59)
            cal.set(Calendar.SECOND, 59)
            cal.set(Calendar.MILLISECOND, 999)
            return cal.timeInMillis
        }

        val todayEnd = endOfDay(nowMillis)
        val (start, end, prevStart, prevEnd) = when (filters.periodMode) {
            SummaryPeriodMode.FULL_YEAR -> {
                cal.set(filters.selectedYear, Calendar.JANUARY, 1, 0, 0, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val s = cal.timeInMillis
                cal.set(filters.selectedYear, Calendar.DECEMBER, 31, 23, 59, 59)
                cal.set(Calendar.MILLISECOND, 999)
                val e = cal.timeInMillis
                cal.set(filters.selectedYear - 1, Calendar.JANUARY, 1, 0, 0, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val ps = cal.timeInMillis
                cal.set(filters.selectedYear - 1, Calendar.DECEMBER, 31, 23, 59, 59)
                cal.set(Calendar.MILLISECOND, 999)
                val pe = cal.timeInMillis
                listOf(s, e, ps, pe)
            }
            SummaryPeriodMode.MONTH -> {
                if (filters.selectedMonth == -1) {
                    cal.set(filters.selectedYear, Calendar.JANUARY, 1, 0, 0, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    val s = cal.timeInMillis
                    cal.set(filters.selectedYear, Calendar.DECEMBER, 31, 23, 59, 59)
                    cal.set(Calendar.MILLISECOND, 999)
                    val e = cal.timeInMillis
                    cal.set(filters.selectedYear - 1, Calendar.JANUARY, 1, 0, 0, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    val ps = cal.timeInMillis
                    cal.set(filters.selectedYear - 1, Calendar.DECEMBER, 31, 23, 59, 59)
                    cal.set(Calendar.MILLISECOND, 999)
                    val pe = cal.timeInMillis
                    listOf(s, e, ps, pe)
                } else {
                    cal.set(filters.selectedYear, filters.selectedMonth, 1, 0, 0, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    val s = cal.timeInMillis
                    val lastDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                    cal.set(Calendar.DAY_OF_MONTH, lastDay)
                    val e = endOfDay(cal.timeInMillis)

                    val prevCal = Calendar.getInstance(Locale("es", "MX")).apply {
                        set(filters.selectedYear, filters.selectedMonth, 1, 0, 0, 0)
                        set(Calendar.MILLISECOND, 0)
                        add(Calendar.MONTH, -1)
                    }
                    val ps = prevCal.timeInMillis
                    prevCal.set(Calendar.DAY_OF_MONTH, prevCal.getActualMaximum(Calendar.DAY_OF_MONTH))
                    val pe = endOfDay(prevCal.timeInMillis)
                    listOf(s, e, ps, pe)
                }
            }
            SummaryPeriodMode.QUARTER -> {
                val baseMonth = if (filters.selectedMonth in 0..11) filters.selectedMonth else Calendar.getInstance().get(Calendar.MONTH)
                val qStartMonth = (baseMonth / 3) * 3
                cal.set(filters.selectedYear, qStartMonth, 1, 0, 0, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val s = cal.timeInMillis
                cal.set(filters.selectedYear, qStartMonth + 2, 1, 0, 0, 0)
                cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
                val e = endOfDay(cal.timeInMillis)

                val pCal = Calendar.getInstance(Locale("es", "MX")).apply {
                    timeInMillis = s
                    add(Calendar.MONTH, -3)
                }
                val ps = pCal.timeInMillis
                pCal.add(Calendar.MONTH, 2)
                pCal.set(Calendar.DAY_OF_MONTH, pCal.getActualMaximum(Calendar.DAY_OF_MONTH))
                val pe = endOfDay(pCal.timeInMillis)
                listOf(s, e, ps, pe)
            }
            SummaryPeriodMode.LAST_7_DAYS -> {
                val s = startOfDay(nowMillis - 6L * DAY_MS)
                val e = todayEnd
                val ps = s - 7L * DAY_MS
                val pe = s - 1L
                listOf(s, e, ps, pe)
            }
            SummaryPeriodMode.LAST_30_DAYS -> {
                val s = startOfDay(nowMillis - 29L * DAY_MS)
                val e = todayEnd
                val ps = s - 30L * DAY_MS
                val pe = s - 1L
                listOf(s, e, ps, pe)
            }
            SummaryPeriodMode.LAST_90_DAYS -> {
                val s = startOfDay(nowMillis - 89L * DAY_MS)
                val e = todayEnd
                val ps = s - 90L * DAY_MS
                val pe = s - 1L
                listOf(s, e, ps, pe)
            }
            SummaryPeriodMode.CUSTOM -> {
                val rawS = filters.customStartMillis?.let { startOfDay(it) } ?: startOfDay(nowMillis - 29L * DAY_MS)
                val rawE = filters.customEndMillis?.let { endOfDay(it) } ?: todayEnd
                val s = min(rawS, rawE)
                val e = max(rawS, rawE)
                val span = (e - s + 1L).coerceAtLeast(DAY_MS)
                listOf(s, e, s - span, s - 1L)
            }
        }

        val totalDays = (((end - start) / DAY_MS) + 1L).toInt().coerceAtLeast(1)
        val effectiveEnd = min(end, todayEnd)
        val elapsed = if (start > todayEnd) 0
        else (((effectiveEnd - start) / DAY_MS) + 1L).toInt().coerceIn(1, totalDays)

        return PeriodWindow(
            startMillis = start,
            endMillis = end,
            prevStartMillis = prevStart,
            prevEndMillis = prevEnd,
            daysCount = totalDays,
            elapsedDays = elapsed
        )
    }

    private fun pctDelta(current: Double, previous: Double): Double? {
        if (abs(previous) < 0.01) return null
        return ((current - previous) / abs(previous)) * 100.0
    }

    fun compute(
        data: LedgerDashboardData,
        payrollRecords: List<PayrollRecord>,
        filters: SummaryLocalFilters,
        nowMillis: Long = System.currentTimeMillis()
    ): SummaryAnalyticsSnapshot {
        val window = computePeriodWindow(filters, nowMillis)
        val allTx = data.allTransactions

        // Dynamic categories list across all user data for filter sheet
        val availableCategories = buildSet {
            allTx.forEach { tx ->
                if (tx.type == TransactionType.INCOME.name) add(normalizeIncomeCategory(tx))
                else add(normalizeExpenseCategory(tx))
            }
        }.sorted()

        val cleanQuery = filters.searchQuery.trim().lowercase(Locale("es", "MX"))

        fun matchesCommonFilters(tx: LedgerTransaction): Boolean {
            if (filters.movementFilter == SummaryMovementFilter.INCOME_ONLY && tx.type != TransactionType.INCOME.name) return false
            if (filters.movementFilter == SummaryMovementFilter.EXPENSE_ONLY && tx.type != TransactionType.EXPENSE.name) return false
            if (filters.statusFilter == SummaryStatusFilter.PAID && tx.paymentStatus == PaymentStatus.PENDING.name) return false
            if (filters.statusFilter == SummaryStatusFilter.PENDING && tx.paymentStatus != PaymentStatus.PENDING.name) return false
            if (filters.selectedCategories.isNotEmpty()) {
                val cat = if (tx.type == TransactionType.INCOME.name) normalizeIncomeCategory(tx) else normalizeExpenseCategory(tx)
                if (cat !in filters.selectedCategories) return false
            }
            if (cleanQuery.isNotEmpty()) {
                val hay = "${tx.category} ${tx.posName} ${tx.productName} ${tx.reason} ${tx.details}".lowercase(Locale("es", "MX"))
                if (!hay.contains(cleanQuery)) return false
            }
            return true
        }

        val currentTx = allTx.filter { tx ->
            tx.dateMillis in window.startMillis..window.endMillis && matchesCommonFilters(tx)
        }.sortedByDescending { it.dateMillis }

        val prevTx = allTx.filter { tx ->
            tx.dateMillis in window.prevStartMillis..window.prevEndMillis && matchesCommonFilters(tx)
        }

        val incomes = currentTx.filter { it.type == TransactionType.INCOME.name }
        val expenses = currentTx.filter { it.type == TransactionType.EXPENSE.name }
        val prevIncomes = prevTx.filter { it.type == TransactionType.INCOME.name }
        val prevExpenses = prevTx.filter { it.type == TransactionType.EXPENSE.name }

        val totalIncome = incomes.sumOf { it.amount }
        val totalExpense = expenses.sumOf { it.amount }
        val netProfit = totalIncome - totalExpense
        val netMarginPercent = if (totalIncome > 0.0) (netProfit / totalIncome) * 100.0 else 0.0

        val prevIncome = prevIncomes.sumOf { it.amount }
        val prevExpense = prevExpenses.sumOf { it.amount }
        val prevNetProfit = prevIncome - prevExpense

        val paidExpensesTotal = expenses.filter { it.paymentStatus != PaymentStatus.PENDING.name }.sumOf { it.amount }
        val pendingExpensesList = expenses.filter { it.paymentStatus == PaymentStatus.PENDING.name }
        val pendingExpensesTotal = pendingExpensesList.sumOf { it.amount }

        val payrollExpenses = expenses.filter { LedgerViewModel.isPayrollTransaction(it) }
        val payrollTotal = payrollExpenses.sumOf { it.amount }
        val payrollRatioPercent = if (totalIncome > 0.0) (payrollTotal / totalIncome) * 100.0 else 0.0
        val expenseRatioPercent = if (totalIncome > 0.0) (totalExpense / totalIncome) * 100.0 else 0.0

        val operatingInvestmentsTotal = expenses.filter {
            !LedgerViewModel.isPayrollTransaction(it) && normalizeExpenseCategory(it) == "Inversión"
        }.sumOf { it.amount }
        val otherExpensesTotal = (totalExpense - payrollTotal - operatingInvestmentsTotal).coerceAtLeast(0.0)

        val totalGorditasSold = incomes.sumOf { it.gorditasSold.coerceAtLeast(0L) }
        val averageIncomeTicket = if (incomes.isNotEmpty()) totalIncome / incomes.size else 0.0
        val gorditasRevenue = incomes.filter { it.gorditasSold > 0L }.sumOf { it.amount }
        val averagePricePerGordita = if (totalGorditasSold > 0L) gorditasRevenue / totalGorditasSold else 0.0

        val elapsed = window.elapsedDays.coerceAtLeast(1)
        val dailyAvgIncome = totalIncome / elapsed
        val dailyAvgExpense = totalExpense / elapsed
        val projectedIncome = dailyAvgIncome * window.daysCount
        val projectedExpense = dailyAvgExpense * window.daysCount
        val projectedNet = projectedIncome - projectedExpense

        val cashSummary = data.cashAccountsSummary
        val liquidCashTotal = cashSummary.totalAvailableAcrossAccounts
        val loanedMoneyTotal = cashSummary.totalLoanedMoney
        val cashRunwayDays = if (dailyAvgExpense > 1.0 && liquidCashTotal > 0.0) {
            (liquidCashTotal / dailyAvgExpense).toInt().coerceAtMost(999)
        } else null

        // Income breakdowns (Category + POS)
        val prevIncomeByCatMap = prevIncomes.groupBy { normalizeIncomeCategory(it) }.mapValues { (_, l) -> l.sumOf { it.amount } }
        val incomeByCategory = incomes
            .groupBy { normalizeIncomeCategory(it) }
            .entries
            .map { (catName, list) ->
                val sum = list.sumOf { it.amount }
                val prevSum = prevIncomeByCatMap[catName] ?: 0.0
                val isSale = catName == "Ventas" || list.any { it.posName.isNotBlank() || it.categoryType == CategoryType.POS.name }
                val sub = if (isSale) {
                    list.groupBy { it.posName.ifBlank { "Punto de Venta General" } }
                        .entries
                        .map { (posName, pList) ->
                            val pSum = pList.sumOf { it.amount }
                            SubGroupBreakdownItem(
                                name = posName,
                                amount = pSum,
                                shareOfParent = if (sum > 0.0) (pSum / sum).toFloat().coerceIn(0f, 1f) else 0f,
                                shareOfTotal = if (totalIncome > 0.0) (pSum / totalIncome).toFloat().coerceIn(0f, 1f) else 0f,
                                txCount = pList.size,
                                quantitySum = pList.sumOf { it.gorditasSold.toDouble() },
                                unitLabel = "gorditas",
                                transactions = pList.sortedByDescending { it.dateMillis }
                            )
                        }.sortedByDescending { it.amount }
                } else emptyList()

                CategoryBreakdownItem(
                    name = catName,
                    amount = sum,
                    shareFraction = if (totalIncome > 0.0) (sum / totalIncome).toFloat().coerceIn(0f, 1f) else 0f,
                    txCount = list.size,
                    previousAmount = prevSum,
                    deltaPercent = pctDelta(sum, prevSum),
                    transactions = list.sortedByDescending { it.dateMillis },
                    subGroups = sub
                )
            }.sortedByDescending { it.amount }

        val prevIncomeByPosMap = prevIncomes.groupBy { it.posName.ifBlank { normalizeIncomeCategory(it) } }
            .mapValues { (_, l) -> l.sumOf { it.amount } }
        val incomeByPos = incomes
            .groupBy { it.posName.ifBlank { normalizeIncomeCategory(it) } }
            .entries
            .map { (posName, list) ->
                val sum = list.sumOf { it.amount }
                val prevSum = prevIncomeByPosMap[posName] ?: 0.0
                CategoryBreakdownItem(
                    name = posName,
                    amount = sum,
                    shareFraction = if (totalIncome > 0.0) (sum / totalIncome).toFloat().coerceIn(0f, 1f) else 0f,
                    txCount = list.size,
                    previousAmount = prevSum,
                    deltaPercent = pctDelta(sum, prevSum),
                    transactions = list.sortedByDescending { it.dateMillis }
                )
            }.sortedByDescending { it.amount }

        // Expenses breakdown (Category + Products)
        val prevExpenseByCatMap = prevExpenses.groupBy { normalizeExpenseCategory(it) }.mapValues { (_, l) -> l.sumOf { it.amount } }
        val expensesByCategory = expenses
            .groupBy { normalizeExpenseCategory(it) }
            .entries
            .map { (catName, list) ->
                val sum = list.sumOf { it.amount }
                val prevSum = prevExpenseByCatMap[catName] ?: 0.0
                val sub = list.groupBy { tx ->
                    if (catName == "Nómina" || LedgerViewModel.isPayrollTransaction(tx)) "Nómina"
                    else tx.productName.ifBlank { tx.reason.ifBlank { "General" } }
                }.entries.map { (prodName, pList) ->
                    val pSum = pList.sumOf { it.amount }
                    val qtySum = pList.sumOf { it.productQuantity.coerceAtLeast(0.0) }
                    val unit = pList.firstOrNull { it.productUnit.isNotBlank() }?.productUnit.orEmpty()
                    SubGroupBreakdownItem(
                        name = prodName,
                        amount = pSum,
                        shareOfParent = if (sum > 0.0) (pSum / sum).toFloat().coerceIn(0f, 1f) else 0f,
                        shareOfTotal = if (totalExpense > 0.0) (pSum / totalExpense).toFloat().coerceIn(0f, 1f) else 0f,
                        txCount = pList.size,
                        quantitySum = qtySum,
                        unitLabel = unit,
                        transactions = pList.sortedByDescending { it.dateMillis }
                    )
                }.sortedByDescending { it.amount }

                CategoryBreakdownItem(
                    name = catName,
                    amount = sum,
                    shareFraction = if (totalExpense > 0.0) (sum / totalExpense).toFloat().coerceIn(0f, 1f) else 0f,
                    txCount = list.size,
                    previousAmount = prevSum,
                    deltaPercent = pctDelta(sum, prevSum),
                    transactions = list.sortedByDescending { it.dateMillis },
                    subGroups = sub
                )
            }.sortedByDescending { it.amount }

        val topProducts = expensesByCategory
            .flatMap { it.subGroups }
            .groupBy { it.name }
            .entries
            .map { (name, items) ->
                val amt = items.sumOf { it.amount }
                SubGroupBreakdownItem(
                    name = name,
                    amount = amt,
                    shareOfParent = 1f,
                    shareOfTotal = if (totalExpense > 0.0) (amt / totalExpense).toFloat().coerceIn(0f, 1f) else 0f,
                    txCount = items.sumOf { it.txCount },
                    quantitySum = items.sumOf { it.quantitySum },
                    unitLabel = items.firstOrNull { it.unitLabel.isNotBlank() }?.unitLabel.orEmpty(),
                    transactions = items.flatMap { it.transactions }.sortedByDescending { it.dateMillis }
                )
            }
            .sortedByDescending { it.amount }
            .take(8)

        // Day-of-week activity pattern (Lun..Dom)
        val cal = Calendar.getInstance(Locale("es", "MX"))
        val dayShorts = listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom")
        val dayFulls = listOf("Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo")
        val incByDow = DoubleArray(7)
        val expByDow = DoubleArray(7)
        val incCntByDow = IntArray(7)
        val expCntByDow = IntArray(7)
        currentTx.forEach { tx ->
            cal.timeInMillis = tx.dateMillis
            val idx = when (cal.get(Calendar.DAY_OF_WEEK)) {
                Calendar.MONDAY -> 0
                Calendar.TUESDAY -> 1
                Calendar.WEDNESDAY -> 2
                Calendar.THURSDAY -> 3
                Calendar.FRIDAY -> 4
                Calendar.SATURDAY -> 5
                else -> 6
            }
            if (tx.type == TransactionType.INCOME.name) {
                incByDow[idx] += tx.amount
                incCntByDow[idx]++
            } else {
                expByDow[idx] += tx.amount
                expCntByDow[idx]++
            }
        }
        val weekdayActivity = (0..6).map { i ->
            WeekdayActivityBucket(
                dayIndex = i,
                shortLabel = dayShorts[i],
                fullLabel = dayFulls[i],
                income = incByDow[i],
                expense = expByDow[i],
                incomeCount = incCntByDow[i],
                expenseCount = expCntByDow[i]
            )
        }

        // Contributions & Payment Plans in window
        val allPlans = (data.paymentPlans + data.completedPaymentPlans).distinctBy { it.plan.id }
        val allContributions = allPlans.flatMap { it.contributions }.distinctBy { it.id }
        val periodContributions = allContributions.filter { it.dateMillis in window.startMillis..window.endMillis }
        val periodContributionsTotal = periodContributions.sumOf { it.amount }

        val periodPlans = data.paymentPlans
            .filter { it.plan.dueDateMillis in window.startMillis..window.endMillis }
            .sortedBy { it.plan.dueDateMillis }
        val plansScheduledTotal = periodPlans.sumOf { it.plan.totalAmount }
        val plansContributedTotal = periodPlans.sumOf { it.paidAmount }
        val plansRemainingTotal = (plansScheduledTotal - plansContributedTotal).coerceAtLeast(0.0)
        val plansCompletionFraction = if (plansScheduledTotal > 0.0) {
            (plansContributedTotal / plansScheduledTotal).toFloat().coerceIn(0f, 1f)
        } else 0f

        val periodPayrollRecords = payrollRecords.filter {
            it.paidAtMillis in window.startMillis..window.endMillis
        }.sortedByDescending { it.paidAtMillis }
        val periodPayrollRecordsTotal = periodPayrollRecords.sumOf { it.netPay }

        // Time series within the active window (daily or weekly/monthly buckets)
        val periodTimeSeries = buildPeriodTimeSeries(
            window = window,
            incomes = incomes,
            expenses = expenses,
            contributions = periodContributions
        )

        // Waterfall Bridge (Accounting Flow)
        val waterfallSteps = buildList {
            add(WaterfallStep("Entradas", totalIncome, isTotal = true, isNegative = false))
            if (operatingInvestmentsTotal > 0.0) {
                add(WaterfallStep("Inversión", operatingInvestmentsTotal, isNegative = true))
            }
            if (payrollTotal > 0.0) {
                add(WaterfallStep("Nómina", payrollTotal, isNegative = true))
            }
            if (otherExpensesTotal > 0.0) {
                add(WaterfallStep("Otros", otherExpensesTotal, isNegative = true))
            }
            add(WaterfallStep("Utilidad Neta", netProfit, isTotal = true, isNegative = netProfit < 0.0))
        }

        // Balance sheet totals (all-time current liabilities vs cash)
        val totalPendingLiabilitiesAllTime = data.expenseTransactions
            .filter { it.paymentStatus == PaymentStatus.PENDING.name }
            .sumOf { it.amount }
        val activePlansRemainingAll = data.paymentPlans
            .filter { !it.isMarkedAsPaid }
            .sumOf { it.remainingAmount.coerceAtLeast(0.0) }
        val totalShortTermObligations = totalPendingLiabilitiesAllTime + activePlansRemainingAll
        val netOperatingEquity = (liquidCashTotal + loanedMoneyTotal) - totalShortTermObligations
        val liquidityCoverageRatio = if (totalShortTermObligations > 0.0) {
            (liquidCashTotal / totalShortTermObligations)
        } else null

        // Financial Health Score (0..100)
        val marginPts = when {
            totalIncome <= 0.0 -> 10
            netMarginPercent >= 35.0 -> 40
            netMarginPercent >= 25.0 -> 34
            netMarginPercent >= 15.0 -> 27
            netMarginPercent >= 5.0 -> 18
            netMarginPercent >= 0.0 -> 12
            else -> 4
        }
        val liqPts = when {
            liquidityCoverageRatio == null && liquidCashTotal >= 0.0 -> 20
            (liquidityCoverageRatio ?: 0.0) >= 1.5 -> 25
            (liquidityCoverageRatio ?: 0.0) >= 1.0 -> 20
            (liquidityCoverageRatio ?: 0.0) >= 0.6 -> 13
            (liquidityCoverageRatio ?: 0.0) >= 0.25 -> 7
            else -> 3
        }
        val pendingShare = if (totalExpense > 0.0) pendingExpensesTotal / totalExpense else 0.0
        val pendingPts = when {
            pendingExpensesTotal <= 0.01 -> 20
            pendingShare <= 0.10 -> 16
            pendingShare <= 0.25 -> 11
            pendingShare <= 0.45 -> 6
            else -> 2
        }
        val activeIncomeDays = incomes.map { PaymentPlan.startOfDayMillis(it.dateMillis) }.toSet().size
        val consistencyRatio = if (elapsed > 0) activeIncomeDays.toDouble() / elapsed else 0.0
        val consistencyPts = when {
            consistencyRatio >= 0.70 -> 15
            consistencyRatio >= 0.45 -> 11
            consistencyRatio >= 0.20 -> 7
            activeIncomeDays > 0 -> 4
            else -> 0
        }
        val healthScore = (marginPts + liqPts + pendingPts + consistencyPts).coerceIn(0, 100)
        val healthLabel = when {
            healthScore >= 80 -> "Excelente"
            healthScore >= 65 -> "Saludable"
            healthScore >= 45 -> "Moderada"
            else -> "Atención"
        }
        val health = SummaryHealthBreakdown(
            score = healthScore,
            statusLabel = healthLabel,
            marginPoints = marginPts,
            liquidityPoints = liqPts,
            pendingControlPoints = pendingPts,
            consistencyPoints = consistencyPts
        )

        // Smart Data-Driven Insights
        val insights = buildInsights(
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            netProfit = netProfit,
            netMarginPercent = netMarginPercent,
            incomeDeltaPercent = pctDelta(totalIncome, prevIncome),
            pendingExpensesTotal = pendingExpensesTotal,
            pendingExpensesCount = pendingExpensesList.size,
            payrollTotal = payrollTotal,
            payrollRatioPercent = payrollRatioPercent,
            incomeByPos = incomeByPos,
            expensesByCategory = expensesByCategory,
            weekdayActivity = weekdayActivity,
            liquidityCoverageRatio = liquidityCoverageRatio,
            liquidCashTotal = liquidCashTotal
        )

        return SummaryAnalyticsSnapshot(
            window = window,
            filteredTransactions = currentTx,
            incomes = incomes,
            expenses = expenses,
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            netProfit = netProfit,
            netMarginPercent = netMarginPercent,
            prevIncome = prevIncome,
            prevExpense = prevExpense,
            prevNetProfit = prevNetProfit,
            incomeDeltaPercent = pctDelta(totalIncome, prevIncome),
            expenseDeltaPercent = pctDelta(totalExpense, prevExpense),
            netDeltaPercent = pctDelta(netProfit, prevNetProfit),
            paidExpensesTotal = paidExpensesTotal,
            pendingExpensesTotal = pendingExpensesTotal,
            pendingExpensesCount = pendingExpensesList.size,
            payrollTotal = payrollTotal,
            payrollRatioPercent = payrollRatioPercent,
            expenseRatioPercent = expenseRatioPercent,
            operatingInvestmentsTotal = operatingInvestmentsTotal,
            otherExpensesTotal = otherExpensesTotal,
            totalGorditasSold = totalGorditasSold,
            averageIncomeTicket = averageIncomeTicket,
            averagePricePerGordita = averagePricePerGordita,
            dailyAvgIncome = dailyAvgIncome,
            dailyAvgExpense = dailyAvgExpense,
            projectedIncome = projectedIncome,
            projectedExpense = projectedExpense,
            projectedNet = projectedNet,
            cashRunwayDays = cashRunwayDays,
            incomeByCategory = incomeByCategory,
            incomeByPos = incomeByPos,
            expensesByCategory = expensesByCategory,
            topProducts = topProducts,
            weekdayActivity = weekdayActivity,
            periodTimeSeries = periodTimeSeries,
            waterfallSteps = waterfallSteps,
            periodPlans = periodPlans,
            plansScheduledTotal = plansScheduledTotal,
            plansContributedTotal = plansContributedTotal,
            plansRemainingTotal = plansRemainingTotal,
            plansCompletionFraction = plansCompletionFraction,
            periodContributionsTotal = periodContributionsTotal,
            periodPayrollRecords = periodPayrollRecords,
            periodPayrollRecordsTotal = periodPayrollRecordsTotal,
            liquidCashTotal = liquidCashTotal,
            loanedMoneyTotal = loanedMoneyTotal,
            totalPendingLiabilitiesAllTime = totalPendingLiabilitiesAllTime,
            netOperatingEquity = netOperatingEquity,
            liquidityCoverageRatio = liquidityCoverageRatio,
            health = health,
            insights = insights,
            availableCategories = availableCategories,
            cashAccountsSummary = cashSummary
        )
    }

    private fun buildPeriodTimeSeries(
        window: PeriodWindow,
        incomes: List<LedgerTransaction>,
        expenses: List<LedgerTransaction>,
        contributions: List<PaymentContribution>
    ): List<SeriesPointBucket> {
        val cal = Calendar.getInstance(Locale("es", "MX"))
        val dayLabelFmt = SimpleDateFormat("d", Locale("es", "MX"))
        val fullDayFmt = SimpleDateFormat("dd MMM yyyy", Locale("es", "MX"))

        return when {
            window.daysCount <= 14 -> {
                // Daily buckets
                (0 until window.daysCount).map { offset ->
                    val dayStart = window.startMillis + offset * DAY_MS
                    val dayEnd = dayStart + DAY_MS - 1L
                    SeriesPointBucket(
                        shortLabel = SimpleDateFormat("EEE", Locale("es", "MX")).format(Date(dayStart)).take(3).replace(".", "").replaceFirstChar { it.uppercase() },
                        fullLabel = fullDayFmt.format(Date(dayStart)),
                        income = incomes.filter { it.dateMillis in dayStart..dayEnd }.sumOf { it.amount },
                        expense = expenses.filter { it.dateMillis in dayStart..dayEnd }.sumOf { it.amount },
                        contributions = contributions.filter { it.dateMillis in dayStart..dayEnd }.sumOf { it.amount }
                    )
                }
            }
            window.daysCount <= 45 -> {
                // Group into ~5-day or weekly chunks for super clean mobile legibility
                val stepDays = if (window.daysCount <= 31) 4 else 6
                val list = mutableListOf<SeriesPointBucket>()
                var cursor = window.startMillis
                while (cursor <= window.endMillis) {
                    val bucketEnd = min(cursor + stepDays * DAY_MS - 1L, window.endMillis)
                    val sLabel = dayLabelFmt.format(Date(cursor))
                    val eLabel = SimpleDateFormat("dd MMM", Locale("es", "MX")).format(Date(bucketEnd)).replace(".", "")
                    list.add(
                        SeriesPointBucket(
                            shortLabel = sLabel,
                            fullLabel = "${dayLabelFmt.format(Date(cursor))} – $eLabel",
                            income = incomes.filter { it.dateMillis in cursor..bucketEnd }.sumOf { it.amount },
                            expense = expenses.filter { it.dateMillis in cursor..bucketEnd }.sumOf { it.amount },
                            contributions = contributions.filter { it.dateMillis in cursor..bucketEnd }.sumOf { it.amount }
                        )
                    )
                    cursor = bucketEnd + 1L
                }
                list
            }
            else -> {
                // Monthly buckets
                val list = mutableListOf<SeriesPointBucket>()
                cal.timeInMillis = window.startMillis
                cal.set(Calendar.DAY_OF_MONTH, 1)
                while (cal.timeInMillis <= window.endMillis && list.size < 18) {
                    val y = cal.get(Calendar.YEAR)
                    val m = cal.get(Calendar.MONTH)
                    val mStart = cal.timeInMillis
                    cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
                    cal.set(Calendar.HOUR_OF_DAY, 23)
                    cal.set(Calendar.MINUTE, 59)
                    cal.set(Calendar.SECOND, 59)
                    cal.set(Calendar.MILLISECOND, 999)
                    val mEnd = cal.timeInMillis
                    list.add(
                        SeriesPointBucket(
                            shortLabel = SHORT_MONTHS.getOrElse(m) { "Mes" },
                            fullLabel = "${SPANISH_MONTHS.getOrElse(m) { "Mes" }} $y",
                            income = incomes.filter { it.dateMillis in mStart..mEnd }.sumOf { it.amount },
                            expense = expenses.filter { it.dateMillis in mStart..mEnd }.sumOf { it.amount },
                            contributions = contributions.filter { it.dateMillis in mStart..mEnd }.sumOf { it.amount }
                        )
                    )
                    cal.add(Calendar.DAY_OF_MONTH, 1)
                    cal.set(Calendar.HOUR_OF_DAY, 0)
                    cal.set(Calendar.MINUTE, 0)
                    cal.set(Calendar.SECOND, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                }
                list
            }
        }
    }

    private fun buildInsights(
        totalIncome: Double,
        totalExpense: Double,
        netProfit: Double,
        netMarginPercent: Double,
        incomeDeltaPercent: Double?,
        pendingExpensesTotal: Double,
        pendingExpensesCount: Int,
        payrollTotal: Double,
        payrollRatioPercent: Double,
        incomeByPos: List<CategoryBreakdownItem>,
        expensesByCategory: List<CategoryBreakdownItem>,
        weekdayActivity: List<WeekdayActivityBucket>,
        liquidityCoverageRatio: Double?,
        liquidCashTotal: Double
    ): List<FinancialInsightItem> {
        val list = mutableListOf<FinancialInsightItem>()

        if (totalIncome > 0.0 || totalExpense > 0.0) {
            val tone = when {
                netMarginPercent >= 20.0 -> InsightTone.POSITIVE
                netMarginPercent >= 0.0 -> InsightTone.NEUTRAL
                else -> InsightTone.NEGATIVE
            }
            val sign = if (netProfit >= 0) "+" else "-"
            list.add(
                FinancialInsightItem(
                    id = "margin",
                    title = if (netProfit >= 0) "Margen operativo" else "Déficit del periodo",
                    body = "Generas $sign$${LedgerViewModel.formatAmount(abs(netProfit))} netos con un margen del ${String.format(Locale.US, "%.1f", netMarginPercent)}%.",
                    metricBadge = "${String.format(Locale.US, "%.0f", netMarginPercent)}%",
                    tone = tone,
                    targetTab = SummaryDashboardTab.CASHFLOW
                )
            )
        }

        val topPos = incomeByPos.firstOrNull()
        if (topPos != null && topPos.amount > 0.0) {
            val pct = (topPos.shareFraction * 100f).roundToInt()
            list.add(
                FinancialInsightItem(
                    id = "top_pos",
                    title = "Principal fuente de ingreso",
                    body = "${topPos.name} concentra $pct% de tus entradas ($${LedgerViewModel.formatAmount(topPos.amount)}).",
                    metricBadge = "$pct%",
                    tone = InsightTone.POSITIVE,
                    targetTab = SummaryDashboardTab.INCOME
                )
            )
        }

        val topDay = weekdayActivity.maxByOrNull { it.income }
        if (topDay != null && topDay.income > 0.0) {
            list.add(
                FinancialInsightItem(
                    id = "peak_day",
                    title = "Día más rentable",
                    body = "Los ${topDay.fullLabel.lowercase(Locale("es", "MX"))} son tu pico de venta con $${LedgerViewModel.formatAmount(topDay.income)} acumulados.",
                    metricBadge = topDay.shortLabel,
                    tone = InsightTone.NEUTRAL,
                    targetTab = SummaryDashboardTab.CASHFLOW
                )
            )
        }

        val topExp = expensesByCategory.firstOrNull()
        if (topExp != null && topExp.amount > 0.0) {
            val pct = (topExp.shareFraction * 100f).roundToInt()
            list.add(
                FinancialInsightItem(
                    id = "top_exp",
                    title = "Mayor centro de costo",
                    body = "${topExp.name} representa $pct% de tus salidas ($${LedgerViewModel.formatAmount(topExp.amount)}).",
                    metricBadge = "$pct%",
                    tone = if (pct >= 60) InsightTone.WARNING else InsightTone.NEUTRAL,
                    targetTab = SummaryDashboardTab.EXPENSES
                )
            )
        }

        if (pendingExpensesTotal > 0.01) {
            list.add(
                FinancialInsightItem(
                    id = "pending",
                    title = "Gastos por liquidar",
                    body = "Tienes $pendingExpensesCount gasto(s) pendiente(s) por $${LedgerViewModel.formatAmount(pendingExpensesTotal)}.",
                    metricBadge = "$pendingExpensesCount pend.",
                    tone = InsightTone.WARNING,
                    targetTab = SummaryDashboardTab.EXPENSES
                )
            )
        }

        if (payrollTotal > 0.0 && totalIncome > 0.0) {
            list.add(
                FinancialInsightItem(
                    id = "payroll",
                    title = "Peso de la nómina",
                    body = "La nómina equivale al ${String.format(Locale.US, "%.1f", payrollRatioPercent)}% de tus ingresos totales del periodo.",
                    metricBadge = "${String.format(Locale.US, "%.0f", payrollRatioPercent)}%",
                    tone = if (payrollRatioPercent > 35.0) InsightTone.WARNING else InsightTone.POSITIVE,
                    targetTab = SummaryDashboardTab.EXPENSES
                )
            )
        }

        if (incomeDeltaPercent != null && abs(incomeDeltaPercent) >= 1.0) {
            val up = incomeDeltaPercent > 0
            list.add(
                FinancialInsightItem(
                    id = "mom_income",
                    title = if (up) "Crecimiento en entradas" else "Baja en entradas",
                    body = "Tus ingresos ${if (up) "subieron" else "bajaron"} ${String.format(Locale.US, "%.1f", abs(incomeDeltaPercent))}% respecto al periodo anterior.",
                    metricBadge = "${if (up) "+" else "-"}${String.format(Locale.US, "%.0f", abs(incomeDeltaPercent))}%",
                    tone = if (up) InsightTone.POSITIVE else InsightTone.WARNING,
                    targetTab = SummaryDashboardTab.CASHFLOW
                )
            )
        }

        if (liquidityCoverageRatio != null) {
            val covPct = (liquidityCoverageRatio * 100.0).roundToInt()
            list.add(
                FinancialInsightItem(
                    id = "coverage",
                    title = "Cobertura de liquidez",
                    body = "Tu efectivo en cajas ($${LedgerViewModel.formatAmount(liquidCashTotal)}) cubre $covPct% de tus obligaciones activas.",
                    metricBadge = "${covPct}%",
                    tone = if (liquidityCoverageRatio >= 1.0) InsightTone.POSITIVE else InsightTone.WARNING,
                    targetTab = SummaryDashboardTab.BALANCE
                )
            )
        }

        return list.take(6)
    }

    fun formatCompactCurrency(amount: Double): String {
        val sign = if (amount < 0.0) "-" else ""
        val absVal = abs(amount)
        return when {
            absVal >= 1_000_000.0 -> String.format(Locale.US, "%s$%.1fM", sign, absVal / 1_000_000.0)
            absVal >= 1_000.0 -> {
                val k = absVal / 1_000.0
                if (k >= 100.0 || k % 1.0 == 0.0) String.format(Locale.US, "%s$%.0fk", sign, k)
                else String.format(Locale.US, "%s$%.1fk", sign, k)
            }
            else -> String.format(Locale.US, "%s$%.0f", sign, absVal)
        }
    }

    fun calculateNiceCeiling(maxVal: Double): Double {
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
}
