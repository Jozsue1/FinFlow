package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.GorditaSale
import com.example.data.model.LedgerTransaction
import com.example.data.model.TransactionType
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.isDarkThemeActive
import com.example.ui.viewmodel.LedgerViewModel.Companion.formatAmount
import java.util.Calendar
import java.util.Locale
import kotlin.math.max

data class MonthlyIncomePoint(
    val yearMonthKey: String, // "YYYY-MM"
    val year: Int,
    val monthIndex: Int,      // 0-11
    val monthShortName: String, // "Ene", "Feb", etc.
    val monthFullName: String,  // "Octubre 2026"
    val totalIncome: Double,
    val saleCount: Int,
    val totalGorditasSold: Int = 0,
    val growthVsPreviousPercent: Double? = null
)

enum class RechartsChartType(val label: String) {
    AREA("Área"),
    BAR("Barras")
}

private val SHORT_MONTH_NAMES_ES = listOf(
    "Ene", "Feb", "Mar", "Abr", "May", "Jun",
    "Jul", "Ago", "Sep", "Oct", "Nov", "Dic"
)

private val FULL_MONTH_NAMES_ES = listOf(
    "Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
    "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre"
)

/**
 * Recharts-inspired interactive monthly total income chart component for Jetpack Compose.
 * Visualizes monthly total income aggregated from stored sale records in Firestore
 * (both [LedgerTransaction] income entries and [GorditaSale] records).
 */
@Composable
fun MonthlyIncomeChart(
    incomeTransactions: List<LedgerTransaction>,
    gorditaSales: List<GorditaSale> = emptyList(),
    modifier: Modifier = Modifier,
    initialHorizon: ChartTimeHorizon = ChartTimeHorizon.LAST_6_MONTHS,
    initialChartType: RechartsChartType = RechartsChartType.AREA
) {
    var selectedHorizon by remember { mutableStateOf(initialHorizon) }
    var chartType by remember { mutableStateOf(initialChartType) }
    var selectedPointIndex by remember { mutableStateOf<Int?>(null) }

    val monthlyPoints = remember(incomeTransactions, gorditaSales, selectedHorizon) {
        buildMonthlyIncomePoints(
            incomeTransactions = incomeTransactions,
            gorditaSales = gorditaSales,
            horizon = selectedHorizon
        )
    }

    val totalHistoricalIncome = remember(monthlyPoints) {
        monthlyPoints.sumOf { it.totalIncome }
    }
    val averageMonthlyIncome = remember(monthlyPoints) {
        if (monthlyPoints.isNotEmpty()) totalHistoricalIncome / monthlyPoints.size else 0.0
    }
    val bestMonth = remember(monthlyPoints) {
        monthlyPoints.maxByOrNull { it.totalIncome }
    }

    val selectedPoint = selectedPointIndex?.let { idx ->
        if (idx in monthlyPoints.indices) monthlyPoints[idx] else null
    } ?: monthlyPoints.lastOrNull()

    val isDark = isDarkThemeActive
    val primaryEmerald = if (isDark) Color(0xFF34D399) else Color(0xFF10B981)
    val secondaryTeal = if (isDark) Color(0xFF6EE7B7) else Color(0xFF059669)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("monthly_income_recharts_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isDark) Color(0xFF1E293B) else Color.White
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header + Chart Type Switcher (Area / Bar)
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
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(primaryEmerald.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                            contentDescription = "Gráfica de Ingresos Mensuales",
                            tint = primaryEmerald,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Ingresos Totales Mensuales",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Ventas registradas en Firestore por mes",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Recharts-style Area / Bar toggle
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isDark) Color(0xFF0F172A) else Color(0xFFF1F5F9)
                ) {
                    Row(
                        modifier = Modifier.padding(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { chartType = RechartsChartType.AREA },
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (chartType == RechartsChartType.AREA) {
                                        primaryEmerald.copy(alpha = 0.2f)
                                    } else {
                                        Color.Transparent
                                    }
                                )
                                .testTag("monthly_income_chart_mode_area")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ShowChart,
                                contentDescription = "Vista de Área",
                                tint = if (chartType == RechartsChartType.AREA) primaryEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = { chartType = RechartsChartType.BAR },
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (chartType == RechartsChartType.BAR) {
                                        primaryEmerald.copy(alpha = 0.2f)
                                    } else {
                                        Color.Transparent
                                    }
                                )
                                .testTag("monthly_income_chart_mode_bar")
                        ) {
                            Icon(
                                imageVector = Icons.Default.BarChart,
                                contentDescription = "Vista de Barras",
                                tint = if (chartType == RechartsChartType.BAR) primaryEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Time Horizon Filter Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChartTimeHorizon.entries.forEach { horizon ->
                    val isSelected = selectedHorizon == horizon
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            selectedHorizon = horizon
                            selectedPointIndex = null
                        },
                        label = {
                            Text(
                                text = horizon.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = primaryEmerald.copy(alpha = 0.16f),
                            selectedLabelColor = primaryEmerald
                        ),
                        modifier = Modifier.testTag("monthly_income_horizon_${horizon.name.lowercase()}")
                    )
                }
            }

            // Summary KPI Mini-Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IncomeKpiMiniCard(
                    label = "Total Periodo",
                    value = "$${formatAmount(totalHistoricalIncome)}",
                    accentColor = primaryEmerald,
                    modifier = Modifier.weight(1f)
                )
                IncomeKpiMiniCard(
                    label = "Promedio / Mes",
                    value = "$${formatAmount(averageMonthlyIncome)}",
                    accentColor = Color(0xFF3B82F6),
                    modifier = Modifier.weight(1f)
                )
                IncomeKpiMiniCard(
                    label = "Mejor Mes",
                    value = if (bestMonth != null && bestMonth.totalIncome > 0.0) {
                        "${bestMonth.monthShortName} ($${formatCompactCurrency(bestMonth.totalIncome)})"
                    } else {
                        "Sin datos"
                    },
                    accentColor = Color(0xFFF59E0B),
                    modifier = Modifier.weight(1f)
                )
            }

            // Recharts Interactive Tooltip Banner for Selected Month
            if (selectedPoint != null) {
                RechartsIncomeTooltipCard(
                    point = selectedPoint,
                    accentColor = primaryEmerald
                )
            }

            // Recharts Responsive Canvas (CartesianGrid + XAxis + YAxis + Area/Bar Series)
            RechartsMonthlyIncomeCanvas(
                points = monthlyPoints,
                selectedIndex = selectedPointIndex ?: (monthlyPoints.size - 1).coerceAtLeast(0),
                chartType = chartType,
                primaryColor = primaryEmerald,
                secondaryColor = secondaryTeal,
                onSelectIndex = { idx -> selectedPointIndex = idx }
            )
        }
    }
}

