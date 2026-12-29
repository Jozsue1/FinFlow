package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.EmployeeRecord
import com.example.data.model.LedgerTransaction
import com.example.data.model.PaymentPlan
import com.example.data.model.PaymentStatus
import com.example.data.model.PayrollRecord
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.viewmodel.LedgerDashboardData
import com.example.ui.viewmodel.LedgerViewModel.Companion.formatAmount
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class ProjectionStatus {
    ALREADY_POSITIVE,
    PROJECTED_POSITIVE,
    BEYOND_HORIZON,
    NEGATIVE_PACE,
    INSUFFICIENT_DATA
}

@Immutable
data class CashFlowProjectionPoint(
    val weekOffset: Int,
    val shortLabel: String,
    val dateLabel: String,
    val dateMillis: Long,
    val workingDaysInWeek: Int,
    val projectedIncome: Double,
    val projectedOperatingExpense: Double,
    val projectedPayroll: Double,
    val scheduledPlansDueThisWeek: Double,
    val weeklyNetMargin: Double,
    val cumulativeNetBalance: Double,
    val remainingPendingObligations: Double
)

@Immutable
data class CashFlowBreakevenProjection(
    val status: ProjectionStatus,
    val horizonWeeks: Int,
    val avgWeeklyIncome: Double,
    val avgWeeklyOperatingExpense: Double,
    val avgWeeklyPayroll: Double,
    val avgWeeklyNetMargin: Double,
    val availableCashNow: Double,
    val totalPendingPlansBalance: Double,
    val totalPendingExpenses: Double,
    val totalPendingPayroll: Double,
    val totalPendingObligations: Double,
    val startingNetPosition: Double,
    val breakevenWeekIndex: Int?,
    val breakevenDateMillis: Long?,
    val estimatedTotalWeeksToPositive: Int?,
    val analyzedWeeksCount: Int,
    val points: List<CashFlowProjectionPoint>
)

object CashFlowBreakevenEngine {

    private const val DAY_MILLIS = 86_400_000L
    private const val WEEK_MILLIS = 7L * DAY_MILLIS

    private fun isPayrollExpense(tx: LedgerTransaction): Boolean {
        val cat = tx.category.lowercase(Locale("es", "MX"))
        val desc = "${tx.reason} ${tx.details}".lowercase(Locale("es", "MX"))
        return cat.contains("nómina") || cat.contains("nomina") ||
            cat.contains("sueldo") || desc.contains("nómina") || desc.contains("nomina")
    }

    private fun isPaymentPlanLinkedExpense(tx: LedgerTransaction): Boolean {
        val cat = tx.category.lowercase(Locale("es", "MX"))
        val desc = "${tx.reason} ${tx.details}".lowercase(Locale("es", "MX"))
        return cat.contains("plan de pago") || desc.startsWith("plan de pago") ||
            desc.contains("liquidación de plan") || desc.contains("liquidacion de plan")
    }

