package com.example.ui.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.model.CategoryType
import com.example.data.model.ContributionStatus
import com.example.data.model.LedgerTransaction
import com.example.data.model.PaymentContribution
import com.example.data.model.PaymentPlan
import com.example.data.model.PaymentStatus
import com.example.data.model.PayrollRecord
import com.example.ui.viewmodel.FinancialAccountUiModel
import com.example.ui.viewmodel.LedgerViewModel
import com.example.ui.viewmodel.PaymentPlanUiModel
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Generates a professional multi-page accounting PDF report (US Letter) containing:
 *  I. Estado de Resultados (P&L / Income Statement)
 *  II. Balance General (Estado de Situación Financiera: Activo = Pasivo + Capital Contable)
 *  III. Estado de Flujo de Efectivo e Indicadores Financieros Clave
 *  Anexos Contables: Resumen por Categoría, Saldos de Cuentas, Auxiliar de Ingresos,
 *  Auxiliar de Egresos, Planes de Pago, Aportaciones y Nómina.
 */
object MonthlyReportPdfGenerator {

    private const val PAGE_WIDTH = 612
    private const val PAGE_HEIGHT = 792
    private const val MARGIN_X = 30f
    private const val MARGIN_TOP = 30f
    private const val MARGIN_BOTTOM = 40f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN_X * 2f
    private const val CONTENT_BOTTOM = PAGE_HEIGHT - MARGIN_BOTTOM

    data class PdfReportPayload(
        val monthName: String,
        val year: Int,
        val monthIndex: Int, // -1 = All months (annual), 0..11 = specific month
        val incomes: List<LedgerTransaction>,
        val expenses: List<LedgerTransaction>,
        val allPaymentPlans: List<PaymentPlanUiModel>,
        val accounts: List<FinancialAccountUiModel>,
        val payrollRecords: List<PayrollRecord>,
        val allExpenseTransactions: List<LedgerTransaction> = expenses,
        val allIncomeTransactions: List<LedgerTransaction> = incomes,
        val totalLoanedMoney: Double = 0.0
    )

    data class GeneratedPdfResult(
        val file: File,
        val pageCount: Int,
        val fileName: String
    )

    private data class PeriodContributionRow(
        val planLabel: String,
        val contribution: PaymentContribution,
        val status: ContributionStatus
    )

    private data class UnifiedExpenseRow(
        val id: String,
        val dateMillis: Long,
        val category: String,
        val concept: String,
        val isPending: Boolean,
        val amount: Double,
        val isPayroll: Boolean,
        val isCostOfGoods: Boolean,
        val sourceLabel: String,
        val linkedReceiptId: String? = null
    )

    private data class UnifiedPayrollEntry(
        val dateMillis: Long,
        val dateWeek: String,
        val employeeOrConcept: String,
        val daysOrOrigin: String,
        val extraInfo: String,
        val amount: Double
    )

    private data class ColumnSpec(
        val title: String,
        val width: Float,
        val align: Paint.Align = Paint.Align.LEFT
    )

    private data class StatementLine(
        val label: String,
        val amount: Double? = null,
        val percentText: String = "",
        val isSectionHeader: Boolean = false,
        val isSubtotal: Boolean = false,
        val isGrandTotal: Boolean = false,
        val isIndented: Boolean = false,
        val amountColor: Int? = null
    )

    private data class BalanceLine(
        val label: String,
        val amount: Double? = null,
        val isHeader: Boolean = false,
        val isSubtotal: Boolean = false,
        val isIndented: Boolean = false,
        val amountColor: Int? = null
    )

    private data class RatioItem(
        val label: String,
        val value: String,
        val accentColor: Int
    )

