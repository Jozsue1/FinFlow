package com.example.data.model

import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Individual Point of Sale transaction (or consolidated daily summary after 7 days)
 * stored under /users/{userId}/pos_route_sales/{saleId}.
 *
 * Legacy latitude/longitude/accuracyMeters/hasGpsFix fields are retained as 0.0/false
 * for backwards compatibility with existing Firestore documents.
 */
@Immutable
data class PosRouteSale(
    @DocumentId
    val id: String = "",
    val userId: String = "",
    val posKey: String = "JOSUE",
    val posName: String = "Josué",
    val dateKey: String = "", // yyyy-MM-dd in device local timezone
    val quantity: Long = 1L,
    val unitPrice: Double = 20.0,
    val totalAmount: Double = 20.0,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val accuracyMeters: Double = 0.0,
    val hasGpsFix: Boolean = false,
    val soldAtMillis: Long = 0L,
    val recordedByUid: String = "",
    val recordedByEmail: String = "",
    val recordedByName: String = "",
    /**
     * When true, represents today's Almuerzo deduction for this Point of Sale:
     * totalAmount is 0.0 and quantity is subtracted from remaining daily inventory.
     */
    val lunchEntry: Boolean = false,
    /**
     * When true, represents closing today's shift early with leftover pieces:
     * totalAmount is 0.0 and quantity stores the leftover pieces remaining at closure.
     */
    val dayClosedEntry: Boolean = false,
    /**
     * When true, represents a consolidated daily total created automatically once individual
     * sales for that date are older than 7 days.
     */
    val dailySummaryEntry: Boolean = false,
    /**
     * Manual rounding/discount deducted at checkout (e.g. $66 subtotal - $1 = $65 collected).
     */
    val manualDiscount: Double = 0.0,
    /**
     * Optional metadata stored ONLY on dailySummaryEntry == true documents so Admin Monitor &
     * Ingresos get complete live daily state from 1 single Firestore document per POS per day.
     */
    val summaryLunchPieces: Long = 0L,
    val summaryDayClosed: Boolean = false,
    val summaryLeftoverPieces: Long = 0L,
    val summarySalesCount: Long = 0L,
    val summaryDiscountedCount: Long = 0L,
    @ServerTimestamp
    val createdAt: Timestamp? = null,
    @ServerTimestamp
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(overrideUserId: String = userId): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "userId" to overrideUserId.ifBlank { userId },
            "posKey" to posKey.ifBlank { "JOSUE" }.take(32),
            "posName" to posName.ifBlank { "Josué" }.take(80),
            "dateKey" to dateKey.ifBlank { todayDateKey(soldAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis()) },
            "quantity" to when {
                dayClosedEntry -> quantity.coerceIn(0L, 10_000L)
                dailySummaryEntry -> quantity.coerceIn(0L, 10_000L)
                lunchEntry -> quantity.coerceIn(1L, 50L)
                else -> quantity.coerceIn(1L, 500L)
            },
            "unitPrice" to unitPrice.coerceIn(0.0, 10_000.0),
            "totalAmount" to when {
                lunchEntry || dayClosedEntry -> 0.0
                dailySummaryEntry -> totalAmount.coerceIn(0.0, 500_000.0)
                else -> totalAmount.coerceIn(0.01, 500_000.0)
            },
            "latitude" to 0.0,
            "longitude" to 0.0,
            "accuracyMeters" to 0.0,
            "hasGpsFix" to false,
            "soldAtMillis" to (soldAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis()),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (recordedByUid.isNotBlank()) {
            map["recordedByUid"] = recordedByUid.take(128)
        }
        if (recordedByEmail.isNotBlank()) {
            map["recordedByEmail"] = recordedByEmail.trim().lowercase(Locale.ROOT).take(128)
        }
        if (recordedByName.isNotBlank()) {
            map["recordedByName"] = recordedByName.trim().take(120)
        }
        if (lunchEntry) {
            map["lunchEntry"] = true
        }
        if (dayClosedEntry) {
            map["dayClosedEntry"] = true
        }
        if (dailySummaryEntry) {
            map["dailySummaryEntry"] = true
            map["summaryLunchPieces"] = summaryLunchPieces.coerceIn(0L, 50L)
            map["summaryDayClosed"] = summaryDayClosed
            map["summaryLeftoverPieces"] = summaryLeftoverPieces.coerceIn(0L, 10_000L)
            map["summarySalesCount"] = summarySalesCount.coerceIn(0L, 2_000L)
            map["summaryDiscountedCount"] = summaryDiscountedCount.coerceIn(0L, 2_000L)
        }
        if (!lunchEntry && !dayClosedEntry && manualDiscount > 0.0001) {
            val roundedDiscount = kotlin.math.round(manualDiscount.coerceIn(0.0, 10_000.0) * 100.0) / 100.0
            if (roundedDiscount > 0.0) {
                map["manualDiscount"] = roundedDiscount
            }
        }
        return map
    }

    /**
     * Strict update map for updating an existing dailySummaryEntry document in Firestore
     * without touching immutable userId/posKey/dateKey/createdAt fields.
     */
    fun toDailySummaryUpdateMap(): Map<String, Any> {
        val roundedTotal = kotlin.math.round(totalAmount.coerceIn(0.0, 500_000.0) * 100.0) / 100.0
        val roundedDiscount = kotlin.math.round(manualDiscount.coerceIn(0.0, 10_000.0) * 100.0) / 100.0
        val map = mutableMapOf<String, Any>(
            "quantity" to quantity.coerceIn(0L, 10_000L),
            "unitPrice" to unitPrice.coerceIn(0.0, 10_000.0),
            "totalAmount" to roundedTotal,
            "latitude" to 0.0,
            "longitude" to 0.0,
            "accuracyMeters" to 0.0,
            "hasGpsFix" to false,
            "soldAtMillis" to (soldAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis()),
            "lunchEntry" to false,
            "dayClosedEntry" to false,
            "dailySummaryEntry" to true,
            "manualDiscount" to roundedDiscount,
            "summaryLunchPieces" to summaryLunchPieces.coerceIn(0L, 50L),
            "summaryDayClosed" to summaryDayClosed,
            "summaryLeftoverPieces" to summaryLeftoverPieces.coerceIn(0L, 10_000L),
            "summarySalesCount" to summarySalesCount.coerceIn(0L, 2_000L),
            "summaryDiscountedCount" to summaryDiscountedCount.coerceIn(0L, 2_000L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (recordedByUid.isNotBlank()) {
            map["recordedByUid"] = recordedByUid.take(128)
        }
        if (recordedByEmail.isNotBlank()) {
            map["recordedByEmail"] = recordedByEmail.trim().lowercase(Locale.ROOT).take(128)
        }
        if (recordedByName.isNotBlank()) {
            map["recordedByName"] = recordedByName.trim().take(120)
        }
        return map
    }

    companion object {
        fun todayDateKey(nowMillis: Long = System.currentTimeMillis()): String {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            return sdf.format(Date(nowMillis))
        }

        fun dateKeyDaysAgo(daysAgo: Int, nowMillis: Long = System.currentTimeMillis()): String {
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, -daysAgo)
            }
            return todayDateKey(cal.timeInMillis)
        }

        fun lunchDocumentId(posKey: String, dateKey: String): String {
            val cleanPos = posKey.trim().lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "_").ifBlank { "pos" }
            val cleanDate = dateKey.trim().replace(Regex("[^0-9-]+"), "").ifBlank { todayDateKey() }
            return "lunch_${cleanPos}_${cleanDate}".take(64)
        }

        fun dayClosedDocumentId(posKey: String, dateKey: String): String {
            val cleanPos = posKey.trim().lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "_").ifBlank { "pos" }
            val cleanDate = dateKey.trim().replace(Regex("[^0-9-]+"), "").ifBlank { todayDateKey() }
            return "close_${cleanPos}_${cleanDate}".take(64)
        }

        fun dailySummaryDocumentId(posKey: String, dateKey: String): String {
            val cleanPos = posKey.trim().lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "_").ifBlank { "pos" }
            val cleanDate = dateKey.trim().replace(Regex("[^0-9-]+"), "").ifBlank { todayDateKey() }
            return "summary_${cleanPos}_${cleanDate}".take(64)
        }

        /**
         * Aggregates a single day's local individual records into the single daily summary document
         * that gets persisted to Firestore (/users/{ownerUid}/pos_route_sales/summary_{posKey}_{dateKey}).
         */
        fun buildDailySummaryFromLocalRecords(
            ownerUid: String,
            posKey: String,
            posName: String,
            dateKey: String,
            unitPrice: Double,
            recordedByUid: String,
            recordedByEmail: String,
            recordedByName: String,
            dayLocalRecords: List<PosRouteSale>
        ): PosRouteSale {
            val paidSales = dayLocalRecords.filter { !it.lunchEntry && !it.dayClosedEntry && !it.dailySummaryEntry }
            val lunchPieces = dayLocalRecords
                .filter { it.lunchEntry && !it.dayClosedEntry }
                .sumOf { it.quantity }
                .coerceIn(0L, 50L)
            val closeEntry = dayLocalRecords.firstOrNull { it.dayClosedEntry }
            val totalPieces = paidSales.sumOf { it.quantity }.coerceIn(0L, 10_000L)
            val totalRevenue = (kotlin.math.round(paidSales.sumOf { it.totalAmount.coerceAtLeast(0.0) } * 100.0) / 100.0)
                .coerceIn(0.0, 500_000.0)
            val totalDiscount = (kotlin.math.round(paidSales.sumOf { it.manualDiscount.coerceAtLeast(0.0) } * 100.0) / 100.0)
                .coerceIn(0.0, 10_000.0)
            val discountedCount = paidSales.count { it.manualDiscount > 0.005 }.toLong().coerceIn(0L, 2_000L)
            val latestMillis = dayLocalRecords.maxOfOrNull { it.soldAtMillis }
                ?.takeIf { it > 0L }
                ?: System.currentTimeMillis()
            val resolvedUnitPrice = paidSales.firstOrNull { it.unitPrice > 0.0 }?.unitPrice
                ?: unitPrice.coerceIn(0.0, 10_000.0)

            return PosRouteSale(
                id = dailySummaryDocumentId(posKey, dateKey),
                userId = ownerUid,
                posKey = posKey.ifBlank { "JOSUE" }.take(32),
                posName = posName.ifBlank { posKey }.take(80),
                dateKey = dateKey,
                quantity = totalPieces,
                unitPrice = resolvedUnitPrice,
                totalAmount = totalRevenue,
                latitude = 0.0,
                longitude = 0.0,
                accuracyMeters = 0.0,
                hasGpsFix = false,
                soldAtMillis = latestMillis,
                recordedByUid = recordedByUid,
                recordedByEmail = PosEmployeeAccess.normalizeEmail(recordedByEmail),
                recordedByName = recordedByName.trim().ifBlank { posName }.take(120),
                lunchEntry = false,
                dayClosedEntry = false,
                dailySummaryEntry = true,
                manualDiscount = totalDiscount,
                summaryLunchPieces = lunchPieces,
                summaryDayClosed = closeEntry != null,
                summaryLeftoverPieces = closeEntry?.quantity?.coerceIn(0L, 10_000L) ?: 0L,
                summarySalesCount = paidSales.size.toLong().coerceIn(0L, 2_000L),
                summaryDiscountedCount = discountedCount
            )
        }
    }
}