@Composable
private fun IncomeKpiMiniCard(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = accentColor.copy(alpha = if (isDarkThemeActive) 0.12f else 0.08f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                color = accentColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun RechartsIncomeTooltipCard(
    point: MonthlyIncomePoint,
    accentColor: Color
) {
    val isDark = isDarkThemeActive
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("monthly_income_tooltip_banner"),
        shape = RoundedCornerShape(14.dp),
        color = if (isDark) Color(0xFF0F172A) else Color(0xFFF8FAFC),
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                    Text(
                        text = point.monthFullName,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                val subtitleParts = buildList {
                    add("${point.saleCount} venta${if (point.saleCount == 1) "" else "s"}")
                    if (point.totalGorditasSold > 0) {
                        add("${point.totalGorditasSold} gorditas")
                    }
                }
                Text(
                    text = subtitleParts.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "$${formatAmount(point.totalIncome)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.ExtraBold,
                    color = accentColor
                )
                point.growthVsPreviousPercent?.let { pct ->
                    val isPositive = pct >= 0.0
                    val sign = if (isPositive) "+" else ""
                    val badgeColor = if (isPositive) Color(0xFF10B981) else Color(0xFFEF4444)
                    Text(
                        text = "$sign${String.format(Locale.US, "%.1f", pct)}% vs mes ant.",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeColor
                    )
                }
            }
        }
    }
}

