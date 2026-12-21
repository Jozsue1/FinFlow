package com.example.data.model

import androidx.compose.runtime.Immutable
import com.example.ui.viewmodel.PaymentPlanUiModel
import java.text.Normalizer
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.round

@Immutable
data class SuautoInstallmentEntry(
    val installmentNumber: Int,
    val actoNumber: Int,
    val dueYear: Int,
    val dueMonth: Int,
    val dueDay: Int,
    val statementDueDateLabel: String,
    val paidDateLabel: String? = null,
    val paidYear: Int? = null,
    val paidMonth: Int? = null,
    val paidDay: Int? = null,
    val cuotaAuto: Double,
    val seguroAuto: Double,
    val seguroVida: Double,
    val gastosAdministrativos: Double,
    val iva: Double,
    val localizador: Double,
    val interesesMoratorios: Double = 0.0,
    val prepaidAppliedInStatement: Double = 0.0,
    val saldoAFavorFactura: Double = 0.0,
    val isPaidInStatement: Boolean = false,
    val promoTag: String = ""
) {
    val deterministicPlanId: String
        get() = "plan_suauto_011622_m${installmentNumber.toString().padStart(2, '0')}"

    val capitalChargesTotal: Double
        get() = round((cuotaAuto + seguroAuto + seguroVida + gastosAdministrativos + iva + localizador) * 100.0) / 100.0

    val consolidatedMonthlyTotal: Double
        get() = round((capitalChargesTotal + interesesMoratorios) * 100.0) / 100.0

    val statementPendingBalance: Double
        get() = if (isPaidInStatement) {
            0.0
        } else {
            round((capitalChargesTotal - prepaidAppliedInStatement).coerceAtLeast(0.0) * 100.0) / 100.0
        }

    val dueDateMillis: Long
        get() = calendarNoonMillis(dueYear, dueMonth, dueDay)

    val paidDateMillis: Long
        get() = if (paidYear != null && paidMonth != null && paidDay != null) {
            calendarNoonMillis(paidYear, paidMonth, paidDay)
        } else {
            dueDateMillis
        }

    val cycleStartDateMillis: Long
        get() = Calendar.getInstance().apply {
            timeInMillis = dueDateMillis
            add(Calendar.MONTH, -1)
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    companion object {
        fun calendarNoonMillis(year: Int, month1Based: Int, day: Int): Long {
            return Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, (month1Based - 1).coerceIn(0, 11))
                set(Calendar.DAY_OF_MONTH, day.coerceIn(1, 31))
                set(Calendar.HOUR_OF_DAY, 12)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }
    }
}

@Immutable
data class SuautoConceptSummary(
    val key: String,
    val label: String,
    val paidAmount: Double,
    val remainingAmount: Double
) {
    val totalAmount: Double
        get() = round((paidAmount + remainingAmount) * 100.0) / 100.0

    val progressFraction: Float
        get() = if (totalAmount > 0.0) (paidAmount / totalAmount).toFloat().coerceIn(0f, 1f) else 0f
}

@Immutable
data class SuautoInstallmentLiveRow(
    val entry: SuautoInstallmentEntry,
    val linkedPlanUi: PaymentPlanUiModel?,
    val isPaid: Boolean,
    val paidAmount: Double,
    val remainingAmount: Double,
    val progressFraction: Float
)

@Immutable
data class SuautoVehicleLiveSummary(
    val contractPlanName: String,
    val groupIntegranteDv: String,
    val vigencia: String,
    val distribuidora: String,
    val pagoExtraordinarioAdjudicacion: Double,
    val interesesMoratoriosPagados: Double,
    val saldoAFavorFactura: Double,
    val bonoSeguroAutomotriz: Double,
    val bonificacionPrimeraMensualidad: Double,
    val totalPaidCapital: Double,
    val totalRemainingCapital: Double,
    val totalContractCapital: Double,
    val paidInstallmentsCount: Int,
    val totalInstallmentsCount: Int,
    val progressFraction: Float,
    val concepts: List<SuautoConceptSummary>,
    val rows: List<SuautoInstallmentLiveRow>,
    val nextDueRow: SuautoInstallmentLiveRow?,
    val missingPastPlansCount: Int
)