    private fun startOfDayMillis(millis: Long): Long {
        val cal = Calendar.getInstance(Locale("es", "MX")).apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    private fun countWorkingDaysInRange(
        startMillis: Long,
        daysCount: Int,
        nonWorkingDateKeys: Set<String>
    ): Int {
        var working = 0
        for (i in 0 until daysCount) {
            val key = PaymentPlan.dateKeyForMillis(startMillis + i * DAY_MILLIS)
            if (!nonWorkingDateKeys.contains(key)) {
                working++
            }
        }
        return working
    }

    fun compute(
        data: LedgerDashboardData,
        payrollRecords: List<PayrollRecord>,
        employees: List<EmployeeRecord> = emptyList(),
        horizonWeeks: Int = 12,
        nowMillis: Long = System.currentTimeMillis()
    ): CashFlowBreakevenProjection {
        val todayStart = startOfDayMillis(nowMillis)
        val lookbackWeeks = 8
        val lookbackStart = todayStart - (lookbackWeeks * WEEK_MILLIS)

        // 1. Analyze historical weekly income (last 8 weeks, fallback to all incomes if older)
        val recentIncomes = data.incomeTransactions.filter { it.dateMillis in lookbackStart..(todayStart + DAY_MILLIS) }
        val incomePool = if (recentIncomes.isNotEmpty()) recentIncomes else data.incomeTransactions

        val incomeByWeek = incomePool.groupBy { tx ->
            LedgerTransaction.computeYearAndWeek(tx.dateMillis)
        }
        val activeIncomeWeeks = incomeByWeek.size.coerceAtLeast(1)
        val avgWeeklyIncome = if (incomePool.isEmpty()) {
            0.0
        } else {
            val sortedWeeks = incomeByWeek.entries
                .sortedBy { it.key.first * 100L + it.key.second }
                .takeLast(8)
            // Slightly weight recent weeks higher (linear recency weights 1..n)
            var weightedSum = 0.0
            var weightTotal = 0.0
            sortedWeeks.forEachIndexed { idx, entry ->
                val w = (idx + 1).toDouble()
                weightedSum += entry.value.sumOf { it.amount } * w
                weightTotal += w
            }
            if (weightTotal > 0.0) weightedSum / weightTotal else 0.0
        }

        // 2. Analyze historical weekly operating expenses (excluding payroll & plan settlement duplicates)
        val operatingExpensesAll = data.expenseTransactions.filter { tx ->
            !isPayrollExpense(tx) && !isPaymentPlanLinkedExpense(tx)
        }
        val recentOpEx = operatingExpensesAll.filter { it.dateMillis in lookbackStart..(todayStart + DAY_MILLIS) }
        val opExPool = if (recentOpEx.isNotEmpty()) recentOpEx else operatingExpensesAll
        val opExByWeek = opExPool.groupBy { tx ->
            LedgerTransaction.computeYearAndWeek(tx.dateMillis)
        }
        val avgWeeklyOpEx = if (opExPool.isEmpty()) {
            0.0
        } else {
            val sortedWeeks = opExByWeek.entries
                .sortedBy { it.key.first * 100L + it.key.second }
                .takeLast(8)
            var weightedSum = 0.0
            var weightTotal = 0.0
            sortedWeeks.forEachIndexed { idx, entry ->
                val w = (idx + 1).toDouble()
                weightedSum += entry.value.sumOf { it.amount } * w
                weightTotal += w
            }
            if (weightTotal > 0.0) weightedSum / weightTotal else 0.0
        }

        // 3. Analyze weekly payroll run-rate from PayrollRecords (fallback to active EmployeeRecord salaries)
        val normalizedPayroll = payrollRecords.map { it.normalized() }
        val recentPayroll = normalizedPayroll.filter { rec ->
            val refMillis = rec.paidAtMillis.takeIf { it > 0L } ?: rec.periodEndMillis
            refMillis == 0L || refMillis >= lookbackStart
        }
        val payrollPool = if (recentPayroll.isNotEmpty()) recentPayroll else normalizedPayroll
        val payrollByWeek = payrollPool.groupBy { it.year to it.weekOfYear }
        val avgWeeklyPayrollFromRecords = if (payrollByWeek.isNotEmpty()) {
            val sortedWeeks = payrollByWeek.entries
                .sortedBy { it.key.first * 100L + it.key.second }
                .takeLast(6)
            sortedWeeks.sumOf { entry -> entry.value.sumOf { it.netAmount } } / sortedWeeks.size.toDouble()
        } else {
            0.0
        }

        val estimatedWeeklyFromEmployees = employees
            .filter { it.isActive }
            .sumOf { emp ->
                when {
                    emp.baseSalary > 0.0 -> emp.baseSalary
                    emp.dailySalary > 0.0 -> emp.dailySalary * 6.0
                    else -> 0.0
                }
            }

        // Also check expense transactions tagged as payroll if no dedicated payroll records exist
        val payrollExpensesFallback = if (avgWeeklyPayrollFromRecords <= 0.0 && estimatedWeeklyFromEmployees <= 0.0) {
            val pEx = data.expenseTransactions.filter { isPayrollExpense(it) }
            val byW = pEx.groupBy { LedgerTransaction.computeYearAndWeek(it.dateMillis) }
            if (byW.isNotEmpty()) {
                val recentW = byW.entries
                    .sortedBy { it.key.first * 100L + it.key.second }
                    .takeLast(6)
                recentW.sumOf { entry -> entry.value.sumOf { it.amount } } / recentW.size.toDouble()
            } else 0.0
        } else 0.0

        val avgWeeklyPayroll = when {
            avgWeeklyPayrollFromRecords > 0.0 -> avgWeeklyPayrollFromRecords
            estimatedWeeklyFromEmployees > 0.0 -> estimatedWeeklyFromEmployees
            else -> payrollExpensesFallback
        }

        // 4. Calculate current pending obligations & available liquidity
        val activeUnpaidPlans = data.paymentPlans.filter { !it.isMarkedAsPaid }
        // Remaining unpaid outflow still to deliver to creditors = remainingAmount + enCajaAmount
        // Wait: enCajaAmount is ALREADY counted inside totalAvailableAcrossAccounts,
        // so subtracting (remainingAmount + enCajaAmount) from totalAvailableAcrossAccounts accurately reflects
        // net free cash minus unfunded plan debt without double-counting reserved cash!
        val totalUnfundedPlans = activeUnpaidPlans.sumOf { it.remainingAmount.coerceAtLeast(0.0) }
        val totalReservedInPlans = activeUnpaidPlans.sumOf { it.enCajaAmount.coerceAtLeast(0.0) }
        val totalPlansOwedToCreditors = totalUnfundedPlans + totalReservedInPlans

        val pendingExpenses = data.expenseTransactions
            .filter { it.paymentStatus == PaymentStatus.PENDING.name && !isPaymentPlanLinkedExpense(it) }
            .sumOf { it.amount.coerceAtLeast(0.0) }

        val pendingPayroll = normalizedPayroll
            .filter { it.paymentStatus == PaymentStatus.PENDING.name }
            .sumOf { it.netAmount.coerceAtLeast(0.0) }

        val availableCashNow = data.cashAccountsSummary.totalAvailableAcrossAccounts.coerceAtLeast(0.0)
        // Net obligations not yet covered by existing cash/reserved funds:
        val totalPendingObligations = totalPlansOwedToCreditors + pendingExpenses + pendingPayroll
        val startingNetPosition = availableCashNow - totalPendingObligations

        val analyzedWeeksCount = maxOf(activeIncomeWeeks, opExByWeek.size, payrollByWeek.size)
        val avgWeeklyNetMargin = avgWeeklyIncome - avgWeeklyOpEx - avgWeeklyPayroll

        // Map upcoming due amounts of unpaid payment plans by week offset for rich per-week tooltip inspection
        val dueByWeekOffset = IntArray(horizonWeeks + 1)
        val dueAmountsByWeekOffset = DoubleArray(horizonWeeks + 1)
        activeUnpaidPlans.forEach { planUi ->
            val unpaidOutflow = (planUi.remainingAmount + planUi.enCajaAmount).coerceAtLeast(0.0)
            if (unpaidOutflow <= 0.0) return@forEach
            val daysDiff = ((startOfDayMillis(planUi.plan.dueDateMillis) - todayStart) / DAY_MILLIS).toInt()
            val bucket = when {
                daysDiff <= 0 -> 0
                else -> ((daysDiff - 1) / 7 + 1).coerceIn(1, horizonWeeks)
            }
            if (bucket in 0..horizonWeeks) {
                dueByWeekOffset[bucket]++
                dueAmountsByWeekOffset[bucket] += unpaidOutflow
            }
        }

        val dateFmt = SimpleDateFormat("d MMM", Locale("es", "MX"))
        val points = mutableListOf<CashFlowProjectionPoint>()

        // Week 0 = Today's starting net position
        points.add(
            CashFlowProjectionPoint(
                weekOffset = 0,
                shortLabel = "Hoy",
                dateLabel = "Hoy (${dateFmt.format(Date(todayStart))})",
                dateMillis = todayStart,
                workingDaysInWeek = countWorkingDaysInRange(todayStart, 7, data.nonWorkingDateKeys),
                projectedIncome = 0.0,
                projectedOperatingExpense = 0.0,
                projectedPayroll = 0.0,
                scheduledPlansDueThisWeek = dueAmountsByWeekOffset[0],
                weeklyNetMargin = 0.0,
                cumulativeNetBalance = startingNetPosition,
                remainingPendingObligations = (-startingNetPosition).coerceAtLeast(0.0)
            )
        )

        var runningBalance = startingNetPosition
        var breakevenWeekIndex: Int? = if (startingNetPosition >= 0.0) 0 else null
        var breakevenDateMillis: Long? = if (startingNetPosition >= 0.0) todayStart else null

        val avgDailyIncome = avgWeeklyIncome / 7.0

        for (w in 1..horizonWeeks) {
            val weekStart = todayStart + (w - 1) * WEEK_MILLIS
            val weekEnd = todayStart + w * WEEK_MILLIS
            val workingDays = countWorkingDaysInRange(weekStart, 7, data.nonWorkingDateKeys)
            val weekIncome = avgDailyIncome * workingDays
            val weekOpEx = avgWeeklyOpEx
            val weekPayroll = avgWeeklyPayroll
            val weekNet = weekIncome - weekOpEx - weekPayroll

            val prevBalance = runningBalance
            runningBalance += weekNet

            if (breakevenWeekIndex == null && prevBalance < 0.0 && runningBalance >= 0.0) {
                breakevenWeekIndex = w
                val fraction = if (weekNet > 0.001) {
                    ((-prevBalance) / weekNet).coerceIn(0.0, 1.0)
                } else 1.0
                breakevenDateMillis = weekStart + (fraction * WEEK_MILLIS).toLong()
            }

            points.add(
                CashFlowProjectionPoint(
                    weekOffset = w,
                    shortLabel = "S+$w",
                    dateLabel = "Sem +$w • ${dateFmt.format(Date(weekEnd))}",
                    dateMillis = weekEnd,
                    workingDaysInWeek = workingDays,
                    projectedIncome = weekIncome,
                    projectedOperatingExpense = weekOpEx,
                    projectedPayroll = weekPayroll,
                    scheduledPlansDueThisWeek = dueAmountsByWeekOffset[w],
                    weeklyNetMargin = weekNet,
                    cumulativeNetBalance = runningBalance,
                    remainingPendingObligations = (-runningBalance).coerceAtLeast(0.0)
                )
            )
        }

        val hasAnyData = incomePool.isNotEmpty() || opExPool.isNotEmpty() ||
            payrollPool.isNotEmpty() || activeUnpaidPlans.isNotEmpty()

        val estimatedTotalWeeks = when {
            startingNetPosition >= 0.0 -> 0
            avgWeeklyNetMargin > 1.0 -> ceil((-startingNetPosition) / avgWeeklyNetMargin).toInt().coerceAtLeast(1)
            else -> null
        }

        // If breakeven is beyond current horizon but pace is positive, still estimate target date
        val resolvedBreakevenDateMillis = breakevenDateMillis ?: if (estimatedTotalWeeks != null && estimatedTotalWeeks > 0) {
            todayStart + (estimatedTotalWeeks * WEEK_MILLIS)
        } else null

        val status = when {
            !hasAnyData -> ProjectionStatus.INSUFFICIENT_DATA
            startingNetPosition >= 0.0 && avgWeeklyNetMargin >= 0.0 -> ProjectionStatus.ALREADY_POSITIVE
            breakevenWeekIndex != null -> ProjectionStatus.PROJECTED_POSITIVE
            avgWeeklyNetMargin > 1.0 -> ProjectionStatus.BEYOND_HORIZON
            else -> ProjectionStatus.NEGATIVE_PACE
        }

        return CashFlowBreakevenProjection(
            status = status,
            horizonWeeks = horizonWeeks,
            avgWeeklyIncome = avgWeeklyIncome,
            avgWeeklyOperatingExpense = avgWeeklyOpEx,
            avgWeeklyPayroll = avgWeeklyPayroll,
            avgWeeklyNetMargin = avgWeeklyNetMargin,
            availableCashNow = availableCashNow,
            totalPendingPlansBalance = totalUnfundedPlans,
            totalPendingExpenses = pendingExpenses,
            totalPendingPayroll = pendingPayroll,
            totalPendingObligations = totalPendingObligations,
            startingNetPosition = startingNetPosition,
            breakevenWeekIndex = breakevenWeekIndex,
            breakevenDateMillis = resolvedBreakevenDateMillis,
            estimatedTotalWeeksToPositive = estimatedTotalWeeks,
            analyzedWeeksCount = analyzedWeeksCount,
            points = points
        )
    }
}

@Composable
fun CashFlowBreakevenProjectionCard(
    data: LedgerDashboardData,
    payrollRecords: List<PayrollRecord>,
    employees: List<EmployeeRecord> = emptyList(),
    modifier: Modifier = Modifier
) {
    var horizonWeeks by rememberSaveable { mutableIntStateOf(12) }

    val projection = remember(data, payrollRecords, employees, horizonWeeks) {
        CashFlowBreakevenEngine.compute(
            data = data,
            payrollRecords = payrollRecords,
            employees = employees,
            horizonWeeks = horizonWeeks
        )
    }

    val defaultSelectedIdx = remember(projection) {
        projection.breakevenWeekIndex
            ?.coerceIn(0, (projection.points.size - 1).coerceAtLeast(0))
            ?: (projection.points.size - 1).coerceAtLeast(0)
    }
    var selectedIndex by remember(projection.horizonWeeks, projection.breakevenWeekIndex) {
        mutableIntStateOf(defaultSelectedIdx)
    }
    val safeIndex = selectedIndex.coerceIn(0, (projection.points.size - 1).coerceAtLeast(0))
    val activePoint = projection.points.getOrNull(safeIndex)

    val positiveColor = Color(0xFF10B981)
    val negativeColor = Color(0xFFEF4444)
    val warningColor = Color(0xFFF59E0B)
    val neutralBlue = Color(0xFF3B82F6)
    val indigoColor = Color(0xFF6366F1)

    val statusAccent = when (projection.status) {
        ProjectionStatus.ALREADY_POSITIVE, ProjectionStatus.PROJECTED_POSITIVE -> positiveColor
        ProjectionStatus.BEYOND_HORIZON -> warningColor
        ProjectionStatus.NEGATIVE_PACE -> negativeColor
        ProjectionStatus.INSUFFICIENT_DATA -> neutralBlue
    }

    val dateFormatter = remember { SimpleDateFormat("d MMM yyyy", Locale("es", "MX")) }
    val shortDateFormatter = remember { SimpleDateFormat("d MMM", Locale("es", "MX")) }

    val headlineStatus = when (projection.status) {
        ProjectionStatus.ALREADY_POSITIVE -> "Flujo positivo alcanzado"
        ProjectionStatus.PROJECTED_POSITIVE -> {
            val weeks = projection.breakevenWeekIndex ?: 1
            val dateTxt = projection.breakevenDateMillis?.let { shortDateFormatter.format(Date(it)) } ?: ""
            if (weeks == 1) "Flujo positivo en 1 sem • $dateTxt" else "Flujo positivo en $weeks sem • $dateTxt"
        }
        ProjectionStatus.BEYOND_HORIZON -> {
            val est = projection.estimatedTotalWeeksToPositive ?: (horizonWeeks + 1)
            val dateTxt = projection.breakevenDateMillis?.let { shortDateFormatter.format(Date(it)) } ?: ""
            "Equilibrio estimado en ~$est sem ($dateTxt)"
        }
        ProjectionStatus.NEGATIVE_PACE -> "Ritmo actual negativo"
        ProjectionStatus.INSUFFICIENT_DATA -> "Registra movimientos para proyectar"
    }

    val subtitleExplanation = when (projection.status) {
        ProjectionStatus.ALREADY_POSITIVE ->
            "Tu liquidez disponible ($${formatAmount(projection.availableCashNow)}) cubre tus compromisos pendientes y mantienes un excedente semanal de +$${formatAmount(projection.avgWeeklyNetMargin)}."
        ProjectionStatus.PROJECTED_POSITIVE -> {
            val dateStr = projection.breakevenDateMillis?.let { dateFormatter.format(Date(it)) } ?: "próximamente"
            "Al ritmo actual (+$${formatAmount(projection.avgWeeklyNetMargin)}/sem tras gastos y nómina), cubrirás tus pagos pendientes alrededor del $dateStr."
        }
        ProjectionStatus.BEYOND_HORIZON -> {
            val est = projection.estimatedTotalWeeksToPositive ?: (horizonWeeks + 1)
            "Tu margen semanal es positivo (+$${formatAmount(projection.avgWeeklyNetMargin)}/sem); cambia el horizonte a 24 sem para ver el cruce en ~$est semanas."
        }
        ProjectionStatus.NEGATIVE_PACE -> {
            val gap = abs(projection.avgWeeklyNetMargin)
            "Tus gastos y nómina superan tus ingresos promedio por $${formatAmount(gap)}/sem. Necesitas aumentar ingresos o reducir egresos para cubrir pendientes."
        }
        ProjectionStatus.INSUFFICIENT_DATA ->
            "Agrega ingresos, gastos, nómina o planes de pago para calcular tu punto de equilibrio."
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("cashflow_breakeven_projection_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, statusAccent.copy(alpha = 0.35f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header row + Horizon selector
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
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(statusAccent.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoGraph,
                            contentDescription = null,
                            tint = statusAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Proyección de Flujo Positivo",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Ingresos, gastos, nómina y planes",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Horizon selector chips (48.dp touch target) + Milestone pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = statusAccent.copy(alpha = 0.13f),
                    border = BorderStroke(1.dp, statusAccent.copy(alpha = 0.35f)),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = when (projection.status) {
                                ProjectionStatus.ALREADY_POSITIVE -> Icons.Default.CheckCircle
                                ProjectionStatus.PROJECTED_POSITIVE, ProjectionStatus.BEYOND_HORIZON -> Icons.Default.EventAvailable
                                ProjectionStatus.NEGATIVE_PACE -> Icons.Default.WarningAmber
                                ProjectionStatus.INSUFFICIENT_DATA -> Icons.Default.AutoGraph
                            },
                            contentDescription = null,
                            tint = statusAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = headlineStatus,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = statusAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                ) {
                    Row(
                        modifier = Modifier.padding(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(8, 12, 24).forEach { weeksOpt ->
                            val isSel = horizonWeeks == weeksOpt
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSel) MaterialTheme.colorScheme.primary else Color.Transparent)
                                    .clickable { horizonWeeks = weeksOpt }
                                    .padding(horizontal = 8.dp)
                                    .testTag("projection_horizon_${weeksOpt}w"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${weeksOpt}S",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSel) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Interactive Selected Week Readout Strip
            if (activePoint != null && projection.status != ProjectionStatus.INSUFFICIENT_DATA) {
                val isBalancePos = activePoint.cumulativeNetBalance >= 0.0
                val balColor = if (isBalancePos) positiveColor else negativeColor
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                    border = BorderStroke(1.dp, balColor.copy(alpha = 0.30f)),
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
                                text = activePoint.dateLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (activePoint.remainingPendingObligations > 0.01) {
                                    "Falta cubrir: $${formatAmount(activePoint.remainingPendingObligations)}"
                                } else {
                                    "Pendientes cubiertos • Excedente libre"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "FLUJO NETO",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${if (isBalancePos) "+" else "-"}$${formatAmount(abs(activePoint.cumulativeNetBalance))}",
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.ExtraBold,
                                color = balColor
                            )
                        }
                    }
                }
            }

            // Animated Canvas Chart
            if (projection.points.size >= 2 && projection.status != ProjectionStatus.INSUFFICIENT_DATA) {
                CashFlowBreakevenCanvasChart(
                    points = projection.points,
                    breakevenIndex = projection.breakevenWeekIndex,
                    selectedIndex = safeIndex,
                    onSelectIndex = { idx -> selectedIndex = idx },
                    positiveColor = positiveColor,
                    negativeColor = negativeColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .testTag("cashflow_breakeven_chart_canvas")
                )

                // Compact X-axis labels
                val labelIndices = remember(projection.points.size) {
                    val last = projection.points.lastIndex
                    val mid1 = (last / 3).coerceIn(1, last)
                    val mid2 = ((last * 2) / 3).coerceIn(1, last)
                    listOf(0, mid1, mid2, last).distinct()
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    labelIndices.forEach { idx ->
                        val pt = projection.points[idx]
                        val isBreakeven = projection.breakevenWeekIndex == idx
                        Text(
                            text = pt.shortLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = if (isBreakeven || idx == safeIndex) FontWeight.ExtraBold else FontWeight.Medium,
                            color = when {
                                isBreakeven -> positiveColor
                                idx == safeIndex -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }

            // Human-readable explanation strip
            Text(
                text = subtitleExplanation,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 18.sp
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // 4 Financial Driver Mini-Cards (2x2 Grid)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ProjectionDriverTile(
                    label = "Ingresos / sem",
                    amount = "+$${formatAmount(projection.avgWeeklyIncome)}",
                    icon = Icons.Default.TrendingUp,
                    accent = positiveColor,
                    modifier = Modifier.weight(1f)
                )
                ProjectionDriverTile(
                    label = "Gastos / sem",
                    amount = "-$${formatAmount(projection.avgWeeklyOperatingExpense)}",
                    icon = Icons.Default.ReceiptLong,
                    accent = negativeColor,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ProjectionDriverTile(
                    label = "Nómina / sem",
                    amount = "-$${formatAmount(projection.avgWeeklyPayroll)}",
                    icon = Icons.Default.Groups,
                    accent = warningColor,
                    modifier = Modifier.weight(1f)
                )
                ProjectionDriverTile(
                    label = "Por cubrir hoy",
                    amount = "$${formatAmount((-projection.startingNetPosition).coerceAtLeast(0.0))}",
                    icon = Icons.Default.AccountBalanceWallet,
                    accent = indigoColor,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ProjectionDriverTile(
    label: String,
    amount: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.24f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = amount,
                    style = MaterialTheme.typography.labelLarge,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CashFlowBreakevenCanvasChart(
    points: List<CashFlowProjectionPoint>,
    breakevenIndex: Int?,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    positiveColor: Color,
    negativeColor: Color,
    modifier: Modifier = Modifier
) {
    val revealProgress = remember(points.size, points.lastOrNull()?.cumulativeNetBalance) { Animatable(0f) }
    LaunchedEffect(points.size, points.lastOrNull()?.cumulativeNetBalance) {
        revealProgress.snapTo(0f)
        revealProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing)
        )
    }

    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val zeroLineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
    val surfaceColor = MaterialTheme.colorScheme.surface
    val selectionColor = MaterialTheme.colorScheme.primary

    val values = remember(points) { points.map { it.cumulativeNetBalance } }
    val rawMin = remember(values) { min(0.0, values.minOrNull() ?: 0.0) }
    val rawMax = remember(values) { max(0.0, values.maxOrNull() ?: 0.0) }
    val span = (rawMax - rawMin).coerceAtLeast(100.0)
    val paddedMin = rawMin - span * 0.12
    val paddedMax = rawMax + span * 0.14
    val totalRange = (paddedMax - paddedMin).coerceAtLeast(1.0)

    Box(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .pointerInput(points.size) {
                    detectTapGestures { offset ->
                        if (points.size > 1 && size.width > 0) {
                            val padH = 12.dp.toPx()
                            val usableW = (size.width - padH * 2f).coerceAtLeast(1f)
                            val frac = ((offset.x - padH) / usableW).coerceIn(0f, 1f)
                            val idx = (frac * (points.size - 1)).roundToInt().coerceIn(0, points.lastIndex)
                            onSelectIndex(idx)
                        }
                    }
                }
                .pointerInput(points.size) {
                    detectHorizontalDragGestures { change, _ ->
                        if (points.size > 1 && size.width > 0) {
                            val padH = 12.dp.toPx()
                            val usableW = (size.width - padH * 2f).coerceAtLeast(1f)
                            val frac = ((change.position.x - padH) / usableW).coerceIn(0f, 1f)
                            val idx = (frac * (points.size - 1)).roundToInt().coerceIn(0, points.lastIndex)
                            onSelectIndex(idx)
                        }
                    }
                }
        ) {
            val padH = 12.dp.toPx()
            val padTop = 16.dp.toPx()
            val padBottom = 16.dp.toPx()
            val chartW = (size.width - padH * 2f).coerceAtLeast(1f)
            val chartH = (size.height - padTop - padBottom).coerceAtLeast(1f)

            fun xFor(index: Int): Float {
                val frac = if (points.size > 1) index.toFloat() / (points.size - 1).toFloat() else 0f
                return padH + frac * chartW
            }

            fun yFor(value: Double): Float {
                val norm = ((value - paddedMin) / totalRange).toFloat().coerceIn(0f, 1f)
                return padTop + chartH * (1f - norm)
            }

            val zeroY = yFor(0.0)

            // Subtle horizontal grid lines
            for (g in 0..3) {
                val y = padTop + chartH * (g / 3f)
                drawLine(
                    color = gridColor,
                    start = Offset(padH, y),
                    end = Offset(size.width - padH, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            // Crisp dashed $0 Breakeven line
            drawLine(
                color = zeroLineColor,
                start = Offset(padH, zeroY),
                end = Offset(size.width - padH, zeroY),
                strokeWidth = 1.4.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            )

            // Build smooth curve path
            val coords = points.mapIndexed { i, pt ->
                Offset(xFor(i), yFor(pt.cumulativeNetBalance))
            }

            val linePath = Path().apply {
                coords.forEachIndexed { idx, pt ->
                    if (idx == 0) {
                        moveTo(pt.x, pt.y)
                    } else {
                        val prev = coords[idx - 1]
                        val ctrlX = (prev.x + pt.x) / 2f
                        cubicTo(ctrlX, prev.y, ctrlX, pt.y, pt.x, pt.y)
                    }
                }
            }

            val areaPath = Path().apply {
                addPath(linePath)
                lineTo(coords.last().x, zeroY)
                lineTo(coords.first().x, zeroY)
                close()
            }

            val revealRight = padH + chartW * revealProgress.value

            // Draw positive shaded region (above zeroY) & negative shaded region (below zeroY)
            clipRect(left = padH, top = 0f, right = revealRight, bottom = zeroY) {
                drawPath(
                    path = areaPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            positiveColor.copy(alpha = 0.34f),
                            positiveColor.copy(alpha = 0.04f)
                        ),
                        startY = padTop,
                        endY = zeroY
                    )
                )
                drawPath(
                    path = linePath,
                    color = positiveColor,
                    style = Stroke(
                        width = 3.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }

            clipRect(left = padH, top = zeroY, right = revealRight, bottom = size.height) {
                drawPath(
                    path = areaPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            negativeColor.copy(alpha = 0.06f),
                            negativeColor.copy(alpha = 0.34f)
                        ),
                        startY = zeroY,
                        endY = size.height - padBottom
                    )
                )
                drawPath(
                    path = linePath,
                    color = negativeColor,
                    style = Stroke(
                        width = 3.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }

            // Highlight breakeven milestone pin
            if (breakevenIndex != null && breakevenIndex in coords.indices && revealProgress.value > 0.65f) {
                val bPt = coords[breakevenIndex]
                drawLine(
                    color = positiveColor.copy(alpha = 0.55f),
                    start = Offset(bPt.x, padTop),
                    end = Offset(bPt.x, size.height - padBottom),
                    strokeWidth = 1.3.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                )
                drawCircle(
                    color = positiveColor.copy(alpha = 0.25f),
                    radius = 11.dp.toPx(),
                    center = bPt
                )
                drawCircle(
                    color = surfaceColor,
                    radius = 6.dp.toPx(),
                    center = bPt
                )
                drawCircle(
                    color = positiveColor,
                    radius = 4.2.dp.toPx(),
                    center = bPt
                )
            }

            // Selected week vertical indicator + dot
            if (selectedIndex in coords.indices) {
                val sPt = coords[selectedIndex]
                val sColor = if (points[selectedIndex].cumulativeNetBalance >= 0.0) positiveColor else negativeColor
                drawLine(
                    color = selectionColor.copy(alpha = 0.40f),
                    start = Offset(sPt.x, padTop),
                    end = Offset(sPt.x, size.height - padBottom),
                    strokeWidth = 1.5.dp.toPx()
                )
                drawCircle(
                    color = sColor.copy(alpha = 0.25f),
                    radius = 9.dp.toPx(),
                    center = sPt
                )
                drawCircle(
                    color = surfaceColor,
                    radius = 5.5.dp.toPx(),
                    center = sPt
                )
                drawCircle(
                    color = sColor,
                    radius = 3.8.dp.toPx(),
                    center = sPt
                )
            }
        }

        // Subtle "$0 Equilibrio" tag anchored neatly on the left
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 6.dp, top = 2.dp)
        ) {
            Text(
                text = "Línea punteada = $0 equilibrio",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}