@Composable
private fun RechartsMonthlyIncomeCanvas(
    points: List<MonthlyIncomePoint>,
    selectedIndex: Int,
    chartType: RechartsChartType,
    primaryColor: Color,
    secondaryColor: Color,
    onSelectIndex: (Int) -> Unit
) {
    val isDark = isDarkThemeActive
    val gridColor = if (isDark) Color(0xFF334155) else Color(0xFFE2E8F0)
    val axisLabelColor = if (isDark) android.graphics.Color.parseColor("#94A3B8") else android.graphics.Color.parseColor("#64748B")
    val selectedLabelColor = if (isDark) android.graphics.Color.parseColor("#34D399") else android.graphics.Color.parseColor("#059669")

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .testTag("monthly_income_recharts_canvas")
            .pointerInput(points) {
                detectTapGestures { offset ->
                    if (points.isEmpty()) return@detectTapGestures
                    val leftPad = 52.dp.toPx()
                    val rightPad = 16.dp.toPx()
                    val chartWidth = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                    val stepX = if (points.size > 1) chartWidth / (points.size - 1) else chartWidth
                    val relX = (offset.x - leftPad).coerceIn(0f, chartWidth)
                    val idx = if (points.size > 1) {
                        ((relX + stepX / 2f) / stepX).toInt().coerceIn(0, points.lastIndex)
                    } else {
                        0
                    }
                    onSelectIndex(idx)
                }
            }
            .pointerInput(points) {
                detectDragGestures { change, _ ->
                    change.consume()
                    if (points.isEmpty()) return@detectDragGestures
                    val leftPad = 52.dp.toPx()
                    val rightPad = 16.dp.toPx()
                    val chartWidth = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                    val stepX = if (points.size > 1) chartWidth / (points.size - 1) else chartWidth
                    val relX = (change.position.x - leftPad).coerceIn(0f, chartWidth)
                    val idx = if (points.size > 1) {
                        ((relX + stepX / 2f) / stepX).toInt().coerceIn(0, points.lastIndex)
                    } else {
                        0
                    }
                    onSelectIndex(idx)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val leftPadding = 52.dp.toPx()
            val rightPadding = 16.dp.toPx()
            val topPadding = 16.dp.toPx()
            val bottomPadding = 28.dp.toPx()

            val chartWidth = (size.width - leftPadding - rightPadding).coerceAtLeast(1f)
            val chartHeight = (size.height - topPadding - bottomPadding).coerceAtLeast(1f)

            val maxIncome = max(points.maxOfOrNull { it.totalIncome } ?: 0.0, 100.0)
            val niceMax = calculateNiceCeiling(maxIncome)

            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            val labelPaint = android.graphics.Paint().apply {
                isAntiAlias = true
                textSize = 10.sp.toPx()
                color = axisLabelColor
            }

            // 1. Recharts CartesianGrid (4 horizontal levels)
            val gridSteps = 4
            for (i in 0..gridSteps) {
                val fraction = i.toFloat() / gridSteps
                val y = topPadding + chartHeight * (1f - fraction)
                val valueAtLine = niceMax * fraction

                drawLine(
                    color = gridColor,
                    start = Offset(leftPadding, y),
                    end = Offset(leftPadding + chartWidth, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = if (i == 0) null else dashEffect
                )

                val yLabel = "$${formatCompactCurrency(valueAtLine)}"
                drawContext.canvas.nativeCanvas.drawText(
                    yLabel,
                    4.dp.toPx(),
                    y + 4.dp.toPx(),
                    labelPaint
                )
            }

            if (points.isEmpty()) return@Canvas

            val pointOffsets = points.mapIndexed { index, pt ->
                val x = if (points.size > 1) {
                    leftPadding + (index.toFloat() / (points.size - 1)) * chartWidth
                } else {
                    leftPadding + chartWidth / 2f
                }
                val ratio = (pt.totalIncome / niceMax).toFloat().coerceIn(0f, 1f)
                val y = topPadding + chartHeight * (1f - ratio)
                Offset(x, y)
            }

            // 2. XAxis Labels + Vertical reference line for active point
            val xLabelPaint = android.graphics.Paint().apply {
                isAntiAlias = true
                textSize = 10.sp.toPx()
                textAlign = android.graphics.Paint.Align.CENTER
            }

            pointOffsets.forEachIndexed { idx, offset ->
                val isSelected = idx == selectedIndex
                if (isSelected) {
                    drawLine(
                        color = primaryColor.copy(alpha = 0.45f),
                        start = Offset(offset.x, topPadding),
                        end = Offset(offset.x, topPadding + chartHeight),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = dashEffect
                    )
                }

                // Avoid crowding labels if > 8 months
                val shouldDrawLabel = points.size <= 8 || idx % 2 == 0 || idx == points.lastIndex || isSelected
                if (shouldDrawLabel) {
                    xLabelPaint.color = if (isSelected) selectedLabelColor else axisLabelColor
                    xLabelPaint.isFakeBoldText = isSelected
                    drawContext.canvas.nativeCanvas.drawText(
                        points[idx].monthShortName,
                        offset.x,
                        topPadding + chartHeight + 18.dp.toPx(),
                        xLabelPaint
                    )
                }
            }

            // 3. Draw Series (Area/Line or Bar)
            if (chartType == RechartsChartType.BAR) {
                val barSlotWidth = chartWidth / points.size.coerceAtLeast(1)
                val barWidth = (barSlotWidth * 0.55f).coerceIn(10.dp.toPx(), 34.dp.toPx())

                pointOffsets.forEachIndexed { idx, offset ->
                    val isSelected = idx == selectedIndex
                    val barTop = offset.y
                    val barHeight = (topPadding + chartHeight - barTop).coerceAtLeast(3.dp.toPx())
                    val barLeft = (offset.x - barWidth / 2f).coerceIn(leftPadding, leftPadding + chartWidth - barWidth)

                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = if (isSelected) {
                                listOf(primaryColor, secondaryColor)
                            } else {
                                listOf(
                                    primaryColor.copy(alpha = 0.65f),
                                    secondaryColor.copy(alpha = 0.40f)
                                )
                            },
                            startY = barTop,
                            endY = topPadding + chartHeight
                        ),
                        topLeft = Offset(barLeft, barTop),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }
            } else {
                // Smooth Cubic Bezier Area + Line (Recharts AreaChart style)
                val linePath = Path()
                val areaPath = Path()

                pointOffsets.forEachIndexed { idx, pt ->
                    if (idx == 0) {
                        linePath.moveTo(pt.x, pt.y)
                        areaPath.moveTo(pt.x, topPadding + chartHeight)
                        areaPath.lineTo(pt.x, pt.y)
                    } else {
                        val prev = pointOffsets[idx - 1]
                        val ctrlX1 = (prev.x + pt.x) / 2f
                        val ctrlY1 = prev.y
                        val ctrlX2 = (prev.x + pt.x) / 2f
                        val ctrlY2 = pt.y
                        linePath.cubicTo(ctrlX1, ctrlY1, ctrlX2, ctrlY2, pt.x, pt.y)
                        areaPath.cubicTo(ctrlX1, ctrlY1, ctrlX2, ctrlY2, pt.x, pt.y)
                    }
                }

                val lastOffset = pointOffsets.last()
                areaPath.lineTo(lastOffset.x, topPadding + chartHeight)
                areaPath.close()

                drawPath(
                    path = areaPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = 0.35f),
                            primaryColor.copy(alpha = 0.02f)
                        ),
                        startY = topPadding,
                        endY = topPadding + chartHeight
                    )
                )

                drawPath(
                    path = linePath,
                    color = primaryColor,
                    style = Stroke(
                        width = 3.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                // Draw Recharts activeDot & standard dots
                pointOffsets.forEachIndexed { idx, pt ->
                    val isSelected = idx == selectedIndex
                    if (isSelected) {
                        drawCircle(
                            color = primaryColor.copy(alpha = 0.25f),
                            radius = 9.dp.toPx(),
                            center = pt
                        )
                    }
                    drawCircle(
                        color = if (isDark) Color(0xFF1E293B) else Color.White,
                        radius = if (isSelected) 5.5.dp.toPx() else 4.dp.toPx(),
                        center = pt
                    )
                    drawCircle(
                        color = primaryColor,
                        radius = if (isSelected) 4.dp.toPx() else 2.8.dp.toPx(),
                        center = pt
                    )
                }
            }
        }
    }
}

