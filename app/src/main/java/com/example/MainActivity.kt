package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.reminders.PaymentPlanReminderManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.util.lerp
import kotlin.math.abs
import kotlinx.coroutines.launch
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.FirestoreOfflineConfig
import com.example.data.model.InvestmentProduct
import com.example.data.model.LedgerCategory
import com.example.data.model.LedgerTransaction
import com.example.data.model.PointOfSale
import com.example.data.model.TransactionType
import com.example.data.repository.LedgerRepository
import com.example.ui.auth.BiometricAuthManager
import com.example.ui.auth.BiometricStartupScreen
import com.example.ui.auth.signOutUser
import com.example.ui.screens.LoginScreen
import com.example.ui.components.AddCategoryDialog
import com.example.ui.components.AddExpenseBottomSheet
import com.example.ui.components.AddIncomeBottomSheet
import com.example.ui.components.AddInvestmentProductDialog
import com.example.ui.components.AddPointOfSaleDialog
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import com.example.ui.components.AppOperationalPreferences
import com.example.ui.components.ConfirmDeleteTransactionDialog
import com.example.ui.components.FinancialCalculatorModal
import com.example.ui.components.GlobalSuccessBurstOverlay
import com.example.ui.components.LocalLongPressSuccessBurstEnabled
import com.example.ui.theme.OutflowCopper
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import com.example.ui.components.KeyboardDismissOnBackHandler
import com.example.ui.components.dismissSoftKeyboardNow
import com.example.ui.components.isSoftKeyboardCurrentlyVisible
import com.example.ui.components.rememberIsKeyboardVisible
import com.example.ui.components.PaymentPlanPreferences
import com.example.ui.components.ProductionFireTimerManager
import com.example.ui.components.ProductionFireTimerPillOverlay
import com.example.ui.components.ProductionTimerCircularSelectorModal
import com.example.ui.components.QuickCommandFloatingPlaneOverlay
import com.example.ui.components.QuickExpenseDialog
import com.example.ui.components.PosSalesReceiptDialog
import com.example.ui.components.ReceiptConfirmationDialog
import com.example.ui.components.TransactionDetailEditDialog
import com.example.ui.components.encodeReceiptUriToBase64
import com.example.ui.components.shareReceiptImage
import com.example.assistant.QuickCommandNotificationManager
import com.example.assistant.VoiceExpenseLauncherHelper
import com.example.assistant.WhatsAppAssistantStorage
import com.example.data.model.VehicleRecord
import com.example.ui.screens.AguinaldosScreen
import com.example.ui.screens.AssistantScreen
import com.example.ui.screens.CashAccountsScreen
import com.example.ui.screens.CategoriesProductsManagementScreen
import com.example.ui.screens.CreatePaymentPlanSheet
import com.example.ui.screens.EmployeesScreen
import com.example.ui.screens.ExpenseScreen
import com.example.ui.screens.HomeFavoritesStore
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.IncomeScreen
import com.example.ui.screens.PaymentPlanDetailScreen
import com.example.ui.screens.PaymentPlanScreen
import com.example.ui.screens.PayrollScreen
import com.example.ui.screens.PointsOfSaleManagementScreen
import com.example.ui.screens.ProductionScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.screens.SummaryScreen
import com.example.ui.screens.VehiclesScreen
import com.example.ui.screens.getLedgerTabFullTitle
import com.example.ui.screens.getLedgerTabModernIcon
import com.example.ui.screens.getLedgerTabShortLabel
import com.example.ui.theme.LocalFinFlowThemePreset
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.isDarkThemeActive
import com.example.data.model.VaultSection
import com.example.ui.viewmodel.LedgerDashboardData
import com.example.ui.viewmodel.LedgerViewModel
import com.example.ui.viewmodel.PaymentPlanUiModel
import com.example.ui.viewmodel.UiState
import com.example.ui.viewmodel.VaultLockStatus
import com.example.ui.viewmodel.VaultViewModel
import com.example.util.SecurityIntegrityGuard
import com.example.util.configureAppCheck
import com.example.util.persistAppCheckDebugTokenFromIntent
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

import com.example.data.model.PosEmployeeAccess
import com.example.data.repository.PosRouteSaleRepository
import com.example.ui.screens.EmployeePosScreen
import com.example.ui.screens.PosJosueScreen
import com.example.ui.viewmodel.EmployeePosViewModel
import com.example.ui.viewmodel.PosJosueViewModel

enum class LedgerTab(val titleRes: Int) {
    HOME(R.string.app_name),
    INCOME(R.string.nav_income),
    EXPENSES(R.string.nav_expenses),
    PAYMENT_PLAN(R.string.nav_payment_plan),
    ACCOUNTS(R.string.nav_accounts),
    SUMMARY(R.string.nav_summary),
    ASSISTANT(R.string.nav_assistant),
    SETTINGS(R.string.nav_settings),
    POINTS_OF_SALE(R.string.nav_income),
    CATEGORIES_PRODUCTS(R.string.nav_expenses),
    PRODUCTION(R.string.nav_income),
    EMPLOYEES(R.string.nav_income),
    PAYROLL(R.string.nav_expenses),
    VEHICLES(R.string.nav_vehicles),
    AGUINALDOS(R.string.nav_aguinaldos),
    VAULT(R.string.nav_vault),
    POS_JOSUE(R.string.nav_pos_josue)
}

class MainActivity : FragmentActivity() {

    private var wasStoppedInBackground = false

    private fun isInAndroidAutoCarMode(): Boolean {
        val uiModeManager = getSystemService(android.app.UiModeManager::class.java)
        val modeByService = uiModeManager?.currentModeType == android.content.res.Configuration.UI_MODE_TYPE_CAR
        val modeByConfig = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_TYPE_MASK) ==
            android.content.res.Configuration.UI_MODE_TYPE_CAR
        return modeByService || modeByConfig
    }

    private fun shouldRedirectToCarVoiceMode(launchIntent: android.content.Intent?): Boolean {
        // On normal phone usage, FinFlow must always open normally to the Home screen.
        // Only redirect automatically to voice dictation while the device is actively in Car Mode (Android Auto).
        if (!isInAndroidAutoCarMode()) return false
        if (!AppOperationalPreferences.isVoiceCarModeOnLaunchEnabled(this)) return false
        if (Firebase.auth.currentUser == null) return false
        if (VoiceExpenseLauncherHelper.bypassCarModeInSession) return false
        if (launchIntent?.getBooleanExtra(VoiceExpenseLauncherHelper.EXTRA_BYPASS_CAR_MODE, false) == true) {
            return false
        }
        if (launchIntent?.action == android.content.Intent.ACTION_SEND) return false
        return true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FirestoreOfflineConfig.ensureInitialized(this)
        configureAppCheck(this, intent)
        AppOperationalPreferences.ensureLoaded(this)
        if (intent?.getBooleanExtra(VoiceExpenseLauncherHelper.EXTRA_BYPASS_CAR_MODE, false) == true) {
            VoiceExpenseLauncherHelper.bypassCarModeInSession = true
        } else if (shouldRedirectToCarVoiceMode(intent)) {
            VoiceExpenseLauncherHelper.launchVoiceExpenseCapture(this, fromCarMode = true)
            finish()
            return
        }
        ProductionFireTimerManager.attachContext(this)
        SecurityIntegrityGuard.verifyRuntimeIntegrity(this, window)
        enableEdgeToEdge()
        setContent {
            val longPressBurstEnabled by AppOperationalPreferences.longPressBurstEnabledFlow.collectAsState()
            CompositionLocalProvider(
                LocalLongPressSuccessBurstEnabled provides longPressBurstEnabled
            ) {
                MyApplicationTheme {
                    GorditasLedgerApp()
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        persistAppCheckDebugTokenFromIntent(this, intent)
        if (intent.getBooleanExtra(VoiceExpenseLauncherHelper.EXTRA_BYPASS_CAR_MODE, false)) {
            VoiceExpenseLauncherHelper.bypassCarModeInSession = true
            wasStoppedInBackground = false
        }
    }

    override fun onRestart() {
        super.onRestart()
        if (wasStoppedInBackground && shouldRedirectToCarVoiceMode(intent)) {
            wasStoppedInBackground = false
            VoiceExpenseLauncherHelper.launchVoiceExpenseCapture(this, fromCarMode = true)
            moveTaskToBack(true)
        }
    }

    override fun onResume() {
        super.onResume()
        wasStoppedInBackground = false
        ProductionFireTimerManager.setAppForegroundState(true)
        QuickCommandNotificationManager.setAppForegroundState(this, true)
    }

    override fun onPause() {
        ProductionFireTimerManager.setAppForegroundState(false)
        QuickCommandNotificationManager.setAppForegroundState(this, false)
        super.onPause()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            if (VoiceExpenseLauncherHelper.suppressNextStopReset) {
                VoiceExpenseLauncherHelper.suppressNextStopReset = false
            } else {
                wasStoppedInBackground = true
                VoiceExpenseLauncherHelper.bypassCarModeInSession = false
            }
        }
    }
}

@Composable
fun GorditasLedgerApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isBiometricSessionUnlocked by rememberSaveable {
        mutableStateOf(!BiometricAuthManager.shouldRequireBiometricOnStartup(context))
    }
    var isManuallyLocked by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val user = currentUser
    var employeeAccess by remember(user?.uid, user?.email) { mutableStateOf<PosEmployeeAccess?>(null) }
    var hasResolvedRole by remember(user?.uid, user?.email) { mutableStateOf(false) }

    LaunchedEffect(user?.uid, user?.email) {
        if (user == null) {
            employeeAccess = null
            hasResolvedRole = true
            return@LaunchedEffect
        }
        val cleanEmail = PosEmployeeAccess.normalizeEmail(user.email)
        if (!PosEmployeeAccess.isValidEmail(cleanEmail)) {
            employeeAccess = null
            hasResolvedRole = true
            return@LaunchedEffect
        }
        val repo = PosRouteSaleRepository(context)
        repo.observeMyEmployeeAccess(cleanEmail).collect { access ->
            employeeAccess = access
            hasResolvedRole = true
        }
    }

    val activeEmployeeAccess = employeeAccess?.takeIf { access ->
        user != null &&
            access.isActive &&
            access.ownerUserId.isNotBlank() &&
            access.ownerUserId != user.uid &&
            access.posKey.isNotBlank()
    }

    if (user == null) {
        LoginScreen(
            onAuthSuccess = {
                BiometricAuthManager.recordSuccessfulUnlockToday(context)
                isBiometricSessionUnlocked = true
                isManuallyLocked = false
                currentUser = Firebase.auth.currentUser
            }
        )
    } else if (!hasResolvedRole) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                Text(
                    text = "Verificando acceso...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    } else if (activeEmployeeAccess != null) {
        val employeePosViewModel: EmployeePosViewModel = viewModel(
            key = "emp_pos_${user.uid}_${activeEmployeeAccess.ownerUserId}_${activeEmployeeAccess.posKey}",
            factory = viewModelFactory {
                initializer {
                    val app = checkNotNull(this[APPLICATION_KEY]) {
                        "APPLICATION_KEY missing from CreationExtras"
                    }
                    EmployeePosViewModel(
                        appContext = app.applicationContext,
                        employeeUid = user.uid,
                        employeeEmail = user.email.orEmpty(),
                        initialAccess = activeEmployeeAccess
                    )
                }
            }
        )
        EmployeePosScreen(
            viewModel = employeePosViewModel,
            employeeUid = user.uid,
            onSignOut = {
                isBiometricSessionUnlocked = false
                isManuallyLocked = false
                signOutUser(
                    context = context,
                    onSignOutComplete = { currentUser = null },
                    scope = scope
                )
            }
        )
    } else if (!isBiometricSessionUnlocked || isManuallyLocked) {
        BiometricStartupScreen(
            userDisplayName = user.displayName ?: user.email ?: "Cuenta",
            onUnlockSuccess = {
                BiometricAuthManager.recordSuccessfulUnlockToday(context)
                isBiometricSessionUnlocked = true
                isManuallyLocked = false
            },
            onSwitchAccount = {
                isManuallyLocked = false
                isBiometricSessionUnlocked = false
                signOutUser(
                    context = context,
                    onSignOutComplete = { currentUser = null },
                    scope = scope
                )
            }
        )
    } else {
        AuthenticatedLedgerShell(
            currentUserId = user.uid,
            userDisplayName = user.displayName ?: user.email ?: "Cuenta",
            userEmail = user.email.orEmpty(),
            onLockBiometricSession = {
                isManuallyLocked = true
            },
            onSignedOut = {
                isBiometricSessionUnlocked = false
                isManuallyLocked = false
                currentUser = null
            }
        )
    }
}

