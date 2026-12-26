package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.GpsOff
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Remove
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.GpsCoordinateFix
import com.example.data.model.OptimizedRoutePlan
import com.example.data.model.PointOfSale
import com.example.data.model.PosRouteSale
import com.example.data.model.ProductionPreset
import com.example.data.model.RouteHotspot
import com.example.location.PosRouteOptimizer
import com.example.ui.theme.LocalFinFlowThemePreset
import com.example.ui.theme.isDarkThemeActive
import com.example.ui.viewmodel.LedgerViewModel.Companion.formatAmount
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
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(productionPresets, pointsOfSale) {
        viewModel.syncProductionAndCatalog(
            productionPresets = productionPresets,
            pointsOfSale = pointsOfSale
        )
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        viewModel.onLocationPermissionResult(granted)
        if (!granted) {
            Toast.makeText(
                context,
                "Activa la ubicación para guardar puntos de venta y calcular la ruta óptima.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // Automatically request location permission once when opening POS Josué if not yet granted
    var hasAutoPromptedLocation by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(uiState.hasLocationPermission) {
        if (!uiState.hasLocationPermission && !hasAutoPromptedLocation) {
            hasAutoPromptedLocation = true
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    // Auto-clear success feedback after 3.2 seconds
    LaunchedEffect(uiState.lastSaleFeedback) {
        if (uiState.lastSaleFeedback != null) {
            delay(3200L)
            viewModel.clearFeedback()
        }
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Vender, 1 = Ruta Óptima
    var selectedQuantity by rememberSaveable { mutableIntStateOf(1) }
    var showExtendedKeypad by rememberSaveable { mutableStateOf(false) }
    var showInventoryAdjustDialog by rememberSaveable { mutableStateOf(false) }

    if (showExtendedKeypad) {
        ExtendedQuantityKeypadDialog(
            initialQuantity = selectedQuantity,
            unitPrice = uiState.unitPrice,
            onConfirm = { qty ->
                selectedQuantity = qty
                showExtendedKeypad = false
            },
            onDismiss = { showExtendedKeypad = false }
        )
    }

    if (showInventoryAdjustDialog) {
        InventoryAdjustmentDialog(
            productionAssigned = uiState.productionAssignedPieces,
            manualAdjustment = uiState.manualAdjustmentPieces,
            soldToday = uiState.soldTodayPieces,
            onAdjustDelta = { delta -> viewModel.setManualInventoryAdjustment(delta) },
            onReset = { viewModel.resetManualInventoryAdjustment() },
            onDismiss = { showInventoryAdjustDialog = false }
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
            // Segmented Mode Tabs: "Vender" | "Ruta Óptima"
            PosModeSegmentedBar(
                selectedTab = selectedTab,
                routeStopsCount = uiState.optimizedRoute.orderedStops.size,
                onSelectTab = { selectedTab = it }
            )

            // Instant feedback banner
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
                            imageVector = if (isErr) Icons.Rounded.GpsOff else Icons.Rounded.CheckCircle,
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
                PosQuickSellTabContent(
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
                    onOpenInventoryAdjust = { showInventoryAdjustDialog = true },
                    onRequestLocationPermission = {
                        locationPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    },
                    onRefreshGps = { viewModel.refreshGpsLocation() },
                    onConfirmSale = {
                        if (selectedQuantity > 0 && !uiState.isRecordingSale) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.recordQuickSale(selectedQuantity) {
                                selectedQuantity = 1
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            } else {
                PosRouteOptimizationTabContent(
                    uiState = uiState,
                    onRefreshGps = {
                        if (uiState.hasLocationPermission) {
                            viewModel.refreshGpsLocation()
                        } else {
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    },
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
                    onDeleteSale = { sale -> viewModel.deleteSale(sale.id) },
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
                    .testTag("pos_tab_sell")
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

            val isRoute = selectedTab == 1
            Surface(
                onClick = { onSelectTab(1) },
                shape = RoundedCornerShape(12.dp),
                color = if (isRoute) MaterialTheme.colorScheme.surface else Color.Transparent,
                shadowElevation = if (isRoute) 2.dp else 0.dp,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("pos_tab_route")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Route,
                        contentDescription = null,
                        tint = if (isRoute) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (routeStopsCount > 0) "Ruta ($routeStopsCount)" else "Ruta Óptima",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isRoute) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = if (isRoute) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun PosQuickSellTabContent(
    uiState: PosJosueUiState,
    selectedQuantity: Int,
    onSelectQuantity: (Int) -> Unit,
    onOpenExtendedKeypad: () -> Unit,
    onOpenInventoryAdjust: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onRefreshGps: () -> Unit,
    onConfirmSale: () -> Unit,
    modifier: Modifier = Modifier
) {
    val themePreset = LocalFinFlowThemePreset.current
    val totalAmount = selectedQuantity * uiState.unitPrice

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Compact Daily Inventory & GPS Card linked to Josué's Producción
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("pos_josue_inventory_card"),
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "PUNTO DE VENTA • ${uiState.posDisplayName.uppercase(Locale.ROOT)}",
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
                                text = "${uiState.remainingInventory}",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                modifier = Modifier.testTag("pos_remaining_inventory_text")
                            )
                            Text(
                                text = "disponibles de ${uiState.totalDailyInventory}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // GPS live badge / button
                        Surface(
                            onClick = {
                                if (uiState.hasLocationPermission) onRefreshGps() else onRequestLocationPermission()
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (uiState.currentLocation != null) {
                                Color(0xFF10B981).copy(alpha = 0.28f)
                            } else {
                                Color(0xFFF59E0B).copy(alpha = 0.28f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (uiState.currentLocation != null) Color(0xFF6EE7B7) else Color(0xFFFDE68A)
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("pos_gps_status_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = if (uiState.currentLocation != null) Icons.Rounded.GpsFixed else Icons.Rounded.GpsOff,
                                    contentDescription = "Estado GPS",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = when {
                                        !uiState.hasLocationPermission -> "Activar GPS"
                                        uiState.isLocatingGps -> "GPS..."
                                        uiState.currentLocation != null -> "GPS OK"
                                        else -> "Sin señal"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                        }

                        // Adjust daily stock button
                        IconButton(
                            onClick = onOpenInventoryAdjust,
                            modifier = Modifier.testTag("pos_adjust_inventory_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Ajustar inventario del día",
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }

                LinearProgressIndicator(
                    progress = { uiState.inventorySoldProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = Color(0xFF34D399),
                    trackColor = Color.White.copy(alpha = 0.20f)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Producción: ${uiState.productionAssignedPieces}" +
                            if (uiState.manualAdjustmentPieces != 0L) {
                                val sign = if (uiState.manualAdjustmentPieces > 0) "+" else ""
                                " ($sign${uiState.manualAdjustmentPieces})"
                            } else {
                                ""
                            },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.80f)
                    )
                    Text(
                        text = "Vendidas: ${uiState.soldTodayPieces} • $${formatAmount(uiState.soldTodayRevenue)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFA7F3D0)
                    )
                }
            }
        }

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

        // 3. Ultra-Fast 1..9 Quick Quantity Keypad
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val rows = listOf(listOf(1, 2, 3), listOf(4, 5, 6), listOf(7, 8, 9))
            rows.forEach { rowDigits ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowDigits.forEach { digit ->
                        val isSelected = selectedQuantity == digit
                        Surface(
                            onClick = { onSelectQuantity(digit) },
                            shape = RoundedCornerShape(18.dp),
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
                                .height(62.dp)
                                .testTag("pos_keypad_btn_$digit")
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = digit.toString(),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                Text(
                                    text = "$${formatAmount(digit * uiState.unitPrice)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Bottom utility row: "+ Más de 9 (Teclado)"
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = onOpenExtendedKeypad,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("pos_more_than_9_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (selectedQuantity > 9) {
                            "Cantidad: $selectedQuantity (Cambiar)"
                        } else {
                            "Más de 9 (Teclado numérico)"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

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
                    text = "Guardando venta y GPS...",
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

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun PosRouteOptimizationTabContent(
    uiState: PosJosueUiState,
    onRefreshGps: () -> Unit,
    onLaunchFullMapsRoute: () -> Unit,
    onLaunchSingleStopMaps: (RouteHotspot) -> Unit,
    onDeleteSale: (PosRouteSale) -> Unit,
    modifier: Modifier = Modifier
) {
    val route = uiState.optimizedRoute
    val timeFormatter = remember { SimpleDateFormat("hh:mm a", Locale("es", "MX")) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("pos_route_optimization_list"),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Route Overview & Google Maps Launch Hero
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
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
                                    "Aprende de tus ventas con GPS"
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

                        IconButton(
                            onClick = onRefreshGps,
                            modifier = Modifier.testTag("route_refresh_gps_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MyLocation,
                                contentDescription = "Actualizar ubicación GPS",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    if (route.orderedStops.isNotEmpty()) {
                        SpatialRouteCanvas(
                            routePlan = route,
                            currentLocation = uiState.currentLocation,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                        )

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
                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Route,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = "Aún sin puntos GPS registrados",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Cada vez que registres una venta en la pestaña Vender con GPS activo, guardaremos tus coordenadas y recalcularemos automáticamente la mejor ruta por los lugares donde vendes más gorditas.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Ordered Recommended Stops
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
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "#${stop.rank}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "${stop.zoneLabel} • ${stop.totalGorditasSold} gorditas vendidas",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "${stop.peakHourWindow} • ${stop.salesCount} ${if (stop.salesCount == 1) "venta" else "ventas"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            val distText = stop.distanceFromCurrentMeters?.let {
                                "A ${PosRouteOptimizer.formatDistance(it)} de ti • "
                            }.orEmpty()
                            Text(
                                text = "$distText${String.format(Locale.US, "%.4f, %.4f", stop.latitude, stop.longitude)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = { onLaunchSingleStopMaps(stop) },
                            modifier = Modifier.testTag("navigate_stop_${stop.rank}")
                        ) {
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

        // 3. Today's Sales Log with Undo/Delete
        item(key = "today_sales_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "VENTAS DE HOY (${uiState.todaySales.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${uiState.soldTodayPieces} pz • $${formatAmount(uiState.soldTodayRevenue)}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF10B981)
                )
            }
        }

        if (uiState.todaySales.isEmpty()) {
            item(key = "empty_today_sales") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Aún no registras ventas hoy en el punto de venta de Josué.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(
                items = uiState.todaySales,
                key = { it.id }
            ) { sale ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${sale.quantity} ${if (sale.quantity == 1L) "gordita" else "gorditas"} • $${formatAmount(sale.totalAmount)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            val timeStr = remember(sale.soldAtMillis) {
                                timeFormatter.format(Date(sale.soldAtMillis))
                            }
                            val gpsLabel = if (sale.hasGpsFix) {
                                String.format(Locale.US, "GPS %.4f, %.4f", sale.latitude, sale.longitude)
                            } else {
                                "Sin ubicación GPS"
                            }
                            Text(
                                text = "$timeStr • $gpsLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { onDeleteSale(sale) },
                            modifier = Modifier.testTag("delete_pos_sale_${sale.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Eliminar venta",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Spatial coordinate map plotting real GPS hotspots scaled by demand volume,
 * connected along the computed optimal route sequence plus live seller GPS dot.
 */
@Composable
private fun SpatialRouteCanvas(
    routePlan: OptimizedRoutePlan,
    currentLocation: GpsCoordinateFix?,
    modifier: Modifier = Modifier
) {
    val stops = routePlan.orderedStops
    val bgTop = if (isDarkThemeActive) Color(0xFF0F172A) else Color(0xFFEEF2FF)
    val bgBottom = if (isDarkThemeActive) Color(0xFF1E293B) else Color(0xFFE0E7FF)
    val gridColor = if (isDarkThemeActive) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.06f)
    val pathColor = Color(0xFF38BDF8)
    val hotspotColor = Color(0xFF10B981)
    val peakHotspotColor = Color(0xFFF59E0B)
    val userDotColor = Color(0xFF3B82F6)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Subtle radar grid
            val stepX = size.width / 6f
            val stepY = size.height / 4f
            for (i in 1..5) {
                drawLine(gridColor, Offset(stepX * i, 0f), Offset(stepX * i, size.height), strokeWidth = 1f)
            }
            for (j in 1..3) {
                drawLine(gridColor, Offset(0f, stepY * j), Offset(size.width, stepY * j), strokeWidth = 1f)
            }

            if (stops.isEmpty()) return@Canvas

            val allLats = buildList {
                stops.forEach { add(it.latitude) }
                currentLocation?.let { add(it.latitude) }
            }
            val allLngs = buildList {
                stops.forEach { add(it.longitude) }
                currentLocation?.let { add(it.longitude) }
            }
            val minLat = allLats.min()
            val maxLat = allLats.max()
            val minLng = allLngs.min()
            val maxLng = allLngs.max()
            val latSpan = (maxLat - minLat).coerceAtLeast(0.0015)
            val lngSpan = (maxLng - minLng).coerceAtLeast(0.0015)

            val padX = size.width * 0.14f
            val padY = size.height * 0.18f
            val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
            val usableH = (size.height - padY * 2f).coerceAtLeast(1f)

            fun project(lat: Double, lng: Double): Offset {
                val nx = ((lng - minLng) / lngSpan).toFloat().coerceIn(0f, 1f)
                val ny = (1.0 - (lat - minLat) / latSpan).toFloat().coerceIn(0f, 1f)
                return Offset(padX + nx * usableW, padY + ny * usableH)
            }

            val projectedStops = stops.map { project(it.latitude, it.longitude) }
            val userPos = currentLocation?.let { project(it.latitude, it.longitude) }

            // Draw dashed leg from user to first stop
            if (userPos != null && projectedStops.isNotEmpty()) {
                drawLine(
                    color = userDotColor.copy(alpha = 0.75f),
                    start = userPos,
                    end = projectedStops.first(),
                    strokeWidth = 4f,
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                )
            }

            // Draw connected optimal route lines
            for (i in 0 until projectedStops.lastIndex) {
                drawLine(
                    color = pathColor,
                    start = projectedStops[i],
                    end = projectedStops[i + 1],
                    strokeWidth = 5f,
                    cap = StrokeCap.Round
                )
            }

            // Draw demand-scaled hotspot circles
            val maxSold = stops.maxOf { it.totalGorditasSold }.coerceAtLeast(1L).toFloat()
            stops.forEachIndexed { idx, stop ->
                val center = projectedStops[idx]
                val ratio = (stop.totalGorditasSold.toFloat() / maxSold).coerceIn(0.25f, 1f)
                val baseColor = if (stop.totalGorditasSold == stops.maxOf { it.totalGorditasSold }) {
                    peakHotspotColor
                } else {
                    hotspotColor
                }
                val outerR = 14f + ratio * 18f
                drawCircle(color = baseColor.copy(alpha = 0.24f), radius = outerR, center = center)
                drawCircle(color = baseColor, radius = 9f + ratio * 5f, center = center)
                drawCircle(color = Color.White, radius = 3.5f, center = center)
            }

            // Draw current user GPS dot
            if (userPos != null) {
                drawCircle(color = userDotColor.copy(alpha = 0.28f), radius = 18f, center = userPos)
                drawCircle(color = Color.White, radius = 9f, center = userPos)
                drawCircle(color = userDotColor, radius = 6.5f, center = userPos)
            }
        }

        // Compact legend pills
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color.Black.copy(alpha = 0.45f)
            ) {
                Text(
                    text = "● Zonas top  ● Ruta óptima  ● Tu GPS",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontSize = 10.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun ExtendedQuantityKeypadDialog(
    initialQuantity: Int,
    unitPrice: Double,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var inputText by remember {
        mutableStateOf(if (initialQuantity > 9) initialQuantity.toString() else "")
    }
    val parsedQty = inputText.toIntOrNull()?.coerceIn(1, 500) ?: 0
    val previewTotal = parsedQty * unitPrice

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Cantidad mayor a 9",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Cerrar")
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Live readout
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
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
                            text = if (inputText.isEmpty()) "0" else inputText,
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "$${formatAmount(previewTotal)}",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF10B981)
                        )
                    }
                }

                // Quick popular bulk presets
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(10, 12, 15, 20, 25).forEach { preset ->
                        Surface(
                            onClick = { inputText = preset.toString() },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = preset.toString(),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }

                // Full 0..9 Numeric Keypad
                val keypadRows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("C", "0", "DEL")
                )
                keypadRows.forEach { row ->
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
                                        else -> if (inputText.length < 3) {
                                            inputText = (inputText + key).trimStart('0')
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (key == "DEL") {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                            contentDescription = "Borrar",
                                            modifier = Modifier.size(20.dp)
                                        )
                                    } else {
                                        Text(
                                            text = key,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.ExtraBold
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
                onClick = { if (parsedQty > 0) onConfirm(parsedQty) },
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
    manualAdjustment: Long,
    soldToday: Long,
    onAdjustDelta: (Long) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val totalToday = (productionAssigned + manualAdjustment).coerceAtLeast(0L)
    val remaining = (totalToday - soldToday).coerceAtLeast(0L)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        title = {
            Text(
                text = "Inventario del día (Josué)",
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "El inventario inicia automáticamente con las gorditas asignadas a Josué en Producción. Si llevas piezas extra hoy, puedes sumarlas aquí:",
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
                        Text("Asignadas en Producción: $productionAssigned", style = MaterialTheme.typography.bodyMedium)
                        Text("Ajuste manual hoy: $manualAdjustment", style = MaterialTheme.typography.bodyMedium)
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Text(
                            text = "Total hoy: $totalToday • Quedan: $remaining",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(-10L, -1L, 1L, 10L, 16L).forEach { delta ->
                        Surface(
                            onClick = { onAdjustDelta(delta) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (delta > 0) Color(0xFF10B981).copy(alpha = 0.16f) else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (delta > 0) "+$delta" else "$delta",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Listo", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            if (manualAdjustment != 0L) {
                TextButton(onClick = onReset) {
                    Text("Reiniciar ajuste")
                }
            }
        }
    )
}
