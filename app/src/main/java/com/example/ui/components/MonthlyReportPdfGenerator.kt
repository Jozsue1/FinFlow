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
 * Generates a print-ready, multi-page US Letter (Carta) PDF accounting report
 * for physical archiving, including executive KPIs, account balances, category breakdowns,
 * and itemized tables for incomes, expenses, paid/active payment plans, contributions, and payroll.
 */
object MonthlyReportPdfGenerator {

    private const val PAGE_WIDTH = 612
    private const val PAGE_HEIGHT = 792
    private const val MARGIN_X = 30f
    private const val MARGIN_TOP = 30f
    private const val MARGIN_BOTTOM = 42f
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
        val payrollRecords: List<PayrollRecord>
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

    private data class ColumnSpec(
        val title: String,
        val width: Float,
        val align: Paint.Align = Paint.Align.LEFT
    )

    fun generateMonthlyPdfReport(
        context: Context,
        payload: PdfReportPayload
    ): GeneratedPdfResult {
        val esLocale = Locale("es", "MX")
        val dateShortFmt = SimpleDateFormat("dd/MM/yy", esLocale)
        val generatedAtStr = SimpleDateFormat("dd MMM yyyy, HH:mm", esLocale).format(Date())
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

        // Executive Totals
        val totalIncomes = sortedIncomes.sumOf { it.amount }
        val totalExpenses = sortedExpenses.sumOf { it.amount }
        val totalExpensesPaid = sortedExpenses.filter { it.paymentStatus == PaymentStatus.PAID.name }.sumOf { it.amount }
        val totalExpensesPending = sortedExpenses.filter { it.paymentStatus == PaymentStatus.PENDING.name }.sumOf { it.amount }
        val netBalance = totalIncomes - totalExpenses
        val marginPct = if (totalIncomes > 0.0) (netBalance / totalIncomes) * 100.0 else 0.0
        val totalPaidPlansAmount = paidPlansInPeriod.sumOf { maxOf(it.paidAmount, it.plan.totalAmount) }
        val totalContribsAmount = periodContributions.sumOf { it.contribution.amount }
        val totalContribsEnCaja = periodContributions.filter { it.status == ContributionStatus.EN_CAJA }.sumOf { it.contribution.amount }
        val totalContribsPagado = periodContributions.filter { it.status == ContributionStatus.PAGADO }.sumOf { it.contribution.amount }
        val totalPayrollPaid = periodPayrolls.sumOf { it.netPay }
        val totalGorditasSold = sortedIncomes.sumOf { it.gorditasSold }

        val pdfDocument = PdfDocument()
        val writer = PdfPageWriter(
            pdfDocument = pdfDocument,
            periodTitle = periodTitle,
            generatedAtStr = generatedAtStr
        )

        try {
            writer.startFirstPage(
                title = if (isAnnual) "REPORTE FINANCIERO ANUAL" else "REPORTE FINANCIERO MENSUAL",
                periodTitle = periodTitle,
                generatedAtStr = generatedAtStr
            )

            // -----------------------------------------------------------------
            // EXECUTIVE SUMMARY KPI STRIP
            // -----------------------------------------------------------------
            writer.drawKpiGrid(
                items = listOf(
                    KpiBox(
                        label = "TOTAL INGRESOS",
                        value = formatMoney(totalIncomes),
                        subtext = "${sortedIncomes.size} mov." + if (totalGorditasSold > 0L) " • $totalGorditasSold pzas" else "",
                        accentColor = Color.parseColor("#047857"),
                        bgColor = Color.parseColor("#ECFDF5")
                    ),
                    KpiBox(
                        label = "TOTAL GASTOS",
                        value = formatMoney(totalExpenses),
                        subtext = "${sortedExpenses.size} mov." + if (totalExpensesPending > 0.009) " • Pend: ${formatMoney(totalExpensesPending)}" else " • Todo pagado",
                        accentColor = Color.parseColor("#B91C1C"),
                        bgColor = Color.parseColor("#FEF2F2")
                    ),
                    KpiBox(
                        label = "BALANCE NETO",
                        value = (if (netBalance >= 0) "+" else "-") + formatMoney(abs(netBalance)),
                        subtext = "Margen: ${String.format(Locale.US, "%.1f%%", marginPct)}",
                        accentColor = if (netBalance >= 0) Color.parseColor("#0369A1") else Color.parseColor("#BE123C"),
                        bgColor = if (netBalance >= 0) Color.parseColor("#F0F9FF") else Color.parseColor("#FFF1F2")
                    ),
                    KpiBox(
                        label = "CUENTAS Y APORTES",
                        value = formatMoney(totalPaidPlansAmount),
                        subtext = "${paidPlansInPeriod.size} pagadas • Aportes: ${formatMoney(totalContribsAmount)}",
                        accentColor = Color.parseColor("#6D28D9"),
                        bgColor = Color.parseColor("#F5F3FF")
                    )
                )
            )

            // -----------------------------------------------------------------
            // SUMMARY BY CATEGORY (Compact side-by-side or stacked summary)
            // -----------------------------------------------------------------
            val incomeByCat = sortedIncomes
                .groupBy { it.category.ifBlank { "Otros Ingresos" } }
                .entries
                .map { (cat, list) -> Triple(cat, list.size, list.sumOf { it.amount }) }
                .sortedByDescending { it.third }
            val expenseByCat = sortedExpenses
                .groupBy { it.category.ifBlank { "Otros Gastos" } }
                .entries
                .map { (cat, list) -> Triple(cat, list.size, list.sumOf { it.amount }) }
                .sortedByDescending { it.third }

            if (incomeByCat.isNotEmpty() || expenseByCat.isNotEmpty()) {
                writer.drawSectionHeader(
                    title = "RESUMEN POR CATEGORÍA",
                    subtitle = "Distribución acumulada del periodo",
                    accentColor = Color.parseColor("#0F172A"),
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
                        amountColor = Color.parseColor("#047857")
                    )
                }
                expenseByCat.forEachIndexed { idx, (cat, count, sum) ->
                    val pct = if (totalExpenses > 0.0) (sum / totalExpenses) * 100.0 else 0.0
                    writer.drawTableRow(
                        cells = listOf("Gasto", cat, count.toString(), String.format(Locale.US, "%.1f%%", pct), formatMoney(sum)),
                        isZebra = (incomeByCat.size + idx) % 2 == 1,
                        amountColor = Color.parseColor("#B91C1C")
                    )
                }
                writer.endTable()
            }

            // -----------------------------------------------------------------
            // ACCOUNT BALANCES SNAPSHOT
            // -----------------------------------------------------------------
            if (payload.accounts.isNotEmpty()) {
                writer.drawSectionHeader(
                    title = "SALDOS EN CUENTAS Y CAJAS",
                    subtitle = "Estado actual de cuentas registradas",
                    accentColor = Color.parseColor("#0369A1"),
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
                        amountColor = if (accUi.availableBalance >= 0) Color.parseColor("#0F172A") else Color.parseColor("#B91C1C")
                    )
                }
                val totalAvail = payload.accounts.sumOf { it.availableBalance }
                writer.drawTableTotalRow(
                    leftLabel = "TOTAL DISPONIBLE EN CUENTAS (${payload.accounts.size})",
                    rightValue = formatMoney(totalAvail),
                    accentColor = Color.parseColor("#0369A1")
                )
                writer.endTable()
            }

