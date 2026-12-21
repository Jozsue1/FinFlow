package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import com.example.R
import com.example.assistant.VoiceExpenseLauncherHelper
import com.example.assistant.WhatsAppCommandProcessor
import com.example.data.model.InvestmentProduct
import com.example.data.model.LedgerTransaction
import com.example.data.model.PaymentPlan
import com.example.data.model.PaymentStatus
import com.example.data.model.TransactionType
import com.example.ui.components.AppOperationalPreferences
import com.example.ui.components.ExpandableWeekLedgerCard
import com.example.ui.components.KeyboardDismissOnBackHandler
import com.example.ui.components.MonthlyExpenseChart
import com.example.ui.components.SafeModalDialog
import com.example.ui.components.WhatsAppOriginBadge
import com.example.ui.components.cleanWhatsAppMarker
import com.example.ui.components.formatQuantityMax2Decimals
import com.example.ui.components.LiquidGlassVariant
import com.example.ui.components.groupTransactionsByDayOfWeek
import com.example.ui.components.liquidGlassButtonColors
import com.example.ui.components.liquidGlassIfEnabled
import com.example.ui.components.resolveExpenseConceptIcon
import com.example.ui.components.roundQuantity2Decimals
import com.example.ui.components.translateUnitToSpanish
import com.example.ui.components.translateUnitsInText
import com.example.ui.theme.AmberPending
import com.example.ui.theme.AmberPendingContainer
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFinFlowThemePreset
import com.example.ui.theme.OnAmberPendingContainer
import com.example.ui.theme.OnOutflowSlateContainer
import com.example.ui.theme.OutflowCopper
import com.example.ui.theme.OutflowSlate
import com.example.ui.theme.OutflowSlateContainer
import com.example.ui.theme.isDarkThemeActive
import com.example.ui.viewmodel.LedgerDashboardData
import com.example.ui.viewmodel.LedgerViewModel
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

private val EXPENSE_SPANISH_MONTHS = listOf(
    "Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
    "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre"
)

private val EXPENSE_SHORT_MONTHS_ES = listOf(
    "Ene", "Feb", "Mar", "Abr", "May", "Jun",
    "Jul", "Ago", "Sep", "Oct", "Nov", "Dic"
)