/**
 * Verified official SUAUTO statement catalog for:
 * Plan: SV250 SUAUTO EXPRES 60 • Grupo-Integrante-DV: 011622-046-16 • Vigencia: Nov-2025 – Oct-2030.
 *
 * Consolidates each month into a single payment for the Pagos section while preserving the full
 * itemized breakdown (Cuota Auto, Seguro Auto, Seguro Vida, Gastos Adm., IVA, Localizador, Intereses)
 * for the vehicle detail dashboard.
 */
object SuautoStatementCatalog {
    const val DEFAULT_SERIES_GROUP_ID = "grp_suauto_011622_046_16"
    const val CONTRACT_PLAN_NAME = "SV250 SUAUTO EXPRES 60"
    const val GROUP_INTEGRANTE_DV = "011622-046-16"
    const val DISTRIBUIDORA = "Gutiérrez Automotores"
    const val VIGENCIA = "Nov 2025 – Oct 2030"

    // 00/421 Pago Extraordinario (Adjudicación) — 21/11/25, pagado 01/12/25
    const val PAGO_EXTRAORDINARIO_ADJUDICACION = 46110.00
    const val BONO_SEGURO_AUTOMOTRIZ = 8000.00 // PR-197
    const val BONIFICACION_PRIMERA_MENSUALIDAD = 6541.00 // PR-211
    const val SALDO_A_FAVOR_FACTURA = 37500.00 // TPC038/9832728 (Cuotas 56..60)
    const val STANDARD_TOTAL_INSTALLMENTS = 60

