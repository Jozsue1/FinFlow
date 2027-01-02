package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.view.WindowManager
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import com.example.ui.components.SafeModalDialog
import com.example.ui.components.dismissSoftKeyboardNow
import com.example.ui.components.isSoftKeyboardCurrentlyVisible
import com.example.data.model.AttendanceDayState
import com.example.data.model.CategoryType
import com.example.data.model.ContributionStatus
import com.example.data.model.EmployeeRecord
import com.example.data.model.LedgerTransaction
import com.example.data.model.PaymentContribution
import com.example.data.model.PaymentPlan
import com.example.data.model.PaymentStatus
import com.example.data.model.PayrollAdvanceItem
import com.example.data.model.PayrollRecord
import com.example.ui.components.KeyboardDismissOnBackHandler
import com.example.ui.components.formatShortDate
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFinFlowThemePreset
import com.example.ui.theme.isDarkThemeActive
import com.example.ui.viewmodel.LedgerDashboardData
import com.example.ui.viewmodel.LedgerViewModel
import com.example.ui.viewmodel.PaymentPlanUiModel
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

data class PayrollWeekGroup(
    val year: Long,
    val weekOfYear: Long,
    val records: List<PayrollRecord>,
    val totalPaid: Double
)

enum class PayrollSectionViewMode(val label: String) {
    WEEKLY_PAYROLLS("Nóminas Semanales"),
    ATTENDANCE_AND_STAFF("Asistencia y Cálculo"),
    ALL_PAYMENTS("Historial de Pagos")
}

enum class PayrollPaymentFilter(val label: String) {
    ALL("Todos"),
    PLAN_CONTRIBUTIONS("Pagos Plan Nómina"),
    OFFICIAL_RECEIPTS("Recibos Empleados"),
    EXPENSES_AND_ADVANCES("Gastos / Adelantos")
}

enum class UnifiedPayrollPaymentSource(val badgeLabel: String) {
    OFFICIAL_RECEIPT("Recibo Nómina"),
    PLAN_CONTRIBUTION("Pago Plan Nómina"),
    DIRECT_EXPENSE("Gasto / Adelanto")
}

data class UnifiedPayrollPaymentItem(
    val id: String,
    val year: Long,
    val weekOfYear: Long,
    val dateMillis: Long,
    val title: String,
    val subtitle: String,
    val amount: Double,
    val source: UnifiedPayrollPaymentSource,
    val statusLabel: String,
    val isPaidStatus: Boolean,
    val payrollRecord: PayrollRecord? = null,
    val planContribution: PaymentContribution? = null,
    val parentPlanUi: PaymentPlanUiModel? = null,
    val expenseTransaction: LedgerTransaction? = null
)

data class DayPayrollActivity(
    val dayKey: String,
    val shortLabel: String,
    val dateMillis: Long,
    val paidAmount: Double,
    val presentCount: Int,
    val isToday: Boolean
)

data class WeeklyPayrollSummary(
    val year: Long,
    val weekOfYear: Long,
    val weekStartMillis: Long,
    val weekEndMillis: Long,
    val dateRangeLabel: String,
    val isCurrentWeek: Boolean,
    val linkedPayrollPlans: List<PaymentPlanUiModel>,
    val officialReceipts: List<PayrollRecord>,
    val planContributions: List<Pair<PaymentPlanUiModel, PaymentContribution>>,
    val payrollExpenses: List<LedgerTransaction>,
    val unifiedPayments: List<UnifiedPayrollPaymentItem>,
    val weeklyTargetAmount: Double,
    val totalPaidAmount: Double,
    val remainingAmount: Double,
    val progressFraction: Float,
    val isFullyLiquidated: Boolean,
    val dayActivities: List<DayPayrollActivity>,
    val employeesInWeek: List<EmployeeRecord> = emptyList()
)

private data class EmployeeWeekPayrollSnapshot(
    val daysWorked: Double,
    val dailyRate: Double,
    val baseEarned: Double,
    val totalEarned: Double,
    val weekAdvances: List<PayrollAdvanceItem>,
    val advancesTotal: Double,
    val directPaidAbonos: List<PaymentContribution>,
    val directPaidAbonosTotal: Double,
    val enCajaAbonosTotal: Double,
    val totalAlreadyPaid: Double,
    val pendingNetToPay: Double,
    val pendingToCover: Double,
    val officialReceipt: PayrollRecord?
) {
    val isFullyCoveredInCaja: Boolean
        get() = officialReceipt == null && pendingNetToPay > 0.009 && pendingToCover <= 0.009 && enCajaAbonosTotal > 0.009
}

private fun buildEmployeeWeekPayrollSnapshot(
    emp: EmployeeRecord,
    year: Long,
    weekOfYear: Long,
    contribsInWeek: List<Pair<PaymentPlanUiModel, PaymentContribution>>,
    officialReceipt: PayrollRecord?,
    isCurrentWeek: Boolean = false
): EmployeeWeekPayrollSnapshot {
    val row = LedgerViewModel.computeEmployeePayrollRow(
        emp = emp,
        year = year,
        weekOfYear = weekOfYear,
        planContributions = contribsInWeek.map { (planUi, contrib) -> planUi.plan to contrib },
        officialReceipt = officialReceipt,
        isCurrentWeek = isCurrentWeek
    )
    val advancesTotal = row.weekAdvances.sumOf { it.amount }
    val directPaidAbonosTotal = row.priorPaidAbons.sumOf { it.amount }

    return EmployeeWeekPayrollSnapshot(
        daysWorked = row.daysWorked,
        dailyRate = row.dailyRate,
        baseEarned = row.baseEarned,
        totalEarned = row.totalEarned,
        weekAdvances = row.weekAdvances,
        advancesTotal = advancesTotal,
        directPaidAbonos = row.priorPaidAbons,
        directPaidAbonosTotal = directPaidAbonosTotal,
        enCajaAbonosTotal = row.enCajaTotal,
        totalAlreadyPaid = row.alreadyPaidTotal,
        pendingNetToPay = row.pendingNetPay,
        pendingToCover = row.pendingToCover,
        officialReceipt = row.officialReceipt
    )
}

private fun formatEditablePayrollAmount(amount: Double): String {
    if (amount <= 0.0) return ""
    val rounded = kotlin.math.round(amount * 100.0) / 100.0
    return if (rounded % 1.0 == 0.0) {
        rounded.toLong().toString()
    } else {
        String.format(Locale.US, "%.2f", rounded)
    }
}

fun currentDayAttendanceKey(nowMillis: Long = System.currentTimeMillis()): String {
    val cal = Calendar.getInstance(Locale("es", "MX")).apply {
        timeInMillis = nowMillis
    }
    return when (cal.get(Calendar.DAY_OF_WEEK)) {
        Calendar.MONDAY -> "LUN"
        Calendar.TUESDAY -> "MAR"
        Calendar.WEDNESDAY -> "MIE"
        Calendar.THURSDAY -> "JUE"
        Calendar.FRIDAY -> "VIE"
        Calendar.SATURDAY -> "SAB"
        Calendar.SUNDAY -> "SAB" // Workweek is Monday to Saturday
        else -> "LUN"
    }
}

private fun resolvePayrollYearAndWeek(record: PayrollRecord): Pair<Long, Long> {
    return if (record.year > 2000L && record.weekOfYear in 1L..53L) {
        record.year to record.weekOfYear
    } else {
        val ts = record.paidAtMillis.takeIf { it > 0L } ?: record.periodEndMillis
        LedgerTransaction.computeYearAndWeek(ts)
    }
}

private fun resolvePlanDueYearAndWeek(planUi: PaymentPlanUiModel): Pair<Long, Long> {
    return if (planUi.dueYear > 2000L && planUi.dueWeekOfYear in 1L..53L) {
        planUi.dueYear to planUi.dueWeekOfYear
    } else {
        val ts = planUi.plan.dueDateMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
        LedgerTransaction.computeYearAndWeek(ts)
    }
}

private fun isWeekOnOrBefore(year: Long, weekOfYear: Long, maxYear: Long, maxWeek: Long): Boolean {
    return year < maxYear || (year == maxYear && weekOfYear <= maxWeek)
}

private fun extractExplicitPayrollWeekFromExpense(
    tx: LedgerTransaction,
    allPayrollPlans: List<PaymentPlanUiModel>
): Pair<Long, Long>? {
    val combinedText = "${tx.reason} ${tx.details} ${tx.productName}"
    // 1. Check if the expense explicitly references a specific Nómina Payment Plan's displayLabel
    val matchedPlan = allPayrollPlans.firstOrNull { planUi ->
        val label = planUi.plan.displayLabel.trim()
        label.length > 6 && combinedText.contains(label, ignoreCase = true)
    }
    if (matchedPlan != null) {
        return resolvePlanDueYearAndWeek(matchedPlan)
    }

    // 2. Check if the expense explicitly specifies "Semana X (YYYY)" or "Sem X (YYYY)" or "Sem X"
    val weekYearRegex = Regex("""(?i)\bsem(?:ana)?\s*(\d{1,2})(?:\s*[\(\-•de\s]*\s*(20\d{2}))?""")
    val match = weekYearRegex.find(combinedText)
    if (match != null) {
        val w = match.groupValues[1].toLongOrNull()
        val y = match.groupValues.getOrNull(2)?.toLongOrNull()
            ?: tx.year.takeIf { it > 2000L }
            ?: LedgerTransaction.computeYearAndWeek(tx.dateMillis).first
        if (w != null && w in 1L..53L && y > 2000L) {
            return y to w
        }
    }
    return null
}

private fun isPayrollRelatedExpense(tx: LedgerTransaction): Boolean {
    val catNorm = LedgerViewModel.normalizePatternText(tx.category)
    val prodNorm = LedgerViewModel.normalizePatternText(tx.productName)
    val reasonNorm = LedgerViewModel.normalizePatternText(tx.reason)
    val keywords = listOf(
        "nomina", "nominas", "pago nomina", "pago de nomina",
        "adelanto de nomina", "adelanto nomina", "sueldo", "sueldos"
    )
    return keywords.any { kw ->
        catNorm == kw || catNorm.startsWith("$kw ") ||
            prodNorm == kw || prodNorm.startsWith("$kw ") || prodNorm.startsWith("$kw:") ||
            reasonNorm == kw || reasonNorm.startsWith("$kw ") || reasonNorm.startsWith("$kw:") || reasonNorm.startsWith("$kw -")
    }
}

