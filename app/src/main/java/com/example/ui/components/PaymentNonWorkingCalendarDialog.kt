package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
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
import com.example.data.model.PaymentPlan
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.isDarkThemeActive
import com.example.ui.viewmodel.LedgerViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val NonWorkingAmber = Color(0xFFD97706)
private val NonWorkingAmberBright = Color(0xFFF59E0B)
private val NonWorkingAmberDeep = Color(0xFF92400E)
private val WorkingEmerald = Color(0xFF10B981)

private data class CalendarDayCellModel(
    val dateKey: String,
    val dayOfMonth: Int,
    val dayOfWeek: Int,
    val isCurrentMonth: Boolean,
    val isToday: Boolean,
    val isSunday: Boolean,
    val isPast: Boolean,
    val hasDuePlan: Boolean
)

private data class CurrentWeekDayPillModel(
    val dateKey: String,
    val shortDayName: String,
    val dayOfMonth: Int,
    val isToday: Boolean,
    val isPast: Boolean,
    val hasDuePlan: Boolean
)

/**
 * Interactive calendar modal allowing the user to mark or unmark non-working days
 * ("días inhábiles sin ingresos") so that Payment Plan daily savings targets recalculate
 * automatically based strictly on working days with income.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PaymentNonWorkingCalendarDialog(
    nonWorkingDateKeys: Set<String>,
    todaySuggestedTotal: Double,
    dueDateKeys: Set<String>,
    onToggleDateKey: (String) -> Unit,
    onClearDateKeys: (Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = isDarkThemeActive
    val haptic = LocalHapticFeedback.current
    val localeEs = remember { Locale("es", "MX") }

    val todayMillis = remember { PaymentPlan.startOfDayMillis(System.currentTimeMillis()) }
    val todayKey = remember(todayMillis) { PaymentPlan.dateKeyForMillis(todayMillis) }
    val initialCal = remember(todayMillis) { Calendar.getInstance().apply { timeInMillis = todayMillis } }
    var displayedYear by remember { mutableIntStateOf(initialCal.get(Calendar.YEAR)) }
    var displayedMonth by remember { mutableIntStateOf(initialCal.get(Calendar.MONTH)) }

    val isTodayMarkedNonWorking = todayKey in nonWorkingDateKeys

    val currentWeekDays = remember(todayMillis, dueDateKeys) {
        val mondayCal = Calendar.getInstance().apply {
            firstDayOfWeek = Calendar.MONDAY
            timeInMillis = todayMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            val dow = get(Calendar.DAY_OF_WEEK)
            val diff = if (dow == Calendar.SUNDAY) -6 else (Calendar.MONDAY - dow)
            add(Calendar.DAY_OF_YEAR, diff)
        }
        val names = listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb")
        (0..5).map { offset ->
            val cal = (mondayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }
            val key = PaymentPlan.dateKeyForMillis(cal.timeInMillis)
            CurrentWeekDayPillModel(
                dateKey = key,
                shortDayName = names[offset],
                dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
                isToday = key == todayKey,
                isPast = cal.timeInMillis < todayMillis,
                hasDuePlan = key in dueDateKeys
            )
        }
    }

    val thisWeekNonWorkingKeys = remember(currentWeekDays, nonWorkingDateKeys) {
        currentWeekDays.map { it.dateKey }.filter { it in nonWorkingDateKeys }.toSet()
    }
    val remainingWorkingDaysThisWeek = remember(currentWeekDays, nonWorkingDateKeys) {
        currentWeekDays.count { !it.isPast && it.dateKey !in nonWorkingDateKeys }
    }

    val upcomingNonWorkingKeys = remember(nonWorkingDateKeys, todayKey) {
        nonWorkingDateKeys
            .filter { it >= todayKey }
            .sorted()
    }

    val monthTitle = remember(displayedYear, displayedMonth) {
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, displayedYear)
            set(Calendar.MONTH, displayedMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val fmt = SimpleDateFormat("MMMM yyyy", localeEs)
        fmt.format(cal.time).replaceFirstChar { it.titlecase(localeEs) }
    }

    val monthGridCells = remember(displayedYear, displayedMonth, todayKey, todayMillis, dueDateKeys) {
        val firstOfMonth = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, displayedYear)
            set(Calendar.MONTH, displayedMonth)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val daysInMonth = firstOfMonth.getActualMaximum(Calendar.DAY_OF_MONTH)
        // Monday = 0, Tuesday = 1, ..., Sunday = 6
        val firstDow = firstOfMonth.get(Calendar.DAY_OF_WEEK)
        val leadingEmpty = if (firstDow == Calendar.SUNDAY) 6 else (firstDow - Calendar.MONDAY)

        val cells = mutableListOf<CalendarDayCellModel?>()
        repeat(leadingEmpty) { cells.add(null) }

        val iter = firstOfMonth.clone() as Calendar
        for (day in 1..daysInMonth) {
            val cellMillis = iter.timeInMillis
            val key = PaymentPlan.dateKeyForMillis(cellMillis)
            val dow = iter.get(Calendar.DAY_OF_WEEK)
            cells.add(
                CalendarDayCellModel(
                    dateKey = key,
                    dayOfMonth = day,
                    dayOfWeek = dow,
                    isCurrentMonth = true,
                    isToday = key == todayKey,
                    isSunday = dow == Calendar.SUNDAY,
                    isPast = cellMillis < todayMillis,
                    hasDuePlan = key in dueDateKeys
                )
            )
            iter.add(Calendar.DAY_OF_YEAR, 1)
        }
        while (cells.size % 7 != 0) {
            cells.add(null)
        }
        cells
    }

    val chipDateFormatter = remember { SimpleDateFormat("EEE d MMM", localeEs) }

    SafeModalDialog(
        onDismissRequest = onDismiss,
        maxWidth = 540.dp
    ) { maxAvailableHeight ->
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxAvailableHeight)
                .testTag("payment_non_working_calendar_dialog"),
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            border = BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 10.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = if (isDark) {
                                    listOf(Color(0xFF1E293B), Color(0xFF0F172A))
                                } else {
                                    listOf(Color(0xFFFFFBEB), Color(0xFFFEF3C7).copy(alpha = 0.55f))
                                }
                            )
                        )
                        .padding(start = 18.dp, end = 8.dp, top = 14.dp, bottom = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = NonWorkingAmber.copy(alpha = if (isDark) 0.24f else 0.16f),
                                border = BorderStroke(1.dp, NonWorkingAmberBright.copy(alpha = 0.45f)),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.EventBusy,
                                        contentDescription = "Calendario de días inhábiles",
                                        tint = if (isDark) NonWorkingAmberBright else NonWorkingAmberDeep,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Días inhábiles",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Marca los días sin ingresos para ajustar el aporte diario",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("close_non_working_calendar_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Cerrar calendario",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Scrollable Body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 1. Live Impact Banner
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (isTodayMarkedNonWorking) {
                            NonWorkingAmber.copy(alpha = if (isDark) 0.18f else 0.12f)
                        } else {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.35f else 0.48f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isTodayMarkedNonWorking) {
                                NonWorkingAmberBright.copy(alpha = 0.5f)
                            } else {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("calendar_live_impact_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = if (isTodayMarkedNonWorking) {
                                        "HOY MARCADO INHÁBIL"
                                    } else {
                                        "APORTE DE HOY ACTUALIZADO"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp,
                                    color = if (isTodayMarkedNonWorking) {
                                        if (isDark) NonWorkingAmberBright else NonWorkingAmberDeep
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                )
                                Text(
                                    text = if (thisWeekNonWorkingKeys.isEmpty()) {
                                        "$remainingWorkingDaysThisWeek días con ingresos restantes esta semana"
                                    } else {
                                        val offCount = thisWeekNonWorkingKeys.size
                                        val offLabel = if (offCount == 1) "1 inhábil" else "$offCount inhábiles"
                                        "$remainingWorkingDaysThisWeek hábiles restantes • $offLabel esta semana"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            AnimatedContent(
                                targetState = todaySuggestedTotal,
                                transitionSpec = { fadeIn() togetherWith fadeOut() },
                                label = "calendar_live_daily_amount"
                            ) { amount ->
                                Text(
                                    text = "$${LedgerViewModel.formatAmount(amount)}",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = JetBrainsMonoFamily
                                    ),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isTodayMarkedNonWorking) {
                                        if (isDark) NonWorkingAmberBright else NonWorkingAmberDeep
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.testTag("calendar_live_today_suggested_text")
                                )
                            }
                        }
                    }

                    // 2. Quick 1-Tap Strip: Current Week (Mon - Sat)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "ESTA SEMANA (TOQUE RÁPIDO)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (thisWeekNonWorkingKeys.isNotEmpty()) {
                                TextButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onClearDateKeys(thisWeekNonWorkingKeys)
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.testTag("clear_this_week_non_working_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Restore,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Restaurar",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            currentWeekDays.forEach { dayItem ->
                                val isOff = dayItem.dateKey in nonWorkingDateKeys
                                val popScale by animateFloatAsState(
                                    targetValue = if (isOff) 0.96f else 1f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    ),
                                    label = "quick_week_pill_scale"
                                )
                                Surface(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggleDateKey(dayItem.dateKey)
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = when {
                                        isOff -> NonWorkingAmber
                                        dayItem.isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.45f else 0.65f)
                                    },
                                    border = BorderStroke(
                                        width = if (dayItem.isToday || isOff) 1.5.dp else 1.dp,
                                        color = when {
                                            isOff -> NonWorkingAmberBright
                                            dayItem.isToday -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                        }
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 60.dp)
                                        .scale(popScale)
                                        .testTag("quick_week_day_${dayItem.dateKey}")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp, horizontal = 2.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = dayItem.shortDayName,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isOff) {
                                                Color.White.copy(alpha = 0.92f)
                                            } else if (dayItem.isToday) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                        Text(
                                            text = dayItem.dayOfMonth.toString(),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isOff) Color.White else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (isOff) "OFF" else if (dayItem.isToday) "HOY" else "Hábil",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                            fontWeight = FontWeight.Bold,
                                            color = if (isOff) {
                                                Color(0xFFFEF3C7)
                                            } else if (dayItem.isToday) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                WorkingEmerald
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 3. Full Monthly Interactive Calendar
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.28f else 0.35f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Month navigation bar
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        val prev = Calendar.getInstance().apply {
                                            clear()
                                            set(Calendar.YEAR, displayedYear)
                                            set(Calendar.MONTH, displayedMonth)
                                            set(Calendar.DAY_OF_MONTH, 1)
                                            add(Calendar.MONTH, -1)
                                        }
                                        displayedYear = prev.get(Calendar.YEAR)
                                        displayedMonth = prev.get(Calendar.MONTH)
                                    },
                                    modifier = Modifier.testTag("calendar_prev_month_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                        contentDescription = "Mes anterior"
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = monthTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    val isViewingCurrentMonth =
                                        displayedYear == initialCal.get(Calendar.YEAR) &&
                                            displayedMonth == initialCal.get(Calendar.MONTH)
                                    if (!isViewingCurrentMonth) {
                                        Surface(
                                            onClick = {
                                                displayedYear = initialCal.get(Calendar.YEAR)
                                                displayedMonth = initialCal.get(Calendar.MONTH)
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("calendar_jump_today_button")
                                        ) {
                                            Text(
                                                text = "Hoy",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        val next = Calendar.getInstance().apply {
                                            clear()
                                            set(Calendar.YEAR, displayedYear)
                                            set(Calendar.MONTH, displayedMonth)
                                            set(Calendar.DAY_OF_MONTH, 1)
                                            add(Calendar.MONTH, 1)
                                        }
                                        displayedYear = next.get(Calendar.YEAR)
                                        displayedMonth = next.get(Calendar.MONTH)
                                    },
                                    modifier = Modifier.testTag("calendar_next_month_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = "Mes siguiente"
                                    )
                                }
                            }

                            // Weekday Headers (Mon..Sun)
                            val weekHeaders = listOf("L", "M", "X", "J", "V", "S", "D")
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                weekHeaders.forEachIndexed { idx, label ->
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        color = if (idx == 6) {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            // Calendar Weeks
                            monthGridCells.chunked(7).forEach { weekRow ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    weekRow.forEach { cell ->
                                        if (cell == null) {
                                            Spacer(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                            )
                                        } else {
                                            val isSelectedOff = !cell.isSunday && cell.dateKey in nonWorkingDateKeys
                                            val cellBg = when {
                                                cell.isSunday -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                                isSelectedOff -> NonWorkingAmber
                                                cell.isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                                else -> MaterialTheme.colorScheme.surface
                                            }
                                            val borderColor = when {
                                                isSelectedOff -> NonWorkingAmberBright
                                                cell.isToday -> MaterialTheme.colorScheme.primary
                                                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                            }
                                            val textColor = when {
                                                cell.isSunday -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                                isSelectedOff -> Color.White
                                                cell.isPast -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.58f)
                                                else -> MaterialTheme.colorScheme.onSurface
                                            }

                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .defaultMinSize(minHeight = 48.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(cellBg)
                                                    .border(
                                                        width = if (cell.isToday || isSelectedOff) 1.5.dp else 0.75.dp,
                                                        color = borderColor,
                                                        shape = RoundedCornerShape(12.dp)
                                                    )
                                                    .then(
                                                        if (!cell.isSunday) {
                                                            Modifier.clickable {
                                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                onToggleDateKey(cell.dateKey)
                                                            }
                                                        } else {
                                                            Modifier
                                                        }
                                                    )
                                                    .testTag("calendar_cell_${cell.dateKey}")
                                            ) {
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Text(
                                                        text = cell.dayOfMonth.toString(),
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = if (isSelectedOff || cell.isToday) {
                                                            FontWeight.ExtraBold
                                                        } else {
                                                            FontWeight.SemiBold
                                                        },
                                                        color = textColor
                                                    )
                                                    when {
                                                        isSelectedOff -> {
                                                            Text(
                                                                text = "OFF",
                                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                                                fontWeight = FontWeight.ExtraBold,
                                                                color = Color(0xFFFEF3C7)
                                                            )
                                                        }
                                                        cell.isSunday -> {
                                                            Text(
                                                                text = "Dom",
                                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                                            )
                                                        }
                                                        cell.hasDuePlan -> {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(5.dp)
                                                                    .clip(CircleShape)
                                                                    .background(MaterialTheme.colorScheme.primary)
                                                            )
                                                        }
                                                        else -> {
                                                            Spacer(modifier = Modifier.height(5.dp))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Compact Legend
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CalendarLegendItem(color = NonWorkingAmber, label = "Inhábil (sin ingresos)")
                                CalendarLegendItem(color = MaterialTheme.colorScheme.primary, label = "Vence pago")
                            }
                        }
                    }

                    // 4. Upcoming Selected Non-Working Days Chips
                    AnimatedVisibility(visible = upcomingNonWorkingKeys.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "PRÓXIMOS DÍAS INHÁBILES (${upcomingNonWorkingKeys.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onClearDateKeys(upcomingNonWorkingKeys.toSet())
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.testTag("clear_all_upcoming_non_working_button")
                                ) {
                                    Text(
                                        text = "Quitar todos",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                upcomingNonWorkingKeys.forEach { key ->
                                    val label = remember(key) {
                                        val ms = PaymentPlan.parseDateKeyToLocalNoonMillis(key)
                                        if (ms != null) {
                                            chipDateFormatter.format(Date(ms))
                                                .replaceFirstChar { it.titlecase(localeEs) }
                                        } else {
                                            key
                                        }
                                    }
                                    Surface(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onToggleDateKey(key)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = NonWorkingAmber.copy(alpha = if (isDark) 0.22f else 0.14f),
                                        border = BorderStroke(1.dp, NonWorkingAmberBright.copy(alpha = 0.5f)),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("upcoming_non_working_chip_$key")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isDark) NonWorkingAmberBright else NonWorkingAmberDeep
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Quitar día inhábil $label",
                                                tint = if (isDark) NonWorkingAmberBright else NonWorkingAmberDeep,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 5. Helpful Info Note about Sundays
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Los domingos ya no cuentan por defecto. Al marcar días inhábiles aquí, tus planes dividen el saldo solo entre los días que sí tendrás ingresos.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Footer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("done_non_working_calendar_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Listo",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarLegendItem(
    color: Color,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Compact status strip shown inside the Pagos hero summary card to display active non-working days
 * and open the interactive calendar editor in 1 tap.
 */