/**
 * Pure function that aggregates stored sale records from Firestore
 * ([LedgerTransaction] income items and [GorditaSale] items) into chronological
 * monthly total income points.
 */
fun buildMonthlyIncomePoints(
    incomeTransactions: List<LedgerTransaction>,
    gorditaSales: List<GorditaSale> = emptyList(),
    horizon: ChartTimeHorizon = ChartTimeHorizon.LAST_6_MONTHS,
    referenceTimeMillis: Long = System.currentTimeMillis()
): List<MonthlyIncomePoint> {
    val locale = Locale("es", "MX")
    val nowCal = Calendar.getInstance(locale).apply {
        timeInMillis = referenceTimeMillis
    }
    val currentYear = nowCal.get(Calendar.YEAR)
    val currentMonth = nowCal.get(Calendar.MONTH)

    data class RawSaleRecord(
        val timestampMillis: Long,
        val amount: Double,
        val gorditasCount: Int
    )

    val validIncomeTransactions = incomeTransactions.filter {
        it.type == TransactionType.INCOME.name && it.amount > 0.0
    }

    val combinedRecords = buildList {
        validIncomeTransactions.forEach { tx ->
            add(
                RawSaleRecord(
                    timestampMillis = if (tx.dateMillis > 0L) tx.dateMillis else (tx.createdAt?.toDate()?.time ?: referenceTimeMillis),
                    amount = tx.amount,
                    gorditasCount = tx.gorditasSold.toInt()
                )
            )
        }
        gorditaSales.filter { it.totalAmount > 0.0 }.forEach { sale ->
            val saleTimeMillis = sale.timestamp?.toDate()?.time
                ?: sale.createdAt?.toDate()?.time
                ?: referenceTimeMillis
            add(
                RawSaleRecord(
                    timestampMillis = saleTimeMillis,
                    amount = sale.totalAmount,
                    gorditasCount = sale.quantity.toInt()
                )
            )
        }
    }

    // Group by "YYYY-MM"
    val groupedByMonth = mutableMapOf<String, MutableList<RawSaleRecord>>()
    val recordCal = Calendar.getInstance(locale)

    combinedRecords.forEach { record ->
        recordCal.timeInMillis = record.timestampMillis
        val y = recordCal.get(Calendar.YEAR)
        val m = recordCal.get(Calendar.MONTH)
        val key = String.format(Locale.US, "%04d-%02d", y, m + 1)
        groupedByMonth.getOrPut(key) { mutableListOf() }.add(record)
    }

    // Determine range of (Year, Month) buckets to display
    val monthSequence = mutableListOf<Pair<Int, Int>>()
    when (horizon) {
        ChartTimeHorizon.LAST_6_MONTHS -> {
            val iterCal = Calendar.getInstance(locale).apply {
                set(Calendar.YEAR, currentYear)
                set(Calendar.MONTH, currentMonth)
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, -5)
            }
            repeat(6) {
                monthSequence.add(iterCal.get(Calendar.YEAR) to iterCal.get(Calendar.MONTH))
                iterCal.add(Calendar.MONTH, 1)
            }
        }
        ChartTimeHorizon.CURRENT_YEAR -> {
            val maxMonth = currentMonth.coerceAtLeast(5)
            for (m in 0..maxMonth) {
                monthSequence.add(currentYear to m)
            }
        }
        ChartTimeHorizon.ALL_TIME -> {
            if (combinedRecords.isEmpty()) {
                val iterCal = Calendar.getInstance(locale).apply {
                    set(Calendar.YEAR, currentYear)
                    set(Calendar.MONTH, currentMonth)
                    set(Calendar.DAY_OF_MONTH, 1)
                    add(Calendar.MONTH, -5)
                }
                repeat(6) {
                    monthSequence.add(iterCal.get(Calendar.YEAR) to iterCal.get(Calendar.MONTH))
                    iterCal.add(Calendar.MONTH, 1)
                }
            } else {
                val minMillis = combinedRecords.minOf { it.timestampMillis }
                val maxMillis = max(combinedRecords.maxOf { it.timestampMillis }, referenceTimeMillis)

                val startCal = Calendar.getInstance(locale).apply {
                    timeInMillis = minMillis
                    set(Calendar.DAY_OF_MONTH, 1)
                }
                val endCal = Calendar.getInstance(locale).apply {
                    timeInMillis = maxMillis
                    set(Calendar.DAY_OF_MONTH, 1)
                }

                // Ensure at least 6 months of context
                val monthsBetween =
                    (endCal.get(Calendar.YEAR) - startCal.get(Calendar.YEAR)) * 12 +
                        (endCal.get(Calendar.MONTH) - startCal.get(Calendar.MONTH)) + 1
                if (monthsBetween < 6) {
                    startCal.add(Calendar.MONTH, -(6 - monthsBetween))
                }

                val iterCal = startCal.clone() as Calendar
                var safetyCounter = 0
                while ((iterCal.before(endCal) || (
                        iterCal.get(Calendar.YEAR) == endCal.get(Calendar.YEAR) &&
                            iterCal.get(Calendar.MONTH) == endCal.get(Calendar.MONTH)
                        )) && safetyCounter < 60
                ) {
                    monthSequence.add(iterCal.get(Calendar.YEAR) to iterCal.get(Calendar.MONTH))
                    iterCal.add(Calendar.MONTH, 1)
                    safetyCounter++
                }
            }
        }
    }

    val rawPoints = monthSequence.map { (year, monthIdx) ->
        val key = String.format(Locale.US, "%04d-%02d", year, monthIdx + 1)
        val records = groupedByMonth[key].orEmpty()
        val totalIncome = records.sumOf { it.amount }
        val totalGorditas = records.sumOf { it.gorditasCount }
        val shortName = SHORT_MONTH_NAMES_ES.getOrElse(monthIdx) { "Mes" }
        val fullName = "${FULL_MONTH_NAMES_ES.getOrElse(monthIdx) { "Mes" }} $year"

        MonthlyIncomePoint(
            yearMonthKey = key,
            year = year,
            monthIndex = monthIdx,
            monthShortName = shortName,
            monthFullName = fullName,
            totalIncome = totalIncome,
            saleCount = records.size,
            totalGorditasSold = totalGorditas
        )
    }

    return rawPoints.mapIndexed { index, point ->
        val prev = if (index > 0) rawPoints[index - 1] else null
        val growthPct = if (prev != null && prev.totalIncome > 0.0) {
            ((point.totalIncome - prev.totalIncome) / prev.totalIncome) * 100.0
        } else {
            null
        }
        point.copy(growthVsPreviousPercent = growthPct)
    }
}