@Composable
fun ExpenseScreen(
    data: LedgerDashboardData,
    onOpenAddExpense: () -> Unit,
    onOpenQuickExpense: (InvestmentProduct?) -> Unit = {},
    onMarkAsPaid: (String) -> Unit,
    onBatchMarkAsPaid: ((List<String>) -> Unit)? = null,
    onBatchDeleteTransactions: ((List<LedgerTransaction>) -> Unit)? = null,
    onDeleteTransaction: (LedgerTransaction) -> Unit,
    onSelectTransaction: (LedgerTransaction) -> Unit = {},
    onMultiSelectionActiveChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val searchFocusRequester = remember { FocusRequester() }
    var searchFocusRequestId by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        AppOperationalPreferences.ensureLoaded(context)
    }
    val savedSurplusAmountBanner by AppOperationalPreferences.expenseWhatsAppSavedSurplusFlow.collectAsState()
    val surplusMemoryEnabledBanner by AppOperationalPreferences.expenseWhatsAppSurplusMemoryEnabledFlow.collectAsState()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showSearchBar by rememberSaveable { mutableStateOf(false) }
    var showChart by rememberSaveable { mutableStateOf(false) }
    var filterOnlyPending by rememberSaveable { mutableStateOf(false) }
    val weekExpandedOverrides = remember { mutableStateMapOf<String, Boolean>() }
    val dayExpandedOverrides = remember { mutableStateMapOf<Long, Boolean>() }
    val pendingWeekExpandedOverrides = remember { mutableStateMapOf<String, Boolean>() }
    val pendingDayExpandedOverrides = remember { mutableStateMapOf<Long, Boolean>() }
    LaunchedEffect(filterOnlyPending) {
        if (filterOnlyPending) {
            pendingWeekExpandedOverrides.clear()
            pendingDayExpandedOverrides.clear()
        }
    }
    val todayStartMillis = remember { PaymentPlan.startOfDayMillis(System.currentTimeMillis()) }
    val isSearchVisible = showSearchBar || searchQuery.isNotEmpty()

    LaunchedEffect(searchFocusRequestId) {
        if (searchFocusRequestId > 0) {
            if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
                listState.animateScrollToItem(0)
            }
        }
    }

    // Multi-selection state activated by long-pressing any expense record
    var selectedExpenseIdsCsv by rememberSaveable { mutableStateOf("") }
    var showWhatsAppCustomizeDialog by rememberSaveable { mutableStateOf(false) }
    var whatsAppDialogExpensesSnapshot by remember { mutableStateOf<List<LedgerTransaction>>(emptyList()) }
    var whatsAppDialogPaidIdsSnapshot by remember { mutableStateOf<Set<String>>(emptySet()) }
    var whatsAppDialogSessionId by remember { mutableIntStateOf(0) }
    var showConfirmBatchDeleteDialog by rememberSaveable { mutableStateOf(false) }
    val rawSelectedExpenseIds = remember(selectedExpenseIdsCsv) {
        selectedExpenseIdsCsv.split(",").filter { it.isNotBlank() }.toSet()
    }
    val validExpenseIds = remember(data.expenseTransactions) {
        data.expenseTransactions.map { it.id }.toSet()
    }
    val selectedExpenseIds = remember(rawSelectedExpenseIds, validExpenseIds) {
        rawSelectedExpenseIds.intersect(validExpenseIds)
    }
    val isSelectionMode = selectedExpenseIds.isNotEmpty()

    fun toggleExpenseSelection(tx: LedgerTransaction) {
        if (tx.id.isBlank()) return
        val next = if (tx.id in selectedExpenseIds) {
            selectedExpenseIds - tx.id
        } else {
            selectedExpenseIds + tx.id
        }
        selectedExpenseIdsCsv = next.joinToString(",")
    }

    fun clearExpenseSelection() {
        selectedExpenseIdsCsv = ""
    }

    LaunchedEffect(selectedExpenseIds, rawSelectedExpenseIds) {
        if (selectedExpenseIds.size != rawSelectedExpenseIds.size) {
            selectedExpenseIdsCsv = selectedExpenseIds.joinToString(",")
        }
    }

    LaunchedEffect(isSelectionMode) {
        if (!isSelectionMode) {
            showConfirmBatchDeleteDialog = false
        }
        onMultiSelectionActiveChange(isSelectionMode)
    }
    DisposableEffect(Unit) {
        onDispose {
            onMultiSelectionActiveChange(false)
        }
    }

    BackHandler(enabled = isSelectionMode) {
        clearExpenseSelection()
    }
    KeyboardDismissOnBackHandler()

    val selectedExpenses = remember(data.expenseTransactions, selectedExpenseIds) {
        if (selectedExpenseIds.isEmpty()) {
            emptyList()
        } else {
            data.expenseTransactions.filter { it.id in selectedExpenseIds }
        }
    }
    val selectedTotalAmount = remember(selectedExpenses) {
        selectedExpenses.sumOf { it.amount }
    }
    val pendingSelectedExpenses = remember(selectedExpenses) {
        selectedExpenses.filter { it.paymentStatus == PaymentStatus.PENDING.name }
    }
    val pendingSelectedIds = remember(pendingSelectedExpenses) {
        pendingSelectedExpenses.map { it.id }
    }
    val pendingSelectedAmount = remember(pendingSelectedExpenses) {
        pendingSelectedExpenses.sumOf { it.amount }
    }

    val searchMatchingTransactions by remember(data.expenseTransactions, searchQuery, filterOnlyPending) {
        derivedStateOf {
            val trimmed = searchQuery.trim()
            if (trimmed.isEmpty()) {
                emptyList()
            } else {
                data.expenseTransactions
                    .filter { tx ->
                        val matchesPending = !filterOnlyPending || tx.paymentStatus == PaymentStatus.PENDING.name
                        if (!matchesPending) {
                            false
                        } else {
                            val statusSpanish = if (tx.paymentStatus == PaymentStatus.PENDING.name) {
                                "pendiente"
                            } else {
                                "pagado"
                            }
                            LedgerViewModel.matchesSearchQuery(
                                query = trimmed,
                                textFields = listOf(
                                    tx.reason,
                                    tx.category,
                                    tx.details,
                                    tx.productName,
                                    tx.posName,
                                    tx.paymentStatus,
                                    statusSpanish
                                ),
                                numericAmountText = LedgerViewModel.formatAmount(tx.amount)
                            )
                        }
                    }
                    .sortedWith(
                        compareByDescending<LedgerTransaction> { PaymentPlan.startOfDayMillis(it.dateMillis) }
                            .thenBy { if (it.paymentStatus == PaymentStatus.PENDING.name) 0 else 1 }
                            .thenByDescending { PaymentPlan.normalizeCalendarDateMillis(it.dateMillis) }
                    )
            }
        }
    }

    val displayedExpenseGroups by remember(data.expenseGroups, data.expenseTransactions, searchQuery, filterOnlyPending) {
        derivedStateOf {
            val trimmed = searchQuery.trim()
            if (trimmed.isNotEmpty()) {
                emptyList()
            } else if (!filterOnlyPending) {
                data.expenseGroups
            } else {
                val matching = data.expenseTransactions.filter { tx ->
                    tx.paymentStatus == PaymentStatus.PENDING.name
                }
                LedgerViewModel.groupTransactionsByYearAndWeek(matching)
            }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("expense_screen_list"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = if (isSelectionMode) 156.dp else 96.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Weekly Activity Summary Dashboard at Top (slides upward and disappears when search or multi-selection is active)
        item(key = "expense_weekly_dashboard") {
            Column(modifier = Modifier.fillMaxWidth()) {
                AnimatedVisibility(
                    visible = !isSearchVisible && !isSelectionMode,
                    enter = slideInVertically(
                        initialOffsetY = { -it },
                        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
                    ) + expandVertically(
                        expandFrom = Alignment.Top,
                        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
                    ) + fadeIn(animationSpec = tween(durationMillis = 240)),
                    exit = slideOutVertically(
                        targetOffsetY = { -it },
                        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
                    ) + shrinkVertically(
                        shrinkTowards = Alignment.Top,
                        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
                    ) + fadeOut(animationSpec = tween(durationMillis = 180))
                ) {
                    ExpenseWeeklyDashboardCard(
                        data = data,
                        isPendingFilterActive = filterOnlyPending,
                        onTogglePendingFilter = { filterOnlyPending = !filterOnlyPending }
                    )
                }

                AnimatedVisibility(
                    visible = savedSurplusAmountBanner > 0.009 && !isSearchVisible,
                    enter = expandVertically(
                        expandFrom = Alignment.Top,
                        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
                    ) + fadeIn(animationSpec = tween(durationMillis = 200)),
                    exit = shrinkVertically(
                        shrinkTowards = Alignment.Top,
                        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                    ) + fadeOut(animationSpec = tween(durationMillis = 160))
                ) {
                    val surplusAccent = Color(0xFF16A34A)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = surplusAccent.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, surplusAccent.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .testTag("expense_saved_surplus_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Sobrante a favor: $${WhatsAppCommandProcessor.formatAmountCompact(savedSurplusAmountBanner)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = surplusAccent
                                )
                                Text(
                                    text = if (surplusMemoryEnabledBanner) {
                                        "Se descontará en tu próximo resumen de pago"
                                    } else {
                                        "Memoria desactivada (puedes aplicarlo al enviar)"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(
                                onClick = {
                                    AppOperationalPreferences.clearExpenseWhatsAppSavedSurplus(context)
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("expense_banner_clear_surplus_btn")
                            ) {
                                Text(
                                    text = "Limpiar",
                                    fontWeight = FontWeight.Bold,
                                    color = OutflowCopper
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = isSearchVisible,
                    enter = expandVertically(
                        expandFrom = Alignment.Top,
                        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
                    ) + fadeIn(animationSpec = tween(durationMillis = 220)),
                    exit = shrinkVertically(
                        shrinkTowards = Alignment.Top,
                        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                    ) + fadeOut(animationSpec = tween(durationMillis = 160))
                ) {
                    LaunchedEffect(searchFocusRequestId) {
                        if (searchFocusRequestId > 0) {
                            delay(90L)
                            runCatching {
                                searchFocusRequester.requestFocus()
                                keyboardController?.show()
                            }
                        }
                    }
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Buscar en gastos") },
                        placeholder = { Text("Buscar en gastos") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Buscar en gastos",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    if (searchQuery.isNotEmpty()) {
                                        searchQuery = ""
                                    } else {
                                        showSearchBar = false
                                        focusManager.clearFocus()
                                        keyboardController?.hide()
                                    }
                                },
                                modifier = Modifier.testTag("clear_expense_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Cerrar búsqueda"
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                keyboardController?.hide()
                                focusManager.clearFocus()
                            }
                        ),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(searchFocusRequester)
                            .testTag("expense_search_input")
                    )
                }
            }
        }

        // 2. Search Magnifying Glass Toggle, Compact Chart Toggle Button & Expense History Header
        item(key = "expense_search_and_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Historial de Gastos",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalIconButton(
                            onClick = {
                                VoiceExpenseLauncherHelper.launchVoiceExpenseCapture(context)
                            },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("open_voice_expense_button"),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = if (isDarkThemeActive) Color(0xFF0C4A6E) else Color(0xFFE0F2FE),
                                contentColor = if (isDarkThemeActive) Color(0xFF7DD3FC) else Color(0xFF0369A1)
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = "Registrar gasto por voz",
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        FilledTonalIconButton(
                            onClick = {
                                if (isSearchVisible) {
                                    showSearchBar = false
                                    searchQuery = ""
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                } else {
                                    showSearchBar = true
                                    searchFocusRequestId++
                                }
                            },
                            modifier = Modifier
                                .size(36.dp)
                                .liquidGlassIfEnabled(
                                    shape = CircleShape,
                                    tintColor = if (isSearchVisible) MaterialTheme.colorScheme.primary else Color(0xFF64748B),
                                    variant = LiquidGlassVariant.FROSTED,
                                    elevation = 4.dp
                                )
                                .testTag("toggle_expense_search_button"),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = if (isSearchVisible) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    if (isDarkThemeActive) Color(0xFF1E293B) else Color(0xFFE2E8F0)
                                },
                                contentColor = if (isSearchVisible) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = if (isSearchVisible) "Ocultar búsqueda" else "Buscar en gastos",
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        FilledTonalIconButton(
                            onClick = { showChart = !showChart },
                            modifier = Modifier
                                .size(36.dp)
                                .liquidGlassIfEnabled(
                                    shape = CircleShape,
                                    tintColor = if (showChart) Color(0xFF334155) else Color(0xFF64748B),
                                    variant = LiquidGlassVariant.FROSTED,
                                    elevation = 4.dp
                                )
                                .testTag("toggle_expense_chart_button"),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = if (showChart) {
                                    OutflowSlateContainer
                                } else {
                                    if (isDarkThemeActive) Color(0xFF1E293B) else Color(0xFFE2E8F0)
                                },
                                contentColor = if (showChart) {
                                    OnOutflowSlateContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ShowChart,
                                contentDescription = if (showChart) {
                                    "Ocultar gráfica de gastos"
                                } else {
                                    "Mostrar gráfica de gastos"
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
                    MonthlyExpenseChart(
                        expenseTransactions = data.expenseTransactions,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (filterOnlyPending) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFFEF3C7),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { filterOnlyPending = false }
                            .testTag("active_pending_filter_banner")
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
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FilterAlt,
                                    contentDescription = null,
                                    tint = Color(0xFFB45309),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Filtro activo: Solo gastos pendientes (${displayedExpenseGroups.sumOf { it.transactions.size }})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF78350F)
                                )
                            }
                            Text(
                                text = "Quitar filtro",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFB45309)
                            )
                        }
                    }
                }

                if (searchQuery.isNotBlank()) {
                    val totalMatches = searchMatchingTransactions.size
                    val matchingSum = remember(searchMatchingTransactions) {
                        searchMatchingTransactions.sumOf { it.amount }
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.36f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expense_search_results_summary")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "$totalMatches resultado${if (totalMatches == 1) "" else "s"} para \"${searchQuery.trim()}\"",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (totalMatches > 0) {
                                    Text(
                                        text = "Total acumulado: -$${LedgerViewModel.formatAmount(matchingSum)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = OutflowSlate
                                    )
                                }
                            }
                            TextButton(onClick = { searchQuery = "" }) {
                                Text("Ver todos", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        if (searchQuery.isNotBlank()) {
            if (searchMatchingTransactions.isEmpty()) {
                item(key = "empty_expense_search_state") {
                    EmptyLedgerCard(
                        title = "Sin coincidencias para \"${searchQuery.trim()}\"",
                        subtitle = "No se encontraron gastos con ese motivo, categoría, producto o monto.",
                        actionLabel = "Limpiar búsqueda",
                        onAction = { searchQuery = "" }
                    )
                }
            } else {
                items(
                    items = searchMatchingTransactions,
                    key = { "search_expense_${it.id}" }
                ) { tx ->
                    ExpenseSearchResultCard(
                        transaction = tx,
                        currentYear = data.currentYear,
                        currentWeek = data.currentWeek,
                        isSelectionMode = isSelectionMode,
                        isSelected = isSelectionMode && tx.id in selectedExpenseIds,
                        onSelect = {
                            if (isSelectionMode) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                toggleExpenseSelection(tx)
                            } else {
                                onSelectTransaction(tx)
                            }
                        },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            toggleExpenseSelection(tx)
                        },
                        onMarkAsPaid = onMarkAsPaid
                    )
                }
            }
        } else if (displayedExpenseGroups.isEmpty()) {
            item(key = "empty_expense_state") {
                if (filterOnlyPending) {
                    EmptyLedgerCard(
                        title = "No hay gastos pendientes",
                        subtitle = "¡Excelente! Todos tus gastos e inversiones están marcados como pagados.",
                        actionLabel = "Volver a mostrar todos los gastos",
                        onAction = { filterOnlyPending = false }
                    )
                } else {
                    EmptyLedgerCard(
                        title = "Sin gastos registrados aún",
                        subtitle = "Usa los botones de acceso rápido arriba o el botón (Gasto) para registrar una inversión o gasto.",
                        actionLabel = "Registrar primer gasto",
                        onAction = onOpenAddExpense
                    )
                }
            }
        } else {
            val activeWeekOverrides = if (filterOnlyPending) pendingWeekExpandedOverrides else weekExpandedOverrides
            val activeDayOverrides = if (filterOnlyPending) pendingDayExpandedOverrides else dayExpandedOverrides
            displayedExpenseGroups.forEachIndexed { groupIndex, group ->
                val weekKey = "${group.year}_${group.weekOfYear}"
                val isCurrentWeek = (group.year == data.currentYear && group.weekOfYear == data.currentWeek) || groupIndex == 0
                val defaultExpanded = isCurrentWeek || filterOnlyPending
                val isExpanded = activeWeekOverrides[weekKey] ?: defaultExpanded

                item(key = "expense_group_${if (filterOnlyPending) "pend_" else ""}$weekKey") {
                    val dayGroups = remember(group.transactions) {
                        groupTransactionsByDayOfWeek(group.transactions)
                    }
                    ExpandableWeekLedgerCard(
                        group = group,
                        mode = TransactionType.EXPENSE,
                        isCurrentWeek = isCurrentWeek,
                        isWeekExpanded = isExpanded,
                        onToggleWeekExpand = {
                            activeWeekOverrides[weekKey] = !isExpanded
                        },
                        dayGroups = dayGroups,
                        isDayExpandedProvider = { dayGroup, dayIndex ->
                            val isDefaultDayExpanded = filterOnlyPending ||
                                dayGroup.dayKey == todayStartMillis ||
                                dayIndex == 0
                            activeDayOverrides[dayGroup.dayKey] ?: isDefaultDayExpanded
                        },
                        onToggleDayExpand = { dayGroup, currentDayExpanded ->
                            activeDayOverrides[dayGroup.dayKey] = !currentDayExpanded
                        },
                        onMarkAsPaid = onMarkAsPaid,
                        onDeleteTransaction = onDeleteTransaction,
                        onSelectTransaction = { tx ->
                            if (isSelectionMode) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                toggleExpenseSelection(tx)
                            } else {
                                onSelectTransaction(tx)
                            }
                        },
                        isSelectionMode = isSelectionMode,
                        selectedTransactionIds = selectedExpenseIds,
                        onLongPressTransaction = { tx ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            toggleExpenseSelection(tx)
                        }
                    )
                }
            }
        }
    }

        AnimatedVisibility(
            visible = isSelectionMode,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
            ) + fadeIn(animationSpec = tween(durationMillis = 180)),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
            ) + fadeOut(animationSpec = tween(durationMillis = 150)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .widthIn(max = 760.dp)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            ExpenseMultiSelectFloatingBar(
                selectedCount = selectedExpenses.size,
                totalSelectedAmount = selectedTotalAmount,
                pendingCount = pendingSelectedIds.size,
                pendingAmount = pendingSelectedAmount,
                onClearSelection = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    clearExpenseSelection()
                },
                onMarkAllAsPaid = {
                    if (pendingSelectedIds.isNotEmpty()) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        val paidIdsSet = pendingSelectedIds.toSet()
                        val updatedSnapshot = selectedExpenses.map { tx ->
                            if (tx.id in paidIdsSet) {
                                tx.copy(paymentStatus = PaymentStatus.PAID.name)
                            } else {
                                tx
                            }
                        }
                        if (onBatchMarkAsPaid != null) {
                            onBatchMarkAsPaid(pendingSelectedIds)
                        } else {
                            pendingSelectedIds.forEach { id -> onMarkAsPaid(id) }
                        }
                        AppOperationalPreferences.ensureLoaded(context)
                        whatsAppDialogPaidIdsSnapshot = paidIdsSet
                        whatsAppDialogExpensesSnapshot = updatedSnapshot
                        whatsAppDialogSessionId++
                        clearExpenseSelection()
                        showWhatsAppCustomizeDialog = true
                    }
                },
                onShareWhatsApp = {
                    if (selectedExpenses.isNotEmpty()) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        AppOperationalPreferences.ensureLoaded(context)
                        whatsAppDialogPaidIdsSnapshot = emptySet()
                        whatsAppDialogExpensesSnapshot = selectedExpenses.toList()
                        whatsAppDialogSessionId++
                        showWhatsAppCustomizeDialog = true
                    }
                },
                onRequestDeleteSelected = {
                    if (selectedExpenses.isNotEmpty()) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showConfirmBatchDeleteDialog = true
                    }
                }
            )
        }
    }

    if (showConfirmBatchDeleteDialog && selectedExpenses.isNotEmpty()) {
        ExpenseBatchDeleteConfirmDialog(
            selectedExpenses = selectedExpenses,
            totalSelectedAmount = selectedTotalAmount,
            onDismiss = { showConfirmBatchDeleteDialog = false },
            onConfirmDelete = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                val toDelete = selectedExpenses.toList()
                showConfirmBatchDeleteDialog = false
                clearExpenseSelection()
                if (onBatchDeleteTransactions != null) {
                    onBatchDeleteTransactions(toDelete)
                } else {
                    toDelete.forEach { tx -> onDeleteTransaction(tx) }
                }
            }
        )
    }

    if (showWhatsAppCustomizeDialog && whatsAppDialogExpensesSnapshot.isNotEmpty()) {
        val defaultIncludePriorDebt by AppOperationalPreferences.expenseWhatsAppIncludePriorDebtFlow.collectAsState()
        val defaultSurplusMemoryEnabled by AppOperationalPreferences.expenseWhatsAppSurplusMemoryEnabledFlow.collectAsState()
        val savedSurplusAmount by AppOperationalPreferences.expenseWhatsAppSavedSurplusFlow.collectAsState()
        val configuredPhone by AppOperationalPreferences.expenseWhatsAppPhoneFlow.collectAsState()
        val effectiveAllExpenses = remember(data.expenseTransactions, whatsAppDialogPaidIdsSnapshot) {
            if (whatsAppDialogPaidIdsSnapshot.isEmpty()) {
                data.expenseTransactions
            } else {
                data.expenseTransactions.map { tx ->
                    if (tx.id in whatsAppDialogPaidIdsSnapshot) {
                        tx.copy(paymentStatus = PaymentStatus.PAID.name)
                    } else {
                        tx
                    }
                }
            }
        }
        androidx.compose.runtime.key(whatsAppDialogSessionId) {
            ExpenseWhatsAppCustomizeDialog(
                selectedExpenses = whatsAppDialogExpensesSnapshot,
                allExpenseTransactions = effectiveAllExpenses,
                todayIncomeTransactions = data.incomeTransactions,
                pointsOfSale = data.pointsOfSale,
                defaultIncludePriorDebt = defaultIncludePriorDebt,
                defaultApplyPriorSurplus = defaultSurplusMemoryEnabled,
                savedSurplusAmount = savedSurplusAmount,
                targetPhone = configuredPhone.ifBlank { AppOperationalPreferences.DEFAULT_EXPENSE_WHATSAPP_PHONE },
                onClearSavedSurplus = {
                    AppOperationalPreferences.clearExpenseWhatsAppSavedSurplus(context)
                },
                onDismiss = {
                    showWhatsAppCustomizeDialog = false
                    whatsAppDialogExpensesSnapshot = emptyList()
                    whatsAppDialogPaidIdsSnapshot = emptySet()
                },
                onSend = { finalMessage, targetPhone, updatedSurplusToSave ->
                    if (updatedSurplusToSave != null) {
                        AppOperationalPreferences.setExpenseWhatsAppSavedSurplus(context, updatedSurplusToSave)
                    }
                    showWhatsAppCustomizeDialog = false
                    whatsAppDialogExpensesSnapshot = emptyList()
                    whatsAppDialogPaidIdsSnapshot = emptySet()
                    sendExpenseSummaryViaWhatsApp(
                        context = context,
                        message = finalMessage,
                        rawPhone = targetPhone
                    )
                }
            )
        }
    }
}

