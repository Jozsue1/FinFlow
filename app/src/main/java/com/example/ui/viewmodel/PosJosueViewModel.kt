package com.example.ui.viewmodel

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ContributionStatus
import com.example.data.model.DailyRouteHistoryEntry
import com.example.data.model.EmployeeRecord
import com.example.data.model.LedgerTransaction
import com.example.data.model.MonitorPosStatusUiModel
import com.example.data.model.PaymentContribution
import com.example.data.model.PaymentPlan
import com.example.data.model.PaymentStatus
import com.example.data.model.PayrollRecord
import com.example.data.model.PointOfSale
import com.example.data.model.PosEmployeeAccess
import com.example.data.model.PosRouteSale
import com.example.data.model.PosSalesHistoryBuilder
import com.example.data.model.ProductionPreset
import com.example.data.model.SundayConsignmentCalculator
import com.example.data.model.TransactionType
import com.example.data.repository.PosRouteSaleRepository
import com.example.util.AdminSaleBellPlayer
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.Normalizer
import java.util.Locale

@Immutable
data class PosJosueUiState(
    val isLoading: Boolean = true,
    val isRecordingSale: Boolean = false,
    val isTogglingLunch: Boolean = false,
    val isClosingDay: Boolean = false,
    val isDayClosedToday: Boolean = false,
    val closedLeftoverPiecesToday: Long = 0L,
    val confirmedLockedToday: Boolean = false,
    val linkedIncomeTxId: String = "",
    val todayDateKey: String = PosRouteSale.todayDateKey(),
    val posDisplayName: String = "Josué",
    val unitPrice: Double = 20.0,
    val configuredLunchPieces: Long = 0L,
    val lunchPiecesToday: Long = 0L,
    val productionAssignedPieces: Long = 0L,
    val productionBreakdownLabel: String = "",
    val manualAdjustmentPieces: Long = 0L,
    val soldTodayPieces: Long = 0L,
    val soldTodayRevenue: Double = 0.0,
    val todayManualDiscountTotal: Double = 0.0,
    val todayDiscountedSalesCount: Int = 0,
    val todaySalesCount: Int = 0,
    val todaySales: List<PosRouteSale> = emptyList(),
    val allSales: List<PosRouteSale> = emptyList(),
    val dailyHistory: List<DailyRouteHistoryEntry> = emptyList(),
    val monitorPoints: List<MonitorPosStatusUiModel> = emptyList(),
    val monitorTotalSoldPiecesToday: Long = 0L,
    val monitorTotalRevenueToday: Double = 0.0,
    val hasPendingPayroll: Boolean = false,
    val pendingPayrollAmount: Double = 0.0,
    val pendingPayrollCount: Long = 0L,
    val pendingPayrollLabel: String = "",
    val lastSaleFeedback: String? = null,
    val liveRemoteSaleBanner: String? = null,
    val errorMessage: String? = null
) {
    val isLunchActiveToday: Boolean
        get() = lunchPiecesToday > 0L

    val totalDailyInventory: Long
        get() = (productionAssignedPieces + manualAdjustmentPieces).coerceAtLeast(0L)

    val accountedTodayPieces: Long
        get() = (soldTodayPieces + lunchPiecesToday).coerceAtLeast(0L)

    val remainingInventory: Long
        get() = if (isDayClosedToday) {
            closedLeftoverPiecesToday.coerceAtLeast(0L)
        } else {
            (totalDailyInventory - accountedTodayPieces).coerceAtLeast(0L)
        }

    val inventorySoldProgress: Float
        get() = if (totalDailyInventory > 0L) {
            (accountedTodayPieces.toFloat() / totalDailyInventory.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}

private data class PendingPayrollSummary(
    val hasPending: Boolean = false,
    val totalAmount: Double = 0.0,
    val count: Long = 0L,
    val label: String = ""
)

private data class TodayPosIncomeGroup(
    val posKey: String,
    val displayName: String,
    val transactions: List<LedgerTransaction>,
    val totalDeliveredPieces: Long,
    val totalSoldPieces: Long,
    val totalLunchPieces: Long,
    val totalLeftoverPieces: Long,
    val totalSalesRevenue: Double,
    val unitPrice: Double,
    val breakdownLabel: String,
    val isConfirmedLocked: Boolean
) {
    val primaryTx: LedgerTransaction?
        get() = transactions.firstOrNull()
}

class PosJosueViewModel(
    appContext: Context,
    private val userId: String,
    private val adminEmail: String = "",
    private val repository: PosRouteSaleRepository = PosRouteSaleRepository(appContext)
) : ViewModel() {

    private val tag = "PosJosueViewModel"
    private val context = appContext.applicationContext
    private val prefs = context.getSharedPreferences("pos_josue_daily_prefs", Context.MODE_PRIVATE)
    private val boardPrefs = context.getSharedPreferences("production_board_selections_prefs", Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(
        PosJosueUiState(
            todayDateKey = PosRouteSale.todayDateKey()
        )
    )
    val uiState: StateFlow<PosJosueUiState> = _uiState.asStateFlow()

    // Cached snapshots for live Monitor, POS income link & employee directory sync
    private var latestAllSales: List<PosRouteSale> = emptyList()
    private var latestProductionPresets: List<ProductionPreset> = emptyList()
    private var latestPointsOfSale: List<PointOfSale> = emptyList()
    private var latestEmployees: List<EmployeeRecord> = emptyList()
    private var latestProductionByPoint: Map<String, ProductionPreset.Companion.PointDailyProduction> = emptyMap()
    private var latestIncomeTransactions: List<LedgerTransaction> = emptyList()
    private var latestTodayPosIncomeByPoint: Map<String, TodayPosIncomeGroup> = emptyMap()
    private var latestOnSyncPosIncomeTransaction: ((LedgerTransaction) -> Unit)? = null
    private var latestPayrollRecords: List<PayrollRecord> = emptyList()
    private var latestExpenseTransactions: List<LedgerTransaction> = emptyList()
    private var latestPaymentPlans: List<PaymentPlanUiModel> = emptyList()
    private var latestCompletedPaymentPlans: List<PaymentPlanUiModel> = emptyList()
    private var latestIsDashboardReady: Boolean = false

    // Remote bell alert deduplication (never chimes on initial Firestore snapshot load)
    private var hasReceivedInitialSalesSnapshot = false
    private val seenSaleIds = mutableSetOf<String>()

    // 7-day automatic consolidation job guard
    private var consolidationJob: Job? = null
    private var lastConsolidatedDateKey: String = ""

    // Serialized Firestore access directory sync job (prevents out-of-order race overwrites)
    private var syncAccessJob: Job? = null
    private var lastSyncedAccessSignature: String = ""

    // Listen to local ProductionScreen board changes so POS state refreshes promptly
    private val boardPrefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key != null && key.startsWith("board_json_") && latestIsDashboardReady) {
            syncProductionCatalogAndEmployees(
                productionPresets = latestProductionPresets,
                pointsOfSale = latestPointsOfSale,
                employees = latestEmployees,
                payrollRecords = latestPayrollRecords,
                expenseTransactions = latestExpenseTransactions,
                incomeTransactions = latestIncomeTransactions,
                paymentPlans = latestPaymentPlans,
                completedPaymentPlans = latestCompletedPaymentPlans,
                isDashboardReady = latestIsDashboardReady,
                onSyncPosIncomeTransaction = latestOnSyncPosIncomeTransaction
            )
        }
    }

    init {
        loadTodayManualAdjustment()
        observeAllPosSales()
        startDayRolloverWatcher()
        boardPrefs.registerOnSharedPreferenceChangeListener(boardPrefsListener)
    }

    override fun onCleared() {
        boardPrefs.unregisterOnSharedPreferenceChangeListener(boardPrefsListener)
        syncAccessJob?.cancel()
        consolidationJob?.cancel()
        super.onCleared()
    }

    private fun adjustmentPrefKey(dateKey: String): String = "adj_${userId}_$dateKey"

    private fun loadTodayManualAdjustment() {
        val dateKey = PosRouteSale.todayDateKey()
        val savedAdj = prefs.getLong(adjustmentPrefKey(dateKey), 0L)
        _uiState.update { it.copy(todayDateKey = dateKey, manualAdjustmentPieces = savedAdj) }
    }

    /**
     * Watches for day change (midnight rollover) so daily counters for Josué and Monitor
     * automatically reset to 0 with the new day's production without needing an app restart.
     */
    private fun startDayRolloverWatcher() {
        viewModelScope.launch {
            while (true) {
                delay(30_000L)
                val currentKey = PosRouteSale.todayDateKey()
                if (currentKey != _uiState.value.todayDateKey) {
                    loadTodayManualAdjustment()
                    latestTodayPosIncomeByPoint = computeTodayPosIncomeByPoint(
                        incomeTransactions = latestIncomeTransactions,
                        pointsOfSale = latestPointsOfSale,
                        todayKey = currentKey
                    )
                    val josueIncome = latestTodayPosIncomeByPoint["JOSUE"]
                    _uiState.update {
                        it.copy(
                            productionAssignedPieces = josueIncome?.totalDeliveredPieces ?: 0L,
                            productionBreakdownLabel = josueIncome?.breakdownLabel.orEmpty(),
                            linkedIncomeTxId = josueIncome?.primaryTx?.id.orEmpty()
                        )
                    }
                    recomputeDerivedUiState(remoteAlertBanner = null)
                    if (latestIsDashboardReady && latestEmployees.isNotEmpty()) {
                        syncEmployeeAccessDirectory(
                            employees = latestEmployees,
                            pointsOfSale = latestPointsOfSale,
                            todayPosIncomeByPoint = latestTodayPosIncomeByPoint,
                            payrollRecords = latestPayrollRecords,
                            expenseTransactions = latestExpenseTransactions,
                            paymentPlans = latestPaymentPlans,
                            completedPaymentPlans = latestCompletedPaymentPlans
                        )
                    }
                }
            }
        }
    }

    private fun adminEditTimestampPrefKey(dateKey: String, posKey: String): String =
        "admin_edit_at_${userId}_${dateKey}_${posKey}"

    private fun getAdminEditTimestampMillis(dateKey: String, posKey: String): Long =
        prefs.getLong(adminEditTimestampPrefKey(dateKey, posKey), 0L)

    /**
     * Determines whether Admin's income figures should override live POS terminal progress.
     * - Confirmed (PAID) incomes ALWAYS override and lock the POS as completed.
     * - Pending incomes with no live sales MUST start at 0% (open/ready) instead of showing
     *   100% completed immediately after registering today's inventory.
     */
    private fun shouldApplyAdminOverride(
        incomeGroup: TodayPosIncomeGroup?,
        adminEditMs: Long,
        latestSaleMs: Long,
        rawSoldPieces: Long,
        hasAnyLiveSales: Boolean
    ): Boolean {
        if (incomeGroup == null) return false
        if (incomeGroup.isConfirmedLocked) return true
        if (adminEditMs <= 0L || adminEditMs < latestSaleMs) return false
        if (!hasAnyLiveSales) {
            val isUntouchedFullDefault = incomeGroup.totalLeftoverPieces == 0L &&
                incomeGroup.totalLunchPieces == 0L &&
                incomeGroup.totalSoldPieces >= incomeGroup.totalDeliveredPieces &&
                incomeGroup.totalDeliveredPieces > 0L
            return !isUntouchedFullDefault
        }
        return incomeGroup.totalSoldPieces != rawSoldPieces ||
            incomeGroup.totalLeftoverPieces > 0L ||
            incomeGroup.totalLunchPieces > 0L
    }

    /**
     * Called when Admin explicitly edits or confirms a POS income record from Ingresos.
     * Immediately marks Admin's values as authoritative so individual POS terminals and Monitor
     * update right away (and locks the employee POS if paymentStatus == PAID).
     */
    fun notifyAdminEditedPosIncome(updatedTx: LedgerTransaction) {
        if (!updatedTx.isPosSaleTransaction(latestPointsOfSale)) return
        val todayKey = PosRouteSale.todayDateKey()
        val txDateKey = PosRouteSale.todayDateKey(updatedTx.dateMillis)
        if (txDateKey != todayKey) return

        val matchedPos = updatedTx.findMatchingPos(latestPointsOfSale)
        val rawName = matchedPos?.name?.trim()?.ifBlank { null }
            ?: updatedTx.posName.trim().ifBlank { null }
            ?: updatedTx.category.trim().ifBlank { null }
            ?: return
        val posKey = ProductionPreset.canonicalPosKey(rawName)
        if (posKey.isBlank() || posKey == "PEDIDOS") return

        val nowMs = System.currentTimeMillis()
        prefs.edit().putLong(adminEditTimestampPrefKey(todayKey, posKey), nowMs).apply()

        // Lock in current POS progress signature so syncLinkedPosIncomesFromProgress will not overwrite Admin's edit
        if (updatedTx.id.isNotBlank()) {
            val todayPointSales = latestAllSales.filter { sale ->
                sale.dateKey == todayKey && ProductionPreset.canonicalPosKey(sale.posKey.ifBlank { sale.posName }) == posKey
            }
            val paidSales = todayPointSales.filter { !it.lunchEntry && !it.dayClosedEntry && !it.dailySummaryEntry }
            val lunchPieces = todayPointSales.filter { it.lunchEntry && !it.dayClosedEntry }.sumOf { it.quantity }.coerceAtLeast(0L)
            val closedEntry = todayPointSales.firstOrNull { it.dayClosedEntry }
            val isDayClosed = closedEntry != null
            val unitPrice = updatedTx.resolvePosUnitPrice(latestPointsOfSale).takeIf { it > 0.0 } ?: 20.0
            val breakdown = updatedTx.parsePosPieceBreakdown(unitPrice)
            val soldPieces = paidSales.sumOf { it.quantity }.coerceAtLeast(0L)
            val soldRevenue = kotlin.math.round(paidSales.sumOf { it.totalAmount.coerceAtLeast(0.0) } * 100.0) / 100.0
            val manualDiscountTotal = kotlin.math.round(paidSales.sumOf { it.manualDiscount.coerceAtLeast(0.0) } * 100.0) / 100.0
            val effectiveDelivered = breakdown.deliveredPieces.coerceAtLeast(soldPieces + lunchPieces)
            val leftoverPieces = if (isDayClosed) {
                closedEntry?.quantity?.coerceIn(0L, (effectiveDelivered - soldPieces - lunchPieces).coerceAtLeast(0L))
                    ?: (effectiveDelivered - soldPieces - lunchPieces).coerceAtLeast(0L)
            } else {
                (effectiveDelivered - soldPieces - lunchPieces).coerceAtLeast(0L)
            }
            val isSunday = SundayConsignmentCalculator.isSunday(updatedTx.dateMillis) ||
                SundayConsignmentCalculator.isSundayDateKey(todayKey)
            val sig = "$todayKey|$posKey|$effectiveDelivered|$soldPieces|$soldRevenue|$lunchPieces|$manualDiscountTotal|$isDayClosed|$leftoverPieces|$isSunday"
            prefs.edit().putString("synced_inc_sig_${userId}_${updatedTx.id}", sig).apply()
        }

        // Reset access sync signature so the updated Admin override + lock pushes immediately
        lastSyncedAccessSignature = ""

        val refreshedIncomes = latestIncomeTransactions.map { existing ->
            if (existing.id == updatedTx.id) updatedTx else existing
        }.let { list ->
            if (list.any { it.id == updatedTx.id }) list else list + updatedTx
        }
        latestIncomeTransactions = refreshedIncomes
        latestTodayPosIncomeByPoint = computeTodayPosIncomeByPoint(
            incomeTransactions = refreshedIncomes,
            pointsOfSale = latestPointsOfSale,
            todayKey = todayKey
        )
        recomputeDerivedUiState(remoteAlertBanner = null)
        if (latestIsDashboardReady && latestEmployees.isNotEmpty()) {
            syncEmployeeAccessDirectory(
                employees = latestEmployees,
                pointsOfSale = latestPointsOfSale,
                todayPosIncomeByPoint = latestTodayPosIncomeByPoint,
                payrollRecords = latestPayrollRecords,
                expenseTransactions = latestExpenseTransactions,
                paymentPlans = latestPaymentPlans,
                completedPaymentPlans = latestCompletedPaymentPlans
            )
        }
    }

    /**
     * Automatically consolidates individual POS sales older than 7 days into 1 daily summary
     * document per (posKey, dateKey) so individual records are temporary and old days only keep
     * a single total-sale record.
     */
    private fun scheduleWeeklySalesConsolidation(allSales: List<PosRouteSale>, todayKey: String) {
        if (userId.isBlank() || !hasReceivedInitialSalesSnapshot) return
        if (consolidationJob?.isActive == true) return

        val cutoffDateKey = PosRouteSale.dateKeyDaysAgo(7)
        val oldSales = allSales.filter { sale ->
            sale.dateKey.isNotBlank() && sale.dateKey < cutoffDateKey
        }
        if (oldSales.isEmpty()) {
            lastConsolidatedDateKey = todayKey
            return
        }

        val groupsNeedingConsolidation = oldSales
            .groupBy { sale ->
                val canonicalKey = ProductionPreset.canonicalPosKey(sale.posKey.ifBlank { sale.posName })
                    .ifBlank { "GENERAL" }
                canonicalKey to sale.dateKey
            }
            .filter { (_, groupSales) ->
                !(groupSales.size == 1 && groupSales.first().dailySummaryEntry)
            }

        if (groupsNeedingConsolidation.isEmpty()) {
            lastConsolidatedDateKey = todayKey
            return
        }

        consolidationJob = viewModelScope.launch {
            groupsNeedingConsolidation.forEach { (keyPair, groupSales) ->
                val (posKey, dateKey) = keyPair
                val paidSales = groupSales.filter { !it.lunchEntry && !it.dayClosedEntry }
                val totalPieces = paidSales.sumOf { it.quantity }.coerceIn(0L, 10_000L)
                val totalRevenue = (kotlin.math.round(paidSales.sumOf { it.totalAmount.coerceAtLeast(0.0) } * 100.0) / 100.0)
                    .coerceIn(0.0, 500_000.0)
                val totalDiscount = (kotlin.math.round(paidSales.sumOf { it.manualDiscount.coerceAtLeast(0.0) } * 100.0) / 100.0)
                    .coerceIn(0.0, 10_000.0)
                val unitPrice = paidSales.firstOrNull { it.unitPrice > 0.0 }?.unitPrice
                    ?: groupSales.firstOrNull { it.unitPrice > 0.0 }?.unitPrice
                    ?: 20.0
                val displayName = groupSales.firstOrNull { it.posName.isNotBlank() }?.posName
                    ?: posKey.lowercase(Locale.ROOT).replaceFirstChar { it.titlecase(Locale.ROOT) }
                val latestMillis = groupSales.maxOfOrNull { it.soldAtMillis }
                    ?.takeIf { it > 0L }
                    ?: System.currentTimeMillis()

                val summaryDocId = PosRouteSale.dailySummaryDocumentId(posKey, dateKey)
                val summaryDoc = if (totalPieces > 0L || totalRevenue > 0.0) {
                    PosRouteSale(
                        id = summaryDocId,
                        userId = userId,
                        posKey = posKey,
                        posName = displayName,
                        dateKey = dateKey,
                        quantity = totalPieces,
                        unitPrice = unitPrice,
                        totalAmount = totalRevenue,
                        latitude = 0.0,
                        longitude = 0.0,
                        accuracyMeters = 0.0,
                        hasGpsFix = false,
                        soldAtMillis = latestMillis,
                        recordedByUid = userId,
                        recordedByEmail = PosEmployeeAccess.normalizeEmail(adminEmail),
                        recordedByName = "Resumen consolidado",
                        lunchEntry = false,
                        dayClosedEntry = false,
                        dailySummaryEntry = true,
                        manualDiscount = totalDiscount
                    )
                } else {
                    null
                }

                val docIdsToDelete = groupSales.mapNotNull { it.id.takeIf(String::isNotBlank) }
                repository.consolidateDaySales(
                    ownerUid = userId,
                    summarySale = summaryDoc,
                    docIdsToDelete = docIdsToDelete
                ).onFailure { err ->
                    Log.w(tag, "7-day consolidation failed for $posKey/$dateKey: ${err.message}")
                }
            }
            lastConsolidatedDateKey = todayKey
        }
    }

    private fun observeAllPosSales() {
        if (userId.isBlank()) {
            _uiState.update { it.copy(isLoading = false) }
            return
        }
        viewModelScope.launch {
            repository.observeAllRouteSales(userId)
                .catch { throwable ->
                    var cause: Throwable? = throwable
                    var firestoreError: FirebaseFirestoreException? = null
                    while (cause != null) {
                        if (cause is FirebaseFirestoreException) {
                            firestoreError = cause
                            break
                        }
                        cause = cause.cause
                    }
                    if (throwable is CancellationException && firestoreError == null) {
                        throw throwable
                    }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = throwable.message ?: "Error al sincronizar ventas del punto de venta."
                        )
                    }
                }
                .collect { allSales ->
                    val newlyArrivedRemoteSales = if (hasReceivedInitialSalesSnapshot) {
                        allSales.filter { sale ->
                            sale.id.isNotBlank() &&
                                sale.id !in seenSaleIds &&
                                !sale.lunchEntry &&
                                !sale.dayClosedEntry &&
                                ProductionPreset.canonicalPosKey(sale.posKey) != "JOSUE" &&
                                sale.recordedByUid != userId
                        }
                    } else {
                        emptyList()
                    }

                    seenSaleIds.addAll(allSales.mapNotNull { it.id.takeIf(String::isNotBlank) })
                    hasReceivedInitialSalesSnapshot = true
                    latestAllSales = allSales

                    var remoteAlertText: String? = null
                    if (newlyArrivedRemoteSales.isNotEmpty()) {
                        AdminSaleBellPlayer.playSubtleChime()
                        val newest = newlyArrivedRemoteSales.maxByOrNull { it.soldAtMillis }
                        if (newest != null) {
                            val unitWord = if (newest.quantity == 1L) "gordita" else "gorditas"
                            remoteAlertText = "Nueva venta en ${newest.posName}: ${newest.quantity} $unitWord ($${LedgerViewModel.formatAmount(newest.totalAmount)})"
                        }
                    }

                    recomputeDerivedUiState(remoteAlertBanner = remoteAlertText)
                    scheduleWeeklySalesConsolidation(
                        allSales = allSales,
                        todayKey = PosRouteSale.todayDateKey()
                    )
                }
        }
    }

    /**
     * Resolves today's available POS pieces and Admin-established breakdown directly from
     * Admin's POS income records in /transactions.
     */
    private fun computeTodayPosIncomeByPoint(
        incomeTransactions: List<LedgerTransaction>,
        pointsOfSale: List<PointOfSale>,
        todayKey: String
    ): Map<String, TodayPosIncomeGroup> {
        val grouped = linkedMapOf<String, MutableList<LedgerTransaction>>()
        incomeTransactions.forEach { tx ->
            if (!tx.isPosSaleTransaction(pointsOfSale)) return@forEach
            val txDateKey = PosRouteSale.todayDateKey(tx.dateMillis)
            if (txDateKey != todayKey) return@forEach

            val matchedPos = tx.findMatchingPos(pointsOfSale)
            val rawName = matchedPos?.name?.trim()?.ifBlank { null }
                ?: tx.posName.trim().ifBlank { null }
                ?: tx.category.trim().ifBlank { null }
                ?: return@forEach
            val posKey = ProductionPreset.canonicalPosKey(rawName)
            if (posKey.isBlank() || posKey == "PEDIDOS") return@forEach
            grouped.getOrPut(posKey) { mutableListOf() }.add(tx)
        }

        return grouped.mapValues { (posKey, rawTxs) ->
            val sortedTxs = rawTxs.sortedBy { it.dateMillis }
            val matchedPos = pointsOfSale.firstOrNull { ProductionPreset.canonicalPosKey(it.name) == posKey }
            val fallbackPrice = matchedPos?.sellingPrice?.takeIf { it > 0.0 }
                ?: pointsOfSale.firstOrNull { it.sellingPrice > 0.0 }?.sellingPrice
                ?: 20.0
            var totalDelivered = 0L
            var totalSold = 0L
            var totalLunch = 0L
            var totalLeftover = 0L
            var totalSalesRev = 0.0
            sortedTxs.forEach { tx ->
                val price = tx.resolvePosUnitPrice(pointsOfSale).takeIf { it > 0.0 } ?: fallbackPrice
                val bd = tx.parsePosPieceBreakdown(price)
                totalDelivered += bd.deliveredPieces
                totalSold += bd.soldPieces
                totalLunch += bd.lunchPieces
                totalLeftover += bd.leftoverPieces
                // Customer-facing sales revenue (for Sunday consignment keep customer sale value, never expose private supplier cost)
                val txSalesRev = if (SundayConsignmentCalculator.isSunday(tx.dateMillis)) {
                    bd.soldPieces.toDouble() * price
                } else {
                    tx.grossAmount.takeIf { it > 0.0 } ?: (bd.soldPieces.toDouble() * price)
                }
                totalSalesRev += txSalesRev.coerceAtLeast(0.0)
            }
            val resolvedUnitPrice = sortedTxs.firstOrNull { it.posUnitPrice > 0.0 }?.posUnitPrice
                ?: matchedPos?.sellingPrice?.takeIf { it > 0.0 }
                ?: fallbackPrice
            val displayName = matchedPos?.name?.trim()?.ifBlank { null }
                ?: sortedTxs.firstOrNull()?.posName?.trim()?.ifBlank { null }
                ?: sortedTxs.firstOrNull()?.category?.trim()?.ifBlank { null }
                ?: posKey.lowercase(Locale.ROOT).replaceFirstChar { it.titlecase(Locale.ROOT) }
            val breakdownLabel = if (sortedTxs.size > 1) {
                "${sortedTxs.size} ingresos hoy"
            } else {
                "Ingreso de hoy"
            }
            val isConfirmedLocked = sortedTxs.any {
                it.paymentStatus.equals(PaymentStatus.PAID.name, ignoreCase = true)
            }
            TodayPosIncomeGroup(
                posKey = posKey,
                displayName = displayName,
                transactions = sortedTxs,
                totalDeliveredPieces = totalDelivered.coerceAtLeast(0L),
                totalSoldPieces = totalSold.coerceAtLeast(0L),
                totalLunchPieces = totalLunch.coerceAtLeast(0L),
                totalLeftoverPieces = totalLeftover.coerceAtLeast(0L),
                totalSalesRevenue = kotlin.math.round(totalSalesRev * 100.0) / 100.0,
                unitPrice = resolvedUnitPrice,
                breakdownLabel = breakdownLabel,
                isConfirmedLocked = isConfirmedLocked
            )
        }
    }

    /**
     * Synchronizes daily assigned POS inventory directly from today's POS income records,
     * POS catalog, employee email login directory (/pos_employee_access/{email}),
     * and safe pending payroll summaries.
     */
    fun syncProductionCatalogAndEmployees(
        productionPresets: List<ProductionPreset>,
        pointsOfSale: List<PointOfSale>,
        employees: List<EmployeeRecord>,
        payrollRecords: List<PayrollRecord> = emptyList(),
        expenseTransactions: List<LedgerTransaction> = emptyList(),
        incomeTransactions: List<LedgerTransaction> = emptyList(),
        paymentPlans: List<PaymentPlanUiModel> = emptyList(),
        completedPaymentPlans: List<PaymentPlanUiModel> = emptyList(),
        isDashboardReady: Boolean = true,
        onSyncPosIncomeTransaction: ((LedgerTransaction) -> Unit)? = null
    ) {
        latestProductionPresets = productionPresets
        latestPointsOfSale = pointsOfSale
        latestEmployees = employees
        latestPayrollRecords = payrollRecords
        latestExpenseTransactions = expenseTransactions
        latestIncomeTransactions = incomeTransactions
        latestPaymentPlans = paymentPlans
        latestCompletedPaymentPlans = completedPaymentPlans
        latestIsDashboardReady = isDashboardReady
        if (onSyncPosIncomeTransaction != null) {
            latestOnSyncPosIncomeTransaction = onSyncPosIncomeTransaction
        }

        val todayKey = PosRouteSale.todayDateKey()
        val cachedBoardJson = boardPrefs.getString("board_json_$userId", null)?.takeIf { it.isNotBlank() }
            ?: boardPrefs.getString("board_json_default_user", null)?.takeIf { it.isNotBlank() }
        val productionByPoint = ProductionPreset.computeDailyProductionByPoint(
            productionPresets = productionPresets,
            cachedBoardJson = cachedBoardJson
        )
        latestProductionByPoint = productionByPoint

        val todayPosIncomeByPoint = computeTodayPosIncomeByPoint(
            incomeTransactions = incomeTransactions,
            pointsOfSale = pointsOfSale,
            todayKey = todayKey
        )
        latestTodayPosIncomeByPoint = todayPosIncomeByPoint

        val josuePos = pointsOfSale.firstOrNull {
            ProductionPreset.canonicalPosKey(it.name) == "JOSUE"
        }
        val josueIncomeGroup = todayPosIncomeByPoint["JOSUE"]
        val resolvedName = josuePos?.name?.trim()?.ifBlank { "Josué" }
            ?: josueIncomeGroup?.displayName?.ifBlank { "Josué" }
            ?: "Josué"
        val resolvedPrice = when {
            josueIncomeGroup != null && josueIncomeGroup.unitPrice > 0.0 -> josueIncomeGroup.unitPrice
            josuePos != null && josuePos.sellingPrice > 0.0 -> josuePos.sellingPrice
            else -> pointsOfSale.firstOrNull { it.sellingPrice > 0.0 }?.sellingPrice ?: 20.0
        }
        val resolvedLunchPieces = josuePos?.lunchPieces?.coerceIn(0L, 50L) ?: 0L

        val finalAssigned = josueIncomeGroup?.totalDeliveredPieces ?: 0L
        val breakdownLabel = josueIncomeGroup?.breakdownLabel.orEmpty()

        val firstTokenCounts = buildFirstTokenCounts(employees)
        val josueEmployee = employees.firstOrNull { emp ->
            val assignedRaw = emp.assignedPointOfSale.ifBlank { emp.assignedPosName }
            ProductionPreset.canonicalPosKey(assignedRaw) == "JOSUE" ||
                normalizeForMatch(emp.name) == "josue"
        }
        val josuePayroll = computePendingPayrollForPerson(
            employee = josueEmployee,
            employeeId = josueEmployee?.id.orEmpty(),
            personName = josueEmployee?.name?.trim()?.ifBlank { resolvedName } ?: resolvedName,
            allEmployees = employees,
            firstTokenCounts = firstTokenCounts,
            payrollRecords = payrollRecords,
            expenseTransactions = expenseTransactions,
            paymentPlans = paymentPlans,
            completedPaymentPlans = completedPaymentPlans
        )

        _uiState.update { state ->
            state.copy(
                posDisplayName = resolvedName,
                unitPrice = resolvedPrice,
                configuredLunchPieces = resolvedLunchPieces,
                productionAssignedPieces = finalAssigned,
                productionBreakdownLabel = breakdownLabel,
                linkedIncomeTxId = josueIncomeGroup?.primaryTx?.id.orEmpty(),
                hasPendingPayroll = josuePayroll.hasPending,
                pendingPayrollAmount = josuePayroll.totalAmount,
                pendingPayrollCount = josuePayroll.count,
                pendingPayrollLabel = josuePayroll.label
            )
        }

        recomputeDerivedUiState(remoteAlertBanner = null)

        // Guard against cold-start overwrites: NEVER push 0L / false while Firestore dashboard is still loading
        if (isDashboardReady && employees.isNotEmpty()) {
            syncEmployeeAccessDirectory(
                employees = employees,
                pointsOfSale = pointsOfSale,
                todayPosIncomeByPoint = todayPosIncomeByPoint,
                payrollRecords = payrollRecords,
                expenseTransactions = expenseTransactions,
                paymentPlans = paymentPlans,
                completedPaymentPlans = completedPaymentPlans
            )
        }
    }

    private fun recomputeDerivedUiState(remoteAlertBanner: String?) {
        val todayKey = PosRouteSale.todayDateKey()
        val allSales = latestAllSales

        val josueSales = allSales.filter {
            ProductionPreset.canonicalPosKey(it.posKey) == "JOSUE" ||
                ProductionPreset.canonicalPosKey(it.posName) == "JOSUE"
        }
        val todayList = josueSales.filter { it.dateKey == todayKey }
        val todayPaidSales = todayList.filter { !it.lunchEntry && !it.dayClosedEntry && !it.dailySummaryEntry }
        val rawLunchPieces = todayList.filter { it.lunchEntry && !it.dayClosedEntry }.sumOf { it.quantity }
        val closedEntry = todayList.firstOrNull { it.dayClosedEntry }
        val rawIsDayClosed = closedEntry != null
        val rawClosedLeftovers = closedEntry?.quantity?.coerceAtLeast(0L) ?: 0L
        val rawSoldPieces = todayPaidSales.sumOf { it.quantity }
        val rawSoldRev = todayPaidSales.sumOf { it.totalAmount }
        val todayDiscountTotal = todayPaidSales.sumOf { it.manualDiscount.coerceAtLeast(0.0) }
        val todayDiscountCount = todayPaidSales.count { it.manualDiscount > 0.005 }

        val josueIncomeGroup = latestTodayPosIncomeByPoint["JOSUE"]
        val josueAdminEditAt = getAdminEditTimestampMillis(todayKey, "JOSUE")
        val latestJosueSaleMs = todayList.maxOfOrNull { it.soldAtMillis } ?: 0L
        val useAdminJosueOverride = shouldApplyAdminOverride(
            incomeGroup = josueIncomeGroup,
            adminEditMs = josueAdminEditAt,
            latestSaleMs = latestJosueSaleMs,
            rawSoldPieces = rawSoldPieces,
            hasAnyLiveSales = todayList.isNotEmpty()
        )
        val soldPieces = if (useAdminJosueOverride && josueIncomeGroup != null) {
            josueIncomeGroup.totalSoldPieces
        } else {
            rawSoldPieces
        }
        val soldRev = if (useAdminJosueOverride && josueIncomeGroup != null) {
            josueIncomeGroup.totalSalesRevenue
        } else {
            rawSoldRev
        }
        val todayLunchPieces = if (useAdminJosueOverride && josueIncomeGroup != null) {
            josueIncomeGroup.totalLunchPieces
        } else {
            rawLunchPieces
        }
        val isDayClosed = rawIsDayClosed || (josueIncomeGroup?.isConfirmedLocked == true)
        val closedLeftovers = if (useAdminJosueOverride && josueIncomeGroup != null) {
            josueIncomeGroup.totalLeftoverPieces
        } else {
            rawClosedLeftovers
        }

        val dailyHistory = PosSalesHistoryBuilder.buildDailyHistory(
            allSales = josueSales,
            todayKey = todayKey
        )

        val monitorList = buildMonitorPointsList(
            allSales = allSales,
            todayKey = todayKey
        )
        val monitorSoldPieces = monitorList.sumOf { it.soldTodayPieces }
        val monitorRevenue = monitorList.sumOf { it.soldTodayRevenue }

        val todayAdjustment = if (_uiState.value.todayDateKey != todayKey) {
            prefs.getLong(adjustmentPrefKey(todayKey), 0L)
        } else {
            _uiState.value.manualAdjustmentPieces
        }

        _uiState.update { state ->
            state.copy(
                isLoading = false,
                todayDateKey = todayKey,
                manualAdjustmentPieces = todayAdjustment,
                lunchPiecesToday = todayLunchPieces,
                isDayClosedToday = isDayClosed,
                closedLeftoverPiecesToday = closedLeftovers,
                confirmedLockedToday = josueIncomeGroup?.isConfirmedLocked == true,
                allSales = josueSales,
                todaySales = todayList,
                soldTodayPieces = soldPieces,
                soldTodayRevenue = soldRev,
                todayManualDiscountTotal = todayDiscountTotal,
                todayDiscountedSalesCount = todayDiscountCount,
                todaySalesCount = todayPaidSales.size,
                dailyHistory = dailyHistory,
                monitorPoints = monitorList,
                monitorTotalSoldPiecesToday = monitorSoldPieces,
                monitorTotalRevenueToday = monitorRevenue,
                liveRemoteSaleBanner = remoteAlertBanner ?: state.liveRemoteSaleBanner
            )
        }

        // Push live POS progress into Admin's matching today POS income records (only when not confirmed/locked & signature changed)
        syncLinkedPosIncomesFromProgress(todayKey = todayKey, allSales = allSales)
    }

    /**
     * Live-syncs today's POS sales, Almuerzo, and day-closure leftovers back into Admin's
     * matching POS income record(s) in /transactions.
     *
     * Safety guarantees:
     * 1. Never runs until both Firestore dashboard and /pos_route_sales have completed initial load.
     * 2. NEVER modifies an income transaction marked as PAID (Confirmado) by the Admin.
     * 3. If a POS has ZERO activity today, its income record is NEVER touched.
     * 4. Uses a persisted POS progress signature per transaction ID so manual Admin edits are
     *    never overwritten unless new POS activity occurs while unlocked.
     */
    private fun syncLinkedPosIncomesFromProgress(
        todayKey: String,
        allSales: List<PosRouteSale>
    ) {
        if (!hasReceivedInitialSalesSnapshot || !latestIsDashboardReady) return
        val syncCallback = latestOnSyncPosIncomeTransaction ?: return
        if (latestTodayPosIncomeByPoint.isEmpty()) return

        val todaySalesAll = allSales.filter { it.dateKey == todayKey }

        latestTodayPosIncomeByPoint.forEach { (posKey, incomeGroup) ->
            val tx = incomeGroup.transactions.singleOrNull() ?: return@forEach
            if (tx.id.isBlank()) return@forEach
            // Confirmed/PAID income is locked by Admin — NEVER overwrite from POS progress
            if (tx.paymentStatus.equals(PaymentStatus.PAID.name, ignoreCase = true)) return@forEach

            val pointSales = todaySalesAll.filter { sale ->
                val saleKey = ProductionPreset.canonicalPosKey(sale.posKey.ifBlank { sale.posName })
                saleKey == posKey
            }
            val paidSales = pointSales.filter { !it.lunchEntry && !it.dayClosedEntry && !it.dailySummaryEntry }
            val lunchPieces = pointSales.filter { it.lunchEntry && !it.dayClosedEntry }.sumOf { it.quantity }.coerceAtLeast(0L)
            val closedEntry = pointSales.firstOrNull { it.dayClosedEntry }
            val isDayClosed = closedEntry != null

            val hasPosActivity = paidSales.isNotEmpty() || lunchPieces > 0L || isDayClosed
            val sigPrefKey = "synced_inc_sig_${userId}_${tx.id}"
            val lastSyncedSig = prefs.getString(sigPrefKey, null)

            if (!hasPosActivity) {
                // POS has never recorded anything today -> NEVER touch Admin's income record!
                return@forEach
            }

            val unitPrice = tx.resolvePosUnitPrice(latestPointsOfSale).takeIf { it > 0.0 }
                ?: incomeGroup.unitPrice.takeIf { it > 0.0 }
                ?: 20.0
            val existingBreakdown = tx.parsePosPieceBreakdown(unitPrice)
            val baseDelivered = existingBreakdown.deliveredPieces.coerceAtLeast(incomeGroup.totalDeliveredPieces)

            val soldPieces = paidSales.sumOf { it.quantity }.coerceAtLeast(0L)
            val soldRevenue = kotlin.math.round(paidSales.sumOf { it.totalAmount.coerceAtLeast(0.0) } * 100.0) / 100.0
            val manualDiscountTotal = kotlin.math.round(paidSales.sumOf { it.manualDiscount.coerceAtLeast(0.0) } * 100.0) / 100.0
            val effectiveDelivered = baseDelivered.coerceAtLeast(soldPieces + lunchPieces)
            val leftoverPieces = if (isDayClosed) {
                closedEntry?.quantity?.coerceIn(0L, (effectiveDelivered - soldPieces - lunchPieces).coerceAtLeast(0L))
                    ?: (effectiveDelivered - soldPieces - lunchPieces).coerceAtLeast(0L)
            } else {
                (effectiveDelivered - soldPieces - lunchPieces).coerceAtLeast(0L)
            }

            val isSundayConsignment = SundayConsignmentCalculator.isSunday(tx.dateMillis) ||
                SundayConsignmentCalculator.isSundayDateKey(todayKey)
            val sundayBreakdown = if (isSundayConsignment) {
                SundayConsignmentCalculator.calculate(
                    soldPieces = soldPieces,
                    leftoverPieces = leftoverPieces,
                    manualDiscountAmount = manualDiscountTotal,
                    actualSaleRevenue = soldRevenue
                )
            } else {
                null
            }

            val progressSig = "$todayKey|$posKey|$effectiveDelivered|$soldPieces|$soldRevenue|$lunchPieces|$manualDiscountTotal|$isDayClosed|$leftoverPieces|$isSundayConsignment"
            if (progressSig == lastSyncedSig) {
                // No new POS progress since last sync -> preserve any manual Admin edits!
                return@forEach
            }

            val updatedGross = (sundayBreakdown?.myProfitAmount ?: soldRevenue).coerceAtLeast(0.0)
            val updatedNet = kotlin.math.round((updatedGross - tx.deductedExpenseAmount.coerceAtLeast(0.0)).coerceAtLeast(0.0) * 100.0) / 100.0
            val updatedDetails = LedgerTransaction.formatPosDetailsTag(
                deliveredPieces = effectiveDelivered,
                leftoverPieces = leftoverPieces,
                lunchPieces = lunchPieces,
                soldPieces = soldPieces,
                extraNotes = existingBreakdown.userNotes,
                deductedExpenseAmount = tx.deductedExpenseAmount,
                deductedExpenseReason = tx.linkedExpenseReason,
                sundaySupplierAmount = sundayBreakdown?.supplierPayableAmount ?: 0.0
            )

            // Save signature before invoking callback to prevent re-entrant loops
            prefs.edit().putString(sigPrefKey, progressSig).apply()

            val needsWrite = tx.gorditasSold != soldPieces ||
                kotlin.math.abs(tx.grossAmount - updatedGross) > 0.009 ||
                kotlin.math.abs(tx.amount - updatedNet) > 0.009 ||
                tx.details != updatedDetails

            if (needsWrite) {
                val updatedTx = tx.copy(
                    gorditasSold = soldPieces,
                    grossAmount = updatedGross,
                    amount = updatedNet,
                    posUnitPrice = if (tx.posUnitPrice > 0.0) tx.posUnitPrice else unitPrice,
                    details = updatedDetails
                )
                syncCallback(updatedTx)
            }
        }
    }

    private fun buildMonitorPointsList(
        allSales: List<PosRouteSale>,
        todayKey: String
    ): List<MonitorPosStatusUiModel> {
        val todayRemoteSales = allSales.filter {
            it.dateKey == todayKey && ProductionPreset.canonicalPosKey(it.posKey) != "JOSUE"
        }

        // Show Points of Sale that have a registered POS income today (> 0 pieces) OR live remote sales today.
        val canonicalKeys = linkedSetOf<String>()
        latestTodayPosIncomeByPoint.entries
            .filter { (key, group) ->
                key.isNotBlank() &&
                    key != "JOSUE" &&
                    key != "PEDIDOS" &&
                    group.totalDeliveredPieces > 0L
            }
            .forEach { (key, _) -> canonicalKeys.add(key) }

        todayRemoteSales.forEach { sale ->
            val key = ProductionPreset.canonicalPosKey(sale.posKey.ifBlank { sale.posName })
            if (key.isNotBlank() && key != "JOSUE" && key != "PEDIDOS") {
                canonicalKeys.add(key)
            }
        }

        val defaultPrice = latestPointsOfSale.firstOrNull { it.sellingPrice > 0.0 }?.sellingPrice ?: 20.0

        return canonicalKeys.map { posKey ->
            val posMatch = latestPointsOfSale.firstOrNull {
                ProductionPreset.canonicalPosKey(it.name) == posKey
            }
            val matchingEmp = latestEmployees.firstOrNull { emp ->
                val rawAssigned = emp.assignedPointOfSale.ifBlank { emp.assignedPosName }
                emp.isActive && ProductionPreset.canonicalPosKey(rawAssigned) == posKey
            } ?: latestEmployees.firstOrNull { emp ->
                val rawAssigned = emp.assignedPointOfSale.ifBlank { emp.assignedPosName }
                ProductionPreset.canonicalPosKey(rawAssigned) == posKey
            }

            val incomeGroup = latestTodayPosIncomeByPoint[posKey]
            val salesForPoint = todayRemoteSales
                .filter { ProductionPreset.canonicalPosKey(it.posKey.ifBlank { it.posName }) == posKey }
                .sortedByDescending { it.soldAtMillis }

            val displayName = posMatch?.name?.trim()?.ifBlank { null }
                ?: incomeGroup?.displayName?.trim()?.ifBlank { null }
                ?: matchingEmp?.assignedPointOfSale?.trim()?.ifBlank { null }
                ?: matchingEmp?.assignedPosName?.trim()?.ifBlank { null }
                ?: salesForPoint.firstOrNull()?.posName?.trim()?.ifBlank { null }
                ?: posKey.lowercase(Locale.ROOT).replaceFirstChar { it.titlecase(Locale.ROOT) }

            val empEmail = matchingEmp?.resolvedEmail().orEmpty()
            val hasEmail = PosEmployeeAccess.isValidEmail(empEmail) &&
                !empEmail.equals(PosEmployeeAccess.normalizeEmail(adminEmail), ignoreCase = true)

            val paidSalesForPoint = salesForPoint.filter { !it.lunchEntry && !it.dayClosedEntry && !it.dailySummaryEntry }
            val rawLunchPieces = salesForPoint.filter { it.lunchEntry && !it.dayClosedEntry }.sumOf { it.quantity }
            val closedDocForPoint = salesForPoint.firstOrNull { it.dayClosedEntry }
            val manualDiscountForPoint = paidSalesForPoint.sumOf { it.manualDiscount.coerceAtLeast(0.0) }
            val discountedCountForPoint = paidSalesForPoint.count { it.manualDiscount > 0.005 }
            val rawSoldPieces = paidSalesForPoint.sumOf { it.quantity }
            val rawSoldRevenue = paidSalesForPoint.sumOf { it.totalAmount }
            val latestSaleMs = salesForPoint.maxOfOrNull { it.soldAtMillis } ?: 0L

            val adminEditMs = getAdminEditTimestampMillis(todayKey, posKey)
            val isConfirmedLocked = incomeGroup?.isConfirmedLocked == true
            val useAdminOverride = shouldApplyAdminOverride(
                incomeGroup = incomeGroup,
                adminEditMs = adminEditMs,
                latestSaleMs = latestSaleMs,
                rawSoldPieces = rawSoldPieces,
                hasAnyLiveSales = salesForPoint.isNotEmpty()
            )

            val effectiveSoldPieces = if (useAdminOverride && incomeGroup != null) {
                incomeGroup.totalSoldPieces
            } else {
                rawSoldPieces
            }
            val effectiveSoldRevenue = if (useAdminOverride && incomeGroup != null) {
                incomeGroup.totalSalesRevenue
            } else {
                rawSoldRevenue
            }
            val effectiveLunchPieces = if (useAdminOverride && incomeGroup != null) {
                incomeGroup.totalLunchPieces
            } else {
                rawLunchPieces
            }
            val effectiveIsDayClosed = (closedDocForPoint != null) || isConfirmedLocked
            val effectiveClosedLeftover = when {
                useAdminOverride && incomeGroup != null -> incomeGroup.totalLeftoverPieces
                closedDocForPoint != null -> closedDocForPoint.quantity.coerceAtLeast(0L)
                else -> 0L
            }

            MonitorPosStatusUiModel(
                posKey = posKey,
                posName = displayName,
                employeeName = matchingEmp?.name?.trim().orEmpty(),
                employeeEmail = empEmail,
                hasEmailAccess = hasEmail && (matchingEmp?.isActive == true),
                unitPrice = incomeGroup?.unitPrice?.takeIf { it > 0.0 }
                    ?: posMatch?.sellingPrice?.takeIf { it > 0.0 }
                    ?: defaultPrice,
                assignedDailyPieces = incomeGroup?.totalDeliveredPieces ?: 0L,
                productionBreakdownLabel = incomeGroup?.breakdownLabel.orEmpty(),
                soldTodayPieces = effectiveSoldPieces,
                soldTodayRevenue = effectiveSoldRevenue,
                salesCountToday = paidSalesForPoint.size,
                lastSaleMillis = paidSalesForPoint.maxOfOrNull { it.soldAtMillis }
                    ?: salesForPoint.maxOfOrNull { it.soldAtMillis }
                    ?: 0L,
                todaySales = salesForPoint,
                lunchPiecesToday = effectiveLunchPieces,
                configuredLunchPieces = posMatch?.lunchPieces?.coerceIn(0L, 50L) ?: 0L,
                manualDiscountToday = manualDiscountForPoint,
                discountedSalesCountToday = discountedCountForPoint,
                isDayClosedToday = effectiveIsDayClosed,
                closedLeftoverPiecesToday = effectiveClosedLeftover,
                linkedIncomeTxId = incomeGroup?.primaryTx?.id.orEmpty(),
                confirmedLocked = isConfirmedLocked,
                adminOverrideActive = useAdminOverride
            )
        }.sortedWith(
            compareByDescending<MonitorPosStatusUiModel> { it.accountedTodayPieces > 0L || it.isDayClosedToday || it.confirmedLocked }
                .thenByDescending { it.assignedDailyPieces }
                .thenBy { it.posName.lowercase(Locale.ROOT) }
        )
    }

    /**
     * Resolves an employee's canonical Point of Sale key and display name using assignedPointOfSale,
     * assignedPosName, POS catalog matching, and EmployeeRecord.findManagerForPointOfSale fallback.
     */
    private fun resolveEmployeePosKeyAndName(
        emp: EmployeeRecord,
        allEmployees: List<EmployeeRecord>,
        pointsOfSale: List<PointOfSale>
    ): Pair<String, String> {
        val rawAssigned = emp.assignedPointOfSale.trim().ifBlank { emp.assignedPosName.trim() }
        if (rawAssigned.isNotBlank()) {
            val canonical = ProductionPreset.canonicalPosKey(rawAssigned)
            val matchedPos = pointsOfSale.firstOrNull {
                ProductionPreset.canonicalPosKey(it.name) == canonical
            } ?: pointsOfSale.firstOrNull {
                val posNorm = normalizeForMatch(it.name)
                val empNorm = normalizeForMatch(rawAssigned)
                posNorm.isNotBlank() && empNorm.isNotBlank() && (posNorm.contains(empNorm) || empNorm.contains(posNorm))
            }
            val finalKey = matchedPos?.let { ProductionPreset.canonicalPosKey(it.name) }?.ifBlank { canonical }
                ?: canonical.ifBlank { "GENERAL" }
            val finalName = matchedPos?.name?.trim()?.ifBlank { rawAssigned } ?: rawAssigned
            return finalKey to finalName
        }

        // Fallback if assignedPointOfSale wasn't explicitly typed: match via findManagerForPointOfSale
        val managedPos = pointsOfSale.firstOrNull { pos ->
            EmployeeRecord.findManagerForPointOfSale(pos.name, allEmployees)?.id == emp.id
        }
        if (managedPos != null) {
            val key = ProductionPreset.canonicalPosKey(managedPos.name).ifBlank { "GENERAL" }
            return key to managedPos.name.trim().ifBlank { key }
        }
        return "GENERAL" to "General"
    }

    /**
     * Syncs /pos_employee_access/{email} documents in Firestore whenever Admin edits an employee's
     * email/POS, updates daily production, or creates/pays pending payroll so registered employees
     * immediately see their POS quota and any pending payroll banner in their name—without granting
     * access to Admin's private payroll or ledger collections.
     */
    private fun syncEmployeeAccessDirectory(
        employees: List<EmployeeRecord>,
        pointsOfSale: List<PointOfSale>,
        todayPosIncomeByPoint: Map<String, TodayPosIncomeGroup>,
        payrollRecords: List<PayrollRecord>,
        expenseTransactions: List<LedgerTransaction>,
        paymentPlans: List<PaymentPlanUiModel>,
        completedPaymentPlans: List<PaymentPlanUiModel>
    ) {
        if (userId.isBlank()) return
        val normalizedAdminEmail = PosEmployeeAccess.normalizeEmail(adminEmail)
        val todayKey = PosRouteSale.todayDateKey()
        val fallbackPrice = pointsOfSale.firstOrNull { it.sellingPrice > 0.0 }?.sellingPrice ?: 20.0
        val firstTokenCounts = buildFirstTokenCounts(employees)

        val desiredByEmail = linkedMapOf<String, PosEmployeeAccess>()
        employees.forEach { emp ->
            val cleanEmail = PosEmployeeAccess.normalizeEmail(emp.resolvedEmail())
            if (!PosEmployeeAccess.isValidEmail(cleanEmail)) return@forEach
            // Never overwrite or hijack the Admin's own Google email as an employee-only session
            if (normalizedAdminEmail.isNotBlank() && cleanEmail == normalizedAdminEmail) return@forEach

            val (canonicalKey, posName) = resolveEmployeePosKeyAndName(
                emp = emp,
                allEmployees = employees,
                pointsOfSale = pointsOfSale
            )
            val matchedPos = pointsOfSale.firstOrNull {
                ProductionPreset.canonicalPosKey(it.name) == canonicalKey
            }
            val matchedIncomeGroup = todayPosIncomeByPoint[canonicalKey]
                ?: todayPosIncomeByPoint.entries.firstOrNull { (k, _) ->
                    ProductionPreset.canonicalPosKey(k) == canonicalKey
                }?.value
            val price = matchedIncomeGroup?.unitPrice?.takeIf { it > 0.0 }
                ?: matchedPos?.sellingPrice?.takeIf { it > 0.0 }
                ?: fallbackPrice
            val lunchPieces = matchedPos?.lunchPieces?.coerceIn(0L, 50L) ?: 0L
            val assignedPieces = matchedIncomeGroup?.totalDeliveredPieces ?: 0L
            val confirmedLocked = matchedIncomeGroup?.isConfirmedLocked == true

            val todaySalesForEmp = latestAllSales.filter { sale ->
                sale.dateKey == todayKey && ProductionPreset.canonicalPosKey(sale.posKey.ifBlank { sale.posName }) == canonicalKey
            }
            val empRawSoldPieces = todaySalesForEmp
                .filter { !it.lunchEntry && !it.dayClosedEntry && !it.dailySummaryEntry }
                .sumOf { it.quantity }
            val latestSaleMs = todaySalesForEmp.maxOfOrNull { it.soldAtMillis } ?: 0L
            val adminEditMs = getAdminEditTimestampMillis(todayKey, canonicalKey)
            val adminOverrideActive = shouldApplyAdminOverride(
                incomeGroup = matchedIncomeGroup,
                adminEditMs = adminEditMs,
                latestSaleMs = latestSaleMs,
                rawSoldPieces = empRawSoldPieces,
                hasAnyLiveSales = todaySalesForEmp.isNotEmpty()
            )
            val overrideAtMs = if (adminOverrideActive) {
                adminEditMs.takeIf { it > 0L } ?: System.currentTimeMillis()
            } else {
                0L
            }

            val pendingSummary = computePendingPayrollForPerson(
                employee = emp,
                employeeId = emp.id,
                personName = emp.name,
                allEmployees = employees,
                firstTokenCounts = firstTokenCounts,
                payrollRecords = payrollRecords,
                expenseTransactions = expenseTransactions,
                paymentPlans = paymentPlans,
                completedPaymentPlans = completedPaymentPlans
            )

            desiredByEmail[cleanEmail] = PosEmployeeAccess(
                id = cleanEmail,
                ownerUserId = userId,
                employeeId = emp.id.ifBlank { cleanEmail },
                employeeName = emp.name.trim().ifBlank { "Empleado" },
                employeeEmail = cleanEmail,
                posKey = canonicalKey,
                posName = posName,
                unitPrice = price,
                assignedDailyPieces = assignedPieces,
                assignedDateKey = todayKey,
                isActive = emp.isActive,
                hasPendingPayroll = pendingSummary.hasPending,
                pendingPayrollAmount = pendingSummary.totalAmount,
                pendingPayrollCount = pendingSummary.count,
                pendingPayrollLabel = pendingSummary.label,
                lunchPieces = lunchPieces,
                confirmedLocked = confirmedLocked,
                adminOverrideActive = adminOverrideActive,
                adminOverrideSoldPieces = if (adminOverrideActive) (matchedIncomeGroup?.totalSoldPieces ?: 0L) else 0L,
                adminOverrideLunchPieces = if (adminOverrideActive) (matchedIncomeGroup?.totalLunchPieces ?: 0L).coerceIn(0L, 50L) else 0L,
                adminOverrideLeftoverPieces = if (adminOverrideActive) (matchedIncomeGroup?.totalLeftoverPieces ?: 0L) else 0L,
                adminOverrideRevenue = if (adminOverrideActive) (matchedIncomeGroup?.totalSalesRevenue ?: 0.0) else 0.0,
                adminOverrideAtMillis = overrideAtMs
            )
        }

        val signature = desiredByEmail.entries
            .sortedBy { it.key }
            .joinToString("|") { (email, a) ->
                "$email:${a.employeeId}:${a.employeeName}:${a.posKey}:${a.posName}:${a.unitPrice}:${a.assignedDailyPieces}:${a.assignedDateKey}:${a.isActive}:${a.hasPendingPayroll}:${a.pendingPayrollAmount}:${a.pendingPayrollCount}:${a.pendingPayrollLabel}:${a.lunchPieces}:${a.confirmedLocked}:${a.adminOverrideActive}:${a.adminOverrideSoldPieces}:${a.adminOverrideLunchPieces}:${a.adminOverrideLeftoverPieces}:${a.adminOverrideRevenue}:${a.adminOverrideAtMillis}"
            }
        if (signature == lastSyncedAccessSignature) return

        // Cancel any in-flight sync so older snapshots can NEVER overwrite newer data
        syncAccessJob?.cancel()
        syncAccessJob = viewModelScope.launch {
            runCatching {
                val existingList = repository.listOwnerEmployeeAccess(userId).getOrThrow()
                val existingByEmail = existingList.associateBy { PosEmployeeAccess.normalizeEmail(it.employeeEmail) }

                // Upsert desired active/configured employee accesses (throw on failure so signature isn't cached prematurely)
                desiredByEmail.values.forEach { access ->
                    val existing = existingByEmail[access.employeeEmail]
                    val needsWrite = existing == null ||
                        existing.employeeId != access.employeeId ||
                        existing.employeeName != access.employeeName ||
                        existing.posKey != access.posKey ||
                        existing.posName != access.posName ||
                        existing.unitPrice != access.unitPrice ||
                        existing.assignedDailyPieces != access.assignedDailyPieces ||
                        existing.assignedDateKey != access.assignedDateKey ||
                        existing.isActive != access.isActive ||
                        existing.hasPendingPayroll != access.hasPendingPayroll ||
                        existing.pendingPayrollAmount != access.pendingPayrollAmount ||
                        existing.pendingPayrollCount != access.pendingPayrollCount ||
                        existing.pendingPayrollLabel != access.pendingPayrollLabel ||
                        existing.lunchPieces != access.lunchPieces ||
                        existing.confirmedLocked != access.confirmedLocked ||
                        existing.adminOverrideActive != access.adminOverrideActive ||
                        existing.adminOverrideSoldPieces != access.adminOverrideSoldPieces ||
                        existing.adminOverrideLunchPieces != access.adminOverrideLunchPieces ||
                        existing.adminOverrideLeftoverPieces != access.adminOverrideLeftoverPieces ||
                        kotlin.math.abs(existing.adminOverrideRevenue - access.adminOverrideRevenue) > 0.009 ||
                        existing.adminOverrideAtMillis != access.adminOverrideAtMillis
                    if (needsWrite) {
                        repository.upsertEmployeeAccess(userId, access).getOrThrow()
                    }
                }

                // Remove stale email documents that are no longer assigned to any employee
                existingByEmail.keys
                    .filter { it !in desiredByEmail }
                    .forEach { staleEmail ->
                        repository.deleteEmployeeAccess(staleEmail).getOrThrow()
                    }

                // Mark signature synced ONLY after every Firestore write succeeds
                lastSyncedAccessSignature = signature
            }.onFailure { err ->
                if (err is CancellationException) throw err
                Log.w(tag, "Employee access directory sync failed (will retry): ${err.message}")
            }
        }
    }

    private fun buildFirstTokenCounts(employees: List<EmployeeRecord>): Map<String, Int> {
        val counts = mutableMapOf<String, Int>()
        employees.forEach { emp ->
            val token = normalizeForMatch(emp.name).split(" ").firstOrNull().orEmpty()
            if (token.length >= 3) {
                counts[token] = (counts[token] ?: 0) + 1
            }
        }
        return counts
    }

    private fun normalizeForMatch(raw: String): String {
        if (raw.isBlank()) return ""
        val decomposed = Normalizer.normalize(raw, Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
    }

    private fun textMentionsPerson(
        haystack: String,
        personName: String,
        firstTokenCounts: Map<String, Int>
    ): Boolean {
        val cleanTarget = normalizeForMatch(personName)
        if (cleanTarget.length < 2) return false
        val cleanHaystack = normalizeForMatch(haystack)
        if (cleanHaystack.isBlank()) return false

        val fullPattern = Regex("(?<![a-z0-9])${Regex.escape(cleanTarget)}(?![a-z0-9])")
        if (fullPattern.containsMatchIn(cleanHaystack)) return true

        val tokens = cleanTarget.split(" ").filter { it.isNotBlank() }
        if (tokens.size > 1) {
            val firstToken = tokens.first()
            if (firstToken.length >= 3 && (firstTokenCounts[firstToken] ?: 0) <= 1) {
                val firstPattern = Regex("(?<![a-z0-9])${Regex.escape(firstToken)}(?![a-z0-9])")
                if (firstPattern.containsMatchIn(cleanHaystack)) return true
            }
        }
        return false
    }

    private fun isWeekOnOrBefore(year: Long, weekOfYear: Long, maxYear: Long, maxWeek: Long): Boolean {
        return year < maxYear || (year == maxYear && weekOfYear <= maxWeek)
    }

    /**
     * Computes ALL pending payrolls for a person matching PayrollScreen 1:1:
     * 1. Explicit PayrollRecord docs with status == PENDING.
     * 2. Active/unpaid weekly Nómina PaymentPlans (via LedgerViewModel.computePayrollPlanEmployeeRows)
     *    for current & past weeks where this employee still has pendingNetPay > 0 and no PAID receipt.
     * 3. Any pending (EN_CAJA) payroll abonos specifically tagged for this employee.
     * 4. Direct standalone PENDING payroll expense transactions mentioning this employee.
     * Deduplicated per (year, weekOfYear) so a week is never double-counted.
     */
    private fun computePendingPayrollForPerson(
        employee: EmployeeRecord?,
        employeeId: String,
        personName: String,
        allEmployees: List<EmployeeRecord>,
        firstTokenCounts: Map<String, Int>,
        payrollRecords: List<PayrollRecord>,
        expenseTransactions: List<LedgerTransaction>,
        paymentPlans: List<PaymentPlanUiModel>,
        completedPaymentPlans: List<PaymentPlanUiModel>
    ): PendingPayrollSummary {
        val cleanEmpId = employeeId.trim()
        val cleanName = normalizeForMatch(personName)
        if (cleanEmpId.isBlank() && cleanName.length < 2) return PendingPayrollSummary()

        val nowMillis = System.currentTimeMillis()
        val (currentYear, currentWeek) = LedgerTransaction.computeYearAndWeek(nowMillis)
        val normalizedReceipts = payrollRecords.map { it.normalized() }
        val paidReceiptsOnly = normalizedReceipts.filter {
            it.status != PaymentStatus.PENDING.name && it.paymentStatus != PaymentStatus.PENDING.name
        }

        // Map of unique pending key (e.g. "WEEK_2026_52" or "TX_<id>") -> (amount, label)
        val pendingEntries = linkedMapOf<String, Pair<Double, String>>()

        // 1. Explicit PENDING PayrollRecord entries in /payroll_records
        normalizedReceipts.forEach { rec ->
            val isPending = rec.status == PaymentStatus.PENDING.name ||
                rec.paymentStatus == PaymentStatus.PENDING.name
            if (!isPending) return@forEach

            val matchesId = cleanEmpId.isNotBlank() && rec.employeeId.trim() == cleanEmpId
            val matchesName = cleanName.length >= 2 && (
                normalizeForMatch(rec.employeeName) == cleanName ||
                    textMentionsPerson(rec.employeeName, personName, firstTokenCounts)
                )
            if (matchesId || matchesName) {
                val (rY, rW) = if (rec.year in 2001L..2100L && rec.weekOfYear in 1L..53L) {
                    rec.year to rec.weekOfYear
                } else {
                    LedgerTransaction.computeYearAndWeek(
                        rec.paidAtMillis.takeIf { it > 0L } ?: rec.periodEndMillis.takeIf { it > 0L } ?: nowMillis
                    )
                }
                val key = "WEEK_${rY}_$rW"
                val label = rec.periodLabel.trim().ifBlank { "Nómina Sem $rW" }
                pendingEntries[key] = rec.netAmount.coerceAtLeast(0.0) to label
            }
        }

        // 2. Unpaid weekly Nómina PaymentPlans (including funded/ready-to-pay plans where !isMarkedAsPaid)
        val unpaidPayrollPlans = (paymentPlans + completedPaymentPlans)
            .distinctBy { it.plan.id }
            .filter { planUi ->
                !planUi.isMarkedAsPaid &&
                    PaymentPlan.isDirectPayPlanName("${planUi.plan.name} ${planUi.plan.displayLabel}")
            }
            .sortedByDescending { it.plan.dueDateMillis }

        unpaidPayrollPlans.forEach { planUi ->
            val (pY, pW) = LedgerViewModel.resolvePayrollPlanYearAndWeek(planUi, nowMillis)
                ?: return@forEach
            if (!isWeekOnOrBefore(pY, pW, currentYear, currentWeek)) return@forEach

            val weekKey = "WEEK_${pY}_$pW"
            if (pendingEntries.containsKey(weekKey)) return@forEach

            val rows = LedgerViewModel.computePayrollPlanEmployeeRows(
                planUi = planUi,
                employees = allEmployees,
                payrollRecords = paidReceiptsOnly,
                nowMillis = nowMillis
            )
            val matchedRow = rows.firstOrNull { row ->
                (cleanEmpId.isNotBlank() && row.employee.id == cleanEmpId) ||
                    (cleanName.length >= 2 && normalizeForMatch(row.employee.name) == cleanName)
            }

            if (matchedRow != null && matchedRow.officialReceipt == null && matchedRow.pendingNetPay > 0.01) {
                val label = planUi.plan.displayLabel.trim()
                    .ifBlank { planUi.plan.name.trim() }
                    .ifBlank { "Nómina Sem $pW" }
                pendingEntries[weekKey] = matchedRow.pendingNetPay to label
            } else if (
                matchedRow == null &&
                planUi.remainingAmount > 0.01 &&
                textMentionsPerson("${planUi.plan.name} ${planUi.plan.displayLabel}", personName, firstTokenCounts)
            ) {
                // Custom single-employee Nómina plan explicitly titled with this employee's name
                val label = planUi.plan.displayLabel.trim().ifBlank { planUi.plan.name.trim() }
                pendingEntries["PLAN_${planUi.plan.id}"] = planUi.remainingAmount to label
            }
        }

        // 3. Pending (EN_CAJA) contributions tagged for this employee inside any Nómina plan (if week not already counted)
        val allPayrollPlans = (paymentPlans + completedPaymentPlans)
            .distinctBy { it.plan.id }
            .filter { planUi ->
                PaymentPlan.isDirectPayPlanName("${planUi.plan.name} ${planUi.plan.displayLabel}")
            }

        allPayrollPlans.forEach { planUi ->
            val (pY, pW) = LedgerViewModel.resolvePayrollPlanYearAndWeek(planUi, nowMillis)
                ?: (currentYear to currentWeek)
            val weekKey = "WEEK_${pY}_$pW"
            if (pendingEntries.containsKey(weekKey)) return@forEach

            val empEnCajaContribs = planUi.contributions.filter { contrib ->
                if (contrib.resolveStatusForPlan(planUi.plan) == ContributionStatus.PAGADO) return@filter false
                val taggedIdMatch = cleanEmpId.isNotBlank() && contrib.payrollEmployeeId == cleanEmpId
                val noteMatch = textMentionsPerson(
                    PaymentContribution.cleanStatusMarkers(contrib.note),
                    personName,
                    firstTokenCounts
                )
                taggedIdMatch || noteMatch
            }
            if (empEnCajaContribs.isNotEmpty()) {
                val enCajaSum = empEnCajaContribs.sumOf { it.amount.coerceAtLeast(0.0) }
                if (enCajaSum > 0.01) {
                    val label = planUi.plan.displayLabel.trim()
                        .ifBlank { planUi.plan.name.trim() }
                        .ifBlank { "Nómina Sem $pW" }
                    pendingEntries[weekKey] = enCajaSum to label
                }
            }
        }

        // 4. Direct standalone PENDING payroll Expense transactions in /transactions (excluding synced plan entries already counted)
        expenseTransactions.forEach { tx ->
            if (tx.type != TransactionType.EXPENSE.name || tx.paymentStatus != PaymentStatus.PENDING.name) {
                return@forEach
            }
            val combinedCategory = normalizeForMatch("${tx.category} ${tx.reason}")
            val isPayrollRelated = combinedCategory.contains("nomina") ||
                combinedCategory.contains("sueldo") ||
                combinedCategory.contains("salario")
            if (!isPayrollRelated) return@forEach

            if (!textMentionsPerson("${tx.reason} ${tx.details}", personName, firstTokenCounts)) {
                return@forEach
            }
            val (tY, tW) = if (tx.year in 2001L..2100L && tx.weekOfYear in 1L..53L) {
                tx.year to tx.weekOfYear
            } else {
                LedgerTransaction.computeYearAndWeek(tx.dateMillis.takeIf { it > 0L } ?: nowMillis)
            }
            val weekKey = "WEEK_${tY}_$tW"
            if (tx.id.startsWith("tx_pay_") && pendingEntries.containsKey(weekKey)) {
                return@forEach
            }
            if (!pendingEntries.containsKey(weekKey)) {
                pendingEntries["TX_${tx.id.ifBlank { weekKey }}"] =
                    tx.amount.coerceAtLeast(0.0) to tx.reason.trim().ifBlank { "Nómina pendiente" }
            }
        }

        if (pendingEntries.isEmpty()) return PendingPayrollSummary()

        val count = pendingEntries.size.toLong()
        val totalAmount = kotlin.math.round(pendingEntries.values.sumOf { it.first } * 100.0) / 100.0
        val labels = pendingEntries.values.map { it.second }.filter { it.isNotBlank() }.distinct()
        val resolvedLabel = when {
            count == 1L -> labels.firstOrNull().orEmpty().ifBlank { "Pago pendiente de entrega" }.take(120)
            labels.isNotEmpty() -> labels.take(2).joinToString(" • ").take(120)
            else -> "$count nóminas pendientes"
        }

        return PendingPayrollSummary(
            hasPending = true,
            totalAmount = totalAmount.coerceAtLeast(0.0),
            count = count,
            label = resolvedLabel
        )
    }

    fun setManualInventoryAdjustment(deltaPieces: Long) {
        val dateKey = PosRouteSale.todayDateKey()
        val nextAdj = (_uiState.value.manualAdjustmentPieces + deltaPieces).coerceIn(-500L, 1000L)
        prefs.edit().putLong(adjustmentPrefKey(dateKey), nextAdj).apply()
        _uiState.update { it.copy(todayDateKey = dateKey, manualAdjustmentPieces = nextAdj) }
    }

    fun setExactDailyInventory(targetPieces: Long) {
        val dateKey = PosRouteSale.todayDateKey()
        val safeTarget = targetPieces.coerceIn(0L, 2000L)
        val neededDelta = (safeTarget - _uiState.value.productionAssignedPieces).coerceIn(-500L, 1000L)
        prefs.edit().putLong(adjustmentPrefKey(dateKey), neededDelta).apply()
        _uiState.update { it.copy(todayDateKey = dateKey, manualAdjustmentPieces = neededDelta) }
    }

    fun resetManualInventoryAdjustment() {
        val dateKey = PosRouteSale.todayDateKey()
        prefs.edit().putLong(adjustmentPrefKey(dateKey), 0L).apply()
        _uiState.update { it.copy(todayDateKey = dateKey, manualAdjustmentPieces = 0L) }
    }

    fun recordQuickSale(
        quantity: Int,
        manualDiscount: Double = 0.0,
        onCompleted: () -> Unit = {}
    ) {
        val cleanQty = quantity.coerceIn(1, 500)
        if (_uiState.value.isRecordingSale) return

        viewModelScope.launch {
            _uiState.update { it.copy(isRecordingSale = true, errorMessage = null, lastSaleFeedback = null) }

            val nowMillis = System.currentTimeMillis()
            val todayKey = PosRouteSale.todayDateKey(nowMillis)
            val price = _uiState.value.unitPrice.coerceAtLeast(0.01)
            val grossTotal = cleanQty.toDouble() * price
            val maxAllowedDiscount = (grossTotal - 0.01).coerceAtLeast(0.0).coerceAtMost(10000.0)
            val safeDiscount = kotlin.math.round(manualDiscount.coerceIn(0.0, maxAllowedDiscount) * 100.0) / 100.0
            val netTotal = (kotlin.math.round((grossTotal - safeDiscount) * 100.0) / 100.0).coerceAtLeast(0.01)

            val newSale = PosRouteSale(
                userId = userId,
                posKey = "JOSUE",
                posName = _uiState.value.posDisplayName.ifBlank { "Josué" },
                dateKey = todayKey,
                quantity = cleanQty.toLong(),
                unitPrice = price,
                totalAmount = netTotal,
                latitude = 0.0,
                longitude = 0.0,
                accuracyMeters = 0.0,
                hasGpsFix = false,
                soldAtMillis = nowMillis,
                recordedByUid = userId,
                recordedByEmail = PosEmployeeAccess.normalizeEmail(adminEmail),
                recordedByName = _uiState.value.posDisplayName.ifBlank { "Josué" },
                manualDiscount = safeDiscount
            )

            val result = repository.recordSale(newSale)
            result.fold(
                onSuccess = {
                    val discountSuffix = if (safeDiscount > 0.005) {
                        " • Desc. -$${LedgerViewModel.formatAmount(safeDiscount)}"
                    } else {
                        ""
                    }
                    _uiState.update { state ->
                        state.copy(
                            isRecordingSale = false,
                            lastSaleFeedback = "Venta de $cleanQty ${if (cleanQty == 1) "gordita" else "gorditas"} ($${LedgerViewModel.formatAmount(netTotal)})$discountSuffix"
                        )
                    }
                    onCompleted()
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isRecordingSale = false,
                            errorMessage = err.message ?: "No se pudo guardar la venta."
                        )
                    }
                }
            )
        }
    }

    fun toggleTodayLunch() {
        val state = _uiState.value
        if (state.isTogglingLunch) return
        val todayKey = PosRouteSale.todayDateKey()
        val existingLunchDocs = state.todaySales.filter { it.lunchEntry }

        viewModelScope.launch {
            _uiState.update { it.copy(isTogglingLunch = true, errorMessage = null, lastSaleFeedback = null) }
            if (existingLunchDocs.isNotEmpty()) {
                var firstErr: Throwable? = null
                existingLunchDocs.forEach { doc ->
                    repository.deleteSale(doc.id).onFailure { err ->
                        if (firstErr == null) firstErr = err
                    }
                }
                if (firstErr != null) {
                    _uiState.update {
                        it.copy(
                            isTogglingLunch = false,
                            errorMessage = firstErr?.message ?: "No se pudo desactivar el almuerzo."
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isTogglingLunch = false,
                            lastSaleFeedback = "Almuerzo desactivado • Piezas devueltas a la cuenta"
                        )
                    }
                }
            } else {
                val qty = state.configuredLunchPieces.coerceIn(0L, 50L)
                if (qty <= 0L) {
                    _uiState.update {
                        it.copy(
                            isTogglingLunch = false,
                            errorMessage = "Configura primero cuántas gorditas de almuerzo tiene ${state.posDisplayName} en Puntos de Venta."
                        )
                    }
                    return@launch
                }
                val lunchId = PosRouteSale.lunchDocumentId("JOSUE", todayKey)
                val lunchSale = PosRouteSale(
                    id = lunchId,
                    userId = userId,
                    posKey = "JOSUE",
                    posName = state.posDisplayName.ifBlank { "Josué" },
                    dateKey = todayKey,
                    quantity = qty,
                    unitPrice = state.unitPrice.coerceAtLeast(0.0),
                    totalAmount = 0.0,
                    latitude = 0.0,
                    longitude = 0.0,
                    accuracyMeters = 0.0,
                    hasGpsFix = false,
                    soldAtMillis = System.currentTimeMillis(),
                    recordedByUid = userId,
                    recordedByEmail = PosEmployeeAccess.normalizeEmail(adminEmail),
                    recordedByName = state.posDisplayName.ifBlank { "Josué" },
                    lunchEntry = true
                )
                repository.recordSale(lunchSale).fold(
                    onSuccess = {
                        val unitWord = if (qty == 1L) "gordita" else "gorditas"
                        _uiState.update {
                            it.copy(
                                isTogglingLunch = false,
                                lastSaleFeedback = "Almuerzo activado • -$qty $unitWord descontadas de la cuenta"
                            )
                        }
                    },
                    onFailure = { err ->
                        _uiState.update {
                            it.copy(
                                isTogglingLunch = false,
                                errorMessage = err.message ?: "No se pudo activar el almuerzo."
                            )
                        }
                    }
                )
            }
        }
    }

    fun closeDayWithLeftovers(onCompleted: () -> Unit = {}) {
        val state = _uiState.value
        if (state.isClosingDay) return
        val todayKey = PosRouteSale.todayDateKey()
        val leftover = state.remainingInventory.coerceIn(0L, 10_000L)

        viewModelScope.launch {
            _uiState.update { it.copy(isClosingDay = true, errorMessage = null, lastSaleFeedback = null) }
            val closeId = PosRouteSale.dayClosedDocumentId("JOSUE", todayKey)
            val closeDoc = PosRouteSale(
                id = closeId,
                userId = userId,
                posKey = "JOSUE",
                posName = state.posDisplayName.ifBlank { "Josué" },
                dateKey = todayKey,
                quantity = leftover,
                unitPrice = state.unitPrice.coerceAtLeast(0.0),
                totalAmount = 0.0,
                latitude = 0.0,
                longitude = 0.0,
                accuracyMeters = 0.0,
                hasGpsFix = false,
                soldAtMillis = System.currentTimeMillis(),
                recordedByUid = userId,
                recordedByEmail = PosEmployeeAccess.normalizeEmail(adminEmail),
                recordedByName = state.posDisplayName.ifBlank { "Josué" },
                lunchEntry = false,
                dayClosedEntry = true
            )
            repository.recordSale(closeDoc).fold(
                onSuccess = {
                    val unitWord = if (leftover == 1L) "gordita" else "gorditas"
                    val summaryMsg = if (leftover > 0L) {
                        "Día cerrado • Sobraron $leftover $unitWord"
                    } else {
                        "Día cerrado • Todas las gorditas vendidas"
                    }
                    _uiState.update {
                        it.copy(
                            isClosingDay = false,
                            lastSaleFeedback = summaryMsg
                        )
                    }
                    onCompleted()
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isClosingDay = false,
                            errorMessage = err.message ?: "No se pudo cerrar el día."
                        )
                    }
                }
            )
        }
    }

    fun reopenDay(onCompleted: () -> Unit = {}) {
        val state = _uiState.value
        if (state.isClosingDay) return
        val todayKey = PosRouteSale.todayDateKey()
        val closeDocs = state.todaySales.filter { it.dayClosedEntry }
        val idsToDelete = closeDocs.mapNotNull { it.id.takeIf(String::isNotBlank) }
            .ifEmpty { listOf(PosRouteSale.dayClosedDocumentId("JOSUE", todayKey)) }

        viewModelScope.launch {
            _uiState.update { it.copy(isClosingDay = true, errorMessage = null, lastSaleFeedback = null) }
            var firstErr: Throwable? = null
            idsToDelete.forEach { docId ->
                repository.deleteSale(docId).onFailure { err ->
                    if (firstErr == null) firstErr = err
                }
            }
            if (firstErr != null) {
                _uiState.update {
                    it.copy(
                        isClosingDay = false,
                        errorMessage = firstErr?.message ?: "No se pudo reabrir el día."
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isClosingDay = false,
                        lastSaleFeedback = "Día reabierto • Puedes continuar vendiendo"
                    )
                }
                onCompleted()
            }
        }
    }

    fun deleteSale(saleId: String) {
        viewModelScope.launch {
            val result = repository.deleteSale(saleId)
            result.onFailure { err ->
                _uiState.update {
                    it.copy(errorMessage = err.message ?: "No se pudo eliminar la venta.")
                }
            }
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(lastSaleFeedback = null, errorMessage = null) }
    }

    fun clearLiveRemoteSaleBanner() {
        _uiState.update { it.copy(liveRemoteSaleBanner = null) }
    }
}
