package com.example.ui.screens

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Factory
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.LedgerTab
import com.example.data.model.AguinaldoContribution
import com.example.data.model.EmployeeRecord
import com.example.data.model.ProductionPreset
import com.example.data.model.VehicleRecord
import com.example.ui.theme.LocalFinFlowThemePreset
import com.example.ui.viewmodel.LedgerDashboardData
import java.text.NumberFormat
import java.util.Locale

object HomeFavoritesStore {
    private const val PREFS_NAME = "finflow_home_favorites_prefs"
    private const val KEY_FAVORITE_TABS = "favorite_tabs_ordered"

    val defaultFavoriteTabNames: List<String> = listOf(
        LedgerTab.INCOME.name,
        LedgerTab.EXPENSES.name,
        LedgerTab.PAYMENT_PLAN.name,
        LedgerTab.ACCOUNTS.name,
        LedgerTab.SUMMARY.name
    )

    val allWorkspaceTabs: List<LedgerTab> = listOf(
        LedgerTab.INCOME,
        LedgerTab.EXPENSES,
        LedgerTab.PAYMENT_PLAN,
        LedgerTab.ACCOUNTS,
        LedgerTab.SUMMARY,
        LedgerTab.PAYROLL,
        LedgerTab.VEHICLES,
        LedgerTab.AGUINALDOS,
        LedgerTab.PRODUCTION,
        LedgerTab.POINTS_OF_SALE,
        LedgerTab.POS_JOSUE,
        LedgerTab.VAULT
    )

    fun loadFavorites(context: Context): List<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.contains(KEY_FAVORITE_TABS)) {
            return defaultFavoriteTabNames
        }
        val raw = prefs.getString(KEY_FAVORITE_TABS, null)
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }

    fun saveFavorites(context: Context, favorites: List<String>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_FAVORITE_TABS, favorites.distinct().joinToString(",")).apply()
    }
}

fun getLedgerTabModernIcon(tab: LedgerTab): ImageVector {
    return when (tab) {
        LedgerTab.HOME -> Icons.Rounded.GridView
        LedgerTab.INCOME -> Icons.AutoMirrored.Rounded.TrendingUp
        LedgerTab.EXPENSES -> Icons.AutoMirrored.Rounded.TrendingDown
        LedgerTab.PAYMENT_PLAN -> Icons.Rounded.CalendarMonth
        LedgerTab.ACCOUNTS -> Icons.Rounded.AccountBalanceWallet
        LedgerTab.SUMMARY -> Icons.Rounded.Insights
        LedgerTab.PAYROLL -> Icons.Rounded.Payments
        LedgerTab.VEHICLES -> Icons.Rounded.DirectionsCar
        LedgerTab.AGUINALDOS -> Icons.Rounded.CardGiftcard
        LedgerTab.PRODUCTION -> Icons.Rounded.Factory
        LedgerTab.POINTS_OF_SALE -> Icons.Rounded.Storefront
        LedgerTab.CATEGORIES_PRODUCTS -> Icons.Rounded.Category
        LedgerTab.EMPLOYEES -> Icons.Rounded.Badge
        LedgerTab.ASSISTANT -> Icons.Rounded.SmartToy
        LedgerTab.SETTINGS -> Icons.Rounded.Settings
        LedgerTab.VAULT -> Icons.Rounded.VerifiedUser
        LedgerTab.POS_JOSUE -> Icons.Rounded.PointOfSale
    }
}

fun getLedgerTabShortLabel(tab: LedgerTab): String {
    return when (tab) {
        LedgerTab.HOME -> "Inicio"
        LedgerTab.INCOME -> "Ingresos"
        LedgerTab.EXPENSES -> "Gastos"
        LedgerTab.PAYMENT_PLAN -> "Pagos"
        LedgerTab.ACCOUNTS -> "Cuentas"
        LedgerTab.SUMMARY -> "Resumen"
        LedgerTab.PAYROLL -> "Nómina"
        LedgerTab.VEHICLES -> "Autos"
        LedgerTab.AGUINALDOS -> "Aguinaldos"
        LedgerTab.PRODUCTION -> "Producción"
        LedgerTab.POINTS_OF_SALE -> "Sucursales"
        LedgerTab.CATEGORIES_PRODUCTS -> "Insumos"
        LedgerTab.EMPLOYEES -> "Empleados"
        LedgerTab.ASSISTANT -> "Asistente"
        LedgerTab.SETTINGS -> "Ajustes"
        LedgerTab.VAULT -> "Bóveda"
        LedgerTab.POS_JOSUE -> "POS Josué"
    }
}

