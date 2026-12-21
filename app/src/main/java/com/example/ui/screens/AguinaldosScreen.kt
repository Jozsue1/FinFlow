package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AguinaldoContribution
import com.example.data.model.EmployeeRecord
import com.example.ui.components.AppOperationalPreferences
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFinFlowThemePreset
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.round

private fun formatPercentLabel(pct: Double): String {
    val rounded = round(pct * 10.0) / 10.0
    return if (rounded % 1.0 == 0.0) "${rounded.toInt()}%" else "$rounded%"
}

@Composable
fun AguinaldosScreen(
    employees: List<EmployeeRecord>,
    contributions: List<AguinaldoContribution>,
    onAddContribution: (
        employee: EmployeeRecord,
        year: Int,
        weekOfYear: Int,
        amount: Double,
        percentageApplied: Double,
        note: String
    ) -> Unit,
    onAddBatchContributions: (
        employeesList: List<EmployeeRecord>,
        year: Int,
        weekOfYear: Int,
        percentageApplied: Double
    ) -> Unit,
    onDeleteContribution: (String) -> Unit,
    onNavigateToEmployees: () -> Unit
) {
    val context = LocalContext.current
    val themePreset = LocalFinFlowThemePreset.current
    val isDark = themePreset.isDark
    val colorScheme = MaterialTheme.colorScheme
    val emerald = if (isDark) Color(0xFF34D399) else Color(0xFF059669)
    val gold = if (isDark) Color(0xFFE5C158) else Color(0xFFD97706)

    LaunchedEffect(context) {
        AppOperationalPreferences.ensureLoaded(context)
    }

    val weeklyPercent by AppOperationalPreferences.aguinaldoWeeklyPercentFlow.collectAsStateWithLifecycle()
    val defaultYear = remember { AguinaldoContribution.defaultTargetYear() }
    val selectableYears = remember(defaultYear) { listOf(defaultYear, defaultYear + 1, defaultYear + 2) }
    var selectedYear by rememberSaveable { mutableIntStateOf(defaultYear) }

    var showPercentSettingsDialog by rememberSaveable { mutableStateOf(false) }
    var showBatchContributionDialog by rememberSaveable { mutableStateOf(false) }
    var contributingEmployee by remember { mutableStateOf<EmployeeRecord?>(null) }
    var expandedEmployeeIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val currencyFormatter = remember {
        NumberFormat.getCurrencyInstance(Locale("es", "MX")).apply {
            maximumFractionDigits = 0
        }
    }
    val preciseFormatter = remember {
        NumberFormat.getCurrencyInstance(Locale("es", "MX")).apply {
            maximumFractionDigits = 2
        }
    }
    val dateFormat = remember { SimpleDateFormat("dd MMM yy", Locale("es", "MX")) }

    val activeEmployees = remember(employees) {
        employees.filter { it.isActive }.sortedBy { it.name.lowercase() }
    }

    val yearContributions = remember(contributions, selectedYear) {
        contributions.filter { it.year == selectedYear }.sortedByDescending { it.dateMillis }
    }

    val totalAccumulated = remember(yearContributions) {
        yearContributions.sumOf { it.amount }
    }
    val totalWeeklyDepositNeeded = remember(activeEmployees, weeklyPercent) {
        activeEmployees.sumOf { emp ->
            AguinaldoContribution.computeWeeklyContribution(
                weeklySalary = AguinaldoContribution.resolveEmployeeWeeklySalary(emp),
                percentage = weeklyPercent
            )
        }
    }
    val totalAnnualTarget = remember(activeEmployees, weeklyPercent) {
        activeEmployees.sumOf { emp ->
            AguinaldoContribution.computeAnnualTarget(
                weeklySalary = AguinaldoContribution.resolveEmployeeWeeklySalary(emp),
                percentage = weeklyPercent
            )
        }
    }
    val overallProgressTarget = if (totalAnnualTarget > 0.0) {
        (totalAccumulated / totalAnnualTarget).toFloat().coerceIn(0f, 1f)
    } else 0f

    val animatedOverallProgress by animateFloatAsState(
        targetValue = overallProgressTarget,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "aguinaldo_global_progress"
    )

    val nextSuggestedGlobalWeek = remember(yearContributions) {
        val maxLogged = yearContributions.maxOfOrNull { it.weekOfYear } ?: 0
        (maxLogged + 1).coerceIn(1, AguinaldoContribution.TARGET_WEEKS_PER_YEAR)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("aguinaldos_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Year Switcher + Configurable Percentage Pill
        item(key = "aguinaldo_controls_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    selectableYears.forEach { yr ->
                        val isSelected = yr == selectedYear
                        Surface(
                            onClick = { selectedYear = yr },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) colorScheme.primary else colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isSelected) colorScheme.primary else colorScheme.outlineVariant.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("aguinaldo_year_pill_$yr")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = yr.toString(),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isSelected) colorScheme.onPrimary else colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                Surface(
                    onClick = { showPercentSettingsDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    color = gold.copy(alpha = if (isDark) 0.18f else 0.12f),
                    border = BorderStroke(1.dp, gold.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("aguinaldo_percent_settings_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Configurar porcentaje",
                            tint = gold,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = "${formatPercentLabel(weeklyPercent)} sem.",
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.ExtraBold,
                            color = colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // 2. Global Aguinaldo Reserve Hero Card
        item(key = "aguinaldo_hero_card") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(themePreset.incomeHeroGradient))
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.White.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f))
                                    ) {
                                        Text(
                                            text = "FONDO $selectedYear",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 1.sp,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    if (selectedYear == defaultYear) {
                                        Surface(
                                            shape = CircleShape,
                                            color = gold.copy(alpha = 0.22f),
                                            border = BorderStroke(1.dp, gold.copy(alpha = 0.55f))
                                        ) {
                                            Text(
                                                text = "Inicio $defaultYear",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFFFDE68A),
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = currencyFormatter.format(totalAccumulated),
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Text(
                                    text = "Meta anual: ${currencyFormatter.format(totalAnnualTarget)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMonoFamily,
                                    color = Color.White.copy(alpha = 0.78f)
                                )
                            }

                            Box(
                                modifier = Modifier.size(84.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val strokeWidth = 9.dp.toPx()
                                    val inset = strokeWidth / 2f
                                    val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                                    drawArc(
                                        color = Color.White.copy(alpha = 0.16f),
                                        startAngle = -90f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        topLeft = Offset(inset, inset),
                                        size = arcSize,
                                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                    )
                                    drawArc(
                                        color = Color(0xFF34D399),
                                        startAngle = -90f,
                                        sweepAngle = 360f * animatedOverallProgress,
                                        useCenter = false,
                                        topLeft = Offset(inset, inset),
                                        size = arcSize,
                                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                    )
                                }
                                Text(
                                    text = "${(animatedOverallProgress * 100).toInt()}%",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.11f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Aporte semanal total",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.72f)
                                    )
                                    Text(
                                        text = preciseFormatter.format(totalWeeklyDepositNeeded),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.11f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Equipo activo",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.72f)
                                    )
                                    Text(
                                        text = if (activeEmployees.size == 1) "1 empleado" else "${activeEmployees.size} empleados",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        if (activeEmployees.isNotEmpty() && totalWeeklyDepositNeeded > 0.0) {
                            Button(
                                onClick = { showBatchContributionDialog = true },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF10B981),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("aguinaldo_batch_contribute_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Groups,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Aportar Sem $nextSuggestedGlobalWeek a todos (${preciseFormatter.format(totalWeeklyDepositNeeded)})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Employee Progress Cards or Empty State
        if (activeEmployees.isEmpty()) {
            item(key = "aguinaldo_empty_employees") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
                    border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = colorScheme.primaryContainer,
                            modifier = Modifier.size(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Badge,
                                    contentDescription = null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        Text(
                            text = "Sin empleados activos",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        OutlinedButton(
                            onClick = onNavigateToEmployees,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Ir a Empleados", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            items(activeEmployees, key = { it.id }) { emp ->
                val empContributions = remember(yearContributions, emp.id) {
                    yearContributions.filter { it.employeeId == emp.id }
                }
                val isExpanded = emp.id in expandedEmployeeIds

                EmployeeAguinaldoCard(
                    employee = emp,
                    weeklyPercent = weeklyPercent,
                    contributions = empContributions,
                    isExpanded = isExpanded,
                    isDark = isDark,
                    emerald = emerald,
                    gold = gold,
                    currencyFormatter = currencyFormatter,
                    preciseFormatter = preciseFormatter,
                    dateFormat = dateFormat,
                    onToggleExpand = {
                        expandedEmployeeIds = if (isExpanded) {
                            expandedEmployeeIds - emp.id
                        } else {
                            expandedEmployeeIds + emp.id
                        }
                    },
                    onContribute = { contributingEmployee = emp },
                    onDeleteContribution = onDeleteContribution
                )
            }
        }
    }

    // Percentage Settings Dialog
    if (showPercentSettingsDialog) {
        AguinaldoPercentageSettingsDialog(
            currentPercent = weeklyPercent,
            onDismiss = { showPercentSettingsDialog = false },
            onSavePercent = { newPct ->
                AppOperationalPreferences.setAguinaldoWeeklyPercent(context, newPct)
                showPercentSettingsDialog = false
            }
        )
    }

    // Batch Contribution Confirmation Dialog
    if (showBatchContributionDialog) {
        var batchWeekText by rememberSaveable { mutableStateOf(nextSuggestedGlobalWeek.toString()) }
        val parsedWeek = batchWeekText.toIntOrNull()?.coerceIn(1, 54) ?: nextSuggestedGlobalWeek

        AlertDialog(
            onDismissRequest = { showBatchContributionDialog = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = colorScheme.surface,
            title = {
                Text(
                    text = "Aporte grupal $selectedYear",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${activeEmployees.size} empleados (${formatPercentLabel(weeklyPercent)})",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = preciseFormatter.format(totalWeeklyDepositNeeded),
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.ExtraBold,
                                color = emerald
                            )
                        }
                    }

                    OutlinedTextField(
                        value = batchWeekText,
                        onValueChange = { raw -> batchWeekText = raw.filter { it.isDigit() }.take(2) },
                        label = { Text("Semana del año (1-52)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddBatchContributions(activeEmployees, selectedYear, parsedWeek, weeklyPercent)
                        showBatchContributionDialog = false
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("confirm_batch_aguinaldo_button")
                ) {
                    Text("Aplicar aporte", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showBatchContributionDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancelar")
                }
            }
        )
    }

    // Single Employee Contribution Dialog
    contributingEmployee?.let { emp ->
        val empYearContribs = yearContributions.filter { it.employeeId == emp.id }
        val nextWeek = ((empYearContribs.maxOfOrNull { it.weekOfYear } ?: 0) + 1)
            .coerceIn(1, AguinaldoContribution.TARGET_WEEKS_PER_YEAR)
        val weeklySalary = AguinaldoContribution.resolveEmployeeWeeklySalary(emp)
        val recommendedAmt = AguinaldoContribution.computeWeeklyContribution(weeklySalary, weeklyPercent)

        SingleEmployeeAguinaldoDialog(
            employee = emp,
            year = selectedYear,
            defaultWeek = nextWeek,
            weeklySalary = weeklySalary,
            weeklyPercent = weeklyPercent,
            recommendedAmount = recommendedAmt,
            preciseFormatter = preciseFormatter,
            onDismiss = { contributingEmployee = null },
            onConfirm = { weekNum, amount, note ->
                onAddContribution(emp, selectedYear, weekNum, amount, weeklyPercent, note)
                contributingEmployee = null
            }
        )
    }
}

@Composable
private fun EmployeeAguinaldoCard(
    employee: EmployeeRecord,
    weeklyPercent: Double,
    contributions: List<AguinaldoContribution>,
    isExpanded: Boolean,
    isDark: Boolean,
    emerald: Color,
    gold: Color,
    currencyFormatter: NumberFormat,
    preciseFormatter: NumberFormat,
    dateFormat: SimpleDateFormat,
    onToggleExpand: () -> Unit,
    onContribute: () -> Unit,
    onDeleteContribution: (String) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val weeklySalary = remember(employee) { AguinaldoContribution.resolveEmployeeWeeklySalary(employee) }
    val weeklyContribution = remember(weeklySalary, weeklyPercent) {
        AguinaldoContribution.computeWeeklyContribution(weeklySalary, weeklyPercent)
    }
    val annualTarget = remember(weeklySalary, weeklyPercent) {
        AguinaldoContribution.computeAnnualTarget(weeklySalary, weeklyPercent)
    }
    val accumulated = remember(contributions) { contributions.sumOf { it.amount } }
    val loggedWeeksCount = remember(contributions) { contributions.map { it.weekOfYear }.distinct().size }
    val progress = if (annualTarget > 0.0) {
        (accumulated / annualTarget).toFloat().coerceIn(0f, 1f)
    } else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 550),
        label = "emp_aguinaldo_progress_${employee.id}"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("aguinaldo_employee_card_${employee.id}"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
        border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = if (isDark) 0.45f else 0.7f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colorScheme.primaryContainer,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = employee.name.trim().take(2).uppercase(),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    Column {
                        Text(
                            text = employee.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Salario: ${currencyFormatter.format(weeklySalary)}/sem • ${formatPercentLabel(weeklyPercent)} = ${preciseFormatter.format(weeklyContribution)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFamily,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Button(
                    onClick = onContribute,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("aguinaldo_add_emp_${employee.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Aportar",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Progress Bar + KPIs
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = preciseFormatter.format(accumulated),
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.ExtraBold,
                            color = emerald
                        )
                        Text(
                            text = "/ ${currencyFormatter.format(annualTarget)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFamily,
                            color = colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$loggedWeeksCount/${AguinaldoContribution.TARGET_WEEKS_PER_YEAR} sem",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSurfaceVariant
                        )
                        Surface(
                            shape = CircleShape,
                            color = emerald.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "${(animatedProgress * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.ExtraBold,
                                color = emerald,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape),
                    color = emerald,
                    trackColor = colorScheme.outlineVariant.copy(alpha = 0.35f)
                )
            }

            if (contributions.isNotEmpty()) {
                Surface(
                    onClick = onToggleExpand,
                    shape = RoundedCornerShape(12.dp),
                    color = colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (contributions.size == 1) "1 aporte registrado" else "${contributions.size} aportes registrados",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSurfaceVariant
                        )
                        Icon(
                            imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (isExpanded) "Ocultar aportes" else "Ver aportes",
                            tint = colorScheme.onSurfaceVariant
                        )
                    }
                }

                AnimatedVisibility(visible = isExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        contributions.forEachIndexed { idx, contrib ->
                            if (idx > 0) {
                                HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.4f))
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Sem ${contrib.weekOfYear} • ${formatPercentLabel(contrib.percentageApplied)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = colorScheme.onSurface
                                    )
                                    Text(
                                        text = buildString {
                                            append(dateFormat.format(Date(contrib.dateMillis)))
                                            if (contrib.note.isNotBlank()) {
                                                append(" • ")
                                                append(contrib.note)
                                            }
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = preciseFormatter.format(contrib.amount),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = emerald
                                    )
                                    IconButton(
                                        onClick = { onDeleteContribution(contrib.id) },
                                        modifier = Modifier.testTag("delete_aguinaldo_contrib_${contrib.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Eliminar aporte",
                                            tint = colorScheme.error.copy(alpha = 0.85f),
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

@Composable
private fun SingleEmployeeAguinaldoDialog(
    employee: EmployeeRecord,
    year: Int,
    defaultWeek: Int,
    weeklySalary: Double,
    weeklyPercent: Double,
    recommendedAmount: Double,
    preciseFormatter: NumberFormat,
    onDismiss: () -> Unit,
    onConfirm: (weekOfYear: Int, amount: Double, note: String) -> Unit
) {
    var weekText by remember { mutableStateOf(defaultWeek.toString()) }
    var amountText by remember {
        mutableStateOf(
            if (recommendedAmount > 0.0) {
                if (recommendedAmount % 1.0 == 0.0) recommendedAmount.toInt().toString() else String.format(Locale.US, "%.2f", recommendedAmount)
            } else ""
        )
    }
    var noteText by remember { mutableStateOf("") }

    val parsedWeek = weekText.toIntOrNull()?.coerceIn(1, 54) ?: defaultWeek
    val parsedAmount = amountText.replace(",", ".").toDoubleOrNull() ?: 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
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
                            imageVector = Icons.Rounded.CardGiftcard,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = employee.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Aguinaldo $year • ${formatPercentLabel(weeklyPercent)} de ${preciseFormatter.format(weeklySalary)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() || it == '.' }
                            if (clean.count { it == '.' } <= 1) amountText = clean
                        },
                        label = { Text("Monto ($)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.6f)
                            .testTag("aguinaldo_amount_input")
                    )

                    OutlinedTextField(
                        value = weekText,
                        onValueChange = { raw -> weekText = raw.filter { it.isDigit() }.take(2) },
                        label = { Text("Sem.") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("aguinaldo_week_input")
                    )
                }

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Nota (opcional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(parsedWeek, parsedAmount, noteText.trim()) },
                enabled = parsedAmount > 0.0,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("aguinaldo_save_single_button")
            ) {
                Text("Registrar", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun AguinaldoPercentageSettingsDialog(
    currentPercent: Double,
    onDismiss: () -> Unit,
    onSavePercent: (Double) -> Unit
) {
    var draftPercent by remember(currentPercent) { mutableDoubleStateOf(currentPercent.coerceIn(1.0, 50.0)) }
    var customInput by remember(currentPercent) {
        mutableStateOf(
            if (currentPercent % 1.0 == 0.0) currentPercent.toInt().toString() else currentPercent.toString()
        )
    }
    val presets = remember { listOf(5.0, 8.0, 10.0, 12.0, 15.0, 20.0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(26.dp),
        containerColor = MaterialTheme.colorScheme.surface,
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
                            imageVector = Icons.Rounded.Percent,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Text(
                    text = "Porcentaje semanal",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = formatPercentLabel(draftPercent),
                        style = MaterialTheme.typography.displaySmall,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Slider(
                    value = draftPercent.toFloat(),
                    onValueChange = { v ->
                        val snapped = round(v * 2.0) / 2.0
                        draftPercent = snapped.coerceIn(1.0, 50.0)
                        customInput = if (draftPercent % 1.0 == 0.0) {
                            draftPercent.toInt().toString()
                        } else {
                            draftPercent.toString()
                        }
                    },
                    valueRange = 1f..50f,
                    modifier = Modifier.fillMaxWidth()
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(presets) { preset ->
                        val isSelected = kotlin.math.abs(draftPercent - preset) < 0.01
                        Surface(
                            onClick = {
                                draftPercent = preset
                                customInput = preset.toInt().toString()
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${preset.toInt()}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = customInput,
                    onValueChange = { raw ->
                        val clean = raw.filter { it.isDigit() || it == '.' }
                        if (clean.count { it == '.' } <= 1) {
                            customInput = clean
                            clean.toDoubleOrNull()?.let { parsed ->
                                if (parsed in 1.0..50.0) {
                                    draftPercent = parsed
                                }
                            }
                        }
                    },
                    label = { Text("Porcentaje personalizado (1% - 50%)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("aguinaldo_custom_percent_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSavePercent(draftPercent.coerceIn(1.0, 50.0)) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("aguinaldo_save_percent_button")
            ) {
                Text("Guardar", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancelar")
            }
        }
    )
}