@Composable
fun PaymentCalendarHeroStrip(
    nonWorkingDateKeys: Set<String>,
    onOpenCalendar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val todayMillis = remember { PaymentPlan.startOfDayMillis(System.currentTimeMillis()) }
    val todayKey = remember(todayMillis) { PaymentPlan.dateKeyForMillis(todayMillis) }
    val isTodayOff = todayKey in nonWorkingDateKeys

    val thisWeekOffLabels = remember(todayMillis, nonWorkingDateKeys) {
        if (nonWorkingDateKeys.isEmpty()) return@remember emptyList<String>()
        val mondayCal = Calendar.getInstance().apply {
            firstDayOfWeek = Calendar.MONDAY
            timeInMillis = todayMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            val dow = get(Calendar.DAY_OF_WEEK)
            val diff = if (dow == Calendar.SUNDAY) -6 else (Calendar.MONDAY - dow)
            add(Calendar.DAY_OF_YEAR, diff)
        }
        val names = listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb")
        (0..5).mapNotNull { offset ->
            val cal = (mondayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }
            val key = PaymentPlan.dateKeyForMillis(cal.timeInMillis)
            if (key in nonWorkingDateKeys) "${names[offset]} ${cal.get(Calendar.DAY_OF_MONTH)}" else null
        }
    }

    val upcomingCount = remember(nonWorkingDateKeys, todayKey) {
        nonWorkingDateKeys.count { it >= todayKey }
    }

    val summaryText = when {
        isTodayOff -> "Hoy es día inhábil (sin ingresos)"
        thisWeekOffLabels.isNotEmpty() -> {
            val joined = thisWeekOffLabels.joinToString(", ")
            "Inhábiles esta semana: $joined"
        }
        upcomingCount > 0 -> {
            if (upcomingCount == 1) "1 día inhábil programado" else "$upcomingCount días inhábiles programados"
        }
        else -> "Calendario de días inhábiles"
    }

    val isHighlighted = isTodayOff || thisWeekOffLabels.isNotEmpty() || upcomingCount > 0

    Surface(
        onClick = onOpenCalendar,
        shape = RoundedCornerShape(12.dp),
        color = if (isTodayOff) {
            Color(0xFFF59E0B).copy(alpha = 0.34f)
        } else if (isHighlighted) {
            Color.White.copy(alpha = 0.22f)
        } else {
            Color.White.copy(alpha = 0.14f)
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (isTodayOff) {
                Color(0xFFFDE68A).copy(alpha = 0.65f)
            } else {
                Color.White.copy(alpha = 0.20f)
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .testTag("payment_calendar_hero_strip")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isHighlighted) Icons.Rounded.EventBusy else Icons.Rounded.CalendarMonth,
                    contentDescription = "Calendario de días inhábiles",
                    tint = if (isTodayOff) Color(0xFFFEF08A) else Color.White.copy(alpha = 0.92f),
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color.White.copy(alpha = 0.22f)
            ) {
                Text(
                    text = "Editar",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}