fun getLedgerTabFullTitle(tab: LedgerTab): String {
    return when (tab) {
        LedgerTab.HOME -> "Inicio"
        LedgerTab.INCOME -> "Ingresos"
        LedgerTab.EXPENSES -> "Gastos"
        LedgerTab.PAYMENT_PLAN -> "Plan de Pagos"
        LedgerTab.ACCOUNTS -> "Cuentas"
        LedgerTab.SUMMARY -> "Resumen"
        LedgerTab.PAYROLL -> "Nómina"
        LedgerTab.VEHICLES -> "Mis Autos"
        LedgerTab.AGUINALDOS -> "Aguinaldos"
        LedgerTab.PRODUCTION -> "Producción"
        LedgerTab.POINTS_OF_SALE -> "Puntos de Venta"
        LedgerTab.CATEGORIES_PRODUCTS -> "Insumos"
        LedgerTab.EMPLOYEES -> "Empleados"
        LedgerTab.ASSISTANT -> "Asistente"
        LedgerTab.SETTINGS -> "Ajustes"
        LedgerTab.VAULT -> "Bóveda Segura"
        LedgerTab.POS_JOSUE -> "Punto de Venta"
    }
}

data class HomeShortcutSpec(
    val tab: LedgerTab,
    val defaultOrder: Int,
    val title: String,
    val metricText: String,
    val icon: ImageVector,
    val accentColor: Color
)

