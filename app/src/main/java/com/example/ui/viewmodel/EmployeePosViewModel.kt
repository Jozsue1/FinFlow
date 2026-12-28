package com.example.ui.viewmodel

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.PosEmployeeAccess
import com.example.data.model.PosRouteSale
import com.example.data.repository.PosRouteSaleRepository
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
 * Dedicated ViewModel for Employee-only Point of Sale mode.
 * Strictly quantity + amount sales synced in real time to Admin's Monitor dashboard.
 * Contains ZERO GPS/location code and ZERO admin bell sounds.
 */
class EmployeePosViewModel(
    appContext: Context,
    private val employeeUid: String,
    private val employeeEmail: String,
    initialAccess: PosEmployeeAccess,
    private val repository: PosRouteSaleRepository = PosRouteSaleRepository(appContext)
) : ViewModel() {

    private val normalizedEmail = PosEmployeeAccess.normalizeEmail(employeeEmail)
    private var salesObserverJob: Job? = null
    private var observedOwnerAndPos: Pair<String, String>? = null
    private var latestPosSales: List<PosRouteSale> = emptyList()

    private val _uiState = MutableStateFlow(
        EmployeePosUiState(
            isLoading = true,
            access = initialAccess,
            todayDateKey = PosRouteSale.todayDateKey()
        )
    )
    val uiState: StateFlow<EmployeePosUiState> = _uiState.asStateFlow()

    init {
        observeAccessDocument(initialAccess)
        startObservingPosSales(initialAccess.ownerUserId, initialAccess.posKey)
        startDayRolloverWatcher()
    }

    private fun startDayRolloverWatcher() {
        viewModelScope.launch {
            while (true) {
                delay(30_000L)
                val currentKey = PosRouteSale.todayDateKey()
                if (currentKey != _uiState.value.todayDateKey) {
                    recomputeSalesState(latestPosSales)
                }
            }
        }
    }

    private fun observeAccessDocument(fallback: PosEmployeeAccess) {
        viewModelScope.launch {
            repository.observeMyEmployeeAccess(normalizedEmail)
                .catch { /* keep last known valid access */ }
                .collect { liveAccess ->
                    val effective = liveAccess ?: fallback
                    _uiState.update { it.copy(access = effective) }
                    recomputeSalesState(latestPosSales)
                    if (effective.ownerUserId.isNotBlank() && effective.posKey.isNotBlank()) {
                        startObservingPosSales(effective.ownerUserId, effective.posKey)
                    }
                }
        }
    }

    private fun startObservingPosSales(ownerUid: String, posKey: String) {
        if (ownerUid.isBlank() || posKey.isBlank()) return
        val keyPair = ownerUid to posKey
        if (observedOwnerAndPos == keyPair && salesObserverJob?.isActive == true) return
        observedOwnerAndPos = keyPair
        salesObserverJob?.cancel()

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
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = throwable.message ?: "No se pudieron cargar las ventas del punto."
                        )
                    }
                }
                .collect { posSales ->
                    latestPosSales = posSales
                    recomputeSalesState(posSales)
                }
        }
    }

    private fun recomputeSalesState(posSales: List<PosRouteSale>) {
        val todayKey = PosRouteSale.todayDateKey()
        val access = _uiState.value.access
        val todayList = posSales.filter { it.dateKey == todayKey }
        val todayPaidSales = todayList.filter { !it.lunchEntry && !it.dayClosedEntry && !it.dailySummaryEntry }
        val rawLunchPieces = todayList.filter { it.lunchEntry && !it.dayClosedEntry }.sumOf { it.quantity }
        val closeEntry = todayList.firstOrNull { it.dayClosedEntry }
        val todayDiscountTotal = todayPaidSales.sumOf { it.manualDiscount.coerceAtLeast(0.0) }
        val todayDiscountCount = todayPaidSales.count { it.manualDiscount > 0.005 }
        val rawSoldPieces = todayPaidSales.sumOf { it.quantity }
        val rawSoldRevenue = todayPaidSales.sumOf { it.totalAmount }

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
        val effectiveIsDayClosed = (closeEntry != null) || isConfirmedToday
        val effectiveClosedLeftover = when {
            useAdminOverride -> access.adminOverrideLeftoverPieces.coerceAtLeast(0L)
            closeEntry != null -> closeEntry.quantity.coerceAtLeast(0L)
            else -> 0L
        }

        val grouped = groupSalesByDay(posSales, todayKey)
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
                todaySalesCount = todayPaidSales.size,
                isAdminOverrideSyncedToday = useAdminOverride,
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
                val isConsolidated = sorted.size == 1 && sorted.first().dailySummaryEntry
                val paidSales = daySales.filter { !it.lunchEntry && !it.dayClosedEntry }
                val lunchDayPieces = daySales.filter { it.lunchEntry && !it.dayClosedEntry }.sumOf { it.quantity }
                val closeDoc = daySales.firstOrNull { it.dayClosedEntry }
                val discountDayTotal = paidSales.sumOf { it.manualDiscount.coerceAtLeast(0.0) }
                val discountDayCount = paidSales.count { it.manualDiscount > 0.005 }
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
                    totalPieces = paidSales.sumOf { it.quantity },
                    totalRevenue = paidSales.sumOf { it.totalAmount },
                    salesCount = if (isConsolidated) 1 else paidSales.size,
                    sales = sorted,
                    lunchPieces = lunchDayPieces,
                    totalManualDiscount = discountDayTotal,
                    discountedSalesCount = discountDayCount,
                    isDayClosed = closeDoc != null,
                    leftoverPieces = closeDoc?.quantity?.coerceAtLeast(0L) ?: 0L
                )
            }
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

        viewModelScope.launch {
            _uiState.update { it.copy(isRecordingSale = true, errorMessage = null, lastSaleFeedback = null) }

            val nowMillis = System.currentTimeMillis()
            val todayKey = PosRouteSale.todayDateKey(nowMillis)
            val price = access.unitPrice.coerceAtLeast(0.01)
            val grossTotal = cleanQty.toDouble() * price
            val maxAllowedDiscount = (grossTotal - 0.01).coerceAtLeast(0.0).coerceAtMost(10000.0)
            val safeDiscount = kotlin.math.round(manualDiscount.coerceIn(0.0, maxAllowedDiscount) * 100.0) / 100.0
            val netTotal = (kotlin.math.round((grossTotal - safeDiscount) * 100.0) / 100.0).coerceAtLeast(0.01)

            // Strictly NO GPS coordinates for employee POS points
            val newSale = PosRouteSale(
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

            val result = repository.recordSaleForOwner(access.ownerUserId, newSale)
            result.fold(
                onSuccess = {
                    val unitWord = if (cleanQty == 1) "gordita" else "gorditas"
                    val discountSuffix = if (safeDiscount > 0.005) {
                        " • Desc. -$${LedgerViewModel.formatAmount(safeDiscount)}"
                    } else {
                        ""
                    }
                    _uiState.update {
                        it.copy(
                            isRecordingSale = false,
                            lastSaleFeedback = "Venta registrada: $cleanQty $unitWord ($${LedgerViewModel.formatAmount(netTotal)})$discountSuffix"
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
        val existingLunchDocs = currentState.todaySales.filter { it.lunchEntry }

        viewModelScope.launch {
            _uiState.update { it.copy(isTogglingLunch = true, errorMessage = null, lastSaleFeedback = null) }
            if (existingLunchDocs.isNotEmpty()) {
                var firstErr: Throwable? = null
                existingLunchDocs.forEach { doc ->
                    repository.deleteSaleForOwner(access.ownerUserId, doc.id).onFailure { err ->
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
                val qty = currentState.configuredLunchPieces
                if (qty <= 0L) {
                    _uiState.update {
                        it.copy(
                            isTogglingLunch = false,
                            errorMessage = "Este punto de venta no tiene piezas de almuerzo configuradas."
                        )
                    }
                    return@launch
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
                repository.recordSaleForOwner(access.ownerUserId, lunchEntrySale).fold(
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

        viewModelScope.launch {
            _uiState.update { it.copy(isClosingDay = true, errorMessage = null, lastSaleFeedback = null) }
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
            repository.recordSaleForOwner(access.ownerUserId, closeEntry).fold(
                onSuccess = {
                    val msg = if (leftover > 0L) {
                        "Día cerrado • Quedaron $leftover ${if (leftover == 1L) "gordita sobrante" else "gorditas sobrantes"}"
                    } else {
                        "Día cerrado correctamente"
                    }
                    _uiState.update {
                        it.copy(
                            isClosingDay = false,
                            lastSaleFeedback = msg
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
        val currentState = _uiState.value
        if (currentState.isClosingDay) return
        if (currentState.isConfirmedLockedToday) {
            _uiState.update { it.copy(errorMessage = "El ingreso de hoy está confirmado y bloqueado por el administrador.") }
            return
        }
        val access = currentState.access
        if (access.ownerUserId.isBlank()) return
        val existingCloseDocs = currentState.todaySales.filter { it.dayClosedEntry }
        if (existingCloseDocs.isEmpty()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isClosingDay = true, errorMessage = null, lastSaleFeedback = null) }
            var firstErr: Throwable? = null
            existingCloseDocs.forEach { doc ->
                repository.deleteSaleForOwner(access.ownerUserId, doc.id).onFailure { err ->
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
                        lastSaleFeedback = "Día reabierto • Puedes continuar registrando ventas"
                    )
                }
                onCompleted()
            }
        }
    }

    fun deleteOwnSale(sale: PosRouteSale) {
        val state = _uiState.value
        val ownerUid = state.access.ownerUserId
        if (ownerUid.isBlank() || sale.id.isBlank()) return
        if (sale.dailySummaryEntry) {
            _uiState.update { it.copy(errorMessage = "El resumen histórico consolidado no puede eliminarse desde este punto.") }
            return
        }
        if (state.isConfirmedLockedToday && sale.dateKey == state.todayDateKey) {
            _uiState.update { it.copy(errorMessage = "El ingreso de hoy ya fue confirmado y bloqueado por el administrador.") }
            return
        }
        viewModelScope.launch {
            val result = repository.deleteSaleForOwner(ownerUid, sale.id)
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
}
