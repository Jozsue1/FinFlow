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
import com.example.data.model.GpsCoordinateFix
import com.example.data.model.LedgerTransaction
import com.example.data.model.MonitorPosStatusUiModel
import com.example.data.model.OptimizedRoutePlan
import com.example.data.model.PaymentContribution
import com.example.data.model.PaymentPlan
import com.example.data.model.PaymentStatus
import com.example.data.model.PayrollRecord
import com.example.data.model.PointOfSale
import com.example.data.model.PosEmployeeAccess
import com.example.data.model.PosRouteSale
import com.example.data.model.ProductionPreset
import com.example.data.model.TransactionType
import com.example.data.repository.PosRouteSaleRepository
import com.example.location.PosRouteOptimizer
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
    val currentLocation: GpsCoordinateFix? = null,
    val hasLocationPermission: Boolean = false,
    val optimizedRoute: OptimizedRoutePlan = OptimizedRoutePlan(),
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
        get() = (totalDailyInventory - accountedTodayPieces).coerceAtLeast(0L)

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
            todayDateKey = PosRouteSale.todayDateKey(),
            hasLocationPermission = PosRouteOptimizer.hasLocationPermission(context),
            currentLocation = PosRouteOptimizer.getBestLastKnownFix(context)
        )
    )
    val uiState: StateFlow<PosJosueUiState> = _uiState.asStateFlow()

    // Cached snapshots for live Monitor & employee directory sync
    private var latestAllSales: List<PosRouteSale> = emptyList()
    private var latestProductionPresets: List<ProductionPreset> = emptyList()
    private var latestPointsOfSale: List<PointOfSale> = emptyList()
    private var latestEmployees: List<EmployeeRecord> = emptyList()
    private var latestProductionByPoint: Map<String, ProductionPreset.Companion.PointDailyProduction> = emptyMap()
    private var latestPayrollRecords: List<PayrollRecord> = emptyList()
    private var latestExpenseTransactions: List<LedgerTransaction> = emptyList()
    private var latestPaymentPlans: List<PaymentPlanUiModel> = emptyList()
    private var latestCompletedPaymentPlans: List<PaymentPlanUiModel> = emptyList()
    private var latestIsDashboardReady: Boolean = false

    // Remote bell alert deduplication (never chimes on initial Firestore snapshot load)
    private var hasReceivedInitialSalesSnapshot = false
    private val seenSaleIds = mutableSetOf<String>()

    // Active continuous foreground GPS listener cleanup
    private var stopGpsUpdates: (() -> Unit)? = null

    // Serialized Firestore access directory sync job (prevents out-of-order race overwrites)
    private var syncAccessJob: Job? = null
    private var lastSyncedAccessSignature: String = ""

    // Listen to local ProductionScreen board changes so POS quota syncs immediately even before Firestore echoes back
    private val boardPrefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key != null && key.startsWith("board_json_") && latestProductionPresets.isNotEmpty()) {
            syncProductionCatalogAndEmployees(
                productionPresets = latestProductionPresets,
                pointsOfSale = latestPointsOfSale,
                employees = latestEmployees,
                payrollRecords = latestPayrollRecords,
                expenseTransactions = latestExpenseTransactions,
                paymentPlans = latestPaymentPlans,
                completedPaymentPlans = latestCompletedPaymentPlans,
                isDashboardReady = latestIsDashboardReady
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
        stopAutoGpsTracking()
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
                    recomputeDerivedUiState(remoteAlertBanner = null)
                    if (latestIsDashboardReady && latestProductionPresets.isNotEmpty()) {
                        syncEmployeeAccessDirectory(
                            employees = latestEmployees,
                            pointsOfSale = latestPointsOfSale,
                            productionByPoint = latestProductionByPoint,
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

    /**
     * Automatically keeps foreground GPS updates active whenever POS Josué is on screen.
     */
    fun startAutoGpsTracking() {
        val granted = PosRouteOptimizer.hasLocationPermission(context)
        _uiState.update { it.copy(hasLocationPermission = granted) }
        if (!granted) return
        if (stopGpsUpdates != null) return

        stopGpsUpdates = PosRouteOptimizer.startContinuousLocationUpdates(
            context = context,
            minTimeMs = 5_000L,
            minDistanceMeters = 8f
        ) { fix ->
            _uiState.update { state ->
                val updatedRoute = PosRouteOptimizer.computeOptimalRoute(
                    allSales = state.allSales,
                    currentLocation = fix
                )
                state.copy(
                    currentLocation = fix,
                    optimizedRoute = updatedRoute
                )
            }
        }
    }

    fun stopAutoGpsTracking() {
        stopGpsUpdates?.invoke()
        stopGpsUpdates = null
    }

    fun onLocationPermissionResult(granted: Boolean) {
        _uiState.update { it.copy(hasLocationPermission = granted) }
        if (granted) {
            startAutoGpsTracking()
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
                }
        }
    }

    /**
     * Synchronizes daily assigned production (matching ProductionScreen 1:1), POS catalog,
     * employee email login directory (/pos_employee_access/{email}), and safe pending payroll summaries.
     */
    fun syncProductionCatalogAndEmployees(
        productionPresets: List<ProductionPreset>,
        pointsOfSale: List<PointOfSale>,
        employees: List<EmployeeRecord>,
        payrollRecords: List<PayrollRecord> = emptyList(),
        expenseTransactions: List<LedgerTransaction> = emptyList(),
        paymentPlans: List<PaymentPlanUiModel> = emptyList(),
        completedPaymentPlans: List<PaymentPlanUiModel> = emptyList(),
        isDashboardReady: Boolean = true
    ) {
        latestProductionPresets = productionPresets
        latestPointsOfSale = pointsOfSale
        latestEmployees = employees
        latestPayrollRecords = payrollRecords
        latestExpenseTransactions = expenseTransactions
        latestPaymentPlans = paymentPlans
        latestCompletedPaymentPlans = completedPaymentPlans
        latestIsDashboardReady = isDashboardReady

        val cachedBoardJson = boardPrefs.getString("board_json_$userId", null)?.takeIf { it.isNotBlank() }
            ?: boardPrefs.getString("board_json_default_user", null)?.takeIf { it.isNotBlank() }
        val productionByPoint = ProductionPreset.computeDailyProductionByPoint(
            productionPresets = productionPresets,
            cachedBoardJson = cachedBoardJson
        )
        latestProductionByPoint = productionByPoint

        val josuePos = pointsOfSale.firstOrNull {
            ProductionPreset.canonicalPosKey(it.name) == "JOSUE"
        }
        val resolvedName = josuePos?.name?.trim()?.ifBlank { "Josué" } ?: "Josué"
        val resolvedPrice = when {
            josuePos != null && josuePos.sellingPrice > 0.0 -> josuePos.sellingPrice
            else -> pointsOfSale.firstOrNull { it.sellingPrice > 0.0 }?.sellingPrice ?: 20.0
        }
        val resolvedLunchPieces = josuePos?.lunchPieces?.coerceIn(0L, 50L) ?: 0L

        val josueProd = productionByPoint["JOSUE"]
        val finalAssigned = josueProd?.totalPieces ?: 0L
        val breakdownLabel = josueProd?.breakdownLabel.orEmpty()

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
                hasPendingPayroll = josuePayroll.hasPending,
                pendingPayrollAmount = josuePayroll.totalAmount,
                pendingPayrollCount = josuePayroll.count,
                pendingPayrollLabel = josuePayroll.label
            )
        }

        recomputeDerivedUiState(remoteAlertBanner = null)

        // Guard against cold-start overwrites: NEVER push 0L / false while Firestore dashboard or presets are still loading
        if (isDashboardReady && productionPresets.isNotEmpty() && employees.isNotEmpty()) {
            syncEmployeeAccessDirectory(
                employees = employees,
                pointsOfSale = pointsOfSale,
                productionByPoint = productionByPoint,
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
        val todayPaidSales = todayList.filter { !it.lunchEntry }
        val todayLunchPieces = todayList.filter { it.lunchEntry }.sumOf { it.quantity }
        val soldPieces = todayPaidSales.sumOf { it.quantity }
        val soldRev = todayPaidSales.sumOf { it.totalAmount }
        val todayDiscountTotal = todayPaidSales.sumOf { it.manualDiscount.coerceAtLeast(0.0) }
        val todayDiscountCount = todayPaidSales.count { it.manualDiscount > 0.005 }
        val currentFix = _uiState.value.currentLocation
        val routePlan = PosRouteOptimizer.computeOptimalRoute(
            allSales = josueSales.filter { !it.lunchEntry },
            currentLocation = currentFix
        )
        val dailyHistory = PosRouteOptimizer.buildDailyRouteHistory(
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
                optimizedRoute = routePlan,
                liveRemoteSaleBanner = remoteAlertBanner ?: state.liveRemoteSaleBanner
            )
        }
    }

    private fun buildMonitorPointsList(
        allSales: List<PosRouteSale>,
        todayKey: String
    ): List<MonitorPosStatusUiModel> {
        val todayRemoteSales = allSales.filter {
            it.dateKey == todayKey && ProductionPreset.canonicalPosKey(it.posKey) != "JOSUE"
        }

        // Only show Points of Sale that actually have active production assigned (> 0 pieces).
        // If a point with production has 0 sales today, it still shows cleanly at 0 sold and resets next day.
        val canonicalKeys = latestProductionByPoint.entries
            .filter { (key, prod) ->
                key.isNotBlank() &&
                    key != "JOSUE" &&
                    key != "PEDIDOS" &&
                    prod.totalPieces > 0L
            }
            .map { it.key }
            .toCollection(linkedSetOf())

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

            val prod = latestProductionByPoint[posKey]
            val salesForPoint = todayRemoteSales
                .filter { ProductionPreset.canonicalPosKey(it.posKey.ifBlank { it.posName }) == posKey }
                .sortedByDescending { it.soldAtMillis }

            val displayName = posMatch?.name?.trim()?.ifBlank { null }
                ?: matchingEmp?.assignedPointOfSale?.trim()?.ifBlank { null }
                ?: matchingEmp?.assignedPosName?.trim()?.ifBlank { null }
                ?: salesForPoint.firstOrNull()?.posName?.trim()?.ifBlank { null }
                ?: posKey.lowercase(Locale.ROOT).replaceFirstChar { it.titlecase(Locale.ROOT) }

            val empEmail = matchingEmp?.resolvedEmail().orEmpty()
            val hasEmail = PosEmployeeAccess.isValidEmail(empEmail) &&
                !empEmail.equals(PosEmployeeAccess.normalizeEmail(adminEmail), ignoreCase = true)

            val paidSalesForPoint = salesForPoint.filter { !it.lunchEntry }
            val lunchPiecesForPoint = salesForPoint.filter { it.lunchEntry }.sumOf { it.quantity }
            val manualDiscountForPoint = paidSalesForPoint.sumOf { it.manualDiscount.coerceAtLeast(0.0) }
            val discountedCountForPoint = paidSalesForPoint.count { it.manualDiscount > 0.005 }

            MonitorPosStatusUiModel(
                posKey = posKey,
                posName = displayName,
                employeeName = matchingEmp?.name?.trim().orEmpty(),
                employeeEmail = empEmail,
                hasEmailAccess = hasEmail && (matchingEmp?.isActive == true),
                unitPrice = posMatch?.sellingPrice?.takeIf { it > 0.0 } ?: defaultPrice,
                assignedDailyPieces = prod?.totalPieces ?: 0L,
                productionBreakdownLabel = prod?.breakdownLabel.orEmpty(),
                soldTodayPieces = paidSalesForPoint.sumOf { it.quantity },
                soldTodayRevenue = paidSalesForPoint.sumOf { it.totalAmount },
                salesCountToday = paidSalesForPoint.size,
                lastSaleMillis = paidSalesForPoint.maxOfOrNull { it.soldAtMillis }
                    ?: salesForPoint.maxOfOrNull { it.soldAtMillis }
                    ?: 0L,
                todaySales = salesForPoint,
                lunchPiecesToday = lunchPiecesForPoint,
                configuredLunchPieces = posMatch?.lunchPieces?.coerceIn(0L, 50L) ?: 0L,
                manualDiscountToday = manualDiscountForPoint,
                discountedSalesCountToday = discountedCountForPoint
            )
        }.sortedWith(
            compareByDescending<MonitorPosStatusUiModel> { it.accountedTodayPieces > 0L }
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
        productionByPoint: Map<String, ProductionPreset.Companion.PointDailyProduction>,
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
            val price = matchedPos?.sellingPrice?.takeIf { it > 0.0 } ?: fallbackPrice
            val lunchPieces = matchedPos?.lunchPieces?.coerceIn(0L, 50L) ?: 0L
            val assignedPieces = productionByPoint[canonicalKey]?.totalPieces
                ?: productionByPoint.entries.firstOrNull { (k, _) ->
                    ProductionPreset.canonicalPosKey(k) == canonicalKey
                }?.value?.totalPieces
                ?: 0L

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
                lunchPieces = lunchPieces
            )
        }

        val signature = desiredByEmail.entries
            .sortedBy { it.key }
            .joinToString("|") { (email, a) ->
                "$email:${a.employeeId}:${a.employeeName}:${a.posKey}:${a.posName}:${a.unitPrice}:${a.assignedDailyPieces}:${a.assignedDateKey}:${a.isActive}:${a.hasPendingPayroll}:${a.pendingPayrollAmount}:${a.pendingPayrollCount}:${a.pendingPayrollLabel}:${a.lunchPieces}"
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
                        existing.lunchPieces != access.lunchPieces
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

            val liveFix = if (PosRouteOptimizer.hasLocationPermission(context)) {
                PosRouteOptimizer.captureCurrentFix(context, timeoutMillis = 2_500L)
                    ?: _uiState.value.currentLocation
            } else {
                null
            }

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
                latitude = liveFix?.latitude ?: 0.0,
                longitude = liveFix?.longitude ?: 0.0,
                accuracyMeters = liveFix?.accuracyMeters ?: 0.0,
                hasGpsFix = liveFix != null,
                soldAtMillis = nowMillis,
                recordedByUid = userId,
                recordedByEmail = PosEmployeeAccess.normalizeEmail(adminEmail),
                recordedByName = _uiState.value.posDisplayName.ifBlank { "Josué" },
                manualDiscount = safeDiscount
            )

            val result = repository.recordSale(newSale)
            result.fold(
                onSuccess = {
                    val gpsSuffix = if (liveFix != null) " • Ubicación guardada" else ""
                    val discountSuffix = if (safeDiscount > 0.005) {
                        " • Desc. -$${LedgerViewModel.formatAmount(safeDiscount)}"
                    } else {
                        ""
                    }
                    _uiState.update { state ->
                        state.copy(
                            isRecordingSale = false,
                            currentLocation = liveFix ?: state.currentLocation,
                            lastSaleFeedback = "Venta de $cleanQty ${if (cleanQty == 1) "gordita" else "gorditas"} ($${LedgerViewModel.formatAmount(netTotal)})$discountSuffix$gpsSuffix"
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
