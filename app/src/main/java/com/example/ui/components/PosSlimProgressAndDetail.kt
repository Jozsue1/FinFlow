package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.PosRouteSale
import com.example.data.model.SundayConsignmentCalculator
import com.example.ui.screens.PosLunchToggleCard
import com.example.ui.theme.LocalFinFlowThemePreset
import com.example.ui.theme.isDarkThemeActive
import com.example.ui.viewmodel.LedgerViewModel.Companion.formatAmount
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Slim animated progress bar for the top of Point of Sale screens.
 * Maintains a full 48.dp touch target for accessibility while presenting a sleek, thin animated bar.
 * Tapping opens [PosDayProgressDetailDialog].
 */
@Composable
fun PosSlimAnimatedProgressBar(
    progress: Float,
    remainingPieces: Long,
    totalDailyPieces: Long,
    soldTodayPieces: Long,
    onClick: () -> Unit,
    testTagName: String = "pos_slim_progress_bar",
    modifier: Modifier = Modifier
) {
    val isDark = isDarkThemeActive
    val clampedTarget = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = clampedTarget,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "pos_slim_progress_fill"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "pos_slim_shimmer")
    val shimmerPhase by infiniteTransition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pos_slim_shimmer_phase"
    )

    val trackColor = if (isDark) Color(0xFF1E293B) else Color(0xFFE2E8F0)
    val trackBorder = if (isDark) Color(0xFF334155) else Color(0xFFCBD5E1)
    val fillColors = when {
        clampedTarget >= 0.85f -> listOf(Color(0xFF059669), Color(0xFF10B981), Color(0xFF34D399))
        clampedTarget >= 0.45f -> listOf(Color(0xFF0D9488), Color(0xFF10B981), Color(0xFF34D399))
        else -> listOf(Color(0xFF0284C7), Color(0xFF0EA5E9), Color(0xFF10B981))
    }

    val percentInt = (clampedTarget * 100f).toInt()
    val accessibilityLabel = if (totalDailyPieces > 0L) {
        "Avance del día $percentInt por ciento, quedan $remainingPieces de $totalDailyPieces gorditas. Toca para ver detalle."
    } else {
        "Avance del día, $soldTodayPieces vendidas hoy. Toca para ver detalle."
    }

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                role = Role.Button,
                onClick = onClick
            )
            .semantics { contentDescription = accessibilityLabel }
            .testTag(testTagName),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp),
            shape = RoundedCornerShape(15.dp),
            color = trackColor,
            border = BorderStroke(1.dp, trackBorder)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                // Animated filled portion with gentle moving luminous sheen
                if (animatedProgress > 0.005f) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(animatedProgress.coerceAtLeast(0.03f))
                            .clip(RoundedCornerShape(15.dp))
                            .background(Brush.horizontalGradient(fillColors))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight()
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.White.copy(alpha = 0.24f),
                                            Color.Transparent
                                        ),
                                        start = Offset(x = (shimmerPhase - 0.25f) * 600f, y = 0f),
                                        end = Offset(x = (shimmerPhase + 0.25f) * 600f, y = 40f)
                                    )
                                )
                        )
                    }
                }

                // Compact crisp readout overlaid on the slim bar
                val textOnBarColor = if (animatedProgress > 0.52f) {
                    Color.White
                } else {
                    if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (totalDailyPieces > 0L) {
                            "$remainingPieces rest. • $soldTodayPieces/$totalDailyPieces"
                        } else {
                            "$soldTodayPieces vendidas hoy"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (animatedProgress > 0.18f) Color.White else textOnBarColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = if (totalDailyPieces > 0L) "$percentInt%" else "Detalle",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (animatedProgress > 0.84f) Color.White else textOnBarColor
                        )
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = if (animatedProgress > 0.88f) Color.White else textOnBarColor.copy(alpha = 0.8f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Tap-to-open detail card for the Point of Sale day summary, manual deductions log,
 * hidden/customizable Almuerzo controls, and (for Admin) inventory adjustment.
 */
@Composable
fun PosDayProgressDetailDialog(
    posName: String,
    remainingPieces: Long,
    totalDailyPieces: Long,
    productionAssignedPieces: Long,
    productionBreakdownLabel: String,
    manualAdjustmentPieces: Long,
    soldTodayPieces: Long,
    soldTodayRevenue: Double,
    todaySalesCount: Int,
    unitPrice: Double,
    progressFraction: Float,
    todayManualDiscountTotal: Double,
    todayDiscountedSalesCount: Int,
    todaySales: List<PosRouteSale>,
    configuredLunchPieces: Long,
    lunchPiecesToday: Long,
    isLunchActive: Boolean,
    isTogglingLunch: Boolean,
    onToggleLunch: () -> Unit,
    onConfigureLunch: (() -> Unit)? = null,
    onOpenInventoryAdjust: (() -> Unit)? = null,
    onRequestCloseDay: (() -> Unit)? = null,
    showSundayConsignment: Boolean = false,
    onDismiss: () -> Unit
) {
    val isDark = isDarkThemeActive
    val themePreset = LocalFinFlowThemePreset.current
    val timeFormatter = remember { SimpleDateFormat("hh:mm a", Locale("es", "MX")) }
    val discountedSalesToday = remember(todaySales) {
        todaySales.filter { !it.lunchEntry && !it.dayClosedEntry && it.manualDiscount > 0.005 }
    }
    val animatedProgress by animateFloatAsState(
        targetValue = progressFraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "detail_dialog_progress"
    )
    val amberAccent = if (isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
    val amberBg = if (isDark) Color(0xFF451A03) else Color(0xFFFFFBEB)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .testTag("pos_day_detail_dialog"),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            shadowElevation = 10.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "DETALLE DEL DÍA",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = posName.ifBlank { "Punto de Venta" },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("pos_day_detail_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar detalle del día"
                        )
                    }
                }

                // Gradient progress summary hero card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Transparent,
                    modifier = Modifier.fillMaxWidth()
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
                                    text = if (totalDailyPieces > 0L) "DISPONIBLES" else "VENDIDAS HOY",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.7.sp,
                                    color = Color.White.copy(alpha = 0.78f)
                                )
                                Row(
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (totalDailyPieces > 0L) "$remainingPieces" else "$soldTodayPieces",
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                    if (totalDailyPieces > 0L) {
                                        Text(
                                            text = "de $totalDailyPieces piezas",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = Color.White.copy(alpha = 0.86f),
                                            modifier = Modifier.padding(bottom = 4.dp)
                                        )
                                    }
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "VENTA DE HOY",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White.copy(alpha = 0.76f)
                                )
                                Text(
                                    text = "$${formatAmount(soldTodayRevenue)}",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFFA7F3D0)
                                )
                            }
                        }

                        if (totalDailyPieces > 0L) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color.White.copy(alpha = 0.22f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(animatedProgress)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color(0xFF34D399))
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = buildString {
                                    append("Asignadas hoy: $productionAssignedPieces")
                                    if (productionBreakdownLabel.isNotBlank()) {
                                        append(" ($productionBreakdownLabel)")
                                    }
                                    if (manualAdjustmentPieces != 0L) {
                                        val sign = if (manualAdjustmentPieces > 0L) "+" else ""
                                        append(" $sign$manualAdjustmentPieces")
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "$${formatAmount(unitPrice)} c/u",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }

                // Quick stats row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PosDetailStatTile(
                        label = "Vendidas",
                        value = "$soldTodayPieces pz",
                        modifier = Modifier.weight(1f)
                    )
                    PosDetailStatTile(
                        label = if (todaySalesCount == 1) "Venta" else "Ventas",
                        value = "$todaySalesCount",
                        modifier = Modifier.weight(1f)
                    )
                    PosDetailStatTile(
                        label = "Deducciones",
                        value = if (todayManualDiscountTotal > 0.005) {
                            "-$${formatAmount(todayManualDiscountTotal)}"
                        } else {
                            "$0"
                        },
                        valueColor = if (todayManualDiscountTotal > 0.005) amberAccent else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Admin-only Sunday consignment breakdown ($14 supplier cost / $8 profit per sold piece)
                if (showSundayConsignment) {
                    PosSundayConsignmentCard(
                        soldPieces = soldTodayPieces,
                        leftoverPieces = remainingPieces,
                        manualDiscountAmount = todayManualDiscountTotal,
                        actualSaleRevenue = soldTodayRevenue.takeIf { it > 0.0 }
                    )
                }

                // Manual checkout deductions breakdown (only when there are manual deductions today)
                if (todayManualDiscountTotal > 0.005) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = amberBg,
                        border = BorderStroke(1.dp, amberAccent.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pos_detail_deductions_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalOffer,
                                        contentDescription = null,
                                        tint = amberAccent,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Text(
                                        text = "Deducciones manuales ($todayDiscountedSalesCount)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = amberAccent
                                    )
                                }
                                Text(
                                    text = "-$${formatAmount(todayManualDiscountTotal)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = amberAccent
                                )
                            }

                            discountedSalesToday.take(6).forEach { sale ->
                                HorizontalDivider(color = amberAccent.copy(alpha = 0.18f))
                                val gross = sale.totalAmount + sale.manualDiscount
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${sale.quantity} ${if (sale.quantity == 1L) "gordita" else "gorditas"} • ${if (sale.soldAtMillis > 0L) timeFormatter.format(Date(sale.soldAtMillis)) else "Hoy"}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = "$${formatAmount(gross)}",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    textDecoration = TextDecoration.LineThrough
                                                ),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "→ $${formatAmount(sale.totalAmount)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                    Text(
                                        text = "-$${formatAmount(sale.manualDiscount)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = amberAccent
                                    )
                                }
                            }
                        }
                    }
                }

                // Almuerzo section tucked cleanly inside the detail card (hidden from main sell screen, still customizable)
                PosLunchToggleCard(
                    configuredLunchPieces = configuredLunchPieces,
                    lunchPiecesToday = lunchPiecesToday,
                    isLunchActive = isLunchActive,
                    isToggling = isTogglingLunch,
                    unitPrice = unitPrice,
                    onToggleLunch = onToggleLunch,
                    onConfigureLunch = onConfigureLunch
                )

                // Admin-only daily inventory adjustment shortcut
                if (onOpenInventoryAdjust != null) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenInventoryAdjust()
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("pos_detail_adjust_inventory_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Ajustar inventario del día",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Close day shortcut inside detail card
                if (onRequestCloseDay != null) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onRequestCloseDay()
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.2.dp, amberAccent.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("pos_detail_close_day_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EventAvailable,
                            contentDescription = null,
                            tint = amberAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (remainingPieces > 0L) {
                                "Cerrar día ($remainingPieces sobrantes)"
                            } else {
                                "Cerrar día"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = amberAccent
                        )
                    }
                }
            }
        }
    }
}

