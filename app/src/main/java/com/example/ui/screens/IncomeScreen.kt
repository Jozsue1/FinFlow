package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.example.data.model.LedgerTransaction
import com.example.data.model.PaymentPlan
import com.example.data.model.TransactionType
import com.example.ui.components.ExpandableWeekLedgerCard
import com.example.ui.components.LiquidGlassVariant
import com.example.ui.components.MonthlyIncomeChart
import com.example.ui.components.groupTransactionsByDayOfWeek
import com.example.ui.components.liquidGlassButtonColors
import com.example.ui.components.liquidGlassIfEnabled
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFinFlowThemePreset
import com.example.ui.theme.isDarkThemeActive
import com.example.ui.viewmodel.LedgerDashboardData
import com.example.ui.viewmodel.LedgerViewModel

@Composable
fun IncomeScreen(
    data: LedgerDashboardData,
    onOpenAddIncome: () -> Unit,
    onMarkAsPaid: (String) -> Unit,
    onDeleteTransaction: (LedgerTransaction) -> Unit,
    onSelectTransaction: (LedgerTransaction) -> Unit = {},
    onOpenProduction: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // Track manual expand/collapse overrides per week key; current week is expanded by default, past weeks collapsed
    val weekExpandedOverrides = remember { mutableStateMapOf<String, Boolean>() }
    // Track manual expand/collapse overrides per day key; current/latest day expanded by default, past days collapsed
    val dayExpandedOverrides = remember { mutableStateMapOf<Long, Boolean>() }
    // Charts are toggleable via a control; default state is hidden (false)
    var showChart by rememberSaveable { mutableStateOf(false) }
    val todayStartMillis = remember { PaymentPlan.startOfDayMillis(System.currentTimeMillis()) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("income_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Weekly Activity Summary Dashboard at Top
        item(key = "income_weekly_dashboard") {
            IncomeWeeklyDashboardCard(data = data)
        }

        // 2. Transaction History Header + Quick Production Access + Compact Chart Toggle Icon Button
        item(key = "income_history_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 2.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Historial de Ingresos",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onOpenProduction() }
                                .testTag("header_quick_production_button"),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.RestaurantMenu,
                                    contentDescription = "Ir a Producción",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Producción",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }

                        FilledTonalIconButton(
                            onClick = { showChart = !showChart },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("toggle_income_chart_button"),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = if (showChart) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                contentColor = if (showChart) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ShowChart,
                                contentDescription = if (showChart) {
                                    "Ocultar gráfica de ingresos"
                                } else {
                                    "Mostrar gráfica de ingresos"
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = showChart,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    MonthlyIncomeChart(
                        incomeTransactions = data.incomeTransactions,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (data.incomeGroups.isEmpty()) {
            item(key = "empty_income_state") {
                EmptyLedgerCard(
                    title = "Sin registros de ingresos aún",
                    subtitle = "Toca el botón (+) en la parte inferior para registrar ventas de gorditas por punto de venta o ingresos personalizados.",
                    actionLabel = "Registrar primer ingreso",
                    onAction = onOpenAddIncome
                )
            }
        } else {
            data.incomeGroups.forEachIndexed { groupIndex, group ->
                val weekKey = "${group.year}_${group.weekOfYear}"
                val isCurrentWeek = (group.year == data.currentYear && group.weekOfYear == data.currentWeek) || groupIndex == 0
                val isExpanded = weekExpandedOverrides[weekKey] ?: isCurrentWeek

                item(key = "income_group_$weekKey") {
                    val dayGroups = remember(group.transactions) {
                        groupTransactionsByDayOfWeek(group.transactions)
                    }
                    ExpandableWeekLedgerCard(
                        group = group,
                        mode = TransactionType.INCOME,
                        isCurrentWeek = isCurrentWeek,
                        isWeekExpanded = isExpanded,
                        onToggleWeekExpand = {
                            weekExpandedOverrides[weekKey] = !isExpanded
                        },
                        dayGroups = dayGroups,
                        isDayExpandedProvider = { dayGroup, dayIndex ->
                            val isDefaultDayExpanded = dayGroup.dayKey == todayStartMillis || dayIndex == 0
                            dayExpandedOverrides[dayGroup.dayKey] ?: isDefaultDayExpanded
                        },
                        onToggleDayExpand = { dayGroup, currentDayExpanded ->
                            dayExpandedOverrides[dayGroup.dayKey] = !currentDayExpanded
                        },
                        onMarkAsPaid = onMarkAsPaid,
                        onDeleteTransaction = onDeleteTransaction,
                        onSelectTransaction = onSelectTransaction
                    )
                }
            }
        }
    }
}

@Composable
private fun IncomeWeeklyDashboardCard(
    data: LedgerDashboardData
) {
    val isDark = isDarkThemeActive
    val themePreset = LocalFinFlowThemePreset.current
    val gradientColors = themePreset.incomeHeroGradient

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("income_weekly_dashboard_card"),
        shape = RoundedCornerShape(22.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(colors = gradientColors))
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Ingreso Neto Semanal",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCBD5E1)
                        )
                        Text(
                            text = "$${LedgerViewModel.formatAmount(data.currentWeekIncome)}",
                            style = MaterialTheme.typography.headlineLarge,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = if (isDark) 0.12f else 0.16f)
                    ) {
                        Text(
                            text = "${data.currentWeekGorditas} Gorditas",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFDE68A),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                // Weekly Metric Pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = if (isDark) 0.10f else 0.14f)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(
                                text = "Venta Bruta",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFCBD5E1)
                            )
                            Text(
                                text = "$${LedgerViewModel.formatAmount(data.currentWeekGrossPosSales)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = if (isDark) 0.10f else 0.14f)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(
                                text = "Deducciones de Puntos",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFCBD5E1)
                            )
                            Text(
                                text = "-$${LedgerViewModel.formatAmount(data.currentWeekPosDeductions)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFE3A174)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyLedgerCard(
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(14.dp),
                colors = liquidGlassButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .height(48.dp)
                    .liquidGlassIfEnabled(
                        shape = RoundedCornerShape(14.dp),
                        tintColor = MaterialTheme.colorScheme.primary,
                        variant = LiquidGlassVariant.PRIMARY,
                        elevation = 6.dp
                    )
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(actionLabel, fontWeight = FontWeight.Bold)
            }
        }
    }
}