private fun calculateNiceCeiling(maxVal: Double): Double {
    if (maxVal <= 100.0) return 100.0
    val magnitude = Math.pow(10.0, kotlin.math.floor(kotlin.math.log10(maxVal)))
    val normalized = maxVal / magnitude
    val niceMultiplier = when {
        normalized <= 1.0 -> 1.0
        normalized <= 2.0 -> 2.0
        normalized <= 5.0 -> 5.0
        else -> 10.0
    }
    return niceMultiplier * magnitude
}

private fun formatCompactCurrency(amount: Double): String {
    return when {
        amount >= 1_000_000.0 -> String.format(Locale.US, "%.1fM", amount / 1_000_000.0)
        amount >= 1_000.0 -> {
            val k = amount / 1_000.0
            if (k % 1.0 == 0.0) String.format(Locale.US, "%.0fk", k)
            else String.format(Locale.US, "%.1fk", k)
        }
        else -> String.format(Locale.US, "%.0f", amount)
    }
}

data class MonthlyExpensePoint(
    val yearMonthKey: String,
    val year: Int,
    val monthIndex: Int,
    val monthShortName: String,
    val monthFullName: String,
    val totalExpense: Double,
    val paidExpense: Double,
    val pendingExpense: Double,
    val expenseCount: Int,
    val growthVsPreviousPercent: Double? = null
)

