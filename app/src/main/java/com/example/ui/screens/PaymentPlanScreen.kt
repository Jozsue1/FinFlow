package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.draw.scale
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreTime
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.reminders.PaymentPlanReminderManager
import com.example.ui.components.AttachReceiptOptionalCard
import com.example.ui.components.CenteredSelectionPopupDialog
import com.example.ui.components.DailyReserveScope
import com.example.ui.components.DeferPaymentPlanDialog
import com.example.ui.components.DeliverPlanFundsDialog
import com.example.ui.components.DetailOverviewAccountBreakdownSection
import com.example.ui.components.GroupedContributionsHistoryCard
import com.example.ui.components.MonthlyContributionsLineChart
import com.example.ui.components.PaymentNonWorkingCalendarDialog
import com.example.ui.components.PaymentPlanPreferences
import com.example.ui.components.PaymentWithReceiptCard
import com.example.ui.components.PayrollPlanEmployeeActionDialog
import com.example.ui.components.PayrollPlanReferencedTableCard
import com.example.ui.components.PopupSelectorOption
import com.example.ui.components.ReceiptViewerDialog
import com.example.ui.components.SafeModalDialog
import com.example.ui.components.TransferPlanFundsDialog
import com.example.ui.components.buildPaymentAccountLocationBreakdown
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ContributionStatus
import com.example.data.model.DayTrafficLightIndicator
import com.example.data.model.EmployeeRecord
import com.example.data.model.FinancialAccount
import com.example.data.model.FinancialAccountType
import com.example.data.model.FlexiblePaymentFrequency
import com.example.data.model.LedgerTransaction
import com.example.data.model.PaymentContribution
import com.example.data.model.PaymentPlan
import com.example.data.model.PaymentPlanFrequency
import com.example.data.model.PaymentPlanReceipt
import com.example.data.model.PaymentPlanStatus
import com.example.data.model.PayrollRecord
import com.example.data.model.TrafficLightStatus
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.WarningAmber
import com.example.ui.components.OverdueAlertQuickStrip
import com.example.ui.components.OverdueHighlightPalette
import com.example.ui.components.PaymentProgressRing
import com.example.ui.components.rememberOverduePaletteTokens
import com.example.ui.components.KeyboardDismissOnBackHandler
import com.example.ui.components.LongPressSuccessBurstController
import com.example.ui.components.SafeFormAlertDialog
import com.example.ui.components.dismissSoftKeyboardNow
import com.example.ui.components.isSoftKeyboardCurrentlyVisible
import com.example.ui.components.WhatsAppOriginBadge
import com.example.ui.components.cleanWhatsAppMarker
import com.example.ui.theme.LocalFinFlowThemePreset
import com.example.ui.theme.isDarkThemeActive
import com.example.ui.viewmodel.EmployeePayrollPlanRow
import com.example.ui.viewmodel.FinancialAccountUiModel
import com.example.ui.viewmodel.LedgerDashboardData
import com.example.ui.viewmodel.LedgerViewModel
import com.example.ui.viewmodel.LedgerViewModel.Companion.formatAmount
import com.example.ui.viewmodel.ReadyPlanForLoanUiModel
import com.example.ui.viewmodel.PaymentPlanUiModel
import com.example.ui.viewmodel.PaymentPlanWeekGroup
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val TrafficGreen: Color
    @Composable get() = if (isDarkThemeActive) Color(0xFF34D399) else Color(0xFF10B981)
private val TrafficGreenBg: Color
    @Composable get() = if (isDarkThemeActive) Color(0xFF1C352C) else Color(0xFFDCFCE7)
private val TrafficRed: Color
    @Composable get() = if (isDarkThemeActive) Color(0xFFFF4D6D) else Color(0xFFE11D48)
private val TrafficRedBg: Color
    @Composable get() = if (isDarkThemeActive) Color(0xFF2D121C) else Color(0xFFFFE4E6)
private val TrafficAmber: Color
    @Composable get() = if (isDarkThemeActive) Color(0xFFFBBF24) else Color(0xFFF59E0B)
private val TrafficInactiveDot: Color
    @Composable get() = if (isDarkThemeActive) Color(0xFF475569) else Color(0xFFE2E8F0)

private val PinStarGold: Color
    @Composable get() = if (isDarkThemeActive) Color(0xFFFBBF24) else Color(0xFFF59E0B)

object PinnedPaymentPlansStore {
    private const val PREFS_NAME = "pinned_payment_plans_prefs"
    private const val KEY_PINNED_PLAN_IDS = "pinned_plan_ids_csv"

    fun loadPinnedIds(context: android.content.Context): List<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_PINNED_PLAN_IDS, null)
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }

    fun savePinnedIds(context: android.content.Context, pinnedIds: List<String>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_PINNED_PLAN_IDS, pinnedIds.distinct().joinToString(",")).apply()
    }
}

