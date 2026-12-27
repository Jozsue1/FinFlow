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
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Storefront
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.PosRouteSale
import com.example.ui.components.PosPaymentCheckoutDialog
import com.example.ui.theme.LocalFinFlowThemePreset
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
    var showPaymentCheckoutDialog by rememberSaveable { mutableStateOf(false) }
    var showSignOutConfirm by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(uiState.lastSaleFeedback) {
        if (uiState.lastSaleFeedback != null) {
            delay(2800L)
            viewModel.clearFeedback()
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

    if (showPaymentCheckoutDialog) {
        val unitPrice = uiState.access.unitPrice.coerceAtLeast(0.01)
        PosPaymentCheckoutDialog(
            quantity = selectedQuantity,
            unitPrice = unitPrice,
            totalAmount = selectedQuantity * unitPrice,
            isRecordingSale = uiState.isRecordingSale,
            errorMessage = uiState.errorMessage,
            onConfirmPayment = {
                viewModel.recordQuickSale(selectedQuantity) {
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
                    if (!uiState.isLoading && uiState.assignedDailyPieces <= 0L) {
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
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showExtendedKeypad = true
                            },
                            onViewHistory = { selectedTab = 1 },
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
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    EmployeeSalesHistoryContent(
                        historyByDay = uiState.historyByDay,
                        employeeUid = employeeUid,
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
    onViewHistory: () -> Unit,
    onToggleLunch: () -> Unit,
    onConfirmSale: () -> Unit,
    modifier: Modifier = Modifier
) {
    val themePreset = LocalFinFlowThemePreset.current
    val unitPrice = uiState.access.unitPrice.coerceAtLeast(0.01)
    val totalAmount = selectedQuantity * unitPrice
    val isSoldOutForToday = uiState.assignedDailyPieces > 0L && uiState.remainingPieces == 0L

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Daily progress hero card — hidden automatically when the finished summary banner is active
        if (!isSoldOutForToday) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("employee_pos_inventory_card"),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(themePreset.incomeHeroGradient))
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "AVANCE DEL DÍA",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (uiState.assignedDailyPieces > 0L) "${uiState.remainingPieces}" else "${uiState.soldTodayPieces}",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Text(
                                    text = if (uiState.assignedDailyPieces > 0L) {
                                        "restantes de ${uiState.assignedDailyPieces}"
                                    } else {
                                        "vendidas hoy"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White.copy(alpha = 0.86f),
                                    modifier = Modifier.padding(bottom = 4.dp)
                                )
                            }
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "VENTA DE HOY",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White.copy(alpha = 0.75f)
                            )
                            Text(
                                text = "$${formatAmount(uiState.soldTodayRevenue)}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFA7F3D0)
                            )
                        }
                    }

                    if (uiState.assignedDailyPieces > 0L) {
                        LinearProgressIndicator(
                            progress = { uiState.progressFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = Color(0xFF34D399),
                            trackColor = Color.White.copy(alpha = 0.22f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = buildString {
                                append("Vendidas: ${uiState.soldTodayPieces} pz (${uiState.todaySalesCount} ${if (uiState.todaySalesCount == 1) "venta" else "ventas"})")
                                if (uiState.lunchPiecesToday > 0L) {
                                    append(" • Alm: ${uiState.lunchPiecesToday}")
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        Text(
                            text = "$${formatAmount(unitPrice)} c/u",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }

        if (isSoldOutForToday) {
            PosSoldOutDaySummaryCard(
                posName = uiState.access.posName.ifBlank { "Punto de Venta" },
                totalDailyPieces = uiState.assignedDailyPieces,
                soldTodayPieces = uiState.soldTodayPieces,
                soldTodayRevenue = uiState.soldTodayRevenue,
                todaySalesCount = uiState.todaySalesCount,
                unitPrice = unitPrice,
                lunchPiecesToday = uiState.lunchPiecesToday,
                isTogglingLunch = uiState.isTogglingLunch,
                onToggleLunch = if (uiState.isLunchActiveToday) onToggleLunch else null,
                primaryActionLabel = "Ver historial de ventas de hoy",
                onPrimaryAction = onViewHistory
            )
        } else {
            // Almuerzo quick toggle card (deducts configured POS lunch pieces from the daily count & cash due)
            PosLunchToggleCard(
                configuredLunchPieces = uiState.configuredLunchPieces,
                lunchPiecesToday = uiState.lunchPiecesToday,
                isLunchActive = uiState.isLunchActiveToday,
                isToggling = uiState.isTogglingLunch,
                unitPrice = unitPrice,
                onToggleLunch = onToggleLunch
            )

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
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun EmployeeSalesHistoryContent(
    historyByDay: List<EmployeeDayHistoryGroup>,
    employeeUid: String,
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
                                    Text(
                                        text = dayGroup.displayDate,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = buildString {
                                            append("${dayGroup.totalPieces} gorditas • ${dayGroup.salesCount} ${if (dayGroup.salesCount == 1) "venta" else "ventas"}")
                                            if (dayGroup.lunchPieces > 0L) {
                                                append(" • Alm: ${dayGroup.lunchPieces} pz")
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
                                val amberTint = if (isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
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
                                            color = if (isLunch) amberTint.copy(alpha = 0.16f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                if (isLunch) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Restaurant,
                                                        contentDescription = null,
                                                        tint = amberTint,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                } else {
                                                    Text(
                                                        text = "${sale.quantity}",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }
                                        }
                                        Column {
                                            Text(
                                                text = if (isLunch) {
                                                    "Almuerzo • ${sale.quantity} ${if (sale.quantity == 1L) "gordita" else "gorditas"} • Descontado"
                                                } else {
                                                    "${sale.quantity} ${if (sale.quantity == 1L) "gordita" else "gorditas"} • $${formatAmount(sale.totalAmount)}"
                                                },
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isLunch) amberTint else MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = if (sale.soldAtMillis > 0L) timeFormatter.format(Date(sale.soldAtMillis)) else "Registrada",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    if (sale.recordedByUid == employeeUid) {
                                        IconButton(onClick = { onDeleteOwnSale(sale) }) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = if (isLunch) "Quitar almuerzo" else "Eliminar venta",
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