@Composable
private fun rememberNetworkOnlineStatus(context: Context): Boolean {
    var isOnline by remember {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNetwork = cm?.activeNetwork
        val caps = cm?.getNetworkCapabilities(activeNetwork)
        mutableStateOf(caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) != false)
    }

    DisposableEffect(context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                isOnline = true
            }

            override fun onLost(network: Network) {
                val activeNetwork = cm?.activeNetwork
                val caps = cm?.getNetworkCapabilities(activeNetwork)
                isOnline = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            }
        }
        try {
            cm?.registerDefaultNetworkCallback(callback)
        } catch (_: Exception) {
            // Ignore in test environments where network callbacks are not registered
        }
        onDispose {
            try {
                cm?.unregisterNetworkCallback(callback)
            } catch (_: Exception) {
            }
        }
    }
    return isOnline
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthenticatedLedgerShell(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String = "",
    onLockBiometricSession: () -> Unit = {},
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current
    val isExpandedScreen = configuration.screenWidthDp >= 600
    val isOnline = rememberNetworkOnlineStatus(context)
    var isWhatsAppAssistantEnabled by rememberSaveable {
        mutableStateOf(WhatsAppAssistantStorage.loadConfig(context).autoProcessNotifications)
    }

    // Notification permission request on Android 13+
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            PaymentPlanReminderManager.ensureNotificationChannel(context)
            ProductionFireTimerManager.attachContext(context)
            QuickCommandNotificationManager.syncNotificationWithPreference(context)
        }
    }

    LaunchedEffect(Unit) {
        PaymentPlanReminderManager.ensureNotificationChannel(context)
        ProductionFireTimerManager.attachContext(context)
        QuickCommandNotificationManager.ensureNotificationChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val permissionStatus = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            )
            if (permissionStatus != PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                QuickCommandNotificationManager.syncNotificationWithPreference(context)
            }
        } else {
            QuickCommandNotificationManager.syncNotificationWithPreference(context)
        }
    }

    val viewModel: LedgerViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                LedgerViewModel(LedgerRepository(app.applicationContext), currentUserId)
            }
        }
    )

    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val filterState by viewModel.filterState.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val newlyCreatedPlanId by viewModel.newlyCreatedPlanId.collectAsStateWithLifecycle()
    val isAssistantProcessing by viewModel.isAssistantProcessing.collectAsStateWithLifecycle()
    val activeBackgroundSyncCount by viewModel.activeBackgroundSyncCount.collectAsStateWithLifecycle()
    val productionPresets by viewModel.productionPresets.collectAsStateWithLifecycle()
    val employees by viewModel.employees.collectAsStateWithLifecycle()
    val payrollRecords by viewModel.payrollRecords.collectAsStateWithLifecycle()
    val vehicles by viewModel.vehicles.collectAsStateWithLifecycle()
    val aguinaldoContributions by viewModel.aguinaldoContributions.collectAsStateWithLifecycle()
    val aguinaldoWeeklyPercent by AppOperationalPreferences.aguinaldoWeeklyPercentFlow.collectAsStateWithLifecycle()

    val savedNavState = remember(currentUserId) {
        AppOperationalPreferences.loadLastNavigationState(context, currentUserId)
    }
    var currentTab by rememberSaveable(currentUserId) {
        mutableStateOf(
            savedNavState?.tabName?.let { savedName ->
                LedgerTab.entries.firstOrNull { it.name == savedName }
            } ?: LedgerTab.HOME
        )
    }
    var previousTabBeforeSettings by rememberSaveable(currentUserId) {
        mutableStateOf(
            savedNavState?.previousTabBeforeSettingsName?.let { savedName ->
                LedgerTab.entries.firstOrNull { it.name == savedName }
            } ?: LedgerTab.HOME
        )
    }
    var favoriteTabNames by remember {
        mutableStateOf(HomeFavoritesStore.loadFavorites(context))
    }
    var showGlobalFinancialCalculator by rememberSaveable { mutableStateOf(false) }

    fun toggleFavoriteTab(tabName: String) {
        val updated = if (tabName in favoriteTabNames) {
            favoriteTabNames.filterNot { it == tabName }
        } else {
            favoriteTabNames + tabName
        }
        favoriteTabNames = updated
        HomeFavoritesStore.saveFavorites(context, updated)
    }

    // Full-screen Payment Plan Detail View state (restored if user exited inside a plan detail)
    var selectedPaymentPlanId by rememberSaveable(currentUserId) {
        mutableStateOf(
            if (currentTab == LedgerTab.PAYMENT_PLAN) {
                savedNavState?.selectedPaymentPlanId
            } else {
                null
            }
        )
    }

    // Persist the user's exact location on every tab or plan-detail change so leaving and reopening
    // FinFlow resumes seamlessly from the last visited section.
    LaunchedEffect(currentUserId, currentTab, previousTabBeforeSettings, selectedPaymentPlanId) {
        AppOperationalPreferences.saveLastNavigationState(
            context = context,
            userId = currentUserId,
            tabName = currentTab.name,
            previousTabBeforeSettingsName = previousTabBeforeSettings.name,
            selectedPaymentPlanId = if (currentTab == LedgerTab.PAYMENT_PLAN) selectedPaymentPlanId else null
        )
    }

    // Safety guard: if a restored plan detail no longer exists once data loads, fall back to the Payment Plans list.
    LaunchedEffect(dashboardState, selectedPaymentPlanId) {
        val targetId = selectedPaymentPlanId ?: return@LaunchedEffect
        val loadedData = (dashboardState as? UiState.Success)?.data ?: return@LaunchedEffect
        val exists = loadedData.paymentPlans.any { it.plan.id == targetId } ||
            loadedData.completedPaymentPlans.any { it.plan.id == targetId }
        if (!exists && (loadedData.paymentPlans.isNotEmpty() || loadedData.completedPaymentPlans.isNotEmpty())) {
            selectedPaymentPlanId = null
        }
    }

    // When a new plan is created, immediately open its full-screen detail view
    LaunchedEffect(newlyCreatedPlanId) {
        val createdId = newlyCreatedPlanId
        if (!createdId.isNullOrBlank()) {
            currentTab = LedgerTab.PAYMENT_PLAN
            selectedPaymentPlanId = createdId
            viewModel.consumeNewlyCreatedPlanId()
        }
    }

    // Automatically synchronize 24h reminders only when paymentPlans list actually changes
    val activePlansForReminders = (dashboardState as? UiState.Success)?.data?.paymentPlans
    LaunchedEffect(activePlansForReminders) {
        if (activePlansForReminders != null) {
            kotlinx.coroutines.delay(500L)
            PaymentPlanReminderManager.syncAllActivePlanReminders(context, activePlansForReminders)
        }
    }

    // Interactive Transaction Edit / Delete Modal State
    var selectedTransactionForEdit by remember { mutableStateOf<LedgerTransaction?>(null) }
    var posReceiptTransaction by remember { mutableStateOf<LedgerTransaction?>(null) }

    // Mandatory Delete Confirmation State for any Transaction Delete Action
    var transactionPendingDelete by remember { mutableStateOf<LedgerTransaction?>(null) }

    // Forms and modification dialog states
    var showAddIncomeSheet by rememberSaveable { mutableStateOf(false) }
    var showAddExpenseSheet by rememberSaveable { mutableStateOf(false) }
    var fuelExpenseInitialVehicle by remember { mutableStateOf<VehicleRecord?>(null) }
    var initialVehicleExpenseIsFuel by remember { mutableStateOf(true) }
    var isVehicleDetailOpen by rememberSaveable { mutableStateOf(false) }
    var showCreatePaymentPlanSheet by rememberSaveable { mutableStateOf(false) }

    // Quick Expense Dialog state (from Expenses Quick-Access Carousel)
    var showQuickExpenseDialog by rememberSaveable { mutableStateOf(false) }
    var quickExpenseInitialProduct by remember { mutableStateOf<InvestmentProduct?>(null) }

    var addCategoryTypeDialog by rememberSaveable { mutableStateOf<TransactionType?>(null) }
    var editingCategory by remember { mutableStateOf<LedgerCategory?>(null) }

    var showAddPosDialog by rememberSaveable { mutableStateOf(false) }
    var editingPos by remember { mutableStateOf<PointOfSale?>(null) }

    var showAddProductDialog by rememberSaveable { mutableStateOf(false) }
    var addProductInitialCategory by rememberSaveable { mutableStateOf("Inversión") }
    var editingProduct by remember { mutableStateOf<InvestmentProduct?>(null) }

    val rootView = LocalView.current
    val rootKeyboardController = LocalSoftwareKeyboardController.current
    val rootFocusManager = LocalFocusManager.current
    val isKeyboardVisible = rememberIsKeyboardVisible()

    val vaultViewModel: VaultViewModel = viewModel()
    val vaultUiState by vaultViewModel.uiState.collectAsStateWithLifecycle()
    val posJosueViewModel: PosJosueViewModel = viewModel(
        key = "pos_josue_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                PosJosueViewModel(app.applicationContext, currentUserId, userEmail)
            }
        }
    )

    // Automatically flush queued offline changes in background whenever connectivity returns
    var wasPreviouslyOffline by remember { mutableStateOf(!isOnline) }
    LaunchedEffect(isOnline) {
        if (isOnline && wasPreviouslyOffline) {
            viewModel.onNetworkRestored()
            posJosueViewModel.onNetworkRestored()
        }
        wasPreviouslyOffline = !isOnline
    }

    // Handle Back button on non-home tabs (closes keyboard first if open; navigates on second tap)
    BackHandler(
        enabled = currentTab != LedgerTab.HOME &&
            selectedPaymentPlanId == null &&
            !(currentTab == LedgerTab.VEHICLES && isVehicleDetailOpen) &&
            !(currentTab == LedgerTab.VAULT &&
                vaultUiState.status == VaultLockStatus.UNLOCKED &&
                vaultUiState.activeSection != VaultSection.GALLERY)
    ) {
        if (isKeyboardVisible || isSoftKeyboardCurrentlyVisible(rootView)) {
            dismissSoftKeyboardNow(
                view = rootView,
                keyboardController = rootKeyboardController,
                focusManager = rootFocusManager
            )
        } else {
            currentTab = if (currentTab == LedgerTab.SETTINGS) {
                previousTabBeforeSettings.takeIf { it != LedgerTab.SETTINGS } ?: LedgerTab.HOME
            } else {
                LedgerTab.HOME
            }
        }
    }
    KeyboardDismissOnBackHandler()

    val activeData = (dashboardState as? UiState.Success)?.data ?: LedgerDashboardData()
    val configuredTaxiFare by AppOperationalPreferences.taxiFareFlow.collectAsStateWithLifecycle()

    val isDashboardReady = dashboardState is UiState.Success

    // Keep Employee POS access directory (linked to today's POS income + pending payroll summary) & live Admin Monitor synced across the entire Admin session
    LaunchedEffect(
        isDashboardReady,
        productionPresets,
        activeData.pointsOfSale,
        employees,
        payrollRecords,
        activeData.expenseTransactions,
        activeData.incomeTransactions,
        activeData.paymentPlans,
        activeData.completedPaymentPlans
    ) {
        posJosueViewModel.syncProductionCatalogAndEmployees(
            productionPresets = productionPresets,
            pointsOfSale = activeData.pointsOfSale,
            employees = employees,
            payrollRecords = payrollRecords,
            expenseTransactions = activeData.expenseTransactions,
            incomeTransactions = activeData.incomeTransactions,
            paymentPlans = activeData.paymentPlans,
            completedPaymentPlans = activeData.completedPaymentPlans,
            isDashboardReady = isDashboardReady,
            onSyncPosIncomeTransaction = { updatedTx ->
                viewModel.syncPosIncomeFromLiveProgress(updatedTx)
            }
        )
    }

    val availableExpenseCategories = remember(activeData.categories, activeData.investmentProducts) {
        val defaults = listOf("Inversión", "Alimentos", "Transporte", "Vehículo")
        val custom = activeData.categories
            .filter { it.type == TransactionType.EXPENSE.name }
            .map { it.name.trim() }
            .filter { it.isNotBlank() }
        val fromProducts = activeData.investmentProducts
            .map { it.category.trim() }
            .filter { it.isNotBlank() }
        (defaults + custom + fromProducts).distinctBy { it.lowercase() }
    }

    // Dialogs & Bottom Sheets
    if (showAddIncomeSheet) {
        AddIncomeBottomSheet(
            pointsOfSale = activeData.pointsOfSale,
            customCategories = activeData.categories,
            onDismiss = { showAddIncomeSheet = false },
            onOpenAddCategory = { addCategoryTypeDialog = TransactionType.INCOME },
            onEditCategory = { editingCategory = it },
            onOpenAddPointOfSale = { showAddPosDialog = true },
            onEditPointOfSale = { editingPos = it },
            onSavePosIncome = { dateMillis, pos, gorditas, expAmt, expReason, details ->
                viewModel.savePosIncome(dateMillis, pos, gorditas, expAmt, expReason, details)
            },
            taxiFare = configuredTaxiFare,
            existingDayTaxiProvider = { dayMs ->
                LedgerViewModel.countTaxiExpensesOnDay(activeData.expenseTransactions, dayMs)
            },
            onSavePosIncomeWithBreakdown = { dateMillis, pos, gorditas, expAmt, expReason, details, delivered, leftover, lunch ->
                viewModel.savePosIncome(
                    dateMillis = dateMillis,
                    pos = pos,
                    gorditasSold = gorditas,
                    pointExpenseAmount = expAmt,
                    pointExpenseReason = expReason,
                    details = details,
                    deliveredPieces = delivered,
                    leftoverPieces = leftover,
                    lunchPieces = lunch
                )
            },
            onSaveCustomIncome = { dateMillis, category, reason, amount, details ->
                viewModel.saveCustomTransaction(
                    TransactionType.INCOME,
                    dateMillis,
                    category,
                    reason,
                    amount,
                    details
                )
            }
        )
    }

    if (showAddExpenseSheet) {
        AddExpenseBottomSheet(
            investmentProducts = activeData.investmentProducts,
            customCategories = activeData.categories,
            expenseHistory = activeData.expenseTransactions,
            recurringPatterns = activeData.recurringExpensePatterns,
            vehicles = vehicles,
            initialFuelVehicle = fuelExpenseInitialVehicle,
            initialVehicleExpenseIsFuel = initialVehicleExpenseIsFuel,
            onDismiss = {
                showAddExpenseSheet = false
                fuelExpenseInitialVehicle = null
                initialVehicleExpenseIsFuel = true
            },
            onOpenAddCategory = { addCategoryTypeDialog = TransactionType.EXPENSE },
            onEditCategory = { editingCategory = it },
            onOpenAddProduct = {
                addProductInitialCategory = "Inversión"
                showAddProductDialog = true
            },
            onOpenAddProductForCategory = { categoryName ->
                addProductInitialCategory = categoryName
                showAddProductDialog = true
            },
            onEditProduct = { editingProduct = it },
            onSaveInvestmentExpense = { dateMillis, product, qty, status, details, vehicleId, vehicleName ->
                viewModel.saveInvestmentExpense(
                    dateMillis = dateMillis,
                    product = product,
                    quantity = qty,
                    paymentStatus = status,
                    details = details,
                    vehicleId = vehicleId,
                    vehicleName = vehicleName
                )
            },
            onSaveCustomExpense = { dateMillis, category, reason, amount, details, paymentStatus, vehicleId, vehicleName ->
                viewModel.saveCustomTransaction(
                    type = TransactionType.EXPENSE,
                    dateMillis = dateMillis,
                    category = category,
                    reason = reason,
                    amount = amount,
                    details = details,
                    paymentStatus = paymentStatus,
                    vehicleId = vehicleId,
                    vehicleName = vehicleName
                )
            }
        )
    }

    if (showCreatePaymentPlanSheet) {
        CreatePaymentPlanSheet(
            nonWorkingDateKeys = activeData.nonWorkingDateKeys,
            existingPlans = (activeData.paymentPlans + activeData.completedPaymentPlans).map { it.plan },
            onDismiss = { showCreatePaymentPlanSheet = false },
            onCreatePlan = { name, startDateMillis, dueDateMillis, isRecurring, frequency, totalInstallments, paymentAmount, minimumContributionAmount, flexibleFrequency, flexibleWeekStartDayOfWeek ->
                viewModel.createPaymentPlan(
                    name = name,
                    startDateMillis = startDateMillis,
                    dueDateMillis = dueDateMillis,
                    isRecurring = isRecurring,
                    frequency = frequency,
                    totalInstallments = totalInstallments,
                    paymentAmount = paymentAmount,
                    minimumContributionAmount = minimumContributionAmount,
                    flexibleFrequency = flexibleFrequency,
                    flexibleWeekStartDayOfWeek = flexibleWeekStartDayOfWeek
                )
            }
        )
    }

    // Quick Expense Dialog (triggered from the Expenses Carousel)
    if (showQuickExpenseDialog) {
        QuickExpenseDialog(
            investmentProducts = activeData.investmentProducts,
            recurringPatterns = activeData.recurringExpensePatterns,
            initialProduct = quickExpenseInitialProduct,
            onDismiss = {
                showQuickExpenseDialog = false
                quickExpenseInitialProduct = null
            },
            onSaveExistingProductExpense = { dateMillis, product, quantity, status, details ->
                viewModel.saveInvestmentExpense(
                    dateMillis = dateMillis,
                    product = product,
                    quantity = quantity,
                    paymentStatus = status,
                    details = details.ifBlank { "Gasto rápido" }
                )
            },
            onCreateProductAndSaveExpense = { dateMillis, productName, unit, pricePerUnit, quantity, status, details ->
                viewModel.createProductAndSaveQuickExpense(
                    dateMillis = dateMillis,
                    productName = productName,
                    unit = unit,
                    pricePerUnit = pricePerUnit,
                    quantity = quantity,
                    paymentStatus = status,
                    details = details.ifBlank { "Gasto rápido" }
                )
            }
        )
    }

    // Category Creation Dialog
    addCategoryTypeDialog?.let { catType ->
        AddCategoryDialog(
            transactionType = catType,
            onDismiss = { addCategoryTypeDialog = null },
            onConfirm = { name ->
                viewModel.addCategory(name, catType)
                if (catType == TransactionType.EXPENSE) {
                    addProductInitialCategory = name.trim()
                }
            }
        )
    }

    // Category Modification Dialog
    editingCategory?.let { cat ->
        val catType = try {
            TransactionType.valueOf(cat.type)
        } catch (_: Exception) {
            TransactionType.INCOME
        }
        AddCategoryDialog(
            transactionType = catType,
            initialCategory = cat,
            onDismiss = { editingCategory = null },
            onConfirm = { updatedName ->
                viewModel.updateCategory(cat.copy(name = updatedName))
                editingCategory = null
            },
            onDelete = { id ->
                viewModel.deleteCategory(id)
                editingCategory = null
            }
        )
    }

    // Point of Sale Creation Dialog
    if (showAddPosDialog) {
        AddPointOfSaleDialog(
            onDismiss = { showAddPosDialog = false },
            onConfirmFull = { name, price, isActive, lunchPieces ->
                viewModel.addPointOfSale(name, price, isActive, lunchPieces)
            }
        )
    }

    // Point of Sale Modification Dialog
    editingPos?.let { pos ->
        AddPointOfSaleDialog(
            initialPos = pos,
            onDismiss = { editingPos = null },
            onConfirmFull = { updatedName, updatedPrice, updatedActive, updatedLunch ->
                viewModel.updatePointOfSale(
                    pos.copy(
                        name = updatedName,
                        sellingPrice = updatedPrice,
                        lunchPieces = updatedLunch,
                        isActive = updatedActive
                    )
                )
                editingPos = null
            },
            onDelete = { id ->
                viewModel.deletePointOfSale(id)
                editingPos = null
            }
        )
    }

    // Investment Product Creation Dialog
    if (showAddProductDialog) {
        AddInvestmentProductDialog(
            initialCategory = addProductInitialCategory,
            availableCategories = availableExpenseCategories,
            onOpenAddCategory = { addCategoryTypeDialog = TransactionType.EXPENSE },
            onDismiss = { showAddProductDialog = false },
            onConfirm = { name, unit, price ->
                viewModel.addInvestmentProduct(name, unit, price, addProductInitialCategory)
            },
            onConfirmWithCategory = { name, unit, price, category ->
                viewModel.addInvestmentProduct(name, unit, price, category)
            }
        )
    }

    // Investment Product Modification Dialog
    editingProduct?.let { prod ->
        AddInvestmentProductDialog(
            initialProduct = prod,
            initialCategory = prod.category,
            availableCategories = availableExpenseCategories,
            onOpenAddCategory = { addCategoryTypeDialog = TransactionType.EXPENSE },
            onDismiss = { editingProduct = null },
            onConfirm = { name, unit, price ->
                viewModel.updateInvestmentProduct(prod.copy(name = name, unit = unit, pricePerUnit = price))
                editingProduct = null
            },
            onConfirmWithCategory = { name, unit, price, category ->
                viewModel.updateInvestmentProduct(
                    prod.copy(name = name, unit = unit, pricePerUnit = price, category = category)
                )
                editingProduct = null
            },
            onDelete = { id ->
                viewModel.deleteInvestmentProduct(id)
                editingProduct = null
            }
        )
    }

    // Centered Interactive Transaction Detail, Edit & Delete Modal
    selectedTransactionForEdit?.let { tx ->
        TransactionDetailEditDialog(
            transaction = tx,
            pointsOfSale = activeData.pointsOfSale,
            taxiFare = configuredTaxiFare,
            existingDayTaxiProvider = { dayMs ->
                LedgerViewModel.countTaxiExpensesOnDay(activeData.expenseTransactions, dayMs)
            },
            onRecordPosTaxi = { draftTx, taxiAmount ->
                viewModel.recordPosTaxiExpense(draftTx, taxiAmount)
            },
            onSendPosReceipt = { receiptTx ->
                posReceiptTransaction = receiptTx
            },
            onDismiss = { selectedTransactionForEdit = null },
            onSave = { updatedTx ->
                viewModel.updateTransaction(updatedTx)
                posJosueViewModel.notifyAdminEditedPosIncome(updatedTx)
                selectedTransactionForEdit = null
            },
            onDelete = { toDeleteTx ->
                viewModel.deleteTransaction(toDeleteTx)
                selectedTransactionForEdit = null
            }
        )
    }

    posReceiptTransaction?.let { receiptTx ->
        PosSalesReceiptDialog(
            transaction = receiptTx,
            pointsOfSale = activeData.pointsOfSale,
            expenseTransactions = activeData.expenseTransactions,
            employees = employees,
            onDismiss = { posReceiptTransaction = null }
        )
    }

    // Mandatory Confirmation Dialog when deleting from any Transaction Card
    transactionPendingDelete?.let { txToDelete ->
        ConfirmDeleteTransactionDialog(
            transaction = txToDelete,
            onDismiss = { transactionPendingDelete = null },
            onConfirmDelete = {
                viewModel.deleteTransaction(txToDelete)
                transactionPendingDelete = null
            }
        )
    }

    val activeThemePreset = LocalFinFlowThemePreset.current
    val isDarkActive = isDarkThemeActive

    val isSyncingNow = activeBackgroundSyncCount > 0 || activeData.hasPendingOfflineWrites

    val syncStatusIcon = when {
        !isOnline -> Icons.Default.CloudOff
        isSyncingNow -> Icons.Default.Sync
        else -> Icons.Default.CloudDone
    }

    val syncStatusText = when {
        !isOnline && isSyncingNow ->
            "$userDisplayName • Sin conexión (guardado local, pendiente sincronizar)"
        !isOnline ->
            "$userDisplayName • Modo sin conexión (guardado local activo)"
        isSyncingNow ->
            "$userDisplayName • Sincronizando cambios..."
        else ->
            "$userDisplayName • Sincronizado"
    }

    var showSignOutConfirmDialog by rememberSaveable { mutableStateOf(false) }

    if (showSignOutConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirmDialog = false },
            title = {
                Text(
                    text = "¿Cerrar sesión?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Tus movimientos permanecen respaldados en tu cuenta de Google ($userDisplayName). ¿Deseas salir de la sesión actual?",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutConfirmDialog = false
                        AppOperationalPreferences.clearLastNavigationState(context)
                        QuickCommandNotificationManager.cancelNotification(context)
                        signOutUser(
                            context = context,
                            onSignOutComplete = onSignedOut,
                            scope = scope
                        )
                    },
                    modifier = Modifier.testTag("confirm_sign_out_button")
                ) {
                    Text("Cerrar sesión")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirmDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    val isShowingFullScreenPlanDetail =
        currentTab == LedgerTab.PAYMENT_PLAN && selectedPaymentPlanId != null
    var isPaymentPlanMultiSelectActive by rememberSaveable { mutableStateOf(false) }
    var isExpenseMultiSelectActive by rememberSaveable { mutableStateOf(false) }

    // Hide-on-scroll top bar behavior across all views so content gets maximum screen space
    val topBarScrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    LaunchedEffect(currentTab, selectedPaymentPlanId) {
        topBarScrollBehavior.state.heightOffset = 0f
        topBarScrollBehavior.state.contentOffset = 0f
    }

    // Payment plan receipts state & Traffic-Light preference
    val paymentPlanReceipts by viewModel.paymentPlanReceipts.collectAsStateWithLifecycle()
    val loadingReceiptPlanIds by viewModel.loadingReceiptPlanIds.collectAsStateWithLifecycle()
    val receiptErrorByPlanId by viewModel.receiptErrorByPlanId.collectAsStateWithLifecycle()
    val showTrafficLightChart by PaymentPlanPreferences.showTrafficLightChartFlow.collectAsStateWithLifecycle()
    val stopwatchConfig by AppOperationalPreferences.stopwatchConfigFlow.collectAsStateWithLifecycle()
    var currentHourOfDay by remember {
        mutableStateOf(java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY))
    }
    LaunchedEffect(context) {
        PaymentPlanPreferences.ensureLoaded(context)
        AppOperationalPreferences.ensureLoaded(context)
    }
    LaunchedEffect(Unit) {
        while (true) {
            currentHourOfDay = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
            kotlinx.coroutines.delay(30_000L)
        }
    }

    var pendingPaidPlanForReceipt by remember { mutableStateOf<PaymentPlanUiModel?>(null) }
    var closeDetailAfterPaidSave by remember { mutableStateOf(false) }
    var pendingAttachReceiptPlan by remember { mutableStateOf<PaymentPlanUiModel?>(null) }
    var isProcessingReceiptImage by remember { mutableStateOf(false) }
    var receiptDialogError by remember { mutableStateOf<String?>(null) }

    val receiptPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val paidTarget = pendingPaidPlanForReceipt
        val attachTarget = pendingAttachReceiptPlan
        if (uri == null) {
            // User cancelled gallery: keep confirmation dialog open if marking paid so they can retry or tap "No"
            pendingAttachReceiptPlan = null
            return@rememberLauncherForActivityResult
        }
        isProcessingReceiptImage = true
        receiptDialogError = null
        scope.launch {
            val encodedResult = encodeReceiptUriToBase64(context, uri)
            isProcessingReceiptImage = false
            encodedResult.fold(
                onSuccess = { encoded ->
                    when {
                        paidTarget != null -> {
                            viewModel.markPaymentPlanAsPaid(
                                planUi = paidTarget,
                                receiptImageBase64 = encoded.base64,
                                receiptMimeType = encoded.mimeType,
                                receiptWidth = encoded.width,
                                receiptHeight = encoded.height,
                                receiptSizeBytes = encoded.sizeBytes
                            )
                            val shouldCloseDetail = closeDetailAfterPaidSave
                            pendingPaidPlanForReceipt = null
                            closeDetailAfterPaidSave = false
                            receiptDialogError = null
                            if (shouldCloseDetail) {
                                selectedPaymentPlanId = null
                            }
                        }
                        attachTarget != null -> {
                            viewModel.attachReceiptToPaymentPlan(
                                planUi = attachTarget,
                                imageBase64 = encoded.base64,
                                mimeType = encoded.mimeType,
                                width = encoded.width,
                                height = encoded.height,
                                sizeBytes = encoded.sizeBytes
                            )
                            pendingAttachReceiptPlan = null
                        }
                    }
                },
                onFailure = { err ->
                    val message = err.message ?: "No se pudo procesar la imagen seleccionada."
                    if (paidTarget != null) {
                        receiptDialogError = message
                    } else {
                        pendingAttachReceiptPlan = null
                        android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            )
        }
    }

    pendingPaidPlanForReceipt?.let { targetPlan ->
        ReceiptConfirmationDialog(
            planLabel = targetPlan.plan.displayLabel.replace(" & [", " ["),
            isProcessingImage = isProcessingReceiptImage,
            errorMessage = receiptDialogError,
            onDismiss = {
                if (!isProcessingReceiptImage) {
                    pendingPaidPlanForReceipt = null
                    closeDetailAfterPaidSave = false
                    receiptDialogError = null
                }
            },
            onConfirmWithoutReceipt = {
                viewModel.markPaymentPlanAsPaid(targetPlan)
                val shouldCloseDetail = closeDetailAfterPaidSave
                pendingPaidPlanForReceipt = null
                closeDetailAfterPaidSave = false
                receiptDialogError = null
                if (shouldCloseDetail) {
                    selectedPaymentPlanId = null
                }
            },
            onChooseReceiptFromGallery = {
                receiptDialogError = null
                pendingAttachReceiptPlan = null
                receiptPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
        )
    }

    val favoriteTabs = remember(favoriteTabNames) {
        favoriteTabNames.mapNotNull { name ->
            LedgerTab.entries.find { it.name == name && it != LedgerTab.HOME && it != LedgerTab.SETTINGS }
        }
    }

    val pagerTabs = remember(favoriteTabs) {
        val favSet = favoriteTabs.toSet()
        val remainingWorkspace = HomeFavoritesStore.allWorkspaceTabs.filterNot { it in favSet }
        val extraDrawerTabs = listOf(LedgerTab.CATEGORIES_PRODUCTS, LedgerTab.EMPLOYEES)
            .filterNot { it in favSet }
        (favoriteTabs + remainingWorkspace + extraDrawerTabs)
            .distinct()
            .filterNot { it == LedgerTab.VAULT || it == LedgerTab.POS_JOSUE }
    }

    val underlyingTab = if (currentTab == LedgerTab.SETTINGS) {
        previousTabBeforeSettings.takeIf { it != LedgerTab.SETTINGS } ?: LedgerTab.HOME
    } else {
        currentTab
    }

    var pagerDirectEntryKey by remember { mutableIntStateOf(0) }

    val pagerState = key(pagerDirectEntryKey) {
        rememberPagerState(
            initialPage = pagerTabs.indexOf(underlyingTab).coerceAtLeast(0),
            pageCount = { pagerTabs.size.coerceAtLeast(1) }
        )
    }

    // Tracks programmatic bottom-bar tab taps so live swipe sync never fights animated scrolling
    var programmaticTargetTab by remember { mutableStateOf<LedgerTab?>(null) }

    fun navigateDirectlyToTab(targetTab: LedgerTab) {
        selectedPaymentPlanId = null
        programmaticTargetTab = null
        if (targetTab == LedgerTab.SETTINGS) {
            previousTabBeforeSettings = currentTab.takeIf { it != LedgerTab.SETTINGS } ?: LedgerTab.HOME
            isWhatsAppAssistantEnabled =
                WhatsAppAssistantStorage.loadConfig(context).autoProcessNotifications
            currentTab = LedgerTab.SETTINGS
        } else {
            currentTab = targetTab
            pagerDirectEntryKey++
        }
    }

    // Immediately sync currentTab as soon as finger swipe crosses page midpoint (zero settledPage wait)
    LaunchedEffect(pagerState, pagerTabs) {
        snapshotFlow { pagerState.currentPage }.collect { pageIdx ->
            if (programmaticTargetTab != null) return@collect
            if (!pagerState.isScrollInProgress) return@collect
            if (currentTab == LedgerTab.HOME ||
                currentTab == LedgerTab.ASSISTANT ||
                currentTab == LedgerTab.SETTINGS ||
                currentTab == LedgerTab.VAULT ||
                currentTab == LedgerTab.POS_JOSUE
            ) return@collect
            val swipedTab = pagerTabs.getOrNull(pageIdx)
            if (swipedTab != null && swipedTab != currentTab) {
                selectedPaymentPlanId = null
                currentTab = swipedTab
            }
        }
    }

    // Snap pager instantly when entering from Home, Drawer, or external shortcuts
    LaunchedEffect(underlyingTab, pagerTabs) {
        val targetIdx = pagerTabs.indexOf(underlyingTab)
        if (targetIdx < 0) return@LaunchedEffect
        if (programmaticTargetTab == underlyingTab) return@LaunchedEffect
        if (!pagerState.isScrollInProgress && pagerState.currentPage != targetIdx) {
            pagerState.scrollToPage(targetIdx)
        }
    }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.background,
                drawerContentColor = MaterialTheme.colorScheme.onSurface,
                drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
                modifier = Modifier
                    .widthIn(max = 320.dp)
                    .testTag("hamburger_navigation_drawer")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Branded FinFlow Hero Card Header
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Brush.linearGradient(activeThemePreset.expenseHeroGradient))
                                .padding(horizontal = 18.dp, vertical = 20.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color.White.copy(alpha = 0.18f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.32f)),
                                    modifier = Modifier.size(46.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.AccountBalanceWallet,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = stringResource(id = R.string.app_name),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = userDisplayName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    val drawerEntries = listOf(
                        Triple(
                            LedgerTab.HOME,
                            "Inicio" to getLedgerTabModernIcon(LedgerTab.HOME),
                            "drawer_item_home"
                        ),
                        Triple(
                            LedgerTab.POINTS_OF_SALE,
                            "Puntos de Venta" to getLedgerTabModernIcon(LedgerTab.POINTS_OF_SALE),
                            "drawer_item_points_of_sale"
                        ),
                        Triple(
                            LedgerTab.CATEGORIES_PRODUCTS,
                            "Insumos" to getLedgerTabModernIcon(LedgerTab.CATEGORIES_PRODUCTS),
                            "drawer_item_categories_products"
                        ),
                        Triple(
                            LedgerTab.PRODUCTION,
                            "Producción" to getLedgerTabModernIcon(LedgerTab.PRODUCTION),
                            "drawer_item_production"
                        ),
                        Triple(
                            LedgerTab.EMPLOYEES,
                            "Empleados" to getLedgerTabModernIcon(LedgerTab.EMPLOYEES),
                            "drawer_item_employees"
                        ),
                        Triple(
                            LedgerTab.PAYROLL,
                            "Nómina" to getLedgerTabModernIcon(LedgerTab.PAYROLL),
                            "drawer_item_payroll"
                        ),
                        Triple(
                            LedgerTab.VEHICLES,
                            "Mis Autos" to getLedgerTabModernIcon(LedgerTab.VEHICLES),
                            "drawer_item_vehicles"
                        ),
                        Triple(
                            LedgerTab.AGUINALDOS,
                            "Aguinaldos" to getLedgerTabModernIcon(LedgerTab.AGUINALDOS),
                            "drawer_item_aguinaldos"
                        ),
                        Triple(
                            LedgerTab.POS_JOSUE,
                            "Punto de Venta (Josué)" to getLedgerTabModernIcon(LedgerTab.POS_JOSUE),
                            "drawer_item_pos_josue"
                        ),
                        Triple(
                            LedgerTab.VAULT,
                            "Bóveda Segura" to getLedgerTabModernIcon(LedgerTab.VAULT),
                            "drawer_item_vault"
                        )
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        drawerEntries.forEach { (tab, labelAndIcon, tag) ->
                            val (label, iconVector) = labelAndIcon
                            val isSelected = currentTab == tab
                            Surface(
                                onClick = {
                                    navigateDirectlyToTab(tab)
                                    scope.launch { drawerState.close() }
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                                    }
                                ),
                                shadowElevation = if (isSelected) 2.dp else 0.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag(tag)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                        },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = iconVector,
                                                contentDescription = label,
                                                tint = if (isSelected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )

                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .background(
                                                color = if (isSelected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                                },
                                                shape = CircleShape
                                            )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) {
    Scaffold(
        modifier = Modifier.nestedScroll(topBarScrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                scrollBehavior = topBarScrollBehavior,
                navigationIcon = {
                    IconButton(
                        onClick = {
                            scope.launch {
                                if (drawerState.isClosed) drawerState.open() else drawerState.close()
                            }
                        },
                        modifier = Modifier.testTag("top_bar_hamburger_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = "Menú de navegación"
                        )
                    }
                },
                title = {
                    val appNameText = stringResource(id = R.string.app_name)
                    AnimatedContent(
                        targetState = Pair(currentTab, if (currentTab == LedgerTab.VAULT) vaultUiState.activeSection else null),
                        transitionSpec = {
                            fadeIn(tween(120)) togetherWith fadeOut(tween(80))
                        },
                        label = "top_bar_section_title"
                    ) { (activeTab, activeVaultSection) ->
                        val headerTitle = when {
                            activeTab == LedgerTab.HOME -> appNameText
                            activeTab == LedgerTab.VAULT && vaultUiState.status == VaultLockStatus.UNLOCKED && activeVaultSection != null ->
                                activeVaultSection.title
                            else -> getLedgerTabFullTitle(activeTab)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = headerTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    if (currentTab == LedgerTab.VAULT) {
                        // Vault-only Top Bar: Home + Search (hidden bar toggle) + Lock + Vault Settings
                        IconButton(
                            onClick = {
                                selectedPaymentPlanId = null
                                currentTab = LedgerTab.HOME
                            },
                            modifier = Modifier.testTag("top_bar_home_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Home,
                                contentDescription = "Ir a Inicio",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        if (vaultUiState.status == VaultLockStatus.UNLOCKED) {
                            if (vaultUiState.activeSection != VaultSection.SAT) {
                                IconButton(
                                    onClick = { vaultViewModel.toggleSearchBar() },
                                    modifier = Modifier.testTag("top_bar_vault_search_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = "Buscar en bóveda",
                                        tint = if (vaultUiState.isSearchExpanded) {
                                            Color(0xFF22D3EE)
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }

                            IconButton(
                                onClick = { vaultViewModel.lockVault(clearMessages = true) },
                                modifier = Modifier.testTag("top_bar_vault_lock_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Bloquear bóveda ahora",
                                    tint = Color(0xFFF59E0B)
                                )
                            }

                            IconButton(
                                onClick = { vaultViewModel.openSettingsDialog() },
                                modifier = Modifier.testTag("top_bar_vault_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = "Configuración de la bóveda",
                                    tint = if (vaultUiState.showSettingsDialog) {
                                        Color(0xFF10E58A)
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        }
                    } else {
                        // Fixed Global Quick-Access Tools: Home + Calculator + Stopwatch
                        if (currentTab != LedgerTab.HOME) {
                            IconButton(
                                onClick = {
                                    selectedPaymentPlanId = null
                                    currentTab = LedgerTab.HOME
                                },
                                modifier = Modifier.testTag("top_bar_home_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Home,
                                    contentDescription = "Ir a Inicio",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        IconButton(
                            onClick = { showGlobalFinancialCalculator = true },
                            modifier = Modifier.testTag("top_bar_calculator_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Calculate,
                                contentDescription = "Abrir calculadora y contador de billetes",
                                tint = if (showGlobalFinancialCalculator) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }

                        val isTopBarTimerActive = ProductionFireTimerManager.isTimerActive
                        val showTopBarStopwatchIcon = stopwatchConfig.shouldShowTopBarIcon(
                            hourOfDay = currentHourOfDay,
                            isTimerActive = isTopBarTimerActive
                        )
                        if (showTopBarStopwatchIcon) {
                            IconButton(
                                onClick = { ProductionFireTimerManager.openSelectorModal() },
                                modifier = Modifier.testTag("top_bar_stopwatch_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isTopBarTimerActive) {
                                            Icons.Default.LocalFireDepartment
                                        } else {
                                            Icons.Default.Timer
                                        },
                                        contentDescription = "Abrir cronómetro",
                                        tint = if (isTopBarTimerActive) {
                                            Color(0xFFEA580C)
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    if (isTopBarTimerActive) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFFEA580C))
                                        )
                                    }
                                }
                            }
                        }

                        // Show synchronization indicator ONLY while actively synchronizing; disappears once synced
                        AnimatedVisibility(
                            visible = isSyncingNow,
                            enter = fadeIn(tween(180)) + scaleIn(tween(180)),
                            exit = fadeOut(tween(220)) + scaleOut(tween(220))
                        ) {
                            IconButton(
                                onClick = { viewModel.forceSyncAndRecoverData() },
                                modifier = Modifier.testTag("top_bar_sync_status_indicator")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (isOnline) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(24.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Icon(
                                        imageVector = syncStatusIcon,
                                        contentDescription = "Estado de sincronización: Sincronizando",
                                        tint = if (!isOnline) {
                                            MaterialTheme.colorScheme.tertiary
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                        modifier = Modifier.size(if (isOnline) 15.dp else 22.dp)
                                    )
                                }
                            }
                        }

                        val isSettingsOpen = currentTab == LedgerTab.SETTINGS
                        val gearRotationDegrees by animateFloatAsState(
                            targetValue = if (isSettingsOpen) 180f else 0f,
                            animationSpec = tween(
                                durationMillis = 420,
                                easing = FastOutSlowInEasing
                            ),
                            label = "settings_gear_rotation"
                        )

                        IconButton(
                            onClick = {
                                if (currentTab == LedgerTab.SETTINGS) {
                                    currentTab = previousTabBeforeSettings
                                        .takeIf { it != LedgerTab.SETTINGS }
                                        ?: LedgerTab.HOME
                                } else {
                                    previousTabBeforeSettings = currentTab
                                    selectedPaymentPlanId = null
                                    isWhatsAppAssistantEnabled =
                                        WhatsAppAssistantStorage.loadConfig(context).autoProcessNotifications
                                    currentTab = LedgerTab.SETTINGS
                                }
                            },
                            modifier = Modifier.testTag("top_bar_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = stringResource(id = R.string.nav_settings),
                                tint = if (isSettingsOpen) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.rotate(gearRotationDegrees)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            // Show Add FAB in Income, Expenses, and Payment Plan (list mode); hide while keyboard is open
            if (!isKeyboardVisible &&
                currentTab != LedgerTab.HOME &&
                currentTab != LedgerTab.SUMMARY &&
                currentTab != LedgerTab.ACCOUNTS &&
                currentTab != LedgerTab.ASSISTANT &&
                currentTab != LedgerTab.SETTINGS &&
                currentTab != LedgerTab.POINTS_OF_SALE &&
                currentTab != LedgerTab.CATEGORIES_PRODUCTS &&
                currentTab != LedgerTab.PRODUCTION &&
                currentTab != LedgerTab.EMPLOYEES &&
                currentTab != LedgerTab.PAYROLL &&
                currentTab != LedgerTab.VEHICLES &&
                currentTab != LedgerTab.AGUINALDOS &&
                currentTab != LedgerTab.VAULT &&
                currentTab != LedgerTab.POS_JOSUE &&
                !isShowingFullScreenPlanDetail &&
                !(currentTab == LedgerTab.PAYMENT_PLAN && isPaymentPlanMultiSelectActive) &&
                !(currentTab == LedgerTab.EXPENSES && isExpenseMultiSelectActive)
            ) {
                val fabLabel = when (currentTab) {
                    LedgerTab.INCOME -> "Ingreso"
                    LedgerTab.EXPENSES -> "Gasto"
                    LedgerTab.PAYMENT_PLAN -> "Plan"
                    else -> ""
                }
                val fabContentDesc = when (currentTab) {
                    LedgerTab.INCOME -> "Agregar Ingreso"
                    LedgerTab.EXPENSES -> "Agregar Gasto"
                    LedgerTab.PAYMENT_PLAN -> "Agregar Plan de Pago"
                    else -> ""
                }
                val fabBaseColor = if (currentTab == LedgerTab.EXPENSES) {
                    OutflowCopper
                } else {
                    MaterialTheme.colorScheme.primary
                }
                ExtendedFloatingActionButton(
                    onClick = {
                        when (currentTab) {
                            LedgerTab.INCOME -> showAddIncomeSheet = true
                            LedgerTab.EXPENSES -> showAddExpenseSheet = true
                            LedgerTab.PAYMENT_PLAN -> showCreatePaymentPlanSheet = true
                            else -> {}
                        }
                    },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = fabContentDesc
                        )
                    },
                    text = {
                        Text(
                            text = fabLabel,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    containerColor = fabBaseColor,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("fab_add_entry")
                )
            }
        },
        bottomBar = {
            val showFavoritesBottomBar = !isKeyboardVisible &&
                currentTab != LedgerTab.HOME &&
                currentTab != LedgerTab.SETTINGS &&
                currentTab != LedgerTab.ASSISTANT &&
                currentTab != LedgerTab.VAULT &&
                currentTab != LedgerTab.POS_JOSUE &&
                !isShowingFullScreenPlanDetail &&
                !(currentTab == LedgerTab.PAYMENT_PLAN && isPaymentPlanMultiSelectActive) &&
                !(currentTab == LedgerTab.EXPENSES && isExpenseMultiSelectActive) &&
                favoriteTabs.isNotEmpty()

            AnimatedVisibility(
                visible = showFavoritesBottomBar,
                enter = slideInVertically(
                    initialOffsetY = { it },
                    animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
                ) + expandVertically(
                    expandFrom = Alignment.Bottom,
                    animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
                ) + fadeIn(animationSpec = tween(durationMillis = 180)),
                exit = slideOutVertically(
                    targetOffsetY = { it },
                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                ) + shrinkVertically(
                    shrinkTowards = Alignment.Bottom,
                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                ) + fadeOut(animationSpec = tween(durationMillis = 150))
            ) {
                val primaryColor = MaterialTheme.colorScheme.primary
                val inactiveTint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
                val maxPagerIndex = (pagerTabs.size - 1).coerceAtLeast(0).toFloat()

                // Real-time continuous page position locked 1:1 to HorizontalPager finger drag & fling
                val livePagePos = if (pagerState.isScrollInProgress || programmaticTargetTab != null) {
                    (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                        .coerceIn(0f, maxPagerIndex)
                } else {
                    val exactIdx = pagerTabs.indexOf(currentTab)
                    if (exactIdx >= 0) exactIdx.toFloat() else pagerState.currentPage.toFloat()
                }

                val slotCount = favoriteTabs.size.coerceAtLeast(1)
                val maxFavIdx = (slotCount - 1).toFloat()
                val clampedIndicatorPos = livePagePos.coerceIn(0f, maxFavIdx)
                val indicatorAlpha = (1f - (livePagePos - maxFavIdx).coerceAtLeast(0f)).coerceIn(0f, 1f)

                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp,
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("favorites_bottom_navigation_bar")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        HorizontalDivider(
                            thickness = 0.8.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        )
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp)
                                .height(66.dp)
                        ) {
                            val slotWidth = maxWidth / slotCount
                            val slotWidthPx = with(LocalDensity.current) { slotWidth.toPx() }

                            // Unified GPU-translated top accent bar tracking swipe in real time
                            Box(
                                modifier = Modifier
                                    .width(slotWidth)
                                    .height(3.dp)
                                    .align(Alignment.TopStart)
                                    .graphicsLayer {
                                        translationX = clampedIndicatorPos * slotWidthPx
                                        alpha = indicatorAlpha
                                    },
                                contentAlignment = Alignment.TopCenter
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(36.dp)
                                        .height(3.dp)
                                        .background(
                                            color = primaryColor,
                                            shape = RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp)
                                        )
                                )
                            }

                            // Unified GPU-translated active pill sliding smoothly behind icons
                            Box(
                                modifier = Modifier
                                    .width(slotWidth)
                                    .fillMaxHeight()
                                    .align(Alignment.TopStart)
                                    .graphicsLayer {
                                        translationX = clampedIndicatorPos * slotWidthPx
                                        alpha = indicatorAlpha
                                    },
                                contentAlignment = Alignment.TopCenter
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(13.dp),
                                    color = primaryColor.copy(alpha = 0.15f),
                                    border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.32f)),
                                    modifier = Modifier
                                        .padding(top = 11.dp)
                                        .size(width = 50.dp, height = 30.dp)
                                ) {}
                            }

                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.Top
                            ) {
                                favoriteTabs.forEachIndexed { index, favTab ->
                                    val shortLabel = getLedgerTabShortLabel(favTab)
                                    val iconVector = getLedgerTabModernIcon(favTab)
                                    val selectionFraction = (1f - abs(livePagePos - index)).coerceIn(0f, 1f)
                                    val contentTint = androidx.compose.ui.graphics.lerp(
                                        inactiveTint,
                                        primaryColor,
                                        selectionFraction
                                    )
                                    val iconScale = lerp(0.95f, 1.08f, selectionFraction)
                                    val isVisuallySelected = selectionFraction > 0.5f

                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                if (currentTab != favTab || selectedPaymentPlanId != null) {
                                                    navigateDirectlyToTab(favTab)
                                                }
                                            }
                                            .padding(top = 11.dp)
                                            .testTag("bottom_nav_fav_${favTab.name.lowercase()}")
                                    ) {
                                        Box(
                                            modifier = Modifier.size(width = 50.dp, height = 30.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = iconVector,
                                                contentDescription = shortLabel,
                                                tint = contentTint,
                                                modifier = Modifier
                                                    .size(21.dp)
                                                    .graphicsLayer {
                                                        scaleX = iconScale
                                                        scaleY = iconScale
                                                    }
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = shortLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isVisuallySelected) FontWeight.ExtraBold else FontWeight.Medium,
                                            color = contentTint,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                when (val state = dashboardState) {
                    is UiState.Error -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.errorContainer
                            ) {
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
                        }
                    }
                    is UiState.Loading, is UiState.Success -> {
                        val currentDashboardData = (state as? UiState.Success)?.data ?: activeData

                        @Composable
                        fun RenderSectionPage(pageTab: LedgerTab) {
                            when (pageTab) {
                                LedgerTab.POINTS_OF_SALE -> {
                                    PointsOfSaleManagementScreen(
                                        pointsOfSale = currentDashboardData.pointsOfSale,
                                        onAddPointOfSale = { name, sellingPrice, isActive, lunchPieces ->
                                            viewModel.addPointOfSale(name, sellingPrice, isActive, lunchPieces)
                                        },
                                        onUpdatePointOfSale = { updatedPos ->
                                            viewModel.updatePointOfSale(updatedPos)
                                        },
                                        onDeletePointOfSale = { posId ->
                                            viewModel.deletePointOfSale(posId)
                                        },
                                        onCloseScreen = {
                                            currentTab = LedgerTab.HOME
                                        },
                                        employees = employees
                                    )
                                }
                                LedgerTab.CATEGORIES_PRODUCTS -> {
                                    CategoriesProductsManagementScreen(
                                        customCategories = currentDashboardData.categories,
                                        investmentProducts = currentDashboardData.investmentProducts,
                                        onAddCategory = { name ->
                                            viewModel.addCategory(name, TransactionType.EXPENSE)
                                        },
                                        onUpdateCategory = { updatedCat, oldName ->
                                            viewModel.updateCategory(updatedCat)
                                            currentDashboardData.investmentProducts
                                                .filter { it.category.trim().equals(oldName.trim(), ignoreCase = true) }
                                                .forEach { prod ->
                                                    viewModel.updateInvestmentProduct(prod.copy(category = updatedCat.name.trim()))
                                                }
                                        },
                                        onDeleteCategory = { cat ->
                                            viewModel.deleteCategory(cat.id)
                                        },
                                        onAddProduct = { name, unit, pricePerUnit, category ->
                                            viewModel.addInvestmentProduct(name, unit, pricePerUnit, category)
                                        },
                                        onUpdateProduct = { updatedProd ->
                                            viewModel.updateInvestmentProduct(updatedProd)
                                        },
                                        onDeleteProduct = { prodId ->
                                            viewModel.deleteInvestmentProduct(prodId)
                                        },
                                        onCloseScreen = {
                                            currentTab = LedgerTab.HOME
                                        }
                                    )
                                }
                                LedgerTab.PRODUCTION -> {
                                    ProductionScreen(
                                        presets = productionPresets,
                                        pointsOfSale = currentDashboardData.pointsOfSale,
                                        onSavePreset = { viewModel.saveProductionPreset(it) },
                                        onDeletePreset = { viewModel.deleteProductionPreset(it) },
                                        onCloseScreen = { currentTab = LedgerTab.HOME },
                                        onLoadProductionAsPendingIncomes = { pointQuantities ->
                                            viewModel.registerProductionAsPendingIncomes(pointQuantities)
                                        }
                                    )
                                }
                                LedgerTab.EMPLOYEES -> {
                                    EmployeesScreen(
                                        employees = employees,
                                        pointsOfSale = currentDashboardData.pointsOfSale,
                                        onSaveEmployee = { viewModel.saveEmployee(it) },
                                        onDeleteEmployee = { viewModel.deleteEmployee(it) },
                                        onNavigateToPayroll = { currentTab = LedgerTab.PAYROLL },
                                        onCloseScreen = { currentTab = LedgerTab.HOME }
                                    )
                                }
                                LedgerTab.PAYROLL -> {
                                    PayrollScreen(
                                        employees = employees,
                                        payrollRecords = payrollRecords,
                                        onSaveEmployee = { viewModel.saveEmployee(it) },
                                        onSavePayrollRecord = { record, logAsExp ->
                                            viewModel.savePayrollRecord(record, logAsExp)
                                        },
                                        onRecordAdvanceExpense = { dateMillis, amount, empName, comment ->
                                            viewModel.saveCustomTransaction(
                                                type = TransactionType.EXPENSE,
                                                dateMillis = dateMillis,
                                                category = "Nómina",
                                                reason = "Adelanto de nómina: $empName",
                                                amount = amount,
                                                details = comment.ifBlank { "Pago parcial / adelanto de nómina" }
                                            )
                                        },
                                        onDeletePayrollRecord = { viewModel.deletePayrollRecord(it) },
                                        onNavigateToEmployees = { currentTab = LedgerTab.EMPLOYEES },
                                        onCloseScreen = { currentTab = LedgerTab.HOME },
                                        dashboardData = currentDashboardData,
                                        onAddPlanContribution = { planUi, amount, dateMillis, note, status ->
                                            viewModel.addCustomContribution(
                                                planUi = planUi,
                                                amount = amount,
                                                dateMillis = dateMillis,
                                                note = note,
                                                status = status
                                            )
                                        },
                                        onRecordPayrollMovement = { targetYear, targetWeek, amount, dateMillis, concept, movementType, employee, status, preferredPlanId, logAsExpense ->
                                            viewModel.recordPayrollMovement(
                                                year = targetYear,
                                                weekOfYear = targetWeek,
                                                amount = amount,
                                                dateMillis = dateMillis,
                                                concept = concept,
                                                movementType = movementType,
                                                employee = employee,
                                                status = status,
                                                preferredPlanId = preferredPlanId,
                                                logAsExpense = logAsExpense
                                            )
                                        },
                                        onTogglePlanContributionStatus = { planUi, contrib ->
                                            viewModel.toggleContributionStatus(
                                                planUi = planUi,
                                                contribution = contrib
                                            )
                                        },
                                        onDeletePlanContribution = { planUi, contrib ->
                                            viewModel.deleteContribution(
                                                planUi = planUi,
                                                contribution = contrib
                                            )
                                        },
                                        onMarkPlanAsPaid = { planUi ->
                                            receiptDialogError = null
                                            closeDetailAfterPaidSave = false
                                            pendingPaidPlanForReceipt = planUi
                                        },
                                        onOpenPaymentPlanDetail = { planId ->
                                            selectedPaymentPlanId = planId
                                            currentTab = LedgerTab.PAYMENT_PLAN
                                        },
                                        onRecordDirectPayrollExpense = { dateMillis, amount, reason, details ->
                                            viewModel.saveCustomTransaction(
                                                type = TransactionType.EXPENSE,
                                                dateMillis = dateMillis,
                                                category = "Nómina",
                                                reason = reason,
                                                amount = amount,
                                                details = details
                                            )
                                        },
                                        onSelectTransaction = { selectedTransactionForEdit = it },
                                        onDeleteTransaction = { transactionPendingDelete = it },
                                        onEnsureWeeklyPayrollPlan = { y, w ->
                                            viewModel.ensureWeeklyPayrollPaymentPlan(y, w)
                                        }
                                    )
                                }
                                LedgerTab.INCOME -> {
                                    IncomeScreen(
                                        data = currentDashboardData,
                                        onOpenAddIncome = { showAddIncomeSheet = true },
                                        onMarkAsPaid = { viewModel.markExpenseAsPaid(it) },
                                        onDeleteTransaction = { transactionPendingDelete = it },
                                        onSelectTransaction = { selectedTransactionForEdit = it },
                                        onOpenProduction = {
                                            selectedPaymentPlanId = null
                                            currentTab = LedgerTab.PRODUCTION
                                        }
                                    )
                                }
                                LedgerTab.EXPENSES -> {
                                    ExpenseScreen(
                                        data = currentDashboardData,
                                        onOpenAddExpense = { showAddExpenseSheet = true },
                                        onOpenQuickExpense = { initialProduct ->
                                            quickExpenseInitialProduct = initialProduct
                                            showQuickExpenseDialog = true
                                        },
                                        onMarkAsPaid = { viewModel.markExpenseAsPaid(it) },
                                        onBatchMarkAsPaid = { ids -> viewModel.markExpensesAsPaidBatch(ids) },
                                        onBatchDeleteTransactions = { txs -> viewModel.deleteTransactionsBatch(txs) },
                                        onDeleteTransaction = { transactionPendingDelete = it },
                                        onSelectTransaction = { selectedTransactionForEdit = it },
                                        onMultiSelectionActiveChange = { isActive ->
                                            isExpenseMultiSelectActive = isActive
                                        }
                                    )
                                }
                                LedgerTab.PAYMENT_PLAN -> {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        PaymentPlanScreen(
                                            data = currentDashboardData,
                                            onOpenCreatePlan = { showCreatePaymentPlanSheet = true },
                                            onSelectPlan = { planUi ->
                                                selectedPaymentPlanId = planUi.plan.id
                                            },
                                            onQuickApplySuggestedContribution = { planUi ->
                                                viewModel.applySuggestedContribution(planUi)
                                            },
                                            onDeliverEnCajaPayments = { planUi ->
                                                viewModel.deliverEnCajaContributions(planUi)
                                            },
                                            onBatchApplyContributions = { entries ->
                                                viewModel.applyBatchContributions(entries)
                                            },
                                            onMarkPlanAsPaid = { planUi ->
                                                receiptDialogError = null
                                                closeDetailAfterPaidSave = false
                                                pendingPaidPlanForReceipt = planUi
                                            },
                                            onToggleNonWorkingDateKey = { dateKey ->
                                                viewModel.togglePaymentNonWorkingDay(dateKey)
                                            },
                                            onClearNonWorkingDateKeys = { keys ->
                                                viewModel.clearPaymentNonWorkingDays(keys)
                                            },
                                            onMultiSelectionActiveChange = { isActive ->
                                                isPaymentPlanMultiSelectActive = isActive
                                            }
                                        )

                                        val activePlanDetail = selectedPaymentPlanId?.let { targetId ->
                                            (currentDashboardData.paymentPlans + currentDashboardData.completedPaymentPlans)
                                                .find { it.plan.id == targetId }
                                        }
                                        if (activePlanDetail != null) {
                                            Surface(
                                                modifier = Modifier.fillMaxSize(),
                                                color = MaterialTheme.colorScheme.background
                                            ) {
                                                PaymentPlanDetailScreen(
                                                    planUi = activePlanDetail,
                                                    availableAccounts = currentDashboardData.cashAccountsSummary.accounts,
                                                    nonWorkingDateKeys = currentDashboardData.nonWorkingDateKeys,
                                                    onBack = { selectedPaymentPlanId = null },
                                                    onApplyRecommendedContribution = { status, accountId, accountName ->
                                                        viewModel.applySuggestedContribution(
                                                            planUi = activePlanDetail,
                                                            status = status,
                                                            accountId = accountId,
                                                            accountName = accountName
                                                        )
                                                    },
                                                    onAddCustomContribution = { amount, dateMillis, note, status, accountId, accountName ->
                                                        viewModel.addCustomContribution(
                                                            planUi = activePlanDetail,
                                                            amount = amount,
                                                            dateMillis = dateMillis,
                                                            note = note,
                                                            status = status,
                                                            accountId = accountId,
                                                            accountName = accountName
                                                        )
                                                    },
                                                    onUpdateContribution = { contrib, newAmount, newDateMillis, newNote, newStatus, newAccountId, newAccountName, newEmployeeId ->
                                                        viewModel.updateContribution(
                                                            planUi = activePlanDetail,
                                                            contribution = contrib,
                                                            newAmount = newAmount,
                                                            newDateMillis = newDateMillis,
                                                            newNote = newNote,
                                                            newStatus = newStatus,
                                                            newAccountId = newAccountId,
                                                            newAccountName = newAccountName,
                                                            newEmployeeId = newEmployeeId
                                                        )
                                                    },
                                                    onToggleContributionStatus = { contrib ->
                                                        viewModel.toggleContributionStatus(
                                                            planUi = activePlanDetail,
                                                            contribution = contrib
                                                        )
                                                    },
                                                    onDeliverEnCajaPayments = {
                                                        viewModel.deliverEnCajaContributions(activePlanDetail)
                                                    },
                                                    onTransferPlanFunds = { fromAccountId, toAccount, amount, note ->
                                                        viewModel.transferPlanFundsBetweenAccounts(
                                                            planUi = activePlanDetail,
                                                            fromAccountId = fromAccountId,
                                                            toAccount = toAccount,
                                                            requestedAmount = amount,
                                                            note = note
                                                        )
                                                    },
                                                    onDeliverPartialFunds = { sourceAccountId, amount, note ->
                                                        viewModel.deliverPartialOrFullEnCajaContributions(
                                                            planUi = activePlanDetail,
                                                            sourceAccountId = sourceAccountId,
                                                            requestedAmount = amount,
                                                            note = note
                                                        )
                                                    },
                                                    onDeleteContribution = { contrib ->
                                                        viewModel.deleteContribution(
                                                            planUi = activePlanDetail,
                                                            contribution = contrib
                                                        )
                                                    },
                                                    onUpdatePlanDetails = { newStartMillis, newDueMillis, newTotalAmount, newMinimumContributionAmount, newFlexibleFrequency, newFlexibleWeekStartDayOfWeek ->
                                                        viewModel.updatePaymentPlanDetails(
                                                            planUi = activePlanDetail,
                                                            newStartDateMillis = newStartMillis,
                                                            newDueDateMillis = newDueMillis,
                                                            newTotalAmount = newTotalAmount,
                                                            newMinimumContributionAmount = newMinimumContributionAmount,
                                                            newFlexibleFrequency = newFlexibleFrequency,
                                                            newFlexibleWeekStartDayOfWeek = newFlexibleWeekStartDayOfWeek
                                                        )
                                                    },
                                                    onDeferInstallment = { subsequentPlans, weeksToDefer, interestPercent, shiftSubsequentPlans ->
                                                        viewModel.deferPaymentPlanInstallment(
                                                            targetPlanUi = activePlanDetail,
                                                            subsequentPlans = subsequentPlans,
                                                            weeksToDefer = weeksToDefer,
                                                            interestPercent = interestPercent,
                                                            shiftSubsequentPlans = shiftSubsequentPlans
                                                        )
                                                    },
                                                    onMarkPlanAsPaid = {
                                                        receiptDialogError = null
                                                        closeDetailAfterPaidSave = true
                                                        pendingPaidPlanForReceipt = activePlanDetail
                                                    },
                                                    onDeletePlan = {
                                                        viewModel.deletePaymentPlan(
                                                            planId = activePlanDetail.plan.id,
                                                            contributionIds = activePlanDetail.contributions.map { it.id }
                                                        )
                                                        selectedPaymentPlanId = null
                                                    },
                                                    onDeleteSeriesPlans = { seriesPlansToDelete ->
                                                        viewModel.deletePaymentPlanSeries(seriesPlansToDelete)
                                                        selectedPaymentPlanId = null
                                                    },
                                                    onRenameSeriesPlans = { seriesPlansToRename, newBaseName ->
                                                        viewModel.renamePaymentPlanSeries(
                                                            plans = seriesPlansToRename,
                                                            newBaseName = newBaseName
                                                        )
                                                    },
                                                    allPlans = currentDashboardData.paymentPlans + currentDashboardData.completedPaymentPlans,
                                                    onSelectInstallmentPlan = { targetPlanUi ->
                                                        selectedPaymentPlanId = targetPlanUi.plan.id
                                                    },
                                                    receipt = paymentPlanReceipts[activePlanDetail.plan.id],
                                                    isLoadingReceipt = activePlanDetail.plan.id in loadingReceiptPlanIds,
                                                    receiptError = receiptErrorByPlanId[activePlanDetail.plan.id],
                                                    isUploadingReceipt = isProcessingReceiptImage && pendingAttachReceiptPlan?.plan?.id == activePlanDetail.plan.id,
                                                    onLoadReceipt = { forceRefresh ->
                                                        viewModel.loadPaymentPlanReceipt(
                                                            planId = activePlanDetail.plan.id,
                                                            forceRefresh = forceRefresh
                                                        )
                                                    },
                                                    onAttachOrReplaceReceipt = {
                                                        pendingPaidPlanForReceipt = null
                                                        pendingAttachReceiptPlan = activePlanDetail
                                                        receiptPickerLauncher.launch(
                                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                        )
                                                    },
                                                    onShareReceipt = { rec ->
                                                        scope.launch {
                                                            val ok = shareReceiptImage(
                                                                context = context,
                                                                planLabel = activePlanDetail.plan.displayLabel.replace(" & [", " ["),
                                                                base64 = rec.imageBase64
                                                            )
                                                            if (!ok) {
                                                                android.widget.Toast.makeText(
                                                                    context,
                                                                    "No se pudo compartir el comprobante.",
                                                                    android.widget.Toast.LENGTH_SHORT
                                                                ).show()
                                                            }
                                                        }
                                                    },
                                                    showTrafficLightChart = showTrafficLightChart,
                                                    employees = employees,
                                                    payrollRecords = payrollRecords,
                                                    onSavePayrollRecord = { record, logAsExp ->
                                                        viewModel.savePayrollRecord(record, logAsExp)
                                                    },
                                                    onRecordPayrollMovement = { targetYear, targetWeek, amount, dateMillis, concept, movementType, employee, status, preferredPlanId, logAsExpense, accountId, accountName ->
                                                        viewModel.recordPayrollMovement(
                                                            year = targetYear,
                                                            weekOfYear = targetWeek,
                                                            amount = amount,
                                                            dateMillis = dateMillis,
                                                            concept = concept,
                                                            movementType = movementType,
                                                            employee = employee,
                                                            status = status,
                                                            preferredPlanId = preferredPlanId,
                                                            logAsExpense = logAsExpense,
                                                            accountId = accountId,
                                                            accountName = accountName
                                                        )
                                                    },
                                                    readyPlansForFolderPicker = currentDashboardData.cashAccountsSummary.readyPlansForLoan,
                                                    onUpdatePlanWalletFolderSlot = { planUi, folderSlot ->
                                                        viewModel.updatePaymentPlanWalletFolderSlot(
                                                            planUi = planUi,
                                                            folderSlot = folderSlot
                                                        )
                                                    },
                                                    onUpdatePlansWalletFolderSlot = { plans, folderSlot, groupLabel ->
                                                        viewModel.updatePaymentPlansWalletFolderSlot(
                                                            plans = plans,
                                                            folderSlot = folderSlot,
                                                            groupLabel = groupLabel
                                                        )
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                                LedgerTab.ACCOUNTS -> {
                                    CashAccountsScreen(
                                        data = currentDashboardData,
                                        onSaveAccount = { accountId, name, accountType, initialBalance, isPreset, sortOrder, isExistingInFirestore ->
                                            viewModel.saveFinancialAccount(
                                                accountId = accountId,
                                                name = name,
                                                accountType = accountType,
                                                initialBalance = initialBalance,
                                                isPreset = isPreset,
                                                sortOrder = sortOrder,
                                                isExistingInFirestore = isExistingInFirestore
                                            )
                                        },
                                        onDeleteAccount = { accountUi ->
                                            viewModel.deleteFinancialAccount(accountUi)
                                        },
                                        onTransferFunds = { fromAccount, toAccount, amount, note ->
                                            viewModel.transferBetweenAccounts(
                                                fromAccount = fromAccount,
                                                toAccount = toAccount,
                                                amount = amount,
                                                note = note
                                            )
                                        },
                                        onDeleteTransfer = { transferId ->
                                            viewModel.deleteAccountTransfer(transferId)
                                        },
                                        onCreateQuickLoan = { planUi, reason, amount ->
                                            viewModel.createQuickLoanFromPlan(
                                                planUi = planUi,
                                                reason = reason,
                                                amount = amount
                                            )
                                        },
                                        onReturnQuickLoan = { loan ->
                                            viewModel.returnQuickLoan(loan)
                                        },
                                        onAddManualMovement = { account, amount, isIncome, concept ->
                                            viewModel.addManualAccountMovement(
                                                account = account,
                                                amount = amount,
                                                isIncome = isIncome,
                                                concept = concept
                                            )
                                        },
                                        onUpdatePlanWalletFolderSlot = { planUi, folderSlot ->
                                            viewModel.updatePaymentPlanWalletFolderSlot(
                                                planUi = planUi,
                                                folderSlot = folderSlot
                                            )
                                        },
                                        onUpdatePlansWalletFolderSlot = { plans, folderSlot, groupLabel ->
                                            viewModel.updatePaymentPlansWalletFolderSlot(
                                                plans = plans,
                                                folderSlot = folderSlot,
                                                groupLabel = groupLabel
                                            )
                                        }
                                    )
                                }
                                LedgerTab.SUMMARY -> {
                                    SummaryScreen(
                                        data = currentDashboardData,
                                        filterState = filterState,
                                        onUpdateDatePreset = { viewModel.updateDatePreset(it) },
                                        onUpdateCustomDateRange = { s, e -> viewModel.updateCustomDateRange(s, e) },
                                        onUpdateTypeFilter = { viewModel.updateTypeFilter(it) },
                                        onToggleCategoryFilter = { viewModel.toggleCategoryFilter(it) },
                                        onUpdateSearchQuery = { viewModel.updateSearchQuery(it) },
                                        onClearFilters = { viewModel.clearFilters() },
                                        onMarkAsPaid = { viewModel.markExpenseAsPaid(it) },
                                        onDeleteTransaction = { transactionPendingDelete = it },
                                        onSelectTransaction = { selectedTransactionForEdit = it },
                                        payrollRecords = payrollRecords,
                                        employees = employees
                                    )
                                }
                                LedgerTab.VEHICLES -> {
                                    VehiclesScreen(
                                        vehicles = vehicles,
                                        data = currentDashboardData,
                                        onSaveVehicle = { vehicle ->
                                            viewModel.saveVehicle(vehicle)
                                        },
                                        onRefreshVehiclePhoto = { vehicle ->
                                            viewModel.refreshVehiclePhoto(vehicle)
                                        },
                                        onDeleteVehicle = { vehicleId ->
                                            viewModel.deleteVehicle(vehicleId)
                                        },
                                        onOpenFuelExpenseForVehicle = { vehicle ->
                                            fuelExpenseInitialVehicle = vehicle
                                            initialVehicleExpenseIsFuel = true
                                            showAddExpenseSheet = true
                                        },
                                        onOpenVehicleExpenseForVehicle = { vehicle ->
                                            fuelExpenseInitialVehicle = vehicle
                                            initialVehicleExpenseIsFuel = false
                                            showAddExpenseSheet = true
                                        },
                                        onOpenPaymentPlanDetail = { planId ->
                                            selectedPaymentPlanId = planId
                                            currentTab = LedgerTab.PAYMENT_PLAN
                                        },
                                        onSelectTransaction = { tx ->
                                            selectedTransactionForEdit = tx
                                        },
                                        onSyncSuautoStatement = {
                                            viewModel.syncSuautoStatementPastInstallments(silent = false)
                                        },
                                        onDetailVisibilityChanged = { visible ->
                                            isVehicleDetailOpen = visible
                                        }
                                    )
                                }
                                LedgerTab.AGUINALDOS -> {
                                    AguinaldosScreen(
                                        employees = employees,
                                        contributions = aguinaldoContributions,
                                        onAddContribution = { emp, year, week, amount, pct, note ->
                                            viewModel.addAguinaldoContribution(
                                                employee = emp,
                                                year = year,
                                                weekOfYear = week,
                                                amount = amount,
                                                percentageApplied = pct,
                                                note = note
                                            )
                                        },
                                        onAddBatchContributions = { empList, year, week, pct ->
                                            viewModel.addBatchAguinaldoContributions(
                                                employeesList = empList,
                                                year = year,
                                                weekOfYear = week,
                                                percentageApplied = pct
                                            )
                                        },
                                        onDeleteContribution = { contribId ->
                                            viewModel.deleteAguinaldoContribution(contribId)
                                        },
                                        onNavigateToEmployees = {
                                            navigateDirectlyToTab(LedgerTab.EMPLOYEES)
                                        }
                                    )
                                }
                                else -> {}
                            }
                        }

                        when (underlyingTab) {
                            LedgerTab.HOME -> {
                                HomeScreen(
                                    data = currentDashboardData,
                                    employees = employees,
                                    productionPresets = productionPresets,
                                    vehicles = vehicles,
                                    aguinaldoWeeklyPercent = aguinaldoWeeklyPercent,
                                    externalFavoriteTabNames = favoriteTabNames,
                                    onExternalToggleFavorite = { toggleFavoriteTab(it) },
                                    onNavigateToTab = { targetTab ->
                                        navigateDirectlyToTab(targetTab)
                                    }
                                )
                            }
                            LedgerTab.ASSISTANT -> {
                                AssistantScreen(
                                    currentUserId = currentUserId,
                                    data = currentDashboardData,
                                    isProcessing = isAssistantProcessing,
                                    onSendMessage = { rawMsg, cfg ->
                                        isWhatsAppAssistantEnabled = cfg.autoProcessNotifications
                                        viewModel.processWhatsAppAssistantMessage(
                                            rawMessage = rawMsg,
                                            config = cfg
                                        )
                                    }
                                )
                            }
                            LedgerTab.VAULT -> {
                                VaultScreen(
                                    userId = currentUserId,
                                    isActiveTab = currentTab == LedgerTab.VAULT,
                                    vaultViewModel = vaultViewModel
                                )
                            }
                            LedgerTab.POS_JOSUE -> {
                                PosJosueScreen(
                                    viewModel = posJosueViewModel,
                                    productionPresets = productionPresets,
                                    pointsOfSale = currentDashboardData.pointsOfSale,
                                    employees = employees,
                                    payrollRecords = payrollRecords,
                                    expenseTransactions = currentDashboardData.expenseTransactions,
                                    incomeTransactions = currentDashboardData.incomeTransactions,
                                    paymentPlans = currentDashboardData.paymentPlans,
                                    completedPaymentPlans = currentDashboardData.completedPaymentPlans,
                                    isDashboardReady = isDashboardReady,
                                    onSyncPosIncomeTransaction = { updatedTx ->
                                        viewModel.syncPosIncomeFromLiveProgress(updatedTx)
                                    },
                                    onUpdatePointOfSale = { updatedPos ->
                                        viewModel.updatePointOfSale(updatedPos)
                                    }
                                )
                            }
                            LedgerTab.SETTINGS -> {}
                            else -> {
                                HorizontalPager(
                                    state = pagerState,
                                    userScrollEnabled = !isShowingFullScreenPlanDetail && !(currentTab == LedgerTab.VEHICLES && isVehicleDetailOpen),
                                    beyondViewportPageCount = 1,
                                    key = { pageIdx -> pagerTabs[pageIdx].name },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("workspace_horizontal_pager")
                                ) { pageIdx ->
                                    val pageTab = pagerTabs[pageIdx]
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {
                                                val pageOffset = (pagerState.currentPage - pageIdx) +
                                                    pagerState.currentPageOffsetFraction
                                                val absOffset = abs(pageOffset).coerceIn(0f, 1f)
                                                val scale = lerp(1f, 0.93f, absOffset)
                                                scaleX = scale
                                                scaleY = scale
                                                alpha = lerp(1f, 0.45f, absOffset)
                                                translationX = pageOffset * size.width * 0.08f
                                                rotationY = (pageOffset * -6f).coerceIn(-6f, 6f)
                                                cameraDistance = 14f * density
                                            }
                                    ) {
                                        RenderSectionPage(pageTab)
                                    }
                                }
                            }
                        }

                        // Settings menu unfolds from top to bottom on open, and retracts from bottom to top on close
                        androidx.compose.animation.AnimatedVisibility(
                            visible = currentTab == LedgerTab.SETTINGS,
                            enter = slideInVertically(
                                initialOffsetY = { fullHeight -> -fullHeight },
                                animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing)
                            ) + expandVertically(
                                expandFrom = Alignment.Top,
                                animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing)
                            ) + fadeIn(
                                animationSpec = tween(durationMillis = 280)
                            ),
                            exit = slideOutVertically(
                                targetOffsetY = { fullHeight -> -fullHeight },
                                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
                            ) + shrinkVertically(
                                shrinkTowards = Alignment.Top,
                                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
                            ) + fadeOut(
                                animationSpec = tween(durationMillis = 220)
                            ),
                            modifier = Modifier
                                .fillMaxSize()
                                .align(Alignment.TopCenter)
                        ) {
                            Surface(
                                modifier = Modifier.fillMaxSize(),
                                color = MaterialTheme.colorScheme.background
                            ) {
                                SettingsScreen(
                                    userDisplayName = userDisplayName,
                                    isWhatsAppAssistantEnabled = isWhatsAppAssistantEnabled,
                                    onToggleWhatsAppAssistant = { enabled ->
                                        isWhatsAppAssistantEnabled = enabled
                                    },
                                    onOpenWhatsAppAssistantPanel = {
                                        selectedPaymentPlanId = null
                                        previousTabBeforeSettings = LedgerTab.ASSISTANT
                                        currentTab = LedgerTab.ASSISTANT
                                    },
                                    onLockAppNow = onLockBiometricSession,
                                    onRequestSignOut = { showSignOutConfirmDialog = true },
                                    onReminderSettingsChanged = {
                                        scope.launch {
                                            PaymentPlanReminderManager.syncAllActivePlanReminders(
                                                context,
                                                currentDashboardData.paymentPlans
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                // Auto-dismiss feedback banner after 3.5 seconds
                androidx.compose.runtime.LaunchedEffect(statusBanner) {
                    if (statusBanner != null) {
                        kotlinx.coroutines.delay(3500)
                        viewModel.dismissBanner()
                    }
                }

                // Transient feedback banner
                androidx.compose.animation.AnimatedVisibility(
                    visible = statusBanner != null,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Snackbar(
                        action = {
                            TextButton(onClick = { viewModel.dismissBanner() }) {
                                Text("Aceptar")
                            }
                        },
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(text = statusBanner.orEmpty())
                    }
                }

                // Global Stopwatch-Timer Pill Overlay, Circular Selector Modal, Financial Calculator & Floating Command Bar
                // Superimposes over the entire application across all sections
                ProductionFireTimerPillOverlay()
                ProductionTimerCircularSelectorModal()
                if (showGlobalFinancialCalculator) {
                    FinancialCalculatorModal(
                        onDismiss = { showGlobalFinancialCalculator = false }
                    )
                }
                QuickCommandFloatingPlaneOverlay()
                GlobalSuccessBurstOverlay()
            }
        }
    }
    }
}

