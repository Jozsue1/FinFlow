package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.DailyRouteHistoryEntry
import com.example.data.model.MonitorPosStatusUiModel
import com.example.data.model.PosRouteSale
import com.example.data.model.SundayConsignmentCalculator
import com.example.location.PosRouteOptimizer
import com.example.ui.theme.LocalFinFlowThemePreset
import com.example.ui.theme.isDarkThemeActive
import com.example.ui.viewmodel.LedgerViewModel.Companion.formatAmount
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DailyRouteHistoryCard(
    entry: DailyRouteHistoryEntry,
    onSelectDay: (DailyRouteHistoryEntry) -> Unit
) {
    val isDark = isDarkThemeActive
    val accent = if (entry.isToday) Color(0xFF059669) else MaterialTheme.colorScheme.primary
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { onSelectDay(entry) }
            .testTag("pos_day_history_card_${entry.dateKey}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (entry.isToday) 1.3.dp else 1.dp,
            color = if (entry.isToday) accent.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (entry.isToday) 2.dp else 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = accent.copy(alpha = if (isDark) 0.22f else 0.12f),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (entry.chronologicalGpsSales.isNotEmpty()) Icons.Rounded.Route else Icons.Rounded.CalendarToday,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = entry.displayDate,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (entry.chronologicalGpsSales.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF2563EB).copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "${entry.chronologicalGpsSales.size} pts GPS",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) Color(0xFF93C5FD) else Color(0xFF1D4ED8),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = buildString {
                        append("${entry.totalPieces} gorditas • ${entry.salesCount} ${if (entry.salesCount == 1) "venta" else "ventas"}")
                        if (entry.lunchPieces > 0L) {
                            append(" • Alm: ${entry.lunchPieces}")
                        }
                        if (entry.isDayClosed && entry.leftoverPieces > 0L) {
                            append(" • Sobraron: ${entry.leftoverPieces}")
                        }
                        if (entry.totalManualDiscount > 0.005) {
                            append(" • Desc: -$${formatAmount(entry.totalManualDiscount)}")
                        }
                        if (entry.totalDistanceMeters > 10.0) {
                            append(" • ${PosRouteOptimizer.formatDistance(entry.totalDistanceMeters)}")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (entry.timeWindowLabel.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = entry.timeWindowLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "$${formatAmount(entry.totalRevenue)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDark) Color(0xFF34D399) else Color(0xFF047857)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Ver ruta",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun DailyRouteDetailDialog(
    entry: DailyRouteHistoryEntry,
    onOpenDayRouteInMaps: (DailyRouteHistoryEntry) -> Unit,
    onDeleteSale: (PosRouteSale) -> Unit,
    onDismiss: () -> Unit
) {
    val timeFormatter = remember { SimpleDateFormat("hh:mm a", Locale("es", "MX")) }
    val dayPins = remember(entry.chronologicalGpsSales) {
        entry.chronologicalGpsSales.toChronologicalStreetMapPins()
    }
    val isDark = isDarkThemeActive

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
                .testTag("pos_day_route_detail_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "RECORRIDO DEL DÍA",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = entry.displayDate,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar detalle del día"
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Summary metrics strip
                    item(key = "day_metrics") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DayMetricChip(
                                    label = "Vendidas",
                                    value = "${entry.totalPieces} pz",
                                    modifier = Modifier.weight(1f)
                                )
                                DayMetricChip(
                                    label = "Total",
                                    value = "$${formatAmount(entry.totalRevenue)}",
                                    valueColor = if (isDark) Color(0xFF34D399) else Color(0xFF047857),
                                    modifier = Modifier.weight(1f)
                                )
                                DayMetricChip(
                                    label = "Recorrido",
                                    value = if (entry.totalDistanceMeters > 5.0) {
                                        PosRouteOptimizer.formatDistance(entry.totalDistanceMeters)
                                    } else {
                                        "${entry.salesCount} vtas"
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (entry.lunchPieces > 0L) {
                                val amberTint = if (isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isDark) Color(0xFF451A03) else Color(0xFFFFFBEB),
                                    border = BorderStroke(1.dp, amberTint.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Restaurant,
                                            contentDescription = null,
                                            tint = amberTint,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Almuerzo descontado: ${entry.lunchPieces} ${if (entry.lunchPieces == 1L) "gordita" else "gorditas"}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = amberTint
                                        )
                                    }
                                }
                            }
                            if (entry.isDayClosed) {
                                val amberTint = if (isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isDark) Color(0xFF451A03) else Color(0xFFFFFBEB),
                                    border = BorderStroke(1.dp, amberTint.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.EventAvailable,
                                            contentDescription = null,
                                            tint = amberTint,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = if (entry.leftoverPieces > 0L) {
                                                "Día cerrado • Sobraron ${entry.leftoverPieces} ${if (entry.leftoverPieces == 1L) "gordita" else "gorditas"}"
                                            } else {
                                                "Día cerrado • Sin sobrantes"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = amberTint
                                        )
                                    }
                                }
                            }
                            if (entry.totalManualDiscount > 0.005) {
                                val amberTint = if (isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isDark) Color(0xFF451A03) else Color(0xFFFFFBEB),
                                    border = BorderStroke(1.dp, amberTint.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.LocalOffer,
                                            contentDescription = null,
                                            tint = amberTint,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Deducciones manuales: -$${formatAmount(entry.totalManualDiscount)} (${entry.discountedSalesCount} ${if (entry.discountedSalesCount == 1) "venta" else "ventas"})",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = amberTint
                                        )
                                    }
                                }
                            }
                            if (SundayConsignmentCalculator.isSundayDateKey(entry.dateKey) && entry.totalPieces > 0L) {
                                PosSundayConsignmentCard(
                                    soldPieces = entry.totalPieces,
                                    leftoverPieces = entry.leftoverPieces,
                                    manualDiscountAmount = entry.totalManualDiscount,
                                    actualSaleRevenue = entry.totalRevenue
                                )
                            }
                        }
                    }

                    // Real street map of the day's chronological route
                    item(key = "day_map") {
                        if (dayPins.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                StreetRouteMapView(
                                    stops = dayPins,
                                    currentLocation = null,
                                    routeColor = Color(0xFF059669),
                                    titleBadge = "${dayPins.size} paradas • Orden cronológico",
                                    allowExpand = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(250.dp)
                                )
                                Button(
                                    onClick = { onOpenDayRouteInMaps(entry) },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF2563EB),
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("open_day_route_maps_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Directions,
                                        contentDescription = null,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Abrir ruta de este día en Google Maps",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Este día no tuvo puntos GPS guardados, pero todas sus ventas permanecen registradas abajo.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }

                    item(key = "day_sales_header") {
                        Text(
                            text = if (entry.lunchPieces > 0L) {
                                "MOVIMIENTOS DEL DÍA (${entry.salesCount} ventas + almuerzo)"
                            } else {
                                "VENTAS DEL DÍA (${entry.salesCount})"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    val chronoGpsOrderById = entry.chronologicalGpsSales
                        .mapIndexed { idx, s -> s.id to (idx + 1) }
                        .toMap()

                    items(
                        items = entry.allDaySales,
                        key = { "day_sale_${it.id}" }
                    ) { sale ->
                        val stopNum = chronoGpsOrderById[sale.id]
                        val isLunch = sale.lunchEntry
                        val isDayClosedRow = sale.dayClosedEntry
                        val amberTint = if (isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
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
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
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
                                            isLunch || isDayClosedRow -> amberTint.copy(alpha = 0.16f)
                                            stopNum != null -> Color(0xFF059669).copy(alpha = 0.16f)
                                            else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                        },
                                        modifier = Modifier.size(34.dp)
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
                                                        text = stopNum?.let { "#$it" } ?: "${sale.quantity}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = if (stopNum != null) Color(0xFF059669) else MaterialTheme.colorScheme.primary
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
                                                append(
                                                    if (sale.soldAtMillis > 0L) {
                                                        timeFormatter.format(Date(sale.soldAtMillis))
                                                    } else when {
                                                        isDayClosedRow -> "Cierre"
                                                        isLunch -> "Almuerzo"
                                                        else -> "Venta"
                                                    }
                                                )
                                                when {
                                                    isDayClosedRow -> append(" • Jornada cerrada")
                                                    isLunch -> append(" • Descontado de la cuenta")
                                                    else -> {
                                                        if (sale.manualDiscount > 0.005) {
                                                            append(" • Desc. -$${formatAmount(sale.manualDiscount)}")
                                                        }
                                                        if (sale.hasGpsFix) {
                                                            append(" • GPS guardado")
                                                        }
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
    }
}

@Composable
private fun DayMetricChip(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label.uppercase(Locale.ROOT),
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Real-time Admin Monitor tab showing live progress cards for all other Points of Sale.
 */
@Composable
fun PosMonitorTabContent(
    monitorPoints: List<MonitorPosStatusUiModel>,
    totalSoldPiecesToday: Long,
    totalRevenueToday: Double,
    onDeleteRemoteSale: (PosRouteSale) -> Unit,
    modifier: Modifier = Modifier
) {
    val themePreset = LocalFinFlowThemePreset.current
    val isDark = isDarkThemeActive
    val totalAssigned = remember(monitorPoints) { monitorPoints.sumOf { it.assignedDailyPieces } }
    val totalLunchToday = remember(monitorPoints) { monitorPoints.sumOf { it.lunchPiecesToday } }
    val totalAccountedToday = remember(monitorPoints) { monitorPoints.sumOf { it.accountedTodayPieces } }
    val totalManualDiscountToday = remember(monitorPoints) { monitorPoints.sumOf { it.manualDiscountToday } }
    val activeReportingCount = remember(monitorPoints) { monitorPoints.count { it.salesCountToday > 0 || it.lunchPiecesToday > 0L } }
    val isSundayToday = remember { SundayConsignmentCalculator.isSundayDateKey(PosRouteSale.todayDateKey()) }
    val sundayMonitorTotals = remember(isSundayToday, totalSoldPiecesToday, totalManualDiscountToday, totalRevenueToday) {
        if (isSundayToday) {
            SundayConsignmentCalculator.calculate(
                soldPieces = totalSoldPiecesToday,
                manualDiscountAmount = totalManualDiscountToday,
                actualSaleRevenue = totalRevenueToday
            )
        } else {
            null
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("pos_monitor_list"),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Executive live overview hero card
        item(key = "monitor_summary_hero") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pos_monitor_summary_card"),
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
                                text = "MONITOR EN TIEMPO REAL",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                            Text(
                                text = "$${formatAmount(totalRevenueToday)}",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = buildString {
                                    append("$totalSoldPiecesToday vendidas de $totalAssigned asignadas")
                                    if (totalLunchToday > 0L) append(" • Alm: $totalLunchToday")
                                    append(" • $activeReportingCount/${monitorPoints.size} puntos activos")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.86f)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White.copy(alpha = 0.16f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = "Alerta de campana activa",
                                    tint = Color(0xFF6EE7B7),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "En vivo",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    val overallProgress = if (totalAssigned > 0L) {
                        (totalAccountedToday.toFloat() / totalAssigned.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    LinearProgressIndicator(
                        progress = { overallProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = Color(0xFF34D399),
                        trackColor = Color.White.copy(alpha = 0.22f)
                    )

                    if (sundayMonitorTotals != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White.copy(alpha = 0.14f)
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                                    Text(
                                        text = "PROVEEDOR ($14/PZ)",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFFDE68A)
                                    )
                                    Text(
                                        text = "$${formatAmount(sundayMonitorTotals.supplierPayableAmount)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                }
                            }
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White.copy(alpha = 0.14f)
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                                    Text(
                                        text = "MI GANANCIA ($8/PZ)",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFA7F3D0)
                                    )
                                    Text(
                                        text = "$${formatAmount(sundayMonitorTotals.myProfitAmount)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF6EE7B7)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (monitorPoints.isEmpty()) {
            item(key = "monitor_empty") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Insights,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "Sin puntos de venta registrados hoy",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Aquí aparecen automáticamente los puntos de venta que tienen un ingreso registrado hoy. Sus ventas y sobrantes actualizan tu registro de ingresos en tiempo real.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(
                items = monitorPoints,
                key = { "monitor_${it.posKey}" }
            ) { point ->
                MonitorPointProgressCard(
                    point = point,
                    isDark = isDark,
                    showSundayConsignment = isSundayToday,
                    onDeleteSale = onDeleteRemoteSale
                )
            }
        }

        item(key = "monitor_tip_card") {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.24f else 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Email,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Agrega el correo de Google de cada empleado en Empleados. Al iniciar sesión en su teléfono, solo verán su Punto de Venta y cada venta sonará una campana sutil aquí.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun MonitorPointProgressCard(
    point: MonitorPosStatusUiModel,
    isDark: Boolean,
    showSundayConsignment: Boolean = false,
    onDeleteSale: (PosRouteSale) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val timeFormatter = remember { SimpleDateFormat("hh:mm a", Locale("es", "MX")) }
    val pct = (point.progressFraction * 100f).toInt()
    val progressColor = when {
        point.progressFraction >= 0.9f -> Color(0xFF10B981)
        point.progressFraction >= 0.45f -> Color(0xFF2563EB)
        point.accountedTodayPieces > 0L -> Color(0xFFF59E0B)
        else -> MaterialTheme.colorScheme.outline
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("monitor_pos_card_${point.posKey.lowercase(Locale.ROOT)}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (point.accountedTodayPieces > 0L) progressColor.copy(alpha = 0.42f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(13.dp),
                        color = progressColor.copy(alpha = if (isDark) 0.22f else 0.13f),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Storefront,
                                contentDescription = null,
                                tint = progressColor,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = point.posName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = point.employeeName.ifBlank { "Sin empleado asignado" },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "$${formatAmount(point.soldTodayRevenue)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDark) Color(0xFF34D399) else Color(0xFF047857)
                    )
                    Text(
                        text = "$pct% vendido",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = progressColor
                    )
                }
            }

            LinearProgressIndicator(
                progress = { point.progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = progressColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = buildString {
                        append("Vendidas: ${point.soldTodayPieces} / ${point.assignedDailyPieces}")
                        if (point.lunchPiecesToday > 0L) {
                            append(" • Alm: ${point.lunchPiecesToday}")
                        }
                        if (point.manualDiscountToday > 0.005) {
                            append(" • Desc: -$${formatAmount(point.manualDiscountToday)}")
                        }
                        if (point.isDayClosedToday) {
                            append(" • Sobraron: ${point.closedLeftoverPiecesToday}")
                        } else if (point.assignedDailyPieces > 0L) {
                            append(" • Restan: ${point.remainingPieces}")
                        }
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )

                val badgeBg = when {
                    point.isDayClosedToday -> Color(0xFFD97706).copy(alpha = 0.16f)
                    point.hasEmailAccess -> Color(0xFF10B981).copy(alpha = 0.14f)
                    else -> MaterialTheme.colorScheme.surfaceVariant
                }
                val badgeText = when {
                    point.isDayClosedToday -> "Cerrado"
                    point.hasEmailAccess -> "POS Activo"
                    else -> "Sin correo"
                }
                val badgeColor = when {
                    point.isDayClosedToday -> if (isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
                    point.hasEmailAccess -> if (isDark) Color(0xFF6EE7B7) else Color(0xFF047857)
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = badgeBg
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            if (showSundayConsignment && point.soldTodayPieces > 0L) {
                val pointSunday = remember(point.soldTodayPieces, point.manualDiscountToday, point.soldTodayRevenue, point.closedLeftoverPiecesToday) {
                    SundayConsignmentCalculator.calculate(
                        soldPieces = point.soldTodayPieces,
                        leftoverPieces = if (point.isDayClosedToday) point.closedLeftoverPiecesToday else point.remainingPieces,
                        manualDiscountAmount = point.manualDiscountToday,
                        actualSaleRevenue = point.soldTodayRevenue
                    )
                }
                val amberTint = if (isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
                val greenTint = if (isDark) Color(0xFF34D399) else Color(0xFF047857)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isDark) Color(0xFF172033) else Color(0xFFF5F3FF),
                    border = BorderStroke(1.dp, Color(0xFF6366F1).copy(alpha = if (isDark) 0.35f else 0.22f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Proveedor: $${formatAmount(pointSunday.supplierPayableAmount)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = amberTint
                        )
                        Text(
                            text = "Mi ganancia: $${formatAmount(pointSunday.myProfitAmount)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = greenTint
                        )
                    }
                }
            }

            if (point.employeeEmail.isNotBlank() || point.lastSaleMillis > 0L || point.productionBreakdownLabel.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = buildString {
                            if (point.employeeEmail.isNotBlank()) append(point.employeeEmail)
                            if (point.productionBreakdownLabel.isNotBlank()) {
                                if (isNotEmpty()) append(" • ")
                                append(point.productionBreakdownLabel)
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (point.lastSaleMillis > 0L) {
                        Text(
                            text = "Última: ${timeFormatter.format(Date(point.lastSaleMillis))}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (point.todaySales.isNotEmpty()) {
                Surface(
                    onClick = { expanded = !expanded },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (point.lunchPiecesToday > 0L) {
                                if (expanded) {
                                    "Ocultar movimientos (${point.salesCountToday} vtas + alm.)"
                                } else {
                                    "Ver movimientos (${point.salesCountToday} vtas + alm.)"
                                }
                            } else {
                                if (expanded) "Ocultar ventas de hoy (${point.salesCountToday})" else "Ver ventas de hoy (${point.salesCountToday})"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Icon(
                            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                AnimatedVisibility(visible = expanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        point.todaySales.forEach { sale ->
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                            val isLunch = sale.lunchEntry
                            val isDayClosedRow = sale.dayClosedEntry
                            val amberTint = if (isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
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
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isLunch || isDayClosedRow) amberTint else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = buildString {
                                            if (sale.soldAtMillis > 0L) append(timeFormatter.format(Date(sale.soldAtMillis)))
                                            if (isDayClosedRow) {
                                                if (isNotEmpty()) append(" • ")
                                                append("Jornada cerrada")
                                            } else if (!isLunch && sale.manualDiscount > 0.005) {
                                                if (isNotEmpty()) append(" • ")
                                                append("Desc. -$${formatAmount(sale.manualDiscount)}")
                                            }
                                            if (sale.recordedByName.isNotBlank()) {
                                                if (isNotEmpty()) append(" • ")
                                                append(sale.recordedByName)
                                            }
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (!isLunch && !isDayClosedRow && sale.manualDiscount > 0.005) amberTint else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onDeleteSale(sale) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = when {
                                            isDayClosedRow -> "Reabrir día"
                                            isLunch -> "Quitar almuerzo"
                                            else -> "Eliminar venta remota"
                                        },
                                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.78f),
                                        modifier = Modifier.size(19.dp)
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
