package com.example.ui.screens.summary

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.TerracottaExpense
import com.example.ui.theme.isDarkThemeActive
import com.example.ui.viewmodel.LedgerViewModel
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

object SummaryChartPalette {
    val income: Color
        @Composable get() = if (isDarkThemeActive) Color(0xFF34D399) else Color(0xFF059669)
    val expense: Color
        @Composable get() = if (isDarkThemeActive) Color(0xFFF87171) else TerracottaExpense
    val contribution: Color
        @Composable get() = if (isDarkThemeActive) Color(0xFF818CF8) else Color(0xFF4F46E5)
    val netLine: Color
        @Composable get() = if (isDarkThemeActive) Color(0xFF38BDF8) else Color(0xFF0284C7)
    val warning: Color
        @Composable get() = if (isDarkThemeActive) Color(0xFFFBBF24) else Color(0xFFD97706)

    @Composable
    fun categoricalSeries(): List<Color> = if (isDarkThemeActive) {
        listOf(
            Color(0xFF34D399),
            Color(0xFF38BDF8),
            Color(0xFF818CF8),
            Color(0xFFFBBF24),
            Color(0xFFF472B6),
            Color(0xFFFB923C),
            Color(0xFF2DD4BF)
        )
    } else {
        listOf(
            Color(0xFF059669),
            Color(0xFF0284C7),
            Color(0xFF4F46E5),
            Color(0xFFD97706),
            Color(0xFFBE185D),
            Color(0xFFEA580C),
            Color(0xFF0D9488)
        )
    }
}

/**
 * Animated radial gauge displaying the composite Financial Health Score (0-100).
 */