/**
 * Confirmation dialog shown before closing the Point of Sale day with remaining leftover pieces.
 */
@Composable
fun PosCloseDayConfirmDialog(
    posName: String,
    soldTodayPieces: Long,
    soldTodayRevenue: Double,
    lunchPiecesToday: Long,
    remainingLeftoverPieces: Long,
    isClosing: Boolean,
    manualDiscountToday: Double = 0.0,
    showSundayConsignment: Boolean = false,
    onConfirmClose: () -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = isDarkThemeActive
    val amberAccent = if (isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
    val amberBg = if (isDark) Color(0xFF451A03) else Color(0xFFFFFBEB)
    val leftoverWord = if (remainingLeftoverPieces == 1L) "gordita" else "gorditas"

    AlertDialog(
        onDismissRequest = { if (!isClosing) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Rounded.EventAvailable,
                contentDescription = null,
                tint = amberAccent,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = "¿Cerrar día de $posName?",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pos_close_day_confirm_dialog"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (remainingLeftoverPieces > 0L) {
                        "Las piezas pendientes quedarán registradas como sobrantes de hoy y tu registro de ingresos se actualizará automáticamente."
                    } else {
                        "Se cerrará la jornada de hoy y se guardará el resumen final."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = amberBg,
                    border = BorderStroke(1.dp, amberAccent.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Inventory2,
                            contentDescription = null,
                            tint = amberAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (remainingLeftoverPieces > 0L) {
                                    "Sobrantes: $remainingLeftoverPieces $leftoverWord"
                                } else {
                                    "Sin sobrantes (0 piezas)"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = amberAccent
                            )
                            Text(
                                text = buildString {
                                    append("Vendidas: $soldTodayPieces pz • $${formatAmount(soldTodayRevenue)}")
                                    if (lunchPiecesToday > 0L) {
                                        append(" • Almuerzo: $lunchPiecesToday pz")
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (showSundayConsignment) {
                    PosSundayConsignmentCard(
                        soldPieces = soldTodayPieces,
                        leftoverPieces = remainingLeftoverPieces,
                        manualDiscountAmount = manualDiscountToday,
                        actualSaleRevenue = soldTodayRevenue.takeIf { it > 0.0 }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmClose,
                enabled = !isClosing,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFD97706),
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("pos_close_day_confirm_btn")
            ) {
                if (isClosing) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Cerrando...", fontWeight = FontWeight.Bold)
                } else {
                    Text("Cerrar día", fontWeight = FontWeight.ExtraBold)
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isClosing,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("pos_close_day_cancel_btn")
            ) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun PosDetailStatTile(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label.uppercase(Locale.ROOT),
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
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
 * Reusable Admin-only Sunday consignment breakdown card:
 * - Supplier payable: $14/pz (ONLY sold pieces — leftover pieces are NOT paid).
 * - Owner profit: $8/pz (minus any manual checkout discounts) — this is what is saved as Income.
 */
@Composable
fun PosSundayConsignmentCard(
    soldPieces: Long,
    leftoverPieces: Long = 0L,
    manualDiscountAmount: Double = 0.0,
    actualSaleRevenue: Double? = null,
    modifier: Modifier = Modifier
) {
    val isDark = isDarkThemeActive
    val breakdown = remember(soldPieces, leftoverPieces, manualDiscountAmount, actualSaleRevenue) {
        SundayConsignmentCalculator.calculate(
            soldPieces = soldPieces,
            leftoverPieces = leftoverPieces,
            manualDiscountAmount = manualDiscountAmount,
            actualSaleRevenue = actualSaleRevenue
        )
    }
    val cardBg = if (isDark) Color(0xFF172033) else Color(0xFFF5F3FF)
    val cardBorder = if (isDark) Color(0xFF6366F1).copy(alpha = 0.45f) else Color(0xFF6366F1).copy(alpha = 0.30f)
    val headerAccent = if (isDark) Color(0xFFA5B4FC) else Color(0xFF4338CA)
    val supplierBg = if (isDark) Color(0xFF451A03).copy(alpha = 0.72f) else Color(0xFFFFFBEB)
    val supplierBorder = if (isDark) Color(0xFFF59E0B).copy(alpha = 0.45f) else Color(0xFFD97706).copy(alpha = 0.35f)
    val supplierAccent = if (isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
    val profitBg = if (isDark) Color(0xFF064E3B).copy(alpha = 0.72f) else Color(0xFFECFDF5)
    val profitBorder = if (isDark) Color(0xFF10B981).copy(alpha = 0.45f) else Color(0xFF059669).copy(alpha = 0.35f)
    val profitAccent = if (isDark) Color(0xFF34D399) else Color(0xFF047857)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        modifier = modifier
            .fillMaxWidth()
            .testTag("sunday_consignment_breakdown_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "CONSIGNACIÓN DE DOMINGO",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.7.sp,
                    color = headerAccent
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = headerAccent.copy(alpha = if (isDark) 0.22f else 0.12f)
                ) {
                    Text(
                        text = "$14 prov • $8 gan",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = headerAccent,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }

            Text(
                text = if (breakdown.leftoverPieces > 0L) {
                    "Solo pagas las ${breakdown.soldPieces} vendidas • ${breakdown.leftoverPieces} sobrantes no se pagan"
                } else {
                    "Solo pagas las ${breakdown.soldPieces} vendidas • sobrantes no se pagan"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Total venta al público",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "$${formatAmount(breakdown.totalSaleAmount)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = supplierBg,
                    border = BorderStroke(1.dp, supplierBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "PAGO A PROVEEDOR",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = supplierAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$${formatAmount(breakdown.supplierPayableAmount)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = supplierAccent,
                            modifier = Modifier.testTag("sunday_supplier_payable_text")
                        )
                        Text(
                            text = "${breakdown.soldPieces} pz × $14",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = profitBg,
                    border = BorderStroke(1.dp, profitBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "MI GANANCIA",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = profitAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$${formatAmount(breakdown.myProfitAmount)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = profitAccent,
                            modifier = Modifier.testTag("sunday_my_profit_text")
                        )
                        Text(
                            text = "Se guarda en Ingresos",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (breakdown.manualDiscountAmount > 0.005) {
                Text(
                    text = "Incluye -$${formatAmount(breakdown.manualDiscountAmount)} en deducciones manuales descontadas de tu ganancia.",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = supplierAccent
                )
            }
        }
    }
}