    fun generateMonthlyPdfReport(
        context: Context,
        payload: PdfReportPayload
    ): GeneratedPdfResult {
        val esLocale = Locale("es", "MX")
        val dateShortFmt = SimpleDateFormat("dd/MM/yy", esLocale)
        val generatedAtStr = SimpleDateFormat("dd MMM yyyy", esLocale)
            .format(Date())
            .replace(".", "")
        val isAnnual = payload.monthIndex == -1
        val periodTitle = if (isAnnual) {
            "AÑO COMPLETO ${payload.year}"
        } else {
            "${payload.monthName.uppercase(esLocale)} ${payload.year}"
        }

        val cal = Calendar.getInstance(esLocale)
        fun matchesPeriod(millis: Long): Boolean {
            if (millis <= 0L) return false
            cal.timeInMillis = millis
            val mMatch = isAnnual || cal.get(Calendar.MONTH) == payload.monthIndex
            val yMatch = cal.get(Calendar.YEAR) == payload.year
            return mMatch && yMatch
        }

        val sortedIncomes = payload.incomes.sortedBy { it.dateMillis }
        val sortedExpenses = payload.expenses.sortedBy { it.dateMillis }

        val periodPlans = payload.allPaymentPlans
            .distinctBy { it.plan.id }
            .filter { planUi ->
                val dueMatch = matchesPeriod(planUi.plan.dueDateMillis)
                val paidMatch = planUi.isMarkedAsPaid && matchesPeriod(planUi.plan.paidAtMillis)
                dueMatch || paidMatch
            }
            .sortedWith(
                compareByDescending<PaymentPlanUiModel> { it.isMarkedAsPaid }
                    .thenBy { if (it.isMarkedAsPaid && it.plan.paidAtMillis > 0L) it.plan.paidAtMillis else it.plan.dueDateMillis }
            )

        val paidPlansInPeriod = periodPlans.filter { it.isMarkedAsPaid }
        val activePlansInPeriod = periodPlans.filter { !it.isMarkedAsPaid }

        val periodContributions = payload.allPaymentPlans
            .distinctBy { it.plan.id }
            .flatMap { planUi ->
                val label = planUi.plan.displayLabel.ifBlank { planUi.plan.name }.replace(" & [", " [")
                planUi.contributions
                    .filter { matchesPeriod(it.dateMillis) }
                    .map { c ->
                        PeriodContributionRow(
                            planLabel = label,
                            contribution = c,
                            status = c.resolveStatusForPlan(planUi.plan)
                        )
                    }
            }
            .distinctBy { it.contribution.id }
            .sortedBy { it.contribution.dateMillis }

        val periodPayrolls = payload.payrollRecords
            .filter { rec ->
                val ts = rec.paidAtMillis.takeIf { it > 0L } ?: rec.periodEndMillis
                matchesPeriod(ts)
            }
            .sortedBy { it.paidAtMillis.takeIf { p -> p > 0L } ?: it.periodEndMillis }

        // =====================================================================
        // ACCOUNTING CALCULATIONS — ESTADO DE RESULTADOS (P&L)
        // =====================================================================
        val posIncomes = sortedIncomes.filter {
            it.categoryType == CategoryType.POS.name || it.posName.isNotBlank() || it.gorditasSold > 0L
        }
        val otherIncomes = sortedIncomes.filterNot { tx -> posIncomes.any { it.id == tx.id } }

        val posNetSales = posIncomes.sumOf { it.amount }
        val posDeductions = posIncomes.sumOf { it.deductedExpenseAmount.coerceAtLeast(0.0) }
        val posGrossSales = posIncomes.sumOf { tx ->
            if (tx.grossAmount > tx.amount + 0.009) tx.grossAmount else tx.amount + tx.deductedExpenseAmount.coerceAtLeast(0.0)
        }
        val otherIncomesTotal = otherIncomes.sumOf { it.amount }
        val totalIncomes = sortedIncomes.sumOf { it.amount }
        val totalGorditasSold = sortedIncomes.sumOf { it.gorditasSold }

        val payrollPlanIds = payload.allPaymentPlans
            .filter { PaymentPlan.isDirectPayPlanName("${it.plan.name} ${it.plan.displayLabel}") }
            .mapTo(HashSet()) { it.plan.id }

        fun isCostOfGoodsExpense(tx: LedgerTransaction, isPayroll: Boolean): Boolean {
            if (isPayroll) return false
            return tx.categoryType == CategoryType.INVESTMENT.name ||
                tx.category.equals("Inversión", ignoreCase = true) ||
                tx.category.equals("Inversion", ignoreCase = true) ||
                tx.category.equals("Investment", ignoreCase = true) ||
                tx.productName.isNotBlank()
        }

        fun buildExpenseConcept(tx: LedgerTransaction): String {
            return buildList {
                if (tx.productName.isNotBlank()) {
                    val qtyStr = if (tx.productQuantity > 0.0) {
                        val unitEs = translateUnitToSpanish(tx.productUnit)
                        val qtyFmt = if (tx.productQuantity % 1.0 == 0.0) {
                            tx.productQuantity.toLong().toString()
                        } else {
                            String.format(Locale.US, "%.2f", tx.productQuantity)
                        }
                        "${tx.productName} ($qtyFmt $unitEs)"
                    } else {
                        tx.productName
                    }
                    add(qtyStr)
                }
                if (tx.reason.isNotBlank()) add(cleanWhatsAppMarker(tx.reason).trim())
                if (tx.details.isNotBlank()) add(translateUnitsInText(cleanWhatsAppMarker(tx.details).trim()))
            }.filter { it.isNotBlank() }.distinct().joinToString(" | ").ifBlank { tx.category.ifBlank { "Gasto" } }
        }

        val ledgerExpenseRows = sortedExpenses.map { tx ->
            val isPayroll = LedgerViewModel.isPayrollTransaction(tx, payrollPlanIds)
            val isCog = isCostOfGoodsExpense(tx, isPayroll)
            val canonicalCategory = LedgerViewModel.resolveDisplayExpenseCategory(tx, payrollPlanIds)
            val matchedReceiptId = if (tx.id.startsWith("tx_pay_liq_")) {
                tx.id.removePrefix("tx_pay_liq_")
            } else {
                null
            }
            UnifiedExpenseRow(
                id = tx.id,
                dateMillis = tx.dateMillis,
                category = canonicalCategory,
                concept = buildExpenseConcept(tx),
                isPending = tx.paymentStatus == PaymentStatus.PENDING.name,
                amount = tx.amount,
                isPayroll = isPayroll,
                isCostOfGoods = isCog,
                sourceLabel = if (isPayroll) "Gastos (Nómina)" else "Gastos",
                linkedReceiptId = matchedReceiptId
            )
        }

        val payrollLedgerRows = ledgerExpenseRows.filter { it.isPayroll }

        // Formal Payroll Receipts not already mirrored as a LedgerTransaction in Gastos
        val unloggedPayrollReceiptRows = periodPayrolls.mapNotNull { rec ->
            if (rec.netPay <= 0.009) return@mapNotNull null
            val recTs = rec.paidAtMillis.takeIf { it > 0L } ?: rec.periodEndMillis
            val alreadyInLedger = payrollLedgerRows.any { row ->
                row.id == "tx_pay_liq_${rec.id}" ||
                    row.linkedReceiptId == rec.id ||
                    (PaymentPlan.isSameCalendarDay(row.dateMillis, recTs) &&
                        abs(row.amount - rec.netPay) <= 0.50 &&
                        (rec.employeeName.isBlank() || row.concept.contains(rec.employeeName, ignoreCase = true)))
            }
            if (alreadyInLedger) return@mapNotNull null
            val roleSuffix = if (rec.employeeRole.isNotBlank()) " (${rec.employeeRole})" else ""
            val weekSuffix = if (rec.weekOfYear in 1L..53L) " • Sem ${rec.weekOfYear}" else ""
            UnifiedExpenseRow(
                id = "receipt_${rec.id}",
                dateMillis = recTs,
                category = "Nómina",
                concept = "Pago nómina: ${rec.employeeName.ifBlank { "Empleado" }}$roleSuffix$weekSuffix",
                isPending = false,
                amount = rec.netPay,
                isPayroll = true,
                isCostOfGoods = false,
                sourceLabel = "Recibo Nómina",
                linkedReceiptId = rec.id
            )
        }

        // Paid contributions on Payroll Plans not already mirrored in Gastos or Payroll Receipts
        val unloggedPayrollContribRows = periodContributions.mapNotNull { row ->
            val c = row.contribution
            if (row.status != ContributionStatus.PAGADO || c.amount <= 0.009) return@mapNotNull null
            val isPayrollPlan = c.planId in payrollPlanIds || PaymentPlan.isDirectPayPlanName(row.planLabel)
            if (!isPayrollPlan) return@mapNotNull null
            if (c.id.startsWith("liq_")) return@mapNotNull null
            val cleanNote = PaymentContribution.cleanStatusMarkers(c.note)
                .ifBlank { "Pago de ${row.planLabel}" }
            val alreadyInLedger = payrollLedgerRows.any { exp ->
                exp.id == "tx_pay_${c.id}" ||
                    (PaymentPlan.isSameCalendarDay(exp.dateMillis, c.dateMillis) &&
                        abs(exp.amount - c.amount) <= 0.50)
            }
            if (alreadyInLedger) return@mapNotNull null
            val alreadyInReceipts = periodPayrolls.any { rec ->
                val recTs = rec.paidAtMillis.takeIf { it > 0L } ?: rec.periodEndMillis
                PaymentPlan.isSameCalendarDay(recTs, c.dateMillis) &&
                    abs(rec.netPay - c.amount) <= 0.50 &&
                    (rec.employeeName.isBlank() || cleanNote.contains(rec.employeeName, ignoreCase = true))
            }
            if (alreadyInReceipts) return@mapNotNull null
            UnifiedExpenseRow(
                id = "plan_payroll_${c.id}",
                dateMillis = c.dateMillis,
                category = "Nómina",
                concept = "$cleanNote | ${row.planLabel}",
                isPending = false,
                amount = c.amount,
                isPayroll = true,
                isCostOfGoods = false,
                sourceLabel = "Plan de Nómina"
            )
        }

        val unifiedExpenses = (ledgerExpenseRows + unloggedPayrollReceiptRows + unloggedPayrollContribRows)
            .sortedBy { it.dateMillis }

        val costOfGoodsExpenses = unifiedExpenses.filter { it.isCostOfGoods }
        val operatingExpenses = unifiedExpenses.filterNot { it.isCostOfGoods }

        val costOfGoodsTotal = costOfGoodsExpenses.sumOf { it.amount }
        val grossProfit = totalIncomes - costOfGoodsTotal
        val grossMarginPct = if (totalIncomes > 0.0) (grossProfit / totalIncomes) * 100.0 else 0.0

        val operatingByCat = operatingExpenses
            .groupBy { it.category }
            .entries
            .map { (cat, list) -> Triple(cat, list.size, list.sumOf { it.amount }) }
            .sortedByDescending { it.third }

        val totalOperatingExpenses = operatingExpenses.sumOf { it.amount }
        val totalExpenses = unifiedExpenses.sumOf { it.amount }
        val totalExpensesPaid = unifiedExpenses.filterNot { it.isPending }.sumOf { it.amount }
        val totalExpensesPending = unifiedExpenses.filter { it.isPending }.sumOf { it.amount }
        val totalPayrollPaidAll = unifiedExpenses.filter { it.isPayroll && !it.isPending }.sumOf { it.amount }
        val totalNonPayrollExpensesPaid = unifiedExpenses.filter { !it.isPayroll && !it.isPending }.sumOf { it.amount }
        val totalEgressPnl = costOfGoodsTotal + totalOperatingExpenses
        val netIncome = totalIncomes - totalEgressPnl
        val netMarginPct = if (totalIncomes > 0.0) (netIncome / totalIncomes) * 100.0 else 0.0

        // Unified Payroll Annex entries (Formal Receipts + Direct/Plan Payroll Payments not duplicated by receipts)
        val unifiedPayrollEntries = buildList {
            periodPayrolls.forEach { rec ->
                val ts = rec.paidAtMillis.takeIf { it > 0L } ?: rec.periodEndMillis
                val dateWeek = buildString {
                    if (ts > 0L) append(dateShortFmt.format(Date(ts)))
                    if (rec.weekOfYear in 1L..53L) {
                        if (isNotEmpty()) append(" • ")
                        append("S${rec.weekOfYear}")
                    }
                }.ifBlank { "—" }
                val empLabel = buildString {
                    append(rec.employeeName.ifBlank { "Empleado" })
                    if (rec.employeeRole.isNotBlank()) append(" (${rec.employeeRole})")
                }
                val daysBase = "${formatDays(rec.daysWorked)}d • ${formatMoney(rec.basePay)}"
                val bonusDed = "+${formatMoney(rec.bonuses)} / -${formatMoney(rec.deductions)}"
                add(
                    UnifiedPayrollEntry(
                        dateMillis = ts,
                        dateWeek = dateWeek,
                        employeeOrConcept = empLabel,
                        daysOrOrigin = daysBase,
                        extraInfo = bonusDed,
                        amount = rec.netPay
                    )
                )
            }
            (payrollLedgerRows + unloggedPayrollContribRows).forEach { row ->
                val matchesFormalReceipt = periodPayrolls.any { rec ->
                    val recTs = rec.paidAtMillis.takeIf { it > 0L } ?: rec.periodEndMillis
                    row.id == "tx_pay_liq_${rec.id}" ||
                        row.linkedReceiptId == rec.id ||
                        (PaymentPlan.isSameCalendarDay(row.dateMillis, recTs) &&
                            abs(row.amount - rec.netPay) <= 0.50 &&
                            (rec.employeeName.isBlank() || row.concept.contains(rec.employeeName, ignoreCase = true)))
                }
                if (!matchesFormalReceipt) {
                    add(
                        UnifiedPayrollEntry(
                            dateMillis = row.dateMillis,
                            dateWeek = if (row.dateMillis > 0L) dateShortFmt.format(Date(row.dateMillis)) else "—",
                            employeeOrConcept = row.concept,
                            daysOrOrigin = row.sourceLabel,
                            extraInfo = if (row.isPending) "Pendiente" else "Pagado",
                            amount = row.amount
                        )
                    )
                }
            }
        }.sortedBy { it.dateMillis }
        val totalPayrollUnified = unifiedPayrollEntries.sumOf { it.amount }

        // =====================================================================
        // ACCOUNTING CALCULATIONS — BALANCE GENERAL (SITUACIÓN FINANCIERA)
        // =====================================================================
        val rawAccountsTotal = payload.accounts.sumOf { it.availableBalance }
        val loanedReceivables = payload.totalLoanedMoney.coerceAtLeast(0.0)
        val availableCashNet = (rawAccountsTotal - loanedReceivables)
        val pendingReceivablesIncomes = payload.allIncomeTransactions
            .filter { it.paymentStatus == PaymentStatus.PENDING.name }
            .sumOf { it.amount }
        val totalAssets = rawAccountsTotal + pendingReceivablesIncomes

        val allPendingExpensesLiability = payload.allExpenseTransactions
            .filter { it.paymentStatus == PaymentStatus.PENDING.name }
            .sumOf { it.amount }
        val allActivePlansLiability = payload.allPaymentPlans
            .distinctBy { it.plan.id }
            .filter { !it.isMarkedAsPaid }
            .sumOf { (it.plan.totalAmount - it.paidAmount).coerceAtLeast(0.0) }
        val totalLiabilities = allPendingExpensesLiability + allActivePlansLiability
        val totalEquity = totalAssets - totalLiabilities
        val priorRetainedEquity = totalEquity - netIncome

        // =====================================================================
        // ACCOUNTING CALCULATIONS — FLUJO DE EFECTIVO & RATIOS
        // =====================================================================
        val cashInflowsPeriod = sortedIncomes
            .filter { it.paymentStatus != PaymentStatus.PENDING.name }
            .sumOf { it.amount }
        val totalPaidPlansAmount = paidPlansInPeriod.sumOf { maxOf(it.paidAmount, it.plan.totalAmount) }
        val nonPayrollPaidPlansAmount = paidPlansInPeriod
            .filter { it.plan.id !in payrollPlanIds }
            .sumOf { maxOf(it.paidAmount, it.plan.totalAmount) }
        val totalContribsAmount = periodContributions.sumOf { it.contribution.amount }
        val totalContribsEnCaja = periodContributions.filter { it.status == ContributionStatus.EN_CAJA }.sumOf { it.contribution.amount }
        val totalContribsPagado = periodContributions.filter { it.status == ContributionStatus.PAGADO }.sumOf { it.contribution.amount }

        val cashOutflowsPeriod = totalNonPayrollExpensesPaid + totalPayrollPaidAll + nonPayrollPaidPlansAmount
        val netCashFlowPeriod = cashInflowsPeriod - cashOutflowsPeriod

        val liquidityRatioText = when {
            totalLiabilities <= 0.009 && totalAssets > 0.009 -> "Sin pasivos"
            totalLiabilities <= 0.009 -> "—"
            else -> String.format(Locale.US, "%.2fx", totalAssets / totalLiabilities)
        }
        val debtRatioPct = if (totalAssets > 0.009) (totalLiabilities / totalAssets) * 100.0 else 0.0
        val expensePaidPct = if (totalExpenses > 0.009) (totalExpensesPaid / totalExpenses) * 100.0 else 100.0
        val avgPricePerPiece = if (totalGorditasSold > 0L) posGrossSales / totalGorditasSold else 0.0
        val avgCostPerPiece = if (totalGorditasSold > 0L && costOfGoodsTotal > 0.0) costOfGoodsTotal / totalGorditasSold else 0.0

        fun pctOfIncome(amount: Double): String {
            return if (totalIncomes > 0.009) {
                String.format(Locale.US, "%.1f%%", (amount / totalIncomes) * 100.0)
            } else {
                "—"
            }
        }

        val pdfDocument = PdfDocument()
        val writer = PdfPageWriter(
            pdfDocument = pdfDocument,
            periodTitle = periodTitle,
            generatedAtStr = generatedAtStr
        )

        val emerald = Color.parseColor("#047857")
        val crimson = Color.parseColor("#B91C1C")
        val slateDark = Color.parseColor("#0F172A")
        val blueDeep = Color.parseColor("#1D4ED8")
        val tealDeep = Color.parseColor("#0369A1")
        val purpleDeep = Color.parseColor("#6D28D9")
        val amberDeep = Color.parseColor("#B45309")

        try {
            writer.startFirstPage(
                title = if (isAnnual) "ESTADOS FINANCIEROS ANUALES" else "ESTADOS FINANCIEROS MENSUALES",
                periodTitle = periodTitle,
                generatedAtStr = generatedAtStr
            )

            // -----------------------------------------------------------------
            // EXECUTIVE KPI STRIP
            // -----------------------------------------------------------------
            writer.drawKpiGrid(
                items = listOf(
                    KpiBox(
                        label = "INGRESOS NETOS",
                        value = formatMoney(totalIncomes),
                        subtext = "${sortedIncomes.size} mov." + if (totalGorditasSold > 0L) " • $totalGorditasSold pzas" else "",
                        accentColor = emerald,
                        bgColor = Color.parseColor("#ECFDF5")
                    ),
                    KpiBox(
                        label = "COSTOS Y GASTOS",
                        value = formatMoney(totalEgressPnl),
                        subtext = "Insumos ${formatMoney(costOfGoodsTotal)} • Op. ${formatMoney(totalOperatingExpenses)}",
                        accentColor = crimson,
                        bgColor = Color.parseColor("#FEF2F2")
                    ),
                    KpiBox(
                        label = if (netIncome >= 0) "UTILIDAD NETA" else "PÉRDIDA NETA",
                        value = (if (netIncome >= 0) "+" else "-") + formatMoney(abs(netIncome)),
                        subtext = "Margen neto: ${String.format(Locale.US, "%.1f%%", netMarginPct)}",
                        accentColor = if (netIncome >= 0) tealDeep else crimson,
                        bgColor = if (netIncome >= 0) Color.parseColor("#F0F9FF") else Color.parseColor("#FFF1F2")
                    ),
                    KpiBox(
                        label = "PATRIMONIO NETO",
                        value = formatSignedMoney(totalEquity),
                        subtext = "Activo ${formatMoney(totalAssets)} • Pasivo ${formatMoney(totalLiabilities)}",
                        accentColor = purpleDeep,
                        bgColor = Color.parseColor("#F5F3FF")
                    )
                )
            )

            // -----------------------------------------------------------------
            // I. ESTADO DE RESULTADOS (P&L)
            // -----------------------------------------------------------------
            writer.drawSectionHeader(
                title = "I. ESTADO DE RESULTADOS",
                subtitle = "",
                accentColor = emerald,
                bgColor = Color.parseColor("#ECFDF5")
            )

            val pnlLines = buildList {
                add(StatementLine("INGRESOS OPERATIVOS", isSectionHeader = true))
                if (posIncomes.isNotEmpty()) {
                    if (posDeductions > 0.009) {
                        add(StatementLine("Ventas Brutas — Puntos de Venta", posGrossSales, pctOfIncome(posGrossSales), isIndented = true))
                        add(StatementLine("(-) Deducciones en Punto de Venta", -posDeductions, pctOfIncome(-posDeductions), isIndented = true, amountColor = crimson))
                        add(StatementLine("Ventas Netas — Puntos de Venta", posNetSales, pctOfIncome(posNetSales), isIndented = true))
                    } else {
                        add(StatementLine("Ventas en Puntos de Venta", posNetSales, pctOfIncome(posNetSales), isIndented = true))
                    }
                }
                if (otherIncomesTotal > 0.009 || posIncomes.isEmpty()) {
                    add(StatementLine("Otros Ingresos", otherIncomesTotal, pctOfIncome(otherIncomesTotal), isIndented = true))
                }
                add(StatementLine("Total Ingresos Netos", totalIncomes, pctOfIncome(totalIncomes), isSubtotal = true, amountColor = emerald))

                add(StatementLine("COSTO DE VENTAS", isSectionHeader = true))
                add(StatementLine("Insumos e Inversión Directa (${costOfGoodsExpenses.size} reg.)", -costOfGoodsTotal, pctOfIncome(-costOfGoodsTotal), isIndented = true, amountColor = crimson))
                add(
                    StatementLine(
                        "UTILIDAD BRUTA",
                        grossProfit,
                        pctOfIncome(grossProfit),
                        isSubtotal = true,
                        amountColor = if (grossProfit >= 0) emerald else crimson
                    )
                )

                add(StatementLine("GASTOS DE OPERACIÓN", isSectionHeader = true))
                if (operatingByCat.isEmpty()) {
                    add(StatementLine("Sin gastos operativos en el periodo", 0.0, "0.0%", isIndented = true))
                } else {
                    operatingByCat.forEach { (cat, count, sum) ->
                        val label = if (cat == "Nómina") "$cat ($count mov.)" else cat
                        val rowColor = if (cat == "Nómina") amberDeep else crimson
                        add(StatementLine(label, -sum, pctOfIncome(-sum), isIndented = true, amountColor = rowColor))
                    }
                }
                add(StatementLine("Total Gastos de Operación", -totalOperatingExpenses, pctOfIncome(-totalOperatingExpenses), isSubtotal = true, amountColor = crimson))

                add(
                    StatementLine(
                        if (netIncome >= 0) "UTILIDAD NETA DEL PERIODO" else "PÉRDIDA NETA DEL PERIODO",
                        netIncome,
                        pctOfIncome(netIncome),
                        isGrandTotal = true,
                        amountColor = if (netIncome >= 0) emerald else crimson
                    )
                )
            }
            writer.drawIncomeStatementTable(pnlLines)

            // -----------------------------------------------------------------
            // II. BALANCE GENERAL (ESTADO DE SITUACIÓN FINANCIERA)
            // -----------------------------------------------------------------
            writer.drawSectionHeader(
                title = "II. BALANCE GENERAL (SITUACIÓN FINANCIERA)",
                subtitle = "",
                accentColor = blueDeep,
                bgColor = Color.parseColor("#EFF6FF")
            )

            val assetLines = buildList {
                add(BalanceLine("ACTIVO CIRCULANTE", isHeader = true))
                if (payload.accounts.isEmpty()) {
                    add(BalanceLine("Efectivo y Cajas", 0.0, isIndented = true))
                } else if (loanedReceivables > 0.009) {
                    add(BalanceLine("Efectivo Disponible en Cuentas", availableCashNet, isIndented = true, amountColor = if (availableCashNet >= 0) slateDark else crimson))
                    add(BalanceLine("Préstamos por Cobrar", loanedReceivables, isIndented = true, amountColor = tealDeep))
                } else {
                    val topAccounts = payload.accounts.take(6)
                    topAccounts.forEach { accUi ->
                        add(
                            BalanceLine(
                                accUi.account.name.ifBlank { "Cuenta" },
                                accUi.availableBalance,
                                isIndented = true,
                                amountColor = if (accUi.availableBalance >= 0) slateDark else crimson
                            )
                        )
                    }
                    if (payload.accounts.size > 6) {
                        val restSum = payload.accounts.drop(6).sumOf { it.availableBalance }
                        add(BalanceLine("Otras cuentas (${payload.accounts.size - 6})", restSum, isIndented = true))
                    }
                }
                if (pendingReceivablesIncomes > 0.009) {
                    add(BalanceLine("Ventas por Cobrar", pendingReceivablesIncomes, isIndented = true, amountColor = tealDeep))
                }
                add(BalanceLine("Total Activo Circulante", totalAssets, isSubtotal = true, amountColor = blueDeep))
            }

            val liabilityEquityLines = buildList {
                add(BalanceLine("PASIVO A CORTO PLAZO", isHeader = true))
                add(BalanceLine("Proveedores y Gastos por Pagar", allPendingExpensesLiability, isIndented = true, amountColor = if (allPendingExpensesLiability > 0.009) crimson else slateDark))
                add(BalanceLine("Cuentas y Planes por Liquidar", allActivePlansLiability, isIndented = true, amountColor = if (allActivePlansLiability > 0.009) crimson else slateDark))
                add(BalanceLine("Total Pasivo", totalLiabilities, isSubtotal = true, amountColor = if (totalLiabilities > 0.009) crimson else slateDark))

                add(BalanceLine("CAPITAL CONTABLE", isHeader = true))
                add(BalanceLine("Resultado Neto del Periodo", netIncome, isIndented = true, amountColor = if (netIncome >= 0) emerald else crimson))
                add(BalanceLine("Capital y Resultados Acumulados", priorRetainedEquity, isIndented = true))
                add(BalanceLine("Total Capital Contable", totalEquity, isSubtotal = true, amountColor = if (totalEquity >= 0) emerald else crimson))
            }

            writer.drawBalanceSheetTwoColumn(
                leftTitle = "ACTIVO",
                leftLines = assetLines,
                leftTotalLabel = "TOTAL ACTIVO",
                leftTotalValue = totalAssets,
                rightTitle = "PASIVO Y CAPITAL CONTABLE",
                rightLines = liabilityEquityLines,
                rightTotalLabel = "TOTAL PASIVO + CAPITAL",
                rightTotalValue = totalLiabilities + totalEquity
            )

            // -----------------------------------------------------------------
            // III. FLUJO DE EFECTIVO E INDICADORES FINANCIEROS
            // -----------------------------------------------------------------
            writer.drawSectionHeader(
                title = "III. FLUJO DE EFECTIVO E INDICADORES FINANCIEROS",
                subtitle = "",
                accentColor = slateDark,
                bgColor = Color.parseColor("#F1F5F9")
            )

            val cashFlowLines = buildList {
                add(BalanceLine("(+) Cobros por Ingresos", cashInflowsPeriod, isIndented = true, amountColor = emerald))
                add(BalanceLine("(-) Pagos de Insumos y Gastos", -totalNonPayrollExpensesPaid, isIndented = true, amountColor = crimson))
                if (totalPayrollPaidAll > 0.009) {
                    add(BalanceLine("(-) Nómina Pagada", -totalPayrollPaidAll, isIndented = true, amountColor = amberDeep))
                }
                if (nonPayrollPaidPlansAmount > 0.009) {
                    add(BalanceLine("(-) Liquidación de Planes / Cuentas", -nonPayrollPaidPlansAmount, isIndented = true, amountColor = crimson))
                }
            }

            val financialRatios = buildList {
                add(RatioItem("Margen Bruto", String.format(Locale.US, "%.1f%%", grossMarginPct), if (grossMarginPct >= 0) emerald else crimson))
                add(RatioItem("Margen Neto", String.format(Locale.US, "%.1f%%", netMarginPct), if (netMarginPct >= 0) emerald else crimson))
                add(RatioItem("Razón de Liquidez (Activo/Pasivo)", liquidityRatioText, blueDeep))
                add(RatioItem("Nivel de Endeudamiento", String.format(Locale.US, "%.1f%%", debtRatioPct), if (debtRatioPct <= 50.0) tealDeep else crimson))
                add(RatioItem("Gastos Liquidados del Periodo", String.format(Locale.US, "%.1f%%", expensePaidPct), slateDark))
                if (totalGorditasSold > 0L) {
                    add(RatioItem("Precio Prom. / Pieza", formatMoney(avgPricePerPiece), emerald))
                    if (avgCostPerPiece > 0.009) {
                        add(RatioItem("Costo Insumo / Pieza", formatMoney(avgCostPerPiece), amberDeep))
                    }
                }
            }

            writer.drawCashFlowAndRatiosPanel(
                cashFlowLines = cashFlowLines,
                netCashFlow = netCashFlowPeriod,
                ratios = financialRatios
            )

            // -----------------------------------------------------------------
            // ANEXO 1: RESUMEN POR CATEGORÍA
            // -----------------------------------------------------------------
            val incomeByCat = sortedIncomes
                .groupBy { it.category.ifBlank { "Otros Ingresos" } }
                .entries
                .map { (cat, list) -> Triple(cat, list.size, list.sumOf { it.amount }) }
                .sortedByDescending { it.third }
            val expenseByCat = unifiedExpenses
                .groupBy { it.category }
                .entries
                .map { (cat, list) -> Triple(cat, list.size, list.sumOf { it.amount }) }
                .sortedByDescending { it.third }

            if (incomeByCat.isNotEmpty() || expenseByCat.isNotEmpty()) {
                writer.drawSectionHeader(
                    title = "ANEXO 1. RESUMEN POR CATEGORÍA",
                    subtitle = "",
                    accentColor = slateDark,
                    bgColor = Color.parseColor("#F1F5F9")
                )
                val catCols = listOf(
                    ColumnSpec("Tipo", 66f),
                    ColumnSpec("Categoría", 248f),
                    ColumnSpec("Reg.", 50f, Paint.Align.RIGHT),
                    ColumnSpec("%", 68f, Paint.Align.RIGHT),
                    ColumnSpec("Total", 120f, Paint.Align.RIGHT)
                )
                writer.beginTable(catCols)
                incomeByCat.forEachIndexed { idx, (cat, count, sum) ->
                    val pct = if (totalIncomes > 0.0) (sum / totalIncomes) * 100.0 else 0.0
                    writer.drawTableRow(
                        cells = listOf("Ingreso", cat, count.toString(), String.format(Locale.US, "%.1f%%", pct), formatMoney(sum)),
                        isZebra = idx % 2 == 1,
                        amountColor = emerald
                    )
                }
                expenseByCat.forEachIndexed { idx, (cat, count, sum) ->
                    val pct = if (totalExpenses > 0.0) (sum / totalExpenses) * 100.0 else 0.0
                    writer.drawTableRow(
                        cells = listOf("Egreso", cat, count.toString(), String.format(Locale.US, "%.1f%%", pct), formatMoney(sum)),
                        isZebra = (incomeByCat.size + idx) % 2 == 1,
                        amountColor = crimson
                    )
                }
                writer.endTable()
            }

            // -----------------------------------------------------------------
            // ANEXO 2: SALDOS EN CUENTAS Y CAJAS
            // -----------------------------------------------------------------
            if (payload.accounts.isNotEmpty()) {
                writer.drawSectionHeader(
                    title = "ANEXO 2. SALDOS EN CUENTAS Y CAJAS",
                    subtitle = "",
                    accentColor = tealDeep,
                    bgColor = Color.parseColor("#F0F9FF")
                )
                val accCols = listOf(
                    ColumnSpec("Cuenta", 152f),
                    ColumnSpec("Saldo Inicial", 80f, Paint.Align.RIGHT),
                    ColumnSpec("Aportes (+)", 80f, Paint.Align.RIGHT),
                    ColumnSpec("Pagos (-)", 80f, Paint.Align.RIGHT),
                    ColumnSpec("Transf. Neto", 80f, Paint.Align.RIGHT),
                    ColumnSpec("Disponible", 80f, Paint.Align.RIGHT)
                )
                writer.beginTable(accCols)
                payload.accounts.forEachIndexed { idx, accUi ->
                    val netTrf = accUi.transfersIn - accUi.transfersOut
                    val trfStr = (if (netTrf >= 0) "+" else "-") + formatMoney(abs(netTrf))
                    writer.drawTableRow(
                        cells = listOf(
                            accUi.account.name,
                            formatMoney(accUi.initialBalance),
                            formatMoney(accUi.contributionsIn),
                            formatMoney(accUi.paidPlansOut),
                            trfStr,
                            formatMoney(accUi.availableBalance)
                        ),
                        isZebra = idx % 2 == 1,
                        amountColor = if (accUi.availableBalance >= 0) slateDark else crimson
                    )
                }
                writer.drawTableTotalRow(
                    leftLabel = "TOTAL EN CUENTAS (${payload.accounts.size})",
                    rightValue = formatMoney(rawAccountsTotal),
                    accentColor = tealDeep
                )
                writer.endTable()
            }

            // -----------------------------------------------------------------
            // ANEXO 3: AUXILIAR DE INGRESOS
            // -----------------------------------------------------------------
            writer.drawSectionHeader(
                title = "ANEXO 3. AUXILIAR DE INGRESOS",
                subtitle = "${sortedIncomes.size} registros • Total: ${formatMoney(totalIncomes)}",
                accentColor = emerald,
                bgColor = Color.parseColor("#ECFDF5")
            )
            if (sortedIncomes.isEmpty()) {
                writer.drawEmptyNotice("Sin ingresos registrados en este periodo.")
            } else {
                val incomeCols = listOf(
                    ColumnSpec("Fecha", 56f),
                    ColumnSpec("Categoría / P. Venta", 136f),
                    ColumnSpec("Concepto / Detalle", 190f),
                    ColumnSpec("Piezas / Bruto", 82f, Paint.Align.RIGHT),
                    ColumnSpec("Neto", 88f, Paint.Align.RIGHT)
                )
                writer.beginTable(incomeCols)
                sortedIncomes.forEachIndexed { idx, tx ->
                    val catPos = buildString {
                        append(tx.category.ifBlank { "Ingreso" })
                        if (tx.categoryType == CategoryType.POS.name && tx.posName.isNotBlank()) {
                            append(" • ${tx.posName}")
                        }
                    }
                    val detailParts = buildList {
                        if (tx.reason.isNotBlank()) add(cleanWhatsAppMarker(tx.reason).trim())
                        if (tx.details.isNotBlank()) add(translateUnitsInText(cleanWhatsAppMarker(tx.details).trim()))
                        if (tx.deductedExpenseAmount > 0.009) {
                            val dedLabel = tx.linkedExpenseReason.ifBlank { "Descuento" }
                            add("Desc. $dedLabel: -${formatMoney(tx.deductedExpenseAmount)}")
                        }
                    }.filter { it.isNotBlank() }.joinToString(" | ").ifBlank { "—" }

                    val pcsBruto = when {
                        tx.gorditasSold > 0L && tx.grossAmount > tx.amount + 0.009 ->
                            "${tx.gorditasSold} pzas / ${formatMoney(tx.grossAmount)}"
                        tx.gorditasSold > 0L -> "${tx.gorditasSold} pzas"
                        tx.grossAmount > tx.amount + 0.009 -> "Bruto ${formatMoney(tx.grossAmount)}"
                        else -> "—"
                    }

                    writer.drawTableRow(
                        cells = listOf(
                            dateShortFmt.format(Date(tx.dateMillis)),
                            catPos,
                            detailParts,
                            pcsBruto,
                            formatMoney(tx.amount)
                        ),
                        isZebra = idx % 2 == 1,
                        amountColor = emerald
                    )
                }
                val gordLabel = if (totalGorditasSold > 0L) " • $totalGorditasSold piezas" else ""
                writer.drawTableTotalRow(
                    leftLabel = "TOTAL INGRESOS (${sortedIncomes.size} registros$gordLabel)",
                    rightValue = formatMoney(totalIncomes),
                    accentColor = emerald
                )
                writer.endTable()
            }

            // -----------------------------------------------------------------
            // ANEXO 4: AUXILIAR DE GASTOS Y EGRESOS
            // -----------------------------------------------------------------
            writer.drawSectionHeader(
                title = "ANEXO 4. AUXILIAR DE GASTOS Y EGRESOS",
                subtitle = "${unifiedExpenses.size} registros • Pagado: ${formatMoney(totalExpensesPaid)} • Pendiente: ${formatMoney(totalExpensesPending)}",
                accentColor = crimson,
                bgColor = Color.parseColor("#FEF2F2")
            )
            if (unifiedExpenses.isEmpty()) {
                writer.drawEmptyNotice("Sin gastos registrados en este periodo.")
            } else {
                val expenseCols = listOf(
                    ColumnSpec("Fecha", 56f),
                    ColumnSpec("Categoría", 108f),
                    ColumnSpec("Concepto / Producto / Detalle", 236f),
                    ColumnSpec("Estatus", 64f, Paint.Align.CENTER),
                    ColumnSpec("Monto", 88f, Paint.Align.RIGHT)
                )
                writer.beginTable(expenseCols)
                unifiedExpenses.forEachIndexed { idx, row ->
                    val statusLabel = if (row.isPending) "Pendiente" else "Pagado"
                    writer.drawTableRow(
                        cells = listOf(
                            if (row.dateMillis > 0L) dateShortFmt.format(Date(row.dateMillis)) else "—",
                            row.category,
                            row.concept,
                            statusLabel,
                            formatMoney(row.amount)
                        ),
                        isZebra = idx % 2 == 1,
                        amountColor = if (row.isPending) amberDeep else crimson
                    )
                }
                writer.drawTableTotalRow(
                    leftLabel = "TOTAL EGRESOS (${unifiedExpenses.size} reg. • Pagado: ${formatMoney(totalExpensesPaid)} • Pend: ${formatMoney(totalExpensesPending)})",
                    rightValue = formatMoney(totalExpenses),
                    accentColor = crimson
                )
                writer.endTable()
            }

            // -----------------------------------------------------------------
            // ANEXO 5: CUENTAS Y PLANES DE PAGO
            // -----------------------------------------------------------------
            writer.drawSectionHeader(
                title = "ANEXO 5. CUENTAS Y PLANES DE PAGO",
                subtitle = "${paidPlansInPeriod.size} pagadas (${formatMoney(totalPaidPlansAmount)}) • ${activePlansInPeriod.size} activas",
                accentColor = blueDeep,
                bgColor = Color.parseColor("#EFF6FF")
            )
            if (periodPlans.isEmpty()) {
                writer.drawEmptyNotice("Sin cuentas o planes de pago en este periodo.")
            } else {
                val planCols = listOf(
                    ColumnSpec("Fecha", 56f),
                    ColumnSpec("Cuenta / Plan de Pago", 184f),
                    ColumnSpec("Caja / Medio", 104f),
                    ColumnSpec("Estatus", 68f, Paint.Align.CENTER),
                    ColumnSpec("Abonado", 70f, Paint.Align.RIGHT),
                    ColumnSpec("Total", 70f, Paint.Align.RIGHT)
                )
                writer.beginTable(planCols)
                periodPlans.forEachIndexed { idx, planUi ->
                    val displayDate = when {
                        planUi.isMarkedAsPaid && planUi.plan.paidAtMillis > 0L -> planUi.plan.paidAtMillis
                        else -> planUi.plan.dueDateMillis
                    }
                    val cleanName = planUi.plan.displayLabel
                        .ifBlank { planUi.plan.name }
                        .replace(" & [", " [")
                    val accountLabel = when {
                        planUi.plan.paidFromAccountName.isNotBlank() -> planUi.plan.paidFromAccountName
                        planUi.contributions.isNotEmpty() ->
                            planUi.contributions.mapNotNull { it.accountName.takeIf { n -> n.isNotBlank() } }
                                .distinct()
                                .joinToString(", ")
                                .ifBlank { "Efectivo" }
                        else -> "—"
                    }
                    val statusLabel = when {
                        planUi.isMarkedAsPaid -> "Pagada"
                        planUi.isCompleted -> "Lista 100%"
                        planUi.enCajaAmount > 0.009 -> "En caja"
                        else -> "Pendiente"
                    }
                    val paidDisplay = if (planUi.isMarkedAsPaid) {
                        maxOf(planUi.paidAmount, planUi.plan.totalAmount)
                    } else {
                        planUi.paidAmount
                    }
                    writer.drawTableRow(
                        cells = listOf(
                            if (displayDate > 0L) dateShortFmt.format(Date(displayDate)) else "—",
                            cleanName,
                            accountLabel,
                            statusLabel,
                            formatMoney(paidDisplay),
                            formatMoney(planUi.plan.totalAmount)
                        ),
                        isZebra = idx % 2 == 1,
                        amountColor = if (planUi.isMarkedAsPaid) emerald else blueDeep
                    )
                }
                val totalPlansTarget = periodPlans.sumOf { it.plan.totalAmount }
                writer.drawTableTotalRow(
                    leftLabel = "TOTAL PLANES (${periodPlans.size} • Liquidadas: ${formatMoney(totalPaidPlansAmount)})",
                    rightValue = formatMoney(totalPlansTarget),
                    accentColor = blueDeep
                )
                writer.endTable()
            }

            // -----------------------------------------------------------------
            // ANEXO 6: APORTACIONES Y ABONOS
            // -----------------------------------------------------------------
            writer.drawSectionHeader(
                title = "ANEXO 6. APORTACIONES Y ABONOS",
                subtitle = "${periodContributions.size} mov. • En Caja: ${formatMoney(totalContribsEnCaja)} • Pagado: ${formatMoney(totalContribsPagado)}",
                accentColor = purpleDeep,
                bgColor = Color.parseColor("#F5F3FF")
            )
            if (periodContributions.isEmpty()) {
                writer.drawEmptyNotice("Sin aportaciones registradas en este periodo.")
            } else {
                val contribCols = listOf(
                    ColumnSpec("Fecha", 56f),
                    ColumnSpec("Plan / Cuenta Destino", 146f),
                    ColumnSpec("Nota / Concepto", 174f),
                    ColumnSpec("Caja / Estatus", 92f),
                    ColumnSpec("Monto", 84f, Paint.Align.RIGHT)
                )
                writer.beginTable(contribCols)
                periodContributions.forEachIndexed { idx, row ->
                    val c = row.contribution
                    val cleanNote = PaymentContribution.cleanStatusMarkers(c.note).ifBlank { "Aporte regular" }
                    val statusTag = if (row.status == ContributionStatus.PAGADO) "Pagado" else "En caja"
                    val accName = c.accountName.ifBlank { "Efectivo" }
                    val boxAndStatus = "$accName ($statusTag)"

                    writer.drawTableRow(
                        cells = listOf(
                            dateShortFmt.format(Date(c.dateMillis)),
                            row.planLabel,
                            cleanNote,
                            boxAndStatus,
                            formatMoney(c.amount)
                        ),
                        isZebra = idx % 2 == 1,
                        amountColor = purpleDeep
                    )
                }
                writer.drawTableTotalRow(
                    leftLabel = "TOTAL APORTACIONES (${periodContributions.size} mov.)",
                    rightValue = formatMoney(totalContribsAmount),
                    accentColor = purpleDeep
                )
                writer.endTable()
            }

            // -----------------------------------------------------------------
            // ANEXO 7: NÓMINA Y PAGOS A EMPLEADOS
            // -----------------------------------------------------------------
            writer.drawSectionHeader(
                title = "ANEXO 7. NÓMINA Y PAGOS A EMPLEADOS",
                subtitle = "${unifiedPayrollEntries.size} movimientos • Total nómina: ${formatMoney(totalPayrollUnified)}",
                accentColor = amberDeep,
                bgColor = Color.parseColor("#FFFBEB")
            )
            if (unifiedPayrollEntries.isEmpty()) {
                writer.drawEmptyNotice("Sin pagos de nómina registrados en este periodo.")
            } else {
                val payrollCols = listOf(
                    ColumnSpec("Fecha / Sem.", 78f),
                    ColumnSpec("Empleado / Concepto", 172f),
                    ColumnSpec("Detalle / Origen", 114f, Paint.Align.RIGHT),
                    ColumnSpec("Bonos / Estatus", 100f, Paint.Align.RIGHT),
                    ColumnSpec("Monto", 88f, Paint.Align.RIGHT)
                )
                writer.beginTable(payrollCols)
                unifiedPayrollEntries.forEachIndexed { idx, entry ->
                    writer.drawTableRow(
                        cells = listOf(
                            entry.dateWeek,
                            entry.employeeOrConcept,
                            entry.daysOrOrigin,
                            entry.extraInfo,
                            formatMoney(entry.amount)
                        ),
                        isZebra = idx % 2 == 1,
                        amountColor = amberDeep
                    )
                }
                writer.drawTableTotalRow(
                    leftLabel = "TOTAL NÓMINA (${unifiedPayrollEntries.size} mov.)",
                    rightValue = formatMoney(totalPayrollUnified),
                    accentColor = amberDeep
                )
                writer.endTable()
            }

            writer.finishLastPage()

            val dir = File(context.cacheDir, "shared_reports").apply { mkdirs() }
            val safeMonth = payload.monthName
                .replace(Regex("[^A-Za-z0-9_\\-]"), "_")
                .ifBlank { "Periodo" }
            val fileName = "Estados_Financieros_${safeMonth}_${payload.year}.pdf"
            val pdfFile = File(dir, fileName)
            FileOutputStream(pdfFile).use { out ->
                pdfDocument.writeTo(out)
            }
            return GeneratedPdfResult(
                file = pdfFile,
                pageCount = writer.totalPages,
                fileName = fileName
            )
        } finally {
            pdfDocument.close()
        }
    }