            // -----------------------------------------------------------------
            // SECTION 1: DETAILED INCOMES
            // -----------------------------------------------------------------
            writer.drawSectionHeader(
                title = "1. REGISTRO DETALLADO DE INGRESOS",
                subtitle = "${sortedIncomes.size} registros • Total: ${formatMoney(totalIncomes)}",
                accentColor = Color.parseColor("#047857"),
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
                        if (tx.reason.isNotBlank()) add(tx.reason.trim())
                        if (tx.details.isNotBlank()) add(translateUnitsInText(tx.details.trim()))
                        if (tx.deductedExpenseAmount > 0.009) {
                            val dedLabel = tx.linkedExpenseReason.ifBlank { "Descuento" }
                            add("Desc. $dedLabel: -${formatMoney(tx.deductedExpenseAmount)}")
                        }
                    }.joinToString(" | ").ifBlank { "—" }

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
                        amountColor = Color.parseColor("#047857")
                    )
                }
                val gordLabel = if (totalGorditasSold > 0L) " • $totalGorditasSold piezas" else ""
                writer.drawTableTotalRow(
                    leftLabel = "TOTAL INGRESOS (${sortedIncomes.size} registros$gordLabel)",
                    rightValue = formatMoney(totalIncomes),
                    accentColor = Color.parseColor("#047857")
                )
                writer.endTable()
            }

            // -----------------------------------------------------------------
            // SECTION 2: DETAILED EXPENSES
            // -----------------------------------------------------------------
            writer.drawSectionHeader(
                title = "2. REGISTRO DETALLADO DE GASTOS Y EGRESOS",
                subtitle = "${sortedExpenses.size} registros • Pagado: ${formatMoney(totalExpensesPaid)} • Pendiente: ${formatMoney(totalExpensesPending)}",
                accentColor = Color.parseColor("#B91C1C"),
                bgColor = Color.parseColor("#FEF2F2")
            )
            if (sortedExpenses.isEmpty()) {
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
                sortedExpenses.forEachIndexed { idx, tx ->
                    val conceptParts = buildList {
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
                        if (tx.reason.isNotBlank()) add(tx.reason.trim())
                        if (tx.details.isNotBlank()) add(translateUnitsInText(tx.details.trim()))
                    }.distinct().joinToString(" | ").ifBlank { tx.category.ifBlank { "Gasto" } }

                    val isPending = tx.paymentStatus == PaymentStatus.PENDING.name
                    val statusLabel = if (isPending) "Pendiente" else "Pagado"

                    writer.drawTableRow(
                        cells = listOf(
                            dateShortFmt.format(Date(tx.dateMillis)),
                            tx.category.ifBlank { "General" },
                            conceptParts,
                            statusLabel,
                            formatMoney(tx.amount)
                        ),
                        isZebra = idx % 2 == 1,
                        amountColor = if (isPending) Color.parseColor("#B45309") else Color.parseColor("#B91C1C")
                    )
                }
                writer.drawTableTotalRow(
                    leftLabel = "TOTAL GASTOS (${sortedExpenses.size} reg. • Pagado: ${formatMoney(totalExpensesPaid)} • Pend: ${formatMoney(totalExpensesPending)})",
                    rightValue = formatMoney(totalExpenses),
                    accentColor = Color.parseColor("#B91C1C")
                )
                writer.endTable()
            }

            // -----------------------------------------------------------------
            // SECTION 3: PAYMENT PLANS / ACCOUNTS (PAID & ACTIVE IN PERIOD)
            // -----------------------------------------------------------------
            writer.drawSectionHeader(
                title = "3. CUENTAS Y PLANES DE PAGO DEL PERIODO",
                subtitle = "${paidPlansInPeriod.size} pagadas (${formatMoney(totalPaidPlansAmount)}) • ${activePlansInPeriod.size} activas/pendientes",
                accentColor = Color.parseColor("#1D4ED8"),
                bgColor = Color.parseColor("#EFF6FF")
            )
            if (periodPlans.isEmpty()) {
                writer.drawEmptyNotice("Sin cuentas o planes de pago con vencimiento o liquidación en este periodo.")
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
                        amountColor = if (planUi.isMarkedAsPaid) Color.parseColor("#047857") else Color.parseColor("#1D4ED8")
                    )
                }
                val totalPlansTarget = periodPlans.sumOf { it.plan.totalAmount }
                writer.drawTableTotalRow(
                    leftLabel = "TOTAL CUENTAS (${periodPlans.size} • Liquidadas: ${formatMoney(totalPaidPlansAmount)})",
                    rightValue = formatMoney(totalPlansTarget),
                    accentColor = Color.parseColor("#1D4ED8")
                )
                writer.endTable()
            }

            // -----------------------------------------------------------------
            // SECTION 4: CONTRIBUTIONS / ABONOS
            // -----------------------------------------------------------------
            writer.drawSectionHeader(
                title = "4. DETALLE DE APORTACIONES Y ABONOS",
                subtitle = "${periodContributions.size} aportaciones • En Caja: ${formatMoney(totalContribsEnCaja)} • Pagado: ${formatMoney(totalContribsPagado)}",
                accentColor = Color.parseColor("#6D28D9"),
                bgColor = Color.parseColor("#F5F3FF")
            )
            if (periodContributions.isEmpty()) {
                writer.drawEmptyNotice("Sin aportaciones o abonos registrados en este periodo.")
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
                        amountColor = Color.parseColor("#6D28D9")
                    )
                }
                writer.drawTableTotalRow(
                    leftLabel = "TOTAL APORTACIONES (${periodContributions.size} mov. • En caja: ${formatMoney(totalContribsEnCaja)} • Pagado: ${formatMoney(totalContribsPagado)})",
                    rightValue = formatMoney(totalContribsAmount),
                    accentColor = Color.parseColor("#6D28D9")
                )
                writer.endTable()
            }

            // -----------------------------------------------------------------
            // SECTION 5: PAYROLL RECORDS
            // -----------------------------------------------------------------
            writer.drawSectionHeader(
                title = "5. DETALLE DE NÓMINA Y RECIBOS DE EMPLEADOS",
                subtitle = "${periodPayrolls.size} recibos • Total pagado: ${formatMoney(totalPayrollPaid)}",
                accentColor = Color.parseColor("#B45309"),
                bgColor = Color.parseColor("#FFFBEB")
            )
            if (periodPayrolls.isEmpty()) {
                writer.drawEmptyNotice("Sin recibos de nómina registrados en este periodo.")
            } else {
                val payrollCols = listOf(
                    ColumnSpec("Fecha / Sem.", 78f),
                    ColumnSpec("Empleado (Puesto)", 152f),
                    ColumnSpec("Días / Base", 104f, Paint.Align.RIGHT),
                    ColumnSpec("Bonos / Desc.", 130f, Paint.Align.RIGHT),
                    ColumnSpec("Neto Pagado", 88f, Paint.Align.RIGHT)
                )
                writer.beginTable(payrollCols)
                periodPayrolls.forEachIndexed { idx, rec ->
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

                    writer.drawTableRow(
                        cells = listOf(
                            dateWeek,
                            empLabel,
                            daysBase,
                            bonusDed,
                            formatMoney(rec.netPay)
                        ),
                        isZebra = idx % 2 == 1,
                        amountColor = Color.parseColor("#B45309")
                    )
                }
                writer.drawTableTotalRow(
                    leftLabel = "TOTAL NÓMINA PAGADA (${periodPayrolls.size} recibos)",
                    rightValue = formatMoney(totalPayrollPaid),
                    accentColor = Color.parseColor("#B45309")
                )
                writer.endTable()
            }

            // -----------------------------------------------------------------
            // ARCHIVE SIGNATURE BLOCK
            // -----------------------------------------------------------------
            writer.drawArchiveSignatureBlock(generatedAtStr)

            writer.finishLastPage()

            val dir = File(context.cacheDir, "shared_reports").apply { mkdirs() }
            val safeMonth = payload.monthName
                .replace(Regex("[^A-Za-z0-9_\\-]"), "_")
                .ifBlank { "Periodo" }
            val fileName = "Reporte_Mensual_${safeMonth}_${payload.year}.pdf"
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
        private val paintTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 15.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val paintSubtitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        private val paintSectionTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val paintSectionSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 7.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        private val paintTableHeader = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 7.8f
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
        private val paintFooter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 7.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        fun startFirstPage(title: String, periodTitle: String, generatedAtStr: String) {
            beginNewRawPage()

            // Crisp top accent bar
            paintBg.color = Color.parseColor("#047857")
            canvas.drawRect(MARGIN_X, cursorY, MARGIN_X + CONTENT_WIDTH, cursorY + 4f, paintBg)
            cursorY += 14f

            // Title & Period letterhead
            canvas.drawText(title, MARGIN_X, cursorY + 11f, paintTitle)
            val rightMeta = Paint(paintSubtitle).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText("Generado: $generatedAtStr", MARGIN_X + CONTENT_WIDTH, cursorY + 4f, rightMeta)
            val periodPaint = Paint(paintSectionTitle).apply {
                color = Color.parseColor("#047857")
                textSize = 10.5f
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText("PERIODO: $periodTitle", MARGIN_X + CONTENT_WIDTH, cursorY + 17f, periodPaint)

            cursorY += 16f
            canvas.drawText(
                "Estado Financiero Detallado para Impresión y Resguardo Físico",
                MARGIN_X,
                cursorY + 8f,
                paintSubtitle
            )
            cursorY += 16f

            // Hairline divider
            paintStroke.color = Color.parseColor("#CBD5E1")
            canvas.drawLine(MARGIN_X, cursorY, MARGIN_X + CONTENT_WIDTH, cursorY, paintStroke)
            cursorY += 10f
        }

        fun drawKpiGrid(items: List<KpiBox>) {
            val boxHeight = 52f
            ensureSpace(boxHeight + 10f, repeatHeader = false)
            val gap = 8f
            val boxWidth = (CONTENT_WIDTH - gap * (items.size - 1)) / items.size

            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 7.0f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 11.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#475569")
                textSize = 6.7f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }

            items.forEachIndexed { idx, kpi ->
                val left = MARGIN_X + idx * (boxWidth + gap)
                val rect = RectF(left, cursorY, left + boxWidth, cursorY + boxHeight)
                paintBg.color = kpi.bgColor
                canvas.drawRoundRect(rect, 6f, 6f, paintBg)
                paintStroke.color = Color.parseColor("#CBD5E1")
                canvas.drawRoundRect(rect, 6f, 6f, paintStroke)

                // Left accent stripe
                paintBg.color = kpi.accentColor
                canvas.drawRoundRect(RectF(left, cursorY, left + 3.5f, cursorY + boxHeight), 2f, 2f, paintBg)

                val padX = left + 9f
                val maxW = boxWidth - 13f
                labelPaint.color = kpi.accentColor
                canvas.drawText(ellipsize(kpi.label, labelPaint, maxW), padX, cursorY + 13f, labelPaint)

                valPaint.color = Color.parseColor("#0F172A")
                canvas.drawText(ellipsize(kpi.value, valPaint, maxW), padX, cursorY + 30f, valPaint)

                canvas.drawText(ellipsize(kpi.subtext, subPaint, maxW), padX, cursorY + 44f, subPaint)
            }
            cursorY += boxHeight + 12f
        }

        fun drawSectionHeader(title: String, subtitle: String, accentColor: Int, bgColor: Int) {
            val headerHeight = 26f
            // Reserve enough space for section header + table header + at least 1 row
            ensureSpace(headerHeight + 38f, repeatHeader = false)
            val rect = RectF(MARGIN_X, cursorY, MARGIN_X + CONTENT_WIDTH, cursorY + headerHeight)
            paintBg.color = bgColor
            canvas.drawRoundRect(rect, 4f, 4f, paintBg)

            paintBg.color = accentColor
            canvas.drawRect(MARGIN_X, cursorY, MARGIN_X + 3.5f, cursorY + headerHeight, paintBg)

            paintSectionTitle.color = accentColor
            canvas.drawText(title, MARGIN_X + 9f, cursorY + 11.5f, paintSectionTitle)
            canvas.drawText(ellipsize(subtitle, paintSectionSub, CONTENT_WIDTH - 16f), MARGIN_X + 9f, cursorY + 21.5f, paintSectionSub)
            cursorY += headerHeight + 4f
        }

        fun drawEmptyNotice(text: String) {
            ensureSpace(20f, repeatHeader = false)
            canvas.drawText(text, MARGIN_X + 6f, cursorY + 11f, paintSubtitle)
            cursorY += 20f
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
            val h = 17f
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
                canvas.drawText(ellipsize(col.title, p, col.width - 8f), drawX, cursorY + 11.5f, p)
                colX += col.width
            }
            cursorY += h
        }

        fun drawTableRow(
            cells: List<String>,
            isZebra: Boolean,
            amountColor: Int = Color.parseColor("#0F172A")
        ) {
            val cols = activeColumns ?: return
            val wrappedCells = cols.mapIndexed { idx, col ->
                val raw = cells.getOrElse(idx) { "" }
                val isLastCol = idx == cols.lastIndex
                val p = if (isLastCol) paintCellBold else paintCell
                wrapText(raw, p, col.width - 8f, maxLines = 2)
            }
            val maxLines = (wrappedCells.maxOfOrNull { it.size } ?: 1).coerceAtLeast(1)
            val lineHeight = 9.8f
            val rowHeight = 6f + maxLines * lineHeight

            ensureSpace(rowHeight, repeatHeader = true)

            if (isZebra) {
                paintBg.color = Color.parseColor("#F8FAFC")
                canvas.drawRect(MARGIN_X, cursorY, MARGIN_X + CONTENT_WIDTH, cursorY + rowHeight, paintBg)
            }

            var colX = MARGIN_X
            cols.forEachIndexed { idx, col ->
                val isLastCol = idx == cols.lastIndex
                val p = Paint(if (isLastCol) paintCellBold else paintCell).apply {
                    textAlign = col.align
                    if (isLastCol) color = amountColor
                }
                val drawX = when (col.align) {
                    Paint.Align.RIGHT -> colX + col.width - 4f
                    Paint.Align.CENTER -> colX + col.width / 2f
                    else -> colX + 4f
                }
                val lines = wrappedCells[idx]
                lines.forEachIndexed { lineIdx, lineText ->
                    val baselineY = cursorY + 10.5f + lineIdx * lineHeight
                    canvas.drawText(lineText, drawX, baselineY, p)
                }
                colX += col.width
            }

            // Bottom subtle row border
            paintStroke.color = Color.parseColor("#E2E8F0")
            canvas.drawLine(MARGIN_X, cursorY + rowHeight, MARGIN_X + CONTENT_WIDTH, cursorY + rowHeight, paintStroke)
            cursorY += rowHeight
        }

        fun drawTableTotalRow(leftLabel: String, rightValue: String, accentColor: Int) {
            val h = 19f
            ensureSpace(h, repeatHeader = true)
            paintBg.color = Color.parseColor("#F1F5F9")
            canvas.drawRect(MARGIN_X, cursorY, MARGIN_X + CONTENT_WIDTH, cursorY + h, paintBg)

            paintStroke.color = accentColor
            canvas.drawLine(MARGIN_X, cursorY, MARGIN_X + CONTENT_WIDTH, cursorY, paintStroke)

            val leftP = Paint(paintCellBold).apply {
                color = Color.parseColor("#0F172A")
                textSize = 7.8f
            }
            val rightP = Paint(paintCellBold).apply {
                color = accentColor
                textSize = 8.4f
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText(ellipsize(leftLabel, leftP, CONTENT_WIDTH - 105f), MARGIN_X + 5f, cursorY + 12.5f, leftP)
            canvas.drawText(rightValue, MARGIN_X + CONTENT_WIDTH - 4f, cursorY + 12.5f, rightP)

            paintStroke.color = Color.parseColor("#CBD5E1")
            canvas.drawLine(MARGIN_X, cursorY + h, MARGIN_X + CONTENT_WIDTH, cursorY + h, paintStroke)
            cursorY += h
        }

        fun drawArchiveSignatureBlock(generatedAtStr: String) {
            ensureSpace(56f, repeatHeader = false)
            cursorY += 10f
            paintStroke.color = Color.parseColor("#CBD5E1")
            canvas.drawLine(MARGIN_X, cursorY, MARGIN_X + CONTENT_WIDTH, cursorY, paintStroke)
            cursorY += 16f

            val labelP = Paint(paintSubtitle).apply { textSize = 7.8f }
            canvas.drawText("Revisado / Resguardado por: _____________________________________", MARGIN_X, cursorY + 10f, labelP)
            canvas.drawText("Fecha de archivo: ______ / ______ / ________", MARGIN_X + 335f, cursorY + 10f, labelP)
            cursorY += 22f
            canvas.drawText(
                "Documento generado automáticamente el $generatedAtStr para control contable y archivo físico.",
                MARGIN_X,
                cursorY + 6f,
                paintFooter
            )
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
            paintBg.color = Color.parseColor("#047857")
            canvas.drawRect(MARGIN_X, cursorY, MARGIN_X + CONTENT_WIDTH, cursorY + 2.5f, paintBg)
            cursorY += 10f
            val pLeft = Paint(paintSectionTitle).apply {
                color = Color.parseColor("#0F172A")
                textSize = 8.5f
            }
            val pRight = Paint(paintSubtitle).apply {
                textAlign = Paint.Align.RIGHT
                textSize = 7.8f
            }
            canvas.drawText("REPORTE FINANCIERO — $periodTitle (Continuación)", MARGIN_X, cursorY + 4f, pLeft)
            canvas.drawText("Página $totalPages", MARGIN_X + CONTENT_WIDTH, cursorY + 4f, pRight)
            cursorY += 9f
            paintStroke.color = Color.parseColor("#CBD5E1")
            canvas.drawLine(MARGIN_X, cursorY, MARGIN_X + CONTENT_WIDTH, cursorY, paintStroke)
            cursorY += 8f
        }

        private fun drawPageFooter() {
            val footerY = PAGE_HEIGHT - 22f
            paintStroke.color = Color.parseColor("#CBD5E1")
            canvas.drawLine(MARGIN_X, footerY - 10f, MARGIN_X + CONTENT_WIDTH, footerY - 10f, paintStroke)

            val pLeft = Paint(paintFooter).apply { textAlign = Paint.Align.LEFT }
            val pCenter = Paint(paintFooter).apply { textAlign = Paint.Align.CENTER }
            val pRight = Paint(paintFooter).apply {
                textAlign = Paint.Align.RIGHT
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText("Reporte Financiero • $periodTitle", MARGIN_X, footerY, pLeft)
            canvas.drawText("Generado: $generatedAtStr", PAGE_WIDTH / 2f, footerY, pCenter)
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
                val candidate = if (current.isEmpty()) word else "${current} $word"
                if (paint.measureText(candidate) <= maxWidth) {
                    current.clear()
                    current.append(candidate)
                } else {
                    if (lines.size == maxLines - 1) {
                        val remaining = (if (current.isEmpty()) "" else "${current} ") +
                            words.subList(i, words.size).joinToString(" ")
                        lines.add(ellipsize(remaining, paint, maxWidth))
                        return lines
                    }
                    if (current.isNotEmpty()) {
                        lines.add(current.toString())
                        current.clear()
                        current.append(word)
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

    private fun formatMoney(amount: Double): String = "$${LedgerViewModel.formatAmount(amount)}"

    private fun formatDays(days: Double): String {
        return if (days % 1.0 == 0.0) {
            days.toInt().toString()
        } else {
            String.format(Locale.US, "%.1f", days)
        }
    }
}
