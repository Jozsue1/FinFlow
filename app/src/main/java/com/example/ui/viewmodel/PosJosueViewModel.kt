package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.DailyRouteHistoryEntry
import com.example.data.model.EmployeeRecord
import com.example.data.model.GpsCoordinateFix
import com.example.data.model.MonitorPosStatusUiModel
import com.example.data.model.OptimizedRoutePlan
import com.example.data.model.PointOfSale
import com.example.data.model.PosEmployeeAccess
import com.example.data.model.PosRouteSale
import com.example.data.model.ProductionPreset
import com.example.data.repository.PosRouteSaleRepository
import com.example.location.PosRouteOptimizer
import com.example.util.AdminSaleBellPlayer
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

@Immutable
data class PosJosueUiState(
    val isLoading: Boolean = true,
    val isRecordingSale: Boolean = false,
    val todayDateKey: String = PosRouteSale.todayDateKey(),
    val posDisplayName: String = "Josué",
    val unitPrice: Double = 20.0,
    val productionAssignedPieces: Long = 0L,
    val productionBreakdownLabel: String = "",
    val manualAdjustmentPieces: Long = 0L,
    val soldTodayPieces: Long = 0L,
    val soldTodayRevenue: Double = 0.0,
    val todaySalesCount: Int = 0,
    val todaySales: List<PosRouteSale> = emptyList(),
    val allSales: List<PosRouteSale> = emptyList(),
    val dailyHistory: List<DailyRouteHistoryEntry> = emptyList(),
    val monitorPoints: List<MonitorPosStatusUiModel> = emptyList(),
    val monitorTotalSoldPiecesToday: Long = 0L,
    val monitorTotalRevenueToday: Double = 0.0,
    val currentLocation: GpsCoordinateFix? = null,
    val hasLocationPermission: Boolean = false,
    val optimizedRoute: OptimizedRoutePlan = OptimizedRoutePlan(),
    val lastSaleFeedback: String? = null,
    val liveRemoteSaleBanner: String? = null,
    val errorMessage: String? = null
) {
    val totalDailyInventory: Long
        get() = (productionAssignedPieces + manualAdjustmentPieces).coerceAtLeast(0L)

    val remainingInventory: Long
        get() = (totalDailyInventory - soldTodayPieces).coerceAtLeast(0L)

    val inventorySoldProgress: Float
        get() = if (totalDailyInventory > 0L) {
            (soldTodayPieces.toFloat() / totalDailyInventory.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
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
            todayDateKey = PosRouteSale.todayDateKey(),
            hasLocationPermission = PosRouteOptimizer.hasLocationPermission(context),
            currentLocation = PosRouteOptimizer.getBestLastKnownFix(context)
        )
    )
    val uiState: StateFlow<PosJosueUiState> = _uiState.asStateFlow()

    // Cached snapshots for live Monitor & employee directory sync
    private var latestAllSales: List<PosRouteSale> = emptyList()
    private var latestPointsOfSale: List<PointOfSale> = emptyList()
    private var latestEmployees: List<EmployeeRecord> = emptyList()
    private var latestProductionByPoint: Map<String, ProductionPreset.Companion.PointDailyProduction> = emptyMap()

    // Remote bell alert deduplication (never chimes on initial Firestore snapshot load)
    private var hasReceivedInitialSalesSnapshot = false
    private val seenSaleIds = mutableSetOf<String>()

    // Active continuous foreground GPS listener cleanup
    private var stopGpsUpdates: (() -> Unit)? = null

    // Avoid redundant Firestore upserts when nothing changed in employee/production/POS inputs
    private var lastSyncedAccessSignature: String = ""

    init {
        loadTodayManualAdjustment()
        observeAllPosSales()
        startDayRolloverWatcher()
    }

    override fun onCleared() {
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
                    syncEmployeeAccessDirectory(
                        employees = latestEmployees,
                        pointsOfSale = latestPointsOfSale,
                        productionByPoint = latestProductionByPoint
                    )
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
     * and employee email login directory (/pos_employee_access/{email}).
     */
    fun syncProductionCatalogAndEmployees(
        productionPresets: List<ProductionPreset>,
        pointsOfSale: List<PointOfSale>,
        employees: List<EmployeeRecord>
    ) {
        latestPointsOfSale = pointsOfSale
        latestEmployees = employees

        val cachedBoardJson = boardPrefs.getString("board_json_$userId", null)?.takeIf { it.isNotBlank() }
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

        val josueProd = productionByPoint["JOSUE"]
        val finalAssigned = josueProd?.totalPieces ?: 0L
        val breakdownLabel = josueProd?.breakdownLabel.orEmpty()

        _uiState.update { state ->
            state.copy(
                posDisplayName = resolvedName,
                unitPrice = resolvedPrice,
                productionAssignedPieces = finalAssigned,
                productionBreakdownLabel = breakdownLabel
            )
        }

        recomputeDerivedUiState(remoteAlertBanner = null)
        syncEmployeeAccessDirectory(
            employees = employees,
            pointsOfSale = pointsOfSale,
            productionByPoint = productionByPoint
        )
    }

    private fun recomputeDerivedUiState(remoteAlertBanner: String?) {
        val todayKey = PosRouteSale.todayDateKey()
        val allSales = latestAllSales

        val josueSales = allSales.filter {
            ProductionPreset.canonicalPosKey(it.posKey) == "JOSUE" ||
                ProductionPreset.canonicalPosKey(it.posName) == "JOSUE"
        }
        val todayList = josueSales.filter { it.dateKey == todayKey }
        val soldPieces = todayList.sumOf { it.quantity }
        val soldRev = todayList.sumOf { it.totalAmount }
        val currentFix = _uiState.value.currentLocation
        val routePlan = PosRouteOptimizer.computeOptimalRoute(
            allSales = josueSales,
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
                allSales = josueSales,
                todaySales = todayList,
                soldTodayPieces = soldPieces,
                soldTodayRevenue = soldRev,
                todaySalesCount = todayList.size,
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
                emp.isActive && ProductionPreset.canonicalPosKey(emp.assignedPosName) == posKey
            } ?: latestEmployees.firstOrNull { emp ->
                ProductionPreset.canonicalPosKey(emp.assignedPosName) == posKey
            }

            val prod = latestProductionByPoint[posKey]
            val salesForPoint = todayRemoteSales
                .filter { ProductionPreset.canonicalPosKey(it.posKey.ifBlank { it.posName }) == posKey }
                .sortedByDescending { it.soldAtMillis }

            val displayName = posMatch?.name?.trim()?.ifBlank { null }
                ?: matchingEmp?.assignedPosName?.trim()?.ifBlank { null }
                ?: salesForPoint.firstOrNull()?.posName?.trim()?.ifBlank { null }
                ?: posKey.lowercase(Locale.ROOT).replaceFirstChar { it.titlecase(Locale.ROOT) }

            val empEmail = matchingEmp?.resolvedEmail().orEmpty()
            val hasEmail = PosEmployeeAccess.isValidEmail(empEmail) &&
                !empEmail.equals(PosEmployeeAccess.normalizeEmail(adminEmail), ignoreCase = true)

            MonitorPosStatusUiModel(
                posKey = posKey,
                posName = displayName,
                employeeName = matchingEmp?.name?.trim().orEmpty(),
                employeeEmail = empEmail,
                hasEmailAccess = hasEmail && (matchingEmp?.isActive == true),
                unitPrice = posMatch?.sellingPrice?.takeIf { it > 0.0 } ?: defaultPrice,
                assignedDailyPieces = prod?.totalPieces ?: 0L,
                productionBreakdownLabel = prod?.breakdownLabel.orEmpty(),
                soldTodayPieces = salesForPoint.sumOf { it.quantity },
                soldTodayRevenue = salesForPoint.sumOf { it.totalAmount },
                salesCountToday = salesForPoint.size,
                lastSaleMillis = salesForPoint.maxOfOrNull { it.soldAtMillis } ?: 0L,
                todaySales = salesForPoint
            )
        }.sortedWith(
            compareByDescending<MonitorPosStatusUiModel> { it.soldTodayPieces > 0L }
                .thenByDescending { it.assignedDailyPieces }
                .thenBy { it.posName.lowercase(Locale.ROOT) }
        )
    }

    /**
     * Syncs /pos_employee_access/{email} documents in Firestore whenever Admin edits an employee's
     * email/POS or updates daily production so registered employees can sign in with Google
     * and immediately see their assigned POS, price, and daily quota.
     */
    private fun syncEmployeeAccessDirectory(
        employees: List<EmployeeRecord>,
        pointsOfSale: List<PointOfSale>,
        productionByPoint: Map<String, ProductionPreset.Companion.PointDailyProduction>
    ) {
        if (userId.isBlank()) return
        val normalizedAdminEmail = PosEmployeeAccess.normalizeEmail(adminEmail)
        val todayKey = PosRouteSale.todayDateKey()
        val fallbackPrice = pointsOfSale.firstOrNull { it.sellingPrice > 0.0 }?.sellingPrice ?: 20.0

        val desiredByEmail = linkedMapOf<String, PosEmployeeAccess>()
        employees.forEach { emp ->
            val cleanEmail = PosEmployeeAccess.normalizeEmail(emp.resolvedEmail())
            if (!PosEmployeeAccess.isValidEmail(cleanEmail)) return@forEach
            // Never overwrite or hijack the Admin's own Google email as an employee-only session
            if (normalizedAdminEmail.isNotBlank() && cleanEmail == normalizedAdminEmail) return@forEach

            val rawPos = emp.assignedPosName.trim().ifBlank { "GENERAL" }
            val canonicalKey = ProductionPreset.canonicalPosKey(rawPos).ifBlank { "GENERAL" }
            val matchedPos = pointsOfSale.firstOrNull {
                ProductionPreset.canonicalPosKey(it.name) == canonicalKey
            }
            val posName = matchedPos?.name?.trim()?.ifBlank { rawPos } ?: rawPos
            val price = matchedPos?.sellingPrice?.takeIf { it > 0.0 } ?: fallbackPrice
            val assignedPieces = productionByPoint[canonicalKey]?.totalPieces ?: 0L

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
                isActive = emp.isActive
            )
        }

        val signature = desiredByEmail.entries
            .sortedBy { it.key }
            .joinToString("|") { (email, a) ->
                "$email:${a.employeeId}:${a.employeeName}:${a.posKey}:${a.posName}:${a.unitPrice}:${a.assignedDailyPieces}:${a.assignedDateKey}:${a.isActive}"
            }
        if (signature == lastSyncedAccessSignature) return
        lastSyncedAccessSignature = signature

        viewModelScope.launch {
            runCatching {
                val existingList = repository.listOwnerEmployeeAccess(userId).getOrDefault(emptyList())
                val existingByEmail = existingList.associateBy { PosEmployeeAccess.normalizeEmail(it.employeeEmail) }

                // Upsert desired active/configured employee accesses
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
                        existing.isActive != access.isActive
                    if (needsWrite) {
                        repository.upsertEmployeeAccess(userId, access)
                    }
                }

                // Remove stale email documents that are no longer assigned to any employee
                existingByEmail.keys
                    .filter { it !in desiredByEmail }
                    .forEach { staleEmail ->
                        repository.deleteEmployeeAccess(staleEmail)
                    }
            }.onFailure { err ->
                Log.w(tag, "Employee access directory sync skipped/failed: ${err.message}")
            }
        }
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

    fun recordQuickSale(quantity: Int, onCompleted: () -> Unit = {}) {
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
            val total = (cleanQty.toDouble() * price)

            val newSale = PosRouteSale(
                userId = userId,
                posKey = "JOSUE",
                posName = _uiState.value.posDisplayName.ifBlank { "Josué" },
                dateKey = todayKey,
                quantity = cleanQty.toLong(),
                unitPrice = price,
                totalAmount = total,
                latitude = liveFix?.latitude ?: 0.0,
                longitude = liveFix?.longitude ?: 0.0,
                accuracyMeters = liveFix?.accuracyMeters ?: 0.0,
                hasGpsFix = liveFix != null,
                soldAtMillis = nowMillis,
                recordedByUid = userId,
                recordedByEmail = PosEmployeeAccess.normalizeEmail(adminEmail),
                recordedByName = _uiState.value.posDisplayName.ifBlank { "Josué" }
            )

            val result = repository.recordSale(newSale)
            result.fold(
                onSuccess = {
                    val gpsSuffix = if (liveFix != null) " • Ubicación guardada" else ""
                    _uiState.update { state ->
                        state.copy(
                            isRecordingSale = false,
                            currentLocation = liveFix ?: state.currentLocation,
                            lastSaleFeedback = "Venta de $cleanQty ${if (cleanQty == 1) "gordita" else "gorditas"} ($${LedgerViewModel.formatAmount(total)})$gpsSuffix"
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