    private data class KpiBox(
        val label: String,
        val value: String,
        val subtext: String,
        val accentColor: Int,
        val bgColor: Int
    )

    private class PdfPageWriter(
        private val pdfDocument: PdfDocument,
        private val periodTitle: String,
        private val generatedAtStr: String
    ) {
        var totalPages: Int = 0
            private set

        private var currentPage: PdfDocument.Page? = null
        private var canvas: Canvas = Canvas()
        private var cursorY: Float = MARGIN_TOP
        private var activeColumns: List<ColumnSpec>? = null

        private val paintBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val paintStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
            color = Color.parseColor("#CBD5E1")
        }
        private val paintDoubleRule = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
            color = Color.parseColor("#0F172A")
        }
        private val paintTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 15.0f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val paintSubtitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 8.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        private val paintSectionTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 9.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val paintSectionSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 7.6f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        private val paintTableHeader = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 7.6f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val paintCell = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 7.6f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        private val paintCellBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 7.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val paintMono = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 7.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            textAlign = Paint.Align.RIGHT
        }
        private val paintMonoBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 7.7f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        private val paintFooter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 7.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        fun startFirstPage(title: String, periodTitle: String, generatedAtStr: String) {
            beginNewRawPage()

            // Crisp top accounting accent bar
            paintBg.color = Color.parseColor("#0F172A")
            canvas.drawRect(MARGIN_X, cursorY, MARGIN_X + CONTENT_WIDTH, cursorY + 3.5f, paintBg)
            cursorY += 12f

            canvas.drawText(title, MARGIN_X, cursorY + 12f, paintTitle)
            val periodPaint = Paint(paintSectionTitle).apply {
                color = Color.parseColor("#047857")
                textSize = 10.2f
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText(periodTitle, MARGIN_X + CONTENT_WIDTH, cursorY + 11f, periodPaint)
            val rightMeta = Paint(paintSubtitle).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText("Cifras en MXN • $generatedAtStr", MARGIN_X + CONTENT_WIDTH, cursorY + 22f, rightMeta)

            cursorY += 27f
            paintStroke.color = Color.parseColor("#CBD5E1")
            canvas.drawLine(MARGIN_X, cursorY, MARGIN_X + CONTENT_WIDTH, cursorY, paintStroke)
            cursorY += 9f
        }

        fun drawKpiGrid(items: List<KpiBox>) {
            val boxHeight = 48f
            ensureSpace(boxHeight + 10f, repeatHeader = false)
            val gap = 7f
            val boxWidth = (CONTENT_WIDTH - gap * (items.size - 1)) / items.size

            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 6.8f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 11.0f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#475569")
                textSize = 6.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }

            items.forEachIndexed { idx, kpi ->
                val left = MARGIN_X + idx * (boxWidth + gap)
                val rect = RectF(left, cursorY, left + boxWidth, cursorY + boxHeight)
                paintBg.color = kpi.bgColor
                canvas.drawRoundRect(rect, 5f, 5f, paintBg)

                paintStroke.color = Color.parseColor("#E2E8F0")
                canvas.drawRoundRect(rect, 5f, 5f, paintStroke)

                paintBg.color = kpi.accentColor
                canvas.drawRoundRect(RectF(left, cursorY, left + 3.2f, cursorY + boxHeight), 2f, 2f, paintBg)

                val padX = left + 8f
                val maxW = boxWidth - 11f
                labelPaint.color = kpi.accentColor
                canvas.drawText(ellipsize(kpi.label, labelPaint, maxW), padX, cursorY + 12f, labelPaint)

                valPaint.color = Color.parseColor("#0F172A")
                canvas.drawText(ellipsize(kpi.value, valPaint, maxW), padX, cursorY + 28f, valPaint)

                canvas.drawText(ellipsize(kpi.subtext, subPaint, maxW), padX, cursorY + 41f, subPaint)
            }
            cursorY += boxHeight + 10f
        }

        fun drawIncomeStatementTable(lines: List<StatementLine>) {
            val colConceptW = CONTENT_WIDTH - 160f
            val colAmountRight = MARGIN_X + colConceptW + 100f
            val colPctRight = MARGIN_X + CONTENT_WIDTH - 5f

            // Header bar
            val headerH = 15.5f
            ensureSpace(headerH + 44f, repeatHeader = false)
            paintBg.color = Color.parseColor("#E2E8F0")
            canvas.drawRect(MARGIN_X, cursorY, MARGIN_X + CONTENT_WIDTH, cursorY + headerH, paintBg)
            canvas.drawText("Cuenta / Concepto", MARGIN_X + 6f, cursorY + 10.5f, paintTableHeader)
            val hdrRight = Paint(paintTableHeader).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText("Importe (MXN)", colAmountRight, cursorY + 10.5f, hdrRight)
            canvas.drawText("% Ing.", colPctRight, cursorY + 10.5f, hdrRight)
            cursorY += headerH

            lines.forEach { line ->
                val rowH = when {
                    line.isGrandTotal -> 20f
                    line.isSubtotal -> 16.5f
                    line.isSectionHeader -> 14.5f
                    else -> 13.5f
                }
                ensureSpace(rowH + 6f, repeatHeader = false)

                when {
                    line.isGrandTotal -> {
                        paintBg.color = Color.parseColor("#F1F5F9")
                        canvas.drawRect(MARGIN_X, cursorY, MARGIN_X + CONTENT_WIDTH, cursorY + rowH, paintBg)
                        paintStroke.color = Color.parseColor("#334155")
                        canvas.drawLine(MARGIN_X, cursorY, MARGIN_X + CONTENT_WIDTH, cursorY, paintStroke)

                        val lblP = Paint(paintCellBold).apply {
                            textSize = 8.4f
                            color = line.amountColor ?: Color.parseColor("#0F172A")
                        }
                        val amtP = Paint(paintMonoBold).apply {
                            textSize = 8.8f
                            color = line.amountColor ?: Color.parseColor("#0F172A")
                        }
                        val pctP = Paint(paintMonoBold).apply {
                            textSize = 7.8f
                            color = line.amountColor ?: Color.parseColor("#0F172A")
                        }
                        canvas.drawText(line.label, MARGIN_X + 6f, cursorY + 13f, lblP)
                        line.amount?.let {
                            canvas.drawText(formatSignedMoney(it), colAmountRight, cursorY + 13f, amtP)
                        }
                        if (line.percentText.isNotBlank()) {
                            canvas.drawText(line.percentText, colPctRight, cursorY + 13f, pctP)
                        }
                        // Classic accounting double underline
                        canvas.drawLine(MARGIN_X, cursorY + rowH - 2.2f, MARGIN_X + CONTENT_WIDTH, cursorY + rowH - 2.2f, paintDoubleRule)
                        canvas.drawLine(MARGIN_X, cursorY + rowH, MARGIN_X + CONTENT_WIDTH, cursorY + rowH, paintDoubleRule)
                    }
                    line.isSubtotal -> {
                        paintBg.color = Color.parseColor("#F8FAFC")
                        canvas.drawRect(MARGIN_X, cursorY, MARGIN_X + CONTENT_WIDTH, cursorY + rowH, paintBg)
                        paintStroke.color = Color.parseColor("#CBD5E1")
                        canvas.drawLine(MARGIN_X, cursorY, MARGIN_X + CONTENT_WIDTH, cursorY, paintStroke)

                        val lblP = Paint(paintCellBold).apply { color = Color.parseColor("#0F172A") }
                        val amtP = Paint(paintMonoBold).apply { color = line.amountColor ?: Color.parseColor("#0F172A") }
                        val pctP = Paint(paintMonoBold).apply { color = Color.parseColor("#475569") }
                        canvas.drawText(ellipsize(line.label, lblP, colConceptW - 12f), MARGIN_X + 6f, cursorY + 11.2f, lblP)
                        line.amount?.let {
                            canvas.drawText(formatAccountingAmount(it), colAmountRight, cursorY + 11.2f, amtP)
                        }
                        if (line.percentText.isNotBlank()) {
                            canvas.drawText(line.percentText, colPctRight, cursorY + 11.2f, pctP)
                        }
                        canvas.drawLine(MARGIN_X, cursorY + rowH, MARGIN_X + CONTENT_WIDTH, cursorY + rowH, paintStroke)
                    }
                    line.isSectionHeader -> {
                        val secP = Paint(paintCellBold).apply {
                            textSize = 7.3f
                            color = Color.parseColor("#334155")
                        }
                        canvas.drawText(line.label, MARGIN_X + 6f, cursorY + 10.5f, secP)
                    }
                    else -> {
                        val xStart = MARGIN_X + if (line.isIndented) 16f else 6f
                        val amtP = Paint(paintMono).apply { color = line.amountColor ?: Color.parseColor("#0F172A") }
                        val pctP = Paint(paintMono).apply { color = Color.parseColor("#64748B") }
                        canvas.drawText(ellipsize(line.label, paintCell, colConceptW - 22f), xStart, cursorY + 9.8f, paintCell)
                        line.amount?.let {
                            canvas.drawText(formatAccountingAmount(it), colAmountRight, cursorY + 9.8f, amtP)
                        }
                        if (line.percentText.isNotBlank()) {
                            canvas.drawText(line.percentText, colPctRight, cursorY + 9.8f, pctP)
                        }
                        paintStroke.color = Color.parseColor("#F1F5F9")
                        canvas.drawLine(MARGIN_X, cursorY + rowH, MARGIN_X + CONTENT_WIDTH, cursorY + rowH, paintStroke)
                    }
                }
                cursorY += rowH
            }
            cursorY += 10f
        }

        fun drawBalanceSheetTwoColumn(
            leftTitle: String,
            leftLines: List<BalanceLine>,
            leftTotalLabel: String,
            leftTotalValue: Double,
            rightTitle: String,
            rightLines: List<BalanceLine>,
            rightTotalLabel: String,
            rightTotalValue: Double
        ) {
            val colGap = 10f
            val colW = (CONTENT_WIDTH - colGap) / 2f
            val leftX = MARGIN_X
            val rightX = MARGIN_X + colW + colGap

            val rowH = 13.8f
            val maxRows = maxOf(leftLines.size, rightLines.size)
            val headerH = 16f
            val totalH = 19f
            val blockHeight = headerH + (maxRows * rowH) + totalH + 6f
            ensureSpace(blockHeight + 8f, repeatHeader = false)

            val topY = cursorY

            // Column headers
            paintBg.color = Color.parseColor("#E2E8F0")
            canvas.drawRect(leftX, topY, leftX + colW, topY + headerH, paintBg)
            canvas.drawRect(rightX, topY, rightX + colW, topY + headerH, paintBg)
            canvas.drawText(leftTitle, leftX + 6f, topY + 11f, paintTableHeader)
            canvas.drawText(rightTitle, rightX + 6f, topY + 11f, paintTableHeader)

            fun drawColumnBody(startX: Float, lines: List<BalanceLine>) {
                var y = topY + headerH
                lines.forEach { line ->
                    val amountRightX = startX + colW - 5f
                    when {
                        line.isHeader -> {
                            val hdrP = Paint(paintCellBold).apply {
                                textSize = 7.2f
                                color = Color.parseColor("#1D4ED8")
                            }
                            canvas.drawText(line.label, startX + 6f, y + 10f, hdrP)
                        }
                        line.isSubtotal -> {
                            paintBg.color = Color.parseColor("#F8FAFC")
                            canvas.drawRect(startX, y, startX + colW, y + rowH, paintBg)
                            paintStroke.color = Color.parseColor("#CBD5E1")
                            canvas.drawLine(startX, y, startX + colW, y, paintStroke)
                            val amtP = Paint(paintMonoBold).apply { color = line.amountColor ?: Color.parseColor("#0F172A") }
                            canvas.drawText(ellipsize(line.label, paintCellBold, colW - 88f), startX + 6f, y + 10f, paintCellBold)
                            line.amount?.let {
                                canvas.drawText(formatAccountingAmount(it), amountRightX, y + 10f, amtP)
                            }
                            canvas.drawLine(startX, y + rowH, startX + colW, y + rowH, paintStroke)
                        }
                        else -> {
                            val indent = if (line.isIndented) 13f else 6f
                            val amtP = Paint(paintMono).apply { color = line.amountColor ?: Color.parseColor("#0F172A") }
                            canvas.drawText(ellipsize(line.label, paintCell, colW - 92f), startX + indent, y + 9.8f, paintCell)
                            line.amount?.let {
                                canvas.drawText(formatAccountingAmount(it), amountRightX, y + 9.8f, amtP)
                            }
                            paintStroke.color = Color.parseColor("#F1F5F9")
                            canvas.drawLine(startX, y + rowH, startX + colW, y + rowH, paintStroke)
                        }
                    }
                    y += rowH
                }
            }

            drawColumnBody(leftX, leftLines)
            drawColumnBody(rightX, rightLines)

            // Outer borders for both balance sheet columns
            val bodyBottomY = topY + headerH + (maxRows * rowH)
            paintStroke.color = Color.parseColor("#CBD5E1")
            canvas.drawRect(leftX, topY, leftX + colW, bodyBottomY + totalH, paintStroke)
            canvas.drawRect(rightX, topY, rightX + colW, bodyBottomY + totalH, paintStroke)

            // Grand total rows (aligned side by side with double underline)
            fun drawBalanceGrandTotal(startX: Float, label: String, value: Double) {
                paintBg.color = Color.parseColor("#F1F5F9")
                canvas.drawRect(startX, bodyBottomY, startX + colW, bodyBottomY + totalH, paintBg)
                paintStroke.color = Color.parseColor("#334155")
                canvas.drawLine(startX, bodyBottomY, startX + colW, bodyBottomY, paintStroke)

                val lblP = Paint(paintCellBold).apply { textSize = 7.9f; color = Color.parseColor("#0F172A") }
                val amtP = Paint(paintMonoBold).apply { textSize = 8.2f; color = Color.parseColor("#0F172A") }
                canvas.drawText(ellipsize(label, lblP, colW - 86f), startX + 6f, bodyBottomY + 12.2f, lblP)
                canvas.drawText(formatAccountingAmount(value), startX + colW - 5f, bodyBottomY + 12.2f, amtP)

                canvas.drawLine(startX, bodyBottomY + totalH - 2.2f, startX + colW, bodyBottomY + totalH - 2.2f, paintDoubleRule)
                canvas.drawLine(startX, bodyBottomY + totalH, startX + colW, bodyBottomY + totalH, paintDoubleRule)
            }

            drawBalanceGrandTotal(leftX, leftTotalLabel, leftTotalValue)
            drawBalanceGrandTotal(rightX, rightTotalLabel, rightTotalValue)

            cursorY = bodyBottomY + totalH + 10f
        }

        fun drawCashFlowAndRatiosPanel(
            cashFlowLines: List<BalanceLine>,
            netCashFlow: Double,
            ratios: List<RatioItem>
        ) {
            val colGap = 10f
            val colW = (CONTENT_WIDTH - colGap) / 2f
            val leftX = MARGIN_X
            val rightX = MARGIN_X + colW + colGap

            val headerH = 15.5f
            val rowH = 14f
            val totalH = 18.5f
            val leftRowsHeight = cashFlowLines.size * rowH + totalH
            val rightRowsHeight = ratios.size * rowH
            val contentH = maxOf(leftRowsHeight, rightRowsHeight)
            val blockH = headerH + contentH
            ensureSpace(blockH + 10f, repeatHeader = false)

            val topY = cursorY

            // Left: Flujo de Efectivo
            paintBg.color = Color.parseColor("#E2E8F0")
            canvas.drawRect(leftX, topY, leftX + colW, topY + headerH, paintBg)
            canvas.drawText("FLUJO DE EFECTIVO DEL PERIODO", leftX + 6f, topY + 10.6f, paintTableHeader)

            var ly = topY + headerH
            cashFlowLines.forEach { line ->
                val amtP = Paint(paintMono).apply { color = line.amountColor ?: Color.parseColor("#0F172A") }
                canvas.drawText(ellipsize(line.label, paintCell, colW - 88f), leftX + 6f, ly + 10f, paintCell)
                line.amount?.let {
                    canvas.drawText(formatAccountingAmount(it), leftX + colW - 5f, ly + 10f, amtP)
                }
                paintStroke.color = Color.parseColor("#F1F5F9")
                canvas.drawLine(leftX, ly + rowH, leftX + colW, ly + rowH, paintStroke)
                ly += rowH
            }

            val totalY = topY + blockH - totalH
            paintBg.color = Color.parseColor("#F1F5F9")
            canvas.drawRect(leftX, totalY, leftX + colW, topY + blockH, paintBg)
            paintStroke.color = Color.parseColor("#334155")
            canvas.drawLine(leftX, totalY, leftX + colW, totalY, paintStroke)
            val cfColor = if (netCashFlow >= 0) Color.parseColor("#047857") else Color.parseColor("#B91C1C")
            canvas.drawText("FLUJO NETO DE EFECTIVO", leftX + 6f, totalY + 12f, Paint(paintCellBold).apply { color = cfColor })
            canvas.drawText(formatSignedMoney(netCashFlow), leftX + colW - 5f, totalY + 12f, Paint(paintMonoBold).apply { color = cfColor })
            canvas.drawLine(leftX, topY + blockH - 2.2f, leftX + colW, topY + blockH - 2.2f, paintDoubleRule)
            canvas.drawLine(leftX, topY + blockH, leftX + colW, topY + blockH, paintDoubleRule)

            // Right: Razones Financieras
            paintBg.color = Color.parseColor("#E2E8F0")
            canvas.drawRect(rightX, topY, rightX + colW, topY + headerH, paintBg)
            canvas.drawText("RAZONES E INDICADORES CLAVE", rightX + 6f, topY + 10.6f, paintTableHeader)

            var ry = topY + headerH
            ratios.forEachIndexed { idx, ratio ->
                if (idx % 2 == 1) {
                    paintBg.color = Color.parseColor("#F8FAFC")
                    canvas.drawRect(rightX, ry, rightX + colW, ry + rowH, paintBg)
                }
                canvas.drawText(ellipsize(ratio.label, paintCell, colW - 76f), rightX + 6f, ry + 10f, paintCell)
                val valP = Paint(paintMonoBold).apply { color = ratio.accentColor }
                canvas.drawText(ratio.value, rightX + colW - 5f, ry + 10f, valP)
                paintStroke.color = Color.parseColor("#F1F5F9")
                canvas.drawLine(rightX, ry + rowH, rightX + colW, ry + rowH, paintStroke)
                ry += rowH
            }

            // Outer frames
            paintStroke.color = Color.parseColor("#CBD5E1")
            canvas.drawRect(leftX, topY, leftX + colW, topY + blockH, paintStroke)
            canvas.drawRect(rightX, topY, rightX + colW, topY + blockH, paintStroke)

            cursorY = topY + blockH + 12f
        }

        fun drawSectionHeader(title: String, subtitle: String = "", accentColor: Int, bgColor: Int) {
            val hasSubtitle = subtitle.isNotBlank()
            val headerHeight = if (hasSubtitle) 25f else 18.5f
            ensureSpace(headerHeight + 38f, repeatHeader = false)
            val rect = RectF(MARGIN_X, cursorY, MARGIN_X + CONTENT_WIDTH, cursorY + headerHeight)
            paintBg.color = bgColor
            canvas.drawRoundRect(rect, 4f, 4f, paintBg)

            paintBg.color = accentColor
            canvas.drawRect(MARGIN_X, cursorY, MARGIN_X + 3.5f, cursorY + headerHeight, paintBg)

            paintSectionTitle.color = accentColor
            if (hasSubtitle) {
                canvas.drawText(title, MARGIN_X + 9f, cursorY + 11f, paintSectionTitle)
                canvas.drawText(ellipsize(subtitle, paintSectionSub, CONTENT_WIDTH - 16f), MARGIN_X + 9f, cursorY + 20.8f, paintSectionSub)
            } else {
                canvas.drawText(title, MARGIN_X + 9f, cursorY + 12.5f, paintSectionTitle)
            }
            cursorY += headerHeight + 4f
        }

        fun drawEmptyNotice(text: String) {
            ensureSpace(18f, repeatHeader = false)
            canvas.drawText(text, MARGIN_X + 6f, cursorY + 10f, paintSubtitle)
            cursorY += 18f
        }

        fun beginTable(columns: List<ColumnSpec>) {
            activeColumns = columns
            drawColumnHeaderRow(columns)
        }

        fun endTable() {
            activeColumns = null
            cursorY += 10f
        }

        private fun drawColumnHeaderRow(columns: List<ColumnSpec>) {
            val h = 16.5f
            ensureSpace(h + 16f, repeatHeader = false)
            paintBg.color = Color.parseColor("#E2E8F0")
            canvas.drawRect(MARGIN_X, cursorY, MARGIN_X + CONTENT_WIDTH, cursorY + h, paintBg)

            var colX = MARGIN_X
            columns.forEach { col ->
                val p = Paint(paintTableHeader).apply { textAlign = col.align }
                val drawX = when (col.align) {
                    Paint.Align.RIGHT -> colX + col.width - 4f
                    Paint.Align.CENTER -> colX + col.width / 2f
                    else -> colX + 4f
                }
                canvas.drawText(ellipsize(col.title, p, col.width - 8f), drawX, cursorY + 11.2f, p)
                colX += col.width
            }
            paintStroke.color = Color.parseColor("#94A3B8")
            canvas.drawLine(MARGIN_X, cursorY + h, MARGIN_X + CONTENT_WIDTH, cursorY + h, paintStroke)
            cursorY += h
        }

        fun drawTableRow(
            cells: List<String>,
            isZebra: Boolean,
            amountColor: Int? = null
        ) {
            val cols = activeColumns ?: return
            val wrappedCells = cols.mapIndexed { i, col ->
                val raw = cells.getOrNull(i).orEmpty()
                if (col.align == Paint.Align.LEFT && col.width >= 110f) {
                    wrapText(raw, paintCell, col.width - 8f, maxLines = 2)
                } else {
                    listOf(ellipsize(raw, paintCell, col.width - 8f))
                }
            }
            val maxLines = wrappedCells.maxOfOrNull { it.size } ?: 1
            val lineHeight = 9.5f
            val rowHeight = (maxLines * lineHeight) + 6f

            ensureSpace(rowHeight + 2f, repeatHeader = true)

            if (isZebra) {
                paintBg.color = Color.parseColor("#F8FAFC")
                canvas.drawRect(MARGIN_X, cursorY, MARGIN_X + CONTENT_WIDTH, cursorY + rowHeight, paintBg)
            }

            var colX = MARGIN_X
            cols.forEachIndexed { i, col ->
                val isLastCol = i == cols.lastIndex
                val basePaint = if (isLastCol) paintCellBold else paintCell
                val p = Paint(basePaint).apply {
                    textAlign = col.align
                    color = if (isLastCol && amountColor != null) amountColor else Color.parseColor("#0F172A")
                }
                val drawX = when (col.align) {
                    Paint.Align.RIGHT -> colX + col.width - 4f
                    Paint.Align.CENTER -> colX + col.width / 2f
                    else -> colX + 4f
                }
                val lines = wrappedCells[i]
                lines.forEachIndexed { lineIdx, lineText ->
                    val baselineY = cursorY + 10f + (lineIdx * lineHeight)
                    canvas.drawText(lineText, drawX, baselineY, p)
                }
                colX += col.width
            }

            paintStroke.color = Color.parseColor("#E2E8F0")
            canvas.drawLine(MARGIN_X, cursorY + rowHeight, MARGIN_X + CONTENT_WIDTH, cursorY + rowHeight, paintStroke)
            cursorY += rowHeight
        }

        fun drawTableTotalRow(leftLabel: String, rightValue: String, accentColor: Int) {
            val h = 18.5f
            ensureSpace(h + 4f, repeatHeader = true)
            paintBg.color = Color.parseColor("#F1F5F9")
            canvas.drawRect(MARGIN_X, cursorY, MARGIN_X + CONTENT_WIDTH, cursorY + h, paintBg)

            val leftP = Paint(paintCellBold).apply {
                color = Color.parseColor("#0F172A")
                textSize = 7.7f
            }
            val rightP = Paint(paintMonoBold).apply {
                color = accentColor
                textSize = 8.2f
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText(ellipsize(leftLabel, leftP, CONTENT_WIDTH - 108f), MARGIN_X + 5f, cursorY + 12.2f, leftP)
            canvas.drawText(rightValue, MARGIN_X + CONTENT_WIDTH - 4f, cursorY + 12.2f, rightP)

            canvas.drawLine(MARGIN_X, cursorY + h - 2.0f, MARGIN_X + CONTENT_WIDTH, cursorY + h - 2.0f, paintDoubleRule)
            canvas.drawLine(MARGIN_X, cursorY + h, MARGIN_X + CONTENT_WIDTH, cursorY + h, paintDoubleRule)
            cursorY += h
        }

        fun finishLastPage() {
            currentPage?.let { page ->
                drawPageFooter()
                pdfDocument.finishPage(page)
                currentPage = null
            }
        }

        private fun ensureSpace(heightNeeded: Float, repeatHeader: Boolean) {
            if (cursorY + heightNeeded <= CONTENT_BOTTOM) return
            finishLastPage()
            beginNewRawPage()
            drawContinuationHeader()
            if (repeatHeader) {
                activeColumns?.let { drawColumnHeaderRow(it) }
            }
        }

        private fun beginNewRawPage() {
            totalPages += 1
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, totalPages).create()
            val page = pdfDocument.startPage(pageInfo)
            currentPage = page
            canvas = page.canvas
            paintBg.color = Color.WHITE
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), paintBg)
            cursorY = MARGIN_TOP
        }

        private fun drawContinuationHeader() {
            paintBg.color = Color.parseColor("#0F172A")
            canvas.drawRect(MARGIN_X, cursorY, MARGIN_X + CONTENT_WIDTH, cursorY + 2.2f, paintBg)
            cursorY += 10f
            val pLeft = Paint(paintSectionTitle).apply {
                color = Color.parseColor("#0F172A")
                textSize = 8.4f
            }
            val pRight = Paint(paintSubtitle).apply {
                textAlign = Paint.Align.RIGHT
                textSize = 7.6f
            }
            canvas.drawText("ESTADOS FINANCIEROS — $periodTitle", MARGIN_X, cursorY + 4f, pLeft)
            canvas.drawText("Página $totalPages", MARGIN_X + CONTENT_WIDTH, cursorY + 4f, pRight)
            cursorY += 9f
            paintStroke.color = Color.parseColor("#CBD5E1")
            canvas.drawLine(MARGIN_X, cursorY, MARGIN_X + CONTENT_WIDTH, cursorY, paintStroke)
            cursorY += 8f
        }

        private fun drawPageFooter() {
            val footerY = PAGE_HEIGHT - 20f
            paintStroke.color = Color.parseColor("#CBD5E1")
            canvas.drawLine(MARGIN_X, footerY - 9f, MARGIN_X + CONTENT_WIDTH, footerY - 9f, paintStroke)

            val pLeft = Paint(paintFooter).apply { textAlign = Paint.Align.LEFT }
            val pRight = Paint(paintFooter).apply {
                textAlign = Paint.Align.RIGHT
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText("$periodTitle • $generatedAtStr", MARGIN_X, footerY, pLeft)
            canvas.drawText("Página $totalPages", MARGIN_X + CONTENT_WIDTH, footerY, pRight)
        }

        private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
            if (maxWidth <= 4f || text.isEmpty()) return ""
            if (paint.measureText(text) <= maxWidth) return text
            val ellipsis = "…"
            val targetW = (maxWidth - paint.measureText(ellipsis)).coerceAtLeast(1f)
            var end = text.length
            while (end > 0 && paint.measureText(text, 0, end) > targetW) {
                end--
            }
            return if (end <= 0) ellipsis else text.substring(0, end).trimEnd() + ellipsis
        }

        private fun wrapText(text: String, paint: Paint, maxWidth: Float, maxLines: Int): List<String> {
            val cleaned = text.replace("\n", " ").replace(Regex("\\s+"), " ").trim()
            if (cleaned.isEmpty()) return listOf("")
            if (paint.measureText(cleaned) <= maxWidth || maxLines <= 1) {
                return listOf(ellipsize(cleaned, paint, maxWidth))
            }
            val words = cleaned.split(" ")
            val lines = mutableListOf<String>()
            var current = StringBuilder()

            for (i in words.indices) {
                val word = words[i]
                val candidate = if (current.isEmpty()) word else "$current $word"
                if (paint.measureText(candidate) <= maxWidth) {
                    current.clear()
                    current.append(candidate)
                } else {
                    if (lines.size == maxLines - 1) {
                        val remaining = (if (current.isEmpty()) "" else "$current ") +
                            words.subList(i, words.size).joinToString(" ")
                        lines.add(ellipsize(remaining, paint, maxWidth))
                        return lines
                    }
                    if (current.isNotEmpty()) {
                        lines.add(current.toString())
                        current = StringBuilder(word)
                    } else {
                        lines.add(ellipsize(word, paint, maxWidth))
                    }
                }
            }
            if (current.isNotEmpty() && lines.size < maxLines) {
                lines.add(ellipsize(current.toString(), paint, maxWidth))
            }
            return lines.ifEmpty { listOf("") }
        }
    }

    private fun formatMoney(amount: Double): String {
        return "$${LedgerViewModel.formatAmount(amount)}"
    }

    private fun formatSignedMoney(amount: Double): String {
        return when {
            amount > 0.004 -> "+$${LedgerViewModel.formatAmount(amount)}"
            amount < -0.004 -> "-$${LedgerViewModel.formatAmount(abs(amount))}"
            else -> "$0.00"
        }
    }

    private fun formatAccountingAmount(amount: Double): String {
        return if (amount < -0.004) {
            "($${LedgerViewModel.formatAmount(abs(amount))})"
        } else {
            "$${LedgerViewModel.formatAmount(abs(amount))}"
        }
    }

    private fun formatDays(days: Double): String {
        return if (days % 1.0 == 0.0) {
            days.toLong().toString()
        } else {
            String.format(Locale.US, "%.1f", days)
        }
    }
}
