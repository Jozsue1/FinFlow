package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Verified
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.DailyRouteHistoryEntry
import com.example.data.model.MonitorPosStatusUiModel
import com.example.data.model.PosRouteSale
import com.example.data.model.SundayConsignmentCalculator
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
    val accent = when {
        entry.isToday -> Color(0xFF059669)
        entry.isConsolidatedSummary -> Color(0xFF6366F1)
        else -> MaterialTheme.colorScheme.primary
    }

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
                        imageVector = if (entry.isConsolidatedSummary) Icons.Rounded.Inventory2 else Icons.Rounded.CalendarToday,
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
                    if (entry.isConsolidatedSummary) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF6366F1).copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "Consolidado",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) Color(0xFFA5B4FC) else Color(0xFF4338CA),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = buildString {
                        append("${entry.totalPieces} gorditas")
                        if (entry.isConsolidatedSummary) {
                            append(" • Resumen del día")
                        } else {
                            append(" • ${entry.salesCount} ${if (entry.salesCount == 1) "venta" else "ventas"}")
                        }
                        if (entry.lunchPieces > 0L) {
                            append(" • Alm: ${entry.lunchPieces}")
                        }
                        if (entry.isDayClosed && entry.leftoverPieces > 0L) {
                            append(" • Sobraron: ${entry.leftoverPieces}")
                        }
                        if (entry.totalManualDiscount > 0.005) {
                            append(" • Desc: -$${formatAmount(entry.totalManualDiscount)}")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (entry.timeWindowLabel.isNotBlank() && !entry.isConsolidatedSummary) {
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
                        text = "Ver detalle",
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
    onDeleteSale: (PosRouteSale) -> Unit,
    onDismiss: () -> Unit
) {
    val timeFormatter = remember { SimpleDateFormat("hh:mm a", Locale("es", "MX")) }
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
                            text = "RESUMEN DEL DÍA",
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
                                    label = "Registro",
                                    value = if (entry.isConsolidatedSummary) "Consolidado" else "${entry.salesCount} vtas",
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (entry.isConsolidatedSummary) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isDark) Color(0xFF1E1B4B) else Color(0xFFEEF2FF),
                                    border = BorderStroke(1.dp, Color(0xFF6366F1).copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Inventory2,
                                            contentDescription = null,
                                            tint = if (isDark) Color(0xFFA5B4FC) else Color(0xFF4338CA),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Registro consolidado automáticamente después de 7 días. Se conserva el total de ventas del día en un solo registro.",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isDark) Color(0xFFE0E7FF) else Color(0xFF312E81)
                                        )
                                    }
                                }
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

                    item(key = "day_sales_header") {
                        Text(
                            text = when {
                                entry.isConsolidatedSummary -> "REGISTRO CONSOLIDADO DEL DÍA"
                                entry.lunchPieces > 0L -> "MOVIMIENTOS DEL DÍA (${entry.salesCount} ventas + almuerzo)"
                                else -> "VENTAS DEL DÍA (${entry.salesCount})"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    items(
                        items = entry.allDaySales,
                        key = { "day_sale_${it.id}" }
                    ) { sale ->
                        val isLunch = sale.lunchEntry
                        val isDayClosedRow = sale.dayClosedEntry
                        val isConsolidatedRow = sale.dailySummaryEntry
                        val amberTint = if (isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                when {
                                    isConsolidatedRow -> Color(0xFF6366F1).copy(alpha = 0.42f)
                                    isLunch || isDayClosedRow -> amberTint.copy(alpha = 0.45f)
                                    else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                }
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
                                            isConsolidatedRow -> Color(0xFF6366F1).copy(alpha = 0.16f)
                                            isLunch || isDayClosedRow -> amberTint.copy(alpha = 0.16f)
                                            else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                        },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            when {
                                                isConsolidatedRow -> {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Inventory2,
                                                        contentDescription = null,
                                                        tint = if (isDark) Color(0xFFA5B4FC) else Color(0xFF4338CA),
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
                                                        style = MaterialTheme.typography.labelMedium,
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
                                                isConsolidatedRow -> buildString {
                                                    append("Resumen consolidado (>7 días)")
                                                    if (sale.manualDiscount > 0.005) {
                                                        append(" • Desc. -$${formatAmount(sale.manualDiscount)}")
                                                    }
                                                }
                                                else -> buildString {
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
                                                        }
                                                    }
                                                }
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (!isConsolidatedRow && !isLunch && !isDayClosedRow && sale.manualDiscount > 0.005) amberTint else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(onClick = { onDeleteSale(sale) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = when {
                                            isConsolidatedRow -> "Eliminar resumen del día"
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
 * Gallery-style Real-Time Admin Monitor Dashboard:
 * Displays one visual card per Point of Sale with an animated circular progress chart.
 * Tapping any gallery card opens its full live detail & sales sheet.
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
    val activeReportingCount = remember(monitorPoints) {
        monitorPoints.count { it.salesCountToday > 0 || it.lunchPiecesToday > 0L || it.confirmedLocked }
    }
    val confirmedCount = remember(monitorPoints) { monitorPoints.count { it.confirmedLocked } }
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

    var selectedPosKey by remember { mutableStateOf<String?>(null) }
    val selectedPoint = remember(selectedPosKey, monitorPoints) {
        selectedPosKey?.let { key -> monitorPoints.firstOrNull { it.posKey == key } }
    }

    if (selectedPoint != null) {
        MonitorPosDetailDialog(
            point = selectedPoint,
            showSundayConsignment = isSundayToday,
            onDeleteSale = onDeleteRemoteSale,
            onDismiss = { selectedPosKey = null }
        )
    }

    val overallTargetProgress = if (totalAssigned > 0L) {
        (totalAccountedToday.toFloat() / totalAssigned.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val animatedOverallProgress by animateFloatAsState(
        targetValue = overallTargetProgress,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow),
        label = "monitor_overall_progress"
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val columns = if (maxWidth >= 560.dp) 3 else 2
        val pointRows = remember(monitorPoints, columns) { monitorPoints.chunked(columns) }

        LazyColumn(
            modifier = Modifier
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
                                    text = "MONITOR GALERÍA • EN TIEMPO REAL",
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
                                        append("$totalSoldPiecesToday vendidas de $totalAssigned")
                                        if (totalLunchToday > 0L) append(" • Alm: $totalLunchToday")
                                        append(" • $activeReportingCount/${monitorPoints.size} activos")
                                        if (confirmedCount > 0) append(" • $confirmedCount conf.")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.88f)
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
                                        text = "${(animatedOverallProgress * 100f).toInt()}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        LinearProgressIndicator(
                            progress = { animatedOverallProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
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
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                item(key = "monitor_gallery_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "PUNTOS DE VENTA (${monitorPoints.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.7.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Toca una tarjeta para ver detalle",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                items(
                    items = pointRows,
                    key = { row -> "gallery_row_" + row.joinToString("_") { it.posKey } }
                ) { rowPoints ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowPoints.forEach { point ->
                            MonitorPosGalleryCard(
                                point = point,
                                isDark = isDark,
                                showSundayConsignment = isSundayToday,
                                onClick = { selectedPosKey = point.posKey },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(columns - rowPoints.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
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
                            text = "Cuando editas un ingreso desde Ingresos, el punto de venta refleja tus cambios en vivo. Al marcarlo como Confirmado, el punto queda bloqueado por hoy.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonitorPosGalleryCard(
    point: MonitorPosStatusUiModel,
    isDark: Boolean,
    showSundayConsignment: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var hasAppeared by remember(point.posKey) { mutableStateOf(false) }
    LaunchedEffect(point.posKey) {
        hasAppeared = true
    }

    val targetProgress = if (hasAppeared) point.progressFraction.coerceIn(0f, 1f) else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessVeryLow
        ),
        label = "gallery_ring_${point.posKey}"
    )

    val primaryAccent = when {
        point.confirmedLocked -> Color(0xFF059669)
        point.isDayClosedToday && point.closedLeftoverPiecesToday > 0L -> Color(0xFFD97706)
        point.progressFraction >= 0.85f -> Color(0xFF10B981)
        point.accountedTodayPieces > 0L -> Color(0xFF2563EB)
        else -> if (isDark) Color(0xFF64748B) else Color(0xFF94A3B8)
    }
    val secondaryAccent = when {
        point.confirmedLocked -> Color(0xFF34D399)
        point.isDayClosedToday && point.closedLeftoverPiecesToday > 0L -> Color(0xFFFBBF24)
        point.progressFraction >= 0.85f -> Color(0xFF6EE7B7)
        point.accountedTodayPieces > 0L -> Color(0xFF38BDF8)
        else -> primaryAccent.copy(alpha = 0.55f)
    }
    val statusLabel = when {
        point.confirmedLocked -> "Confirmado"
        point.isDayClosedToday -> "Cerrado"
        point.salesCountToday > 0 || point.lunchPiecesToday > 0L -> "En vivo"
        !point.hasEmailAccess -> "Sin correo"
        else -> "Listo"
    }
    val centerSubLabel = when {
        point.confirmedLocked -> "bloqueado"
        point.isDayClosedToday -> "cerrado"
        point.assignedDailyPieces > 0L && point.remainingPieces == 0L -> "agotado"
        else -> "vendido"
    }

    Card(
        onClick = onClick,
        modifier = modifier
            .testTag("monitor_pos_card_${point.posKey.lowercase(Locale.ROOT)}"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (point.confirmedLocked || point.accountedTodayPieces > 0L) 1.3.dp else 1.dp,
            color = if (point.confirmedLocked || point.accountedTodayPieces > 0L) {
                primaryAccent.copy(alpha = 0.42f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top status badge row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = primaryAccent.copy(alpha = if (isDark) 0.24f else 0.13f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (point.confirmedLocked) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = primaryAccent,
                                modifier = Modifier.size(11.dp)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(primaryAccent)
                            )
                        }
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = primaryAccent,
                            maxLines = 1
                        )
                    }
                }

                if (point.adminOverrideActive && !point.confirmedLocked) {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = "Editado por administrador",
                        tint = Color(0xFF3B82F6),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            // Animated Circular Progress Chart
            AnimatedCircularProgressChart(
                progress = animatedProgress,
                primaryColor = primaryAccent,
                secondaryColor = secondaryAccent,
                centerPercentage = "${(animatedProgress * 100f).toInt()}%",
                centerSubtitle = centerSubLabel,
                ringSize = 102.dp,
                strokeWidth = 10.dp,
                isDark = isDark
            )

            // POS Name + Employee Name
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = point.posName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = point.employeeName.ifBlank { "Sin empleado" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }

            // Revenue + Pieces summary container
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.35f else 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "$${formatAmount(point.soldTodayRevenue)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDark) Color(0xFF34D399) else Color(0xFF047857),
                        maxLines = 1
                    )
                    Text(
                        text = buildString {
                            append("${point.soldTodayPieces}/${point.assignedDailyPieces} pz")
                            if (point.isDayClosedToday) {
                                append(" • Sob: ${point.closedLeftoverPiecesToday}")
                            } else if (point.assignedDailyPieces > 0L) {
                                append(" • Rest: ${point.remainingPieces}")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (showSundayConsignment && point.soldTodayPieces > 0L) {
                val sundayCalc = remember(point.soldTodayPieces, point.manualDiscountToday, point.soldTodayRevenue) {
                    SundayConsignmentCalculator.calculate(
                        soldPieces = point.soldTodayPieces,
                        leftoverPieces = if (point.isDayClosedToday) point.closedLeftoverPiecesToday else point.remainingPieces,
                        manualDiscountAmount = point.manualDiscountToday,
                        actualSaleRevenue = point.soldTodayRevenue
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isDark) Color(0xFF172033) else Color(0xFFF5F3FF),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Gan: $${formatAmount(sundayCalc.myProfitAmount)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDark) Color(0xFF34D399) else Color(0xFF047857),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AnimatedCircularProgressChart(
    progress: Float,
    primaryColor: Color,
    secondaryColor: Color,
    centerPercentage: String,
    centerSubtitle: String,
    ringSize: Dp,
    strokeWidth: Dp,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val trackColor = if (isDark) Color(0xFF334155).copy(alpha = 0.55f) else Color(0xFFE2E8F0)

    Box(
        modifier = modifier.size(ringSize),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f + 2.dp.toPx()
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val topLeft = Offset(inset, inset)

            // Soft background glow circle
            drawCircle(
                color = primaryColor.copy(alpha = if (isDark) 0.08f else 0.06f),
                radius = (size.minDimension / 2f) - inset
            )

            // Track ring
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Active progress sweep
            val sweep = (progress.coerceIn(0f, 1f) * 360f).let { raw ->
                if (progress > 0.001f) raw.coerceAtLeast(10f) else 0f
            }
            if (sweep > 0f) {
                drawArc(
                    brush = Brush.linearGradient(
                        colors = listOf(primaryColor, secondaryColor),
                        start = Offset(0f, 0f),
                        end = Offset(size.width, size.height)
                    ),
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = centerPercentage,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = centerSubtitle,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = primaryColor
            )
        }
    }
}

@Composable
private fun MonitorPosDetailDialog(
    point: MonitorPosStatusUiModel,
    showSundayConsignment: Boolean,
    onDeleteSale: (PosRouteSale) -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = isDarkThemeActive
    val timeFormatter = remember { SimpleDateFormat("hh:mm a", Locale("es", "MX")) }
    val primaryAccent = when {
        point.confirmedLocked -> Color(0xFF059669)
        point.isDayClosedToday && point.closedLeftoverPiecesToday > 0L -> Color(0xFFD97706)
        point.progressFraction >= 0.85f -> Color(0xFF10B981)
        else -> Color(0xFF2563EB)
    }
    val secondaryAccent = when {
        point.confirmedLocked -> Color(0xFF34D399)
        point.isDayClosedToday && point.closedLeftoverPiecesToday > 0L -> Color(0xFFFBBF24)
        point.progressFraction >= 0.85f -> Color(0xFF6EE7B7)
        else -> Color(0xFF38BDF8)
    }

    var appeared by remember(point.posKey) { mutableStateOf(false) }
    LaunchedEffect(point.posKey) { appeared = true }
    val animatedProgress by animateFloatAsState(
        targetValue = if (appeared) point.progressFraction.coerceIn(0f, 1f) else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessVeryLow),
        label = "detail_ring_${point.posKey}"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
                .testTag("monitor_pos_detail_dialog"),
            shape = RoundedCornerShape(26.dp),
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = primaryAccent.copy(alpha = 0.15f),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (point.confirmedLocked) Icons.Rounded.Verified else Icons.Rounded.Storefront,
                                    contentDescription = null,
                                    tint = primaryAccent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = point.posName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    append(point.employeeName.ifBlank { "Sin empleado asignado" })
                                    if (point.employeeEmail.isNotBlank()) {
                                        append(" • ${point.employeeEmail}")
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar detalle del punto"
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Hero Chart & Status Banner
                    item(key = "monitor_detail_hero") {
                        Card(
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.2.dp, primaryAccent.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AnimatedCircularProgressChart(
                                        progress = animatedProgress,
                                        primaryColor = primaryAccent,
                                        secondaryColor = secondaryAccent,
                                        centerPercentage = "${(animatedProgress * 100f).toInt()}%",
                                        centerSubtitle = if (point.confirmedLocked) "confirmado" else "avance",
                                        ringSize = 112.dp,
                                        strokeWidth = 11.dp,
                                        isDark = isDark
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "VENTA DE HOY",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "$${formatAmount(point.soldTodayRevenue)}",
                                            style = MaterialTheme.typography.headlineMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isDark) Color(0xFF34D399) else Color(0xFF047857)
                                        )
                                        if (point.lastSaleMillis > 0L) {
                                            Text(
                                                text = "Última venta: ${timeFormatter.format(Date(point.lastSaleMillis))}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        if (point.productionBreakdownLabel.isNotBlank()) {
                                            Text(
                                                text = point.productionBreakdownLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                if (point.confirmedLocked) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFF10B981).copy(alpha = 0.14f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Lock,
                                                contentDescription = null,
                                                tint = primaryAccent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "Ingreso confirmado: la terminal de este punto está bloqueada para modificaciones hoy.",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = primaryAccent
                                            )
                                        }
                                    }
                                } else if (point.adminOverrideActive) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFF3B82F6).copy(alpha = 0.14f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Sync,
                                                contentDescription = null,
                                                tint = Color(0xFF2563EB),
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "Valores sincronizados desde tu edición en Ingresos.",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isDark) Color(0xFF93C5FD) else Color(0xFF1D4ED8)
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    DayMetricChip(
                                        label = "Entregadas",
                                        value = "${point.assignedDailyPieces} pz",
                                        modifier = Modifier.weight(1f)
                                    )
                                    DayMetricChip(
                                        label = "Vendidas",
                                        value = "${point.soldTodayPieces} pz",
                                        valueColor = if (isDark) Color(0xFF34D399) else Color(0xFF047857),
                                        modifier = Modifier.weight(1f)
                                    )
                                    DayMetricChip(
                                        label = if (point.isDayClosedToday) "Sobraron" else "Restan",
                                        value = "${if (point.isDayClosedToday) point.closedLeftoverPiecesToday else point.remainingPieces} pz",
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                if (point.lunchPiecesToday > 0L || point.manualDiscountToday > 0.005) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (point.lunchPiecesToday > 0L) {
                                            DayMetricChip(
                                                label = "Almuerzo",
                                                value = "${point.lunchPiecesToday} pz",
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (point.manualDiscountToday > 0.005) {
                                            DayMetricChip(
                                                label = "Deducciones",
                                                value = "-$${formatAmount(point.manualDiscountToday)}",
                                                valueColor = if (isDark) Color(0xFFFCD34D) else Color(0xFFB45309),
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (showSundayConsignment && point.soldTodayPieces > 0L) {
                        item(key = "monitor_detail_sunday") {
                            PosSundayConsignmentCard(
                                soldPieces = point.soldTodayPieces,
                                leftoverPieces = if (point.isDayClosedToday) point.closedLeftoverPiecesToday else point.remainingPieces,
                                manualDiscountAmount = point.manualDiscountToday,
                                actualSaleRevenue = point.soldTodayRevenue
                            )
                        }
                    }

                    item(key = "monitor_detail_sales_header") {
                        Text(
                            text = "MOVIMIENTOS DE HOY (${point.todaySales.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (point.todaySales.isEmpty()) {
                        item(key = "monitor_detail_no_sales") {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Aún no hay ventas individuales registradas desde la terminal de este punto hoy.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    } else {
                        items(
                            items = point.todaySales,
                            key = { "detail_remote_sale_${it.id}" }
                        ) { sale ->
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
}