@Composable
private fun ExpenseBatchDeleteConfirmDialog(
    selectedExpenses: List<LedgerTransaction>,
    totalSelectedAmount: Double,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    val count = selectedExpenses.size
    val previewItems = remember(selectedExpenses) { selectedExpenses.take(4) }
    val remainingCount = (count - previewItems.size).coerceAtLeast(0)

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("expense_batch_delete_confirm_dialog"),
        shape = RoundedCornerShape(24.dp),
        icon = {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        },
        title = {
            Text(
                text = if (count == 1) {
                    "¿Eliminar 1 gasto?"
                } else {
                    "¿Eliminar $count gastos?"
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (count == 1) {
                        "Se eliminará este registro de forma definitiva. Esta acción no se puede deshacer."
                    } else {
                        "Se eliminarán los $count registros seleccionados de forma definitiva. Esta acción no se puede deshacer."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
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
                            Text(
                                text = "Total seleccionado",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "$${LedgerViewModel.formatAmount(totalSelectedAmount)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
                        )

                        previewItems.forEach { tx ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "• ${resolveExpenseSummaryItemName(tx)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "$${LedgerViewModel.formatAmount(tx.amount)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        if (remainingCount > 0) {
                            Text(
                                text = if (remainingCount == 1) {
                                    "y 1 registro más..."
                                } else {
                                    "y $remainingCount registros más..."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("expense_batch_delete_cancel_btn")
            ) {
                Text("Cancelar")
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("expense_batch_delete_confirm_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Eliminar definitivamente",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    )
}

@Composable
private fun ExpenseMultiSelectFloatingBar(
    selectedCount: Int,
    totalSelectedAmount: Double,
    pendingCount: Int,
    pendingAmount: Double,
    onClearSelection: () -> Unit,
    onMarkAllAsPaid: () -> Unit,
    onShareWhatsApp: () -> Unit,
    onRequestDeleteSelected: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isDarkThemeActive
    val barBg = if (isDark) Color(0xFF0F172A) else Color(0xFF1E293B)
    val accentEmerald = Color(0xFF10B981)
    val accentEmeraldLight = Color(0xFF34D399)
    val whatsAppAccent = Color(0xFF25D366)
    val deleteAccent = Color(0xFFEF4444)
    val deleteIconTint = Color(0xFFFCA5A5)
    val hasPending = pendingCount > 0

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("expense_multi_select_floating_bar"),
        shape = RoundedCornerShape(22.dp),
        color = barBg,
        border = BorderStroke(1.25.dp, accentEmerald.copy(alpha = 0.55f)),
        shadowElevation = 10.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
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
                        onClick = onClearSelection,
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.14f),
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("expense_multi_select_close_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Deseleccionar todo",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (selectedCount == 1) {
                                "1 gasto seleccionado"
                            } else {
                                "$selectedCount gastos seleccionados"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.94f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (hasPending && pendingCount < selectedCount) {
                            Text(
                                text = "$pendingCount pendiente${if (pendingCount == 1) "" else "s"} • $${LedgerViewModel.formatAmount(pendingAmount)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFFDE68A),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Suma total",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.68f)
                    )
                    Text(
                        text = "$${LedgerViewModel.formatAmount(totalSelectedAmount)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.ExtraBold,
                        color = accentEmeraldLight,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.testTag("expense_multi_select_total_text")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onMarkAllAsPaid,
                    enabled = hasPending,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    colors = liquidGlassButtonColors(
                        containerColor = accentEmerald,
                        contentColor = Color.White,
                        disabledContainerColor = Color.White.copy(alpha = 0.12f),
                        disabledContentColor = Color.White.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .liquidGlassIfEnabled(
                            shape = RoundedCornerShape(14.dp),
                            tintColor = accentEmerald,
                            variant = LiquidGlassVariant.PRIMARY,
                            elevation = 6.dp
                        )
                        .testTag("expense_multi_select_mark_paid_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when {
                            !hasPending -> "Todos pagados"
                            pendingCount == 1 -> "Marcar pagado"
                            pendingCount < selectedCount -> "Pagar $pendingCount pend."
                            else -> "Marcar pagados ($pendingCount)"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    onClick = onShareWhatsApp,
                    enabled = selectedCount > 0,
                    shape = RoundedCornerShape(14.dp),
                    color = whatsAppAccent.copy(alpha = 0.18f),
                    border = BorderStroke(1.25.dp, whatsAppAccent.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlassIfEnabled(
                            shape = RoundedCornerShape(14.dp),
                            tintColor = whatsAppAccent,
                            variant = LiquidGlassVariant.TINTED_PILL,
                            elevation = 4.dp
                        )
                        .testTag("expense_multi_select_whatsapp_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_whatsapp),
                            contentDescription = "Enviar resumen por WhatsApp",
                            tint = Color.Unspecified,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                Surface(
                    onClick = onRequestDeleteSelected,
                    enabled = selectedCount > 0,
                    shape = RoundedCornerShape(14.dp),
                    color = deleteAccent.copy(alpha = 0.20f),
                    border = BorderStroke(1.25.dp, deleteAccent.copy(alpha = 0.70f)),
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlassIfEnabled(
                            shape = RoundedCornerShape(14.dp),
                            tintColor = deleteAccent,
                            variant = LiquidGlassVariant.TINTED_PILL,
                            elevation = 4.dp
                        )
                        .testTag("expense_multi_select_delete_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Eliminar gastos seleccionados",
                            tint = deleteIconTint,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun resolveExpenseSummaryItemName(tx: LedgerTransaction): String {
    val hasProductInfo = tx.productName.isNotBlank() || tx.productQuantity > 0.0
    val rawName = if (hasProductInfo) {
        tx.productName.ifBlank {
            translateUnitsInText(cleanWhatsAppMarker(tx.reason))
                .substringBefore("(")
                .trim()
                .ifBlank { "Inversión" }
        }
    } else {
        translateUnitsInText(
            cleanWhatsAppMarker(tx.reason).ifBlank { tx.category.ifBlank { "Gasto" } }
        )
    }
    return rawName.trim().replaceFirstChar { ch ->
        if (ch.isLowerCase()) ch.titlecase(Locale("es", "MX")) else ch.toString()
    }
}

private fun formatExpenseSummaryDayHeader(
    dayStartMillis: Long,
    todayStartMillis: Long
): String {
    val diffDays = ((todayStartMillis - dayStartMillis).toDouble() / 86_400_000.0).roundToLong()
    val cal = Calendar.getInstance(Locale("es", "MX")).apply {
        timeInMillis = dayStartMillis
    }
    if (diffDays in 1L..6L) {
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "Lunes:"
            Calendar.TUESDAY -> "Martes:"
            Calendar.WEDNESDAY -> "Miércoles:"
            Calendar.THURSDAY -> "Jueves:"
            Calendar.FRIDAY -> "Viernes:"
            Calendar.SATURDAY -> "Sábado:"
            Calendar.SUNDAY -> "Domingo:"
            else -> "Día anterior:"
        }
    }
    val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
    val monthIdx = cal.get(Calendar.MONTH).coerceIn(0, 11)
    val monthShort = EXPENSE_SHORT_MONTHS_ES[monthIdx]
    return "$dayOfMonth $monthShort:"
}

private enum class ExpenseSummaryStatusScope(val label: String) {
    ALL("Todos"),
    ONLY_PENDING("Pendientes"),
    ONLY_PAID("Pagados")
}

fun buildExpenseSummaryWhatsAppMessage(
    selectedExpenses: List<LedgerTransaction>,
    allExpenseTransactions: List<LedgerTransaction>,
    includePriorDebt: Boolean = true,
    saleDeductionAmount: Double = 500.0,
    saleDeductionLabel: String = "venta",
    priorSurplusAmount: Double = 0.0,
    deductFromPaidOnlyWhenMixed: Boolean = true,
    nowMillis: Long = System.currentTimeMillis()
): String {
    if (selectedExpenses.isEmpty()) return ""
    val todayStartMillis = PaymentPlan.startOfDayMillis(nowMillis)
    val sortedSelected = selectedExpenses.sortedBy { it.dateMillis }

    val (todayItems, otherItems) = sortedSelected.partition {
        PaymentPlan.startOfDayMillis(it.dateMillis) == todayStartMillis
    }
    val otherDayGroups = otherItems
        .groupBy { PaymentPlan.startOfDayMillis(it.dateMillis) }
        .entries
        .sortedByDescending { it.key }

    val priorPendingDebt = allExpenseTransactions
        .filter { tx ->
            tx.paymentStatus == PaymentStatus.PENDING.name &&
                PaymentPlan.startOfDayMillis(tx.dateMillis) < todayStartMillis
        }
        .sumOf { it.amount }

    fun formatCompact(value: Double): String = WhatsAppCommandProcessor.formatAmountCompact(value)

    fun formatExpenseLine(tx: LedgerTransaction): String {
        val name = resolveExpenseSummaryItemName(tx)
        val amt = formatCompact(tx.amount)
        return "- $name $$amt"
    }

    val totalAll = sortedSelected.sumOf { it.amount }
    val safeSaleDeduction = saleDeductionAmount.coerceAtLeast(0.0)
    val safePriorSurplus = priorSurplusAmount.coerceAtLeast(0.0)
    val totalCredits = safeSaleDeduction + safePriorSurplus
    val cleanLegend = saleDeductionLabel.trim().ifBlank { "venta" }

    fun appendTotalsAndOperation(sb: StringBuilder, baseAmount: Double) {
        sb.appendLine("*Total:* $${formatCompact(baseAmount)}")
        if (safeSaleDeduction > 0.0) {
            sb.appendLine("*Descuento ($cleanLegend):* -$${formatCompact(safeSaleDeduction)}")
        }
        if (safePriorSurplus > 0.0) {
            sb.appendLine("*Sobrante anterior:* -$${formatCompact(safePriorSurplus)}")
        }
        if (totalCredits > 0.0) {
            if (baseAmount >= totalCredits) {
                val cashRemainder = baseAmount - totalCredits
                val expr = when {
                    safeSaleDeduction > 0.0 && safePriorSurplus > 0.0 ->
                        "$${formatCompact(baseAmount)} - $${formatCompact(safeSaleDeduction)} - $${formatCompact(safePriorSurplus)}"
                    safeSaleDeduction > 0.0 ->
                        "$${formatCompact(baseAmount)} - $${formatCompact(safeSaleDeduction)}"
                    else ->
                        "$${formatCompact(baseAmount)} - $${formatCompact(safePriorSurplus)}"
                }
                sb.appendLine("*Operación:* $expr = *$${formatCompact(cashRemainder)}*")
            } else {
                val newSurplus = totalCredits - baseAmount
                val creditExpr = when {
                    safeSaleDeduction > 0.0 && safePriorSurplus > 0.0 ->
                        "($${formatCompact(safeSaleDeduction)} + $${formatCompact(safePriorSurplus)})"
                    safeSaleDeduction > 0.0 ->
                        "$${formatCompact(safeSaleDeduction)}"
                    else ->
                        "$${formatCompact(safePriorSurplus)}"
                }
                sb.appendLine("*Operación:* $creditExpr - $${formatCompact(baseAmount)} = *$${formatCompact(newSurplus)}* (sobrante)")
            }
        }
    }

    return buildString {
        if (todayItems.isNotEmpty()) {
            appendLine("*Inversión de Hoy:*")
            todayItems.forEach { tx ->
                appendLine(formatExpenseLine(tx))
            }
            if (otherDayGroups.isNotEmpty()) {
                val todaySubtotal = todayItems.sumOf { it.amount }
                appendLine("Subtotal hoy: $${formatCompact(todaySubtotal)}")
            }
        }

        if (otherDayGroups.isNotEmpty()) {
            if (todayItems.isNotEmpty()) appendLine()
            otherDayGroups.forEach { (dayStartMillis, dayItems) ->
                appendLine("*${formatExpenseSummaryDayHeader(dayStartMillis, todayStartMillis)}*")
                dayItems.forEach { tx ->
                    appendLine(formatExpenseLine(tx))
                }
            }
        }

        appendLine()
        appendTotalsAndOperation(this, totalAll)

        if (includePriorDebt && priorPendingDebt > 0.0) {
            append("*Deuda anterior:* $${formatCompact(priorPendingDebt)}")
        }
    }.trimEnd()
}

@Composable
private fun ExpenseWhatsAppCustomizeDialog(
    selectedExpenses: List<LedgerTransaction>,
    allExpenseTransactions: List<LedgerTransaction>,
    todayIncomeTransactions: List<LedgerTransaction>,
    pointsOfSale: List<com.example.data.model.PointOfSale>,
    defaultIncludePriorDebt: Boolean,
    defaultApplyPriorSurplus: Boolean,
    savedSurplusAmount: Double,
    targetPhone: String,
    onClearSavedSurplus: () -> Unit,
    onDismiss: () -> Unit,
    onSend: (message: String, phone: String, updatedSurplusToSave: Double?) -> Unit
) {
    val todayStartMillis = remember { PaymentPlan.startOfDayMillis(System.currentTimeMillis()) }

    val paidCount = remember(selectedExpenses) {
        selectedExpenses.count { it.paymentStatus != PaymentStatus.PENDING.name }
    }
    val pendingCount = remember(selectedExpenses) {
        selectedExpenses.count { it.paymentStatus == PaymentStatus.PENDING.name }
    }
    val hasBothStatuses = paidCount > 0 && pendingCount > 0

    var statusScopeName by rememberSaveable { mutableStateOf(ExpenseSummaryStatusScope.ALL.name) }
    val statusScope = remember(statusScopeName, hasBothStatuses) {
        if (!hasBothStatuses) {
            ExpenseSummaryStatusScope.ALL
        } else {
            ExpenseSummaryStatusScope.entries.firstOrNull { it.name == statusScopeName }
                ?: ExpenseSummaryStatusScope.ALL
        }
    }

    val scopedExpenses = remember(selectedExpenses, statusScope) {
        when (statusScope) {
            ExpenseSummaryStatusScope.ALL -> selectedExpenses
            ExpenseSummaryStatusScope.ONLY_PENDING ->
                selectedExpenses.filter { it.paymentStatus == PaymentStatus.PENDING.name }
            ExpenseSummaryStatusScope.ONLY_PAID ->
                selectedExpenses.filter { it.paymentStatus != PaymentStatus.PENDING.name }
        }
    }

    val scopedPaidTotal = remember(scopedExpenses) {
        scopedExpenses.filter { it.paymentStatus != PaymentStatus.PENDING.name }.sumOf { it.amount }
    }
    val scopedPendingTotal = remember(scopedExpenses) {
        scopedExpenses.filter { it.paymentStatus == PaymentStatus.PENDING.name }.sumOf { it.amount }
    }
    val scopedHasMixed = scopedPaidTotal > 0.0 && scopedPendingTotal > 0.0

    var saleAmountText by rememberSaveable { mutableStateOf("500") }
    var saleLegendText by rememberSaveable { mutableStateOf("venta") }
    var deductFromPaidOnlyWhenMixed by rememberSaveable { mutableStateOf(true) }
    var includePriorDebt by rememberSaveable(defaultIncludePriorDebt) {
        mutableStateOf(defaultIncludePriorDebt)
    }
    var applyPriorSurplus by rememberSaveable(defaultApplyPriorSurplus) {
        mutableStateOf(defaultApplyPriorSurplus)
    }
    var isManualEditMode by rememberSaveable { mutableStateOf(false) }
    var manualMessageText by remember { mutableStateOf("") }

    // Detect today's POS incomes (prioritizing Jacobo) as 1-tap quick-fill suggestions
    val todayPosQuickChips = remember(todayIncomeTransactions, pointsOfSale, todayStartMillis) {
        val todayPos = todayIncomeTransactions.filter { tx ->
            PaymentPlan.startOfDayMillis(tx.dateMillis) == todayStartMillis &&
                tx.amount > 0.0 &&
                (tx.isPosSaleTransaction(pointsOfSale) ||
                    tx.posName.contains("jacobo", ignoreCase = true) ||
                    tx.reason.contains("jacobo", ignoreCase = true))
        }
        val jacoboSum = todayPos.filter { tx ->
            tx.posName.contains("jacobo", ignoreCase = true) ||
                tx.reason.contains("jacobo", ignoreCase = true) ||
                tx.details.contains("jacobo", ignoreCase = true)
        }.sumOf { it.amount }
        val totalPosSum = todayPos.sumOf { it.amount }
        buildList {
            if (jacoboSum > 0.0) {
                add("Jacobo" to jacoboSum)
            }
            if (totalPosSum > 0.0 && kotlin.math.abs(totalPosSum - jacoboSum) > 0.5) {
                add("Ventas hoy" to totalPosSum)
            }
        }
    }

    val parsedSaleAmount = saleAmountText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val effectivePriorSurplus = if (applyPriorSurplus) savedSurplusAmount.coerceAtLeast(0.0) else 0.0
    val scopedTotalAll = remember(scopedExpenses) { scopedExpenses.sumOf { it.amount } }
    val resultingNextSurplus = ((parsedSaleAmount + effectivePriorSurplus) - scopedTotalAll)
        .coerceAtLeast(0.0)

    val generatedMessage = remember(
        scopedExpenses,
        allExpenseTransactions,
        includePriorDebt,
        parsedSaleAmount,
        saleLegendText,
        effectivePriorSurplus,
        deductFromPaidOnlyWhenMixed
    ) {
        buildExpenseSummaryWhatsAppMessage(
            selectedExpenses = scopedExpenses,
            allExpenseTransactions = allExpenseTransactions,
            includePriorDebt = includePriorDebt,
            saleDeductionAmount = parsedSaleAmount,
            saleDeductionLabel = saleLegendText,
            priorSurplusAmount = effectivePriorSurplus,
            deductFromPaidOnlyWhenMixed = deductFromPaidOnlyWhenMixed
        )
    }

    LaunchedEffect(generatedMessage, isManualEditMode) {
        if (!isManualEditMode) {
            manualMessageText = generatedMessage
        }
    }

    val finalMessageToSend = if (isManualEditMode) manualMessageText.trim() else generatedMessage
    val whatsAppGreen = Color(0xFF16A34A)

    SafeModalDialog(
        onDismissRequest = onDismiss,
        maxWidth = 540.dp
    ) { maxAvailableHeight ->
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxAvailableHeight)
                .testTag("expense_whatsapp_customize_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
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
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF25D366).copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_whatsapp),
                                contentDescription = null,
                                tint = Color.Unspecified,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Personalizar resumen",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = targetPhone,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = whatsAppGreen
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar")
                    }
                }

                // Filter chips when both Paid and Pending are in the selection
                if (hasBothStatuses) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            Triple(ExpenseSummaryStatusScope.ALL, "Todos", selectedExpenses.size),
                            Triple(ExpenseSummaryStatusScope.ONLY_PENDING, "Pendientes", pendingCount),
                            Triple(ExpenseSummaryStatusScope.ONLY_PAID, "Pagados", paidCount)
                        ).forEach { (scope, label, count) ->
                            FilterChip(
                                selected = statusScope == scope,
                                onClick = {
                                    statusScopeName = scope.name
                                    isManualEditMode = false
                                },
                                label = {
                                    Text(
                                        text = "$label ($count)",
                                        fontWeight = if (statusScope == scope) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                modifier = Modifier.testTag("expense_wa_scope_${scope.name.lowercase()}")
                            )
                        }
                    }
                }

                // Sale Offset Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = saleAmountText,
                                onValueChange = { raw ->
                                    saleAmountText = raw.filter { it.isDigit() || it == '.' }
                                    isManualEditMode = false
                                },
                                label = { Text("Descuento venta ($)") },
                                placeholder = { Text("500") },
                                prefix = { Text("-$") },
                                trailingIcon = if (saleAmountText.isNotEmpty()) {
                                    {
                                        IconButton(
                                            onClick = {
                                                saleAmountText = ""
                                                isManualEditMode = false
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Quitar descuento",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                } else {
                                    null
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("expense_wa_sale_amount_input")
                            )

                            OutlinedTextField(
                                value = saleLegendText,
                                onValueChange = {
                                    saleLegendText = it
                                    isManualEditMode = false
                                },
                                label = { Text("Leyenda") },
                                placeholder = { Text("venta") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1.1f)
                                    .testTag("expense_wa_sale_legend_input")
                            )
                        }

                        if (todayPosQuickChips.isNotEmpty() || saleAmountText != "500") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val is500Active = saleAmountText == "500"
                                FilterChip(
                                    selected = is500Active,
                                    onClick = {
                                        saleAmountText = if (is500Active) "" else "500"
                                        isManualEditMode = false
                                    },
                                    label = {
                                        Text(
                                            text = "Base $500",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                )
                                todayPosQuickChips.forEach { (chipLabel, amt) ->
                                    val amtClean = if (amt % 1.0 == 0.0) {
                                        amt.toLong().toString()
                                    } else {
                                        String.format(Locale.US, "%.2f", amt)
                                    }
                                    val isChipActive = saleAmountText == amtClean
                                    FilterChip(
                                        selected = isChipActive,
                                        onClick = {
                                            saleAmountText = if (isChipActive) "" else amtClean
                                            isManualEditMode = false
                                        },
                                        label = {
                                            Text(
                                                text = "$chipLabel $${WhatsAppCommandProcessor.formatAmountCompact(amt)}",
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Prior Debt Toggle
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            includePriorDebt = !includePriorDebt
                            isManualEditMode = false
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Incluir deuda anterior",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = includePriorDebt,
                            onCheckedChange = {
                                includePriorDebt = it
                                isManualEditMode = false
                            },
                            modifier = Modifier.testTag("expense_wa_prior_debt_switch")
                        )
                    }
                }

                // Prior Surplus Memory Toggle
                val hasSavedSurplus = savedSurplusAmount > 0.009
                val hasResultingSurplus = applyPriorSurplus && resultingNextSurplus > 0.009
                val surplusHighlightActive = applyPriorSurplus && (hasSavedSurplus || hasResultingSurplus)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (surplusHighlightActive) {
                        whatsAppGreen.copy(alpha = 0.09f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (surplusHighlightActive) {
                            whatsAppGreen.copy(alpha = 0.4f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            applyPriorSurplus = !applyPriorSurplus
                            isManualEditMode = false
                        }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (hasSavedSurplus) {
                                        "Descontar sobrante anterior"
                                    } else {
                                        "Recordar sobrante"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                val surplusSubtitle = when {
                                    hasSavedSurplus && hasResultingSurplus ->
                                        "Guardado: $${WhatsAppCommandProcessor.formatAmountCompact(savedSurplusAmount)} • Quedará: $${WhatsAppCommandProcessor.formatAmountCompact(resultingNextSurplus)}"
                                    hasSavedSurplus && applyPriorSurplus ->
                                        "Guardado: $${WhatsAppCommandProcessor.formatAmountCompact(savedSurplusAmount)} (se descontará al enviar)"
                                    hasSavedSurplus ->
                                        "Guardado: $${WhatsAppCommandProcessor.formatAmountCompact(savedSurplusAmount)} (sin aplicar ahora)"
                                    hasResultingSurplus ->
                                        "Se guardará sobrante de $${WhatsAppCommandProcessor.formatAmountCompact(resultingNextSurplus)}"
                                    applyPriorSurplus ->
                                        "Sin sobrante guardado (recordará si sobra)"
                                    else ->
                                        "Sin recordar sobrante en este pago"
                                }
                                Text(
                                    text = surplusSubtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (surplusHighlightActive) {
                                        whatsAppGreen
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = applyPriorSurplus,
                                onCheckedChange = {
                                    applyPriorSurplus = it
                                    isManualEditMode = false
                                },
                                modifier = Modifier.testTag("expense_wa_surplus_memory_switch")
                            )
                        }

                        if (hasSavedSurplus) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = {
                                        onClearSavedSurplus()
                                        isManualEditMode = false
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("expense_wa_clear_surplus_btn")
                                ) {
                                    Text(
                                        text = "Borrar sobrante guardado",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }

                // Preview / Direct Edit Box
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF25D366).copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, Color(0xFF25D366).copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Vista previa",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = whatsAppGreen
                            )
                            TextButton(
                                onClick = {
                                    if (!isManualEditMode) {
                                        manualMessageText = generatedMessage
                                        isManualEditMode = true
                                    } else {
                                        isManualEditMode = false
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("expense_wa_toggle_edit_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isManualEditMode) "Automático" else "Editar texto",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (isManualEditMode) {
                            OutlinedTextField(
                                value = manualMessageText,
                                onValueChange = { manualMessageText = it },
                                minLines = 5,
                                maxLines = 12,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("expense_wa_manual_text_input")
                            )
                        } else {
                            Text(
                                text = generatedMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("expense_wa_preview_text")
                            )
                        }
                    }
                }

                // Bottom Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Cancelar", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            if (finalMessageToSend.isNotBlank()) {
                                val nextSurplusToSave = if (applyPriorSurplus) resultingNextSurplus else null
                                onSend(finalMessageToSend, targetPhone, nextSurplusToSave)
                            }
                        },
                        enabled = finalMessageToSend.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF16A34A),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                            .testTag("expense_wa_confirm_send_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Enviar WhatsApp", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}

fun sendExpenseSummaryViaWhatsApp(
    context: Context,
    message: String,
    rawPhone: String
) {
    val cleanDigits = rawPhone.filter { it.isDigit() }
    val formattedPhone = when {
        cleanDigits.length == 10 -> "52$cleanDigits"
        cleanDigits.length >= 11 -> cleanDigits
        else -> ""
    }
    try {
        if (formattedPhone.isNotEmpty()) {
            val encoded = URLEncoder.encode(message, "UTF-8").replace("+", "%20")
            val uri = Uri.parse("https://wa.me/$formattedPhone?text=$encoded")
            val targets = listOf("com.whatsapp", "com.whatsapp.w4b", null)
            for (pkg in targets) {
                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                    if (pkg != null) setPackage(pkg)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val started = runCatching {
                    context.startActivity(intent)
                    true
                }.getOrDefault(false)
                if (started) return
            }
        }

        for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
                setPackage(pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val started = runCatching {
                context.startActivity(sendIntent)
                true
            }.getOrDefault(false)
            if (started) return
        }

        val chooser = Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
            },
            "Enviar gastos por WhatsApp"
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    } catch (e: Exception) {
        Toast.makeText(context, "No se pudo abrir WhatsApp: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun ExpenseWeeklyDashboardCard(
    data: LedgerDashboardData,
    isPendingFilterActive: Boolean = false,
    onTogglePendingFilter: () -> Unit = {}
) {
    val totalWeeklyOutflow = data.currentWeekPaidExpenses + data.currentWeekPendingExpenses
    val allPendingExpenses = remember(data.expenseTransactions) {
        data.expenseTransactions.filter { it.paymentStatus == PaymentStatus.PENDING.name }
    }
    val totalPendingAll = remember(allPendingExpenses) {
        allPendingExpenses.sumOf { it.amount }
    }
    val pendingCountAll = allPendingExpenses.size
    val currentWeekPending = data.currentWeekPendingExpenses
    val priorWeeksPending = (totalPendingAll - currentWeekPending).coerceAtLeast(0.0)

    val isDark = isDarkThemeActive
    val themePreset = LocalFinFlowThemePreset.current
    val gradientColors = if (isPendingFilterActive) {
        if (isDark) {
            listOf(Color(0xFF452408), Color(0xFF6B360C), Color(0xFF3A1D06))
        } else {
            listOf(Color(0xFFB45309), Color(0xFFD97706), Color(0xFF92400E))
        }
    } else {
        themePreset.expenseHeroGradient
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("expense_weekly_dashboard_card"),
        shape = RoundedCornerShape(22.dp),
        border = if (isPendingFilterActive) {
            BorderStroke(1.5.dp, Color(0xFFFBBF24).copy(alpha = 0.85f))
        } else {
            null
        },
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
                            text = if (isPendingFilterActive) {
                                "Inversión Pendiente Total"
                            } else {
                                "Gasto Total Semanal (Pagado + Pendiente)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isPendingFilterActive) {
                                Color(0xFFFEF3C7)
                            } else {
                                Color(0xFFCBD5E1)
                            }
                        )
                        Text(
                            text = "$${LedgerViewModel.formatAmount(if (isPendingFilterActive) totalPendingAll else totalWeeklyOutflow)}",
                            style = MaterialTheme.typography.headlineLarge,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.testTag("expense_dashboard_primary_amount")
                        )
                    }

                    if (isPendingFilterActive) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            onClick = onTogglePendingFilter,
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, Color(0xFFFDE68A).copy(alpha = 0.65f)),
                            modifier = Modifier.testTag("expense_pending_filter_clear_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "$pendingCountAll pend.",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    color = Color(0xFFFEF3C7)
                                )
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Quitar filtro pendiente",
                                    tint = Color(0xFFFEF3C7),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    } else if (data.currentWeekPendingExpenses > 0.0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isDark) Color(0xFF3D3019) else Color(0xFFF59E0B)
                        ) {
                            Text(
                                text = "Pendiente",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                color = if (isDark) Color(0xFFEED6A7) else Color(0xFF78350F),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Metric Pills (Weekly Summary vs Active Pending Filter Breakdown)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = if (isDark) 0.10f else 0.15f)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(
                                text = if (isPendingFilterActive) "Semanas anteriores" else "Gastos Pagados",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isPendingFilterActive) {
                                    Color(0xFFFEF3C7)
                                } else {
                                    Color(0xFFCBD5E1)
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$${LedgerViewModel.formatAmount(if (isPendingFilterActive) priorWeeksPending else data.currentWeekPaidExpenses)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    // Selectable "Inv. Pendientes" card that toggles the pending filter
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onTogglePendingFilter() }
                            .testTag("expense_pending_filter_card"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isPendingFilterActive) {
                            Color.White.copy(alpha = if (isDark) 0.22f else 0.26f)
                        } else {
                            Color.White.copy(alpha = if (isDark) 0.08f else 0.12f)
                        },
                        border = if (isPendingFilterActive) {
                            BorderStroke(1.5.dp, Color(0xFFFDE68A))
                        } else {
                            BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                        }
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isPendingFilterActive) "Esta semana" else "Inv. Pendientes",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (isPendingFilterActive) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isPendingFilterActive) {
                                        Color(0xFFFEF3C7)
                                    } else if (isDark) {
                                        Color(0xFFE8D3A2)
                                    } else {
                                        Color(0xFFFDE68A)
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    imageVector = if (isPendingFilterActive) Icons.Default.CheckCircle else Icons.Default.FilterAlt,
                                    contentDescription = if (isPendingFilterActive) "Filtro pendiente activo" else "Filtrar pendientes",
                                    tint = if (isPendingFilterActive) {
                                        Color(0xFFFEF3C7)
                                    } else if (isDark) {
                                        Color(0xFFE8D3A2)
                                    } else {
                                        Color(0xFFFDE68A)
                                    },
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = "$${LedgerViewModel.formatAmount(currentWeekPending)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = if (isPendingFilterActive) {
                                    Color.White
                                } else if (isDark) {
                                    Color(0xFFE8D3A2)
                                } else {
                                    Color(0xFFFDE68A)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

private val EXPENSE_SEARCH_DATE_FORMAT = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("EEE d MMM yyyy", Locale("es", "MX"))
}

private fun formatExpenseSearchDate(millis: Long): String {
    if (millis <= 0L) return "Hoy"
    val normalized = PaymentPlan.normalizeCalendarDateMillis(millis)
    val raw = EXPENSE_SEARCH_DATE_FORMAT.get()!!.format(Date(normalized)).replace(".", "")
    return raw.replaceFirstChar { ch ->
        if (ch.isLowerCase()) ch.titlecase(Locale("es", "MX")) else ch.toString()
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ExpenseSearchResultCard(
    transaction: LedgerTransaction,
    currentYear: Long,
    currentWeek: Long,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onLongClick: () -> Unit,
    onMarkAsPaid: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isDarkThemeActive
    val isPending = transaction.paymentStatus == PaymentStatus.PENDING.name
    val hasProductInfo = transaction.productName.isNotBlank() || transaction.productQuantity > 0.0

    val primaryLabel = remember(transaction, hasProductInfo) {
        if (hasProductInfo) {
            transaction.productName.ifBlank {
                translateUnitsInText(cleanWhatsAppMarker(transaction.reason))
                    .substringBefore("(")
                    .trim()
                    .ifBlank { "Inversión" }
            }
        } else {
            translateUnitsInText(cleanWhatsAppMarker(transaction.reason).ifBlank { transaction.category.ifBlank { "Gasto" } })
        }
    }

    val formattedQuantitySpanish = remember(transaction, hasProductInfo) {
        when {
            hasProductInfo && InvestmentProduct.isFreeSaleUnit(transaction.productUnit) -> "Venta libre"
            hasProductInfo && transaction.productQuantity > 0.0 -> {
                val roundedQty = roundQuantity2Decimals(transaction.productQuantity)
                val qtyStr = formatQuantityMax2Decimals(roundedQty)
                val unitEs = translateUnitToSpanish(
                    rawUnit = transaction.productUnit.ifBlank { "unidades" },
                    quantity = roundedQty
                )
                "$qtyStr $unitEs"
            }
            else -> ""
        }
    }

    val cleanDetails = remember(transaction.details) {
        cleanWhatsAppMarker(transaction.details)
    }

    val (txYear, txWeek) = remember(transaction.dateMillis) {
        LedgerTransaction.computeYearAndWeek(transaction.dateMillis)
    }
    val isCurrentWeek = txYear == currentYear && txWeek == currentWeek
    val formattedDate = remember(transaction.dateMillis) {
        formatExpenseSearchDate(transaction.dateMillis)
    }
    val conceptIcon = remember(primaryLabel, transaction.category) {
        resolveExpenseConceptIcon(primaryLabel, transaction.category)
    }

    val selectionAccent = if (isDark) Color(0xFF34D399) else Color(0xFF059669)
    val cardContainerColor = when {
        isSelected -> selectionAccent.copy(alpha = if (isDark) 0.16f else 0.09f)
        else -> MaterialTheme.colorScheme.surface
    }
    val cardBorder = when {
        isSelected -> BorderStroke(1.8.dp, selectionAccent)
        isPending -> BorderStroke(1.2.dp, AmberPending.copy(alpha = 0.55f))
        else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f))
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .combinedClickable(
                onClick = onSelect,
                onLongClick = onLongClick
            )
            .testTag("search_expense_card_${transaction.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = cardContainerColor),
        border = cardBorder,
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 4.dp else 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            // Top Row: Concept Icon + Title/Metadata + Week Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isSelectionMode) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) selectionAccent else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .border(
                                width = if (isSelected) 0.dp else 1.5.dp,
                                color = if (isSelected) selectionAccent else MaterialTheme.colorScheme.outlineVariant,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Seleccionado",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isPending) {
                            AmberPendingContainer
                        } else {
                            OutflowSlateContainer
                        },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = conceptIcon,
                                contentDescription = primaryLabel,
                                tint = if (isPending) {
                                    OnAmberPendingContainer
                                } else {
                                    OnOutflowSlateContainer
                                },
                                modifier = Modifier.size(22.dp)
                            )
                        }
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
                            text = primaryLabel,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (transaction.isFromWhatsApp) {
                            WhatsAppOriginBadge(
                                modifier = Modifier.testTag("tx_whatsapp_badge_${transaction.id}")
                            )
                        }
                    }

                    val subtitleParts = buildList {
                        if (formattedQuantitySpanish.isNotBlank()) add(formattedQuantitySpanish)
                        if (transaction.category.isNotBlank()) add(transaction.category)
                    }
                    if (subtitleParts.isNotEmpty()) {
                        Text(
                            text = subtitleParts.joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Prominent Week Pill
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isCurrentWeek) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isCurrentWeek) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                        }
                    ),
                    modifier = Modifier.testTag("search_expense_week_${transaction.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DateRange,
                            contentDescription = null,
                            tint = if (isCurrentWeek) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (isCurrentWeek) "Sem $txWeek • Actual" else "Sem $txWeek · $txYear",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            color = if (isCurrentWeek) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            }
                        )
                    }
                }
            }

            if (cleanDetails.isNotBlank() && !cleanDetails.equals(primaryLabel, ignoreCase = true)) {
                Text(
                    text = cleanDetails,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.88f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Bottom Structured Metadata & Amount Strip (Date + Status + Amount)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.42f else 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarToday,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = formattedDate,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("search_expense_date_${transaction.id}")
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isPending) {
                                AmberPendingContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = if (isPending) {
                                null
                            } else {
                                BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (isPending) {
                                    Icon(
                                        imageVector = Icons.Default.Schedule,
                                        contentDescription = null,
                                        tint = OnAmberPendingContainer,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                                Text(
                                    text = if (isPending) "Pendiente" else "Pagado",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isPending) {
                                        OnAmberPendingContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "MONTO",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                letterSpacing = 0.6.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "-$${LedgerViewModel.formatAmount(transaction.amount)}",
                                style = MaterialTheme.typography.titleLarge,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                softWrap = false,
                                color = if (isPending) AmberPending else OutflowSlate,
                                modifier = Modifier.testTag("search_expense_amount_${transaction.id}")
                            )
                        }

                        if (isPending && !isSelectionMode) {
                            FilledTonalIconButton(
                                onClick = { onMarkAsPaid(transaction.id) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("mark_paid_${transaction.id}"),
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Marcar como pagado",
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

