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
    val totalPieces: Long,
    val totalRevenue: Double,
    val salesCount: Int,
    val sales: List<PosRouteSale>
)

@Immutable
data class EmployeePosUiState(
    val isLoading: Boolean = true,
    val isRecordingSale: Boolean = false,
    val access: PosEmployeeAccess = PosEmployeeAccess(),
    val todayDateKey: String = PosRouteSale.todayDateKey(),
    val soldTodayPieces: Long = 0L,
    val soldTodayRevenue: Double = 0.0,
    val todaySalesCount: Int = 0,
    val todaySales: List<PosRouteSale> = emptyList(),
    val historyByDay: List<EmployeeDayHistoryGroup> = emptyList(),
    val lastSaleFeedback: String? = null,
    val errorMessage: String? = null
) {
    val assignedDailyPieces: Long
        get() = access.assignedDailyPieces.coerceAtLeast(0L)

    val remainingPieces: Long
        get() = (assignedDailyPieces - soldTodayPieces).coerceAtLeast(0L)

    val progressFraction: Float
        get() = if (assignedDailyPieces > 0L) {
            (soldTodayPieces.toFloat() / assignedDailyPieces.toFloat()).coerceIn(0f, 1f)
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
        val todayList = posSales.filter { it.dateKey == todayKey }
        val grouped = groupSalesByDay(posSales, todayKey)
        _uiState.update { state ->
            state.copy(
                isLoading = false,
                todayDateKey = todayKey,
                todaySales = todayList,
                soldTodayPieces = todayList.sumOf { it.quantity },
                soldTodayRevenue = todayList.sumOf { it.totalAmount },
                todaySalesCount = todayList.size,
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
                    totalPieces = daySales.sumOf { it.quantity },
                    totalRevenue = daySales.sumOf { it.totalAmount },
                    salesCount = daySales.size,
                    sales = sorted
                )
            }
    }

    fun recordQuickSale(quantity: Int, onCompleted: () -> Unit = {}) {
        val cleanQty = quantity.coerceIn(1, 500)
        val currentState = _uiState.value
        if (currentState.isRecordingSale) return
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
            val total = cleanQty.toDouble() * price

            // Strictly NO GPS coordinates for employee POS points
            val newSale = PosRouteSale(
                userId = access.ownerUserId,
                posKey = access.posKey,
                posName = access.posName.ifBlank { access.posKey },
                dateKey = todayKey,
                quantity = cleanQty.toLong(),
                unitPrice = price,
                totalAmount = total,
                latitude = 0.0,
                longitude = 0.0,
                accuracyMeters = 0.0,
                hasGpsFix = false,
                soldAtMillis = nowMillis,
                recordedByUid = employeeUid,
                recordedByEmail = normalizedEmail,
                recordedByName = access.employeeName.ifBlank { normalizedEmail }
            )

            val result = repository.recordSaleForOwner(access.ownerUserId, newSale)
            result.fold(
                onSuccess = {
                    val unitWord = if (cleanQty == 1) "gordita" else "gorditas"
                    _uiState.update {
                        it.copy(
                            isRecordingSale = false,
                            lastSaleFeedback = "Venta registrada: $cleanQty $unitWord ($${LedgerViewModel.formatAmount(total)})"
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

    fun deleteOwnSale(sale: PosRouteSale) {
        val ownerUid = _uiState.value.access.ownerUserId
        if (ownerUid.isBlank() || sale.id.isBlank()) return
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
