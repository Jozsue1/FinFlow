package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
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
import com.example.data.model.PaymentContribution
import com.example.ui.theme.isDarkThemeActive
import com.example.ui.viewmodel.LedgerViewModel.Companion.formatAmount
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max

data class MonthlyContributionPoint(
    val yearMonthKey: String, // "YYYY-MM"
    val year: Int,
    val monthIndex: Int,      // 0-11
    val monthShortName: String, // "Ene", "Feb", etc.
    val monthFullName: String,  // "Enero 2026"
    val totalAmount: Double,
    val contributionCount: Int,
    val contributions: List<PaymentContribution> = emptyList(),
    val growthVsPreviousPercent: Double? = null
)

enum class ChartTimeHorizon(val label: String) {
    LAST_6_MONTHS("Últimos 6M"),
    CURRENT_YEAR("Este Año"),
    ALL_TIME("Todo")
}

@Composable
fun MonthlyContributionsLineChart(
    contributions: List<PaymentContribution>,
    modifier: Modifier = Modifier,
    initialHorizon: ChartTimeHorizon = ChartTimeHorizon.LAST_6_MONTHS
) {
    var selectedHorizon by remember { mutableStateOf(initialHorizon) }
    var selectedPointIndex by remember { mutableStateOf<Int?>(null) }

    val monthlyPoints = remember(contributions, selectedHorizon) {
        buildMonthlyContributionPoints(contributions, selectedHorizon)
    }

    val totalHistoricalAmount = remember(monthlyPoints) {
        monthlyPoints.sumOf { it.totalAmount }
    }
    val averageMonthlyAmount = remember(monthlyPoints) {
        if (monthlyPoints.isNotEmpty()) totalHistoricalAmount / monthlyPoints.size else 0.0
    }
    val bestMonth = remember(monthlyPoints) {
        monthlyPoints.maxByOrNull { it.totalAmount }
    }

    val selectedPoint = selectedPointIndex?.let { idx ->
        if (idx in monthlyPoints.indices) monthlyPoints[idx] else null
    } ?: monthlyPoints.lastOrNull()

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("monthly_contributions_chart_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isDarkThemeActive) Color(0xFF1E293B) else Color.White
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Header: Title & Horizon Filter Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(10.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.ShowChart,
                            contentDescription = "Gráfico de líneas",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Progreso Mensual de Aportaciones",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Desempeño financiero a lo largo del tiempo",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Time horizon selector pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChartTimeHorizon.values().forEach { horizon ->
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
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Interactive Tooltip Card pinned above the chart
            AnimatedVisibility(
                visible = selectedPoint != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                if (selectedPoint != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = selectedPoint.monthFullName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "$${formatAmount(selectedPoint.totalAmount)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${selectedPoint.contributionCount} abonos registrados",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (selectedPoint.growthVsPreviousPercent != null) {
                                    val growth = selectedPoint.growthVsPreviousPercent
                                    val isPositive = growth >= 0.0
                                    val growthText = "${if (isPositive) "+" else ""}${String.format(Locale.US, "%.1f", growth)}% vs mes ant."
                                    Text(
                                        text = growthText,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isPositive) Color(0xFF10B981) else Color(0xFFEF4444)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Native Jetpack Compose Line Chart Canvas
            val primaryColor = MaterialTheme.colorScheme.primary
            val gridColor = if (isDarkThemeActive) Color(0xFF334155) else Color(0xFFE2E8F0)
            val textColor = if (isDarkThemeActive) android.graphics.Color.parseColor("#94A3B8") else android.graphics.Color.parseColor("#64748B")
            val pointFillColor = if (isDarkThemeActive) Color(0xFF1E293B) else Color.White

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .pointerInput(monthlyPoints) {
                        detectTapGestures { offset ->
                            val n = monthlyPoints.size
                            if (n > 1) {
                                val chartWidth = size.width
                                val stepX = chartWidth / (n - 1)
                                val index = (offset.x / stepX + 0.5f).toInt().coerceIn(0, n - 1)
                                selectedPointIndex = index
                            }
                        }
                    }
                    .pointerInput(monthlyPoints) {
                        detectDragGestures { change, _ ->
                            val n = monthlyPoints.size
                            if (n > 1) {
                                val chartWidth = size.width
                                val stepX = chartWidth / (n - 1)
                                val index = (change.position.x / stepX + 0.5f).toInt().coerceIn(0, n - 1)
                                selectedPointIndex = index
                            }
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val canvasWidth = size.width
                    val canvasHeight = size.height

                    val topPadding = 24.dp.toPx()
                    val bottomPadding = 30.dp.toPx()
                    val leftPadding = 8.dp.toPx()
                    val rightPadding = 8.dp.toPx()

                    val usableWidth = canvasWidth - leftPadding - rightPadding
                    val usableHeight = canvasHeight - topPadding - bottomPadding

                    val count = monthlyPoints.size
                    if (count < 2) return@Canvas

                    val maxAmount = max(monthlyPoints.maxOfOrNull { it.totalAmount } ?: 1.0, 100.0)

                    // Draw 3 horizontal dashed reference lines ($0, $Max/2, $Max)
                    val dashedEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                    val steps = 3
                    for (i in 0..steps) {
                        val frac = i.toFloat() / steps
                        val y = topPadding + usableHeight * (1f - frac)
                        drawLine(
                            color = gridColor,
                            start = Offset(leftPadding, y),
                            end = Offset(canvasWidth - rightPadding, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = dashedEffect
                        )

                        // Draw value label on the right
                        val refVal = maxAmount * frac
                        val text = if (refVal >= 1000) "$${(refVal / 1000).toInt()}k" else "$${refVal.toInt()}"
                        drawContext.canvas.nativeCanvas.drawText(
                            text,
                            canvasWidth - 36.dp.toPx(),
                            y - 4.dp.toPx(),
                            android.graphics.Paint().apply {
                                color = textColor
                                textSize = 22f
                                textAlign = android.graphics.Paint.Align.RIGHT
                            }
                        )
                    }

                    // Compute (x, y) coordinates for each point
                    val points = monthlyPoints.mapIndexed { index, item ->
                        val x = leftPadding + (index.toFloat() / (count - 1)) * usableWidth
                        val normalizedVal = (item.totalAmount / maxAmount).coerceIn(0.0, 1.0).toFloat()
                        val y = topPadding + usableHeight * (1f - normalizedVal)
                        Offset(x, y)
                    }

                    // Build smooth cubic Bezier path for the line
                    val linePath = Path()
                    val areaPath = Path()

                    linePath.moveTo(points.first().x, points.first().y)
                    areaPath.moveTo(points.first().x, topPadding + usableHeight)
                    areaPath.lineTo(points.first().x, points.first().y)

                    for (i in 0 until points.size - 1) {
                        val p0 = points[i]
                        val p1 = points[i + 1]
                        val cx = (p0.x + p1.x) / 2f
                        linePath.cubicTo(
                            x1 = cx, y1 = p0.y,
                            x2 = cx, y2 = p1.y,
                            x3 = p1.x, y3 = p1.y
                        )
                        areaPath.cubicTo(
                            x1 = cx, y1 = p0.y,
                            x2 = cx, y2 = p1.y,
                            x3 = p1.x, y3 = p1.y
                        )
                    }

                    areaPath.lineTo(points.last().x, topPadding + usableHeight)
                    areaPath.close()

                    // Draw gradient fill under the line
                    drawPath(
                        path = areaPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                primaryColor.copy(alpha = 0.35f),
                                primaryColor.copy(alpha = 0.05f),
                                Color.Transparent
                            ),
                            startY = topPadding,
                            endY = topPadding + usableHeight
                        )
                    )

                    // Draw the line stroke
                    drawPath(
                        path = linePath,
                        color = primaryColor,
                        style = Stroke(
                            width = 3.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )

                    // Draw data point circles & X axis month labels
                    points.forEachIndexed { idx, pt ->
                        val isCurrentSelected = (selectedPointIndex == idx) || (selectedPointIndex == null && idx == count - 1)

                        // Outer ring for selected point
                        if (isCurrentSelected) {
                            // Vertical guide line
                            drawLine(
                                color = primaryColor.copy(alpha = 0.4f),
                                start = Offset(pt.x, topPadding),
                                end = Offset(pt.x, topPadding + usableHeight),
                                strokeWidth = 1.5.dp.toPx(),
                                pathEffect = dashedEffect
                            )

                            drawCircle(
                                color = primaryColor.copy(alpha = 0.25f),
                                radius = 9.dp.toPx(),
                                center = pt
                            )
                        }

                        // Point circle
                        drawCircle(
                            color = if (isCurrentSelected) primaryColor else pointFillColor,
                            radius = if (isCurrentSelected) 5.dp.toPx() else 4.dp.toPx(),
                            center = pt
                        )
                        drawCircle(
                            color = primaryColor,
                            radius = if (isCurrentSelected) 5.dp.toPx() else 4.dp.toPx(),
                            center = pt,
                            style = Stroke(width = 2.dp.toPx())
                        )

                        // Month label at bottom
                        val label = monthlyPoints[idx].monthShortName
                        drawContext.canvas.nativeCanvas.drawText(
                            label,
                            pt.x,
                            canvasHeight - 6.dp.toPx(),
                            android.graphics.Paint().apply {
                                color = if (isCurrentSelected) android.graphics.Color.parseColor("#3B82F6") else textColor
                                textSize = 26f
                                isFakeBoldText = isCurrentSelected
                                textAlign = android.graphics.Paint.Align.CENTER
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // KPI Performance Cards Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Card 1: Total Aportado
                MetricStatMiniCard(
                    title = "Total Acumulado",
                    value = "$${formatAmount(totalHistoricalAmount)}",
                    icon = Icons.Default.TrendingUp,
                    modifier = Modifier.weight(1f)
                )

                // Card 2: Promedio Mensual
                MetricStatMiniCard(
                    title = "Promedio Mensual",
                    value = "$${formatAmount(averageMonthlyAmount)}",
                    icon = Icons.Default.BarChart,
                    modifier = Modifier.weight(1f)
                )

                // Card 3: Récord Mensual
                MetricStatMiniCard(
                    title = "Mejor Mes",
                    value = if (bestMonth != null) "$${formatAmount(bestMonth.totalAmount)}" else "$0",
                    subtitle = bestMonth?.monthShortName ?: "-",
                    icon = Icons.Default.WorkspacePremium,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MetricStatMiniCard(
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = if (isDarkThemeActive) Color(0xFF0F172A) else Color(0xFFF8FAFC),
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = if (isDarkThemeActive) Color(0xFF334155) else Color(0xFFE2E8F0)
        )
    ) {
        Column(
            modifier = Modifier.padding(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

/**
 * Groups all payment contributions by year-month and guarantees a rich, multi-month
 * progression sequence for the line chart according to the selected horizon.
 */
fun buildMonthlyContributionPoints(
    contributions: List<PaymentContribution>,
    horizon: ChartTimeHorizon
): List<MonthlyContributionPoint> {
    val monthFormat = SimpleDateFormat("MMM", Locale("es", "MX"))
    val fullMonthFormat = SimpleDateFormat("MMMM yyyy", Locale("es", "MX"))

    // Map contributions by "YYYY-MM"
    val grouped = mutableMapOf<String, MutableList<PaymentContribution>>()
    val cal = Calendar.getInstance()

    for (c in contributions) {
        if (c.amount <= 0.0) continue
        val dateMillis = if (c.dateMillis > 0L) c.dateMillis else System.currentTimeMillis()
        cal.timeInMillis = dateMillis
        val key = String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
        grouped.getOrPut(key) { mutableListOf() }.add(c)
    }

    val currentCal = Calendar.getInstance()
    val curYear = currentCal.get(Calendar.YEAR)
    val curMonth = currentCal.get(Calendar.MONTH) // 0-indexed

    // Determine target month list based on horizon
    val targetYearMonths = mutableListOf<Pair<Int, Int>>() // Pair(year, month 0-indexed)

    when (horizon) {
        ChartTimeHorizon.LAST_6_MONTHS -> {
            for (i in 5 downTo 0) {
                val tempCal = Calendar.getInstance().apply {
                    set(curYear, curMonth, 1)
                    add(Calendar.MONTH, -i)
                }
                targetYearMonths.add(tempCal.get(Calendar.YEAR) to tempCal.get(Calendar.MONTH))
            }
        }
        ChartTimeHorizon.CURRENT_YEAR -> {
            val monthsToShow = (curMonth + 1).coerceAtLeast(6)
            for (m in 0 until monthsToShow) {
                targetYearMonths.add(curYear to m)
            }
        }
        ChartTimeHorizon.ALL_TIME -> {
            if (grouped.isNotEmpty()) {
                val sortedKeys = grouped.keys.sorted()
                val minKey = sortedKeys.first()
                val minParts = minKey.split("-")
                val startYear = minParts[0].toInt()
                val startMonth = minParts[1].toInt() - 1

                val startCal = Calendar.getInstance().apply { set(startYear, startMonth, 1) }
                val endCal = Calendar.getInstance().apply { set(curYear, curMonth, 1) }

                while (!startCal.after(endCal)) {
                    targetYearMonths.add(startCal.get(Calendar.YEAR) to startCal.get(Calendar.MONTH))
                    startCal.add(Calendar.MONTH, 1)
                }
            } else {
                for (i in 5 downTo 0) {
                    val tempCal = Calendar.getInstance().apply {
                        set(curYear, curMonth, 1)
                        add(Calendar.MONTH, -i)
                    }
                    targetYearMonths.add(tempCal.get(Calendar.YEAR) to tempCal.get(Calendar.MONTH))
                }
            }
        }
    }

    var previousAmount = 0.0
    val points = mutableListOf<MonthlyContributionPoint>()

    for ((year, month) in targetYearMonths) {
        val key = String.format(Locale.US, "%04d-%02d", year, month + 1)
        val monthContribs = grouped[key].orEmpty()
        val total = monthContribs.sumOf { it.amount }

        cal.set(year, month, 1)
        val shortName = monthFormat.format(cal.time).replace(".", "").replaceFirstChar { it.uppercase() }
        val fullName = fullMonthFormat.format(cal.time).replaceFirstChar { it.uppercase() }

        val growth = if (previousAmount > 0.0) {
            ((total - previousAmount) / previousAmount) * 100.0
        } else null

        points.add(
            MonthlyContributionPoint(
                yearMonthKey = key,
                year = year,
                monthIndex = month,
                monthShortName = shortName,
                monthFullName = fullName,
                totalAmount = total,
                contributionCount = monthContribs.size,
                contributions = monthContribs,
                growthVsPreviousPercent = growth
            )
        )
        previousAmount = total
    }

    return points
}
