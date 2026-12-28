package com.example.ui.screens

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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.PosRouteSale
import com.example.ui.components.PosCloseDayConfirmDialog
import com.example.ui.components.PosDayProgressDetailDialog
import com.example.ui.components.PosPaymentCheckoutDialog
import com.example.ui.components.PosSlimAnimatedProgressBar
import com.example.ui.theme.isDarkThemeActive
import com.example.ui.viewmodel.EmployeeDayHistoryGroup
import com.example.ui.viewmodel.EmployeePosUiState
import com.example.ui.viewmodel.EmployeePosViewModel
import com.example.ui.viewmodel.LedgerViewModel.Companion.formatAmount
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Employee-only Point of Sale screen.
 * Registered employees who sign in with Google ONLY see this POS screen + their own sales history.
 * No Admin navigation, no financial accounts/vault, no GPS/location tracking, no bell chime.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmployeePosScreen(
    viewModel: EmployeePosViewModel,
    employeeUid: String,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Vender, 1 = Historial
    var selectedQuantity by rememberSaveable { mutableIntStateOf(1) }
    var showExtendedKeypad by rememberSaveable { mutableStateOf(false) }
    var showDayDetailDialog by rememberSaveable { mutableStateOf(false) }
    var showPaymentCheckoutDialog by rememberSaveable { mutableStateOf(false) }
    var showCloseDayConfirmDialog by rememberSaveable { mutableStateOf(false) }
    var showSignOutConfirm by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(uiState.lastSaleFeedback) {
        if (uiState.lastSaleFeedback != null) {
            delay(2800L)
            viewModel.clearFeedback()
        }
    }

    LaunchedEffect(uiState.isConfirmedLockedToday) {
        if (uiState.isConfirmedLockedToday) {
            showExtendedKeypad = false
            showDayDetailDialog = false
            showPaymentCheckoutDialog = false
            showCloseDayConfirmDialog = false
        }
    }

    if (showExtendedKeypad) {
        PosExtendedQuantityKeypadDialog(
            initialQuantity = selectedQuantity,
            unitPrice = uiState.access.unitPrice,
            onConfirm = { qty ->
                selectedQuantity = qty
                showExtendedKeypad = false
            },
            onDismiss = { showExtendedKeypad = false }
        )
    }

    if (showDayDetailDialog) {
        val unitPrice = uiState.access.unitPrice.coerceAtLeast(0.01)
        PosDayProgressDetailDialog(
            posName = uiState.access.posName.ifBlank { "Punto de Venta" },
            remainingPieces = uiState.remainingPieces,
            totalDailyPieces = uiState.assignedDailyPieces,
            productionAssignedPieces = uiState.assignedDailyPieces,
            productionBreakdownLabel = "",
            manualAdjustmentPieces = 0L,
            soldTodayPieces = uiState.soldTodayPieces,
            soldTodayRevenue = uiState.soldTodayRevenue,
            todaySalesCount = uiState.todaySalesCount,
            unitPrice = unitPrice,
            progressFraction = uiState.progressFraction,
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
            onConfigureLunch = null,
            onOpenInventoryAdjust = null,
            onRequestCloseDay = if (!uiState.isDayClosedToday && (uiState.assignedDailyPieces > 0L || uiState.soldTodayPieces > 0L)) {
                { showCloseDayConfirmDialog = true }
            } else {
                null
            },
            onDismiss = { showDayDetailDialog = false }
        )
    }

    if (showCloseDayConfirmDialog) {
        PosCloseDayConfirmDialog(
            posName = uiState.access.posName.ifBlank { "Punto de Venta" },
            soldTodayPieces = uiState.soldTodayPieces,
            soldTodayRevenue = uiState.soldTodayRevenue,
            lunchPiecesToday = uiState.lunchPiecesToday,
            remainingLeftoverPieces = uiState.remainingPieces,
            isClosing = uiState.isClosingDay,
            onConfirmClose = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.closeDayWithLeftovers {
                    showCloseDayConfirmDialog = false
                }
            },
            onDismiss = { showCloseDayConfirmDialog = false }
        )
    }

    if (showPaymentCheckoutDialog) {
        val unitPrice = uiState.access.unitPrice.coerceAtLeast(0.01)
        PosPaymentCheckoutDialog(
            quantity = selectedQuantity,
            unitPrice = unitPrice,
            totalAmount = selectedQuantity * unitPrice,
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

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            title = {
                Text(
                    text = "¿Cerrar sesión?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Tus ventas quedan guardadas automáticamente. ¿Deseas salir de tu cuenta (${uiState.access.employeeEmail})?",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutConfirm = false
                        onSignOut()
                    }
                ) {
                    Text("Cerrar sesión", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("employee_pos_screen"),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Storefront,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = uiState.access.posName.ifBlank { "Punto de Venta" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = uiState.access.employeeName.ifBlank { uiState.access.employeeEmail },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showSignOutConfirm = true },
                        modifier = Modifier.testTag("employee_pos_sign_out_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                            contentDescription = "Cerrar sesión"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Two clean tabs: "Vender" | "Historial"
                EmployeePosSegmentedBar(
                    selectedTab = selectedTab,
                    todaySalesCount = uiState.todaySalesCount,
                    onSelectTab = { selectedTab = it }
                )

                // Real-time pending payroll banner for this employee (always visible on any tab)
                AnimatedVisibility(
                    visible = uiState.access.hasPendingPayroll,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    PendingPayrollAlertBanner(
                        amount = uiState.access.pendingPayrollAmount,
                        count = uiState.access.pendingPayrollCount,
                        label = uiState.access.pendingPayrollLabel
                    )
                }

                // Feedback / error banner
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

                if (selectedTab == 0) {
                    if (!uiState.isLoading && uiState.assignedDailyPieces <= 0L && !uiState.isConfirmedLockedToday) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            NoProductionTodayCard(
                                posName = uiState.access.posName.ifBlank { "este punto" },
                                onViewHistory = { selectedTab = 1 }
                            )
                        }
                    } else {
                        EmployeeQuickSellContent(
                            uiState = uiState,
                            selectedQuantity = selectedQuantity,
                            onSelectQuantity = { qty ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedQuantity = qty
                            },
                            onOpenExtendedKeypad = {
                                if (!uiState.isConfirmedLockedToday) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showExtendedKeypad = true
                                }
                            },
                            onOpenDayDetail = {
                                if (!uiState.isConfirmedLockedToday) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showDayDetailDialog = true
                                }
                            },
                            onViewHistory = { selectedTab = 1 },
                            onToggleLunch = {
                                if (!uiState.isConfirmedLockedToday) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.toggleTodayLunch()
                                }
                            },
                            onConfirmSale = {
                                if (selectedQuantity > 0 && !uiState.isRecordingSale && !uiState.isConfirmedLockedToday) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showPaymentCheckoutDialog = true
                                }
                            },
                            onRequestCloseDay = {
                                if (!uiState.isConfirmedLockedToday) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showCloseDayConfirmDialog = true
                                }
                            },
                            onReopenDay = {
                                if (!uiState.isConfirmedLockedToday) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.reopenDay()
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    EmployeeSalesHistoryContent(
                        historyByDay = uiState.historyByDay,
                        employeeUid = employeeUid,
                        isConfirmedLockedToday = uiState.isConfirmedLockedToday,
                        onDeleteOwnSale = { sale -> viewModel.deleteOwnSale(sale) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmployeePosSegmentedBar(
    selectedTab: Int,
    todaySalesCount: Int,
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
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val isSell = selectedTab == 0
            Surface(
                onClick = { onSelectTab(0) },
                shape = RoundedCornerShape(12.dp),
                color = if (isSell) MaterialTheme.colorScheme.surface else Color.Transparent,
                shadowElevation = if (isSell) 2.dp else 0.dp,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("employee_pos_tab_sell")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PointOfSale,
                        contentDescription = null,
                        tint = if (isSell) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Vender",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSell) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = if (isSell) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            val isHistory = selectedTab == 1
            Surface(
                onClick = { onSelectTab(1) },
                shape = RoundedCornerShape(12.dp),
                color = if (isHistory) MaterialTheme.colorScheme.surface else Color.Transparent,
                shadowElevation = if (isHistory) 2.dp else 0.dp,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("employee_pos_tab_history")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = if (isHistory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (todaySalesCount > 0) "Historial ($todaySalesCount)" else "Historial",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isHistory) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = if (isHistory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun EmployeeQuickSellContent(
    uiState: EmployeePosUiState,
    selectedQuantity: Int,
    onSelectQuantity: (Int) -> Unit,
    onOpenExtendedKeypad: () -> Unit,
    onOpenDayDetail: () -> Unit,
    onViewHistory: () -> Unit,
    onToggleLunch: () -> Unit,
    onConfirmSale: () -> Unit,
    onRequestCloseDay: () -> Unit,
    onReopenDay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val unitPrice = uiState.access.unitPrice.coerceAtLeast(0.01)
    val totalAmount = selectedQuantity * unitPrice
    val isSoldOutForToday = uiState.assignedDailyPieces > 0L && uiState.remainingPieces == 0L
    val isDayFinishedForToday = isSoldOutForToday || uiState.isDayClosedToday
    val amberAccent = if (isDarkThemeActive) Color(0xFFFCD34D) else Color(0xFFB45309)

    val isLockedByAdmin = uiState.isConfirmedLockedToday

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isLockedByAdmin) {
            EmployeeConfirmedLockedCard(
                posName = uiState.access.posName.ifBlank { "Punto de Venta" },
                assignedPieces = uiState.assignedDailyPieces,
                soldPieces = uiState.soldTodayPieces,
                lunchPieces = uiState.lunchPiecesToday,
                leftoverPieces = if (uiState.isDayClosedToday) uiState.closedLeftoverPiecesToday else uiState.remainingPieces,
                totalRevenue = uiState.soldTodayRevenue,
                onViewHistory = onViewHistory
            )
            Spacer(modifier = Modifier.height(16.dp))
            return@Column
        }

        // Slim animated daily progress bar — tap to open detail card (including Almuerzo & deductions)
        if (!isDayFinishedForToday) {
            PosSlimAnimatedProgressBar(
                progress = uiState.progressFraction,
                remainingPieces = uiState.remainingPieces,
                totalDailyPieces = uiState.assignedDailyPieces,
                soldTodayPieces = uiState.soldTodayPieces,
                onClick = onOpenDayDetail,
                testTagName = "employee_pos_inventory_card"
            )

            if (uiState.isAdminOverrideSyncedToday) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isDarkThemeActive) Color(0xFF1E3A8A).copy(alpha = 0.45f) else Color(0xFFEFF6FF),
                    border = BorderStroke(1.dp, Color(0xFF3B82F6).copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("employee_admin_synced_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = null,
                            tint = if (isDarkThemeActive) Color(0xFF93C5FD) else Color(0xFF1D4ED8),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Cantidades sincronizadas desde el panel de administrador",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDarkThemeActive) Color(0xFFDBEAFE) else Color(0xFF1E3A8A)
                        )
                    }
                }
            }
        }

        if (isDayFinishedForToday) {
            PosSoldOutDaySummaryCard(
                posName = uiState.access.posName.ifBlank { "Punto de Venta" },
                totalDailyPieces = uiState.assignedDailyPieces,
                soldTodayPieces = uiState.soldTodayPieces,
                soldTodayRevenue = uiState.soldTodayRevenue,
                todaySalesCount = uiState.todaySalesCount,
                unitPrice = unitPrice,
                lunchPiecesToday = uiState.lunchPiecesToday,
                manualDiscountToday = uiState.todayManualDiscountTotal,
                discountedSalesCountToday = uiState.todayDiscountedSalesCount,
                isDayClosed = uiState.isDayClosedToday,
                leftoverPiecesToday = if (uiState.isDayClosedToday) uiState.closedLeftoverPiecesToday else 0L,
                isReopeningDay = uiState.isClosingDay,
                onReopenDay = if (uiState.isDayClosedToday) onReopenDay else null,
                isTogglingLunch = uiState.isTogglingLunch,
                onToggleLunch = if (uiState.isLunchActiveToday) onToggleLunch else null,
                primaryActionLabel = "Ver historial de ventas de hoy",
                onPrimaryAction = onViewHistory
            )
        } else {
            // Giant Quantity & Total readout
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("employee_pos_total_card"),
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
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (selectedQuantity == 1) "gordita" else "gorditas",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "$${formatAmount(unitPrice)} c/u",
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
                            color = if (isDarkThemeActive) Color(0xFF34D399) else Color(0xFF047857)
                        )
                    }
                }
            }

            // Fast 1..20 quick keypad + expandable list
            PosQuickNumberPad(
                selectedQuantity = selectedQuantity,
                unitPrice = unitPrice,
                onSelectQuantity = onSelectQuantity,
                onOpenExtendedKeypad = onOpenExtendedKeypad
            )

            // Giant "REALIZAR VENTA" action button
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
                    .testTag("employee_pos_confirm_sale_btn")
            ) {
                if (uiState.isRecordingSale) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Registrando venta...",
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

            // Direct "Cerrar día" button right on the POS sell screen
            OutlinedButton(
                onClick = onRequestCloseDay,
                enabled = !uiState.isClosingDay && !uiState.isRecordingSale,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.2.dp, amberAccent.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 50.dp)
                    .testTag("employee_pos_close_day_btn")
            ) {
                Icon(
                    imageVector = Icons.Rounded.EventAvailable,
                    contentDescription = null,
                    tint = amberAccent,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (uiState.remainingPieces > 0L) {
                        "Cerrar día (${uiState.remainingPieces} sobrantes)"
                    } else {
                        "Cerrar día"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = amberAccent
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun EmployeeConfirmedLockedCard(
    posName: String,
    assignedPieces: Long,
    soldPieces: Long,
    lunchPieces: Long,
    leftoverPieces: Long,
    totalRevenue: Double,
    onViewHistory: () -> Unit
) {
    val isDark = isDarkThemeActive
    val emerald = if (isDark) Color(0xFF34D399) else Color(0xFF047857)
    val badgeBg = if (isDark) Color(0xFF064E3B) else Color(0xFFD1FAE5)
    val surfaceMetric = if (isDark) Color(0xFF0F172A).copy(alpha = 0.7f) else Color(0xFFF0FDF4)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("employee_confirmed_locked_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, emerald.copy(alpha = 0.55f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(contentAlignment = Alignment.BottomEnd) {
                Surface(
                    shape = CircleShape,
                    color = badgeBg,
                    modifier = Modifier.size(72.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = null,
                            tint = emerald,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = emerald,
                    border = BorderStroke(2.dp, MaterialTheme.colorScheme.surface),
                    modifier = Modifier.size(26.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Bloqueado",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "INGRESO CONFIRMADO • ${posName.uppercase(Locale.ROOT)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.9.sp,
                    color = emerald
                )
                Text(
                    text = "Jornada confirmada y bloqueada",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "El administrador confirmó tu corte del día. Ya no es posible registrar ni modificar ventas de hoy.",
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = surfaceMetric,
                border = BorderStroke(1.dp, emerald.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "VENTA TOTAL CONFIRMADA",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = emerald
                    )
                    Text(
                        text = "$${formatAmount(totalRevenue)}",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = emerald
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$assignedPieces",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Entregadas",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$soldPieces",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = emerald
                            )
                            Text(
                                text = "Vendidas",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (lunchPieces > 0L) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "$lunchPieces",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "Almuerzo",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (leftoverPieces > 0L) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "$leftoverPieces",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "Sobraron",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onViewHistory,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("employee_confirmed_view_history_btn")
            ) {
                Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Ver historial de ventas",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun EmployeeSalesHistoryContent(
    historyByDay: List<EmployeeDayHistoryGroup>,
    employeeUid: String,
    isConfirmedLockedToday: Boolean,
    onDeleteOwnSale: (PosRouteSale) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isDarkThemeActive
    val timeFormatter = remember { SimpleDateFormat("hh:mm a", Locale("es", "MX")) }

    if (historyByDay.isEmpty()) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = "Sin ventas registradas aún",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Las ventas que registres en la pestaña Vender aparecerán aquí ordenadas por día.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("employee_pos_history_list"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(
            items = historyByDay,
            key = { "emp_day_${it.dateKey}" }
        ) { dayGroup ->
            var expanded by remember(dayGroup.dateKey) { mutableStateOf(dayGroup.isToday) }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    width = if (dayGroup.isToday) 1.3.dp else 1.dp,
                    color = if (dayGroup.isToday) Color(0xFF10B981).copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                )
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        onClick = { expanded = !expanded },
                        color = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.CalendarToday,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = dayGroup.displayDate,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        if (dayGroup.isToday && isConfirmedLockedToday) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = Color(0xFF10B981).copy(alpha = 0.16f)
                                            ) {
                                                Text(
                                                    text = "Confirmado",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isDark) Color(0xFF6EE7B7) else Color(0xFF047857),
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        } else if (dayGroup.isConsolidatedSummary) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer
                                            ) {
                                                Text(
                                                    text = "Consolidado",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = buildString {
                                            append("${dayGroup.totalPieces} gorditas")
                                            if (!dayGroup.isConsolidatedSummary) {
                                                append(" • ${dayGroup.salesCount} ${if (dayGroup.salesCount == 1) "venta" else "ventas"}")
                                            } else {
                                                append(" • Resumen diario")
                                            }
                                            if (dayGroup.lunchPieces > 0L) {
                                                append(" • Alm: ${dayGroup.lunchPieces} pz")
                                            }
                                            if (dayGroup.isDayClosed && dayGroup.leftoverPieces > 0L) {
                                                append(" • Sobraron: ${dayGroup.leftoverPieces}")
                                            }
                                            if (dayGroup.totalManualDiscount > 0.005) {
                                                append(" • Desc: -$${formatAmount(dayGroup.totalManualDiscount)}")
                                            }
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "$${formatAmount(dayGroup.totalRevenue)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDark) Color(0xFF34D399) else Color(0xFF047857)
                                )
                                Icon(
                                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = expanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            dayGroup.sales.forEach { sale ->
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                                val isLunch = sale.lunchEntry
                                val isDayClosedRow = sale.dayClosedEntry
                                val isConsolidatedRow = sale.dailySummaryEntry
                                val amberTint = if (isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
                                val canDeleteRow = sale.recordedByUid == employeeUid &&
                                    !isConsolidatedRow &&
                                    !(isConfirmedLockedToday && dayGroup.isToday)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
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
                                            color = when {
                                                isConsolidatedRow -> MaterialTheme.colorScheme.secondaryContainer
                                                isLunch || isDayClosedRow -> amberTint.copy(alpha = 0.16f)
                                                else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                            },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                when {
                                                    isConsolidatedRow -> {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Inventory2,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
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
                                                            style = MaterialTheme.typography.labelLarge,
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
                                                    isConsolidatedRow -> "Total del día • ${sale.quantity} ${if (sale.quantity == 1L) "gordita" else "gorditas"} • $${formatAmount(sale.totalAmount)}"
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
                                                text = when {
                                                    isConsolidatedRow -> "Resumen consolidado automáticamente (>7 días)"
                                                    else -> buildString {
                                                        append(if (sale.soldAtMillis > 0L) timeFormatter.format(Date(sale.soldAtMillis)) else "Registrada")
                                                        if (isDayClosedRow) {
                                                            append(" • Jornada cerrada")
                                                        } else if (!isLunch && sale.manualDiscount > 0.005) {
                                                            append(" • Desc. -$${formatAmount(sale.manualDiscount)}")
                                                        }
                                                    }
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (!isConsolidatedRow && !isLunch && !isDayClosedRow && sale.manualDiscount > 0.005) amberTint else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    if (canDeleteRow) {
                                        IconButton(onClick = { onDeleteOwnSale(sale) }) {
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
            }
        }
    }
}