    private fun normalize(raw: String): String {
        if (raw.isBlank()) return ""
        val decomposed = Normalizer.normalize(raw.lowercase().trim(), Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun isSuautoAveoVehicle(vehicle: VehicleRecord): Boolean {
        if (vehicle.id == VehicleRecord.DEFAULT_AVEO_ID) return true
        val norm = normalize("${vehicle.make} ${vehicle.model} ${vehicle.financingName} ${vehicle.linkedPlanKeyword}")
        return norm.contains("suauto") || (norm.contains("aveo") && vehicle.year in 2024..2026)
    }

    /**
     * All 61 installments (01/421..61/481) exactly matching the SUAUTO PDF statement.
     * - Months 01..14 are already paid (isPaidInStatement = true).
     * - Month 15/435 (04/01/27) has $5.51 prepaid toward Seguro Auto (pending balance = $10,053.22).
     * - Months 16..55 are standard monthly charges ($10,058.73 consolidated).
     * - Months 56..60 reflect Saldo a Favor Factura ($37,500.00) cancelling capital/gastos/IVA.
     * - Month 61/481 is the final auto insurance installment ($1,818.73).
     */
    val allInstallments: List<SuautoInstallmentEntry> = buildList {
        // --- PAGOS REALIZADOS (01/421 .. 14/434) ---
        add(
            SuautoInstallmentEntry(
                installmentNumber = 1, actoNumber = 421,
                dueYear = 2025, dueMonth = 11, dueDay = 26,
                statementDueDateLabel = "03/12/25",
                paidDateLabel = "26/11/25", paidYear = 2025, paidMonth = 11, paidDay = 26,
                cuotaAuto = 0.00, seguroAuto = 0.00, seguroVida = 170.00,
                gastosAdministrativos = 1083.00, iva = 246.00, localizador = 0.00,
                isPaidInStatement = true, promoTag = "PR-211 Primera Mensualidad"
            )
        )
        add(
            SuautoInstallmentEntry(
                installmentNumber = 2, actoNumber = 422,
                dueYear = 2025, dueMonth = 12, dueDay = 3,
                statementDueDateLabel = "03/12/25",
                paidDateLabel = "05/12/25", paidYear = 2025, paidMonth = 12, paidDay = 5,
                cuotaAuto = 6087.00, seguroAuto = 0.00, seguroVida = 170.00,
                gastosAdministrativos = 1537.00, iva = 246.00, localizador = 0.00,
                isPaidInStatement = true
            )
        )
        add(
            SuautoInstallmentEntry(
                installmentNumber = 3, actoNumber = 423,
                dueYear = 2026, dueMonth = 1, dueDay = 5,
                statementDueDateLabel = "05/01/26",
                paidDateLabel = "05/01/26", paidYear = 2026, paidMonth = 1, paidDay = 5,
                cuotaAuto = 6087.00, seguroAuto = 0.00, seguroVida = 170.00,
                gastosAdministrativos = 1537.00, iva = 246.00, localizador = 0.00,
                interesesMoratorios = 3.00,
                isPaidInStatement = true
            )
        )
        add(
            SuautoInstallmentEntry(
                installmentNumber = 4, actoNumber = 424,
                dueYear = 2026, dueMonth = 2, dueDay = 3,
                statementDueDateLabel = "03/02/26",
                paidDateLabel = "03/02/26", paidYear = 2026, paidMonth = 2, paidDay = 3,
                cuotaAuto = 6087.00, seguroAuto = 0.00, seguroVida = 170.00,
                gastosAdministrativos = 1537.00, iva = 246.00, localizador = 200.00,
                isPaidInStatement = true
            )
        )
        add(
            SuautoInstallmentEntry(
                installmentNumber = 5, actoNumber = 425,
                dueYear = 2026, dueMonth = 3, dueDay = 3,
                statementDueDateLabel = "03/03/26",
                paidDateLabel = "03/03/26", paidYear = 2026, paidMonth = 3, paidDay = 3,
                cuotaAuto = 6087.00, seguroAuto = 144.92, seguroVida = 170.00,
                gastosAdministrativos = 1537.00, iva = 246.00, localizador = 200.00,
                isPaidInStatement = true, promoTag = "Bono Seguro PR-197"
            )
        )
        val paidFullMonths = listOf(
            Triple(6, Triple(2026, 4, 6), "06/04/26"),
            Triple(7, Triple(2026, 5, 4), "04/05/26"),
            Triple(8, Triple(2026, 6, 3), "03/06/26"),
            Triple(9, Triple(2026, 7, 3), "03/07/26"),
            Triple(10, Triple(2026, 8, 3), "03/08/26"),
            Triple(11, Triple(2026, 9, 3), "03/09/26"),
            Triple(12, Triple(2026, 10, 5), "05/10/26"),
            Triple(13, Triple(2026, 11, 3), "03/11/26"),
            Triple(14, Triple(2026, 12, 3), "03/12/26")
        )
        paidFullMonths.forEach { (num, ymd, label) ->
            val (y, m, d) = ymd
            val isM13 = num == 13
            add(
                SuautoInstallmentEntry(
                    installmentNumber = num,
                    actoNumber = 420 + num,
                    dueYear = y, dueMonth = m, dueDay = d,
                    statementDueDateLabel = label,
                    paidDateLabel = if (isM13) "04/11/26" else label,
                    paidYear = y,
                    paidMonth = m,
                    paidDay = if (isM13) 4 else d,
                    cuotaAuto = 6087.00,
                    seguroAuto = 1818.73,
                    seguroVida = 170.00,
                    gastosAdministrativos = 1537.00,
                    iva = 246.00,
                    localizador = 200.00,
                    interesesMoratorios = if (isM13) 19.00 else 0.00,
                    isPaidInStatement = true
                )
            )
        }

        // --- PAGOS POR REALIZAR (15/435 .. 61/481) ---
        add(
            SuautoInstallmentEntry(
                installmentNumber = 15, actoNumber = 435,
                dueYear = 2027, dueMonth = 1, dueDay = 4,
                statementDueDateLabel = "04/01/27",
                cuotaAuto = 6087.00, seguroAuto = 1818.73, seguroVida = 170.00,
                gastosAdministrativos = 1537.00, iva = 246.00, localizador = 200.00,
                prepaidAppliedInStatement = 5.51,
                isPaidInStatement = false
            )
        )

        val standardFutureDates = listOf(
            // 2027 (16..26)
            16 to Triple(2027, 2, 3),
            17 to Triple(2027, 3, 3),
            18 to Triple(2027, 4, 5),
            19 to Triple(2027, 5, 3),
            20 to Triple(2027, 6, 3),
            21 to Triple(2027, 7, 5),
            22 to Triple(2027, 8, 3),
            23 to Triple(2027, 9, 3),
            24 to Triple(2027, 10, 4),
            25 to Triple(2027, 11, 3),
            26 to Triple(2027, 12, 3),
            // 2028 (27..38)
            27 to Triple(2028, 1, 3),
            28 to Triple(2028, 2, 3),
            29 to Triple(2028, 3, 3),
            30 to Triple(2028, 4, 3),
            31 to Triple(2028, 5, 3),
            32 to Triple(2028, 6, 5),
            33 to Triple(2028, 7, 3),
            34 to Triple(2028, 8, 3),
            35 to Triple(2028, 9, 4),
            36 to Triple(2028, 10, 3),
            37 to Triple(2028, 11, 3),
            38 to Triple(2028, 12, 4),
            // 2029 (39..50)
            39 to Triple(2029, 1, 3),
            40 to Triple(2029, 2, 5),
            41 to Triple(2029, 3, 5),
            42 to Triple(2029, 4, 3),
            43 to Triple(2029, 5, 3),
            44 to Triple(2029, 6, 4),
            45 to Triple(2029, 7, 3),
            46 to Triple(2029, 8, 3),
            47 to Triple(2029, 9, 3),
            48 to Triple(2029, 10, 3),
            49 to Triple(2029, 11, 5),
            50 to Triple(2029, 12, 3),
            // 2030 (51..55)
            51 to Triple(2030, 1, 3),
            52 to Triple(2030, 2, 4),
            53 to Triple(2030, 3, 4),
            54 to Triple(2030, 4, 3),
            55 to Triple(2030, 5, 3)
        )
        standardFutureDates.forEach { (num, ymd) ->
            val (y, m, d) = ymd
            val label = "${d.toString().padStart(2, '0')}/${m.toString().padStart(2, '0')}/${(y % 100).toString().padStart(2, '0')}"
            add(
                SuautoInstallmentEntry(
                    installmentNumber = num,
                    actoNumber = 420 + num,
                    dueYear = y, dueMonth = m, dueDay = d,
                    statementDueDateLabel = label,
                    cuotaAuto = 6087.00,
                    seguroAuto = 1818.73,
                    seguroVida = 170.00,
                    gastosAdministrativos = 1537.00,
                    iva = 246.00,
                    localizador = 200.00,
                    isPaidInStatement = false
                )
            )
        }

        // Final reduced months with Saldo a Favor Factura (56..61)
        add(
            SuautoInstallmentEntry(
                installmentNumber = 56, actoNumber = 476,
                dueYear = 2030, dueMonth = 6, dueDay = 3,
                statementDueDateLabel = "03/06/30",
                cuotaAuto = 1850.00, seguroAuto = 1818.73, seguroVida = 170.00,
                gastosAdministrativos = 0.00, iva = 0.00, localizador = 200.00,
                saldoAFavorFactura = 6020.00,
                isPaidInStatement = false
            )
        )
        val insuranceOnlyTail = listOf(
            Triple(57, Triple(2030, 7, 3), 7870.00),
            Triple(58, Triple(2030, 8, 5), 7870.00),
            Triple(59, Triple(2030, 9, 3), 7870.00),
            Triple(60, Triple(2030, 10, 3), 7870.00)
        )
        insuranceOnlyTail.forEach { (num, ymd, credit) ->
            val (y, m, d) = ymd
            val label = "${d.toString().padStart(2, '0')}/${m.toString().padStart(2, '0')}/${(y % 100).toString().padStart(2, '0')}"
            add(
                SuautoInstallmentEntry(
                    installmentNumber = num,
                    actoNumber = 420 + num,
                    dueYear = y, dueMonth = m, dueDay = d,
                    statementDueDateLabel = label,
                    cuotaAuto = 0.00, seguroAuto = 1818.73, seguroVida = 0.00,
                    gastosAdministrativos = 0.00, iva = 0.00, localizador = 200.00,
                    saldoAFavorFactura = credit,
                    isPaidInStatement = false
                )
            )
        }
        add(
            SuautoInstallmentEntry(
                installmentNumber = 61, actoNumber = 481,
                dueYear = 2030, dueMonth = 11, dueDay = 4,
                statementDueDateLabel = "04/11/30",
                cuotaAuto = 0.00, seguroAuto = 1818.73, seguroVida = 0.00,
                gastosAdministrativos = 0.00, iva = 0.00, localizador = 0.00,
                isPaidInStatement = false
            )
        )
    }

    val paidMonthlyInstallments: List<SuautoInstallmentEntry> = allInstallments.filter { it.isPaidInStatement }

    private fun extractYearMonth(millis: Long): Pair<Int, Int> {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return cal.get(Calendar.YEAR) to (cal.get(Calendar.MONTH) + 1)
    }

    /**
     * Checks whether a given [PaymentPlan] in Firestore already represents [entry].
     * Uses deterministic ID first, then exact calendar (year, month) match with disambiguation
     * for Nov/Dec 2025, then installmentNumber + date proximity.
     */
    fun planMatchesEntry(plan: PaymentPlan, entry: SuautoInstallmentEntry): Boolean {
        if (plan.id == entry.deterministicPlanId) return true
        val (pYear, pMonth) = extractYearMonth(plan.dueDateMillis)
        if (pYear == entry.dueYear && pMonth == entry.dueMonth) {
            return true
        }
        // Special case: if user registered month 01/421 with due date 03/12/2025 ($1,499), distinguish by amount
        if (entry.installmentNumber == 1 && pYear == 2025 && pMonth == 12 && abs(plan.totalAmount - 1499.0) <= 50.0) {
            return true
        }
        val dayDiff = abs(plan.dueDateMillis - entry.dueDateMillis) / (24L * 60L * 60L * 1000L)
        if (plan.installmentNumber == entry.installmentNumber.toLong() && dayDiff <= 20L) {
            return true
        }
        return false
    }

    fun computeLiveSummary(
        linkedPlans: List<PaymentPlanUiModel>
    ): SuautoVehicleLiveSummary {
        var cuotaAutoPaid = PAGO_EXTRAORDINARIO_ADJUDICACION
        var cuotaAutoRemaining = 0.0
        var seguroAutoPaid = 0.0
        var seguroAutoRemaining = 0.0
        var seguroVidaPaid = 0.0
        var seguroVidaRemaining = 0.0
        var gastosAdmPaid = 0.0
        var gastosAdmRemaining = 0.0
        var ivaPaid = 0.0
        var ivaRemaining = 0.0
        var localizadorPaid = 0.0
        var localizadorRemaining = 0.0
        var interesesPaid = 0.0

        var paidInstallmentsCount = 0
        var missingPastCount = 0

        val liveRows = allInstallments.map { entry ->
            val matchedPlan = linkedPlans.firstOrNull { planMatchesEntry(it.plan, entry) }
            if (entry.isPaidInStatement && matchedPlan == null) {
                missingPastCount++
            }

            val isSettledInPagos = matchedPlan != null &&
                (matchedPlan.isMarkedAsPaid || matchedPlan.plan.status.equals(PaymentPlanStatus.PAID.name, ignoreCase = true))
            val isSettled = entry.isPaidInStatement || isSettledInPagos

            val totalForRow = entry.consolidatedMonthlyTotal
            val paidForRow: Double
            val remainingForRow: Double
            val fractionForRow: Float

            if (isSettled) {
                paidInstallmentsCount++
                cuotaAutoPaid += entry.cuotaAuto
                seguroAutoPaid += entry.seguroAuto
                seguroVidaPaid += entry.seguroVida
                gastosAdmPaid += entry.gastosAdministrativos
                ivaPaid += entry.iva
                localizadorPaid += entry.localizador
                interesesPaid += entry.interesesMoratorios

                paidForRow = totalForRow
                remainingForRow = 0.0
                fractionForRow = 1f
            } else {
                val prepaidInStatement = entry.prepaidAppliedInStatement.coerceAtLeast(0.0)
                val livePaidInPagos = matchedPlan?.paidAmount?.coerceAtLeast(0.0) ?: 0.0
                val effectivePrepaid = maxOf(prepaidInStatement, livePaidInPagos)
                    .coerceAtMost(entry.capitalChargesTotal)

                // Exact statement behavior: for 15/435 the $5.51 prepaid was applied directly to Seguro Auto
                if (prepaidInStatement > 0.0 && livePaidInPagos <= prepaidInStatement) {
                    seguroAutoPaid += prepaidInStatement
                    seguroAutoRemaining += (entry.seguroAuto - prepaidInStatement).coerceAtLeast(0.0)
                    cuotaAutoRemaining += entry.cuotaAuto
                    seguroVidaRemaining += entry.seguroVida
                    gastosAdmRemaining += entry.gastosAdministrativos
                    ivaRemaining += entry.iva
                    localizadorRemaining += entry.localizador
                } else if (effectivePrepaid > 0.0 && entry.capitalChargesTotal > 0.0) {
                    val ratio = (effectivePrepaid / entry.capitalChargesTotal).coerceIn(0.0, 1.0)
                    cuotaAutoPaid += entry.cuotaAuto * ratio
                    cuotaAutoRemaining += entry.cuotaAuto * (1.0 - ratio)
                    seguroAutoPaid += entry.seguroAuto * ratio
                    seguroAutoRemaining += entry.seguroAuto * (1.0 - ratio)
                    seguroVidaPaid += entry.seguroVida * ratio
                    seguroVidaRemaining += entry.seguroVida * (1.0 - ratio)
                    gastosAdmPaid += entry.gastosAdministrativos * ratio
                    gastosAdmRemaining += entry.gastosAdministrativos * (1.0 - ratio)
                    ivaPaid += entry.iva * ratio
                    ivaRemaining += entry.iva * (1.0 - ratio)
                    localizadorPaid += entry.localizador * ratio
                    localizadorRemaining += entry.localizador * (1.0 - ratio)
                } else {
                    cuotaAutoRemaining += entry.cuotaAuto
                    seguroAutoRemaining += entry.seguroAuto
                    seguroVidaRemaining += entry.seguroVida
                    gastosAdmRemaining += entry.gastosAdministrativos
                    ivaRemaining += entry.iva
                    localizadorRemaining += entry.localizador
                }

                paidForRow = round(effectivePrepaid * 100.0) / 100.0
                remainingForRow = round((entry.capitalChargesTotal - effectivePrepaid).coerceAtLeast(0.0) * 100.0) / 100.0
                fractionForRow = if (entry.capitalChargesTotal > 0.0) {
                    (effectivePrepaid / entry.capitalChargesTotal).toFloat().coerceIn(0f, 1f)
                } else 0f
            }

            SuautoInstallmentLiveRow(
                entry = entry,
                linkedPlanUi = matchedPlan,
                isPaid = isSettled,
                paidAmount = paidForRow,
                remainingAmount = remainingForRow,
                progressFraction = fractionForRow
            )
        }

        val concepts = listOf(
            SuautoConceptSummary("cuota_auto", "Cuota Auto", round2(cuotaAutoPaid), round2(cuotaAutoRemaining)),
            SuautoConceptSummary("seguro_auto", "Seguro Auto", round2(seguroAutoPaid), round2(seguroAutoRemaining)),
            SuautoConceptSummary("gastos_adm", "Gastos Adm.", round2(gastosAdmPaid), round2(gastosAdmRemaining)),
            SuautoConceptSummary("iva", "IVA", round2(ivaPaid), round2(ivaRemaining)),
            SuautoConceptSummary("localizador", "Localizador", round2(localizadorPaid), round2(localizadorRemaining)),
            SuautoConceptSummary("seguro_vida", "Seguro Vida", round2(seguroVidaPaid), round2(seguroVidaRemaining))
        )

        val totalPaidCap = round2(concepts.sumOf { it.paidAmount } + interesesPaid)
        val totalRemainingCap = round2(concepts.sumOf { it.remainingAmount })
        val totalContractCap = round2(totalPaidCap + totalRemainingCap)
        val progress = if (totalContractCap > 0.0) {
            (totalPaidCap / totalContractCap).toFloat().coerceIn(0f, 1f)
        } else 0f

        val nextDue = liveRows.firstOrNull { !it.isPaid }

        return SuautoVehicleLiveSummary(
            contractPlanName = CONTRACT_PLAN_NAME,
            groupIntegranteDv = GROUP_INTEGRANTE_DV,
            vigencia = VIGENCIA,
            distribuidora = DISTRIBUIDORA,
            pagoExtraordinarioAdjudicacion = PAGO_EXTRAORDINARIO_ADJUDICACION,
            interesesMoratoriosPagados = round2(interesesPaid),
            saldoAFavorFactura = SALDO_A_FAVOR_FACTURA,
            bonoSeguroAutomotriz = BONO_SEGURO_AUTOMOTRIZ,
            bonificacionPrimeraMensualidad = BONIFICACION_PRIMERA_MENSUALIDAD,
            totalPaidCapital = totalPaidCap,
            totalRemainingCapital = totalRemainingCap,
            totalContractCapital = totalContractCap,
            paidInstallmentsCount = paidInstallmentsCount,
            totalInstallmentsCount = allInstallments.size,
            progressFraction = progress,
            concepts = concepts,
            rows = liveRows,
            nextDueRow = nextDue,
            missingPastPlansCount = missingPastCount
        )
    }

    private fun round2(v: Double): Double = round(v * 100.0) / 100.0
}