@Composable
fun FinancialHealthGauge(
    score: Int,
    statusLabel: String,
    modifier: Modifier = Modifier,
    sizeDp: Dp = 96.dp
) {
    var launched by remember { mutableStateOf(false) }
    LaunchedEffect(score) { launched = true }
    val animatedFraction by animateFloatAsState(
        targetValue = if (launched) (score.coerceIn(0, 100) / 100f) else 0f,
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "health_gauge_sweep"
    )
    val accentColor = when {
        score >= 80 -> Color(0xFF34D399)
        score >= 65 -> Color(0xFF38BDF8)
        score >= 45 -> Color(0xFFFBBF24)
        else -> Color(0xFFF87171)
    }

    Box(
        modifier = modifier.size(sizeDp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 9.dp.toPx()
            val inset = strokePx / 2f + 2.dp.toPx()
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val startAngle = 140f
            val totalSweep = 260f

            // Track
            drawArc(
                color = Color.White.copy(alpha = 0.16f),
                startAngle = startAngle,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            // Value arc
            val activeSweep = totalSweep * animatedFraction
            if (activeSweep > 1f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(accentColor.copy(alpha = 0.7f), accentColor, Color.White.copy(alpha = 0.95f), accentColor)
                    ),
                    startAngle = startAngle,
                    sweepAngle = activeSweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
                // Glowing tip dot
                val angleRad = ((startAngle + activeSweep) * PI / 180.0)
                val radius = arcSize.width / 2f
                val cx = center.x + (radius * cos(angleRad)).toFloat()
                val cy = center.y + (radius * sin(angleRad)).toFloat()
                drawCircle(
                    color = Color.White.copy(alpha = 0.32f),
                    radius = 7.dp.toPx(),
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = Color.White,
                    radius = 3.2.dp.toPx(),
                    center = Offset(cx, cy)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = score.toString(),
                style = MaterialTheme.typography.headlineMedium,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                fontWeight = FontWeight.SemiBold,
                color = accentColor
            )
        }
    }
}

/**
 * Compact inline sparkline used inside KPI bento cards.
 */
@Composable
fun MiniSparkline(
    values: List<Double>,
    color: Color,
    modifier: Modifier = Modifier
) {
    val clean = remember(values) {
        if (values.size >= 2) values else listOf(0.0, values.firstOrNull() ?: 0.0)
    }
    Canvas(modifier = modifier) {
        val maxV = clean.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
        val minV = clean.minOrNull()?.coerceAtMost(0.0) ?: 0.0
        val span = (maxV - minV).coerceAtLeast(1.0)
        val stepX = size.width / (clean.size - 1).coerceAtLeast(1)
        val path = Path()
        val fill = Path()
        clean.forEachIndexed { idx, v ->
            val x = idx * stepX
            val norm = ((v - minV) / span).toFloat().coerceIn(0f, 1f)
            val y = size.height - norm * (size.height - 4.dp.toPx()) - 2.dp.toPx()
            if (idx == 0) {
                path.moveTo(x, y)
                fill.moveTo(x, size.height)
                fill.lineTo(x, y)
            } else {
                val prevNorm = ((clean[idx - 1] - minV) / span).toFloat().coerceIn(0f, 1f)
                val prevY = size.height - prevNorm * (size.height - 4.dp.toPx()) - 2.dp.toPx()
                val prevX = (idx - 1) * stepX
                val cx1 = prevX + stepX * 0.45f
                val cx2 = x - stepX * 0.45f
                path.cubicTo(cx1, prevY, cx2, y, x, y)
                fill.cubicTo(cx1, prevY, cx2, y, x, y)
            }
        }
        fill.lineTo(size.width, size.height)
        fill.close()
        drawPath(
            path = fill,
            brush = Brush.verticalGradient(
                listOf(color.copy(alpha = 0.28f), color.copy(alpha = 0.01f))
            )
        )
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

enum class MultiSeriesChartMode(val label: String) {
    AREA("Área"),
    BAR("Barras")
}

/**
 * Interactive multi-series smooth area / grouped bar chart with tap & drag crosshair scrubbing.
 */
@Composable
fun InteractiveCashflowCanvas(
    buckets: List<SeriesPointBucket>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    displayMode: MultiSeriesChartMode,
    showIncome: Boolean,
    showExpense: Boolean,
    showContributions: Boolean,
    showNetOverlay: Boolean,
    modifier: Modifier = Modifier
) {
    val isDark = isDarkThemeActive
    val incomeColor = SummaryChartPalette.income
    val expenseColor = SummaryChartPalette.expense
    val contributionColor = SummaryChartPalette.contribution
    val netColor = SummaryChartPalette.netLine
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.35f else 0.55f)
    val axisLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val activeLabelColor = MaterialTheme.colorScheme.primary
    val surfaceColor = MaterialTheme.colorScheme.surface
    val textMeasurer = rememberTextMeasurer()

    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(buckets, displayMode) { ready = true }
    val animProgress by animateFloatAsState(
        targetValue = if (ready) 1f else 0f,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "cashflow_anim"
    )

    val maxRaw = remember(buckets, showIncome, showExpense, showContributions, showNetOverlay) {
        buckets.maxOfOrNull { b ->
            var m = 0.0
            if (showIncome) m = maxOf(m, b.income)
            if (showExpense) m = maxOf(m, b.expense)
            if (showContributions) m = maxOf(m, b.contributions)
            if (showNetOverlay) m = maxOf(m, abs(b.net))
            m
        } ?: 0.0
    }
    val yMax = remember(maxRaw) { SummaryAnalyticsEngine.calculateNiceCeiling(maxRaw) }
    val yTicks = remember(yMax) { (0..4).map { i -> (yMax / 4.0) * i } }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(226.dp)
            .testTag("summary_cashflow_canvas")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(buckets.size) {
                    if (buckets.isEmpty()) return@pointerInput
                    detectTapGestures { offset ->
                        val leftPad = 50.dp.toPx()
                        val rightPad = 14.dp.toPx()
                        val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                        val relX = (offset.x - leftPad).coerceIn(0f, plotW)
                        val idx = if (buckets.size > 1) {
                            (relX / (plotW / (buckets.size - 1))).roundToInt().coerceIn(0, buckets.size - 1)
                        } else 0
                        onSelectIndex(idx)
                    }
                }
                .pointerInput(buckets.size) {
                    if (buckets.isEmpty()) return@pointerInput
                    detectHorizontalDragGestures { change, _ ->
                        val leftPad = 50.dp.toPx()
                        val rightPad = 14.dp.toPx()
                        val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                        val relX = (change.position.x - leftPad).coerceIn(0f, plotW)
                        val idx = if (buckets.size > 1) {
                            (relX / (plotW / (buckets.size - 1))).roundToInt().coerceIn(0, buckets.size - 1)
                        } else 0
                        onSelectIndex(idx)
                    }
                }
        ) {
            val leftPad = 50.dp.toPx()
            val rightPad = 14.dp.toPx()
            val topPad = 14.dp.toPx()
            val bottomPad = 28.dp.toPx()
            val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
            val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
            val baselineY = topPad + plotH
            val dash = PathEffect.dashPathEffect(floatArrayOf(7f, 7f), 0f)

            yTicks.forEach { tick ->
                val ratio = if (yMax > 0.0) (tick / yMax).toFloat().coerceIn(0f, 1f) else 0f
                val y = baselineY - ratio * plotH
                drawLine(
                    color = gridColor,
                    start = Offset(leftPad, y),
                    end = Offset(leftPad + plotW, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = if (tick > 0.0) dash else null
                )
                val layout = textMeasurer.measure(
                    text = SummaryAnalyticsEngine.formatCompactCurrency(tick),
                    style = TextStyle(
                        fontSize = 10.sp,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Medium,
                        color = axisLabelColor
                    )
                )
                drawText(
                    textLayoutResult = layout,
                    topLeft = Offset(
                        x = (leftPad - layout.size.width - 6.dp.toPx()).coerceAtLeast(0f),
                        y = y - layout.size.height / 2f
                    )
                )
            }

            if (buckets.isEmpty()) return@Canvas
            val n = buckets.size
            val xCoords = (0 until n).map { i ->
                when {
                    n == 1 -> leftPad + plotW / 2f
                    displayMode == MultiSeriesChartMode.BAR -> {
                        val slot = plotW / n
                        leftPad + slot * i + slot / 2f
                    }
                    else -> leftPad + (plotW / (n - 1)) * i
                }
            }
            fun ys(sel: (SeriesPointBucket) -> Double): List<Float> = buckets.map { b ->
                val r = if (yMax > 0.0) (sel(b).coerceAtLeast(0.0) / yMax).toFloat().coerceIn(0f, 1f) else 0f
                baselineY - r * plotH * animProgress
            }

            val selIdx = selectedIndex.coerceIn(0, n - 1)
            val selX = xCoords[selIdx]
            drawLine(
                color = activeLabelColor.copy(alpha = 0.45f),
                start = Offset(selX, topPad),
                end = Offset(selX, baselineY),
                strokeWidth = 1.4.dp.toPx(),
                pathEffect = dash
            )

            if (displayMode == MultiSeriesChartMode.AREA) {
                fun drawCurve(yList: List<Float>, color: Color, fillTopAlpha: Float, dashed: Boolean = false) {
                    val strokePath = Path()
                    val fillPath = Path()
                    if (n == 1) {
                        drawLine(color, Offset(leftPad, yList[0]), Offset(leftPad + plotW, yList[0]), 2.5.dp.toPx())
                    } else {
                        strokePath.moveTo(xCoords[0], yList[0])
                        fillPath.moveTo(xCoords[0], baselineY)
                        fillPath.lineTo(xCoords[0], yList[0])
                        for (i in 0 until n - 1) {
                            val x0 = xCoords[i]; val y0 = yList[i]
                            val x1 = xCoords[i + 1]; val y1 = yList[i + 1]
                            val cx1 = x0 + (x1 - x0) * 0.45f
                            val cx2 = x1 - (x1 - x0) * 0.45f
                            strokePath.cubicTo(cx1, y0, cx2, y1, x1, y1)
                            fillPath.cubicTo(cx1, y0, cx2, y1, x1, y1)
                        }
                        fillPath.lineTo(xCoords[n - 1], baselineY)
                        fillPath.close()
                        if (!dashed) {
                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    listOf(color.copy(alpha = fillTopAlpha), color.copy(alpha = 0.01f)),
                                    startY = topPad,
                                    endY = baselineY
                                )
                            )
                        }
                        drawPath(
                            path = strokePath,
                            color = color,
                            style = Stroke(
                                width = if (dashed) 2.dp.toPx() else 2.5.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                                pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f) else null
                            )
                        )
                    }
                    for (i in 0 until n) {
                        val isSel = i == selIdx
                        if (isSel) {
                            drawCircle(color.copy(alpha = 0.25f), 8.dp.toPx(), Offset(xCoords[i], yList[i]))
                            drawCircle(surfaceColor, 5.dp.toPx(), Offset(xCoords[i], yList[i]))
                            drawCircle(color, 3.6.dp.toPx(), Offset(xCoords[i], yList[i]))
                        } else if (!dashed) {
                            drawCircle(surfaceColor, 3.dp.toPx(), Offset(xCoords[i], yList[i]))
                            drawCircle(color, 2.dp.toPx(), Offset(xCoords[i], yList[i]))
                        }
                    }
                }
                if (showContributions) drawCurve(ys { it.contributions }, contributionColor, if (isDark) 0.22f else 0.14f)
                if (showExpense) drawCurve(ys { it.expense }, expenseColor, if (isDark) 0.24f else 0.16f)
                if (showIncome) drawCurve(ys { it.income }, incomeColor, if (isDark) 0.30f else 0.20f)
                if (showNetOverlay) drawCurve(ys { it.net.coerceAtLeast(0.0) }, netColor, 0f, dashed = true)
            } else {
                val activeSeries = buildList {
                    if (showIncome) add(ys { it.income } to incomeColor)
                    if (showExpense) add(ys { it.expense } to expenseColor)
                    if (showContributions) add(ys { it.contributions } to contributionColor)
                }
                val sCount = activeSeries.size.coerceAtLeast(1)
                val slotW = plotW / n
                val groupW = (slotW * 0.80f).coerceAtMost(50.dp.toPx())
                val gap = 2.5.dp.toPx()
                val barW = ((groupW - gap * (sCount - 1)) / sCount).coerceIn(4.dp.toPx(), 18.dp.toPx())
                val totalW = barW * sCount + gap * (sCount - 1)

                for (i in 0 until n) {
                    val cx = xCoords[i]
                    if (i == selIdx) {
                        drawRoundRect(
                            color = activeLabelColor.copy(alpha = if (isDark) 0.12f else 0.08f),
                            topLeft = Offset(cx - groupW / 2f, topPad),
                            size = Size(groupW, plotH),
                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                        )
                    }
                    val startX = cx - totalW / 2f
                    activeSeries.forEachIndexed { sIdx, (yList, color) ->
                        val h = (baselineY - yList[i]).coerceAtLeast(3.dp.toPx())
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                listOf(
                                    color.copy(alpha = if (i == selIdx) 1f else 0.82f),
                                    color.copy(alpha = if (i == selIdx) 0.78f else 0.45f)
                                ),
                                startY = baselineY - h,
                                endY = baselineY
                            ),
                            topLeft = Offset(startX + sIdx * (barW + gap), baselineY - h),
                            size = Size(barW, h),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                }
            }

            val stride = when {
                n > 9 -> 2
                else -> 1
            }
            for (i in 0 until n) {
                val isSel = i == selIdx
                if (i % stride != 0 && !isSel && i != n - 1) continue
                val l = textMeasurer.measure(
                    text = buckets[i].shortLabel,
                    style = TextStyle(
                        fontSize = 10.sp,
                        fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.Medium,
                        color = if (isSel) activeLabelColor else axisLabelColor
                    )
                )
                val lx = (xCoords[i] - l.size.width / 2f)
                    .coerceIn(leftPad - 6.dp.toPx(), size.width - l.size.width)
                drawText(l, topLeft = Offset(lx, baselineY + 8.dp.toPx()))
            }
        }
    }
}