@Composable
private fun PinCardStarButton(
    isPinned: Boolean,
    onTogglePin: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val gold = PinStarGold
    val bgColor = if (isPinned) {
        gold.copy(alpha = if (isDarkThemeActive) 0.20f else 0.14f)
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDarkThemeActive) 0.07f else 0.05f)
    }
    val borderColor = if (isPinned) {
        gold.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    }

    Surface(
        onClick = onTogglePin,
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .size(30.dp)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (isPinned) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = if (isPinned) "Desfijar tarjeta" else "Fijar tarjeta al inicio",
                tint = if (isPinned) gold else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

private fun formatShortDueDayMonth(millis: Long): String {
    val normalized = PaymentPlan.normalizeCalendarDateMillis(millis)
    val sdf = SimpleDateFormat("dd MMM", Locale("es", "MX"))
    return sdf.format(Date(normalized)).lowercase(Locale("es", "MX")).replace(".", "")
}

/**
 * Formats a payment plan's due-date label using relative weekday wording for plans
 * whose due date falls in the current Sunday-to-Saturday week ("Vence el lunes") or the
 * following Sunday-to-Saturday week ("Vence el próximo martes"). Starting on Sundays,
 * Monday through Saturday of the upcoming week display directly as "Vence el lunes",
 * "Vence el martes", etc. Any plan outside those two weeks uses [fallback].
 */
private fun formatPlanDueLabel(
    dueDateMillis: Long,
    referenceMillis: Long = System.currentTimeMillis(),
    fallback: () -> String
): String {
    if (dueDateMillis <= 0L) return fallback()
    val normalizedDue = PaymentPlan.normalizeCalendarDateMillis(dueDateMillis)
    val normalizedRef = PaymentPlan.normalizeCalendarDateMillis(referenceMillis)
    val currentWeekStart = PaymentPlan.startOfCustomWeekMillis(
        dateMillis = normalizedRef,
        weekStartDayOfWeek = Calendar.SUNDAY
    )
    val nextWeekRefMillis = Calendar.getInstance().apply {
        timeInMillis = normalizedRef
        add(Calendar.DAY_OF_YEAR, 7)
    }.timeInMillis
    val nextWeekStart = PaymentPlan.startOfCustomWeekMillis(
        dateMillis = nextWeekRefMillis,
        weekStartDayOfWeek = Calendar.SUNDAY
    )
    val dueWeekStart = PaymentPlan.startOfCustomWeekMillis(
        dateMillis = normalizedDue,
        weekStartDayOfWeek = Calendar.SUNDAY
    )
    val dayName = dayOfWeekSpanishName(normalizedDue).lowercase(Locale("es", "MX"))
    if (dayName.isEmpty()) return fallback()
    return when (dueWeekStart) {
        currentWeekStart -> "Vence el $dayName"
        nextWeekStart -> "Vence el próximo $dayName"
        else -> fallback()
    }
}

private fun computeCardPendingContributionAmount(
    planUi: PaymentPlanUiModel,
    useFullRemaining: Boolean = false,
    nonWorkingDateKeys: Set<String> = emptySet()
): Double {
    if (planUi.remainingAmount <= 0.009) return 0.0
    if (useFullRemaining) return planUi.remainingAmount
    val plan = planUi.plan
    if (plan.isFlexibleMinimumPlan) {
        return plan.minimumContributionAmount
            .coerceAtLeast(1.0)
            .coerceAtMost(planUi.remainingAmount)
    }
    val todayStart = PaymentPlan.startOfDayMillis(System.currentTimeMillis())
    val planDueDay = PaymentPlan.startOfDayMillis(plan.dueDateMillis)
    val planStartDay = PaymentPlan.startOfDayMillis(
        if (plan.startDateMillis > 0L) plan.startDateMillis else todayStart
    ).coerceAtMost(planDueDay)
    val totalCycleDays = PaymentPlan.countBusinessDaysMonToSat(
        fromMillis = planStartDay,
        toMillis = planDueDay,
        nonWorkingDateKeys = nonWorkingDateKeys
    ).coerceAtLeast(1)
    val baseDailyRounded10 = PaymentPlan.roundToNearestTen(plan.totalAmount / totalCycleDays.toDouble())
    val positiveContribsCount = planUi.contributions.count { it.amount > 0.0 }
    val isLastOrOverdue = todayStart >= planDueDay ||
        planUi.businessDaysRemaining <= 1 ||
        positiveContribsCount >= totalCycleDays - 1 ||
        planUi.remainingAmount <= baseDailyRounded10 ||
        planUi.recommendedContributionRounded10 >= planUi.remainingAmount
    return if (isLastOrOverdue) {
        planUi.remainingAmount
    } else {
        planUi.recommendedContributionRounded10
            .coerceAtLeast(10.0)
            .coerceAtMost(planUi.remainingAmount)
    }
}

@Composable
fun PaymentPlanScreen(
    data: LedgerDashboardData,
    onOpenCreatePlan: () -> Unit,
    onSelectPlan: (PaymentPlanUiModel) -> Unit,
    onQuickApplySuggestedContribution: (PaymentPlanUiModel) -> Unit,
    onDeliverEnCajaPayments: (PaymentPlanUiModel) -> Unit = {},
    onBatchApplyContributions: ((List<Pair<PaymentPlanUiModel, Double>>) -> Unit)? = null,
    onMarkPlanAsPaid: (PaymentPlanUiModel) -> Unit = {},
    onToggleNonWorkingDateKey: (String) -> Unit = {},
    onClearNonWorkingDateKeys: (Set<String>) -> Unit = {},
    onMultiSelectionActiveChange: (Boolean) -> Unit = {},
    nestedScrollConnection: NestedScrollConnection? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val searchFocusRequester = remember { FocusRequester() }
    var searchFocusRequestId by remember { mutableIntStateOf(0) }

    LaunchedEffect(searchFocusRequestId) {
        if (searchFocusRequestId > 0) {
            if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
                listState.animateScrollToItem(0)
            }
        }
    }

    val showTrafficLightChart by PaymentPlanPreferences.showTrafficLightChartFlow.collectAsStateWithLifecycle()
    val dailyReserveScope by PaymentPlanPreferences.dailyReserveScopeFlow.collectAsStateWithLifecycle()
    val customReadyGroups by ReadyAccountGroupStore.observeCustomGroups(context).collectAsStateWithLifecycle()
    val allKnownPlansForFolders = remember(data.paymentPlans, data.completedPaymentPlans) {
        data.paymentPlans + data.completedPaymentPlans
    }
    LaunchedEffect(context) {
        PaymentPlanPreferences.ensureLoaded(context)
    }

    var pinnedPlanIds by remember {
        mutableStateOf(PinnedPaymentPlansStore.loadPinnedIds(context))
    }
    fun togglePinPlan(planId: String) {
        if (planId.isBlank()) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val next = if (planId in pinnedPlanIds) {
            pinnedPlanIds.filterNot { it == planId }
        } else {
            listOf(planId) + pinnedPlanIds
        }
        pinnedPlanIds = next
        PinnedPaymentPlansStore.savePinnedIds(context, next)
    }

    // Multi-selection state activated by long-pressing any active payment plan card
    var selectedPlanIdsCsv by rememberSaveable { mutableStateOf("") }
    val selectedPlanIds = remember(selectedPlanIdsCsv) {
        selectedPlanIdsCsv.split(",").filter { it.isNotBlank() }.toSet()
    }
    var sumFullRemainingMode by rememberSaveable { mutableStateOf(false) }
    // Optional per-card override for full remaining vs daily suggested contribution
    var fullRemainingCardIdsCsv by rememberSaveable { mutableStateOf("") }
    val fullRemainingCardIds = remember(fullRemainingCardIdsCsv) {
        fullRemainingCardIdsCsv.split(",").filter { it.isNotBlank() }.toSet()
    }

    fun isCardUsingFullAccountTotal(planId: String): Boolean {
        return sumFullRemainingMode || planId in fullRemainingCardIds
    }

    fun setCardContributionOption(planId: String, useFullTotal: Boolean) {
        if (planId.isBlank()) return
        if (sumFullRemainingMode && !useFullTotal) {
            // Switch global flag off and keep all other currently selected cards in fullRemainingCardIds
            val others = (selectedPlanIds - planId)
            sumFullRemainingMode = false
            fullRemainingCardIdsCsv = others.joinToString(",")
        } else {
            val next = if (useFullTotal) {
                fullRemainingCardIds + planId
            } else {
                fullRemainingCardIds - planId
            }
            fullRemainingCardIdsCsv = next.joinToString(",")
            if (selectedPlanIds.isNotEmpty() && selectedPlanIds.all { it in next }) {
                sumFullRemainingMode = true
            }
        }
    }

    fun toggleSelectPlanForBatch(planUi: PaymentPlanUiModel) {
        val planId = planUi.plan.id
        if (planId.isBlank()) return
        // Payroll plans must always attribute contributions to a specific employee inside the detail screen
        if (LedgerViewModel.resolvePayrollPlanYearAndWeek(planUi) != null) return
        if (planUi.remainingAmount <= 0.009 && planId !in selectedPlanIds) return
        val next = if (planId in selectedPlanIds) {
            selectedPlanIds - planId
        } else {
            selectedPlanIds + planId
        }
        selectedPlanIdsCsv = next.joinToString(",")
        if (next.isEmpty()) {
            fullRemainingCardIdsCsv = ""
            sumFullRemainingMode = false
        }
    }

    fun clearBatchSelection() {
        selectedPlanIdsCsv = ""
        fullRemainingCardIdsCsv = ""
        sumFullRemainingMode = false
    }

    BackHandler(enabled = selectedPlanIds.isNotEmpty()) {
        clearBatchSelection()
    }
    KeyboardDismissOnBackHandler()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    // Collapsible "Pagos listos para pagar" dropdown (only used when > 1 plan is ready to pay; collapsed by default)
    var showReadyToPayDropdown by rememberSaveable { mutableStateOf(false) }
    // Global collapsible "Pagos Programados" section (collapsed by default)
    var showScheduledPaymentsSection by rememberSaveable { mutableStateOf(false) }
    // Collapsible scheduled years inside "Pagos Programados"
    var expandedScheduledYearsCsv by rememberSaveable { mutableStateOf("") }
    val expandedScheduledYearKeys = remember(expandedScheduledYearsCsv) {
        expandedScheduledYearsCsv.split(",").filter { it.isNotBlank() }.toSet()
    }
    fun toggleScheduledYear(yearKey: String) {
        val next = if (expandedScheduledYearKeys.contains(yearKey)) {
            expandedScheduledYearKeys - yearKey
        } else {
            expandedScheduledYearKeys + yearKey
        }
        expandedScheduledYearsCsv = next.joinToString(",")
    }

    // Collapsed scheduled weeks (e.g., Week 41, Week 42, Week 43...) remain collapsed until selected
    var expandedScheduledWeeksCsv by rememberSaveable { mutableStateOf("") }
    val expandedScheduledWeekKeys = remember(expandedScheduledWeeksCsv) {
        expandedScheduledWeeksCsv.split(",").filter { it.isNotBlank() }.toSet()
    }
    fun toggleScheduledWeek(weekKey: String) {
        val next = if (expandedScheduledWeekKeys.contains(weekKey)) {
            expandedScheduledWeekKeys - weekKey
        } else {
            expandedScheduledWeekKeys + weekKey
        }
        expandedScheduledWeeksCsv = next.joinToString(",")
    }

    // Completed payments section is collapsed by default (false)
    var showCompletedPaymentsSection by rememberSaveable { mutableStateOf(false) }
    // Completed payment weeks expanded state
    var expandedCompletedWeeksCsv by rememberSaveable { mutableStateOf("") }
    val expandedCompletedWeekKeys = remember(expandedCompletedWeeksCsv) {
        expandedCompletedWeeksCsv.split(",").filter { it.isNotBlank() }.toSet()
    }
    fun toggleCompletedWeek(weekKey: String) {
        val next = if (expandedCompletedWeekKeys.contains(weekKey)) {
            expandedCompletedWeekKeys - weekKey
        } else {
            expandedCompletedWeekKeys + weekKey
        }
        expandedCompletedWeeksCsv = next.joinToString(",")
    }

    var showMonthlyChart by rememberSaveable { mutableStateOf(false) }
    var showSearchBar by rememberSaveable { mutableStateOf(false) }
    var showNonWorkingCalendarDialog by rememberSaveable { mutableStateOf(false) }

    val allContributions = remember(data.paymentPlans, data.completedPaymentPlans) {
        (data.paymentPlans + data.completedPaymentPlans)
            .flatMap { it.contributions }
            .distinctBy { it.id }
    }

    val trimmedSearch = searchQuery.trim()
    val filteredActivePlans = remember(data.paymentPlans, trimmedSearch) {
        val unpaidPlans = data.paymentPlans.filter { !it.isMarkedAsPaid }
        if (trimmedSearch.isEmpty()) {
            unpaidPlans
        } else {
            unpaidPlans.filter { planUi ->
                planUi.plan.name.contains(trimmedSearch, ignoreCase = true) ||
                    planUi.plan.displayLabel.contains(trimmedSearch, ignoreCase = true)
            }
        }
    }

    val filteredCompletedPlans = remember(data.completedPaymentPlans, trimmedSearch) {
        if (trimmedSearch.isEmpty()) {
            data.completedPaymentPlans
        } else {
            data.completedPaymentPlans.filter { planUi ->
                planUi.plan.name.contains(trimmedSearch, ignoreCase = true) ||
                    planUi.plan.displayLabel.contains(trimmedSearch, ignoreCase = true)
            }
        }
    }

    // 1. Always visible at top: Current week plans, any payment plans with an active funding cycle (hasStartedCycle),
    // and any payment plan that already has 100% of its contributions covered and is ready to be marked as paid.
    // Pinned cards (⭐) are always sorted to the very beginning of the row.
    val alwaysVisiblePlans = remember(filteredActivePlans, data.currentYear, data.currentWeek, pinnedPlanIds) {
        filteredActivePlans.filter { planUi ->
            val isCurrentDueWeek = planUi.dueYear == data.currentYear && planUi.dueWeekOfYear == data.currentWeek
            val (startYear, startWeek) = LedgerTransaction.computeYearAndWeek(
                if (planUi.plan.startDateMillis > 0L) planUi.plan.startDateMillis else planUi.plan.dueDateMillis
            )
            val isCurrentStartWeek = startYear == data.currentYear && startWeek == data.currentWeek
            val isPastOrCurrentDueWeek = planUi.dueYear < data.currentYear ||
                (planUi.dueYear == data.currentYear && planUi.dueWeekOfYear <= data.currentWeek)
            val isReadyToMarkPaid = (planUi.isCompleted ||
                planUi.remainingAmount <= 0.009 ||
                (planUi.plan.totalAmount > 0.0 && planUi.paidAmount >= planUi.plan.totalAmount - 0.009)) &&
                !planUi.isMarkedAsPaid
            planUi.hasStartedCycle || isCurrentDueWeek || isCurrentStartWeek || isPastOrCurrentDueWeek || isReadyToMarkPaid
        }.sortedWith(
            compareBy<PaymentPlanUiModel> { planUi ->
                val isReadyToMarkPaid = (planUi.isCompleted ||
                    planUi.remainingAmount <= 0.009 ||
                    (planUi.plan.totalAmount > 0.0 && planUi.paidAmount >= planUi.plan.totalAmount - 0.009)) &&
                    !planUi.isMarkedAsPaid
                val todayStartMillis = PaymentPlan.startOfDayMillis(System.currentTimeMillis())
                val dueStartMillis = PaymentPlan.startOfDayMillis(planUi.plan.dueDateMillis)
                val isDueTodayOrOverdue = !planUi.plan.isFlexibleMinimumPlan &&
                    dueStartMillis <= todayStartMillis &&
                    !isReadyToMarkPaid &&
                    !planUi.isMarkedAsPaid
                val minTarget = planUi.plan.minimumContributionAmount
                val isFlexiblePeriodFulfilled = planUi.plan.isFlexibleMinimumPlan &&
                    planUi.flexiblePaymentFrequency != FlexiblePaymentFrequency.NONE &&
                    !isReadyToMarkPaid &&
                    if (minTarget > 0.009) {
                        planUi.currentPeriodContributedAmount >= minTarget - 0.009
                    } else {
                        planUi.hasContributedInCurrentPeriod
                    }
                val isTodayContributionFulfilled = !planUi.plan.isFlexibleMinimumPlan &&
                    !isDueTodayOrOverdue &&
                    planUi.hasContributedToday &&
                    !isReadyToMarkPaid
                if (isFlexiblePeriodFulfilled || isTodayContributionFulfilled) 1 else 0
            }
                .thenBy { planUi ->
                    val pinIndex = pinnedPlanIds.indexOf(planUi.plan.id)
                    if (pinIndex >= 0) pinIndex else Int.MAX_VALUE
                }
                .thenByDescending { planUi ->
                    (planUi.isCompleted ||
                        planUi.remainingAmount <= 0.009 ||
                        (planUi.plan.totalAmount > 0.0 && planUi.paidAmount >= planUi.plan.totalAmount - 0.009)) &&
                        !planUi.isMarkedAsPaid
                }
                .thenBy { PaymentPlan.normalizeCalendarDateMillis(it.plan.dueDateMillis) }
                .thenBy { it.plan.installmentNumber }
        )
    }

    val readyToPayPlans = remember(alwaysVisiblePlans) {
        alwaysVisiblePlans.filter { planUi ->
            (planUi.isCompleted ||
                planUi.remainingAmount <= 0.009 ||
                (planUi.plan.totalAmount > 0.0 && planUi.paidAmount >= planUi.plan.totalAmount - 0.009)) &&
                !planUi.isMarkedAsPaid
        }
    }

    val inProgressAlwaysVisiblePlans = remember(alwaysVisiblePlans, readyToPayPlans) {
        if (readyToPayPlans.size <= 1) {
            alwaysVisiblePlans
        } else {
            val readyIds = readyToPayPlans.map { it.plan.id }.toSet()
            alwaysVisiblePlans.filterNot { it.plan.id in readyIds }
        }
    }

    val readyToPayTotalAmount = remember(readyToPayPlans) {
        readyToPayPlans.sumOf { planUi ->
            val hasPartialAlreadyPaid = planUi.pagadoAmount > 0.009
            when {
                hasPartialAlreadyPaid && planUi.enCajaAmount > 0.009 -> planUi.enCajaAmount
                hasPartialAlreadyPaid -> (planUi.plan.totalAmount - planUi.pagadoAmount).takeIf { it > 0.009 } ?: planUi.plan.totalAmount
                else -> planUi.plan.totalAmount
            }
        }
    }

    LaunchedEffect(readyToPayPlans.size <= 1) {
        if (readyToPayPlans.size <= 1 && showReadyToPayDropdown) {
            showReadyToPayDropdown = false
        }
    }

    // 2. Below these: Collapsed weeks that contain scheduled payments (starting from their respective start/scheduled weeks)
    val scheduledFutureWeekGroups = remember(filteredActivePlans, alwaysVisiblePlans, data.currentYear, data.currentWeek, pinnedPlanIds) {
        val visibleIds = alwaysVisiblePlans.map { it.plan.id }.toSet()
        val remainingScheduled = filteredActivePlans.filterNot { visibleIds.contains(it.plan.id) }
        remainingScheduled
            .groupBy { planUi ->
                val refMillis = if (planUi.plan.startDateMillis > 0L) {
                    planUi.plan.startDateMillis
                } else {
                    planUi.plan.dueDateMillis
                }
                val (sYear, sWeek) = LedgerTransaction.computeYearAndWeek(refMillis)
                // If start week is in the past/current, group by its due week
                if (sYear < data.currentYear || (sYear == data.currentYear && sWeek <= data.currentWeek)) {
                    Pair(planUi.dueYear, planUi.dueWeekOfYear)
                } else {
                    Pair(sYear, sWeek)
                }
            }
            .entries
            .sortedWith(compareBy<Map.Entry<Pair<Long, Long>, List<PaymentPlanUiModel>>> { it.key.first }.thenBy { it.key.second })
            .map { entry ->
                val yearWeek = entry.key
                val plansInWeek = entry.value
                val sortedPlans = plansInWeek.sortedWith(
                    compareBy<PaymentPlanUiModel> { planUi ->
                        val pinIndex = pinnedPlanIds.indexOf(planUi.plan.id)
                        if (pinIndex >= 0) pinIndex else Int.MAX_VALUE
                    }
                        .thenBy { PaymentPlan.normalizeCalendarDateMillis(it.plan.dueDateMillis) }
                        .thenBy { it.plan.installmentNumber }
                )
                PaymentPlanWeekGroup(
                    year = yearWeek.first,
                    weekOfYear = yearWeek.second,
                    earliestDueDateMillis = sortedPlans.minOfOrNull { it.plan.dueDateMillis } ?: 0L,
                    plans = sortedPlans,
                    totalTodaySuggested = sortedPlans.sumOf { it.todayPromptAmount },
                    totalRemainingInWeek = sortedPlans.sumOf { it.remainingAmount },
                    isCurrentWeek = false
                )
            }
    }

    // Group scheduled weeks first by Year, then by Week of Year
    val scheduledYearGroups = remember(scheduledFutureWeekGroups) {
        groupScheduledWeeksByYear(scheduledFutureWeekGroups)
    }

    // 3. Completed payments grouped by week of the year (using payment due date)
    val completedWeekGroups = remember(filteredCompletedPlans, data.currentYear, data.currentWeek, pinnedPlanIds) {
        filteredCompletedPlans
            .groupBy { planUi ->
                val paidMillis = if (planUi.plan.dueDateMillis > 0L) planUi.plan.dueDateMillis else planUi.plan.paidAtMillis
                LedgerTransaction.computeYearAndWeek(paidMillis)
            }
            .entries
            .sortedWith(compareByDescending<Map.Entry<Pair<Long, Long>, List<PaymentPlanUiModel>>> { it.key.first }.thenByDescending { it.key.second })
            .map { entry ->
                val yearWeek = entry.key
                val plansInWeek = entry.value
                PaymentPlanWeekGroup(
                    year = yearWeek.first,
                    weekOfYear = yearWeek.second,
                    earliestDueDateMillis = plansInWeek.minOfOrNull { it.plan.dueDateMillis } ?: 0L,
                    plans = plansInWeek.sortedWith(
                        compareBy<PaymentPlanUiModel> { planUi ->
                            val pinIndex = pinnedPlanIds.indexOf(planUi.plan.id)
                            if (pinIndex >= 0) pinIndex else Int.MAX_VALUE
                        }.thenByDescending {
                            if (it.plan.dueDateMillis > 0L) it.plan.dueDateMillis else it.plan.paidAtMillis
                        }
                    ),
                    totalTodaySuggested = 0.0,
                    totalRemainingInWeek = plansInWeek.sumOf { maxOf(it.paidAmount, it.plan.totalAmount) },
                    isCurrentWeek = yearWeek.first == data.currentYear && yearWeek.second == data.currentWeek
                )
            }
    }

    val flatSearchActivePlans = remember(trimmedSearch, filteredActivePlans, pinnedPlanIds) {
        if (trimmedSearch.isEmpty()) {
            emptyList()
        } else {
            filteredActivePlans.sortedWith(
                compareBy<PaymentPlanUiModel> { planUi ->
                    val pinIndex = pinnedPlanIds.indexOf(planUi.plan.id)
                    if (pinIndex >= 0) pinIndex else Int.MAX_VALUE
                }
                    .thenByDescending { planUi ->
                        (planUi.isCompleted ||
                            planUi.remainingAmount <= 0.009 ||
                            (planUi.plan.totalAmount > 0.0 && planUi.paidAmount >= planUi.plan.totalAmount - 0.009)) &&
                            !planUi.isMarkedAsPaid
                    }
                    .thenBy { PaymentPlan.normalizeCalendarDateMillis(it.plan.dueDateMillis) }
                    .thenBy { it.plan.installmentNumber }
            )
        }
    }

    val flatSearchCompletedPlans = remember(trimmedSearch, filteredCompletedPlans, pinnedPlanIds) {
        if (trimmedSearch.isEmpty()) {
            emptyList()
        } else {
            filteredCompletedPlans.sortedWith(
                compareBy<PaymentPlanUiModel> { planUi ->
                    val pinIndex = pinnedPlanIds.indexOf(planUi.plan.id)
                    if (pinIndex >= 0) pinIndex else Int.MAX_VALUE
                }.thenByDescending {
                    if (it.plan.dueDateMillis > 0L) it.plan.dueDateMillis else it.plan.paidAtMillis
                }
            )
        }
    }

    val todayStartMillis = remember { PaymentPlan.startOfDayMillis(System.currentTimeMillis()) }

    val todayContributions = remember(data.paymentPlans, data.completedPaymentPlans, todayStartMillis) {
        val entries = mutableListOf<TodayContributionEntry>()
        val allPlans = (data.paymentPlans + data.completedPaymentPlans).distinctBy { it.plan.id }
        allPlans.forEach { planUi ->
            val todayPlanContribs = planUi.contributions.filter {
                it.amount > 0.0 && PaymentPlan.isSameCalendarDay(it.dateMillis, todayStartMillis)
            }
            if (todayPlanContribs.isNotEmpty()) {
                todayPlanContribs.forEach { contrib ->
                    entries.add(TodayContributionEntry(planUi = planUi, contribution = contrib))
                }
            } else if (
                planUi.isMarkedAsPaid &&
                planUi.plan.paidAtMillis > 0L &&
                PaymentPlan.isSameCalendarDay(planUi.plan.paidAtMillis, todayStartMillis)
            ) {
                entries.add(
                    TodayContributionEntry(
                        planUi = planUi,
                        contribution = PaymentContribution(
                            id = "paid_today_${planUi.plan.id}",
                            userId = planUi.plan.userId,
                            planId = planUi.plan.id,
                            amount = maxOf(planUi.paidAmount, planUi.plan.totalAmount),
                            dateMillis = planUi.plan.paidAtMillis,
                            note = "[PAGADO] Liquidado hoy",
                            accountId = planUi.plan.paidFromAccountId,
                            accountName = planUi.plan.paidFromAccountName
                        )
                    )
                )
            }
        }
        entries.sortedByDescending {
            maxOf(it.contribution.createdAt?.toDate()?.time ?: 0L, it.contribution.dateMillis)
        }
    }

    val todayAlreadyContributedTotal = remember(data.paymentPlans, data.todayTotalContributed, todayContributions) {
        val sumFromEntries = todayContributions.sumOf { it.contribution.amount }
        when {
            data.todayTotalContributed > 0.0 -> maxOf(data.todayTotalContributed, sumFromEntries)
            sumFromEntries > 0.0 -> sumFromEntries
            else -> data.paymentPlans.sumOf { it.todayContributedAmount }
        }
    }

    val scopedTodaySuggestedTotal = remember(
        data.paymentPlans,
        data.todayTotalSuggestedContribution,
        dailyReserveScope,
        todayStartMillis
    ) {
        when (dailyReserveScope) {
            DailyReserveScope.VISIBLE_TWO_WEEKS -> data.todayTotalSuggestedContribution
            DailyReserveScope.CURRENT_WEEK_ONLY -> {
                val (nowYear, nowWeek) = LedgerTransaction.computeYearAndWeek(todayStartMillis)
                data.paymentPlans
                    .filter { planUi ->
                        !planUi.isMarkedAsPaid &&
                            !planUi.isCompleted &&
                            planUi.hasStartedCycle &&
                            (planUi.dueYear < nowYear ||
                                (planUi.dueYear == nowYear && planUi.dueWeekOfYear <= nowWeek))
                    }
                    .sumOf { it.todayPromptAmount }
            }
        }
    }

    val paymentsDueToday = remember(data.paymentPlans, todayStartMillis) {
        data.paymentPlans
            .asSequence()
            .filter { planUi ->
                !planUi.isMarkedAsPaid &&
                    !planUi.isCompleted &&
                    !planUi.plan.isFlexibleMinimumPlan &&
                    planUi.plan.dueDateMillis > 0L &&
                    PaymentPlan.isSameCalendarDay(planUi.plan.dueDateMillis, todayStartMillis) &&
                    planUi.remainingAmount > 0.009
            }
            .map { planUi ->
                val amountToDeliver = planUi.remainingAmount.coerceAtLeast(0.0)
                DueTodayPaymentEntry(
                    planUi = planUi,
                    amountToDeliver = amountToDeliver
                )
            }
            .filter { it.amountToDeliver > 0.009 }
            .sortedByDescending { it.amountToDeliver }
            .toList()
    }

    val payTodayTotal = remember(paymentsDueToday) {
        paymentsDueToday.sumOf { it.amountToDeliver }
    }

    val isSearchActive = showSearchBar || searchQuery.isNotEmpty()

    val selectedActivePlans = remember(data.paymentPlans, selectedPlanIds) {
        data.paymentPlans.filter {
            it.plan.id in selectedPlanIds && it.remainingAmount > 0.009 && !it.isMarkedAsPaid
        }
    }
    val suggestedOptionTotalSum = remember(selectedActivePlans, data.nonWorkingDateKeys) {
        selectedActivePlans.sumOf { planUi ->
            computeCardPendingContributionAmount(
                planUi = planUi,
                useFullRemaining = false,
                nonWorkingDateKeys = data.nonWorkingDateKeys
            )
        }
    }
    val fullAccountOptionTotalSum = remember(selectedActivePlans, data.nonWorkingDateKeys) {
        selectedActivePlans.sumOf { planUi ->
            computeCardPendingContributionAmount(
                planUi = planUi,
                useFullRemaining = true,
                nonWorkingDateKeys = data.nonWorkingDateKeys
            )
        }
    }
    val selectedPlansWithAmounts = remember(
        selectedActivePlans,
        sumFullRemainingMode,
        fullRemainingCardIds,
        data.nonWorkingDateKeys
    ) {
        selectedActivePlans
            .map { planUi ->
                val useFull = sumFullRemainingMode || planUi.plan.id in fullRemainingCardIds
                val amount = computeCardPendingContributionAmount(
                    planUi = planUi,
                    useFullRemaining = useFull,
                    nonWorkingDateKeys = data.nonWorkingDateKeys
                )
                planUi to amount
            }
            .filter { it.second > 0.009 }
    }
    val multiSelectFolderDestinations = remember(
        selectedPlansWithAmounts,
        allKnownPlansForFolders,
        customReadyGroups
    ) {
        buildMultiSelectFolderDestinations(
            selectedPlansWithAmounts = selectedPlansWithAmounts,
            allPlans = allKnownPlansForFolders,
            customGroupLabels = customReadyGroups
        )
    }

    val activePlanDueDateKeys = remember(data.paymentPlans) {
        data.paymentPlans
            .asSequence()
            .filter { !it.isMarkedAsPaid && !it.isCompleted && it.plan.dueDateMillis > 0L }
            .map { PaymentPlan.dateKeyForMillis(it.plan.dueDateMillis) }
            .toSet()
    }

    if (showNonWorkingCalendarDialog) {
        PaymentNonWorkingCalendarDialog(
            nonWorkingDateKeys = data.nonWorkingDateKeys,
            todaySuggestedTotal = scopedTodaySuggestedTotal,
            dueDateKeys = activePlanDueDateKeys,
            onToggleDateKey = onToggleNonWorkingDateKey,
            onClearDateKeys = onClearNonWorkingDateKeys,
            onDismiss = { showNonWorkingCalendarDialog = false }
        )
    }

    val isMultiSelectBarVisible = selectedPlansWithAmounts.isNotEmpty()

    val overdueSummary = remember(data.paymentPlans, todayStartMillis) {
        val overdueList = data.paymentPlans.filter { planUi ->
            val hasFull = planUi.isCompleted ||
                planUi.remainingAmount <= 0.009 ||
                (planUi.plan.totalAmount > 0.0 && planUi.paidAmount >= planUi.plan.totalAmount - 0.009)
            !planUi.plan.isFlexibleMinimumPlan &&
                !hasFull &&
                !planUi.isMarkedAsPaid &&
                PaymentPlan.startOfDayMillis(planUi.plan.dueDateMillis) < todayStartMillis
        }
        val readyCount = data.paymentPlans.count { planUi ->
            !planUi.isMarkedAsPaid && (planUi.isCompleted || planUi.remainingAmount <= 0.009)
        }
        val activeUnpaidCount = data.paymentPlans.count { !it.isMarkedAsPaid }
        Triple(overdueList.size, overdueList.sumOf { it.remainingAmount }, readyCount to activeUnpaidCount)
    }
    val overdueCount = overdueSummary.first
    val overdueTotalAmount = overdueSummary.second
    val readyToPayCount = overdueSummary.third.first
    val activeUnpaidTotalCount = overdueSummary.third.second

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .then(
                    if (nestedScrollConnection != null) {
                        Modifier.nestedScroll(nestedScrollConnection)
                    } else {
                        Modifier
                    }
                )
                .testTag("payment_plan_screen_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = if (isMultiSelectBarVisible) 184.dp else 104.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "payment_plan_daily_summary") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AnimatedVisibility(
                        visible = !isSearchActive && !isMultiSelectBarVisible,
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
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            DailyPaymentPlanSummaryCard(
                                todaySuggestedTotal = scopedTodaySuggestedTotal,
                                dailyReserveScope = dailyReserveScope,
                                todayAlreadyContributedTotal = todayAlreadyContributedTotal,
                                todayContributions = todayContributions,
                                payTodayTotal = payTodayTotal,
                                paymentsDueToday = paymentsDueToday,
                                activePlansCount = activeUnpaidTotalCount,
                                nonWorkingDateKeys = data.nonWorkingDateKeys,
                                onSelectPlan = onSelectPlan
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = isSearchActive,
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
                            label = { Text("Buscar plan") },
                            placeholder = { Text("Buscar plan") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Buscar plan",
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
                                    modifier = Modifier.testTag("clear_plan_search_button")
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
                                .testTag("payment_plan_search_input")
                        )
                    }
                }
            }

            if (data.paymentPlans.isEmpty() && data.completedPaymentPlans.isEmpty()) {
                item(key = "empty_payment_plans") {
                    EmptyLedgerState(
                        title = "Aún no hay planes de pago",
                        subtitle = "Crea un plan para calcular el monto diario a apartar.",
                        actionLabel = "Crear Plan de Pago",
                        onActionClick = onOpenCreatePlan
                    )
                }
            } else {
                // Header + Search Magnifying Glass Button + Toggleable Monthly Contributions Chart
                item(key = "active_accounts_section_title") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            val totalSearchCount = flatSearchActivePlans.size + flatSearchCompletedPlans.size
                            Text(
                                text = if (trimmedSearch.isNotEmpty()) {
                                    "RESULTADOS ($totalSearchCount)"
                                } else {
                                    "SEMANA ACTUAL (${alwaysVisiblePlans.size})"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp,
                                color = if (isDarkThemeActive) Color(0xFF94A3B8) else Color(0xFF64748B)
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val isSearchVisible = showSearchBar || searchQuery.isNotEmpty()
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
                                    .testTag("toggle_plan_search_button"),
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
                                    contentDescription = if (isSearchVisible) "Ocultar búsqueda" else "Buscar plan",
                                    modifier = Modifier.size(19.dp)
                                )
                            }

                            FilledTonalIconButton(
                                onClick = { showMonthlyChart = !showMonthlyChart },
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("toggle_monthly_chart_button"),
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = if (showMonthlyChart) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        if (isDarkThemeActive) Color(0xFF1E293B) else Color(0xFFE2E8F0)
                                    },
                                    contentColor = if (showMonthlyChart) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ShowChart,
                                    contentDescription = if (showMonthlyChart) "Ocultar gráfica" else "Mostrar gráfica",
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            val todayKeyToolbar = remember(todayStartMillis) {
                                PaymentPlan.dateKeyForMillis(todayStartMillis)
                            }
                            val hasUpcomingNonWorkingDays = remember(data.nonWorkingDateKeys, todayKeyToolbar) {
                                data.nonWorkingDateKeys.any { it >= todayKeyToolbar }
                            }
                            FilledTonalIconButton(
                                onClick = { showNonWorkingCalendarDialog = true },
                                modifier = Modifier.testTag("open_non_working_calendar_button"),
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = if (hasUpcomingNonWorkingDays) {
                                        Color(0xFFF59E0B).copy(alpha = if (isDarkThemeActive) 0.28f else 0.22f)
                                    } else {
                                        if (isDarkThemeActive) Color(0xFF1E293B) else Color(0xFFE2E8F0)
                                    },
                                    contentColor = if (hasUpcomingNonWorkingDays) {
                                        if (isDarkThemeActive) Color(0xFFFBBF24) else Color(0xFF92400E)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarMonth,
                                    contentDescription = "Calendario de días inhábiles",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                if (filteredActivePlans.isEmpty() && filteredCompletedPlans.isEmpty() && trimmedSearch.isNotEmpty()) {
                    item(key = "empty_search_payment_plans") {
                        EmptyLedgerState(
                            title = "Sin resultados para \"$trimmedSearch\"",
                            subtitle = "No se encontró ningún plan con ese nombre.",
                            actionLabel = "Ver todos los planes",
                            onActionClick = { searchQuery = "" }
                        )
                    }
                }

                if (showMonthlyChart) {
                    item(key = "payment_plan_monthly_chart") {
                        MonthlyContributionsLineChart(
                            contributions = allContributions,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                if (trimmedSearch.isNotEmpty()) {
                    if (flatSearchActivePlans.isNotEmpty()) {
                        items(
                            items = flatSearchActivePlans,
                            key = { "search_active_${it.plan.id}" }
                        ) { planUi ->
                            val isCardSelected = planUi.plan.id in selectedPlanIds
                            val isSelectionMode = selectedPlanIds.isNotEmpty()
                            val useFullTotalForCard = isCardUsingFullAccountTotal(planUi.plan.id)
                            val cardSuggestedAmount = remember(planUi, data.nonWorkingDateKeys) {
                                computeCardPendingContributionAmount(
                                    planUi = planUi,
                                    useFullRemaining = false,
                                    nonWorkingDateKeys = data.nonWorkingDateKeys
                                )
                            }
                            val cardFullTotalAmount = remember(planUi, data.nonWorkingDateKeys) {
                                computeCardPendingContributionAmount(
                                    planUi = planUi,
                                    useFullRemaining = true,
                                    nonWorkingDateKeys = data.nonWorkingDateKeys
                                )
                            }
                            val cardBatchContribution = if (useFullTotalForCard) cardFullTotalAmount else cardSuggestedAmount
                            PaymentPlanAccountCard(
                                planUi = planUi,
                                isPinned = planUi.plan.id in pinnedPlanIds,
                                onTogglePin = { togglePinPlan(planUi.plan.id) },
                                isSelectionMode = isSelectionMode,
                                isSelectedForBatch = isCardSelected,
                                selectedContributionAmount = cardBatchContribution,
                                suggestedOptionAmount = cardSuggestedAmount,
                                fullAccountOptionAmount = cardFullTotalAmount,
                                isFullAccountOptionSelected = useFullTotalForCard,
                                onSelectContributionOption = { useFull ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    setCardContributionOption(planUi.plan.id, useFull)
                                },
                                onClick = {
                                    if (isSelectionMode) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        toggleSelectPlanForBatch(planUi)
                                    } else {
                                        onSelectPlan(planUi)
                                    }
                                },
                                onLongClick = {
                                    if (planUi.remainingAmount > 0.009) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        toggleSelectPlanForBatch(planUi)
                                    }
                                },
                                onQuickApply = { onQuickApplySuggestedContribution(planUi) },
                                onDeliverEnCajaPayments = { onDeliverEnCajaPayments(planUi) },
                                onMarkAsPaid = { onMarkPlanAsPaid(planUi) },
                                resolvedFolderInfo = remember(planUi.plan, allKnownPlansForFolders, customReadyGroups) {
                                    resolveEffectiveContributionFolder(
                                        plan = planUi.plan,
                                        allPlans = allKnownPlansForFolders,
                                        customGroupLabels = customReadyGroups
                                    )
                                },
                                showTrafficLightChart = showTrafficLightChart,
                                modifier = Modifier.animateItem(
                                    placementSpec = spring(
                                        dampingRatio = Spring.DampingRatioLowBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            )
                        }
                    }
                } else {
                // Collapsible dropdown when more than one payment is ready to pay
                if (readyToPayPlans.size > 1) {
                    val readyDueTodayOrPastCount = readyToPayPlans.count { planUi ->
                        !planUi.plan.isFlexibleMinimumPlan &&
                            planUi.plan.dueDateMillis > 0L &&
                            PaymentPlan.startOfDayMillis(planUi.plan.dueDateMillis) <= todayStartMillis
                    }
                    item(key = "ready_to_pay_dropdown_header") {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 56.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { showReadyToPayDropdown = !showReadyToPayDropdown }
                                .testTag("ready_to_pay_dropdown_header"),
                            shape = RoundedCornerShape(18.dp),
                            color = if (isDarkThemeActive) {
                                Color(0xFF0E241C)
                            } else {
                                Color(0xFFECFDF5)
                            },
                            border = BorderStroke(
                                width = if (showReadyToPayDropdown) 1.5.dp else 1.dp,
                                color = TrafficGreen.copy(alpha = if (showReadyToPayDropdown) 0.72f else 0.45f)
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(11.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = TrafficGreen.copy(alpha = if (isDarkThemeActive) 0.22f else 0.14f),
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = TrafficGreen,
                                                modifier = Modifier.size(21.dp)
                                            )
                                        }
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "Listos para pagar",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Surface(
                                                shape = CircleShape,
                                                color = TrafficGreen
                                            ) {
                                                Text(
                                                    text = "${readyToPayPlans.size}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = when {
                                                showReadyToPayDropdown -> "Toca para ocultar"
                                                readyDueTodayOrPastCount == 1 -> "1 vence hoy o antes • Toca para ver"
                                                readyDueTodayOrPastCount > 1 -> "$readyDueTodayOrPastCount vencen hoy o antes • Toca para ver"
                                                else -> "Toca para desplegar y marcar pagados"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "$${formatAmount(readyToPayTotalAmount)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = TrafficGreen
                                    )
                                    Icon(
                                        imageVector = if (showReadyToPayDropdown) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = if (showReadyToPayDropdown) {
                                            "Ocultar pagos listos para pagar"
                                        } else {
                                            "Desplegar pagos listos para pagar"
                                        },
                                        tint = TrafficGreen,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (showReadyToPayDropdown) {
                        items(
                            items = readyToPayPlans,
                            key = { "ready_to_pay_${it.plan.id}" }
                        ) { planUi ->
                            val isCardSelected = planUi.plan.id in selectedPlanIds
                            val isSelectionMode = selectedPlanIds.isNotEmpty()
                            val useFullTotalForCard = isCardUsingFullAccountTotal(planUi.plan.id)
                            val cardSuggestedAmount = remember(planUi, data.nonWorkingDateKeys) {
                                computeCardPendingContributionAmount(
                                    planUi = planUi,
                                    useFullRemaining = false,
                                    nonWorkingDateKeys = data.nonWorkingDateKeys
                                )
                            }
                            val cardFullTotalAmount = remember(planUi, data.nonWorkingDateKeys) {
                                computeCardPendingContributionAmount(
                                    planUi = planUi,
                                    useFullRemaining = true,
                                    nonWorkingDateKeys = data.nonWorkingDateKeys
                                )
                            }
                            val cardBatchContribution = if (useFullTotalForCard) cardFullTotalAmount else cardSuggestedAmount
                            PaymentPlanAccountCard(
                                planUi = planUi,
                                isPinned = planUi.plan.id in pinnedPlanIds,
                                onTogglePin = { togglePinPlan(planUi.plan.id) },
                                isSelectionMode = isSelectionMode,
                                isSelectedForBatch = isCardSelected,
                                selectedContributionAmount = cardBatchContribution,
                                suggestedOptionAmount = cardSuggestedAmount,
                                fullAccountOptionAmount = cardFullTotalAmount,
                                isFullAccountOptionSelected = useFullTotalForCard,
                                onSelectContributionOption = { useFull ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    setCardContributionOption(planUi.plan.id, useFull)
                                },
                                onClick = {
                                    if (isSelectionMode) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        toggleSelectPlanForBatch(planUi)
                                    } else {
                                        onSelectPlan(planUi)
                                    }
                                },
                                onLongClick = {
                                    if (planUi.remainingAmount > 0.009) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        toggleSelectPlanForBatch(planUi)
                                    }
                                },
                                onQuickApply = { onQuickApplySuggestedContribution(planUi) },
                                onDeliverEnCajaPayments = { onDeliverEnCajaPayments(planUi) },
                                onMarkAsPaid = { onMarkPlanAsPaid(planUi) },
                                resolvedFolderInfo = remember(planUi.plan, allKnownPlansForFolders, customReadyGroups) {
                                    resolveEffectiveContributionFolder(
                                        plan = planUi.plan,
                                        allPlans = allKnownPlansForFolders,
                                        customGroupLabels = customReadyGroups
                                    )
                                },
                                showTrafficLightChart = showTrafficLightChart,
                                modifier = Modifier
                                    .padding(start = 6.dp)
                                    .animateItem(
                                        placementSpec = spring(
                                            dampingRatio = Spring.DampingRatioLowBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                            )
                        }
                    }
                }

                // Always visible: Current week & active funding cycle plans (plus single ready-to-pay plan when <= 1)
                if (inProgressAlwaysVisiblePlans.isNotEmpty()) {
                    items(
                        items = inProgressAlwaysVisiblePlans,
                        key = { "active_cycle_${it.plan.id}" }
                    ) { planUi ->
                        val isCardSelected = planUi.plan.id in selectedPlanIds
                        val isSelectionMode = selectedPlanIds.isNotEmpty()
                        val useFullTotalForCard = isCardUsingFullAccountTotal(planUi.plan.id)
                        val cardSuggestedAmount = remember(planUi, data.nonWorkingDateKeys) {
                            computeCardPendingContributionAmount(
                                planUi = planUi,
                                useFullRemaining = false,
                                nonWorkingDateKeys = data.nonWorkingDateKeys
                            )
                        }
                        val cardFullTotalAmount = remember(planUi, data.nonWorkingDateKeys) {
                            computeCardPendingContributionAmount(
                                planUi = planUi,
                                useFullRemaining = true,
                                nonWorkingDateKeys = data.nonWorkingDateKeys
                            )
                        }
                        val cardBatchContribution = if (useFullTotalForCard) cardFullTotalAmount else cardSuggestedAmount
                        PaymentPlanAccountCard(
                            planUi = planUi,
                            isPinned = planUi.plan.id in pinnedPlanIds,
                            onTogglePin = { togglePinPlan(planUi.plan.id) },
                            isSelectionMode = isSelectionMode,
                            isSelectedForBatch = isCardSelected,
                            selectedContributionAmount = cardBatchContribution,
                            suggestedOptionAmount = cardSuggestedAmount,
                            fullAccountOptionAmount = cardFullTotalAmount,
                            isFullAccountOptionSelected = useFullTotalForCard,
                            onSelectContributionOption = { useFull ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                setCardContributionOption(planUi.plan.id, useFull)
                            },
                            onClick = {
                                if (isSelectionMode) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    toggleSelectPlanForBatch(planUi)
                                } else {
                                    onSelectPlan(planUi)
                                }
                            },
                            onLongClick = {
                                if (planUi.remainingAmount > 0.009) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    toggleSelectPlanForBatch(planUi)
                                }
                            },
                            onQuickApply = { onQuickApplySuggestedContribution(planUi) },
                            onDeliverEnCajaPayments = { onDeliverEnCajaPayments(planUi) },
                            onMarkAsPaid = { onMarkPlanAsPaid(planUi) },
                            resolvedFolderInfo = remember(planUi.plan, allKnownPlansForFolders, customReadyGroups) {
                                resolveEffectiveContributionFolder(
                                    plan = planUi.plan,
                                    allPlans = allKnownPlansForFolders,
                                    customGroupLabels = customReadyGroups
                                )
                            },
                            showTrafficLightChart = showTrafficLightChart,
                            modifier = Modifier.animateItem(
                                placementSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                        )
                    }
                }

                // Global Collapsible Dropdown: "Pagos Programados" grouped first by Year and then by Week
                if (scheduledYearGroups.isNotEmpty()) {
                    val totalScheduledPlansCount = scheduledYearGroups.sumOf { it.totalPlansCount }
                    val totalScheduledWeeksCount = scheduledYearGroups.sumOf { it.weekGroups.size }
                    val totalScheduledRemaining = scheduledYearGroups.sumOf { it.totalRemainingInYear }
                    val isGlobalScheduledExpanded = showScheduledPaymentsSection || trimmedSearch.isNotEmpty()

                    item(key = "scheduled_payments_global_header") {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { showScheduledPaymentsSection = !showScheduledPaymentsSection }
                                .testTag("scheduled_payments_global_header"),
                            shape = RoundedCornerShape(18.dp),
                            color = if (isDarkThemeActive) {
                                Color(0xFF1E293B)
                            } else {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            },
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isGlobalScheduledExpanded) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.CalendarMonth,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "Pagos Programados ($totalScheduledPlansCount)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${scheduledYearGroups.size} año(s) • $totalScheduledWeeksCount semana(s) • Por cubrir: $${formatAmount(totalScheduledRemaining)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Icon(
                                    imageVector = if (isGlobalScheduledExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = if (isGlobalScheduledExpanded) "Ocultar pagos programados" else "Desplegar pagos programados",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    if (isGlobalScheduledExpanded) {
                        scheduledYearGroups.forEachIndexed { yearIdx, yearGroup ->
                            val yearKey = yearGroup.year.toString()
                            val defaultYearExpanded = scheduledYearGroups.size == 1 && yearIdx == 0
                            val isYearExpanded = trimmedSearch.isNotEmpty() ||
                                (if (expandedScheduledYearsCsv.isEmpty()) defaultYearExpanded else expandedScheduledYearKeys.contains(yearKey))

                            item(key = "scheduled_year_header_$yearKey") {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 6.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable {
                                            if (expandedScheduledYearsCsv.isEmpty() && defaultYearExpanded) {
                                                expandedScheduledYearsCsv = "NONE"
                                            } else {
                                                toggleScheduledYear(yearKey)
                                            }
                                        }
                                        .testTag("scheduled_year_header_$yearKey"),
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isDarkThemeActive) {
                                        Color(0xFF0F172A)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                    border = BorderStroke(
                                        width = 1.dp,
                                        color = if (isYearExpanded) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                                        }
                                    ),
                                    shadowElevation = 1.dp
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.primary
                                            ) {
                                                Text(
                                                    text = "Año ${yearGroup.year}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                            Column {
                                                Text(
                                                    text = "${yearGroup.weekGroups.size} semana${if (yearGroup.weekGroups.size == 1) "" else "s"} programada${if (yearGroup.weekGroups.size == 1) "" else "s"}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "${yearGroup.totalPlansCount} pago${if (yearGroup.totalPlansCount == 1) "" else "s"} en ${yearGroup.year}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = "$${formatAmount(yearGroup.totalRemainingInYear)}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Icon(
                                                imageVector = if (isYearExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                contentDescription = if (isYearExpanded) "Contraer año ${yearGroup.year}" else "Desplegar año ${yearGroup.year}",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }

                            if (isYearExpanded) {
                                yearGroup.weekGroups.forEach { weekGroup ->
                                    val weekKey = "${weekGroup.year}_${weekGroup.weekOfYear}"
                                    val isWeekExpanded = expandedScheduledWeekKeys.contains(weekKey) || trimmedSearch.isNotEmpty()

                                    item(key = "scheduled_week_header_$weekKey") {
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 14.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable { toggleScheduledWeek(weekKey) }
                                                .testTag("scheduled_week_header_$weekKey"),
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(
                                                alpha = if (isWeekExpanded) 0.88f else 0.55f
                                            ),
                                            border = BorderStroke(
                                                1.dp,
                                                if (isWeekExpanded) {
                                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                                } else {
                                                    MaterialTheme.colorScheme.outlineVariant
                                                }
                                            )
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    val showSchedYear = PaymentPlan.shouldDisplayYearForWeek(weekGroup.year, weekGroup.weekOfYear)
                                                    val paddedSchedWeek = PaymentPlan.formatWeekNumberPadded(weekGroup.weekOfYear)
                                                    Surface(
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = MaterialTheme.colorScheme.primaryContainer
                                                    ) {
                                                        Text(
                                                            text = "Semana $paddedSchedWeek",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                        )
                                                    }
                                                    Column {
                                                        Text(
                                                            text = if (showSchedYear) {
                                                                "Semana $paddedSchedWeek (${weekGroup.year})"
                                                            } else {
                                                                "Semana $paddedSchedWeek"
                                                            },
                                                            style = MaterialTheme.typography.titleSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                        val countText = if (weekGroup.plans.size == 1) {
                                                            "1 pago programado"
                                                        } else {
                                                            "${weekGroup.plans.size} pagos programados"
                                                        }
                                                        Text(
                                                            text = countText,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }

                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Text(
                                                        text = "$${formatAmount(weekGroup.totalRemainingInWeek)}",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                    Icon(
                                                        imageVector = if (isWeekExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                        contentDescription = if (isWeekExpanded) "Contraer semana" else "Desplegar semana",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (isWeekExpanded) {
                                        items(
                                            items = weekGroup.plans,
                                            key = { "sched_plan_${weekKey}_${it.plan.id}" }
                                        ) { planUi ->
                                            val isCardSelected = planUi.plan.id in selectedPlanIds
                                            val isSelectionMode = selectedPlanIds.isNotEmpty()
                                            val useFullTotalForCard = isCardUsingFullAccountTotal(planUi.plan.id)
                                            val cardSuggestedAmount = remember(planUi, data.nonWorkingDateKeys) {
                                                computeCardPendingContributionAmount(
                                                    planUi = planUi,
                                                    useFullRemaining = false,
                                                    nonWorkingDateKeys = data.nonWorkingDateKeys
                                                )
                                            }
                                            val cardFullTotalAmount = remember(planUi, data.nonWorkingDateKeys) {
                                                computeCardPendingContributionAmount(
                                                    planUi = planUi,
                                                    useFullRemaining = true,
                                                    nonWorkingDateKeys = data.nonWorkingDateKeys
                                                )
                                            }
                                            val cardBatchContribution = if (useFullTotalForCard) cardFullTotalAmount else cardSuggestedAmount
                                            PaymentPlanAccountCard(
                                                planUi = planUi,
                                                isPinned = planUi.plan.id in pinnedPlanIds,
                                                onTogglePin = { togglePinPlan(planUi.plan.id) },
                                                isSelectionMode = isSelectionMode,
                                                isSelectedForBatch = isCardSelected,
                                                selectedContributionAmount = cardBatchContribution,
                                                suggestedOptionAmount = cardSuggestedAmount,
                                                fullAccountOptionAmount = cardFullTotalAmount,
                                                isFullAccountOptionSelected = useFullTotalForCard,
                                                onSelectContributionOption = { useFull ->
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    setCardContributionOption(planUi.plan.id, useFull)
                                                },
                                                onClick = {
                                                    if (isSelectionMode) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        toggleSelectPlanForBatch(planUi)
                                                    } else {
                                                        onSelectPlan(planUi)
                                                    }
                                                },
                                                onLongClick = {
                                                    if (planUi.remainingAmount > 0.009) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        toggleSelectPlanForBatch(planUi)
                                                    }
                                                },
                                                onQuickApply = { onQuickApplySuggestedContribution(planUi) },
                                                onDeliverEnCajaPayments = { onDeliverEnCajaPayments(planUi) },
                                                onMarkAsPaid = { onMarkPlanAsPaid(planUi) },
                                                resolvedFolderInfo = remember(planUi.plan, allKnownPlansForFolders, customReadyGroups) {
                                                    resolveEffectiveContributionFolder(
                                                        plan = planUi.plan,
                                                        allPlans = allKnownPlansForFolders,
                                                        customGroupLabels = customReadyGroups
                                                    )
                                                },
                                                showTrafficLightChart = showTrafficLightChart,
                                                modifier = Modifier
                                                    .padding(start = 18.dp)
                                                    .animateItem(
                                                        placementSpec = spring(
                                                            dampingRatio = Spring.DampingRatioLowBouncy,
                                                            stiffness = Spring.StiffnessMediumLow
                                                        )
                                                    )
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

            // Completed Payments ("Pagos Completados") section — collapsed by default and grouped by week of the year
            if (filteredCompletedPlans.isNotEmpty()) {
                item(key = "completed_payments_section_header") {
                    val completedTotal = filteredCompletedPlans.sumOf { maxOf(it.paidAmount, it.plan.totalAmount) }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { showCompletedPaymentsSection = !showCompletedPaymentsSection }
                            .testTag("completed_payments_section_header"),
                        shape = RoundedCornerShape(16.dp),
                        color = TrafficGreenBg,
                        border = BorderStroke(1.dp, TrafficGreen.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = TrafficGreen,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "Pagos Completados (${filteredCompletedPlans.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = TrafficGreen
                                    )
                                Text(
                                    text = "$${formatAmount(completedTotal)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TrafficGreen.copy(alpha = 0.85f)
                                )
                            }
                            }
                            Icon(
                                imageVector = if (showCompletedPaymentsSection) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (showCompletedPaymentsSection) "Ocultar pagos completados" else "Ver pagos completados",
                                tint = TrafficGreen
                            )
                        }
                    }
                }

                val isCompletedSearchMode = trimmedSearch.isNotEmpty()
                val isCompletedSectionExpanded = if (isCompletedSearchMode) {
                    showCompletedPaymentsSection || flatSearchActivePlans.isEmpty()
                } else {
                    showCompletedPaymentsSection
                }

                if (isCompletedSearchMode && isCompletedSectionExpanded) {
                    items(
                        items = flatSearchCompletedPlans,
                        key = { "search_completed_${it.plan.id}" }
                    ) { completedPlanUi ->
                        CompletedPaymentPlanCard(
                            planUi = completedPlanUi,
                            isPinned = completedPlanUi.plan.id in pinnedPlanIds,
                            onTogglePin = { togglePinPlan(completedPlanUi.plan.id) },
                            onClick = { onSelectPlan(completedPlanUi) },
                            modifier = Modifier.animateItem(
                                placementSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                        )
                    }
                } else if (!isCompletedSearchMode && showCompletedPaymentsSection) {
                    completedWeekGroups.forEachIndexed { index, completedWeek ->
                        val compWeekKey = "${completedWeek.year}_${completedWeek.weekOfYear}"
                        val defaultCompExpanded = index == 0 || trimmedSearch.isNotEmpty()
                        val isCompWeekExpanded = if (expandedCompletedWeeksCsv.isEmpty()) {
                            defaultCompExpanded
                        } else {
                            expandedCompletedWeekKeys.contains(compWeekKey)
                        }

                        item(key = "completed_week_header_$compWeekKey") {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        if (expandedCompletedWeeksCsv.isEmpty() && defaultCompExpanded) {
                                            // First toggle when default-expanded: collapse it by setting non-matching marker
                                            expandedCompletedWeeksCsv = "NONE"
                                        } else {
                                            toggleCompletedWeek(compWeekKey)
                                        }
                                    }
                                    .testTag("completed_week_header_$compWeekKey"),
                                shape = RoundedCornerShape(12.dp),
                                color = TrafficGreenBg.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, TrafficGreen.copy(alpha = 0.35f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        val showCompYear = PaymentPlan.shouldDisplayYearForWeek(completedWeek.year, completedWeek.weekOfYear)
                                        val paddedCompWeek = PaymentPlan.formatWeekNumberPadded(completedWeek.weekOfYear)
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = TrafficGreen.copy(alpha = 0.2f)
                                        ) {
                                            Text(
                                                text = "Semana $paddedCompWeek",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = TrafficGreen,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        Text(
                                            text = buildString {
                                                if (showCompYear) append("Año ${completedWeek.year} • ")
                                                append("${completedWeek.plans.size} pagado${if (completedWeek.plans.size == 1) "" else "s"}")
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "$${formatAmount(completedWeek.totalRemainingInWeek)}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = TrafficGreen
                                        )
                                        Icon(
                                            imageVector = if (isCompWeekExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = if (isCompWeekExpanded) "Contraer semana completada" else "Desplegar semana completada",
                                            tint = TrafficGreen,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (isCompWeekExpanded) {
                            items(
                                items = completedWeek.plans,
                                key = { "completed_${it.plan.id}" }
                            ) { completedPlanUi ->
                                CompletedPaymentPlanCard(
                                    planUi = completedPlanUi,
                                    isPinned = completedPlanUi.plan.id in pinnedPlanIds,
                                    onTogglePin = { togglePinPlan(completedPlanUi.plan.id) },
                                    onClick = { onSelectPlan(completedPlanUi) },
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
                }
            }
        }

        // Floating Multi-Selection Bar: shows 2 contribution options (Suggested Daily vs Account Total) + "Aportar todo" button
        LaunchedEffect(isMultiSelectBarVisible) {
            onMultiSelectionActiveChange(isMultiSelectBarVisible)
        }
        DisposableEffect(Unit) {
            onDispose {
                onMultiSelectionActiveChange(false)
            }
        }

        LaunchedEffect(selectedPlanIds, data.paymentPlans) {
            if (selectedPlanIds.isNotEmpty()) {
                val activeSelectableIds = data.paymentPlans
                    .filter { it.remainingAmount > 0.009 && !it.isMarkedAsPaid }
                    .map { it.plan.id }
                    .toSet()
                val pruned = selectedPlanIds.intersect(activeSelectableIds)
                if (pruned.size != selectedPlanIds.size) {
                    selectedPlanIdsCsv = pruned.joinToString(",")
                }
            }
        }

        AnimatedVisibility(
            visible = isMultiSelectBarVisible,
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
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            val isAllFullSelected = sumFullRemainingMode ||
                (selectedActivePlans.isNotEmpty() && selectedActivePlans.all { it.plan.id in fullRemainingCardIds })
            MultiSelectContributionFloatingBar(
                selectedCount = selectedPlansWithAmounts.size,
                totalContributionSum = selectedPlansWithAmounts.sumOf { it.second },
                suggestedDailySum = suggestedOptionTotalSum,
                fullAccountTotalSum = fullAccountOptionTotalSum,
                sumFullRemainingMode = isAllFullSelected,
                folderDestinations = multiSelectFolderDestinations,
                onSelectMode = { useFullAccountTotal ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    sumFullRemainingMode = useFullAccountTotal
                    fullRemainingCardIdsCsv = if (useFullAccountTotal) {
                        selectedPlanIds.joinToString(",")
                    } else {
                        ""
                    }
                },
                onClearSelection = { clearBatchSelection() },
                onApplyAll = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (onBatchApplyContributions != null) {
                        onBatchApplyContributions(selectedPlansWithAmounts)
                    } else {
                        selectedPlansWithAmounts.forEach { (planUi, _) ->
                            onQuickApplySuggestedContribution(planUi)
                        }
                    }
                    clearBatchSelection()
                }
            )
        }
    }
}

@Composable
private fun MultiSelectContributionFloatingBar(
    selectedCount: Int,
    totalContributionSum: Double,
    suggestedDailySum: Double,
    fullAccountTotalSum: Double,
    sumFullRemainingMode: Boolean,
    folderDestinations: List<ContributionFolderDestination> = emptyList(),
    onSelectMode: (Boolean) -> Unit,
    onClearSelection: () -> Unit,
    onApplyAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isDarkThemeActive
    val barBg = if (isDark) Color(0xFF0F172A) else Color(0xFF1E293B)
    val accentEmerald = Color(0xFF10B981)
    val accentEmeraldLight = Color(0xFF34D399)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("multi_select_floating_bar"),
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = onClearSelection,
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.12f),
                        modifier = Modifier
                            .size(28.dp)
                            .testTag("multi_select_close_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cancelar selección múltiple",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = if (selectedCount == 1) "1 tarjeta seleccionada" else "$selectedCount tarjetas seleccionadas",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.92f)
                    )
                }
            }

            // Two contribution options side-by-side:
            // 1) Monto del día sugerido
            // 2) Total de la cuenta
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val isSuggestedSelected = !sumFullRemainingMode
                Surface(
                    onClick = { onSelectMode(false) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSuggestedSelected) {
                        accentEmerald.copy(alpha = 0.22f)
                    } else {
                        Color.White.copy(alpha = 0.07f)
                    },
                    border = BorderStroke(
                        width = if (isSuggestedSelected) 1.5.dp else 1.dp,
                        color = if (isSuggestedSelected) accentEmeraldLight else Color.White.copy(alpha = 0.16f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("multi_select_option_suggested")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Monto del día sugerido",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSuggestedSelected) accentEmeraldLight else Color.White.copy(alpha = 0.7f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$${formatAmount(suggestedDailySum)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                        if (isSuggestedSelected) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = accentEmeraldLight,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                val isFullTotalSelected = sumFullRemainingMode
                Surface(
                    onClick = { onSelectMode(true) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isFullTotalSelected) {
                        accentEmerald.copy(alpha = 0.22f)
                    } else {
                        Color.White.copy(alpha = 0.07f)
                    },
                    border = BorderStroke(
                        width = if (isFullTotalSelected) 1.5.dp else 1.dp,
                        color = if (isFullTotalSelected) accentEmeraldLight else Color.White.copy(alpha = 0.16f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("multi_select_option_full_account")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Total de la cuenta",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isFullTotalSelected) accentEmeraldLight else Color.White.copy(alpha = 0.7f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$${formatAmount(fullAccountTotalSum)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                        if (isFullTotalSelected) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = accentEmeraldLight,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (folderDestinations.isNotEmpty()) {
                MultiSelectFolderDestinationsStrip(
                    destinations = folderDestinations
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Total a aportar",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.7f)
                    )
                    Text(
                        text = "$${formatAmount(totalContributionSum)}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.testTag("multi_select_total_sum_text")
                    )
                }

                Button(
                    onClick = onApplyAll,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentEmerald,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 11.dp),
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("multi_select_apply_all_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Aportar todo",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}

@Composable
private fun CompletedPaymentPlanCard(
    planUi: PaymentPlanUiModel,
    onClick: () -> Unit,
    isPinned: Boolean = false,
    onTogglePin: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val plan = planUi.plan
    val paidDateMillis = if (plan.dueDateMillis > 0L) plan.dueDateMillis else plan.paidAtMillis
    val paidAccountLabel = plan.paidFromAccountName.ifBlank { PaymentContribution.DIRECT_PAID_ACCOUNT_NAME }
    val isDirectPaidLocation = plan.paidFromAccountId.equals(
        PaymentContribution.DIRECT_PAID_ACCOUNT_ID,
        ignoreCase = true
    ) || paidAccountLabel.equals(PaymentContribution.DIRECT_PAID_ACCOUNT_NAME, ignoreCase = true)
    val paidSubtitle = if (isDirectPaidLocation) {
        "Liquidado el ${formatReadableDate(paidDateMillis)} • Pagado"
    } else {
        "Liquidado el ${formatReadableDate(paidDateMillis)} • Cuenta: $paidAccountLabel"
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("completed_plan_card_${plan.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = if (isPinned) 1.35.dp else 1.dp,
            color = if (isPinned) PinStarGold.copy(alpha = 0.65f) else TrafficGreen.copy(alpha = 0.4f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = CircleShape,
                    color = TrafficGreenBg,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Pagado",
                            tint = TrafficGreen,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = plan.displayLabel.replace(" & [", " ["),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = paidSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (plan.hasReceipt) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = TrafficGreenBg,
                            border = BorderStroke(0.75.dp, TrafficGreen.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .padding(top = 3.dp)
                                .testTag("completed_plan_receipt_badge_${plan.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ReceiptLong,
                                    contentDescription = "Pago con comprobante",
                                    tint = TrafficGreen,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "Comprobante",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = TrafficGreen
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "$${formatAmount(maxOf(planUi.paidAmount, plan.totalAmount))}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = TrafficGreen
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = TrafficGreenBg
                    ) {
                        Text(
                            text = "Pagado",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = TrafficGreen,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                PinCardStarButton(
                    isPinned = isPinned,
                    onTogglePin = onTogglePin,
                    testTag = "pin_completed_plan_${plan.id}"
                )
            }
        }
    }
}

private data class TodayContributionEntry(
    val planUi: PaymentPlanUiModel,
    val contribution: PaymentContribution
)

private data class DueTodayPaymentEntry(
    val planUi: PaymentPlanUiModel,
    val amountToDeliver: Double
)

@Composable
private fun DailyPaymentPlanSummaryCard(
    todaySuggestedTotal: Double,
    dailyReserveScope: DailyReserveScope,
    todayAlreadyContributedTotal: Double,
    todayContributions: List<TodayContributionEntry>,
    payTodayTotal: Double,
    paymentsDueToday: List<DueTodayPaymentEntry>,
    activePlansCount: Int = 0,
    nonWorkingDateKeys: Set<String> = emptySet(),
    onSelectPlan: (PaymentPlanUiModel) -> Unit
) {
    val themePreset = LocalFinFlowThemePreset.current
    val heroGradient = Brush.linearGradient(
        colors = themePreset.incomeHeroGradient
    )
    var isTodayListExpanded by rememberSaveable { mutableStateOf(false) }
    var isPayTodayListExpanded by rememberSaveable { mutableStateOf(false) }
    val showAlreadyContributedToday = todayAlreadyContributedTotal > 0.009
    val showPayTodayIndicator = payTodayTotal > 0.009 && paymentsDueToday.isNotEmpty()
    LaunchedEffect(showAlreadyContributedToday) {
        if (!showAlreadyContributedToday) {
            isTodayListExpanded = false
        }
    }
    LaunchedEffect(showPayTodayIndicator) {
        if (!showPayTodayIndicator) {
            isPayTodayListExpanded = false
        }
    }
    val timeFormatter = remember { SimpleDateFormat("hh:mm a", Locale("es", "MX")) }
    val dailyTotalTarget = (todaySuggestedTotal + todayAlreadyContributedTotal).coerceAtLeast(0.0)
    val dailyRingProgress = if (dailyTotalTarget > 0.009) {
        (todayAlreadyContributedTotal / dailyTotalTarget).toFloat().coerceIn(0f, 1f)
    } else if (activePlansCount > 0) {
        1f
    } else {
        0f
    }
    val dailyRingPercent = (dailyRingProgress * 100f).toInt().coerceIn(0, 100)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("payment_plan_summary_card"),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(heroGradient)
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "APORTE DE HOY",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = Color.White.copy(alpha = 0.82f)
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.White.copy(alpha = 0.18f),
                            modifier = Modifier.testTag("daily_reserve_scope_badge")
                        ) {
                            Text(
                                text = dailyReserveScope.badgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.96f),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Text(
                        text = "$${formatAmount(todaySuggestedTotal)}",
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 36.sp,
                            letterSpacing = (-0.8).sp
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.testTag("today_suggested_total_text")
                    )

                    val todayCalendarKey = remember {
                        PaymentPlan.dateKeyForMillis(PaymentPlan.startOfDayMillis(System.currentTimeMillis()))
                    }
                    val isTodayMarkedOff = todayCalendarKey in nonWorkingDateKeys
                    Text(
                        text = when {
                            isTodayMarkedOff && todaySuggestedTotal <= 0.009 ->
                                "Hoy es día inhábil • Sin ingresos programados"
                            todaySuggestedTotal <= 0.009 ->
                                "¡Meta diaria al corriente!"
                            else ->
                                "Pendiente por apartar hoy"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                PaymentProgressRing(
                    progress = dailyRingProgress,
                    ringColor = Color(0xFF34D399),
                    trackColor = Color.White.copy(alpha = 0.18f),
                    centerLabel = "$dailyRingPercent%",
                    centerSubLabel = "hoy",
                    labelColor = Color.White,
                    size = 76.dp,
                    strokeWidth = 7.dp
                )
            }

            AnimatedVisibility(
                visible = showAlreadyContributedToday,
                enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                ) {
                    Surface(
                        onClick = { isTodayListExpanded = !isTodayListExpanded },
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = if (isTodayListExpanded) 0.30f else 0.22f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("already_contributed_today_box")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Ya abonaste hoy: $${formatAmount(todayAlreadyContributedTotal)}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            if (todayContributions.isNotEmpty()) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.25f)
                                ) {
                                    Text(
                                        text = todayContributions.size.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = if (isTodayListExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (isTodayListExpanded) {
                                    "Ocultar pagos de hoy"
                                } else {
                                    "Ver pagos realizados hoy"
                                },
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = isTodayListExpanded,
                        enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                        exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                                .testTag("today_contributions_expanded_list"),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (todayContributions.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.Black.copy(alpha = 0.18f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Aún no se han registrado pagos ni abonos hoy.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.9f),
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                    )
                                }
                            } else {
                                todayContributions.forEach { entry ->
                                    val plan = entry.planUi.plan
                                    val contrib = entry.contribution
                                    val rawTitle = plan.displayLabel.ifBlank { plan.name }
                                    val statusText = if (contrib.contributionStatus == ContributionStatus.PAGADO) {
                                        "Pagado"
                                    } else {
                                        val accLabel = contrib.accountName.ifBlank { "Efectivo" }
                                        "En caja • $accLabel"
                                    }
                                    val createdTimeMillis = contrib.createdAt?.toDate()?.time ?: 0L
                                    val timeTimestamp = if (createdTimeMillis > 0L) {
                                        createdTimeMillis
                                    } else {
                                        contrib.dateMillis
                                    }
                                    val formattedTime = remember(timeTimestamp) {
                                        timeFormatter.format(Date(timeTimestamp))
                                    }
                                    val cleanedNote = remember(contrib.note) {
                                        cleanWhatsAppMarker(contrib.note).trim()
                                    }

                                    Surface(
                                        onClick = { onSelectPlan(entry.planUi) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color.Black.copy(alpha = 0.20f),
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("today_contribution_item_${contrib.id}")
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
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Text(
                                                        text = rawTitle,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.White,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (contrib.isFromWhatsApp) {
                                                        WhatsAppOriginBadge()
                                                    }
                                                }
                                                Text(
                                                    text = buildString {
                                                        append(statusText)
                                                        append(" • ")
                                                        append(formattedTime)
                                                        if (cleanedNote.isNotEmpty()) {
                                                            append(" • ")
                                                            append(cleanedNote)
                                                        }
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White.copy(alpha = 0.82f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = "+$${formatAmount(contrib.amount)}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color.White
                                                )
                                                Icon(
                                                    imageVector = Icons.Default.ChevronRight,
                                                    contentDescription = "Ver detalle del plan",
                                                    tint = Color.White.copy(alpha = 0.75f),
                                                    modifier = Modifier.size(18.dp)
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

            AnimatedVisibility(
                visible = showPayTodayIndicator,
                enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = if (showAlreadyContributedToday) 8.dp else 12.dp)
                ) {
                    Surface(
                        onClick = { isPayTodayListExpanded = !isPayTodayListExpanded },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isPayTodayListExpanded) {
                            Color(0xFFF59E0B).copy(alpha = 0.34f)
                        } else {
                            Color(0xFFF59E0B).copy(alpha = 0.26f)
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = Color(0xFFFDE68A).copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("pay_today_indicator_box")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Payments,
                                contentDescription = "Pagar hoy",
                                tint = Color(0xFFFEF08A),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Pagar hoy: $${formatAmount(payTodayTotal)}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                modifier = Modifier.testTag("pay_today_total_text")
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.26f)
                            ) {
                                Text(
                                    text = paymentsDueToday.size.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = if (isPayTodayListExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (isPayTodayListExpanded) {
                                    "Ocultar pagos a entregar hoy"
                                } else {
                                    "Ver pagos a entregar hoy"
                                },
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = isPayTodayListExpanded,
                        enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                        exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                                .testTag("pay_today_expanded_list"),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            paymentsDueToday.forEach { entry ->
                                val planUi = entry.planUi
                                val plan = planUi.plan
                                val title = plan.displayLabel.ifBlank { plan.name }
                                val statusSummary = if (planUi.enCajaAmount > 0.009) {
                                    "En caja: $${formatAmount(planUi.enCajaAmount)} • Falta: $${formatAmount(planUi.remainingAmount)}"
                                } else {
                                    "Por juntar: $${formatAmount(planUi.remainingAmount)}"
                                }

                                Surface(
                                    onClick = { onSelectPlan(planUi) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.Black.copy(alpha = 0.22f),
                                    border = BorderStroke(1.dp, Color(0xFFFDE68A).copy(alpha = 0.28f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("pay_today_plan_item_${plan.id}")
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
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = statusSummary,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (planUi.remainingAmount <= 0.009) {
                                                    Color(0xFFA7F3D0)
                                                } else {
                                                    Color.White.copy(alpha = 0.84f)
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = "$${formatAmount(entry.amountToDeliver)}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color(0xFFFEF08A)
                                            )
                                            Icon(
                                                imageVector = Icons.Default.ChevronRight,
                                                contentDescription = "Ver detalle del pago",
                                                tint = Color.White.copy(alpha = 0.78f),
                                                modifier = Modifier.size(18.dp)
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
}

/**
 * Returns true if the payment plan's start date is 1 month or more after [nowMillis].
 */
fun isPlanStartOneMonthOrMoreAfterNow(
    startDateMillis: Long,
    dueDateMillis: Long = 0L,
    nowMillis: Long = System.currentTimeMillis()
): Boolean {
    val effectiveStartRaw = if (startDateMillis > 0L) startDateMillis else dueDateMillis
    if (effectiveStartRaw <= 0L) return false
    val todayStart = PaymentPlan.startOfDayMillis(nowMillis)
    val planStart = PaymentPlan.startOfDayMillis(effectiveStartRaw)
    if (planStart <= todayStart) return false
    val oneMonthCal = Calendar.getInstance().apply {
        timeInMillis = todayStart
        add(Calendar.MONTH, 1)
    }
    val oneMonthThreshold = PaymentPlan.startOfDayMillis(oneMonthCal.timeInMillis)
    val thirtyDaysThreshold = todayStart + 30L * 24L * 60L * 60L * 1000L
    return planStart >= minOf(oneMonthThreshold, thirtyDaysThreshold)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PaymentPlanAccountCard(
    planUi: PaymentPlanUiModel,
    onClick: () -> Unit,
    onQuickApply: () -> Unit,
    onDeliverEnCajaPayments: () -> Unit = {},
    onMarkAsPaid: () -> Unit = {},
    isPinned: Boolean = false,
    onTogglePin: () -> Unit = {},
    isSelectionMode: Boolean = false,
    isSelectedForBatch: Boolean = false,
    selectedContributionAmount: Double = 0.0,
    suggestedOptionAmount: Double = 0.0,
    fullAccountOptionAmount: Double = 0.0,
    isFullAccountOptionSelected: Boolean = false,
    onSelectContributionOption: (useFullAccountTotal: Boolean) -> Unit = {},
    onLongClick: (() -> Unit)? = null,
    resolvedFolderInfo: ResolvedContributionFolderInfo? = null,
    showTrafficLightChart: Boolean = true,
    modifier: Modifier = Modifier
) {
    val plan = planUi.plan
    val progress = if (plan.totalAmount > 0.0) {
        (planUi.paidAmount / plan.totalAmount).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }
    val todayStartMillis = remember { PaymentPlan.startOfDayMillis(System.currentTimeMillis()) }
    val dueStartMillis = remember(plan.dueDateMillis) { PaymentPlan.startOfDayMillis(plan.dueDateMillis) }
    val planStartMillis = remember(plan.startDateMillis) { PaymentPlan.startOfDayMillis(plan.startDateMillis) }
    val isDueTodayOrOverdue = dueStartMillis <= todayStartMillis

    val isFlexMinPlan = plan.isFlexibleMinimumPlan
    val flexMinAmount = remember(plan.groupId) { plan.minimumContributionAmount.coerceAtLeast(1.0) }
    val isPayrollPlan = remember(plan.id, plan.name, plan.displayLabel) {
        PaymentPlan.parseAutoPayrollYearAndWeek(plan.id) != null ||
            PaymentPlan.isDirectPayPlanName("${plan.name} ${plan.displayLabel}")
    }

    val hasFullContributions = planUi.isCompleted ||
        planUi.remainingAmount <= 0.009 ||
        (plan.totalAmount > 0.0 && planUi.paidAmount >= plan.totalAmount - 0.009)

    val isOverdue = !isFlexMinPlan &&
        dueStartMillis < todayStartMillis &&
        !hasFullContributions &&
        !planUi.isMarkedAsPaid

    val isFarFutureScheduled = remember(
        isFlexMinPlan,
        plan.startDateMillis,
        plan.dueDateMillis,
        planUi.hasStartedCycle,
        hasFullContributions
    ) {
        !isFlexMinPlan &&
            isPlanStartOneMonthOrMoreAfterNow(plan.startDateMillis, plan.dueDateMillis) &&
            !planUi.hasStartedCycle &&
            !hasFullContributions
    }

    val hasWhatsAppContribution = remember(planUi.contributions) {
        planUi.contributions.any { it.isFromWhatsApp }
    }

    val formattedPlanTitle = remember(plan.displayLabel, plan.name, plan.isRecurring, plan.installmentNumber, plan.totalInstallments, isFlexMinPlan) {
        if (isFlexMinPlan) {
            plan.name.ifBlank { plan.displayLabel }
        } else {
            plan.displayLabel
                .ifBlank {
                    if (plan.isRecurring && plan.totalInstallments > 1L) {
                        PaymentPlan.formatInstallmentLabel(
                            plan.name,
                            plan.installmentNumber.toInt(),
                            plan.installmentNumber.coerceAtLeast(plan.totalInstallments).toInt()
                        )
                    } else {
                        plan.name
                    }
                }
                .replace(" & [", " [")
        }
    }

    val overdueTokens = rememberOverduePaletteTokens(OverdueHighlightPalette.CRIMSON_PULSE)

    val cardContainerColor = when {
        isSelectedForBatch -> if (isDarkThemeActive) Color(0xFF132A23) else Color(0xFFECFDF5)
        isOverdue -> Color.Transparent
        else -> MaterialTheme.colorScheme.surface
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("payment_plan_card_${plan.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = cardContainerColor
        ),
        border = BorderStroke(
            width = when {
                isSelectedForBatch -> 2.dp
                isPinned -> 1.5.dp
                isOverdue -> 1.5.dp
                else -> 1.dp
            },
            color = when {
                isSelectedForBatch -> TrafficGreen
                isPinned -> PinStarGold.copy(alpha = 0.75f)
                hasFullContributions && !planUi.isMarkedAsPaid -> TrafficGreen.copy(alpha = 0.6f)
                isOverdue -> overdueTokens.cardBorder
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f)
            }
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (isSelectedForBatch) 4.dp else if (isOverdue || isPinned) 4.dp else 2.dp
        )
    ) {
        if (isSelectionMode && planUi.remainingAmount > 0.009) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (isSelectedForBatch) {
                            TrafficGreen.copy(alpha = if (isDarkThemeActive) 0.22f else 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        }
                    )
                    .padding(horizontal = 14.dp, vertical = 8.dp),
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
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = if (isSelectedForBatch) TrafficGreen else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isSelectedForBatch) "Seleccionada para aportar" else "Toca para seleccionar",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelectedForBatch) TrafficGreen else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isSelectedForBatch && selectedContributionAmount > 0.009) {
                        Text(
                            text = "+$${formatAmount(selectedContributionAmount)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = TrafficGreen
                        )
                    }
                }

                if (isSelectedForBatch && (suggestedOptionAmount > 0.009 || fullAccountOptionAmount > 0.009)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val isDailyActive = !isFullAccountOptionSelected
                        Surface(
                            onClick = { onSelectContributionOption(false) },
                            shape = RoundedCornerShape(8.dp),
                            color = if (isDailyActive) {
                                TrafficGreen
                            } else {
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.75f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isDailyActive) TrafficGreen else TrafficGreen.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("card_option_suggested_${plan.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = "Sugerido del día",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDailyActive) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "$${formatAmount(suggestedOptionAmount)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDailyActive) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        val isFullActive = isFullAccountOptionSelected
                        Surface(
                            onClick = { onSelectContributionOption(true) },
                            shape = RoundedCornerShape(8.dp),
                            color = if (isFullActive) {
                                TrafficGreen
                            } else {
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.75f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isFullActive) TrafficGreen else TrafficGreen.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("card_option_full_total_${plan.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = "Total de la cuenta",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isFullActive) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "$${formatAmount(fullAccountOptionAmount)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isFullActive) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
        if (hasFullContributions && !planUi.isMarkedAsPaid) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("ready_to_pay_plan_summary_${plan.id}"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val hasPartialAlreadyPaid = planUi.pagadoAmount > 0.009
                val readyAmountToDeliver = when {
                    hasPartialAlreadyPaid && planUi.enCajaAmount > 0.009 -> planUi.enCajaAmount
                    hasPartialAlreadyPaid -> (plan.totalAmount - planUi.pagadoAmount).takeIf { it > 0.009 } ?: plan.totalAmount
                    else -> plan.totalAmount
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = formattedPlanTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val readyDueLabel = remember(plan.dueDateMillis, todayStartMillis) {
                            formatPlanDueLabel(plan.dueDateMillis, todayStartMillis) {
                                "Vence: ${formatReadableDate(plan.dueDateMillis)}"
                            }
                        }
                        Text(
                            text = when {
                                isFlexMinPlan -> "Abono libre completado"
                                hasPartialAlreadyPaid && planUi.enCajaAmount > 0.009 ->
                                    "$readyDueLabel • En caja (ya pagado $${formatAmount(planUi.pagadoAmount)})"
                                else -> readyDueLabel
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (planUi.enCajaAmount > 0.009 && resolvedFolderInfo != null && resolvedFolderInfo.folderSlot.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            CompactContributionFolderPill(
                                folderInfo = resolvedFolderInfo,
                                modifier = Modifier.testTag("plan_card_folder_pill_${plan.id}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "$${formatAmount(readyAmountToDeliver)}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = TrafficGreen
                        )
                        if (!isSelectionMode) {
                            PinCardStarButton(
                                isPinned = isPinned,
                                onTogglePin = onTogglePin,
                                testTag = "pin_plan_star_${plan.id}"
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = !isSelectionMode,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    LongPressMarkAsPaidButton(
                        onMarkAsPaid = onMarkAsPaid,
                        label = "Marcar como pagado",
                        isOverdueStyle = false,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("mark_plan_paid_${plan.id}")
                    )
                }
            }
        } else if (isOverdue) {
            // Redesigned high-contrast overdue card driven by user-selected OverdueHighlightPalette:
            // Features a left vertical accent bar, tinted gradient wash, glowing "VENCIDO" pill,
            // optional partial progress bar, and palette-matched "Liquidar ahora" slider.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(overdueTokens.cardBgStart, overdueTokens.cardBgEnd)
                        )
                    )
                    .testTag("overdue_plan_summary_${plan.id}")
            ) {
                Box(
                    modifier = Modifier
                        .width(5.dp)
                        .fillMaxHeight()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(overdueTokens.accent, overdueTokens.accentSecondary)
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 15.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = formattedPlanTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (hasWhatsAppContribution) {
                                    WhatsAppOriginBadge(
                                        modifier = Modifier.testTag("plan_whatsapp_badge_${plan.id}")
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = overdueTokens.badgeBg,
                                border = BorderStroke(1.dp, overdueTokens.accent.copy(alpha = 0.42f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = overdueTokens.accent,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "VENCIDO • ${formatShortDueDayMonth(plan.dueDateMillis)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = overdueTokens.badgeText
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "$${formatAmount(planUi.remainingAmount)}",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = overdueTokens.accent
                                )
                                if (planUi.paidAmount > 0.009) {
                                    Text(
                                        text = "Abonado $${formatAmount(planUi.paidAmount)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (!isSelectionMode) {
                                PinCardStarButton(
                                    isPinned = isPinned,
                                    onTogglePin = onTogglePin,
                                    testTag = "pin_plan_star_${plan.id}"
                                )
                            }
                        }
                    }

                    if (progress > 0.01f) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = overdueTokens.accent,
                            trackColor = overdueTokens.accent.copy(alpha = 0.16f)
                        )
                    }

                    AnimatedVisibility(
                        visible = !isSelectionMode,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        LongPressMarkAsPaidButton(
                            onMarkAsPaid = onMarkAsPaid,
                            label = "Liquidar ahora",
                            isOverdueStyle = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("settle_overdue_plan_${plan.id}")
                        )
                    }
                }
            }
        } else if (isFarFutureScheduled) {
            // Simplified view for scheduled payments starting >= 1 month after current date:
            // Only displays Plan Name, When it has to be paid, Amount to pay, and Star pin button.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("far_future_plan_summary_${plan.id}"),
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
                        Text(
                            text = formattedPlanTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (hasWhatsAppContribution) {
                            WhatsAppOriginBadge(
                                modifier = Modifier.testTag("plan_whatsapp_badge_${plan.id}")
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Pagar el: ${formatReadableDate(plan.dueDateMillis)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = "Monto a pagar",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                            Text(
                                text = "$${formatAmount(plan.totalAmount)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    if (!isSelectionMode) {
                        PinCardStarButton(
                            isPinned = isPinned,
                            onTogglePin = onTogglePin,
                            testTag = "pin_plan_star_${plan.id}"
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Top Row: Title on left, "Vence: 28 oct" or "Abono mín. $250" pill + Star pin button on right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = formattedPlanTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (hasWhatsAppContribution) {
                            WhatsAppOriginBadge(
                                modifier = Modifier.testTag("plan_whatsapp_badge_${plan.id}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isFlexMinPlan) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            } else {
                                if (isDarkThemeActive) Color(0xFF1E293B) else Color(0xFFF1F5F9)
                            }
                        ) {
                            val cardDueLabel = remember(plan.dueDateMillis, todayStartMillis) {
                                formatPlanDueLabel(plan.dueDateMillis, todayStartMillis) {
                                    "Vence: ${formatShortDueDayMonth(plan.dueDateMillis)}"
                                }
                            }
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (isFlexMinPlan) {
                                        if (planUi.flexiblePaymentFrequency != FlexiblePaymentFrequency.NONE) {
                                            val weekStartSuffix = if (
                                                planUi.flexiblePaymentFrequency == FlexiblePaymentFrequency.WEEKLY &&
                                                plan.flexibleWeekStartDayOfWeek != Calendar.MONDAY
                                            ) {
                                                " (${PaymentPlan.shortDayOfWeekLabel(plan.flexibleWeekStartDayOfWeek)})"
                                            } else {
                                                ""
                                            }
                                            "Mín. $${formatAmount(flexMinAmount)} • ${planUi.flexiblePaymentFrequency.shortLabel}$weekStartSuffix"
                                        } else {
                                            "Abono mín. $${formatAmount(flexMinAmount)}"
                                        }
                                    } else {
                                        cardDueLabel
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    color = if (isFlexMinPlan) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        if (isDarkThemeActive) Color(0xFF94A3B8) else Color(0xFF64748B)
                                    }
                                )
                            }
                        }

                        if (!isSelectionMode) {
                            PinCardStarButton(
                                isPinned = isPinned,
                                onTogglePin = onTogglePin,
                                testTag = "pin_plan_star_${plan.id}"
                            )
                        }
                    }
                }

                // Progress Bar
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = when {
                        planUi.isCompleted -> TrafficGreen
                        else -> Color(0xFF4F46E5)
                    },
                    trackColor = if (isDarkThemeActive) Color(0xFF1E293B) else Color(0xFFE2E8F0)
                )

                // Abonado (green) on left, Falta (red) on right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Abonado: $${formatAmount(planUi.paidAmount)}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = TrafficGreen
                    )
                    Text(
                        text = if (isFlexMinPlan) {
                            "Falta: $${formatAmount(planUi.remainingAmount)} de $${formatAmount(plan.totalAmount)}"
                        } else {
                            "Falta: $${formatAmount(planUi.remainingAmount)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = if (planUi.remainingAmount <= 0.009) TrafficGreen else TrafficRed
                    )
                }

                val hasAssignedFolderPill = planUi.enCajaAmount > 0.009 &&
                    resolvedFolderInfo != null &&
                    resolvedFolderInfo.folderSlot.isNotBlank()
                if (planUi.enCajaAmount > 0.009 || planUi.pagadoAmount > 0.009 || hasAssignedFolderPill) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (hasAssignedFolderPill && resolvedFolderInfo != null) {
                            CompactContributionFolderPill(
                                folderInfo = resolvedFolderInfo,
                                modifier = Modifier.testTag("plan_card_folder_pill_${plan.id}")
                            )
                        }
                        if (planUi.enCajaAmount > 0.009) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = TrafficGreenBg.copy(alpha = 0.75f),
                                border = BorderStroke(1.dp, TrafficGreen.copy(alpha = 0.35f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Savings,
                                        contentDescription = null,
                                        tint = TrafficGreen,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "En caja: $${formatAmount(planUi.enCajaAmount)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = TrafficGreen
                                    )
                                }
                            }
                        }
                        if (planUi.pagadoAmount > 0.009) {
                            val directBlue = if (isDarkThemeActive) Color(0xFF60A5FA) else Color(0xFF2563EB)
                            val directBlueBg = if (isDarkThemeActive) Color(0xFF1E3A8A).copy(alpha = 0.45f) else Color(0xFFDBEAFE)
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = directBlueBg,
                                border = BorderStroke(1.dp, directBlue.copy(alpha = 0.35f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = directBlue,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "Pagado: $${formatAmount(planUi.pagadoAmount)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = directBlue
                                    )
                                }
                            }
                        }
                    }
                }

                var showCardCheckAnimation by remember(plan.id) { mutableStateOf(false) }
                LaunchedEffect(showCardCheckAnimation) {
                    if (showCardCheckAnimation) {
                        delay(1500L)
                        showCardCheckAnimation = false
                    }
                }

                AnimatedVisibility(
                    visible = showCardCheckAnimation,
                    enter = scaleIn(
                        initialScale = 0.6f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    ) + fadeIn(animationSpec = tween(160)),
                    exit = scaleOut(targetScale = 0.8f, animationSpec = tween(200)) + fadeOut(animationSpec = tween(200))
                ) {
                    CardContributionCheckAnimationBanner(
                        folderSlot = resolvedFolderInfo?.effectiveDisplaySlot.orEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("card_contribution_check_anim_${plan.id}")
                    )
                }

                if (isFlexMinPlan) {
                    val flexFrequency = planUi.flexiblePaymentFrequency
                    val hasFrequencyRule = flexFrequency != FlexiblePaymentFrequency.NONE
                    val isPeriodCovered = hasFrequencyRule && planUi.hasContributedInCurrentPeriod
                    val hasReservedCashToDeliver = planUi.enCajaAmount > 0.009
                    val showQuickControls = !isSelectionMode && !isPeriodCovered

                    if (!isPeriodCovered && planUi.hasContributedToday) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            AnimatedTodayContributedBadge(
                                amount = planUi.todayContributedAmount,
                                highlightCheck = showCardCheckAnimation,
                                modifier = Modifier.testTag("today_done_badge_${plan.id}")
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = showQuickControls,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        if (isPayrollPlan) {
                            FilledTonalButton(
                                onClick = { onClick() },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("open_payroll_employee_abonos_${plan.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Groups,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Abonar por empleado",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                LongPressContributionActionButton(
                                    label = "Apartar $${formatAmount(planUi.recommendedContributionRounded10)}",
                                    completedLabel = "¡En caja!",
                                    leadingIcon = Icons.Default.Savings,
                                    onConfirmed = {
                                        showCardCheckAnimation = true
                                        onQuickApply()
                                    },
                                    isUrgentStyle = false,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .testTag("quick_apply_contribution_${plan.id}")
                                )

                                OutlinedButton(
                                    onClick = { onClick() },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .testTag("open_custom_flex_contribution_${plan.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Abonar más",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = hasReservedCashToDeliver && !isSelectionMode,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        LongPressContributionActionButton(
                            label = "Entregué el pago ($${formatAmount(planUi.enCajaAmount)})",
                            completedLabel = "¡Pago entregado!",
                            leadingIcon = Icons.Default.Payments,
                            onConfirmed = {
                                showCardCheckAnimation = true
                                onDeliverEnCajaPayments()
                            },
                            isDeliverPaymentStyle = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .testTag("deliver_en_caja_payment_${plan.id}")
                        )
                    }
                } else {
                    // Right-aligned status / Suggested Today / Pagar Hoy row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        when {
                            hasFullContributions -> {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = TrafficGreenBg
                                ) {
                                    Text(
                                        text = if (planUi.isMarkedAsPaid) "Pagado" else "Aportes completos",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TrafficGreen,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            planUi.hasContributedToday && !isDueTodayOrOverdue -> {
                                AnimatedTodayContributedBadge(
                                    amount = planUi.todayContributedAmount,
                                    highlightCheck = showCardCheckAnimation,
                                    modifier = Modifier.testTag("today_done_badge_${plan.id}")
                                )
                            }
                            !planUi.hasStartedCycle -> {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.testTag("future_cycle_badge_${plan.id}")
                                ) {
                                    Text(
                                        text = "Inicia: ${formatShortDueDayMonth(plan.startDateMillis)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            else -> {
                                if (!isSelectionMode) {
                                    val promptPrefix = if (isDueTodayOrOverdue) "Pagar Hoy:" else "Sugerido Hoy:"
                                    val promptAmount = if (isDueTodayOrOverdue) {
                                        planUi.remainingAmount
                                    } else {
                                        planUi.recommendedContributionRounded10
                                    }
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        horizontalAlignment = Alignment.End
                                    ) {
                                        if (isDueTodayOrOverdue && planUi.hasContributedToday) {
                                            AnimatedTodayContributedBadge(
                                                amount = planUi.todayContributedAmount,
                                                highlightCheck = showCardCheckAnimation,
                                                modifier = Modifier.testTag("today_partial_badge_${plan.id}")
                                            )
                                        }
                                        if (isPayrollPlan) {
                                            FilledTonalButton(
                                                onClick = { onClick() },
                                                shape = RoundedCornerShape(10.dp),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .defaultMinSize(minHeight = 48.dp)
                                                    .testTag("open_payroll_employee_abonos_${plan.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Groups,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Abonar por empleado ($${formatAmount(planUi.remainingAmount)})",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        } else {
                                            LongPressContributionActionButton(
                                                label = "$promptPrefix $${formatAmount(promptAmount)}",
                                                onConfirmed = {
                                                    showCardCheckAnimation = true
                                                    onQuickApply()
                                                },
                                                isUrgentStyle = isDueTodayOrOverdue,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(38.dp)
                                                    .testTag("quick_apply_contribution_${plan.id}")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Bottom rounded container with L M M J V S and colored status dots
                    if (showTrafficLightChart) {
                        TrafficLightWeekRow(
                            indicators = planUi.trafficLightIndicators,
                            planId = plan.id,
                            planStartDayMillis = planStartMillis,
                            todayStartDayMillis = todayStartMillis
                        )
                    }
                }

                // Once all contributions are recorded, show button to mark the payment plan as "Paid" ("Marcar como Pagado")
                AnimatedVisibility(
                    visible = hasFullContributions && !planUi.isMarkedAsPaid && !isSelectionMode,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    LongPressMarkAsPaidButton(
                        onMarkAsPaid = onMarkAsPaid,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("mark_plan_paid_${plan.id}")
                    )
                }
            }
        }
    }
}

@Composable
private fun AnimatedTodayContributedBadge(
    amount: Double,
    highlightCheck: Boolean,
    modifier: Modifier = Modifier
) {
    val checkScale by animateFloatAsState(
        targetValue = if (highlightCheck) 1.25f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "today_badge_check_scale"
    )
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = TrafficGreenBg,
        border = if (highlightCheck) BorderStroke(1.2.dp, TrafficGreen) else null,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = TrafficGreen,
                modifier = Modifier
                    .size(15.dp)
                    .scale(checkScale)
            )
            Text(
                text = "Abonado hoy: $${formatAmount(amount)}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = TrafficGreen
            )
        }
    }
}

@Composable
private fun CardContributionCheckAnimationBanner(
    folderSlot: String = "",
    modifier: Modifier = Modifier
) {
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        appeared = true
    }
    val iconScale by animateFloatAsState(
        targetValue = if (appeared) 1f else 0.2f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "card_check_burst_scale"
    )

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = TrafficGreen.copy(alpha = if (isDarkThemeActive) 0.22f else 0.14f),
        border = BorderStroke(1.dp, TrafficGreen.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .scale(iconScale)
                    .background(TrafficGreen, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(13.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (folderSlot.isNotBlank()) {
                    "¡Abono registrado! • Guardar en hoja $folderSlot"
                } else {
                    "¡Abono registrado!"
                },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = TrafficGreen
            )
        }
    }
}

@Composable
private fun LongPressContributionActionButton(
    label: String,
    onConfirmed: () -> Unit,
    isUrgentStyle: Boolean = false,
    isDeliverPaymentStyle: Boolean = false,
    leadingIcon: ImageVector = Icons.Default.Bolt,
    completedLabel: String = "¡Registrado!",
    shape: RoundedCornerShape = RoundedCornerShape(10.dp),
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val currentOnConfirmed by rememberUpdatedState(onConfirmed)

    val holdProgress = remember { Animatable(0f) }
    var isPressing by remember { mutableStateOf(false) }
    var showCheckCompleted by remember { mutableStateOf(false) }

    val waveInfiniteTransition = rememberInfiniteTransition(label = "liquid_wave_hold_transition")
    val wavePhase by waveInfiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * kotlin.math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = 2100,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "liquid_wave_phase"
    )

    LaunchedEffect(showCheckCompleted) {
        if (showCheckCompleted) {
            delay(1150L)
            showCheckCompleted = false
            holdProgress.snapTo(0f)
        }
    }

    val buttonScale by animateFloatAsState(
        targetValue = when {
            showCheckCompleted -> 1.02f
            isPressing -> 0.985f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "long_press_contrib_scale"
    )

    val checkPopScale by animateFloatAsState(
        targetValue = if (showCheckCompleted) 1f else 0.3f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "long_press_contrib_check_pop"
    )

    val isDark = isDarkThemeActive
    val deliverBlue = if (isDark) Color(0xFF3B82F6) else Color(0xFF2563EB)
    val baseBgColor = when {
        showCheckCompleted -> TrafficGreen
        isDeliverPaymentStyle -> if (isDark) Color(0xFF172554) else Color(0xFFDBEAFE)
        isUrgentStyle -> if (isDark) Color(0xFF2B1F1B) else Color(0xFFF5ECE7)
        else -> MaterialTheme.colorScheme.secondaryContainer
    }
    val fillOverlayColor = when {
        showCheckCompleted -> TrafficGreen
        isDeliverPaymentStyle -> deliverBlue
        isUrgentStyle -> Color(0xFF964B3A)
        else -> MaterialTheme.colorScheme.primary
    }
    val baseContentColor = when {
        showCheckCompleted -> Color.White
        isDeliverPaymentStyle -> if (isDark) Color(0xFF93C5FD) else Color(0xFF1D4ED8)
        isUrgentStyle -> if (isDark) Color(0xFFE2AD95) else Color(0xFF843B2B)
        else -> MaterialTheme.colorScheme.onSecondaryContainer
    }
    val activeHoldContentColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (holdProgress.value > 0.48f || showCheckCompleted) {
            Color.White
        } else {
            baseContentColor
        },
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "long_press_contrib_content_color"
    )
    val borderColor = when {
        showCheckCompleted -> TrafficGreen
        isPressing -> fillOverlayColor
        isDeliverPaymentStyle -> deliverBlue.copy(alpha = 0.55f)
        isUrgentStyle -> Color(0xFF964B3A).copy(alpha = 0.36f)
        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
    }

    Box(
        modifier = modifier
            .scale(buttonScale)
            .clip(shape)
            .background(baseBgColor, shape)
            .border(
                width = if (isPressing || showCheckCompleted) 1.5.dp else 1.dp,
                color = borderColor,
                shape = shape
            )
            .pointerInput(label) {
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial
                    )
                    // Consume immediately on Initial pass so the parent Card's combinedClickable
                    // never triggers multi-selection when holding this contribution button.
                    down.consume()

                    if (showCheckCompleted) return@awaitEachGesture

                    isPressing = true
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    var completedInGesture = false

                    val holdJob = scope.launch {
                        holdProgress.snapTo(0f)
                        holdProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(
                                durationMillis = 1280,
                                easing = CubicBezierEasing(0.24f, 0.08f, 0.28f, 1.0f)
                            )
                        )
                        if (holdProgress.value >= 0.99f) {
                            completedInGesture = true
                            isPressing = false
                            showCheckCompleted = true
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            LongPressSuccessBurstController.trigger(
                                accentColor = if (isDeliverPaymentStyle) deliverBlue else Color(0xFF10B981),
                                label = completedLabel
                            )
                            currentOnConfirmed()
                        }
                    }

                    var pointerActive = true
                    while (pointerActive) {
                        val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id }
                            ?: event.changes.firstOrNull()

                        if (change == null || !change.pressed) {
                            change?.consume()
                            pointerActive = false
                        } else {
                            change.consume()
                            val pos = change.position
                            val outOfBounds = pos.x < -24f ||
                                pos.x > size.width + 24f ||
                                pos.y < -24f ||
                                pos.y > size.height + 24f
                            if (outOfBounds) {
                                pointerActive = false
                            }
                        }
                    }

                    isPressing = false
                    if (!completedInGesture && !showCheckCompleted) {
                        holdJob.cancel()
                        scope.launch {
                            holdProgress.animateTo(
                                targetValue = 0f,
                                animationSpec = tween(
                                    durationMillis = 340,
                                    easing = FastOutSlowInEasing
                                )
                            )
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // Animated dual-layer liquid wave flowing smoothly from left to right
        val progress = holdProgress.value.coerceIn(0f, 1f)
        if (progress > 0.001f && !showCheckCompleted) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) return@Canvas

                // Gentle horizontal swell with low vertical frequency so the curve stays soft and sleek
                val maxAmplitude = (w * 0.042f).coerceIn(4.dp.toPx(), 8.dp.toPx())
                val envelope = kotlin.math.sin(progress.toDouble() * kotlin.math.PI)
                    .toFloat()
                    .coerceIn(0f, 1f)
                val frontAmp = maxAmplitude * envelope
                val backAmp = maxAmplitude * 0.85f * envelope
                // Start cleanly off the left edge at progress=0 and completely cover the right edge at progress=1
                val baseX = (-maxAmplitude * 1.1f) + progress * (w + maxAmplitude * 2.2f)
                val stepPx = (h / 40f).coerceIn(1.5f, 3f)
                val gradientEndX = (baseX + maxAmplitude * 1.5f).coerceIn(1f, w)

                // Back translucent wave slightly ahead for soft layered depth
                val backPath = Path().apply {
                    val backStartX = baseX + (frontAmp * 0.48f) +
                        kotlin.math.sin((-wavePhase * 0.65f + 1.25f).toDouble()).toFloat() * backAmp
                    moveTo(0f, 0f)
                    lineTo(backStartX, 0f)
                    var y = 0f
                    while (y < h) {
                        val nextY = (y + stepPx).coerceAtMost(h)
                        val normY = nextY / h
                        val angle = normY * 2.0 * kotlin.math.PI * 0.50 - (wavePhase * 0.65f) + 1.25f
                        val x = baseX + (frontAmp * 0.48f) + kotlin.math.sin(angle).toFloat() * backAmp
                        lineTo(x, nextY)
                        y = nextY
                    }
                    lineTo(0f, h)
                    close()
                }
                drawPath(
                    path = backPath,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            fillOverlayColor.copy(alpha = 0.56f),
                            fillOverlayColor.copy(alpha = 0.28f)
                        ),
                        startX = 0f,
                        endX = gradientEndX
                    )
                )

                // Front primary liquid wave with a single gentle S-curve undulation + soft sheen
                val frontPath = Path()
                val crestPath = Path()
                var y = 0f
                var firstPoint = true
                while (y <= h) {
                    val sampleY = y.coerceAtMost(h)
                    val normY = sampleY / h
                    val primaryWave = kotlin.math.sin(
                        normY * 2.0 * kotlin.math.PI * 0.62 + wavePhase.toDouble()
                    ).toFloat()
                    val x = baseX + primaryWave * frontAmp
                    if (firstPoint) {
                        frontPath.moveTo(0f, 0f)
                        frontPath.lineTo(x, sampleY)
                        crestPath.moveTo(x, sampleY)
                        firstPoint = false
                    } else {
                        frontPath.lineTo(x, sampleY)
                        crestPath.lineTo(x, sampleY)
                    }
                    if (sampleY >= h) break
                    y += stepPx
                }
                frontPath.lineTo(0f, h)
                frontPath.close()

                drawPath(
                    path = frontPath,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            fillOverlayColor,
                            fillOverlayColor.copy(alpha = 0.90f)
                        ),
                        startX = 0f,
                        endX = gradientEndX
                    )
                )

                if (envelope > 0.06f) {
                    drawPath(
                        path = crestPath,
                        color = Color.White.copy(alpha = 0.34f * envelope),
                        style = Stroke(
                            width = 1.25.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }
            }
        }

        // Foreground label & animated check state
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showCheckCompleted) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier
                        .size(16.dp)
                        .scale(checkPopScale)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = completedLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = activeHoldContentColor,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = activeHoldContentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun TrafficLightWeekRow(
    indicators: List<DayTrafficLightIndicator>,
    planId: String,
    planStartDayMillis: Long = 0L,
    todayStartDayMillis: Long = PaymentPlan.startOfDayMillis(System.currentTimeMillis()),
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("traffic_light_row_$planId"),
        shape = RoundedCornerShape(12.dp),
        color = if (isDarkThemeActive) Color(0xFF0F172A) else Color(0xFFF8FAFC),
        border = BorderStroke(
            width = 1.dp,
            color = if (isDarkThemeActive) Color(0xFF1E293B) else Color(0xFFE2E8F0)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            indicators.forEach { dayIndicator ->
                val isGreen = dayIndicator.status == TrafficLightStatus.GREEN
                val isNonWorking = dayIndicator.status == TrafficLightStatus.NON_WORKING
                val isInactiveDay = (planStartDayMillis > 0L && dayIndicator.dateMillis < planStartDayMillis) ||
                    dayIndicator.dateMillis > todayStartDayMillis

                val dotColor = when {
                    isGreen -> TrafficGreen
                    isNonWorking -> Color(0xFFF59E0B).copy(alpha = 0.22f)
                    dayIndicator.isToday && !isInactiveDay -> TrafficAmber
                    isInactiveDay -> TrafficInactiveDot
                    else -> TrafficRed
                }
                val initial = dayIndicator.shortLabel.firstOrNull()?.uppercaseChar()?.toString() ?: ""

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.testTag("traffic_light_${planId}_${dayIndicator.shortLabel}")
                ) {
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isNonWorking) {
                            Color(0xFFD97706)
                        } else if (isDarkThemeActive) {
                            Color(0xFF94A3B8)
                        } else {
                            Color(0xFF64748B)
                        }
                    )
                    if (isNonWorking) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                                .border(1.25.dp, Color(0xFFF59E0B), CircleShape)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(6.dp)
                                    .height(1.5.dp)
                                    .background(Color(0xFFD97706))
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Full-screen detailed view for a Payment Plan.
 * Opens immediately when a new plan is created or when an account card is selected in the main list.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentPlanDetailScreen(
    planUi: PaymentPlanUiModel,
    availableAccounts: List<FinancialAccountUiModel> = emptyList(),
    onBack: () -> Unit,
    onApplyRecommendedContribution: (status: ContributionStatus, accountId: String, accountName: String) -> Unit,
    onAddCustomContribution: (amount: Double, dateMillis: Long, note: String, status: ContributionStatus, accountId: String, accountName: String) -> Unit,
    onUpdateContribution: (contribution: PaymentContribution, newAmount: Double, newDateMillis: Long, newNote: String, newStatus: ContributionStatus, newAccountId: String, newAccountName: String, newEmployeeId: String?) -> Unit,
    onToggleContributionStatus: (contribution: PaymentContribution) -> Unit = {},
    onDeliverEnCajaPayments: () -> Unit = {},
    onTransferPlanFunds: (fromAccountId: String, toAccount: FinancialAccount, amount: Double, note: String) -> Unit = { _, _, _, _ -> },
    onDeliverPartialFunds: (sourceAccountId: String?, amount: Double, note: String) -> Unit = { _, _, _ -> },
    onDeleteContribution: (contribution: PaymentContribution) -> Unit,
    onUpdatePlanDetails: (newStartDateMillis: Long, newDueDateMillis: Long, newTotalAmount: Double, newMinimumContributionAmount: Double, newFlexibleFrequency: FlexiblePaymentFrequency, newFlexibleWeekStartDayOfWeek: Int?) -> Unit = { _, _, _, _, _, _ -> },
    onDeferInstallment: (subsequentPlans: List<PaymentPlanUiModel>, weeksToDefer: Int, interestPercent: Double, shiftSubsequentPlans: Boolean) -> Unit = { _, _, _, _ -> },
    onMarkPlanAsPaid: () -> Unit = {},
    onDeletePlan: () -> Unit,
    onDeleteSeriesPlans: (List<PaymentPlanUiModel>) -> Unit = { onDeletePlan() },
    onRenameSeriesPlans: (List<PaymentPlanUiModel>, String) -> Unit = { _, _ -> },
    allPlans: List<PaymentPlanUiModel> = emptyList(),
    onSelectInstallmentPlan: (PaymentPlanUiModel) -> Unit = {},
    receipt: PaymentPlanReceipt? = null,
    isLoadingReceipt: Boolean = false,
    receiptError: String? = null,
    isUploadingReceipt: Boolean = false,
    onLoadReceipt: (forceRefresh: Boolean) -> Unit = {},
    onAttachOrReplaceReceipt: () -> Unit = {},
    onShareReceipt: (PaymentPlanReceipt) -> Unit = {},
    showTrafficLightChart: Boolean = true,
    nonWorkingDateKeys: Set<String> = emptySet(),
    employees: List<EmployeeRecord> = emptyList(),
    payrollRecords: List<PayrollRecord> = emptyList(),
    onSavePayrollRecord: (PayrollRecord, Boolean) -> Unit = { _, _ -> },
    onRecordPayrollMovement: (
        year: Long,
        weekOfYear: Long,
        amount: Double,
        dateMillis: Long,
        concept: String,
        movementType: PaymentContribution.PayrollMovementType,
        employee: EmployeeRecord?,
        status: ContributionStatus,
        preferredPlanId: String,
        logAsExpense: Boolean,
        accountId: String?,
        accountName: String?
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _ -> },
    readyPlansForFolderPicker: List<ReadyPlanForLoanUiModel> = emptyList(),
    onUpdatePlanWalletFolderSlot: (planUi: PaymentPlanUiModel, folderSlot: String) -> Unit = { _, _ -> },
    onUpdatePlansWalletFolderSlot: (plans: List<PaymentPlanUiModel>, folderSlot: String, groupLabel: String) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    var showGlobalRecurringPlanView by rememberSaveable(planUi.plan.id) { mutableStateOf(false) }
    var showRenameSeriesFromDetailDialog by rememberSaveable(planUi.plan.id) { mutableStateOf(false) }
    var showReceiptViewer by rememberSaveable(planUi.plan.id) { mutableStateOf(false) }

    val detailView = LocalView.current
    val detailKeyboardController = LocalSoftwareKeyboardController.current
    val detailFocusManager = LocalFocusManager.current

    BackHandler {
        if (isSoftKeyboardCurrentlyVisible(detailView)) {
            dismissSoftKeyboardNow(
                view = detailView,
                keyboardController = detailKeyboardController,
                focusManager = detailFocusManager
            )
        } else if (showGlobalRecurringPlanView) {
            showGlobalRecurringPlanView = false
        } else {
            onBack()
        }
    }
    KeyboardDismissOnBackHandler()

    val plan = planUi.plan
    val detailContext = LocalContext.current
    val customReadyGroups by ReadyAccountGroupStore.observeCustomGroups(detailContext).collectAsStateWithLifecycle()
    val resolvedFolderInfo = remember(plan, allPlans, customReadyGroups) {
        resolveEffectiveContributionFolder(
            plan = plan,
            allPlans = allPlans,
            customGroupLabels = customReadyGroups
        )
    }
    var showContributionFolderPicker by rememberSaveable(planUi.plan.id) { mutableStateOf(false) }

    if (showContributionFolderPicker) {
        val targetGroupLabel = resolvedFolderInfo.groupLabel
        val targetGroupPlans = remember(planUi, allPlans, targetGroupLabel, customReadyGroups) {
            if (targetGroupLabel == null) {
                listOf(planUi)
            } else {
                val source = if (allPlans.any { it.plan.id == plan.id }) allPlans else (allPlans + planUi)
                source.filter { candidate ->
                    !candidate.isMarkedAsPaid &&
                        candidate.plan.status != PaymentPlanStatus.PAID.name &&
                        PaymentPlan.resolveReadyAccountGroupLabel(
                            name = candidate.plan.name,
                            displayLabel = candidate.plan.displayLabel,
                            customGroupLabels = customReadyGroups
                        ).equals(targetGroupLabel, ignoreCase = true)
                }.ifEmpty { listOf(planUi) }
            }
        }
        val pickerTarget = FolderSlotPickerTarget.ContributionPlanTarget(
            title = if (targetGroupLabel != null) {
                "$targetGroupLabel (${targetGroupPlans.size} ${if (targetGroupPlans.size == 1) "cuenta" else "cuentas"})"
            } else {
                plan.displayLabel.ifBlank { plan.name }.replace(" & [", " [")
            },
            availableAmount = if (targetGroupLabel != null) {
                targetGroupPlans.sumOf { it.enCajaAmount.takeIf { amt -> amt > 0.009 } ?: it.plan.totalAmount }
            } else {
                planUi.enCajaAmount.takeIf { it > 0.009 } ?: plan.totalAmount
            },
            currentSlot = resolvedFolderInfo.folderSlot,
            excludedPlanIds = targetGroupPlans.map { it.plan.id }.toSet()
        )
        WalletFolderSlotPickerDialog(
            target = pickerTarget,
            allReadyPlans = readyPlansForFolderPicker,
            customGroupLabels = customReadyGroups,
            onSelectSlot = { selectedSlot ->
                if (targetGroupLabel != null) {
                    onUpdatePlansWalletFolderSlot(targetGroupPlans, selectedSlot, targetGroupLabel)
                } else {
                    onUpdatePlanWalletFolderSlot(planUi, selectedSlot)
                }
                showContributionFolderPicker = false
            },
            onDismiss = { showContributionFolderPicker = false }
        )
    }

    val basePlanName = remember(plan.name, plan.displayLabel) {
        extractRecurringBasePlanName(plan)
    }
    val isMultiInstallmentBracket = remember(plan.name, plan.displayLabel) {
        hasMultiInstallmentBracket(plan)
    }
    val sameGroupPlansCount = remember(plan.id, plan.groupId, allPlans) {
        if (plan.groupId.isBlank()) {
            1
        } else {
            allPlans.count { it.plan.groupId == plan.groupId }
        }
    }
    val isRecurringOrInstallmentPlan = remember(
        plan.isRecurring,
        plan.totalInstallments,
        plan.installmentNumber,
        isMultiInstallmentBracket,
        sameGroupPlansCount
    ) {
        plan.isRecurring ||
            plan.totalInstallments > 1L ||
            plan.installmentNumber > 1L ||
            isMultiInstallmentBracket ||
            sameGroupPlansCount > 1
    }
    val relatedSeriesPlans = remember(plan.id, plan.groupId, basePlanName, allPlans, planUi, isRecurringOrInstallmentPlan) {
        if (!isRecurringOrInstallmentPlan) {
            listOf(planUi)
        } else {
            val sourceList = if (allPlans.any { it.plan.id == plan.id }) allPlans else (allPlans + planUi)
            sourceList
                .filter { candidate ->
                    val sameGroup = plan.groupId.isNotBlank() && candidate.plan.groupId == plan.groupId
                    val candidateIsRecurring = candidate.plan.isRecurring ||
                        candidate.plan.totalInstallments > 1L ||
                        candidate.plan.installmentNumber > 1L ||
                        hasMultiInstallmentBracket(candidate.plan)
                    val sameBaseName = candidateIsRecurring && extractRecurringBasePlanName(candidate.plan)
                        .equals(basePlanName, ignoreCase = true)
                    sameGroup || sameBaseName
                }
                .distinctBy { it.plan.id }
                .sortedWith(
                    compareBy<PaymentPlanUiModel>(
                        { extractInstallmentIndex(it.plan) },
                        { it.plan.dueDateMillis },
                        { it.plan.startDateMillis }
                    )
                )
        }
    }

    if (showGlobalRecurringPlanView && isRecurringOrInstallmentPlan) {
        val targetSeries = relatedSeriesPlans.ifEmpty { listOf(planUi) }
        RecurringGlobalPlanCardScreen(
            basePlanName = basePlanName,
            currentPlanId = plan.id,
            seriesPlans = targetSeries,
            onBack = { showGlobalRecurringPlanView = false },
            onSelectInstallment = { targetPlan ->
                showGlobalRecurringPlanView = false
                if (targetPlan.plan.id != plan.id) {
                    onSelectInstallmentPlan(targetPlan)
                }
            },
            onRenameGlobalSeries = { newBaseName ->
                onRenameSeriesPlans(targetSeries, newBaseName)
            },
            onDeleteGlobalSeries = {
                showGlobalRecurringPlanView = false
                onDeleteSeriesPlans(targetSeries)
            },
            modifier = modifier
        )
        return
    }

    // Only switch to read-only informative card style when the payment plan has been explicitly marked as Paid ("Marcar como pagado").
    // If all contributions are covered (planUi.isCompleted) but the user has not yet marked it as paid,
    // keep the card interactive and editable so modifications can still be made.
    val isFullyCompleted = planUi.isMarkedAsPaid
    val hasFullContributions = planUi.isCompleted ||
        planUi.remainingAmount <= 0.009 ||
        (plan.totalAmount > 0.0 && planUi.paidAmount >= plan.totalAmount - 0.009)

    var customAmountText by rememberSaveable(plan.id) { mutableStateOf("") }
    var customNoteText by rememberSaveable(plan.id) { mutableStateOf("") }
    var customDateMillis by rememberSaveable(plan.id) { mutableLongStateOf(System.currentTimeMillis()) }
    var showCustomDatePicker by remember { mutableStateOf(false) }

    val defaultStatusForPlan = remember(plan.id, plan.name, plan.displayLabel) {
        plan.defaultContributionStatus()
    }
    var selectedContributionStatusName by rememberSaveable(plan.id) {
        mutableStateOf(defaultStatusForPlan.name)
    }
    val selectedContributionStatus = remember(selectedContributionStatusName) {
        runCatching { ContributionStatus.valueOf(selectedContributionStatusName) }
            .getOrDefault(defaultStatusForPlan)
    }

    val effectiveAccountOptions = remember(availableAccounts, plan.userId) {
        if (availableAccounts.isNotEmpty()) {
            availableAccounts.map { it.account }
        } else {
            FinancialAccount.defaultPresetAccounts(plan.userId)
        }
    }
    val defaultAccountForPlan = remember(plan.id, planUi.contributions, effectiveAccountOptions) {
        val lastEnCajaId = planUi.contributions.firstOrNull {
            it.contributionStatus == ContributionStatus.EN_CAJA &&
                it.accountId.isNotBlank() &&
                !it.accountId.equals(PaymentContribution.DIRECT_PAID_ACCOUNT_ID, ignoreCase = true)
        }?.accountId
        effectiveAccountOptions.find { it.id == lastEnCajaId }
            ?: effectiveAccountOptions.firstOrNull()
            ?: FinancialAccount(
                id = PaymentContribution.DEFAULT_CASH_ACCOUNT_ID,
                userId = plan.userId,
                name = PaymentContribution.DEFAULT_CASH_ACCOUNT_NAME
            )
    }
    var selectedAccountId by rememberSaveable(plan.id) {
        mutableStateOf(defaultAccountForPlan.id)
    }
    val selectedAccount = remember(selectedAccountId, effectiveAccountOptions, defaultAccountForPlan) {
        effectiveAccountOptions.find { it.id == selectedAccountId } ?: defaultAccountForPlan
    }

    var selectedContributionForEdit by remember { mutableStateOf<PaymentContribution?>(null) }
    var showEditPlanDetailsDialog by remember { mutableStateOf(false) }
    var showDeferInstallmentDialog by remember { mutableStateOf(false) }
    var showDeletePlanConfirmation by remember { mutableStateOf(false) }
    var activeContributionPanel by rememberSaveable(plan.id) { mutableStateOf("NONE") }
    var showPayrollExtraControls by rememberSaveable(plan.id) { mutableStateOf(false) }
    var selectedPayrollEmployeeRow by remember { mutableStateOf<EmployeePayrollPlanRow?>(null) }
    var transferDialogOriginAccountId by remember { mutableStateOf<String?>(null) }
    var showDeliverFundsDialog by remember { mutableStateOf(false) }
    var deliverDialogInitialSourceId by remember { mutableStateOf<String?>(null) }

    val detailAccountBreakdown = remember(planUi.contributions, effectiveAccountOptions) {
        buildPaymentAccountLocationBreakdown(
            contributions = planUi.contributions,
            accountOptions = effectiveAccountOptions
        )
    }

    transferDialogOriginAccountId?.let { originAccId ->
        if (!isFullyCompleted && detailAccountBreakdown.isNotEmpty()) {
            TransferPlanFundsDialog(
                planLabel = plan.displayLabel.ifBlank { plan.name }.replace(" & [", " ["),
                locationBreakdown = detailAccountBreakdown,
                availableAccounts = effectiveAccountOptions,
                initialFromAccountId = originAccId,
                onDismiss = { transferDialogOriginAccountId = null },
                onConfirmTransfer = { fromId, toAcc, amount, note ->
                    onTransferPlanFunds(fromId, toAcc, amount, note)
                    transferDialogOriginAccountId = null
                }
            )
        }
    }

    if (showDeliverFundsDialog && !isFullyCompleted && detailAccountBreakdown.isNotEmpty()) {
        DeliverPlanFundsDialog(
            planLabel = plan.displayLabel.ifBlank { plan.name }.replace(" & [", " ["),
            locationBreakdown = detailAccountBreakdown,
            currentPagadoAmount = planUi.pagadoAmount,
            walletFolderSlot = plan.normalizedWalletFolderSlot,
            initialSourceAccountId = deliverDialogInitialSourceId,
            onDismiss = {
                showDeliverFundsDialog = false
                deliverDialogInitialSourceId = null
            },
            onConfirmDeliver = { sourceAccId, amount, note ->
                onDeliverPartialFunds(sourceAccId, amount, note)
                showDeliverFundsDialog = false
                deliverDialogInitialSourceId = null
            }
        )
    }

    val payrollWeekPair = remember(planUi.plan.id, planUi.plan.name, planUi.plan.displayLabel, planUi.dueYear, planUi.dueWeekOfYear, planUi.plan.dueDateMillis) {
        LedgerViewModel.resolvePayrollPlanYearAndWeek(planUi)
    }
    val isPayrollPlan = payrollWeekPair != null
    val payrollEmployeeRows = remember(planUi, employees, payrollRecords, payrollWeekPair) {
        if (payrollWeekPair != null) {
            LedgerViewModel.computePayrollPlanEmployeeRows(
                planUi = planUi,
                employees = employees,
                payrollRecords = payrollRecords
            )
        } else {
            emptyList()
        }
    }

    selectedPayrollEmployeeRow?.let { empRow ->
        PayrollPlanEmployeeActionDialog(
            planUi = planUi,
            row = empRow,
            availableAccounts = effectiveAccountOptions,
            resolvedFolderInfo = resolvedFolderInfo,
            onAssignOrChangeFolder = { showContributionFolderPicker = true },
            onDismiss = { selectedPayrollEmployeeRow = null },
            onLiquidateEmployee = { record ->
                onSavePayrollRecord(record, true)
                selectedPayrollEmployeeRow = null
            },
            onRecordEmployeeAbono = { amount, dateMillis, status, note, accountId, accountName ->
                onRecordPayrollMovement(
                    empRow.year,
                    empRow.weekOfYear,
                    amount,
                    dateMillis,
                    note,
                    PaymentContribution.PayrollMovementType.ABONO,
                    empRow.employee,
                    status,
                    plan.id,
                    status == ContributionStatus.PAGADO,
                    accountId,
                    accountName
                )
                selectedPayrollEmployeeRow = null
            }
        )
    }

    if (showCustomDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = PaymentPlan.localMillisToUtcPickerMillis(customDateMillis)
        )
        DatePickerDialog(
            onDismissRequest = { showCustomDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let {
                            customDateMillis = PaymentPlan.utcPickerMillisToLocalNoonMillis(it)
                        }
                        showCustomDatePicker = false
                    }
                ) {
                    Text("Aceptar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDatePicker = false }) {
                    Text("Cancelar")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    selectedContributionForEdit?.let { contrib ->
        EditContributionDialog(
            contribution = contrib,
            availableAccounts = effectiveAccountOptions,
            payrollEmployees = if (isPayrollPlan) payrollEmployeeRows.map { it.employee } else emptyList(),
            onDismiss = { selectedContributionForEdit = null },
            onSave = { newAmount, newDate, newNote, newStatus, newAccountId, newAccountName, newEmployeeId ->
                onUpdateContribution(
                    contrib,
                    newAmount,
                    newDate,
                    newNote,
                    newStatus,
                    newAccountId,
                    newAccountName,
                    newEmployeeId
                )
                selectedContributionForEdit = null
            },
            onDelete = {
                onDeleteContribution(contrib)
                selectedContributionForEdit = null
            }
        )
    }

    if (showRenameSeriesFromDetailDialog) {
        val targetSeries = relatedSeriesPlans.ifEmpty { listOf(planUi) }
        RenameRecurringSeriesDialog(
            currentBaseName = basePlanName,
            seriesPlans = targetSeries,
            onDismiss = { showRenameSeriesFromDetailDialog = false },
            onConfirmRename = { newBaseName ->
                showRenameSeriesFromDetailDialog = false
                onRenameSeriesPlans(targetSeries, newBaseName)
            }
        )
    }

    if (!isFullyCompleted) {
        if (showEditPlanDetailsDialog) {
            EditPaymentPlanDialog(
                plan = plan,
                nonWorkingDateKeys = nonWorkingDateKeys,
                seriesCount = relatedSeriesPlans.size.coerceAtLeast(1),
                onOpenRenameSeries = {
                    showEditPlanDetailsDialog = false
                    showRenameSeriesFromDetailDialog = true
                },
                onDismiss = { showEditPlanDetailsDialog = false },
                onSave = { newStartMillis, newDueMillis, newTotalAmount, newMinContributionAmount, newFlexFreq, newWeekStartDay ->
                    onUpdatePlanDetails(
                        newStartMillis,
                        newDueMillis,
                        newTotalAmount,
                        newMinContributionAmount,
                        newFlexFreq,
                        newWeekStartDay
                    )
                    showEditPlanDetailsDialog = false
                }
            )
        }
        if (showDeferInstallmentDialog) {
            val targetIdxInSeries = remember(relatedSeriesPlans, plan.id) {
                relatedSeriesPlans.indexOfFirst { it.plan.id == plan.id }
            }
            val subsequentUnpaidSeriesPlans = remember(relatedSeriesPlans, targetIdxInSeries) {
                if (targetIdxInSeries >= 0) {
                    relatedSeriesPlans
                        .drop(targetIdxInSeries + 1)
                        .filter { !it.isMarkedAsPaid && it.plan.status != PaymentPlanStatus.PAID.name }
                } else {
                    emptyList()
                }
            }
            DeferPaymentPlanDialog(
                targetPlanUi = planUi,
                subsequentUnpaidPlans = subsequentUnpaidSeriesPlans,
                onConfirm = { weeksToDefer, interestPercent, shiftSubsequent ->
                    showDeferInstallmentDialog = false
                    onDeferInstallment(
                        subsequentUnpaidSeriesPlans,
                        weeksToDefer,
                        interestPercent,
                        shiftSubsequent
                    )
                },
                onDismiss = { showDeferInstallmentDialog = false }
            )
        }
    }

    if (showDeletePlanConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeletePlanConfirmation = false },
            title = {
                Text(
                    text = "Confirmar eliminación",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text("¿Estás seguro de que deseas eliminar el plan '${plan.displayLabel}' y todo su historial de aportes? Esta acción no se puede deshacer.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeletePlanConfirmation = false
                        onDeletePlan()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_plan_btn")
                ) {
                    Text("Sí, eliminar plan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeletePlanConfirmation = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    val progress = if (plan.totalAmount > 0.0) {
        (planUi.paidAmount / plan.totalAmount).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }

    val isFlexMinPlan = plan.isFlexibleMinimumPlan
    val flexMinAmount = remember(plan.groupId) { plan.minimumContributionAmount.coerceAtLeast(1.0) }
    val todayStartMillis = remember { PaymentPlan.startOfDayMillis(System.currentTimeMillis()) }
    val dueStartMillis = remember(plan.dueDateMillis) { PaymentPlan.startOfDayMillis(plan.dueDateMillis) }
    val isDetailOverdue = !isFlexMinPlan && dueStartMillis < todayStartMillis && !hasFullContributions && !planUi.isMarkedAsPaid

    val frequencyLabel = remember(plan.frequency, plan.isRecurring, isFlexMinPlan, flexMinAmount, planUi.flexiblePaymentFrequency) {
        when {
            isFlexMinPlan -> {
                val freqSuffix = if (planUi.flexiblePaymentFrequency != FlexiblePaymentFrequency.NONE) {
                    " • ${planUi.flexiblePaymentFrequency.shortLabel}"
                } else {
                    ""
                }
                "Abono libre$freqSuffix • Mínimo $${formatAmount(flexMinAmount)}"
            }
            !plan.isRecurring -> "Pago único"
            else -> runCatching { PaymentPlanFrequency.valueOf(plan.frequency).label }.getOrDefault("Recurrente")
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("payment_plan_detail_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 48.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Header Row with Back & Delete Plan actions
            item(key = "detail_top_bar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("detail_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Volver a Plan de Pagos"
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Column {
                            Text(
                                text = "Detalle del Plan de Pago",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = frequencyLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!isFullyCompleted && !isFlexMinPlan) {
                            IconButton(
                                onClick = { showDeferInstallmentDialog = true },
                                modifier = Modifier.testTag("defer_plan_top_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreTime,
                                    contentDescription = "Aplazar pago 1 semana",
                                    tint = Color(0xFFF59E0B)
                                )
                            }
                        }
                        if (!isFullyCompleted) {
                            IconButton(
                                onClick = { showEditPlanDetailsDialog = true },
                                modifier = Modifier.testTag("edit_plan_top_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Editar fechas y monto del plan",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        IconButton(
                            onClick = { showDeletePlanConfirmation = true },
                            modifier = Modifier.testTag("delete_plan_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Eliminar plan de pago",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            // Main Redesigned Executive Hero Account Overview Card
            item(key = "detail_overview_card") {
                val detailOverdueTokens = rememberOverduePaletteTokens(OverdueHighlightPalette.CRIMSON_PULSE)

                val themePreset = LocalFinFlowThemePreset.current
                val heroBrush = when {
                    isDetailOverdue -> Brush.linearGradient(
                        colors = listOf(
                            detailOverdueTokens.heroGradientStart,
                            detailOverdueTokens.heroGradientEnd
                        )
                    )
                    isFullyCompleted || hasFullContributions -> Brush.linearGradient(
                        colors = listOf(Color(0xFF065F46), Color(0xFF0F766E))
                    )
                    else -> Brush.linearGradient(colors = themePreset.incomeHeroGradient)
                }
                val heroBorderColor = when {
                    isDetailOverdue -> detailOverdueTokens.accent.copy(alpha = 0.65f)
                    isFullyCompleted || hasFullContributions -> Color(0xFF34D399).copy(alpha = 0.55f)
                    else -> Color.White.copy(alpha = 0.16f)
                }
                val ringAccent = when {
                    isDetailOverdue -> detailOverdueTokens.accentSecondary
                    isFullyCompleted || hasFullContributions -> Color(0xFF34D399)
                    else -> Color(0xFF38BDF8)
                }
                val progressPercent = (progress * 100f).toInt().coerceIn(0, 100)

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    border = BorderStroke(1.2.dp, heroBorderColor),
                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(heroBrush)
                            .padding(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isFlexMinPlan) {
                                        plan.name.ifBlank { plan.displayLabel }
                                    } else {
                                        plan.displayLabel
                                            .ifBlank {
                                                if (plan.isRecurring && plan.totalInstallments > 1L) {
                                                    PaymentPlan.formatInstallmentLabel(
                                                        plan.name,
                                                        plan.installmentNumber.toInt(),
                                                        plan.totalInstallments.toInt()
                                                    )
                                                } else {
                                                    plan.name
                                                }
                                            }
                                            .replace(" & [", " [")
                                    },
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                if (isRecurringOrInstallmentPlan && !isFlexMinPlan) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { showGlobalRecurringPlanView = true }
                                            .testTag("open_global_recurring_plan_btn"),
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color.White.copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.EventRepeat,
                                                contentDescription = "Ver plan global $basePlanName",
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = basePlanName,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Icon(
                                                imageVector = Icons.Default.ChevronRight,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            when {
                                isFullyCompleted -> {
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .testTag("completed_info_badge"),
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFF10B981).copy(alpha = 0.26f),
                                        border = BorderStroke(1.dp, Color(0xFF6EE7B7).copy(alpha = 0.65f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = "Liquidado",
                                                tint = Color(0xFFA7F3D0),
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Pagado",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                                hasFullContributions -> {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFF10B981).copy(alpha = 0.26f),
                                        border = BorderStroke(1.dp, Color(0xFF6EE7B7).copy(alpha = 0.65f))
                                    ) {
                                        Text(
                                            text = "Meta cumplida",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                                isDetailOverdue -> {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color.White.copy(alpha = 0.18f),
                                        border = BorderStroke(1.dp, detailOverdueTokens.accentSecondary.copy(alpha = 0.75f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Warning,
                                                contentDescription = "Pago vencido",
                                                tint = Color.White,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = "Vencido",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        val detailDueLabel = remember(plan.dueDateMillis, todayStartMillis) {
                            formatPlanDueLabel(plan.dueDateMillis, todayStartMillis) {
                                "Vence: ${formatReadableDate(plan.dueDateMillis)} (${dayOfWeekSpanishName(plan.dueDateMillis)})"
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isDetailOverdue) {
                                detailOverdueTokens.accent.copy(alpha = 0.26f)
                            } else {
                                Color.White.copy(alpha = 0.12f)
                            },
                            border = if (isDetailOverdue) {
                                BorderStroke(1.dp, detailOverdueTokens.accentSecondary.copy(alpha = 0.65f))
                            } else {
                                null
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isDetailOverdue) {
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                Text(
                                    text = when {
                                        isFlexMinPlan -> {
                                            val freqText = if (planUi.flexiblePaymentFrequency != FlexiblePaymentFrequency.NONE) {
                                                " (${planUi.flexiblePaymentFrequency.shortLabel})"
                                            } else {
                                                ""
                                            }
                                            "Abono mínimo $${formatAmount(flexMinAmount)}$freqText • Libre"
                                        }
                                        isDetailOverdue -> "VENCIDO EL ${formatShortDueDayMonth(plan.dueDateMillis).uppercase(Locale.ROOT)}"
                                        else -> detailDueLabel
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isDetailOverdue) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = Color.White
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        // Centerpiece Circular Progress Ring + Key Financial Figures
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            PaymentProgressRing(
                                progress = if (hasFullContributions) 1f else progress,
                                ringColor = ringAccent,
                                trackColor = Color.White.copy(alpha = 0.18f),
                                centerLabel = if (hasFullContributions) "100%" else "$progressPercent%",
                                centerSubLabel = "avance",
                                labelColor = Color.White,
                                size = 86.dp,
                                strokeWidth = 8.dp
                            )

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val showPendingEnCajaOnly = hasFullContributions &&
                                    !isFullyCompleted &&
                                    planUi.pagadoAmount > 0.009 &&
                                    planUi.enCajaAmount > 0.009
                                Column {
                                    Text(
                                        text = when {
                                            showPendingEnCajaOnly -> "PENDIENTE EN CAJA"
                                            hasFullContributions -> "TOTAL LIQUIDADO"
                                            else -> "RESTANTE POR REUNIR"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        letterSpacing = 0.6.sp,
                                        color = Color.White.copy(alpha = 0.78f)
                                    )
                                    Text(
                                        text = "$${formatAmount(
                                            when {
                                                showPendingEnCajaOnly -> planUi.enCajaAmount
                                                hasFullContributions -> plan.totalAmount
                                                else -> planUi.remainingAmount
                                            }
                                        )}",
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "META TOTAL",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.70f),
                                            fontSize = 10.sp
                                        )
                                        Text(
                                            text = "$${formatAmount(plan.totalAmount)}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "APORTADO",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.70f),
                                            fontSize = 10.sp
                                        )
                                        Text(
                                            text = "$${formatAmount(planUi.paidAmount)}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFF6EE7B7)
                                        )
                                    }
                                }
                            }
                        }

                        if (!hasFullContributions) {
                            Spacer(modifier = Modifier.height(14.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color.Black.copy(alpha = 0.22f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Savings,
                                            contentDescription = null,
                                            tint = Color(0xFF34D399),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column {
                                            Text(
                                                text = "EN CAJA",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.72f),
                                                fontSize = 10.sp
                                            )
                                            Text(
                                                text = "$${formatAmount(planUi.enCajaAmount)}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color(0xFF6EE7B7)
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color.Black.copy(alpha = 0.22f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = Color(0xFF93C5FD),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column {
                                            Text(
                                                text = "PAGADO",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.72f),
                                                fontSize = 10.sp
                                            )
                                            Text(
                                                text = "$${formatAmount(planUi.pagadoAmount)}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color(0xFFBFDBFE)
                                            )
                                        }
                                    }
                                }
                            }

                            if (detailAccountBreakdown.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                DetailOverviewAccountBreakdownSection(
                                    items = detailAccountBreakdown,
                                    canTransfer = !isFullyCompleted && effectiveAccountOptions.size > 1,
                                    onTransferClick = if (!isFullyCompleted) {
                                        { fromAccId -> transferDialogOriginAccountId = fromAccId }
                                    } else null,
                                    onDeliverFundsClick = if (!isFullyCompleted) {
                                        { srcAccId ->
                                            deliverDialogInitialSourceId = srcAccId
                                            showDeliverFundsDialog = true
                                        }
                                    } else null
                                )
                            }

                            if (showTrafficLightChart && !isFlexMinPlan && !isDetailOverdue) {
                                Spacer(modifier = Modifier.height(12.dp))

                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Box(modifier = Modifier.padding(12.dp)) {
                                        TrafficLightWeekRow(
                                            indicators = planUi.trafficLightIndicators,
                                            planId = "detail_${plan.id}"
                                        )
                                    }
                                }
                            } else if (isDetailOverdue) {
                                Spacer(modifier = Modifier.height(14.dp))
                                LongPressMarkAsPaidButton(
                                    onMarkAsPaid = onMarkPlanAsPaid,
                                    label = "Liquidar ahora",
                                    isOverdueStyle = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("detail_settle_overdue_btn")
                                )
                            }
                        } else if (detailAccountBreakdown.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            DetailOverviewAccountBreakdownSection(
                                items = detailAccountBreakdown,
                                canTransfer = !isFullyCompleted && effectiveAccountOptions.size > 1,
                                onTransferClick = if (!isFullyCompleted) {
                                    { fromAccId -> transferDialogOriginAccountId = fromAccId }
                                } else null,
                                onDeliverFundsClick = if (!isFullyCompleted) {
                                    { srcAccId ->
                                        deliverDialogInitialSourceId = srcAccId
                                        showDeliverFundsDialog = true
                                    }
                                } else null
                            )
                        }
                    }
                }
            }

            if (!isFullyCompleted && !isFlexMinPlan && isRecurringOrInstallmentPlan && !isPayrollPlan) {
                item(key = "detail_defer_installment_card") {
                    val targetIdxForCard = remember(relatedSeriesPlans, plan.id) {
                        relatedSeriesPlans.indexOfFirst { it.plan.id == plan.id }
                    }
                    val followingUnpaidCount = remember(relatedSeriesPlans, targetIdxForCard) {
                        if (targetIdxForCard >= 0) {
                            relatedSeriesPlans
                                .drop(targetIdxForCard + 1)
                                .count { !it.isMarkedAsPaid && it.plan.status != PaymentPlanStatus.PAID.name }
                        } else {
                            0
                        }
                    }
                    val deferAccent = Color(0xFFF59E0B)
                    Surface(
                        onClick = { showDeferInstallmentDialog = true },
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 2.dp,
                        border = BorderStroke(1.2.dp, deferAccent.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .testTag("detail_defer_installment_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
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
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(deferAccent.copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MoreTime,
                                        contentDescription = "Aplazar 1 semana",
                                        tint = deferAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "Aplazar 1 semana (+10% interés)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (followingUnpaidCount > 0) {
                                            "Recorre automáticamente $followingUnpaidCount ${if (followingUnpaidCount == 1) "pago siguiente" else "pagos siguientes"}"
                                        } else {
                                            "Suma +10% solo a este pago y recorre su fecha"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = deferAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            if (plan.hasReceipt || receipt != null) {
                item(key = "detail_receipt_card") {
                    PaymentWithReceiptCard(
                        onClick = {
                            onLoadReceipt(false)
                            showReceiptViewer = true
                        }
                    )
                }
            } else if (planUi.isMarkedAsPaid) {
                item(key = "detail_attach_receipt_card") {
                    AttachReceiptOptionalCard(
                        isProcessing = isUploadingReceipt,
                        onAttachClick = onAttachOrReplaceReceipt
                    )
                }
            }

            if (isFlexMinPlan && !isFullyCompleted && planUi.enCajaAmount > 0.009) {
                item(key = "detail_deliver_en_caja_card") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(
                            1.dp,
                            (if (isDarkThemeActive) Color(0xFF3B82F6) else Color(0xFF2563EB)).copy(alpha = 0.35f)
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                        imageVector = Icons.Default.Savings,
                                        contentDescription = null,
                                        tint = TrafficGreen,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Apartado en caja listo para entregar",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = "$${formatAmount(planUi.enCajaAmount)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = TrafficGreen
                                )
                            }
                            LongPressContributionActionButton(
                                label = "Entregué el pago ($${formatAmount(planUi.enCajaAmount)})",
                                completedLabel = "¡Pago entregado!",
                                leadingIcon = Icons.Default.Payments,
                                onConfirmed = onDeliverEnCajaPayments,
                                isDeliverPaymentStyle = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp)
                                    .testTag("detail_deliver_en_caja_payment_${plan.id}")
                            )
                        }
                    }
                }
            }

            if (payrollWeekPair != null) {
                item(key = "detail_payroll_referenced_table") {
                    PayrollPlanReferencedTableCard(
                        planUi = planUi,
                        payrollWeekPair = payrollWeekPair,
                        employeeRows = payrollEmployeeRows,
                        isPlanMarkedAsPaid = isFullyCompleted,
                        onSelectEmployeeAction = { row ->
                            selectedPayrollEmployeeRow = row
                        }
                    )
                }
            }

            if (!hasFullContributions && !(isPayrollPlan && payrollEmployeeRows.isNotEmpty())) {
                item(key = "detail_contribution_actions_card") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (isPayrollPlan) {
                                Surface(
                                    onClick = {
                                        val nextOpen = !showPayrollExtraControls
                                        showPayrollExtraControls = nextOpen
                                        if (!nextOpen) {
                                            activeContributionPanel = "NONE"
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("payroll_toggle_extra_controls_btn")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Bolt,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = if (showPayrollExtraControls) {
                                                    "Ocultar aporte sugerido y manual"
                                                } else {
                                                    "Aporte sugerido o manual"
                                                },
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        Icon(
                                            imageVector = if (showPayrollExtraControls) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = if (showPayrollExtraControls) {
                                                "Ocultar controles"
                                            } else {
                                                "Mostrar controles sugerido y manual"
                                            },
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            val areStandardControlsVisible = !isPayrollPlan || showPayrollExtraControls
                            AnimatedVisibility(
                                visible = areStandardControlsVisible,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val isQuickOpen = activeContributionPanel == "QUICK"
                                val isManualOpen = activeContributionPanel == "MANUAL"
                                val quickButtonLabel = if (isFlexMinPlan) {
                                    "Mínimo ($${formatAmount(planUi.recommendedContributionRounded10)})"
                                } else {
                                    "Sugerida ($${formatAmount(planUi.recommendedContributionRounded10)})"
                                }
                                val manualButtonLabel = if (isFlexMinPlan) "Abonar más" else "Manual"

                                if (isQuickOpen) {
                                    Button(
                                        onClick = { activeContributionPanel = "NONE" },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("toggle_quick_contribution_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Bolt,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = quickButtonLabel,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                } else {
                                    FilledTonalButton(
                                        onClick = { activeContributionPanel = "QUICK" },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("toggle_quick_contribution_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Bolt,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = quickButtonLabel,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                if (isManualOpen) {
                                    Button(
                                        onClick = { activeContributionPanel = "NONE" },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("toggle_manual_contribution_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = manualButtonLabel,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = { activeContributionPanel = "MANUAL" },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("toggle_manual_contribution_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = manualButtonLabel,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            AnimatedVisibility(visible = activeContributionPanel == "QUICK") {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    ContributionStatusSelector(
                                        selectedStatus = selectedContributionStatus,
                                        onSelectStatus = { selectedContributionStatusName = it.name },
                                        tagPrefix = "recommended_status",
                                        availableAccounts = effectiveAccountOptions,
                                        selectedAccountId = selectedAccount.id,
                                        onSelectAccount = { acc -> selectedAccountId = acc.id }
                                    )
                                    SingleContributionFolderGuideBanner(
                                        folderInfo = resolvedFolderInfo,
                                        isEnCajaStatus = selectedContributionStatus == ContributionStatus.EN_CAJA,
                                        onAssignOrChangeFolder = { showContributionFolderPicker = true }
                                    )
                                    val statusActionSuffix = if (selectedContributionStatus == ContributionStatus.EN_CAJA) {
                                        "En caja • ${selectedAccount.name}"
                                    } else {
                                        selectedContributionStatus.label
                                    }
                                    Button(
                                        onClick = {
                                            onApplyRecommendedContribution(
                                                selectedContributionStatus,
                                                selectedAccount.id,
                                                selectedAccount.name
                                            )
                                            activeContributionPanel = "NONE"
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("apply_recommended_contribution_btn"),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Bolt,
                                            contentDescription = null
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Aplicar $${formatAmount(planUi.recommendedContributionRounded10)} • $statusActionSuffix",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            AnimatedVisibility(visible = activeContributionPanel == "MANUAL") {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (isFlexMinPlan) {
                                        val quickPresets = remember(flexMinAmount, planUi.remainingAmount) {
                                            buildList {
                                                val minEffective = flexMinAmount.coerceAtMost(planUi.remainingAmount)
                                                if (minEffective > 0.0) add("Mín. $${formatAmount(minEffective)}" to minEffective)
                                                val doubleMin = flexMinAmount * 2.0
                                                if (doubleMin < planUi.remainingAmount) add("$${formatAmount(doubleMin)}" to doubleMin)
                                                val tripleMin = flexMinAmount * 3.0
                                                if (tripleMin < planUi.remainingAmount) add("$${formatAmount(tripleMin)}" to tripleMin)
                                                if (planUi.remainingAmount > minEffective) {
                                                    add("Liquidar ($${formatAmount(planUi.remainingAmount)})" to planUi.remainingAmount)
                                                }
                                            }.distinctBy { it.second }
                                        }
                                        if (quickPresets.isNotEmpty()) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                quickPresets.forEach { (chipLabel, chipAmount) ->
                                                    val formattedVal = if (chipAmount % 1.0 == 0.0) {
                                                        chipAmount.toLong().toString()
                                                    } else {
                                                        chipAmount.toString()
                                                    }
                                                    Surface(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .clip(RoundedCornerShape(10.dp))
                                                            .clickable { customAmountText = formattedVal },
                                                        shape = RoundedCornerShape(10.dp),
                                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                                                    ) {
                                                        Box(
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Text(
                                                                text = chipLabel,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = FontWeight.Bold,
                                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = customAmountText,
                                            onValueChange = { customAmountText = it },
                                            label = {
                                                Text(
                                                    if (isFlexMinPlan) {
                                                        "Monto a abonar (mín. $${formatAmount(flexMinAmount.coerceAtMost(planUi.remainingAmount))})"
                                                    } else {
                                                        "Monto ($)"
                                                    }
                                                )
                                            },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("custom_contribution_amount_input")
                                        )

                                        OutlinedButton(
                                            onClick = { showCustomDatePicker = true },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .height(56.dp)
                                                .testTag("custom_contribution_date_btn")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CalendarMonth,
                                                contentDescription = "Cambiar fecha",
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = formatReadableDate(customDateMillis),
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                    }

                                    OutlinedTextField(
                                        value = customNoteText,
                                        onValueChange = { customNoteText = it },
                                        label = { Text("Nota (opcional)") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("custom_contribution_note_input")
                                    )

                                    ContributionStatusSelector(
                                        selectedStatus = selectedContributionStatus,
                                        onSelectStatus = { selectedContributionStatusName = it.name },
                                        tagPrefix = "custom_status",
                                        availableAccounts = effectiveAccountOptions,
                                        selectedAccountId = selectedAccount.id,
                                        onSelectAccount = { acc -> selectedAccountId = acc.id }
                                    )

                                    SingleContributionFolderGuideBanner(
                                        folderInfo = resolvedFolderInfo,
                                        isEnCajaStatus = selectedContributionStatus == ContributionStatus.EN_CAJA,
                                        onAssignOrChangeFolder = { showContributionFolderPicker = true }
                                    )

                                    val parsedCustomAmount = customAmountText.toDoubleOrNull() ?: 0.0
                                    val minRequiredForFlex = if (isFlexMinPlan) {
                                        flexMinAmount.coerceAtMost(planUi.remainingAmount)
                                    } else {
                                        0.0
                                    }
                                    val isBelowFlexMin = isFlexMinPlan &&
                                        parsedCustomAmount > 0.0 &&
                                        parsedCustomAmount + 0.009 < minRequiredForFlex

                                    if (isBelowFlexMin) {
                                        Text(
                                            text = "El abono mínimo acordado para este plan es de $${formatAmount(minRequiredForFlex)}.",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = TrafficRed
                                        )
                                    }

                                    val manualStatusActionSuffix = if (selectedContributionStatus == ContributionStatus.EN_CAJA) {
                                        "En caja • ${selectedAccount.name}"
                                    } else {
                                        selectedContributionStatus.label
                                    }

                                    Button(
                                        onClick = {
                                            if (parsedCustomAmount > 0.0 && !isBelowFlexMin) {
                                                onAddCustomContribution(
                                                    parsedCustomAmount,
                                                    customDateMillis,
                                                    customNoteText,
                                                    selectedContributionStatus,
                                                    selectedAccount.id,
                                                    selectedAccount.name
                                                )
                                                customAmountText = ""
                                                customNoteText = ""
                                                activeContributionPanel = "NONE"
                                            }
                                        },
                                        enabled = parsedCustomAmount > 0.0 && !isBelowFlexMin,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("save_custom_contribution_btn"),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(imageVector = Icons.Default.Add, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Registrar aporte ($manualStatusActionSuffix)",
                                            fontWeight = FontWeight.Bold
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

            // Collapsible grouped contribution history separated by location / status
            item(key = "detail_contributions_history_card") {
                GroupedContributionsHistoryCard(
                    contributions = planUi.contributions,
                    accountOptions = effectiveAccountOptions,
                    onEditContribution = { contrib -> selectedContributionForEdit = contrib },
                    onToggleContributionStatus = onToggleContributionStatus,
                    formatDateLabel = { dateMillis ->
                        "${formatReadableDate(dateMillis)} (${dayOfWeekSpanishName(dateMillis)})"
                    },
                    cleanNote = { note -> cleanWhatsAppMarker(note) },
                    statusBadgeContent = { contrib, resolvedAccountName, onToggle ->
                        ContributionStatusBadge(
                            status = contrib.contributionStatus,
                            accountName = resolvedAccountName,
                            onClick = onToggle,
                            modifier = Modifier.testTag("contrib_status_badge_${contrib.id}")
                        )
                    },
                    whatsAppBadgeContent = { contribId ->
                        WhatsAppOriginBadge(
                            modifier = Modifier.testTag("contrib_whatsapp_badge_$contribId")
                        )
                    },
                    footerContent = if (hasFullContributions && !planUi.isMarkedAsPaid) {
                        {
                            Spacer(modifier = Modifier.height(16.dp))
                            LongPressMarkAsPaidButton(
                                onMarkAsPaid = onMarkPlanAsPaid,
                                label = "Marcar como pagado",
                                isOverdueStyle = false,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("detail_mark_plan_paid_btn")
                            )
                        }
                    } else {
                        null
                    }
                )
            }
        }
    }

    if (showReceiptViewer) {
        LaunchedEffect(plan.id, receipt == null, isLoadingReceipt, receiptError == null) {
            if (plan.hasReceipt && receipt == null && !isLoadingReceipt && receiptError == null) {
                onLoadReceipt(false)
            }
        }
        ReceiptViewerDialog(
            planLabel = plan.displayLabel.replace(" & [", " ["),
            receipt = receipt,
            isLoading = isLoadingReceipt || isUploadingReceipt,
            errorMessage = receiptError,
            onRetry = { onLoadReceipt(true) },
            onShare = { receipt?.let(onShareReceipt) },
            onReplaceReceipt = onAttachOrReplaceReceipt,
            onDismiss = { showReceiptViewer = false }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LongPressMarkAsPaidButton(
    onMarkAsPaid: () -> Unit,
    shape: RoundedCornerShape,
    modifier: Modifier = Modifier,
    label: String = "Marcar como pagado",
    isOverdueStyle: Boolean = label.equals("Liquidar ahora", ignoreCase = true)
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var isSlideArmed by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    val slideProgress = remember { Animatable(0f) }
    val completionFlash = remember { Animatable(0f) }

    // Auto-reset back to the action label after 4.5s of inactivity if the user armed the slider but did not slide
    LaunchedEffect(isSlideArmed, isDragging) {
        if (isSlideArmed && !isDragging) {
            kotlinx.coroutines.delay(4500L)
            if (isSlideArmed && !isDragging && slideProgress.value < 0.05f) {
                isSlideArmed = false
            }
        }
    }

    // Continuous animated arrow sweep across the box in "Desliza para confirmar" mode
    val infiniteTransition = rememberInfiniteTransition(label = "slideConfirmArrowLoop")
    val arrowSweepPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = 1450,
                easing = CubicBezierEasing(0.32f, 0.0f, 0.20f, 1.0f)
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "arrowSweepPhase"
    )

    val armedTransition by animateFloatAsState(
        targetValue = if (isSlideArmed) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "armedTransition"
    )

    val overdueTokens = rememberOverduePaletteTokens(OverdueHighlightPalette.CRIMSON_PULSE)

    // Overdue ("Liquidar ahora") dynamically reflects the user-selected OverdueHighlightPalette;
    // regular completed plans use emerald green.
    val idleStartColor = if (isOverdueStyle) overdueTokens.sliderStart else Color(0xFF047857)
    val idleEndColor = if (isOverdueStyle) overdueTokens.sliderEnd else Color(0xFF10B981)
    val trackDarkColor = if (isOverdueStyle) overdueTokens.sliderTrackDark else Color(0xFF064E3B)
    val trackMidColor = if (isOverdueStyle) overdueTokens.sliderTrackMid else Color(0xFF065F46)
    val fillBrightColor = if (isOverdueStyle) overdueTokens.sliderFillBright else Color(0xFF10B981)
    val fillLuminousColor = if (isOverdueStyle) overdueTokens.sliderFillGlow else Color(0xFF34D399)
    val accentBorderColor = if (isOverdueStyle) overdueTokens.sliderFillGlow else Color(0xFF34D399)
    val thumbArrowTint = if (isOverdueStyle) overdueTokens.sliderThumbTint else Color(0xFF047857)

    val currentOnMarkAsPaid by rememberUpdatedState(onMarkAsPaid)

    Box(
        modifier = modifier
            .clip(shape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial
                    )
                    down.consume()

                    val totalWidthPx = size.width.toFloat().coerceAtLeast(1f)
                    val thumbWidthPx = (size.height.toFloat() - 8.dp.toPx()).coerceAtLeast(32.dp.toPx())
                    val maxTravelPx = (totalWidthPx - thumbWidthPx - 8.dp.toPx()).coerceAtLeast(1f)
                    val startPos = down.position
                    val startDragX = startPos.x

                    // Calculate horizontal drag span from wherever the user pressed inside the box
                    // so sliding right from ANY point in the button advances the bar smoothly to 100%.
                    val rightTargetX = (totalWidthPx - 14.dp.toPx()).coerceAtLeast(startDragX + totalWidthPx * 0.28f)
                    val availableRightSpan = (rightTargetX - startDragX).coerceAtLeast(totalWidthPx * 0.28f)

                    if (!isSlideArmed) {
                        val maxTapSlopPx = 20.dp.toPx()
                        val directSlideArmThresholdPx = 14.dp.toPx()
                        var pointerDown = true
                        var cancelledByVerticalScroll = false
                        var transitionedToDirectSlide = false
                        var directSlideConfirmed = false

                        while (pointerDown) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                            val activeChange = event.changes.firstOrNull()
                            event.changes.forEach { change ->
                                val dy = kotlin.math.abs(change.position.y - startPos.y)
                                val dx = change.position.x - startDragX
                                if (!transitionedToDirectSlide && dy > maxTapSlopPx && dy > kotlin.math.abs(dx)) {
                                    cancelledByVerticalScroll = true
                                } else {
                                    change.consume()
                                }
                            }
                            if (cancelledByVerticalScroll) {
                                break
                            }
                            if (activeChange != null && activeChange.pressed) {
                                val deltaX = (activeChange.position.x - startDragX).coerceAtLeast(0f)
                                if (!transitionedToDirectSlide && deltaX > directSlideArmThresholdPx) {
                                    transitionedToDirectSlide = true
                                    isSlideArmed = true
                                    isDragging = true
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                if (transitionedToDirectSlide) {
                                    val fractionByDelta = (deltaX / availableRightSpan).coerceIn(0f, 1f)
                                    val fractionByPos = ((activeChange.position.x - thumbWidthPx * 0.5f) / maxTravelPx)
                                        .coerceIn(0f, 1f) * (deltaX / 24.dp.toPx()).coerceIn(0f, 1f)
                                    val rawFraction = maxOf(fractionByDelta, fractionByPos).coerceIn(0f, 1f)
                                    scope.launch {
                                        slideProgress.snapTo(rawFraction)
                                    }
                                    if (rawFraction >= 0.85f && !directSlideConfirmed) {
                                        directSlideConfirmed = true
                                        pointerDown = false
                                    }
                                }
                            }
                            if (!directSlideConfirmed) {
                                pointerDown = event.changes.any { it.pressed }
                            }
                        }

                        isDragging = false
                        if (!cancelledByVerticalScroll) {
                            if (transitionedToDirectSlide) {
                                val finalProgress = slideProgress.value
                                if (directSlideConfirmed || finalProgress >= 0.72f) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    scope.launch {
                                        slideProgress.animateTo(
                                            targetValue = 1f,
                                            animationSpec = tween(90, easing = FastOutSlowInEasing)
                                        )
                                        completionFlash.snapTo(1f)
                                        LongPressSuccessBurstController.trigger(
                                            accentColor = Color(0xFF10B981),
                                            label = if (isOverdueStyle) "¡Liquidado!" else "¡Pagado!"
                                        )
                                        currentOnMarkAsPaid()
                                        completionFlash.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
                                        isSlideArmed = false
                                        slideProgress.snapTo(0f)
                                    }
                                } else {
                                    scope.launch {
                                        slideProgress.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            )
                                        )
                                    }
                                }
                            } else {
                                // Normal tap: arm the "Desliza para confirmar" box
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                scope.launch { slideProgress.snapTo(0f) }
                                isSlideArmed = true
                            }
                        }
                    } else {
                        // Phase 2: "Desliza para confirmar" horizontal drag from ANY starting point inside the box
                        isDragging = true
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                        var confirmed = false
                        var pointerDown = true

                        while (pointerDown) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                            val activeChange = event.changes.firstOrNull()
                            event.changes.forEach { change ->
                                change.consume()
                            }
                            if (activeChange != null && activeChange.pressed) {
                                val deltaX = (activeChange.position.x - startDragX).coerceAtLeast(0f)
                                val fractionByDelta = (deltaX / availableRightSpan).coerceIn(0f, 1f)
                                val fractionByPos = if (deltaX > 6.dp.toPx()) {
                                    ((activeChange.position.x - thumbWidthPx * 0.5f) / maxTravelPx).coerceIn(0f, 1f)
                                } else {
                                    0f
                                }
                                val rawFraction = maxOf(fractionByDelta, fractionByPos).coerceIn(0f, 1f)
                                scope.launch {
                                    slideProgress.snapTo(rawFraction)
                                }
                                if (rawFraction >= 0.85f && !confirmed) {
                                    confirmed = true
                                    pointerDown = false
                                }
                            }
                            if (!confirmed) {
                                pointerDown = event.changes.any { it.pressed }
                            }
                        }

                        isDragging = false
                        val finalProgress = slideProgress.value

                        if (confirmed || finalProgress >= 0.72f) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            scope.launch {
                                slideProgress.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(90, easing = FastOutSlowInEasing)
                                )
                                completionFlash.snapTo(1f)
                                LongPressSuccessBurstController.trigger(
                                    accentColor = Color(0xFF10B981),
                                    label = if (isOverdueStyle) "¡Liquidado!" else "¡Pagado!"
                                )
                                currentOnMarkAsPaid()
                                completionFlash.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
                                isSlideArmed = false
                                slideProgress.snapTo(0f)
                            }
                        } else {
                            // Released before completion: smoothly spring back to start
                            scope.launch {
                                slideProgress.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    )
                                )
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cornerPx = (h * 0.28f).coerceAtMost(16.dp.toPx())
            val progress = slideProgress.value.coerceIn(0f, 1f)
            val flash = completionFlash.value.coerceIn(0f, 1f)
            val armed = armedTransition.coerceIn(0f, 1f)

            // 1. Base background surface (action button gradient when idle, slider track when armed)
            if (armed < 0.99f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(idleStartColor, idleEndColor)
                    ),
                    cornerRadius = CornerRadius(cornerPx, cornerPx)
                )
            }
            if (armed > 0.01f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            trackDarkColor.copy(alpha = armed),
                            trackMidColor.copy(alpha = armed)
                        )
                    ),
                    cornerRadius = CornerRadius(cornerPx, cornerPx)
                )

                val padPx = 4.dp.toPx()
                val thumbSizePx = (h - padPx * 2f).coerceAtLeast(28.dp.toPx())
                val maxTravelPx = (w - thumbSizePx - padPx * 2f).coerceAtLeast(1f)
                val thumbLeftPx = padPx + maxTravelPx * progress

                // 2. Active drag progress fill behind the thumb
                val fillWidth = (thumbLeftPx + thumbSizePx).coerceIn(0f, w)
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            fillBrightColor.copy(alpha = armed * (0.45f + 0.55f * progress)),
                            fillLuminousColor.copy(alpha = armed * (0.65f + 0.35f * progress))
                        ),
                        startX = 0f,
                        endX = fillWidth.coerceAtLeast(1f)
                    ),
                    topLeft = Offset.Zero,
                    size = Size(fillWidth, h),
                    cornerRadius = CornerRadius(cornerPx, cornerPx)
                )

                // 3. Example animated arrow + shimmer sweeping across the box from left to right
                if (progress < 0.25f) {
                    val guideVisibility = (1f - (progress / 0.25f)).coerceIn(0f, 1f) * armed
                    val sweepStart = padPx + thumbSizePx + 10.dp.toPx()
                    val sweepEnd = (w - 22.dp.toPx()).coerceAtLeast(sweepStart + 1f)
                    val animatedArrowX = sweepStart + (sweepEnd - sweepStart) * arrowSweepPhase

                    // Subtle glowing trail behind the example arrow
                    val trailWidth = 54.dp.toPx()
                    val trailLeft = (animatedArrowX - trailWidth).coerceAtLeast(sweepStart - 8.dp.toPx())
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                fillLuminousColor.copy(alpha = 0.26f * guideVisibility * (1f - 0.5f * arrowSweepPhase)),
                                Color.Transparent
                            ),
                            startX = trailLeft,
                            endX = (animatedArrowX + 12.dp.toPx()).coerceAtLeast(trailLeft + 1f)
                        ),
                        topLeft = Offset(trailLeft, padPx),
                        size = Size((animatedArrowX - trailLeft + 12.dp.toPx()).coerceAtLeast(1f), h - padPx * 2f),
                        cornerRadius = CornerRadius(cornerPx * 0.8f, cornerPx * 0.8f)
                    )

                    // Envelope alpha so the example arrow fades in smoothly at start and fades out cleanly at the right edge
                    val edgeEnvelope = when {
                        arrowSweepPhase < 0.15f -> (arrowSweepPhase / 0.15f)
                        arrowSweepPhase > 0.82f -> ((1f - arrowSweepPhase) / 0.18f)
                        else -> 1f
                    }.coerceIn(0f, 1f)
                    val arrowAlpha = (0.72f * guideVisibility * edgeEnvelope).coerceIn(0f, 1f)

                    if (arrowAlpha > 0.01f) {
                        val centerY = h * 0.5f
                        val arrowHalfH = 5.5.dp.toPx()
                        val arrowHalfW = 5.5.dp.toPx()
                        val strokeW = 2.2.dp.toPx()

                        // Leading example arrow chevron traversing the box
                        val leadPath = Path().apply {
                            moveTo(animatedArrowX - arrowHalfW, centerY - arrowHalfH)
                            lineTo(animatedArrowX, centerY)
                            lineTo(animatedArrowX - arrowHalfW, centerY + arrowHalfH)
                        }
                        drawPath(
                            path = leadPath,
                            color = Color.White.copy(alpha = arrowAlpha),
                            style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )

                        // Trailing second chevron for high-motion visual clarity
                        val trailOffset = 8.dp.toPx()
                        val secondPath = Path().apply {
                            moveTo(animatedArrowX - trailOffset - arrowHalfW, centerY - arrowHalfH * 0.85f)
                            lineTo(animatedArrowX - trailOffset, centerY)
                            lineTo(animatedArrowX - trailOffset - arrowHalfW, centerY + arrowHalfH * 0.85f)
                        }
                        drawPath(
                            path = secondPath,
                            color = Color.White.copy(alpha = arrowAlpha * 0.55f),
                            style = Stroke(width = strokeW * 0.9f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                }

                // 4. Crisp glowing border around the slider box
                val borderStroke = 1.35.dp.toPx()
                drawRoundRect(
                    color = accentBorderColor.copy(alpha = (0.55f + 0.35f * progress) * armed),
                    topLeft = Offset(borderStroke / 2f, borderStroke / 2f),
                    size = Size(w - borderStroke, h - borderStroke),
                    cornerRadius = CornerRadius(cornerPx, cornerPx),
                    style = Stroke(width = borderStroke)
                )
            }

            // 5. Top subtle glass specular highlight
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = h * 0.48f
                ),
                cornerRadius = CornerRadius(cornerPx, cornerPx)
            )

            // 6. Completion flash pulse
            if (flash > 0.001f) {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.42f * flash),
                    cornerRadius = CornerRadius(cornerPx, cornerPx)
                )
            }
        }

        if (!isSlideArmed) {
            // State 1: Action label ("Liquidar ahora" or "Marcar como pagado")
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isOverdueStyle) Icons.Default.Bolt else Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        } else {
            // State 2: "Desliza para confirmar" with draggable left thumb and traversing arrow animation
            androidx.compose.foundation.layout.BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                val trackW = maxWidth
                val thumbSize = maxHeight
                val maxTravel = (trackW - thumbSize).coerceAtLeast(0.dp)
                val currentProgress = slideProgress.value.coerceIn(0f, 1f)

                // Subtle example nudge on the thumb when idle so the user feels the rightward motion
                val idleNudgeDp = if (!isDragging && currentProgress < 0.02f) {
                    val nudgeCurve = kotlin.math.sin((arrowSweepPhase * Math.PI).toFloat()).coerceIn(0f, 1f)
                    (4.dp * nudgeCurve)
                } else {
                    0.dp
                }
                val thumbOffsetDp = (maxTravel * currentProgress) + idleNudgeDp

                // Centered "Desliza para confirmar" prompt text
                Text(
                    text = "Desliza para confirmar",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White.copy(alpha = (1f - currentProgress * 1.35f).coerceIn(0.15f, 0.96f)),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(start = thumbSize + 6.dp, end = 10.dp)
                )

                // Draggable thumb rendered as pure Box (no M3 Surface internal pointerInput) so touch events pass smoothly
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = thumbOffsetDp.roundToPx(),
                                y = 0
                            )
                        }
                        .size(thumbSize)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Desliza para confirmar",
                        tint = thumbArrowTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

private val INSTALLMENT_BRACKET_REGEX = Regex("""[\s&]*\[\s*(\d+)\s*/\s*(\d+)\s*\]""")

private fun hasMultiInstallmentBracket(plan: PaymentPlan): Boolean {
    val match = INSTALLMENT_BRACKET_REGEX.find(plan.displayLabel.ifBlank { plan.name }) ?: return false
    val idx = match.groupValues.getOrNull(1)?.toIntOrNull() ?: 1
    val total = match.groupValues.getOrNull(2)?.toIntOrNull() ?: 1
    return total > 1 || idx > 1
}

private fun extractRecurringBasePlanName(plan: PaymentPlan): String {
    val rawCandidate = plan.name.trim().ifBlank { plan.displayLabel.trim() }
    val stripped = INSTALLMENT_BRACKET_REGEX.replace(rawCandidate, "").trim()
    return stripped.ifBlank { rawCandidate.ifBlank { "Plan" } }
}

private fun extractInstallmentIndex(plan: PaymentPlan): Long {
    if (plan.installmentNumber > 1L) return plan.installmentNumber
    val match = INSTALLMENT_BRACKET_REGEX.find(plan.displayLabel.ifBlank { plan.name })
    val parsed = match?.groupValues?.getOrNull(1)?.toLongOrNull()
    return parsed ?: plan.installmentNumber.coerceAtLeast(1L)
}

private data class GlobalPlanPaymentRecord(
    val id: String,
    val installmentLabel: String,
    val note: String,
    val dateMillis: Long,
    val amount: Double,
    val isPaidStatus: Boolean
)

@Composable
private fun RecurringGlobalPlanCardScreen(
    basePlanName: String,
    currentPlanId: String,
    seriesPlans: List<PaymentPlanUiModel>,
    onBack: () -> Unit,
    onSelectInstallment: (PaymentPlanUiModel) -> Unit,
    onRenameGlobalSeries: (String) -> Unit = {},
    onDeleteGlobalSeries: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showDeleteGlobalSeriesDialog by remember { mutableStateOf(false) }
    var showRenameGlobalSeriesDialog by remember { mutableStateOf(false) }

    val globalTotalAmount = remember(seriesPlans) {
        seriesPlans.sumOf { it.plan.totalAmount }
    }
    val globalPaidAmount = remember(seriesPlans) {
        seriesPlans.sumOf { it.paidAmount.coerceAtMost(it.plan.totalAmount) }
    }
    val globalRemainingAmount = remember(globalTotalAmount, globalPaidAmount) {
        (globalTotalAmount - globalPaidAmount).coerceAtLeast(0.0)
    }
    val globalProgress = remember(globalTotalAmount, globalPaidAmount) {
        if (globalTotalAmount > 0.0) {
            (globalPaidAmount / globalTotalAmount).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }
    }
    val completedInstallmentsCount = remember(seriesPlans) {
        seriesPlans.count {
            it.isMarkedAsPaid || it.isCompleted || it.remainingAmount <= 0.009
        }
    }
    val totalContributionsCount = remember(seriesPlans) {
        seriesPlans.sumOf { it.contributions.size }
    }

    val paymentHistory = remember(seriesPlans) {
        val records = mutableListOf<GlobalPlanPaymentRecord>()
        seriesPlans.forEach { installmentUi ->
            val label = installmentUi.plan.displayLabel
                .ifBlank {
                    PaymentPlan.formatInstallmentLabel(
                        installmentUi.plan.name.ifBlank { basePlanName },
                        installmentUi.plan.installmentNumber.toInt(),
                        installmentUi.plan.totalInstallments.toInt()
                    )
                }
                .replace(" & [", " [")

            if (installmentUi.contributions.isNotEmpty()) {
                installmentUi.contributions.forEach { contrib ->
                    records.add(
                        GlobalPlanPaymentRecord(
                            id = contrib.id,
                            installmentLabel = label,
                            note = cleanWhatsAppMarker(contrib.note).trim(),
                            dateMillis = contrib.dateMillis,
                            amount = contrib.amount,
                            isPaidStatus = installmentUi.isMarkedAsPaid ||
                                contrib.contributionStatus == ContributionStatus.PAGADO
                        )
                    )
                }
            } else if (installmentUi.paidAmount > 0.009) {
                records.add(
                    GlobalPlanPaymentRecord(
                        id = "direct_${installmentUi.plan.id}",
                        installmentLabel = label,
                        note = "",
                        dateMillis = installmentUi.plan.paidAtMillis.takeIf { it > 0L }
                            ?: installmentUi.plan.dueDateMillis,
                        amount = installmentUi.paidAmount,
                        isPaidStatus = installmentUi.isMarkedAsPaid
                    )
                )
            }
        }
        records.sortedByDescending { it.dateMillis }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("global_recurring_plan_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 48.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "global_top_bar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("global_plan_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Volver"
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = basePlanName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = "$completedInstallmentsCount / ${seriesPlans.size}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }

                        IconButton(
                            onClick = { showRenameGlobalSeriesDialog = true },
                            modifier = Modifier.testTag("edit_global_recurring_plan_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Editar nombre de cuenta matriz",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        IconButton(
                            onClick = { showDeleteGlobalSeriesDialog = true },
                            modifier = Modifier.testTag("delete_global_recurring_plan_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Eliminar cuenta global",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            // Global Overview Card
            item(key = "global_overview_card") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("global_plan_overview_card"),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = basePlanName,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${(globalProgress * 100).toInt()}%",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        LinearProgressIndicator(
                            progress = { globalProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(6.dp)),
                            color = if (globalProgress >= 0.999f) TrafficGreen else MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.16f)
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "TOTAL",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                                )
                                Text(
                                    text = "$${formatAmount(globalTotalAmount)}",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "PAGADO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                                )
                                Text(
                                    text = "$${formatAmount(globalPaidAmount)}",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = TrafficGreen
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "RESTANTE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                                )
                                Text(
                                    text = "$${formatAmount(globalRemainingAmount)}",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }

            // Installments List Card ([ 1 / 8 ], [ 2 / 8 ], ...)
            item(key = "global_installments_card") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("global_installments_list_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Pagos (${seriesPlans.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )

                        seriesPlans.forEach { itemUi ->
                            val itemPlan = itemUi.plan
                            val itemLabel = itemPlan.displayLabel
                                .ifBlank {
                                    PaymentPlan.formatInstallmentLabel(
                                        itemPlan.name.ifBlank { basePlanName },
                                        itemPlan.installmentNumber.toInt(),
                                        itemPlan.totalInstallments.toInt()
                                    )
                                }
                                .replace(" & [", " [")
                            val isSelected = itemPlan.id == currentPlanId
                            val isItemDone = itemUi.isMarkedAsPaid || itemUi.isCompleted || itemUi.remainingAmount <= 0.009
                            val itemProgress = if (itemPlan.totalAmount > 0.0) {
                                (itemUi.paidAmount / itemPlan.totalAmount).toFloat().coerceIn(0f, 1f)
                            } else {
                                0f
                            }

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectInstallment(itemUi) }
                                    .testTag("global_installment_item_${itemPlan.id}"),
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                },
                                border = if (isSelected) {
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                                } else {
                                    null
                                }
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = itemLabel,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = formatReadableDate(itemPlan.dueDateMillis),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = "$${formatAmount(itemUi.paidAmount)} / $${formatAmount(itemPlan.totalAmount)}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isItemDone) TrafficGreen else MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = when {
                                                    itemUi.isMarkedAsPaid -> "Pagado"
                                                    isItemDone -> "Cubierto"
                                                    itemUi.paidAmount > 0.009 -> "Abonado"
                                                    else -> "Pendiente"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isItemDone) TrafficGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    LinearProgressIndicator(
                                        progress = { itemProgress },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(3.dp)),
                                        color = if (isItemDone) TrafficGreen else MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Payment History by Name and Date
            item(key = "global_payments_history_card") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("global_payments_history_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Historial de Pagos",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${paymentHistory.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (paymentHistory.isEmpty()) {
                            Text(
                                text = "Sin pagos registrados",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        } else {
                            paymentHistory.forEach { record ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = record.installmentLabel,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val dateLine = buildString {
                                                append(formatReadableDate(record.dateMillis))
                                                if (record.note.isNotBlank() &&
                                                    !record.note.equals("Aporte a cuenta", ignoreCase = true)
                                                ) {
                                                    append(" • ")
                                                    append(record.note)
                                                }
                                            }
                                            Text(
                                                text = dateLine,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "$${formatAmount(record.amount)}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (record.isPaidStatus) TrafficGreen else MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "global_rename_all_action") {
                FilledTonalButton(
                    onClick = { showRenameGlobalSeriesDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("edit_global_recurring_series_action_btn"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Editar nombre de cuenta matriz (${seriesPlans.size} pagos)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            item(key = "global_delete_all_action") {
                OutlinedButton(
                    onClick = { showDeleteGlobalSeriesDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("delete_global_recurring_series_action_btn"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Eliminar cuenta global (${seriesPlans.size} pagos)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (showRenameGlobalSeriesDialog) {
        RenameRecurringSeriesDialog(
            currentBaseName = basePlanName,
            seriesPlans = seriesPlans,
            onDismiss = { showRenameGlobalSeriesDialog = false },
            onConfirmRename = { newBaseName ->
                showRenameGlobalSeriesDialog = false
                onRenameGlobalSeries(newBaseName)
            }
        )
    }

    if (showDeleteGlobalSeriesDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteGlobalSeriesDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    text = "Eliminar cuenta global",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "¿Estás seguro de eliminar \"$basePlanName\"? Se eliminarán los ${seriesPlans.size} pagos vinculados a esta cuenta global y todas sus aportaciones registradas ($totalContributionsCount)."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteGlobalSeriesDialog = false
                        onDeleteGlobalSeries()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_global_recurring_plan_btn")
                ) {
                    Text("Eliminar todo", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteGlobalSeriesDialog = false },
                    modifier = Modifier.testTag("cancel_delete_global_recurring_plan_btn")
                ) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun RenameRecurringSeriesDialog(
    currentBaseName: String,
    seriesPlans: List<PaymentPlanUiModel>,
    onDismiss: () -> Unit,
    onConfirmRename: (String) -> Unit
) {
    var nameInput by remember(currentBaseName) { mutableStateOf(currentBaseName) }
    val trimmedName = nameInput.trim()
    val isValid = trimmedName.isNotBlank() && !trimmedName.equals(currentBaseName.trim(), ignoreCase = false)
    val isValeDetected = remember(trimmedName) {
        PaymentPlan.isValePlanName(trimmedName)
    }
    val previewLabels = remember(trimmedName, seriesPlans) {
        val candidate = trimmedName.ifBlank { currentBaseName }
        seriesPlans.take(3).map { PaymentPlan.rebuildDisplayLabelForRename(it.plan, candidate) }
    }

    SafeFormAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (seriesPlans.size > 1) "Editar cuenta matriz" else "Editar nombre del plan",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (seriesPlans.size > 1) {
                        "Al cambiar este nombre se actualizarán automáticamente los ${seriesPlans.size} pagos vinculados conservando su numeración."
                    } else {
                        "Cambia el nombre de esta cuenta de pago."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it.take(120) },
                    label = { Text("Nombre principal") },
                    placeholder = { Text("Ej. Vale Luxor 1") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_series_name_input")
                )

                if (previewLabels.isNotEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Vista previa de registros:",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            previewLabels.forEach { label ->
                                Text(
                                    text = "• $label",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (seriesPlans.size > previewLabels.size) {
                                Text(
                                    text = "... y ${seriesPlans.size - previewLabels.size} pagos más",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (isValeDetected) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = "Al incluir \"Vale\", estas cuentas se agruparán automáticamente en la tarjeta de Vales dentro de Cuentas Listas.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isValid) {
                        onConfirmRename(trimmedName)
                    }
                },
                enabled = isValid,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("confirm_rename_series_button")
            ) {
                Text(
                    text = if (seriesPlans.size > 1) "Actualizar todos (${seriesPlans.size})" else "Guardar nombre",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("cancel_rename_series_button")
            ) {
                Text("Cancelar")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditPaymentPlanDialog(
    plan: PaymentPlan,
    nonWorkingDateKeys: Set<String> = emptySet(),
    seriesCount: Int = 1,
    onOpenRenameSeries: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onSave: (
        newStartDateMillis: Long,
        newDueDateMillis: Long,
        newTotalAmount: Double,
        newMinimumContributionAmount: Double,
        newFlexibleFrequency: FlexiblePaymentFrequency,
        newFlexibleWeekStartDayOfWeek: Int?
    ) -> Unit
) {
    val isFlexMinPlan = plan.isFlexibleMinimumPlan
    val currentMinAmount = remember(plan.groupId) { plan.minimumContributionAmount.coerceAtLeast(1.0) }
    val currentFlexFrequency = remember(plan.groupId, plan.frequency) { plan.flexiblePaymentFrequency }
    val currentFlexWeekStartDay = remember(plan.groupId, plan.name, plan.displayLabel) {
        plan.flexibleWeekStartDayOfWeek
    }

    var startDateMillis by remember(plan.id, plan.startDateMillis) {
        mutableLongStateOf(
            if (plan.startDateMillis > 0L) PaymentPlan.normalizeCalendarDateMillis(plan.startDateMillis)
            else System.currentTimeMillis()
        )
    }
    var dueDateMillis by remember(plan.id, plan.dueDateMillis) {
        mutableLongStateOf(
            if (plan.dueDateMillis > 0L) PaymentPlan.normalizeCalendarDateMillis(plan.dueDateMillis)
            else System.currentTimeMillis()
        )
    }
    var amountText by remember(plan.id, plan.totalAmount) {
        mutableStateOf(
            if (plan.totalAmount % 1.0 == 0.0) {
                plan.totalAmount.toLong().toString()
            } else {
                plan.totalAmount.toString()
            }
        )
    }
    var minContributionText by remember(plan.id, plan.groupId) {
        mutableStateOf(
            if (currentMinAmount % 1.0 == 0.0) {
                currentMinAmount.toLong().toString()
            } else {
                currentMinAmount.toString()
            }
        )
    }
    var selectedFlexibleFrequency by remember(plan.id, plan.groupId, plan.frequency) {
        mutableStateOf(currentFlexFrequency)
    }
    var selectedFlexibleWeekStartDay by remember(plan.id, plan.groupId, plan.name) {
        mutableIntStateOf(currentFlexWeekStartDay)
    }

    LaunchedEffect(plan.id, plan.startDateMillis, plan.dueDateMillis, plan.totalAmount, plan.groupId, plan.frequency) {
        if (plan.startDateMillis > 0L) {
            startDateMillis = PaymentPlan.normalizeCalendarDateMillis(plan.startDateMillis)
        }
        if (plan.dueDateMillis > 0L) {
            dueDateMillis = PaymentPlan.normalizeCalendarDateMillis(plan.dueDateMillis)
        }
        amountText = if (plan.totalAmount % 1.0 == 0.0) {
            plan.totalAmount.toLong().toString()
        } else {
            plan.totalAmount.toString()
        }
        val latestMin = plan.minimumContributionAmount.coerceAtLeast(1.0)
        minContributionText = if (latestMin % 1.0 == 0.0) {
            latestMin.toLong().toString()
        } else {
            latestMin.toString()
        }
        selectedFlexibleFrequency = plan.flexiblePaymentFrequency
        selectedFlexibleWeekStartDay = plan.flexibleWeekStartDayOfWeek
    }

    var showStartDatePicker by remember { mutableStateOf(false) }
    var showDueDatePicker by remember { mutableStateOf(false) }

    if (showStartDatePicker) {
        key(startDateMillis) {
            val pickerState = rememberDatePickerState(
                initialSelectedDateMillis = PaymentPlan.localMillisToUtcPickerMillis(startDateMillis)
            )
            DatePickerDialog(
                onDismissRequest = { showStartDatePicker = false },
                confirmButton = {
                    TextButton(
                        onClick = {
                            pickerState.selectedDateMillis?.let { picked ->
                                val localPicked = PaymentPlan.utcPickerMillisToLocalNoonMillis(picked)
                                startDateMillis = localPicked
                                if (PaymentPlan.startOfDayMillis(dueDateMillis) < PaymentPlan.startOfDayMillis(localPicked)) {
                                    dueDateMillis = localPicked
                                }
                            }
                            showStartDatePicker = false
                        }
                    ) {
                        Text("Aceptar")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showStartDatePicker = false }) {
                        Text("Cancelar")
                    }
                }
            ) {
                DatePicker(state = pickerState)
            }
        }
    }

    if (showDueDatePicker) {
        key(dueDateMillis) {
            val pickerState = rememberDatePickerState(
                initialSelectedDateMillis = PaymentPlan.localMillisToUtcPickerMillis(dueDateMillis)
            )
            DatePickerDialog(
                onDismissRequest = { showDueDatePicker = false },
                confirmButton = {
                    TextButton(
                        onClick = {
                            pickerState.selectedDateMillis?.let { picked ->
                                dueDateMillis = PaymentPlan.utcPickerMillisToLocalNoonMillis(picked)
                            }
                            showDueDatePicker = false
                        }
                    ) {
                        Text("Aceptar")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDueDatePicker = false }) {
                        Text("Cancelar")
                    }
                }
            ) {
                DatePicker(state = pickerState)
            }
        }
    }

    val parsedAmount = amountText.toDoubleOrNull() ?: 0.0
    val parsedMinContribution = if (isFlexMinPlan) {
        minContributionText.toDoubleOrNull() ?: 0.0
    } else {
        0.0
    }
    val validMinContribution = !isFlexMinPlan || (parsedMinContribution > 0.0 && parsedMinContribution <= parsedAmount)
    val validDates = isFlexMinPlan || PaymentPlan.startOfDayMillis(dueDateMillis) >= PaymentPlan.startOfDayMillis(startDateMillis)
    val previewBusinessDays = PaymentPlan.countBusinessDaysMonToSat(
        fromMillis = startDateMillis,
        toMillis = dueDateMillis,
        nonWorkingDateKeys = nonWorkingDateKeys
    )
    val previewRemaining = (parsedAmount - plan.paidAmount).coerceAtLeast(0.0)
    val previewRecommendedDaily = if (previewRemaining > 0.0) {
        val candidate = PaymentPlan.roundToNearestTen(previewRemaining / previewBusinessDays.toDouble())
        if (previewBusinessDays <= 1 || candidate >= previewRemaining) previewRemaining else candidate
    } else {
        0.0
    }

    SafeFormAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isFlexMinPlan) "Editar Plan de Abono Libre" else "Editar Fechas y Monto del Pago",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = plan.displayLabel.replace(" & [", " ["),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )

                if (onOpenRenameSeries != null) {
                    OutlinedButton(
                        onClick = onOpenRenameSeries,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("open_rename_series_from_edit_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (seriesCount > 1) {
                                "Renombrar cuenta matriz ($seriesCount pagos)"
                            } else {
                                "Cambiar nombre del plan"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (!isFlexMinPlan) {
                    // Start Date selector (full element clickable)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showStartDatePicker = true }
                            .testTag("edit_plan_start_date_selector"),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = "Fecha de inicio",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Fecha de inicio (inicio de aportes)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${formatReadableDate(startDateMillis)} (${dayOfWeekSpanishName(startDateMillis)})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Due Date selector (full element clickable)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showDueDatePicker = true }
                            .testTag("edit_plan_due_date_selector"),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = "Fecha límite de pago",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Fecha de pago (fecha límite)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "${formatReadableDate(dueDateMillis)} (${dayOfWeekSpanishName(dueDateMillis)})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }

                // Payment Amount input
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text(if (isFlexMinPlan) "Monto total de la cuenta ($)" else "Monto del pago ($)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_plan_amount_input")
                )

                if (isFlexMinPlan) {
                    OutlinedTextField(
                        value = minContributionText,
                        onValueChange = { minContributionText = it },
                        label = { Text("Monto de abono mínimo ($)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_plan_min_contribution_input")
                    )

                    FlexibleFrequencySelectorSection(
                        selectedFrequency = selectedFlexibleFrequency,
                        onSelectFrequency = { selectedFlexibleFrequency = it },
                        selectedWeekStartDayOfWeek = selectedFlexibleWeekStartDay,
                        onSelectWeekStartDayOfWeek = { selectedFlexibleWeekStartDay = it },
                        testTagPrefix = "edit_flex_freq"
                    )

                    if (parsedMinContribution > parsedAmount && parsedAmount > 0.0) {
                        Text(
                            text = "El abono mínimo no puede ser mayor que el monto total de la cuenta.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else if (parsedAmount > 0.0 && parsedMinContribution > 0.0) {
                        val estPayments = kotlin.math.ceil(previewRemaining / parsedMinContribution).toInt().coerceAtLeast(1)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Modalidad Abono Libre • ${selectedFlexibleFrequency.shortLabel}:",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = "Abono mínimo: $${formatAmount(parsedMinContribution)} • Restan ~$estPayments abono(s) mínimo(s)",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                } else if (parsedAmount > 0.0 && validDates) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Nuevo cálculo estimado:",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "$previewBusinessDays día(s) hábil(es) (Lun-Sáb) • Sugerido: $${formatAmount(previewRecommendedDaily)}/día",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (parsedAmount > 0.0 && validDates && validMinContribution) {
                        onSave(
                            startDateMillis,
                            dueDateMillis,
                            parsedAmount,
                            parsedMinContribution,
                            if (isFlexMinPlan) selectedFlexibleFrequency else FlexiblePaymentFrequency.NONE,
                            if (isFlexMinPlan && selectedFlexibleFrequency == FlexiblePaymentFrequency.WEEKLY) {
                                selectedFlexibleWeekStartDay
                            } else {
                                null
                            }
                        )
                    }
                },
                enabled = parsedAmount > 0.0 && validDates && validMinContribution,
                modifier = Modifier.testTag("save_edited_plan_btn")
            ) {
                Text("Guardar cambios")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun FlexibleFrequencySelectorSection(
    selectedFrequency: FlexiblePaymentFrequency,
    onSelectFrequency: (FlexiblePaymentFrequency) -> Unit,
    selectedWeekStartDayOfWeek: Int = Calendar.MONDAY,
    onSelectWeekStartDayOfWeek: (Int) -> Unit = {},
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    val firstRow = remember {
        listOf(
            FlexiblePaymentFrequency.WEEKLY,
            FlexiblePaymentFrequency.BIWEEKLY,
            FlexiblePaymentFrequency.MONTHLY
        )
    }
    val secondRow = remember {
        listOf(
            FlexiblePaymentFrequency.DAILY,
            FlexiblePaymentFrequency.NONE
        )
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.EventRepeat,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Frecuencia mínima de pago",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                firstRow.forEach { freq ->
                    val isSelected = freq == selectedFrequency
                    Surface(
                        onClick = { onSelectFrequency(freq) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .testTag("${testTagPrefix}_${freq.name.lowercase()}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = freq.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                secondRow.forEach { freq ->
                    val isSelected = freq == selectedFrequency
                    Surface(
                        onClick = { onSelectFrequency(freq) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .testTag("${testTagPrefix}_${freq.name.lowercase()}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (freq == FlexiblePaymentFrequency.NONE) "Sin frecuencia" else freq.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (selectedFrequency == FlexiblePaymentFrequency.WEEKLY) {
                val weekDaysOrder = remember {
                    listOf(
                        Calendar.MONDAY to "Lun",
                        Calendar.TUESDAY to "Mar",
                        Calendar.WEDNESDAY to "Mié",
                        Calendar.THURSDAY to "Jue",
                        Calendar.FRIDAY to "Vie",
                        Calendar.SATURDAY to "Sáb",
                        Calendar.SUNDAY to "Dom"
                    )
                }
                Text(
                    text = "Día de inicio de semana (pide siguiente pago)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    weekDaysOrder.forEach { (dow, shortName) ->
                        val isDaySelected = dow == selectedWeekStartDayOfWeek
                        Surface(
                            onClick = { onSelectWeekStartDayOfWeek(dow) },
                            shape = RoundedCornerShape(8.dp),
                            color = if (isDaySelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isDaySelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("${testTagPrefix}_week_start_$dow")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = shortName,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDaySelected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = if (selectedFrequency == FlexiblePaymentFrequency.WEEKLY) {
                    "Cada semana inicia en ${PaymentPlan.shortDayOfWeekLabel(selectedWeekStartDayOfWeek)} y ese día solicita el siguiente abono."
                } else {
                    selectedFrequency.description
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun resolveContributionAccountVisual(account: FinancialAccount): Pair<androidx.compose.ui.graphics.vector.ImageVector, Color> {
    val type = runCatching { FinancialAccountType.valueOf(account.accountType) }
        .getOrDefault(FinancialAccountType.CASH)
    val icon = when (type) {
        FinancialAccountType.CASH -> Icons.Default.Payments
        FinancialAccountType.WALLET -> Icons.Default.AccountBalanceWallet
        FinancialAccountType.PETTY_CASH -> Icons.Default.Savings
        FinancialAccountType.BANK -> Icons.Default.AccountBalance
        FinancialAccountType.DIGITAL -> Icons.Default.CreditCard
        FinancialAccountType.CUSTOM -> Icons.Default.AccountBalanceWallet
    }
    val color = when (account.colorKey.lowercase()) {
        "emerald" -> Color(0xFF10B981)
        "amber" -> Color(0xFFF59E0B)
        "teal" -> Color(0xFF14B8A6)
        "blue" -> Color(0xFF3B82F6)
        "purple" -> Color(0xFF8B5CF6)
        "cyan" -> Color(0xFF06B6D4)
        "rose" -> Color(0xFFF43F5E)
        else -> Color(0xFF10B981)
    }
    return icon to color
}

@Composable
fun ContributionStatusSelector(
    selectedStatus: ContributionStatus,
    onSelectStatus: (ContributionStatus) -> Unit,
    tagPrefix: String = "contribution_status",
    availableAccounts: List<FinancialAccount> = emptyList(),
    selectedAccountId: String = PaymentContribution.DEFAULT_CASH_ACCOUNT_ID,
    onSelectAccount: (FinancialAccount) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val directBlue = if (isDarkThemeActive) Color(0xFF60A5FA) else Color(0xFF2563EB)
    val directBlueBg = if (isDarkThemeActive) Color(0xFF1E3A8A).copy(alpha = 0.45f) else Color(0xFFDBEAFE)

    val effectiveAccounts = remember(availableAccounts) {
        availableAccounts.ifEmpty { FinancialAccount.defaultPresetAccounts("") }
    }
    val currentSelectedAccount = remember(selectedAccountId, effectiveAccounts) {
        effectiveAccounts.find { it.id == selectedAccountId } ?: effectiveAccounts.first()
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Estatus de la aportación",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val isEnCaja = selectedStatus == ContributionStatus.EN_CAJA
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectStatus(ContributionStatus.EN_CAJA) }
                    .testTag("${tagPrefix}_en_caja"),
                shape = RoundedCornerShape(12.dp),
                color = if (isEnCaja) TrafficGreenBg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = BorderStroke(
                    width = if (isEnCaja) 1.5.dp else 1.dp,
                    color = if (isEnCaja) TrafficGreen else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Savings,
                        contentDescription = null,
                        tint = if (isEnCaja) TrafficGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "En caja",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isEnCaja) TrafficGreen else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isEnCaja) "Guardado en ${currentSelectedAccount.name}" else "Se guarda en cuenta",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            val isPagado = selectedStatus == ContributionStatus.PAGADO
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectStatus(ContributionStatus.PAGADO) }
                    .testTag("${tagPrefix}_pagado"),
                shape = RoundedCornerShape(12.dp),
                color = if (isPagado) directBlueBg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = BorderStroke(
                    width = if (isPagado) 1.5.dp else 1.dp,
                    color = if (isPagado) directBlue else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = if (isPagado) directBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "Pagado",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isPagado) directBlue else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Entregado directo",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Account Selector shown when "En caja" is selected
        AnimatedVisibility(visible = selectedStatus == ContributionStatus.EN_CAJA) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                border = BorderStroke(1.dp, TrafficGreen.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${tagPrefix}_account_selector_section")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "¿En qué cuenta está guardada esta aportación?",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = currentSelectedAccount.name,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = TrafficGreen
                        )
                    }

                    val chunkedAccounts = remember(effectiveAccounts) {
                        effectiveAccounts.chunked(3)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        chunkedAccounts.forEach { rowAccounts ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowAccounts.forEach { acc ->
                                    val isSelectedAcc = acc.id == currentSelectedAccount.id
                                    val (accIcon, accAccent) = resolveContributionAccountVisual(acc)
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onSelectAccount(acc) }
                                            .testTag("${tagPrefix}_account_chip_${acc.id}"),
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isSelectedAcc) {
                                            accAccent.copy(alpha = if (isDarkThemeActive) 0.24f else 0.14f)
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        },
                                        border = BorderStroke(
                                            width = if (isSelectedAcc) 1.5.dp else 1.dp,
                                            color = if (isSelectedAcc) accAccent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = accIcon,
                                                contentDescription = null,
                                                tint = if (isSelectedAcc) accAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = acc.name,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (isSelectedAcc) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                color = if (isSelectedAcc) accAccent else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                repeat((3 - rowAccounts.size).coerceAtLeast(0)) {
                                    Spacer(modifier = Modifier.weight(1f))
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
fun ContributionStatusBadge(
    status: ContributionStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accountName: String? = null
) {
    val isPagado = status == ContributionStatus.PAGADO
    val directBlue = if (isDarkThemeActive) Color(0xFF60A5FA) else Color(0xFF2563EB)
    val directBlueBg = if (isDarkThemeActive) Color(0xFF1E3A8A).copy(alpha = 0.45f) else Color(0xFFDBEAFE)

    val badgeColor = if (isPagado) directBlue else TrafficGreen
    val badgeBg = if (isPagado) directBlueBg else TrafficGreenBg
    val badgeText = if (!isPagado && !accountName.isNullOrBlank()) {
        "${status.label} • $accountName"
    } else {
        status.label
    }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(8.dp),
        color = badgeBg,
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (isPagado) Icons.Default.CheckCircle else Icons.Default.Savings,
                contentDescription = badgeText,
                tint = badgeColor,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = badgeColor
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun EditContributionDialog(
    contribution: PaymentContribution,
    availableAccounts: List<FinancialAccount> = emptyList(),
    payrollEmployees: List<EmployeeRecord> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (
        newAmount: Double,
        newDateMillis: Long,
        newNote: String,
        newStatus: ContributionStatus,
        newAccountId: String,
        newAccountName: String,
        newEmployeeId: String?
    ) -> Unit,
    onDelete: () -> Unit
) {
    val effectiveAccounts = remember(availableAccounts, contribution.userId) {
        availableAccounts.ifEmpty { FinancialAccount.defaultPresetAccounts(contribution.userId) }
    }
    val initialAccount = remember(contribution.id, contribution.accountId, contribution.accountName, effectiveAccounts) {
        effectiveAccounts.find { it.id == contribution.accountId }
            ?: effectiveAccounts.find { it.name.equals(contribution.accountName, ignoreCase = true) }
            ?: effectiveAccounts.firstOrNull()
            ?: FinancialAccount(
                id = PaymentContribution.DEFAULT_CASH_ACCOUNT_ID,
                userId = contribution.userId,
                name = PaymentContribution.DEFAULT_CASH_ACCOUNT_NAME
            )
    }
    val initialEmployeeId = remember(contribution.id, contribution.note, payrollEmployees) {
        val tagged = contribution.payrollEmployeeId
        when {
            tagged.isNotBlank() && payrollEmployees.any { it.id == tagged } -> tagged
            else -> payrollEmployees.firstOrNull {
                LedgerViewModel.contributionMatchesPayrollEmployee(contribution, it)
            }?.id.orEmpty()
        }
    }

    var amountText by rememberSaveable(contribution.id) {
        mutableStateOf(
            if (contribution.amount % 1.0 == 0.0) {
                contribution.amount.toLong().toString()
            } else {
                contribution.amount.toString()
            }
        )
    }
    var noteText by rememberSaveable(contribution.id) {
        mutableStateOf(cleanWhatsAppMarker(contribution.note))
    }
    var dateMillis by rememberSaveable(contribution.id) { mutableLongStateOf(contribution.dateMillis) }
    var statusName by rememberSaveable(contribution.id) {
        mutableStateOf(contribution.contributionStatus.name)
    }
    val selectedStatus = remember(statusName) {
        runCatching { ContributionStatus.valueOf(statusName) }
            .getOrDefault(contribution.contributionStatus)
    }
    var selectedAccountId by rememberSaveable(contribution.id) {
        mutableStateOf(initialAccount.id)
    }
    val selectedAccount = remember(selectedAccountId, effectiveAccounts, initialAccount) {
        effectiveAccounts.find { it.id == selectedAccountId } ?: initialAccount
    }
    var selectedEmployeeId by rememberSaveable(contribution.id) {
        mutableStateOf(initialEmployeeId)
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = PaymentPlan.localMillisToUtcPickerMillis(dateMillis)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let {
                            dateMillis = PaymentPlan.utcPickerMillisToLocalNoonMillis(it)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Aceptar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancelar")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Confirmar eliminación", fontWeight = FontWeight.Bold) },
            text = {
                Text("¿Seguro que deseas eliminar este aporte de $${formatAmount(contribution.amount)}? El saldo de la cuenta se actualizará automáticamente.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_contribution_btn")
                ) {
                    Text("Sí, eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancelar")
                }
            }
        )
        return
    }

    SafeFormAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Editar Aporte", fontWeight = FontWeight.Bold)
                IconButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.testTag("delete_contribution_dialog_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Eliminar aporte",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ContributionStatusSelector(
                    selectedStatus = selectedStatus,
                    onSelectStatus = { statusName = it.name },
                    tagPrefix = "edit_contrib_status",
                    availableAccounts = effectiveAccounts,
                    selectedAccountId = selectedAccount.id,
                    onSelectAccount = { acc -> selectedAccountId = acc.id }
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Monto del aporte ($)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_contribution_amount_input")
                )

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showDatePicker = true },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = "Fecha del aporte",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Fecha del aporte (toca para cambiar)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formatReadableDate(dateMillis),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (payrollEmployees.isNotEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Empleado vinculado",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            payrollEmployees.forEach { emp ->
                                FilterChip(
                                    selected = selectedEmployeeId == emp.id,
                                    onClick = {
                                        selectedEmployeeId = emp.id
                                        if (noteText.isBlank()) {
                                            noteText = if (selectedStatus == ContributionStatus.EN_CAJA) {
                                                "Apartado nómina: ${emp.name}"
                                            } else {
                                                "Pago nómina: ${emp.name}"
                                            }
                                        }
                                    },
                                    label = { Text(emp.name, fontWeight = FontWeight.SemiBold) },
                                    modifier = Modifier.testTag("edit_contrib_emp_chip_${emp.id}")
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Nota / Concepto") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_contribution_note_input")
                )
            }
        },
        confirmButton = {
            val parsed = amountText.toDoubleOrNull() ?: 0.0
            val employeeValid = payrollEmployees.isEmpty() || selectedEmployeeId.isNotBlank()
            Button(
                onClick = {
                    if (parsed > 0.0 && employeeValid) {
                        onSave(
                            parsed,
                            dateMillis,
                            noteText,
                            selectedStatus,
                            selectedAccount.id,
                            selectedAccount.name,
                            selectedEmployeeId.takeIf { it.isNotBlank() }
                        )
                    }
                },
                enabled = parsed > 0.0 && employeeValid,
                modifier = Modifier.testTag("save_edited_contribution_btn")
            ) {
                Text("Guardar cambios")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

/**
 * Bottom sheet form for creating a new Payment Plan ("Plan de Pagos").
 * Includes:
 * - Plan name
 * - Start date (when contributions begin)
 * - Payment date (deadline for the payment)
 * - Recurring payment? (toggle switch)
 * - Frequency (only if recurring is enabled: weekly, biweekly, monthly)
 * - Number of payments (how many times repeated)
 * - Payment amount (per installment if recurring; total debt if not recurring)
 * - Live Preview formatted as: "Plan Name & [ 1 / (total number of payments) ]" with payment date and amount.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatePaymentPlanSheet(
    nonWorkingDateKeys: Set<String> = emptySet(),
    existingPlans: List<PaymentPlan> = emptyList(),
    onDismiss: () -> Unit,
    onCreatePlan: (
        name: String,
        startDateMillis: Long,
        dueDateMillis: Long,
        isRecurring: Boolean,
        frequency: PaymentPlanFrequency,
        totalInstallments: Int,
        paymentAmount: Double,
        minimumContributionAmount: Double,
        flexibleFrequency: FlexiblePaymentFrequency,
        flexibleWeekStartDayOfWeek: Int?
    ) -> Unit
) {
    val context = LocalContext.current
    val customReadyGroups by remember(context) {
        ReadyAccountGroupStore.observeCustomGroups(context)
    }.collectAsStateWithLifecycle()

    val defaultStartMillis = remember { System.currentTimeMillis() }
    val defaultDueMillis = remember {
        Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 6)
        }.timeInMillis
    }

    var isFlexibleMinimumMode by rememberSaveable { mutableStateOf(false) }
    var planName by rememberSaveable { mutableStateOf("") }
    var startDateMillis by rememberSaveable { mutableLongStateOf(defaultStartMillis) }
    var dueDateMillis by rememberSaveable { mutableLongStateOf(defaultDueMillis) }
    var isRecurring by rememberSaveable { mutableStateOf(false) }
    var selectedFrequency by rememberSaveable { mutableStateOf(PaymentPlanFrequency.WEEKLY) }
    var selectedFlexibleFrequency by rememberSaveable { mutableStateOf(FlexiblePaymentFrequency.WEEKLY) }
    var selectedFlexibleWeekStartDay by rememberSaveable { mutableIntStateOf(Calendar.MONDAY) }
    var hasUserCustomizedWeekStart by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(planName) {
        if (!hasUserCustomizedWeekStart && PaymentPlan.isCadenaDeOroPlanName(planName)) {
            selectedFlexibleWeekStartDay = Calendar.SATURDAY
        }
    }
    var installmentsText by rememberSaveable { mutableStateOf("2") }
    var amountText by rememberSaveable { mutableStateOf("") }
    var minimumContributionText by rememberSaveable { mutableStateOf("") }

    var showStartDatePicker by remember { mutableStateOf(false) }
    var showDueDatePicker by remember { mutableStateOf(false) }
    var frequencyDropdownExpanded by remember { mutableStateOf(false) }
    var pendingGroupMatchPrompt by remember { mutableStateOf<PaymentPlan.ExistingMotivoMatch?>(null) }

    val existingAutoGroupLabel = remember(planName, customReadyGroups) {
        PaymentPlan.resolveReadyAccountGroupLabel(
            name = planName,
            displayLabel = planName,
            customGroupLabels = customReadyGroups
        )
    }

    if (showStartDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = PaymentPlan.localMillisToUtcPickerMillis(startDateMillis)
        )
        DatePickerDialog(
            onDismissRequest = { showStartDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { picked ->
                            val localPicked = PaymentPlan.utcPickerMillisToLocalNoonMillis(picked)
                            startDateMillis = localPicked
                            if (PaymentPlan.startOfDayMillis(dueDateMillis) < PaymentPlan.startOfDayMillis(localPicked)) {
                                dueDateMillis = localPicked
                            }
                        }
                        showStartDatePicker = false
                    }
                ) {
                    Text("Aceptar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showStartDatePicker = false }) {
                    Text("Cancelar")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showDueDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = PaymentPlan.localMillisToUtcPickerMillis(dueDateMillis)
        )
        DatePickerDialog(
            onDismissRequest = { showDueDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { picked ->
                            dueDateMillis = PaymentPlan.utcPickerMillisToLocalNoonMillis(picked)
                        }
                        showDueDatePicker = false
                    }
                ) {
                    Text("Aceptar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDueDatePicker = false }) {
                    Text("Cancelar")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    val effectiveInstallments = if (!isFlexibleMinimumMode && isRecurring) {
        (installmentsText.toIntOrNull() ?: 1).coerceIn(1, 120)
    } else {
        1
    }
    val parsedAmount = amountText.toDoubleOrNull() ?: 0.0
    val parsedMinContribution = minimumContributionText.toDoubleOrNull() ?: 0.0
    val previewName = planName.trim().ifBlank {
        if (isFlexibleMinimumMode) "Cadena de oro" else "Mi Plan"
    }

    val firstInstallmentBusinessDays = PaymentPlan.countBusinessDaysMonToSat(
        fromMillis = startDateMillis,
        toMillis = dueDateMillis,
        nonWorkingDateKeys = nonWorkingDateKeys
    )
    val firstInstallmentSuggestedDaily = if (parsedAmount > 0.0) {
        val candidate = PaymentPlan.roundToNearestTen(parsedAmount / firstInstallmentBusinessDays.toDouble())
        if (firstInstallmentBusinessDays <= 1 || candidate >= parsedAmount) parsedAmount else candidate
    } else {
        0.0
    }

    SafeModalDialog(
        onDismissRequest = onDismiss,
        maxWidth = 560.dp
    ) { maxAvailableHeight ->
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxAvailableHeight)
                .testTag("create_payment_plan_centered_dialog"),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Pinned Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 8.dp, top = 12.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Nuevo Plan de Pago",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar formulario")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 0. Mode Selector: Fecha Fija vs Abono Libre con Mínimo
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { isFlexibleMinimumMode = false }
                                .testTag("plan_mode_fixed_btn"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (!isFlexibleMinimumMode) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            },
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (!isFlexibleMinimumMode) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Fecha Fija / Plazo",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (!isFlexibleMinimumMode) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                Text(
                                    text = "Pago diario o semanal con fecha límite",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (!isFlexibleMinimumMode) {
                                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { isFlexibleMinimumMode = true }
                                .testTag("plan_mode_flexible_min_btn"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (isFlexibleMinimumMode) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            },
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isFlexibleMinimumMode) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Abono Libre",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isFlexibleMinimumMode) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                Text(
                                    text = "Con abono mínimo y aportes mayores libres",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isFlexibleMinimumMode) {
                                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }

                    // 1. Plan Name
                    OutlinedTextField(
                        value = planName,
                        onValueChange = { planName = it },
                        label = { Text("Nombre del plan") },
                        placeholder = {
                            Text(
                                if (isFlexibleMinimumMode) {
                                    "Ej. Cadena de oro, Joyería, Préstamo"
                                } else {
                                    "Ej. Renta del local, Proveedor de harina"
                                }
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("plan_name_input")
                    )

                    existingAutoGroupLabel?.let { autoGroup ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("create_plan_auto_group_hint"),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                        ) {
                            Text(
                                text = "Se agrupará automáticamente en la tarjeta de \"$autoGroup\" dentro de Cuentas Listas.",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }

                    if (!isFlexibleMinimumMode) {
                        // 2. Start Date & Payment Date (tappable anywhere on each card)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { showStartDatePicker = true }
                                    .testTag("plan_start_date_selector"),
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.CalendarMonth,
                                            contentDescription = "Fecha de inicio",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Fecha de inicio",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = formatReadableDate(startDateMillis),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { showDueDatePicker = true }
                                    .testTag("plan_due_date_selector"),
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Schedule,
                                            contentDescription = "Fecha de pago",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Fecha de pago",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = formatReadableDate(dueDateMillis),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }

                        // 3. Recurring payment toggle switch
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { isRecurring = !isRecurring },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.EventRepeat,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = "¿Pago recurrente?",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (isRecurring) {
                                                "Se repetirá según la frecuencia y número de pagos"
                                            } else {
                                                "Pago único con fecha límite fija"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = isRecurring,
                                    onCheckedChange = { isRecurring = it },
                                    modifier = Modifier.testTag("plan_recurring_switch")
                                )
                            }
                        }

                        // 4. Frequency & Number of payments (only if recurring is enabled)
                        AnimatedVisibility(visible = isRecurring) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    OutlinedTextField(
                                        value = selectedFrequency.label,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("Frecuencia de pago") },
                                        trailingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.ArrowDropDown,
                                                contentDescription = "Seleccionar frecuencia"
                                            )
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .matchParentSize()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { frequencyDropdownExpanded = true }
                                            .testTag("plan_frequency_dropdown")
                                    )
                                }

                                if (frequencyDropdownExpanded) {
                                    CenteredSelectionPopupDialog(
                                        title = "Frecuencia de Pago",
                                        subtitle = "Intervalo entre pagos recurrentes",
                                        headerIcon = Icons.Default.EventRepeat,
                                        accentColor = MaterialTheme.colorScheme.primary,
                                        options = listOf(
                                            PaymentPlanFrequency.WEEKLY,
                                            PaymentPlanFrequency.BIWEEKLY,
                                            PaymentPlanFrequency.MONTHLY
                                        ).map { freq ->
                                            PopupSelectorOption(
                                                value = freq,
                                                label = freq.label,
                                                icon = Icons.Default.EventRepeat,
                                                isSelected = freq == selectedFrequency
                                            )
                                        },
                                        onSelectOption = { freq ->
                                            selectedFrequency = freq
                                            frequencyDropdownExpanded = false
                                        },
                                        onDismiss = { frequencyDropdownExpanded = false },
                                        testTag = "plan_frequency_popup_dialog"
                                    )
                                }

                                OutlinedTextField(
                                    value = installmentsText,
                                    onValueChange = { installmentsText = it.filter { ch -> ch.isDigit() } },
                                    label = { Text("Número de pagos (veces que se repetirá)") },
                                    placeholder = { Text("Ej. 4") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("plan_installments_input")
                                )
                            }
                        }
                    }

                    // 5. Payment amount (total debt or installment amount)
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = {
                            Text(
                                when {
                                    isFlexibleMinimumMode -> "Costo o deuda total ($)"
                                    isRecurring -> "Monto del pago (por cada exhibición / cuota)"
                                    else -> "Monto del pago (total de la deuda)"
                                }
                            )
                        },
                        placeholder = { Text(if (isFlexibleMinimumMode) "Ej. 4900" else "Ej. 1200") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("plan_amount_input")
                    )

                    if (isFlexibleMinimumMode) {
                        OutlinedTextField(
                            value = minimumContributionText,
                            onValueChange = { minimumContributionText = it },
                            label = { Text("Abono mínimo requerido ($)") },
                            placeholder = { Text("Ej. 300") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("plan_min_contribution_input")
                        )

                        FlexibleFrequencySelectorSection(
                            selectedFrequency = selectedFlexibleFrequency,
                            onSelectFrequency = { selectedFlexibleFrequency = it },
                            selectedWeekStartDayOfWeek = selectedFlexibleWeekStartDay,
                            onSelectWeekStartDayOfWeek = {
                                hasUserCustomizedWeekStart = true
                                selectedFlexibleWeekStartDay = it
                            },
                            testTagPrefix = "create_flex_freq"
                        )
                    }

                    // 6. Live Preview (for standard plans, shown ONLY when recurring payment is enabled)
                    AnimatedVisibility(visible = isFlexibleMinimumMode || isRecurring) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("plan_live_preview_card"),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (isFlexibleMinimumMode) {
                                    val effectiveMin = parsedMinContribution.coerceAtLeast(1.0)
                                    val estimatedMaxInstallments = if (parsedAmount > 0.0 && parsedMinContribution > 0.0) {
                                        kotlin.math.ceil(parsedAmount / effectiveMin).toInt().coerceAtLeast(1)
                                    } else {
                                        0
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "VISTA PREVIA • ABONO LIBRE",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        if (parsedMinContribution > 0.0) {
                                            Text(
                                                text = "Mín. $${formatAmount(parsedMinContribution)} • ${selectedFlexibleFrequency.shortLabel}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = previewName,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "$${formatAmount(parsedAmount)}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            Text(
                                                text = if (estimatedMaxInstallments > 0) {
                                                    "Abono mín. $${formatAmount(parsedMinContribution)} (${selectedFlexibleFrequency.shortLabel}) • ~$estimatedMaxInstallments abonos al mínimo. ${selectedFlexibleFrequency.description}."
                                                } else {
                                                    "Define el total, abono mínimo y frecuencia. ${selectedFlexibleFrequency.description}."
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "VISTA PREVIA DE PAGOS",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        if (parsedAmount > 0.0) {
                                            Text(
                                                text = "Aporte diario est.: $${formatAmount(firstInstallmentSuggestedDaily)}/día",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }

                                    val previewCount = effectiveInstallments.coerceAtMost(5)
                                    val activeFreq = if (isRecurring) selectedFrequency else PaymentPlanFrequency.NONE

                                    (1..previewCount).forEach { index ->
                                        val itemDue = PaymentPlan.advanceDateByFrequency(dueDateMillis, activeFreq, index - 1)
                                        val formattedLabel = if (effectiveInstallments > 1) {
                                            PaymentPlan.formatInstallmentLabel(
                                                planName = previewName,
                                                installmentIndex = index,
                                                totalInstallments = effectiveInstallments
                                            )
                                        } else {
                                            previewName
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surface,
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
                                                        text = formattedLabel,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    Text(
                                                        text = "Fecha de pago: ${formatReadableDate(itemDue)}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Text(
                                                    text = "$${formatAmount(parsedAmount)}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }

                                    if (effectiveInstallments > previewCount) {
                                        Text(
                                            text = "+ ${effectiveInstallments - previewCount} pago(s) adicional(es) hasta '${
                                                PaymentPlan.formatInstallmentLabel(
                                                    previewName,
                                                    effectiveInstallments,
                                                    effectiveInstallments
                                                )
                                            }'",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                // Pinned Action Buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = "Cancelar",
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    val canCreate = if (isFlexibleMinimumMode) {
                        planName.isNotBlank() &&
                            parsedAmount > 0.0 &&
                            parsedMinContribution > 0.0 &&
                            parsedMinContribution <= parsedAmount
                    } else {
                        planName.isNotBlank() &&
                            parsedAmount > 0.0 &&
                            dueDateMillis >= PaymentPlan.startOfDayMillis(startDateMillis)
                    }

                    val dispatchPlanCreation = {
                        val effectiveDue = if (isFlexibleMinimumMode) {
                            Calendar.getInstance().apply {
                                timeInMillis = startDateMillis
                                add(Calendar.YEAR, 2)
                            }.timeInMillis
                        } else {
                            dueDateMillis
                        }
                        onCreatePlan(
                            planName.trim(),
                            startDateMillis,
                            effectiveDue,
                            if (isFlexibleMinimumMode) false else isRecurring,
                            if (!isFlexibleMinimumMode && isRecurring) selectedFrequency else PaymentPlanFrequency.NONE,
                            effectiveInstallments,
                            parsedAmount,
                            if (isFlexibleMinimumMode) parsedMinContribution else 0.0,
                            if (isFlexibleMinimumMode) selectedFlexibleFrequency else FlexiblePaymentFrequency.NONE,
                            if (isFlexibleMinimumMode && selectedFlexibleFrequency == FlexiblePaymentFrequency.WEEKLY) {
                                selectedFlexibleWeekStartDay
                            } else {
                                null
                            }
                        )
                        onDismiss()
                    }

                    pendingGroupMatchPrompt?.let { match ->
                        SafeFormAlertDialog(
                            onDismissRequest = { pendingGroupMatchPrompt = null },
                            title = {
                                Text(
                                    text = "¿Agrupar en Cuentas Listas?",
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        text = "Este plan coincide con cuentas que ya tienes registradas:",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            match.matchedPlanBaseNames.take(3).forEach { existingTitle ->
                                                Text(
                                                    text = "• $existingTitle",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (match.matchedPlanBaseNames.size > 3) {
                                                Text(
                                                    text = "... y ${match.matchedPlanBaseNames.size - 3} más",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "¿Quieres agrupar \"${planName.trim()}\" junto con ellas en una sola tarjeta de \"${match.suggestedGroupName}\" en la vista de Cuentas Listas?",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        ReadyAccountGroupStore.addCustomGroup(context, match.suggestedGroupName)
                                        pendingGroupMatchPrompt = null
                                        dispatchPlanCreation()
                                    },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("confirm_group_new_plan_btn")
                                ) {
                                    Text(
                                        text = "Sí, agrupar",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            },
                            dismissButton = {
                                OutlinedButton(
                                    onClick = {
                                        pendingGroupMatchPrompt = null
                                        dispatchPlanCreation()
                                    },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("skip_group_new_plan_btn")
                                ) {
                                    Text(
                                        text = "No, dejar separada",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        )
                    }

                    Button(
                        onClick = {
                            if (canCreate) {
                                val match = PaymentPlan.findMatchingExistingMotivo(
                                    newPlanName = planName.trim(),
                                    existingPlans = existingPlans,
                                    customGroupLabels = customReadyGroups
                                )
                                if (match != null) {
                                    pendingGroupMatchPrompt = match
                                } else {
                                    dispatchPlanCreation()
                                }
                            }
                        },
                        enabled = canCreate,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_payment_plan_btn"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = "Crear Plan",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private fun dayOfWeekSpanishName(millis: Long): String {
    val normalized = PaymentPlan.normalizeCalendarDateMillis(millis)
    val cal = Calendar.getInstance().apply { timeInMillis = normalized }
    return when (cal.get(Calendar.DAY_OF_WEEK)) {
        Calendar.MONDAY -> "Lunes"
        Calendar.TUESDAY -> "Martes"
        Calendar.WEDNESDAY -> "Miércoles"
        Calendar.THURSDAY -> "Jueves"
        Calendar.FRIDAY -> "Viernes"
        Calendar.SATURDAY -> "Sábado"
        Calendar.SUNDAY -> "Domingo"
        else -> ""
    }
}

private fun formatReadableDate(millis: Long): String {
    val normalized = PaymentPlan.normalizeCalendarDateMillis(millis)
    val formatter = SimpleDateFormat("dd MMM yyyy", Locale("es", "MX"))
    return formatter.format(Date(normalized))
}

@Composable
private fun SectionWeekHeader(
    year: Long,
    weekOfYear: Long,
    isCurrentWeek: Boolean = false,
    rightLabel: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = if (isCurrentWeek) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.secondaryContainer
            }
        ) {
            val showSecYear = PaymentPlan.shouldDisplayYearForWeek(year, weekOfYear)
            val weekTitle = PaymentPlan.formatPayrollWeekTitle(year, weekOfYear)
            Text(
                text = (if (showSecYear) "Año $year • $weekTitle" else weekTitle) +
                    if (isCurrentWeek) " (Actual)" else "",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (isCurrentWeek) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
            )
        }
        Text(
            text = rightLabel,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EmptyLedgerState(
    title: String,
    subtitle: String,
    actionLabel: String,
    onActionClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.CalendarMonth,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onActionClick,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("empty_create_plan_btn")
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(actionLabel, fontWeight = FontWeight.Bold)
            }
        }
    }
}

data class ScheduledPaymentYearGroup(
    val year: Long,
    val weekGroups: List<PaymentPlanWeekGroup>,
    val totalPlansCount: Int,
    val totalRemainingInYear: Double
)

fun groupScheduledWeeksByYear(
    scheduledWeeks: List<PaymentPlanWeekGroup>
): List<ScheduledPaymentYearGroup> {
    if (scheduledWeeks.isEmpty()) return emptyList()
    return scheduledWeeks
        .groupBy { it.year }
        .entries
        .sortedBy { it.key }
        .map { (year, weeks) ->
            val sortedWeeks = weeks.sortedBy { it.weekOfYear }
            ScheduledPaymentYearGroup(
                year = year,
                weekGroups = sortedWeeks,
                totalPlansCount = sortedWeeks.sumOf { it.plans.size },
                totalRemainingInYear = sortedWeeks.sumOf { it.totalRemainingInWeek }
            )
        }
}


