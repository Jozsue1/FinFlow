package com.example.ui.viewmodel

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.GpsCoordinateFix
import com.example.data.model.OptimizedRoutePlan
import com.example.data.model.PointOfSale
import com.example.data.model.PosRouteSale
import com.example.data.model.ProductionPreset
import com.example.data.repository.PosRouteSaleRepository
import com.example.location.PosRouteOptimizer
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class PosJosueUiState(
    val isLoading: Boolean = true,
    val isRecordingSale: Boolean = false,
    val todayDateKey: String = PosRouteSale.todayDateKey(),
    val posDisplayName: String = "Josué",
    val unitPrice: Double = 20.0,
    val productionAssignedPieces: Long = 0L,
    val manualAdjustmentPieces: Long = 0L,
    val soldTodayPieces: Long = 0L,
    val soldTodayRevenue: Double = 0.0,
    val todaySalesCount: Int = 0,
    val todaySales: List<PosRouteSale> = emptyList(),
    val allSales: List<PosRouteSale> = emptyList(),
    val currentLocation: GpsCoordinateFix? = null,
    val hasLocationPermission: Boolean = false,
    val isLocatingGps: Boolean = false,
    val optimizedRoute: OptimizedRoutePlan = OptimizedRoutePlan(),
    val lastSaleFeedback: String? = null,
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
    private val repository: PosRouteSaleRepository = PosRouteSaleRepository(appContext)
) : ViewModel() {

    private val context = appContext.applicationContext
    private val prefs = context.getSharedPreferences("pos_josue_daily_prefs", Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(
        PosJosueUiState(
            todayDateKey = PosRouteSale.todayDateKey(),
            hasLocationPermission = PosRouteOptimizer.hasLocationPermission(context),
            currentLocation = PosRouteOptimizer.getBestLastKnownFix(context)
        )
    )
    val uiState: StateFlow<PosJosueUiState> = _uiState.asStateFlow()

    init {
        loadTodayManualAdjustment()
        observeSales()
        if (PosRouteOptimizer.hasLocationPermission(context)) {
            refreshGpsLocation()
        }
    }

    private fun adjustmentPrefKey(dateKey: String): String = "adj_${userId}_$dateKey"

    private fun loadTodayManualAdjustment() {
        val dateKey = PosRouteSale.todayDateKey()
        val savedAdj = prefs.getLong(adjustmentPrefKey(dateKey), 0L)
        _uiState.update { it.copy(todayDateKey = dateKey, manualAdjustmentPieces = savedAdj) }
    }

    private fun observeSales() {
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
                    val todayKey = PosRouteSale.todayDateKey()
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
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            todayDateKey = todayKey,
                            allSales = josueSales,
                            todaySales = todayList,
                            soldTodayPieces = soldPieces,
                            soldTodayRevenue = soldRev,
                            todaySalesCount = todayList.size,
                            optimizedRoute = routePlan
                        )
                    }
                }
        }
    }

    /**
     * Synchronizes Josué's starting daily inventory from Producción active batches (H1..H8)
     * and Josué's unit price from the Points of Sale catalog.
     */
    fun syncProductionAndCatalog(
        productionPresets: List<ProductionPreset>,
        pointsOfSale: List<PointOfSale>
    ) {
        val josuePos = pointsOfSale.firstOrNull {
            ProductionPreset.canonicalPosKey(it.name) == "JOSUE"
        }
        val resolvedName = josuePos?.name?.trim()?.ifBlank { "Josué" } ?: "Josué"
        val resolvedPrice = when {
            josuePos != null && josuePos.sellingPrice > 0.0 -> josuePos.sellingPrice
            else -> pointsOfSale.firstOrNull { it.sellingPrice > 0.0 }?.sellingPrice ?: 20.0
        }

        val boardConfig = productionPresets.firstOrNull { ProductionPreset.isBoardConfigPreset(it) }
        val activePresets = productionPresets.filterNot { ProductionPreset.isBoardConfigPreset(it) }
        val presetById = activePresets.associateBy { it.id }

        var assignedFromBoard = 0L
        if (boardConfig != null) {
            val decodedBatches = ProductionPreset.decodeBoardBatchSelections(
                rawJson = boardConfig.distributionJson,
                availablePresets = activePresets
            ).orEmpty()
            decodedBatches.values.forEach { batchMap ->
                val josuePresetId = batchMap["JOSUE"]
                if (!josuePresetId.isNullOrBlank()) {
                    val preset = presetById[josuePresetId]
                    if (preset != null) {
                        val pieces = preset.normalized().totalPieces
                        assignedFromBoard += pieces
                    }
                }
            }
        }

        val finalAssigned = if (assignedFromBoard > 0L) {
            assignedFromBoard
        } else {
            // Fallback to Josué's default 64 / primary preset if board selections haven't been saved yet
            val josueDefault = activePresets.firstOrNull {
                ProductionPreset.canonicalPosKey(it.pointOfSale) == "JOSUE" && it.presentation == "64"
            } ?: activePresets.firstOrNull {
                ProductionPreset.canonicalPosKey(it.pointOfSale) == "JOSUE"
            }
            josueDefault?.normalized()?.totalPieces ?: 0L
        }

        _uiState.update { state ->
            state.copy(
                posDisplayName = resolvedName,
                unitPrice = resolvedPrice,
                productionAssignedPieces = finalAssigned
            )
        }
    }

    fun onLocationPermissionResult(granted: Boolean) {
        _uiState.update { it.copy(hasLocationPermission = granted) }
        if (granted) {
            refreshGpsLocation()
        }
    }

    fun refreshGpsLocation() {
        val granted = PosRouteOptimizer.hasLocationPermission(context)
        _uiState.update { it.copy(hasLocationPermission = granted) }
        if (!granted) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLocatingGps = true) }
            val fix = PosRouteOptimizer.captureCurrentFix(context, timeoutMillis = 4_000L)
            _uiState.update { state ->
                val effectiveFix = fix ?: state.currentLocation
                val updatedRoute = PosRouteOptimizer.computeOptimalRoute(
                    allSales = state.allSales,
                    currentLocation = effectiveFix
                )
                state.copy(
                    isLocatingGps = false,
                    currentLocation = effectiveFix,
                    optimizedRoute = updatedRoute
                )
            }
        }
    }

    fun setManualInventoryAdjustment(deltaPieces: Long) {
        val dateKey = PosRouteSale.todayDateKey()
        val nextAdj = (_uiState.value.manualAdjustmentPieces + deltaPieces).coerceIn(-500L, 1000L)
        prefs.edit().putLong(adjustmentPrefKey(dateKey), nextAdj).apply()
        _uiState.update { it.copy(todayDateKey = dateKey, manualAdjustmentPieces = nextAdj) }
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
                soldAtMillis = nowMillis
            )

            val result = repository.recordSale(newSale)
            result.fold(
                onSuccess = {
                    val gpsSuffix = if (liveFix != null) " • GPS guardado y ruta actualizada" else " • Sin GPS"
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
}
