package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.DailyRouteHistoryEntry
import com.example.data.model.EmployeeRecord
import com.example.data.model.LedgerTransaction
import com.example.data.model.PayrollRecord
import com.example.data.model.PointOfSale
import com.example.data.model.PosRouteSale
import com.example.data.model.ProductionPreset
import com.example.data.model.RouteHotspot
import com.example.data.model.SundayConsignmentCalculator
import com.example.location.PosRouteOptimizer
import com.example.ui.components.DailyRouteDetailDialog
import com.example.ui.components.DailyRouteHistoryCard
import com.example.ui.components.PosCloseDayConfirmDialog
import com.example.ui.components.PosDayProgressDetailDialog
import com.example.ui.components.PosMonitorTabContent
import com.example.ui.components.PosPaymentCheckoutDialog
import com.example.ui.components.PosSlimAnimatedProgressBar
import com.example.ui.components.PosSundayConsignmentCard
import com.example.ui.components.StreetRouteMapView
import com.example.ui.components.toStreetMapPins
import com.example.ui.theme.LocalFinFlowThemePreset
import com.example.ui.theme.isDarkThemeActive
import com.example.ui.viewmodel.LedgerViewModel.Companion.formatAmount
import com.example.ui.viewmodel.PaymentPlanUiModel
import com.example.ui.viewmodel.PosJosueUiState
import com.example.ui.viewmodel.PosJosueViewModel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PosJosueScreen(
    viewModel: PosJosueViewModel,
    productionPresets: List<ProductionPreset>,
    pointsOfSale: List<PointOfSale>,
    employees: List<EmployeeRecord>,
    payrollRecords: List<PayrollRecord> = emptyList(),
    expenseTransactions: List<LedgerTransaction> = emptyList(),
    incomeTransactions: List<LedgerTransaction> = emptyList(),
    paymentPlans: List<PaymentPlanUiModel> = emptyList(),
    completedPaymentPlans: List<PaymentPlanUiModel> = emptyList(),
    isDashboardReady: Boolean = true,
    onSyncPosIncomeTransaction: ((LedgerTransaction) -> Unit)? = null,
    onUpdatePointOfSale: ((PointOfSale) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(
        productionPresets,
        pointsOfSale,
        employees,
        payrollRecords,
        expenseTransactions,
        incomeTransactions,
        paymentPlans,
        completedPaymentPlans,
        isDashboardReady
    ) {
        viewModel.syncProductionCatalogAndEmployees(
            productionPresets = productionPresets,
            pointsOfSale = pointsOfSale,
            employees = employees,
            payrollRecords = payrollRecords,
            expenseTransactions = expenseTransactions,
            incomeTransactions = incomeTransactions,
            paymentPlans = paymentPlans,
            completedPaymentPlans = completedPaymentPlans,
            isDashboardReady = isDashboardReady,
            onSyncPosIncomeTransaction = onSyncPosIncomeTransaction
        )
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        viewModel.onLocationPermissionResult(granted)
    }

    // Automatically activate continuous foreground GPS whenever POS Josué is open (no manual GPS toggle button)
    var hasAutoPromptedLocation by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(uiState.hasLocationPermission) {
        if (uiState.hasLocationPermission) {
            viewModel.startAutoGpsTracking()
        } else if (!hasAutoPromptedLocation) {
            hasAutoPromptedLocation = true
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    DisposableEffect(Unit) {
        viewModel.startAutoGpsTracking()
        onDispose {
            viewModel.stopAutoGpsTracking()
        }
    }

    // Auto-clear success feedback after 3.2s
    LaunchedEffect(uiState.lastSaleFeedback) {
        if (uiState.lastSaleFeedback != null) {
            delay(3200L)
            viewModel.clearFeedback()
        }
    }

    // Auto-clear live remote sale alert banner after 4.5s
    LaunchedEffect(uiState.liveRemoteSaleBanner) {
        if (uiState.liveRemoteSaleBanner != null) {
            delay(4500L)
            viewModel.clearLiveRemoteSaleBanner()
        }
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Vender, 1 = Ruta, 2 = Monitor
    var selectedQuantity by rememberSaveable { mutableIntStateOf(1) }
    var showExtendedKeypad by rememberSaveable { mutableStateOf(false) }
    var showInventoryAdjustDialog by rememberSaveable { mutableStateOf(false) }
    var showLunchConfigDialog by rememberSaveable { mutableStateOf(false) }
    var showDayDetailDialog by rememberSaveable { mutableStateOf(false) }
    var showPaymentCheckoutDialog by rememberSaveable { mutableStateOf(false) }
    var showCloseDayConfirmDialog by rememberSaveable { mutableStateOf(false) }
    var selectedHistoryDateKey by rememberSaveable { mutableStateOf<String?>(null) }

    val josuePointOfSale = remember(pointsOfSale) {
        pointsOfSale.firstOrNull { pos ->
            val norm = java.text.Normalizer.normalize(pos.name.trim().lowercase(Locale.ROOT), java.text.Normalizer.Form.NFD)
                .replace(Regex("\\p{Mn}+"), "")
            norm == "josue" || norm.contains("josue")
        }
    }

    val activeDayDetail = remember(selectedHistoryDateKey, uiState.dailyHistory) {
        selectedHistoryDateKey?.let { key -> uiState.dailyHistory.firstOrNull { it.dateKey == key } }
    }

    if (showExtendedKeypad) {
        PosExtendedQuantityKeypadDialog(
            initialQuantity = selectedQuantity,
            unitPrice = uiState.unitPrice,
            onConfirm = { qty ->
                selectedQuantity = qty
                showExtendedKeypad = false
            },
            onDismiss = { showExtendedKeypad = false }
        )
    }

    if (showDayDetailDialog) {
        PosDayProgressDetailDialog(
            posName = uiState.posDisplayName,
            remainingPieces = uiState.remainingInventory,
            totalDailyPieces = uiState.totalDailyInventory,
            productionAssignedPieces = uiState.productionAssignedPieces,
            productionBreakdownLabel = uiState.productionBreakdownLabel,
            manualAdjustmentPieces = uiState.manualAdjustmentPieces,
            soldTodayPieces = uiState.soldTodayPieces,
            soldTodayRevenue = uiState.soldTodayRevenue,
            todaySalesCount = uiState.todaySalesCount,
            unitPrice = uiState.unitPrice,
            progressFraction = uiState.inventorySoldProgress,
            todayManualDiscountTotal = uiState.todayManualDiscountTotal,
            todayDiscountedSalesCount = uiState.todayDiscountedSalesCount,
            todaySales = uiState.todaySales,
            configuredLunchPieces = uiState.configuredLunchPieces,
            lunchPiecesToday = uiState.lunchPiecesToday,
            isLunchActive = uiState.isLunchActiveToday,
            isTogglingLunch = uiState.isTogglingLunch,
            onToggleLunch = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                viewModel.toggleTodayLunch()
            },
            onConfigureLunch = if (josuePointOfSale != null && onUpdatePointOfSale != null) {
                { showLunchConfigDialog = true }
            } else {
                null
            },
            onOpenInventoryAdjust = { showInventoryAdjustDialog = true },
            onRequestCloseDay = if (!uiState.isDayClosedToday && (uiState.totalDailyInventory > 0L || uiState.soldTodayPieces > 0L)) {
                { showCloseDayConfirmDialog = true }
            } else {
                null
            },
            showSundayConsignment = SundayConsignmentCalculator.isSundayDateKey(uiState.todayDateKey),
            onDismiss = { showDayDetailDialog = false }
        )
    }

    if (showCloseDayConfirmDialog) {
        PosCloseDayConfirmDialog(
            posName = uiState.posDisplayName,
            soldTodayPieces = uiState.soldTodayPieces,
            soldTodayRevenue = uiState.soldTodayRevenue,
            lunchPiecesToday = uiState.lunchPiecesToday,
            remainingLeftoverPieces = uiState.remainingInventory,
            isClosing = uiState.isClosingDay,
            manualDiscountToday = uiState.todayManualDiscountTotal,
            showSundayConsignment = SundayConsignmentCalculator.isSundayDateKey(uiState.todayDateKey),
            onConfirmClose = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.closeDayWithLeftovers {
                    showCloseDayConfirmDialog = false
                }
            },
            onDismiss = { showCloseDayConfirmDialog = false }
        )
    }

    if (showInventoryAdjustDialog) {
        InventoryAdjustmentDialog(
            productionAssigned = uiState.productionAssignedPieces,
            productionBreakdownLabel = uiState.productionBreakdownLabel,
            manualAdjustment = uiState.manualAdjustmentPieces,
            soldToday = uiState.soldTodayPieces,
            onAdjustDelta = { delta -> viewModel.setManualInventoryAdjustment(delta) },
            onSetExactTotal = { exact -> viewModel.setExactDailyInventory(exact) },
            onReset = { viewModel.resetManualInventoryAdjustment() },
            onDismiss = { showInventoryAdjustDialog = false }
        )
    }

    if (showLunchConfigDialog && josuePointOfSale != null && onUpdatePointOfSale != null) {
        PosLunchConfigDialog(
            posName = josuePointOfSale.name,
            initialLunchPieces = josuePointOfSale.lunchPieces,
            unitPrice = uiState.unitPrice,
            onConfirm = { newPieces ->
                onUpdatePointOfSale(josuePointOfSale.copy(lunchPieces = newPieces.coerceIn(0L, 50L)))
                showLunchConfigDialog = false
            },
            onDismiss = { showLunchConfigDialog = false }
        )
    }

    if (showPaymentCheckoutDialog) {
        PosPaymentCheckoutDialog(
            quantity = selectedQuantity,
            unitPrice = uiState.unitPrice,
            totalAmount = selectedQuantity * uiState.unitPrice,
            isRecordingSale = uiState.isRecordingSale,
            errorMessage = uiState.errorMessage,
            onConfirmPayment = { manualDiscount ->
                viewModel.recordQuickSale(selectedQuantity, manualDiscount) {
                    selectedQuantity = 1
                    showPaymentCheckoutDialog = false
                }
            },
            onDismiss = { showPaymentCheckoutDialog = false }
        )
    }

    if (activeDayDetail != null) {
        DailyRouteDetailDialog(
            entry = activeDayDetail,
            onOpenDayRouteInMaps = { entry ->
                val uri = PosRouteOptimizer.buildGoogleMapsDayRouteUri(entry.chronologicalGpsSales)
                if (uri != null) {
                    openExternalMapsUri(context, uri)
                }
            },
            onDeleteSale = { sale -> viewModel.deleteSale(sale.id) },
            onDismiss = { selectedHistoryDateKey = null }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("pos_josue_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 3 Segmented Mode Tabs: "Vender" | "Ruta" | "Monitor"
            PosModeSegmentedBar(
                selectedTab = selectedTab,
                routeStopsCount = uiState.optimizedRoute.orderedStops.size,
                monitorSoldCount = uiState.monitorTotalSoldPiecesToday,
                onSelectTab = { selectedTab = it }
            )

            // Pending payroll banner if Josué has a pending payroll in his name
            AnimatedVisibility(
                visible = uiState.hasPendingPayroll,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                PendingPayrollAlertBanner(
                    amount = uiState.pendingPayrollAmount,
                    count = uiState.pendingPayrollCount,
                    label = uiState.pendingPayrollLabel
                )
            }

            // Subtle live banner when another Point of Sale records a sale
            AnimatedVisibility(
                visible = uiState.liveRemoteSaleBanner != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    onClick = {
                        selectedTab = 2
                        viewModel.clearLiveRemoteSaleBanner()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isDarkThemeActive) Color(0xFF1E3A8A) else Color(0xFFDBEAFE),
                    border = BorderStroke(1.dp, Color(0xFF3B82F6).copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = if (isDarkThemeActive) Color(0xFF93C5FD) else Color(0xFF1D4ED8),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = uiState.liveRemoteSaleBanner.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkThemeActive) Color(0xFFDBEAFE) else Color(0xFF1E3A8A),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Instant feedback banner for own sale / error
            AnimatedVisibility(
                visible = uiState.lastSaleFeedback != null || uiState.errorMessage != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                val isErr = uiState.errorMessage != null
                val msg = uiState.errorMessage ?: uiState.lastSaleFeedback.orEmpty()
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isErr) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        if (isDarkThemeActive) Color(0xFF064E3B) else Color(0xFFDCFCE7)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isErr) MaterialTheme.colorScheme.error.copy(alpha = 0.5f) else Color(0xFF10B981).copy(alpha = 0.55f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isErr) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = if (isErr) MaterialTheme.colorScheme.error else Color(0xFF10B981),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isErr) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                if (isDarkThemeActive) Color(0xFFA7F3D0) else Color(0xFF065F46)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            when (selectedTab) {
                0 -> PosQuickSellTabContent(
                    uiState = uiState,
                    selectedQuantity = selectedQuantity,
                    onSelectQuantity = { qty ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedQuantity = qty
                    },
                    onOpenExtendedKeypad = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showExtendedKeypad = true
                    },
                    onOpenDayDetail = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showDayDetailDialog = true
                    },
                    onOpenInventoryAdjust = { showInventoryAdjustDialog = true },
                    onOpenRouteTab = { selectedTab = 1 },
                    onToggleLunch = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.toggleTodayLunch()
                    },
                    onConfirmSale = {
                        if (selectedQuantity > 0 && !uiState.isRecordingSale) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showPaymentCheckoutDialog = true
                        }
                    },
                    onRequestCloseDay = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showCloseDayConfirmDialog = true
                    },
                    onReopenDay = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.reopenDay()
                    },
                    modifier = Modifier.weight(1f)
                )

                1 -> PosRouteOptimizationTabContent(
                    uiState = uiState,
                    onLaunchFullMapsRoute = {
                        val uri = PosRouteOptimizer.buildGoogleMapsRouteUri(
                            orderedStops = uiState.optimizedRoute.orderedStops,
                            currentLocation = uiState.currentLocation
                        )
                        if (uri != null) {
                            openExternalMapsUri(context, uri)
                        }
                    },
                    onLaunchSingleStopMaps = { stop ->
                        val uri = Uri.parse(
                            String.format(
                                Locale.US,
                                "https://www.google.com/maps/dir/?api=1&destination=%.6f,%.6f&travelmode=driving",
                                stop.latitude,
                                stop.longitude
                            )
                        )
                        openExternalMapsUri(context, uri)
                    },
                    onSelectHistoryDay = { entry ->
                        selectedHistoryDateKey = entry.dateKey
                    },
                    onDeleteSale = { sale -> viewModel.deleteSale(sale.id) },
                    modifier = Modifier.weight(1f)
                )

                else -> PosMonitorTabContent(
                    monitorPoints = uiState.monitorPoints,
                    totalSoldPiecesToday = uiState.monitorTotalSoldPiecesToday,
                    totalRevenueToday = uiState.monitorTotalRevenueToday,
                    onDeleteRemoteSale = { sale -> viewModel.deleteSale(sale.id) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

private fun openExternalMapsUri(context: android.content.Context, uri: Uri) {
    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching {
        context.startActivity(intent)
    }.onFailure {
        Toast.makeText(context, "No se encontró una app de mapas instalada.", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun PosModeSegmentedBar(
    selectedTab: Int,
    routeStopsCount: Int,
    monitorSoldCount: Long,
    onSelectTab: (Int) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = if (isDarkThemeActive) Color(0xFF1E293B) else Color(0xFFE2E8F0).copy(alpha = 0.75f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            PosSegmentTabButton(
                label = "Vender",
                icon = Icons.Rounded.PointOfSale,
                selected = selectedTab == 0,
                onClick = { onSelectTab(0) },
                testTagName = "pos_tab_sell",
                modifier = Modifier.weight(1f)
            )
            PosSegmentTabButton(
                label = if (routeStopsCount > 0) "Ruta ($routeStopsCount)" else "Ruta",
                icon = Icons.Rounded.Route,
                selected = selectedTab == 1,
                onClick = { onSelectTab(1) },
                testTagName = "pos_tab_route",
                modifier = Modifier.weight(1f)
            )
            PosSegmentTabButton(
                label = if (monitorSoldCount > 0L) "Monitor ($monitorSoldCount)" else "Monitor",
                icon = Icons.Rounded.Insights,
                selected = selectedTab == 2,
                onClick = { onSelectTab(2) },
                testTagName = "pos_tab_monitor",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PosSegmentTabButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTagName: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
        shadowElevation = if (selected) 2.dp else 0.dp,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .testTag(testTagName)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PosQuickSellTabContent(
    uiState: PosJosueUiState,
    selectedQuantity: Int,
    onSelectQuantity: (Int) -> Unit,
    onOpenExtendedKeypad: () -> Unit,
    onOpenDayDetail: () -> Unit,
    onOpenInventoryAdjust: () -> Unit,
    onOpenRouteTab: () -> Unit,
    onToggleLunch: () -> Unit,
    onConfirmSale: () -> Unit,
    onRequestCloseDay: () -> Unit,
    onReopenDay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalAmount = selectedQuantity * uiState.unitPrice
    val isSoldOutForToday = uiState.totalDailyInventory > 0L && uiState.remainingInventory == 0L
    val isDayFinishedForToday = isSoldOutForToday || uiState.isDayClosedToday
    val amberAccent = if (isDarkThemeActive) Color(0xFFFCD34D) else Color(0xFFB45309)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Slim Animated Progress Bar — tap to open full detail card (including Almuerzo & deductions)
        if (!isDayFinishedForToday) {
            PosSlimAnimatedProgressBar(
                progress = uiState.inventorySoldProgress,
                remainingPieces = uiState.remainingInventory,
                totalDailyPieces = uiState.totalDailyInventory,
                soldTodayPieces = uiState.soldTodayPieces,
                onClick = onOpenDayDetail,
                testTagName = "pos_josue_inventory_card"
            )
        }

        // Notice when no POS income has been registered today for Josué
        if (uiState.totalDailyInventory <= 0L && !uiState.isDayClosedToday) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (isDarkThemeActive) Color(0xFF1E293B) else Color(0xFFF1F5F9),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pos_josue_no_production_notice")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EventBusy,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Hoy no hay ingreso de punto de venta registrado para ${uiState.posDisplayName}.",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onOpenInventoryAdjust,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Ajustar", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (isDayFinishedForToday) {
            PosSoldOutDaySummaryCard(
                posName = uiState.posDisplayName,
                totalDailyPieces = uiState.totalDailyInventory,
                soldTodayPieces = uiState.soldTodayPieces,
                soldTodayRevenue = uiState.soldTodayRevenue,
                todaySalesCount = uiState.todaySalesCount,
                unitPrice = uiState.unitPrice,
                lunchPiecesToday = uiState.lunchPiecesToday,
                manualDiscountToday = uiState.todayManualDiscountTotal,
                discountedSalesCountToday = uiState.todayDiscountedSalesCount,
                isDayClosed = uiState.isDayClosedToday,
                leftoverPiecesToday = if (uiState.isDayClosedToday) uiState.closedLeftoverPiecesToday else 0L,
                isReopeningDay = uiState.isClosingDay,
                onReopenDay = if (uiState.isDayClosedToday) onReopenDay else null,
                isTogglingLunch = uiState.isTogglingLunch,
                onToggleLunch = if (uiState.isLunchActiveToday) onToggleLunch else null,
                primaryActionLabel = "Ver ruta y ventas de hoy",
                onPrimaryAction = onOpenRouteTab,
                secondaryActionLabel = if (uiState.isDayClosedToday) null else "Agregar más piezas",
                onSecondaryAction = if (uiState.isDayClosedToday) null else onOpenInventoryAdjust,
                showSundayConsignment = SundayConsignmentCalculator.isSundayDateKey(uiState.todayDateKey)
            )
        } else {
            // 2. Giant High-Contrast Total & Quantity Readout
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pos_total_display_card"),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "CANTIDAD",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "$selectedQuantity",
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("pos_selected_qty_text")
                            )
                            Text(
                                text = if (selectedQuantity == 1) "gordita" else "gorditas",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "$${formatAmount(uiState.unitPrice)} c/u",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "TOTAL A COBRAR",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "$${formatAmount(totalAmount)}",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = 40.sp,
                                letterSpacing = (-1).sp
                            ),
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkThemeActive) Color(0xFF34D399) else Color(0xFF047857),
                            modifier = Modifier.testTag("pos_total_amount_text")
                        )
                    }
                }
            }

            // 3. Ultra-Fast 1..20 Quick Quantity Keypad + expandable list
            PosQuickNumberPad(
                selectedQuantity = selectedQuantity,
                unitPrice = uiState.unitPrice,
                onSelectQuantity = onSelectQuantity,
                onOpenExtendedKeypad = onOpenExtendedKeypad
            )

            // 4. Primary Giant "Realizar Venta" Action Button
            Button(
                onClick = onConfirmSale,
                enabled = selectedQuantity > 0 && !uiState.isRecordingSale,
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF10B981),
                    contentColor = Color.White
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 5.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp)
                    .testTag("pos_confirm_sale_button")
            ) {
                if (uiState.isRecordingSale) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Guardando venta...",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.ShoppingBag,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "REALIZAR VENTA • $${formatAmount(totalAmount)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.5.sp
                    )
                }
            }

            // 5. Direct "Cerrar día" action button right on the POS screen
            if (uiState.totalDailyInventory > 0L || uiState.soldTodayPieces > 0L) {
                OutlinedButton(
                    onClick = onRequestCloseDay,
                    enabled = !uiState.isClosingDay && !uiState.isRecordingSale,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.2.dp, amberAccent.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 50.dp)
                        .testTag("pos_josue_close_day_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EventAvailable,
                        contentDescription = null,
                        tint = amberAccent,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (uiState.remainingInventory > 0L) {
                            "Cerrar día (${uiState.remainingInventory} sobrantes)"
                        } else {
                            "Cerrar día"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = amberAccent
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
fun PosSoldOutDaySummaryCard(
    posName: String,
    totalDailyPieces: Long,
    soldTodayPieces: Long,
    soldTodayRevenue: Double,
    todaySalesCount: Int,
    unitPrice: Double,
    lunchPiecesToday: Long = 0L,
    manualDiscountToday: Double = 0.0,
    discountedSalesCountToday: Int = 0,
    isDayClosed: Boolean = false,
    leftoverPiecesToday: Long = 0L,
    isReopeningDay: Boolean = false,
    onReopenDay: (() -> Unit)? = null,
    isTogglingLunch: Boolean = false,
    onToggleLunch: (() -> Unit)? = null,
    primaryActionLabel: String? = null,
    onPrimaryAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    showSundayConsignment: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isDark = isDarkThemeActive
    val closedWithLeftovers = isDayClosed && leftoverPiecesToday > 0L
    val accentGreen = if (isDark) Color(0xFF34D399) else Color(0xFF059669)
    val amberText = if (isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
    val amberBg = if (isDark) Color(0xFF451A03) else Color(0xFFFFFBEB)
    val amberBorder = if (isDark) Color(0xFFF59E0B).copy(alpha = 0.55f) else Color(0xFFD97706).copy(alpha = 0.45f)
    val heroAccent = if (closedWithLeftovers) amberText else accentGreen
    val badgeContainer = if (closedWithLeftovers) {
        if (isDark) Color(0xFF451A03) else Color(0xFFFEF3C7)
    } else {
        if (isDark) Color(0xFF064E3B) else Color(0xFFD1FAE5)
    }
    val metricSurface = if (isDark) Color(0xFF0F172A).copy(alpha = 0.65f) else Color(0xFFF0FDF4)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("pos_sold_out_summary_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, heroAccent.copy(alpha = 0.55f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = badgeContainer,
                modifier = Modifier.size(72.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (closedWithLeftovers) Icons.Rounded.EventAvailable else Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = heroAccent,
                        modifier = Modifier.size(38.dp)
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (isDayClosed) {
                        "DÍA CERRADO • ${posName.uppercase(Locale.ROOT)}"
                    } else {
                        "RESUMEN DEL DÍA • ${posName.uppercase(Locale.ROOT)}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.9.sp,
                    color = heroAccent
                )
                Text(
                    text = if (closedWithLeftovers) {
                        "Día cerrado con $leftoverPiecesToday ${if (leftoverPiecesToday == 1L) "gordita sobrante" else "gorditas sobrantes"}"
                    } else {
                        "¡Genial! Terminaste todas las gorditas"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Tienes una venta de",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "$${formatAmount(soldTodayRevenue)}",
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontSize = 44.sp,
                        letterSpacing = (-1).sp
                    ),
                    fontWeight = FontWeight.ExtraBold,
                    color = accentGreen,
                    modifier = Modifier.testTag("pos_sold_out_total_revenue")
                )
            }

            if (showSundayConsignment && soldTodayPieces > 0L) {
                PosSundayConsignmentCard(
                    soldPieces = soldTodayPieces,
                    leftoverPieces = leftoverPiecesToday,
                    manualDiscountAmount = manualDiscountToday,
                    actualSaleRevenue = soldTodayRevenue
                )
            }

            if (closedWithLeftovers) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = amberBg,
                    border = BorderStroke(1.dp, amberBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pos_closed_leftover_badge")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Inventory2,
                            contentDescription = null,
                            tint = amberText,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Sobraron $leftoverPiecesToday ${if (leftoverPiecesToday == 1L) "gordita" else "gorditas"} hoy • Guardado en cierre del día",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = amberText,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (lunchPiecesToday > 0L) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = amberBg,
                    border = BorderStroke(1.dp, amberBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pos_sold_out_lunch_badge")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Restaurant,
                            contentDescription = null,
                            tint = amberText,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Almuerzo descontado: $lunchPiecesToday ${if (lunchPiecesToday == 1L) "gordita" else "gorditas"} (-$${formatAmount(lunchPiecesToday * unitPrice)})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = amberText,
                            modifier = Modifier.weight(1f)
                        )
                        if (onToggleLunch != null) {
                            TextButton(
                                onClick = onToggleLunch,
                                enabled = !isTogglingLunch,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("pos_sold_out_undo_lunch_btn")
                            ) {
                                Text(
                                    text = if (isTogglingLunch) "..." else "Quitar",
                                    fontWeight = FontWeight.ExtraBold,
                                    color = amberText
                                )
                            }
                        }
                    }
                }
            }

            if (manualDiscountToday > 0.005) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = amberBg,
                    border = BorderStroke(1.dp, amberBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pos_sold_out_deductions_badge")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalOffer,
                            contentDescription = null,
                            tint = amberText,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Deducciones manuales: -$${formatAmount(manualDiscountToday)} ($discountedSalesCountToday ${if (discountedSalesCountToday == 1) "venta" else "ventas"})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = amberText,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = metricSurface,
                border = BorderStroke(1.dp, accentGreen.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (lunchPiecesToday > 0L || closedWithLeftovers) "$soldTodayPieces" else "$soldTodayPieces / $totalDailyPieces",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (lunchPiecesToday > 0L || closedWithLeftovers) "Vendidas" else "Gorditas",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (closedWithLeftovers) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$leftoverPiecesToday",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = amberText
                            )
                            Text(
                                text = "Sobraron",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (lunchPiecesToday > 0L) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$lunchPiecesToday",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = amberText
                            )
                            Text(
                                text = "Almuerzo",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$todaySalesCount",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (todaySalesCount == 1) "Venta" else "Ventas",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (!closedWithLeftovers) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$${formatAmount(unitPrice)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Precio c/u",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (primaryActionLabel != null && onPrimaryAction != null) {
                FilledTonalButton(
                    onClick = onPrimaryAction,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("pos_sold_out_primary_action_btn")
                ) {
                    Text(
                        text = primaryActionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (isDayClosed && onReopenDay != null) {
                OutlinedButton(
                    onClick = onReopenDay,
                    enabled = !isReopeningDay,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("pos_reopen_day_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LockOpen,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isReopeningDay) "Reabriendo..." else "Reabrir día",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (secondaryActionLabel != null && onSecondaryAction != null) {
                TextButton(
                    onClick = onSecondaryAction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("pos_sold_out_secondary_action_btn")
                ) {
                    Text(
                        text = secondaryActionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
fun PosLunchToggleCard(
    configuredLunchPieces: Long,
    lunchPiecesToday: Long,
    isLunchActive: Boolean,
    isToggling: Boolean,
    unitPrice: Double,
    onToggleLunch: () -> Unit,
    onConfigureLunch: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isDark = isDarkThemeActive
    val effectivePieces = if (isLunchActive && lunchPiecesToday > 0L) lunchPiecesToday else configuredLunchPieces
    val discountAmount = effectivePieces * unitPrice
    val canToggle = configuredLunchPieces > 0L || isLunchActive

    val activeBg = if (isDark) Color(0xFF451A03) else Color(0xFFFFFBEB)
    val activeBorder = if (isDark) Color(0xFFF59E0B).copy(alpha = 0.65f) else Color(0xFFD97706).copy(alpha = 0.55f)
    val activeAccent = if (isDark) Color(0xFFFCD34D) else Color(0xFFB45309)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("pos_lunch_toggle_card"),
        shape = RoundedCornerShape(18.dp),
        color = if (isLunchActive) activeBg else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isLunchActive) 1.3.dp else 1.dp,
            color = if (isLunchActive) activeBorder else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        ),
        shadowElevation = if (isLunchActive) 2.dp else 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isLunchActive) {
                    activeAccent.copy(alpha = if (isDark) 0.22f else 0.16f)
                } else {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                },
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Restaurant,
                        contentDescription = null,
                        tint = if (isLunchActive) activeAccent else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Almuerzo",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isLunchActive) activeAccent else MaterialTheme.colorScheme.onSurface
                    )
                    if (isLunchActive) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = activeAccent.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = "-$effectivePieces pz",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = activeAccent,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = when {
                        isLunchActive -> "Descontado de la cuenta (-$${formatAmount(discountAmount)})"
                        configuredLunchPieces > 0L -> "Descuenta $configuredLunchPieces ${if (configuredLunchPieces == 1L) "gordita" else "gorditas"} (-$${formatAmount(discountAmount)})"
                        onConfigureLunch != null -> "Sin piezas configuradas • Toca Configurar"
                        else -> "Sin almuerzo configurado para este punto"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isLunchActive) activeAccent.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isToggling) {
                Box(
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        strokeWidth = 2.5.dp,
                        color = activeAccent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            } else if (!canToggle && onConfigureLunch != null) {
                TextButton(
                    onClick = onConfigureLunch,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("pos_lunch_configure_btn")
                ) {
                    Text(
                        text = "Configurar",
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (onConfigureLunch != null && !isLunchActive) {
                        IconButton(
                            onClick = onConfigureLunch,
                            modifier = Modifier.testTag("pos_lunch_edit_config_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Cambiar piezas de almuerzo",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    Switch(
                        checked = isLunchActive,
                        onCheckedChange = { if (canToggle) onToggleLunch() },
                        enabled = canToggle,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = Color(0xFFD97706)
                        ),
                        modifier = Modifier.testTag("pos_lunch_switch")
                    )
                }
            }
        }
    }
}

@Composable
private fun PosLunchConfigDialog(
    posName: String,
    initialLunchPieces: Long,
    unitPrice: Double,
    onConfirm: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var textValue by remember(initialLunchPieces) {
        mutableStateOf(if (initialLunchPieces > 0L) initialLunchPieces.toString() else "")
    }
    val parsed = textValue.toLongOrNull()?.coerceIn(0L, 50L) ?: 0L
    val presets = listOf(0L, 1L, 2L, 3L, 4L)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Almuerzo • $posName",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Define cuántas gorditas se descontarán de la cuenta cuando actives Almuerzo en este punto de venta.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.forEach { preset ->
                        FilterChip(
                            selected = parsed == preset,
                            onClick = { textValue = if (preset == 0L) "" else preset.toString() },
                            label = {
                                Text(
                                    text = if (preset == 0L) "0" else "${preset} pz",
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = textValue,
                    onValueChange = { input ->
                        val digits = input.filter { it.isDigit() }.take(2)
                        textValue = digits
                    },
                    label = { Text("Piezas de almuerzo") },
                    placeholder = { Text("0") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    supportingText = {
                        Text(
                            text = if (parsed > 0L) {
                                "Al activar se descontarán $parsed ${if (parsed == 1L) "gordita" else "gorditas"} (-$${formatAmount(parsed * unitPrice)})"
                            } else {
                                "0 piezas desactiva el descuento de almuerzo"
                            }
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pos_lunch_config_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(parsed) },
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("pos_lunch_config_save_btn")
            ) {
                Text("Guardar", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun PendingPayrollAlertBanner(
    amount: Double,
    count: Long,
    label: String,
    modifier: Modifier = Modifier
) {
    val isDark = isDarkThemeActive
    val containerColor = if (isDark) Color(0xFF451A03) else Color(0xFFFEF3C7)
    val borderColor = if (isDark) Color(0xFFF59E0B).copy(alpha = 0.65f) else Color(0xFFD97706).copy(alpha = 0.55f)
    val titleColor = if (isDark) Color(0xFFFDE68A) else Color(0xFF92400E)
    val subtitleColor = if (isDark) Color(0xFFFCD34D).copy(alpha = 0.9f) else Color(0xFFB45309)
    val badgeBg = if (isDark) Color(0xFFD97706).copy(alpha = 0.28f) else Color(0xFFF59E0B).copy(alpha = 0.22f)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(1.2.dp, borderColor),
        shadowElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("pending_payroll_alert_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = badgeBg,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Payments,
                        contentDescription = null,
                        tint = if (isDark) Color(0xFFFBBF24) else Color(0xFFB45309),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = if (count > 1L) "Tienes $count nóminas pendientes" else "Nómina pendiente a tu nombre",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (label.isNotBlank()) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = subtitleColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (amount > 0.0) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isDark) Color(0xFFF59E0B) else Color(0xFFB45309)
                ) {
                    Text(
                        text = "$${formatAmount(amount)}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDark) Color(0xFF1C1917) else Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun NoProductionTodayCard(
    posName: String,
    onViewHistory: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isDark = isDarkThemeActive
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("employee_no_production_notice"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = if (isDark) Color(0xFF1E293B) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                modifier = Modifier.size(72.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.EventBusy,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }

            Text(
                text = "Hoy no hay piezas registradas para $posName",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = "Por ahora no hay gorditas asignadas en ingresos para este punto de venta hoy. En cuanto se registre el ingreso del día, el punto de venta se activará automáticamente.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (onViewHistory != null) {
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onViewHistory,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("no_production_view_history_btn")
                ) {
                    Text(
                        text = "Ver historial de ventas",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun PosQuickNumberPad(
    selectedQuantity: Int,
    unitPrice: Double,
    onSelectQuantity: (Int) -> Unit,
    onOpenExtendedKeypad: () -> Unit
) {
    var isExtraListExpanded by rememberSaveable { mutableStateOf(false) }
    val extraQuantities = remember { (21..100).toList() }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Expanded 1..20 quick keypad in a crisp 4x5 grid (every tile >= 48.dp height)
        val rows = remember {
            listOf(
                listOf(1, 2, 3, 4, 5),
                listOf(6, 7, 8, 9, 10),
                listOf(11, 12, 13, 14, 15),
                listOf(16, 17, 18, 19, 20)
            )
        }
        rows.forEach { rowDigits ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowDigits.forEach { digit ->
                    val isSelected = selectedQuantity == digit
                    Surface(
                        onClick = {
                            isExtraListExpanded = false
                            onSelectQuantity(digit)
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            }
                        ),
                        shadowElevation = if (isSelected) 4.dp else 1.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("pos_keypad_btn_$digit")
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = digit.toString(),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }
                }
            }
        }

        // Expandable list toggle for quantities > 20
        FilledTonalButton(
            onClick = { isExtraListExpanded = !isExtraListExpanded },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("pos_more_than_20_button")
        ) {
            Icon(
                imageVector = if (isExtraListExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (selectedQuantity > 20) {
                    "Cantidad: $selectedQuantity (Cambiar en lista)"
                } else {
                    "Más de 20 (Desplegar lista)"
                },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        AnimatedVisibility(
            visible = isExtraListExpanded,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "SELECCIONA CANTIDAD (21 A 100)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.6.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "$${formatAmount(unitPrice)} c/u",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(230.dp)
                            .testTag("pos_extra_quantity_list"),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        items(
                            items = extraQuantities,
                            key = { "extra_qty_$it" }
                        ) { qty ->
                            val isSelected = selectedQuantity == qty
                            Surface(
                                onClick = {
                                    onSelectQuantity(qty)
                                    isExtraListExpanded = false
                                },
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                } else {
                                    Color.Transparent
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("pos_extra_qty_row_$qty")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = "$qty",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (isSelected) {
                                                        MaterialTheme.colorScheme.onPrimary
                                                    } else {
                                                        MaterialTheme.colorScheme.primary
                                                    }
                                                )
                                            }
                                        }
                                        Text(
                                            text = "$qty gorditas",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }

                                    Text(
                                        text = "$${formatAmount(qty * unitPrice)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDarkThemeActive) Color(0xFF34D399) else Color(0xFF047857)
                                    )
                                }
                            }
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f),
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    TextButton(
                        onClick = {
                            isExtraListExpanded = false
                            onOpenExtendedKeypad()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("pos_custom_qty_manual_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "¿Más de 100? Escribir cantidad manual",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PosRouteOptimizationTabContent(
    uiState: PosJosueUiState,
    onLaunchFullMapsRoute: () -> Unit,
    onLaunchSingleStopMaps: (RouteHotspot) -> Unit,
    onSelectHistoryDay: (DailyRouteHistoryEntry) -> Unit,
    onDeleteSale: (PosRouteSale) -> Unit,
    modifier: Modifier = Modifier
) {
    val route = uiState.optimizedRoute
    val timeFormatter = remember { SimpleDateFormat("hh:mm a", Locale("es", "MX")) }
    val optimalPins = remember(route.orderedStops) { route.orderedStops.toStreetMapPins() }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("pos_route_optimization_list"),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Real Street Map + Optimal Route Hero
        item(key = "route_hero_card") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "RUTA ÓPTIMA INTELIGENTE",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (route.orderedStops.isNotEmpty()) {
                                "${route.orderedStops.size} zonas clave • ${PosRouteOptimizer.formatDistance(route.totalRouteDistanceMeters)}"
                            } else {
                                "Mapa en vivo de tus ventas"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        if (route.totalGeotaggedSales > 0) {
                            Text(
                                text = "Basada en ${route.totalGeotaggedSales} ventas (${route.totalGeotaggedGorditas} gorditas)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (optimalPins.isNotEmpty() || uiState.currentLocation != null) {
                        StreetRouteMapView(
                            stops = optimalPins,
                            currentLocation = uiState.currentLocation,
                            routeColor = Color(0xFF2563EB),
                            titleBadge = if (optimalPins.isNotEmpty()) {
                                "Ruta óptima • ${optimalPins.size} paradas"
                            } else {
                                "Tu ubicación actual"
                            },
                            allowExpand = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                        )
                    }

                    if (route.orderedStops.isNotEmpty()) {
                        Button(
                            onClick = onLaunchFullMapsRoute,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF2563EB),
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("open_optimal_route_maps_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Directions,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Abrir ruta óptima en Google Maps",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Registra tus ventas en la pestaña Vender: guardaremos automáticamente cada ubicación para trazar la mejor ruta por donde vendes más gorditas.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
            }
        }

        // 2. Saved Days History (Today + Past Days with tap-to-view day route on real street map)
        if (uiState.dailyHistory.isNotEmpty()) {
            item(key = "history_days_header") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "HISTORIAL DE DÍAS GUARDADOS (${uiState.dailyHistory.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Toca un día para ver en el mapa la ruta exacta que seguiste para lograr esa venta",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(
                items = uiState.dailyHistory,
                key = { "history_day_${it.dateKey}" }
            ) { dayEntry ->
                DailyRouteHistoryCard(
                    entry = dayEntry,
                    onSelectDay = onSelectHistoryDay
                )
            }
        }

        // 3. Ordered Recommended Stops
        if (route.orderedStops.isNotEmpty()) {
            item(key = "stops_header") {
                Text(
                    text = "PARADAS SUGERIDAS (ORDEN ÓPTIMO)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            items(
                items = route.orderedStops,
                key = { it.id }
            ) { stop ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (stop.rank == 1) Color(0xFF059669) else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${stop.rank}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "${stop.zoneLabel} • ${stop.totalGorditasSold} gorditas",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "${stop.salesCount} ${if (stop.salesCount == 1) "venta" else "ventas"} • $${formatAmount(stop.totalRevenue)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = buildString {
                                        append(stop.peakHourWindow)
                                        stop.distanceFromCurrentMeters?.let { dist ->
                                            append(" • a ${PosRouteOptimizer.formatDistance(dist)}")
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        IconButton(onClick = { onLaunchSingleStopMaps(stop) }) {
                            Icon(
                                imageVector = Icons.Rounded.Navigation,
                                contentDescription = "Ir a ${stop.zoneLabel}",
                                tint = Color(0xFF2563EB)
                            )
                        }
                    }
                }
            }
        }

        // 4. Today's Individual Sales Quick Log
        if (uiState.todaySales.isNotEmpty()) {
            item(key = "today_sales_header") {
                Text(
                    text = "VENTAS DE HOY (${uiState.todaySalesCount})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            items(
                items = uiState.todaySales,
                key = { "sale_${it.id}" }
            ) { sale ->
                val isLunch = sale.lunchEntry
                val isDayClosedRow = sale.dayClosedEntry
                val amberTint = if (isDarkThemeActive) Color(0xFFFCD34D) else Color(0xFFB45309)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (isLunch || isDayClosedRow) amberTint.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (isLunch || isDayClosedRow) amberTint.copy(alpha = 0.16f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    when {
                                        isDayClosedRow -> {
                                            Icon(
                                                imageVector = Icons.Rounded.EventAvailable,
                                                contentDescription = null,
                                                tint = amberTint,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        isLunch -> {
                                            Icon(
                                                imageVector = Icons.Rounded.Restaurant,
                                                contentDescription = null,
                                                tint = amberTint,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        else -> {
                                            Text(
                                                text = "${sale.quantity}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                            Column {
                                Text(
                                    text = when {
                                        isDayClosedRow -> if (sale.quantity > 0L) {
                                            "Cierre del día • Sobraron ${sale.quantity} ${if (sale.quantity == 1L) "gordita" else "gorditas"}"
                                        } else {
                                            "Cierre del día • Sin sobrantes"
                                        }
                                        isLunch -> "Almuerzo • ${sale.quantity} ${if (sale.quantity == 1L) "gordita" else "gorditas"} • Descontado"
                                        else -> "${sale.quantity} ${if (sale.quantity == 1L) "gordita" else "gorditas"} • $${formatAmount(sale.totalAmount)}"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isLunch || isDayClosedRow) amberTint else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = buildString {
                                        append(if (sale.soldAtMillis > 0L) timeFormatter.format(Date(sale.soldAtMillis)) else "Hoy")
                                        when {
                                            isDayClosedRow -> append(" • Jornada cerrada")
                                            isLunch -> append(" • Descontado de la cuenta")
                                            else -> {
                                                if (sale.manualDiscount > 0.005) {
                                                    append(" • Desc. -$${formatAmount(sale.manualDiscount)}")
                                                }
                                                if (sale.hasGpsFix) append(" • GPS guardado")
                                            }
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (!isLunch && !isDayClosedRow && sale.manualDiscount > 0.005) amberTint else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        IconButton(onClick = { onDeleteSale(sale) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = when {
                                    isDayClosedRow -> "Reabrir día"
                                    isLunch -> "Quitar almuerzo"
                                    else -> "Eliminar venta"
                                },
                                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PosExtendedQuantityKeypadDialog(
    initialQuantity: Int,
    unitPrice: Double,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var inputText by rememberSaveable {
        mutableStateOf(if (initialQuantity > 9) initialQuantity.toString() else "")
    }
    val parsedQty = inputText.toIntOrNull()?.coerceIn(0, 500) ?: 0
    val previewTotal = parsedQty * unitPrice

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "Cantidad personalizada",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Ingresa más de 9 gorditas rápidamente",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (inputText.isBlank()) "0" else inputText,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("extended_keypad_value")
                        )
                        Text(
                            text = "$${formatAmount(previewTotal)}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkThemeActive) Color(0xFF34D399) else Color(0xFF047857)
                        )
                    }
                }

                // Quick preset chips for common large orders
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(10, 12, 15, 20, 30).forEach { preset ->
                        Surface(
                            onClick = { inputText = preset.toString() },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "$preset",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }

                // Full 0-9 keypad + Clear + Backspace
                val numRows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("C", "0", "DEL")
                )
                numRows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        row.forEach { key ->
                            Surface(
                                onClick = {
                                    when (key) {
                                        "C" -> inputText = ""
                                        "DEL" -> if (inputText.isNotEmpty()) inputText = inputText.dropLast(1)
                                        else -> {
                                            val candidate = (inputText + key).trimStart('0')
                                            if (candidate.length <= 3) {
                                                inputText = candidate
                                            }
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("ext_key_$key")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (key == "DEL") {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                            contentDescription = "Borrar dígito",
                                            modifier = Modifier.size(20.dp)
                                        )
                                    } else {
                                        Text(
                                            text = key,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(parsedQty.coerceAtLeast(1)) },
                enabled = parsedQty > 0,
                modifier = Modifier.testTag("extended_keypad_confirm_btn")
            ) {
                Text("Usar $parsedQty", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun InventoryAdjustmentDialog(
    productionAssigned: Long,
    productionBreakdownLabel: String,
    manualAdjustment: Long,
    soldToday: Long,
    onAdjustDelta: (Long) -> Unit,
    onSetExactTotal: (Long) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val totalToday = (productionAssigned + manualAdjustment).coerceAtLeast(0L)
    val remaining = (totalToday - soldToday).coerceAtLeast(0L)
    var exactText by rememberSaveable(totalToday) { mutableStateOf(totalToday.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Ajustar inventario de hoy",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = buildString {
                        append("Registradas en ingresos para Josué hoy: $productionAssigned gorditas")
                        if (productionBreakdownLabel.isNotBlank()) {
                            append(" ($productionBreakdownLabel)")
                        }
                        append(".")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Total disponible hoy: $totalToday",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Vendidas: $soldToday • Restantes: $remaining",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Direct exact total override
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = exactText,
                        onValueChange = { exactText = it.filter(Char::isDigit).take(4) },
                        label = { Text("Fijar total exacto") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            exactText.toLongOrNull()?.let { onSetExactTotal(it) }
                        },
                        enabled = exactText.toLongOrNull() != null,
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text("Aplicar", fontWeight = FontWeight.Bold)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onAdjustDelta(-10L) },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                    ) { Text("-10") }
                    OutlinedButton(
                        onClick = { onAdjustDelta(-1L) },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Restar 1", modifier = Modifier.size(16.dp))
                    }
                    OutlinedButton(
                        onClick = { onAdjustDelta(1L) },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Sumar 1", modifier = Modifier.size(16.dp))
                    }
                    OutlinedButton(
                        onClick = { onAdjustDelta(10L) },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                    ) { Text("+10") }
                }

                if (manualAdjustment != 0L) {
                    TextButton(
                        onClick = onReset,
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Restaurar valor de Ingresos ($productionAssigned)")
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Listo", fontWeight = FontWeight.Bold)
            }
        }
    )
}
