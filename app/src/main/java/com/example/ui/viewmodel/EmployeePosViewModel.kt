package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.FirestoreOfflineConfig
import com.example.data.local.LocalPosSalesStore
import com.example.data.model.PosEmployeeAccess
import com.example.data.model.PosRouteSale
import com.example.data.repository.PosRouteSaleRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.UUID

@Immutable
data class EmployeeDayHistoryGroup(
    val dateKey: String,
    val displayDate: String,
    val isToday: Boolean,
    val isConsolidatedSummary: Boolean = false,
    val totalPieces: Long,
    val totalRevenue: Double,
    val salesCount: Int,
    val sales: List<PosRouteSale>,
    val lunchPieces: Long = 0L,
    val totalManualDiscount: Double = 0.0,
    val discountedSalesCount: Int = 0,
    val isDayClosed: Boolean = false,
    val leftoverPieces: Long = 0L
)

@Immutable
data class EmployeePosUiState(
    val isLoading: Boolean = true,
    val isRecordingSale: Boolean = false,
    val isTogglingLunch: Boolean = false,
    val isClosingDay: Boolean = false,
    val access: PosEmployeeAccess = PosEmployeeAccess(),
    val todayDateKey: String = PosRouteSale.todayDateKey(),
    val soldTodayPieces: Long = 0L,
    val lunchPiecesToday: Long = 0L,
    val isDayClosedToday: Boolean = false,
    val closedLeftoverPiecesToday: Long = 0L,
    val soldTodayRevenue: Double = 0.0,
    val todayManualDiscountTotal: Double = 0.0,
    val todayDiscountedSalesCount: Int = 0,
    val todaySalesCount: Int = 0,
    val todaySales: List<PosRouteSale> = emptyList(),
    val historyByDay: List<EmployeeDayHistoryGroup> = emptyList(),
    val isAdminOverrideSyncedToday: Boolean = false,
    val isOfflineMode: Boolean = false,
    val hasPendingSummarySync: Boolean = false,
    val lastSaleFeedback: String? = null,
    val errorMessage: String? = null
) {
    val configuredLunchPieces: Long
        get() = access.lunchPieces.coerceIn(0L, 50L)

    val isConfirmedLockedToday: Boolean
        get() = access.confirmedLocked &&
            (access.assignedDateKey.isBlank() || access.assignedDateKey == todayDateKey)

    val isLunchActiveToday: Boolean
        get() = lunchPiecesToday > 0L

    val assignedDailyPieces: Long
        get() = if (access.assignedDateKey.isNotBlank() && access.assignedDateKey != todayDateKey) {
            0L
        } else {
            access.assignedDailyPieces.coerceAtLeast(0L)
        }

    val accountedTodayPieces: Long
        get() = (soldTodayPieces + lunchPiecesToday).coerceAtLeast(0L)

    val remainingPieces: Long
        get() = if (isDayClosedToday || isConfirmedLockedToday) {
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

/**
 * Dedicated Offline-First ViewModel for Employee-only Point of Sale mode.
 *
 * Offline & Cloud Storage Architecture:
 * - Individual sales, lunch toggles, and day closures are saved ONLY locally on the device
 *   ([LocalPosSalesStore]) and automatically pruned after 7 days. They work 100% without internet.
 * - Only 1 daily summary document (`summary_{posKey}_{yyyy-MM-dd}`) is upserted in Firestore
 *   in the background so Admin's Monitor & Ingresos stay updated while saving database space.
 * - Internet is only needed to load today's assigned gorditas (which is also cached locally).
 * - Contains ZERO GPS/location code and ZERO admin bell sounds.
 */
class EmployeePosViewModel(
    appContext: Context,
    private val employeeUid: String,
    private val employeeEmail: String,
    initialAccess: PosEmployeeAccess,
    private val repository: PosRouteSaleRepository = PosRouteSaleRepository(appContext)
) : ViewModel() {

    private val tag = "EmployeePosViewModel"
    private val context = appContext.applicationContext
    private val localStore = LocalPosSalesStore(context)
    private val normalizedEmail = PosEmployeeAccess.normalizeEmail(employeeEmail)
    private var salesObserverJob: Job? = null
    private var summarySyncJob: Job? = null
    private var observedOwnerAndPos: Pair<String, String>? = null
    private var latestLocalSales: List<PosRouteSale> = emptyList()
    private var latestRemoteSales: List<PosRouteSale> = emptyList()

    private val _uiState = MutableStateFlow(
        EmployeePosUiState(
            isLoading = false,
            access = initialAccess,
            todayDateKey = PosRouteSale.todayDateKey(),
            isOfflineMode = !FirestoreOfflineConfig.isCurrentlyOnline(context)
        )
    )
    val uiState: StateFlow<EmployeePosUiState> = _uiState.asStateFlow()

    init {
        FirestoreOfflineConfig.ensureInitialized(context)
        if (initialAccess.ownerUserId.isNotBlank() && initialAccess.posKey.isNotBlank()) {
            localStore.saveCachedEmployeeAccess(normalizedEmail, initialAccess)
            latestLocalSales = localStore.loadLocalSales(initialAccess.ownerUserId, initialAccess.posKey)
            recomputeSalesState()
        }
        observeAccessDocument(initialAccess)
        startObservingPosSales(initialAccess.ownerUserId, initialAccess.posKey)
        observeConnectivityForBackgroundSync()
        startDayRolloverWatcher()
    }

    override fun onCleared() {
        salesObserverJob?.cancel()
        summarySyncJob?.cancel()
        super.onCleared()
    }

    private fun observeConnectivityForBackgroundSync() {
        viewModelScope.launch {
            FirestoreOfflineConfig.isOnline.collect { online ->
                _uiState.update { it.copy(isOfflineMode = !online) }
                if (online) {
                    launch(Dispatchers.IO) {
                        repository.ensureNetworkEnabled()
                        flushPendingDailySummariesInternal()
                    }
                }
            }
        }
    }

    private fun startDayRolloverWatcher() {
        viewModelScope.launch {
            while (true) {
                delay(30_000L)
                val currentKey = PosRouteSale.todayDateKey()
                if (currentKey != _uiState.value.todayDateKey) {
                    val access = _uiState.value.access
                    if (access.ownerUserId.isNotBlank() && access.posKey.isNotBlank()) {
                        latestLocalSales = localStore.loadLocalSales(access.ownerUserId, access.posKey)
                    }
                    recomputeSalesState()
                }
            }
        }
    }

    private fun observeAccessDocument(fallback: PosEmployeeAccess) {
        viewModelScope.launch {
            repository.observeMyEmployeeAccess(normalizedEmail)
                .catch { /* keep last known valid cached access */ }
                .collect { liveAccess ->
                    val effective = liveAccess ?: fallback
                    _uiState.update { it.copy(access = effective) }
                    if (effective.ownerUserId.isNotBlank() && effective.posKey.isNotBlank()) {
                        latestLocalSales = localStore.loadLocalSales(effective.ownerUserId, effective.posKey)
                        startObservingPosSales(effective.ownerUserId, effective.posKey)
                    }
                    recomputeSalesState()
                }
        }
    }

    private fun startObservingPosSales(ownerUid: String, posKey: String) {
        if (ownerUid.isBlank() || posKey.isBlank()) return
        val keyPair = ownerUid to posKey
        if (observedOwnerAndPos == keyPair && salesObserverJob?.isActive == true) return
        observedOwnerAndPos = keyPair
        salesObserverJob?.cancel()

        latestLocalSales = localStore.loadLocalSales(ownerUid, posKey)
        recomputeSalesState()
        flushPendingDailySummaries()

        salesObserverJob = viewModelScope.launch {
            repository.observeSalesForPos(ownerUid, posKey)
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
                    // Stay fully functional offline with local records — only show error if permission denied
                    if (firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = throwable.message ?: "No se pudieron cargar las ventas del punto."
                            )
                        }
                    } else {
                        _uiState.update { it.copy(isLoading = false) }
                    }
                }
                .collect { remoteSales ->
                    latestRemoteSales = remoteSales
                    recomputeSalesState()
                }
        }
    }

    private fun mergeLocalAndRemoteSales(): List<PosRouteSale> {
        val localDates = latestLocalSales
            .map { it.dateKey.ifBlank { PosRouteSale.todayDateKey(it.soldAtMillis) } }
            .toSet()
        val merged = mutableListOf<PosRouteSale>()
        merged.addAll(latestLocalSales)
        latestRemoteSales.forEach { remote ->
            val key = remote.dateKey.ifBlank { PosRouteSale.todayDateKey(remote.soldAtMillis) }
            if (key !in localDates) {
                merged.add(remote)
            }
        }
        return merged.sortedByDescending { it.soldAtMillis }
    }

    private fun recomputeSalesState() {
        val todayKey = PosRouteSale.todayDateKey()
        val access = _uiState.value.access
        val posSales = mergeLocalAndRemoteSales()
        val todayList = posSales.filter { it.dateKey == todayKey }

        val nonSummaryToday = todayList.filter { !it.dailySummaryEntry }
        val todaySummaryFallback = if (nonSummaryToday.isEmpty()) {
            todayList.firstOrNull { it.dailySummaryEntry }
        } else {
            null
        }

        val todayPaidSales = nonSummaryToday.filter { !it.lunchEntry && !it.dayClosedEntry }
        val rawLunchPieces = if (todaySummaryFallback != null) {
            todaySummaryFallback.summaryLunchPieces.coerceIn(0L, 50L)
        } else {
            nonSummaryToday.filter { it.lunchEntry && !it.dayClosedEntry }.sumOf { it.quantity }
        }
        val closeEntry = nonSummaryToday.firstOrNull { it.dayClosedEntry }
        val rawIsDayClosed = if (todaySummaryFallback != null) {
            todaySummaryFallback.summaryDayClosed
        } else {
            closeEntry != null
        }
        val rawClosedLeftover = if (todaySummaryFallback != null) {
            todaySummaryFallback.summaryLeftoverPieces.coerceAtLeast(0L)
        } else {
            closeEntry?.quantity?.coerceAtLeast(0L) ?: 0L
        }
        val todayDiscountTotal = if (todaySummaryFallback != null) {
            todaySummaryFallback.manualDiscount.coerceAtLeast(0.0)
        } else {
            todayPaidSales.sumOf { it.manualDiscount.coerceAtLeast(0.0) }
        }
        val todayDiscountCount = if (todaySummaryFallback != null) {
            todaySummaryFallback.summaryDiscountedCount.toInt().coerceAtLeast(0)
        } else {
            todayPaidSales.count { it.manualDiscount > 0.005 }
        }
        val rawSoldPieces = if (todaySummaryFallback != null) {
            todaySummaryFallback.quantity.coerceAtLeast(0L)
        } else {
            todayPaidSales.sumOf { it.quantity }
        }
        val rawSoldRevenue = if (todaySummaryFallback != null) {
            todaySummaryFallback.totalAmount.coerceAtLeast(0.0)
        } else {
            todayPaidSales.sumOf { it.totalAmount }
        }
        val rawSalesCount = if (todaySummaryFallback != null) {
            todaySummaryFallback.summarySalesCount.toInt()
                .coerceAtLeast(if (todaySummaryFallback.quantity > 0L) 1 else 0)
        } else {
            todayPaidSales.size
        }

        val accessIsForToday = access.assignedDateKey.isBlank() || access.assignedDateKey == todayKey
        val isConfirmedToday = accessIsForToday && access.confirmedLocked
        val latestTodaySaleMs = todayList.maxOfOrNull { it.soldAtMillis } ?: 0L
        val useAdminOverride = accessIsForToday && (
            isConfirmedToday ||
                (access.adminOverrideActive && access.adminOverrideAtMillis >= latestTodaySaleMs)
            )

        val effectiveSoldPieces = if (useAdminOverride) {
            access.adminOverrideSoldPieces.coerceAtLeast(0L)
        } else {
            rawSoldPieces
        }
        val effectiveLunchPieces = if (useAdminOverride) {
            access.adminOverrideLunchPieces.coerceIn(0L, 50L)
        } else {
            rawLunchPieces
        }
        val effectiveSoldRevenue = if (useAdminOverride) {
            access.adminOverrideRevenue.coerceAtLeast(0.0)
        } else {
            rawSoldRevenue
        }
        val effectiveIsDayClosed = rawIsDayClosed || isConfirmedToday
        val effectiveClosedLeftover = when {
            useAdminOverride -> access.adminOverrideLeftoverPieces.coerceAtLeast(0L)
            rawIsDayClosed -> rawClosedLeftover
            else -> 0L
        }

        val grouped = groupSalesByDay(posSales, todayKey)
        val hasPending = if (access.ownerUserId.isNotBlank() && access.posKey.isNotBlank()) {
            localStore.getPendingSummaryDateKeys(access.ownerUserId, access.posKey).isNotEmpty()
        } else {
            false
        }

        _uiState.update { state ->
            state.copy(
                isLoading = false,
                todayDateKey = todayKey,
                todaySales = todayList,
                soldTodayPieces = effectiveSoldPieces,
                lunchPiecesToday = effectiveLunchPieces,
                isDayClosedToday = effectiveIsDayClosed,
                closedLeftoverPiecesToday = effectiveClosedLeftover,
                soldTodayRevenue = effectiveSoldRevenue,
                todayManualDiscountTotal = todayDiscountTotal,
                todayDiscountedSalesCount = todayDiscountCount,
                todaySalesCount = rawSalesCount,
                isAdminOverrideSyncedToday = useAdminOverride,
                hasPendingSummarySync = hasPending,
                historyByDay = grouped
            )
        }
    }

    private fun groupSalesByDay(
        sales: List<PosRouteSale>,
        todayKey: String
    ): List<EmployeeDayHistoryGroup> {
        if (sales.isEmpty()) return emptyList()
        val parseKey = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val displayFmt = SimpleDateFormat("EEE d MMM", Locale("es", "MX"))

        return sales
            .groupBy { it.dateKey.ifBlank { PosRouteSale.todayDateKey(it.soldAtMillis) } }
            .entries
            .sortedByDescending { it.key }
            .map { (dateKey, daySales) ->
                val sorted = daySales.sortedByDescending { it.soldAtMillis }
                val nonSummary = sorted.filter { !it.dailySummaryEntry }
                val summaryDoc = if (nonSummary.isEmpty()) sorted.firstOrNull { it.dailySummaryEntry } else null
                val isConsolidated = summaryDoc != null

                val totalPieces: Long
                val totalRevenue: Double
                val salesCount: Int
                val lunchDayPieces: Long
                val discountDayTotal: Double
                val discountDayCount: Int
                val isClosed: Boolean
                val leftover: Long

                if (summaryDoc != null) {
                    totalPieces = summaryDoc.quantity.coerceAtLeast(0L)
                    totalRevenue = summaryDoc.totalAmount.coerceAtLeast(0.0)
                    salesCount = summaryDoc.summarySalesCount.toInt()
                        .coerceAtLeast(if (totalPieces > 0L) 1 else 0)
                    lunchDayPieces = summaryDoc.summaryLunchPieces.coerceIn(0L, 50L)
                    discountDayTotal = summaryDoc.manualDiscount.coerceAtLeast(0.0)
                    discountDayCount = summaryDoc.summaryDiscountedCount.toInt().coerceAtLeast(0)
                    isClosed = summaryDoc.summaryDayClosed
                    leftover = summaryDoc.summaryLeftoverPieces.coerceAtLeast(0L)
                } else {
                    val paidSales = nonSummary.filter { !it.lunchEntry && !it.dayClosedEntry }
                    val closeDoc = nonSummary.firstOrNull { it.dayClosedEntry }
                    totalPieces = paidSales.sumOf { it.quantity }
                    totalRevenue = paidSales.sumOf { it.totalAmount }
                    salesCount = paidSales.size
                    lunchDayPieces = nonSummary.filter { it.lunchEntry && !it.dayClosedEntry }.sumOf { it.quantity }
                    discountDayTotal = paidSales.sumOf { it.manualDiscount.coerceAtLeast(0.0) }
                    discountDayCount = paidSales.count { it.manualDiscount > 0.005 }
                    isClosed = closeDoc != null
                    leftover = closeDoc?.quantity?.coerceAtLeast(0L) ?: 0L
                }

                val parsed = runCatching { parseKey.parse(dateKey) }.getOrNull()
                val label = if (parsed != null) {
                    displayFmt.format(parsed)
                        .replace(".", "")
                        .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale("es", "MX")) else it.toString() }
                } else {
                    dateKey
                }
                val isToday = dateKey == todayKey
                EmployeeDayHistoryGroup(
                    dateKey = dateKey,
                    displayDate = if (isToday) "Hoy • $label" else label,
                    isToday = isToday,
                    isConsolidatedSummary = isConsolidated,
                    totalPieces = totalPieces,
                    totalRevenue = totalRevenue,
                    salesCount = salesCount,
                    sales = sorted,
                    lunchPieces = lunchDayPieces,
                    totalManualDiscount = discountDayTotal,
                    discountedSalesCount = discountDayCount,
                    isDayClosed = isClosed,
                    leftoverPieces = leftover
                )
            }
    }

    /**
     * Marks a date's single daily summary as dirty and asynchronously pushes ONLY the 1 summary
     * document (`summary_{posKey}_{dateKey}`) to Firestore in the background on Dispatchers.IO.
     * Never blocks UI and seamlessly queues offline until connectivity returns.
     */
    private fun scheduleDailySummarySync(dateKey: String) {
        val access = _uiState.value.access
        if (access.ownerUserId.isBlank() || access.posKey.isBlank() || dateKey.isBlank()) return
        localStore.markSummaryPendingSync(access.ownerUserId, access.posKey, dateKey)
        _uiState.update { it.copy(hasPendingSummarySync = true) }
        flushPendingDailySummaries()
    }

    fun flushPendingDailySummaries() {
        summarySyncJob?.cancel()
        summarySyncJob = viewModelScope.launch(Dispatchers.IO) {
            flushPendingDailySummariesInternal()
        }
    }

    private suspend fun flushPendingDailySummariesInternal() {
        val access = _uiState.value.access
        val ownerUid = access.ownerUserId
        val posKey = access.posKey
        if (ownerUid.isBlank() || posKey.isBlank()) return

        val pendingDates = localStore.getPendingSummaryDateKeys(ownerUid, posKey)
        if (pendingDates.isEmpty()) {
            _uiState.update { it.copy(hasPendingSummarySync = false) }
            return
        }

        val allLocal = localStore.loadLocalSales(ownerUid, posKey)
        val isOnlineNow = FirestoreOfflineConfig.isCurrentlyOnline(context)

        pendingDates.sorted().forEach { dateKey ->
            val dayRecords = allLocal.filter { it.dateKey == dateKey }
            val summaryDoc = PosRouteSale.buildDailySummaryFromLocalRecords(
                ownerUid = ownerUid,
                posKey = posKey,
                posName = access.posName.ifBlank { posKey },
                dateKey = dateKey,
                unitPrice = access.unitPrice.coerceAtLeast(0.0),
                recordedByUid = employeeUid,
                recordedByEmail = normalizedEmail,
                recordedByName = access.employeeName.ifBlank { normalizedEmail },
                dayLocalRecords = dayRecords
            )
            val result = repository.upsertDailySummaryForOwner(ownerUid, summaryDoc)
            if (result.isSuccess && isOnlineNow) {
                localStore.clearSummaryPendingSync(ownerUid, posKey, dateKey)
            } else if (result.isFailure) {
                Log.w(tag, "Background daily summary sync deferred for $posKey/$dateKey: ${result.exceptionOrNull()?.message}")
            }
        }

        val remainingPending = localStore.getPendingSummaryDateKeys(ownerUid, posKey).isNotEmpty()
        _uiState.update { it.copy(hasPendingSummarySync = remainingPending) }
    }

    fun recordQuickSale(
        quantity: Int,
        manualDiscount: Double = 0.0,
        onCompleted: () -> Unit = {}
    ) {
        val cleanQty = quantity.coerceIn(1, 500)
        val currentState = _uiState.value
        if (currentState.isRecordingSale) return
        if (currentState.isConfirmedLockedToday) {
            _uiState.update { it.copy(errorMessage = "El ingreso de hoy ya fue confirmado por el administrador. No se permiten cambios.") }
            return
        }
        val access = currentState.access
        if (access.ownerUserId.isBlank() || access.posKey.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Tu punto de venta aún no está configurado.") }
            return
        }

        val nowMillis = System.currentTimeMillis()
        val todayKey = PosRouteSale.todayDateKey(nowMillis)
        val price = access.unitPrice.coerceAtLeast(0.01)
        val grossTotal = cleanQty.toDouble() * price
        val maxAllowedDiscount = (grossTotal - 0.01).coerceAtLeast(0.0).coerceAtMost(10000.0)
        val safeDiscount = kotlin.math.round(manualDiscount.coerceIn(0.0, maxAllowedDiscount) * 100.0) / 100.0
        val netTotal = (kotlin.math.round((grossTotal - safeDiscount) * 100.0) / 100.0).coerceAtLeast(0.01)

        // Individual sale is saved ONLY locally on-device (0 Firestore doc writes per sale)
        val localSaleId = "local_${nowMillis}_${UUID.randomUUID().toString().take(8)}"
        val newSale = PosRouteSale(
            id = localSaleId,
            userId = access.ownerUserId,
            posKey = access.posKey,
            posName = access.posName.ifBlank { access.posKey },
            dateKey = todayKey,
            quantity = cleanQty.toLong(),
            unitPrice = price,
            totalAmount = netTotal,
            latitude = 0.0,
            longitude = 0.0,
            accuracyMeters = 0.0,
            hasGpsFix = false,
            soldAtMillis = nowMillis,
            recordedByUid = employeeUid,
            recordedByEmail = normalizedEmail,
            recordedByName = access.employeeName.ifBlank { normalizedEmail },
            manualDiscount = safeDiscount
        )

        latestLocalSales = localStore.upsertLocalSale(access.ownerUserId, access.posKey, newSale)
        recomputeSalesState()

        val unitWord = if (cleanQty == 1) "gordita" else "gorditas"
        val discountSuffix = if (safeDiscount > 0.005) {
            " • Desc. -$${LedgerViewModel.formatAmount(safeDiscount)}"
        } else {
            ""
        }
        val offlineSuffix = if (!FirestoreOfflineConfig.isCurrentlyOnline(context)) {
            " (guardado local)"
        } else {
            ""
        }
        _uiState.update {
            it.copy(
                isRecordingSale = false,
                errorMessage = null,
                lastSaleFeedback = "Venta registrada: $cleanQty $unitWord ($${LedgerViewModel.formatAmount(netTotal)})$discountSuffix$offlineSuffix"
            )
        }
        onCompleted()
        scheduleDailySummarySync(todayKey)
    }

    fun toggleTodayLunch() {
        val currentState = _uiState.value
        if (currentState.isTogglingLunch) return
        if (currentState.isConfirmedLockedToday) {
            _uiState.update { it.copy(errorMessage = "El ingreso de hoy ya fue confirmado por el administrador.") }
            return
        }
        val access = currentState.access
        if (access.ownerUserId.isBlank() || access.posKey.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Tu punto de venta aún no está configurado.") }
            return
        }
        val todayKey = PosRouteSale.todayDateKey()
        val hasLocalLunch = latestLocalSales.any { it.dateKey == todayKey && it.lunchEntry }

        if (hasLocalLunch) {
            latestLocalSales = localStore.deleteLocalSalesWhere(access.ownerUserId, access.posKey) {
                it.dateKey == todayKey && it.lunchEntry
            }
            recomputeSalesState()
            _uiState.update {
                it.copy(
                    isTogglingLunch = false,
                    errorMessage = null,
                    lastSaleFeedback = "Almuerzo desactivado • Piezas devueltas a la cuenta"
                )
            }
            scheduleDailySummarySync(todayKey)
        } else {
            val qty = currentState.configuredLunchPieces
            if (qty <= 0L) {
                _uiState.update {
                    it.copy(
                        isTogglingLunch = false,
                        errorMessage = "Este punto de venta no tiene piezas de almuerzo configuradas."
                    )
                }
                return
            }
            val lunchId = PosRouteSale.lunchDocumentId(access.posKey, todayKey)
            val lunchEntrySale = PosRouteSale(
                id = lunchId,
                userId = access.ownerUserId,
                posKey = access.posKey,
                posName = access.posName.ifBlank { access.posKey },
                dateKey = todayKey,
                quantity = qty,
                unitPrice = access.unitPrice.coerceAtLeast(0.0),
                totalAmount = 0.0,
                latitude = 0.0,
                longitude = 0.0,
                accuracyMeters = 0.0,
                hasGpsFix = false,
                soldAtMillis = System.currentTimeMillis(),
                recordedByUid = employeeUid,
                recordedByEmail = normalizedEmail,
                recordedByName = access.employeeName.ifBlank { normalizedEmail },
                lunchEntry = true
            )
            latestLocalSales = localStore.upsertLocalSale(access.ownerUserId, access.posKey, lunchEntrySale)
            recomputeSalesState()
            val unitWord = if (qty == 1L) "gordita" else "gorditas"
            _uiState.update {
                it.copy(
                    isTogglingLunch = false,
                    errorMessage = null,
                    lastSaleFeedback = "Almuerzo activado • -$qty $unitWord descontadas de la cuenta"
                )
            }
            scheduleDailySummarySync(todayKey)
        }
    }

    fun closeDayWithLeftovers(onCompleted: () -> Unit = {}) {
        val currentState = _uiState.value
        if (currentState.isClosingDay) return
        if (currentState.isConfirmedLockedToday) {
            _uiState.update { it.copy(errorMessage = "El ingreso de hoy ya fue confirmado por el administrador.") }
            return
        }
        val access = currentState.access
        if (access.ownerUserId.isBlank() || access.posKey.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Tu punto de venta aún no está configurado.") }
            return
        }
        val todayKey = PosRouteSale.todayDateKey()
        val leftover = currentState.remainingPieces.coerceIn(0L, 10000L)
        val closeId = PosRouteSale.dayClosedDocumentId(access.posKey, todayKey)

        val closeEntry = PosRouteSale(
            id = closeId,
            userId = access.ownerUserId,
            posKey = access.posKey,
            posName = access.posName.ifBlank { access.posKey },
            dateKey = todayKey,
            quantity = leftover,
            unitPrice = access.unitPrice.coerceAtLeast(0.0),
            totalAmount = 0.0,
            latitude = 0.0,
            longitude = 0.0,
            accuracyMeters = 0.0,
            hasGpsFix = false,
            soldAtMillis = System.currentTimeMillis(),
            recordedByUid = employeeUid,
            recordedByEmail = normalizedEmail,
            recordedByName = access.employeeName.ifBlank { normalizedEmail },
            dayClosedEntry = true
        )
        latestLocalSales = localStore.upsertLocalSale(access.ownerUserId, access.posKey, closeEntry)
        recomputeSalesState()
        val msg = if (leftover > 0L) {
            "Día cerrado • Quedaron $leftover ${if (leftover == 1L) "gordita sobrante" else "gorditas sobrantes"}"
        } else {
            "Día cerrado correctamente"
        }
        _uiState.update {
            it.copy(
                isClosingDay = false,
                errorMessage = null,
                lastSaleFeedback = msg
            )
        }
        onCompleted()
        scheduleDailySummarySync(todayKey)
    }

    fun reopenDay(onCompleted: () -> Unit = {}) {
        val currentState = _uiState.value
        if (currentState.isClosingDay) return
        if (currentState.isConfirmedLockedToday) {
            _uiState.update { it.copy(errorMessage = "El ingreso de hoy está confirmado y bloqueado por el administrador.") }
            return
        }
        val access = currentState.access
        if (access.ownerUserId.isBlank() || access.posKey.isBlank()) return
        val todayKey = PosRouteSale.todayDateKey()

        latestLocalSales = localStore.deleteLocalSalesWhere(access.ownerUserId, access.posKey) {
            it.dateKey == todayKey && it.dayClosedEntry
        }
        recomputeSalesState()
        _uiState.update {
            it.copy(
                isClosingDay = false,
                errorMessage = null,
                lastSaleFeedback = "Día reabierto • Puedes continuar registrando ventas"
            )
        }
        onCompleted()
        scheduleDailySummarySync(todayKey)
    }

    fun deleteOwnSale(sale: PosRouteSale) {
        val state = _uiState.value
        val access = state.access
        val ownerUid = access.ownerUserId
        if (ownerUid.isBlank() || sale.id.isBlank()) return
        if (sale.dailySummaryEntry) {
            _uiState.update { it.copy(errorMessage = "El resumen histórico consolidado no puede eliminarse desde este punto.") }
            return
        }
        if (state.isConfirmedLockedToday && sale.dateKey == state.todayDateKey) {
            _uiState.update { it.copy(errorMessage = "El ingreso de hoy ya fue confirmado y bloqueado por el administrador.") }
            return
        }
        val existsLocally = latestLocalSales.any { it.id == sale.id }
        if (existsLocally) {
            latestLocalSales = localStore.deleteLocalSale(ownerUid, access.posKey, sale.id)
            recomputeSalesState()
            val targetDate = sale.dateKey.ifBlank { state.todayDateKey }
            scheduleDailySummarySync(targetDate)
        } else {
            // Legacy remote individual sale fallback
            viewModelScope.launch(Dispatchers.IO) {
                val result = repository.deleteSaleForOwner(ownerUid, sale.id)
                result.onFailure { err ->
                    _uiState.update {
                        it.copy(errorMessage = err.message ?: "No se pudo eliminar la venta.")
                    }
                }
            }
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(lastSaleFeedback = null, errorMessage = null) }
    }
}