/**
 * Recharts-inspired interactive monthly total expense chart component for Jetpack Compose.
 * Matches [MonthlyIncomeChart] in layout, controls, KPI mini-cards, and interactive tooltip.
 */
@Composable
fun MonthlyExpenseChart(
    expenseTransactions: List<LedgerTransaction>,
    modifier: Modifier = Modifier,
    initialHorizon: ChartTimeHorizon = ChartTimeHorizon.LAST_6_MONTHS,
    initialChartType: RechartsChartType = RechartsChartType.AREA
) {
    var selectedHorizon by remember { mutableStateOf(initialHorizon) }
    var chartType by remember { mutableStateOf(initialChartType) }
    var selectedPointIndex by remember { mutableStateOf<Int?>(null) }

    val monthlyPoints = remember(expenseTransactions, selectedHorizon) {
        buildMonthlyExpensePoints(
            expenseTransactions = expenseTransactions,
            horizon = selectedHorizon
        )
    }

    val totalHistoricalExpense = remember(monthlyPoints) {
        monthlyPoints.sumOf { it.totalExpense }
    }
    val averageMonthlyExpense = remember(monthlyPoints) {
        if (monthlyPoints.isNotEmpty()) totalHistoricalExpense / monthlyPoints.size else 0.0
    }
    val highestMonth = remember(monthlyPoints) {
        monthlyPoints.maxByOrNull { it.totalExpense }
    }

    val selectedPoint = selectedPointIndex?.let { idx ->
        if (idx in monthlyPoints.indices) monthlyPoints[idx] else null
    } ?: monthlyPoints.lastOrNull()

    val isDark = isDarkThemeActive
    val primaryCoral = if (isDark) Color(0xFFF87171) else Color(0xFFDC2626)
    val secondaryRose = if (isDark) Color(0xFFFCA5A5) else Color(0xFFB91C1C)

    // Convert points to MonthlyIncomePoint for shared Canvas renderer
    val canvasPoints = remember(monthlyPoints) {
        monthlyPoints.map { pt ->
            MonthlyIncomePoint(
                yearMonthKey = pt.yearMonthKey,
                year = pt.year,
                monthIndex = pt.monthIndex,
                monthShortName = pt.monthShortName,
                monthFullName = pt.monthFullName,
                totalIncome = pt.totalExpense,
                saleCount = pt.expenseCount,
                totalGorditasSold = 0,
                growthVsPreviousPercent = pt.growthVsPreviousPercent
            )
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("monthly_expense_recharts_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isDark) Color(0xFF1E293B) else Color.White
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header + Chart Type Switcher (Area / Bar)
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
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(primaryCoral.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.TrendingDown,
                            contentDescription = "Gráfica de Gastos Mensuales",
                            tint = primaryCoral,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Gastos Totales Mensuales",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Gastos e inversiones registrados por mes",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Recharts-style Area / Bar toggle
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isDark) Color(0xFF0F172A) else Color(0xFFF1F5F9)
                ) {
                    Row(
                        modifier = Modifier.padding(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { chartType = RechartsChartType.AREA },
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (chartType == RechartsChartType.AREA) {
                                        primaryCoral.copy(alpha = 0.2f)
                                    } else {
                                        Color.Transparent
                                    }
                                )
                                .testTag("monthly_expense_chart_mode_area")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ShowChart,
                                contentDescription = "Vista de Área",
                                tint = if (chartType == RechartsChartType.AREA) primaryCoral else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = { chartType = RechartsChartType.BAR },
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (chartType == RechartsChartType.BAR) {
                                        primaryCoral.copy(alpha = 0.2f)
                                    } else {
                                        Color.Transparent
                                    }
                                )
                                .testTag("monthly_expense_chart_mode_bar")
                        ) {
                            Icon(
                                imageVector = Icons.Default.BarChart,
                                contentDescription = "Vista de Barras",
                                tint = if (chartType == RechartsChartType.BAR) primaryCoral else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Time Horizon Filter Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChartTimeHorizon.entries.forEach { horizon ->
                    val isSelected = selectedHorizon == horizon
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            selectedHorizon = horizon
                            selectedPointIndex = null
                        },
                        label = {
                            Text(
                                text = horizon.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = primaryCoral.copy(alpha = 0.16f),
                            selectedLabelColor = primaryCoral
                        ),
                        modifier = Modifier.testTag("monthly_expense_horizon_${horizon.name.lowercase()}")
                    )
                }
            }

            // Summary KPI Mini-Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IncomeKpiMiniCard(
                    label = "Total Periodo",
                    value = "$${formatAmount(totalHistoricalExpense)}",
                    accentColor = primaryCoral,
                    modifier = Modifier.weight(1f)
                )
                IncomeKpiMiniCard(
                    label = "Promedio / Mes",
                    value = "$${formatAmount(averageMonthlyExpense)}",
                    accentColor = Color(0xFF3B82F6),
                    modifier = Modifier.weight(1f)
                )
                IncomeKpiMiniCard(
                    label = "Mayor Gasto",
                    value = if (highestMonth != null && highestMonth.totalExpense > 0.0) {
                        "${highestMonth.monthShortName} ($${formatCompactCurrency(highestMonth.totalExpense)})"
                    } else {
                        "Sin datos"
                    },
                    accentColor = Color(0xFFF59E0B),
                    modifier = Modifier.weight(1f)
                )
            }

            // Interactive Tooltip Banner for Selected Month
            if (selectedPoint != null) {
                RechartsExpenseTooltipCard(
                    point = selectedPoint,
                    accentColor = primaryCoral
                )
            }

            // Responsive Canvas
            RechartsMonthlyIncomeCanvas(
                points = canvasPoints,
                selectedIndex = selectedPointIndex ?: (canvasPoints.size - 1).coerceAtLeast(0),
                chartType = chartType,
                primaryColor = primaryCoral,
                secondaryColor = secondaryRose,
                onSelectIndex = { idx -> selectedPointIndex = idx }
            )
        }
    }
}

