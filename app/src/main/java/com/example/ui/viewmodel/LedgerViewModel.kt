package com.example.ui.viewmodel

import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.assistant.AssistantChatMessage
import com.example.assistant.WhatsAppCommandProcessor
import com.example.assistant.WhatsAppConnectionConfig
import com.example.data.model.AccountTransfer
import com.example.data.model.AttendanceDayState
import com.example.data.model.CategoryType
import com.example.data.model.DayTrafficLightIndicator
import com.example.data.model.FinancialAccount
import com.example.data.model.FinancialAccountType
import com.example.data.model.FlexiblePaymentFrequency
import com.example.data.model.InvestmentProduct
import com.example.data.model.LedgerCategory
import com.example.data.model.LedgerTransaction
import com.example.data.model.ContributionStatus
import com.example.data.model.PaymentContribution
import com.example.data.model.PaymentFrequencyType
import com.example.data.model.PaymentNonWorkingDay
import com.example.data.model.PaymentPlan
import com.example.data.model.PaymentPlanFrequency
import com.example.data.model.PaymentPlanReceipt
import com.example.data.model.PaymentPlanStatus
import com.example.data.model.PaymentStatus
import com.example.data.model.PayrollAdvanceItem
import com.example.data.model.PayrollRecord
import com.example.data.model.PointOfSale
import com.example.data.model.ProductionPreset
import com.example.data.model.AguinaldoContribution
import com.example.data.model.TransactionType
import com.example.data.model.EmployeeRecord
import com.example.data.model.SuautoStatementCatalog
import com.example.data.model.SundayConsignmentCalculator
import com.example.data.model.VehicleRecord
import com.example.data.remote.VehicleImageFetcher
import com.example.data.repository.LedgerRepository
import com.example.ui.components.AppOperationalPreferences
import com.example.ui.components.translateUnitToSpanish
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Calendar
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class DateRangePreset(val label: String) {
    THIS_WEEK("Esta semana"),
    THIS_MONTH("Este mes"),
    THIS_YEAR("Este año"),
    ALL_TIME("Todo el tiempo"),
    CUSTOM("Rango personalizado")
}

enum class SummaryTypeFilter(val label: String) {
    ALL("Todos"),
    INCOME("Solo ingresos"),
    EXPENSE("Solo gastos"),
    PENDING_INVESTMENTS("Inversiones pendientes")
}

@Immutable
data class SummaryFilterState(
    val datePreset: DateRangePreset = DateRangePreset.ALL_TIME,
    val customStartMillis: Long? = null,
    val customEndMillis: Long? = null,
    val typeFilter: SummaryTypeFilter = SummaryTypeFilter.ALL,
    val selectedCategories: Set<String> = emptySet(),
    val searchQuery: String = ""
)

@Immutable
data class YearWeekGroup(
    val year: Long,
    val weekOfYear: Long,
    val transactions: List<LedgerTransaction>,
    val totalIncome: Double,
    val totalExpense: Double,
    val totalPendingExpense: Double,
    val totalGorditasSold: Long
)

@Immutable
data class RecurringExpensePattern(
    val key: String,
    val reason: String,
    val category: String,
    val suggestedAmount: Double,
    val occurrences: Int,
    val confidencePercent: Int,
    val lastUsedMillis: Long,
    val isMarkedRecurring: Boolean = false,
    val isInvestmentProduct: Boolean = false,
    val productId: String = "",
    val productName: String = "",
    val productUnit: String = "",
    val suggestedQuantity: Double = 0.0,
    val productUnitPrice: Double = 0.0
)

@Immutable
data class PaymentPlanUiModel(
    val plan: PaymentPlan,
    val contributions: List<PaymentContribution>,
    val paidAmount: Double,
    val remainingAmount: Double,
    val isCompleted: Boolean,
    val isMarkedAsPaid: Boolean = false,
    val hasStartedCycle: Boolean = true,
    val businessDaysRemaining: Int,
    val rawDailyAmount: Double,
    val recommendedContributionRounded10: Double,
    val hasContributedToday: Boolean,
    val todayContributedAmount: Double,
    val todayPromptAmount: Double,
    val trafficLightIndicators: List<DayTrafficLightIndicator>,
    val dueYear: Long,
    val dueWeekOfYear: Long,
    val enCajaAmount: Double = 0.0,
    val pagadoAmount: Double = 0.0,
    val flexiblePaymentFrequency: FlexiblePaymentFrequency = FlexiblePaymentFrequency.NONE,
    val hasContributedInCurrentPeriod: Boolean = false,
    val currentPeriodContributedAmount: Double = 0.0,
    val nonWorkingDaysInRemainingCycle: Int = 0,
    val isTodayNonWorkingDay: Boolean = false
)

@Immutable
data class PaymentPlanWeekGroup(
    val year: Long,
    val weekOfYear: Long,
    val earliestDueDateMillis: Long,
    val plans: List<PaymentPlanUiModel>,
    val totalTodaySuggested: Double,
    val totalRemainingInWeek: Double,
    val isCurrentWeek: Boolean = false
)

enum class CashAccountMovementType(val label: String) {
    CONTRIBUTION_IN("Aporte recibido"),
    PLAN_PAID_OUT("Pago de plan liquidado"),
    TRANSFER_IN("Transferencia recibida"),
    TRANSFER_OUT("Transferencia enviada"),
    INITIAL_BALANCE("Saldo inicial")
}

@Immutable
data class CashAccountMovementUiModel(
    val id: String,
    val type: CashAccountMovementType,
    val title: String,
    val subtitle: String,
    val amount: Double,
    val isPositive: Boolean,
    val dateMillis: Long,
    val accountId: String,
    val accountName: String,
    val relatedTransferId: String = ""
)

@Immutable
data class FinancialAccountUiModel(
    val account: FinancialAccount,
    val isPersistedInFirestore: Boolean,
    val initialBalance: Double,
    val contributionsIn: Double,
    val paidPlansOut: Double,
    val transfersIn: Double,
    val transfersOut: Double,
    val availableBalance: Double,
    val movements: List<CashAccountMovementUiModel>
)

@Immutable
data class ReadyPlanForLoanUiModel(
    val planUi: PaymentPlanUiModel,
    val savedAmount: Double,
    val loanedAmount: Double,
    val availableToLoan: Double,
    val targetAmount: Double,
    val progressFraction: Float
)

@Immutable
data class QuickLoanUiModel(
    val transferId: String,
    val planId: String,
    val planLabel: String,
    val reason: String,
    val amount: Double,
    val dateMillis: Long
)

@Immutable
data class ManualAccountMovementUiModel(
    val transferId: String,
    val accountId: String,
    val accountName: String,
    val concept: String,
    val amount: Double,
    val isIncome: Boolean,
    val dateMillis: Long
)

@Immutable
data class CashAccountsSummaryUiModel(
    val totalContributionsAdded: Double = 0.0,
    val totalPaidPlansDeducted: Double = 0.0,
    val netContributionsAvailable: Double = 0.0,
    val totalInitialBalances: Double = 0.0,
    val manualIncomesTotal: Double = 0.0,
    val totalLoanedMoney: Double = 0.0,
    val deliveredPaymentsThisMonth: Double = 0.0,
    val totalAvailableAcrossAccounts: Double = 0.0,
    val accounts: List<FinancialAccountUiModel> = emptyList(),
    val transfers: List<AccountTransfer> = emptyList(),
    val recentMovements: List<CashAccountMovementUiModel> = emptyList(),
    val readyPlansForLoan: List<ReadyPlanForLoanUiModel> = emptyList(),
    val activeQuickLoans: List<QuickLoanUiModel> = emptyList(),
    val manualAccountMovements: List<ManualAccountMovementUiModel> = emptyList()
)

@Immutable
data class LedgerDashboardData(
    val allTransactions: List<LedgerTransaction> = emptyList(),
    val incomeTransactions: List<LedgerTransaction> = emptyList(),
    val expenseTransactions: List<LedgerTransaction> = emptyList(),
    val incomeGroups: List<YearWeekGroup> = emptyList(),
    val expenseGroups: List<YearWeekGroup> = emptyList(),
    val categories: List<LedgerCategory> = emptyList(),
    val pointsOfSale: List<PointOfSale> = emptyList(),
    val investmentProducts: List<InvestmentProduct> = emptyList(),
    val recurringExpensePatterns: List<RecurringExpensePattern> = emptyList(),
    val paymentPlans: List<PaymentPlanUiModel> = emptyList(),
    val paymentPlanWeekGroups: List<PaymentPlanWeekGroup> = emptyList(),
    val completedPaymentPlans: List<PaymentPlanUiModel> = emptyList(),
    val allContributions: List<PaymentContribution> = emptyList(),
    val cashAccountsSummary: CashAccountsSummaryUiModel = CashAccountsSummaryUiModel(),
    val todayTotalSuggestedContribution: Double = 0.0,
    val todayTotalContributed: Double = 0.0,
    val todayPendingPlansCount: Int = 0,
    val todayCompletedPlansCount: Int = 0,
    val hasPendingOfflineWrites: Boolean = false,
    val currentYear: Long = 2026L,
    val currentWeek: Long = 1L,
    val currentWeekIncome: Double = 0.0,
    val currentWeekGrossPosSales: Double = 0.0,
    val currentWeekPosDeductions: Double = 0.0,
    val currentWeekGorditas: Long = 0L,
    val currentWeekPaidExpenses: Double = 0.0,
    val currentWeekPendingExpenses: Double = 0.0,
    val nonWorkingDays: List<PaymentNonWorkingDay> = emptyList(),
    val nonWorkingDateKeys: Set<String> = emptySet()
)

@Immutable
data class EmployeePayrollPlanRow(
    val employee: EmployeeRecord,
    val year: Long,
    val weekOfYear: Long,
    val daysWorked: Double,
    val dailyRate: Double = 0.0,
    val baseEarned: Double,
    val totalEarned: Double,
    val weekAttendance: Map<String, String>,
    val weekAdvances: List<PayrollAdvanceItem>,
    val priorPaidAbons: List<PaymentContribution>,
    val alreadyPaidTotal: Double,
    val enCajaTotal: Double,
    val pendingNetPay: Double,
    val pendingToCover: Double = (pendingNetPay - enCajaTotal).coerceAtLeast(0.0),
    val officialReceipt: PayrollRecord?
) {
    val isFullyCoveredInCaja: Boolean
        get() = officialReceipt == null && pendingNetPay > 0.009 && pendingToCover <= 0.009
}

class LedgerViewModel(
    private val repository: LedgerRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _filterState = MutableStateFlow(SummaryFilterState())
    val filterState: StateFlow<SummaryFilterState> = _filterState.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _newlyCreatedPlanId = MutableStateFlow<String?>(null)
    val newlyCreatedPlanId: StateFlow<String?> = _newlyCreatedPlanId.asStateFlow()

    private val _isAssistantProcessing = MutableStateFlow(false)
    val isAssistantProcessing: StateFlow<Boolean> = _isAssistantProcessing.asStateFlow()

    private val _activeBackgroundSyncCount = MutableStateFlow(0)
    val activeBackgroundSyncCount: StateFlow<Int> = _activeBackgroundSyncCount.asStateFlow()

    private fun launchSyncTask(block: suspend () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            _activeBackgroundSyncCount.update { it + 1 }
            try {
                block()
            } finally {
                _activeBackgroundSyncCount.update { (it - 1).coerceAtLeast(0) }
            }
        }
    }

    /**
     * Called automatically when device connectivity returns. Runs purely in background on
     * Dispatchers.IO without blocking UI or discarding local cached/pending state.
     */
    fun onNetworkRestored() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.ensureNetworkEnabled()
        }
    }

    private val commandProcessor = WhatsAppCommandProcessor(
        repository = repository,
        currentUserId = currentUserId
    )

    private var bannerJob: kotlinx.coroutines.Job? = null

    suspend fun processWhatsAppAssistantMessage(
        rawMessage: String,
        config: WhatsAppConnectionConfig = WhatsAppConnectionConfig()
    ): AssistantChatMessage {
        _isAssistantProcessing.value = true
        return try {
            val currentData = (dashboardState.value as? UiState.Success)?.data ?: LedgerDashboardData()
            val execResult = commandProcessor.processIncomingMessage(
                rawMessage = rawMessage,
                dashboardData = currentData,
                config = config,
                nowMillis = System.currentTimeMillis()
            )
            if (!execResult.isError && execResult.actionBadges.isNotEmpty()) {
                postBanner("WhatsApp (${config.businessPhoneNumber}): ${execResult.actionBadges.first()}")
            }
            AssistantChatMessage(
                senderPhone = config.businessPhoneNumber,
                isFromUser = false,
                text = execResult.replyText,
                actionBadges = execResult.actionBadges,
                isError = execResult.isError
            )
        } finally {
            _isAssistantProcessing.value = false
        }
    }

    fun consumeNewlyCreatedPlanId() {
        _newlyCreatedPlanId.value = null
    }

    fun postBanner(message: String) {
        bannerJob?.cancel()
        _statusBanner.value = message
        bannerJob = viewModelScope.launch {
            kotlinx.coroutines.delay(3500)
            if (_statusBanner.value == message) {
                _statusBanner.value = null
            }
        }
    }

    fun dismissBanner() {
        bannerJob?.cancel()
        _statusBanner.value = null
    }

    private val _syncRefreshTrigger = MutableStateFlow(0L)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val transactionsFlow = _syncRefreshTrigger.flatMapLatest {
        repository.observeTransactions(currentUserId)
            .catch { e ->
                Log.w(TAG, "Error observing transactions", e)
            }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val categoriesFlow = _syncRefreshTrigger.flatMapLatest {
        repository.observeCategories(currentUserId)
            .catch { e ->
                Log.w(TAG, "Error observing categories", e)
            }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val posFlow = _syncRefreshTrigger.flatMapLatest {
        repository.observePointsOfSale(currentUserId)
            .catch { e ->
                Log.w(TAG, "Error observing points of sale", e)
            }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val productsFlow = _syncRefreshTrigger.flatMapLatest {
        repository.observeInvestmentProducts(currentUserId)
            .catch { e ->
                Log.w(TAG, "Error observing investment products", e)
            }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val pendingWritesFlow = _syncRefreshTrigger.flatMapLatest {
        repository.observeHasPendingWrites(currentUserId)
            .catch { emit(false) }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val paymentPlansFlow = _syncRefreshTrigger.flatMapLatest {
        repository.observePaymentPlans(currentUserId)
            .catch { e ->
                Log.w(TAG, "Error observing payment plans", e)
            }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val paymentContributionsFlow = _syncRefreshTrigger.flatMapLatest {
        repository.observePaymentContributions(currentUserId)
            .catch { e ->
                Log.w(TAG, "Error observing payment contributions", e)
            }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val financialAccountsFlow = _syncRefreshTrigger.flatMapLatest {
        repository.observeFinancialAccounts(currentUserId)
            .catch { e ->
                Log.w(TAG, "Error observing financial accounts", e)
            }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val accountTransfersFlow = _syncRefreshTrigger.flatMapLatest {
        repository.observeAccountTransfers(currentUserId)
            .catch { e ->
                Log.w(TAG, "Error observing account transfers", e)
            }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val productionPresetsFlow = _syncRefreshTrigger.flatMapLatest {
        repository.observeProductionPresets(currentUserId)
            .catch { e ->
                Log.w(TAG, "Error observing production presets", e)
            }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val employeesFlow = _syncRefreshTrigger.flatMapLatest {
        repository.observeEmployees(currentUserId)
            .catch { e ->
                Log.w(TAG, "Error observing employees", e)
            }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val payrollRecordsFlow = _syncRefreshTrigger.flatMapLatest {
        repository.observePayrollRecords(currentUserId)
            .catch { e ->
                Log.w(TAG, "Error observing payroll records", e)
            }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val vehiclesFlow = _syncRefreshTrigger.flatMapLatest {
        repository.observeVehicles(currentUserId)
            .catch { e ->
                Log.w(TAG, "Error observing vehicles", e)
            }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val aguinaldoContributionsFlow = _syncRefreshTrigger.flatMapLatest {
        repository.observeAguinaldoContributions(currentUserId)
            .catch { e ->
                Log.w(TAG, "Error observing aguinaldo contributions", e)
            }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val paymentNonWorkingDaysFlow = _syncRefreshTrigger.flatMapLatest {
        repository.observePaymentNonWorkingDays(currentUserId)
            .catch { e ->
                Log.w(TAG, "Error observing payment non-working days", e)
            }
    }

    private val _productionPresets = MutableStateFlow<List<ProductionPreset>>(
        ProductionPreset.defaultPresets(currentUserId)
    )
    val productionPresets: StateFlow<List<ProductionPreset>> = _productionPresets.asStateFlow()

    private val _employees = MutableStateFlow<List<EmployeeRecord>>(
        cachedEmployeesByUser[currentUserId] ?: emptyList()
    )
    val employees: StateFlow<List<EmployeeRecord>> = _employees.asStateFlow()

    private val _payrollRecords = MutableStateFlow<List<PayrollRecord>>(emptyList())
    val payrollRecords: StateFlow<List<PayrollRecord>> = _payrollRecords.asStateFlow()

    private val _vehicles = MutableStateFlow<List<VehicleRecord>>(
        listOf(VehicleRecord.defaultAveo2025(currentUserId))
    )
    val vehicles: StateFlow<List<VehicleRecord>> = _vehicles.asStateFlow()

    private val _aguinaldoContributions = MutableStateFlow<List<AguinaldoContribution>>(emptyList())
    val aguinaldoContributions: StateFlow<List<AguinaldoContribution>> = _aguinaldoContributions.asStateFlow()

    private val _paymentPlanReceipts = MutableStateFlow<Map<String, PaymentPlanReceipt>>(emptyMap())
    val paymentPlanReceipts: StateFlow<Map<String, PaymentPlanReceipt>> = _paymentPlanReceipts.asStateFlow()

    private val _loadingReceiptPlanIds = MutableStateFlow<Set<String>>(emptySet())
    val loadingReceiptPlanIds: StateFlow<Set<String>> = _loadingReceiptPlanIds.asStateFlow()

    private val _receiptErrorByPlanId = MutableStateFlow<Map<String, String>>(emptyMap())
    val receiptErrorByPlanId: StateFlow<Map<String, String>> = _receiptErrorByPlanId.asStateFlow()

    private var remoteProductionPresets: List<ProductionPreset> = emptyList()
    private var optimisticUpsertedPresets: Map<String, ProductionPreset> = emptyMap()
    private var optimisticDeletedPresetIds: Set<String> = emptySet()

    private var remoteEmployees: List<EmployeeRecord> = cachedEmployeesByUser[currentUserId] ?: emptyList()
    private var optimisticUpsertedEmployees: Map<String, EmployeeRecord> = emptyMap()
    private var optimisticDeletedEmployeeIds: Set<String> = emptySet()

    private var remotePayrollRecords: List<PayrollRecord> = emptyList()
    private var optimisticUpsertedPayrollRecords: Map<String, PayrollRecord> = emptyMap()
    private var optimisticDeletedPayrollIds: Set<String> = emptySet()

    private var remoteVehicles: List<VehicleRecord> = emptyList()
    private var optimisticUpsertedVehicles: Map<String, VehicleRecord> = emptyMap()
    private var optimisticDeletedVehicleIds: Set<String> = emptySet()
    private var hasSeededDefaultVehicle: Boolean = false
    @Volatile private var hasLoadedPlansSnapshot: Boolean = false
    @Volatile private var hasLoadedVehiclesSnapshot: Boolean = false
    @Volatile private var hasAttemptedAutoSuautoSync: Boolean = false
    private val imageLookupInFlightVehicleIds = ConcurrentHashMap.newKeySet<String>()
    private val sessionManuallyAssignedFolderPlanIds = ConcurrentHashMap.newKeySet<String>()
    private val autoReleasedStaleFolderPlanIds = ConcurrentHashMap.newKeySet<String>()

    private var remoteAguinaldoContributions: List<AguinaldoContribution> = emptyList()
    private var optimisticUpsertedAguinaldos: Map<String, AguinaldoContribution> = emptyMap()
    private var optimisticDeletedAguinaldoIds: Set<String> = emptySet()

    private fun recomputeProductionPresets() {
        synchronized(stateLock) {
            val hasRealFoodPreset = remoteProductionPresets.any { !ProductionPreset.isBoardConfigPreset(it) } ||
                optimisticUpsertedPresets.values.any { !ProductionPreset.isBoardConfigPreset(it) }
            val baseList = if (!hasRealFoodPreset) {
                (ProductionPreset.defaultPresets(currentUserId) + remoteProductionPresets).distinctBy { it.id }
            } else {
                remoteProductionPresets
            }
            val merged = mergeOptimisticList(
                remoteList = baseList,
                deletedIds = optimisticDeletedPresetIds,
                upsertedMap = optimisticUpsertedPresets,
                idSelector = { it.id },
                comparator = compareBy({ it.pointOfSale.uppercase() }, { it.presentation })
            )
            _productionPresets.value = merged
        }
    }

    private fun recomputeEmployees() {
        synchronized(stateLock) {
            val merged = mergeOptimisticList(
                remoteList = remoteEmployees,
                deletedIds = optimisticDeletedEmployeeIds,
                upsertedMap = optimisticUpsertedEmployees,
                idSelector = { it.id },
                comparator = compareByDescending<EmployeeRecord> { it.isActive }.thenBy { it.name.lowercase() }
            )
            cachedEmployeesByUser[currentUserId] = merged
            _employees.value = merged
        }
    }

    private fun recomputePayrollRecords() {
        synchronized(stateLock) {
            val merged = mergeOptimisticList(
                remoteList = remotePayrollRecords,
                deletedIds = optimisticDeletedPayrollIds,
                upsertedMap = optimisticUpsertedPayrollRecords,
                idSelector = { it.id },
                comparator = compareByDescending<PayrollRecord> { it.periodEndMillis }.thenBy { it.employeeName.lowercase() }
            )
            _payrollRecords.value = merged
        }
    }

    private fun recomputeVehicles() {
        synchronized(stateLock) {
            val merged = mergeOptimisticList(
                remoteList = remoteVehicles,
                deletedIds = optimisticDeletedVehicleIds,
                upsertedMap = optimisticUpsertedVehicles,
                idSelector = { it.id },
                comparator = compareByDescending<VehicleRecord> { it.isPrimary }
                    .thenByDescending { it.year }
                    .thenBy { it.displayTitle.lowercase() }
            )
            _vehicles.value = merged
        }
    }

    private fun recomputeAguinaldoContributions() {
        synchronized(stateLock) {
            val merged = mergeOptimisticList(
                remoteList = remoteAguinaldoContributions,
                deletedIds = optimisticDeletedAguinaldoIds,
                upsertedMap = optimisticUpsertedAguinaldos,
                idSelector = { it.id },
                comparator = compareByDescending<AguinaldoContribution> { it.dateMillis }
                    .thenByDescending { it.weekOfYear }
            )
            _aguinaldoContributions.value = merged
        }
    }

    // --- SYNCHRONIZED BASE COLLECTIONS (FROM FIRESTORE) ---
    private val stateLock = Any()

    @Volatile
    private var baseTransactions: List<LedgerTransaction> =
        cachedDashboardByUser[currentUserId]?.allTransactions ?: emptyList()

    @Volatile
    private var baseCategories: List<LedgerCategory> =
        cachedDashboardByUser[currentUserId]?.categories ?: emptyList()

    @Volatile
    private var basePos: List<PointOfSale> =
        cachedDashboardByUser[currentUserId]?.pointsOfSale ?: emptyList()

    @Volatile
    private var baseProducts: List<InvestmentProduct> =
        cachedDashboardByUser[currentUserId]?.investmentProducts ?: emptyList()

    @Volatile
    private var basePlans: List<PaymentPlan> =
        cachedDashboardByUser[currentUserId]?.let { cached ->
            (cached.paymentPlans + cached.completedPaymentPlans).map { it.plan }.distinctBy { it.id }
        } ?: emptyList()

    @Volatile
    private var baseContributions: List<PaymentContribution> =
        cachedDashboardByUser[currentUserId]?.allContributions ?: emptyList()

    @Volatile
    private var baseAccounts: List<FinancialAccount> =
        cachedDashboardByUser[currentUserId]?.cashAccountsSummary?.accounts?.map { it.account } ?: emptyList()

    @Volatile
    private var baseTransfers: List<AccountTransfer> =
        cachedDashboardByUser[currentUserId]?.cashAccountsSummary?.transfers ?: emptyList()

    @Volatile
    private var baseNonWorkingDays: List<PaymentNonWorkingDay> =
        cachedDashboardByUser[currentUserId]?.nonWorkingDays ?: emptyList()

    @Volatile
    private var baseHasPendingWrites: Boolean = false

    // --- TEMPORARY LOCAL DEVICE MEMORY (INSTANTANEOUS 0ms UI UPDATES) ---
    // Holds only in-flight changes while background Firestore sync runs, and is automatically
    // released/cleared as soon as each background sync operation completes.
    private val _optimisticallyDeletedTxIds = MutableStateFlow<Set<String>>(emptySet())
    private val _optimisticallyDeletedPlanIds = MutableStateFlow<Set<String>>(emptySet())
    private val _optimisticallyDeletedPosIds = MutableStateFlow<Set<String>>(emptySet())
    private val _optimisticallyDeletedProductIds = MutableStateFlow<Set<String>>(emptySet())
    private val _optimisticallyDeletedAccountIds = MutableStateFlow<Set<String>>(emptySet())
    private val _optimisticallyDeletedContributionIds = MutableStateFlow<Set<String>>(emptySet())
    private val _optimisticallyDeletedTransferIds = MutableStateFlow<Set<String>>(emptySet())
    private val _optimisticallyDeletedCategoryIds = MutableStateFlow<Set<String>>(emptySet())
    private val _optimisticallyDeletedNonWorkingKeys = MutableStateFlow<Set<String>>(emptySet())

    private val _optimisticallyUpsertedTxs = MutableStateFlow<Map<String, LedgerTransaction>>(emptyMap())
    private val _optimisticallyUpsertedPlans = MutableStateFlow<Map<String, PaymentPlan>>(emptyMap())
    private val _optimisticallyUpsertedContributions = MutableStateFlow<Map<String, PaymentContribution>>(emptyMap())
    private val _optimisticallyUpsertedPos = MutableStateFlow<Map<String, PointOfSale>>(emptyMap())
    private val _optimisticallyUpsertedProducts = MutableStateFlow<Map<String, InvestmentProduct>>(emptyMap())
    private val _optimisticallyUpsertedAccounts = MutableStateFlow<Map<String, FinancialAccount>>(emptyMap())
    private val _optimisticallyUpsertedTransfers = MutableStateFlow<Map<String, AccountTransfer>>(emptyMap())
    private val _optimisticallyUpsertedCategories = MutableStateFlow<Map<String, LedgerCategory>>(emptyMap())
    private val _optimisticallyUpsertedNonWorkingDays = MutableStateFlow<Map<String, PaymentNonWorkingDay>>(emptyMap())

    /**
     * Returns the total number of records currently held in temporary local device memory
     * waiting for background Firestore synchronization to finish. Once background sync finishes,
     * temporary local memory is automatically freed (returns 0).
     */
    fun getTemporaryLocalMemoryItemCount(): Int {
        return _optimisticallyUpsertedTxs.value.size +
            _optimisticallyDeletedTxIds.value.size +
            _optimisticallyUpsertedPlans.value.size +
            _optimisticallyDeletedPlanIds.value.size +
            _optimisticallyUpsertedContributions.value.size +
            _optimisticallyDeletedContributionIds.value.size +
            _optimisticallyUpsertedPos.value.size +
            _optimisticallyDeletedPosIds.value.size +
            _optimisticallyUpsertedProducts.value.size +
            _optimisticallyDeletedProductIds.value.size +
            _optimisticallyUpsertedAccounts.value.size +
            _optimisticallyDeletedAccountIds.value.size +
            _optimisticallyUpsertedTransfers.value.size +
            _optimisticallyDeletedTransferIds.value.size +
            _optimisticallyUpsertedCategories.value.size +
            _optimisticallyDeletedCategoryIds.value.size
    }

    private data class CachedTransactionsSlice(
        val transactionsRef: List<LedgerTransaction>,
        val productsRef: List<InvestmentProduct>,
        val nowYear: Long,
        val nowWeek: Long,
        val incomes: List<LedgerTransaction>,
        val expenses: List<LedgerTransaction>,
        val incomeGroups: List<YearWeekGroup>,
        val expenseGroups: List<YearWeekGroup>,
        val recurringPatterns: List<RecurringExpensePattern>,
        val currentYear: Long,
        val currentWeek: Long,
        val currentWeekIncome: Double,
        val currentWeekGrossPosSales: Double,
        val currentWeekPosDeductions: Double,
        val currentWeekGorditas: Long,
        val currentWeekPaidExpenses: Double,
        val currentWeekPendingExpenses: Double
    )

    private data class CachedPlansAndAccountsSlice(
        val plansRef: List<PaymentPlan>,
        val contributionsRef: List<PaymentContribution>,
        val accountsRef: List<FinancialAccount>,
        val transfersRef: List<AccountTransfer>,
        val nonWorkingDateKeysSnapshot: Set<String>,
        val dayBucket: Long,
        val activeListPlans: List<PaymentPlanUiModel>,
        val planWeekGroups: List<PaymentPlanWeekGroup>,
        val completedPaidPlans: List<PaymentPlanUiModel>,
        val cashAccountsSummary: CashAccountsSummaryUiModel,
        val todayTotalSuggested: Double,
        val todayTotalContributed: Double,
        val todayPendingCount: Int,
        val todayCompletedCount: Int
    )

    private var lastBtxRef: List<LedgerTransaction>? = null
    private var lastDelTxRef: Set<String>? = null
    private var lastUpsTxRef: Map<String, LedgerTransaction>? = null
    private var lastMergedTxsResult: List<LedgerTransaction> = emptyList()

    private var lastBcatRef: List<LedgerCategory>? = null
    private var lastDelCatRef: Set<String>? = null
    private var lastUpsCatRef: Map<String, LedgerCategory>? = null
    private var lastMergedCatsResult: List<LedgerCategory> = emptyList()

    private var lastBposRef: List<PointOfSale>? = null
    private var lastDelPosRef: Set<String>? = null
    private var lastUpsPosRef: Map<String, PointOfSale>? = null
    private var lastMergedPosResult: List<PointOfSale> = emptyList()

    private var lastBprodRef: List<InvestmentProduct>? = null
    private var lastDelProdRef: Set<String>? = null
    private var lastUpsProdRef: Map<String, InvestmentProduct>? = null
    private var lastMergedProductsResult: List<InvestmentProduct> = emptyList()

    private var lastBplanRef: List<PaymentPlan>? = null
    private var lastDelPlanRef: Set<String>? = null
    private var lastUpsPlanRef: Map<String, PaymentPlan>? = null
    private var lastMergedPlansResult: List<PaymentPlan> = emptyList()

    private var lastBcontribRef: List<PaymentContribution>? = null
    private var lastDelContribRef: Set<String>? = null
    private var lastUpsContribRef: Map<String, PaymentContribution>? = null
    private var lastMergedContribsResult: List<PaymentContribution> = emptyList()

    private var lastBaccRef: List<FinancialAccount>? = null
    private var lastDelAccRef: Set<String>? = null
    private var lastUpsAccRef: Map<String, FinancialAccount>? = null
    private var lastMergedAccountsResult: List<FinancialAccount> = emptyList()

    private var lastBtrfRef: List<AccountTransfer>? = null
    private var lastDelTrfRef: Set<String>? = null
    private var lastUpsTrfRef: Map<String, AccountTransfer>? = null
    private var lastMergedTransfersResult: List<AccountTransfer> = emptyList()

    private var cachedTransactionsSlice: CachedTransactionsSlice? = null
    private var cachedPlansAndAccountsSlice: CachedPlansAndAccountsSlice? = null
    private var asyncPatternJob: Job? = null

    private val _dashboardState = MutableStateFlow<UiState<LedgerDashboardData>>(
        UiState.Success(cachedDashboardByUser[currentUserId] ?: LedgerDashboardData())
    )
    val dashboardState: StateFlow<UiState<LedgerDashboardData>> = _dashboardState.asStateFlow()

    /**
     * Synchronously computes and publishes the updated [LedgerDashboardData] in < 0.2ms on the calling thread,
     * using O(1) reference identity (`===`) checks for unchanged collections so UI updates are 100% instantaneous.
     */
    private fun refreshDashboardStateImmediate(deferPatternsToBackground: Boolean = false) {
        synchronized(stateLock) {
            val delTx = _optimisticallyDeletedTxIds.value
            val upsTx = _optimisticallyUpsertedTxs.value
            val bTx = baseTransactions
            val transactions = if (lastBtxRef === bTx && lastDelTxRef === delTx && lastUpsTxRef === upsTx) {
                lastMergedTxsResult
            } else {
                mergeOptimisticList(bTx, delTx, upsTx, { it.id }, TX_COMPARATOR).also {
                    lastBtxRef = bTx
                    lastDelTxRef = delTx
                    lastUpsTxRef = upsTx
                    lastMergedTxsResult = it
                }
            }

            val delCat = _optimisticallyDeletedCategoryIds.value
            val upsCat = _optimisticallyUpsertedCategories.value
            val bCat = baseCategories
            val categories = if (lastBcatRef === bCat && lastDelCatRef === delCat && lastUpsCatRef === upsCat) {
                lastMergedCatsResult
            } else {
                mergeOptimisticList(bCat, delCat, upsCat, { it.id }, CATEGORY_COMPARATOR).also {
                    lastBcatRef = bCat
                    lastDelCatRef = delCat
                    lastUpsCatRef = upsCat
                    lastMergedCatsResult = it
                }
            }

            val delPos = _optimisticallyDeletedPosIds.value
            val upsPos = _optimisticallyUpsertedPos.value
            val bPos = basePos
            val pointsOfSale = if (lastBposRef === bPos && lastDelPosRef === delPos && lastUpsPosRef === upsPos) {
                lastMergedPosResult
            } else {
                mergeOptimisticList(bPos, delPos, upsPos, { it.id }, POS_COMPARATOR).also {
                    lastBposRef = bPos
                    lastDelPosRef = delPos
                    lastUpsPosRef = upsPos
                    lastMergedPosResult = it
                }
            }

            val delProd = _optimisticallyDeletedProductIds.value
            val upsProd = _optimisticallyUpsertedProducts.value
            val bProd = baseProducts
            val products = if (lastBprodRef === bProd && lastDelProdRef === delProd && lastUpsProdRef === upsProd) {
                lastMergedProductsResult
            } else {
                mergeOptimisticList(bProd, delProd, upsProd, { it.id }, PRODUCT_COMPARATOR).also {
                    lastBprodRef = bProd
                    lastDelProdRef = delProd
                    lastUpsProdRef = upsProd
                    lastMergedProductsResult = it
                }
            }

            val delPlan = _optimisticallyDeletedPlanIds.value
            val upsPlan = _optimisticallyUpsertedPlans.value
            val bPlan = basePlans
            val rawPlans = if (lastBplanRef === bPlan && lastDelPlanRef === delPlan && lastUpsPlanRef === upsPlan) {
                lastMergedPlansResult
            } else {
                mergeOptimisticList(bPlan, delPlan, upsPlan, { it.id }, PLAN_COMPARATOR).also {
                    lastBplanRef = bPlan
                    lastDelPlanRef = delPlan
                    lastUpsPlanRef = upsPlan
                    lastMergedPlansResult = it
                }
            }

            val delContrib = _optimisticallyDeletedContributionIds.value
            val upsContrib = _optimisticallyUpsertedContributions.value
            val bContrib = baseContributions
            val rawContributions = if (lastBcontribRef === bContrib && lastDelContribRef === delContrib && lastUpsContribRef === upsContrib) {
                lastMergedContribsResult
            } else {
                mergeOptimisticList(bContrib, delContrib, upsContrib, { it.id }, CONTRIBUTION_COMPARATOR).also {
                    lastBcontribRef = bContrib
                    lastDelContribRef = delContrib
                    lastUpsContribRef = upsContrib
                    lastMergedContribsResult = it
                }
            }

            val delAcc = _optimisticallyDeletedAccountIds.value
            val upsAcc = _optimisticallyUpsertedAccounts.value
            val bAcc = baseAccounts
            val rawAccounts = if (lastBaccRef === bAcc && lastDelAccRef === delAcc && lastUpsAccRef === upsAcc) {
                lastMergedAccountsResult
            } else {
                mergeOptimisticList(bAcc, delAcc, upsAcc, { it.id }, ACCOUNT_COMPARATOR).also {
                    lastBaccRef = bAcc
                    lastDelAccRef = delAcc
                    lastUpsAccRef = upsAcc
                    lastMergedAccountsResult = it
                }
            }

            val delTrf = _optimisticallyDeletedTransferIds.value
            val upsTrf = _optimisticallyUpsertedTransfers.value
            val bTrf = baseTransfers
            val rawTransfers = if (lastBtrfRef === bTrf && lastDelTrfRef === delTrf && lastUpsTrfRef === upsTrf) {
                lastMergedTransfersResult
            } else {
                mergeOptimisticList(bTrf, delTrf, upsTrf, { it.id }, TRANSFER_COMPARATOR).also {
                    lastBtrfRef = bTrf
                    lastDelTrfRef = delTrf
                    lastUpsTrfRef = upsTrf
                    lastMergedTransfersResult = it
                }
            }

            val nowMillis = System.currentTimeMillis()
            val (nowYear, nowWeek) = LedgerTransaction.computeYearAndWeek(nowMillis)
            val dayBucket = nowMillis / 60_000L

            val existingTxSlice = cachedTransactionsSlice
            val txSlice = if (
                existingTxSlice != null &&
                existingTxSlice.transactionsRef === transactions &&
                existingTxSlice.productsRef === products &&
                existingTxSlice.nowYear == nowYear &&
                existingTxSlice.nowWeek == nowWeek
            ) {
                existingTxSlice
            } else {
                val incomes = ArrayList<LedgerTransaction>(transactions.size)
                val expenses = ArrayList<LedgerTransaction>(transactions.size)
                for (tx in transactions) {
                    if (tx.type == TransactionType.INCOME.name) {
                        incomes.add(tx)
                    } else if (tx.type == TransactionType.EXPENSE.name) {
                        expenses.add(tx)
                    }
                }
                val activeIncomeYearWeek = incomes.firstOrNull()?.let { it.year to it.weekOfYear } ?: (nowYear to nowWeek)
                val activeExpenseYearWeek = expenses.firstOrNull()?.let { it.year to it.weekOfYear } ?: (nowYear to nowWeek)

                var weekIncomeSum = 0.0
                var weekGrossPosSum = 0.0
                var weekPosDedSum = 0.0
                var weekGorditasSum = 0L
                for (inc in incomes) {
                    if (inc.year == activeIncomeYearWeek.first && inc.weekOfYear == activeIncomeYearWeek.second) {
                        weekIncomeSum += inc.amount
                        weekGrossPosSum += inc.grossAmount
                        weekPosDedSum += inc.deductedExpenseAmount
                        weekGorditasSum += inc.gorditasSold
                    }
                }

                var weekPaidExpSum = 0.0
                var weekPendExpSum = 0.0
                for (exp in expenses) {
                    if (exp.year == activeExpenseYearWeek.first && exp.weekOfYear == activeExpenseYearWeek.second) {
                        if (exp.paymentStatus == PaymentStatus.PAID.name) {
                            weekPaidExpSum += exp.amount
                        } else if (exp.paymentStatus == PaymentStatus.PENDING.name) {
                            weekPendExpSum += exp.amount
                        }
                    }
                }

                val recurringPatterns = if (deferPatternsToBackground && existingTxSlice != null) {
                    scheduleBackgroundPatternRecompute(expenses, products)
                    existingTxSlice.recurringPatterns
                } else {
                    computeRecurringExpensePatterns(expenses, products)
                }

                CachedTransactionsSlice(
                    transactionsRef = transactions,
                    productsRef = products,
                    nowYear = nowYear,
                    nowWeek = nowWeek,
                    incomes = incomes,
                    expenses = expenses,
                    incomeGroups = groupTransactionsByYearAndWeek(incomes),
                    expenseGroups = groupTransactionsByYearAndWeek(expenses),
                    recurringPatterns = recurringPatterns,
                    currentYear = activeIncomeYearWeek.first,
                    currentWeek = activeIncomeYearWeek.second,
                    currentWeekIncome = weekIncomeSum,
                    currentWeekGrossPosSales = weekGrossPosSum,
                    currentWeekPosDeductions = weekPosDedSum,
                    currentWeekGorditas = weekGorditasSum,
                    currentWeekPaidExpenses = weekPaidExpSum,
                    currentWeekPendingExpenses = weekPendExpSum
                ).also { cachedTransactionsSlice = it }
            }

            val delNwd = _optimisticallyDeletedNonWorkingKeys.value
            val upsNwd = _optimisticallyUpsertedNonWorkingDays.value
            val bNwd = baseNonWorkingDays
            val effectiveNonWorkingDays = mergeOptimisticList(
                remoteList = bNwd,
                deletedIds = delNwd,
                upsertedMap = upsNwd,
                idSelector = { it.dateKey.ifBlank { it.id } },
                comparator = compareBy<PaymentNonWorkingDay> { it.dateKey.ifBlank { it.id } }
            )
            val effectiveNonWorkingDateKeys = effectiveNonWorkingDays
                .map { it.dateKey.ifBlank { it.id } }
                .filter { PaymentNonWorkingDay.isValidDateKey(it) }
                .toSet()

            val existingPlanSlice = cachedPlansAndAccountsSlice
            val planSlice = if (
                existingPlanSlice != null &&
                existingPlanSlice.plansRef === rawPlans &&
                existingPlanSlice.contributionsRef === rawContributions &&
                existingPlanSlice.accountsRef === rawAccounts &&
                existingPlanSlice.transfersRef === rawTransfers &&
                existingPlanSlice.nonWorkingDateKeysSnapshot == effectiveNonWorkingDateKeys &&
                existingPlanSlice.dayBucket == dayBucket
            ) {
                existingPlanSlice
            } else {
                val planUiModels = buildPaymentPlanUiModels(
                    plans = rawPlans,
                    contributions = rawContributions,
                    todayMillis = nowMillis,
                    nonWorkingDateKeys = effectiveNonWorkingDateKeys
                )
                val activeListPlans = planUiModels.filter { !it.isMarkedAsPaid }
                val completedPaidPlans = planUiModels
                    .filter { it.isMarkedAsPaid }
                    .sortedByDescending {
                        if (it.plan.dueDateMillis > 0L) it.plan.dueDateMillis else it.plan.paidAtMillis
                    }

                val planWeekGroups = groupPaymentPlansByWeekNearestFirst(
                    plans = activeListPlans,
                    todayMillis = nowMillis
                )

                val cashAccountsSummary = buildCashAccountsSummary(
                    userId = currentUserId,
                    firestoreAccounts = rawAccounts,
                    transfers = rawTransfers,
                    plans = planUiModels,
                    contributions = rawContributions
                )

                val activePlansForToday = activeListPlans.filter { !it.isCompleted && it.hasStartedCycle }
                val todayTotalSuggested = activePlansForToday.sumOf { it.todayPromptAmount }
                val todayTotalContributed = planUiModels.sumOf { it.todayContributedAmount }
                val todayPendingCount = activePlansForToday.count { it.todayPromptAmount > 0.009 }
                val todayCompletedCount = activeListPlans.count { it.hasContributedToday }

                CachedPlansAndAccountsSlice(
                    plansRef = rawPlans,
                    contributionsRef = rawContributions,
                    accountsRef = rawAccounts,
                    transfersRef = rawTransfers,
                    nonWorkingDateKeysSnapshot = effectiveNonWorkingDateKeys,
                    dayBucket = dayBucket,
                    activeListPlans = activeListPlans,
                    planWeekGroups = planWeekGroups,
                    completedPaidPlans = completedPaidPlans,
                    cashAccountsSummary = cashAccountsSummary,
                    todayTotalSuggested = todayTotalSuggested,
                    todayTotalContributed = todayTotalContributed,
                    todayPendingCount = todayPendingCount,
                    todayCompletedCount = todayCompletedCount
                ).also { cachedPlansAndAccountsSlice = it }
            }

            val builtData = LedgerDashboardData(
                allTransactions = transactions,
                incomeTransactions = txSlice.incomes,
                expenseTransactions = txSlice.expenses,
                incomeGroups = txSlice.incomeGroups,
                expenseGroups = txSlice.expenseGroups,
                categories = categories,
                pointsOfSale = pointsOfSale,
                investmentProducts = products,
                recurringExpensePatterns = txSlice.recurringPatterns,
                paymentPlans = planSlice.activeListPlans,
                paymentPlanWeekGroups = planSlice.planWeekGroups,
                completedPaymentPlans = planSlice.completedPaidPlans,
                allContributions = rawContributions,
                cashAccountsSummary = planSlice.cashAccountsSummary,
                todayTotalSuggestedContribution = planSlice.todayTotalSuggested,
                todayTotalContributed = planSlice.todayTotalContributed,
                todayPendingPlansCount = planSlice.todayPendingCount,
                todayCompletedPlansCount = planSlice.todayCompletedCount,
                hasPendingOfflineWrites = baseHasPendingWrites,
                currentYear = txSlice.currentYear,
                currentWeek = txSlice.currentWeek,
                currentWeekIncome = txSlice.currentWeekIncome,
                currentWeekGrossPosSales = txSlice.currentWeekGrossPosSales,
                currentWeekPosDeductions = txSlice.currentWeekPosDeductions,
                currentWeekGorditas = txSlice.currentWeekGorditas,
                currentWeekPaidExpenses = txSlice.currentWeekPaidExpenses,
                currentWeekPendingExpenses = txSlice.currentWeekPendingExpenses,
                nonWorkingDays = effectiveNonWorkingDays,
                nonWorkingDateKeys = effectiveNonWorkingDateKeys
            )

            val existingCache = cachedDashboardByUser[currentUserId]
            val shouldKeepExisting = existingCache != null &&
                existingCache.allTransactions.isNotEmpty() &&
                builtData.allTransactions.isEmpty() &&
                delTx.isEmpty()
            if (!shouldKeepExisting) {
                cachedDashboardByUser[currentUserId] = builtData
            }
            _dashboardState.value = UiState.Success(builtData)
        }
        val latestPlansForFolderCleanup = (_dashboardState.value as? UiState.Success)?.data?.let {
            it.paymentPlans + it.completedPaymentPlans
        }.orEmpty()
        if (latestPlansForFolderCleanup.isNotEmpty()) {
            scheduleStaleDeliveredFolderCleanup(latestPlansForFolderCleanup)
        }
    }

    private fun scheduleStaleDeliveredFolderCleanup(allPlans: List<PaymentPlanUiModel>) {
        if (!hasLoadedPlansSnapshot) return
        val stalePlans = allPlans.filter { planUi ->
            val plan = planUi.plan
            plan.id.isNotBlank() &&
                plan.normalizedWalletFolderSlot.isNotEmpty() &&
                plan.id !in sessionManuallyAssignedFolderPlanIds &&
                plan.id !in autoReleasedStaleFolderPlanIds &&
                (planUi.isMarkedAsPaid ||
                    plan.status == PaymentPlanStatus.PAID.name ||
                    (planUi.enCajaAmount <= 0.009 && planUi.pagadoAmount > 0.009))
        }
        if (stalePlans.isEmpty()) return
        val clearedMap = stalePlans.associate { planUi ->
            autoReleasedStaleFolderPlanIds.add(planUi.plan.id)
            planUi.plan.id to planUi.plan.copy(walletFolderSlot = "")
        }
        _optimisticallyUpsertedPlans.update { it + clearedMap }
        launchSyncTask {
            refreshDashboardStateImmediate(deferPatternsToBackground = true)
            val result = repository.updatePaymentPlansWalletFolderSlot(
                planIds = clearedMap.keys.toList(),
                folderSlot = ""
            )
            if (result.isSuccess) {
                commitAndReleaseTempPlans(upserted = clearedMap)
            } else {
                autoReleasedStaleFolderPlanIds.removeAll(clearedMap.keys)
            }
        }
    }

    private fun resolveOrSuggestWalletFolderSlotForEnCaja(
        planUi: PaymentPlanUiModel,
        alreadyReservedSlots: Set<String> = emptySet(),
        groupAssignedSlots: Map<String, String> = emptyMap(),
        preferredFolderSlot: String? = null
    ): String {
        val existingDirect = planUi.plan.normalizedWalletFolderSlot
        if (existingDirect.isNotEmpty()) return existingDirect

        val normalizedPreferred = PaymentPlan.normalizeWalletFolderSlot(preferredFolderSlot)
        if (normalizedPreferred.isNotEmpty()) return normalizedPreferred

        val currentData = (_dashboardState.value as? UiState.Success)?.data
            ?: cachedDashboardByUser[currentUserId]
        val allKnownPlans = (currentData?.paymentPlans.orEmpty() + currentData?.completedPaymentPlans.orEmpty())
            .distinctBy { it.plan.id }
        val activeWithCash = allKnownPlans.filter { candidate ->
            !candidate.isMarkedAsPaid &&
                candidate.plan.status != PaymentPlanStatus.PAID.name &&
                candidate.enCajaAmount > 0.009 &&
                candidate.plan.normalizedWalletFolderSlot.isNotEmpty()
        }

        val builtInGroup = PaymentPlan.resolveReadyAccountGroupLabel(
            name = planUi.plan.name,
            displayLabel = planUi.plan.displayLabel
        )
        if (builtInGroup != null) {
            val normGroupKey = PaymentPlan.normalizeMotivoText(builtInGroup)
            groupAssignedSlots[normGroupKey]?.takeIf { it.isNotEmpty() }?.let { return it }
            val existingGroupSlot = activeWithCash
                .asSequence()
                .filter { candidate ->
                    PaymentPlan.resolveReadyAccountGroupLabel(
                        name = candidate.plan.name,
                        displayLabel = candidate.plan.displayLabel
                    ).equals(builtInGroup, ignoreCase = true)
                }
                .map { it.plan.normalizedWalletFolderSlot }
                .minByOrNull { PaymentPlan.walletFolderSlotSortIndex(it) }
            if (!existingGroupSlot.isNullOrEmpty()) return existingGroupSlot
        }

        if (planUi.plan.groupId.isNotBlank()) {
            val seriesKey = "series:${planUi.plan.groupId}"
            groupAssignedSlots[seriesKey]?.takeIf { it.isNotEmpty() }?.let { return it }
            val existingSeriesSlot = activeWithCash
                .asSequence()
                .filter { candidate -> candidate.plan.groupId == planUi.plan.groupId }
                .map { it.plan.normalizedWalletFolderSlot }
                .minByOrNull { PaymentPlan.walletFolderSlotSortIndex(it) }
            if (!existingSeriesSlot.isNullOrEmpty()) return existingSeriesSlot
        }

        val occupiedSlots = activeWithCash
            .map { it.plan.normalizedWalletFolderSlot }
            .toSet() + alreadyReservedSlots
        return PaymentPlan.WALLET_FOLDER_SLOTS.firstOrNull { slot -> slot !in occupiedSlots }.orEmpty()
    }

    private fun scheduleBackgroundPatternRecompute(
        expenses: List<LedgerTransaction>,
        products: List<InvestmentProduct>
    ) {
        asyncPatternJob?.cancel()
        asyncPatternJob = viewModelScope.launch(Dispatchers.Default) {
            val computed = computeRecurringExpensePatterns(expenses, products)
            synchronized(stateLock) {
                val slice = cachedTransactionsSlice
                if (slice != null && slice.expenses === expenses && slice.recurringPatterns != computed) {
                    cachedTransactionsSlice = slice.copy(recurringPatterns = computed)
                    val currentState = _dashboardState.value
                    if (currentState is UiState.Success) {
                        val updated = currentState.data.copy(recurringExpensePatterns = computed)
                        cachedDashboardByUser[currentUserId] = updated
                        _dashboardState.value = UiState.Success(updated)
                    }
                }
            }
        }
    }

    // --- AUTOMATIC TEMPORARY LOCAL MEMORY RELEASE HELPERS ---

    private fun commitAndReleaseTempTransactions(
        upserted: Map<String, LedgerTransaction> = emptyMap(),
        deletedIds: Set<String> = emptySet()
    ) {
        synchronized(stateLock) {
            val remainingUps = _optimisticallyUpsertedTxs.value - upserted.keys
            val remainingDel = _optimisticallyDeletedTxIds.value - deletedIds
            val merged = mergeOptimisticList(
                remoteList = baseTransactions,
                deletedIds = deletedIds,
                upsertedMap = upserted,
                idSelector = { it.id },
                comparator = TX_COMPARATOR
            )
            baseTransactions = if (remainingUps.isEmpty() && remainingDel.isEmpty() && merged == lastMergedTxsResult) {
                lastMergedTxsResult
            } else {
                merged
            }
            _optimisticallyUpsertedTxs.value = remainingUps
            _optimisticallyDeletedTxIds.value = remainingDel
            if (remainingUps.isEmpty() && remainingDel.isEmpty() && baseTransactions === lastMergedTxsResult) {
                lastBtxRef = baseTransactions
                lastDelTxRef = remainingDel
                lastUpsTxRef = remainingUps
            } else {
                refreshDashboardStateImmediate(deferPatternsToBackground = true)
            }
        }
    }

    private fun commitAndReleaseTempCategories(
        upserted: Map<String, LedgerCategory> = emptyMap(),
        deletedIds: Set<String> = emptySet()
    ) {
        synchronized(stateLock) {
            val remainingUps = _optimisticallyUpsertedCategories.value - upserted.keys
            val remainingDel = _optimisticallyDeletedCategoryIds.value - deletedIds
            val merged = mergeOptimisticList(
                remoteList = baseCategories,
                deletedIds = deletedIds,
                upsertedMap = upserted,
                idSelector = { it.id },
                comparator = CATEGORY_COMPARATOR
            )
            baseCategories = if (remainingUps.isEmpty() && remainingDel.isEmpty() && merged == lastMergedCatsResult) {
                lastMergedCatsResult
            } else {
                merged
            }
            _optimisticallyUpsertedCategories.value = remainingUps
            _optimisticallyDeletedCategoryIds.value = remainingDel
            if (remainingUps.isEmpty() && remainingDel.isEmpty() && baseCategories === lastMergedCatsResult) {
                lastBcatRef = baseCategories
                lastDelCatRef = remainingDel
                lastUpsCatRef = remainingUps
            } else {
                refreshDashboardStateImmediate(deferPatternsToBackground = true)
            }
        }
    }

    private fun commitAndReleaseTempPos(
        upserted: Map<String, PointOfSale> = emptyMap(),
        deletedIds: Set<String> = emptySet()
    ) {
        synchronized(stateLock) {
            val remainingUps = _optimisticallyUpsertedPos.value - upserted.keys
            val remainingDel = _optimisticallyDeletedPosIds.value - deletedIds
            val merged = mergeOptimisticList(
                remoteList = basePos,
                deletedIds = deletedIds,
                upsertedMap = upserted,
                idSelector = { it.id },
                comparator = POS_COMPARATOR
            )
            basePos = if (remainingUps.isEmpty() && remainingDel.isEmpty() && merged == lastMergedPosResult) {
                lastMergedPosResult
            } else {
                merged
            }
            _optimisticallyUpsertedPos.value = remainingUps
            _optimisticallyDeletedPosIds.value = remainingDel
            if (remainingUps.isEmpty() && remainingDel.isEmpty() && basePos === lastMergedPosResult) {
                lastBposRef = basePos
                lastDelPosRef = remainingDel
                lastUpsPosRef = remainingUps
            } else {
                refreshDashboardStateImmediate(deferPatternsToBackground = true)
            }
        }
    }

    private fun commitAndReleaseTempProducts(
        upserted: Map<String, InvestmentProduct> = emptyMap(),
        deletedIds: Set<String> = emptySet()
    ) {
        synchronized(stateLock) {
            val remainingUps = _optimisticallyUpsertedProducts.value - upserted.keys
            val remainingDel = _optimisticallyDeletedProductIds.value - deletedIds
            val merged = mergeOptimisticList(
                remoteList = baseProducts,
                deletedIds = deletedIds,
                upsertedMap = upserted,
                idSelector = { it.id },
                comparator = PRODUCT_COMPARATOR
            )
            baseProducts = if (remainingUps.isEmpty() && remainingDel.isEmpty() && merged == lastMergedProductsResult) {
                lastMergedProductsResult
            } else {
                merged
            }
            _optimisticallyUpsertedProducts.value = remainingUps
            _optimisticallyDeletedProductIds.value = remainingDel
            if (remainingUps.isEmpty() && remainingDel.isEmpty() && baseProducts === lastMergedProductsResult) {
                lastBprodRef = baseProducts
                lastDelProdRef = remainingDel
                lastUpsProdRef = remainingUps
            } else {
                refreshDashboardStateImmediate(deferPatternsToBackground = true)
            }
        }
    }

    private fun commitAndReleaseTempPlans(
        upserted: Map<String, PaymentPlan> = emptyMap(),
        deletedIds: Set<String> = emptySet()
    ) {
        synchronized(stateLock) {
            val remainingUps = _optimisticallyUpsertedPlans.value - upserted.keys
            val remainingDel = _optimisticallyDeletedPlanIds.value - deletedIds
            val merged = mergeOptimisticList(
                remoteList = basePlans,
                deletedIds = deletedIds,
                upsertedMap = upserted,
                idSelector = { it.id },
                comparator = PLAN_COMPARATOR
            )
            basePlans = if (remainingUps.isEmpty() && remainingDel.isEmpty() && merged == lastMergedPlansResult) {
                lastMergedPlansResult
            } else {
                merged
            }
            _optimisticallyUpsertedPlans.value = remainingUps
            _optimisticallyDeletedPlanIds.value = remainingDel
            if (remainingUps.isEmpty() && remainingDel.isEmpty() && basePlans === lastMergedPlansResult) {
                lastBplanRef = basePlans
                lastDelPlanRef = remainingDel
                lastUpsPlanRef = remainingUps
            } else {
                refreshDashboardStateImmediate(deferPatternsToBackground = true)
            }
        }
    }

    private fun commitAndReleaseTempContributions(
        upserted: Map<String, PaymentContribution> = emptyMap(),
        deletedIds: Set<String> = emptySet()
    ) {
        synchronized(stateLock) {
            val remainingUps = _optimisticallyUpsertedContributions.value - upserted.keys
            val remainingDel = _optimisticallyDeletedContributionIds.value - deletedIds
            val merged = mergeOptimisticList(
                remoteList = baseContributions,
                deletedIds = deletedIds,
                upsertedMap = upserted,
                idSelector = { it.id },
                comparator = CONTRIBUTION_COMPARATOR
            )
            baseContributions = if (remainingUps.isEmpty() && remainingDel.isEmpty() && merged == lastMergedContribsResult) {
                lastMergedContribsResult
            } else {
                merged
            }
            _optimisticallyUpsertedContributions.value = remainingUps
            _optimisticallyDeletedContributionIds.value = remainingDel
            if (remainingUps.isEmpty() && remainingDel.isEmpty() && baseContributions === lastMergedContribsResult) {
                lastBcontribRef = baseContributions
                lastDelContribRef = remainingDel
                lastUpsContribRef = remainingUps
            } else {
                refreshDashboardStateImmediate(deferPatternsToBackground = true)
            }
        }
    }

    private fun commitAndReleaseTempAccounts(
        upserted: Map<String, FinancialAccount> = emptyMap(),
        deletedIds: Set<String> = emptySet()
    ) {
        synchronized(stateLock) {
            val remainingUps = _optimisticallyUpsertedAccounts.value - upserted.keys
            val remainingDel = _optimisticallyDeletedAccountIds.value - deletedIds
            val merged = mergeOptimisticList(
                remoteList = baseAccounts,
                deletedIds = deletedIds,
                upsertedMap = upserted,
                idSelector = { it.id },
                comparator = ACCOUNT_COMPARATOR
            )
            baseAccounts = if (remainingUps.isEmpty() && remainingDel.isEmpty() && merged == lastMergedAccountsResult) {
                lastMergedAccountsResult
            } else {
                merged
            }
            _optimisticallyUpsertedAccounts.value = remainingUps
            _optimisticallyDeletedAccountIds.value = remainingDel
            if (remainingUps.isEmpty() && remainingDel.isEmpty() && baseAccounts === lastMergedAccountsResult) {
                lastBaccRef = baseAccounts
                lastDelAccRef = remainingDel
                lastUpsAccRef = remainingUps
            } else {
                refreshDashboardStateImmediate(deferPatternsToBackground = true)
            }
        }
    }

    private fun commitAndReleaseTempTransfers(
        upserted: Map<String, AccountTransfer> = emptyMap(),
        deletedIds: Set<String> = emptySet()
    ) {
        synchronized(stateLock) {
            val remainingUps = _optimisticallyUpsertedTransfers.value - upserted.keys
            val remainingDel = _optimisticallyDeletedTransferIds.value - deletedIds
            val merged = mergeOptimisticList(
                remoteList = baseTransfers,
                deletedIds = deletedIds,
                upsertedMap = upserted,
                idSelector = { it.id },
                comparator = TRANSFER_COMPARATOR
            )
            baseTransfers = if (remainingUps.isEmpty() && remainingDel.isEmpty() && merged == lastMergedTransfersResult) {
                lastMergedTransfersResult
            } else {
                merged
            }
            _optimisticallyUpsertedTransfers.value = remainingUps
            _optimisticallyDeletedTransferIds.value = remainingDel
            if (remainingUps.isEmpty() && remainingDel.isEmpty() && baseTransfers === lastMergedTransfersResult) {
                lastBtrfRef = baseTransfers
                lastDelTrfRef = remainingDel
                lastUpsTrfRef = remainingUps
            } else {
                refreshDashboardStateImmediate(deferPatternsToBackground = true)
            }
        }
    }

    private fun applyRecoveredCloudSnapshot(snapshot: LedgerRepository.CloudSyncSnapshot) {
        synchronized(stateLock) {
            if (snapshot.transactions.isNotEmpty()) {
                baseTransactions = snapshot.transactions.sortedWith(TX_COMPARATOR)
            }
            if (snapshot.categories.isNotEmpty()) {
                baseCategories = snapshot.categories.sortedWith(CATEGORY_COMPARATOR)
            }
            if (snapshot.pointsOfSale.isNotEmpty()) {
                basePos = snapshot.pointsOfSale.sortedWith(POS_COMPARATOR)
            }
            if (snapshot.investmentProducts.isNotEmpty()) {
                baseProducts = snapshot.investmentProducts.sortedWith(PRODUCT_COMPARATOR)
            }
            if (snapshot.paymentPlans.isNotEmpty()) {
                basePlans = snapshot.paymentPlans.sortedWith(PLAN_COMPARATOR)
            }
            if (snapshot.paymentContributions.isNotEmpty()) {
                baseContributions = snapshot.paymentContributions.sortedWith(CONTRIBUTION_COMPARATOR)
            }
            if (snapshot.financialAccounts.isNotEmpty()) {
                baseAccounts = snapshot.financialAccounts.sortedWith(ACCOUNT_COMPARATOR)
            }
            if (snapshot.accountTransfers.isNotEmpty()) {
                baseTransfers = snapshot.accountTransfers.sortedWith(TRANSFER_COMPARATOR)
            }
            // Release temporary local memory when no background writes are in flight
            if (_activeBackgroundSyncCount.value == 0) {
                _optimisticallyUpsertedTxs.value = emptyMap()
                _optimisticallyDeletedTxIds.value = emptySet()
                _optimisticallyUpsertedCategories.value = emptyMap()
                _optimisticallyDeletedCategoryIds.value = emptySet()
                _optimisticallyUpsertedPos.value = emptyMap()
                _optimisticallyDeletedPosIds.value = emptySet()
                _optimisticallyUpsertedProducts.value = emptyMap()
                _optimisticallyDeletedProductIds.value = emptySet()
                _optimisticallyUpsertedPlans.value = emptyMap()
                _optimisticallyDeletedPlanIds.value = emptySet()
                _optimisticallyUpsertedContributions.value = emptyMap()
                _optimisticallyDeletedContributionIds.value = emptySet()
                _optimisticallyUpsertedAccounts.value = emptyMap()
                _optimisticallyDeletedAccountIds.value = emptySet()
                _optimisticallyUpsertedTransfers.value = emptyMap()
                _optimisticallyDeletedTransferIds.value = emptySet()
            }
            refreshDashboardStateImmediate()
        }
    }

    init {
        refreshDashboardStateImmediate()

        viewModelScope.launch(Dispatchers.IO) {
            transactionsFlow.collect { remoteList ->
                synchronized(stateLock) {
                    if (_activeBackgroundSyncCount.value == 0) {
                        val remoteIds = remoteList.mapTo(HashSet(remoteList.size)) { it.id }
                        val remDel = _optimisticallyDeletedTxIds.value.filterTo(HashSet()) { it in remoteIds }
                        val remUps = _optimisticallyUpsertedTxs.value.filterKeys { it !in remoteIds }
                        _optimisticallyDeletedTxIds.value = remDel
                        _optimisticallyUpsertedTxs.value = remUps
                        baseTransactions = if (remDel.isEmpty() && remUps.isEmpty() && remoteList == lastMergedTxsResult) {
                            lastMergedTxsResult
                        } else {
                            remoteList
                        }
                    } else {
                        baseTransactions = remoteList
                    }
                    refreshDashboardStateImmediate(deferPatternsToBackground = true)
                }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            categoriesFlow.collect { remoteList ->
                synchronized(stateLock) {
                    if (_activeBackgroundSyncCount.value == 0) {
                        val remoteIds = remoteList.mapTo(HashSet(remoteList.size)) { it.id }
                        val remDel = _optimisticallyDeletedCategoryIds.value.filterTo(HashSet()) { it in remoteIds }
                        val remUps = _optimisticallyUpsertedCategories.value.filterKeys { it !in remoteIds }
                        _optimisticallyDeletedCategoryIds.value = remDel
                        _optimisticallyUpsertedCategories.value = remUps
                        baseCategories = if (remDel.isEmpty() && remUps.isEmpty() && remoteList == lastMergedCatsResult) {
                            lastMergedCatsResult
                        } else {
                            remoteList
                        }
                    } else {
                        baseCategories = remoteList
                    }
                    refreshDashboardStateImmediate(deferPatternsToBackground = true)
                }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            posFlow.collect { remoteList ->
                synchronized(stateLock) {
                    if (_activeBackgroundSyncCount.value == 0) {
                        val remoteById = remoteList.associateBy { it.id }
                        val remDel = _optimisticallyDeletedPosIds.value.filterTo(HashSet()) { it in remoteById }
                        val remUps = _optimisticallyUpsertedPos.value.filter { (id, opt) ->
                            val rem = remoteById[id]
                            rem == null ||
                                rem.isActive != opt.isActive ||
                                rem.name != opt.name ||
                                rem.sellingPrice != opt.sellingPrice
                        }
                        _optimisticallyDeletedPosIds.value = remDel
                        _optimisticallyUpsertedPos.value = remUps
                        basePos = if (remDel.isEmpty() && remUps.isEmpty() && remoteList == lastMergedPosResult) {
                            lastMergedPosResult
                        } else {
                            remoteList
                        }
                    } else {
                        basePos = remoteList
                    }
                    refreshDashboardStateImmediate(deferPatternsToBackground = true)
                }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            productsFlow.collect { remoteList ->
                synchronized(stateLock) {
                    if (_activeBackgroundSyncCount.value == 0) {
                        val remoteIds = remoteList.mapTo(HashSet(remoteList.size)) { it.id }
                        val remDel = _optimisticallyDeletedProductIds.value.filterTo(HashSet()) { it in remoteIds }
                        val remUps = _optimisticallyUpsertedProducts.value.filterKeys { it !in remoteIds }
                        _optimisticallyDeletedProductIds.value = remDel
                        _optimisticallyUpsertedProducts.value = remUps
                        baseProducts = if (remDel.isEmpty() && remUps.isEmpty() && remoteList == lastMergedProductsResult) {
                            lastMergedProductsResult
                        } else {
                            remoteList
                        }
                    } else {
                        baseProducts = remoteList
                    }
                    refreshDashboardStateImmediate(deferPatternsToBackground = true)
                }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            pendingWritesFlow.collect { hasPending ->
                synchronized(stateLock) {
                    if (baseHasPendingWrites != hasPending) {
                        baseHasPendingWrites = hasPending
                        val currentState = _dashboardState.value
                        if (currentState is UiState.Success && currentState.data.hasPendingOfflineWrites != hasPending) {
                            val updated = currentState.data.copy(hasPendingOfflineWrites = hasPending)
                            cachedDashboardByUser[currentUserId] = updated
                            _dashboardState.value = UiState.Success(updated)
                        }
                    }
                }
            }
        }
        val migratedPaidPlanDateIds = java.util.Collections.synchronizedSet(HashSet<String>())
        viewModelScope.launch(Dispatchers.IO) {
            paymentPlansFlow.collect { rawRemoteList ->
                val plansToMigrateInFirestore = mutableListOf<PaymentPlan>()
                val remoteList = rawRemoteList.map { plan ->
                    val isPaidRecord = plan.status == PaymentPlanStatus.PAID.name &&
                        (plan.paidAtMillis > 0L || plan.paidFromAccountId.isNotBlank() || plan.paidFromAccountName.isNotBlank())
                    if (isPaidRecord && plan.dueDateMillis > 0L) {
                        val normalizedDue = PaymentPlan.normalizeCalendarDateMillis(plan.dueDateMillis)
                        if (plan.paidAtMillis != normalizedDue && plan.paidAtMillis != plan.dueDateMillis) {
                            if (plan.id.isNotBlank() && migratedPaidPlanDateIds.add(plan.id)) {
                                plansToMigrateInFirestore.add(plan.copy(paidAtMillis = normalizedDue))
                            }
                            plan.copy(paidAtMillis = normalizedDue)
                        } else {
                            plan
                        }
                    } else {
                        plan
                    }
                }
                if (plansToMigrateInFirestore.isNotEmpty()) {
                    viewModelScope.launch(Dispatchers.IO) {
                        plansToMigrateInFirestore.forEach { migratedPlan ->
                            repository.markPaymentPlanAsPaid(
                                plan = migratedPlan,
                                paidAmount = maxOf(migratedPlan.paidAmount, migratedPlan.totalAmount),
                                paidFromAccountId = migratedPlan.paidFromAccountId.ifBlank { "acc_efectivo" },
                                paidFromAccountName = migratedPlan.paidFromAccountName.ifBlank { "Efectivo" },
                                paidAtMillis = migratedPlan.paidAtMillis
                            )
                        }
                    }
                }
                synchronized(stateLock) {
                    if (_activeBackgroundSyncCount.value == 0) {
                        val remoteIds = remoteList.mapTo(HashSet(remoteList.size)) { it.id }
                        val remDel = _optimisticallyDeletedPlanIds.value.filterTo(HashSet()) { it in remoteIds }
                        val remUps = _optimisticallyUpsertedPlans.value.filterKeys { it !in remoteIds }
                        _optimisticallyDeletedPlanIds.value = remDel
                        _optimisticallyUpsertedPlans.value = remUps
                        basePlans = if (remDel.isEmpty() && remUps.isEmpty() && remoteList == lastMergedPlansResult) {
                            lastMergedPlansResult
                        } else {
                            remoteList
                        }
                    } else {
                        basePlans = remoteList
                    }
                    refreshDashboardStateImmediate(deferPatternsToBackground = true)
                    hasLoadedPlansSnapshot = true
                }
                maybeAutoSyncSuautoStatement()
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            paymentContributionsFlow.collect { remoteList ->
                synchronized(stateLock) {
                    if (_activeBackgroundSyncCount.value == 0) {
                        val remoteIds = remoteList.mapTo(HashSet(remoteList.size)) { it.id }
                        val remDel = _optimisticallyDeletedContributionIds.value.filterTo(HashSet()) { it in remoteIds }
                        val remUps = _optimisticallyUpsertedContributions.value.filterKeys { it !in remoteIds }
                        _optimisticallyDeletedContributionIds.value = remDel
                        _optimisticallyUpsertedContributions.value = remUps
                        baseContributions = if (remDel.isEmpty() && remUps.isEmpty() && remoteList == lastMergedContribsResult) {
                            lastMergedContribsResult
                        } else {
                            remoteList
                        }
                    } else {
                        baseContributions = remoteList
                    }
                    refreshDashboardStateImmediate(deferPatternsToBackground = true)
                }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            financialAccountsFlow.collect { remoteList ->
                synchronized(stateLock) {
                    if (_activeBackgroundSyncCount.value == 0) {
                        val remoteIds = remoteList.mapTo(HashSet(remoteList.size)) { it.id }
                        val remDel = _optimisticallyDeletedAccountIds.value.filterTo(HashSet()) { it in remoteIds }
                        val remUps = _optimisticallyUpsertedAccounts.value.filterKeys { it !in remoteIds }
                        _optimisticallyDeletedAccountIds.value = remDel
                        _optimisticallyUpsertedAccounts.value = remUps
                        baseAccounts = if (remDel.isEmpty() && remUps.isEmpty() && remoteList == lastMergedAccountsResult) {
                            lastMergedAccountsResult
                        } else {
                            remoteList
                        }
                    } else {
                        baseAccounts = remoteList
                    }
                    refreshDashboardStateImmediate(deferPatternsToBackground = true)
                }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            accountTransfersFlow.collect { remoteList ->
                synchronized(stateLock) {
                    if (_activeBackgroundSyncCount.value == 0) {
                        val remoteIds = remoteList.mapTo(HashSet(remoteList.size)) { it.id }
                        val remDel = _optimisticallyDeletedTransferIds.value.filterTo(HashSet()) { it in remoteIds }
                        val remUps = _optimisticallyUpsertedTransfers.value.filterKeys { it !in remoteIds }
                        _optimisticallyDeletedTransferIds.value = remDel
                        _optimisticallyUpsertedTransfers.value = remUps
                        baseTransfers = if (remDel.isEmpty() && remUps.isEmpty() && remoteList == lastMergedTransfersResult) {
                            lastMergedTransfersResult
                        } else {
                            remoteList
                        }
                    } else {
                        baseTransfers = remoteList
                    }
                    refreshDashboardStateImmediate(deferPatternsToBackground = true)
                }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            productionPresetsFlow.collect { remoteList ->
                synchronized(stateLock) {
                    remoteProductionPresets = remoteList
                    if (remoteList.isEmpty() && optimisticUpsertedPresets.isEmpty()) {
                        // Seed default presets into Firestore on first load so user has immediate data
                        val defaults = ProductionPreset.defaultPresets(currentUserId)
                        defaults.forEach { preset ->
                            optimisticUpsertedPresets = optimisticUpsertedPresets + (preset.id to preset)
                        }
                        recomputeProductionPresets()
                        launchSyncTask {
                            defaults.forEach { preset ->
                                repository.saveProductionPreset(preset)
                            }
                        }
                    } else {
                        recomputeProductionPresets()
                    }
                }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            employeesFlow.collect { remoteList ->
                synchronized(stateLock) {
                    remoteEmployees = remoteList
                    recomputeEmployees()
                }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            payrollRecordsFlow.collect { remoteList ->
                synchronized(stateLock) {
                    remotePayrollRecords = remoteList
                    recomputePayrollRecords()
                }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            vehiclesFlow.collect { remoteList ->
                var seededVehicle: VehicleRecord? = null
                val vehiclesNeedingPhoto = mutableListOf<VehicleRecord>()
                synchronized(stateLock) {
                    remoteVehicles = remoteList
                    if (remoteList.isEmpty() && !hasSeededDefaultVehicle && optimisticDeletedVehicleIds.isEmpty()) {
                        hasSeededDefaultVehicle = true
                        val aveo = VehicleRecord.defaultAveo2025(currentUserId)
                        optimisticUpsertedVehicles = optimisticUpsertedVehicles + (aveo.id to aveo)
                        seededVehicle = aveo
                    }
                    recomputeVehicles()
                    _vehicles.value.filter { it.imageUrl.isBlank() }.forEach { vehiclesNeedingPhoto.add(it) }
                }
                seededVehicle?.let { aveo ->
                    launchSyncTask {
                        val fetchedUrl = VehicleImageFetcher.fetchHdVehicleImageUrl(aveo.make, aveo.model, aveo.year).orEmpty()
                        val finalAveo = if (fetchedUrl.isNotBlank()) aveo.copy(imageUrl = fetchedUrl) else aveo
                        synchronized(stateLock) {
                            optimisticUpsertedVehicles = optimisticUpsertedVehicles + (finalAveo.id to finalAveo)
                            recomputeVehicles()
                        }
                        repository.saveVehicle(finalAveo)
                    }
                }
                vehiclesNeedingPhoto.forEach { v ->
                    if (seededVehicle?.id != v.id) {
                        resolveVehiclePhotoAsync(v, forceRefresh = false)
                    }
                }
                hasLoadedVehiclesSnapshot = true
                maybeAutoSyncSuautoStatement()
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            aguinaldoContributionsFlow.collect { remoteList ->
                synchronized(stateLock) {
                    remoteAguinaldoContributions = remoteList
                    recomputeAguinaldoContributions()
                }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            paymentNonWorkingDaysFlow.collect { remoteList ->
                synchronized(stateLock) {
                    baseNonWorkingDays = remoteList
                    refreshDashboardStateImmediate(deferPatternsToBackground = true)
                }
            }
        }
    }

    /**
     * Toggles a single calendar date ("yyyy-MM-dd") as a non-working day ("día inhábil sin ingresos")
     * with instantaneous optimistic recalculation and background Firestore sync.
     */
    fun togglePaymentNonWorkingDay(dateKey: String, note: String = "") {
        val cleanKey = dateKey.trim()
        if (!PaymentNonWorkingDay.isValidDateKey(cleanKey)) return
        val noonMillis = PaymentPlan.parseDateKeyToLocalNoonMillis(cleanKey) ?: return
        val cal = Calendar.getInstance().apply { timeInMillis = noonMillis }
        if (cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY) {
            postBanner("Los domingos ya están excluidos automáticamente")
            return
        }

        val currentKeys = (dashboardState.value as? UiState.Success)?.data?.nonWorkingDateKeys.orEmpty()
        val isCurrentlyMarked = cleanKey in currentKeys

        if (isCurrentlyMarked) {
            synchronized(stateLock) {
                _optimisticallyUpsertedNonWorkingDays.value = _optimisticallyUpsertedNonWorkingDays.value - cleanKey
                _optimisticallyDeletedNonWorkingKeys.value = _optimisticallyDeletedNonWorkingKeys.value + cleanKey
                refreshDashboardStateImmediate(deferPatternsToBackground = true)
            }
            launchSyncTask {
                val result = repository.deletePaymentNonWorkingDay(cleanKey)
                synchronized(stateLock) {
                    _optimisticallyDeletedNonWorkingKeys.value = _optimisticallyDeletedNonWorkingKeys.value - cleanKey
                    if (result.isSuccess) {
                        baseNonWorkingDays = baseNonWorkingDays.filterNot { (it.dateKey.ifBlank { it.id }) == cleanKey }
                    }
                    refreshDashboardStateImmediate(deferPatternsToBackground = true)
                }
                result.onFailure {
                    postBanner("No se pudo actualizar el calendario. Verifica tu conexión.")
                }
            }
        } else {
            val newItem = PaymentNonWorkingDay(
                id = cleanKey,
                userId = currentUserId,
                dateKey = cleanKey,
                dateMillis = noonMillis,
                note = note.trim().take(120)
            )
            synchronized(stateLock) {
                _optimisticallyDeletedNonWorkingKeys.value = _optimisticallyDeletedNonWorkingKeys.value - cleanKey
                _optimisticallyUpsertedNonWorkingDays.value = _optimisticallyUpsertedNonWorkingDays.value + (cleanKey to newItem)
                refreshDashboardStateImmediate(deferPatternsToBackground = true)
            }
            launchSyncTask {
                val result = repository.savePaymentNonWorkingDay(newItem)
                synchronized(stateLock) {
                    _optimisticallyUpsertedNonWorkingDays.value = _optimisticallyUpsertedNonWorkingDays.value - cleanKey
                    if (result.isSuccess) {
                        baseNonWorkingDays = baseNonWorkingDays
                            .filterNot { (it.dateKey.ifBlank { it.id }) == cleanKey } + newItem
                    }
                    refreshDashboardStateImmediate(deferPatternsToBackground = true)
                }
                result.onFailure {
                    postBanner("No se pudo guardar el día inhábil. Verifica tu conexión.")
                }
            }
        }
    }

    /**
     * Clears a batch of non-working days (e.g. clearing this week's or all upcoming non-working days).
     */
    fun clearPaymentNonWorkingDays(dateKeysToRemove: Set<String>) {
        val validKeys = dateKeysToRemove
            .map { it.trim() }
            .filter { PaymentNonWorkingDay.isValidDateKey(it) }
            .toSet()
        if (validKeys.isEmpty()) return

        synchronized(stateLock) {
            _optimisticallyUpsertedNonWorkingDays.value = _optimisticallyUpsertedNonWorkingDays.value - validKeys
            _optimisticallyDeletedNonWorkingKeys.value = _optimisticallyDeletedNonWorkingKeys.value + validKeys
            refreshDashboardStateImmediate(deferPatternsToBackground = true)
        }
        launchSyncTask {
            val succeeded = mutableSetOf<String>()
            for (key in validKeys) {
                val res = repository.deletePaymentNonWorkingDay(key)
                if (res.isSuccess) succeeded.add(key)
            }
            synchronized(stateLock) {
                _optimisticallyDeletedNonWorkingKeys.value = _optimisticallyDeletedNonWorkingKeys.value - validKeys
                if (succeeded.isNotEmpty()) {
                    baseNonWorkingDays = baseNonWorkingDays.filterNot { (it.dateKey.ifBlank { it.id }) in succeeded }
                }
                refreshDashboardStateImmediate(deferPatternsToBackground = true)
            }
            if (succeeded.size < validKeys.size) {
                postBanner("Algunos días no se pudieron actualizar. Verifica tu conexión.")
            } else {
                postBanner("Calendario actualizado • Cálculo diario recalculado")
            }
        }
    }

    private fun resolveVehiclePhotoAsync(vehicle: VehicleRecord, forceRefresh: Boolean) {
        if (vehicle.id.isBlank()) return
        if (!imageLookupInFlightVehicleIds.add(vehicle.id)) return
        launchSyncTask {
            try {
                val url = VehicleImageFetcher.fetchHdVehicleImageUrl(
                    make = vehicle.make,
                    model = vehicle.model,
                    year = vehicle.year,
                    forceRefresh = forceRefresh
                )
                if (!url.isNullOrBlank() && url != vehicle.imageUrl) {
                    val updated = vehicle.copy(imageUrl = url)
                    synchronized(stateLock) {
                        if (vehicle.id !in optimisticDeletedVehicleIds) {
                            optimisticUpsertedVehicles = optimisticUpsertedVehicles + (updated.id to updated)
                            recomputeVehicles()
                        }
                    }
                    repository.saveVehicle(updated)
                }
            } finally {
                imageLookupInFlightVehicleIds.remove(vehicle.id)
            }
        }
    }

    fun saveVehicle(vehicle: VehicleRecord, autoFetchImage: Boolean = true) {
        val id = vehicle.id.ifBlank { "veh_${UUID.randomUUID()}" }
        val isFirst = _vehicles.value.isEmpty()
        val normalized = vehicle.copy(
            id = id,
            userId = currentUserId,
            isPrimary = vehicle.isPrimary || isFirst
        ).normalized()
        synchronized(stateLock) {
            optimisticDeletedVehicleIds = optimisticDeletedVehicleIds - normalized.id
            optimisticUpsertedVehicles = optimisticUpsertedVehicles + (normalized.id to normalized)
            recomputeVehicles()
        }
        postBanner("Vehículo guardado: ${normalized.displayTitle}")
        launchSyncTask {
            val resolvedUrl = if (autoFetchImage && normalized.imageUrl.isBlank()) {
                VehicleImageFetcher.fetchHdVehicleImageUrl(normalized.make, normalized.model, normalized.year).orEmpty()
            } else {
                normalized.imageUrl
            }
            val toPersist = if (resolvedUrl.isNotBlank() && resolvedUrl != normalized.imageUrl) {
                normalized.copy(imageUrl = resolvedUrl)
            } else {
                normalized
            }
            if (toPersist.imageUrl != normalized.imageUrl) {
                synchronized(stateLock) {
                    optimisticUpsertedVehicles = optimisticUpsertedVehicles + (toPersist.id to toPersist)
                    recomputeVehicles()
                }
            }
            val result = repository.saveVehicle(toPersist)
            if (result.isSuccess) {
                synchronized(stateLock) {
                    optimisticUpsertedVehicles = optimisticUpsertedVehicles - toPersist.id
                    recomputeVehicles()
                }
            } else {
                Log.w(TAG, "Error saving vehicle", result.exceptionOrNull())
            }
        }
    }

    fun refreshVehiclePhoto(vehicle: VehicleRecord) {
        postBanner("Buscando foto HD de ${vehicle.shortTitle}...")
        resolveVehiclePhotoAsync(vehicle, forceRefresh = true)
    }

    private fun maybeAutoSyncSuautoStatement() {
        if (!hasLoadedPlansSnapshot || !hasLoadedVehiclesSnapshot) return
        synchronized(stateLock) {
            if (hasAttemptedAutoSuautoSync) return
            hasAttemptedAutoSuautoSync = true
        }
        syncSuautoStatementPastInstallments(silent = true)
    }

    /**
     * Backfills missing historical paid SUAUTO monthly installments (01..14) from the official
     * statement into the user's Pagos section using the exact same series format (name, groupId,
     * displayLabel, monthly frequency, single consolidated monthly amount) as existing SUAUTO plans,
     * marks them as PAID (without deducting from live cash accounts), and links the vehicle to the series.
     */
    fun syncSuautoStatementPastInstallments(silent: Boolean = false) {
        val currentVehicles = _vehicles.value
        val aveoVehicle = currentVehicles.firstOrNull { SuautoStatementCatalog.isSuautoAveoVehicle(it) }
            ?: return

        val existingPlansSnapshot = synchronized(stateLock) {
            val deletedIds = _optimisticallyDeletedPlanIds.value
            val upserted = _optimisticallyUpsertedPlans.value
            val merged = LinkedHashMap<String, PaymentPlan>(basePlans.size + upserted.size)
            basePlans.forEach { p -> if (p.id !in deletedIds) merged[p.id] = p }
            upserted.forEach { (id, p) -> if (id !in deletedIds) merged[id] = p }
            merged.values.toList()
        }

        val directMatches = existingPlansSnapshot.filter { VehicleRecord.matchesPaymentPlan(aveoVehicle, it) }
        val existingSuautoPlans = if (directMatches.isNotEmpty()) {
            directMatches
        } else {
            existingPlansSnapshot.filter { p ->
                val norm = normalizePatternText("${p.name} ${p.displayLabel}")
                norm.contains("suauto") || norm.contains("aveo") || norm.contains("chevrolet")
            }
        }

        // Mirror the exact series name, groupId, and totalInstallments already used in Pagos
        val dominantGroupCluster = existingSuautoPlans
            .filter { it.groupId.isNotBlank() }
            .groupBy { it.groupId }
            .maxByOrNull { (_, groupPlans) ->
                val recurringWeight = if (groupPlans.any { it.isRecurring }) 100 else 0
                recurringWeight + groupPlans.size
            }?.value.orEmpty()

        val templatePlan = dominantGroupCluster.firstOrNull { it.isRecurring }
            ?: dominantGroupCluster.firstOrNull()
            ?: existingSuautoPlans.firstOrNull()

        val seriesName = templatePlan?.name?.trim()?.ifBlank { "SUAUTO" } ?: "SUAUTO"
        val seriesGroupId = templatePlan?.groupId?.trim()?.ifBlank {
            SuautoStatementCatalog.DEFAULT_SERIES_GROUP_ID
        } ?: SuautoStatementCatalog.DEFAULT_SERIES_GROUP_ID

        val seriesTotalInstallments = maxOf(
            templatePlan?.totalInstallments?.toInt() ?: 0,
            SuautoStatementCatalog.STANDARD_TOTAL_INSTALLMENTS
        )

        val plansToCreate = mutableListOf<PaymentPlan>()
        val existingPlansToMarkPaid = mutableListOf<Pair<PaymentPlan, Long>>()

        SuautoStatementCatalog.paidMonthlyInstallments.forEach { entry ->
            val matchedExisting = existingSuautoPlans.firstOrNull {
                SuautoStatementCatalog.planMatchesEntry(it, entry)
            }
            if (matchedExisting == null) {
                plansToCreate.add(
                    PaymentPlan(
                        id = entry.deterministicPlanId,
                        userId = currentUserId,
                        name = seriesName,
                        displayLabel = PaymentPlan.formatInstallmentLabel(
                            seriesName,
                            entry.installmentNumber,
                            seriesTotalInstallments
                        ),
                        groupId = seriesGroupId,
                        startDateMillis = entry.cycleStartDateMillis,
                        dueDateMillis = entry.dueDateMillis,
                        isRecurring = true,
                        frequency = PaymentPlanFrequency.MONTHLY.name,
                        installmentNumber = entry.installmentNumber.toLong(),
                        totalInstallments = seriesTotalInstallments.toLong(),
                        totalAmount = entry.consolidatedMonthlyTotal,
                        paidAmount = entry.consolidatedMonthlyTotal,
                        status = PaymentPlanStatus.PAID.name,
                        paidFromAccountId = PaymentContribution.DIRECT_PAID_ACCOUNT_ID,
                        paidFromAccountName = PaymentContribution.DIRECT_PAID_ACCOUNT_NAME,
                        paidAtMillis = entry.paidDateMillis
                    )
                )
            } else if (!matchedExisting.status.equals(PaymentPlanStatus.PAID.name, ignoreCase = true)) {
                existingPlansToMarkPaid.add(matchedExisting to entry.paidDateMillis)
            }
        }

        // Link vehicle directly to the SUAUTO series groupId so all past + future plans match
        val needsVehicleLinkUpdate = aveoVehicle.linkedPlanGroupId != seriesGroupId ||
            aveoVehicle.financingName.isBlank() ||
            aveoVehicle.linkedPlanKeyword.isBlank()

        if (needsVehicleLinkUpdate) {
            val linkedVehicle = aveoVehicle.copy(
                financingName = aveoVehicle.financingName.ifBlank { "SUAUTO" },
                linkedPlanKeyword = aveoVehicle.linkedPlanKeyword.ifBlank { seriesName.lowercase() },
                linkedPlanGroupId = seriesGroupId
            ).normalized()
            synchronized(stateLock) {
                optimisticUpsertedVehicles = optimisticUpsertedVehicles + (linkedVehicle.id to linkedVehicle)
                recomputeVehicles()
            }
            launchSyncTask {
                val res = repository.saveVehicle(linkedVehicle)
                if (res.isSuccess) {
                    synchronized(stateLock) {
                        optimisticUpsertedVehicles = optimisticUpsertedVehicles - linkedVehicle.id
                        recomputeVehicles()
                    }
                }
            }
        }

        if (plansToCreate.isEmpty() && existingPlansToMarkPaid.isEmpty()) {
            if (!silent) {
                postBanner("Mensualidades SUAUTO ya están sincronizadas")
            }
            return
        }

        val optimisticMap = LinkedHashMap<String, PaymentPlan>()
        plansToCreate.forEach { optimisticMap[it.id] = it }
        existingPlansToMarkPaid.forEach { (plan, paidMs) ->
            optimisticMap[plan.id] = plan.copy(
                paidAmount = maxOf(plan.paidAmount, plan.totalAmount),
                status = PaymentPlanStatus.PAID.name,
                paidFromAccountId = PaymentContribution.DIRECT_PAID_ACCOUNT_ID,
                paidFromAccountName = PaymentContribution.DIRECT_PAID_ACCOUNT_NAME,
                paidAtMillis = paidMs
            )
        }
        _optimisticallyUpsertedPlans.update { it + optimisticMap }
        refreshDashboardStateImmediate()

        if (!silent) {
            val totalSynced = plansToCreate.size + existingPlansToMarkPaid.size
            postBanner("$totalSynced mensualidades SUAUTO sincronizadas en Pagos")
        }

        launchSyncTask {
            var allOk = true
            if (plansToCreate.isNotEmpty()) {
                val createRes = repository.createPaymentPlansBatch(plansToCreate)
                if (createRes.isFailure) {
                    allOk = false
                    Log.w(TAG, "Error backfilling SUAUTO paid plans", createRes.exceptionOrNull())
                }
            }
            existingPlansToMarkPaid.forEach { (plan, paidMs) ->
                val markRes = repository.markPaymentPlanAsPaid(
                    plan = plan,
                    paidAmount = maxOf(plan.paidAmount, plan.totalAmount),
                    paidFromAccountId = PaymentContribution.DIRECT_PAID_ACCOUNT_ID,
                    paidFromAccountName = PaymentContribution.DIRECT_PAID_ACCOUNT_NAME,
                    paidAtMillis = paidMs
                )
                if (markRes.isFailure) {
                    allOk = false
                    Log.w(TAG, "Error marking past SUAUTO plan paid: ${plan.id}", markRes.exceptionOrNull())
                }
            }
            if (allOk) {
                commitAndReleaseTempPlans(upserted = optimisticMap)
            } else {
                _optimisticallyUpsertedPlans.update { it - optimisticMap.keys }
                refreshDashboardStateImmediate()
            }
        }
    }

    fun deleteVehicle(vehicleId: String) {
        if (vehicleId.isBlank()) return
        synchronized(stateLock) {
            optimisticUpsertedVehicles = optimisticUpsertedVehicles - vehicleId
            optimisticDeletedVehicleIds = optimisticDeletedVehicleIds + vehicleId
            recomputeVehicles()
        }
        postBanner("Vehículo eliminado")
        launchSyncTask {
            val result = repository.deleteVehicle(vehicleId)
            if (result.isSuccess) {
                synchronized(stateLock) {
                    optimisticDeletedVehicleIds = optimisticDeletedVehicleIds - vehicleId
                    recomputeVehicles()
                }
            } else {
                synchronized(stateLock) {
                    optimisticDeletedVehicleIds = optimisticDeletedVehicleIds - vehicleId
                    recomputeVehicles()
                }
                postBanner("No se pudo eliminar el vehículo")
            }
        }
    }

    fun addAguinaldoContribution(
        employee: EmployeeRecord,
        year: Int,
        weekOfYear: Int,
        amount: Double,
        percentageApplied: Double,
        note: String = ""
    ) {
        if (amount <= 0.0) return
        val id = "agui_${UUID.randomUUID()}"
        val weeklySalary = AguinaldoContribution.resolveEmployeeWeeklySalary(employee)
        val record = AguinaldoContribution(
            id = id,
            userId = currentUserId,
            employeeId = employee.id,
            employeeName = employee.name,
            year = year,
            weekOfYear = weekOfYear.coerceIn(1, 54),
            weeklySalarySnapshot = weeklySalary,
            percentageApplied = percentageApplied,
            amount = amount,
            dateMillis = System.currentTimeMillis(),
            note = note.trim().ifBlank { "Semana $weekOfYear • ${percentageApplied.toInt()}%" }
        ).normalized()
        synchronized(stateLock) {
            optimisticDeletedAguinaldoIds = optimisticDeletedAguinaldoIds - id
            optimisticUpsertedAguinaldos = optimisticUpsertedAguinaldos + (id to record)
            recomputeAguinaldoContributions()
        }
        postBanner("Aporte de aguinaldo registrado para ${employee.name}")
        launchSyncTask {
            val result = repository.saveAguinaldoContribution(record)
            if (result.isSuccess) {
                synchronized(stateLock) {
                    optimisticUpsertedAguinaldos = optimisticUpsertedAguinaldos - id
                    recomputeAguinaldoContributions()
                }
            } else {
                synchronized(stateLock) {
                    optimisticUpsertedAguinaldos = optimisticUpsertedAguinaldos - id
                    recomputeAguinaldoContributions()
                }
                postBanner("Error al guardar aporte de aguinaldo")
            }
        }
    }

    fun addBatchAguinaldoContributions(
        employeesList: List<EmployeeRecord>,
        year: Int,
        weekOfYear: Int,
        percentageApplied: Double
    ) {
        val eligible = employeesList.filter { it.isActive }.mapNotNull { emp ->
            val weekly = AguinaldoContribution.resolveEmployeeWeeklySalary(emp)
            val amt = AguinaldoContribution.computeWeeklyContribution(weekly, percentageApplied)
            if (amt > 0.0) Triple(emp, weekly, amt) else null
        }
        if (eligible.isEmpty()) {
            postBanner("No hay empleados activos con salario configurado")
            return
        }
        val nowMs = System.currentTimeMillis()
        val createdRecords = eligible.map { (emp, weekly, amt) ->
            val id = "agui_${UUID.randomUUID()}"
            AguinaldoContribution(
                id = id,
                userId = currentUserId,
                employeeId = emp.id,
                employeeName = emp.name,
                year = year,
                weekOfYear = weekOfYear.coerceIn(1, 54),
                weeklySalarySnapshot = weekly,
                percentageApplied = percentageApplied,
                amount = amt,
                dateMillis = nowMs,
                note = "Aporte grupal Sem $weekOfYear (${percentageApplied}%)"
            ).normalized()
        }
        synchronized(stateLock) {
            createdRecords.forEach { rec ->
                optimisticDeletedAguinaldoIds = optimisticDeletedAguinaldoIds - rec.id
                optimisticUpsertedAguinaldos = optimisticUpsertedAguinaldos + (rec.id to rec)
            }
            recomputeAguinaldoContributions()
        }
        postBanner("Aporte de aguinaldo aplicado a ${createdRecords.size} empleados")
        launchSyncTask {
            createdRecords.forEach { rec ->
                val result = repository.saveAguinaldoContribution(rec)
                if (result.isSuccess) {
                    synchronized(stateLock) {
                        optimisticUpsertedAguinaldos = optimisticUpsertedAguinaldos - rec.id
                        recomputeAguinaldoContributions()
                    }
                }
            }
        }
    }

    fun deleteAguinaldoContribution(contributionId: String) {
        if (contributionId.isBlank()) return
        synchronized(stateLock) {
            optimisticUpsertedAguinaldos = optimisticUpsertedAguinaldos - contributionId
            optimisticDeletedAguinaldoIds = optimisticDeletedAguinaldoIds + contributionId
            recomputeAguinaldoContributions()
        }
        postBanner("Aporte de aguinaldo eliminado")
        launchSyncTask {
            val result = repository.deleteAguinaldoContribution(contributionId)
            synchronized(stateLock) {
                optimisticDeletedAguinaldoIds = optimisticDeletedAguinaldoIds - contributionId
                recomputeAguinaldoContributions()
            }
            if (result.isFailure) {
                postBanner("No se pudo eliminar el aporte")
            }
        }
    }

    // --- PRODUCTION PRESET, EMPLOYEE, AND PAYROLL OPERATIONS ---

    fun saveProductionPreset(preset: ProductionPreset) {
        val id = preset.id.ifBlank { UUID.randomUUID().toString() }
        val normalized = preset.copy(
            id = id,
            userId = currentUserId,
            pointOfSale = preset.pointOfSale.trim().uppercase(),
            presentation = preset.presentation.trim()
        ).normalized()
        synchronized(stateLock) {
            optimisticDeletedPresetIds = optimisticDeletedPresetIds - normalized.id
            optimisticUpsertedPresets = optimisticUpsertedPresets + (normalized.id to normalized)
            recomputeProductionPresets()
        }
        if (!ProductionPreset.isBoardConfigPreset(normalized)) {
            postBanner("Base de producción guardada: ${normalized.pointOfSale} (${normalized.presentation})")
        }
        launchSyncTask {
            val result = repository.saveProductionPreset(normalized)
            result.exceptionOrNull()?.let { e ->
                Log.w(TAG, "Error saving production preset", e)
            }
        }
    }

    fun deleteProductionPreset(presetId: String) {
        if (presetId.isBlank()) return
        synchronized(stateLock) {
            optimisticDeletedPresetIds = optimisticDeletedPresetIds + presetId
            optimisticUpsertedPresets = optimisticUpsertedPresets - presetId
            recomputeProductionPresets()
        }
        postBanner("Presentación eliminada de la base de datos")
        launchSyncTask {
            repository.deleteProductionPreset(presetId)
        }
    }

    fun saveEmployee(employee: EmployeeRecord) {
        val id = employee.id.ifBlank { UUID.randomUUID().toString() }
        val nowMillis = System.currentTimeMillis()
        val (nowY, nowW) = LedgerTransaction.computeYearAndWeek(nowMillis)
        val existingEmployee = _employees.value.find { it.id == id }
        val hasCurrentWeekActivity = _payrollRecords.value.any { rec ->
            val (rY, rW) = if (rec.year in 2001L..2100L && rec.weekOfYear in 1L..53L) {
                rec.year to rec.weekOfYear
            } else {
                LedgerTransaction.computeYearAndWeek(
                    rec.paidAtMillis.takeIf { it > 0L } ?: rec.periodEndMillis
                )
            }
            rY == nowY && rW == nowW &&
                (rec.employeeId == id || rec.employeeName.equals(employee.name.trim(), ignoreCase = true))
        } || employee.getAdvancesForWeek(nowY, nowW).isNotEmpty() ||
            employee.getAttendanceForWeek(nowY, nowW).values.any { it == AttendanceDayState.PRESENT.name }

        val withTrackedPeriods = when {
            existingEmployee == null -> {
                if (employee.hasActivePeriodHistory) {
                    employee
                } else {
                    val startMillis = employee.hireDateMillis.takeIf { it > 0L } ?: nowMillis
                    val (sY, sW) = LedgerTransaction.computeYearAndWeek(startMillis)
                    val initialPeriods = if (employee.isActive) {
                        listOf(
                            com.example.data.model.EmployeeActivePeriod(
                                startWeekCode = EmployeeRecord.toWeekCode(sY, sW),
                                endWeekCode = null
                            )
                        )
                    } else {
                        emptyList()
                    }
                    employee.copy(
                        activePeriods = initialPeriods,
                        hasActivePeriodHistory = true
                    )
                }
            }
            existingEmployee.isActive != employee.isActive -> {
                val baseForTransition = employee.copy(
                    isActive = existingEmployee.isActive,
                    activePeriods = existingEmployee.activePeriods,
                    hasActivePeriodHistory = existingEmployee.hasActivePeriodHistory,
                    attendanceJson = existingEmployee.attendanceJson
                )
                baseForTransition.withActiveStatusTransition(
                    newActive = employee.isActive,
                    referenceMillis = nowMillis,
                    hasActivityInReferenceWeek = hasCurrentWeekActivity
                ).copy(
                    attendance = employee.attendance,
                    weeklyAttendance = employee.weeklyAttendance,
                    advances = employee.advances
                )
            }
            else -> {
                if (!employee.hasActivePeriodHistory && existingEmployee.hasActivePeriodHistory) {
                    employee.copy(
                        activePeriods = existingEmployee.activePeriods,
                        hasActivePeriodHistory = true
                    )
                } else {
                    employee
                }
            }
        }

        val normalized = withTrackedPeriods.copy(
            id = id,
            userId = currentUserId,
            name = withTrackedPeriods.name.trim(),
            role = withTrackedPeriods.role.trim().ifBlank { "Operativo" }
        ).normalized()
        synchronized(stateLock) {
            optimisticDeletedEmployeeIds = optimisticDeletedEmployeeIds - id
            optimisticUpsertedEmployees = optimisticUpsertedEmployees + (id to normalized)
            val existingIdx = remoteEmployees.indexOfFirst { it.id == id }
            remoteEmployees = if (existingIdx >= 0) {
                remoteEmployees.toMutableList().apply { set(existingIdx, normalized) }
            } else {
                remoteEmployees + normalized
            }
            recomputeEmployees()
        }
        postBanner(
            if (normalized.isActive) {
                "Empleado guardado: ${normalized.name} (Activo)"
            } else {
                "Empleado actualizado: ${normalized.name} (Inactivo)"
            }
        )
        launchSyncTask {
            val result = repository.saveEmployee(normalized)
            result.exceptionOrNull()?.let { e ->
                Log.w(TAG, "Error saving employee", e)
            }
        }
        syncExistingAutoPayrollPlansForCurrentAndModifiedWeeks(
            defaultYear = nowY,
            defaultWeek = nowW,
            modifiedWeekKeys = normalized.weeklyAttendance.keys +
                normalized.advances.map { "${it.year}_${it.weekOfYear}" }
        )
    }

    fun deleteEmployee(employeeId: String) {
        if (employeeId.isBlank()) return
        synchronized(stateLock) {
            optimisticDeletedEmployeeIds = optimisticDeletedEmployeeIds + employeeId
            optimisticUpsertedEmployees = optimisticUpsertedEmployees - employeeId
            remoteEmployees = remoteEmployees.filterNot { it.id == employeeId }
            recomputeEmployees()
        }
        postBanner("Empleado eliminado")
        launchSyncTask {
            repository.deleteEmployee(employeeId)
        }
        val (nowY, nowW) = LedgerTransaction.computeYearAndWeek(System.currentTimeMillis())
        syncExistingAutoPayrollPlansForCurrentAndModifiedWeeks(nowY, nowW)
    }

    private fun resolveOrBuildWeeklyPayrollPlanLocked(
        year: Long,
        weekOfYear: Long,
        preferredPlanId: String = "",
        minTotalFallback: Double = 1.0
    ): Triple<PaymentPlan, Boolean, Double> {
        val mergedPlans = mergeOptimisticList(
            basePlans,
            _optimisticallyDeletedPlanIds.value,
            _optimisticallyUpsertedPlans.value,
            { it.id },
            PLAN_COMPARATOR
        )
        val mergedContribs = mergeOptimisticList(
            baseContributions,
            _optimisticallyDeletedContributionIds.value,
            _optimisticallyUpsertedContributions.value,
            { it.id },
            CONTRIBUTION_COMPARATOR
        )
        val autoId = PaymentPlan.autoPayrollPlanId(year, weekOfYear)
        val existingPlan = mergedPlans.find {
            preferredPlanId.isNotBlank() && it.id == preferredPlanId
        } ?: mergedPlans.find {
            it.id == autoId
        } ?: mergedPlans.find { p ->
            PaymentPlan.isDirectPayPlanName("${p.name} ${p.displayLabel}") &&
                LedgerTransaction.computeYearAndWeek(p.dueDateMillis) == (year to weekOfYear)
        }
        if (existingPlan != null) {
            val contribSum = mergedContribs
                .filter { it.planId == existingPlan.id }
                .sumOf { it.amount }
            return Triple(existingPlan, false, maxOf(contribSum, existingPlan.paidAmount))
        }

        AppOperationalPreferences.clearAutoPayrollPlanDismissed(autoId)
        val nowMillis = System.currentTimeMillis()
        val (nowY, nowW) = LedgerTransaction.computeYearAndWeek(nowMillis)
        val isCurr = (year == nowY && weekOfYear == nowW)
        val weekReceipts = _payrollRecords.value.filter { rec ->
            val (rY, rW) = if (rec.year in 2001L..2100L && rec.weekOfYear in 1L..53L) {
                rec.year to rec.weekOfYear
            } else {
                LedgerTransaction.computeYearAndWeek(
                    rec.paidAtMillis.takeIf { it > 0L } ?: rec.periodEndMillis
                )
            }
            rY == year && rW == weekOfYear
        }
        val activeEmployees = EmployeeRecord.employeesActiveInWeek(
            employees = _employees.value,
            year = year,
            weekOfYear = weekOfYear,
            weekReceipts = weekReceipts
        )
        val computedTarget = computeWeeklyPayrollTargetAmount(
            year = year,
            weekOfYear = weekOfYear,
            activeEmployees = activeEmployees,
            weekReceipts = weekReceipts,
            isCurrentWeek = isCurr,
            weekContributions = mergedContribs.filter { it.planId == autoId }
        )
        val desiredLabel = PaymentPlan.formatAutoPayrollPlanName(year, weekOfYear, nowMillis)
        val (monNoon, satNoon) = PaymentPlan.computeWeekMondayToSaturdayNoonMillis(year, weekOfYear)
        val newPlan = PaymentPlan(
            id = autoId,
            userId = currentUserId,
            name = desiredLabel,
            displayLabel = desiredLabel,
            groupId = "grp_auto_nomina_${year}_${weekOfYear}",
            startDateMillis = monNoon,
            dueDateMillis = satNoon,
            isRecurring = false,
            frequency = PaymentPlanFrequency.NONE.name,
            installmentNumber = 1L,
            totalInstallments = 1L,
            totalAmount = maxOf(computedTarget, minTotalFallback, 1.0),
            paidAmount = 0.0,
            status = PaymentPlanStatus.ACTIVE.name
        )
        _optimisticallyDeletedPlanIds.update { it - autoId }
        _optimisticallyUpsertedPlans.update { it + (autoId to newPlan) }
        return Triple(newPlan, true, 0.0)
    }

    fun recordPayrollMovement(
        year: Long,
        weekOfYear: Long,
        amount: Double,
        dateMillis: Long,
        concept: String,
        movementType: PaymentContribution.PayrollMovementType = PaymentContribution.PayrollMovementType.ABONO,
        employee: EmployeeRecord? = null,
        status: ContributionStatus = ContributionStatus.PAGADO,
        preferredPlanId: String = "",
        logAsExpense: Boolean = (status == ContributionStatus.PAGADO),
        accountId: String? = null,
        accountName: String? = null
    ) {
        if (amount <= 0.0) return
        val (resolvedYear, resolvedWeek) = if (year in 2001L..2100L && weekOfYear in 1L..53L) {
            year to weekOfYear
        } else {
            LedgerTransaction.computeYearAndWeek(dateMillis)
        }
        val effectiveStatus = if (movementType == PaymentContribution.PayrollMovementType.ADELANTO) {
            ContributionStatus.PAGADO
        } else {
            status
        }
        val contribId = UUID.randomUUID().toString()
        val cleanConcept = PaymentContribution.cleanStatusMarkers(concept).ifBlank {
            when (movementType) {
                PaymentContribution.PayrollMovementType.ADELANTO ->
                    if (employee != null) "Adelanto: ${employee.name}" else "Adelanto de nómina Sem $resolvedWeek"
                PaymentContribution.PayrollMovementType.LIQUIDACION ->
                    if (employee != null) "Liquidación: ${employee.name}" else "Liquidación nómina Sem $resolvedWeek"
                PaymentContribution.PayrollMovementType.ABONO ->
                    if (employee != null) {
                        if (effectiveStatus == ContributionStatus.EN_CAJA) {
                            "Apartado nómina: ${employee.name}"
                        } else {
                            "Pago nómina: ${employee.name}"
                        }
                    } else {
                        "Pago de nómina Sem $resolvedWeek"
                    }
            }
        }
        val encodedNote = PaymentContribution.buildPayrollNote(
            humanNote = cleanConcept,
            status = effectiveStatus,
            employeeId = employee?.id,
            movementType = movementType
        )

        var resolvedPlanForSync: PaymentPlan? = null
        var createdNewPlan = false
        var optContribForSync: PaymentContribution? = null
        var updatedPlanForSync: PaymentPlan? = null
        var newTotalPaidForSync = 0.0
        var updatedEmployeeForSync: EmployeeRecord? = null
        var expenseTxForSync: LedgerTransaction? = null
        var resolvedFolderSlotForBanner = ""
        var folderSlotToPersist: String? = null

        synchronized(stateLock) {
            val (basePlan, wasCreated, existingPaidSum) = resolveOrBuildWeeklyPayrollPlanLocked(
                year = resolvedYear,
                weekOfYear = resolvedWeek,
                preferredPlanId = preferredPlanId,
                minTotalFallback = amount
            )
            resolvedPlanForSync = basePlan
            createdNewPlan = wasCreated

            val currentData = (_dashboardState.value as? UiState.Success)?.data
                ?: cachedDashboardByUser[currentUserId]
            val existingPlanUi = currentData?.let {
                (it.paymentPlans + it.completedPaymentPlans).find { p -> p.plan.id == basePlan.id }
            }
            val (resolvedAccountId, resolvedAccountName) = if (effectiveStatus == ContributionStatus.PAGADO) {
                PaymentContribution.DIRECT_PAID_ACCOUNT_ID to PaymentContribution.DIRECT_PAID_ACCOUNT_NAME
            } else if (!accountId.isNullOrBlank() && !accountId.equals(PaymentContribution.DIRECT_PAID_ACCOUNT_ID, ignoreCase = true)) {
                val matchedAcc = currentData?.cashAccountsSummary?.accounts?.find { it.account.id == accountId }?.account
                val cleanAccName = accountName?.trim()?.takeIf { it.isNotBlank() }
                    ?: matchedAcc?.name
                    ?: PaymentContribution.DEFAULT_CASH_ACCOUNT_NAME
                accountId.trim() to cleanAccName
            } else if (existingPlanUi != null) {
                resolvePreferredContributionAccount(existingPlanUi, accountId, accountName)
            } else {
                val firstAcc = currentData?.cashAccountsSummary?.accounts?.firstOrNull()?.account
                if (firstAcc != null) {
                    firstAcc.id to firstAcc.name
                } else {
                    PaymentContribution.DEFAULT_CASH_ACCOUNT_ID to PaymentContribution.DEFAULT_CASH_ACCOUNT_NAME
                }
            }

            if (effectiveStatus == ContributionStatus.EN_CAJA) {
                val tempPlanUi = existingPlanUi ?: PaymentPlanUiModel(
                    plan = basePlan,
                    contributions = emptyList(),
                    paidAmount = existingPaidSum,
                    remainingAmount = (basePlan.totalAmount - existingPaidSum).coerceAtLeast(0.0),
                    isCompleted = false,
                    isMarkedAsPaid = false,
                    hasStartedCycle = true,
                    businessDaysRemaining = 1,
                    rawDailyAmount = amount,
                    recommendedContributionRounded10 = amount,
                    hasContributedToday = false,
                    todayContributedAmount = 0.0,
                    todayPromptAmount = amount,
                    trafficLightIndicators = emptyList(),
                    dueYear = resolvedYear,
                    dueWeekOfYear = resolvedWeek
                )
                val suggestedSlot = resolveOrSuggestWalletFolderSlotForEnCaja(planUi = tempPlanUi)
                resolvedFolderSlotForBanner = suggestedSlot
                if (basePlan.normalizedWalletFolderSlot.isEmpty() && suggestedSlot.isNotEmpty()) {
                    autoReleasedStaleFolderPlanIds.remove(basePlan.id)
                    folderSlotToPersist = suggestedSlot
                }
            }

            val optContrib = PaymentContribution(
                id = contribId,
                userId = currentUserId,
                planId = basePlan.id,
                amount = amount,
                dateMillis = dateMillis,
                note = encodedNote,
                accountId = resolvedAccountId,
                accountName = resolvedAccountName
            )
            optContribForSync = optContrib

            newTotalPaidForSync = existingPaidSum + amount
            val nextStatus = when {
                basePlan.status == PaymentPlanStatus.PAID.name -> PaymentPlanStatus.PAID.name
                newTotalPaidForSync >= basePlan.totalAmount - 0.009 -> PaymentPlanStatus.COMPLETED.name
                else -> PaymentPlanStatus.ACTIVE.name
            }
            val updatedPlan = basePlan.copy(
                paidAmount = newTotalPaidForSync,
                status = nextStatus,
                walletFolderSlot = folderSlotToPersist ?: basePlan.walletFolderSlot
            )
            updatedPlanForSync = updatedPlan

            _optimisticallyUpsertedContributions.update { it + (contribId to optContrib) }
            _optimisticallyUpsertedPlans.update { it + (updatedPlan.id to updatedPlan) }

            if (movementType == PaymentContribution.PayrollMovementType.ADELANTO && employee != null) {
                val currentEmp = _employees.value.find { it.id == employee.id } ?: employee
                val cleanAdvReason = cleanConcept
                    .removePrefix("Adelanto:")
                    .removePrefix("Adelanto de nómina:")
                    .trim()
                    .ifBlank { "Adelanto de nómina" }
                    .replace("|", " ")
                    .replace("~", " ")
                    .take(80)
                val advanceItem = PayrollAdvanceItem(
                    id = contribId,
                    dateMillis = dateMillis,
                    amount = amount,
                    reason = cleanAdvReason,
                    year = resolvedYear,
                    weekOfYear = resolvedWeek
                )
                val updatedEmp = currentEmp.withAddedAdvance(advanceItem)
                updatedEmployeeForSync = updatedEmp
                optimisticDeletedEmployeeIds = optimisticDeletedEmployeeIds - updatedEmp.id
                optimisticUpsertedEmployees = optimisticUpsertedEmployees + (updatedEmp.id to updatedEmp)
                val idx = remoteEmployees.indexOfFirst { it.id == updatedEmp.id }
                remoteEmployees = if (idx >= 0) {
                    remoteEmployees.toMutableList().apply { set(idx, updatedEmp) }
                } else {
                    remoteEmployees + updatedEmp
                }
                recomputeEmployees()
            }

            if (effectiveStatus == ContributionStatus.PAGADO || effectiveStatus == ContributionStatus.EN_CAJA) {
                val txId = "tx_pay_$contribId"
                val (txY, txW) = LedgerTransaction.computeYearAndWeek(dateMillis)
                val txDetails = buildString {
                    append(basePlan.displayLabel.ifBlank { PaymentPlan.formatAutoPayrollPlanName(resolvedYear, resolvedWeek) })
                    if (employee != null) append(" • ${employee.name}")
                    append(" • ${movementType.label}")
                }.take(500)
                val tx = LedgerTransaction(
                    id = txId,
                    userId = currentUserId,
                    type = TransactionType.EXPENSE.name,
                    dateMillis = dateMillis,
                    year = txY,
                    weekOfYear = txW,
                    category = "Nómina",
                    categoryType = CategoryType.CUSTOM.name,
                    amount = amount.coerceAtLeast(0.0),
                    grossAmount = amount.coerceAtLeast(0.0),
                    linkedExpenseReason = basePlan.id,
                    paymentStatus = if (effectiveStatus == ContributionStatus.PAGADO) {
                        PaymentStatus.PAID.name
                    } else {
                        PaymentStatus.PENDING.name
                    },
                    reason = cleanConcept.take(200),
                    details = txDetails
                )
                expenseTxForSync = tx
                _optimisticallyUpsertedTxs.update { it + (txId to tx) }
            }

            refreshDashboardStateImmediate(deferPatternsToBackground = true)
        }

        val planLabel = resolvedPlanForSync?.displayLabel
            ?: PaymentPlan.formatAutoPayrollPlanName(resolvedYear, resolvedWeek)
        val statusSuffix = if (effectiveStatus == ContributionStatus.EN_CAJA) " (En caja)" else ""
        val folderSuffix = if (effectiveStatus == ContributionStatus.EN_CAJA && resolvedFolderSlotForBanner.isNotEmpty()) {
            " • Hoja $resolvedFolderSlotForBanner"
        } else {
            ""
        }
        val empSuffix = if (employee != null) " • ${employee.name}" else ""
        postBanner("¡${movementType.label} de $${formatAmount(amount)}$statusSuffix$empSuffix guardado en $planLabel$folderSuffix!")

        val syncPlan = resolvedPlanForSync ?: return
        val syncContrib = optContribForSync ?: return
        val syncUpdatedPlan = updatedPlanForSync ?: return

        launchSyncTask {
            if (createdNewPlan) {
                repository.createPaymentPlansBatch(listOf(syncPlan))
            }
            val contribRes = repository.addPaymentContribution(
                plan = syncPlan,
                amount = amount,
                dateMillis = dateMillis,
                note = encodedNote,
                newTotalPaid = newTotalPaidForSync,
                accountId = syncContrib.accountId,
                accountName = syncContrib.accountName,
                contributionId = contribId,
                contributionStatus = effectiveStatus,
                walletFolderSlot = folderSlotToPersist
            )
            if (contribRes.isSuccess) {
                commitAndReleaseTempContributions(upserted = mapOf(contribId to syncContrib))
                commitAndReleaseTempPlans(upserted = mapOf(syncUpdatedPlan.id to syncUpdatedPlan))
            } else {
                _optimisticallyUpsertedContributions.update { it - contribId }
                _optimisticallyUpsertedPlans.update { it - syncUpdatedPlan.id }
                refreshDashboardStateImmediate(deferPatternsToBackground = true)
                postBanner(contribRes.exceptionOrNull()?.localizedMessage ?: "Error al guardar el pago de nómina")
            }

            updatedEmployeeForSync?.let { emp ->
                repository.saveEmployee(emp).exceptionOrNull()?.let { e ->
                    Log.w(TAG, "Error saving employee advance", e)
                }
            }

            expenseTxForSync?.let { tx ->
                val txRes = repository.addTransactionWithSync(tx)
                if (txRes.isSuccess) {
                    commitAndReleaseTempTransactions(upserted = mapOf(tx.id to tx))
                } else {
                    _optimisticallyUpsertedTxs.update { it - tx.id }
                    refreshDashboardStateImmediate(deferPatternsToBackground = true)
                }
            }

            syncWeeklyPayrollPaymentPlan(resolvedYear, resolvedWeek, allowCreateIfMissing = true)
        }
    }

    fun savePayrollRecord(record: PayrollRecord, logAsExpense: Boolean = false) {
        val id = record.id.ifBlank { UUID.randomUUID().toString() }
        val normalized = record.copy(
            id = id,
            userId = currentUserId
        ).normalized()
        val effectivePaidMillis = normalized.paidAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
        val (targetY, targetW) = if (normalized.year in 2001L..2100L && normalized.weekOfYear in 1L..53L) {
            normalized.year to normalized.weekOfYear
        } else {
            LedgerTransaction.computeYearAndWeek(effectivePaidMillis)
        }

        var planForSync: PaymentPlan? = null
        var createdNewPlan = false
        var updatedPlanForSync: PaymentPlan? = null
        var newTotalPaidForSync = 0.0
        var convertedContribsForSync: List<PaymentContribution> = emptyList()
        var liqContribForSync: PaymentContribution? = null
        var expenseTxForSync: LedgerTransaction? = null

        synchronized(stateLock) {
            optimisticDeletedPayrollIds = optimisticDeletedPayrollIds - id
            optimisticUpsertedPayrollRecords = optimisticUpsertedPayrollRecords + (id to normalized)
            recomputePayrollRecords()

            val (basePlan, wasCreated, existingPaidSum) = resolveOrBuildWeeklyPayrollPlanLocked(
                year = targetY,
                weekOfYear = targetW,
                minTotalFallback = maxOf(normalized.basePay, normalized.netPay, 1.0)
            )
            planForSync = basePlan
            createdNewPlan = wasCreated

            val mergedContribs = mergeOptimisticList(
                baseContributions,
                _optimisticallyDeletedContributionIds.value,
                _optimisticallyUpsertedContributions.value,
                { it.id },
                CONTRIBUTION_COMPARATOR
            )
            val matchedEmpForRecord = _employees.value.find { emp ->
                emp.id == normalized.employeeId || emp.name.equals(normalized.employeeName, ignoreCase = true)
            }
            val enCajaForEmployee = mergedContribs.filter { contrib ->
                contrib.planId == basePlan.id &&
                    (contrib.payrollEmployeeId == normalized.employeeId ||
                        (matchedEmpForRecord != null && contributionMatchesPayrollEmployee(contrib, matchedEmpForRecord))) &&
                    contrib.resolveStatusForPlan(basePlan) == ContributionStatus.EN_CAJA
            }
            convertedContribsForSync = enCajaForEmployee.map {
                val baseTagged = if (it.payrollEmployeeId.isBlank() && normalized.employeeId.isNotBlank()) {
                    it.copy(
                        note = PaymentContribution.buildPayrollNote(
                            humanNote = PaymentContribution.cleanStatusMarkers(it.note),
                            status = ContributionStatus.PAGADO,
                            employeeId = normalized.employeeId,
                            movementType = it.payrollMovementType ?: PaymentContribution.PayrollMovementType.ABONO
                        )
                    )
                } else {
                    it
                }
                baseTagged.withContributionStatus(ContributionStatus.PAGADO)
            }
            val convertedEnCajaSum = convertedContribsForSync.sumOf { it.amount }
            val contribDelta = (normalized.netPay - convertedEnCajaSum).coerceAtLeast(0.0)

            val liqContrib = if (contribDelta > 0.009) {
                val liqId = "liq_$id"
                val liqNote = PaymentContribution.buildPayrollNote(
                    humanNote = "Liquidación: ${normalized.employeeName}",
                    status = ContributionStatus.PAGADO,
                    employeeId = normalized.employeeId,
                    movementType = PaymentContribution.PayrollMovementType.LIQUIDACION
                )
                PaymentContribution(
                    id = liqId,
                    userId = currentUserId,
                    planId = basePlan.id,
                    amount = contribDelta,
                    dateMillis = effectivePaidMillis,
                    note = liqNote,
                    accountId = PaymentContribution.DIRECT_PAID_ACCOUNT_ID,
                    accountName = PaymentContribution.DIRECT_PAID_ACCOUNT_NAME
                )
            } else {
                null
            }
            liqContribForSync = liqContrib

            val contribUpdatesMap = buildMap<String, PaymentContribution> {
                convertedContribsForSync.forEach { put(it.id, it) }
                if (liqContrib != null) put(liqContrib.id, liqContrib)
            }
            if (contribUpdatesMap.isNotEmpty()) {
                _optimisticallyUpsertedContributions.update { it + contribUpdatesMap }
            }

            val convertedIds = convertedContribsForSync.mapTo(HashSet()) { it.id }
            val remainingEnCajaOnPlan = mergedContribs
                .filter { it.planId == basePlan.id && it.id !in convertedIds }
                .filter { it.resolveStatusForPlan(basePlan) == ContributionStatus.EN_CAJA }
                .sumOf { it.amount }
            val shouldReleaseFolderOnSave = remainingEnCajaOnPlan <= 0.009 &&
                basePlan.normalizedWalletFolderSlot.isNotEmpty()
            if (shouldReleaseFolderOnSave) {
                sessionManuallyAssignedFolderPlanIds.remove(basePlan.id)
            }

            newTotalPaidForSync = existingPaidSum + contribDelta
            val nextStatus = when {
                basePlan.status == PaymentPlanStatus.PAID.name -> PaymentPlanStatus.PAID.name
                newTotalPaidForSync >= basePlan.totalAmount - 0.009 -> PaymentPlanStatus.COMPLETED.name
                else -> PaymentPlanStatus.ACTIVE.name
            }
            val updatedPlan = basePlan.copy(
                paidAmount = newTotalPaidForSync,
                status = nextStatus,
                walletFolderSlot = if (shouldReleaseFolderOnSave) "" else basePlan.walletFolderSlot
            )
            updatedPlanForSync = updatedPlan
            _optimisticallyUpsertedPlans.update { it + (updatedPlan.id to updatedPlan) }

            val convertedExpenseTxs = mutableListOf<LedgerTransaction>()
            convertedContribsForSync.forEach { converted ->
                val siblingTxId = "tx_pay_${converted.id}"
                val currentData = (_dashboardState.value as? UiState.Success)?.data
                    ?: cachedDashboardByUser[currentUserId]
                val existingSibling = currentData?.allTransactions?.find { it.id == siblingTxId }
                val updatedSibling = existingSibling?.copy(
                    paymentStatus = PaymentStatus.PAID.name,
                    amount = converted.amount.coerceAtLeast(0.0),
                    grossAmount = converted.amount.coerceAtLeast(0.0),
                    category = "Nómina"
                ) ?: buildLinkedPayrollExpenseTx(
                    plan = basePlan,
                    contribution = converted,
                    status = ContributionStatus.PAGADO,
                    allowOverwriteExisting = true
                )
                if (updatedSibling != null) {
                    convertedExpenseTxs.add(updatedSibling)
                }
            }

            if (contribDelta > 0.009) {
                val txId = "tx_pay_liq_$id"
                val (txY, txW) = LedgerTransaction.computeYearAndWeek(effectivePaidMillis)
                val tx = LedgerTransaction(
                    id = txId,
                    userId = currentUserId,
                    type = TransactionType.EXPENSE.name,
                    dateMillis = effectivePaidMillis,
                    year = txY,
                    weekOfYear = txW,
                    category = "Nómina",
                    categoryType = CategoryType.CUSTOM.name,
                    amount = contribDelta.coerceAtLeast(0.0),
                    grossAmount = contribDelta.coerceAtLeast(0.0),
                    linkedExpenseReason = basePlan.id,
                    paymentStatus = PaymentStatus.PAID.name,
                    reason = "Pago nómina: ${normalized.employeeName}".take(200),
                    details = "${basePlan.displayLabel} • ${normalized.daysWorked.toInt()} días trabajados • ${normalized.employeeRole}".take(500)
                )
                expenseTxForSync = tx
                convertedExpenseTxs.add(tx)
            }
            if (convertedExpenseTxs.isNotEmpty()) {
                _optimisticallyUpsertedTxs.update { it + convertedExpenseTxs.associateBy { tx -> tx.id } }
            }

            refreshDashboardStateImmediate(deferPatternsToBackground = true)
        }

        val syncPlan = planForSync
        postBanner(
            if (normalized.netPay > 0.0) {
                "Nómina liquidada (${normalized.employeeName}) y vinculada con Gastos y Plan de Pagos"
            } else {
                "Registro de nómina guardado: ${normalized.employeeName}"
            }
        )

        launchSyncTask {
            val result = repository.savePayrollRecord(normalized)
            result.exceptionOrNull()?.let { e ->
                Log.w(TAG, "Error saving payroll record", e)
            }
            if (syncPlan != null) {
                if (createdNewPlan) {
                    repository.createPaymentPlansBatch(listOf(syncPlan))
                }
                val shouldClearFolderInRepo = updatedPlanForSync?.walletFolderSlot.isNullOrEmpty() &&
                    syncPlan.normalizedWalletFolderSlot.isNotEmpty()
                convertedContribsForSync.forEachIndexed { idx, converted ->
                    repository.updatePaymentContribution(
                        plan = syncPlan,
                        updatedContribution = converted,
                        newTotalPaid = newTotalPaidForSync,
                        clearWalletFolderSlot = shouldClearFolderInRepo && idx == convertedContribsForSync.lastIndex
                    )
                }
                liqContribForSync?.let { liq ->
                    val res = repository.addPaymentContribution(
                        plan = syncPlan,
                        amount = liq.amount,
                        dateMillis = liq.dateMillis,
                        note = liq.note,
                        newTotalPaid = newTotalPaidForSync,
                        accountId = liq.accountId,
                        accountName = liq.accountName,
                        contributionId = liq.id,
                        contributionStatus = ContributionStatus.PAGADO
                    )
                    if (res.isSuccess) {
                        commitAndReleaseTempContributions(upserted = mapOf(liq.id to liq))
                    }
                }
                updatedPlanForSync?.let { upPlan ->
                    commitAndReleaseTempPlans(upserted = mapOf(upPlan.id to upPlan))
                }
            }
            convertedContribsForSync.forEach { converted ->
                val siblingTxId = "tx_pay_${converted.id}"
                val syncedSibling = _optimisticallyUpsertedTxs.value[siblingTxId]
                if (syncedSibling != null) {
                    val txRes = repository.addTransactionWithSync(syncedSibling)
                    if (txRes.isSuccess) {
                        commitAndReleaseTempTransactions(upserted = mapOf(syncedSibling.id to syncedSibling))
                    }
                }
            }
            expenseTxForSync?.let { tx ->
                val txRes = repository.addTransactionWithSync(tx)
                if (txRes.isSuccess) {
                    commitAndReleaseTempTransactions(upserted = mapOf(tx.id to tx))
                }
            }
            syncWeeklyPayrollPaymentPlan(targetY, targetW, allowCreateIfMissing = true)
        }
    }

    fun deletePayrollRecord(payrollId: String) {
        if (payrollId.isBlank()) return
        var affectedYearWeek: Pair<Long, Long>? = null
        var linkedContribDeleteSpec: Triple<PaymentPlan, String, Double>? = null
        var updatedPlanForSync: PaymentPlan? = null
        var linkedTxToDelete: LedgerTransaction? = null
        val linkedContribId = "liq_$payrollId"
        val linkedTxId = "tx_pay_$linkedContribId"

        synchronized(stateLock) {
            val existingRec = _payrollRecords.value.find { it.id == payrollId }
            if (existingRec != null && existingRec.year in 2001L..2100L && existingRec.weekOfYear in 1L..53L) {
                affectedYearWeek = existingRec.year to existingRec.weekOfYear
            }
            optimisticDeletedPayrollIds = optimisticDeletedPayrollIds + payrollId
            optimisticUpsertedPayrollRecords = optimisticUpsertedPayrollRecords - payrollId
            recomputePayrollRecords()

            val currentData = (_dashboardState.value as? UiState.Success)?.data
                ?: cachedDashboardByUser[currentUserId]
            val mergedPlans = mergeOptimisticList(
                basePlans,
                _optimisticallyDeletedPlanIds.value,
                _optimisticallyUpsertedPlans.value,
                { it.id },
                PLAN_COMPARATOR
            )
            val mergedContribs = mergeOptimisticList(
                baseContributions,
                _optimisticallyDeletedContributionIds.value,
                _optimisticallyUpsertedContributions.value,
                { it.id },
                CONTRIBUTION_COMPARATOR
            )
            val linkedContrib = mergedContribs.find { it.id == linkedContribId }
            if (linkedContrib != null) {
                val parentPlan = mergedPlans.find { it.id == linkedContrib.planId }
                if (parentPlan != null) {
                    val remainingContribs = mergedContribs.filter {
                        it.planId == parentPlan.id && it.id != linkedContribId
                    }
                    val updatedTotalPaid = remainingContribs.sumOf { it.amount }.coerceAtLeast(0.0)
                    val hasPending = updatedTotalPaid < parentPlan.totalAmount - 0.009
                    val nextStatus = when {
                        hasPending -> PaymentPlanStatus.ACTIVE.name
                        parentPlan.status == PaymentPlanStatus.PAID.name -> PaymentPlanStatus.PAID.name
                        else -> PaymentPlanStatus.COMPLETED.name
                    }
                    val upPlan = parentPlan.copy(
                        paidAmount = updatedTotalPaid,
                        status = nextStatus,
                        paidAtMillis = if (hasPending) 0L else parentPlan.paidAtMillis,
                        paidFromAccountId = if (hasPending) "" else parentPlan.paidFromAccountId,
                        paidFromAccountName = if (hasPending) "" else parentPlan.paidFromAccountName
                    )
                    updatedPlanForSync = upPlan
                    linkedContribDeleteSpec = Triple(parentPlan, linkedContribId, updatedTotalPaid)
                    _optimisticallyDeletedContributionIds.update { it + linkedContribId }
                    _optimisticallyUpsertedContributions.update { it - linkedContribId }
                    _optimisticallyUpsertedPlans.update { it + (upPlan.id to upPlan) }
                }
            }

            linkedTxToDelete = currentData?.allTransactions?.find { it.id == linkedTxId }
            if (linkedTxToDelete != null) {
                _optimisticallyDeletedTxIds.update { it + linkedTxId }
                _optimisticallyUpsertedTxs.update { it - linkedTxId }
            }

            refreshDashboardStateImmediate(deferPatternsToBackground = true)
        }
        postBanner("Registro de nómina eliminado")
        launchSyncTask {
            repository.deletePayrollRecord(payrollId)
            linkedContribDeleteSpec?.let { (plan, contribId, newTotalPaid) ->
                val res = repository.deletePaymentContribution(plan, contribId, newTotalPaid)
                if (res.isSuccess) {
                    updatedPlanForSync?.let { commitAndReleaseTempPlans(upserted = mapOf(it.id to it)) }
                    commitAndReleaseTempContributions(deletedIds = setOf(contribId))
                }
            }
            linkedTxToDelete?.let { tx ->
                val res = repository.deleteTransaction(tx)
                if (res.isSuccess) {
                    commitAndReleaseTempTransactions(deletedIds = setOf(tx.id))
                }
            }
            affectedYearWeek?.let { (y, w) ->
                syncWeeklyPayrollPaymentPlan(y, w, allowCreateIfMissing = false)
            }
        }
    }

    fun ensureWeeklyPayrollPaymentPlan(year: Long, weekOfYear: Long) {
        if (year !in 2001L..2100L || weekOfYear !in 1L..53L) return
        val nowMillis = System.currentTimeMillis()
        val (nowY, nowW) = LedgerTransaction.computeYearAndWeek(nowMillis)
        val allowCreate = (year < nowY || (year == nowY && weekOfYear <= nowW))
        syncWeeklyPayrollPaymentPlan(
            year = year,
            weekOfYear = weekOfYear,
            allowCreateIfMissing = allowCreate
        )
    }

    private fun syncExistingAutoPayrollPlansForCurrentAndModifiedWeeks(
        defaultYear: Long,
        defaultWeek: Long,
        modifiedWeekKeys: Collection<String> = emptyList()
    ) {
        val weeksToSync = linkedSetOf(defaultYear to defaultWeek)
        modifiedWeekKeys.forEach { key ->
            val parts = key.split("_")
            val y = parts.getOrNull(0)?.toLongOrNull()
            val w = parts.getOrNull(1)?.toLongOrNull()
            if (y != null && w != null && y in 2001L..2100L && w in 1L..53L) {
                weeksToSync.add(y to w)
            }
        }
        synchronized(stateLock) {
            val currentPlans = mergeOptimisticList(
                basePlans,
                _optimisticallyDeletedPlanIds.value,
                _optimisticallyUpsertedPlans.value,
                { it.id },
                PLAN_COMPARATOR
            )
            currentPlans.forEach { plan ->
                PaymentPlan.parseAutoPayrollYearAndWeek(plan.id)?.let { weeksToSync.add(it) }
            }
        }
        weeksToSync.forEach { (y, w) ->
            val isCurr = (y == defaultYear && w == defaultWeek)
            syncWeeklyPayrollPaymentPlan(y, w, allowCreateIfMissing = isCurr)
        }
    }

    private fun syncWeeklyPayrollPaymentPlan(
        year: Long,
        weekOfYear: Long,
        allowCreateIfMissing: Boolean
    ) {
        if (year !in 2001L..2100L || weekOfYear !in 1L..53L) return
        val nowMillis = System.currentTimeMillis()
        val (nowY, nowW) = LedgerTransaction.computeYearAndWeek(nowMillis)
        if (year > nowY || (year == nowY && weekOfYear > nowW)) return

        val autoId = PaymentPlan.autoPayrollPlanId(year, weekOfYear)
        var planToCreate: PaymentPlan? = null
        var planToUpdateSpec: Triple<PaymentPlan, Double, Double>? = null // existing, newTotal, paidSum

        synchronized(stateLock) {
            val mergedPlans = mergeOptimisticList(
                basePlans,
                _optimisticallyDeletedPlanIds.value,
                _optimisticallyUpsertedPlans.value,
                { it.id },
                PLAN_COMPARATOR
            )
            val mergedContribs = mergeOptimisticList(
                baseContributions,
                _optimisticallyDeletedContributionIds.value,
                _optimisticallyUpsertedContributions.value,
                { it.id },
                CONTRIBUTION_COMPARATOR
            )
            val rawWeekReceipts = _payrollRecords.value.filter { rec ->
                val (rY, rW) = if (rec.year in 2001L..2100L && rec.weekOfYear in 1L..53L) {
                    rec.year to rec.weekOfYear
                } else {
                    LedgerTransaction.computeYearAndWeek(
                        rec.paidAtMillis.takeIf { it > 0L } ?: rec.periodEndMillis
                    )
                }
                rY == year && rW == weekOfYear
            }
            val activeEmployees = EmployeeRecord.employeesActiveInWeek(
                employees = _employees.value,
                year = year,
                weekOfYear = weekOfYear,
                weekReceipts = rawWeekReceipts
            )
            val activeIds = activeEmployees.mapTo(HashSet()) { it.id }
            val activeNames = activeEmployees.mapTo(HashSet()) { it.name.trim().lowercase() }
            val weekReceipts = rawWeekReceipts.filter { rec ->
                activeEmployees.isEmpty() ||
                    rec.employeeId in activeIds ||
                    rec.employeeName.trim().lowercase() in activeNames
            }

            val existingPlan = mergedPlans.find { it.id == autoId } ?: mergedPlans.find { p ->
                PaymentPlan.isDirectPayPlanName("${p.name} ${p.displayLabel}") &&
                    LedgerTransaction.computeYearAndWeek(p.dueDateMillis) == (year to weekOfYear)
            }
            val targetPlanIdForContribs = existingPlan?.id ?: autoId

            val isCurr = (year == nowY && weekOfYear == nowW)
            val computedTarget = computeWeeklyPayrollTargetAmount(
                year = year,
                weekOfYear = weekOfYear,
                activeEmployees = activeEmployees,
                weekReceipts = weekReceipts,
                isCurrentWeek = isCurr,
                weekContributions = mergedContribs.filter { it.planId == targetPlanIdForContribs }
            )

            val allActiveEmployeesPaid = activeEmployees.isNotEmpty() &&
                activeEmployees.all { emp ->
                    weekReceipts.any {
                        it.employeeId == emp.id || it.employeeName.equals(emp.name, ignoreCase = true)
                    }
                }

            val desiredLabel = PaymentPlan.formatAutoPayrollPlanName(year, weekOfYear, nowMillis)
            val (monNoon, satNoon) = PaymentPlan.computeWeekMondayToSaturdayNoonMillis(year, weekOfYear)

            if (existingPlan == null) {
                val isDismissed = AppOperationalPreferences.isAutoPayrollPlanDismissed(autoId) ||
                    autoId in _optimisticallyDeletedPlanIds.value
                if (allowCreateIfMissing &&
                    !isDismissed &&
                    !allActiveEmployeesPaid &&
                    computedTarget >= 1.0
                ) {
                    val newPlan = PaymentPlan(
                        id = autoId,
                        userId = currentUserId,
                        name = desiredLabel,
                        displayLabel = desiredLabel,
                        groupId = "grp_auto_nomina_${year}_${weekOfYear}",
                        startDateMillis = monNoon,
                        dueDateMillis = satNoon,
                        isRecurring = false,
                        frequency = PaymentPlanFrequency.NONE.name,
                        installmentNumber = 1L,
                        totalInstallments = 1L,
                        totalAmount = computedTarget,
                        paidAmount = 0.0,
                        status = PaymentPlanStatus.ACTIVE.name
                    )
                    _optimisticallyDeletedPlanIds.update { it - autoId }
                    _optimisticallyUpsertedPlans.update { it + (autoId to newPlan) }
                    refreshDashboardStateImmediate(deferPatternsToBackground = true)
                    planToCreate = newPlan
                }
            } else if (PaymentPlan.isAutoPayrollPlanId(existingPlan.id) &&
                existingPlan.status != PaymentPlanStatus.PAID.name &&
                computedTarget >= 1.0
            ) {
                val contribSum = mergedContribs
                    .filter { it.planId == existingPlan.id }
                    .sumOf { it.amount }
                val effectivePaid = maxOf(contribSum, existingPlan.paidAmount)
                val targetChanged = kotlin.math.abs(existingPlan.totalAmount - computedTarget) > 0.01
                val labelChanged = existingPlan.displayLabel != desiredLabel || existingPlan.name != desiredLabel
                if (targetChanged || labelChanged) {
                    val hasPending = effectivePaid < computedTarget - 0.009
                    val nextStatus = if (hasPending) PaymentPlanStatus.ACTIVE.name else PaymentPlanStatus.COMPLETED.name
                    val updatedPlan = existingPlan.copy(
                        name = desiredLabel,
                        displayLabel = desiredLabel,
                        startDateMillis = existingPlan.startDateMillis.takeIf { it > 0L } ?: monNoon,
                        dueDateMillis = existingPlan.dueDateMillis.takeIf { it > 0L } ?: satNoon,
                        totalAmount = computedTarget,
                        paidAmount = effectivePaid,
                        status = nextStatus
                    )
                    _optimisticallyUpsertedPlans.update { it + (updatedPlan.id to updatedPlan) }
                    refreshDashboardStateImmediate(deferPatternsToBackground = true)
                    planToUpdateSpec = Triple(updatedPlan, computedTarget, effectivePaid)
                }
            }
        }

        planToCreate?.let { created ->
            launchSyncTask {
                val res = repository.createPaymentPlansBatch(listOf(created))
                if (res.isSuccess) {
                    commitAndReleaseTempPlans(upserted = mapOf(created.id to created))
                } else {
                    _optimisticallyUpsertedPlans.update { it - created.id }
                    refreshDashboardStateImmediate(deferPatternsToBackground = true)
                }
            }
        }

        planToUpdateSpec?.let { (updated, newTotal, currentPaid) ->
            launchSyncTask {
                val res = repository.updatePaymentPlanDetails(
                    plan = updated,
                    newStartDateMillis = updated.startDateMillis,
                    newDueDateMillis = updated.dueDateMillis,
                    newTotalAmount = newTotal,
                    currentPaidAmount = currentPaid
                )
                if (res.isSuccess) {
                    commitAndReleaseTempPlans(upserted = mapOf(updated.id to updated))
                }
            }
        }
    }

    /**
     * Triggered when the user taps the top-bar synchronization indicator to manually force
     * a full cloud + local cache synchronization and recover all movements, plans, and accounts.
     */
    fun forceSyncAndRecoverData() {
        postBanner("Sincronizando y recuperando movimientos desde la nube...")
        _syncRefreshTrigger.update { it + 1L }
        launchSyncTask {
            val result = repository.syncAndRecoverAllUserData(currentUserId)
            val snapshot = result.getOrNull()
            if (snapshot != null) {
                applyRecoveredCloudSnapshot(snapshot)
                val txCount = maxOf(
                    snapshot.transactions.size,
                    (dashboardState.value as? UiState.Success)?.data?.allTransactions?.size ?: 0
                )
                val planCount = maxOf(
                    snapshot.paymentPlans.size,
                    (dashboardState.value as? UiState.Success)?.data?.let {
                        it.paymentPlans.size + it.completedPaymentPlans.size
                    } ?: 0
                )
                if (txCount > 0 || planCount > 0) {
                    postBanner("¡Sincronización completa! $txCount movimientos y $planCount planes recuperados.")
                } else {
                    postBanner("Sincronización con la nube completada.")
                }
            } else {
                postBanner("Reconexión de sincronización ejecutada.")
            }
        }
    }

    fun updateDatePreset(preset: DateRangePreset) {
        _filterState.update { it.copy(datePreset = preset) }
    }

    fun updateCustomDateRange(startMillis: Long?, endMillis: Long?) {
        _filterState.update {
            it.copy(
                datePreset = DateRangePreset.CUSTOM,
                customStartMillis = startMillis,
                customEndMillis = endMillis
            )
        }
    }

    fun updateTypeFilter(typeFilter: SummaryTypeFilter) {
        _filterState.update { it.copy(typeFilter = typeFilter) }
    }

    fun toggleCategoryFilter(category: String) {
        _filterState.update { current ->
            val updated = if (category in current.selectedCategories) {
                current.selectedCategories - category
            } else {
                current.selectedCategories + category
            }
            current.copy(selectedCategories = updated)
        }
    }

    fun clearFilters() {
        _filterState.value = SummaryFilterState()
    }

    fun updateSearchQuery(query: String) {
        _filterState.update { it.copy(searchQuery = query) }
    }

    // --- ACTIONS ---

    fun savePosIncome(
        dateMillis: Long,
        pos: PointOfSale,
        gorditasSold: Long,
        pointExpenseAmount: Double,
        pointExpenseReason: String,
        details: String,
        deliveredPieces: Long = gorditasSold,
        leftoverPieces: Long = 0L,
        lunchPieces: Long = 0L
    ) {
        val isSundayConsignment = SundayConsignmentCalculator.isSunday(dateMillis)
        val sundayBreakdown = if (isSundayConsignment) {
            SundayConsignmentCalculator.calculate(
                soldPieces = gorditasSold,
                leftoverPieces = leftoverPieces.coerceAtLeast(0L)
            )
        } else {
            null
        }
        val effectivePosUnitPrice = if (pos.sellingPrice > 0.0) {
            pos.sellingPrice
        } else {
            SundayConsignmentCalculator.SALE_PRICE_PER_PIECE
        }
        val grossSales = sundayBreakdown?.myProfitAmount ?: (gorditasSold * effectivePosUnitPrice)
        val cleanExpense = pointExpenseAmount.coerceAtLeast(0.0)
        val netAmount = (grossSales - cleanExpense).coerceAtLeast(0.0)
        val (year, week) = LedgerTransaction.computeYearAndWeek(dateMillis)
        val effectiveDelivered = deliveredPieces.coerceAtLeast(gorditasSold + leftoverPieces.coerceAtLeast(0L) + lunchPieces.coerceAtLeast(0L))
        val formattedDetails = LedgerTransaction.formatPosDetailsTag(
            deliveredPieces = effectiveDelivered,
            leftoverPieces = leftoverPieces.coerceAtLeast(0L),
            lunchPieces = lunchPieces.coerceAtLeast(0L),
            soldPieces = gorditasSold,
            extraNotes = details,
            deductedExpenseAmount = cleanExpense,
            deductedExpenseReason = pointExpenseReason.trim(),
            sundaySupplierAmount = sundayBreakdown?.supplierPayableAmount ?: 0.0
        )

        val todayKey = PaymentPlan.dateKeyForMillis(System.currentTimeMillis())
        val txDateKey = PaymentPlan.dateKeyForMillis(dateMillis)
        val initialPosPaymentStatus = if (txDateKey >= todayKey) {
            PaymentStatus.PENDING.name
        } else {
            PaymentStatus.PAID.name
        }

        val txId = UUID.randomUUID().toString()
        val syncedExpenseId = if (cleanExpense > 0.0) UUID.randomUUID().toString() else ""
        val tx = LedgerTransaction(
            id = txId,
            userId = currentUserId,
            type = TransactionType.INCOME.name,
            dateMillis = dateMillis,
            year = year,
            weekOfYear = week,
            category = pos.name,
            categoryType = CategoryType.POS.name,
            amount = netAmount,
            grossAmount = grossSales,
            deductedExpenseAmount = cleanExpense,
            gorditasSold = gorditasSold,
            posId = pos.id,
            posName = pos.name,
            posUnitPrice = effectivePosUnitPrice,
            linkedExpenseReason = pointExpenseReason.trim(),
            linkedExpenseId = syncedExpenseId,
            paymentStatus = initialPosPaymentStatus,
            reason = "Venta PV: ${pos.name} ($gorditasSold pz)",
            details = formattedDetails
        )

        val syncedExpenseTx = if (cleanExpense > 0.0) {
            val rawExpenseReason = pointExpenseReason.trim().ifBlank {
                "Gasto PV (${pos.name})"
            }
            val isTaxiExpense = rawExpenseReason.contains("taxi", ignoreCase = true)
            val expenseCategory = if (isTaxiExpense) "Transporte" else "POS: ${pos.name}"
            val expenseCategoryType = if (isTaxiExpense) CategoryType.CUSTOM.name else CategoryType.POS.name
            val expenseReason = if (isTaxiExpense) "Taxi" else rawExpenseReason
            LedgerTransaction(
                id = syncedExpenseId,
                userId = currentUserId,
                type = TransactionType.EXPENSE.name,
                dateMillis = dateMillis,
                year = year,
                weekOfYear = week,
                category = expenseCategory,
                categoryType = expenseCategoryType,
                amount = cleanExpense,
                grossAmount = cleanExpense,
                deductedExpenseAmount = 0.0,
                gorditasSold = 0L,
                posId = pos.id,
                posName = pos.name,
                posUnitPrice = pos.sellingPrice,
                linkedExpenseReason = expenseReason,
                linkedExpenseId = txId,
                paymentStatus = PaymentStatus.PAID.name,
                reason = expenseReason,
                details = "${pos.name}"
            )
        } else {
            null
        }

        val upsertedBatch = buildMap {
            put(txId, tx)
            if (syncedExpenseTx != null) put(syncedExpenseId, syncedExpenseTx)
        }
        _optimisticallyUpsertedTxs.update { current -> current + upsertedBatch }
        refreshDashboardStateImmediate(deferPatternsToBackground = true)
        postBanner(
            if (cleanExpense > 0.0) {
                "Ingreso guardado • $${formatAmount(cleanExpense)} en Transporte"
            } else {
                "Ingreso guardado"
            }
        )

        launchSyncTask {
            val result = repository.addTransactionWithSync(tx)
            if (result.isSuccess) {
                commitAndReleaseTempTransactions(upserted = upsertedBatch)
            } else {
                _optimisticallyUpsertedTxs.update { current -> current - upsertedBatch.keys }
                refreshDashboardStateImmediate(deferPatternsToBackground = true)
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al guardar el ingreso")
            }
        }
    }

    fun recordPosTaxiExpense(
        incomeTransaction: LedgerTransaction,
        taxiAmount: Double
    ) {
        val cleanTaxi = taxiAmount.coerceAtLeast(1.0)
        val (year, week) = LedgerTransaction.computeYearAndWeek(incomeTransaction.dateMillis)
        val posLabel = incomeTransaction.posName.ifBlank { incomeTransaction.category }.ifBlank { "Colonia" }
        val taxiId = UUID.randomUUID().toString()

        val unitPrice = incomeTransaction.posUnitPrice
        val existingBreakdown = incomeTransaction.parsePosPieceBreakdown(fallbackUnitPrice = unitPrice)
        val resolvedSoldPieces = incomeTransaction.gorditasSold.takeIf { it > 0L } ?: existingBreakdown.soldPieces
        val isSundayConsignment = SundayConsignmentCalculator.isSunday(incomeTransaction.dateMillis)
        val sundayBreakdown = if (isSundayConsignment) {
            SundayConsignmentCalculator.calculate(
                soldPieces = resolvedSoldPieces,
                leftoverPieces = existingBreakdown.leftoverPieces
            )
        } else {
            null
        }
        val gross = sundayBreakdown?.myProfitAmount
            ?: if (unitPrice > 0.0) resolvedSoldPieces * unitPrice else incomeTransaction.grossAmount
        val newDeducted = (incomeTransaction.deductedExpenseAmount.coerceAtLeast(0.0)) + cleanTaxi
        val newNet = (gross - newDeducted).coerceAtLeast(0.0)

        val refreshedDetailsBase = LedgerTransaction.formatPosDetailsTag(
            deliveredPieces = existingBreakdown.deliveredPieces,
            leftoverPieces = existingBreakdown.leftoverPieces,
            lunchPieces = existingBreakdown.lunchPieces,
            soldPieces = resolvedSoldPieces,
            extraNotes = existingBreakdown.userNotes,
            deductedExpenseAmount = newDeducted,
            deductedExpenseReason = "Taxi",
            sundaySupplierAmount = sundayBreakdown?.supplierPayableAmount ?: 0.0
        )
        val refreshedDetails = if (incomeTransaction.isFromWhatsApp && !refreshedDetailsBase.contains("[WhatsApp]", ignoreCase = true)) {
            "[WhatsApp] $refreshedDetailsBase"
        } else {
            refreshedDetailsBase
        }

        val updatedIncome = incomeTransaction.copy(
            year = year,
            weekOfYear = week,
            grossAmount = gross,
            deductedExpenseAmount = newDeducted,
            amount = newNet,
            linkedExpenseReason = "Taxi",
            linkedExpenseId = incomeTransaction.linkedExpenseId.ifBlank { taxiId },
            details = refreshedDetails.take(500)
        )

        val taxiExpenseTx = LedgerTransaction(
            id = taxiId,
            userId = currentUserId,
            type = TransactionType.EXPENSE.name,
            dateMillis = incomeTransaction.dateMillis,
            year = year,
            weekOfYear = week,
            category = "Transporte",
            categoryType = CategoryType.CUSTOM.name,
            amount = cleanTaxi,
            grossAmount = cleanTaxi,
            deductedExpenseAmount = 0.0,
            gorditasSold = 0L,
            posId = incomeTransaction.posId,
            posName = posLabel,
            posUnitPrice = incomeTransaction.posUnitPrice,
            linkedExpenseReason = "Taxi",
            linkedExpenseId = incomeTransaction.id,
            paymentStatus = PaymentStatus.PAID.name,
            reason = "Taxi",
            details = posLabel
        )

        val upsertedBatch = mapOf(
            updatedIncome.id to updatedIncome,
            taxiExpenseTx.id to taxiExpenseTx
        )
        _optimisticallyUpsertedTxs.update { current -> current + upsertedBatch }
        refreshDashboardStateImmediate(deferPatternsToBackground = true)
        postBanner("Taxi registrado ($${formatAmount(cleanTaxi)})")

        launchSyncTask {
            val result = repository.recordPosTaxiExpenseWithIncomeUpdate(updatedIncome, taxiExpenseTx)
            if (result.isSuccess) {
                commitAndReleaseTempTransactions(upserted = upsertedBatch)
            } else {
                _optimisticallyUpsertedTxs.update { current -> current - upsertedBatch.keys }
                refreshDashboardStateImmediate(deferPatternsToBackground = true)
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al registrar taxi")
            }
        }
    }

    fun registerProductionAsPendingIncomes(
        pointQuantities: List<Pair<String, Long>>,
        dateMillis: Long = System.currentTimeMillis()
    ) {
        val validEntries = pointQuantities.filter { it.first.isNotBlank() && it.second > 0L }
        if (validEntries.isEmpty()) {
            postBanner("No hay producción activa en los puntos de venta para cargar")
            return
        }

        val currentData = (dashboardState.value as? UiState.Success)?.data
        val catalogPoints = currentData?.pointsOfSale.orEmpty()
        val defaultUnitPrice = catalogPoints.firstOrNull { it.sellingPrice > 0.0 }?.sellingPrice ?: 11.0
        val (year, week) = LedgerTransaction.computeYearAndWeek(dateMillis)

        val upsertedBatch = linkedMapOf<String, LedgerTransaction>()
        val transactionsToCreate = mutableListOf<LedgerTransaction>()
        val summaryLabels = mutableListOf<String>()

        for ((rawPosName, pieces) in validEntries) {
            val targetCanonicalKey = ProductionPreset.canonicalPosKey(rawPosName)
            val matchedPos = catalogPoints.firstOrNull {
                ProductionPreset.canonicalPosKey(it.name) == targetCanonicalKey
            } ?: catalogPoints.firstOrNull {
                it.name.trim().equals(rawPosName.trim(), ignoreCase = true)
            }

            val effectivePosName = matchedPos?.name?.trim()?.takeIf { it.isNotBlank() } ?: rawPosName.trim()
            val effectivePosId = matchedPos?.id.orEmpty()
            val isSundayConsignment = SundayConsignmentCalculator.isSunday(dateMillis)
            val effectiveUnitPrice = matchedPos?.sellingPrice?.takeIf { it > 0.0 }
                ?: if (isSundayConsignment) SundayConsignmentCalculator.SALE_PRICE_PER_PIECE else defaultUnitPrice
            val sundayBreakdown = if (isSundayConsignment) {
                SundayConsignmentCalculator.calculate(soldPieces = pieces)
            } else {
                null
            }
            val grossSales = sundayBreakdown?.myProfitAmount ?: (pieces * effectiveUnitPrice)

            val txId = UUID.randomUUID().toString()
            val tx = LedgerTransaction(
                id = txId,
                userId = currentUserId,
                type = TransactionType.INCOME.name,
                dateMillis = dateMillis,
                year = year,
                weekOfYear = week,
                category = effectivePosName,
                categoryType = CategoryType.POS.name,
                amount = grossSales,
                grossAmount = grossSales,
                deductedExpenseAmount = 0.0,
                gorditasSold = pieces,
                posId = effectivePosId,
                posName = effectivePosName,
                posUnitPrice = effectiveUnitPrice,
                linkedExpenseReason = "",
                linkedExpenseId = "",
                paymentStatus = PaymentStatus.PENDING.name,
                reason = "Venta PV: $effectivePosName ($pieces pz)",
                details = LedgerTransaction.formatPosDetailsTag(
                    deliveredPieces = pieces,
                    leftoverPieces = 0L,
                    lunchPieces = 0L,
                    soldPieces = pieces,
                    extraNotes = "Pendiente",
                    sundaySupplierAmount = sundayBreakdown?.supplierPayableAmount ?: 0.0
                )
            )

            upsertedBatch[txId] = tx
            transactionsToCreate.add(tx)
            summaryLabels.add("$effectivePosName ($pieces pz)")
        }

        _optimisticallyUpsertedTxs.update { current -> current + upsertedBatch }
        refreshDashboardStateImmediate(deferPatternsToBackground = true)
        postBanner("Ingresos pendientes cargados: ${summaryLabels.joinToString(", ")}")

        launchSyncTask {
            var allSucceeded = true
            for (tx in transactionsToCreate) {
                val res = repository.addTransactionWithSync(tx)
                if (res.isFailure) allSucceeded = false
            }
            if (allSucceeded) {
                commitAndReleaseTempTransactions(upserted = upsertedBatch)
            } else {
                refreshDashboardStateImmediate(deferPatternsToBackground = true)
            }
        }
    }

    /**
     * Silently updates an existing today POS income transaction with real-time progress
     * reported from the Point of Sale (sold pieces, actual revenue, lunch, leftovers, closure)
     * without showing toast spam or disturbing linked expenses.
     */
    fun syncPosIncomeFromLiveProgress(updatedTx: LedgerTransaction) {
        if (updatedTx.id.isBlank()) return
        val (year, week) = LedgerTransaction.computeYearAndWeek(updatedTx.dateMillis)
        val normalizedTx = updatedTx.copy(
            year = year,
            weekOfYear = week,
            categoryType = CategoryType.POS.name
        )
        val upsertedBatch = mapOf(normalizedTx.id to normalizedTx)
        _optimisticallyUpsertedTxs.update { current -> current + upsertedBatch }
        refreshDashboardStateImmediate(deferPatternsToBackground = true)

        launchSyncTask {
            val result = repository.updateTransaction(normalizedTx)
            if (result.isSuccess) {
                commitAndReleaseTempTransactions(upserted = upsertedBatch)
            } else {
                _optimisticallyUpsertedTxs.update { current -> current - upsertedBatch.keys }
                refreshDashboardStateImmediate(deferPatternsToBackground = true)
            }
        }
    }

    fun saveCustomTransaction(
        type: TransactionType,
        dateMillis: Long,
        category: String,
        reason: String,
        amount: Double,
        details: String,
        paymentStatus: PaymentStatus = PaymentStatus.PAID,
        vehicleId: String = "",
        vehicleName: String = ""
    ) {
        val (year, week) = LedgerTransaction.computeYearAndWeek(dateMillis)
        val txId = UUID.randomUUID().toString()
        val trimmedCategory = category.trim()
        val trimmedReason = reason.trim()
        val trimmedDetails = details.trim()
        val effectiveCategory = if (
            type == TransactionType.EXPENSE &&
            (trimmedCategory.isBlank() ||
                normalizePatternText(trimmedCategory) in GENERIC_EXPENSE_CATEGORIES) &&
            isPayrollText("$trimmedCategory $trimmedReason $trimmedDetails")
        ) {
            "Nómina"
        } else {
            trimmedCategory
        }
        val (resolvedVehicleId, resolvedVehicleName) = resolveVehicleAttachmentForExpense(
            type = type,
            category = effectiveCategory,
            reason = trimmedReason,
            productName = "",
            details = trimmedDetails,
            explicitVehicleId = vehicleId,
            explicitVehicleName = vehicleName
        )
        val tx = LedgerTransaction(
            id = txId,
            userId = currentUserId,
            type = type.name,
            dateMillis = dateMillis,
            year = year,
            weekOfYear = week,
            category = effectiveCategory,
            categoryType = CategoryType.CUSTOM.name,
            amount = amount.coerceAtLeast(0.0),
            grossAmount = amount.coerceAtLeast(0.0),
            paymentStatus = paymentStatus.name,
            reason = trimmedReason,
            details = trimmedDetails,
            vehicleId = resolvedVehicleId,
            vehicleName = resolvedVehicleName
        )
        _optimisticallyUpsertedTxs.update { it + (txId to tx) }
        refreshDashboardStateImmediate(deferPatternsToBackground = true)
        val statusLabel = if (type == TransactionType.EXPENSE && paymentStatus == PaymentStatus.PENDING) {
            "Gasto guardado como Pendiente"
        } else {
            "¡${if (type == TransactionType.INCOME) "Ingreso" else "Gasto"} registrado con éxito!"
        }
        postBanner(statusLabel)

        launchSyncTask {
            val result = repository.addTransactionWithSync(tx)
            if (result.isSuccess) {
                commitAndReleaseTempTransactions(upserted = mapOf(txId to tx))
            } else {
                _optimisticallyUpsertedTxs.update { it - txId }
                refreshDashboardStateImmediate(deferPatternsToBackground = true)
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al guardar la transacción")
            }
        }
    }

    private fun resolveVehicleAttachmentForExpense(
        type: TransactionType,
        category: String,
        reason: String,
        productName: String,
        details: String,
        explicitVehicleId: String,
        explicitVehicleName: String
    ): Pair<String, String> {
        if (type != TransactionType.EXPENSE) return "" to ""
        if (explicitVehicleId.isNotBlank()) {
            val matched = _vehicles.value.firstOrNull { it.id == explicitVehicleId }
            return explicitVehicleId.trim() to (explicitVehicleName.ifBlank { matched?.displayTitle.orEmpty() }).trim()
        }
        if (VehicleRecord.isAnyVehicleExpense(category, reason, productName, details)) {
            val allVehicles = _vehicles.value
            if (allVehicles.size == 1) {
                val onlyVehicle = allVehicles.first()
                return onlyVehicle.id to onlyVehicle.displayTitle
            }
        }
        return "" to ""
    }

    fun saveInvestmentExpense(
        dateMillis: Long,
        product: InvestmentProduct,
        quantity: Double,
        paymentStatus: PaymentStatus,
        details: String,
        customTotalAmount: Double? = null,
        vehicleId: String = "",
        vehicleName: String = ""
    ) {
        val isFreeSale = product.isFreeSale
        val totalCost = when {
            customTotalAmount != null -> customTotalAmount.coerceAtLeast(0.0)
            isFreeSale -> quantity.coerceAtLeast(0.0)
            else -> (quantity * product.pricePerUnit).coerceAtLeast(0.0)
        }
        val effectiveQuantity = if (isFreeSale) 1.0 else com.example.ui.components.roundQuantity2Decimals(quantity)
        val (year, week) = LedgerTransaction.computeYearAndWeek(dateMillis)
        val formattedQty = com.example.ui.components.formatQuantityMax2Decimals(effectiveQuantity)
        val unitEs = if (isFreeSale) "venta_libre" else translateUnitToSpanish(product.unit, effectiveQuantity)
        val unitBaseEs = if (isFreeSale) "venta_libre" else translateUnitToSpanish(product.unit)
        val prodCategory = product.category.trim().ifBlank { "Inversión" }
        val isInvCat = prodCategory.equals("Inversión", ignoreCase = true) || prodCategory.equals("Investment", ignoreCase = true)
        val (resolvedVehicleId, resolvedVehicleName) = resolveVehicleAttachmentForExpense(
            type = TransactionType.EXPENSE,
            category = prodCategory,
            reason = product.name,
            productName = product.name,
            details = details,
            explicitVehicleId = vehicleId,
            explicitVehicleName = vehicleName
        )

        val txId = UUID.randomUUID().toString()
        val tx = LedgerTransaction(
            id = txId,
            userId = currentUserId,
            type = TransactionType.EXPENSE.name,
            dateMillis = dateMillis,
            year = year,
            weekOfYear = week,
            category = prodCategory,
            categoryType = if (isInvCat) CategoryType.INVESTMENT.name else CategoryType.CUSTOM.name,
            amount = totalCost,
            grossAmount = totalCost,
            productId = product.id,
            productName = product.name,
            productUnit = unitBaseEs,
            productQuantity = effectiveQuantity,
            productUnitPrice = if (isFreeSale) totalCost else product.pricePerUnit,
            paymentStatus = paymentStatus.name,
            reason = if (isFreeSale) product.name else "${product.name} ($formattedQty $unitEs)",
            details = details.trim().ifBlank {
                if (isFreeSale) {
                    "Venta libre • Monto pagado: $${formatAmount(totalCost)}"
                } else {
                    "$formattedQty $unitEs × $${formatAmount(product.pricePerUnit)}/$unitBaseEs"
                }
            },
            vehicleId = resolvedVehicleId,
            vehicleName = resolvedVehicleName
        )
        _optimisticallyUpsertedTxs.update { it + (txId to tx) }
        refreshDashboardStateImmediate(deferPatternsToBackground = true)
        val badge = if (paymentStatus == PaymentStatus.PENDING) "Pendiente" else "Pagado"
        postBanner("¡Gasto en ${product.name} ($prodCategory) guardado como $badge!")

        launchSyncTask {
            val result = repository.addTransactionWithSync(tx)
            if (result.isSuccess) {
                commitAndReleaseTempTransactions(upserted = mapOf(txId to tx))
            } else {
                _optimisticallyUpsertedTxs.update { it - txId }
                refreshDashboardStateImmediate(deferPatternsToBackground = true)
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al guardar el gasto")
            }
        }
    }

    fun markExpenseAsPaid(transactionId: String) {
        val currentData = (dashboardState.value as? UiState.Success)?.data
        val existingTx = currentData?.allTransactions?.firstOrNull { it.id == transactionId }
        val paidTx = existingTx?.copy(paymentStatus = PaymentStatus.PAID.name)
        if (paidTx != null) {
            _optimisticallyUpsertedTxs.update { it + (transactionId to paidTx) }
            refreshDashboardStateImmediate(deferPatternsToBackground = true)
        }
        postBanner("¡Estado actualizado a Pagado!")

        launchSyncTask {
            val result = repository.markInvestmentAsPaid(transactionId)
            if (result.isSuccess) {
                if (paidTx != null) {
                    commitAndReleaseTempTransactions(upserted = mapOf(transactionId to paidTx))
                }
            } else {
                _optimisticallyUpsertedTxs.update { it - transactionId }
                refreshDashboardStateImmediate(deferPatternsToBackground = true)
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al actualizar estado")
            }
        }
    }

    fun markExpensesAsPaidBatch(transactionIds: List<String>) {
        val uniqueIds = transactionIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (uniqueIds.isEmpty()) return

        val currentData = (dashboardState.value as? UiState.Success)?.data
        val txById = currentData?.allTransactions?.associateBy { it.id }.orEmpty()
        val pendingIds = uniqueIds.filter { id ->
            val existing = txById[id]
            existing == null || existing.paymentStatus != PaymentStatus.PAID.name
        }
        if (pendingIds.isEmpty()) {
            postBanner("Los gastos seleccionados ya están marcados como pagados.")
            return
        }

        val optimisticPaidMap = pendingIds.mapNotNull { id ->
            txById[id]?.copy(paymentStatus = PaymentStatus.PAID.name)?.let { id to it }
        }.toMap()

        if (optimisticPaidMap.isNotEmpty()) {
            _optimisticallyUpsertedTxs.update { it + optimisticPaidMap }
            refreshDashboardStateImmediate(deferPatternsToBackground = true)
        }

        val count = pendingIds.size
        postBanner(
            if (count == 1) {
                "¡1 gasto marcado como pagado!"
            } else {
                "¡$count gastos marcados como pagados!"
            }
        )

        launchSyncTask {
            val result = repository.markInvestmentsAsPaidBatch(pendingIds)
            if (result.isSuccess) {
                if (optimisticPaidMap.isNotEmpty()) {
                    commitAndReleaseTempTransactions(upserted = optimisticPaidMap)
                }
            } else {
                if (optimisticPaidMap.isNotEmpty()) {
                    _optimisticallyUpsertedTxs.update { it - optimisticPaidMap.keys }
                    refreshDashboardStateImmediate(deferPatternsToBackground = true)
                }
                postBanner(
                    result.exceptionOrNull()?.localizedMessage
                        ?: "Error al marcar los gastos como pagados"
                )
            }
        }
    }

    fun deleteTransaction(transaction: LedgerTransaction) {
        val txId = transaction.id
        val idsToDelete = buildSet {
            if (txId.isNotBlank()) add(txId)
            if (transaction.linkedExpenseId.isNotBlank()) add(transaction.linkedExpenseId)
        }
        var linkedContribDeleteSpec: Triple<PaymentPlan, String, Double>? = null
        var updatedPlanForSync: PaymentPlan? = null
        var updatedEmployeeForSync: EmployeeRecord? = null
        var linkedPayrollIdToDelete: String? = null
        var affectedPayrollWeek: Pair<Long, Long>? = null

        synchronized(stateLock) {
            if (idsToDelete.isNotEmpty()) {
                _optimisticallyDeletedTxIds.update { it + idsToDelete }
                _optimisticallyUpsertedTxs.update { it - idsToDelete }
            }

            if (txId.startsWith("tx_pay_")) {
                val linkedContribId = txId.removePrefix("tx_pay_")
                if (linkedContribId.startsWith("liq_")) {
                    val recId = linkedContribId.removePrefix("liq_")
                    if (recId.isNotBlank()) {
                        linkedPayrollIdToDelete = recId
                        val rec = _payrollRecords.value.find { it.id == recId }
                        if (rec != null && rec.year in 2001L..2100L && rec.weekOfYear in 1L..53L) {
                            affectedPayrollWeek = rec.year to rec.weekOfYear
                        }
                        optimisticDeletedPayrollIds = optimisticDeletedPayrollIds + recId
                        optimisticUpsertedPayrollRecords = optimisticUpsertedPayrollRecords - recId
                        recomputePayrollRecords()
                    }
                }

                val mergedPlans = mergeOptimisticList(
                    basePlans,
                    _optimisticallyDeletedPlanIds.value,
                    _optimisticallyUpsertedPlans.value,
                    { it.id },
                    PLAN_COMPARATOR
                )
                val mergedContribs = mergeOptimisticList(
                    baseContributions,
                    _optimisticallyDeletedContributionIds.value,
                    _optimisticallyUpsertedContributions.value,
                    { it.id },
                    CONTRIBUTION_COMPARATOR
                )
                val linkedContrib = mergedContribs.find { it.id == linkedContribId }
                if (linkedContrib != null) {
                    val parentPlan = mergedPlans.find { it.id == linkedContrib.planId }
                    if (parentPlan != null) {
                        affectedPayrollWeek = affectedPayrollWeek
                            ?: PaymentPlan.parseAutoPayrollYearAndWeek(parentPlan.id)
                        val updatedTotalPaid = mergedContribs
                            .filter { it.planId == parentPlan.id && it.id != linkedContribId }
                            .sumOf { it.amount }
                            .coerceAtLeast(0.0)
                        val hasPending = updatedTotalPaid < parentPlan.totalAmount - 0.009
                        val nextStatus = when {
                            hasPending -> PaymentPlanStatus.ACTIVE.name
                            parentPlan.status == PaymentPlanStatus.PAID.name -> PaymentPlanStatus.PAID.name
                            else -> PaymentPlanStatus.COMPLETED.name
                        }
                        val upPlan = parentPlan.copy(
                            paidAmount = updatedTotalPaid,
                            status = nextStatus,
                            paidAtMillis = if (hasPending) 0L else parentPlan.paidAtMillis,
                            paidFromAccountId = if (hasPending) "" else parentPlan.paidFromAccountId,
                            paidFromAccountName = if (hasPending) "" else parentPlan.paidFromAccountName
                        )
                        updatedPlanForSync = upPlan
                        linkedContribDeleteSpec = Triple(parentPlan, linkedContribId, updatedTotalPaid)
                        _optimisticallyDeletedContributionIds.update { it + linkedContribId }
                        _optimisticallyUpsertedContributions.update { it - linkedContribId }
                        _optimisticallyUpsertedPlans.update { it + (upPlan.id to upPlan) }
                    }
                }

                val empWithAdvance = _employees.value.find { emp ->
                    emp.advances.any { it.id == linkedContribId }
                }
                if (empWithAdvance != null) {
                    val updatedEmp = empWithAdvance.withRemovedAdvance(linkedContribId)
                    updatedEmployeeForSync = updatedEmp
                    optimisticDeletedEmployeeIds = optimisticDeletedEmployeeIds - updatedEmp.id
                    optimisticUpsertedEmployees = optimisticUpsertedEmployees + (updatedEmp.id to updatedEmp)
                    val idx = remoteEmployees.indexOfFirst { it.id == updatedEmp.id }
                    remoteEmployees = if (idx >= 0) {
                        remoteEmployees.toMutableList().apply { set(idx, updatedEmp) }
                    } else {
                        remoteEmployees + updatedEmp
                    }
                    recomputeEmployees()
                }
            }

            refreshDashboardStateImmediate(deferPatternsToBackground = true)
        }
        postBanner("Registro eliminado")

        launchSyncTask {
            val result = repository.deleteTransaction(transaction)
            if (result.isSuccess) {
                commitAndReleaseTempTransactions(deletedIds = idsToDelete)
            } else {
                if (idsToDelete.isNotEmpty()) {
                    _optimisticallyDeletedTxIds.update { it - idsToDelete }
                    refreshDashboardStateImmediate(deferPatternsToBackground = true)
                }
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al eliminar")
            }
            linkedPayrollIdToDelete?.let { recId ->
                repository.deletePayrollRecord(recId)
            }
            linkedContribDeleteSpec?.let { (plan, contribId, newTotalPaid) ->
                val res = repository.deletePaymentContribution(plan, contribId, newTotalPaid)
                if (res.isSuccess) {
                    updatedPlanForSync?.let { commitAndReleaseTempPlans(upserted = mapOf(it.id to it)) }
                    commitAndReleaseTempContributions(deletedIds = setOf(contribId))
                }
            }
            updatedEmployeeForSync?.let { emp ->
                repository.saveEmployee(emp)
            }
            affectedPayrollWeek?.let { (y, w) ->
                syncWeeklyPayrollPaymentPlan(y, w, allowCreateIfMissing = false)
            }
        }
    }

    fun deleteTransactionsBatch(transactions: List<LedgerTransaction>) {
        val uniqueTxs = transactions.filter { it.id.isNotBlank() }.distinctBy { it.id }
        if (uniqueTxs.isEmpty()) return
        if (uniqueTxs.size == 1) {
            deleteTransaction(uniqueTxs.first())
            return
        }

        val idsToDelete = buildSet {
            uniqueTxs.forEach { tx ->
                add(tx.id)
                if (tx.linkedExpenseId.isNotBlank()) add(tx.linkedExpenseId)
            }
        }
        val linkedPayrollIdsToDelete = mutableListOf<String>()
        val linkedContribDeleteSpecs = mutableListOf<Pair<PaymentPlan, String>>()
        val updatedPlansForSync = mutableMapOf<String, PaymentPlan>()
        val updatedEmployeesForSync = mutableMapOf<String, EmployeeRecord>()
        val affectedPayrollWeeks = mutableSetOf<Pair<Long, Long>>()

        synchronized(stateLock) {
            if (idsToDelete.isNotEmpty()) {
                _optimisticallyDeletedTxIds.update { it + idsToDelete }
                _optimisticallyUpsertedTxs.update { it - idsToDelete }
            }

            val payTxIds = uniqueTxs.map { it.id }.filter { it.startsWith("tx_pay_") }
            if (payTxIds.isNotEmpty()) {
                var payrollChanged = false
                var employeesChanged = false
                val linkedContribIds = payTxIds.map { it.removePrefix("tx_pay_") }.toSet()

                linkedContribIds.forEach { linkedContribId ->
                    if (linkedContribId.startsWith("liq_")) {
                        val recId = linkedContribId.removePrefix("liq_")
                        if (recId.isNotBlank()) {
                            linkedPayrollIdsToDelete.add(recId)
                            val rec = _payrollRecords.value.find { it.id == recId }
                            if (rec != null && rec.year in 2001L..2100L && rec.weekOfYear in 1L..53L) {
                                affectedPayrollWeeks.add(rec.year to rec.weekOfYear)
                            }
                            optimisticDeletedPayrollIds = optimisticDeletedPayrollIds + recId
                            optimisticUpsertedPayrollRecords = optimisticUpsertedPayrollRecords - recId
                            payrollChanged = true
                        }
                    }
                }
                if (payrollChanged) {
                    recomputePayrollRecords()
                }

                val mergedPlans = mergeOptimisticList(
                    basePlans,
                    _optimisticallyDeletedPlanIds.value,
                    _optimisticallyUpsertedPlans.value,
                    { it.id },
                    PLAN_COMPARATOR
                )
                val mergedContribs = mergeOptimisticList(
                    baseContributions,
                    _optimisticallyDeletedContributionIds.value,
                    _optimisticallyUpsertedContributions.value,
                    { it.id },
                    CONTRIBUTION_COMPARATOR
                )
                val matchedContribs = mergedContribs.filter { it.id in linkedContribIds }
                if (matchedContribs.isNotEmpty()) {
                    val deletedContribIdSet = matchedContribs.map { it.id }.toSet()
                    matchedContribs.groupBy { it.planId }.forEach { (planId, planContribs) ->
                        val parentPlan = mergedPlans.find { it.id == planId } ?: return@forEach
                        PaymentPlan.parseAutoPayrollYearAndWeek(parentPlan.id)?.let {
                            affectedPayrollWeeks.add(it)
                        }
                        val updatedTotalPaid = mergedContribs
                            .filter { it.planId == parentPlan.id && it.id !in deletedContribIdSet }
                            .sumOf { it.amount }
                            .coerceAtLeast(0.0)
                        val hasPending = updatedTotalPaid < parentPlan.totalAmount - 0.009
                        val nextStatus = when {
                            hasPending -> PaymentPlanStatus.ACTIVE.name
                            parentPlan.status == PaymentPlanStatus.PAID.name -> PaymentPlanStatus.PAID.name
                            else -> PaymentPlanStatus.COMPLETED.name
                        }
                        val upPlan = parentPlan.copy(
                            paidAmount = updatedTotalPaid,
                            status = nextStatus,
                            paidAtMillis = if (hasPending) 0L else parentPlan.paidAtMillis,
                            paidFromAccountId = if (hasPending) "" else parentPlan.paidFromAccountId,
                            paidFromAccountName = if (hasPending) "" else parentPlan.paidFromAccountName
                        )
                        updatedPlansForSync[upPlan.id] = upPlan
                        planContribs.forEach { contrib ->
                            linkedContribDeleteSpecs.add(parentPlan to contrib.id)
                        }
                        _optimisticallyUpsertedPlans.update { it + (upPlan.id to upPlan) }
                    }
                    _optimisticallyDeletedContributionIds.update { it + deletedContribIdSet }
                    _optimisticallyUpsertedContributions.update { it - deletedContribIdSet }
                }

                linkedContribIds.forEach { linkedContribId ->
                    val currentEmp = _employees.value.find { emp ->
                        val latest = updatedEmployeesForSync[emp.id] ?: emp
                        latest.advances.any { it.id == linkedContribId }
                    }
                    if (currentEmp != null) {
                        val baseEmp = updatedEmployeesForSync[currentEmp.id] ?: currentEmp
                        val updatedEmp = baseEmp.withRemovedAdvance(linkedContribId)
                        updatedEmployeesForSync[updatedEmp.id] = updatedEmp
                        optimisticDeletedEmployeeIds = optimisticDeletedEmployeeIds - updatedEmp.id
                        optimisticUpsertedEmployees = optimisticUpsertedEmployees + (updatedEmp.id to updatedEmp)
                        val idx = remoteEmployees.indexOfFirst { it.id == updatedEmp.id }
                        remoteEmployees = if (idx >= 0) {
                            remoteEmployees.toMutableList().apply { set(idx, updatedEmp) }
                        } else {
                            remoteEmployees + updatedEmp
                        }
                        employeesChanged = true
                    }
                }
                if (employeesChanged) {
                    recomputeEmployees()
                }
            }

            refreshDashboardStateImmediate(deferPatternsToBackground = true)
        }
        postBanner("${uniqueTxs.size} gastos eliminados")

        launchSyncTask {
            val result = repository.deleteTransactionsBatch(uniqueTxs)
            if (result.isSuccess) {
                commitAndReleaseTempTransactions(deletedIds = idsToDelete)
            } else {
                if (idsToDelete.isNotEmpty()) {
                    _optimisticallyDeletedTxIds.update { it - idsToDelete }
                    refreshDashboardStateImmediate(deferPatternsToBackground = true)
                }
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al eliminar gastos")
            }
            linkedPayrollIdsToDelete.forEach { recId ->
                repository.deletePayrollRecord(recId)
            }
            val succeededContribIds = mutableSetOf<String>()
            val succeededPlanIds = mutableSetOf<String>()
            linkedContribDeleteSpecs.forEach { (plan, contribId) ->
                val finalTotalPaid = updatedPlansForSync[plan.id]?.paidAmount ?: 0.0
                val res = repository.deletePaymentContribution(plan, contribId, finalTotalPaid)
                if (res.isSuccess) {
                    succeededContribIds.add(contribId)
                    succeededPlanIds.add(plan.id)
                }
            }
            if (succeededPlanIds.isNotEmpty()) {
                val upPlans = succeededPlanIds.mapNotNull { pid -> updatedPlansForSync[pid]?.let { pid to it } }.toMap()
                if (upPlans.isNotEmpty()) {
                    commitAndReleaseTempPlans(upserted = upPlans)
                }
            }
            if (succeededContribIds.isNotEmpty()) {
                commitAndReleaseTempContributions(deletedIds = succeededContribIds)
            }
            updatedEmployeesForSync.values.forEach { emp ->
                repository.saveEmployee(emp)
            }
            affectedPayrollWeeks.forEach { (y, w) ->
                syncWeeklyPayrollPaymentPlan(y, w, allowCreateIfMissing = false)
            }
        }
    }

    fun updateTransaction(transaction: LedgerTransaction) {
        val (year, week) = LedgerTransaction.computeYearAndWeek(transaction.dateMillis)
        val isPos = transaction.type == TransactionType.INCOME.name &&
            (transaction.categoryType == CategoryType.POS.name || transaction.posName.isNotBlank() || transaction.posId.isNotBlank())
        val resolvedCategoryType = when {
            isPos -> CategoryType.POS.name
            transaction.categoryType == CategoryType.INVESTMENT.name || transaction.productName.isNotBlank() || transaction.productId.isNotBlank() -> CategoryType.INVESTMENT.name
            transaction.categoryType.isNotBlank() -> transaction.categoryType
            else -> CategoryType.CUSTOM.name
        }
        val hasPosExpense = isPos && transaction.deductedExpenseAmount > 0.0
        val syncedExpenseId = if (hasPosExpense) {
            transaction.linkedExpenseId.ifBlank { UUID.randomUUID().toString() }
        } else {
            ""
        }
        val normalizedPosDetails = if (isPos) {
            val breakdown = transaction.parsePosPieceBreakdown(fallbackUnitPrice = transaction.posUnitPrice)
            val resolvedSold = transaction.gorditasSold.coerceAtLeast(0L)
            val resolvedDelivered = breakdown.deliveredPieces.coerceAtLeast(
                resolvedSold + breakdown.leftoverPieces + breakdown.lunchPieces
            )
            val sundaySupplier = if (SundayConsignmentCalculator.isSunday(transaction.dateMillis)) {
                SundayConsignmentCalculator.calculate(
                    soldPieces = resolvedSold,
                    leftoverPieces = breakdown.leftoverPieces
                ).supplierPayableAmount
            } else {
                0.0
            }
            val rebuilt = LedgerTransaction.formatPosDetailsTag(
                deliveredPieces = resolvedDelivered,
                leftoverPieces = breakdown.leftoverPieces,
                lunchPieces = breakdown.lunchPieces,
                soldPieces = resolvedSold,
                extraNotes = breakdown.userNotes,
                deductedExpenseAmount = if (hasPosExpense) transaction.deductedExpenseAmount else 0.0,
                deductedExpenseReason = if (hasPosExpense) transaction.linkedExpenseReason.trim() else "",
                sundaySupplierAmount = sundaySupplier
            )
            if (transaction.isFromWhatsApp && !rebuilt.contains("[WhatsApp]", ignoreCase = true)) {
                "[WhatsApp] $rebuilt".take(500)
            } else {
                rebuilt
            }
        } else {
            transaction.details
        }
        val normalizedPosReason = if (isPos) {
            val posTitle = transaction.posName.ifBlank { transaction.category }.ifBlank { "Punto de Venta" }
            "Venta PV: $posTitle (${transaction.gorditasSold.coerceAtLeast(0L)} pz)".take(200)
        } else {
            transaction.reason
        }
        val normalizedTx = transaction.copy(
            categoryType = resolvedCategoryType,
            year = year,
            weekOfYear = week,
            linkedExpenseId = syncedExpenseId,
            linkedExpenseReason = if (hasPosExpense) transaction.linkedExpenseReason.trim() else "",
            reason = normalizedPosReason,
            details = normalizedPosDetails
        )
        val syncedExpenseTx = if (hasPosExpense && syncedExpenseId.isNotBlank()) {
            val rawExpenseReason = normalizedTx.linkedExpenseReason.ifBlank {
                "Gasto PV (${normalizedTx.posName})"
            }
            val isTaxiExpense = rawExpenseReason.contains("taxi", ignoreCase = true)
            val expenseCategory = if (isTaxiExpense) {
                "Transporte"
            } else {
                "POS: ${normalizedTx.posName.ifBlank { normalizedTx.category }}"
            }
            val expenseCategoryType = if (isTaxiExpense) CategoryType.CUSTOM.name else CategoryType.POS.name
            val expenseReason = if (isTaxiExpense) "Taxi" else rawExpenseReason
            LedgerTransaction(
                id = syncedExpenseId,
                userId = currentUserId,
                type = TransactionType.EXPENSE.name,
                dateMillis = normalizedTx.dateMillis,
                year = year,
                weekOfYear = week,
                category = expenseCategory,
                categoryType = expenseCategoryType,
                amount = normalizedTx.deductedExpenseAmount,
                grossAmount = normalizedTx.deductedExpenseAmount,
                deductedExpenseAmount = 0.0,
                gorditasSold = 0L,
                posId = normalizedTx.posId,
                posName = normalizedTx.posName,
                posUnitPrice = normalizedTx.posUnitPrice,
                linkedExpenseReason = expenseReason,
                linkedExpenseId = normalizedTx.id,
                paymentStatus = PaymentStatus.PAID.name,
                reason = expenseReason,
                details = "Gasto descontado del punto ${normalizedTx.posName} (${normalizedTx.gorditasSold} piezas vendidas)"
            )
        } else {
            null
        }

        val isLinkedPayrollTx = normalizedTx.id.startsWith("tx_pay_")
        val linkedContribId = if (isLinkedPayrollTx) normalizedTx.id.removePrefix("tx_pay_") else ""
        var linkedPlanForSync: PaymentPlan? = null
        var linkedUpdatedContribForSync: PaymentContribution? = null
        var linkedUpdatedPlanForSync: PaymentPlan? = null
        var linkedNewTotalPaid = 0.0
        var linkedPayrollRecordForSync: PayrollRecord? = null
        var linkedEmployeeForSync: EmployeeRecord? = null
        var affectedPayrollWeekForSync: Pair<Long, Long>? = null

        if (isLinkedPayrollTx && linkedContribId.isNotBlank()) {
            synchronized(stateLock) {
                val mergedPlans = mergeOptimisticList(
                    basePlans,
                    _optimisticallyDeletedPlanIds.value,
                    _optimisticallyUpsertedPlans.value,
                    { it.id },
                    PLAN_COMPARATOR
                )
                val mergedContribs = mergeOptimisticList(
                    baseContributions,
                    _optimisticallyDeletedContributionIds.value,
                    _optimisticallyUpsertedContributions.value,
                    { it.id },
                    CONTRIBUTION_COMPARATOR
                )
                val targetStatus = if (normalizedTx.paymentStatus == PaymentStatus.PENDING.name) {
                    ContributionStatus.EN_CAJA
                } else {
                    ContributionStatus.PAGADO
                }
                val existingContrib = mergedContribs.find { it.id == linkedContribId }
                if (existingContrib != null) {
                    val parentPlan = mergedPlans.find { it.id == existingContrib.planId }
                    if (parentPlan != null) {
                        affectedPayrollWeekForSync = PaymentPlan.parseAutoPayrollYearAndWeek(parentPlan.id)
                        val cleanHumanNote = normalizedTx.reason
                            .ifBlank { PaymentContribution.cleanStatusMarkers(existingContrib.note) }
                            .ifBlank { "Pago de nómina" }
                        val updatedNote = PaymentContribution.buildPayrollNote(
                            humanNote = cleanHumanNote,
                            status = targetStatus,
                            employeeId = existingContrib.payrollEmployeeId.takeIf { it.isNotBlank() },
                            movementType = existingContrib.payrollMovementType
                        )
                        val updatedContrib = existingContrib.copy(
                            amount = normalizedTx.amount.coerceAtLeast(0.01),
                            dateMillis = normalizedTx.dateMillis,
                            note = updatedNote
                        ).withContributionStatus(
                            status = targetStatus,
                            targetAccountId = existingContrib.accountId,
                            targetAccountName = existingContrib.accountName
                        )
                        val newTotalPaid = mergedContribs
                            .filter { it.planId == parentPlan.id }
                            .sumOf { if (it.id == linkedContribId) updatedContrib.amount else it.amount }
                            .coerceAtLeast(0.0)
                        val hasPending = newTotalPaid < parentPlan.totalAmount - 0.009
                        val nextPlanStatus = when {
                            hasPending -> PaymentPlanStatus.ACTIVE.name
                            parentPlan.status == PaymentPlanStatus.PAID.name -> PaymentPlanStatus.PAID.name
                            else -> PaymentPlanStatus.COMPLETED.name
                        }
                        val upPlan = parentPlan.copy(
                            paidAmount = newTotalPaid,
                            status = nextPlanStatus,
                            paidAtMillis = if (hasPending) 0L else parentPlan.paidAtMillis,
                            paidFromAccountId = if (hasPending) "" else parentPlan.paidFromAccountId,
                            paidFromAccountName = if (hasPending) "" else parentPlan.paidFromAccountName
                        )
                        linkedPlanForSync = parentPlan
                        linkedUpdatedContribForSync = updatedContrib
                        linkedUpdatedPlanForSync = upPlan
                        linkedNewTotalPaid = newTotalPaid
                        _optimisticallyUpsertedContributions.update { it + (updatedContrib.id to updatedContrib) }
                        _optimisticallyUpsertedPlans.update { it + (upPlan.id to upPlan) }
                    }
                }

                if (linkedContribId.startsWith("liq_")) {
                    val recId = linkedContribId.removePrefix("liq_")
                    val existingRec = _payrollRecords.value.find { it.id == recId }
                    if (existingRec != null) {
                        val updatedRec = existingRec.copy(
                            netAmount = normalizedTx.amount.coerceAtLeast(0.0),
                            netPay = normalizedTx.amount.coerceAtLeast(0.0),
                            paidAtMillis = normalizedTx.dateMillis,
                            status = normalizedTx.paymentStatus,
                            paymentStatus = normalizedTx.paymentStatus
                        ).normalized()
                        linkedPayrollRecordForSync = updatedRec
                        affectedPayrollWeekForSync = affectedPayrollWeekForSync
                            ?: (if (updatedRec.year in 2001L..2100L && updatedRec.weekOfYear in 1L..53L) {
                                updatedRec.year to updatedRec.weekOfYear
                            } else null)
                        optimisticDeletedPayrollIds = optimisticDeletedPayrollIds - updatedRec.id
                        optimisticUpsertedPayrollRecords = optimisticUpsertedPayrollRecords + (updatedRec.id to updatedRec)
                        recomputePayrollRecords()
                    }
                }

                val empWithAdv = _employees.value.find { emp ->
                    emp.advances.any { it.id == linkedContribId }
                }
                if (empWithAdv != null) {
                    val oldAdv = empWithAdv.advances.first { it.id == linkedContribId }
                    val cleanAdvReason = normalizedTx.reason
                        .removePrefix("Adelanto:")
                        .removePrefix("Adelanto de nómina:")
                        .trim()
                        .ifBlank { oldAdv.reason }
                        .replace("|", " ")
                        .replace("~", " ")
                        .take(80)
                    val (advY, advW) = LedgerTransaction.computeYearAndWeek(normalizedTx.dateMillis)
                    val updatedAdv = oldAdv.copy(
                        amount = normalizedTx.amount.coerceAtLeast(0.0),
                        dateMillis = normalizedTx.dateMillis,
                        reason = cleanAdvReason,
                        year = advY,
                        weekOfYear = advW
                    )
                    val updatedEmp = empWithAdv.withAddedAdvance(updatedAdv)
                    linkedEmployeeForSync = updatedEmp
                    optimisticDeletedEmployeeIds = optimisticDeletedEmployeeIds - updatedEmp.id
                    optimisticUpsertedEmployees = optimisticUpsertedEmployees + (updatedEmp.id to updatedEmp)
                    val idx = remoteEmployees.indexOfFirst { it.id == updatedEmp.id }
                    remoteEmployees = if (idx >= 0) {
                        remoteEmployees.toMutableList().apply { set(idx, updatedEmp) }
                    } else {
                        remoteEmployees + updatedEmp
                    }
                    recomputeEmployees()
                }
            }
        }

        val previousLinkedExpenseId = transaction.linkedExpenseId.takeIf { !hasPosExpense && it.isNotBlank() }
        if (previousLinkedExpenseId != null) {
            _optimisticallyDeletedTxIds.update { it + previousLinkedExpenseId }
        }

        val upsertedBatch = buildMap {
            if (normalizedTx.id.isNotBlank()) put(normalizedTx.id, normalizedTx)
            if (syncedExpenseTx != null) put(syncedExpenseId, syncedExpenseTx)
        }
        if (upsertedBatch.isNotEmpty()) {
            _optimisticallyUpsertedTxs.update { it + upsertedBatch }
            refreshDashboardStateImmediate(deferPatternsToBackground = true)
        }
        postBanner(
            if (isLinkedPayrollTx) "¡Gasto y registro de nómina actualizados!"
            else "¡Registro actualizado con éxito!"
        )

        launchSyncTask {
            val result = repository.updateTransaction(normalizedTx)
            if (result.isSuccess) {
                if (upsertedBatch.isNotEmpty()) {
                    commitAndReleaseTempTransactions(upserted = upsertedBatch)
                }
                if (previousLinkedExpenseId != null) {
                    commitAndReleaseTempTransactions(deletedIds = setOf(previousLinkedExpenseId))
                }
                val sPlan = linkedPlanForSync
                val sContrib = linkedUpdatedContribForSync
                if (sPlan != null && sContrib != null) {
                    val cRes = repository.updatePaymentContribution(
                        plan = sPlan,
                        updatedContribution = sContrib,
                        newTotalPaid = linkedNewTotalPaid
                    )
                    if (cRes.isSuccess) {
                        commitAndReleaseTempContributions(upserted = mapOf(sContrib.id to sContrib))
                        linkedUpdatedPlanForSync?.let { upP ->
                            commitAndReleaseTempPlans(upserted = mapOf(upP.id to upP))
                        }
                    }
                }
                linkedPayrollRecordForSync?.let { rec ->
                    repository.savePayrollRecord(rec)
                }
                linkedEmployeeForSync?.let { emp ->
                    repository.saveEmployee(emp)
                }
                affectedPayrollWeekForSync?.let { (y, w) ->
                    syncWeeklyPayrollPaymentPlan(y, w, allowCreateIfMissing = false)
                }
            } else {
                if (upsertedBatch.isNotEmpty()) {
                    _optimisticallyUpsertedTxs.update { it - upsertedBatch.keys }
                }
                if (previousLinkedExpenseId != null) {
                    _optimisticallyDeletedTxIds.update { it - previousLinkedExpenseId }
                }
                refreshDashboardStateImmediate(deferPatternsToBackground = true)
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al actualizar registro")
            }
        }
    }

    fun addCategory(name: String, type: TransactionType) {
        if (name.isBlank()) return
        val categoryId = UUID.randomUUID().toString()
        val optCat = LedgerCategory(id = categoryId, userId = currentUserId, name = name.trim(), type = type.name)
        _optimisticallyUpsertedCategories.update { it + (categoryId to optCat) }
        refreshDashboardStateImmediate()
        postBanner("¡Categoría '${name.trim()}' agregada!")

        launchSyncTask {
            val result = repository.addCategory(name, type, categoryId)
            if (result.isSuccess) {
                commitAndReleaseTempCategories(upserted = mapOf(categoryId to optCat))
            } else {
                _optimisticallyUpsertedCategories.update { it - categoryId }
                refreshDashboardStateImmediate()
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al agregar categoría")
            }
        }
    }

    fun updateCategory(category: LedgerCategory) {
        if (category.name.isBlank()) return
        if (category.id.isNotBlank()) {
            _optimisticallyUpsertedCategories.update { it + (category.id to category) }
            refreshDashboardStateImmediate()
        }
        postBanner("¡Categoría '${category.name.trim()}' actualizada!")

        launchSyncTask {
            val result = repository.updateCategory(category)
            if (result.isSuccess) {
                if (category.id.isNotBlank()) {
                    commitAndReleaseTempCategories(upserted = mapOf(category.id to category))
                }
            } else {
                _optimisticallyUpsertedCategories.update { it - category.id }
                refreshDashboardStateImmediate()
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al actualizar categoría")
            }
        }
    }

    fun deleteCategory(categoryId: String) {
        if (categoryId.isNotBlank()) {
            _optimisticallyDeletedCategoryIds.update { it + categoryId }
            _optimisticallyUpsertedCategories.update { it - categoryId }
            refreshDashboardStateImmediate()
        }
        postBanner("Categoría eliminada")

        launchSyncTask {
            val result = repository.deleteCategory(categoryId)
            if (result.isSuccess) {
                if (categoryId.isNotBlank()) {
                    commitAndReleaseTempCategories(deletedIds = setOf(categoryId))
                }
            } else {
                _optimisticallyDeletedCategoryIds.update { it - categoryId }
                refreshDashboardStateImmediate()
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al eliminar categoría")
            }
        }
    }

    fun addPointOfSale(
        name: String,
        sellingPrice: Double,
        isActive: Boolean = true,
        lunchPieces: Long = 0L
    ) {
        if (name.isBlank() || sellingPrice <= 0.0) return
        val safeLunch = lunchPieces.coerceIn(0L, 50L)
        val posId = UUID.randomUUID().toString()
        val optPos = PointOfSale(
            id = posId,
            userId = currentUserId,
            name = name.trim(),
            sellingPrice = sellingPrice,
            lunchPieces = safeLunch,
            isActive = isActive
        )
        _optimisticallyUpsertedPos.update { it + (posId to optPos) }
        refreshDashboardStateImmediate()
        postBanner("¡Punto de Venta '${name.trim()}' ($${formatAmount(sellingPrice)}/gordita) agregado!")

        launchSyncTask {
            val result = repository.addPointOfSale(name, sellingPrice, isActive, posId, safeLunch)
            if (result.isSuccess) {
                commitAndReleaseTempPos(upserted = mapOf(posId to optPos))
            } else {
                _optimisticallyUpsertedPos.update { it - posId }
                refreshDashboardStateImmediate()
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al agregar Punto de Venta")
            }
        }
    }

    fun updatePointOfSale(pos: PointOfSale) {
        if (pos.name.isBlank() || pos.sellingPrice <= 0.0) return
        val normalizedPos = pos.copy(
            userId = pos.userId.ifBlank { currentUserId },
            name = pos.name.trim(),
            lunchPieces = pos.lunchPieces.coerceIn(0L, 50L)
        )
        if (normalizedPos.id.isNotBlank()) {
            synchronized(stateLock) {
                _optimisticallyDeletedPosIds.value = _optimisticallyDeletedPosIds.value - normalizedPos.id
                _optimisticallyUpsertedPos.value = _optimisticallyUpsertedPos.value + (normalizedPos.id to normalizedPos)
                val existingIdx = basePos.indexOfFirst { it.id == normalizedPos.id }
                basePos = if (existingIdx >= 0) {
                    basePos.toMutableList().apply { set(existingIdx, normalizedPos) }
                } else {
                    basePos + normalizedPos
                }
                refreshDashboardStateImmediate()
            }
        }
        postBanner(
            if (normalizedPos.isActive) {
                "¡Punto de Venta '${normalizedPos.name}' activo!"
            } else {
                "¡Punto de Venta '${normalizedPos.name}' marcado como inactivo!"
            }
        )

        launchSyncTask {
            val result = repository.updatePointOfSale(normalizedPos)
            if (result.isSuccess) {
                if (normalizedPos.id.isNotBlank()) {
                    commitAndReleaseTempPos(upserted = mapOf(normalizedPos.id to normalizedPos))
                }
            } else {
                _optimisticallyUpsertedPos.update { it - normalizedPos.id }
                refreshDashboardStateImmediate()
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al actualizar Punto de Venta")
            }
        }
    }

    fun deletePointOfSale(posId: String) {
        if (posId.isNotBlank()) {
            _optimisticallyDeletedPosIds.update { it + posId }
            _optimisticallyUpsertedPos.update { it - posId }
            refreshDashboardStateImmediate()
        }
        postBanner("Punto de Venta eliminado")

        launchSyncTask {
            val result = repository.deletePointOfSale(posId)
            if (result.isSuccess) {
                if (posId.isNotBlank()) {
                    commitAndReleaseTempPos(deletedIds = setOf(posId))
                }
            } else {
                if (posId.isNotBlank()) {
                    _optimisticallyDeletedPosIds.update { it - posId }
                    refreshDashboardStateImmediate()
                }
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al eliminar Punto de Venta")
            }
        }
    }

    fun addInvestmentProduct(
        name: String,
        unit: String,
        pricePerUnit: Double,
        category: String = "Inversión"
    ) {
        val isFreeSale = InvestmentProduct.isFreeSaleUnit(unit)
        val cleanPrice = if (isFreeSale) pricePerUnit.coerceAtLeast(0.0) else pricePerUnit
        if (name.isBlank() || (!isFreeSale && cleanPrice <= 0.0) || cleanPrice < 0.0) return
        val unitEs = if (isFreeSale) "venta_libre" else translateUnitToSpanish(unit)
        val cleanCategory = category.trim().ifBlank { "Inversión" }
        val prodId = UUID.randomUUID().toString()
        val optProd = InvestmentProduct(
            id = prodId,
            userId = currentUserId,
            name = name.trim(),
            unit = unitEs,
            pricePerUnit = cleanPrice,
            category = cleanCategory
        )
        _optimisticallyUpsertedProducts.update { it + (prodId to optProd) }
        refreshDashboardStateImmediate()
        val unitBadge = if (isFreeSale) "Venta libre" else "$${formatAmount(cleanPrice)}/$unitEs"
        postBanner("¡Producto '${name.trim()}' ($unitBadge • $cleanCategory) agregado!")

        launchSyncTask {
            val result = repository.addInvestmentProduct(name, unitEs, cleanPrice, cleanCategory, prodId)
            if (result.isSuccess) {
                commitAndReleaseTempProducts(upserted = mapOf(prodId to optProd))
            } else {
                _optimisticallyUpsertedProducts.update { it - prodId }
                refreshDashboardStateImmediate()
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al agregar producto")
            }
        }
    }

    fun updateInvestmentProduct(product: InvestmentProduct) {
        val isFreeSale = InvestmentProduct.isFreeSaleUnit(product.unit)
        val cleanPrice = if (isFreeSale) product.pricePerUnit.coerceAtLeast(0.0) else product.pricePerUnit
        if (product.name.isBlank() || (!isFreeSale && cleanPrice <= 0.0) || cleanPrice < 0.0) return
        val unitEs = if (isFreeSale) "venta_libre" else translateUnitToSpanish(product.unit)
        val normalizedProduct = product.copy(
            unit = unitEs,
            pricePerUnit = cleanPrice,
            category = product.category.trim().ifBlank { "Inversión" }
        )
        if (normalizedProduct.id.isNotBlank()) {
            _optimisticallyUpsertedProducts.update { it + (normalizedProduct.id to normalizedProduct) }
            refreshDashboardStateImmediate()
        }
        postBanner("¡Producto '${product.name.trim()}' actualizado!")

        launchSyncTask {
            val result = repository.updateInvestmentProduct(normalizedProduct)
            if (result.isSuccess) {
                if (normalizedProduct.id.isNotBlank()) {
                    commitAndReleaseTempProducts(upserted = mapOf(normalizedProduct.id to normalizedProduct))
                }
            } else {
                _optimisticallyUpsertedProducts.update { it - normalizedProduct.id }
                refreshDashboardStateImmediate()
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al actualizar producto")
            }
        }
    }

    fun deleteInvestmentProduct(productId: String) {
        if (productId.isNotBlank()) {
            _optimisticallyDeletedProductIds.update { it + productId }
            _optimisticallyUpsertedProducts.update { it - productId }
            refreshDashboardStateImmediate()
        }
        postBanner("Producto eliminado")

        launchSyncTask {
            val result = repository.deleteInvestmentProduct(productId)
            if (result.isSuccess) {
                if (productId.isNotBlank()) {
                    commitAndReleaseTempProducts(deletedIds = setOf(productId))
                }
            } else {
                if (productId.isNotBlank()) {
                    _optimisticallyDeletedProductIds.update { it - productId }
                    refreshDashboardStateImmediate()
                }
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al eliminar producto")
            }
        }
    }

    fun createProductAndSaveQuickExpense(
        dateMillis: Long,
        productName: String,
        unit: String,
        pricePerUnit: Double,
        quantity: Double,
        paymentStatus: PaymentStatus,
        details: String,
        category: String = "Inversión"
    ) {
        val cleanName = productName.trim()
        val isFreeSale = InvestmentProduct.isFreeSaleUnit(unit)
        val cleanPrice = if (isFreeSale) pricePerUnit.coerceAtLeast(0.0) else pricePerUnit
        if (cleanName.isBlank() || (!isFreeSale && cleanPrice <= 0.0) || cleanPrice < 0.0 || quantity <= 0.0) return
        val unitEs = if (isFreeSale) "venta_libre" else translateUnitToSpanish(unit)
        val cleanCategory = category.trim().ifBlank { "Inversión" }
        val newId = UUID.randomUUID().toString()
        val createdProduct = InvestmentProduct(
            id = newId,
            userId = currentUserId,
            name = cleanName,
            unit = unitEs,
            pricePerUnit = cleanPrice,
            category = cleanCategory
        )
        _optimisticallyUpsertedProducts.update { it + (newId to createdProduct) }
        refreshDashboardStateImmediate()
        saveInvestmentExpense(
            dateMillis = dateMillis,
            product = createdProduct,
            quantity = quantity,
            paymentStatus = paymentStatus,
            details = details
        )
        launchSyncTask {
            val productResult = repository.addInvestmentProduct(cleanName, unitEs, cleanPrice, cleanCategory, newId)
            if (productResult.isSuccess) {
                commitAndReleaseTempProducts(upserted = mapOf(newId to createdProduct))
            } else {
                _optimisticallyUpsertedProducts.update { it - newId }
                refreshDashboardStateImmediate()
                postBanner(productResult.exceptionOrNull()?.localizedMessage ?: "Error al crear producto")
            }
        }
    }

    // --- PAYMENT PLAN ("PLAN DE PAGOS") ACTIONS ---

    fun createPaymentPlan(
        name: String,
        startDateMillis: Long,
        dueDateMillis: Long,
        isRecurring: Boolean,
        frequency: PaymentPlanFrequency,
        totalInstallments: Int,
        paymentAmount: Double,
        minimumContributionAmount: Double = 0.0,
        flexibleFrequency: FlexiblePaymentFrequency = FlexiblePaymentFrequency.NONE,
        flexibleWeekStartDayOfWeek: Int? = null
    ) {
        val cleanName = name.trim()
        if (cleanName.isBlank() || paymentAmount <= 0.0) return

        val isFlexibleMinMode = minimumContributionAmount > 0.0
        val effectiveInstallments = if (!isFlexibleMinMode && isRecurring) totalInstallments.coerceIn(1, 240) else 1
        val isRecurringPlan = !isFlexibleMinMode && isRecurring
        val effectiveFrequency = when {
            isFlexibleMinMode -> flexibleFrequency.toPlanFrequency()
            isRecurringPlan && frequency != PaymentPlanFrequency.NONE -> frequency
            else -> PaymentPlanFrequency.NONE
        }
        val resolvedWeekStart = flexibleWeekStartDayOfWeek ?: if (
            flexibleFrequency == FlexiblePaymentFrequency.WEEKLY &&
            PaymentPlan.isCadenaDeOroPlanName(cleanName)
        ) {
            Calendar.SATURDAY
        } else {
            null
        }
        val groupId = if (isFlexibleMinMode) {
            PaymentPlan.encodeFlexibleMinimumGroupId(
                minAmount = minimumContributionAmount,
                uniqueId = UUID.randomUUID().toString(),
                frequency = flexibleFrequency,
                weekStartDayOfWeek = resolvedWeekStart
            )
        } else {
            "grp_${UUID.randomUUID()}"
        }

        val normalizedStart = PaymentPlan.normalizeCalendarDateMillis(startDateMillis)
        val normalizedDue = PaymentPlan.normalizeCalendarDateMillis(dueDateMillis)

        val plansToCreate = (1..effectiveInstallments).map { idx ->
            val installmentDue = PaymentPlan.advanceDateByFrequency(normalizedDue, effectiveFrequency, idx - 1)
            val installmentStart = if (idx == 1) {
                normalizedStart
            } else {
                val prevDue = PaymentPlan.advanceDateByFrequency(normalizedDue, effectiveFrequency, idx - 2)
                val nextDay = Calendar.getInstance().apply {
                    timeInMillis = prevDue
                    add(Calendar.DAY_OF_YEAR, 1)
                }.timeInMillis
                nextDay.coerceAtMost(installmentDue)
            }

            PaymentPlan(
                id = "plan_${UUID.randomUUID()}",
                userId = currentUserId,
                name = cleanName,
                displayLabel = if (isRecurringPlan && effectiveInstallments > 1) {
                    PaymentPlan.formatInstallmentLabel(cleanName, idx, effectiveInstallments)
                } else {
                    cleanName
                },
                groupId = groupId,
                startDateMillis = installmentStart,
                dueDateMillis = installmentDue,
                isRecurring = isRecurringPlan && effectiveInstallments > 1,
                frequency = effectiveFrequency.name,
                installmentNumber = idx.toLong(),
                totalInstallments = effectiveInstallments.toLong(),
                totalAmount = paymentAmount,
                paidAmount = 0.0,
                status = PaymentPlanStatus.ACTIVE.name
            )
        }

        val optimisticPlansMap = plansToCreate.associateBy { it.id }
        _optimisticallyUpsertedPlans.update { it + optimisticPlansMap }
        refreshDashboardStateImmediate()
        val flexFreqBadge = if (flexibleFrequency != FlexiblePaymentFrequency.NONE) {
            " • ${flexibleFrequency.shortLabel}"
        } else {
            ""
        }
        postBanner(
            when {
                isFlexibleMinMode -> "¡Plan de abono libre '$cleanName' (mín. $${formatAmount(minimumContributionAmount)}$flexFreqBadge) creado con éxito!"
                effectiveInstallments > 1 -> "¡Plan '$cleanName' ($effectiveInstallments pagos) creado con éxito!"
                else -> "¡Plan de pago '$cleanName' creado con éxito!"
            }
        )

        launchSyncTask {
            val result = repository.createPaymentPlansBatch(plansToCreate)
            if (result.isSuccess) {
                commitAndReleaseTempPlans(upserted = optimisticPlansMap)
            } else {
                _optimisticallyUpsertedPlans.update { it - optimisticPlansMap.keys }
                refreshDashboardStateImmediate()
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al crear el plan de pagos")
            }
        }
    }

    fun deletePaymentPlan(planId: String, contributionIds: List<String> = emptyList()) {
        val contribSet = contributionIds.filter { it.isNotBlank() }.toSet()
        if (planId.isNotBlank()) {
            if (PaymentPlan.isAutoPayrollPlanId(planId)) {
                AppOperationalPreferences.markAutoPayrollPlanDismissed(planId)
            }
            _optimisticallyDeletedPlanIds.update { it + planId }
            _optimisticallyUpsertedPlans.update { it - planId }
        }
        if (contribSet.isNotEmpty()) {
            _optimisticallyDeletedContributionIds.update { it + contribSet }
            _optimisticallyUpsertedContributions.update { it - contribSet }
        }
        refreshDashboardStateImmediate()
        postBanner("Plan de pago eliminado")

        launchSyncTask {
            val result = repository.deletePaymentPlan(planId, contributionIds)
            if (result.isSuccess) {
                if (planId.isNotBlank()) {
                    commitAndReleaseTempPlans(deletedIds = setOf(planId))
                }
                if (contribSet.isNotEmpty()) {
                    commitAndReleaseTempContributions(deletedIds = contribSet)
                }
            } else {
                if (planId.isNotBlank()) {
                    _optimisticallyDeletedPlanIds.update { it - planId }
                }
                if (contribSet.isNotEmpty()) {
                    _optimisticallyDeletedContributionIds.update { it - contribSet }
                }
                refreshDashboardStateImmediate()
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al eliminar el plan")
            }
        }
    }

    fun deletePaymentPlanSeries(plans: List<PaymentPlanUiModel>) {
        if (plans.isEmpty()) return
        val planIds = plans.map { it.plan.id }.filter { it.isNotBlank() }.toSet()
        val contribIds = plans.flatMap { planUi -> planUi.contributions.map { it.id } }
            .filter { it.isNotBlank() }
            .toSet()

        if (planIds.isNotEmpty()) {
            _optimisticallyDeletedPlanIds.update { it + planIds }
            _optimisticallyUpsertedPlans.update { it - planIds }
        }
        if (contribIds.isNotEmpty()) {
            _optimisticallyDeletedContributionIds.update { it + contribIds }
            _optimisticallyUpsertedContributions.update { it - contribIds }
        }
        refreshDashboardStateImmediate()
        postBanner("Cuenta global y pagos vinculados eliminados (${planIds.size})")

        launchSyncTask {
            var anyFailed = false
            val deletedPlanIds = mutableSetOf<String>()
            val deletedContribIds = mutableSetOf<String>()

            plans.forEach { planUi ->
                val pId = planUi.plan.id
                val pContribs = planUi.contributions.map { it.id }.filter { it.isNotBlank() }
                if (pId.isNotBlank()) {
                    val result = repository.deletePaymentPlan(pId, pContribs)
                    if (result.isSuccess) {
                        deletedPlanIds.add(pId)
                        deletedContribIds.addAll(pContribs)
                    } else {
                        anyFailed = true
                    }
                }
            }

            if (deletedPlanIds.isNotEmpty()) {
                commitAndReleaseTempPlans(deletedIds = deletedPlanIds)
            }
            if (deletedContribIds.isNotEmpty()) {
                commitAndReleaseTempContributions(deletedIds = deletedContribIds)
            }

            if (anyFailed) {
                val failedPlanIds = planIds - deletedPlanIds
                val failedContribIds = contribIds - deletedContribIds
                if (failedPlanIds.isNotEmpty()) {
                    _optimisticallyDeletedPlanIds.update { it - failedPlanIds }
                }
                if (failedContribIds.isNotEmpty()) {
                    _optimisticallyDeletedContributionIds.update { it - failedContribIds }
                }
                refreshDashboardStateImmediate()
                postBanner("Algunos pagos vinculados no pudieron eliminarse")
            }
        }
    }

    fun updatePaymentPlanDetails(
        planUi: PaymentPlanUiModel,
        newStartDateMillis: Long,
        newDueDateMillis: Long,
        newTotalAmount: Double,
        newMinimumContributionAmount: Double = 0.0,
        newFlexibleFrequency: FlexiblePaymentFrequency? = null,
        newFlexibleWeekStartDayOfWeek: Int? = null
    ) {
        if (newTotalAmount <= 0.0) return
        val normalizedStart = PaymentPlan.normalizeCalendarDateMillis(newStartDateMillis)
        val normalizedDue = PaymentPlan.normalizeCalendarDateMillis(newDueDateMillis)
        val hasPendingBalance = planUi.paidAmount < newTotalAmount - 0.009
        val nextStatus = when {
            hasPendingBalance -> PaymentPlanStatus.ACTIVE.name
            planUi.plan.status == PaymentPlanStatus.PAID.name -> PaymentPlanStatus.PAID.name
            else -> PaymentPlanStatus.COMPLETED.name
        }
        val updatedGroupId = if (
            planUi.plan.isFlexibleMinimumPlan &&
            (newMinimumContributionAmount > 0.0 || newFlexibleFrequency != null || newFlexibleWeekStartDayOfWeek != null)
        ) {
            PaymentPlan.updateFlexibleMinimumGroupId(
                currentGroupId = planUi.plan.groupId,
                newMinAmount = newMinimumContributionAmount,
                newFrequency = newFlexibleFrequency,
                newWeekStartDayOfWeek = newFlexibleWeekStartDayOfWeek
            )
        } else {
            planUi.plan.groupId
        }
        val updatedPlan = planUi.plan.copy(
            groupId = updatedGroupId,
            startDateMillis = normalizedStart,
            dueDateMillis = normalizedDue,
            totalAmount = newTotalAmount,
            status = nextStatus,
            paidAtMillis = if (hasPendingBalance) 0L else planUi.plan.paidAtMillis,
            paidFromAccountId = if (hasPendingBalance) "" else planUi.plan.paidFromAccountId,
            paidFromAccountName = if (hasPendingBalance) "" else planUi.plan.paidFromAccountName
        )
        if (updatedPlan.id.isNotBlank()) {
            _optimisticallyUpsertedPlans.update { it + (updatedPlan.id to updatedPlan) }
            refreshDashboardStateImmediate()
        }
        val effectiveFreq = newFlexibleFrequency ?: planUi.plan.flexiblePaymentFrequency
        postBanner(
            if (planUi.plan.isFlexibleMinimumPlan && newMinimumContributionAmount > 0.0) {
                val freqSuffix = if (effectiveFreq != FlexiblePaymentFrequency.NONE) " • ${effectiveFreq.shortLabel}" else ""
                "¡Plan actualizado (mín. $${formatAmount(newMinimumContributionAmount)}$freqSuffix)!"
            } else {
                "¡Fechas y monto del plan actualizados!"
            }
        )

        launchSyncTask {
            val result = repository.updatePaymentPlanDetails(
                plan = planUi.plan,
                newStartDateMillis = newStartDateMillis,
                newDueDateMillis = newDueDateMillis,
                newTotalAmount = newTotalAmount,
                currentPaidAmount = planUi.paidAmount,
                newMinimumContributionAmount = newMinimumContributionAmount,
                newFlexibleFrequency = newFlexibleFrequency,
                newFlexibleWeekStartDayOfWeek = newFlexibleWeekStartDayOfWeek
            )
            if (result.isSuccess) {
                if (updatedPlan.id.isNotBlank()) {
                    commitAndReleaseTempPlans(upserted = mapOf(updatedPlan.id to updatedPlan))
                }
            } else {
                if (updatedPlan.id.isNotBlank()) {
                    _optimisticallyUpsertedPlans.update { it - updatedPlan.id }
                    refreshDashboardStateImmediate()
                }
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al actualizar el plan de pago")
            }
        }
    }

    fun updatePaymentPlanWalletFolderSlot(
        planUi: PaymentPlanUiModel,
        folderSlot: String
    ) {
        val plan = planUi.plan
        if (plan.id.isBlank()) return
        val normalizedSlot = PaymentPlan.normalizeWalletFolderSlot(folderSlot)
        if (plan.normalizedWalletFolderSlot == normalizedSlot) return

        if (normalizedSlot.isNotEmpty()) {
            sessionManuallyAssignedFolderPlanIds.add(plan.id)
            autoReleasedStaleFolderPlanIds.remove(plan.id)
        } else {
            sessionManuallyAssignedFolderPlanIds.remove(plan.id)
        }

        val updatedPlan = plan.copy(walletFolderSlot = normalizedSlot)
        _optimisticallyUpsertedPlans.update { it + (updatedPlan.id to updatedPlan) }
        refreshDashboardStateImmediate()

        val shortName = plan.displayLabel.replace(" & [", " [")
        postBanner(
            if (normalizedSlot.isNotEmpty()) {
                "Etiqueta $normalizedSlot asignada a $shortName"
            } else {
                "Etiqueta de carpeta quitada de $shortName"
            }
        )

        launchSyncTask {
            val result = repository.updatePaymentPlanWalletFolderSlot(
                planId = plan.id,
                folderSlot = normalizedSlot
            )
            if (result.isSuccess) {
                commitAndReleaseTempPlans(upserted = mapOf(updatedPlan.id to updatedPlan))
            } else {
                _optimisticallyUpsertedPlans.update { it - updatedPlan.id }
                refreshDashboardStateImmediate()
                postBanner(
                    result.exceptionOrNull()?.localizedMessage
                        ?: "Error al guardar la etiqueta de carpeta"
                )
            }
        }
    }

    fun updatePaymentPlansWalletFolderSlot(
        plans: List<PaymentPlanUiModel>,
        folderSlot: String,
        groupLabel: String = "Grupo"
    ) {
        val validPlans = plans.map { it.plan }.filter { it.id.isNotBlank() }.distinctBy { it.id }
        if (validPlans.isEmpty()) return
        val normalizedSlot = PaymentPlan.normalizeWalletFolderSlot(folderSlot)
        if (normalizedSlot.isNotEmpty()) {
            validPlans.forEach { plan ->
                sessionManuallyAssignedFolderPlanIds.add(plan.id)
                autoReleasedStaleFolderPlanIds.remove(plan.id)
            }
        } else {
            validPlans.forEach { plan ->
                sessionManuallyAssignedFolderPlanIds.remove(plan.id)
            }
        }
        val updatedMap = validPlans.associate { plan ->
            plan.id to plan.copy(walletFolderSlot = normalizedSlot)
        }
        _optimisticallyUpsertedPlans.update { it + updatedMap }
        refreshDashboardStateImmediate()

        val displayGroup = groupLabel.trim().ifBlank { "Grupo" }
        postBanner(
            if (normalizedSlot.isNotEmpty()) {
                "Etiqueta $normalizedSlot asignada a $displayGroup (${validPlans.size})"
            } else {
                "Etiqueta de carpeta quitada de $displayGroup (${validPlans.size})"
            }
        )

        launchSyncTask {
            val result = repository.updatePaymentPlansWalletFolderSlot(
                planIds = validPlans.map { it.id },
                folderSlot = normalizedSlot
            )
            if (result.isSuccess) {
                commitAndReleaseTempPlans(upserted = updatedMap)
            } else {
                _optimisticallyUpsertedPlans.update { it - updatedMap.keys }
                refreshDashboardStateImmediate()
                postBanner(
                    result.exceptionOrNull()?.localizedMessage
                        ?: "Error al guardar la etiqueta de carpeta"
                )
            }
        }
    }

    fun renamePaymentPlanSeries(
        plans: List<PaymentPlanUiModel>,
        newBaseName: String
    ) {
        val cleanNewName = newBaseName.trim().take(120)
        if (cleanNewName.isBlank()) return
        val validPlans = plans.map { it.plan }.filter { it.id.isNotBlank() }.distinctBy { it.id }
        if (validPlans.isEmpty()) return

        val updatedMap = validPlans.associate { plan ->
            val updatedLabel = PaymentPlan.rebuildDisplayLabelForRename(plan, cleanNewName)
            plan.id to plan.copy(
                name = cleanNewName,
                displayLabel = updatedLabel
            )
        }

        _optimisticallyUpsertedPlans.update { it + updatedMap }
        refreshDashboardStateImmediate()
        postBanner(
            if (validPlans.size > 1) {
                "¡Cuenta matriz actualizada a \"$cleanNewName\" (${validPlans.size} pagos)!"
            } else {
                "¡Nombre del plan actualizado a \"$cleanNewName\"!"
            }
        )

        launchSyncTask {
            val result = repository.renamePaymentPlanSeries(
                plans = validPlans,
                newBaseName = cleanNewName
            )
            if (result.isSuccess) {
                commitAndReleaseTempPlans(upserted = updatedMap)
            } else {
                _optimisticallyUpsertedPlans.update { it - updatedMap.keys }
                refreshDashboardStateImmediate()
                postBanner(
                    result.exceptionOrNull()?.localizedMessage
                        ?: "Error al renombrar la cuenta matriz"
                )
            }
        }
    }

    /**
     * Postpones [targetPlanUi] by [weeksToDefer] week(s), adding [interestPercent]% interest
     * exclusively to [targetPlanUi], and optionally shifts [subsequentPlans] forward by the
     * exact same number of weeks without applying interest to them.
     */
    fun deferPaymentPlanInstallment(
        targetPlanUi: PaymentPlanUiModel,
        subsequentPlans: List<PaymentPlanUiModel>,
        weeksToDefer: Int = 1,
        interestPercent: Double = 10.0,
        shiftSubsequentPlans: Boolean = true
    ) {
        val safeWeeks = weeksToDefer.coerceIn(1, 12)
        val safeInterestPct = interestPercent.coerceIn(0.0, 200.0)
        val daysShift = safeWeeks * 7
        val todayStart = PaymentPlan.startOfDayMillis(System.currentTimeMillis())

        val targetPlan = targetPlanUi.plan
        if (targetPlan.id.isBlank()) return

        val targetStartNormalized = PaymentPlan.normalizeCalendarDateMillis(targetPlan.startDateMillis)
        val targetDueNormalized = PaymentPlan.normalizeCalendarDateMillis(targetPlan.dueDateMillis)
        val newTargetStart = if (PaymentPlan.startOfDayMillis(targetStartNormalized) > todayStart) {
            PaymentPlan.shiftCalendarDays(targetStartNormalized, daysShift)
        } else {
            targetStartNormalized
        }
        val newTargetDue = maxOf(
            PaymentPlan.shiftCalendarDays(targetDueNormalized, daysShift),
            PaymentPlan.startOfDayMillis(newTargetStart)
        )
        val interestAmount = kotlin.math.round((targetPlan.totalAmount * (safeInterestPct / 100.0)) * 100.0) / 100.0
        val newTargetTotal = kotlin.math.round((targetPlan.totalAmount + interestAmount) * 100.0) / 100.0
        val targetHasPending = targetPlanUi.paidAmount < newTargetTotal - 0.009
        val targetNextStatus = when {
            targetHasPending -> PaymentPlanStatus.ACTIVE.name
            targetPlan.status == PaymentPlanStatus.PAID.name -> PaymentPlanStatus.PAID.name
            else -> PaymentPlanStatus.COMPLETED.name
        }

        val updatedTarget = targetPlan.copy(
            startDateMillis = newTargetStart,
            dueDateMillis = newTargetDue,
            totalAmount = newTargetTotal,
            status = targetNextStatus,
            paidAtMillis = if (targetHasPending) 0L else targetPlan.paidAtMillis,
            paidFromAccountId = if (targetHasPending) "" else targetPlan.paidFromAccountId,
            paidFromAccountName = if (targetHasPending) "" else targetPlan.paidFromAccountName
        )

        val entries = mutableListOf(
            LedgerRepository.DeferredPlanBatchEntry(
                plan = targetPlan,
                newStartDateMillis = newTargetStart,
                newDueDateMillis = newTargetDue,
                newTotalAmount = newTargetTotal,
                currentPaidAmount = targetPlanUi.paidAmount
            )
        )
        val optimisticMap = linkedMapOf(updatedTarget.id to updatedTarget)

        val filteredSubsequent = if (shiftSubsequentPlans) {
            subsequentPlans
                .filter {
                    it.plan.id.isNotBlank() &&
                        it.plan.id != targetPlan.id &&
                        !it.isMarkedAsPaid &&
                        it.plan.status != PaymentPlanStatus.PAID.name
                }
                .distinctBy { it.plan.id }
        } else {
            emptyList()
        }

        filteredSubsequent.forEach { nextUi ->
            val nextPlan = nextUi.plan
            val shiftedStart = PaymentPlan.shiftCalendarDays(nextPlan.startDateMillis, daysShift)
            val shiftedDue = maxOf(
                PaymentPlan.shiftCalendarDays(nextPlan.dueDateMillis, daysShift),
                PaymentPlan.startOfDayMillis(shiftedStart)
            )
            val updatedNext = nextPlan.copy(
                startDateMillis = shiftedStart,
                dueDateMillis = shiftedDue
            )
            optimisticMap[updatedNext.id] = updatedNext
            entries.add(
                LedgerRepository.DeferredPlanBatchEntry(
                    plan = nextPlan,
                    newStartDateMillis = shiftedStart,
                    newDueDateMillis = shiftedDue,
                    newTotalAmount = nextPlan.totalAmount,
                    currentPaidAmount = nextUi.paidAmount
                )
            )
        }

        _optimisticallyUpsertedPlans.update { it + optimisticMap }
        refreshDashboardStateImmediate()

        val weeksLabel = if (safeWeeks == 1) "1 semana" else "$safeWeeks semanas"
        val interestSuffix = if (interestAmount > 0.009) {
            " (+${if (safeInterestPct % 1.0 == 0.0) "${safeInterestPct.toInt()}%" else "$safeInterestPct%"}: +$${formatAmount(interestAmount)})"
        } else {
            ""
        }
        val shiftedSuffix = when (filteredSubsequent.size) {
            0 -> ""
            1 -> " • Se recorrió 1 pago siguiente."
            else -> " • Se recorrieron ${filteredSubsequent.size} pagos siguientes."
        }
        postBanner("Pago aplazado $weeksLabel$interestSuffix$shiftedSuffix")

        val affectedIds = optimisticMap.keys.toSet()
        launchSyncTask {
            val result = repository.deferPaymentPlanInstallments(entries)
            if (result.isSuccess) {
                commitAndReleaseTempPlans(upserted = optimisticMap)
            } else {
                _optimisticallyUpsertedPlans.update { current -> current - affectedIds }
                refreshDashboardStateImmediate()
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al aplazar el pago")
            }
        }
    }

    private fun resolvePreferredContributionAccount(
        planUi: PaymentPlanUiModel,
        requestedAccountId: String?,
        requestedAccountName: String?
    ): Pair<String, String> {
        val currentData = (_dashboardState.value as? UiState.Success)?.data
            ?: cachedDashboardByUser[currentUserId]
        val availableAccounts = currentData?.cashAccountsSummary?.accounts.orEmpty()
        if (!requestedAccountId.isNullOrBlank() &&
            !requestedAccountId.equals(PaymentContribution.DIRECT_PAID_ACCOUNT_ID, ignoreCase = true)
        ) {
            val matched = availableAccounts.find { it.account.id == requestedAccountId }
            val resolvedName = matched?.account?.name
                ?: requestedAccountName?.takeIf {
                    it.isNotBlank() && !it.equals(PaymentContribution.DIRECT_PAID_ACCOUNT_NAME, ignoreCase = true)
                }
                ?: PaymentContribution.DEFAULT_CASH_ACCOUNT_NAME
            return requestedAccountId.trim() to resolvedName.trim()
        }

        val lastEnCaja = planUi.contributions.firstOrNull {
            it.contributionStatus == ContributionStatus.EN_CAJA &&
                it.accountId.isNotBlank() &&
                !it.accountId.equals(PaymentContribution.DIRECT_PAID_ACCOUNT_ID, ignoreCase = true)
        }
        if (lastEnCaja != null) {
            val matched = availableAccounts.find { it.account.id == lastEnCaja.accountId }
            val resolvedName = matched?.account?.name
                ?: lastEnCaja.accountName.ifBlank { PaymentContribution.DEFAULT_CASH_ACCOUNT_NAME }
            return lastEnCaja.accountId to resolvedName
        }

        val defaultAcc = availableAccounts.firstOrNull()?.account
        return if (defaultAcc != null) {
            defaultAcc.id to defaultAcc.name
        } else {
            PaymentContribution.DEFAULT_CASH_ACCOUNT_ID to PaymentContribution.DEFAULT_CASH_ACCOUNT_NAME
        }
    }

    fun applySuggestedContribution(
        planUi: PaymentPlanUiModel,
        status: ContributionStatus? = null,
        accountId: String? = null,
        accountName: String? = null
    ) {
        if (planUi.remainingAmount <= 0.0) return
        val isFlexMin = planUi.plan.isFlexibleMinimumPlan
        val amountToApply = if (isFlexMin) {
            planUi.plan.minimumContributionAmount
                .coerceAtLeast(1.0)
                .coerceAtMost(planUi.remainingAmount)
        } else {
            val todayStart = PaymentPlan.startOfDayMillis(System.currentTimeMillis())
            val planDueDay = PaymentPlan.startOfDayMillis(planUi.plan.dueDateMillis)
            val planStartDay = PaymentPlan.startOfDayMillis(
                if (planUi.plan.startDateMillis > 0L) planUi.plan.startDateMillis else todayStart
            ).coerceAtMost(planDueDay)
            val activeNonWorkingKeys = (dashboardState.value as? UiState.Success)?.data?.nonWorkingDateKeys.orEmpty()
            val totalCycleDays = PaymentPlan.countBusinessDaysMonToSat(
                fromMillis = planStartDay,
                toMillis = planDueDay,
                nonWorkingDateKeys = activeNonWorkingKeys
            ).coerceAtLeast(1)
            val baseDailyRounded10 = PaymentPlan.roundToNearestTen(planUi.plan.totalAmount / totalCycleDays.toDouble())
            val positiveContribsCount = planUi.contributions.count { it.amount > 0.0 }
            val isLastOrOverdue = todayStart >= planDueDay ||
                planUi.businessDaysRemaining <= 1 ||
                positiveContribsCount >= totalCycleDays - 1 ||
                planUi.remainingAmount <= baseDailyRounded10 ||
                planUi.recommendedContributionRounded10 >= planUi.remainingAmount
            if (isLastOrOverdue) {
                planUi.remainingAmount
            } else {
                planUi.recommendedContributionRounded10
                    .coerceAtLeast(10.0)
                    .coerceAtMost(planUi.remainingAmount)
            }
        }
        val noteLabel = if (isFlexMin) "Abono mínimo" else "Aporte diario recomendado"
        // Default quick-apply contributions to EN_CAJA (apartado en caja) for all plans except direct-pay (e.g. Nómina),
        // rather than inheriting PAGADO from previously delivered contributions.
        val effectiveStatus = status ?: planUi.plan.defaultContributionStatus()
        val (resolvedAccountId, resolvedAccountName) = resolvePreferredContributionAccount(
            planUi = planUi,
            requestedAccountId = accountId,
            requestedAccountName = accountName
        )
        val nowMs = System.currentTimeMillis()
        val newTotalPaid = planUi.paidAmount + amountToApply
        val nextStatus = when {
            planUi.plan.status == PaymentPlanStatus.PAID.name -> PaymentPlanStatus.PAID.name
            newTotalPaid >= planUi.plan.totalAmount - 0.009 -> PaymentPlanStatus.COMPLETED.name
            else -> PaymentPlanStatus.ACTIVE.name
        }
        val contribId = UUID.randomUUID().toString()
        val optContrib = PaymentContribution(
            id = contribId,
            userId = currentUserId,
            planId = planUi.plan.id,
            amount = amountToApply,
            dateMillis = nowMs,
            note = noteLabel,
            accountId = resolvedAccountId,
            accountName = resolvedAccountName
        ).withContributionStatus(
            status = effectiveStatus,
            targetAccountId = resolvedAccountId,
            targetAccountName = resolvedAccountName
        )
        val resolvedFolderSlot = if (effectiveStatus == ContributionStatus.EN_CAJA) {
            resolveOrSuggestWalletFolderSlotForEnCaja(planUi = planUi)
        } else {
            planUi.plan.normalizedWalletFolderSlot
        }
        val slotToPersist = if (
            effectiveStatus == ContributionStatus.EN_CAJA &&
            planUi.plan.normalizedWalletFolderSlot.isEmpty() &&
            resolvedFolderSlot.isNotEmpty()
        ) {
            autoReleasedStaleFolderPlanIds.remove(planUi.plan.id)
            resolvedFolderSlot
        } else {
            null
        }
        val updatedPlan = planUi.plan.copy(
            paidAmount = newTotalPaid,
            status = nextStatus,
            walletFolderSlot = slotToPersist ?: planUi.plan.walletFolderSlot
        )
        val payrollExpenseTx = buildDirectPaidPayrollExpenseIfNeeded(
            plan = planUi.plan,
            contribution = optContrib,
            status = effectiveStatus
        )
        _optimisticallyUpsertedContributions.update { it + (contribId to optContrib) }
        _optimisticallyUpsertedPlans.update { it + (planUi.plan.id to updatedPlan) }
        if (payrollExpenseTx != null) {
            _optimisticallyUpsertedTxs.update { it + (payrollExpenseTx.id to payrollExpenseTx) }
        }
        refreshDashboardStateImmediate()
        val folderSuffix = if (effectiveStatus == ContributionStatus.EN_CAJA && resolvedFolderSlot.isNotEmpty()) {
            " • Guardar en hoja $resolvedFolderSlot"
        } else {
            ""
        }
        postBanner(
            if (effectiveStatus == ContributionStatus.EN_CAJA) {
                "¡Apartado en caja ($resolvedAccountName) por $${formatAmount(amountToApply)} en ${planUi.plan.displayLabel}$folderSuffix!"
            } else {
                "¡Aporte (${effectiveStatus.label}) de $${formatAmount(amountToApply)} aplicado a ${planUi.plan.displayLabel}!"
            }
        )

        launchSyncTask {
            val result = repository.addPaymentContribution(
                plan = planUi.plan,
                amount = amountToApply,
                dateMillis = nowMs,
                note = noteLabel,
                newTotalPaid = newTotalPaid,
                accountId = optContrib.accountId,
                accountName = optContrib.accountName,
                contributionId = contribId,
                contributionStatus = effectiveStatus,
                walletFolderSlot = slotToPersist
            )
            if (result.isSuccess) {
                commitAndReleaseTempContributions(upserted = mapOf(contribId to optContrib))
                commitAndReleaseTempPlans(upserted = mapOf(planUi.plan.id to updatedPlan))
                if (payrollExpenseTx != null) {
                    val txRes = repository.addTransactionWithSync(payrollExpenseTx)
                    if (txRes.isSuccess) {
                        commitAndReleaseTempTransactions(upserted = mapOf(payrollExpenseTx.id to payrollExpenseTx))
                    } else {
                        _optimisticallyUpsertedTxs.update { it - payrollExpenseTx.id }
                        refreshDashboardStateImmediate(deferPatternsToBackground = true)
                    }
                }
            } else {
                _optimisticallyUpsertedContributions.update { it - contribId }
                _optimisticallyUpsertedPlans.update { it - planUi.plan.id }
                if (payrollExpenseTx != null) {
                    _optimisticallyUpsertedTxs.update { it - payrollExpenseTx.id }
                }
                refreshDashboardStateImmediate()
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al aplicar el aporte")
            }
        }
    }

    private fun isPayrollLinkedPlan(plan: PaymentPlan): Boolean {
        return PaymentPlan.parseAutoPayrollYearAndWeek(plan.id) != null ||
            PaymentPlan.isDirectPayPlanName("${plan.name} ${plan.displayLabel}")
    }

    private fun buildLinkedPayrollExpenseTx(
        plan: PaymentPlan,
        contribution: PaymentContribution,
        status: ContributionStatus,
        allowOverwriteExisting: Boolean = false
    ): LedgerTransaction? {
        if (contribution.id.isBlank() || contribution.amount <= 0.009) return null
        if (!isPayrollLinkedPlan(plan)) return null
        val syncedTxId = "tx_pay_${contribution.id}"
        if (!allowOverwriteExisting) {
            val currentData = (_dashboardState.value as? UiState.Success)?.data
                ?: cachedDashboardByUser[currentUserId]
            val alreadyExists = currentData?.allTransactions?.any { it.id == syncedTxId } == true ||
                _optimisticallyUpsertedTxs.value.containsKey(syncedTxId)
            if (alreadyExists) return null
        }
        val (txY, txW) = LedgerTransaction.computeYearAndWeek(contribution.dateMillis)
        val cleanConcept = PaymentContribution.cleanStatusMarkers(contribution.note)
            .ifBlank { "Pago de ${plan.displayLabel.ifBlank { plan.name }}" }
        return LedgerTransaction(
            id = syncedTxId,
            userId = currentUserId,
            type = TransactionType.EXPENSE.name,
            dateMillis = contribution.dateMillis,
            year = txY,
            weekOfYear = txW,
            category = "Nómina",
            categoryType = CategoryType.CUSTOM.name,
            amount = contribution.amount.coerceAtLeast(0.0),
            grossAmount = contribution.amount.coerceAtLeast(0.0),
            linkedExpenseReason = plan.id,
            paymentStatus = if (status == ContributionStatus.PAGADO) {
                PaymentStatus.PAID.name
            } else {
                PaymentStatus.PENDING.name
            },
            reason = cleanConcept.take(200),
            details = plan.displayLabel.ifBlank { plan.name }.take(500)
        )
    }

    private fun buildDirectPaidPayrollExpenseIfNeeded(
        plan: PaymentPlan,
        contribution: PaymentContribution,
        status: ContributionStatus
    ): LedgerTransaction? = buildLinkedPayrollExpenseTx(
        plan = plan,
        contribution = contribution,
        status = status,
        allowOverwriteExisting = false
    )

    private fun resolveEffectiveContributionAccountId(
        contrib: PaymentContribution,
        validAccountIds: Set<String>
    ): String {
        val rawId = contrib.accountId.trim().ifBlank { PaymentContribution.DEFAULT_CASH_ACCOUNT_ID }
        return if (rawId in validAccountIds) rawId else PaymentContribution.DEFAULT_CASH_ACCOUNT_ID
    }

    private fun resolveCurrentValidAccountsMap(): Map<String, FinancialAccount> {
        val currentData = (_dashboardState.value as? UiState.Success)?.data
            ?: cachedDashboardByUser[currentUserId]
        val fromSummary = currentData?.cashAccountsSummary?.accounts?.map { it.account }.orEmpty()
        val effective = fromSummary.ifEmpty { FinancialAccount.defaultPresetAccounts(currentUserId) }
        return effective.associateBy { it.id }
    }

    /**
     * Atomically transfers reserved (EN_CAJA) funds inside a payment plan from one account to another
     * (e.g. $5,000 from Efectivo -> BBVA inside Aveo 2025 [ 15 / 61 ]).
     * Updates or splits the underlying EN_CAJA contributions in a single Firestore WriteBatch so that:
     * - The plan's total paid/reserved amount remains 100% invariant.
     * - "Ubicación en caja" in the plan detail reflects the exact split immediately.
     * - "¿Dónde está el dinero?" (CashAccountsSummary) deducts from origin and adds to destination with zero drift.
     */
    fun transferPlanFundsBetweenAccounts(
        planUi: PaymentPlanUiModel,
        fromAccountId: String,
        toAccount: FinancialAccount,
        requestedAmount: Double,
        note: String = ""
    ) {
        if (planUi.isMarkedAsPaid || planUi.plan.status == PaymentPlanStatus.PAID.name) return
        val accountsById = resolveCurrentValidAccountsMap()
        val validAccountIds = accountsById.keys + toAccount.id
        val resolvedFromId = fromAccountId.trim().ifBlank { PaymentContribution.DEFAULT_CASH_ACCOUNT_ID }
            .let { if (it in validAccountIds) it else PaymentContribution.DEFAULT_CASH_ACCOUNT_ID }
        val resolvedToId = toAccount.id.trim()
        if (resolvedToId.isBlank() || resolvedFromId == resolvedToId) return

        val fromAccountName = accountsById[resolvedFromId]?.name
            ?: PaymentContribution.DEFAULT_CASH_ACCOUNT_NAME
        val toAccountName = toAccount.name.trim().ifBlank { PaymentContribution.DEFAULT_CASH_ACCOUNT_NAME }

        val sourceContribs = planUi.contributions.filter { contrib ->
            contrib.id.isNotBlank() &&
                contrib.amount > 0.009 &&
                contrib.resolveStatusForPlan(planUi.plan) == ContributionStatus.EN_CAJA &&
                resolveEffectiveContributionAccountId(contrib, validAccountIds) == resolvedFromId
        }
        val availableInSource = kotlin.math.round(sourceContribs.sumOf { it.amount } * 100.0) / 100.0
        val targetAmount = kotlin.math.round(requestedAmount.coerceAtMost(availableInSource) * 100.0) / 100.0
        if (targetAmount <= 0.009 || sourceContribs.isEmpty()) return

        // Prefer an exact-amount contribution first to avoid unnecessary splits; otherwise FIFO (oldest first).
        val exactMatch = sourceContribs.firstOrNull { kotlin.math.abs(it.amount - targetAmount) <= 0.009 }
        val orderedCandidates = buildList {
            if (exactMatch != null) add(exactMatch)
            sourceContribs
                .filter { it.id != exactMatch?.id }
                .sortedWith(compareBy<PaymentContribution> { it.dateMillis }.thenBy { it.id })
                .forEach { add(it) }
        }

        val nowMs = System.currentTimeMillis()
        val customNote = note.trim()
        val updatedContribs = mutableListOf<PaymentContribution>()
        val createdContribs = mutableListOf<PaymentContribution>()
        var remainingToMove = targetAmount
        var actualMoved = 0.0

        for (contrib in orderedCandidates) {
            if (remainingToMove <= 0.009) break
            val contribAmt = kotlin.math.round(contrib.amount * 100.0) / 100.0
            if (contribAmt <= remainingToMove + 0.009 || (contribAmt - remainingToMove) <= 0.009) {
                val cleanBase = PaymentContribution.cleanStatusMarkers(contrib.note)
                val nextHumanNote = when {
                    customNote.isNotBlank() -> customNote
                    cleanBase.isNotBlank() -> cleanBase
                    else -> "Traspaso de $fromAccountName a $toAccountName"
                }
                val movedContrib = contrib.copy(
                    note = PaymentContribution.buildPayrollNote(
                        humanNote = nextHumanNote,
                        status = ContributionStatus.EN_CAJA,
                        employeeId = contrib.payrollEmployeeId.takeIf { it.isNotBlank() },
                        movementType = contrib.payrollMovementType
                    ),
                    accountId = resolvedToId,
                    accountName = toAccountName
                )
                updatedContribs.add(movedContrib)
                actualMoved = kotlin.math.round((actualMoved + contribAmt) * 100.0) / 100.0
                remainingToMove = kotlin.math.round((remainingToMove - contribAmt).coerceAtLeast(0.0) * 100.0) / 100.0
            } else {
                val takeAmt = kotlin.math.round(remainingToMove * 100.0) / 100.0
                val keepAmt = kotlin.math.round((contribAmt - takeAmt) * 100.0) / 100.0
                if (takeAmt > 0.009 && keepAmt > 0.009) {
                    val keptContrib = contrib.copy(
                        amount = keepAmt,
                        accountId = resolvedFromId,
                        accountName = fromAccountName
                    )
                    val cleanBase = PaymentContribution.cleanStatusMarkers(contrib.note)
                    val splitHumanNote = when {
                        customNote.isNotBlank() -> customNote
                        cleanBase.isNotBlank() -> "$cleanBase (Traspaso a $toAccountName)".take(140)
                        else -> "Traspaso de $fromAccountName a $toAccountName"
                    }
                    val splitId = "trf_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                    val movedSplitContrib = PaymentContribution(
                        id = splitId,
                        userId = currentUserId.ifBlank { contrib.userId },
                        planId = planUi.plan.id,
                        amount = takeAmt,
                        dateMillis = nowMs,
                        note = PaymentContribution.buildPayrollNote(
                            humanNote = splitHumanNote,
                            status = ContributionStatus.EN_CAJA,
                            employeeId = contrib.payrollEmployeeId.takeIf { it.isNotBlank() },
                            movementType = contrib.payrollMovementType
                        ),
                        accountId = resolvedToId,
                        accountName = toAccountName
                    )
                    updatedContribs.add(keptContrib)
                    createdContribs.add(movedSplitContrib)
                    actualMoved = kotlin.math.round((actualMoved + takeAmt) * 100.0) / 100.0
                    remainingToMove = 0.0
                }
            }
        }

        if (actualMoved <= 0.009 || (updatedContribs.isEmpty() && createdContribs.isEmpty())) return

        val optimisticMap = (updatedContribs + createdContribs).associateBy { it.id }
        _optimisticallyUpsertedContributions.update { it + optimisticMap }
        refreshDashboardStateImmediate()
        postBanner(
            "Traspaso realizado: $${formatAmount(actualMoved)} de $fromAccountName a $toAccountName"
        )

        launchSyncTask {
            val result = repository.applyPlanContributionsBatch(
                updatedContributions = updatedContribs,
                createdContributions = createdContribs
            )
            if (result.isSuccess) {
                commitAndReleaseTempContributions(upserted = optimisticMap)
            } else {
                _optimisticallyUpsertedContributions.update { it - optimisticMap.keys }
                refreshDashboardStateImmediate()
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al transferir fondos entre cuentas")
            }
        }
    }

    fun deliverEnCajaContributions(planUi: PaymentPlanUiModel) {
        deliverPartialOrFullEnCajaContributions(
            planUi = planUi,
            sourceAccountId = null,
            requestedAmount = null,
            note = ""
        )
    }

    /**
     * Marks all or part of a payment plan's EN_CAJA funds (optionally scoped to a specific account)
     * as delivered/paid (ContributionStatus.PAGADO).
     * Automatically deducts the delivered amount from the corresponding account in CashAccountsSummary
     * and releases the notebook folder slot ONLY when zero EN_CAJA remains on the plan.
     */
    fun deliverPartialOrFullEnCajaContributions(
        planUi: PaymentPlanUiModel,
        sourceAccountId: String? = null,
        requestedAmount: Double? = null,
        note: String = ""
    ) {
        val accountsById = resolveCurrentValidAccountsMap()
        val validAccountIds = accountsById.keys

        val allPlanEnCaja = planUi.contributions.filter { contrib ->
            contrib.id.isNotBlank() &&
                contrib.amount > 0.009 &&
                contrib.resolveStatusForPlan(planUi.plan) == ContributionStatus.EN_CAJA
        }
        if (allPlanEnCaja.isEmpty()) return

        val resolvedSourceId = sourceAccountId?.trim()?.takeIf { it.isNotBlank() }?.let { raw ->
            if (raw in validAccountIds) raw else PaymentContribution.DEFAULT_CASH_ACCOUNT_ID
        }
        val eligibleContribs = if (resolvedSourceId == null) {
            allPlanEnCaja
        } else {
            allPlanEnCaja.filter { contrib ->
                resolveEffectiveContributionAccountId(contrib, validAccountIds) == resolvedSourceId
            }
        }
        if (eligibleContribs.isEmpty()) return

        val availableInSource = kotlin.math.round(eligibleContribs.sumOf { it.amount } * 100.0) / 100.0
        val targetAmount = kotlin.math.round(
            (requestedAmount ?: availableInSource).coerceAtMost(availableInSource) * 100.0
        ) / 100.0
        if (targetAmount <= 0.009) return

        val exactMatch = eligibleContribs.firstOrNull { kotlin.math.abs(it.amount - targetAmount) <= 0.009 }
        val orderedCandidates = buildList {
            if (exactMatch != null) add(exactMatch)
            eligibleContribs
                .filter { it.id != exactMatch?.id }
                .sortedWith(compareBy<PaymentContribution> { it.dateMillis }.thenBy { it.id })
                .forEach { add(it) }
        }

        val nowMs = System.currentTimeMillis()
        val customNote = note.trim()
        val updatedContribs = mutableListOf<PaymentContribution>()
        val createdContribs = mutableListOf<PaymentContribution>()
        val deliveredContribsForExpenseSync = mutableListOf<PaymentContribution>()
        val keptEnCajaContribsForExpenseSync = mutableListOf<PaymentContribution>()
        var remainingToDeliver = targetAmount
        var actualDelivered = 0.0

        for (contrib in orderedCandidates) {
            if (remainingToDeliver <= 0.009) break
            val contribAmt = kotlin.math.round(contrib.amount * 100.0) / 100.0
            if (contribAmt <= remainingToDeliver + 0.009 || (contribAmt - remainingToDeliver) <= 0.009) {
                val paidContrib = contrib.withContributionStatus(status = ContributionStatus.PAGADO).let { base ->
                    if (customNote.isNotBlank()) {
                        base.copy(
                            note = PaymentContribution.buildPayrollNote(
                                humanNote = customNote,
                                status = ContributionStatus.PAGADO,
                                employeeId = contrib.payrollEmployeeId.takeIf { it.isNotBlank() },
                                movementType = contrib.payrollMovementType
                            )
                        )
                    } else {
                        base
                    }
                }
                updatedContribs.add(paidContrib)
                deliveredContribsForExpenseSync.add(paidContrib)
                actualDelivered = kotlin.math.round((actualDelivered + contribAmt) * 100.0) / 100.0
                remainingToDeliver = kotlin.math.round((remainingToDeliver - contribAmt).coerceAtLeast(0.0) * 100.0) / 100.0
            } else {
                val deliverAmt = kotlin.math.round(remainingToDeliver * 100.0) / 100.0
                val keepAmt = kotlin.math.round((contribAmt - deliverAmt) * 100.0) / 100.0
                if (deliverAmt > 0.009 && keepAmt > 0.009) {
                    val sourceIdForKept = resolveEffectiveContributionAccountId(contrib, validAccountIds)
                    val sourceNameForKept = accountsById[sourceIdForKept]?.name
                        ?: contrib.accountName.ifBlank { PaymentContribution.DEFAULT_CASH_ACCOUNT_NAME }
                    val keptContrib = contrib.copy(
                        amount = keepAmt,
                        accountId = sourceIdForKept,
                        accountName = sourceNameForKept
                    )
                    val cleanBase = PaymentContribution.cleanStatusMarkers(contrib.note)
                    val deliveredHumanNote = when {
                        customNote.isNotBlank() -> customNote
                        cleanBase.isNotBlank() -> "$cleanBase (Entregado)".take(140)
                        else -> "Pago entregado desde $sourceNameForKept"
                    }
                    val deliveredSplitId = "del_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                    val deliveredSplitContrib = PaymentContribution(
                        id = deliveredSplitId,
                        userId = currentUserId.ifBlank { contrib.userId },
                        planId = planUi.plan.id,
                        amount = deliverAmt,
                        dateMillis = nowMs,
                        note = PaymentContribution.buildPayrollNote(
                            humanNote = deliveredHumanNote,
                            status = ContributionStatus.PAGADO,
                            employeeId = contrib.payrollEmployeeId.takeIf { it.isNotBlank() },
                            movementType = contrib.payrollMovementType
                        ),
                        accountId = PaymentContribution.DIRECT_PAID_ACCOUNT_ID,
                        accountName = PaymentContribution.DIRECT_PAID_ACCOUNT_NAME
                    )
                    updatedContribs.add(keptContrib)
                    createdContribs.add(deliveredSplitContrib)
                    keptEnCajaContribsForExpenseSync.add(keptContrib)
                    deliveredContribsForExpenseSync.add(deliveredSplitContrib)
                    actualDelivered = kotlin.math.round((actualDelivered + deliverAmt) * 100.0) / 100.0
                    remainingToDeliver = 0.0
                }
            }
        }

        if (actualDelivered <= 0.009 || (updatedContribs.isEmpty() && createdContribs.isEmpty())) return

        val totalPlanEnCajaBefore = kotlin.math.round(allPlanEnCaja.sumOf { it.amount } * 100.0) / 100.0
        val remainingPlanEnCajaAfter = kotlin.math.round((totalPlanEnCajaBefore - actualDelivered).coerceAtLeast(0.0) * 100.0) / 100.0
        val shouldReleaseFolderSlot = remainingPlanEnCajaAfter <= 0.009

        val optimisticMap = (updatedContribs + createdContribs).associateBy { it.id }
        val payrollExpensesToSync = buildList {
            deliveredContribsForExpenseSync.forEach { contrib ->
                buildLinkedPayrollExpenseTx(
                    plan = planUi.plan,
                    contribution = contrib,
                    status = ContributionStatus.PAGADO,
                    allowOverwriteExisting = true
                )?.let { add(it) }
            }
            keptEnCajaContribsForExpenseSync.forEach { contrib ->
                buildLinkedPayrollExpenseTx(
                    plan = planUi.plan,
                    contribution = contrib,
                    status = ContributionStatus.EN_CAJA,
                    allowOverwriteExisting = true
                )?.let { add(it) }
            }
        }
        val affectedPayrollWeek = resolvePayrollPlanYearAndWeek(planUi)
        val releasedFolderSlot = if (shouldReleaseFolderSlot) planUi.plan.normalizedWalletFolderSlot else ""
        val planWithReleasedFolder = if (releasedFolderSlot.isNotEmpty() && planUi.plan.id.isNotBlank()) {
            sessionManuallyAssignedFolderPlanIds.remove(planUi.plan.id)
            planUi.plan.copy(walletFolderSlot = "")
        } else {
            null
        }

        _optimisticallyUpsertedContributions.update { it + optimisticMap }
        if (planWithReleasedFolder != null) {
            _optimisticallyUpsertedPlans.update { it + (planWithReleasedFolder.id to planWithReleasedFolder) }
        }
        if (payrollExpensesToSync.isNotEmpty()) {
            _optimisticallyUpsertedTxs.update { it + payrollExpensesToSync.associateBy { tx -> tx.id } }
        }
        refreshDashboardStateImmediate()
        val sourceSuffix = resolvedSourceId?.let { id ->
            accountsById[id]?.name?.let { " desde $it" }
        }.orEmpty()
        val releasedSlotSuffix = if (releasedFolderSlot.isNotEmpty()) {
            " • Hoja $releasedFolderSlot liberada"
        } else {
            ""
        }
        postBanner(
            "¡Pago entregado! $${formatAmount(actualDelivered)}$sourceSuffix marcado como pagado$releasedSlotSuffix"
        )

        launchSyncTask {
            val result = repository.applyPlanContributionsBatch(
                updatedContributions = updatedContribs,
                createdContributions = createdContribs,
                planIdToReleaseFolderSlot = planWithReleasedFolder?.id
            )
            if (result.isSuccess) {
                commitAndReleaseTempContributions(upserted = optimisticMap)
                if (planWithReleasedFolder != null) {
                    commitAndReleaseTempPlans(upserted = mapOf(planWithReleasedFolder.id to planWithReleasedFolder))
                }
                payrollExpensesToSync.forEach { tx ->
                    val txRes = repository.addTransactionWithSync(tx)
                    if (txRes.isSuccess) {
                        commitAndReleaseTempTransactions(upserted = mapOf(tx.id to tx))
                    } else {
                        _optimisticallyUpsertedTxs.update { it - tx.id }
                        refreshDashboardStateImmediate(deferPatternsToBackground = true)
                    }
                }
                affectedPayrollWeek?.let { (y, w) ->
                    syncWeeklyPayrollPaymentPlan(y, w, allowCreateIfMissing = false)
                }
            } else {
                _optimisticallyUpsertedContributions.update { it - optimisticMap.keys }
                if (planWithReleasedFolder != null) {
                    _optimisticallyUpsertedPlans.update { it - planWithReleasedFolder.id }
                }
                if (payrollExpensesToSync.isNotEmpty()) {
                    _optimisticallyUpsertedTxs.update { it - payrollExpensesToSync.map { tx -> tx.id }.toSet() }
                }
                refreshDashboardStateImmediate()
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al entregar el pago")
            }
        }
    }

    fun applyBatchContributions(
        entries: List<Pair<PaymentPlanUiModel, Double>>
    ) {
        val validEntries = entries.mapNotNull { (planUi, requestedAmount) ->
            val clamped = requestedAmount.coerceIn(0.0, planUi.remainingAmount)
            if (planUi.remainingAmount > 0.009 && clamped > 0.009) {
                planUi to clamped
            } else {
                null
            }
        }
        if (validEntries.isEmpty()) return

        val nowMs = System.currentTimeMillis()
        val batchContribs = linkedMapOf<String, PaymentContribution>()
        val batchPlans = linkedMapOf<String, PaymentPlan>()
        val reservedSlotsInBatch = mutableSetOf<String>()
        val groupAssignedSlotsInBatch = mutableMapOf<String, String>()

        data class BatchSyncSpec(
            val originalPlan: PaymentPlan,
            val updatedPlan: PaymentPlan,
            val contribution: PaymentContribution,
            val effectiveStatus: ContributionStatus,
            val assignedFolderSlot: String?
        )

        val syncSpecs = validEntries.map { (planUi, amountToApply) ->
            val isFlexMin = planUi.plan.isFlexibleMinimumPlan
            val isFullRemaining = amountToApply >= planUi.remainingAmount - 0.009
            val noteLabel = when {
                isFlexMin -> "Abono mínimo"
                isFullRemaining -> "Aportación faltante"
                else -> "Aporte diario recomendado"
            }
            val effectiveStatus = planUi.plan.defaultContributionStatus()
            val (resolvedAccountId, resolvedAccountName) = resolvePreferredContributionAccount(
                planUi = planUi,
                requestedAccountId = null,
                requestedAccountName = null
            )
            val newTotalPaid = planUi.paidAmount + amountToApply
            val nextStatus = when {
                planUi.plan.status == PaymentPlanStatus.PAID.name -> PaymentPlanStatus.PAID.name
                newTotalPaid >= planUi.plan.totalAmount - 0.009 -> PaymentPlanStatus.COMPLETED.name
                else -> PaymentPlanStatus.ACTIVE.name
            }
            val contribId = UUID.randomUUID().toString()
            val optContrib = PaymentContribution(
                id = contribId,
                userId = currentUserId,
                planId = planUi.plan.id,
                amount = amountToApply,
                dateMillis = nowMs,
                note = noteLabel,
                accountId = resolvedAccountId,
                accountName = resolvedAccountName
            ).withContributionStatus(
                status = effectiveStatus,
                targetAccountId = resolvedAccountId,
                targetAccountName = resolvedAccountName
            )
            val slotToPersist = if (
                effectiveStatus == ContributionStatus.EN_CAJA &&
                planUi.plan.normalizedWalletFolderSlot.isEmpty()
            ) {
                val suggested = resolveOrSuggestWalletFolderSlotForEnCaja(
                    planUi = planUi,
                    alreadyReservedSlots = reservedSlotsInBatch,
                    groupAssignedSlots = groupAssignedSlotsInBatch
                )
                if (suggested.isNotEmpty()) {
                    reservedSlotsInBatch.add(suggested)
                    PaymentPlan.resolveReadyAccountGroupLabel(
                        name = planUi.plan.name,
                        displayLabel = planUi.plan.displayLabel
                    )?.let { groupLabel ->
                        groupAssignedSlotsInBatch[PaymentPlan.normalizeMotivoText(groupLabel)] = suggested
                    }
                    if (planUi.plan.groupId.isNotBlank()) {
                        groupAssignedSlotsInBatch["series:${planUi.plan.groupId}"] = suggested
                    }
                    autoReleasedStaleFolderPlanIds.remove(planUi.plan.id)
                    suggested
                } else {
                    null
                }
            } else {
                null
            }
            val updatedPlan = planUi.plan.copy(
                paidAmount = newTotalPaid,
                status = nextStatus,
                walletFolderSlot = slotToPersist ?: planUi.plan.walletFolderSlot
            )

            batchContribs[contribId] = optContrib
            batchPlans[planUi.plan.id] = updatedPlan

            BatchSyncSpec(
                originalPlan = planUi.plan,
                updatedPlan = updatedPlan,
                contribution = optContrib,
                effectiveStatus = effectiveStatus,
                assignedFolderSlot = slotToPersist
            )
        }

        val totalApplied = syncSpecs.sumOf { it.contribution.amount }
        val batchPayrollTxs = syncSpecs.mapNotNull { spec ->
            buildDirectPaidPayrollExpenseIfNeeded(
                plan = spec.originalPlan,
                contribution = spec.contribution,
                status = spec.effectiveStatus
            )?.let { spec.contribution.id to it }
        }.toMap()
        _optimisticallyUpsertedContributions.update { it + batchContribs }
        _optimisticallyUpsertedPlans.update { it + batchPlans }
        if (batchPayrollTxs.isNotEmpty()) {
            _optimisticallyUpsertedTxs.update { it + batchPayrollTxs.values.associateBy { tx -> tx.id } }
        }
        refreshDashboardStateImmediate()
        postBanner(
            "¡Aportes guardados en ${syncSpecs.size} tarjeta${if (syncSpecs.size == 1) "" else "s"} por $${formatAmount(totalApplied)}!"
        )

        launchSyncTask {
            for (spec in syncSpecs) {
                val result = repository.addPaymentContribution(
                    plan = spec.originalPlan,
                    amount = spec.contribution.amount,
                    dateMillis = nowMs,
                    note = spec.contribution.note,
                    newTotalPaid = spec.updatedPlan.paidAmount,
                    accountId = spec.contribution.accountId,
                    accountName = spec.contribution.accountName,
                    contributionId = spec.contribution.id,
                    contributionStatus = spec.effectiveStatus,
                    walletFolderSlot = spec.assignedFolderSlot
                )
                val syncedPayrollTx = batchPayrollTxs[spec.contribution.id]
                if (result.isSuccess) {
                    commitAndReleaseTempContributions(upserted = mapOf(spec.contribution.id to spec.contribution))
                    commitAndReleaseTempPlans(upserted = mapOf(spec.updatedPlan.id to spec.updatedPlan))
                    if (syncedPayrollTx != null) {
                        val txRes = repository.addTransactionWithSync(syncedPayrollTx)
                        if (txRes.isSuccess) {
                            commitAndReleaseTempTransactions(upserted = mapOf(syncedPayrollTx.id to syncedPayrollTx))
                        } else {
                            _optimisticallyUpsertedTxs.update { it - syncedPayrollTx.id }
                            refreshDashboardStateImmediate(deferPatternsToBackground = true)
                        }
                    }
                } else {
                    _optimisticallyUpsertedContributions.update { it - spec.contribution.id }
                    _optimisticallyUpsertedPlans.update { it - spec.updatedPlan.id }
                    if (syncedPayrollTx != null) {
                        _optimisticallyUpsertedTxs.update { it - syncedPayrollTx.id }
                    }
                    refreshDashboardStateImmediate()
                    postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al guardar uno de los aportes")
                }
            }
        }
    }

    fun addCustomContribution(
        planUi: PaymentPlanUiModel,
        amount: Double,
        dateMillis: Long,
        note: String,
        status: ContributionStatus? = null,
        accountId: String? = null,
        accountName: String? = null
    ) {
        if (amount <= 0.0) return
        val effectiveStatus = status
            ?: planUi.contributions.firstOrNull()?.contributionStatus
            ?: planUi.plan.defaultContributionStatus()
        val (resolvedAccountId, resolvedAccountName) = resolvePreferredContributionAccount(
            planUi = planUi,
            requestedAccountId = accountId,
            requestedAccountName = accountName
        )
        val newTotalPaid = planUi.paidAmount + amount
        val nextStatus = when {
            planUi.plan.status == PaymentPlanStatus.PAID.name -> PaymentPlanStatus.PAID.name
            newTotalPaid >= planUi.plan.totalAmount - 0.009 -> PaymentPlanStatus.COMPLETED.name
            else -> PaymentPlanStatus.ACTIVE.name
        }
        val cleanNote = PaymentContribution.cleanStatusMarkers(note).ifBlank { "Aporte personalizado" }
        val contribId = UUID.randomUUID().toString()
        val optContrib = PaymentContribution(
            id = contribId,
            userId = currentUserId,
            planId = planUi.plan.id,
            amount = amount,
            dateMillis = dateMillis,
            note = cleanNote,
            accountId = resolvedAccountId,
            accountName = resolvedAccountName
        ).withContributionStatus(
            status = effectiveStatus,
            targetAccountId = resolvedAccountId,
            targetAccountName = resolvedAccountName
        )
        val resolvedFolderSlot = if (effectiveStatus == ContributionStatus.EN_CAJA) {
            resolveOrSuggestWalletFolderSlotForEnCaja(planUi = planUi)
        } else {
            planUi.plan.normalizedWalletFolderSlot
        }
        val slotToPersist = if (
            effectiveStatus == ContributionStatus.EN_CAJA &&
            planUi.plan.normalizedWalletFolderSlot.isEmpty() &&
            resolvedFolderSlot.isNotEmpty()
        ) {
            autoReleasedStaleFolderPlanIds.remove(planUi.plan.id)
            resolvedFolderSlot
        } else {
            null
        }
        val updatedPlan = planUi.plan.copy(
            paidAmount = newTotalPaid,
            status = nextStatus,
            walletFolderSlot = slotToPersist ?: planUi.plan.walletFolderSlot
        )
        val payrollExpenseTx = buildDirectPaidPayrollExpenseIfNeeded(
            plan = planUi.plan,
            contribution = optContrib,
            status = effectiveStatus
        )
        _optimisticallyUpsertedContributions.update { it + (contribId to optContrib) }
        _optimisticallyUpsertedPlans.update { it + (planUi.plan.id to updatedPlan) }
        if (payrollExpenseTx != null) {
            _optimisticallyUpsertedTxs.update { it + (payrollExpenseTx.id to payrollExpenseTx) }
        }
        refreshDashboardStateImmediate()
        val destinationSuffix = if (effectiveStatus == ContributionStatus.EN_CAJA) {
            "En caja • $resolvedAccountName"
        } else {
            effectiveStatus.label
        }
        val folderSuffix = if (effectiveStatus == ContributionStatus.EN_CAJA && resolvedFolderSlot.isNotEmpty()) {
            " • Guardar en hoja $resolvedFolderSlot"
        } else {
            ""
        }
        postBanner("¡Aporte ($destinationSuffix) de $${formatAmount(amount)} registrado en ${planUi.plan.displayLabel}$folderSuffix!")

        launchSyncTask {
            val result = repository.addPaymentContribution(
                plan = planUi.plan,
                amount = amount,
                dateMillis = dateMillis,
                note = cleanNote,
                newTotalPaid = newTotalPaid,
                accountId = optContrib.accountId,
                accountName = optContrib.accountName,
                contributionId = contribId,
                contributionStatus = effectiveStatus,
                walletFolderSlot = slotToPersist
            )
            if (result.isSuccess) {
                commitAndReleaseTempContributions(upserted = mapOf(contribId to optContrib))
                commitAndReleaseTempPlans(upserted = mapOf(planUi.plan.id to updatedPlan))
                if (payrollExpenseTx != null) {
                    val txRes = repository.addTransactionWithSync(payrollExpenseTx)
                    if (txRes.isSuccess) {
                        commitAndReleaseTempTransactions(upserted = mapOf(payrollExpenseTx.id to payrollExpenseTx))
                    } else {
                        _optimisticallyUpsertedTxs.update { it - payrollExpenseTx.id }
                        refreshDashboardStateImmediate(deferPatternsToBackground = true)
                    }
                }
            } else {
                _optimisticallyUpsertedContributions.update { it - contribId }
                _optimisticallyUpsertedPlans.update { it - planUi.plan.id }
                if (payrollExpenseTx != null) {
                    _optimisticallyUpsertedTxs.update { it - payrollExpenseTx.id }
                }
                refreshDashboardStateImmediate()
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al guardar el aporte")
            }
        }
    }

    fun updateContribution(
        planUi: PaymentPlanUiModel,
        contribution: PaymentContribution,
        newAmount: Double,
        newDateMillis: Long,
        newNote: String,
        newStatus: ContributionStatus = contribution.contributionStatus,
        newAccountId: String? = null,
        newAccountName: String? = null,
        newEmployeeId: String? = null
    ) {
        if (newAmount <= 0.0) return
        val updatedTotalPaid = if (planUi.contributions.isNotEmpty()) {
            planUi.contributions
                .sumOf { if (it.id == contribution.id) newAmount else it.amount }
                .coerceAtLeast(0.0)
        } else {
            (planUi.paidAmount - contribution.amount + newAmount).coerceAtLeast(0.0)
        }
        val hasPendingBalance = updatedTotalPaid < planUi.plan.totalAmount - 0.009
        val nextStatus = when {
            hasPendingBalance -> PaymentPlanStatus.ACTIVE.name
            planUi.plan.status == PaymentPlanStatus.PAID.name -> PaymentPlanStatus.PAID.name
            else -> PaymentPlanStatus.COMPLETED.name
        }
        val (resolvedAccountId, resolvedAccountName) = resolvePreferredContributionAccount(
            planUi = planUi,
            requestedAccountId = newAccountId ?: contribution.accountId,
            requestedAccountName = newAccountName ?: contribution.accountName
        )
        val effectiveEmpId = (newEmployeeId ?: contribution.payrollEmployeeId).trim().takeIf { it.isNotBlank() }
        val effectiveMovType = contribution.payrollMovementType
            ?: if (effectiveEmpId != null && isPayrollLinkedPlan(planUi.plan)) {
                PaymentContribution.PayrollMovementType.ABONO
            } else {
                null
            }
        val matchedEmpForNote = effectiveEmpId?.let { id -> _employees.value.find { it.id == id } }
        val cleanHumanNote = PaymentContribution.cleanStatusMarkers(newNote).ifBlank {
            if (matchedEmpForNote != null) {
                if (newStatus == ContributionStatus.EN_CAJA) {
                    "Apartado nómina: ${matchedEmpForNote.name}"
                } else {
                    "Pago nómina: ${matchedEmpForNote.name}"
                }
            } else {
                "Aporte editado"
            }
        }
        val preservedNote = PaymentContribution.buildPayrollNote(
            humanNote = cleanHumanNote,
            status = newStatus,
            employeeId = effectiveEmpId,
            movementType = effectiveMovType
        )
        val updatedContrib = contribution.copy(
            amount = newAmount,
            dateMillis = newDateMillis,
            note = preservedNote,
            accountId = resolvedAccountId,
            accountName = resolvedAccountName
        ).withContributionStatus(
            status = newStatus,
            targetAccountId = resolvedAccountId,
            targetAccountName = resolvedAccountName
        )
        val remainingEnCajaAfterUpdate = planUi.contributions
            .map { if (it.id == contribution.id) updatedContrib else it }
            .filter { it.resolveStatusForPlan(planUi.plan) == ContributionStatus.EN_CAJA }
            .sumOf { it.amount }
        val shouldClearFolderAfterUpdate = remainingEnCajaAfterUpdate <= 0.009 &&
            planUi.plan.normalizedWalletFolderSlot.isNotEmpty()
        if (shouldClearFolderAfterUpdate) {
            sessionManuallyAssignedFolderPlanIds.remove(planUi.plan.id)
        }
        val updatedPlan = planUi.plan.copy(
            paidAmount = updatedTotalPaid,
            status = nextStatus,
            paidAtMillis = if (hasPendingBalance) 0L else planUi.plan.paidAtMillis,
            paidFromAccountId = if (hasPendingBalance) "" else planUi.plan.paidFromAccountId,
            paidFromAccountName = if (hasPendingBalance) "" else planUi.plan.paidFromAccountName,
            walletFolderSlot = if (shouldClearFolderAfterUpdate) "" else planUi.plan.walletFolderSlot
        )

        var siblingExpenseTx: LedgerTransaction? = null
        var linkedPayrollRecordForSync: PayrollRecord? = null
        var linkedEmployeeForSync: EmployeeRecord? = null
        val affectedPayrollWeek = resolvePayrollPlanYearAndWeek(planUi)

        synchronized(stateLock) {
            if (updatedContrib.id.isNotBlank()) {
                _optimisticallyUpsertedContributions.update { it + (updatedContrib.id to updatedContrib) }
            }
            _optimisticallyUpsertedPlans.update { it + (planUi.plan.id to updatedPlan) }

            if (updatedContrib.id.isNotBlank() && isPayrollLinkedPlan(planUi.plan)) {
                val syncedTxId = "tx_pay_${updatedContrib.id}"
                val currentData = (_dashboardState.value as? UiState.Success)?.data
                    ?: cachedDashboardByUser[currentUserId]
                val existingTx = currentData?.allTransactions?.find { it.id == syncedTxId }
                val (txY, txW) = LedgerTransaction.computeYearAndWeek(newDateMillis)
                val targetPayStatus = if (newStatus == ContributionStatus.PAGADO) {
                    PaymentStatus.PAID.name
                } else {
                    PaymentStatus.PENDING.name
                }
                val updatedDetails = buildString {
                    append(planUi.plan.displayLabel.ifBlank { planUi.plan.name })
                    if (matchedEmpForNote != null) append(" • ${matchedEmpForNote.name}")
                    effectiveMovType?.let { append(" • ${it.label}") }
                }.take(500)
                siblingExpenseTx = existingTx?.copy(
                    dateMillis = newDateMillis,
                    year = txY,
                    weekOfYear = txW,
                    category = "Nómina",
                    amount = newAmount.coerceAtLeast(0.0),
                    grossAmount = newAmount.coerceAtLeast(0.0),
                    paymentStatus = targetPayStatus,
                    reason = cleanHumanNote.take(200),
                    details = updatedDetails
                ) ?: buildLinkedPayrollExpenseTx(
                    plan = planUi.plan,
                    contribution = updatedContrib,
                    status = newStatus,
                    allowOverwriteExisting = true
                )
                siblingExpenseTx?.let { tx ->
                    _optimisticallyDeletedTxIds.update { it - tx.id }
                    _optimisticallyUpsertedTxs.update { it + (tx.id to tx) }
                }
            }

            if (updatedContrib.id.startsWith("liq_")) {
                val recId = updatedContrib.id.removePrefix("liq_")
                val existingRec = _payrollRecords.value.find { it.id == recId }
                if (existingRec != null) {
                    val updatedPayStatus = if (newStatus == ContributionStatus.PAGADO) {
                        PaymentStatus.PAID.name
                    } else {
                        PaymentStatus.PENDING.name
                    }
                    val updatedRec = existingRec.copy(
                        netAmount = newAmount.coerceAtLeast(0.0),
                        netPay = newAmount.coerceAtLeast(0.0),
                        paidAtMillis = newDateMillis,
                        status = updatedPayStatus,
                        paymentStatus = updatedPayStatus
                    ).normalized()
                    linkedPayrollRecordForSync = updatedRec
                    optimisticDeletedPayrollIds = optimisticDeletedPayrollIds - updatedRec.id
                    optimisticUpsertedPayrollRecords = optimisticUpsertedPayrollRecords + (updatedRec.id to updatedRec)
                    recomputePayrollRecords()
                }
            }

            if (updatedContrib.id.isNotBlank()) {
                val targetEmpId = updatedContrib.payrollEmployeeId
                val empWithAdv = _employees.value.find { emp ->
                    (targetEmpId.isBlank() || emp.id == targetEmpId) &&
                        emp.advances.any { it.id == updatedContrib.id }
                }
                if (empWithAdv != null) {
                    val oldAdv = empWithAdv.advances.first { it.id == updatedContrib.id }
                    val cleanAdvReason = cleanHumanNote
                        .removePrefix("Adelanto:")
                        .removePrefix("Adelanto de nómina:")
                        .trim()
                        .ifBlank { oldAdv.reason }
                        .replace("|", " ")
                        .replace("~", " ")
                        .take(80)
                    val (advY, advW) = LedgerTransaction.computeYearAndWeek(newDateMillis)
                    val updatedAdv = oldAdv.copy(
                        amount = newAmount.coerceAtLeast(0.0),
                        dateMillis = newDateMillis,
                        reason = cleanAdvReason,
                        year = advY,
                        weekOfYear = advW
                    )
                    val updatedEmp = empWithAdv.withAddedAdvance(updatedAdv)
                    linkedEmployeeForSync = updatedEmp
                    optimisticDeletedEmployeeIds = optimisticDeletedEmployeeIds - updatedEmp.id
                    optimisticUpsertedEmployees = optimisticUpsertedEmployees + (updatedEmp.id to updatedEmp)
                    val idx = remoteEmployees.indexOfFirst { it.id == updatedEmp.id }
                    remoteEmployees = if (idx >= 0) {
                        remoteEmployees.toMutableList().apply { set(idx, updatedEmp) }
                    } else {
                        remoteEmployees + updatedEmp
                    }
                    recomputeEmployees()
                }
            }

            refreshDashboardStateImmediate()
        }

        val destinationSuffix = if (newStatus == ContributionStatus.EN_CAJA) {
            "En caja • ${updatedContrib.accountName}"
        } else {
            newStatus.label
        }
        postBanner(
            if (siblingExpenseTx != null) "¡Aporte y gasto vinculado actualizados ($destinationSuffix)!"
            else "¡Aporte actualizado ($destinationSuffix)!"
        )

        launchSyncTask {
            val result = repository.updatePaymentContribution(
                plan = planUi.plan,
                updatedContribution = updatedContrib,
                newTotalPaid = updatedTotalPaid,
                clearWalletFolderSlot = shouldClearFolderAfterUpdate
            )
            if (result.isSuccess) {
                if (updatedContrib.id.isNotBlank()) {
                    commitAndReleaseTempContributions(upserted = mapOf(updatedContrib.id to updatedContrib))
                }
                commitAndReleaseTempPlans(upserted = mapOf(planUi.plan.id to updatedPlan))
                siblingExpenseTx?.let { tx ->
                    val txRes = repository.addTransactionWithSync(tx)
                    if (txRes.isSuccess) {
                        commitAndReleaseTempTransactions(upserted = mapOf(tx.id to tx))
                    }
                }
                linkedPayrollRecordForSync?.let { rec ->
                    repository.savePayrollRecord(rec)
                }
                linkedEmployeeForSync?.let { emp ->
                    repository.saveEmployee(emp)
                }
                affectedPayrollWeek?.let { (y, w) ->
                    syncWeeklyPayrollPaymentPlan(y, w, allowCreateIfMissing = false)
                }
            } else {
                if (updatedContrib.id.isNotBlank()) {
                    _optimisticallyUpsertedContributions.update { it - updatedContrib.id }
                }
                _optimisticallyUpsertedPlans.update { it - planUi.plan.id }
                siblingExpenseTx?.let { tx ->
                    _optimisticallyUpsertedTxs.update { it - tx.id }
                }
                refreshDashboardStateImmediate()
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al actualizar el aporte")
            }
        }
    }

    fun toggleContributionStatus(
        planUi: PaymentPlanUiModel,
        contribution: PaymentContribution
    ) {
        val nextContributionStatus = if (contribution.contributionStatus == ContributionStatus.EN_CAJA) {
            ContributionStatus.PAGADO
        } else {
            ContributionStatus.EN_CAJA
        }
        val (resolvedAccountId, resolvedAccountName) = resolvePreferredContributionAccount(
            planUi = planUi,
            requestedAccountId = contribution.accountId,
            requestedAccountName = contribution.accountName
        )
        // updateContribution automatically syncs linked sibling Gastos expense status (PAID <-> PENDING)
        updateContribution(
            planUi = planUi,
            contribution = contribution,
            newAmount = contribution.amount,
            newDateMillis = contribution.dateMillis,
            newNote = PaymentContribution.cleanStatusMarkers(contribution.note),
            newStatus = nextContributionStatus,
            newAccountId = resolvedAccountId,
            newAccountName = resolvedAccountName
        )
    }

    fun deleteContribution(
        planUi: PaymentPlanUiModel,
        contribution: PaymentContribution
    ) {
        val contribId = contribution.id
        val updatedTotalPaid = if (planUi.contributions.isNotEmpty()) {
            planUi.contributions
                .filter { it.id != contribId }
                .sumOf { it.amount }
                .coerceAtLeast(0.0)
        } else {
            (planUi.paidAmount - contribution.amount).coerceAtLeast(0.0)
        }
        val hasPendingBalance = updatedTotalPaid < planUi.plan.totalAmount - 0.009
        val nextStatus = when {
            hasPendingBalance -> PaymentPlanStatus.ACTIVE.name
            planUi.plan.status == PaymentPlanStatus.PAID.name -> PaymentPlanStatus.PAID.name
            else -> PaymentPlanStatus.COMPLETED.name
        }
        val remainingEnCajaAfterDelete = planUi.contributions
            .filter { it.id != contribId }
            .filter { it.resolveStatusForPlan(planUi.plan) == ContributionStatus.EN_CAJA }
            .sumOf { it.amount }
        val shouldClearFolderAfterDelete = remainingEnCajaAfterDelete <= 0.009 &&
            planUi.plan.normalizedWalletFolderSlot.isNotEmpty()
        if (shouldClearFolderAfterDelete) {
            sessionManuallyAssignedFolderPlanIds.remove(planUi.plan.id)
        }
        val updatedPlan = planUi.plan.copy(
            paidAmount = updatedTotalPaid,
            status = nextStatus,
            paidAtMillis = if (hasPendingBalance) 0L else planUi.plan.paidAtMillis,
            paidFromAccountId = if (hasPendingBalance) "" else planUi.plan.paidFromAccountId,
            paidFromAccountName = if (hasPendingBalance) "" else planUi.plan.paidFromAccountName,
            walletFolderSlot = if (shouldClearFolderAfterDelete) "" else planUi.plan.walletFolderSlot
        )

        var linkedPayrollIdToDelete: String? = null
        var updatedEmployeeForSync: EmployeeRecord? = null
        var linkedTxToDelete: LedgerTransaction? = null
        val affectedPayrollWeek = resolvePayrollPlanYearAndWeek(planUi)

        synchronized(stateLock) {
            if (contribId.isNotBlank()) {
                _optimisticallyDeletedContributionIds.update { it + contribId }
                _optimisticallyUpsertedContributions.update { it - contribId }
            }
            _optimisticallyUpsertedPlans.update { it + (planUi.plan.id to updatedPlan) }

            if (contribId.startsWith("liq_")) {
                val recId = contribId.removePrefix("liq_")
                if (recId.isNotBlank()) {
                    linkedPayrollIdToDelete = recId
                    optimisticDeletedPayrollIds = optimisticDeletedPayrollIds + recId
                    optimisticUpsertedPayrollRecords = optimisticUpsertedPayrollRecords - recId
                    recomputePayrollRecords()
                }
            }

            if (contribId.isNotBlank()) {
                val targetEmpId = contribution.payrollEmployeeId
                val empWithAdvance = _employees.value.find { emp ->
                    (targetEmpId.isBlank() || emp.id == targetEmpId) &&
                        emp.advances.any { it.id == contribId }
                }
                if (empWithAdvance != null) {
                    val updatedEmp = empWithAdvance.withRemovedAdvance(contribId)
                    updatedEmployeeForSync = updatedEmp
                    optimisticDeletedEmployeeIds = optimisticDeletedEmployeeIds - updatedEmp.id
                    optimisticUpsertedEmployees = optimisticUpsertedEmployees + (updatedEmp.id to updatedEmp)
                    val idx = remoteEmployees.indexOfFirst { it.id == updatedEmp.id }
                    remoteEmployees = if (idx >= 0) {
                        remoteEmployees.toMutableList().apply { set(idx, updatedEmp) }
                    } else {
                        remoteEmployees + updatedEmp
                    }
                    recomputeEmployees()
                }

                val syncedTxId = "tx_pay_$contribId"
                val currentData = (_dashboardState.value as? UiState.Success)?.data
                    ?: cachedDashboardByUser[currentUserId]
                linkedTxToDelete = currentData?.allTransactions?.find { it.id == syncedTxId }
                if (linkedTxToDelete != null) {
                    _optimisticallyDeletedTxIds.update { it + syncedTxId }
                    _optimisticallyUpsertedTxs.update { it - syncedTxId }
                }
            }

            refreshDashboardStateImmediate()
        }
        postBanner("Aporte eliminado")

        launchSyncTask {
            val result = repository.deletePaymentContribution(
                plan = planUi.plan,
                contributionId = contribution.id,
                newTotalPaid = updatedTotalPaid,
                clearWalletFolderSlot = shouldClearFolderAfterDelete
            )
            if (result.isSuccess) {
                commitAndReleaseTempPlans(upserted = mapOf(planUi.plan.id to updatedPlan))
                if (contribId.isNotBlank()) {
                    commitAndReleaseTempContributions(deletedIds = setOf(contribId))
                }
            } else {
                if (contribId.isNotBlank()) {
                    _optimisticallyDeletedContributionIds.update { it - contribId }
                }
                _optimisticallyUpsertedPlans.update { it - planUi.plan.id }
                refreshDashboardStateImmediate()
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al eliminar el aporte")
            }

            linkedPayrollIdToDelete?.let { recId ->
                repository.deletePayrollRecord(recId)
            }
            updatedEmployeeForSync?.let { emp ->
                repository.saveEmployee(emp)
            }
            linkedTxToDelete?.let { tx ->
                val txRes = repository.deleteTransaction(tx)
                if (txRes.isSuccess) {
                    commitAndReleaseTempTransactions(deletedIds = setOf(tx.id))
                }
            }
            affectedPayrollWeek?.let { (y, w) ->
                syncWeeklyPayrollPaymentPlan(y, w, allowCreateIfMissing = false)
            }
        }
    }

    private data class EmployeePayrollSettlement(
        val record: PayrollRecord,
        val liqContribution: PaymentContribution?,
        val expenseTx: LedgerTransaction?
    )

    fun markPaymentPlanAsPaid(
        planUi: PaymentPlanUiModel,
        paidFromAccountId: String = PaymentContribution.DIRECT_PAID_ACCOUNT_ID,
        paidFromAccountName: String = PaymentContribution.DIRECT_PAID_ACCOUNT_NAME,
        receiptImageBase64: String? = null,
        receiptMimeType: String = "image/jpeg",
        receiptWidth: Int = 0,
        receiptHeight: Int = 0,
        receiptSizeBytes: Int = 0
    ) {
        val isPayrollPlan = resolvePayrollPlanYearAndWeek(planUi) != null
        if (isPayrollPlan && _employees.value.isEmpty()) {
            // Ensure active employees and payroll records are hydrated before settling a payroll plan
            // so we always generate itemized per-employee records instead of a lump-sum fallback.
            viewModelScope.launch(Dispatchers.IO) {
                val loadedEmployees = withTimeoutOrNull(2500L) {
                    employeesFlow.firstOrNull { it.isNotEmpty() }
                }
                val loadedRecords = withTimeoutOrNull(1500L) {
                    payrollRecordsFlow.firstOrNull()
                }
                synchronized(stateLock) {
                    if (!loadedEmployees.isNullOrEmpty() && remoteEmployees.isEmpty()) {
                        remoteEmployees = loadedEmployees
                        recomputeEmployees()
                    }
                    if (loadedRecords != null && remotePayrollRecords.isEmpty()) {
                        remotePayrollRecords = loadedRecords
                        recomputePayrollRecords()
                    }
                }
                executeMarkPaymentPlanAsPaid(
                    planUi = planUi,
                    paidFromAccountId = paidFromAccountId,
                    paidFromAccountName = paidFromAccountName,
                    receiptImageBase64 = receiptImageBase64,
                    receiptMimeType = receiptMimeType,
                    receiptWidth = receiptWidth,
                    receiptHeight = receiptHeight,
                    receiptSizeBytes = receiptSizeBytes
                )
            }
            return
        }

        executeMarkPaymentPlanAsPaid(
            planUi = planUi,
            paidFromAccountId = paidFromAccountId,
            paidFromAccountName = paidFromAccountName,
            receiptImageBase64 = receiptImageBase64,
            receiptMimeType = receiptMimeType,
            receiptWidth = receiptWidth,
            receiptHeight = receiptHeight,
            receiptSizeBytes = receiptSizeBytes
        )
    }

    private fun executeMarkPaymentPlanAsPaid(
        planUi: PaymentPlanUiModel,
        paidFromAccountId: String = PaymentContribution.DIRECT_PAID_ACCOUNT_ID,
        paidFromAccountName: String = PaymentContribution.DIRECT_PAID_ACCOUNT_NAME,
        receiptImageBase64: String? = null,
        receiptMimeType: String = "image/jpeg",
        receiptWidth: Int = 0,
        receiptHeight: Int = 0,
        receiptSizeBytes: Int = 0
    ) {
        val remainingDelta = planUi.remainingAmount.coerceAtLeast(0.0)
        val hasRemainingToSettle = remainingDelta > 0.009
        val nowMs = System.currentTimeMillis()
        val settledDueMillis = if (planUi.plan.dueDateMillis > 0L) {
            PaymentPlan.normalizeCalendarDateMillis(planUi.plan.dueDateMillis)
        } else {
            nowMs
        }
        val hasNewReceipt = !receiptImageBase64.isNullOrBlank()
        val effectiveHasReceipt = hasNewReceipt || planUi.plan.hasReceipt

        // If this plan is a Payroll plan ("Nómina semana ..."), settle each pending employee individually
        // (saving their PayrollRecord, employee-tagged PaymentContribution, and Nómina LedgerTransaction)
        // instead of saving a single unidentified global lump-sum contribution.
        val payrollWeekPair = resolvePayrollPlanYearAndWeek(planUi, nowMs)
        val isPayrollPlan = payrollWeekPair != null
        val activeEmployees = _employees.value.filter { it.isActive }
        val employeeRows = if (isPayrollPlan) {
            computePayrollPlanEmployeeRows(
                planUi = planUi,
                employees = _employees.value,
                payrollRecords = _payrollRecords.value,
                nowMillis = nowMs
            )
        } else {
            emptyList()
        }

        val employeePayrollSettlements = if (payrollWeekPair != null && employeeRows.isNotEmpty()) {
            val (payYear, payWeek) = payrollWeekPair
            val (periodStartMillis, periodEndMillis) = PaymentPlan.computeWeekMondayToSaturdayNoonMillis(payYear, payWeek)
            val dayKeys = listOf("LUN", "MAR", "MIE", "JUE", "VIE", "SAB")
            val shortDateFmt = java.text.SimpleDateFormat("d MMM", java.util.Locale("es", "MX"))
            val (txY, txW) = LedgerTransaction.computeYearAndWeek(nowMs)

            employeeRows.mapNotNull { row ->
                if (row.officialReceipt != null || row.pendingNetPay <= 0.009) return@mapNotNull null

                val emp = row.employee
                val attSummary = dayKeys.joinToString(", ") { day ->
                    val label = when (row.weekAttendance[day].orEmpty()) {
                        AttendanceDayState.PRESENT.name -> "Asistió"
                        AttendanceDayState.ABSENT.name -> "Falta"
                        else -> "Sin asignar"
                    }
                    "$day: $label"
                }
                val priorItemsSummary = buildList {
                    row.weekAdvances.forEach { adv ->
                        val dStr = shortDateFmt.format(java.util.Date(adv.dateMillis.takeIf { it > 0L } ?: nowMs))
                        val reasonStr = adv.reason.ifBlank { "Adelanto" }
                        add("$dStr (-$${formatAmount(adv.amount)}: $reasonStr)")
                    }
                    row.priorPaidAbons.forEach { abono ->
                        val dStr = shortDateFmt.format(java.util.Date(abono.dateMillis.takeIf { it > 0L } ?: nowMs))
                        val noteStr = PaymentContribution.cleanStatusMarkers(abono.note).ifBlank { "Abono previo" }
                        add("$dStr (-$${formatAmount(abono.amount)}: $noteStr)")
                    }
                }
                val advancesSummary = if (priorItemsSummary.isNotEmpty()) {
                    " | Adelantos: " + priorItemsSummary.joinToString("; ")
                } else {
                    ""
                }
                val totalDeductions = emp.deductions + row.alreadyPaidTotal
                val recId = UUID.randomUUID().toString()
                val rec = PayrollRecord(
                    id = recId,
                    userId = currentUserId,
                    employeeId = emp.id,
                    employeeName = emp.name,
                    employeeRole = emp.role.ifBlank { "Operativo" },
                    employeePhone = emp.phone,
                    periodLabel = planUi.plan.displayLabel,
                    year = payYear,
                    weekOfYear = payWeek,
                    daysWorked = row.daysWorked,
                    basePay = row.baseEarned,
                    bonusAmount = emp.bonuses,
                    deductionAmount = totalDeductions,
                    netAmount = row.pendingNetPay,
                    status = PaymentStatus.PAID.name,
                    notes = "Asistencia: $attSummary$advancesSummary".take(490),
                    paidAtMillis = nowMs,
                    periodStartMillis = periodStartMillis,
                    periodEndMillis = periodEndMillis,
                    bonuses = emp.bonuses,
                    deductions = totalDeductions,
                    netPay = row.pendingNetPay,
                    paymentStatus = PaymentStatus.PAID.name
                ).normalized()

                val contribDelta = kotlin.math.round((row.pendingNetPay - row.enCajaTotal).coerceAtLeast(0.0) * 100.0) / 100.0
                val liqContrib = if (contribDelta > 0.009) {
                    PaymentContribution(
                        id = "liq_$recId",
                        userId = currentUserId,
                        planId = planUi.plan.id,
                        amount = contribDelta,
                        dateMillis = nowMs,
                        note = PaymentContribution.buildPayrollNote(
                            humanNote = "Liquidación: ${emp.name}",
                            status = ContributionStatus.PAGADO,
                            employeeId = emp.id,
                            movementType = PaymentContribution.PayrollMovementType.LIQUIDACION
                        ),
                        accountId = PaymentContribution.DIRECT_PAID_ACCOUNT_ID,
                        accountName = PaymentContribution.DIRECT_PAID_ACCOUNT_NAME
                    )
                } else {
                    null
                }

                val expenseTx = if (contribDelta > 0.009) {
                    LedgerTransaction(
                        id = "tx_pay_liq_$recId",
                        userId = currentUserId,
                        type = TransactionType.EXPENSE.name,
                        dateMillis = nowMs,
                        year = txY,
                        weekOfYear = txW,
                        category = "Nómina",
                        categoryType = CategoryType.CUSTOM.name,
                        amount = contribDelta.coerceAtLeast(0.0),
                        grossAmount = contribDelta.coerceAtLeast(0.0),
                        linkedExpenseReason = planUi.plan.id,
                        paymentStatus = PaymentStatus.PAID.name,
                        reason = "Pago nómina: ${emp.name}".take(200),
                        details = "${planUi.plan.displayLabel} • ${row.daysWorked.toInt()} días trabajados • ${rec.employeeRole}".take(500)
                    )
                } else {
                    null
                }

                EmployeePayrollSettlement(
                    record = rec,
                    liqContribution = liqContrib,
                    expenseTx = expenseTx
                )
            }
        } else {
            emptyList()
        }

        // When settling a Payroll plan per employee, replace any generic untagged EN_CAJA placeholder
        // contributions with the itemized per-employee liquidation contributions to avoid double-counting
        // and keep payroll records strictly attributed to each employee.
        val replacedUntaggedEnCajaIds = if (employeePayrollSettlements.isNotEmpty()) {
            planUi.contributions
                .filter { contrib ->
                    contrib.id.isNotBlank() &&
                        contrib.resolveStatusForPlan(planUi.plan) == ContributionStatus.EN_CAJA &&
                        activeEmployees.none { emp -> contributionMatchesPayrollEmployee(contrib, emp) }
                }
                .mapTo(HashSet()) { it.id }
        } else {
            emptySet()
        }

        // Move remaining existing contributions on this plan out of their cash/bank box directly to PAGADO
        val convertedExistingContribs = planUi.contributions.mapNotNull { contrib ->
            if (contrib.id in replacedUntaggedEnCajaIds) return@mapNotNull null
            val needsConversion = contrib.contributionStatus != ContributionStatus.PAGADO ||
                !contrib.accountId.equals(PaymentContribution.DIRECT_PAID_ACCOUNT_ID, ignoreCase = true) ||
                !contrib.accountName.equals(PaymentContribution.DIRECT_PAID_ACCOUNT_NAME, ignoreCase = true)
            if (needsConversion && contrib.id.isNotBlank()) {
                contrib.withContributionStatus(ContributionStatus.PAGADO)
            } else {
                null
            }
        }

        val currentDashDataForPaySync = (_dashboardState.value as? UiState.Success)?.data
            ?: cachedDashboardByUser[currentUserId]
        val convertedPayrollSiblingTxs = if (isPayrollPlan) {
            convertedExistingContribs.mapNotNull { converted ->
                val siblingTxId = "tx_pay_${converted.id}"
                val existingSibling = currentDashDataForPaySync?.allTransactions?.find { it.id == siblingTxId }
                existingSibling?.copy(
                    paymentStatus = PaymentStatus.PAID.name,
                    amount = converted.amount.coerceAtLeast(0.0),
                    grossAmount = converted.amount.coerceAtLeast(0.0),
                    category = "Nómina"
                ) ?: buildLinkedPayrollExpenseTx(
                    plan = planUi.plan,
                    contribution = converted,
                    status = ContributionStatus.PAGADO,
                    allowOverwriteExisting = true
                )
            }
        } else {
            emptyList()
        }
        val replacedUntaggedSiblingTxsToDelete = if (isPayrollPlan && replacedUntaggedEnCajaIds.isNotEmpty()) {
            replacedUntaggedEnCajaIds.mapNotNull { oldContribId ->
                val oldTxId = "tx_pay_$oldContribId"
                currentDashDataForPaySync?.allTransactions?.find { it.id == oldTxId }
            }
        } else {
            emptyList()
        }

        val employeeLiqContribs = employeePayrollSettlements.mapNotNull { it.liqContribution }
        val employeeLiqContribsSum = employeeLiqContribs.sumOf { it.amount }
        val employeeExpenseTxs = employeePayrollSettlements.mapNotNull { it.expenseTx } + convertedPayrollSiblingTxs

        val allEmployeesAlreadyLiquidated = isPayrollPlan &&
            employeeRows.isNotEmpty() &&
            employeeRows.all { it.officialReceipt != null || it.pendingNetPay <= 0.009 }

        val settlementContrib = when {
            employeePayrollSettlements.isNotEmpty() || allEmployeesAlreadyLiquidated -> null
            hasRemainingToSettle -> PaymentContribution(
                id = UUID.randomUUID().toString(),
                userId = currentUserId,
                planId = planUi.plan.id,
                amount = remainingDelta,
                dateMillis = nowMs,
                note = "Liquidación de saldo pendiente"
            ).withContributionStatus(ContributionStatus.PAGADO)
            else -> null
        }

        val survivingExistingSum = if (planUi.contributions.isNotEmpty()) {
            planUi.contributions
                .filter { it.id !in replacedUntaggedEnCajaIds }
                .sumOf { it.amount }
        } else {
            planUi.paidAmount
        }
        val addedContribsSum = employeeLiqContribsSum + (settlementContrib?.amount ?: 0.0)
        val effectivePaid = maxOf(survivingExistingSum + addedContribsSum, planUi.plan.totalAmount)

        val releasedFolderSlot = planUi.plan.normalizedWalletFolderSlot
        if (releasedFolderSlot.isNotEmpty()) {
            sessionManuallyAssignedFolderPlanIds.remove(planUi.plan.id)
        }
        val paidPlan = planUi.plan.copy(
            paidAmount = effectivePaid,
            status = PaymentPlanStatus.PAID.name,
            paidFromAccountId = paidFromAccountId,
            paidFromAccountName = paidFromAccountName,
            paidAtMillis = settledDueMillis,
            hasReceipt = effectiveHasReceipt,
            walletFolderSlot = ""
        )

        val optimisticContribsMap = buildMap<String, PaymentContribution> {
            convertedExistingContribs.forEach { put(it.id, it) }
            employeeLiqContribs.forEach { put(it.id, it) }
            if (settlementContrib != null) {
                put(settlementContrib.id, settlementContrib)
            }
        }
        val optimisticTxsMap = employeeExpenseTxs.associateBy { it.id }

        val optimisticReceipt = if (hasNewReceipt && receiptImageBase64 != null) {
            PaymentPlanReceipt(
                id = planUi.plan.id,
                userId = currentUserId,
                planId = planUi.plan.id,
                imageBase64 = receiptImageBase64,
                mimeType = PaymentPlanReceipt.sanitizeMimeType(receiptMimeType),
                width = receiptWidth.toLong().coerceIn(1L, 8000L),
                height = receiptHeight.toLong().coerceIn(1L, 8000L),
                sizeBytes = receiptSizeBytes.toLong().coerceIn(1L, PaymentPlanReceipt.MAX_BINARY_BYTES)
            )
        } else {
            null
        }

        synchronized(stateLock) {
            if (employeePayrollSettlements.isNotEmpty()) {
                employeePayrollSettlements.forEach { settlement ->
                    optimisticDeletedPayrollIds = optimisticDeletedPayrollIds - settlement.record.id
                    optimisticUpsertedPayrollRecords = optimisticUpsertedPayrollRecords + (settlement.record.id to settlement.record)
                }
                recomputePayrollRecords()
            }
            if (replacedUntaggedEnCajaIds.isNotEmpty()) {
                _optimisticallyDeletedContributionIds.update { it + replacedUntaggedEnCajaIds }
                _optimisticallyUpsertedContributions.update { it - replacedUntaggedEnCajaIds }
            }
            if (optimisticContribsMap.isNotEmpty()) {
                _optimisticallyUpsertedContributions.update { it + optimisticContribsMap }
            }
            if (optimisticTxsMap.isNotEmpty()) {
                _optimisticallyUpsertedTxs.update { it + optimisticTxsMap }
            }
            if (replacedUntaggedSiblingTxsToDelete.isNotEmpty()) {
                val delTxIds = replacedUntaggedSiblingTxsToDelete.mapTo(HashSet()) { it.id }
                _optimisticallyDeletedTxIds.update { it + delTxIds }
                _optimisticallyUpsertedTxs.update { it - delTxIds }
            }
            _optimisticallyUpsertedPlans.update { it + (paidPlan.id to paidPlan) }
            if (optimisticReceipt != null) {
                _paymentPlanReceipts.update { it + (planUi.plan.id to optimisticReceipt) }
                _receiptErrorByPlanId.update { it - planUi.plan.id }
            }
            refreshDashboardStateImmediate()
        }

        val releasedSlotSuffix = if (releasedFolderSlot.isNotEmpty()) {
            " • Hoja $releasedFolderSlot liberada"
        } else {
            ""
        }
        val bannerMessage = when {
            employeePayrollSettlements.isNotEmpty() -> {
                val summaryNames = employeePayrollSettlements.take(3).joinToString(", ") { s ->
                    "${s.record.employeeName} ($${formatAmount(s.record.netPay)})"
                }
                val extraCount = employeePayrollSettlements.size - 3
                val suffix = if (extraCount > 0) " y $extraCount más" else ""
                "¡Nómina liquidada! Pagos registrados: $summaryNames$suffix$releasedSlotSuffix"
            }
            hasNewReceipt -> "¡'${planUi.plan.displayLabel}' pagado con comprobante!$releasedSlotSuffix"
            else -> "¡'${planUi.plan.displayLabel}' liquidado y movido a Pagos Completados!$releasedSlotSuffix"
        }
        postBanner(bannerMessage)

        launchSyncTask {
            employeePayrollSettlements.forEach { settlement ->
                repository.savePayrollRecord(settlement.record).exceptionOrNull()?.let { e ->
                    Log.w(TAG, "Error saving individual payroll record on plan liquidation", e)
                }
            }
            employeeLiqContribs.forEach { liq ->
                repository.addPaymentContribution(
                    plan = planUi.plan,
                    amount = liq.amount,
                    dateMillis = liq.dateMillis,
                    note = liq.note,
                    newTotalPaid = effectivePaid,
                    contributionId = liq.id,
                    accountId = liq.accountId,
                    accountName = liq.accountName,
                    contributionStatus = ContributionStatus.PAGADO
                )
            }
            if (settlementContrib != null) {
                repository.addPaymentContribution(
                    plan = planUi.plan,
                    amount = settlementContrib.amount,
                    dateMillis = settlementContrib.dateMillis,
                    note = settlementContrib.note,
                    newTotalPaid = effectivePaid,
                    contributionId = settlementContrib.id,
                    accountId = PaymentContribution.DIRECT_PAID_ACCOUNT_ID,
                    accountName = PaymentContribution.DIRECT_PAID_ACCOUNT_NAME,
                    contributionStatus = ContributionStatus.PAGADO
                )
            }
            employeeExpenseTxs.forEach { tx ->
                val txRes = repository.addTransactionWithSync(tx)
                if (txRes.isSuccess) {
                    commitAndReleaseTempTransactions(upserted = mapOf(tx.id to tx))
                }
            }
            replacedUntaggedSiblingTxsToDelete.forEach { oldTx ->
                val delRes = repository.deleteTransaction(oldTx)
                if (delRes.isSuccess) {
                    commitAndReleaseTempTransactions(deletedIds = setOf(oldTx.id))
                }
            }
            val result = repository.markPaymentPlanAsPaid(
                plan = planUi.plan,
                paidAmount = effectivePaid,
                paidFromAccountId = paidFromAccountId,
                paidFromAccountName = paidFromAccountName,
                paidAtMillis = settledDueMillis,
                contributionsToMarkPaid = convertedExistingContribs,
                hasReceipt = effectiveHasReceipt,
                contributionIdsToDelete = replacedUntaggedEnCajaIds.toList()
            )
            if (result.isSuccess) {
                if (optimisticContribsMap.isNotEmpty() || replacedUntaggedEnCajaIds.isNotEmpty()) {
                    commitAndReleaseTempContributions(
                        upserted = optimisticContribsMap,
                        deletedIds = replacedUntaggedEnCajaIds
                    )
                }
                commitAndReleaseTempPlans(upserted = mapOf(paidPlan.id to paidPlan))
                if (optimisticReceipt != null && receiptImageBase64 != null) {
                    val receiptRes = repository.savePaymentPlanReceipt(
                        planId = planUi.plan.id,
                        imageBase64 = receiptImageBase64,
                        mimeType = receiptMimeType,
                        width = receiptWidth,
                        height = receiptHeight,
                        sizeBytes = receiptSizeBytes,
                        alsoFlagPlanHasReceipt = false
                    )
                    if (receiptRes.isFailure) {
                        postBanner("Pago guardado, pero hubo un error al subir el comprobante.")
                    }
                }
            } else {
                if (replacedUntaggedEnCajaIds.isNotEmpty()) {
                    _optimisticallyDeletedContributionIds.update { it - replacedUntaggedEnCajaIds }
                }
                if (optimisticContribsMap.isNotEmpty()) {
                    _optimisticallyUpsertedContributions.update { it - optimisticContribsMap.keys }
                }
                _optimisticallyUpsertedPlans.update { it - paidPlan.id }
                if (optimisticReceipt != null) {
                    _paymentPlanReceipts.update { it - planUi.plan.id }
                }
                refreshDashboardStateImmediate()
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al marcar el plan como pagado")
            }
        }
    }

    fun loadPaymentPlanReceipt(planId: String, forceRefresh: Boolean = false) {
        val cleanId = planId.trim()
        if (cleanId.isBlank()) return
        if (!forceRefresh && _paymentPlanReceipts.value.containsKey(cleanId)) return
        if (cleanId in _loadingReceiptPlanIds.value) return

        _loadingReceiptPlanIds.update { it + cleanId }
        _receiptErrorByPlanId.update { it - cleanId }
        viewModelScope.launch(Dispatchers.IO) {
            val result = repository.getPaymentPlanReceipt(cleanId)
            _loadingReceiptPlanIds.update { it - cleanId }
            result.fold(
                onSuccess = { receipt ->
                    if (receipt != null && receipt.imageBase64.isNotBlank()) {
                        _paymentPlanReceipts.update { it + (cleanId to receipt) }
                    } else {
                        _receiptErrorByPlanId.update {
                            it + (cleanId to "No se encontró el archivo del comprobante.")
                        }
                    }
                },
                onFailure = { err ->
                    _receiptErrorByPlanId.update {
                        it + (cleanId to (err.localizedMessage ?: "No se pudo cargar el comprobante."))
                    }
                }
            )
        }
    }

    fun attachReceiptToPaymentPlan(
        planUi: PaymentPlanUiModel,
        imageBase64: String,
        mimeType: String,
        width: Int,
        height: Int,
        sizeBytes: Int
    ) {
        val planId = planUi.plan.id
        if (planId.isBlank() || imageBase64.isBlank()) return
        val receipt = PaymentPlanReceipt(
            id = planId,
            userId = currentUserId,
            planId = planId,
            imageBase64 = imageBase64,
            mimeType = PaymentPlanReceipt.sanitizeMimeType(mimeType),
            width = width.toLong().coerceIn(1L, 8000L),
            height = height.toLong().coerceIn(1L, 8000L),
            sizeBytes = sizeBytes.toLong().coerceIn(1L, PaymentPlanReceipt.MAX_BINARY_BYTES)
        )
        val updatedPlan = planUi.plan.copy(hasReceipt = true)
        _paymentPlanReceipts.update { it + (planId to receipt) }
        _receiptErrorByPlanId.update { it - planId }
        _optimisticallyUpsertedPlans.update { it + (planId to updatedPlan) }
        refreshDashboardStateImmediate()
        postBanner("Comprobante guardado en '${planUi.plan.displayLabel}'.")

        launchSyncTask {
            val res = repository.savePaymentPlanReceipt(
                planId = planId,
                imageBase64 = imageBase64,
                mimeType = mimeType,
                width = width,
                height = height,
                sizeBytes = sizeBytes,
                alsoFlagPlanHasReceipt = true
            )
            if (res.isSuccess) {
                commitAndReleaseTempPlans(upserted = mapOf(planId to updatedPlan))
            } else {
                postBanner(res.exceptionOrNull()?.localizedMessage ?: "Error al guardar el comprobante")
            }
        }
    }

    // --- FINANCIAL ACCOUNTS & TRANSFERS ("EFECTIVO / CUENTAS") ACTIONS ---

    fun saveFinancialAccount(
        accountId: String = "",
        name: String,
        accountType: FinancialAccountType,
        initialBalance: Double,
        isPreset: Boolean = false,
        sortOrder: Long = 10L,
        isExistingInFirestore: Boolean = false
    ) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        val effectiveId = accountId.ifBlank { "acc_${UUID.randomUUID()}" }
        val account = FinancialAccount(
            id = effectiveId,
            userId = currentUserId,
            name = cleanName,
            accountType = accountType.name,
            initialBalance = initialBalance,
            isPreset = isPreset,
            sortOrder = sortOrder
        )
        _optimisticallyUpsertedAccounts.update { it + (effectiveId to account) }
        refreshDashboardStateImmediate()
        postBanner(
            if (isExistingInFirestore || isPreset) {
                "¡Cuenta '$cleanName' actualizada!"
            } else {
                "¡Cuenta '$cleanName' agregada!"
            }
        )

        launchSyncTask {
            val result = repository.saveFinancialAccount(
                account = account,
                isExistingInFirestore = isExistingInFirestore
            )
            if (result.isSuccess) {
                commitAndReleaseTempAccounts(upserted = mapOf(effectiveId to account))
            } else {
                _optimisticallyUpsertedAccounts.update { it - effectiveId }
                refreshDashboardStateImmediate()
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al guardar la cuenta")
            }
        }
    }

    fun deleteFinancialAccount(accountUi: FinancialAccountUiModel) {
        if (!accountUi.isPersistedInFirestore) return
        val accId = accountUi.account.id
        if (accId.isNotBlank()) {
            _optimisticallyDeletedAccountIds.update { it + accId }
            _optimisticallyUpsertedAccounts.update { it - accId }
            refreshDashboardStateImmediate()
        }
        postBanner("Cuenta '${accountUi.account.name}' eliminada")

        launchSyncTask {
            val result = repository.deleteFinancialAccount(accountUi.account.id)
            if (result.isSuccess) {
                if (accId.isNotBlank()) {
                    commitAndReleaseTempAccounts(deletedIds = setOf(accId))
                }
            } else {
                if (accId.isNotBlank()) {
                    _optimisticallyDeletedAccountIds.update { it - accId }
                    refreshDashboardStateImmediate()
                }
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al eliminar la cuenta")
            }
        }
    }

    fun transferBetweenAccounts(
        fromAccount: FinancialAccount,
        toAccount: FinancialAccount,
        amount: Double,
        dateMillis: Long = System.currentTimeMillis(),
        note: String = ""
    ) {
        if (fromAccount.id == toAccount.id || amount <= 0.0) return
        val trfId = "trf_${UUID.randomUUID()}"
        val optTransfer = AccountTransfer(
            id = trfId,
            userId = currentUserId,
            fromAccountId = fromAccount.id,
            fromAccountName = fromAccount.name,
            toAccountId = toAccount.id,
            toAccountName = toAccount.name,
            amount = amount,
            dateMillis = dateMillis,
            note = note.trim()
        )
        _optimisticallyUpsertedTransfers.update { it + (trfId to optTransfer) }
        refreshDashboardStateImmediate()
        postBanner("¡Transferencia de $${formatAmount(amount)} de ${fromAccount.name} a ${toAccount.name} realizada!")

        launchSyncTask {
            val result = repository.addAccountTransfer(
                fromAccountId = fromAccount.id,
                fromAccountName = fromAccount.name,
                toAccountId = toAccount.id,
                toAccountName = toAccount.name,
                amount = amount,
                dateMillis = dateMillis,
                note = note,
                transferId = trfId
            )
            if (result.isSuccess) {
                commitAndReleaseTempTransfers(upserted = mapOf(trfId to optTransfer))
            } else {
                _optimisticallyUpsertedTransfers.update { it - trfId }
                refreshDashboardStateImmediate()
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al realizar la transferencia")
            }
        }
    }

    fun deleteAccountTransfer(transferId: String) {
        if (transferId.isBlank()) return
        if (transferId.isNotBlank()) {
            _optimisticallyDeletedTransferIds.update { it + transferId }
            _optimisticallyUpsertedTransfers.update { it - transferId }
            refreshDashboardStateImmediate()
        }
        postBanner("Transferencia eliminada")

        launchSyncTask {
            val result = repository.deleteAccountTransfer(transferId)
            if (result.isSuccess) {
                if (transferId.isNotBlank()) {
                    commitAndReleaseTempTransfers(deletedIds = setOf(transferId))
                }
            } else {
                if (transferId.isNotBlank()) {
                    _optimisticallyDeletedTransferIds.update { it - transferId }
                    refreshDashboardStateImmediate()
                }
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al eliminar transferencia")
            }
        }
    }

    fun createQuickLoanFromPlan(
        planUi: PaymentPlanUiModel,
        reason: String,
        amount: Double,
        dateMillis: Long = System.currentTimeMillis()
    ) {
        val cleanReason = reason.trim().ifBlank { "Préstamo rápido" }
        if (amount <= 0.0) return
        val trfId = "trf_${UUID.randomUUID()}"
        val optTransfer = AccountTransfer(
            id = trfId,
            userId = currentUserId,
            fromAccountId = "plan_loan:${planUi.plan.id}",
            fromAccountName = planUi.plan.displayLabel.take(80),
            toAccountId = "quick_loan_active",
            toAccountName = cleanReason.take(80),
            amount = amount,
            dateMillis = dateMillis,
            note = "PRESTAMO_RAPIDO"
        )
        _optimisticallyUpsertedTransfers.update { it + (trfId to optTransfer) }
        refreshDashboardStateImmediate()
        postBanner("¡Préstamo rápido de $${formatAmount(amount)} tomado de ${planUi.plan.displayLabel}!")

        launchSyncTask {
            val result = repository.addAccountTransfer(
                fromAccountId = "plan_loan:${planUi.plan.id}",
                fromAccountName = planUi.plan.displayLabel.take(80),
                toAccountId = "quick_loan_active",
                toAccountName = cleanReason.take(80),
                amount = amount,
                dateMillis = dateMillis,
                note = "PRESTAMO_RAPIDO",
                transferId = trfId
            )
            if (result.isSuccess) {
                commitAndReleaseTempTransfers(upserted = mapOf(trfId to optTransfer))
            } else {
                _optimisticallyUpsertedTransfers.update { it - trfId }
                refreshDashboardStateImmediate()
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al registrar el préstamo rápido")
            }
        }
    }

    fun returnQuickLoan(
        loan: QuickLoanUiModel
    ) {
        if (loan.transferId.isBlank()) return
        val returnedTrf = AccountTransfer(
            id = loan.transferId,
            userId = currentUserId,
            fromAccountId = "plan_loan:${loan.planId}",
            fromAccountName = loan.planLabel,
            toAccountId = "quick_loan_returned",
            toAccountName = loan.reason,
            amount = loan.amount,
            dateMillis = loan.dateMillis,
            note = "Devolver dinero"
        )
        _optimisticallyUpsertedTransfers.update { it + (loan.transferId to returnedTrf) }
        refreshDashboardStateImmediate()
        postBanner("¡Dinero devuelto ($${formatAmount(loan.amount)}) a ${loan.planLabel} con motivo 'Devolver dinero'!")

        launchSyncTask {
            val result = repository.returnQuickLoanTransfer(
                transferId = loan.transferId,
                returnReason = "Devolver dinero"
            )
            if (result.isSuccess) {
                commitAndReleaseTempTransfers(upserted = mapOf(loan.transferId to returnedTrf))
            } else {
                _optimisticallyUpsertedTransfers.update { it - loan.transferId }
                refreshDashboardStateImmediate()
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al devolver el préstamo")
            }
        }
    }

    fun addManualAccountMovement(
        account: FinancialAccount,
        amount: Double,
        isIncome: Boolean,
        concept: String,
        dateMillis: Long = System.currentTimeMillis()
    ) {
        val cleanConcept = concept.trim().ifBlank { if (isIncome) "Ingreso manual" else "Retiro manual" }
        if (amount <= 0.0) return
        val trfId = "trf_${UUID.randomUUID()}"
        val optTransfer = if (isIncome) {
            AccountTransfer(
                id = trfId,
                userId = currentUserId,
                fromAccountId = "manual_income",
                fromAccountName = cleanConcept.take(80),
                toAccountId = account.id,
                toAccountName = account.name.take(80),
                amount = amount,
                dateMillis = dateMillis,
                note = cleanConcept.take(200)
            )
        } else {
            AccountTransfer(
                id = trfId,
                userId = currentUserId,
                fromAccountId = account.id,
                fromAccountName = account.name.take(80),
                toAccountId = "manual_outflow",
                toAccountName = cleanConcept.take(80),
                amount = amount,
                dateMillis = dateMillis,
                note = cleanConcept.take(200)
            )
        }
        _optimisticallyUpsertedTransfers.update { it + (trfId to optTransfer) }
        refreshDashboardStateImmediate()
        postBanner(
            if (isIncome) {
                "¡Ingreso manual de $${formatAmount(amount)} registrado en ${account.name}!"
            } else {
                "¡Salida manual de $${formatAmount(amount)} registrada en ${account.name}!"
            }
        )

        launchSyncTask {
            val result = if (isIncome) {
                repository.addAccountTransfer(
                    fromAccountId = "manual_income",
                    fromAccountName = cleanConcept.take(80),
                    toAccountId = account.id,
                    toAccountName = account.name.take(80),
                    amount = amount,
                    dateMillis = dateMillis,
                    note = cleanConcept.take(200),
                    transferId = trfId
                )
            } else {
                repository.addAccountTransfer(
                    fromAccountId = account.id,
                    fromAccountName = account.name.take(80),
                    toAccountId = "manual_outflow",
                    toAccountName = cleanConcept.take(80),
                    amount = amount,
                    dateMillis = dateMillis,
                    note = cleanConcept.take(200),
                    transferId = trfId
                )
            }
            if (result.isSuccess) {
                commitAndReleaseTempTransfers(upserted = mapOf(trfId to optTransfer))
            } else {
                _optimisticallyUpsertedTransfers.update { it - trfId }
                refreshDashboardStateImmediate()
                postBanner(result.exceptionOrNull()?.localizedMessage ?: "Error al guardar movimiento manual")
            }
        }
    }

    private data class CoreLedgerSnapshot(
        val transactions: List<LedgerTransaction>,
        val categories: List<LedgerCategory>,
        val pointsOfSale: List<PointOfSale>,
        val products: List<InvestmentProduct>,
        val hasPendingWrites: Boolean
    )

    private data class PaymentAndAccountsSnapshot(
        val plans: List<PaymentPlan>,
        val contributions: List<PaymentContribution>,
        val accounts: List<FinancialAccount>,
        val transfers: List<AccountTransfer>
    )

    companion object {
        private const val TAG = "LedgerVM"

        private val TX_COMPARATOR = compareByDescending<LedgerTransaction> { it.dateMillis }
            .thenByDescending { it.createdAt?.seconds ?: 0L }
        private val CATEGORY_COMPARATOR = compareBy<LedgerCategory> { it.name.lowercase() }
        private val POS_COMPARATOR = compareBy<PointOfSale> { it.name.lowercase() }
        private val PRODUCT_COMPARATOR = compareBy<InvestmentProduct> { it.name.lowercase() }
        private val PLAN_COMPARATOR = compareBy<PaymentPlan> { it.dueDateMillis }
            .thenBy { it.installmentNumber }
        private val CONTRIBUTION_COMPARATOR = compareByDescending<PaymentContribution> { it.dateMillis }
            .thenByDescending { it.createdAt?.seconds ?: 0L }
        private val ACCOUNT_COMPARATOR = compareBy<FinancialAccount> { it.sortOrder }
            .thenBy { it.name.lowercase() }
        private val TRANSFER_COMPARATOR = compareByDescending<AccountTransfer> { it.dateMillis }
            .thenByDescending { it.createdAt?.seconds ?: 0L }

        fun formatAmount(value: Double): String = String.format(Locale.US, "%,.2f", value)

        /**
         * Builds the list of [PaymentPlanUiModel] with:
         * - Business days (Mon-Sat) from max(today, startDate) to dueDate
         * - Recommended daily contribution rounded to the nearest multiple of 10
         * - Intelligent current-day recognition (if already contributed today, does not prompt again until tomorrow)
         * - Monday-to-Saturday traffic light indicators (cutting off days after the due date in the due week)
         */
        private val INSTALLMENT_BRACKET_REGEX = Regex("""\[\s*(\d+)\s*/\s*(\d+)\s*\]""")

        private fun parseInstallmentInfo(plan: PaymentPlan): Pair<Int, Int> {
            val combinedText = "${plan.displayLabel} ${plan.name}"
            val match = INSTALLMENT_BRACKET_REGEX.find(combinedText)
            if (match != null) {
                val k = match.groupValues[1].toIntOrNull() ?: plan.installmentNumber.toInt()
                val n = match.groupValues[2].toIntOrNull() ?: plan.totalInstallments.toInt()
                return k.coerceAtLeast(1) to n.coerceAtLeast(1)
            }
            return plan.installmentNumber.toInt().coerceAtLeast(1) to plan.totalInstallments.toInt().coerceAtLeast(1)
        }

        private fun extractBaseSeriesNameKey(plan: PaymentPlan): String {
            val rawTitle = plan.displayLabel.ifBlank { plan.name }
            val baseName = rawTitle.substringBefore("[").replace("&", "").trim()
            return normalizePatternText(baseName)
        }

        private fun isSameRecurringSeries(planA: PaymentPlan, planB: PaymentPlan): Boolean {
            if (planA.groupId.isNotBlank() && planB.groupId.isNotBlank() && planA.groupId.trim() == planB.groupId.trim()) {
                return true
            }
            val nameA = extractBaseSeriesNameKey(planA)
            val nameB = extractBaseSeriesNameKey(planB)
            return nameA.isNotBlank() && nameA == nameB
        }

        private fun mondayOfWeekMillis(dayMillis: Long): Long {
            return Calendar.getInstance().apply {
                firstDayOfWeek = Calendar.MONDAY
                timeInMillis = PaymentPlan.startOfDayMillis(dayMillis)
                val dow = get(Calendar.DAY_OF_WEEK)
                val diffToMonday = if (dow == Calendar.SUNDAY) -6 else (Calendar.MONDAY - dow)
                add(Calendar.DAY_OF_YEAR, diffToMonday)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        /**
         * Builds the list of [PaymentPlanUiModel] with:
         * - Business days (Mon-Sat) from effectiveStartDate to dueDate
         * - Recommended daily contribution rounded to the nearest multiple of 10
         * - Intelligent current-day recognition (if already contributed today, does not prompt again until tomorrow)
         * - Strict active contribution cycle check (`hasStartedCycle`) so accounts whose start date has not yet
         *   been reached or that belong to future recurring cycles are never included in "Total a aportar hoy".
         */
        private data class IndexedPlanMeta(
            val plan: PaymentPlan,
            val installmentIdx: Int,
            val totalInstallmentsCount: Int,
            val isRecurringSeries: Boolean,
            val normalizedDueMillis: Long,
            val planDueDay: Long,
            val groupKey: String,
            val nameSeriesKey: String
        )

        fun buildPaymentPlanUiModels(
            plans: List<PaymentPlan>,
            contributions: List<PaymentContribution>,
            todayMillis: Long = System.currentTimeMillis(),
            nonWorkingDateKeys: Set<String> = emptySet()
        ): List<PaymentPlanUiModel> {
            if (plans.isEmpty()) return emptyList()
            val contribsByPlan = contributions.groupBy { it.planId }
            val todayStart = PaymentPlan.startOfDayMillis(todayMillis)
            val todayMonday = mondayOfWeekMillis(todayStart)

            val metas = plans.map { plan ->
                val (installmentIdx, totalInstallmentsCount) = parseInstallmentInfo(plan)
                val isRecurringSeries = plan.isRecurring || totalInstallmentsCount > 1 || installmentIdx > 1
                val normalizedDueMillis = if (plan.dueDateMillis > 0L) {
                    PaymentPlan.normalizeCalendarDateMillis(plan.dueDateMillis)
                } else {
                    todayMillis
                }
                val planDueDay = PaymentPlan.startOfDayMillis(normalizedDueMillis)
                val grpKey = plan.groupId.trim()
                val nameKey = extractBaseSeriesNameKey(plan)
                IndexedPlanMeta(
                    plan = plan,
                    installmentIdx = installmentIdx,
                    totalInstallmentsCount = totalInstallmentsCount,
                    isRecurringSeries = isRecurringSeries,
                    normalizedDueMillis = normalizedDueMillis,
                    planDueDay = planDueDay,
                    groupKey = grpKey,
                    nameSeriesKey = nameKey
                )
            }.sortedWith(
                compareBy<IndexedPlanMeta> { it.plan.dueDateMillis }
                    .thenBy { it.installmentIdx }
            )

            val byGroupKey = HashMap<String, MutableList<IndexedPlanMeta>>()
            val byNameKey = HashMap<String, MutableList<IndexedPlanMeta>>()
            for (m in metas) {
                if (m.groupKey.isNotEmpty()) {
                    byGroupKey.getOrPut(m.groupKey) { ArrayList(4) }.add(m)
                }
                if (m.nameSeriesKey.isNotEmpty()) {
                    byNameKey.getOrPut(m.nameSeriesKey) { ArrayList(4) }.add(m)
                }
            }

            return metas.map { meta ->
                val plan = meta.plan
                val installmentIdx = meta.installmentIdx
                val totalInstallmentsCount = meta.totalInstallmentsCount
                val isRecurringSeries = meta.isRecurringSeries
                val normalizedDueMillis = meta.normalizedDueMillis
                val planDueDay = meta.planDueDay
                val dueMonday = mondayOfWeekMillis(planDueDay)

                val rawStartDay = if (plan.startDateMillis > 0L) {
                    PaymentPlan.startOfDayMillis(PaymentPlan.normalizeCalendarDateMillis(plan.startDateMillis))
                } else {
                    dueMonday.coerceAtMost(planDueDay)
                }

                val seriesPeers = if (isRecurringSeries && installmentIdx > 1) {
                    val grpPeers = if (meta.groupKey.isNotEmpty()) byGroupKey[meta.groupKey].orEmpty() else emptyList()
                    val namePeers = if (meta.nameSeriesKey.isNotEmpty()) byNameKey[meta.nameSeriesKey].orEmpty() else emptyList()
                    if (grpPeers.isEmpty()) namePeers else if (namePeers.isEmpty()) grpPeers else (grpPeers + namePeers)
                } else {
                    emptyList()
                }

                val earlierSeriesInstallments = if (seriesPeers.isNotEmpty()) {
                    seriesPeers.filter { other ->
                        other.plan.id != plan.id &&
                            other.installmentIdx < installmentIdx &&
                            other.planDueDay < planDueDay
                    }
                } else {
                    emptyList()
                }

                val freq = try {
                    PaymentPlanFrequency.valueOf(plan.frequency)
                } catch (_: Exception) {
                    if (isRecurringSeries) PaymentPlanFrequency.WEEKLY else PaymentPlanFrequency.NONE
                }

                val effectivePlanStartDay = if (isRecurringSeries && installmentIdx > 1) {
                    val latestEarlierDueDay = earlierSeriesInstallments
                        .maxOfOrNull { it.planDueDay }
                    val dayAfterPrevDue = if (latestEarlierDueDay != null && latestEarlierDueDay > 0L) {
                        Calendar.getInstance().apply {
                            timeInMillis = latestEarlierDueDay
                            add(Calendar.DAY_OF_YEAR, 1)
                        }.timeInMillis
                    } else {
                        0L
                    }

                    val earliestCycleWindowStart = if (freq == PaymentPlanFrequency.WEEKLY || freq == PaymentPlanFrequency.NONE) {
                        dueMonday
                    } else {
                        Calendar.getInstance().apply {
                            timeInMillis = planDueDay
                            when (freq) {
                                PaymentPlanFrequency.BIWEEKLY -> add(Calendar.DAY_OF_YEAR, -13)
                                PaymentPlanFrequency.MONTHLY -> add(Calendar.MONTH, -1)
                                else -> add(Calendar.DAY_OF_YEAR, -6)
                            }
                        }.timeInMillis
                    }

                    val cycleBaseStart = maxOf(dayAfterPrevDue, earliestCycleWindowStart)
                    if (rawStartDay > planDueDay) {
                        rawStartDay.coerceAtMost(planDueDay)
                    } else if (dueMonday > todayMonday) {
                        maxOf(rawStartDay, cycleBaseStart).coerceAtMost(planDueDay)
                    } else {
                        cycleBaseStart.coerceAtMost(planDueDay)
                    }
                } else if (plan.startDateMillis > 0L && rawStartDay <= todayStart) {
                    // Start date was explicitly specified by the user as today or earlier - honor it directly
                    rawStartDay.coerceAtMost(planDueDay)
                } else if (freq == PaymentPlanFrequency.WEEKLY && dueMonday > todayMonday) {
                    maxOf(rawStartDay, dueMonday).coerceAtMost(planDueDay)
                } else {
                    rawStartDay.coerceAtMost(planDueDay)
                }

                val rawPlanContribs = contribsByPlan[plan.id] ?: emptyList()
                val rawPaidSum = rawPlanContribs.sumOf { it.amount }
                val preliminaryPaid = if (rawPlanContribs.isNotEmpty()) rawPaidSum else plan.paidAmount
                val preliminaryRemaining = (plan.totalAmount - preliminaryPaid).coerceAtLeast(0.0)
                val isMarkedAsPaid = preliminaryRemaining <= 0.009 &&
                    plan.status == PaymentPlanStatus.PAID.name &&
                    (plan.paidAtMillis > 0L || plan.paidFromAccountId.isNotBlank() || plan.paidFromAccountName.isNotBlank())

                // When a plan is marked as PAID, all of its contributions belong to PAGADO (removed from cash/bank boxes)
                val planContribs = rawPlanContribs
                    .map { rawContrib ->
                        val resolved = if (isMarkedAsPaid) {
                            ContributionStatus.PAGADO
                        } else {
                            rawContrib.resolveStatusForPlan(plan)
                        }
                        if (rawContrib.contributionStatus != resolved ||
                            (resolved == ContributionStatus.PAGADO &&
                                !rawContrib.accountId.equals(PaymentContribution.DIRECT_PAID_ACCOUNT_ID, ignoreCase = true))
                        ) {
                            rawContrib.withContributionStatus(resolved)
                        } else {
                            rawContrib
                        }
                    }
                    .sortedByDescending { it.dateMillis }
                val paidFromContribs = planContribs.sumOf { it.amount }
                val enCajaSum = planContribs
                    .filter { it.contributionStatus == ContributionStatus.EN_CAJA }
                    .sumOf { it.amount }
                val pagadoSum = planContribs
                    .filter { it.contributionStatus == ContributionStatus.PAGADO }
                    .sumOf { it.amount }
                val effectivePaid = if (planContribs.isNotEmpty()) {
                    paidFromContribs
                } else {
                    plan.paidAmount
                }
                val remaining = (plan.totalAmount - effectivePaid).coerceAtLeast(0.0)
                val hasPendingBalance = remaining > 0.009
                val isCompleted = !hasPendingBalance && (
                    (plan.totalAmount > 0.0 && effectivePaid >= plan.totalAmount - 0.009) ||
                        plan.status == PaymentPlanStatus.COMPLETED.name ||
                        plan.status == PaymentPlanStatus.PAID.name
                    )

                val todayContribs = planContribs.filter {
                    PaymentPlan.isSameCalendarDay(it.dateMillis, todayStart)
                }
                val todayContributedSum = todayContribs.sumOf { it.amount }
                val hasContributedToday = todayContributedSum > 0.0

                val hasEarlierActiveInstallment = earlierSeriesInstallments.any { other ->
                    other.planDueDay >= todayStart
                }

                val isFlexMinPlan = plan.isFlexibleMinimumPlan
                val flexMinAmount = plan.minimumContributionAmount.coerceAtLeast(1.0)

                val hasStartedCycle = if (isFlexMinPlan) {
                    !isCompleted && !isMarkedAsPaid
                } else {
                    !isCompleted &&
                        !isMarkedAsPaid &&
                        (todayStart >= effectivePlanStartDay) &&
                        !hasEarlierActiveInstallment
                }

                // Calculate remaining working days (Monday through Saturday, excluding user-marked non-working days)
                // from today (or effectiveStartDate if in future) up to dueDate for the plan.
                val remainingCycleFromDay = maxOf(todayStart, effectivePlanStartDay)
                val todayDateKey = PaymentPlan.dateKeyForMillis(todayStart)
                val isTodayMarkedNonWorking = nonWorkingDateKeys.isNotEmpty() && todayDateKey in nonWorkingDateKeys
                val remainingWorkingDaysRaw = if (remainingCycleFromDay > planDueDay) {
                    0
                } else {
                    PaymentPlan.countRawWorkingDaysMonToSat(
                        fromMillis = remainingCycleFromDay,
                        toMillis = planDueDay,
                        nonWorkingDateKeys = nonWorkingDateKeys
                    )
                }
                val nonWorkingInRemainingCycle = if (remainingCycleFromDay > planDueDay) {
                    0
                } else {
                    PaymentPlan.countCustomNonWorkingDaysInRange(
                        fromMillis = remainingCycleFromDay,
                        toMillis = planDueDay,
                        nonWorkingDateKeys = nonWorkingDateKeys
                    )
                }
                val businessDays = if (isFlexMinPlan) {
                    kotlin.math.ceil(remaining / flexMinAmount).toInt().coerceAtLeast(1)
                } else if (remainingCycleFromDay > planDueDay) {
                    1
                } else {
                    remainingWorkingDaysRaw.coerceAtLeast(1)
                }

                val rawDaily = if (isCompleted) {
                    0.0
                } else if (isFlexMinPlan) {
                    flexMinAmount.coerceAtMost(remaining)
                } else {
                    remaining / businessDays.toDouble()
                }
                val totalCycleBusinessDays = PaymentPlan.countBusinessDaysMonToSat(
                    fromMillis = effectivePlanStartDay,
                    toMillis = planDueDay,
                    nonWorkingDateKeys = nonWorkingDateKeys
                ).coerceAtLeast(1)
                val baseDailyRounded10 = PaymentPlan.roundToNearestTen(
                    plan.totalAmount / totalCycleBusinessDays.toDouble()
                )
                val positiveContribsCount = planContribs.count { it.amount > 0.0 }
                val candidateRounded = if (isCompleted) 0.0 else PaymentPlan.roundToNearestTen(rawDaily)
                val isOverdueOrDueToday = !isFlexMinPlan && (todayStart >= planDueDay)
                val isLastPendingContribution = !isFlexMinPlan && (
                    businessDays <= 1 ||
                        positiveContribsCount >= totalCycleBusinessDays - 1 ||
                        remaining <= baseDailyRounded10 ||
                        candidateRounded >= remaining
                    )
                // Do not round to multiples of 10 when overdue/due today (requires full payment), on the last pending contribution,
                // or for flexible minimum-payment plans (use exact minimum or remaining balance).
                val rounded10 = when {
                    isCompleted -> 0.0
                    isFlexMinPlan -> flexMinAmount.coerceAtMost(remaining)
                    isOverdueOrDueToday || isLastPendingContribution -> remaining
                    else -> candidateRounded
                }

                // Only include accounts with a fixed daily schedule that have begun their contribution cycle;
                // flexible minimum-payment plans do not enforce a rigid daily obligation in "Total a aportar hoy".
                // When today is explicitly marked as a non-working day ("sin ingresos") and the plan is not overdue/due today
                // (still has remaining working days ahead), today's expected contribution prompt is $0.
                val todayFulfilledByPartial = hasContributedToday && !isOverdueOrDueToday
                val skipPromptForNonWorkingToday = isTodayMarkedNonWorking && !isOverdueOrDueToday && remainingWorkingDaysRaw > 0
                val todayPrompt = if (
                    isCompleted ||
                    isFlexMinPlan ||
                    todayFulfilledByPartial ||
                    !hasStartedCycle ||
                    skipPromptForNonWorkingToday
                ) {
                    0.0
                } else {
                    rounded10
                }

                val normalizedLabel = if (PaymentPlan.isAutoPayrollPlanId(plan.id)) {
                    PaymentPlan.resolveDynamicPayrollDisplayLabel(plan, todayMillis)
                } else {
                    plan.displayLabel
                        .ifBlank {
                            if (isRecurringSeries && totalInstallmentsCount > 1) {
                                PaymentPlan.formatInstallmentLabel(
                                    plan.name,
                                    installmentIdx,
                                    totalInstallmentsCount
                                )
                            } else {
                                plan.name
                            }
                        }
                        .replace(" & [", " [")
                }

                val effectiveStartNoonMillis = Calendar.getInstance().apply {
                    timeInMillis = effectivePlanStartDay
                    set(Calendar.HOUR_OF_DAY, 12)
                }.timeInMillis

                val actualPlanStartNoonMillis = if (plan.startDateMillis > 0L) {
                    PaymentPlan.normalizeCalendarDateMillis(plan.startDateMillis)
                } else {
                    effectiveStartNoonMillis
                }

                val syncedStatus = when {
                    isMarkedAsPaid -> PaymentPlanStatus.PAID.name
                    isCompleted -> PaymentPlanStatus.COMPLETED.name
                    else -> PaymentPlanStatus.ACTIVE.name
                }

                val planWithSyncedPaid = plan.copy(
                    name = if (PaymentPlan.isAutoPayrollPlanId(plan.id)) normalizedLabel else plan.name,
                    startDateMillis = actualPlanStartNoonMillis,
                    dueDateMillis = normalizedDueMillis,
                    installmentNumber = installmentIdx.toLong(),
                    totalInstallments = totalInstallmentsCount.toLong(),
                    paidAmount = effectivePaid,
                    status = syncedStatus,
                    paidAtMillis = if (isMarkedAsPaid) normalizedDueMillis else plan.paidAtMillis,
                    displayLabel = normalizedLabel
                )
                val trafficLights = PaymentPlan.buildWeekTrafficLightIndicators(
                    plan = planWithSyncedPaid,
                    contributions = planContribs,
                    todayMillis = todayMillis,
                    nonWorkingDateKeys = nonWorkingDateKeys
                )
                val (dueYear, dueWeek) = LedgerTransaction.computeYearAndWeek(normalizedDueMillis)

                val flexFreq = if (isFlexMinPlan) {
                    planWithSyncedPaid.flexiblePaymentFrequency
                } else {
                    FlexiblePaymentFrequency.NONE
                }
                val currentPeriodContributedSum = if (isFlexMinPlan && flexFreq != FlexiblePaymentFrequency.NONE) {
                    val weekStartDow = planWithSyncedPaid.flexibleWeekStartDayOfWeek
                    planContribs
                        .filter {
                            it.amount > 0.0 && PaymentPlan.isDateInCurrentFlexiblePeriod(
                                dateMillis = it.dateMillis,
                                frequency = flexFreq,
                                referenceMillis = todayMillis,
                                weekStartDayOfWeek = weekStartDow
                            )
                        }
                        .sumOf { it.amount }
                } else {
                    0.0
                }
                val hasContributedInPeriod = currentPeriodContributedSum > 0.009

                PaymentPlanUiModel(
                    plan = planWithSyncedPaid,
                    contributions = planContribs,
                    paidAmount = effectivePaid,
                    remainingAmount = remaining,
                    isCompleted = isCompleted,
                    isMarkedAsPaid = isMarkedAsPaid,
                    hasStartedCycle = hasStartedCycle,
                    businessDaysRemaining = businessDays,
                    rawDailyAmount = rawDaily,
                    recommendedContributionRounded10 = rounded10,
                    hasContributedToday = hasContributedToday,
                    todayContributedAmount = todayContributedSum,
                    todayPromptAmount = todayPrompt,
                    trafficLightIndicators = trafficLights,
                    dueYear = dueYear,
                    dueWeekOfYear = dueWeek,
                    enCajaAmount = enCajaSum,
                    pagadoAmount = pagadoSum,
                    flexiblePaymentFrequency = flexFreq,
                    hasContributedInCurrentPeriod = hasContributedInPeriod,
                    currentPeriodContributedAmount = currentPeriodContributedSum,
                    nonWorkingDaysInRemainingCycle = nonWorkingInRemainingCycle,
                    isTodayNonWorkingDay = isTodayMarkedNonWorking
                )
            }
        }

        /**
         * Builds the interconnected Cash/Accounts ("Efectivo / Cuentas") summary:
         * - All contributions are added (+) to the incoming funds total and to the receiving account.
         * - Once a payment plan is marked as "Paid" (PAID), its amount is deducted (-) from the total and from the paying account.
         * - Transfers between accounts subtract from the origin account and add to the destination account without duplicating balances.
         */
        fun buildCashAccountsSummary(
            userId: String,
            firestoreAccounts: List<FinancialAccount>,
            transfers: List<AccountTransfer>,
            plans: List<PaymentPlanUiModel>,
            contributions: List<PaymentContribution>
        ): CashAccountsSummaryUiModel {
            val presets = FinancialAccount.defaultPresetAccounts(userId)
            val firestoreById = firestoreAccounts.associateBy { it.id }

            // Merge preset accounts with any persisted Firestore overrides + custom user accounts
            val mergedAccounts = mutableListOf<Pair<FinancialAccount, Boolean>>()
            presets.forEach { preset ->
                val persisted = firestoreById[preset.id]
                if (persisted != null) {
                    mergedAccounts.add(persisted to true)
                } else {
                    mergedAccounts.add(preset to false)
                }
            }
            val presetIds = presets.map { it.id }.toSet()
            firestoreAccounts
                .filter { it.id !in presetIds }
                .sortedWith(compareBy<FinancialAccount> { it.sortOrder }.thenBy { it.name.lowercase() })
                .forEach { customAcc ->
                    mergedAccounts.add(customAcc to true)
                }

            val validAccountIds = mergedAccounts.map { it.first.id }.toSet()
            val defaultAccountId = "acc_efectivo"
            val planMap = plans.associateBy { it.plan.id }

            // Only active (unsettled) contributions in cash box (EN_CAJA) count inside accounts.
            // Once a payment plan is marked as PAID, all its contributions move directly to PAGADO and leave the accounts.
            val enCajaContributions = contributions.filter { contrib ->
                val parentPlanUi = planMap[contrib.planId]
                if (parentPlanUi?.isMarkedAsPaid == true) {
                    false
                } else {
                    contrib.resolveStatusForPlan(parentPlanUi?.plan) == ContributionStatus.EN_CAJA
                }
            }
            val totalContributionsAdded = enCajaContributions.sumOf { it.amount }
            val paidPlans = plans.filter { it.isMarkedAsPaid && it.contributions.isEmpty() && !it.plan.paidFromAccountId.equals(PaymentContribution.DIRECT_PAID_ACCOUNT_ID, ignoreCase = true) }
            val totalPaidPlansDeducted = paidPlans.sumOf { planUi ->
                val totalSettled = maxOf(planUi.paidAmount, planUi.plan.totalAmount)
                (totalSettled - planUi.pagadoAmount).coerceAtLeast(0.0)
            }
            val netContributionsAvailable = (totalContributionsAdded - totalPaidPlansDeducted).coerceAtLeast(0.0)

            val accountUiList = mergedAccounts.map { (acc, isPersisted) ->
                val movements = mutableListOf<CashAccountMovementUiModel>()

                // 1. Initial balance if non-zero
                if (kotlin.math.abs(acc.initialBalance) > 0.001) {
                    movements.add(
                        CashAccountMovementUiModel(
                            id = "init_${acc.id}",
                            type = CashAccountMovementType.INITIAL_BALANCE,
                            title = "Saldo base configurado",
                            subtitle = acc.name,
                            amount = kotlin.math.abs(acc.initialBalance),
                            isPositive = acc.initialBalance >= 0.0,
                            dateMillis = acc.createdAt?.toDate()?.time ?: 0L,
                            accountId = acc.id,
                            accountName = acc.name
                        )
                    )
                }

                // 2. Contributions with status EN_CAJA routed to this account (defaulting to Efectivo if blank or unknown)
                val accountContribs = enCajaContributions.filter { contrib ->
                    val targetId = contrib.accountId.ifBlank { defaultAccountId }
                    val resolvedId = if (targetId in validAccountIds) targetId else defaultAccountId
                    resolvedId == acc.id
                }
                val contribsIn = accountContribs.sumOf { it.amount }
                accountContribs.forEach { contrib ->
                    val planLabel = planMap[contrib.planId]?.plan?.displayLabel ?: "Plan de Pago"
                    val cleanSub = PaymentContribution.cleanStatusMarkers(contrib.note).ifBlank { "Aporte en caja" }
                    movements.add(
                        CashAccountMovementUiModel(
                            id = "contrib_${contrib.id}",
                            type = CashAccountMovementType.CONTRIBUTION_IN,
                            title = "Aporte (En caja): $planLabel",
                            subtitle = cleanSub,
                            amount = contrib.amount,
                            isPositive = true,
                            dateMillis = contrib.dateMillis,
                            accountId = acc.id,
                            accountName = acc.name
                        )
                    )
                }

                // 3. Paid Payment Plans deducted from this account (only deducting the portion not already paid directly via PAGADO contributions)
                val accountPaidPlans = paidPlans.filter { planUi ->
                    val sourceId = planUi.plan.paidFromAccountId.ifBlank { defaultAccountId }
                    val resolvedId = if (sourceId in validAccountIds) sourceId else defaultAccountId
                    resolvedId == acc.id
                }
                val plansOut = accountPaidPlans.sumOf { planUi ->
                    val totalSettled = maxOf(planUi.paidAmount, planUi.plan.totalAmount)
                    (totalSettled - planUi.pagadoAmount).coerceAtLeast(0.0)
                }
                accountPaidPlans.forEach { planUi ->
                    val totalSettled = maxOf(planUi.paidAmount, planUi.plan.totalAmount)
                    val deductedAmt = (totalSettled - planUi.pagadoAmount).coerceAtLeast(0.0)
                    if (deductedAmt > 0.009) {
                        val paidMillis = if (planUi.plan.dueDateMillis > 0L) {
                            planUi.plan.dueDateMillis
                        } else {
                            planUi.plan.paidAtMillis
                        }
                        movements.add(
                            CashAccountMovementUiModel(
                                id = "paid_plan_${planUi.plan.id}",
                                type = CashAccountMovementType.PLAN_PAID_OUT,
                                title = "Pago liquidado: ${planUi.plan.displayLabel}",
                                subtitle = "Marcado como Pagado (-$${formatAmount(deductedAmt)})",
                                amount = deductedAmt,
                                isPositive = false,
                                dateMillis = paidMillis,
                                accountId = acc.id,
                                accountName = acc.name
                            )
                        )
                    }
                }

                // 4. Transfers IN and OUT for this account
                val transfersInList = transfers.filter { it.toAccountId == acc.id }
                val transfersOutList = transfers.filter { it.fromAccountId == acc.id }
                val transfersInSum = transfersInList.sumOf { it.amount }
                val transfersOutSum = transfersOutList.sumOf { it.amount }

                transfersInList.forEach { trf ->
                    movements.add(
                        CashAccountMovementUiModel(
                            id = "trf_in_${trf.id}",
                            type = CashAccountMovementType.TRANSFER_IN,
                            title = "Transferencia de ${trf.fromAccountName}",
                            subtitle = trf.note.ifBlank { "Traspaso recibido en ${acc.name}" },
                            amount = trf.amount,
                            isPositive = true,
                            dateMillis = trf.dateMillis,
                            accountId = acc.id,
                            accountName = acc.name,
                            relatedTransferId = trf.id
                        )
                    )
                }

                transfersOutList.forEach { trf ->
                    movements.add(
                        CashAccountMovementUiModel(
                            id = "trf_out_${trf.id}",
                            type = CashAccountMovementType.TRANSFER_OUT,
                            title = "Transferencia a ${trf.toAccountName}",
                            subtitle = trf.note.ifBlank { "Traspaso enviado desde ${acc.name}" },
                            amount = trf.amount,
                            isPositive = false,
                            dateMillis = trf.dateMillis,
                            accountId = acc.id,
                            accountName = acc.name,
                            relatedTransferId = trf.id
                        )
                    )
                }

                val availableBalance = acc.initialBalance + contribsIn - plansOut + transfersInSum - transfersOutSum

                FinancialAccountUiModel(
                    account = acc,
                    isPersistedInFirestore = isPersisted,
                    initialBalance = acc.initialBalance,
                    contributionsIn = contribsIn,
                    paidPlansOut = plansOut,
                    transfersIn = transfersInSum,
                    transfersOut = transfersOutSum,
                    availableBalance = availableBalance,
                    movements = movements.sortedByDescending { it.dateMillis }
                )
            }

            // 5. Extract Quick Loans ("Préstamo Rápido") and Manual Account Movements from transfers
            val activeLoanTransfers = transfers.filter {
                it.fromAccountId.startsWith("plan_loan:") && it.toAccountId == "quick_loan_active"
            }
            val activeLoansByPlanId = activeLoanTransfers.groupBy {
                it.fromAccountId.removePrefix("plan_loan:")
            }

            val activeQuickLoans = activeLoanTransfers
                .sortedByDescending { it.dateMillis }
                .map { trf ->
                    val planId = trf.fromAccountId.removePrefix("plan_loan:")
                    val planLabel = planMap[planId]?.plan?.displayLabel?.ifBlank { trf.fromAccountName } ?: trf.fromAccountName
                    QuickLoanUiModel(
                        transferId = trf.id,
                        planId = planId,
                        planLabel = planLabel,
                        reason = trf.toAccountName.ifBlank { trf.note.ifBlank { "Préstamo rápido" } },
                        amount = trf.amount,
                        dateMillis = trf.dateMillis
                    )
                }

            val totalLoanedMoney = activeQuickLoans.sumOf { it.amount }

            // Ready Plans for Loan ("Cuentas Listas"): plans not yet marked as PAID that have EN_CAJA funds available.
            // When a plan already has partial payments delivered (pagadoAmount > 0, e.g. partial payroll),
            // measure readiness and progress against the remaining target to cover (totalAmount - pagadoAmount),
            // so contributing the full remaining balance reflects 100% of the current pending goal.
            val readyPlansForLoan = plans
                .filter { !it.isMarkedAsPaid && it.enCajaAmount > 0.009 }
                .sortedWith(
                    compareByDescending<PaymentPlanUiModel> { planUi ->
                        val rawRemainingTarget = (planUi.plan.totalAmount - planUi.pagadoAmount).coerceAtLeast(0.0)
                        val effectiveTarget = if (rawRemainingTarget > 0.009) rawRemainingTarget else planUi.enCajaAmount
                        planUi.enCajaAmount >= effectiveTarget - 0.009
                    }.thenBy { it.plan.dueDateMillis }
                )
                .map { planUi ->
                    val saved = planUi.enCajaAmount
                    val loaned = (activeLoansByPlanId[planUi.plan.id] ?: emptyList()).sumOf { it.amount }
                    val available = (saved - loaned).coerceAtLeast(0.0)
                    val rawRemainingTarget = (planUi.plan.totalAmount - planUi.pagadoAmount).coerceAtLeast(0.0)
                    val effectiveTarget = if (rawRemainingTarget > 0.009) rawRemainingTarget else saved
                    val progress = (available / effectiveTarget.coerceAtLeast(0.01)).toFloat().coerceIn(0f, 1f)
                    ReadyPlanForLoanUiModel(
                        planUi = planUi,
                        savedAmount = saved,
                        loanedAmount = loaned,
                        availableToLoan = available,
                        targetAmount = effectiveTarget,
                        progressFraction = progress
                    )
                }

            // Manual Account Movements (incomes or outflows registered manually to an account)
            val manualAccountMovements = transfers
                .filter { it.fromAccountId == "manual_income" || it.toAccountId == "manual_outflow" }
                .sortedByDescending { it.dateMillis }
                .map { trf ->
                    val isIncome = trf.fromAccountId == "manual_income"
                    ManualAccountMovementUiModel(
                        transferId = trf.id,
                        accountId = if (isIncome) trf.toAccountId else trf.fromAccountId,
                        accountName = if (isIncome) trf.toAccountName else trf.fromAccountName,
                        concept = trf.note.ifBlank {
                            if (isIncome) trf.fromAccountName else trf.toAccountName
                        },
                        amount = trf.amount,
                        isIncome = isIncome,
                        dateMillis = trf.dateMillis
                    )
                }

            // Delivered payments this month:
            // 1) All plans explicitly marked as PAID whose delivery date (paidAtMillis, fallback to latest contribution or dueDateMillis) is in the current month
            // 2) Any direct PAGADO contributions on still-active plans made in the current month
            val nowCal = Calendar.getInstance()
            val currentYear = nowCal.get(Calendar.YEAR)
            val currentMonth = nowCal.get(Calendar.MONTH)
            val isInCurrentMonth: (Long) -> Boolean = { millis ->
                if (millis <= 0L) {
                    false
                } else {
                    val cal = Calendar.getInstance().apply { timeInMillis = millis }
                    cal.get(Calendar.YEAR) == currentYear && cal.get(Calendar.MONTH) == currentMonth
                }
            }
            val settledPlansDeliveredThisMonth = plans
                .filter { planUi ->
                    if (!planUi.isMarkedAsPaid) return@filter false
                    val deliveredTs = when {
                        planUi.plan.paidAtMillis > 0L -> planUi.plan.paidAtMillis
                        planUi.contributions.isNotEmpty() -> planUi.contributions.maxOf { it.dateMillis }
                        else -> planUi.plan.dueDateMillis
                    }
                    isInCurrentMonth(deliveredTs)
                }
                .sumOf { maxOf(it.paidAmount, it.plan.totalAmount) }
            val activePlansPagadoThisMonth = plans
                .filter { !it.isMarkedAsPaid }
                .sumOf { planUi ->
                    planUi.contributions
                        .filter { contrib ->
                            contrib.resolveStatusForPlan(planUi.plan) == ContributionStatus.PAGADO &&
                                isInCurrentMonth(contrib.dateMillis)
                        }
                        .sumOf { it.amount }
                }
            val deliveredPaymentsThisMonth = settledPlansDeliveredThisMonth + activePlansPagadoThisMonth

            val totalInitial = accountUiList.sumOf { it.initialBalance }
            val manualNet = manualAccountMovements.sumOf { if (it.isIncome) it.amount else -it.amount }
            val manualIncomesCardTotal = totalInitial + manualNet
            val netContributionsAfterLoans = (netContributionsAvailable - totalLoanedMoney).coerceAtLeast(0.0)
            val totalAvailableAcross = accountUiList.sumOf { it.availableBalance } - totalLoanedMoney
            val allMovements = accountUiList
                .flatMap { it.movements }
                .sortedByDescending { it.dateMillis }

            return CashAccountsSummaryUiModel(
                totalContributionsAdded = totalContributionsAdded,
                totalPaidPlansDeducted = totalPaidPlansDeducted,
                netContributionsAvailable = netContributionsAfterLoans,
                totalInitialBalances = totalInitial,
                manualIncomesTotal = manualIncomesCardTotal,
                totalLoanedMoney = totalLoanedMoney,
                deliveredPaymentsThisMonth = deliveredPaymentsThisMonth,
                totalAvailableAcrossAccounts = totalAvailableAcross,
                accounts = accountUiList,
                transfers = transfers,
                recentMovements = allMovements,
                readyPlansForLoan = readyPlansForLoan,
                activeQuickLoans = activeQuickLoans,
                manualAccountMovements = manualAccountMovements
            )
        }

        /**
         * Groups payment plans by their active status and upcoming weeks.
         * Active accounts are determined by the contribution start date (fecha de inicio de aportaciones).
         * If a plan's payment deadline is next week or beyond, but its contribution start date is today
         * or earlier (or cycle has already started), it is placed in the active accounts group ([isCurrentWeek] = true)
         * so it is immediately visible and actionable under "CUENTAS ACTIVAS".
         */
        fun groupPaymentPlansByWeekNearestFirst(
            plans: List<PaymentPlanUiModel>,
            todayMillis: Long = System.currentTimeMillis()
        ): List<PaymentPlanWeekGroup> {
            if (plans.isEmpty()) return emptyList()

            val (nowYear, nowWeek) = LedgerTransaction.computeYearAndWeek(todayMillis)
            val todayEndMillis = endOfDay(todayMillis)

            // Partition into active accounts (contribution start date arrived / cycle started / due now) vs future plans
            val (activePlans, upcomingPlans) = plans.partition { planUi ->
                planUi.hasStartedCycle ||
                    (!planUi.isCompleted && !planUi.isMarkedAsPaid && planUi.plan.startDateMillis in 1..todayEndMillis) ||
                    (planUi.dueYear < nowYear || (planUi.dueYear == nowYear && planUi.dueWeekOfYear <= nowWeek))
            }

            val resultGroups = mutableListOf<PaymentPlanWeekGroup>()

            if (activePlans.isNotEmpty()) {
                val sortedActive = activePlans.sortedWith(
                    compareBy<PaymentPlanUiModel> { planUi ->
                        val isReadyToMarkPaid = planUi.isCompleted || planUi.remainingAmount <= 0.009
                        val todayStartMillis = PaymentPlan.startOfDayMillis(todayMillis)
                        val dueStartMillis = PaymentPlan.startOfDayMillis(planUi.plan.dueDateMillis)
                        val isDueTodayOrOverdue = !planUi.plan.isFlexibleMinimumPlan &&
                            dueStartMillis <= todayStartMillis &&
                            !isReadyToMarkPaid &&
                            !planUi.isMarkedAsPaid
                        val minTarget = planUi.plan.minimumContributionAmount
                        val isFlexiblePeriodFulfilled = planUi.plan.isFlexibleMinimumPlan &&
                            planUi.flexiblePaymentFrequency != FlexiblePaymentFrequency.NONE &&
                            !isReadyToMarkPaid &&
                            if (minTarget > 0.009) {
                                planUi.currentPeriodContributedAmount >= minTarget - 0.009
                            } else {
                                planUi.hasContributedInCurrentPeriod
                            }
                        val isTodayContributionFulfilled = !planUi.plan.isFlexibleMinimumPlan &&
                            !isDueTodayOrOverdue &&
                            planUi.hasContributedToday &&
                            !isReadyToMarkPaid
                        if (isFlexiblePeriodFulfilled || isTodayContributionFulfilled) 1 else 0
                    }
                        .thenBy { it.isCompleted }
                        .thenBy { it.plan.dueDateMillis }
                        .thenBy { it.plan.installmentNumber }
                )
                val earliestDue = sortedActive.minOfOrNull { it.plan.dueDateMillis } ?: Long.MAX_VALUE
                resultGroups.add(
                    PaymentPlanWeekGroup(
                        year = nowYear,
                        weekOfYear = nowWeek,
                        earliestDueDateMillis = earliestDue,
                        plans = sortedActive,
                        totalTodaySuggested = sortedActive.filter { it.hasStartedCycle }.sumOf { it.todayPromptAmount },
                        totalRemainingInWeek = sortedActive.sumOf { it.remainingAmount },
                        isCurrentWeek = true
                    )
                )
            }

            val upcomingGroups = upcomingPlans
                .groupBy { it.dueYear to it.dueWeekOfYear }
                .entries
                .map { (yearWeek, items) ->
                    val sortedItems = items.sortedWith(
                        compareBy<PaymentPlanUiModel> { it.isCompleted }
                            .thenBy { it.plan.dueDateMillis }
                            .thenBy { it.plan.installmentNumber }
                    )
                    val earliestDue = sortedItems.minOfOrNull { it.plan.dueDateMillis } ?: Long.MAX_VALUE
                    PaymentPlanWeekGroup(
                        year = yearWeek.first,
                        weekOfYear = yearWeek.second,
                        earliestDueDateMillis = earliestDue,
                        plans = sortedItems,
                        totalTodaySuggested = sortedItems.filter { it.hasStartedCycle }.sumOf { it.todayPromptAmount },
                        totalRemainingInWeek = sortedItems.sumOf { it.remainingAmount },
                        isCurrentWeek = false
                    )
                }
                .sortedBy { it.earliestDueDateMillis }

            if (resultGroups.isEmpty() && upcomingGroups.isNotEmpty()) {
                return upcomingGroups.mapIndexed { index, group ->
                    if (index == 0) group.copy(isCurrentWeek = true) else group
                }
            }

            return resultGroups + upcomingGroups
        }

        private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")
        private val WHITESPACE_REGEX = Regex("\\s+")
        private val SEARCH_WORD_REGEX = Regex("[\\p{L}\\p{N}]+")
        private val NORMALIZE_PATTERN_CACHE = ConcurrentHashMap<String, String>(256)

        fun normalizePatternText(input: String): String {
            if (input.isEmpty()) return ""
            NORMALIZE_PATTERN_CACHE[input]?.let { return it }
            val computed = java.text.Normalizer.normalize(input.trim().lowercase(Locale.ROOT), java.text.Normalizer.Form.NFD)
                .replace(DIACRITICS_REGEX, "")
                .replace(WHITESPACE_REGEX, " ")
            if (NORMALIZE_PATTERN_CACHE.size < 2048) {
                NORMALIZE_PATTERN_CACHE[input] = computed
            }
            return computed
        }

        private val GENERIC_EXPENSE_CATEGORIES = setOf(
            "general", "gasto", "gastos", "gastos generales", "operacion", "otros", "otros gastos", "inversion", "investment"
        )

        private val PAYROLL_STRONG_KEYWORDS = listOf(
            "nomina",
            "nominas",
            "pago nomina",
            "pago de nomina",
            "adelanto de nomina",
            "adelanto nomina",
            "liquidacion de nomina",
            "liquidacion nomina",
            "sueldo",
            "sueldos",
            "salario",
            "salarios",
            "raya",
            "rayas",
            "quincena",
            "aguinaldo",
            "finiquito",
            "jornal",
            "pago empleado",
            "pago a empleado",
            "pago trabajador",
            "pago a trabajador",
            "pago personal"
        )

        private val PAYROLL_PREFIX_KEYWORDS = listOf(
            "adelanto:",
            "adelanto ",
            "liquidacion:",
            "liquidacion ",
            "pago nomina:",
            "pago de nomina:"
        )

        fun isPayrollText(rawText: String): Boolean {
            if (rawText.isBlank()) return false
            val norm = normalizePatternText(rawText)
            if (norm.isBlank()) return false
            if (PAYROLL_PREFIX_KEYWORDS.any { norm.startsWith(it) }) return true
            val words = SEARCH_WORD_REGEX.findAll(norm).map { it.value }.toSet()
            return PAYROLL_STRONG_KEYWORDS.any { kw ->
                if (' ' in kw) {
                    norm.contains(kw)
                } else {
                    kw in words
                }
            }
        }

        fun isPayrollTransaction(
            tx: LedgerTransaction,
            payrollPlanIds: Set<String> = emptySet()
        ): Boolean {
            if (tx.id.startsWith("tx_pay_", ignoreCase = true)) return true
            if (tx.linkedExpenseReason.startsWith("auto_payroll_", ignoreCase = true)) return true
            if (tx.linkedExpenseReason.isNotBlank() && tx.linkedExpenseReason in payrollPlanIds) return true
            return isPayrollText(tx.category) ||
                isPayrollText(tx.reason) ||
                isPayrollText(tx.productName) ||
                isPayrollText(tx.details)
        }

        fun resolveDisplayExpenseCategory(
            tx: LedgerTransaction,
            payrollPlanIds: Set<String> = emptySet()
        ): String {
            return when {
                isPayrollTransaction(tx, payrollPlanIds) -> "Nómina"
                tx.categoryType == CategoryType.INVESTMENT.name ||
                    tx.category.equals("Inversión", ignoreCase = true) ||
                    tx.category.equals("Inversion", ignoreCase = true) -> "Inversión"
                else -> tx.category.trim().ifBlank { "Otros Gastos" }
            }
        }

        /**
         * Word-start, accent-insensitive search matcher so e.g. searching "queso"
         * matches "Queso" / "Queso fresco" without matching "Requesón" mid-word.
         */
        fun matchesSearchQuery(
            query: String,
            textFields: List<String>,
            numericAmountText: String = ""
        ): Boolean {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return true
            val queryNorm = normalizePatternText(trimmed)
            val queryTokens = SEARCH_WORD_REGEX.findAll(queryNorm).map { it.value }.toList()
            if (queryTokens.isEmpty()) {
                return textFields.any { it.contains(trimmed, ignoreCase = true) } ||
                    (numericAmountText.isNotBlank() && numericAmountText.contains(trimmed, ignoreCase = true))
            }

            val fieldWords = buildList {
                textFields.forEach { raw ->
                    if (raw.isNotBlank()) {
                        val norm = normalizePatternText(raw)
                        SEARCH_WORD_REGEX.findAll(norm).forEach { match ->
                            add(match.value)
                        }
                    }
                }
            }

            val plainNumericAmount = numericAmountText.replace(",", "").trim()
            val amountParts = if (numericAmountText.isNotBlank()) {
                SEARCH_WORD_REGEX.findAll(numericAmountText).map { it.value }.toList()
            } else {
                emptyList()
            }

            return queryTokens.all { token ->
                val matchesTextWord = fieldWords.any { word -> word.startsWith(token) }
                if (matchesTextWord) {
                    true
                } else if (numericAmountText.isNotBlank() && token.all { it.isDigit() }) {
                    plainNumericAmount.startsWith(token) || amountParts.any { it.startsWith(token) }
                } else {
                    false
                }
            }
        }

        /**
         * Learns recurring expense items and predicts their most probable amount (mode, with recency tie-breaker)
         * from existing expense entries. For example, if most entries for "Prensado" ("pressing") are "$300",
         * suggests $300.00 automatically.
         */
        fun computeRecurringExpensePatterns(
            expenses: List<LedgerTransaction>,
            products: List<InvestmentProduct> = emptyList()
        ): List<RecurringExpensePattern> {
            if (expenses.isEmpty()) return emptyList()

            val results = mutableListOf<RecurringExpensePattern>()

            // 1. Custom / General / POS Expenses grouped by normalized reason (or category if reason blank)
            val nonInvestment = expenses.filter {
                it.categoryType != CategoryType.INVESTMENT.name &&
                    !it.category.equals("Inversión", ignoreCase = true) &&
                    !it.category.equals("Investment", ignoreCase = true) &&
                    it.amount > 0.0
            }

            val groupedByReason = nonInvestment.groupBy { tx ->
                val rawLabel = tx.reason.trim().ifBlank { tx.category.trim() }
                normalizePatternText(rawLabel)
            }.filter { it.key.isNotBlank() }

            groupedByReason.forEach { (normKey, list) ->
                val sortedByRecent = list.sortedByDescending { it.dateMillis }
                val latest = sortedByRecent.first()
                // Round to 2 decimals to find the statistical mode (most frequent amount)
                val frequencyMap = sortedByRecent.groupBy { kotlin.math.round(it.amount * 100.0) / 100.0 }
                val bestEntry = frequencyMap.entries.maxWithOrNull(
                    compareBy<Map.Entry<Double, List<LedgerTransaction>>> { it.value.size }
                        .thenBy { entry -> entry.value.maxOfOrNull { tx -> tx.dateMillis } ?: 0L }
                )
                val modeAmount = bestEntry?.key ?: latest.amount
                val modeCount = bestEntry?.value?.size ?: 1
                val confidence = ((modeCount.toDouble() / list.size.toDouble()) * 100.0).toInt().coerceIn(1, 100)
                val markedRecurring = list.any {
                    it.details.contains("[Recurrente]", ignoreCase = true) ||
                        it.details.contains("Recurrente", ignoreCase = true)
                }

                results.add(
                    RecurringExpensePattern(
                        key = normKey,
                        reason = latest.reason.trim().ifBlank { latest.category.trim() },
                        category = latest.category.trim(),
                        suggestedAmount = modeAmount,
                        occurrences = list.size,
                        confidencePercent = confidence,
                        lastUsedMillis = latest.dateMillis,
                        isMarkedRecurring = markedRecurring,
                        isInvestmentProduct = false
                    )
                )
            }

            // 2. Investment product patterns (learns typical weight/quantity for each product)
            val investmentTxs = expenses.filter {
                (it.categoryType == CategoryType.INVESTMENT.name ||
                    it.category.equals("Inversión", ignoreCase = true) ||
                    it.category.equals("Investment", ignoreCase = true)) &&
                    it.productName.isNotBlank() &&
                    it.productQuantity > 0.0
            }

            val groupedByProduct = investmentTxs.groupBy { tx ->
                tx.productId.ifBlank { normalizePatternText(tx.productName) }
            }

            groupedByProduct.forEach { (prodKey, list) ->
                val sortedByRecent = list.sortedByDescending { it.dateMillis }
                val latest = sortedByRecent.first()
                val matchedProduct = products.find {
                    it.id == latest.productId || normalizePatternText(it.name) == normalizePatternText(latest.productName)
                }
                val unitPrice = matchedProduct?.pricePerUnit ?: latest.productUnitPrice
                val unit = matchedProduct?.unit ?: latest.productUnit

                val qtyFreq = sortedByRecent.groupBy { kotlin.math.round(it.productQuantity * 100.0) / 100.0 }
                val bestQtyEntry = qtyFreq.entries.maxWithOrNull(
                    compareBy<Map.Entry<Double, List<LedgerTransaction>>> { it.value.size }
                        .thenBy { entry -> entry.value.maxOfOrNull { tx -> tx.dateMillis } ?: 0L }
                )
                val modeQty = bestQtyEntry?.key ?: latest.productQuantity
                val modeCount = bestQtyEntry?.value?.size ?: 1
                val confidence = ((modeCount.toDouble() / list.size.toDouble()) * 100.0).toInt().coerceIn(1, 100)
                val suggestedTotal = kotlin.math.round(modeQty * unitPrice * 100.0) / 100.0

                results.add(
                    RecurringExpensePattern(
                        key = "inv_$prodKey",
                        reason = latest.productName,
                        category = "Inversión",
                        suggestedAmount = suggestedTotal,
                        occurrences = list.size,
                        confidencePercent = confidence,
                        lastUsedMillis = latest.dateMillis,
                        isMarkedRecurring = true,
                        isInvestmentProduct = true,
                        productId = matchedProduct?.id ?: latest.productId,
                        productName = matchedProduct?.name ?: latest.productName,
                        productUnit = unit,
                        suggestedQuantity = modeQty,
                        productUnitPrice = unitPrice
                    )
                )
            }

            return results.sortedWith(
                compareByDescending<RecurringExpensePattern> { it.isMarkedRecurring }
                    .thenByDescending { it.occurrences }
                    .thenByDescending { it.lastUsedMillis }
            )
        }

        /**
         * Predicts the suggested amount for a new expense entry based on the entered reason and/or category.
         */
        fun predictExpenseAmount(
            reasonInput: String,
            categoryInput: String,
            patterns: List<RecurringExpensePattern>,
            expenses: List<LedgerTransaction> = emptyList()
        ): RecurringExpensePattern? {
            val nonInvestmentPatterns = patterns.filter { !it.isInvestmentProduct }
            val normReason = normalizePatternText(reasonInput)
            val normCategory = normalizePatternText(categoryInput)

            if (normReason.isNotBlank()) {
                // 1. Exact match on reason
                nonInvestmentPatterns.firstOrNull { it.key == normReason }?.let { return it }

                // 2. Prefix or substring match on reason (at least 2 chars)
                if (normReason.length >= 2) {
                    nonInvestmentPatterns.firstOrNull {
                        it.key.startsWith(normReason) || normReason.startsWith(it.key) || it.key.contains(normReason)
                    }?.let { return it }
                }
            }

            // 3. Fallback: If category matches a recurring pattern or has a dominant amount in history
            if (normCategory.isNotBlank() && normCategory != "inversion" && normCategory != "investment") {
                val categoryMatches = nonInvestmentPatterns.filter {
                    normalizePatternText(it.category) == normCategory || it.key == normCategory
                }
                if (categoryMatches.size == 1) {
                    return categoryMatches.first()
                }
                if (normReason.isBlank() && categoryMatches.isNotEmpty()) {
                    return categoryMatches.maxWithOrNull(
                        compareBy<RecurringExpensePattern> { it.occurrences }.thenBy { it.lastUsedMillis }
                    )
                }

                // Direct category mode calculation from raw expenses if needed
                if (normReason.isBlank() && expenses.isNotEmpty()) {
                    val catExpenses = expenses.filter {
                        normalizePatternText(it.category) == normCategory && it.amount > 0.0
                    }
                    if (catExpenses.isNotEmpty()) {
                        val freq = catExpenses.groupBy { kotlin.math.round(it.amount * 100.0) / 100.0 }
                        val best = freq.entries.maxWithOrNull(
                            compareBy<Map.Entry<Double, List<LedgerTransaction>>> { it.value.size }
                                .thenBy { entry -> entry.value.maxOfOrNull { tx -> tx.dateMillis } ?: 0L }
                        )
                        if (best != null) {
                            val latest = best.value.maxByOrNull { it.dateMillis } ?: catExpenses.first()
                            return RecurringExpensePattern(
                                key = normCategory,
                                reason = latest.reason.ifBlank { latest.category },
                                category = latest.category,
                                suggestedAmount = best.key,
                                occurrences = catExpenses.size,
                                confidencePercent = ((best.value.size.toDouble() / catExpenses.size) * 100).toInt(),
                                lastUsedMillis = latest.dateMillis
                            )
                        }
                    }
                }
            }

            return null
        }

        fun groupTransactionsByYearAndWeek(list: List<LedgerTransaction>): List<YearWeekGroup> {
            return list
                .groupBy { it.year to it.weekOfYear }
                .entries
                .sortedWith(
                    compareByDescending<Map.Entry<Pair<Long, Long>, List<LedgerTransaction>>> { it.key.first }
                        .thenByDescending { it.key.second }
                )
                .map { (yearWeek, items) ->
                    val sortedItems = items.sortedWith(
                        compareByDescending<LedgerTransaction> { it.dateMillis }
                            .thenByDescending { it.createdAt?.seconds ?: 0L }
                    )
                    val incomes = sortedItems.filter { it.type == TransactionType.INCOME.name }
                    val expenses = sortedItems.filter { it.type == TransactionType.EXPENSE.name }
                    YearWeekGroup(
                        year = yearWeek.first,
                        weekOfYear = yearWeek.second,
                        transactions = sortedItems,
                        totalIncome = incomes.sumOf { it.amount },
                        totalExpense = expenses.filter { it.paymentStatus == PaymentStatus.PAID.name }.sumOf { it.amount },
                        totalPendingExpense = expenses.filter { it.paymentStatus == PaymentStatus.PENDING.name }.sumOf { it.amount },
                        totalGorditasSold = incomes.sumOf { it.gorditasSold }
                    )
                }
        }

        fun filterTransactions(
            transactions: List<LedgerTransaction>,
            filter: SummaryFilterState
        ): List<LedgerTransaction> {
            val now = System.currentTimeMillis()
            val (nowYear, nowWeek) = LedgerTransaction.computeYearAndWeek(now)
            val cal = Calendar.getInstance(Locale.US).apply { timeInMillis = now }
            val currentMonth = cal.get(Calendar.MONTH)
            val currentCalYear = cal.get(Calendar.YEAR)

            return transactions.filter { tx ->
                // 1. Date Range Filter
                val matchesDate = when (filter.datePreset) {
                    DateRangePreset.ALL_TIME -> true
                    DateRangePreset.THIS_WEEK -> tx.year == nowYear && tx.weekOfYear == nowWeek
                    DateRangePreset.THIS_MONTH -> {
                        val txCal = Calendar.getInstance(Locale.US).apply { timeInMillis = tx.dateMillis }
                        txCal.get(Calendar.YEAR) == currentCalYear && txCal.get(Calendar.MONTH) == currentMonth
                    }
                    DateRangePreset.THIS_YEAR -> tx.year == nowYear
                    DateRangePreset.CUSTOM -> {
                        val afterStart = filter.customStartMillis?.let { tx.dateMillis >= startOfDay(it) } ?: true
                        val beforeEnd = filter.customEndMillis?.let { tx.dateMillis <= endOfDay(it) } ?: true
                        afterStart && beforeEnd
                    }
                }

                // 2. Transaction Type Filter
                val matchesType = when (filter.typeFilter) {
                    SummaryTypeFilter.ALL -> true
                    SummaryTypeFilter.INCOME -> tx.type == TransactionType.INCOME.name
                    SummaryTypeFilter.EXPENSE -> tx.type == TransactionType.EXPENSE.name
                    SummaryTypeFilter.PENDING_INVESTMENTS ->
                        tx.type == TransactionType.EXPENSE.name && tx.paymentStatus == PaymentStatus.PENDING.name
                }

                // 3. Category Filter
                val matchesCategory = filter.selectedCategories.isEmpty() ||
                    tx.category in filter.selectedCategories ||
                    (tx.posName.isNotBlank() && tx.posName in filter.selectedCategories)

                // 4. Search Query
                val matchesQuery = matchesSearchQuery(
                    query = filter.searchQuery,
                    textFields = listOf(
                        tx.category,
                        tx.reason,
                        tx.details,
                        tx.posName,
                        tx.productName
                    ),
                    numericAmountText = formatAmount(tx.amount)
                )

                matchesDate && matchesType && matchesCategory && matchesQuery
            }
        }

        private fun startOfDay(millis: Long): Long {
            return Calendar.getInstance(Locale.US).apply {
                timeInMillis = millis
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        private fun endOfDay(millis: Long): Long {
            return Calendar.getInstance(Locale.US).apply {
                timeInMillis = millis
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 999)
            }.timeInMillis
        }

        private val cachedDashboardByUser = java.util.concurrent.ConcurrentHashMap<String, LedgerDashboardData>()
        private val cachedEmployeesByUser = java.util.concurrent.ConcurrentHashMap<String, List<EmployeeRecord>>()

        fun <T> mergeOptimisticList(
            remoteList: List<T>,
            deletedIds: Set<String>,
            upsertedMap: Map<String, T>,
            idSelector: (T) -> String,
            comparator: Comparator<T>? = null
        ): List<T> {
            if (deletedIds.isEmpty() && upsertedMap.isEmpty()) return remoteList
            val remoteIds = HashSet<String>(remoteList.size)
            val result = ArrayList<T>(remoteList.size + upsertedMap.size)
            for (item in remoteList) {
                val id = idSelector(item)
                if (id in deletedIds) continue
                remoteIds.add(id)
                val replacement = upsertedMap[id]
                result.add(replacement ?: item)
            }
            for ((id, item) in upsertedMap) {
                if (id !in deletedIds && id !in remoteIds) {
                    result.add(item)
                }
            }
            if (comparator != null) {
                result.sortWith(comparator)
            }
            return result
        }

        private val EXPLICIT_PAYROLL_WEEK_REGEX =
            Regex("""(?i)\bsem(?:ana)?\s*(\d{1,2})(?:\s*[\(\-•de\s]*\s*(20\d{2}))?""")

        fun resolvePayrollPlanYearAndWeek(
            planUi: PaymentPlanUiModel,
            fallbackNowMillis: Long = System.currentTimeMillis()
        ): Pair<Long, Long>? {
            val parsedAuto = PaymentPlan.parseAutoPayrollYearAndWeek(planUi.plan.id)
            if (parsedAuto != null) return parsedAuto
            val combinedName = "${planUi.plan.name} ${planUi.plan.displayLabel}"
            if (!PaymentPlan.isDirectPayPlanName(combinedName)) return null
            val match = EXPLICIT_PAYROLL_WEEK_REGEX.find(combinedName)
            if (match != null) {
                val matchedWeek = match.groupValues[1].toLongOrNull()
                val fallbackYear = planUi.dueYear.takeIf { it in 2001L..2100L }
                    ?: LedgerTransaction.computeYearAndWeek(
                        planUi.plan.dueDateMillis.takeIf { it > 0L }
                            ?: planUi.plan.startDateMillis.takeIf { it > 0L }
                            ?: fallbackNowMillis
                    ).first
                val matchedYear = match.groupValues.getOrNull(2)?.toLongOrNull() ?: fallbackYear
                if (matchedWeek != null && matchedWeek in 1L..53L && matchedYear in 2001L..2100L) {
                    return matchedYear to matchedWeek
                }
            }
            if (planUi.dueYear in 2001L..2100L && planUi.dueWeekOfYear in 1L..53L) {
                return planUi.dueYear to planUi.dueWeekOfYear
            }
            return LedgerTransaction.computeYearAndWeek(
                planUi.plan.dueDateMillis.takeIf { it > 0L }
                    ?: planUi.plan.startDateMillis.takeIf { it > 0L }
                    ?: fallbackNowMillis
            )
        }

        fun contributionMatchesPayrollEmployee(
            contrib: PaymentContribution,
            emp: EmployeeRecord
        ): Boolean {
            val taggedEmpId = contrib.payrollEmployeeId
            if (taggedEmpId.isNotBlank()) {
                return taggedEmpId == emp.id
            }
            val empName = emp.name.trim()
            if (empName.length < 2) return false
            val cleanNote = PaymentContribution.cleanStatusMarkers(contrib.note).trim()
            val wordRegex = Regex("(?i)(?:^|\\W)${Regex.escape(empName)}(?:$|\\W)")
            return wordRegex.containsMatchIn(cleanNote)
        }

        fun computeEmployeePayrollRow(
            emp: EmployeeRecord,
            year: Long,
            weekOfYear: Long,
            planContributions: List<Pair<PaymentPlan?, PaymentContribution>>,
            officialReceipt: PayrollRecord?,
            isCurrentWeek: Boolean
        ): EmployeePayrollPlanRow {
            val dayKeys = listOf("LUN", "MAR", "MIE", "JUE", "VIE", "SAB")
            val dailyRate = if (emp.dailySalary > 0.0) {
                emp.dailySalary
            } else {
                when (emp.paymentFrequency) {
                    PaymentFrequencyType.BIWEEKLY.name -> emp.baseSalary / 12.0
                    PaymentFrequencyType.MONTHLY.name -> emp.baseSalary / 24.0
                    else -> emp.baseSalary / 6.0
                }
            }
            val wAtt = emp.getAttendanceForWeek(year, weekOfYear, isCurrentWeek = isCurrentWeek)
            var presentDays = 0
            var absentDays = 0
            dayKeys.forEach { k ->
                when (wAtt[k]) {
                    AttendanceDayState.PRESENT.name -> presentDays++
                    AttendanceDayState.ABSENT.name -> absentDays++
                }
            }
            val (baseEarned, effectiveDaysWorked) = when {
                isCurrentWeek && (presentDays + absentDays) < 6 -> {
                    val expectedDays = (6 - absentDays).coerceIn(0, 6)
                    if (absentDays == 0 && emp.baseSalary > 0.0) {
                        emp.baseSalary to 6.0
                    } else {
                        (kotlin.math.round(expectedDays * dailyRate * 100.0) / 100.0) to expectedDays.toDouble()
                    }
                }
                presentDays == 0 && absentDays == 0 && emp.baseSalary > 0.0 -> emp.baseSalary to 6.0
                presentDays >= 6 && absentDays == 0 && emp.baseSalary > 0.0 -> emp.baseSalary to presentDays.toDouble()
                else -> (kotlin.math.round(presentDays * dailyRate * 100.0) / 100.0) to presentDays.toDouble()
            }

            val weekAdvances = emp.getAdvancesForWeek(year, weekOfYear)
            val weekAdvanceIds = weekAdvances.mapTo(HashSet()) { it.id }
            val weekAdvancesTotal = weekAdvances.sumOf { it.amount }

            val matchingAbons = planContributions.filter { (_, c) ->
                contributionMatchesPayrollEmployee(c, emp) &&
                    c.id !in weekAdvanceIds &&
                    !c.id.startsWith("liq_") &&
                    c.payrollMovementType != PaymentContribution.PayrollMovementType.ADELANTO &&
                    c.payrollMovementType != PaymentContribution.PayrollMovementType.LIQUIDACION
            }
            val priorPaidAbons = matchingAbons
                .filter { (parentPlan, c) -> c.resolveStatusForPlan(parentPlan) == ContributionStatus.PAGADO }
                .map { it.second }
            val empEnCajaTotal = kotlin.math.round(
                matchingAbons
                    .filter { (parentPlan, c) -> c.resolveStatusForPlan(parentPlan) == ContributionStatus.EN_CAJA }
                    .sumOf { it.second.amount } * 100.0
            ) / 100.0
            val priorPaidAbonsTotal = priorPaidAbons.sumOf { it.amount }
            val combinedPriorPaid = kotlin.math.round((weekAdvancesTotal + priorPaidAbonsTotal) * 100.0) / 100.0
            val totalEarned = kotlin.math.round(
                (baseEarned + emp.bonuses - emp.deductions).coerceAtLeast(0.0) * 100.0
            ) / 100.0
            val pendingNetPay = if (officialReceipt != null) {
                0.0
            } else {
                kotlin.math.round((totalEarned - combinedPriorPaid).coerceAtLeast(0.0) * 100.0) / 100.0
            }
            val pendingToCover = if (officialReceipt != null) {
                0.0
            } else {
                kotlin.math.round((totalEarned - combinedPriorPaid - empEnCajaTotal).coerceAtLeast(0.0) * 100.0) / 100.0
            }

            return EmployeePayrollPlanRow(
                employee = emp,
                year = year,
                weekOfYear = weekOfYear,
                daysWorked = effectiveDaysWorked,
                dailyRate = dailyRate,
                baseEarned = baseEarned,
                totalEarned = totalEarned,
                weekAttendance = wAtt,
                weekAdvances = weekAdvances,
                priorPaidAbons = priorPaidAbons,
                alreadyPaidTotal = combinedPriorPaid,
                enCajaTotal = empEnCajaTotal,
                pendingNetPay = pendingNetPay,
                pendingToCover = pendingToCover,
                officialReceipt = officialReceipt
            )
        }

        fun computePayrollPlanEmployeeRows(
            planUi: PaymentPlanUiModel,
            employees: List<EmployeeRecord>,
            payrollRecords: List<PayrollRecord>,
            nowMillis: Long = System.currentTimeMillis()
        ): List<EmployeePayrollPlanRow> {
            val (payYear, payWeek) = resolvePayrollPlanYearAndWeek(planUi, nowMillis) ?: return emptyList()
            val rawWeekReceipts = payrollRecords.filter { rec ->
                val (rY, rW) = if (rec.year in 2001L..2100L && rec.weekOfYear in 1L..53L) {
                    rec.year to rec.weekOfYear
                } else {
                    LedgerTransaction.computeYearAndWeek(
                        rec.paidAtMillis.takeIf { it > 0L } ?: rec.periodEndMillis
                    )
                }
                rY == payYear && rW == payWeek
            }
            val activeEmployees = EmployeeRecord.employeesActiveInWeek(
                employees = employees,
                year = payYear,
                weekOfYear = payWeek,
                weekReceipts = rawWeekReceipts
            )
            if (activeEmployees.isEmpty()) return emptyList()

            val (nowY, nowW) = LedgerTransaction.computeYearAndWeek(nowMillis)
            val isCurrWeek = (payYear == nowY && payWeek == nowW)
            val activeIds = activeEmployees.mapTo(HashSet()) { it.id }
            val activeNames = activeEmployees.mapTo(HashSet()) { it.name.trim().lowercase() }
            val existingWeekReceipts = rawWeekReceipts.filter { rec ->
                rec.employeeId in activeIds ||
                    rec.employeeName.trim().lowercase() in activeNames
            }
            val pairedContribs = planUi.contributions.map { planUi.plan to it }

            return activeEmployees.map { emp ->
                val officialReceipt = existingWeekReceipts.find { rec ->
                    rec.employeeId == emp.id || rec.employeeName.equals(emp.name, ignoreCase = true)
                }
                computeEmployeePayrollRow(
                    emp = emp,
                    year = payYear,
                    weekOfYear = payWeek,
                    planContributions = pairedContribs,
                    officialReceipt = officialReceipt,
                    isCurrentWeek = isCurrWeek
                )
            }
        }

        fun computeWeeklyPayrollTargetAmount(
            year: Long,
            weekOfYear: Long,
            activeEmployees: List<EmployeeRecord>,
            weekReceipts: List<PayrollRecord> = emptyList(),
            isCurrentWeek: Boolean = false,
            weekContributions: List<PaymentContribution> = emptyList()
        ): Double {
            val dayKeys = listOf("LUN", "MAR", "MIE", "JUE", "VIE", "SAB")
            val employeesTarget = activeEmployees.sumOf { emp ->
                val receipt = weekReceipts.find {
                    it.employeeId == emp.id || it.employeeName.equals(emp.name, ignoreCase = true)
                }
                if (receipt != null) {
                    (receipt.basePay + receipt.bonuses - emp.deductions)
                        .coerceAtLeast(receipt.netPay)
                        .coerceAtLeast(receipt.basePay)
                        .coerceAtLeast(0.0)
                } else {
                    val dailyRate = if (emp.dailySalary > 0.0) {
                        emp.dailySalary
                    } else {
                        when (emp.paymentFrequency) {
                            PaymentFrequencyType.BIWEEKLY.name -> emp.baseSalary / 12.0
                            PaymentFrequencyType.MONTHLY.name -> emp.baseSalary / 24.0
                            else -> emp.baseSalary / 6.0
                        }
                    }
                    val wAtt = emp.getAttendanceForWeek(year, weekOfYear, isCurrentWeek = isCurrentWeek)
                    var presentDays = 0
                    var absentDays = 0
                    dayKeys.forEach { k ->
                        when (wAtt[k]) {
                            AttendanceDayState.PRESENT.name -> presentDays++
                            AttendanceDayState.ABSENT.name -> absentDays++
                        }
                    }
                    val baseEarned = when {
                        isCurrentWeek && (presentDays + absentDays) < 6 -> {
                            val expectedDays = (6 - absentDays).coerceIn(0, 6)
                            if (absentDays == 0 && emp.baseSalary > 0.0) {
                                emp.baseSalary
                            } else {
                                kotlin.math.round(expectedDays * dailyRate * 100.0) / 100.0
                            }
                        }
                        presentDays == 0 && absentDays == 0 && emp.baseSalary > 0.0 -> emp.baseSalary
                        presentDays >= 6 && absentDays == 0 && emp.baseSalary > 0.0 -> emp.baseSalary
                        else -> kotlin.math.round(presentDays * dailyRate * 100.0) / 100.0
                    }
                    (baseEarned + emp.bonuses - emp.deductions).coerceAtLeast(0.0)
                }
            }
            val receiptsOnlyTotal = if (activeEmployees.isEmpty()) {
                weekReceipts.sumOf { it.netPay }
            } else {
                0.0
            }
            val rawTotal = maxOf(employeesTarget, receiptsOnlyTotal)
            return kotlin.math.round(rawTotal * 100.0) / 100.0
        }

        fun countTaxiExpensesOnDay(
            expenses: List<LedgerTransaction>,
            dateMillis: Long
        ): Pair<Int, Double> {
            val dayTaxis = expenses.filter { tx ->
                PaymentPlan.isSameCalendarDay(tx.dateMillis, dateMillis) &&
                    (
                        tx.category.trim().equals("Transporte", ignoreCase = true) ||
                            tx.reason.contains("taxi", ignoreCase = true) ||
                            tx.linkedExpenseReason.contains("taxi", ignoreCase = true)
                        ) &&
                    (
                        tx.reason.contains("taxi", ignoreCase = true) ||
                            tx.linkedExpenseReason.contains("taxi", ignoreCase = true) ||
                            LedgerTransaction.isColoniaPosName(tx.posName, tx.details)
                        )
            }
            return dayTaxis.size to dayTaxis.sumOf { it.amount }
        }
    }
}