@Composable
fun HomeScreen(
    data: LedgerDashboardData,
    employees: List<EmployeeRecord>,
    productionPresets: List<ProductionPreset>,
    vehicles: List<VehicleRecord> = emptyList(),
    aguinaldoWeeklyPercent: Double = AguinaldoContribution.DEFAULT_WEEKLY_PERCENTAGE,
    onNavigateToTab: (LedgerTab) -> Unit,
    externalFavoriteTabNames: List<String>? = null,
    onExternalToggleFavorite: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isExpandedScreen = configuration.screenWidthDp >= 600
    val themePreset = LocalFinFlowThemePreset.current
    val isDark = themePreset.isDark
    val colorScheme = MaterialTheme.colorScheme

    var internalFavoriteTabNames by remember {
        mutableStateOf(HomeFavoritesStore.loadFavorites(context))
    }
    val favoriteTabNames = externalFavoriteTabNames ?: internalFavoriteTabNames
    var showCustomizeFavoritesDialog by rememberSaveable { mutableStateOf(false) }

    fun toggleFavorite(tabName: String) {
        if (onExternalToggleFavorite != null) {
            onExternalToggleFavorite(tabName)
        } else {
            val updated = if (tabName in internalFavoriteTabNames) {
                internalFavoriteTabNames.filterNot { it == tabName }
            } else {
                internalFavoriteTabNames + tabName
            }
            internalFavoriteTabNames = updated
            HomeFavoritesStore.saveFavorites(context, updated)
        }
    }

    val currencyFormatter = remember {
        NumberFormat.getCurrencyInstance(Locale("es", "MX")).apply {
            maximumFractionDigits = 0
        }
    }

    val activeEmployeesCount = remember(employees) { employees.count { it.isActive } }
    val activePosCount = remember(data.pointsOfSale) { data.pointsOfSale.count { it.isActive } }
    val activePlansCount = data.paymentPlans.size
    val accountsCount = data.cashAccountsSummary.accounts.size
    val totalAvailableCash = data.cashAccountsSummary.totalAvailableAcrossAccounts
    val weeklyNetBalance = data.currentWeekIncome - data.currentWeekPaidExpenses

    val primaryTone = colorScheme.primary
    val secondaryTone = colorScheme.secondary
    val tertiaryTone = colorScheme.tertiary
    val emeraldTone = if (isDark) Color(0xFF34D399) else Color(0xFF059669)
    val coralTone = if (isDark) Color(0xFFE3A174) else Color(0xFFB45E3B)
    val champagneGold = if (isDark) Color(0xFFE5C158) else Color(0xFFD97706)

    val allShortcuts = remember(
        data.currentWeekIncome,
        data.currentWeekPaidExpenses,
        weeklyNetBalance,
        activePlansCount,
        accountsCount,
        totalAvailableCash,
        productionPresets.size,
        activeEmployeesCount,
        activePosCount,
        vehicles,
        aguinaldoWeeklyPercent,
        data.investmentProducts.size,
        themePreset.title,
        primaryTone,
        secondaryTone,
        tertiaryTone,
        emeraldTone,
        coralTone,
        champagneGold
    ) {
        val vehicleMetricText = when {
            vehicles.size == 1 -> vehicles.first().shortTitle
            vehicles.isEmpty() -> "Aveo 2025"
            else -> "${vehicles.size} autos"
        }
        val aguinaldoPctLabel = if (aguinaldoWeeklyPercent % 1.0 == 0.0) {
            "${aguinaldoWeeklyPercent.toInt()}%"
        } else {
            "$aguinaldoWeeklyPercent%"
        }
        listOf(
            HomeShortcutSpec(
                tab = LedgerTab.INCOME,
                defaultOrder = 0,
                title = "Ingresos",
                metricText = currencyFormatter.format(data.currentWeekIncome),
                icon = getLedgerTabModernIcon(LedgerTab.INCOME),
                accentColor = emeraldTone
            ),
            HomeShortcutSpec(
                tab = LedgerTab.EXPENSES,
                defaultOrder = 1,
                title = "Gastos",
                metricText = currencyFormatter.format(data.currentWeekPaidExpenses),
                icon = getLedgerTabModernIcon(LedgerTab.EXPENSES),
                accentColor = coralTone
            ),
            HomeShortcutSpec(
                tab = LedgerTab.PAYMENT_PLAN,
                defaultOrder = 2,
                title = "Plan de Pagos",
                metricText = if (activePlansCount == 1) "1 activo" else "$activePlansCount activos",
                icon = getLedgerTabModernIcon(LedgerTab.PAYMENT_PLAN),
                accentColor = primaryTone
            ),
            HomeShortcutSpec(
                tab = LedgerTab.ACCOUNTS,
                defaultOrder = 3,
                title = "Cuentas",
                metricText = if (totalAvailableCash != 0.0) {
                    currencyFormatter.format(totalAvailableCash)
                } else {
                    "$accountsCount cuentas"
                },
                icon = getLedgerTabModernIcon(LedgerTab.ACCOUNTS),
                accentColor = secondaryTone
            ),
            HomeShortcutSpec(
                tab = LedgerTab.SUMMARY,
                defaultOrder = 4,
                title = "Resumen",
                metricText = currencyFormatter.format(weeklyNetBalance),
                icon = getLedgerTabModernIcon(LedgerTab.SUMMARY),
                accentColor = tertiaryTone
            ),
            HomeShortcutSpec(
                tab = LedgerTab.PAYROLL,
                defaultOrder = 5,
                title = "Nómina",
                metricText = "Semanal",
                icon = getLedgerTabModernIcon(LedgerTab.PAYROLL),
                accentColor = champagneGold
            ),
            HomeShortcutSpec(
                tab = LedgerTab.VEHICLES,
                defaultOrder = 6,
                title = "Mis Autos",
                metricText = vehicleMetricText,
                icon = getLedgerTabModernIcon(LedgerTab.VEHICLES),
                accentColor = primaryTone
            ),
            HomeShortcutSpec(
                tab = LedgerTab.AGUINALDOS,
                defaultOrder = 7,
                title = "Aguinaldos",
                metricText = "${AguinaldoContribution.defaultTargetYear()} • $aguinaldoPctLabel",
                icon = getLedgerTabModernIcon(LedgerTab.AGUINALDOS),
                accentColor = champagneGold
            ),
            HomeShortcutSpec(
                tab = LedgerTab.PRODUCTION,
                defaultOrder = 8,
                title = "Producción",
                metricText = if (productionPresets.size == 1) "1 tabla" else "${productionPresets.size} tablas",
                icon = getLedgerTabModernIcon(LedgerTab.PRODUCTION),
                accentColor = primaryTone
            ),
            HomeShortcutSpec(
                tab = LedgerTab.POINTS_OF_SALE,
                defaultOrder = 9,
                title = "Puntos de Venta",
                metricText = "$activePosCount sucursales",
                icon = getLedgerTabModernIcon(LedgerTab.POINTS_OF_SALE),
                accentColor = emeraldTone
            ),
            HomeShortcutSpec(
                tab = LedgerTab.POS_JOSUE,
                defaultOrder = 10,
                title = "Punto de Venta",
                metricText = "Josué • Ruta GPS",
                icon = getLedgerTabModernIcon(LedgerTab.POS_JOSUE),
                accentColor = emeraldTone
            ),
            HomeShortcutSpec(
                tab = LedgerTab.VAULT,
                defaultOrder = 11,
                title = "Bóveda Segura",
                metricText = "AES-256 • Privada",
                icon = getLedgerTabModernIcon(LedgerTab.VAULT),
                accentColor = emeraldTone
            )
        )
    }

    val sortedShortcuts = remember(allShortcuts, favoriteTabNames) {
        allShortcuts.sortedWith(
            compareBy<HomeShortcutSpec> { spec ->
                val favIndex = favoriteTabNames.indexOf(spec.tab.name)
                if (favIndex >= 0) 0 else 1
            }.thenBy { spec ->
                val favIndex = favoriteTabNames.indexOf(spec.tab.name)
                if (favIndex >= 0) favIndex else spec.defaultOrder
            }
        )
    }

    if (showCustomizeFavoritesDialog) {
        AlertDialog(
            onDismissRequest = { showCustomizeFavoritesDialog = false },
            containerColor = colorScheme.surface,
            shape = RoundedCornerShape(26.dp),
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = champagneGold.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, champagneGold.copy(alpha = 0.38f)),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = champagneGold,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Text(
                        text = "Accesos favoritos",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(allShortcuts, key = { it.tab.name }) { spec ->
                        val isFav = spec.tab.name in favoriteTabNames
                        Surface(
                            onClick = { toggleFavorite(spec.tab.name) },
                            shape = RoundedCornerShape(16.dp),
                            color = if (isFav) {
                                champagneGold.copy(alpha = if (isDark) 0.14f else 0.10f)
                            } else {
                                colorScheme.surfaceContainerLow
                            },
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isFav) {
                                    champagneGold.copy(alpha = 0.55f)
                                } else {
                                    colorScheme.outlineVariant.copy(alpha = 0.45f)
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("favorite_dialog_item_${spec.tab.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(11.dp),
                                    color = spec.accentColor.copy(alpha = if (isDark) 0.20f else 0.12f),
                                    border = BorderStroke(1.dp, spec.accentColor.copy(alpha = 0.30f)),
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = spec.icon,
                                            contentDescription = null,
                                            tint = spec.accentColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = spec.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isFav) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )

                                Icon(
                                    imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                    contentDescription = if (isFav) "Quitar de favoritos" else "Agregar a favoritos",
                                    tint = if (isFav) champagneGold else colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showCustomizeFavoritesDialog = false },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("favorites_dialog_done_button")
                ) {
                    Text("Listo", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                if (favoriteTabNames.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            if (onExternalToggleFavorite != null) {
                                favoriteTabNames.toList().forEach { onExternalToggleFavorite(it) }
                            } else {
                                internalFavoriteTabNames = emptyList()
                                HomeFavoritesStore.saveFavorites(context, emptyList())
                            }
                        },
                        modifier = Modifier.testTag("favorites_dialog_clear_button")
                    ) {
                        Text("Restablecer")
                    }
                }
            }
        )
    }

    val columns = if (isExpandedScreen) 3 else 2

    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_gallery_grid"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            ExecutiveFinancialPulseHero(
                weekNumber = data.currentWeek,
                weeklyIncomeFormatted = currencyFormatter.format(data.currentWeekIncome),
                weeklyExpenseFormatted = currencyFormatter.format(data.currentWeekPaidExpenses),
                weeklyNetFormatted = currencyFormatter.format(weeklyNetBalance),
                heroGradient = themePreset.incomeHeroGradient,
                onClickIncome = { onNavigateToTab(LedgerTab.INCOME) },
                onClickExpense = { onNavigateToTab(LedgerTab.EXPENSES) },
                onClickSummary = { onNavigateToTab(LedgerTab.SUMMARY) }
            )
        }

        items(
            items = sortedShortcuts,
            key = { it.tab.name }
        ) { shortcut ->
            val isFavorite = shortcut.tab.name in favoriteTabNames
            HomeGalleryShortcutCard(
                shortcut = shortcut,
                isFavorite = isFavorite,
                isDark = isDark,
                starGold = champagneGold,
                onClick = { onNavigateToTab(shortcut.tab) },
                onToggleFavorite = { toggleFavorite(shortcut.tab.name) },
                modifier = Modifier.animateItem(
                    placementSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            )
        }
    }
}