/**
 * Interactive accounting Waterfall / Bridge Chart showing how Income turns into Net Profit.
 */
@Composable
fun InteractiveWaterfallChart(
    steps: List<WaterfallStep>,
    modifier: Modifier = Modifier
) {
    val incomeColor = SummaryChartPalette.income
    val expenseColor = SummaryChartPalette.expense
    val netPositiveColor = SummaryChartPalette.netLine
    val mutedLine = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val valueColor = MaterialTheme.colorScheme.onSurface
    val textMeasurer = rememberTextMeasurer()

    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(steps) { ready = true }
    val anim by animateFloatAsState(
        targetValue = if (ready) 1f else 0f,
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "waterfall_anim"
    )

    if (steps.isEmpty()) return

    val computedBars = remember(steps) {
        var running = 0.0
        steps.map { step ->
            val start: Double
            val end: Double
            if (step.isTotal) {
                start = 0.0
                end = step.value
                running = step.value
            } else {
                start = running
                end = running - step.value
                running = end
            }
            Triple(step, start, end)
        }
    }

    val maxAbs = remember(computedBars) {
        val mx = computedBars.maxOfOrNull { maxOf(it.second, it.third, 0.0) } ?: 100.0
        SummaryAnalyticsEngine.calculateNiceCeiling(mx)
    }
    val minAbs = remember(computedBars) {
        val mn = computedBars.minOfOrNull { minOf(it.second, it.third, 0.0) } ?: 0.0
        if (mn < 0.0) -SummaryAnalyticsEngine.calculateNiceCeiling(abs(mn)) else 0.0
    }
    val span = (maxAbs - minAbs).coerceAtLeast(1.0)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(210.dp)
            .testTag("summary_waterfall_chart")
    ) {
        val topPad = 24.dp.toPx()
        val bottomPad = 30.dp.toPx()
        val sidePad = 8.dp.toPx()
        val plotW = (size.width - sidePad * 2f).coerceAtLeast(1f)
        val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

        fun valToY(v: Double): Float {
            val ratio = ((v - minAbs) / span).toFloat().coerceIn(0f, 1f)
            return topPad + plotH * (1f - ratio)
        }

        val zeroY = valToY(0.0)
        drawLine(
            color = mutedLine,
            start = Offset(sidePad, zeroY),
            end = Offset(size.width - sidePad, zeroY),
            strokeWidth = 1.dp.toPx()
        )

        val count = computedBars.size
        val slotW = plotW / count
        val barW = (slotW * 0.56f).coerceIn(22.dp.toPx(), 54.dp.toPx())
        val dash = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)

        computedBars.forEachIndexed { idx, (step, startVal, endVal) ->
            val centerX = sidePad + slotW * idx + slotW / 2f
            val yStart = valToY(startVal)
            val yEnd = valToY(endVal)
            val topY = minOf(yStart, yEnd)
            val botY = maxOf(yStart, yEnd)
            val rawH = (botY - topY).coerceAtLeast(4.dp.toPx())
            val animatedH = rawH * anim
            val drawTop = if (step.isTotal && step.value >= 0.0) botY - animatedH else topY

            val barColor = when {
                step.isTotal && idx == 0 -> incomeColor
                step.isTotal && step.value >= 0.0 -> netPositiveColor
                step.isTotal -> expenseColor
                else -> expenseColor.copy(alpha = 0.85f)
            }

            // Connector dashed line to next bar
            if (idx < count - 1) {
                val nextCenterX = sidePad + slotW * (idx + 1) + slotW / 2f
                val connY = valToY(endVal)
                drawLine(
                    color = mutedLine,
                    start = Offset(centerX + barW / 2f, connY),
                    end = Offset(nextCenterX - barW / 2f, connY),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dash
                )
            }

            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(barColor, barColor.copy(alpha = 0.72f)),
                    startY = drawTop,
                    endY = drawTop + animatedH
                ),
                topLeft = Offset(centerX - barW / 2f, drawTop),
                size = Size(barW, animatedH),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )

            val amtText = (if (!step.isTotal && step.isNegative) "-" else "") +
                SummaryAnalyticsEngine.formatCompactCurrency(step.value)
            val amtLayout = textMeasurer.measure(
                text = amtText,
                style = TextStyle(
                    fontSize = 10.sp,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    color = valueColor
                )
            )
            drawText(
                amtLayout,
                topLeft = Offset(
                    x = (centerX - amtLayout.size.width / 2f).coerceIn(0f, size.width - amtLayout.size.width),
                    y = (drawTop - amtLayout.size.height - 4.dp.toPx()).coerceAtLeast(0f)
                )
            )

            val nameLayout = textMeasurer.measure(
                text = step.label,
                style = TextStyle(
                    fontSize = 10.sp,
                    fontWeight = if (step.isTotal) FontWeight.Bold else FontWeight.Medium,
                    color = if (step.isTotal) valueColor else labelColor
                )
            )
            drawText(
                nameLayout,
                topLeft = Offset(
                    x = (centerX - nameLayout.size.width / 2f).coerceIn(0f, size.width - nameLayout.size.width),
                    y = size.height - bottomPad + 8.dp.toPx()
                )
            )
        }
    }
}