/**
 * Admin-managed Employee POS access directory stored at /pos_employee_access/{lowercaseEmail}.
 * Also carries Admin-edited today breakdown and confirmation lock state so employee POS terminals
 * stay synchronized with Admin's Ingresos edits and lock immediately once Admin confirms the day.
 */
@Immutable
data class PosEmployeeAccess(
    @DocumentId
    val id: String = "",
    val ownerUserId: String = "",
    val employeeId: String = "",
    val employeeName: String = "",
    val employeeEmail: String = "",
    val posKey: String = "",
    val posName: String = "",
    val unitPrice: Double = 20.0,
    val assignedDailyPieces: Long = 0L,
    val assignedDateKey: String = "",
    val isActive: Boolean = true,
    val hasPendingPayroll: Boolean = false,
    val pendingPayrollAmount: Double = 0.0,
    val pendingPayrollCount: Long = 0L,
    val pendingPayrollLabel: String = "",
    val lunchPieces: Long = 0L,
    /** When true for assignedDateKey == today, employee cannot add/edit/delete sales for today. */
    val confirmedLocked: Boolean = false,
    /** When true, Admin has set authoritative sold/lunch/leftover/revenue values for assignedDateKey. */
    val adminOverrideActive: Boolean = false,
    val adminOverrideSoldPieces: Long = 0L,
    val adminOverrideLunchPieces: Long = 0L,
    val adminOverrideLeftoverPieces: Long = 0L,
    val adminOverrideRevenue: Double = 0.0,
    val adminOverrideAtMillis: Long = 0L,
    @ServerTimestamp
    val createdAt: Timestamp? = null,
    @ServerTimestamp
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(overrideOwnerUid: String = ownerUserId): Map<String, Any> {
        val cleanEmail = normalizeEmail(employeeEmail)
        return mapOf(
            "ownerUserId" to overrideOwnerUid.ifBlank { ownerUserId },
            "employeeId" to employeeId.ifBlank { cleanEmail }.take(128),
            "employeeName" to employeeName.trim().ifBlank { "Empleado" }.take(120),
            "employeeEmail" to cleanEmail,
            "posKey" to posKey.trim().ifBlank { "GENERAL" }.take(32),
            "posName" to posName.trim().ifBlank { "Punto de Venta" }.take(80),
            "unitPrice" to unitPrice.coerceIn(0.01, 10_000.0),
            "assignedDailyPieces" to assignedDailyPieces.coerceIn(0L, 10_000L),
            "assignedDateKey" to assignedDateKey.ifBlank { PosRouteSale.todayDateKey() },
            "isActive" to isActive,
            "hasPendingPayroll" to hasPendingPayroll,
            "pendingPayrollAmount" to pendingPayrollAmount.coerceIn(0.0, 1_000_000.0),
            "pendingPayrollCount" to pendingPayrollCount.coerceIn(0L, 100L),
            "pendingPayrollLabel" to pendingPayrollLabel.trim().take(140),
            "lunchPieces" to lunchPieces.coerceIn(0L, 50L),
            "confirmedLocked" to confirmedLocked,
            "adminOverrideActive" to adminOverrideActive,
            "adminOverrideSoldPieces" to adminOverrideSoldPieces.coerceIn(0L, 10_000L),
            "adminOverrideLunchPieces" to adminOverrideLunchPieces.coerceIn(0L, 50L),
            "adminOverrideLeftoverPieces" to adminOverrideLeftoverPieces.coerceIn(0L, 10_000L),
            "adminOverrideRevenue" to adminOverrideRevenue.coerceIn(0.0, 500_000.0),
            "adminOverrideAtMillis" to adminOverrideAtMillis.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "employeeId" to employeeId.ifBlank { normalizeEmail(employeeEmail) }.take(128),
        "employeeName" to employeeName.trim().ifBlank { "Empleado" }.take(120),
        "posKey" to posKey.trim().ifBlank { "GENERAL" }.take(32),
        "posName" to posName.trim().ifBlank { "Punto de Venta" }.take(80),
        "unitPrice" to unitPrice.coerceIn(0.01, 10_000.0),
        "assignedDailyPieces" to assignedDailyPieces.coerceIn(0L, 10_000L),
        "assignedDateKey" to assignedDateKey.ifBlank { PosRouteSale.todayDateKey() },
        "isActive" to isActive,
        "hasPendingPayroll" to hasPendingPayroll,
        "pendingPayrollAmount" to pendingPayrollAmount.coerceIn(0.0, 1_000_000.0),
        "pendingPayrollCount" to pendingPayrollCount.coerceIn(0L, 100L),
        "pendingPayrollLabel" to pendingPayrollLabel.trim().take(140),
        "lunchPieces" to lunchPieces.coerceIn(0L, 50L),
        "confirmedLocked" to confirmedLocked,
        "adminOverrideActive" to adminOverrideActive,
        "adminOverrideSoldPieces" to adminOverrideSoldPieces.coerceIn(0L, 10_000L),
        "adminOverrideLunchPieces" to adminOverrideLunchPieces.coerceIn(0L, 50L),
        "adminOverrideLeftoverPieces" to adminOverrideLeftoverPieces.coerceIn(0L, 10_000L),
        "adminOverrideRevenue" to adminOverrideRevenue.coerceIn(0.0, 500_000.0),
        "adminOverrideAtMillis" to adminOverrideAtMillis.coerceAtLeast(0L),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    companion object {
        fun normalizeEmail(raw: String?): String = raw.orEmpty().trim().lowercase(Locale.ROOT)

        fun isValidEmail(raw: String?): Boolean {
            val clean = normalizeEmail(raw)
            return clean.length in 5..128 &&
                clean.contains("@") &&
                clean.contains(".") &&
                !clean.contains("/") &&
                !clean.contains(" ")
        }
    }
}

/**
 * Aggregated single-day sales history entry for POS Historial (without GPS or maps).
 */
@Immutable
data class DailyRouteHistoryEntry(
    val dateKey: String,
    val displayDate: String,
    val isToday: Boolean,
    val isConsolidatedSummary: Boolean = false,
    val totalPieces: Long,
    val lunchPieces: Long = 0L,
    val isDayClosed: Boolean = false,
    val leftoverPieces: Long = 0L,
    val totalRevenue: Double,
    val totalManualDiscount: Double = 0.0,
    val discountedSalesCount: Int = 0,
    val salesCount: Int,
    val timeWindowLabel: String,
    val allDaySales: List<PosRouteSale>
)

/**
 * Pure Kotlin daily sales history builder (replaces GPS route optimizer).
 */
object PosSalesHistoryBuilder {
    fun buildDailyHistory(
        allSales: List<PosRouteSale>,
        todayKey: String = PosRouteSale.todayDateKey()
    ): List<DailyRouteHistoryEntry> {
        if (allSales.isEmpty()) return emptyList()

        val parseFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val displayFmt = SimpleDateFormat("EEE d MMM yyyy", Locale("es", "MX"))
        val timeFmt = SimpleDateFormat("hh:mm a", Locale("es", "MX"))

        val grouped = allSales
            .filter { it.dateKey.isNotBlank() }
            .groupBy { it.dateKey }

        return grouped.entries
            .sortedByDescending { it.key }
            .map { (dateKey, daySales) ->
                val sortedDay = daySales.sortedByDescending { it.soldAtMillis }
                val summaryDoc = sortedDay.firstOrNull { it.dailySummaryEntry }
                val nonSummaryDocs = sortedDay.filter { !it.dailySummaryEntry }
                val isConsolidated = nonSummaryDocs.isEmpty() && summaryDoc != null
                val paidSales = if (isConsolidated) {
                    listOf(summaryDoc!!)
                } else {
                    nonSummaryDocs.filter { !it.lunchEntry && !it.dayClosedEntry }
                }
                val lunchPieces = if (isConsolidated) {
                    summaryDoc!!.summaryLunchPieces.coerceAtLeast(0L)
                } else {
                    nonSummaryDocs.filter { it.lunchEntry && !it.dayClosedEntry }.sumOf { it.quantity }
                }
                val closedEntry = nonSummaryDocs.firstOrNull { it.dayClosedEntry }
                val isDayClosed = if (isConsolidated) {
                    summaryDoc!!.summaryDayClosed
                } else {
                    closedEntry != null
                }
                val leftoverPieces = if (isConsolidated) {
                    summaryDoc!!.summaryLeftoverPieces.coerceAtLeast(0L)
                } else {
                    closedEntry?.quantity?.coerceAtLeast(0L) ?: 0L
                }
                val totalPieces = paidSales.sumOf { it.quantity }
                val totalRevenue = paidSales.sumOf { it.totalAmount }
                val totalManualDiscount = paidSales.sumOf { it.manualDiscount.coerceAtLeast(0.0) }
                val discountedSalesCount = if (isConsolidated) {
                    summaryDoc!!.summaryDiscountedCount.toInt().coerceAtLeast(if (totalManualDiscount > 0.005) 1 else 0)
                } else {
                    paidSales.count { it.manualDiscount > 0.005 }
                }
                val effectiveSalesCount = if (isConsolidated) {
                    summaryDoc!!.summarySalesCount.toInt().coerceAtLeast(if (totalPieces > 0L) 1 else 0)
                } else {
                    paidSales.size
                }

                val formattedDate = runCatching {
                    val parsed = parseFmt.parse(dateKey)
                    if (parsed != null) {
                        displayFmt.format(parsed).replaceFirstChar { it.titlecase(Locale("es", "MX")) }
                    } else {
                        dateKey
                    }
                }.getOrDefault(dateKey)

                val isToday = dateKey == todayKey
                val labelDate = if (isToday) "Hoy • $formattedDate" else formattedDate

                val validTimes = if (isConsolidated) {
                    emptyList()
                } else {
                    paidSales.mapNotNull { it.soldAtMillis.takeIf { ms -> ms > 0L } }.sorted()
                }
                val timeWindow = when {
                    isConsolidated -> "Resumen diario guardado"
                    validTimes.isEmpty() -> ""
                    validTimes.size == 1 -> timeFmt.format(Date(validTimes.first()))
                    else -> "${timeFmt.format(Date(validTimes.first()))} – ${timeFmt.format(Date(validTimes.last()))}"
                }

                DailyRouteHistoryEntry(
                    dateKey = dateKey,
                    displayDate = labelDate,
                    isToday = isToday,
                    isConsolidatedSummary = isConsolidated,
                    totalPieces = totalPieces,
                    lunchPieces = lunchPieces,
                    isDayClosed = isDayClosed,
                    leftoverPieces = leftoverPieces,
                    totalRevenue = totalRevenue,
                    totalManualDiscount = totalManualDiscount,
                    discountedSalesCount = discountedSalesCount,
                    salesCount = effectiveSalesCount,
                    timeWindowLabel = timeWindow,
                    allDaySales = if (isConsolidated) listOf(summaryDoc!!) else nonSummaryDocs
                )
            }
    }
}

/**
 * Live status of another Point of Sale displayed inside Admin's Monitor Gallery Dashboard.
 */
@Immutable
data class MonitorPosStatusUiModel(
    val posKey: String,
    val posName: String,
    val employeeName: String,
    val employeeEmail: String,
    val hasEmailAccess: Boolean,
    val unitPrice: Double,
    val assignedDailyPieces: Long,
    val productionBreakdownLabel: String,
    val soldTodayPieces: Long,
    val soldTodayRevenue: Double,
    val salesCountToday: Int,
    val lastSaleMillis: Long,
    val todaySales: List<PosRouteSale>,
    val lunchPiecesToday: Long = 0L,
    val configuredLunchPieces: Long = 0L,
    val manualDiscountToday: Double = 0.0,
    val discountedSalesCountToday: Int = 0,
    val isDayClosedToday: Boolean = false,
    val closedLeftoverPiecesToday: Long = 0L,
    val linkedIncomeTxId: String = "",
    val confirmedLocked: Boolean = false,
    val adminOverrideActive: Boolean = false
) {
    val accountedTodayPieces: Long
        get() = (soldTodayPieces + lunchPiecesToday).coerceAtLeast(0L)

    val remainingPieces: Long
        get() = if (isDayClosedToday) {
            closedLeftoverPiecesToday.coerceAtLeast(0L)
        } else {
            (assignedDailyPieces - accountedTodayPieces).coerceAtLeast(0L)
        }

    val progressFraction: Float
        get() = if (assignedDailyPieces > 0L) {
            (accountedTodayPieces.toFloat() / assignedDailyPieces.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}