@Composable
private fun RechartsExpenseTooltipCard(
    point: MonthlyExpensePoint,
    accentColor: Color
) {
    val isDark = isDarkThemeActive
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("monthly_expense_tooltip_banner"),
        shape = RoundedCornerShape(14.dp),
        color = if (isDark) Color(0xFF0F172A) else Color(0xFFF8FAFC),
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                    Text(
                        text = point.monthFullName,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                val subtitleParts = buildList {
                    add("${point.expenseCount} gasto${if (point.expenseCount == 1) "" else "s"}")
                    if (point.pendingExpense > 0.0) {
                        add("Pendiente: $${formatAmount(point.pendingExpense)}")
                    }
                }
                Text(
                    text = subtitleParts.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "$${formatAmount(point.totalExpense)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.ExtraBold,
                    color = accentColor
                )
                point.growthVsPreviousPercent?.let { pct ->
                    val isIncrease = pct > 0.0
                    val sign = if (isIncrease) "+" else ""
                    val badgeColor = if (isIncrease) Color(0xFFEF4444) else Color(0xFF10B981)
                    Text(
                        text = "$sign${String.format(Locale.US, "%.1f", pct)}% vs mes ant.",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeColor
                    )
                }
            }
        }
    }
}

fun buildMonthlyExpensePoints(
    expenseTransactions: List<LedgerTransaction>,
    horizon: ChartTimeHorizon = ChartTimeHorizon.LAST_6_MONTHS,
    referenceTimeMillis: Long = System.currentTimeMillis()
): List<MonthlyExpensePoint> {
    val locale = Locale("es", "MX")
    val nowCal = Calendar.getInstance(locale).apply {
        timeInMillis = referenceTimeMillis
    }
    val currentYear = nowCal.get(Calendar.YEAR)
    val currentMonth = nowCal.get(Calendar.MONTH)

    val validExpenses = expenseTransactions.filter {
        it.type == TransactionType.EXPENSE.name && it.amount > 0.0
    }

    val groupedByMonth = mutableMapOf<String, MutableList<LedgerTransaction>>()
    val recordCal = Calendar.getInstance(locale)

    validExpenses.forEach { tx ->
        val ts = if (tx.dateMillis > 0L) tx.dateMillis else (tx.createdAt?.toDate()?.time ?: referenceTimeMillis)
        recordCal.timeInMillis = ts
        val y = recordCal.get(Calendar.YEAR)
        val m = recordCal.get(Calendar.MONTH)
        val key = String.format(Locale.US, "%04d-%02d", y, m + 1)
        groupedByMonth.getOrPut(key) { mutableListOf() }.add(tx)
    }

    val monthSequence = mutableListOf<Pair<Int, Int>>()
    when (horizon) {
        ChartTimeHorizon.LAST_6_MONTHS -> {
            val iterCal = Calendar.getInstance(locale).apply {
                set(Calendar.YEAR, currentYear)
                set(Calendar.MONTH, currentMonth)
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, -5)
            }
            repeat(6) {
                monthSequence.add(iterCal.get(Calendar.YEAR) to iterCal.get(Calendar.MONTH))
                iterCal.add(Calendar.MONTH, 1)
            }
        }
        ChartTimeHorizon.CURRENT_YEAR -> {
            val maxMonth = currentMonth.coerceAtLeast(5)
            for (m in 0..maxMonth) {
                monthSequence.add(currentYear to m)
            }
        }
        ChartTimeHorizon.ALL_TIME -> {
            if (validExpenses.isEmpty()) {
                val iterCal = Calendar.getInstance(locale).apply {
                    set(Calendar.YEAR, currentYear)
                    set(Calendar.MONTH, currentMonth)
                    set(Calendar.DAY_OF_MONTH, 1)
                    add(Calendar.MONTH, -5)
                }
                repeat(6) {
                    monthSequence.add(iterCal.get(Calendar.YEAR) to iterCal.get(Calendar.MONTH))
                    iterCal.add(Calendar.MONTH, 1)
                }
            } else {
                val minMillis = validExpenses.minOf { if (it.dateMillis > 0L) it.dateMillis else referenceTimeMillis }
                val maxMillis = max(validExpenses.maxOf { if (it.dateMillis > 0L) it.dateMillis else referenceTimeMillis }, referenceTimeMillis)

                val startCal = Calendar.getInstance(locale).apply {
                    timeInMillis = minMillis
                    set(Calendar.DAY_OF_MONTH, 1)
                }
                val endCal = Calendar.getInstance(locale).apply {
                    timeInMillis = maxMillis
                    set(Calendar.DAY_OF_MONTH, 1)
                }

                val monthsBetween =
                    (endCal.get(Calendar.YEAR) - startCal.get(Calendar.YEAR)) * 12 +
                        (endCal.get(Calendar.MONTH) - startCal.get(Calendar.MONTH)) + 1
                if (monthsBetween < 6) {
                    startCal.add(Calendar.MONTH, -(6 - monthsBetween))
                }

                val iterCal = startCal.clone() as Calendar
                var safetyCounter = 0
                while ((iterCal.before(endCal) || (
                        iterCal.get(Calendar.YEAR) == endCal.get(Calendar.YEAR) &&
                            iterCal.get(Calendar.MONTH) == endCal.get(Calendar.MONTH)
                        )) && safetyCounter < 60
                ) {
                    monthSequence.add(iterCal.get(Calendar.YEAR) to iterCal.get(Calendar.MONTH))
                    iterCal.add(Calendar.MONTH, 1)
                    safetyCounter++
                }
            }
        }
    }

    val rawPoints = monthSequence.map { (year, monthIdx) ->
        val key = String.format(Locale.US, "%04d-%02d", year, monthIdx + 1)
        val records = groupedByMonth[key].orEmpty()
        val totalExp = records.sumOf { it.amount }
        val paidExp = records.filter { it.paymentStatus == "PAID" }.sumOf { it.amount }
        val pendingExp = records.filter { it.paymentStatus == "PENDING" }.sumOf { it.amount }
        val shortName = SHORT_MONTH_NAMES_ES.getOrElse(monthIdx) { "Mes" }
        val fullName = "${FULL_MONTH_NAMES_ES.getOrElse(monthIdx) { "Mes" }} $year"

        MonthlyExpensePoint(
            yearMonthKey = key,
            year = year,
            monthIndex = monthIdx,
            monthShortName = shortName,
            monthFullName = fullName,
            totalExpense = totalExp,
            paidExpense = paidExp,
            pendingExpense = pendingExp,
            expenseCount = records.size
        )
    }

    return rawPoints.mapIndexed { index, point ->
        val prev = if (index > 0) rawPoints[index - 1] else null
        val growthPct = if (prev != null && prev.totalExpense > 0.0) {
            ((point.totalExpense - prev.totalExpense) / prev.totalExpense) * 100.0
        } else {
            null
        }
        point.copy(growthVsPreviousPercent = growthPct)
    }
}