/**
 * Interactive thick-ring Donut Chart with slice tap selection and center KPI readout.
 */
@Composable
fun InteractiveDonutChart(
    items: List<CategoryBreakdownItem>,
    totalAmount: Double,
    centerTitle: String,
    modifier: Modifier = Modifier,
    colors: List<Color> = SummaryChartPalette.categoricalSeries()
) {
    var selectedIdx by remember(items) { mutableIntStateOf(-1) }
    val safeSelected = if (selectedIdx in items.indices) selectedIdx else -1
    val activeItem = if (safeSelected >= 0) items[safeSelected] else null

    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(items) { ready = true }
    val sweepAnim by animateFloatAsState(
        targetValue = if (ready) 1f else 0f,
        animationSpec = tween(700, easing = FastOutSlowInEasing),
        label = "donut_sweep"
    )

    val displayedItems = remember(items) { items.take(6) }
    val sliceTotal = remember(displayedItems) { displayedItems.sumOf { it.amount }.coerceAtLeast(0.01) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(196.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .size(184.dp)
                    .pointerInput(displayedItems) {
                        detectTapGestures { offset ->
                            val dx = offset.x - size.width / 2f
                            val dy = offset.y - size.height / 2f
                            val dist = kotlin.math.sqrt(dx * dx + dy * dy)
                            val radius = size.width / 2f
                            if (dist < radius * 0.42f || dist > radius) {
                                selectedIdx = -1
                                return@detectTapGestures
                            }
                            var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                            angle = (angle + 90f + 360f) % 360f
                            var acc = 0f
                            displayedItems.forEachIndexed { idx, item ->
                                val sweep = ((item.amount / sliceTotal) * 360.0).toFloat()
                                if (angle in acc..(acc + sweep)) {
                                    selectedIdx = if (selectedIdx == idx) -1 else idx
                                    return@detectTapGestures
                                }
                                acc += sweep
                            }
                        }
                    }
            ) {
                val baseStroke = 26.dp.toPx()
                val pad = 16.dp.toPx()
                val diameter = size.minDimension - pad * 2f
                var startAngle = -90f
                val gap = if (displayedItems.size > 1) 2.5f else 0f

                displayedItems.forEachIndexed { idx, item ->
                    val fraction = (item.amount / sliceTotal).toFloat().coerceIn(0f, 1f)
                    val fullSweep = (fraction * 360f - gap).coerceAtLeast(1f) * sweepAnim
                    val isSelected = idx == safeSelected
                    val strokeW = if (isSelected) baseStroke + 6.dp.toPx() else baseStroke
                    val sliceColor = colors[idx % colors.size].copy(
                        alpha = if (safeSelected == -1 || isSelected) 1f else 0.35f
                    )
                    drawArc(
                        color = sliceColor,
                        startAngle = startAngle,
                        sweepAngle = fullSweep,
                        useCenter = false,
                        topLeft = Offset(pad, pad),
                        size = Size(diameter, diameter),
                        style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                    )
                    startAngle += fraction * 360f
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = activeItem?.name ?: centerTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
                Text(
                    text = SummaryAnalyticsEngine.formatCompactCurrency(activeItem?.amount ?: totalAmount),
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (activeItem != null) colors[safeSelected % colors.size] else MaterialTheme.colorScheme.onSurface
                )
                if (activeItem != null) {
                    Text(
                        text = "${(activeItem.shareFraction * 100f).roundToInt()}% del total",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Interactive Legend Chips Grid
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            displayedItems.forEachIndexed { idx, item ->
                val isSelected = idx == safeSelected
                val color = colors[idx % colors.size]
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) color.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f),
                    border = if (isSelected) BorderStroke(1.dp, color.copy(alpha = 0.55f)) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { selectedIdx = if (isSelected) -1 else idx }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(color)
                            )
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${(item.shareFraction * 100f).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "$${LedgerViewModel.formatAmount(item.amount)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Day-of-week activity bar chart (Lunes..Domingo) highlighting peak income day.
 */
@Composable
fun DayOfWeekActivityChart(
    weekdays: List<WeekdayActivityBucket>,
    modifier: Modifier = Modifier
) {
    val incomeColor = SummaryChartPalette.income
    val expenseColor = SummaryChartPalette.expense
    val axisColor = MaterialTheme.colorScheme.onSurfaceVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val textMeasurer = rememberTextMeasurer()

    var selectedIdx by remember(weekdays) {
        mutableIntStateOf(weekdays.maxByOrNull { it.income }?.dayIndex ?: 0)
    }
    val activeDay = weekdays.getOrNull(selectedIdx)
    val maxVal = remember(weekdays) {
        SummaryAnalyticsEngine.calculateNiceCeiling(
            weekdays.maxOfOrNull { maxOf(it.income, it.expense) } ?: 100.0
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (activeDay != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = activeDay.fullLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "+${SummaryAnalyticsEngine.formatCompactCurrency(activeDay.income)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = incomeColor
                    )
                    Text(
                        text = "-${SummaryAnalyticsEngine.formatCompactCurrency(activeDay.expense)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = expenseColor
                    )
                }
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .pointerInput(weekdays.size) {
                    detectTapGestures { offset ->
                        val slot = size.width / 7f
                        selectedIdx = (offset.x / slot).toInt().coerceIn(0, 6)
                    }
                }
                .testTag("summary_weekday_chart")
        ) {
            val topPad = 10.dp.toPx()
            val botPad = 24.dp.toPx()
            val plotH = (size.height - topPad - botPad).coerceAtLeast(1f)
            val baselineY = topPad + plotH
            val slotW = size.width / 7f
            val barW = (slotW * 0.28f).coerceIn(7.dp.toPx(), 15.dp.toPx())
            val gap = 3.dp.toPx()

            weekdays.forEachIndexed { idx, bucket ->
                val cx = slotW * idx + slotW / 2f
                val isSel = idx == selectedIdx
                if (isSel) {
                    drawRoundRect(
                        color = primaryColor.copy(alpha = 0.09f),
                        topLeft = Offset(cx - slotW * 0.42f, topPad),
                        size = Size(slotW * 0.84f, plotH),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                    )
                }
                val incH = ((bucket.income / maxVal).toFloat().coerceIn(0f, 1f) * plotH).coerceAtLeast(if (bucket.income > 0) 4.dp.toPx() else 2.dp.toPx())
                val expH = ((bucket.expense / maxVal).toFloat().coerceIn(0f, 1f) * plotH).coerceAtLeast(if (bucket.expense > 0) 4.dp.toPx() else 2.dp.toPx())

                drawRoundRect(
                    color = incomeColor.copy(alpha = if (isSel) 1f else 0.7f),
                    topLeft = Offset(cx - barW - gap / 2f, baselineY - incH),
                    size = Size(barW, incH),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
                drawRoundRect(
                    color = expenseColor.copy(alpha = if (isSel) 1f else 0.65f),
                    topLeft = Offset(cx + gap / 2f, baselineY - expH),
                    size = Size(barW, expH),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )

                val l = textMeasurer.measure(
                    text = bucket.shortLabel,
                    style = TextStyle(
                        fontSize = 10.sp,
                        fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.Medium,
                        color = if (isSel) primaryColor else axisColor
                    )
                )
                drawText(l, topLeft = Offset(cx - l.size.width / 2f, baselineY + 6.dp.toPx()))
            }
        }
    }
}

/**
 * Stacked horizontal bar showing liquidity allocation vs obligations.
 */
@Composable
fun StackedProportionBar(
    segments: List<Pair<Double, Color>>,
    modifier: Modifier = Modifier,
    height: Dp = 12.dp
) {
    val total = segments.sumOf { it.first.coerceAtLeast(0.0) }.coerceAtLeast(0.01)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(height / 2))
    ) {
        drawRect(color = trackColor)
        var x = 0f
        segments.forEach { (value, color) ->
            if (value > 0.0) {
                val w = ((value / total) * size.width).toFloat()
                drawRect(color = color, topLeft = Offset(x, 0f), size = Size(w, size.height))
                x += w
            }
        }
    }
}

@Composable
fun DeltaTrendBadge(
    deltaPercent: Double?,
    invertColorMeaning: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (deltaPercent == null) return
    val isUp = deltaPercent >= 0.0
    val isGood = if (invertColorMeaning) !isUp else isUp
    val color = when {
        abs(deltaPercent) < 0.5 -> MaterialTheme.colorScheme.onSurfaceVariant
        isGood -> SummaryChartPalette.income
        else -> SummaryChartPalette.expense
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.14f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${if (isUp) "▲" else "▼"} ${String.format(java.util.Locale.US, "%.1f", abs(deltaPercent))}%",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1
            )
        }
    }
}