@Composable
private fun ExecutiveFinancialPulseHero(
    weekNumber: Long,
    weeklyIncomeFormatted: String,
    weeklyExpenseFormatted: String,
    weeklyNetFormatted: String,
    heroGradient: List<Color>,
    onClickIncome: () -> Unit,
    onClickExpense: () -> Unit,
    onClickSummary: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClickSummary),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(heroGradient))
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.14f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.88f, size.height * 0.18f),
                            radius = size.width * 0.55f
                        ),
                        radius = size.width * 0.55f,
                        center = Offset(size.width * 0.88f, size.height * 0.18f)
                    )
                }
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "BALANCE SEMANAL",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.1.sp,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                        Text(
                            text = weeklyNetFormatted,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f))
                    ) {
                        Text(
                            text = "Sem $weekNumber",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = onClickIncome,
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White.copy(alpha = 0.11f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF34D399).copy(alpha = 0.24f),
                                modifier = Modifier.size(30.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                                        contentDescription = null,
                                        tint = Color(0xFF6EE7B7),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Ingresos",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.75f),
                                    maxLines = 1
                                )
                                Text(
                                    text = weeklyIncomeFormatted,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Surface(
                        onClick = onClickExpense,
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White.copy(alpha = 0.11f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFFE3A174).copy(alpha = 0.22f),
                                modifier = Modifier.size(30.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.TrendingDown,
                                        contentDescription = null,
                                        tint = Color(0xFFE3A174),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Gastos",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.75f),
                                    maxLines = 1
                                )
                                Text(
                                    text = weeklyExpenseFormatted,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeGalleryShortcutCard(
    shortcut: HomeShortcutSpec,
    isFavorite: Boolean,
    isDark: Boolean,
    starGold: Color,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme

    val containerColor by animateColorAsState(
        targetValue = if (isFavorite) {
            if (isDark) colorScheme.surfaceContainerHigh else colorScheme.surface
        } else {
            if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface
        },
        label = "shortcut_card_bg"
    )

    val borderColor by animateColorAsState(
        targetValue = if (isFavorite) {
            starGold.copy(alpha = if (isDark) 0.55f else 0.65f)
        } else {
            colorScheme.outlineVariant.copy(alpha = if (isDark) 0.35f else 0.55f)
        },
        label = "shortcut_card_border"
    )

    val cardElevation by animateDpAsState(
        targetValue = if (isFavorite) 3.dp else 1.dp,
        label = "shortcut_card_elevation"
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .height(126.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag("home_shortcut_card_${shortcut.tab.name.lowercase()}"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(if (isFavorite) 1.3.dp else 1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = cardElevation)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val glowColor = if (isFavorite) starGold else shortcut.accentColor
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                glowColor.copy(alpha = if (isDark) 0.13f else 0.08f),
                                Color.Transparent
                            ),
                            center = Offset(0f, 0f),
                            radius = size.width * 0.75f
                        ),
                        radius = size.width * 0.75f,
                        center = Offset(0f, 0f)
                    )
                }
                .padding(horizontal = 15.dp, vertical = 13.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = shortcut.accentColor.copy(alpha = if (isDark) 0.16f else 0.10f),
                        border = BorderStroke(
                            width = 1.dp,
                            color = shortcut.accentColor.copy(alpha = if (isDark) 0.32f else 0.22f)
                        ),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = shortcut.icon,
                                contentDescription = shortcut.title,
                                tint = shortcut.accentColor,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("home_shortcut_star_${shortcut.tab.name.lowercase()}")
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = if (isFavorite) {
                                "Quitar ${shortcut.title} de favoritos"
                            } else {
                                "Marcar ${shortcut.title} como favorito"
                            },
                            tint = if (isFavorite) {
                                starGold
                            } else {
                                colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
                            },
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = shortcut.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = shortcut.metricText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )

                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                            contentDescription = null,
                            tint = colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                            modifier = Modifier.size(10.dp)
                        )
                    }
                }
            }
        }
    }
}