private fun computeWeekMondayToSaturdayMillis(year: Long, weekOfYear: Long): Pair<Long, Long> {
    val cal = Calendar.getInstance(Locale.US).apply {
        clear()
        firstDayOfWeek = Calendar.MONDAY
        minimalDaysInFirstWeek = 4
        setWeekDate(year.toInt(), weekOfYear.toInt().coerceIn(1, 53), Calendar.MONDAY)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val startMillis = cal.timeInMillis
    val endCal = (cal.clone() as Calendar).apply {
        add(Calendar.DAY_OF_YEAR, 5) // Monday + 5 = Saturday
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
    }
    return startMillis to endCal.timeInMillis
}

private fun formatWeekRangeLabel(startMillis: Long, endMillis: Long): String {
    val fmt = SimpleDateFormat("d MMM", Locale("es", "MX"))
    return "Lun ${fmt.format(Date(startMillis))} – Sáb ${fmt.format(Date(endMillis))}"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PayrollScreen(
    employees: List<EmployeeRecord>,
    payrollRecords: List<PayrollRecord>,
    onSaveEmployee: (EmployeeRecord) -> Unit,
    onSavePayrollRecord: (PayrollRecord, Boolean) -> Unit,
    onRecordAdvanceExpense: (Long, Double, String, String) -> Unit,
    onDeletePayrollRecord: (String) -> Unit,
    onNavigateToEmployees: () -> Unit,
    onCloseScreen: () -> Unit,
    dashboardData: LedgerDashboardData = LedgerDashboardData(),
    onAddPlanContribution: (PaymentPlanUiModel, Double, Long, String, ContributionStatus) -> Unit = { _, _, _, _, _ -> },
    onTogglePlanContributionStatus: (PaymentPlanUiModel, PaymentContribution) -> Unit = { _, _ -> },
    onDeletePlanContribution: (PaymentPlanUiModel, PaymentContribution) -> Unit = { _, _ -> },
    onMarkPlanAsPaid: (PaymentPlanUiModel) -> Unit = {},
    onOpenPaymentPlanDetail: (String) -> Unit = {},
    onRecordDirectPayrollExpense: (Long, Double, String, String) -> Unit = { dateMillis, amount, reason, details ->
        onRecordAdvanceExpense(dateMillis, amount, reason, details)
    },
    onSelectTransaction: (LedgerTransaction) -> Unit = {},
    onDeleteTransaction: (LedgerTransaction) -> Unit = {},
    onEnsureWeeklyPayrollPlan: (Long, Long) -> Unit = { _, _ -> },
    onRecordPayrollMovement: (
        year: Long,
        weekOfYear: Long,
        amount: Double,
        dateMillis: Long,
        concept: String,
        movementType: PaymentContribution.PayrollMovementType,
        employee: EmployeeRecord?,
        status: ContributionStatus,
        preferredPlanId: String,
        logAsExpense: Boolean
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> },
    modifier: Modifier = Modifier
) {
    BackHandler { onCloseScreen() }
    KeyboardDismissOnBackHandler()

    val context = LocalContext.current
    val isDark = isDarkThemeActive
    val themePreset = LocalFinFlowThemePreset.current

    var activeViewMode by rememberSaveable { mutableStateOf(PayrollSectionViewMode.WEEKLY_PAYROLLS) }
    var activePaymentFilter by rememberSaveable { mutableStateOf(PayrollPaymentFilter.ALL) }
    var logPaymentAsLedgerExpense by rememberSaveable { mutableStateOf(true) }

    var selectedReceiptForPreview by remember { mutableStateOf<Pair<PayrollRecord, String>?>(null) }
    var paymentConfirmationRecord by remember { mutableStateOf<Pair<PayrollRecord, String>?>(null) }
    var employeeForAdvanceModal by remember { mutableStateOf<EmployeeRecord?>(null) }
    var showRegisterPaymentDialogForWeek by remember { mutableStateOf<Pair<Long, Long>?>(null) }

    val nowMillis = remember { System.currentTimeMillis() }
    val todayStartMillis = remember(nowMillis) { PaymentPlan.startOfDayMillis(nowMillis) }
    val (currentYear, currentWeek) = remember(nowMillis) {
        LedgerTransaction.computeYearAndWeek(nowMillis)
    }

    var selectedYear by rememberSaveable { mutableLongStateOf(currentYear) }
    var selectedWeek by rememberSaveable { mutableLongStateOf(currentWeek) }

    // Ensure selected week never points to a future week
    if (!isWeekOnOrBefore(selectedYear, selectedWeek, currentYear, currentWeek)) {
        selectedYear = currentYear
        selectedWeek = currentWeek
    }

    val todayDayKey = remember(nowMillis) { currentDayAttendanceKey(nowMillis) }
    var selectedQuickDayKey by rememberSaveable { mutableStateOf(todayDayKey) }

    // Currently active employees (for current-week defaults / fallback)
    val activeEmployees = remember(employees) { employees.filter { it.isActive } }

    // Retain all saved payroll receipts (filtered per-week below according to each week's active employees)
    val activePayrollRecords = payrollRecords

    LaunchedEffect(selectedYear, selectedWeek, activeEmployees.size, activePayrollRecords.size) {
        onEnsureWeeklyPayrollPlan(selectedYear, selectedWeek)
    }

    // 1. Identify all Payment Plans related to "Nómina"
    val allPayrollPlans = remember(dashboardData.paymentPlans, dashboardData.completedPaymentPlans) {
        (dashboardData.paymentPlans + dashboardData.completedPaymentPlans)
            .distinctBy { it.plan.id }
            .filter { planUi ->
                PaymentPlan.isDirectPayPlanName("${planUi.plan.name} ${planUi.plan.displayLabel}")
            }
            .sortedByDescending { it.plan.dueDateMillis }
    }

    // 2. Identify all Expenses related to "Nómina" that explicitly reference a payroll plan or week
    val allPayrollExpenses = remember(dashboardData.expenseTransactions) {
        dashboardData.expenseTransactions
            .filter { isPayrollRelatedExpense(it) }
            .sortedByDescending { it.dateMillis }
    }

    // 3. Map of (year_week) -> Map<employeeId, PayrollRecord>
    val paidPayrollByWeekAndEmployee = remember(activePayrollRecords) {
        val result = linkedMapOf<String, MutableMap<String, PayrollRecord>>()
        activePayrollRecords
            .sortedByDescending { it.paidAtMillis.takeIf { p -> p > 0L } ?: it.periodEndMillis }
            .forEach { rec ->
                val (y, w) = resolvePayrollYearAndWeek(rec)
                val wKey = EmployeeRecord.weekKey(y, w)
                val empMap = result.getOrPut(wKey) { linkedMapOf() }
                if (!empMap.containsKey(rec.employeeId)) {
                    empMap[rec.employeeId] = rec
                }
            }
        result
    }

    // 4. Build WeeklyPayrollSummary list strictly for CURRENT and PAST weeks (never future weeks),
    // filtering employees strictly to those active during each specific week (or with receipts/advances in that week)
    val weeklyPayrollSummaries = remember(
        employees,
        activePayrollRecords,
        allPayrollPlans,
        allPayrollExpenses,
        currentYear,
        currentWeek,
        selectedYear,
        selectedWeek
    ) {
        val weekSet = linkedSetOf<Pair<Long, Long>>()

        fun addWeekIfCurrentOrPast(y: Long, w: Long) {
            if (y > 2000L && w in 1L..53L && isWeekOnOrBefore(y, w, currentYear, currentWeek)) {
                weekSet.add(y to w)
            }
        }

        addWeekIfCurrentOrPast(currentYear, currentWeek)
        addWeekIfCurrentOrPast(selectedYear, selectedWeek)

        activePayrollRecords.forEach { rec ->
            val (y, w) = resolvePayrollYearAndWeek(rec)
            addWeekIfCurrentOrPast(y, w)
        }

        // Only add the week of the Nómina Payment Plan itself (if on or before current week).
        // Do NOT add weeks based on contribution dateMillis.
        allPayrollPlans.forEach { planUi ->
            val (pY, pW) = resolvePlanDueYearAndWeek(planUi)
            addWeekIfCurrentOrPast(pY, pW)
        }

        allPayrollExpenses.forEach { tx ->
            extractExplicitPayrollWeekFromExpense(tx, allPayrollPlans)?.let { (y, w) ->
                addWeekIfCurrentOrPast(y, w)
            }
        }

        employees.forEach { emp ->
            emp.advances.forEach { adv ->
                addWeekIfCurrentOrPast(adv.year, adv.weekOfYear)
            }
        }

        val sortedWeeks = weekSet.sortedWith(
            compareByDescending<Pair<Long, Long>> { it.first }
                .thenByDescending { it.second }
        )

        sortedWeeks.map { (y, w) ->
            val (wStart, wEnd) = computeWeekMondayToSaturdayMillis(y, w)
            val isCurr = (y == currentYear && w == currentWeek)

            // Linked Nómina Payment Plans belonging strictly to this week (y, w)
            val plansInWeek = allPayrollPlans.filter { planUi ->
                resolvePlanDueYearAndWeek(planUi) == (y to w)
            }

            // Contributions linked strictly to this week's Nómina Payment Plans (NEVER by contribution dateMillis)
            val contribsInWeek = mutableListOf<Pair<PaymentPlanUiModel, PaymentContribution>>()
            val seenContribIds = mutableSetOf<String>()

            plansInWeek.forEach { planUi ->
                planUi.contributions.forEach { c ->
                    if (seenContribIds.add(c.id)) {
                        contribsInWeek.add(planUi to c)
                    }
                }
            }

            // Official receipts belonging strictly to this week (y, w)
            val receiptsInWeek = activePayrollRecords
                .filter { rec -> resolvePayrollYearAndWeek(rec) == (y to w) }
                .sortedByDescending { it.paidAtMillis.takeIf { p -> p > 0L } ?: it.periodEndMillis }

            // Employees who were active during this specific week (y, w), or have receipts/advances in this week
            val employeesInWeek = EmployeeRecord.employeesActiveInWeek(
                employees = employees,
                year = y,
                weekOfYear = w,
                weekReceipts = receiptsInWeek
            )

            // Advances explicitly registered for employees in this week (y, w)
            val advancesInWeek = employeesInWeek.flatMap { emp ->
                emp.getAdvancesForWeek(y, w).map { adv -> emp to adv }
            }
            val contribIds = contribsInWeek.mapTo(HashSet()) { it.second.id }

            // Legacy advances without a linked PaymentContribution
            val unlinkedAdvancesInWeek = advancesInWeek.filter { (_, adv) ->
                adv.id !in contribIds
            }
            // Legacy receipts without a linked "liq_<recId>" PaymentContribution
            val unlinkedReceiptsInWeek = receiptsInWeek.filter { rec ->
                "liq_${rec.id}" !in contribIds
            }

            // Expenses that explicitly reference this payroll week/plan (excluding synced tx_pay_ entries)
            val explicitExpensesInWeek = allPayrollExpenses
                .filter { tx ->
                    extractExplicitPayrollWeekFromExpense(tx, allPayrollPlans) == (y to w)
                }
                .filter { tx ->
                    val syncedByContribId = tx.id.startsWith("tx_pay_") &&
                        tx.id.removePrefix("tx_pay_") in contribIds
                    val syncedByLiqRec = tx.id.startsWith("tx_pay_liq_") &&
                        receiptsInWeek.any { it.id == tx.id.removePrefix("tx_pay_liq_") }
                    val matchesReceipt = receiptsInWeek.any { rec ->
                        kotlin.math.abs(rec.netPay - tx.amount) < 0.01 &&
                            tx.reason.contains(rec.employeeName, ignoreCase = true)
                    }
                    val matchesAdvance = advancesInWeek.any { (emp, adv) ->
                        kotlin.math.abs(adv.amount - tx.amount) < 0.01 &&
                            (tx.reason.contains(emp.name, ignoreCase = true) || tx.details.contains(emp.name, ignoreCase = true))
                    }
                    val matchesContrib = contribsInWeek.any { (_, c) ->
                        kotlin.math.abs(c.amount - tx.amount) < 0.01 &&
                            PaymentPlan.isSameCalendarDay(c.dateMillis, tx.dateMillis)
                    }
                    !syncedByContribId && !syncedByLiqRec && !matchesReceipt && !matchesAdvance && !matchesContrib
                }
                .sortedByDescending { it.dateMillis }

            // Also account for any Nómina Plan in this week that was marked as Paid directly
            // where paidAmount exceeds the sum of its recorded contributions
            val directSettledPlansAmount = plansInWeek.sumOf { planUi ->
                val planContribSum = planUi.contributions.sumOf { it.amount }
                if (planUi.isMarkedAsPaid && planUi.paidAmount > planContribSum + 0.01) {
                    planUi.paidAmount - planContribSum
                } else {
                    0.0
                }
            }

            val contribsTotal = contribsInWeek.sumOf { it.second.amount } + directSettledPlansAmount
            val unlinkedReceiptsTotal = unlinkedReceiptsInWeek.sumOf { it.netPay }
            val unlinkedAdvancesTotal = unlinkedAdvancesInWeek.sumOf { (_, adv) -> adv.amount }
            val standaloneExpensesTotal = explicitExpensesInWeek
                .filter { it.paymentStatus == PaymentStatus.PAID.name }
                .sumOf { it.amount }

            val totalPaid = contribsTotal + unlinkedReceiptsTotal + unlinkedAdvancesTotal + standaloneExpensesTotal

            val baseEmployeesTarget = LedgerViewModel.computeWeeklyPayrollTargetAmount(
                year = y,
                weekOfYear = w,
                activeEmployees = employeesInWeek,
                weekReceipts = receiptsInWeek,
                isCurrentWeek = isCurr,
                weekContributions = contribsInWeek.map { it.second }
            )

            val plansTarget = plansInWeek.sumOf { it.plan.totalAmount }
            val weeklyTarget = when {
                plansTarget > 0.0 -> maxOf(plansTarget, totalPaid)
                baseEmployeesTarget > 0.0 -> maxOf(baseEmployeesTarget, totalPaid)
                else -> totalPaid
            }

            val allActiveEmployeesPaid = employeesInWeek.isNotEmpty() &&
                employeesInWeek.all { emp ->
                    receiptsInWeek.any {
                        it.employeeId == emp.id || it.employeeName.equals(emp.name, ignoreCase = true)
                    }
                }
            val allWeekPlansPaid = plansInWeek.isNotEmpty() &&
                plansInWeek.all { it.isMarkedAsPaid || it.isCompleted }

            val remaining = when {
                allWeekPlansPaid || allActiveEmployeesPaid -> 0.0
                else -> (weeklyTarget - totalPaid).coerceAtLeast(0.0)
            }

            val isLiquidated = (weeklyTarget > 0.0 && remaining <= 0.01 && totalPaid > 0.0) ||
                allActiveEmployeesPaid ||
                allWeekPlansPaid

            val progress = when {
                isLiquidated -> 1f
                weeklyTarget > 0.0 -> (totalPaid / weeklyTarget).toFloat().coerceIn(0f, 1f)
                totalPaid > 0.0 -> 1f
                else -> 0f
            }

            // Unified payment items strictly belonging to this week's Payroll Plan / Payroll Period
            val unifiedList = mutableListOf<UnifiedPayrollPaymentItem>()

            contribsInWeek.forEach { (planUi, contrib) ->
                val linkedRec = if (contrib.id.startsWith("liq_")) {
                    val targetRecId = contrib.id.removePrefix("liq_")
                    receiptsInWeek.find { it.id == targetRecId }
                } else {
                    null
                }
                if (linkedRec != null) {
                    unifiedList.add(
                        UnifiedPayrollPaymentItem(
                            id = "${y}_${w}_rec_${linkedRec.id}",
                            year = y,
                            weekOfYear = w,
                            dateMillis = contrib.dateMillis.takeIf { it > 0L }
                                ?: linkedRec.paidAtMillis.takeIf { it > 0L }
                                ?: linkedRec.periodEndMillis,
                            title = linkedRec.employeeName,
                            subtitle = "Recibo Oficial • ${planUi.plan.displayLabel} • ${linkedRec.daysWorked.toInt()} días",
                            amount = contrib.amount,
                            source = UnifiedPayrollPaymentSource.OFFICIAL_RECEIPT,
                            statusLabel = "Liquidado ✓",
                            isPaidStatus = true,
                            payrollRecord = linkedRec,
                            planContribution = contrib,
                            parentPlanUi = planUi
                        )
                    )
                } else {
                    val status = contrib.resolveStatusForPlan(planUi.plan)
                    val movType = contrib.payrollMovementType
                    val matchedEmp = employeesInWeek.find {
                        LedgerViewModel.contributionMatchesPayrollEmployee(contrib, it)
                    }
                    val rawCleanNote = PaymentContribution.cleanStatusMarkers(contrib.note)
                    val displayTitle = when {
                        matchedEmp != null && rawCleanNote.isBlank() ->
                            if (status == ContributionStatus.EN_CAJA) "Apartado: ${matchedEmp.name}" else "Pago: ${matchedEmp.name}"
                        matchedEmp != null && !rawCleanNote.contains(matchedEmp.name, ignoreCase = true) ->
                            "${matchedEmp.name} • $rawCleanNote"
                        rawCleanNote.isNotBlank() -> rawCleanNote
                        else -> "Pago de ${planUi.plan.displayLabel}"
                    }
                    val effectiveStatusLabel = when {
                        movType == PaymentContribution.PayrollMovementType.ADELANTO -> "Adelanto"
                        movType == PaymentContribution.PayrollMovementType.LIQUIDACION -> "Liquidado ✓"
                        else -> status.label
                    }
                    unifiedList.add(
                        UnifiedPayrollPaymentItem(
                            id = "${y}_${w}_contrib_${contrib.id}",
                            year = y,
                            weekOfYear = w,
                            dateMillis = contrib.dateMillis,
                            title = displayTitle,
                            subtitle = buildString {
                                if (matchedEmp != null) append("${matchedEmp.name} • ")
                                append("Plan: ${planUi.plan.displayLabel} • ${formatShortDate(contrib.dateMillis)}")
                            },
                            amount = contrib.amount,
                            source = UnifiedPayrollPaymentSource.PLAN_CONTRIBUTION,
                            statusLabel = effectiveStatusLabel,
                            isPaidStatus = status == ContributionStatus.PAGADO,
                            planContribution = contrib,
                            parentPlanUi = planUi
                        )
                    )
                }
            }

            unlinkedReceiptsInWeek.forEach { rec ->
                unifiedList.add(
                    UnifiedPayrollPaymentItem(
                        id = "${y}_${w}_rec_${rec.id}",
                        year = y,
                        weekOfYear = w,
                        dateMillis = rec.paidAtMillis.takeIf { it > 0L } ?: rec.periodEndMillis,
                        title = rec.employeeName,
                        subtitle = "Recibo Oficial • ${rec.daysWorked.toInt()} días lab. • ${rec.employeeRole.ifBlank { "Operativo" }}",
                        amount = rec.netPay,
                        source = UnifiedPayrollPaymentSource.OFFICIAL_RECEIPT,
                        statusLabel = "Liquidado ✓",
                        isPaidStatus = true,
                        payrollRecord = rec
                    )
                )
            }

            plansInWeek.forEach { planUi ->
                val planContribSum = planUi.contributions.sumOf { it.amount }
                val uncontributedPaid = planUi.paidAmount - planContribSum
                if (planUi.isMarkedAsPaid && uncontributedPaid > 0.01) {
                    val paidMs = planUi.plan.paidAtMillis.takeIf { it > 0L } ?: planUi.plan.dueDateMillis
                    unifiedList.add(
                        UnifiedPayrollPaymentItem(
                            id = "${y}_${w}_settled_plan_${planUi.plan.id}",
                            year = y,
                            weekOfYear = w,
                            dateMillis = paidMs,
                            title = "Liquidación de ${planUi.plan.displayLabel}",
                            subtitle = "Plan: ${planUi.plan.displayLabel} • ${formatShortDate(paidMs)}",
                            amount = uncontributedPaid,
                            source = UnifiedPayrollPaymentSource.PLAN_CONTRIBUTION,
                            statusLabel = "Pagado ✓",
                            isPaidStatus = true,
                            parentPlanUi = planUi
                        )
                    )
                }
            }

            unlinkedAdvancesInWeek.forEach { (emp, adv) ->
                unifiedList.add(
                    UnifiedPayrollPaymentItem(
                        id = "${y}_${w}_adv_${emp.id}_${adv.id}",
                        year = y,
                        weekOfYear = w,
                        dateMillis = adv.dateMillis,
                        title = "Adelanto: ${emp.name}",
                        subtitle = "${adv.reason.ifBlank { "Adelanto de nómina" }} • ${formatShortDate(adv.dateMillis)}",
                        amount = adv.amount,
                        source = UnifiedPayrollPaymentSource.DIRECT_EXPENSE,
                        statusLabel = "Adelanto",
                        isPaidStatus = true
                    )
                )
            }

            explicitExpensesInWeek.forEach { tx ->
                val isPaid = tx.paymentStatus == PaymentStatus.PAID.name
                val cleanTitle = tx.reason.ifBlank { tx.productName.ifBlank { "Pago de Nómina" } }
                val cleanSub = buildList {
                    add(tx.category.ifBlank { "Nómina" })
                    if (tx.details.isNotBlank()) add(tx.details)
                    add(formatShortDate(tx.dateMillis))
                }.joinToString(" • ")

                unifiedList.add(
                    UnifiedPayrollPaymentItem(
                        id = "${y}_${w}_tx_${tx.id}",
                        year = y,
                        weekOfYear = w,
                        dateMillis = tx.dateMillis,
                        title = cleanTitle,
                        subtitle = cleanSub,
                        amount = tx.amount,
                        source = UnifiedPayrollPaymentSource.DIRECT_EXPENSE,
                        statusLabel = if (isPaid) "Pagado" else "Pendiente",
                        isPaidStatus = isPaid,
                        expenseTransaction = tx
                    )
                )
            }

            unifiedList.sortByDescending { it.dateMillis }

            // Build Mon–Sat daily activity breakdown for this payroll week
            val dayIterCal = Calendar.getInstance(Locale("es", "MX")).apply {
                timeInMillis = wStart
            }
            val dayActivities = STANDARD_WEEK_DAYS.map { (dKey, dLabel) ->
                val dayMs = dayIterCal.timeInMillis
                val dayPaidSum = unifiedList
                    .filter { PaymentPlan.isSameCalendarDay(it.dateMillis, dayMs) }
                    .sumOf { it.amount }
                val presentCount = employeesInWeek.count { emp ->
                    emp.getAttendanceForWeek(y, w, isCurrentWeek = isCurr)[dKey] == AttendanceDayState.PRESENT.name
                }
                val isTodayFlag = PaymentPlan.isSameCalendarDay(dayMs, todayStartMillis)
                dayIterCal.add(Calendar.DAY_OF_YEAR, 1)
                DayPayrollActivity(
                    dayKey = dKey,
                    shortLabel = dLabel,
                    dateMillis = dayMs,
                    paidAmount = dayPaidSum,
                    presentCount = presentCount,
                    isToday = isTodayFlag
                )
            }

            WeeklyPayrollSummary(
                year = y,
                weekOfYear = w,
                weekStartMillis = wStart,
                weekEndMillis = wEnd,
                dateRangeLabel = formatWeekRangeLabel(wStart, wEnd),
                isCurrentWeek = isCurr,
                linkedPayrollPlans = plansInWeek,
                officialReceipts = receiptsInWeek,
                planContributions = contribsInWeek,
                payrollExpenses = explicitExpensesInWeek,
                unifiedPayments = unifiedList,
                weeklyTargetAmount = weeklyTarget,
                totalPaidAmount = totalPaid,
                remainingAmount = remaining,
                progressFraction = progress,
                isFullyLiquidated = isLiquidated,
                dayActivities = dayActivities,
                employeesInWeek = employeesInWeek
            )
        }
    }

    val allPaymentsFlat = remember(weeklyPayrollSummaries, activePaymentFilter) {
        weeklyPayrollSummaries
            .flatMap { it.unifiedPayments }
            .distinctBy { it.id }
            .filter { item ->
                when (activePaymentFilter) {
                    PayrollPaymentFilter.ALL -> true
                    PayrollPaymentFilter.PLAN_CONTRIBUTIONS ->
                        item.source == UnifiedPayrollPaymentSource.PLAN_CONTRIBUTION ||
                            item.planContribution != null
                    PayrollPaymentFilter.OFFICIAL_RECEIPTS ->
                        item.source == UnifiedPayrollPaymentSource.OFFICIAL_RECEIPT
                    PayrollPaymentFilter.EXPENSES_AND_ADVANCES ->
                        item.source == UnifiedPayrollPaymentSource.DIRECT_EXPENSE ||
                            item.planContribution?.payrollMovementType == PaymentContribution.PayrollMovementType.ADELANTO
                }
            }
            .sortedByDescending { it.dateMillis }
    }

    val selectedWeekSummary = remember(weeklyPayrollSummaries, selectedYear, selectedWeek) {
        weeklyPayrollSummaries.find { it.year == selectedYear && it.weekOfYear == selectedWeek }
            ?: weeklyPayrollSummaries.firstOrNull()
    }

    val selectedWeekKey = remember(selectedYear, selectedWeek) {
        EmployeeRecord.weekKey(selectedYear, selectedWeek)
    }
    val selectedWeekPaidByEmployee = paidPayrollByWeekAndEmployee[selectedWeekKey].orEmpty()
    val selectedWeekEmployees = remember(selectedWeekSummary, employees, selectedYear, selectedWeek, selectedWeekPaidByEmployee) {
        selectedWeekSummary?.employeesInWeek ?: EmployeeRecord.employeesActiveInWeek(
            employees = employees,
            year = selectedYear,
            weekOfYear = selectedWeek,
            weekReceipts = selectedWeekPaidByEmployee.values.toList()
        )
    }

    var selectedDetailWeekKey by remember { mutableStateOf<Pair<Long, Long>?>(null) }
    val expandedEmployeeKeys = remember { mutableStateMapOf<String, Boolean>() }

    // Full-screen Weekly Payroll Detail Window (replaces inline expandable dropdown)
    val detailSummary = remember(selectedDetailWeekKey, weeklyPayrollSummaries) {
        selectedDetailWeekKey?.let { (dY, dW) ->
            weeklyPayrollSummaries.find { it.year == dY && it.weekOfYear == dW }
        }
    }
    detailSummary?.let { weekSummary ->
        WeeklyPayrollDetailWindow(
            summary = weekSummary,
            activeEmployees = weekSummary.employeesInWeek,
            onDismiss = { selectedDetailWeekKey = null },
            onRegisterPaymentForWeek = {
                selectedYear = weekSummary.year
                selectedWeek = weekSummary.weekOfYear
                showRegisterPaymentDialogForWeek = weekSummary.year to weekSummary.weekOfYear
            },
            onOpenAttendanceForWeek = {
                selectedYear = weekSummary.year
                selectedWeek = weekSummary.weekOfYear
                selectedDetailWeekKey = null
                activeViewMode = PayrollSectionViewMode.ATTENDANCE_AND_STAFF
            },
            onPayEmployeeForWeek = { emp ->
                val wAtt = emp.getAttendanceForWeek(
                    weekSummary.year,
                    weekSummary.weekOfYear,
                    isCurrentWeek = weekSummary.isCurrentWeek
                )
                val snap = buildEmployeeWeekPayrollSnapshot(
                    emp = emp,
                    year = weekSummary.year,
                    weekOfYear = weekSummary.weekOfYear,
                    contribsInWeek = weekSummary.planContributions,
                    officialReceipt = null,
                    isCurrentWeek = weekSummary.isCurrentWeek
                )
                val record = buildPayrollRecordFromEmployee(
                    emp = emp,
                    weekAttendance = wAtt,
                    weekAdvances = snap.weekAdvances,
                    priorPaidAbons = snap.directPaidAbonos,
                    periodStartMillis = weekSummary.weekStartMillis,
                    periodEndMillis = weekSummary.weekEndMillis,
                    paidAtMillis = System.currentTimeMillis(),
                    year = weekSummary.year,
                    weekOfYear = weekSummary.weekOfYear
                )
                paymentConfirmationRecord = record to emp.phone
            },
            onAdvanceEmployeeForWeek = { emp ->
                selectedYear = weekSummary.year
                selectedWeek = weekSummary.weekOfYear
                employeeForAdvanceModal = emp
            },
            onViewReceipt = { rec ->
                val empPhone = employees
                    .find { it.id == rec.employeeId || it.name.equals(rec.employeeName, ignoreCase = true) }
                    ?.phone
                    ?.takeIf { it.isNotBlank() }
                    ?: rec.employeePhone
                selectedReceiptForPreview = rec to empPhone
            },
            onDeleteReceipt = onDeletePayrollRecord,
            onToggleContributionStatus = onTogglePlanContributionStatus,
            onDeleteContribution = onDeletePlanContribution,
            onMarkPlanAsPaid = onMarkPlanAsPaid,
            onOpenPaymentPlanDetail = { planId ->
                selectedDetailWeekKey = null
                onOpenPaymentPlanDetail(planId)
            },
            onSelectTransaction = onSelectTransaction,
            onDeleteTransaction = onDeleteTransaction
        )
    }

    // Receipt Preview Modal
    selectedReceiptForPreview?.let { (record, phone) ->
        PayrollReceiptPreviewModal(
            record = record,
            employeePhone = phone,
            onDismiss = { selectedReceiptForPreview = null }
        )
    }

    // Official Employee Payroll Payment Confirmation Modal
    paymentConfirmationRecord?.let { (record, phone) ->
        val confirmWeekSummary = weeklyPayrollSummaries.find {
            it.year == record.year && it.weekOfYear == record.weekOfYear
        }
        val confirmEmp = employees.find {
            it.id == record.employeeId || it.name.equals(record.employeeName, ignoreCase = true)
        }
        val confirmEnCajaTotal = if (confirmEmp != null && confirmWeekSummary != null) {
            buildEmployeeWeekPayrollSnapshot(
                emp = confirmEmp,
                year = record.year,
                weekOfYear = record.weekOfYear,
                contribsInWeek = confirmWeekSummary.planContributions,
                officialReceipt = null,
                isCurrentWeek = confirmWeekSummary.isCurrentWeek
            ).enCajaAbonosTotal
        } else {
            0.0
        }
        val confirmAdditionalCash = (record.netPay - confirmEnCajaTotal).coerceAtLeast(0.0)

        AlertDialog(
            onDismissRequest = { paymentConfirmationRecord = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.ReceiptLong,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = "¿Confirmar pago de nómina?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Confirma que deseas liquidar la nómina de:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = record.employeeName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "${PaymentPlan.formatPayrollWeekTitle(record.year, record.weekOfYear)} • ${record.daysWorked.toInt()} días lab. • Subtotal: $${LedgerViewModel.formatAmount(record.basePay)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (record.deductions > 0) {
                                Text(
                                    text = "Adelantos / Deducciones: -$${LedgerViewModel.formatAmount(record.deductions)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (confirmEnCajaTotal > 0.009) {
                                Text(
                                    text = if (confirmAdditionalCash > 0.009) {
                                        "Incluye $${LedgerViewModel.formatAmount(confirmEnCajaTotal)} apartados en caja + $${LedgerViewModel.formatAmount(confirmAdditionalCash)} adicionales"
                                    } else {
                                        "Se entregarán $${LedgerViewModel.formatAmount(confirmEnCajaTotal)} ya apartados en caja"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 4.dp),
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Neto a Liquidar:",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "$${LedgerViewModel.formatAmount(record.netPay)}",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    if (logPaymentAsLedgerExpense) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "ℹ️ Se registrará automáticamente como salida de nómina en Gastos (sin duplicar apartados previos).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val rec = record
                        val ph = phone
                        paymentConfirmationRecord = null
                        onSavePayrollRecord(rec, logPaymentAsLedgerExpense)
                        selectedReceiptForPreview = rec to ph
                    },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Confirmar y Pagar", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { paymentConfirmationRecord = null },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Cancelar")
                }
            }
        )
    }

    // Employee Advance Dialog (routed through centralized payroll pipeline)
    employeeForAdvanceModal?.let { targetEmp ->
        val weekSummaryForAdvance = weeklyPayrollSummaries.find {
            it.year == selectedYear && it.weekOfYear == selectedWeek
        } ?: selectedWeekSummary
        val empSnap = buildEmployeeWeekPayrollSnapshot(
            emp = targetEmp,
            year = selectedYear,
            weekOfYear = selectedWeek,
            contribsInWeek = weekSummaryForAdvance?.planContributions.orEmpty(),
            officialReceipt = selectedWeekPaidByEmployee[targetEmp.id],
            isCurrentWeek = (selectedYear == currentYear && selectedWeek == currentWeek)
        )
        PayrollAdvanceDialog(
            employee = targetEmp,
            currentEstimatedNetPay = empSnap.pendingToCover,
            onDismiss = { employeeForAdvanceModal = null },
            onSaveAdvance = { dateMillis, amount, comment ->
                val cleanComment = comment.trim().ifBlank { "Adelanto de nómina" }
                onRecordPayrollMovement(
                    selectedYear,
                    selectedWeek,
                    amount,
                    dateMillis,
                    "Adelanto: ${targetEmp.name} • $cleanComment",
                    PaymentContribution.PayrollMovementType.ADELANTO,
                    targetEmp,
                    ContributionStatus.PAGADO,
                    weekSummaryForAdvance?.linkedPayrollPlans?.firstOrNull()?.plan?.id.orEmpty(),
                    true
                )
                employeeForAdvanceModal = null
            }
        )
    }

    // Unified "Registrar Pago de Nómina" Modal (centralized into Nómina week plan + attendance calculation)
    showRegisterPaymentDialogForWeek?.let { (targetYear, targetWeek) ->
        val weekSummaryForModal = weeklyPayrollSummaries.find {
            it.year == targetYear && it.weekOfYear == targetWeek
        } ?: selectedWeekSummary
        val candidatePlans = weekSummaryForModal?.linkedPayrollPlans?.ifEmpty { emptyList() }.orEmpty()

        RegisterPayrollPaymentDialog(
            year = targetYear,
            weekOfYear = targetWeek,
            isCurrentWeek = (targetYear == currentYear && targetWeek == currentWeek),
            availablePayrollPlans = candidatePlans,
            weekContributions = weekSummaryForModal?.planContributions.orEmpty(),
            weekReceipts = weekSummaryForModal?.officialReceipts.orEmpty(),
            activeEmployees = weekSummaryForModal?.employeesInWeek ?: selectedWeekEmployees,
            onDismiss = { showRegisterPaymentDialogForWeek = null },
            onSubmitPayrollMovement = { amount, dateMillis, concept, movementType, employee, status, preferredPlanId, logAsExpense ->
                onRecordPayrollMovement(
                    targetYear,
                    targetWeek,
                    amount,
                    dateMillis,
                    concept,
                    movementType,
                    employee,
                    status,
                    preferredPlanId,
                    logAsExpense
                )
                showRegisterPaymentDialogForWeek = null
            }
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("payroll_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. MINIMALIST WEEKLY PAYROLL HERO CARD
        item(key = "payroll_hero_card") {
            val activeSummary = selectedWeekSummary
            val heroTarget = activeSummary?.weeklyTargetAmount ?: 0.0
            val heroPaid = activeSummary?.totalPaidAmount ?: 0.0
            val heroRemaining = activeSummary?.remainingAmount ?: 0.0
            val heroProgress = activeSummary?.progressFraction ?: 0f
            val isViewingCurrentWeek = (selectedYear == currentYear && selectedWeek == currentWeek)

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("payroll_hero_card"),
                shape = RoundedCornerShape(22.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(themePreset.incomeHeroGradient))
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        // Top Row: Compact Week Selector on Left + Quick Actions on Right
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.Black.copy(alpha = 0.20f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = {
                                            val currentIdx = weeklyPayrollSummaries.indexOfFirst {
                                                it.year == selectedYear && it.weekOfYear == selectedWeek
                                            }
                                            if (currentIdx >= 0 && currentIdx + 1 < weeklyPayrollSummaries.size) {
                                                val older = weeklyPayrollSummaries[currentIdx + 1]
                                                selectedYear = older.year
                                                selectedWeek = older.weekOfYear
                                            } else if (selectedWeek > 1L) {
                                                selectedWeek -= 1L
                                            } else {
                                                selectedYear -= 1L
                                                selectedWeek = 52L
                                            }
                                        },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                            contentDescription = "Semana anterior",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }

                                    Text(
                                        text = PaymentPlan.formatPayrollWeekTitle(selectedYear, selectedWeek, nowMillis),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 6.dp)
                                    )

                                    IconButton(
                                        onClick = {
                                            val currentIdx = weeklyPayrollSummaries.indexOfFirst {
                                                it.year == selectedYear && it.weekOfYear == selectedWeek
                                            }
                                            if (currentIdx > 0) {
                                                val newer = weeklyPayrollSummaries[currentIdx - 1]
                                                selectedYear = newer.year
                                                selectedWeek = newer.weekOfYear
                                            } else if (!isViewingCurrentWeek) {
                                                selectedYear = currentYear
                                                selectedWeek = currentWeek
                                            }
                                        },
                                        enabled = !isViewingCurrentWeek,
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = "Semana siguiente",
                                            tint = if (!isViewingCurrentWeek) Color.White else Color.White.copy(alpha = 0.35f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.White.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onNavigateToEmployees() }
                                        .testTag("hero_employees_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Groups,
                                            contentDescription = "Empleados",
                                            tint = Color(0xFFFDE68A),
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "${selectedWeekEmployees.size}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                }

                                if (activeSummary?.isFullyLiquidated != true) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color.White,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                showRegisterPaymentDialogForWeek = selectedYear to selectedWeek
                                            }
                                            .testTag("register_payroll_payment_hero_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Add,
                                                contentDescription = null,
                                                tint = Color(0xFF0F172A),
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = "Pago",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color(0xFF0F172A)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 3-Column KPI Grid: Meta | Pagado | Por Liquidar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White.copy(alpha = 0.13f)
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                    Text(
                                        text = "Meta",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.80f),
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "$${LedgerViewModel.formatAmount(heroTarget)}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White.copy(alpha = 0.13f)
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                    Text(
                                        text = "Pagado",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFA7F3D0),
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "$${LedgerViewModel.formatAmount(heroPaid)}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF6EE7B7),
                                        maxLines = 1
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White.copy(alpha = 0.13f)
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                    Text(
                                        text = "Por Liquidar",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFFDE68A),
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "$${LedgerViewModel.formatAmount(heroRemaining)}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFFFDE68A),
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        LinearProgressIndicator(
                            progress = { heroProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = Color(0xFF34D399),
                            trackColor = Color.White.copy(alpha = 0.22f)
                        )
                    }
                }
            }
        }

        // 2. SEGMENTED VIEW MODE SELECTOR (Nóminas Semanales | Asistencia y Cálculo | Historial de Pagos)
        item(key = "payroll_view_mode_selector") {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PayrollSectionViewMode.entries.forEach { mode ->
                        val isSelected = activeViewMode == mode
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { activeViewMode = mode }
                                .testTag("payroll_tab_${mode.name.lowercase()}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                Color.Transparent
                            }
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // =========================================================================
        // VIEW MODE 1: NÓMINAS SEMANALES Y SUS PAGOS (Weekly Payroll Cards)
        // =========================================================================
        if (activeViewMode == PayrollSectionViewMode.WEEKLY_PAYROLLS) {
            items(
                items = weeklyPayrollSummaries,
                key = { "weekly_payroll_card_${it.year}_${it.weekOfYear}" }
            ) { weekSummary ->
                WeeklyPayrollMasterCard(
                    summary = weekSummary,
                    activeEmployeesCount = weekSummary.employeesInWeek.size,
                    onOpenDetail = {
                        selectedYear = weekSummary.year
                        selectedWeek = weekSummary.weekOfYear
                        selectedDetailWeekKey = weekSummary.year to weekSummary.weekOfYear
                    }
                )
            }
        }

        // =========================================================================
        // VIEW MODE 2: ASISTENCIA Y CÁLCULO POR EMPLEADO (Lun–Sáb)
        // =========================================================================
        if (activeViewMode == PayrollSectionViewMode.ATTENDANCE_AND_STAFF) {
            if (selectedWeekEmployees.isNotEmpty()) {
                item(key = "payroll_quick_attendance_panel") {
                    val selectedDayLabel = STANDARD_WEEK_DAYS.find { it.first == selectedQuickDayKey }?.second ?: "Hoy"
                    val unpaidEmployeesThisWeek = selectedWeekEmployees.filter { !selectedWeekPaidByEmployee.containsKey(it.id) }
                    val isCurrSelected = (selectedYear == currentYear && selectedWeek == currentWeek)

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("payroll_quick_attendance_card"),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.EventAvailable,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Pase de Lista Inteligente • ${PaymentPlan.formatPayrollWeekTitle(selectedYear, selectedWeek, nowMillis)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                STANDARD_WEEK_DAYS.forEach { (dayKey, dayLabel) ->
                                    val isToday = isCurrSelected && dayKey == todayDayKey
                                    val isSelected = dayKey == selectedQuickDayKey
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { selectedQuickDayKey = dayKey },
                                        label = {
                                            Text(
                                                text = if (isToday) "$dayLabel (Hoy)" else dayLabel,
                                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ),
                                        modifier = Modifier.testTag("quick_attendance_day_$dayKey")
                                    )
                                }
                            }

                            if (unpaidEmployeesThisWeek.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isDark) Color(0xFF1F3830) else Color(0xFFDCFCE7),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "✅ La nómina de todos los empleados activos ya fue liquidada en ${PaymentPlan.formatPayrollWeekTitle(selectedYear, selectedWeek, nowMillis)}.",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDark) Color(0xFFA7D3C5) else Color(0xFF166534),
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            unpaidEmployeesThisWeek.forEach { emp ->
                                                val weekMap = emp.getAttendanceForWeek(
                                                    year = selectedYear,
                                                    weekOfYear = selectedWeek,
                                                    isCurrentWeek = isCurrSelected
                                                ).toMutableMap()
                                                weekMap[selectedQuickDayKey] = AttendanceDayState.PRESENT.name
                                                onSaveEmployee(
                                                    emp.withUpdatedWeekAttendance(
                                                        year = selectedYear,
                                                        weekOfYear = selectedWeek,
                                                        weekMap = weekMap,
                                                        updateCurrentAttendance = isCurrSelected
                                                    )
                                                )
                                            }
                                            Toast.makeText(
                                                context,
                                                "Asistencia de $selectedDayLabel: Completa (${unpaidEmployeesThisWeek.size} empleados)",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isDark) MaterialTheme.colorScheme.primary else Color(0xFF059669),
                                            contentColor = if (isDark) MaterialTheme.colorScheme.onPrimary else Color.White
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("quick_attendance_all_present_button")
                                    ) {
                                        Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Asistencia de $selectedDayLabel: Completa",
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            unpaidEmployeesThisWeek.forEach { emp ->
                                                val weekMap = emp.getAttendanceForWeek(
                                                    year = selectedYear,
                                                    weekOfYear = selectedWeek,
                                                    isCurrentWeek = isCurrSelected
                                                ).toMutableMap()
                                                weekMap.remove(selectedQuickDayKey)
                                                onSaveEmployee(
                                                    emp.withUpdatedWeekAttendance(
                                                        year = selectedYear,
                                                        weekOfYear = selectedWeek,
                                                        weekMap = weekMap,
                                                        updateCurrentAttendance = isCurrSelected
                                                    )
                                                )
                                            }
                                            Toast.makeText(
                                                context,
                                                "$selectedDayLabel restablecido en blanco",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(Icons.Default.RestartAlt, contentDescription = "Dejar en blanco", modifier = Modifier.size(16.dp))
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "¿Quiénes faltaron el $selectedDayLabel?",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        unpaidEmployeesThisWeek.forEach { targetEmp ->
                                            val targetWeekMap = targetEmp.getAttendanceForWeek(
                                                year = selectedYear,
                                                weekOfYear = selectedWeek,
                                                isCurrentWeek = isCurrSelected
                                            )
                                            val isAbsentOnSelectedDay =
                                                targetWeekMap[selectedQuickDayKey] == AttendanceDayState.ABSENT.name

                                            val absentChipBg = if (isDark) Color(0xFF3A1D24) else Color(0xFFFEE2E2)
                                            val absentChipBorder = if (isDark) Color(0xFFD97780) else Color(0xFFDC2626)
                                            val absentChipText = if (isDark) Color(0xFFF2B8BE) else Color(0xFFB91C1C)

                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = if (isAbsentOnSelectedDay) {
                                                    absentChipBg
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                                },
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (isAbsentOnSelectedDay) absentChipBorder else MaterialTheme.colorScheme.outlineVariant
                                                ),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable {
                                                        val currentAbsentIds = unpaidEmployeesThisWeek
                                                            .filter { emp ->
                                                                emp.getAttendanceForWeek(
                                                                    year = selectedYear,
                                                                    weekOfYear = selectedWeek,
                                                                    isCurrentWeek = isCurrSelected
                                                                )[selectedQuickDayKey] == AttendanceDayState.ABSENT.name
                                                            }
                                                            .map { it.id }
                                                            .toSet()

                                                        val updatedAbsentIds = if (targetEmp.id in currentAbsentIds) {
                                                            currentAbsentIds - targetEmp.id
                                                        } else {
                                                            currentAbsentIds + targetEmp.id
                                                        }

                                                        unpaidEmployeesThisWeek.forEach { emp ->
                                                            val weekMap = emp.getAttendanceForWeek(
                                                                year = selectedYear,
                                                                weekOfYear = selectedWeek,
                                                                isCurrentWeek = isCurrSelected
                                                            ).toMutableMap()
                                                            weekMap[selectedQuickDayKey] = if (emp.id in updatedAbsentIds) {
                                                                AttendanceDayState.ABSENT.name
                                                            } else {
                                                                AttendanceDayState.PRESENT.name
                                                            }
                                                            onSaveEmployee(
                                                                emp.withUpdatedWeekAttendance(
                                                                    year = selectedYear,
                                                                    weekOfYear = selectedWeek,
                                                                    weekMap = weekMap,
                                                                    updateCurrentAttendance = isCurrSelected
                                                                )
                                                            )
                                                        }
                                                    }
                                                    .testTag("quick_absent_chip_${targetEmp.id}")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.PersonOff,
                                                        contentDescription = null,
                                                        tint = if (isAbsentOnSelectedDay) absentChipText else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Text(
                                                        text = if (isAbsentOnSelectedDay) {
                                                            "Faltó: ${targetEmp.name} ✕"
                                                        } else {
                                                            "Faltó ${targetEmp.name}"
                                                        },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isAbsentOnSelectedDay) absentChipText else MaterialTheme.colorScheme.onSurface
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

            item(key = "payroll_expense_toggle") {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { logPaymentAsLedgerExpense = !logPaymentAsLedgerExpense }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = logPaymentAsLedgerExpense,
                            onCheckedChange = { logPaymentAsLedgerExpense = it }
                        )
                        Text(
                            text = "Registrar pago automáticamente en Gastos (Nómina)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (selectedWeekEmployees.isEmpty()) {
                item(key = "payroll_no_employees") {
                    EmptyLedgerCard(
                        title = "No hay empleados activos en esta semana",
                        subtitle = "Solo se muestran empleados marcados como activos en el periodo seleccionado.",
                        actionLabel = "Ir a Empleados",
                        onAction = onNavigateToEmployees
                    )
                }
            } else {
                items(selectedWeekEmployees, key = { "payroll_emp_${it.id}" }) { emp ->
                    val paidRecordThisWeek = selectedWeekPaidByEmployee[emp.id]
                    val isCurrSelected = (selectedYear == currentYear && selectedWeek == currentWeek)
                    val weekMap = remember(emp, selectedYear, selectedWeek) {
                        emp.getAttendanceForWeek(selectedYear, selectedWeek, isCurrentWeek = isCurrSelected)
                    }
                    val empSnapshot = remember(emp, selectedYear, selectedWeek, selectedWeekSummary, paidRecordThisWeek, isCurrSelected) {
                        buildEmployeeWeekPayrollSnapshot(
                            emp = emp,
                            year = selectedYear,
                            weekOfYear = selectedWeek,
                            contribsInWeek = selectedWeekSummary?.planContributions.orEmpty(),
                            officialReceipt = paidRecordThisWeek,
                            isCurrentWeek = isCurrSelected
                        )
                    }
                    val daysWorked = empSnapshot.daysWorked
                    val dailyRate = empSnapshot.dailyRate
                    val baseEarned = empSnapshot.baseEarned
                    val pendingToCover = empSnapshot.pendingToCover
                    val isEmpExpanded = expandedEmployeeKeys[emp.id] ?: false

                    val paidBadgeBg = if (isDark) Color(0xFF1F3830) else Color(0xFFDCFCE7)
                    val paidBadgeBorder = if (isDark) Color(0xFF3E6B5C) else Color(0xFF86EFAC)
                    val paidBadgeText = if (isDark) Color(0xFFA7D3C5) else Color(0xFF166534)

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("payroll_employee_card_${emp.id}"),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            1.dp,
                            if (paidRecordThisWeek != null || empSnapshot.isFullyCoveredInCaja) paidBadgeBorder.copy(alpha = 0.7f)
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expandedEmployeeKeys[emp.id] = !isEmpExpanded }
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Minimalist Header: Avatar + Name + Days Worked + Pending Balance + Chevron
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
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = emp.name.trim().take(2).uppercase(),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = emp.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (paidRecordThisWeek != null) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = paidBadgeBg,
                                                    border = BorderStroke(1.dp, paidBadgeBorder)
                                                ) {
                                                    Text(
                                                        text = "Pagado ✓",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = paidBadgeText,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            } else if (empSnapshot.isFullyCoveredInCaja) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = paidBadgeBg,
                                                    border = BorderStroke(1.dp, paidBadgeBorder)
                                                ) {
                                                    Text(
                                                        text = "En caja ✓",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = paidBadgeText,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        val effectiveDays = (paidRecordThisWeek?.daysWorked ?: daysWorked).toInt()
                                        val subtitleLine = buildString {
                                            append("$effectiveDays / 6 días")
                                            if (paidRecordThisWeek == null && empSnapshot.enCajaAbonosTotal > 0.009) {
                                                append(" • En caja $${LedgerViewModel.formatAmount(empSnapshot.enCajaAbonosTotal)}")
                                            }
                                        }
                                        Text(
                                            text = subtitleLine,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (paidRecordThisWeek == null && empSnapshot.enCajaAbonosTotal > 0.009) {
                                                paidBadgeText
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                val dispAmount = paidRecordThisWeek?.netPay ?: pendingToCover
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (paidRecordThisWeek == null && empSnapshot.isFullyCoveredInCaja) {
                                            "$0"
                                        } else {
                                            "$${LedgerViewModel.formatAmount(dispAmount)}"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (paidRecordThisWeek != null || empSnapshot.isFullyCoveredInCaja) {
                                            paidBadgeText
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        }
                                    )
                                    Icon(
                                        imageVector = if (isEmpExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = if (isEmpExpanded) "Contraer" else "Desplegar",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            AnimatedVisibility(visible = isEmpExpanded) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                                    // 6-Day Attendance Strip
                                    EmployeeWeekAttendanceStrip(
                                        employeeId = emp.id,
                                        weekAttendance = weekMap,
                                        todayDayKey = if (paidRecordThisWeek == null && isCurrSelected) todayDayKey else "",
                                        readOnly = paidRecordThisWeek != null,
                                        onToggleDay = { dayKey, nextState ->
                                            if (paidRecordThisWeek == null) {
                                                val updatedMap = weekMap.toMutableMap()
                                                if (nextState == AttendanceDayState.UNASSIGNED) {
                                                    updatedMap.remove(dayKey)
                                                } else {
                                                    updatedMap[dayKey] = nextState.name
                                                }
                                                onSaveEmployee(
                                                    emp.withUpdatedWeekAttendance(
                                                        year = selectedYear,
                                                        weekOfYear = selectedWeek,
                                                        weekMap = updatedMap,
                                                        updateCurrentAttendance = isCurrSelected
                                                    )
                                                )
                                            }
                                        }
                                    )

                                    // 4-Column Financial Breakdown Box
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column {
                                                    Text(
                                                        text = "Día",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Text(
                                                        text = "$${LedgerViewModel.formatAmount(dailyRate)}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontFamily = JetBrainsMonoFamily,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                                Column {
                                                    Text(
                                                        text = "Devengado",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Text(
                                                        text = "$${LedgerViewModel.formatAmount(paidRecordThisWeek?.basePay ?: baseEarned)}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontFamily = JetBrainsMonoFamily,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                                Column {
                                                    Text(
                                                        text = "Pagado/Adel.",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    val totalDed = paidRecordThisWeek?.deductions
                                                        ?: (emp.deductions + empSnapshot.totalAlreadyPaid)
                                                    Text(
                                                        text = "-$${LedgerViewModel.formatAmount(totalDed)}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontFamily = JetBrainsMonoFamily,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (totalDed > 0.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                                Column(horizontalAlignment = Alignment.End) {
                                                    Text(
                                                        text = "Bonos",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    val totalBon = paidRecordThisWeek?.bonuses ?: emp.bonuses
                                                    Text(
                                                        text = "+$${LedgerViewModel.formatAmount(totalBon)}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontFamily = JetBrainsMonoFamily,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }
                                            if (paidRecordThisWeek == null && empSnapshot.enCajaAbonosTotal > 0.009) {
                                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "Apartado en caja: -$${LedgerViewModel.formatAmount(empSnapshot.enCajaAbonosTotal)}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = paidBadgeText
                                                    )
                                                    Text(
                                                        text = "Por cubrir: $${LedgerViewModel.formatAmount(pendingToCover)}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontFamily = JetBrainsMonoFamily,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Action Buttons
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (paidRecordThisWeek != null) {
                                            OutlinedButton(
                                                onClick = {
                                                    selectedReceiptForPreview = paidRecordThisWeek to emp.phone
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(38.dp)
                                                    .testTag("view_receipt_button_${emp.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.ReceiptLong,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Ver Recibo Oficial / WhatsApp",
                                                    fontWeight = FontWeight.Bold,
                                                    style = MaterialTheme.typography.labelMedium
                                                )
                                            }
                                        } else {
                                            val (wStartMs, wEndMs) = computeWeekMondayToSaturdayMillis(selectedYear, selectedWeek)
                                            Button(
                                                onClick = {
                                                    val now = System.currentTimeMillis()
                                                    val record = buildPayrollRecordFromEmployee(
                                                        emp = emp,
                                                        weekAttendance = weekMap,
                                                        weekAdvances = empSnapshot.weekAdvances,
                                                        priorPaidAbons = empSnapshot.directPaidAbonos,
                                                        periodStartMillis = wStartMs,
                                                        periodEndMillis = wEndMs,
                                                        paidAtMillis = now,
                                                        year = selectedYear,
                                                        weekOfYear = selectedWeek
                                                    )
                                                    paymentConfirmationRecord = record to emp.phone
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(38.dp)
                                                    .testTag("pay_and_receipt_button_${emp.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Pagar y Generar Recibo",
                                                    fontWeight = FontWeight.Bold,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }

                                            FilledTonalButton(
                                                onClick = {
                                                    employeeForAdvanceModal = emp
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.filledTonalButtonColors(
                                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                                ),
                                                modifier = Modifier
                                                    .height(38.dp)
                                                    .testTag("advance_payroll_button_${emp.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Payments,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "Adelanto",
                                                    fontWeight = FontWeight.Bold,
                                                    style = MaterialTheme.typography.labelMedium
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

        // =========================================================================
        // VIEW MODE 3: HISTORIAL GLOBAL DE TODOS LOS PAGOS DE NÓMINA
        // =========================================================================
        if (activeViewMode == PayrollSectionViewMode.ALL_PAYMENTS) {
            val totalFilteredAmount = allPaymentsFlat.sumOf { it.amount }

            item(key = "all_payments_filter_header") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Registro General de Pagos (${allPaymentsFlat.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Total acumulado en filtro: $${LedgerViewModel.formatAmount(totalFilteredAmount)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PayrollPaymentFilter.entries.forEach { filter ->
                            val selected = activePaymentFilter == filter
                            FilterChip(
                                selected = selected,
                                onClick = { activePaymentFilter = filter },
                                label = {
                                    Text(
                                        text = filter.label,
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                                    )
                                }
                            )
                        }
                    }
                }
            }

            if (allPaymentsFlat.isEmpty()) {
                item(key = "empty_all_payments") {
                    EmptyLedgerCard(
                        title = "No hay pagos de nómina en esta categoría",
                        subtitle = "Registra un pago de nómina semanal, un abono al plan 'Nómina' o liquida el recibo de un empleado.",
                        actionLabel = "Registrar Pago de Nómina",
                        onAction = {
                            showRegisterPaymentDialogForWeek = selectedYear to selectedWeek
                        }
                    )
                }
            } else {
                itemsIndexed(
                    items = allPaymentsFlat,
                    key = { index, paymentItem -> "global_payment_${index}_${paymentItem.id}" }
                ) { _, paymentItem ->
                    UnifiedPayrollPaymentCard(
                        item = paymentItem,
                        showWeekTag = true,
                        onViewReceipt = { rec ->
                            val empPhone = employees
                                .find { it.id == rec.employeeId || it.name.equals(rec.employeeName, ignoreCase = true) }
                                ?.phone
                                ?.takeIf { it.isNotBlank() }
                                ?: rec.employeePhone
                            selectedReceiptForPreview = rec to empPhone
                        },
                        onDeleteReceipt = onDeletePayrollRecord,
                        onToggleContributionStatus = onTogglePlanContributionStatus,
                        onDeleteContribution = onDeletePlanContribution,
                        onSelectTransaction = onSelectTransaction,
                        onDeleteTransaction = onDeleteTransaction
                    )
                }
            }
        }
    }
}

@Composable
private fun WeeklyPayrollMasterCard(
    summary: WeeklyPayrollSummary,
    activeEmployeesCount: Int,
    onOpenDetail: () -> Unit
) {
    val isDark = isDarkThemeActive
    val statusBadgeBg = when {
        summary.isFullyLiquidated -> if (isDark) Color(0xFF1F3830) else Color(0xFFDCFCE7)
        summary.totalPaidAmount > 0.0 -> if (isDark) Color(0xFF3B2F1E) else Color(0xFFFEF3C7)
        else -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val statusBadgeText = when {
        summary.isFullyLiquidated -> if (isDark) Color(0xFF6EE7B7) else Color(0xFF166534)
        summary.totalPaidAmount > 0.0 -> if (isDark) Color(0xFFFCD34D) else Color(0xFF92400E)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val statusLabel = when {
        summary.isFullyLiquidated -> "LIQUIDADA ✓"
        summary.totalPaidAmount > 0.0 -> "EN PROCESO"
        else -> "PENDIENTE"
    }
    val showYearBadge = PaymentPlan.shouldDisplayYearForWeek(summary.year, summary.weekOfYear)
    val paddedWeek = PaymentPlan.formatWeekNumberPadded(summary.weekOfYear)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("payroll_week_header_${summary.year}_${summary.weekOfYear}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = if (summary.isCurrentWeek) 1.5.dp else 1.dp,
            color = if (summary.isCurrentWeek) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            } else if (summary.isFullyLiquidated) {
                (if (isDark) Color(0xFF3E6B5C) else Color(0xFF86EFAC)).copy(alpha = 0.75f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (summary.isCurrentWeek) 3.dp else 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenDetail() }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Semana $paddedWeek",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (showYearBadge) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
                            ) {
                                Text(
                                    text = "${summary.year}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = statusBadgeBg
                        ) {
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = statusBadgeText,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Text(
                        text = summary.dateRangeLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "$${LedgerViewModel.formatAmount(summary.totalPaidAmount)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (summary.isFullyLiquidated) statusBadgeText else MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (summary.remainingAmount > 0.01 && !summary.isFullyLiquidated) {
                                "Resta $${LedgerViewModel.formatAmount(summary.remainingAmount)}"
                            } else if (activeEmployeesCount > 0) {
                                "$activeEmployeesCount empleado${if (activeEmployeesCount == 1) "" else "s"}"
                            } else {
                                "Meta $${LedgerViewModel.formatAmount(summary.weeklyTargetAmount)}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFamily,
                            color = if (summary.remainingAmount > 0.01 && !summary.isFullyLiquidated) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Abrir detalle de semana",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { summary.progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = if (summary.isFullyLiquidated) Color(0xFF10B981) else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            )
        }
    }
}

private data class LiquidatedEmployeeDetailRow(
    val id: String,
    val name: String,
    val role: String,
    val daysWorked: Int,
    val baseEarned: Double,
    val bonuses: Double,
    val deductions: Double,
    val netPaid: Double,
    val hasOfficialReceipt: Boolean,
    val receipt: PayrollRecord?
)

@Composable
private fun WeeklyPayrollDetailWindow(
    summary: WeeklyPayrollSummary,
    activeEmployees: List<EmployeeRecord>,
    onDismiss: () -> Unit,
    onRegisterPaymentForWeek: () -> Unit,
    onOpenAttendanceForWeek: () -> Unit,
    onPayEmployeeForWeek: (EmployeeRecord) -> Unit,
    onAdvanceEmployeeForWeek: (EmployeeRecord) -> Unit,
    onViewReceipt: (PayrollRecord) -> Unit,
    onDeleteReceipt: (String) -> Unit,
    onToggleContributionStatus: (PaymentPlanUiModel, PaymentContribution) -> Unit,
    onDeleteContribution: (PaymentPlanUiModel, PaymentContribution) -> Unit,
    onMarkPlanAsPaid: (PaymentPlanUiModel) -> Unit,
    onOpenPaymentPlanDetail: (String) -> Unit,
    onSelectTransaction: (LedgerTransaction) -> Unit,
    onDeleteTransaction: (LedgerTransaction) -> Unit
) {
    val isDark = isDarkThemeActive
    val weekTitle = PaymentPlan.formatPayrollWeekTitle(summary.year, summary.weekOfYear)
    val statusBadgeBg = when {
        summary.isFullyLiquidated -> if (isDark) Color(0xFF1F3830) else Color(0xFFDCFCE7)
        summary.totalPaidAmount > 0.0 -> if (isDark) Color(0xFF3B2F1E) else Color(0xFFFEF3C7)
        else -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val statusBadgeText = when {
        summary.isFullyLiquidated -> if (isDark) Color(0xFF6EE7B7) else Color(0xFF166534)
        summary.totalPaidAmount > 0.0 -> if (isDark) Color(0xFFFCD34D) else Color(0xFF92400E)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val statusLabel = when {
        summary.isFullyLiquidated -> "LIQUIDADA ✓"
        summary.totalPaidAmount > 0.0 -> "EN PROCESO"
        else -> "PENDIENTE"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = false
        )
    ) {
        val dialogLocalView = LocalView.current
        val dialogKeyboardController = LocalSoftwareKeyboardController.current
        val dialogFocusManager = LocalFocusManager.current
        val dialogWindow = (dialogLocalView.parent as? DialogWindowProvider)?.window

        SideEffect {
            dialogWindow?.let { win ->
                WindowCompat.setDecorFitsSystemWindows(win, false)
                win.setLayout(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT
                )
                @Suppress("DEPRECATION")
                win.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            }
        }

        BackHandler(enabled = true) {
            if (isSoftKeyboardCurrentlyVisible(dialogLocalView)) {
                dismissSoftKeyboardNow(
                    view = dialogLocalView,
                    keyboardController = dialogKeyboardController,
                    focusManager = dialogFocusManager
                )
            } else {
                onDismiss()
            }
        }
        KeyboardDismissOnBackHandler()

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .testTag("payroll_week_detail_window_${summary.year}_${summary.weekOfYear}"),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Full-screen Top Bar
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("payroll_detail_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Volver a Nóminas"
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = weekTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = summary.dateRangeLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = statusBadgeBg,
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = statusBadgeText,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .widthIn(max = 640.dp)
                        .align(Alignment.CenterHorizontally),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (summary.isFullyLiquidated) {
                        // =========================================================
                        // LIQUIDATED PAYROLL FORMAT:
                        // Semana XX | Rango de Fecha | Lista de empleados + detalle
                        // (SIN botón + Abonar Pago)
                        // =========================================================
                        val employeeRows = buildList {
                            val seenEmpIds = mutableSetOf<String>()
                            val seenNames = mutableSetOf<String>()

                            activeEmployees.forEach { emp ->
                                val receipt = summary.officialReceipts.find {
                                    it.employeeId == emp.id || it.employeeName.equals(emp.name, ignoreCase = true)
                                }
                                seenEmpIds.add(emp.id)
                                seenNames.add(emp.name.trim().lowercase())
                                if (receipt != null) {
                                    add(
                                        LiquidatedEmployeeDetailRow(
                                            id = emp.id,
                                            name = emp.name,
                                            role = emp.role.ifBlank { receipt.employeeRole.ifBlank { "Operativo" } },
                                            daysWorked = receipt.daysWorked.toInt(),
                                            baseEarned = receipt.basePay,
                                            bonuses = receipt.bonuses,
                                            deductions = receipt.deductions,
                                            netPaid = receipt.netPay,
                                            hasOfficialReceipt = true,
                                            receipt = receipt
                                        )
                                    )
                                } else {
                                    val wAtt = emp.getAttendanceForWeek(
                                        summary.year,
                                        summary.weekOfYear,
                                        isCurrentWeek = summary.isCurrentWeek
                                    )
                                    val wAdv = emp.getAdvancesForWeek(summary.year, summary.weekOfYear).sumOf { it.amount }
                                    val (daysWorked, _, baseEarned, estNet) = calculateEstimatedPay(emp, wAtt, wAdv)
                                    add(
                                        LiquidatedEmployeeDetailRow(
                                            id = emp.id,
                                            name = emp.name,
                                            role = emp.role.ifBlank { "Operativo" },
                                            daysWorked = daysWorked.toInt(),
                                            baseEarned = baseEarned,
                                            bonuses = emp.bonuses,
                                            deductions = emp.deductions + wAdv,
                                            netPaid = estNet,
                                            hasOfficialReceipt = false,
                                            receipt = null
                                        )
                                    )
                                }
                            }

                            summary.officialReceipts.forEach { rec ->
                                val normName = rec.employeeName.trim().lowercase()
                                if (rec.employeeId !in seenEmpIds && normName !in seenNames) {
                                    seenEmpIds.add(rec.employeeId)
                                    seenNames.add(normName)
                                    add(
                                        LiquidatedEmployeeDetailRow(
                                            id = rec.id,
                                            name = rec.employeeName,
                                            role = rec.employeeRole.ifBlank { "Operativo" },
                                            daysWorked = rec.daysWorked.toInt(),
                                            baseEarned = rec.basePay,
                                            bonuses = rec.bonuses,
                                            deductions = rec.deductions,
                                            netPaid = rec.netPay,
                                            hasOfficialReceipt = true,
                                            receipt = rec
                                        )
                                    )
                                }
                            }
                        }

                        val totalEmployeesDisbursed = maxOf(
                            summary.totalPaidAmount,
                            employeeRows.sumOf { it.netPaid }
                        )

                        item(key = "liquidated_summary_header_card") {
                            val settledBg = if (isDark) Color(0xFF142B24) else Color(0xFFECFDF5)
                            val settledBorder = if (isDark) Color(0xFF2E6F5B) else Color(0xFF86EFAC)
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("payroll_liquidated_summary_card"),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = settledBg),
                                border = BorderStroke(1.2.dp, settledBorder)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(
                                                text = weekTitle,
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.CalendarToday,
                                                    contentDescription = null,
                                                    tint = statusBadgeText,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = summary.dateRangeLabel,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }

                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = "Total Liquidado",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = statusBadgeText,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "$${LedgerViewModel.formatAmount(totalEmployeesDisbursed)}",
                                                style = MaterialTheme.typography.titleLarge,
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = statusBadgeText
                                            )
                                        }
                                    }

                                    HorizontalDivider(color = settledBorder.copy(alpha = 0.65f))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${employeeRows.size} empleado${if (employeeRows.size == 1) "" else "s"} en nómina",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "Nómina cerrada sin saldo pendiente",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = statusBadgeText
                                        )
                                    }
                                }
                            }
                        }

                        item(key = "liquidated_employees_section_title") {
                            Text(
                                text = "Detalle de Empleados (${employeeRows.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        if (employeeRows.isEmpty()) {
                            item(key = "liquidated_empty_employees") {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Semana liquidada mediante plan de pagos sin recibos individuales asociados.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                        } else {
                            items(
                                items = employeeRows,
                                key = { "liq_emp_${it.id}" }
                            ) { row ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("liquidated_employee_detail_card_${row.id}"),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                                Surface(
                                                    shape = CircleShape,
                                                    color = statusBadgeBg,
                                                    modifier = Modifier.size(38.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Text(
                                                            text = row.name.trim().take(2).uppercase(),
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = statusBadgeText
                                                        )
                                                    }
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = row.name,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "${row.role} • ${row.daysWorked} / 6 días",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }

                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = "$${LedgerViewModel.formatAmount(row.netPaid)}",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = statusBadgeText
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = statusBadgeBg
                                                ) {
                                                    Text(
                                                        text = if (row.hasOfficialReceipt) "Recibo ✓" else "Pagado ✓",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = statusBadgeText,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }

                                        // Employee Financial Breakdown Table Row
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                                            border = BorderStroke(
                                                1.dp,
                                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column {
                                                    Text(
                                                        text = "Base",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Text(
                                                        text = "$${LedgerViewModel.formatAmount(row.baseEarned)}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontFamily = JetBrainsMonoFamily,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                                Column {
                                                    Text(
                                                        text = "Bonos",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Text(
                                                        text = "+$${LedgerViewModel.formatAmount(row.bonuses)}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontFamily = JetBrainsMonoFamily,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                                Column {
                                                    Text(
                                                        text = "Adel./Desc.",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Text(
                                                        text = "-$${LedgerViewModel.formatAmount(row.deductions)}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontFamily = JetBrainsMonoFamily,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (row.deductions > 0.0) {
                                                            MaterialTheme.colorScheme.error
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurface
                                                        }
                                                    )
                                                }
                                                Column(horizontalAlignment = Alignment.End) {
                                                    Text(
                                                        text = "Neto",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Text(
                                                        text = "$${LedgerViewModel.formatAmount(row.netPaid)}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontFamily = JetBrainsMonoFamily,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = statusBadgeText
                                                    )
                                                }
                                            }
                                        }

                                        if (row.receipt != null) {
                                            OutlinedButton(
                                                onClick = { onViewReceipt(row.receipt) },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(38.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.ReceiptLong,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Ver Recibo Oficial / WhatsApp",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        val nonReceiptPayments = summary.unifiedPayments.filter {
                            it.source != UnifiedPayrollPaymentSource.OFFICIAL_RECEIPT
                        }
                        if (nonReceiptPayments.isNotEmpty()) {
                            item(key = "liquidated_other_payments_title") {
                                Text(
                                    text = "Movimientos y Abonos Aplicados (${nonReceiptPayments.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                            items(
                                items = nonReceiptPayments,
                                key = { "liq_pay_${it.id}" }
                            ) { paymentItem ->
                                UnifiedPayrollPaymentCard(
                                    item = paymentItem,
                                    showWeekTag = false,
                                    onViewReceipt = onViewReceipt,
                                    onDeleteReceipt = onDeleteReceipt,
                                    onToggleContributionStatus = onToggleContributionStatus,
                                    onDeleteContribution = onDeleteContribution,
                                    onSelectTransaction = onSelectTransaction,
                                    onDeleteTransaction = onDeleteTransaction
                                )
                            }
                        }
                    } else {
                        // =========================================================
                        // PENDING / IN-PROGRESS PAYROLL FULL WINDOW DETAIL
                        // =========================================================
                        item(key = "pending_kpi_overview_card") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerLow
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Text(
                                                    text = "Meta",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = "$${LedgerViewModel.formatAmount(summary.weeklyTargetAmount)}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                            }
                                        }
                                        Surface(
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerLow
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Text(
                                                    text = "Pagado",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    text = "$${LedgerViewModel.formatAmount(summary.totalPaidAmount)}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                        Surface(
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerLow
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Text(
                                                    text = "Por Liquidar",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.error
                                                )
                                                Text(
                                                    text = "$${LedgerViewModel.formatAmount(summary.remainingAmount)}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }

                                    LinearProgressIndicator(
                                        progress = { summary.progressFraction },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(3.dp)),
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        summary.dayActivities.forEach { dayAct ->
                                            val hasPayment = dayAct.paidAmount > 0.0
                                            val pillBg = when {
                                                hasPayment -> if (isDark) Color(0xFF1F3830) else Color(0xFFDCFCE7)
                                                else -> MaterialTheme.colorScheme.surfaceContainerLow
                                            }
                                            val pillText = when {
                                                hasPayment -> if (isDark) Color(0xFF6EE7B7) else Color(0xFF166534)
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                            Surface(
                                                modifier = Modifier.weight(1f),
                                                shape = RoundedCornerShape(8.dp),
                                                color = pillBg,
                                                border = BorderStroke(
                                                    width = if (dayAct.isToday) 1.2.dp else 1.dp,
                                                    color = if (dayAct.isToday) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                                    }
                                                )
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(vertical = 4.dp, horizontal = 2.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally
                                                ) {
                                                    Text(
                                                        text = dayAct.shortLabel,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = pillText,
                                                        maxLines = 1
                                                    )
                                                    Text(
                                                        text = if (hasPayment) {
                                                            "$${LedgerViewModel.formatAmount(dayAct.paidAmount).substringBefore(".")}"
                                                        } else {
                                                            "—"
                                                        },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontFamily = JetBrainsMonoFamily,
                                                        fontWeight = if (hasPayment) FontWeight.ExtraBold else FontWeight.Normal,
                                                        color = pillText,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Linked Nómina Payment Plan(s)
                        items(
                            items = summary.linkedPayrollPlans,
                            key = { "detail_linked_plan_${it.plan.id}" }
                        ) { planUi ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                                imageVector = Icons.Default.CalendarMonth,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Column {
                                                Text(
                                                    text = "Plan de Pago: ${planUi.plan.displayLabel}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "Meta: $${LedgerViewModel.formatAmount(planUi.plan.totalAmount)} • Pagado: $${LedgerViewModel.formatAmount(planUi.pagadoAmount)} • En caja: $${LedgerViewModel.formatAmount(planUi.enCajaAmount)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }

                                        IconButton(
                                            onClick = { onOpenPaymentPlanDetail(planUi.plan.id) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                                contentDescription = "Abrir Plan de Pagos",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    if (!planUi.isMarkedAsPaid && planUi.isCompleted) {
                                        Button(
                                            onClick = { onMarkPlanAsPaid(planUi) },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(38.dp)
                                        ) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Marcar Plan como Liquidado",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Payments Section Header + Single Unified Action
                        item(key = "pending_payments_header") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Pagos y Adelantos (${summary.unifiedPayments.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                FilledTonalButton(
                                    onClick = onRegisterPaymentForWeek,
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .height(34.dp)
                                        .testTag("payroll_detail_add_payment_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Abonar Pago",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        if (summary.unifiedPayments.isEmpty()) {
                            item(key = "pending_payments_empty") {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Aún no se han registrado pagos ni adelantos en $weekTitle. Usa + Abonar Pago para registrar movimientos vinculados a esta nómina.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                        } else {
                            items(
                                items = summary.unifiedPayments,
                                key = { "detail_pending_pay_${it.id}" }
                            ) { paymentItem ->
                                UnifiedPayrollPaymentCard(
                                    item = paymentItem,
                                    showWeekTag = false,
                                    onViewReceipt = onViewReceipt,
                                    onDeleteReceipt = onDeleteReceipt,
                                    onToggleContributionStatus = onToggleContributionStatus,
                                    onDeleteContribution = onDeleteContribution,
                                    onSelectTransaction = onSelectTransaction,
                                    onDeleteTransaction = onDeleteTransaction
                                )
                            }
                        }

                        // Employee Roster
                        if (activeEmployees.isNotEmpty()) {
                            item(key = "pending_employees_header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Empleados • $weekTitle",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    TextButton(
                                        onClick = onOpenAttendanceForWeek,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier.height(30.dp)
                                    ) {
                                        Text(
                                            text = "Pase de Lista →",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            items(
                                items = activeEmployees,
                                key = { "detail_pending_emp_${it.id}" }
                            ) { emp ->
                                val receipt = summary.officialReceipts.find {
                                    it.employeeId == emp.id || it.employeeName.equals(emp.name, ignoreCase = true)
                                }
                                val empSnap = buildEmployeeWeekPayrollSnapshot(
                                    emp = emp,
                                    year = summary.year,
                                    weekOfYear = summary.weekOfYear,
                                    contribsInWeek = summary.planContributions,
                                    officialReceipt = receipt,
                                    isCurrentWeek = summary.isCurrentWeek
                                )

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = emp.name,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold
                                            )
                                            val subText = if (receipt != null) {
                                                "Liquidado: $${LedgerViewModel.formatAmount(receipt.netPay)} • ${receipt.daysWorked.toInt()} días"
                                            } else if (empSnap.isFullyCoveredInCaja) {
                                                "${empSnap.daysWorked.toInt()} días asist. • En caja ✓ ($${LedgerViewModel.formatAmount(empSnap.enCajaAbonosTotal)})"
                                            } else {
                                                buildString {
                                                    append("${empSnap.daysWorked.toInt()} días asist. • Resta: $${LedgerViewModel.formatAmount(empSnap.pendingToCover)}")
                                                    if (empSnap.enCajaAbonosTotal > 0.009) {
                                                        append(" • En caja $${LedgerViewModel.formatAmount(empSnap.enCajaAbonosTotal)}")
                                                    }
                                                    if (empSnap.totalAlreadyPaid > 0.009) {
                                                        append(" (Pagado -$${LedgerViewModel.formatAmount(empSnap.totalAlreadyPaid)})")
                                                    }
                                                }
                                            }
                                            Text(
                                                text = subText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        if (receipt != null) {
                                            OutlinedButton(
                                                onClick = { onViewReceipt(receipt) },
                                                shape = RoundedCornerShape(8.dp),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                                modifier = Modifier.height(34.dp)
                                            ) {
                                                Text(
                                                    text = "Recibo ✓",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        } else {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                OutlinedButton(
                                                    onClick = { onAdvanceEmployeeForWeek(emp) },
                                                    shape = RoundedCornerShape(8.dp),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                    modifier = Modifier.height(34.dp)
                                                ) {
                                                    Text(
                                                        text = "Adelanto",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                                FilledTonalButton(
                                                    onClick = { onPayEmployeeForWeek(emp) },
                                                    shape = RoundedCornerShape(8.dp),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                                    modifier = Modifier.height(34.dp)
                                                ) {
                                                    Text(
                                                        text = "Liquidar",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold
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
private fun UnifiedPayrollPaymentCard(
    item: UnifiedPayrollPaymentItem,
    showWeekTag: Boolean,
    onViewReceipt: (PayrollRecord) -> Unit,
    onDeleteReceipt: (String) -> Unit,
    onToggleContributionStatus: (PaymentPlanUiModel, PaymentContribution) -> Unit,
    onDeleteContribution: (PaymentPlanUiModel, PaymentContribution) -> Unit,
    onSelectTransaction: (LedgerTransaction) -> Unit,
    onDeleteTransaction: (LedgerTransaction) -> Unit
) {
    val isDark = isDarkThemeActive
    val statusBg = if (item.isPaidStatus) {
        if (isDark) Color(0xFF1F3830) else Color(0xFFDCFCE7)
    } else {
        if (isDark) Color(0xFF3B2F1E) else Color(0xFFFEF3C7)
    }
    val statusText = if (item.isPaidStatus) {
        if (isDark) Color(0xFF6EE7B7) else Color(0xFF166534)
    } else {
        if (isDark) Color(0xFFFCD34D) else Color(0xFF92400E)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable {
                when {
                    item.payrollRecord != null -> onViewReceipt(item.payrollRecord)
                    item.expenseTransaction != null -> onSelectTransaction(item.expenseTransaction)
                    item.parentPlanUi != null && item.planContribution != null ->
                        onToggleContributionStatus(item.parentPlanUi, item.planContribution)
                }
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = when (item.source) {
                                UnifiedPayrollPaymentSource.OFFICIAL_RECEIPT -> Icons.Default.ReceiptLong
                                UnifiedPayrollPaymentSource.PLAN_CONTRIBUTION -> Icons.Default.AccountBalanceWallet
                                UnifiedPayrollPaymentSource.DIRECT_EXPENSE -> Icons.Default.Payments
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = statusBg
                        ) {
                            Text(
                                text = item.statusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = statusText,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }

                    val subLine = if (showWeekTag) {
                        "${PaymentPlan.formatPayrollWeekTitle(item.year, item.weekOfYear)} • ${item.subtitle}"
                    } else {
                        item.subtitle
                    }
                    Text(
                        text = subLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "$${LedgerViewModel.formatAmount(item.amount)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )

                if (item.payrollRecord != null) {
                    IconButton(
                        onClick = { onViewReceipt(item.payrollRecord) },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Ver y compartir recibo",
                            tint = Color(0xFF16A34A),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                IconButton(
                    onClick = {
                        when {
                            item.payrollRecord != null -> onDeleteReceipt(item.payrollRecord.id)
                            item.parentPlanUi != null && item.planContribution != null ->
                                onDeleteContribution(item.parentPlanUi, item.planContribution)
                            item.expenseTransaction != null -> onDeleteTransaction(item.expenseTransaction)
                        }
                    },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Eliminar pago",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RegisterPayrollPaymentDialog(
    year: Long,
    weekOfYear: Long,
    isCurrentWeek: Boolean = false,
    availablePayrollPlans: List<PaymentPlanUiModel>,
    weekContributions: List<Pair<PaymentPlanUiModel, PaymentContribution>>,
    weekReceipts: List<PayrollRecord>,
    activeEmployees: List<EmployeeRecord>,
    onDismiss: () -> Unit,
    onSubmitPayrollMovement: (
        amount: Double,
        dateMillis: Long,
        concept: String,
        movementType: PaymentContribution.PayrollMovementType,
        employee: EmployeeRecord?,
        status: ContributionStatus,
        preferredPlanId: String,
        logAsExpense: Boolean
    ) -> Unit
) {
    val defaultEmpWithSnap = remember(activeEmployees, year, weekOfYear, isCurrentWeek, weekContributions, weekReceipts) {
        val pairs = activeEmployees.map { emp ->
            val rec = weekReceipts.find {
                it.employeeId == emp.id || it.employeeName.equals(emp.name, ignoreCase = true)
            }
            emp to buildEmployeeWeekPayrollSnapshot(
                emp = emp,
                year = year,
                weekOfYear = weekOfYear,
                contribsInWeek = weekContributions,
                officialReceipt = rec,
                isCurrentWeek = isCurrentWeek
            )
        }
        pairs.firstOrNull { (_, snap) -> snap.officialReceipt == null && snap.pendingToCover > 0.009 }
            ?: pairs.firstOrNull { (_, snap) -> snap.officialReceipt == null }
            ?: pairs.firstOrNull()
    }

    var movementTypeName by rememberSaveable {
        mutableStateOf(PaymentContribution.PayrollMovementType.ABONO.name)
    }
    val movementType = remember(movementTypeName) {
        if (movementTypeName == PaymentContribution.PayrollMovementType.ADELANTO.name) {
            PaymentContribution.PayrollMovementType.ADELANTO
        } else {
            PaymentContribution.PayrollMovementType.ABONO
        }
    }

    var selectedPlanId by rememberSaveable(availablePayrollPlans) {
        mutableStateOf(availablePayrollPlans.firstOrNull()?.plan?.id.orEmpty())
    }
    var selectedEmployeeId by rememberSaveable(year, weekOfYear, activeEmployees.size) {
        mutableStateOf(defaultEmpWithSnap?.first?.id.orEmpty())
    }
    var selectedStatus by rememberSaveable { mutableStateOf(ContributionStatus.PAGADO) }
    var logAsExpense by rememberSaveable { mutableStateOf(true) }
    var selectedDateMillis by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var amountStr by rememberSaveable(year, weekOfYear) {
        mutableStateOf(defaultEmpWithSnap?.second?.pendingToCover?.let { formatEditablePayrollAmount(it) }.orEmpty())
    }
    var conceptStr by rememberSaveable(year, weekOfYear) {
        mutableStateOf(defaultEmpWithSnap?.first?.let { "Pago nómina: ${it.name}" }.orEmpty())
    }

    val selectedPlanUi = remember(availablePayrollPlans, selectedPlanId) {
        availablePayrollPlans.find { it.plan.id == selectedPlanId } ?: availablePayrollPlans.firstOrNull()
    }
    val selectedEmployee = remember(activeEmployees, selectedEmployeeId) {
        activeEmployees.find { it.id == selectedEmployeeId } ?: activeEmployees.firstOrNull()
    }
    val selectedEmpSnapshot = remember(
        selectedEmployee,
        year,
        weekOfYear,
        isCurrentWeek,
        weekContributions,
        weekReceipts
    ) {
        selectedEmployee?.let { emp ->
            val empReceipt = weekReceipts.find {
                it.employeeId == emp.id || it.employeeName.equals(emp.name, ignoreCase = true)
            }
            buildEmployeeWeekPayrollSnapshot(
                emp = emp,
                year = year,
                weekOfYear = weekOfYear,
                contribsInWeek = weekContributions,
                officialReceipt = empReceipt,
                isCurrentWeek = isCurrentWeek
            )
        }
    }

    val effectiveStatus = if (movementType == PaymentContribution.PayrollMovementType.ADELANTO) {
        ContributionStatus.PAGADO
    } else {
        selectedStatus
    }
    val weekPlanTitle = selectedPlanUi?.plan?.displayLabel
        ?: PaymentPlan.formatAutoPayrollPlanName(year, weekOfYear)

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = selectedDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { utcMillis ->
                            selectedDateMillis = PaymentPlan.normalizeCalendarDateMillis(utcMillis)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Aceptar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancelar")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    val parsedAmount = amountStr.toDoubleOrNull() ?: 0.0

    SafeModalDialog(
        onDismissRequest = onDismiss,
        maxWidth = 520.dp
    ) { maxAvailableHeight ->
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxAvailableHeight)
                .testTag("register_payroll_payment_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Registrar Movimiento de Nómina",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Vinculado a $weekPlanTitle",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar")
                    }
                }

                // Movement Type Selector: Abono / Pago vs Adelanto (both centralized in Plan history)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = movementType == PaymentContribution.PayrollMovementType.ABONO,
                        onClick = {
                            movementTypeName = PaymentContribution.PayrollMovementType.ABONO.name
                            selectedEmployee?.let { emp ->
                                if (conceptStr.isBlank() || conceptStr.startsWith("Adelanto:", ignoreCase = true)) {
                                    conceptStr = "Pago nómina: ${emp.name}"
                                }
                            }
                        },
                        label = { Text("Abono / Pago", fontWeight = FontWeight.Bold) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = movementType == PaymentContribution.PayrollMovementType.ADELANTO,
                        onClick = {
                            movementTypeName = PaymentContribution.PayrollMovementType.ADELANTO.name
                            selectedStatus = ContributionStatus.PAGADO
                            selectedEmployee?.let { emp ->
                                if (conceptStr.isBlank() || conceptStr.startsWith("Pago nómina:", ignoreCase = true)) {
                                    conceptStr = "Adelanto: ${emp.name}"
                                }
                            }
                        },
                        label = { Text("Adelanto", fontWeight = FontWeight.Bold) },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (availablePayrollPlans.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availablePayrollPlans.forEach { pUi ->
                            FilterChip(
                                selected = pUi.plan.id == selectedPlanUi?.plan?.id,
                                onClick = { selectedPlanId = pUi.plan.id },
                                label = {
                                    Text("${pUi.plan.displayLabel} (Resta $${LedgerViewModel.formatAmount(pUi.remainingAmount)})")
                                }
                            )
                        }
                    }
                }

                if (movementType == PaymentContribution.PayrollMovementType.ABONO) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Estatus:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        ContributionStatus.entries.forEach { st ->
                            FilterChip(
                                selected = selectedStatus == st,
                                onClick = { selectedStatus = st },
                                label = {
                                    Text(
                                        text = if (st == ContributionStatus.PAGADO) "Pagado al empleado" else "En caja",
                                        fontWeight = if (selectedStatus == st) FontWeight.ExtraBold else FontWeight.Medium
                                    )
                                }
                            )
                        }
                    }
                }

                // Employee Selector Chips (required whenever employees exist so every movement is synced to an employee)
                if (activeEmployees.isNotEmpty()) {
                    Text(
                        text = if (movementType == PaymentContribution.PayrollMovementType.ADELANTO) {
                            "Selecciona el Empleado (obligatorio)"
                        } else {
                            "Empleado vinculado (calcula saldo según asistencia y apartados)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        activeEmployees.forEach { emp ->
                            val isEmpSelected = selectedEmployee?.id == emp.id
                            FilterChip(
                                selected = isEmpSelected,
                                onClick = {
                                    selectedEmployeeId = emp.id
                                    val empReceipt = weekReceipts.find {
                                        it.employeeId == emp.id || it.employeeName.equals(emp.name, ignoreCase = true)
                                    }
                                    val snap = buildEmployeeWeekPayrollSnapshot(
                                        emp = emp,
                                        year = year,
                                        weekOfYear = weekOfYear,
                                        contribsInWeek = weekContributions,
                                        officialReceipt = empReceipt,
                                        isCurrentWeek = isCurrentWeek
                                    )
                                    conceptStr = when {
                                        movementType == PaymentContribution.PayrollMovementType.ADELANTO ->
                                            "Adelanto: ${emp.name}"
                                        effectiveStatus == ContributionStatus.EN_CAJA ->
                                            "Apartado nómina: ${emp.name}"
                                        else ->
                                            "Pago nómina: ${emp.name}"
                                    }
                                    amountStr = formatEditablePayrollAmount(snap.pendingToCover)
                                },
                                label = { Text(emp.name) }
                            )
                        }
                    }
                }

                // Live Attendance & Balance Breakdown when an employee is selected
                if (selectedEmployee != null && selectedEmpSnapshot != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Asistencia: ${selectedEmpSnapshot.daysWorked.toInt()} / 6 días",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Devengado: $${LedgerViewModel.formatAmount(selectedEmpSnapshot.totalEarned)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (selectedEmpSnapshot.totalAlreadyPaid > 0.0) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Pagos / Adelantos previos:",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "-$${LedgerViewModel.formatAmount(selectedEmpSnapshot.totalAlreadyPaid)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            if (selectedEmpSnapshot.enCajaAbonosTotal > 0.0) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Apartado en caja:",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "-$${LedgerViewModel.formatAmount(selectedEmpSnapshot.enCajaAbonosTotal)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            }
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 2.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = when {
                                        selectedEmpSnapshot.officialReceipt != null -> "Estatus semanal:"
                                        selectedEmpSnapshot.isFullyCoveredInCaja -> "Estatus semanal:"
                                        else -> "Saldo pendiente por cubrir:"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = when {
                                        selectedEmpSnapshot.officialReceipt != null -> "Liquidado ✓"
                                        selectedEmpSnapshot.isFullyCoveredInCaja -> "En caja ✓"
                                        else -> "$${LedgerViewModel.formatAmount(selectedEmpSnapshot.pendingToCover)}"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                // Date Picker Row
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showDatePicker = true }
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
                                imageVector = Icons.Default.CalendarToday,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "Fecha del movimiento",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = formatShortDate(selectedDateMillis),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Text(
                            text = "Cambiar",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = {
                        Text(
                            if (movementType == PaymentContribution.PayrollMovementType.ADELANTO) {
                                "Monto del adelanto ($)"
                            } else {
                                "Monto pagado ($)"
                            }
                        )
                    },
                    placeholder = { Text("Ej. 300") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("payroll_payment_amount_input")
                )

                OutlinedTextField(
                    value = conceptStr,
                    onValueChange = { conceptStr = it },
                    label = { Text("Concepto / Empleado / Nota") },
                    placeholder = { Text("Ej. Pago semanal / Adelanto") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("payroll_payment_concept_input")
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Sync,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (effectiveStatus == ContributionStatus.PAGADO) {
                                "Sincronizado automáticamente en Gastos (Nómina • Pagado)"
                            } else {
                                "Sincronizado automáticamente en Gastos (Nómina • Pendiente)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                HorizontalDivider()

                val canSubmit = parsedAmount > 0.0 &&
                    (selectedEmployee != null || activeEmployees.isEmpty())

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(
                            text = "Cancelar",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = {
                            if (!canSubmit) return@Button
                            val cleanConcept = conceptStr.trim().ifBlank {
                                when {
                                    movementType == PaymentContribution.PayrollMovementType.ADELANTO && selectedEmployee != null ->
                                        "Adelanto: ${selectedEmployee.name}"
                                    selectedEmployee != null ->
                                        "Pago nómina: ${selectedEmployee.name}"
                                    movementType == PaymentContribution.PayrollMovementType.ADELANTO ->
                                        "Adelanto de nómina Sem $weekOfYear"
                                    else ->
                                        "Pago de nómina Sem $weekOfYear"
                                }
                            }
                            onSubmitPayrollMovement(
                                parsedAmount,
                                selectedDateMillis,
                                cleanConcept,
                                movementType,
                                selectedEmployee,
                                effectiveStatus,
                                selectedPlanUi?.plan?.id.orEmpty(),
                                effectiveStatus == ContributionStatus.PAGADO && logAsExpense
                            )
                        },
                        enabled = canSubmit,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("confirm_register_payroll_payment_button")
                    ) {
                        Text(
                            text = if (movementType == PaymentContribution.PayrollMovementType.ADELANTO) {
                                "Guardar Adelanto"
                            } else {
                                "Guardar Pago"
                            },
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmployeeWeekAttendanceStrip(
    employeeId: String,
    weekAttendance: Map<String, String>,
    todayDayKey: String,
    readOnly: Boolean = false,
    onToggleDay: (String, AttendanceDayState) -> Unit
) {
    val isDark = isDarkThemeActive
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        STANDARD_WEEK_DAYS.forEach { (dayKey, dayLabel) ->
            val rawState = weekAttendance[dayKey].orEmpty()
            val state = when (rawState) {
                AttendanceDayState.PRESENT.name -> AttendanceDayState.PRESENT
                AttendanceDayState.ABSENT.name -> AttendanceDayState.ABSENT
                else -> AttendanceDayState.UNASSIGNED
            }
            val (bgColor, textColor, shortTag) = when (state) {
                AttendanceDayState.PRESENT -> Triple(
                    if (isDark) Color(0xFF1F3830) else Color(0xFFDCFCE7),
                    if (isDark) Color(0xFFA7D3C5) else Color(0xFF166534),
                    "✓"
                )
                AttendanceDayState.ABSENT -> Triple(
                    if (isDark) Color(0xFF3A1D24) else Color(0xFFFEE2E2),
                    if (isDark) Color(0xFFF2B8BE) else Color(0xFF991B1B),
                    "✕"
                )
                else -> Triple(
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    "—"
                )
            }
            val isToday = dayKey == todayDayKey

            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(7.dp))
                    .then(
                        if (!readOnly) {
                            Modifier.clickable {
                                val nextState = when (state) {
                                    AttendanceDayState.UNASSIGNED -> AttendanceDayState.PRESENT
                                    AttendanceDayState.PRESENT -> AttendanceDayState.ABSENT
                                    else -> AttendanceDayState.UNASSIGNED
                                }
                                onToggleDay(dayKey, nextState)
                            }
                        } else {
                            Modifier
                        }
                    )
                    .testTag("att_day_${employeeId}_$dayKey"),
                shape = RoundedCornerShape(7.dp),
                color = bgColor,
                border = when {
                    isToday && !readOnly -> BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary)
                    state == AttendanceDayState.UNASSIGNED -> BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    )
                    else -> null
                }
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 4.dp, horizontal = 2.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$dayLabel $shortTag",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = textColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PayrollAdvanceDialog(
    employee: EmployeeRecord,
    currentEstimatedNetPay: Double,
    onDismiss: () -> Unit,
    onSaveAdvance: (dateMillis: Long, amount: Double, comment: String) -> Unit
) {
    var selectedDateMillis by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var amountStr by rememberSaveable { mutableStateOf("") }
    var comment by rememberSaveable { mutableStateOf("") }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = selectedDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { utcMillis ->
                            selectedDateMillis = PaymentPlan.normalizeCalendarDateMillis(utcMillis)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Aceptar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancelar")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    val parsedAmount = amountStr.toDoubleOrNull() ?: 0.0

    SafeModalDialog(
        onDismissRequest = onDismiss,
        maxWidth = 520.dp
    ) { maxAvailableHeight ->
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxAvailableHeight)
                .testTag("payroll_advance_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Adelanto de Nómina",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "${employee.name} • Se guarda en Plan de Nómina, Gastos y Recibo",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar")
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Saldo pendiente por asistencia:",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "$${LedgerViewModel.formatAmount(currentEstimatedNetPay)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showDatePicker = true }
                        .testTag("advance_date_selector")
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
                                imageVector = Icons.Default.CalendarToday,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "Fecha del adelanto",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = formatShortDate(selectedDateMillis),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Text(
                            text = "Cambiar",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("Monto del adelanto ($)") },
                    placeholder = { Text("Ej. 300") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("advance_amount_input")
                )

                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    label = { Text("Comentario / Motivo") },
                    placeholder = { Text("Ej. Adelanto a cuenta de nómina") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("advance_comment_input")
                )

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(
                            text = "Cancelar",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = {
                            if (parsedAmount > 0.0) {
                                onSaveAdvance(selectedDateMillis, parsedAmount, comment)
                            }
                        },
                        enabled = parsedAmount > 0.0,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("confirm_save_advance_button")
                    ) {
                        Text(
                            text = "Guardar",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private fun buildPayrollRecordFromEmployee(
    emp: EmployeeRecord,
    weekAttendance: Map<String, String>,
    weekAdvances: List<PayrollAdvanceItem>,
    priorPaidAbons: List<PaymentContribution> = emptyList(),
    periodStartMillis: Long,
    periodEndMillis: Long,
    paidAtMillis: Long,
    year: Long,
    weekOfYear: Long
): PayrollRecord {
    val weekAdvancesTotal = weekAdvances.sumOf { it.amount }
    val priorAbonsTotal = priorPaidAbons.sumOf { it.amount }
    val combinedPriorPaid = weekAdvancesTotal + priorAbonsTotal
    val (daysWorked, _, baseEarned, netPay) = calculateEstimatedPay(emp, weekAttendance, combinedPriorPaid)
    val attSummary = STANDARD_WEEK_DAYS.joinToString(", ") { (day, _) ->
        val raw = weekAttendance[day].orEmpty()
        val label = when (raw) {
            AttendanceDayState.PRESENT.name -> "Asistió"
            AttendanceDayState.ABSENT.name -> "Falta"
            else -> "Sin asignar"
        }
        "$day: $label"
    }
    val shortDateFmt = SimpleDateFormat("d MMM", Locale("es", "MX"))
    val priorItemsSummary = buildList {
        weekAdvances.forEach { adv ->
            val dStr = shortDateFmt.format(Date(adv.dateMillis.takeIf { it > 0L } ?: paidAtMillis))
            val reasonStr = adv.reason.ifBlank { "Adelanto" }
            add("$dStr (-$${LedgerViewModel.formatAmount(adv.amount)}: $reasonStr)")
        }
        priorPaidAbons.forEach { abono ->
            val dStr = shortDateFmt.format(Date(abono.dateMillis.takeIf { it > 0L } ?: paidAtMillis))
            val noteStr = PaymentContribution.cleanStatusMarkers(abono.note).ifBlank { "Abono previo" }
            add("$dStr (-$${LedgerViewModel.formatAmount(abono.amount)}: $noteStr)")
        }
    }
    val advancesSummary = if (priorItemsSummary.isNotEmpty()) {
        " | Adelantos: " + priorItemsSummary.joinToString("; ")
    } else {
        ""
    }
    val totalDeductions = emp.deductions + combinedPriorPaid
    return PayrollRecord(
        id = UUID.randomUUID().toString(),
        userId = emp.userId,
        employeeId = emp.id,
        employeeName = emp.name,
        employeeRole = emp.role.ifBlank { "Operativo" },
        employeePhone = emp.phone,
        periodStartMillis = periodStartMillis,
        periodEndMillis = periodEndMillis,
        daysWorked = daysWorked,
        basePay = baseEarned,
        bonuses = emp.bonuses,
        deductions = totalDeductions,
        netPay = netPay,
        paymentStatus = PaymentStatus.PAID.name,
        paidAtMillis = paidAtMillis,
        year = year,
        weekOfYear = weekOfYear,
        notes = "Asistencia: $attSummary$advancesSummary".take(490)
    )
}

private fun extractAdvancePartsFromNotes(notes: String): Pair<String, List<String>> {
    val splitIdx = notes.indexOf(" | Adelantos:")
    if (splitIdx < 0) return notes to emptyList()
    val attPart = notes.substring(0, splitIdx).trim()
    val advRaw = notes.substring(splitIdx + " | Adelantos:".length).trim()
    val items = advRaw.split(";").map { it.trim() }.filter { it.isNotBlank() }
    return attPart to items
}

fun buildPayrollReceiptWhatsAppMessage(record: PayrollRecord): String {
    val dateFormat = SimpleDateFormat("d 'de' MMM yyyy", Locale("es", "MX"))
    val startStr = dateFormat.format(Date(record.periodStartMillis.takeIf { it > 0L } ?: System.currentTimeMillis()))
    val endStr = dateFormat.format(Date(record.periodEndMillis.takeIf { it > 0L } ?: System.currentTimeMillis()))
    val paidStr = dateFormat.format(Date(record.paidAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis()))
    val (attNote, advanceItems) = extractAdvancePartsFromNotes(record.notes)

    return buildString {
        appendLine("🧾 *RECIBO DE PAGO DE NÓMINA*")
        appendLine("━━━━━━━━━━━━━━━━━━━━")
        appendLine("👤 *Empleado:* ${record.employeeName}")
        appendLine("🏷️ *Puesto:* ${record.employeeRole}")
        appendLine("📅 *Periodo:* $startStr al $endStr (Sem ${record.weekOfYear})")
        appendLine("📆 *Días trabajados (Lun–Sáb):* ${record.daysWorked.toInt()} días")
        appendLine("━━━━━━━━━━━━━━━━━━━━")
        appendLine("💵 *Sueldo Base Devengado:* $${LedgerViewModel.formatAmount(record.basePay)}")
        if (record.bonuses > 0.0) {
            appendLine("➕ *Bonos / Extras:* +$${LedgerViewModel.formatAmount(record.bonuses)}")
        }
        if (advanceItems.isNotEmpty()) {
            appendLine("➖ *Adelantos de Nómina Descontados:*")
            advanceItems.forEach { item ->
                appendLine("   • $item")
            }
        }
        if (record.deductions > 0.0) {
            appendLine("➖ *Total Descuentos / Adelantos:* -$${LedgerViewModel.formatAmount(record.deductions)}")
        }
        appendLine("━━━━━━━━━━━━━━━━━━━━")
        appendLine("✅ *TOTAL NETO PAGADO: $${LedgerViewModel.formatAmount(record.netPay)}*")
        appendLine("📆 *Fecha de pago:* $paidStr")
        if (attNote.isNotBlank()) {
            appendLine("📝 *$attNote*")
        }
    }
}

fun sendWhatsAppPayrollText(context: Context, record: PayrollRecord, rawPhone: String) {
    val message = buildPayrollReceiptWhatsAppMessage(record)
    val cleanPhone = rawPhone.filter { it.isDigit() }
    try {
        if (cleanPhone.length >= 10) {
            val formattedPhone = if (cleanPhone.length == 10) "52$cleanPhone" else cleanPhone
            val encoded = URLEncoder.encode(message, "UTF-8")
            val uri = Uri.parse("https://wa.me/$formattedPhone?text=$encoded")
            val intent = Intent(Intent.ACTION_VIEW, uri)
            context.startActivity(intent)
        } else {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
                setPackage("com.whatsapp")
            }
            try {
                context.startActivity(sendIntent)
            } catch (_: Exception) {
                val chooser = Intent.createChooser(
                    Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, message)
                    },
                    "Enviar Recibo de Nómina por WhatsApp"
                )
                context.startActivity(chooser)
            }
        }
    } catch (e: Exception) {
        Toast.makeText(context, "No se pudo abrir WhatsApp: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
    }
}

fun renderPayrollReceiptBitmap(record: PayrollRecord): Bitmap {
    val (_, advanceItems) = extractAdvancePartsFromNotes(record.notes)
    val extraHeight = (advanceItems.size * 52).coerceAtMost(260)
    val width = 960
    val height = 1320 + extraHeight
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#0F172A")
    }
    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

    val cardRect = RectF(48f, 48f, width - 48f, height - 48f)
    val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#1E293B")
    }
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = android.graphics.Color.parseColor("#334155")
    }
    canvas.drawRoundRect(cardRect, 32f, 32f, cardPaint)
    canvas.drawRoundRect(cardRect, 32f, 32f, borderPaint)

    val bannerRect = RectF(48f, 48f, width - 48f, 240f)
    val bannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            bannerRect.left, bannerRect.top, bannerRect.right, bannerRect.bottom,
            intArrayOf(
                android.graphics.Color.parseColor("#065F46"),
                android.graphics.Color.parseColor("#047857")
            ),
            null,
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawRoundRect(bannerRect, 32f, 32f, bannerPaint)

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 40f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#D1FAE5")
        textSize = 24f
    }
    canvas.drawText("RECIBO DE PAGO DE NÓMINA", 92f, 130f, titlePaint)
    val dateFormat = SimpleDateFormat("d 'de' MMMM yyyy", Locale("es", "MX"))
    val paidDateStr = dateFormat.format(Date(record.paidAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis()))
    canvas.drawText("Comprobante Oficial • ${PaymentPlan.formatPayrollWeekTitle(record.year, record.weekOfYear)} • $paidDateStr", 92f, 182f, subPaint)

    val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#94A3B8")
        textSize = 24f
    }
    val smallItemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#FCA5A5")
        textSize = 22f
    }
    val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 28f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 30f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.RIGHT
    }

    var y = 320f
    fun drawRow(label: String, value: String, valueColorHex: String = "#FFFFFF") {
        canvas.drawText(label, 96f, y, labelPaint)
        monoPaint.color = android.graphics.Color.parseColor(valueColorHex)
        canvas.drawText(value, width - 96f, y, monoPaint)
        y += 64f
    }

    canvas.drawText("DATOS DEL EMPLEADO", 96f, y, subPaint)
    y += 50f
    drawRow("Nombre:", record.employeeName)
    drawRow("Puesto / Rol:", record.employeeRole)
    val startMs = record.periodStartMillis.takeIf { it > 0L } ?: record.paidAtMillis
    val endMs = record.periodEndMillis.takeIf { it > 0L } ?: record.paidAtMillis
    val periodStr = "${dateFormat.format(Date(startMs))} - ${dateFormat.format(Date(endMs))}"
    drawRow("Periodo:", periodStr)
    drawRow("Días Trabajados (Lun-Sáb):", "${record.daysWorked.toInt()} días")

    y += 20f
    val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#334155")
        strokeWidth = 2f
    }
    canvas.drawLine(96f, y, width - 96f, y, divPaint)
    y += 52f

    canvas.drawText("DESGLOSE DE PERCEPCIONES Y ADELANTOS", 96f, y, subPaint)
    y += 52f
    drawRow("Sueldo Base Devengado:", "$${LedgerViewModel.formatAmount(record.basePay)}", "#F8FAFC")
    drawRow("Bonos / Comisiones:", "+$${LedgerViewModel.formatAmount(record.bonuses)}", "#34D399")
    drawRow("Adelantos y Descuentos:", "-$${LedgerViewModel.formatAmount(record.deductions)}", "#F87171")

    if (advanceItems.isNotEmpty()) {
        advanceItems.take(5).forEach { advLine ->
            canvas.drawText("• Adelanto: ${advLine.take(58)}", 112f, y, smallItemPaint)
            y += 46f
        }
    }

    y += 24f
    val totalRect = RectF(88f, y, width - 88f, y + 136f)
    val totalBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#064E3B")
    }
    canvas.drawRoundRect(totalRect, 24f, 24f, totalBg)
    canvas.drawText("NETO PAGADO", 124f, y + 82f, valPaint)
    monoPaint.textSize = 44f
    monoPaint.color = android.graphics.Color.parseColor("#34D399")
    canvas.drawText("$${LedgerViewModel.formatAmount(record.netPay)}", width - 124f, y + 86f, monoPaint)

    return bitmap
}

fun sharePayrollReceiptImageViaWhatsApp(
    context: Context,
    record: PayrollRecord,
    bitmap: Bitmap,
    rawPhone: String = record.employeePhone
) {
    try {
        val dir = File(context.cacheDir, "shared_reports").apply { mkdirs() }
        val safeName = record.employeeName.replace(Regex("[^a-zA-Z0-9]"), "_")
        val file = File(dir, "Recibo_Nomina_${safeName}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val jid = com.example.ui.components.formatPhoneToWhatsAppJid(
            rawPhone.ifBlank { record.employeePhone }
        )

        fun buildWhatsAppImageIntent(pkg: String?): Intent {
            return Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = android.content.ClipData.newRawUri("", uri)
                if (jid != null) {
                    putExtra("jid", jid)
                }
                if (pkg != null) {
                    setPackage(pkg)
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }

        try {
            context.startActivity(buildWhatsAppImageIntent("com.whatsapp"))
        } catch (_: Exception) {
            try {
                context.startActivity(buildWhatsAppImageIntent("com.whatsapp.w4b"))
            } catch (_: Exception) {
                context.startActivity(
                    Intent.createChooser(
                        buildWhatsAppImageIntent(null),
                        "Enviar Recibo a ${record.employeeName}"
                    )
                )
            }
        }
    } catch (e: Exception) {
        Toast.makeText(context, "Error al compartir recibo: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun PayrollReceiptPreviewModal(
    record: PayrollRecord,
    employeePhone: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val bitmap = remember(record) { renderPayrollReceiptBitmap(record) }
    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    val resolvedPhone = employeePhone.ifBlank { record.employeePhone }

    SafeModalDialog(
        onDismissRequest = onDismiss,
        maxWidth = 560.dp
    ) { maxAvailableHeight ->
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxAvailableHeight)
                .testTag("payroll_receipt_preview_modal"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Recibo de Nómina",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${record.employeeName} • ${PaymentPlan.formatPayrollWeekTitle(record.year, record.weekOfYear)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar")
                    }
                }

                Image(
                    bitmap = imageBitmap,
                    contentDescription = "Recibo de nómina de ${record.employeeName}",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            sendWhatsAppPayrollText(context, record, resolvedPhone)
                        },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Texto",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = {
                            sharePayrollReceiptImageViaWhatsApp(
                                context = context,
                                record = record,
                                bitmap = bitmap,
                                rawPhone = resolvedPhone
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF16A34A),
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("share_payroll_receipt_image_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Imagen",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
