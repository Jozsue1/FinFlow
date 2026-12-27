package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocalTaxi
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SyncAlt
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.rounded.Check
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Rect
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import android.view.inputmethod.InputMethodManager
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CategoryType
import com.example.data.model.InvestmentProduct
import com.example.data.model.LedgerCategory
import com.example.data.model.LedgerTransaction
import com.example.data.model.PaymentPlan
import com.example.data.model.PaymentStatus
import com.example.data.model.PointOfSale
import com.example.data.model.SundayConsignmentCalculator
import com.example.data.model.TransactionType
import com.example.ui.theme.AmberPending
import com.example.ui.theme.AmberPendingContainer
import com.example.ui.theme.InflowEmerald
import com.example.ui.theme.InflowEmeraldContainer
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.OnAmberPendingContainer
import com.example.ui.theme.OnInflowEmeraldContainer
import com.example.ui.theme.OnOutflowSlateContainer
import com.example.ui.theme.OutflowCopper
import com.example.ui.theme.OutflowSlate
import com.example.ui.theme.OutflowSlateContainer
import com.example.ui.theme.isDarkThemeActive
import com.example.ui.viewmodel.LedgerViewModel
import com.example.ui.viewmodel.YearWeekGroup
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Translates measurement units into Spanish (e.g., "liters" -> "litros", "packages" -> "paquetes").
 */
fun translateUnitToSpanish(rawUnit: String, quantity: Double = 2.0): String {
    val isSingular = abs(quantity - 1.0) < 0.0001
    return when (rawUnit.trim().lowercase()) {
        "venta_libre", "venta libre", "ventalibre", "libre" -> "Venta libre"
        "liters", "liter", "litros", "litro", "l", "lt", "lts" -> if (isSingular) "litro" else "litros"
        "kg", "kilograms", "kilogram", "kilogramos", "kilogramo", "kilos", "kilo" -> "kg"
        "grams", "gram", "gramos", "gramo", "g", "gr" -> if (isSingular) "gramo" else "gramos"
        "packages", "package", "paquetes", "paquete", "paq.", "paq" -> if (isSingular) "paquete" else "paquetes"
        "units", "unit", "unidades", "unidad", "pz.", "pz", "pza" -> if (isSingular) "unidad" else "unidades"
        "pieces", "piece", "piezas", "pieza" -> if (isSingular) "pieza" else "piezas"
        "bags", "bag", "bolsas", "bolsa" -> if (isSingular) "bolsa" else "bolsas"
        "bultos", "bulto" -> if (isSingular) "bulto" else "bultos"
        "costales", "costal" -> if (isSingular) "costal" else "costales"
        "boxes", "box", "cajas", "caja" -> if (isSingular) "caja" else "cajas"
        else -> rawUnit.trim()
    }
}

/**
 * Rounds a measurement quantity to at most 2 decimal places (e.g. 1.453488 -> 1.45).
 */
fun roundQuantity2Decimals(quantity: Double): Double {
    if (!quantity.isFinite()) return 0.0
    return kotlin.math.round(quantity * 100.0) / 100.0
}

/**
 * Formats a measurement quantity cleanly with at most 2 decimal digits,
 * stripping trailing zeros (e.g. 4.0 -> "4", 1.50 -> "1.5", 1.453488 -> "1.45").
 */
fun formatQuantityMax2Decimals(quantity: Double): String {
    val rounded = roundQuantity2Decimals(quantity)
    if (abs(rounded - rounded.toLong().toDouble()) < 0.0001) {
        return rounded.toLong().toString()
    }
    return String.format(Locale.US, "%.2f", rounded)
        .trimEnd('0')
        .trimEnd('.')
}

/**
 * Normalizes a stored unit key for dropdown selectors ("kg", "pieza", "bulto", "paquete", "litros", "venta_libre").
 */
fun normalizeProductUnitKey(rawUnit: String): String {
    return when (rawUnit.trim().lowercase()) {
        "venta_libre", "venta libre", "ventalibre", "libre" -> "venta_libre"
        "liters", "liter", "litros", "litro", "l", "lt", "lts" -> "litros"
        "packages", "package", "paquetes", "paquete", "paq.", "paq" -> "paquete"
        "bultos", "bulto", "costal", "costales" -> "bulto"
        "pieces", "piece", "piezas", "pieza", "units", "unit", "unidades", "unidad", "pz.", "pz", "pza" -> "pieza"
        "kg", "kilo", "kilos", "kilograms", "kilogram", "kilogramos" -> "kg"
        else -> rawUnit.trim().ifBlank { "kg" }
    }
}

private val UNIT_TRANSLATION_RULES = listOf(
    Regex("\\b1(?:\\.0+)?\\s+liters?\\b", RegexOption.IGNORE_CASE) to "1 litro",
    Regex("\\b(\\d+(?:\\.\\d+)?)\\s+liters?\\b", RegexOption.IGNORE_CASE) to "$1 litros",
    Regex("\\bliters\\b", RegexOption.IGNORE_CASE) to "litros",
    Regex("\\bliter\\b", RegexOption.IGNORE_CASE) to "litro",
    Regex("\\b1(?:\\.0+)?\\s+packages?\\b", RegexOption.IGNORE_CASE) to "1 paquete",
    Regex("\\b(\\d+(?:\\.\\d+)?)\\s+packages?\\b", RegexOption.IGNORE_CASE) to "$1 paquetes",
    Regex("\\bpackages\\b", RegexOption.IGNORE_CASE) to "paquetes",
    Regex("\\bpackage\\b", RegexOption.IGNORE_CASE) to "paquete",
    Regex("\\b1(?:\\.0+)?\\s+units?\\b", RegexOption.IGNORE_CASE) to "1 unidad",
    Regex("\\b(\\d+(?:\\.\\d+)?)\\s+units?\\b", RegexOption.IGNORE_CASE) to "$1 unidades",
    Regex("\\bunits\\b", RegexOption.IGNORE_CASE) to "unidades",
    Regex("\\bunit\\b", RegexOption.IGNORE_CASE) to "unidad",
    Regex("\\b1(?:\\.0+)?\\s+pieces?\\b", RegexOption.IGNORE_CASE) to "1 pieza",
    Regex("\\b(\\d+(?:\\.\\d+)?)\\s+pieces?\\b", RegexOption.IGNORE_CASE) to "$1 piezas",
    Regex("\\bpieces\\b", RegexOption.IGNORE_CASE) to "piezas",
    Regex("\\bpiece\\b", RegexOption.IGNORE_CASE) to "pieza",
    Regex("\\b1(?:\\.0+)?\\s+grams?\\b", RegexOption.IGNORE_CASE) to "1 gramo",
    Regex("\\b(\\d+(?:\\.\\d+)?)\\s+grams?\\b", RegexOption.IGNORE_CASE) to "$1 gramos",
    Regex("\\bgrams\\b", RegexOption.IGNORE_CASE) to "gramos",
    Regex("\\bgram\\b", RegexOption.IGNORE_CASE) to "gramo",
    Regex("\\bkilograms?\\b", RegexOption.IGNORE_CASE) to "kg"
)

private val UNIT_TRANSLATION_CACHE = java.util.concurrent.ConcurrentHashMap<String, String>(256)

/**
 * Translates English measurement units inside free-form text strings (e.g., "6 liters" -> "6 litros").
 */
fun translateUnitsInText(text: String): String {
    if (text.isBlank()) return text
    UNIT_TRANSLATION_CACHE[text]?.let { return it }
    var result = text
    for ((regex, replacement) in UNIT_TRANSLATION_RULES) {
        result = regex.replace(result, replacement)
    }
    if (UNIT_TRANSLATION_CACHE.size > 2000) {
        UNIT_TRANSLATION_CACHE.clear()
    }
    UNIT_TRANSLATION_CACHE[text] = result
    return result
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

/**
 * Computes the current soft keyboard (IME) bottom inset in pixels by inspecting both the
 * current window's root view (including Dialog windows) and the host Activity's decorView.
 */
fun computeSoftKeyboardBottomInsetPx(view: View): Int {
    val density = view.resources.displayMetrics.density
    val minKeyboardHeightPx = (110f * density).toInt()
    val hostDecorView = view.context.findHostActivity()?.window?.decorView
    val rootView = view.rootView

    var maxImePx = 0

    fun inspectViewInsets(target: View?) {
        if (target == null) return
        val insets = ViewCompat.getRootWindowInsets(target) ?: return
        val imeBottom = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
        if (imeBottom > maxImePx) {
            maxImePx = imeBottom
        }
        if (insets.isVisible(WindowInsetsCompat.Type.ime()) && maxImePx <= 0) {
            maxImePx = minKeyboardHeightPx
        }
    }

    inspectViewInsets(view)
    inspectViewInsets(rootView)
    if (hostDecorView != null && hostDecorView !== rootView) {
        inspectViewInsets(hostDecorView)
    }

    if (maxImePx > 0) return maxImePx

    // Fallback for OEMs/legacy dialog windows where WindowInsetsCompat.Type.ime() reports 0:
    // Compare full host decorView height against visible display frame minus navigation bar.
    val frameTarget = hostDecorView ?: rootView
    if (frameTarget.height > 0) {
        val visibleRect = Rect()
        frameTarget.getWindowVisibleDisplayFrame(visibleRect)
        if (visibleRect.height() > 0) {
            val navBottom = ViewCompat.getRootWindowInsets(frameTarget)
                ?.getInsets(WindowInsetsCompat.Type.navigationBars())
                ?.bottom ?: 0
            val diff = (frameTarget.height - visibleRect.bottom - navBottom).coerceAtLeast(0)
            if (diff > minKeyboardHeightPx) {
                return diff
            }
        }
    }
    return 0
}

/**
 * Synchronous check of whether the soft keyboard (IME) is currently visible.
 */
fun isSoftKeyboardCurrentlyVisible(view: View): Boolean {
    return computeSoftKeyboardBottomInsetPx(view) > 0
}

/**
 * Immediately hides the soft keyboard and clears input focus across both Compose and Android Views.
 */
fun dismissSoftKeyboardNow(
    view: View,
    keyboardController: SoftwareKeyboardController?,
    focusManager: FocusManager
) {
    keyboardController?.hide()
    focusManager.clearFocus(force = true)
    view.clearFocus()
    val imm = view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
    imm?.hideSoftInputFromWindow(view.windowToken, 0)
    view.context.findHostActivity()?.currentFocus?.let { focused ->
        imm?.hideSoftInputFromWindow(focused.windowToken, 0)
        focused.clearFocus()
    }
}

/**
 * Observes the current soft keyboard bottom inset in pixels reliably across both Activity
 * screens and edge-to-edge Dialog windows.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun rememberKeyboardBottomInsetPx(): Int {
    val view = LocalView.current
    val density = LocalDensity.current
    val composeImeBottomPx = WindowInsets.ime.getBottom(density)
    val composeImeVisible = WindowInsets.isImeVisible

    var nativeImeBottomPx by remember(view) {
        mutableIntStateOf(computeSoftKeyboardBottomInsetPx(view))
    }

    DisposableEffect(view) {
        val rootView = view.rootView
        val hostDecorView = view.context.findHostActivity()?.window?.decorView

        fun refresh() {
            val measured = computeSoftKeyboardBottomInsetPx(view)
            if (measured != nativeImeBottomPx) {
                nativeImeBottomPx = measured
            }
        }

        refresh()
        val listener = ViewTreeObserver.OnGlobalLayoutListener { refresh() }
        rootView.viewTreeObserver.addOnGlobalLayoutListener(listener)
        if (hostDecorView != null && hostDecorView !== rootView) {
            hostDecorView.viewTreeObserver.addOnGlobalLayoutListener(listener)
        }
        onDispose {
            if (rootView.viewTreeObserver.isAlive) {
                rootView.viewTreeObserver.removeOnGlobalLayoutListener(listener)
            }
            if (hostDecorView != null && hostDecorView !== rootView && hostDecorView.viewTreeObserver.isAlive) {
                hostDecorView.viewTreeObserver.removeOnGlobalLayoutListener(listener)
            }
        }
    }

    val fallbackVisiblePx = if (composeImeVisible) with(density) { 120.dp.roundToPx() } else 0
    return maxOf(composeImeBottomPx, nativeImeBottomPx, fallbackVisiblePx)
}

/**
 * Reactive boolean indicating whether the on-screen keyboard is currently open.
 */
@Composable
fun rememberIsKeyboardVisible(): Boolean {
    return rememberKeyboardBottomInsetPx() > 0
}

/**
 * Intercepts the system Back button when the on-screen keyboard (IME) is open inside a form,
 * bottom sheet, or dialog so that pressing Back closes the keyboard FIRST instead of dismissing
 * the entire form or navigating away.
 */
@Composable
fun KeyboardDismissOnBackHandler() {
    val view = LocalView.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val isImeVisible = rememberIsKeyboardVisible()

    BackHandler(enabled = isImeVisible) {
        dismissSoftKeyboardNow(
            view = view,
            keyboardController = keyboardController,
            focusManager = focusManager
        )
    }
}

@Composable
fun ConfirmDeleteTransactionDialog(
    transaction: LedgerTransaction,
    onDismiss: () -> Unit,
    onConfirmDelete: (LedgerTransaction) -> Unit
) {
    val isIncome = transaction.type == TransactionType.INCOME.name
    val typeLabel = if (isIncome) "ingreso" else "gasto"
    val concept = transaction.reason.ifBlank { transaction.category }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Confirmar eliminación",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "¿Estás seguro de que deseas eliminar este registro de $typeLabel?",
                    style = MaterialTheme.typography.bodyMedium
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = concept,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Monto: $${LedgerViewModel.formatAmount(transaction.amount)} • ${formatShortDate(transaction.dateMillis)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = "Esta acción no se puede deshacer.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirmDelete(transaction)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.testTag("confirm_delete_record_button")
            ) {
                Text("Sí, eliminar")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_delete_record_button")
            ) {
                Text("Cancelar")
            }
        }
    )
}

private val SHORT_DATE_FORMAT_THREAD_LOCAL = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("d 'de' MMM, yyyy", Locale("es", "MX"))
}

private val DAY_HEADER_DATE_FORMAT_THREAD_LOCAL = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("d 'de' MMM", Locale("es", "MX"))
}

private val DAY_GROUP_CALENDAR_THREAD_LOCAL = object : ThreadLocal<Calendar>() {
    override fun initialValue(): Calendar = Calendar.getInstance()
}

fun formatShortDate(millis: Long): String {
    if (millis <= 0L) return "Hoy"
    val normalized = PaymentPlan.normalizeCalendarDateMillis(millis)
    return SHORT_DATE_FORMAT_THREAD_LOCAL.get()!!.format(Date(normalized))
}

private val SPANISH_FULL_MONTH_NAMES = arrayOf(
    "Enero",
    "Febrero",
    "Marzo",
    "Abril",
    "Mayo",
    "Junio",
    "Julio",
    "Agosto",
    "Septiembre",
    "Octubre",
    "Noviembre",
    "Diciembre"
)

@Immutable
data class DayTransactionGroup(
    val dayKey: Long,
    val dayOfWeekName: String,
    val formattedDate: String,
    val transactions: List<LedgerTransaction>,
    val totalIncome: Double,
    val totalExpense: Double,
    val totalPendingExpense: Double,
    val totalGorditasSold: Long
)

fun groupTransactionsByDayOfWeek(transactions: List<LedgerTransaction>): List<DayTransactionGroup> {
    if (transactions.isEmpty()) return emptyList()
    val grouped = transactions.groupBy { tx ->
        PaymentPlan.startOfDayMillis(tx.dateMillis)
    }
    val cal = DAY_GROUP_CALENDAR_THREAD_LOCAL.get()!!
    return grouped.entries
        .sortedByDescending { it.key }
        .map { (dayStartMillis, dayTxs) ->
            val sortedTxs = dayTxs.sortedWith(
                compareBy<LedgerTransaction> {
                    if (it.type == TransactionType.EXPENSE.name && it.paymentStatus == PaymentStatus.PENDING.name) 0 else 1
                }.thenByDescending { PaymentPlan.normalizeCalendarDateMillis(it.dateMillis) }
            )
            cal.timeInMillis = dayStartMillis
            val dayName = when (cal.get(Calendar.DAY_OF_WEEK)) {
                Calendar.MONDAY -> "Lunes"
                Calendar.TUESDAY -> "Martes"
                Calendar.WEDNESDAY -> "Miércoles"
                Calendar.THURSDAY -> "Jueves"
                Calendar.FRIDAY -> "Viernes"
                Calendar.SATURDAY -> "Sábado"
                Calendar.SUNDAY -> "Domingo"
                else -> "Día"
            }
            val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
            val monthName = SPANISH_FULL_MONTH_NAMES.getOrElse(cal.get(Calendar.MONTH)) { "" }
            val fullDayMonthText = "$dayOfMonth de $monthName"

            val totalIncome = sortedTxs
                .filter { it.type == TransactionType.INCOME.name }
                .sumOf { it.amount }
            val totalExpense = sortedTxs
                .filter { it.type == TransactionType.EXPENSE.name && it.paymentStatus == PaymentStatus.PAID.name }
                .sumOf { it.amount }
            val totalPendingExpense = sortedTxs
                .filter { it.type == TransactionType.EXPENSE.name && it.paymentStatus == PaymentStatus.PENDING.name }
                .sumOf { it.amount }
            val totalGorditas = sortedTxs
                .filter { it.type == TransactionType.INCOME.name }
                .sumOf { it.gorditasSold }

            DayTransactionGroup(
                dayKey = dayStartMillis,
                dayOfWeekName = dayName,
                formattedDate = fullDayMonthText,
                transactions = sortedTxs,
                totalIncome = totalIncome,
                totalExpense = totalExpense,
                totalPendingExpense = totalPendingExpense,
                totalGorditasSold = totalGorditas
            )
        }
}

@Composable
fun YearWeekSectionHeader(
    group: YearWeekGroup,
    mode: TransactionType? = null,
    isCurrentWeek: Boolean = false,
    isExpanded: Boolean = true,
    onToggleExpand: (() -> Unit)? = null
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .then(
                if (onToggleExpand != null) {
                    Modifier
                        .clickable { onToggleExpand() }
                        .testTag("week_header_${group.year}_${group.weekOfYear}")
                } else {
                    Modifier.testTag("week_header_${group.year}_${group.weekOfYear}")
                }
            ),
        shape = RoundedCornerShape(14.dp),
        color = if (isCurrentWeek) {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        },
        border = if (isCurrentWeek) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        }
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
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                val showYearBadge = PaymentPlan.shouldDisplayYearForWeek(group.year, group.weekOfYear)
                Text(
                    text = "Semana ${PaymentPlan.formatWeekNumberPadded(group.weekOfYear)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (showYearBadge) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
                    ) {
                        Text(
                            text = "${group.year}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(horizontalAlignment = Alignment.End) {
                    when (mode) {
                        TransactionType.INCOME -> {
                            Text(
                                text = "+$${LedgerViewModel.formatAmount(group.totalIncome)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = InflowEmerald
                            )
                        }
                        TransactionType.EXPENSE -> {
                            Text(
                                text = "-$${LedgerViewModel.formatAmount(group.totalExpense + group.totalPendingExpense)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = OutflowSlate
                            )
                            if (group.totalPendingExpense > 0) {
                                Text(
                                    text = "Pendiente: $${LedgerViewModel.formatAmount(group.totalPendingExpense)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberPending
                                )
                            }
                        }
                        null -> {
                            val net = group.totalIncome - group.totalExpense
                            Text(
                                text = "${if (net >= 0) "+" else "-"}$${LedgerViewModel.formatAmount(kotlin.math.abs(net))}",
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = if (net >= 0) InflowEmerald else OutflowCopper
                            )
                        }
                    }
                }

                if (onToggleExpand != null) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (isExpanded) "Contraer semana" else "Desplegar semana",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun DayOfWeekSectionHeader(
    dayGroup: DayTransactionGroup,
    mode: TransactionType,
    isExpanded: Boolean = true,
    onToggleExpand: (() -> Unit)? = null
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp)
            .clip(RoundedCornerShape(10.dp))
            .then(
                if (onToggleExpand != null) {
                    Modifier
                        .clickable { onToggleExpand() }
                        .testTag("day_header_${dayGroup.dayKey}")
                } else {
                    Modifier.testTag("day_header_${dayGroup.dayKey}")
                }
            ),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (isExpanded) 0.55f else 0.35f),
        border = BorderStroke(
            width = 1.dp,
            color = if (isExpanded) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val hasPendingInDay = mode == TransactionType.EXPENSE &&
                (dayGroup.totalPendingExpense > 0.0 || dayGroup.transactions.any { it.paymentStatus == PaymentStatus.PENDING.name })
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                if (hasPendingInDay) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(AmberPending)
                            .testTag("day_pending_dot_${dayGroup.dayKey}")
                    )
                }
                Text(
                    text = "${dayGroup.dayOfWeekName} ${dayGroup.formattedDate}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                when (mode) {
                    TransactionType.INCOME -> {
                        Text(
                            text = "+$${LedgerViewModel.formatAmount(dayGroup.totalIncome)}",
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = InflowEmerald
                        )
                    }
                    TransactionType.EXPENSE -> {
                        val dayTotal = dayGroup.totalExpense + dayGroup.totalPendingExpense
                        Text(
                            text = "-$${LedgerViewModel.formatAmount(dayTotal)}",
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = OutflowSlate
                        )
                    }
                }
                if (onToggleExpand != null) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (isExpanded) "Contraer día" else "Desplegar día",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * Expandable week card that houses the expandable list of days with records inside a single
 * self-adjusting Card container, matching the visual style and behavior of "Fuentes de Ingreso"
 * in SummaryScreen.
 */
@Composable
fun ExpandableWeekLedgerCard(
    group: YearWeekGroup,
    mode: TransactionType,
    isCurrentWeek: Boolean,
    isWeekExpanded: Boolean,
    onToggleWeekExpand: () -> Unit,
    dayGroups: List<DayTransactionGroup>,
    isDayExpandedProvider: (DayTransactionGroup, Int) -> Boolean,
    onToggleDayExpand: (DayTransactionGroup, Boolean) -> Unit,
    onMarkAsPaid: (String) -> Unit,
    onDeleteTransaction: (LedgerTransaction) -> Unit,
    onSelectTransaction: (LedgerTransaction) -> Unit,
    modifier: Modifier = Modifier,
    isSelectionMode: Boolean = false,
    selectedTransactionIds: Set<String> = emptySet(),
    onLongPressTransaction: ((LedgerTransaction) -> Unit)? = null
) {
    val isIncome = mode == TransactionType.INCOME
    val accentColor = if (isIncome) MaterialTheme.colorScheme.primary else OutflowSlate
    val selectedCountInWeek = if (isSelectionMode && selectedTransactionIds.isNotEmpty()) {
        group.transactions.count { it.id in selectedTransactionIds }
    } else {
        0
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("week_card_${group.year}_${group.weekOfYear}"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = if (isCurrentWeek || isWeekExpanded) 1.2.dp else 1.dp,
            color = when {
                isCurrentWeek -> accentColor.copy(alpha = 0.45f)
                isWeekExpanded -> accentColor.copy(alpha = 0.3f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            // Main Week Header Row inside the Card ("Semana 46" + Total)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleWeekExpand() }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("week_header_${group.year}_${group.weekOfYear}"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val showYearBadge = PaymentPlan.shouldDisplayYearForWeek(group.year, group.weekOfYear)
                    Text(
                        text = "Semana ${PaymentPlan.formatWeekNumberPadded(group.weekOfYear)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (showYearBadge) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
                        ) {
                            Text(
                                text = "${group.year}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (selectedCountInWeek > 0) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFF10B981).copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "$selectedCountInWeek sel.",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkThemeActive) Color(0xFF34D399) else Color(0xFF059669),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(horizontalAlignment = Alignment.End) {
                        if (isIncome) {
                            Text(
                                text = "+$${LedgerViewModel.formatAmount(group.totalIncome)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.ExtraBold,
                                color = InflowEmerald
                            )
                        } else {
                            Text(
                                text = "-$${LedgerViewModel.formatAmount(group.totalExpense + group.totalPendingExpense)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.ExtraBold,
                                color = OutflowSlate
                            )
                            if (group.totalPendingExpense > 0) {
                                Text(
                                    text = "Pendiente: $${LedgerViewModel.formatAmount(group.totalPendingExpense)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberPending
                                )
                            }
                        }
                    }

                    Icon(
                        imageVector = if (isWeekExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (isWeekExpanded) "Contraer semana" else "Desplegar semana",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Expandable Body inside the Week Card: houses the list of Days with records
            AnimatedVisibility(
                visible = isWeekExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    dayGroups.forEachIndexed { dayIndex, dayGroup ->
                        val isDayExpanded = isDayExpandedProvider(dayGroup, dayIndex)

                        // Day container inside the Week Card (matches SummaryScreen "Fuentes de Ingreso" nested Surface)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isDayExpanded) {
                                    accentColor.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                // Clickable Day Header Row ("Viernes 13 de Noviembre" + Total)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onToggleDayExpand(dayGroup, isDayExpanded) }
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                        .testTag("day_header_${dayGroup.dayKey}"),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val hasPendingInDay = !isIncome &&
                                        (dayGroup.totalPendingExpense > 0.0 || dayGroup.transactions.any { it.paymentStatus == PaymentStatus.PENDING.name })
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        if (hasPendingInDay) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(AmberPending)
                                                    .testTag("day_pending_dot_${dayGroup.dayKey}")
                                            )
                                        }
                                        Text(
                                            text = "${dayGroup.dayOfWeekName} ${dayGroup.formattedDate}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (isIncome) {
                                            Text(
                                                text = "+$${LedgerViewModel.formatAmount(dayGroup.totalIncome)}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = InflowEmerald
                                            )
                                        } else {
                                            val dayTotal = dayGroup.totalExpense + dayGroup.totalPendingExpense
                                            Text(
                                                text = "-$${LedgerViewModel.formatAmount(dayTotal)}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = OutflowSlate
                                            )
                                        }

                                        Icon(
                                            imageVector = if (isDayExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = if (isDayExpanded) "Contraer día" else "Desplegar día",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                // Expandable Day Transactions inside the Day Surface (compact flat list)
                                AnimatedVisibility(
                                    visible = isDayExpanded,
                                    enter = expandVertically() + fadeIn(),
                                    exit = shrinkVertically() + fadeOut()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 10.dp, end = 10.dp, bottom = 6.dp)
                                    ) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                        dayGroup.transactions.forEachIndexed { index, tx ->
                                            TransactionCard(
                                                transaction = tx,
                                                onMarkAsPaid = onMarkAsPaid,
                                                onDelete = onDeleteTransaction,
                                                onSelect = onSelectTransaction,
                                                isSelectionMode = isSelectionMode,
                                                isSelected = isSelectionMode && tx.id in selectedTransactionIds,
                                                onLongClick = onLongPressTransaction
                                            )
                                            if (index < dayGroup.transactions.lastIndex) {
                                                HorizontalDivider(
                                                    modifier = Modifier.padding(start = 42.dp),
                                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)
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
}

private val WHATSAPP_MARKER_REGEX = Regex("\\[(?:WhatsApp|WA|PAGADO|EN_CAJA|(?:E|T):[^\\]]+)\\]\\s*", RegexOption.IGNORE_CASE)

fun cleanWhatsAppMarker(text: String): String {
    if (text.isBlank()) return text
    return WHATSAPP_MARKER_REGEX.replace(text, "").trim()
}

@Composable
fun WhatsAppOriginBadge(
    modifier: Modifier = Modifier,
    showLabel: Boolean = false
) {
    if (showLabel) {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(8.dp),
            color = Color(0xFF25D366).copy(alpha = 0.14f),
            border = BorderStroke(1.dp, Color(0xFF25D366).copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_whatsapp),
                    contentDescription = "Registrado por WhatsApp",
                    tint = Color.Unspecified,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "WhatsApp",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF16A34A)
                )
            }
        }
    } else {
        Icon(
            painter = painterResource(id = R.drawable.ic_whatsapp),
            contentDescription = "Registrado por WhatsApp",
            tint = Color.Unspecified,
            modifier = modifier.size(15.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TransactionCard(
    transaction: LedgerTransaction,
    onMarkAsPaid: (String) -> Unit,
    onDelete: (LedgerTransaction) -> Unit,
    modifier: Modifier = Modifier,
    onSelect: ((LedgerTransaction) -> Unit)? = null,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onLongClick: ((LedgerTransaction) -> Unit)? = null
) {
    val isIncome = transaction.type == TransactionType.INCOME.name
    val isPending = transaction.paymentStatus == PaymentStatus.PENDING.name
    val isInformationalPaid = !isPending
    val isPos = if (isIncome) {
        transaction.isPosSaleTransaction()
    } else {
        transaction.categoryType == CategoryType.POS.name
    }
    val isInvestment = transaction.categoryType == CategoryType.INVESTMENT.name ||
        transaction.category.equals("Investment", ignoreCase = true) ||
        transaction.category.equals("Inversión", ignoreCase = true) ||
        transaction.productName.isNotBlank()

    val hasProductInfo = !isIncome && (transaction.productName.isNotBlank() || transaction.productQuantity > 0.0)

    val primaryLabel = remember(transaction, isIncome, isPos, hasProductInfo) {
        when {
            isIncome && isPos -> {
                transaction.posName.ifBlank {
                    transaction.category.ifBlank {
                        translateUnitsInText(cleanWhatsAppMarker(transaction.reason))
                            .removePrefix("Venta PV:")
                            .substringBefore("(")
                            .trim()
                            .ifBlank { "Punto de Venta" }
                    }
                }
            }
            isIncome -> {
                translateUnitsInText(cleanWhatsAppMarker(transaction.reason).ifBlank { transaction.category.ifBlank { "Ingreso" } })
            }
            hasProductInfo -> {
                transaction.productName.ifBlank {
                    translateUnitsInText(cleanWhatsAppMarker(transaction.reason))
                        .substringBefore("(")
                        .trim()
                        .ifBlank { "Inversión" }
                }
            }
            else -> {
                translateUnitsInText(cleanWhatsAppMarker(transaction.reason).ifBlank { transaction.category.ifBlank { "Gasto" } })
            }
        }
    }

    val formattedQuantitySpanish = remember(transaction, hasProductInfo, isIncome, isPos) {
        if (isIncome && isPos) {
            val breakdown = transaction.parsePosPieceBreakdown(fallbackUnitPrice = transaction.posUnitPrice)
            buildList {
                if (transaction.gorditasSold > 0L) {
                    add("${transaction.gorditasSold} pz")
                }
                if (breakdown.lunchPieces > 0L) {
                    add("Alm ${breakdown.lunchPieces}")
                }
                if (breakdown.leftoverPieces > 0L) {
                    add("Qued ${breakdown.leftoverPieces}")
                }
                if (SundayConsignmentCalculator.isSunday(transaction.dateMillis) && transaction.gorditasSold > 0L) {
                    val supplierAmt = LedgerViewModel.formatAmount(
                        SundayConsignmentCalculator.calculate(
                            soldPieces = transaction.gorditasSold,
                            leftoverPieces = breakdown.leftoverPieces
                        ).supplierPayableAmount
                    )
                    add("Dom • Prov $$supplierAmt")
                }
                if (transaction.deductedExpenseAmount > 0.009) {
                    val dedReason = transaction.linkedExpenseReason.trim()
                    val dedAmt = LedgerViewModel.formatAmount(transaction.deductedExpenseAmount)
                    add(if (dedReason.isNotBlank()) "-$$dedAmt $dedReason" else "-$$dedAmt gasto")
                }
            }.joinToString(" • ")
        } else if (isIncome && transaction.gorditasSold > 0L) {
            "${transaction.gorditasSold} pz"
        } else if (hasProductInfo && InvestmentProduct.isFreeSaleUnit(transaction.productUnit)) {
            "Venta libre"
        } else if (hasProductInfo && transaction.productQuantity > 0.0) {
            val roundedQty = roundQuantity2Decimals(transaction.productQuantity)
            val qtyStr = formatQuantityMax2Decimals(roundedQty)
            val unitEs = translateUnitToSpanish(
                rawUnit = transaction.productUnit.ifBlank { "unidades" },
                quantity = roundedQty
            )
            "$qtyStr $unitEs"
        } else {
            ""
        }
    }

    val statusText = if (isPending) "Pendiente" else "Pagado"

    val selectionAccent = if (isDarkThemeActive) Color(0xFF34D399) else Color(0xFF059669)
    val selectionRowBg = when {
        isSelected -> selectionAccent.copy(alpha = if (isDarkThemeActive) 0.20f else 0.12f)
        else -> Color.Transparent
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(selectionRowBg)
            .then(
                if (isSelected) {
                    Modifier.border(
                        width = 1.25.dp,
                        color = selectionAccent.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(12.dp)
                    )
                } else {
                    Modifier
                }
            )
            .testTag("tx_card_${transaction.id}")
            .then(
                when {
                    onSelect != null && onLongClick != null -> Modifier.combinedClickable(
                        onClick = { onSelect(transaction) },
                        onLongClick = { onLongClick(transaction) }
                    )
                    onSelect != null -> Modifier.clickable { onSelect(transaction) }
                    onLongClick != null -> Modifier.combinedClickable(
                        onClick = {},
                        onLongClick = { onLongClick(transaction) }
                    )
                    else -> Modifier
                }
            )
            .padding(horizontal = if (isSelected) 8.dp else 4.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
        if (isSelectionMode) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) selectionAccent else MaterialTheme.colorScheme.surface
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
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isPending -> AmberPendingContainer
                            isIncome -> InflowEmeraldContainer
                            else -> OutflowSlateContainer
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                val icon = when {
                    isIncome && isInformationalPaid -> Icons.Default.CheckCircle
                    isPos -> Icons.Default.Storefront
                    isInvestment -> Icons.Default.Inventory2
                    isIncome -> Icons.AutoMirrored.Filled.TrendingUp
                    else -> Icons.AutoMirrored.Filled.TrendingDown
                }
                val tint = when {
                    isPending -> OnAmberPendingContainer
                    isIncome -> OnInflowEmeraldContainer
                    else -> OnOutflowSlateContainer
                }
                Icon(
                    imageVector = icon,
                    contentDescription = primaryLabel,
                    tint = tint,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = primaryLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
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

            val subtitleMetadata = remember(formattedQuantitySpanish, isIncome, transaction.category) {
                buildList {
                    if (formattedQuantitySpanish.isNotBlank()) {
                        add(formattedQuantitySpanish)
                    }
                    if (!isIncome && transaction.category.isNotBlank()) {
                        add(transaction.category)
                    }
                }.joinToString(" • ")
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = when {
                        isPending -> AmberPendingContainer
                        isIncome -> InflowEmeraldContainer
                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    }
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        color = when {
                            isPending -> OnAmberPendingContainer
                            isIncome -> OnInflowEmeraldContainer
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }

                if (subtitleMetadata.isNotBlank()) {
                    Text(
                        text = subtitleMetadata,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "${if (isIncome) "+" else "-"}$${LedgerViewModel.formatAmount(transaction.amount)}",
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                color = when {
                    isPending -> AmberPending
                    isIncome -> InflowEmerald
                    else -> OutflowSlate
                }
            )

            if (isPending && !isSelectionMode) {
                PendingStatusQuickActionButton(
                    transactionId = transaction.id,
                    onMarkAsPaid = { onMarkAsPaid(transaction.id) }
                )
            }
        }
        }
    }
}

/**
 * Icon-only quick-action button with continuous subtle pulse + spring completion animation
 * to mark a pending expense as paid.
 */
@Composable
private fun PendingStatusQuickActionButton(
    transactionId: String,
    onMarkAsPaid: () -> Unit
) {
    var isTriggered by remember { mutableStateOf(false) }

    val triggerScale by animateFloatAsState(
        targetValue = if (isTriggered) 1.24f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "triggerScale"
    )

    IconButton(
        onClick = {
            if (!isTriggered) {
                isTriggered = true
                onMarkAsPaid()
            }
        },
        modifier = Modifier
            .size(40.dp)
            .scale(triggerScale)
            .testTag("mark_paid_$transactionId")
    ) {
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = "Marcar como pagado",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp)
        )
    }
}

// --- SHARED CREATION & MODIFICATION DIALOGS (LATIN AMERICAN SPANISH) ---

@Composable
fun AddCategoryDialog(
    transactionType: TransactionType,
    initialCategory: LedgerCategory? = null,
    onDismiss: () -> Unit,
    onConfirm: (name: String) -> Unit,
    onDelete: ((categoryId: String) -> Unit)? = null
) {
    var name by remember { mutableStateOf(initialCategory?.name.orEmpty()) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val isEditing = initialCategory != null

    SafeFormAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEditing) "Modificar Categoría" else "Agregar Categoría de ${if (transactionType == TransactionType.INCOME) "Ingreso" else "Gasto"}",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (isEditing) "Actualiza el nombre de la categoría para tus registros." else "Crea una categoría personalizada para organizar tus registros.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre de la categoría") },
                    placeholder = { Text("ej. Eventos especiales, Empaque, Pedidos") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_category_name_input")
                )
                if (showDeleteConfirm && initialCategory != null && onDelete != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "¿Seguro que deseas eliminar la categoría \"${initialCategory.name}\"?",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = { showDeleteConfirm = false }) {
                                    Text("No")
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Button(
                                    onClick = {
                                        onDelete(initialCategory.id)
                                        onDismiss()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    )
                                ) {
                                    Text("Sí, eliminar")
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isEditing && onDelete != null && initialCategory != null && !showDeleteConfirm) {
                    TextButton(
                        onClick = { showDeleteConfirm = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Eliminar")
                    }
                }
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onConfirm(name.trim())
                            onDismiss()
                        }
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier.testTag("dialog_category_save_button")
                ) {
                    Text(if (isEditing) "Actualizar" else "Guardar")
                }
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
fun AddPointOfSaleDialog(
    initialPos: PointOfSale? = null,
    onDismiss: () -> Unit,
    onConfirm: (name: String, sellingPrice: Double) -> Unit = { _, _ -> },
    onConfirmWithStatus: ((name: String, sellingPrice: Double, isActive: Boolean) -> Unit)? = null,
    onConfirmFull: ((name: String, sellingPrice: Double, isActive: Boolean, lunchPieces: Long) -> Unit)? = null,
    onDelete: ((posId: String) -> Unit)? = null
) {
    var name by remember(initialPos?.id) { mutableStateOf(initialPos?.name.orEmpty()) }
    var priceText by remember(initialPos?.id) {
        mutableStateOf(initialPos?.let { if (it.sellingPrice % 1.0 == 0.0) it.sellingPrice.toLong().toString() else it.sellingPrice.toString() }.orEmpty())
    }
    var lunchText by remember(initialPos?.id, initialPos?.lunchPieces) {
        mutableStateOf((initialPos?.lunchPieces ?: 0L).coerceIn(0L, 50L).toString())
    }
    var isActive by remember(initialPos?.id, initialPos?.isActive) { mutableStateOf(initialPos?.isActive ?: true) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val isEditing = initialPos != null
    val parsedPrice = priceText.toDoubleOrNull() ?: 0.0
    val parsedLunch = (lunchText.toLongOrNull() ?: 0L).coerceIn(0L, 50L)

    SafeFormAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEditing) "Modificar Punto de Venta" else "Agregar Punto de Venta",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (isEditing) "Actualiza el nombre, precio, almuerzo y estado de este punto." else "Registra un Punto de Venta con su precio, almuerzo y estado.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre del Punto de Venta") },
                    placeholder = { Text("ej. Colonia, Josue, Sucursal Norte") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_pos_name_input")
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text("Precio de venta por gordita ($)") },
                    placeholder = { Text("ej. 20.00") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_pos_price_input")
                )

                // Configured Almuerzo (lunch gorditas discounted when activated in POS)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = lunchText,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(2)
                            lunchText = digits
                        },
                        label = { Text("Almuerzo (piezas de gorditas)") },
                        placeholder = { Text("0 = sin almuerzo") },
                        supportingText = {
                            Text(
                                text = if (parsedLunch > 0L && parsedPrice > 0.0) {
                                    "Al activar Almuerzo en el POS descuenta $parsedLunch ${if (parsedLunch == 1L) "gordita" else "gorditas"} (-$${LedgerViewModel.formatAmount(parsedLunch * parsedPrice)}) de la cuenta."
                                } else {
                                    "Cantidad de gorditas que se descuentan de la cuenta al activar Almuerzo en el POS."
                                }
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dialog_pos_lunch_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0L, 1L, 2L, 3L).forEach { preset ->
                            val selected = parsedLunch == preset
                            FilterChip(
                                selected = selected,
                                onClick = { lunchText = preset.toString() },
                                label = {
                                    Text(
                                        text = if (preset == 0L) "0" else "$preset pz",
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                modifier = Modifier.testTag("dialog_pos_lunch_chip_$preset")
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isActive) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                        else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Estado del punto de venta",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isActive) "Activo (disponible para registros)" else "Inactivo (oculto en nuevos registros)",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        androidx.compose.material3.Switch(
                            checked = isActive,
                            onCheckedChange = { isActive = it },
                            modifier = Modifier.testTag("dialog_pos_active_switch")
                        )
                    }
                }

                if (showDeleteConfirm && initialPos != null && onDelete != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "¿Seguro que deseas eliminar el punto \"${initialPos.name}\"?",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = { showDeleteConfirm = false }) {
                                    Text("No")
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Button(
                                    onClick = {
                                        onDelete(initialPos.id)
                                        onDismiss()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    )
                                ) {
                                    Text("Sí, eliminar")
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isEditing && onDelete != null && initialPos != null && !showDeleteConfirm) {
                    TextButton(
                        onClick = { showDeleteConfirm = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Eliminar")
                    }
                }
                Button(
                    onClick = {
                        if (name.isNotBlank() && parsedPrice > 0.0) {
                            when {
                                onConfirmFull != null -> onConfirmFull(name.trim(), parsedPrice, isActive, parsedLunch)
                                onConfirmWithStatus != null -> onConfirmWithStatus(name.trim(), parsedPrice, isActive)
                                else -> onConfirm(name.trim(), parsedPrice)
                            }
                            onDismiss()
                        }
                    },
                    enabled = name.isNotBlank() && parsedPrice > 0.0,
                    modifier = Modifier.testTag("dialog_pos_save_button")
                ) {
                    Text(if (isEditing) "Actualizar" else "Guardar")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddInvestmentProductDialog(
    initialProduct: InvestmentProduct? = null,
    initialCategory: String = "Inversión",
    availableCategories: List<String> = listOf("Inversión", "Alimentos", "Transporte"),
    onOpenAddCategory: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onConfirm: (name: String, unit: String, pricePerUnit: Double) -> Unit = { _, _, _ -> },
    onConfirmWithCategory: ((name: String, unit: String, pricePerUnit: Double, category: String) -> Unit)? = null,
    onDelete: ((productId: String) -> Unit)? = null
) {
    var name by remember { mutableStateOf(initialProduct?.name.orEmpty()) }
    val normalizedCategories = remember(availableCategories) {
        (listOf("Inversión", "Alimentos", "Transporte") + availableCategories)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
    }
    var selectedCategory by remember(initialProduct, initialCategory) {
        mutableStateOf(
            initialProduct?.category?.ifBlank { initialCategory } ?: initialCategory.ifBlank { "Inversión" }
        )
    }
    var categoryDropdownExpanded by remember { mutableStateOf(false) }
    var selectedUnit by remember {
        mutableStateOf(normalizeProductUnitKey(initialProduct?.unit ?: "kg"))
    }
    var unitDropdownExpanded by remember { mutableStateOf(false) }
    var priceText by remember {
        mutableStateOf(
            initialProduct?.let {
                if (it.isFreeSale && it.pricePerUnit == 0.0) ""
                else if (it.pricePerUnit % 1.0 == 0.0) it.pricePerUnit.toLong().toString()
                else it.pricePerUnit.toString()
            }.orEmpty()
        )
    }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val isEditing = initialProduct != null
    val isFreeSaleSelected = InvestmentProduct.isFreeSaleUnit(selectedUnit)
    val parsedPrice = priceText.toDoubleOrNull() ?: 0.0

    val units = listOf(
        "kg" to "Kilo (kg)",
        "pieza" to "Pieza (pz.)",
        "bulto" to "Bulto",
        "paquete" to "Paquete (paq.)",
        "litros" to "Litros (L)",
        "venta_libre" to "Venta libre (sin unidad fija)"
    )
    val selectedUnitLabel = units.find { it.first == selectedUnit }?.second ?: translateUnitToSpanish(selectedUnit)

    SafeFormAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEditing) "Modificar Producto" else "Agregar Producto",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Registra o edita un producto vinculado a una categoría de gasto.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Category selector (opens centered popup)
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = selectedCategory,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Categoría del producto") },
                        trailingIcon = {
                            Icon(Icons.Default.ArrowDropDown, contentDescription = "Desplegar categorías")
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { categoryDropdownExpanded = true }
                            .testTag("dialog_product_category_dropdown")
                    )
                }

                if (categoryDropdownExpanded) {
                    CenteredSelectionPopupDialog(
                        title = "Categoría del producto",
                        subtitle = "Elige a qué categoría pertenece este artículo",
                        headerIcon = Icons.Default.Category,
                        options = normalizedCategories.map { catName ->
                            PopupSelectorOption(
                                value = catName,
                                label = catName,
                                icon = resolveExpenseConceptIcon(label = catName, category = catName),
                                isSelected = selectedCategory.equals(catName, ignoreCase = true)
                            )
                        },
                        onSelectOption = { catName ->
                            selectedCategory = catName
                            categoryDropdownExpanded = false
                        },
                        footerAction = if (onOpenAddCategory != null) {
                            PopupSelectorFooterAction(
                                label = "Crear nueva categoría",
                                icon = Icons.Default.Add,
                                onClick = {
                                    categoryDropdownExpanded = false
                                    onOpenAddCategory()
                                }
                            )
                        } else null,
                        onDismiss = { categoryDropdownExpanded = false }
                    )
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre del producto") },
                    placeholder = { Text("ej. Queso, Masa Harina, Verdura, Gasolina") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_product_name_input")
                )

                Text(
                    text = "Unidad de medida",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                // Full-element tappable popup selector for unit of measurement
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = selectedUnitLabel,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Seleccionar Unidad") },
                        trailingIcon = {
                            Icon(Icons.Default.ArrowDropDown, contentDescription = "Desplegar unidades")
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { unitDropdownExpanded = true }
                            .testTag("dialog_product_unit_dropdown")
                    )
                }

                if (unitDropdownExpanded) {
                    CenteredSelectionPopupDialog(
                        title = "Unidad de medida",
                        subtitle = "Selecciona cómo se mide este artículo",
                        headerIcon = Icons.Default.Scale,
                        options = units.map { (unitKey, unitLabel) ->
                            PopupSelectorOption(
                                value = unitKey,
                                label = unitLabel,
                                icon = Icons.Default.Scale,
                                isSelected = selectedUnit == unitKey,
                                testTag = "unit_option_$unitKey"
                            )
                        },
                        onSelectOption = { unitKey ->
                            selectedUnit = unitKey
                            unitDropdownExpanded = false
                        },
                        onDismiss = { unitDropdownExpanded = false }
                    )
                }

                if (isFreeSaleSelected) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Venta libre: producto sin unidad de medida fija. Al registrar un gasto solo se indica el monto total pagado.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text("Precio por ${translateUnitToSpanish(selectedUnit, 1.0)} ($)") },
                        placeholder = { Text("ej. 100.00") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dialog_product_price_input")
                    )
                }

                if (showDeleteConfirm && initialProduct != null && onDelete != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "¿Seguro que deseas eliminar el producto \"${initialProduct.name}\"?",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = { showDeleteConfirm = false }) {
                                    Text("No")
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Button(
                                    onClick = {
                                        onDelete(initialProduct.id)
                                        onDismiss()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    )
                                ) {
                                    Text("Sí, eliminar")
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isEditing && onDelete != null && initialProduct != null && !showDeleteConfirm) {
                    TextButton(
                        onClick = { showDeleteConfirm = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Eliminar")
                    }
                }
                Button(
                    onClick = {
                        val effectivePrice = if (isFreeSaleSelected) 0.0 else parsedPrice
                        if (name.isNotBlank() && (isFreeSaleSelected || effectivePrice > 0.0)) {
                            if (onConfirmWithCategory != null) {
                                onConfirmWithCategory(name.trim(), selectedUnit, effectivePrice, selectedCategory)
                            } else {
                                onConfirm(name.trim(), selectedUnit, effectivePrice)
                            }
                            onDismiss()
                        }
                    },
                    enabled = name.isNotBlank() && (isFreeSaleSelected || parsedPrice > 0.0),
                    modifier = Modifier.testTag("dialog_product_save_button")
                ) {
                    Text(if (isEditing) "Actualizar" else "Guardar")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

data class PopupSelectorOption<T>(
    val value: T,
    val label: String,
    val subtitle: String? = null,
    val badgeText: String? = null,
    val icon: ImageVector? = null,
    val iconTint: Color? = null,
    val isSelected: Boolean = false,
    val enabled: Boolean = true,
    val testTag: String? = null,
    val onEdit: (() -> Unit)? = null
)

data class PopupSelectorFooterAction(
    val label: String,
    val icon: ImageVector = Icons.Default.Add,
    val testTag: String? = null,
    val onClick: () -> Unit
)

fun resolveExpenseConceptIcon(label: String, category: String = ""): ImageVector {
    val norm = "${label.lowercase()} ${category.lowercase()}"
    return when {
        norm.contains("gasolina") || norm.contains("combustible") || norm.contains("diesel") || norm.contains("diésel") -> Icons.Default.LocalGasStation
        norm.contains("taxi") || norm.contains("uber") || norm.contains("didi") || norm.contains("pasaje") -> Icons.Default.LocalTaxi
        norm.contains("flete") || norm.contains("envio") || norm.contains("envío") || norm.contains("transporte") || norm.contains("paqueter") -> Icons.Default.LocalShipping
        norm.contains("queso") || norm.contains("masa") || norm.contains("harina") || norm.contains("carne") || norm.contains("pollo") || norm.contains("verdura") || norm.contains("comida") || norm.contains("alimento") || norm.contains("desayuno") || norm.contains("tortilla") -> Icons.Default.Restaurant
        norm.contains("agua") || norm.contains("hielo") || norm.contains("refresco") || norm.contains("aceite") || norm.contains("leche") -> Icons.Default.WaterDrop
        norm.contains("luz") || norm.contains("cfe") || norm.contains("gas") || norm.contains("internet") || norm.contains("recarga") -> Icons.Default.Bolt
        norm.contains("bolsa") || norm.contains("empaque") || norm.contains("servilleta") || norm.contains("papel") || norm.contains("desechable") -> Icons.Default.ShoppingBag
        norm.contains("repar") || norm.contains("manten") || norm.contains("herramienta") || norm.contains("taller") -> Icons.Default.Build
        norm.contains("nomina") || norm.contains("nómina") || norm.contains("sueldo") || norm.contains("pago") -> Icons.Default.Payments
        norm.contains("inversion") || norm.contains("inversión") || norm.contains("insumo") -> Icons.Default.Inventory2
        else -> Icons.Default.ReceiptLong
    }
}

@Composable
fun <T> CenteredSelectionPopupDialog(
    title: String,
    options: List<PopupSelectorOption<T>>,
    onSelectOption: (T) -> Unit,
    onDismiss: () -> Unit,
    subtitle: String? = null,
    headerIcon: ImageVector = Icons.Default.Category,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    enableSearch: Boolean = options.size >= 7,
    searchPlaceholder: String = "Filtrar opciones...",
    emptyMessage: String = "No hay opciones disponibles",
    footerAction: PopupSelectorFooterAction? = null,
    testTag: String = "centered_selection_popup_dialog"
) {
    var filterQuery by remember { mutableStateOf("") }
    val filteredOptions = remember(options, filterQuery) {
        val trimmed = filterQuery.trim()
        if (trimmed.isEmpty()) {
            options
        } else {
            options.filter {
                it.label.contains(trimmed, ignoreCase = true) ||
                    (it.subtitle?.contains(trimmed, ignoreCase = true) == true) ||
                    (it.badgeText?.contains(trimmed, ignoreCase = true) == true)
            }
        }
    }

    SafeModalDialog(
        onDismissRequest = onDismiss,
        maxWidth = 460.dp,
        horizontalMargin = 18.dp,
        verticalMargin = 16.dp
    ) { maxAvailableHeight ->
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = minOf(maxAvailableHeight, 560.dp))
                .testTag(testTag),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            shadowElevation = 14.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f))
        ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 18.dp),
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
                                shape = RoundedCornerShape(13.dp),
                                color = accentColor.copy(alpha = 0.14f),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = headerIcon,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!subtitle.isNullOrBlank()) {
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cerrar selector",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (enableSearch) {
                        OutlinedTextField(
                            value = filterQuery,
                            onValueChange = { filterQuery = it },
                            placeholder = { Text(searchPlaceholder) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = {
                                if (filterQuery.isNotEmpty()) {
                                    IconButton(onClick = { filterQuery = "" }) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Limpiar búsqueda",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    if (filteredOptions.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = emptyMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 2.dp)
                        ) {
                            items(
                                items = filteredOptions,
                                key = { item -> "${item.label}_${item.subtitle.orEmpty()}_${item.value.hashCode()}" }
                            ) { option ->
                                val rowBg = if (option.isSelected) {
                                    accentColor.copy(alpha = 0.13f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f)
                                }
                                val rowBorder = if (option.isSelected) {
                                    BorderStroke(1.5.dp, accentColor.copy(alpha = 0.72f))
                                } else {
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                }

                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(15.dp))
                                        .clickable(enabled = option.enabled) {
                                            onSelectOption(option.value)
                                        }
                                        .then(
                                            if (!option.testTag.isNullOrBlank()) {
                                                Modifier.testTag(option.testTag)
                                            } else {
                                                Modifier
                                            }
                                        ),
                                    shape = RoundedCornerShape(15.dp),
                                    color = rowBg,
                                    border = rowBorder
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 11.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            if (option.icon != null) {
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = if (option.isSelected) {
                                                        accentColor.copy(alpha = 0.18f)
                                                    } else {
                                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                                                    },
                                                    modifier = Modifier.size(34.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = option.icon,
                                                            contentDescription = null,
                                                            tint = option.iconTint ?: if (option.isSelected) {
                                                                accentColor
                                                            } else {
                                                                MaterialTheme.colorScheme.onSurfaceVariant
                                                            },
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            }

                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = option.label,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    fontWeight = if (option.isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                                    color = if (option.enabled) {
                                                        MaterialTheme.colorScheme.onSurface
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                                    },
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (!option.subtitle.isNullOrBlank()) {
                                                    Text(
                                                        text = option.subtitle,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (!option.badgeText.isNullOrBlank()) {
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = if (option.isSelected) {
                                                        accentColor.copy(alpha = 0.18f)
                                                    } else {
                                                        MaterialTheme.colorScheme.surface
                                                    }
                                                ) {
                                                    Text(
                                                        text = option.badgeText,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontFamily = JetBrainsMonoFamily,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (option.isSelected) {
                                                            accentColor
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurfaceVariant
                                                        },
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }

                                            if (option.onEdit != null) {
                                                IconButton(
                                                    onClick = option.onEdit,
                                                    modifier = Modifier.size(34.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Edit,
                                                        contentDescription = "Editar ${option.label}",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(17.dp)
                                                    )
                                                }
                                            }

                                            if (option.isSelected) {
                                                Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = "Seleccionado",
                                                    tint = accentColor,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (footerAction != null) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        FilledTonalButton(
                            onClick = footerAction.onClick,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .then(
                                    if (!footerAction.testTag.isNullOrBlank()) {
                                        Modifier.testTag(footerAction.testTag)
                                    } else {
                                        Modifier
                                    }
                                )
                        ) {
                            Icon(
                                imageVector = footerAction.icon,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = footerAction.label,
                                fontWeight = FontWeight.Bold
                            )
                        }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LedgerDatePickerModal(
    initialMillis: Long,
    onDismiss: () -> Unit,
    onDateSelected: (Long) -> Unit
) {
    val baseMillis = if (initialMillis > 0L) initialMillis else System.currentTimeMillis()
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = PaymentPlan.localMillisToUtcPickerMillis(baseMillis)
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                onClick = {
                    val chosen = datePickerState.selectedDateMillis?.let {
                        PaymentPlan.utcPickerMillisToLocalNoonMillis(it)
                    } ?: System.currentTimeMillis()
                    onDateSelected(chosen)
                    onDismiss()
                }
            ) {
                Text("Confirmar fecha")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    ) {
        DatePicker(state = datePickerState)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransactionDetailEditDialog(
    transaction: LedgerTransaction,
    onDismiss: () -> Unit,
    onSave: (LedgerTransaction) -> Unit,
    onDelete: (LedgerTransaction) -> Unit,
    pointsOfSale: List<PointOfSale> = emptyList(),
    taxiFare: Double = AppOperationalPreferences.currentTaxiFare(),
    existingDayTaxiProvider: ((Long) -> Pair<Int, Double>)? = null,
    onRecordPosTaxi: ((updatedIncomeDraft: LedgerTransaction, taxiAmount: Double) -> Unit)? = null,
    onSendPosReceipt: ((LedgerTransaction) -> Unit)? = null
) {
    val isIncome = transaction.type.equals(TransactionType.INCOME.name, ignoreCase = true)
    val matchedPos = remember(transaction.id, pointsOfSale) { transaction.findMatchingPos(pointsOfSale) }
    val isPos = if (isIncome) {
        transaction.isPosSaleTransaction(pointsOfSale)
    } else {
        transaction.categoryType == CategoryType.POS.name || transaction.posName.isNotBlank()
    }
    val isFastPosMode = isIncome && isPos
    val isConfirmedIncome = isIncome && transaction.paymentStatus.equals(PaymentStatus.PAID.name, ignoreCase = true)
    val isFastPosEditable = isFastPosMode && !isConfirmedIncome
    val effectivePosUnitPrice = remember(transaction.id, pointsOfSale) {
        transaction.resolvePosUnitPrice(pointsOfSale)
    }
    val isInvestment = transaction.categoryType == CategoryType.INVESTMENT.name ||
        transaction.category.equals("Investment", ignoreCase = true) ||
        transaction.category.equals("Inversión", ignoreCase = true)
    val isReadOnlyInformational = transaction.paymentStatus.equals(PaymentStatus.PAID.name, ignoreCase = true)
    var isEditing by remember(transaction.id, isFastPosEditable) { mutableStateOf(!isReadOnlyInformational) }

    var dateMillis by remember(transaction.id) { mutableStateOf(transaction.dateMillis) }
    var showDatePicker by remember(transaction.id) { mutableStateOf(false) }

    val initialPosBreakdown = remember(transaction.id, effectivePosUnitPrice) {
        transaction.parsePosPieceBreakdown(fallbackUnitPrice = effectivePosUnitPrice)
    }
    var reason by remember(transaction.id) { mutableStateOf(translateUnitsInText(cleanWhatsAppMarker(transaction.reason))) }
    var details by remember(transaction.id) {
        mutableStateOf(
            if (isFastPosMode) initialPosBreakdown.userNotes
            else translateUnitsInText(cleanWhatsAppMarker(transaction.details))
        )
    }
    var amountText by remember(transaction.id) {
        mutableStateOf(
            if (transaction.amount % 1.0 == 0.0) transaction.amount.toLong().toString()
            else transaction.amount.toString()
        )
    }

    // POS fast quantity fields
    var deliveredPiecesText by remember(transaction.id) { mutableStateOf(initialPosBreakdown.deliveredPieces.toString()) }
    var leftoverPiecesText by remember(transaction.id) { mutableStateOf(initialPosBreakdown.leftoverPieces.toString()) }
    var lunchPiecesText by remember(transaction.id) { mutableStateOf(initialPosBreakdown.lunchPieces.toString()) }
    var gorditasSoldText by remember(transaction.id) { mutableStateOf(transaction.gorditasSold.toString()) }
    var deductedExpenseAmount by remember(transaction.id) {
        mutableStateOf(transaction.deductedExpenseAmount.coerceAtLeast(0.0))
    }
    var deductedExpenseText by remember(transaction.id) {
        mutableStateOf(
            if (transaction.deductedExpenseAmount % 1.0 == 0.0) transaction.deductedExpenseAmount.toLong().toString()
            else transaction.deductedExpenseAmount.toString()
        )
    }
    var linkedExpenseReason by remember(transaction.id) { mutableStateOf(transaction.linkedExpenseReason) }
    var showTaxiConfirmDialog by remember(transaction.id) { mutableStateOf(false) }
    var fallbackExtraTaxiCount by remember(transaction.id) { mutableStateOf(0) }

    // Investment fields if applicable
    var paymentStatus by remember(transaction.id) { mutableStateOf(transaction.paymentStatus) }
    var productQuantityText by remember(transaction.id) {
        mutableStateOf(
            if (transaction.productQuantity > 0.0) {
                formatQuantityMax2Decimals(transaction.productQuantity)
            } else {
                "0"
            }
        )
    }

    var showDeleteConfirm by remember(transaction.id) { mutableStateOf(false) }

    if (showDatePicker && (isEditing || isFastPosEditable)) {
        LedgerDatePickerModal(
            initialMillis = dateMillis,
            onDismiss = { showDatePicker = false },
            onDateSelected = { dateMillis = it }
        )
    }

    val fastDelivered = (deliveredPiecesText.toLongOrNull() ?: 0L).coerceAtLeast(0L)
    val fastLeftover = (leftoverPiecesText.toLongOrNull() ?: 0L).coerceAtLeast(0L)
    val fastLunch = (lunchPiecesText.toLongOrNull() ?: 0L).coerceAtLeast(0L)
    val fastSold = (fastDelivered - fastLeftover - fastLunch).coerceAtLeast(0L)

    val liveGorditas = if (isFastPosMode) fastSold else (gorditasSoldText.toLongOrNull() ?: transaction.gorditasSold)
    val liveDeducted = if (isFastPosMode) deductedExpenseAmount.coerceAtLeast(0.0) else (deductedExpenseText.toDoubleOrNull() ?: transaction.deductedExpenseAmount)
    val isSundayConsignment = isPos && SundayConsignmentCalculator.isSunday(dateMillis)
    val liveSundayBreakdown = if (isSundayConsignment) {
        SundayConsignmentCalculator.calculate(
            soldPieces = liveGorditas,
            leftoverPieces = if (isFastPosMode) fastLeftover else initialPosBreakdown.leftoverPieces
        )
    } else {
        null
    }
    val liveGross = when {
        liveSundayBreakdown != null -> liveSundayBreakdown.myProfitAmount
        isPos -> liveGorditas * effectivePosUnitPrice
        else -> amountText.toDoubleOrNull() ?: transaction.amount
    }
    val liveNet = if (isPos) (liveGross - liveDeducted).coerceAtLeast(0.0) else (amountText.toDoubleOrNull() ?: transaction.amount)

    val posDisplayName = transaction.posName
        .ifBlank { matchedPos?.name.orEmpty() }
        .ifBlank { transaction.category }
        .ifBlank { "Punto de Venta" }
    val resolvedPosId = transaction.posId.ifBlank { matchedPos?.id.orEmpty() }
    val isColoniaPos = isFastPosMode && LedgerTransaction.isColoniaPosName(posDisplayName, transaction.posName, transaction.category)
    val (providerTaxiCount, providerTaxiTotal) = if (isColoniaPos && existingDayTaxiProvider != null) {
        existingDayTaxiProvider(dateMillis)
    } else {
        0 to 0.0
    }
    val dayTaxiCount = if (existingDayTaxiProvider != null) providerTaxiCount else fallbackExtraTaxiCount
    val dayTaxiTotal = if (existingDayTaxiProvider != null) providerTaxiTotal else (fallbackExtraTaxiCount * taxiFare)

    val livePosAutoDescription = LedgerTransaction.formatPosDetailsTag(
        deliveredPieces = fastDelivered,
        leftoverPieces = fastLeftover,
        lunchPieces = fastLunch,
        soldPieces = fastSold,
        extraNotes = details.trim(),
        deductedExpenseAmount = liveDeducted,
        deductedExpenseReason = if (liveDeducted > 0.009) linkedExpenseReason.trim() else "",
        sundaySupplierAmount = liveSundayBreakdown?.supplierPayableAmount ?: 0.0
    )

    fun buildFastPosDraft(): LedgerTransaction {
        val taggedDetails = livePosAutoDescription
        val finalDetails = if (transaction.isFromWhatsApp && !taggedDetails.contains("[WhatsApp]", ignoreCase = true)) {
            "[WhatsApp] $taggedDetails"
        } else {
            taggedDetails
        }
        return transaction.copy(
            dateMillis = dateMillis,
            category = transaction.category.ifBlank { posDisplayName },
            categoryType = CategoryType.POS.name,
            amount = liveNet,
            grossAmount = liveGross,
            deductedExpenseAmount = liveDeducted,
            gorditasSold = fastSold,
            posId = resolvedPosId,
            posName = posDisplayName,
            posUnitPrice = effectivePosUnitPrice,
            linkedExpenseReason = if (liveDeducted > 0.009) linkedExpenseReason.trim() else "",
            paymentStatus = paymentStatus,
            reason = "Venta PV: $posDisplayName ($fastSold pz)",
            details = finalDetails.take(500)
        )
    }

    if (showTaxiConfirmDialog) {
        val alreadyRegistered = dayTaxiCount > 0
        AlertDialog(
            onDismissRequest = { showTaxiConfirmDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.LocalTaxi,
                    contentDescription = "Taxi",
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = if (alreadyRegistered) "Ya tienes un taxi hoy" else "Registrar Taxi",
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Text(
                    text = if (alreadyRegistered) {
                        "Ya existe $dayTaxiCount registro de taxi ($${LedgerViewModel.formatAmount(dayTaxiTotal)}). ¿Registrar uno nuevo de $${LedgerViewModel.formatAmount(taxiFare)}?"
                    } else {
                        "Se registrará $${LedgerViewModel.formatAmount(taxiFare)} en Transporte para $posDisplayName."
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val draftBeforeTaxi = buildFastPosDraft()
                        val nextDeducted = (deductedExpenseAmount + taxiFare).coerceAtLeast(0.0)
                        if (onRecordPosTaxi != null) {
                            onRecordPosTaxi(draftBeforeTaxi, taxiFare)
                            deductedExpenseAmount = nextDeducted
                            deductedExpenseText = if (nextDeducted % 1.0 == 0.0) nextDeducted.toLong().toString() else nextDeducted.toString()
                            linkedExpenseReason = "Taxi"
                            if (existingDayTaxiProvider == null) {
                                fallbackExtraTaxiCount += 1
                            }
                        } else {
                            deductedExpenseAmount = nextDeducted
                            deductedExpenseText = if (nextDeducted % 1.0 == 0.0) nextDeducted.toLong().toString() else nextDeducted.toString()
                            linkedExpenseReason = "Taxi"
                            fallbackExtraTaxiCount += 1
                        }
                        showTaxiConfirmDialog = false
                    },
                    modifier = Modifier.testTag("confirm_pos_taxi_dialog_button")
                ) {
                    Text(
                        text = if (alreadyRegistered) "Registrar nuevo" else "Confirmar",
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showTaxiConfirmDialog = false },
                    modifier = Modifier.testTag("cancel_pos_taxi_dialog_button")
                ) {
                    Text("Cancelar")
                }
            }
        )
    }

    SafeModalDialog(
        onDismissRequest = onDismiss,
        maxWidth = if (isFastPosEditable || !isEditing) 450.dp else 580.dp
    ) { maxAvailableHeight ->
        KeyboardDismissOnBackHandler()
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxAvailableHeight)
                .testTag("transaction_detail_dialog_card"),
            shape = RoundedCornerShape(if (isFastPosEditable || !isEditing) 22.dp else 26.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            if (isFastPosEditable) {
                // REDESIGNED FAST POS INCOME DETAIL & EDIT CARD
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 1. Compact Header + Price Pill + Close
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Storefront,
                                        contentDescription = posDisplayName,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = posDisplayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            text = "$${LedgerViewModel.formatAmount(effectivePosUnitPrice)} c/u",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (transaction.isFromWhatsApp) {
                                        WhatsAppOriginBadge(
                                            showLabel = false,
                                            modifier = Modifier.testTag("dialog_whatsapp_badge_${transaction.id}")
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            onClick = onDismiss,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("close_pos_detail_dialog_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Cerrar",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    // 2. Date & Payment Status Quick Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = { showDatePicker = true },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .weight(1.1f)
                                .height(36.dp)
                                .testTag("pos_detail_date_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarToday,
                                    contentDescription = "Fecha",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = formatShortDate(dateMillis),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        FilterChip(
                            selected = paymentStatus == PaymentStatus.PAID.name,
                            onClick = { paymentStatus = PaymentStatus.PAID.name },
                            label = {
                                Text(
                                    "Pagado",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier
                                .height(36.dp)
                                .testTag("edit_status_chip_paid")
                        )
                        FilterChip(
                            selected = paymentStatus == PaymentStatus.PENDING.name,
                            onClick = { paymentStatus = PaymentStatus.PENDING.name },
                            label = {
                                Text(
                                    "Pendiente",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier
                                .height(36.dp)
                                .testTag("edit_status_chip_pending")
                        )
                    }

                    // 3. Live Real Total Strip
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = if (isSundayConsignment) "Mi ganancia (Ingreso)" else "Total real",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                )
                                Text(
                                    text = buildString {
                                        if (isSundayConsignment) {
                                            append("$fastSold pz × $8 gan")
                                        } else {
                                            append("$fastSold pz × $${LedgerViewModel.formatAmount(effectivePosUnitPrice)}")
                                        }
                                        if (liveDeducted > 0.0) {
                                            append("  -$${LedgerViewModel.formatAmount(liveDeducted)}")
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFamily,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
                                    modifier = Modifier.testTag("pos_live_math_text")
                                )
                            }
                            Text(
                                text = "$${LedgerViewModel.formatAmount(liveNet)}",
                                style = MaterialTheme.typography.headlineSmall,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.testTag("pos_live_net_total_text")
                            )
                        }
                    }

                    // 4. Fast Quantity Steppers: Entregadas, Quedaron, Almuerzo
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PosFastQuantityStepperRow(
                                label = "Entregadas",
                                valueText = deliveredPiecesText,
                                onValueChange = { deliveredPiecesText = it.filter(Char::isDigit).take(5) },
                                onDelta = { delta ->
                                    val next = (fastDelivered + delta).coerceAtLeast(0L)
                                    deliveredPiecesText = next.toString()
                                },
                                accentColor = MaterialTheme.colorScheme.primary,
                                testTagPrefix = "pos_delivered"
                            )

                            PosFastQuantityStepperRow(
                                label = "Quedaron",
                                valueText = leftoverPiecesText,
                                onValueChange = { leftoverPiecesText = it.filter(Char::isDigit).take(5) },
                                onDelta = { delta ->
                                    val next = (fastLeftover + delta).coerceAtLeast(0L)
                                    leftoverPiecesText = next.toString()
                                },
                                accentColor = MaterialTheme.colorScheme.secondary,
                                testTagPrefix = "pos_leftover"
                            )

                            PosFastQuantityStepperRow(
                                label = "Almuerzo",
                                valueText = lunchPiecesText,
                                onValueChange = { lunchPiecesText = it.filter(Char::isDigit).take(4) },
                                onDelta = { delta ->
                                    val next = (fastLunch + delta).coerceAtLeast(0L)
                                    lunchPiecesText = next.toString()
                                },
                                accentColor = MaterialTheme.colorScheme.tertiary,
                                quickValues = listOf(0L, 1L, 2L),
                                testTagPrefix = "pos_lunch"
                            )

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Vendidas",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                ) {
                                    Text(
                                        text = "$fastSold pz",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                            .testTag("pos_sold_pieces_badge")
                                    )
                                }
                            }
                        }
                    }

                    if (isSundayConsignment) {
                        PosSundayConsignmentCard(
                            soldPieces = fastSold,
                            leftoverPieces = fastLeftover
                        )
                    }

                    // 5. Colonia Taxi One-Tap Action (only shown on Colonia POS)
                    if (isColoniaPos) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { showTaxiConfirmDialog = true },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                                    contentColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("pos_colonia_taxi_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocalTaxi,
                                    contentDescription = "Taxi",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Taxi $${LedgerViewModel.formatAmount(taxiFare)}",
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1
                                )
                                if (dayTaxiCount > 0) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary
                                    ) {
                                        Text(
                                            text = "$dayTaxiCount",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }

                            if (liveDeducted > 0.0) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = OutflowSlateContainer,
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "-$${LedgerViewModel.formatAmount(liveDeducted)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = OutflowCopper
                                        )
                                    }
                                }
                            }
                        }
                    } else if (liveDeducted > 0.0) {
                        // Legacy non-Colonia deduction chip (e.g. from older records)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = OutflowSlateContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = linkedExpenseReason.ifBlank { "Descuento" },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = OnOutflowSlateContainer
                                )
                                Text(
                                    text = "-$${LedgerViewModel.formatAmount(liveDeducted)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = OutflowCopper
                                )
                            }
                        }
                    }

                    // 5b. Editable POS Expense Deduction (updates total net & description automatically)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = deductedExpenseText,
                            onValueChange = { raw ->
                                val filtered = raw.filter { it.isDigit() || it == '.' }
                                deductedExpenseText = filtered
                                deductedExpenseAmount = (filtered.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                            },
                            label = { Text("Gasto ($)") },
                            placeholder = { Text("0") },
                            prefix = { Text("-$") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(0.9f)
                                .testTag("pos_fast_deducted_amount_input")
                        )

                        OutlinedTextField(
                            value = linkedExpenseReason,
                            onValueChange = { linkedExpenseReason = it },
                            label = { Text("Motivo gasto") },
                            placeholder = { Text("Ej. Taxi") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1.1f)
                                .testTag("pos_fast_deducted_reason_input")
                        )
                    }

                    // 6. Auto-generated live POS description preview + extra notes
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Descripción automática",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = livePosAutoDescription,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("pos_auto_description_preview")
                            )
                        }
                    }

                    OutlinedTextField(
                        value = details,
                        onValueChange = { details = it },
                        label = { Text("Notas adicionales") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_details_input")
                    )

                    if (onSendPosReceipt != null) {
                        val isDarkDetail = isDarkThemeActive
                        OutlinedButton(
                            onClick = { onSendPosReceipt(buildFastPosDraft()) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (isDarkDetail) Color(0xFF143524) else Color(0xFFECFDF5),
                                contentColor = if (isDarkDetail) Color(0xFF4ADE80) else Color(0xFF15803D)
                            ),
                            border = BorderStroke(
                                1.2.dp,
                                if (isDarkDetail) Color(0xFF22C55E).copy(alpha = 0.55f) else Color(0xFF16A34A).copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("detail_send_pos_receipt_button")
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_whatsapp),
                                contentDescription = "Enviar comprobante",
                                tint = Color.Unspecified,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Enviar comprobante",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }

                    // 7. Delete / Save Actions
                    if (showDeleteConfirm) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = { showDeleteConfirm = false },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                ) {
                                    Text("Cancelar", fontWeight = FontWeight.SemiBold)
                                }
                                Button(
                                    onClick = {
                                        onDelete(transaction)
                                        onDismiss()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("confirm_delete_button")
                                ) {
                                    Text("Eliminar", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { showDeleteConfirm = true },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                ),
                                border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(0.9f)
                                    .height(48.dp)
                                    .testTag("delete_dialog_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Eliminar",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Eliminar", fontWeight = FontWeight.Bold, maxLines = 1)
                            }

                            Button(
                                onClick = {
                                    onSave(buildFastPosDraft())
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1.2f)
                                    .height(48.dp)
                                    .testTag("save_edit_dialog_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Save,
                                    contentDescription = "Guardar",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Guardar", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }
                }
            } else if (!isEditing) {
                // COMPACT READ-ONLY SUMMARY CARD FOR CONFIRMED/PAID TRANSACTIONS
                val accentColor = if (isIncome) MaterialTheme.colorScheme.primary else OutflowSlate
                val primaryConceptTitle = when {
                    isPos && posDisplayName.isNotBlank() -> posDisplayName
                    isInvestment && transaction.productName.isNotBlank() -> transaction.productName
                    reason.isNotBlank() -> reason
                    transaction.category.isNotBlank() -> transaction.category
                    else -> if (isIncome) "Ingreso" else "Gasto"
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. Compact Header Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = accentColor
                                ) {
                                    Text(
                                        text = if (isIncome) "INGRESO" else "GASTO",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isIncome) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onError,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                ) {
                                    Text(
                                        text = if (isIncome) "Confirmado" else "Pagado",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                if (transaction.isFromWhatsApp) {
                                    WhatsAppOriginBadge(
                                        showLabel = true,
                                        modifier = Modifier.testTag("dialog_whatsapp_badge_${transaction.id}")
                                    )
                                }
                            }
                            Text(
                                text = if (isIncome) "Detalle de Ingreso" else "Detalle de Gasto",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Surface(
                            onClick = onDismiss,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Cerrar",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    // 2. Compact Hero Amount & Date Strip
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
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
                                    text = primaryConceptTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CalendarToday,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = formatShortDate(dateMillis),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "${if (isIncome) "+" else "-"}$${LedgerViewModel.formatAmount(transaction.amount)}",
                                style = MaterialTheme.typography.headlineSmall,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.ExtraBold,
                                color = accentColor
                            )
                        }
                    }

                    // 3. Compact Transaction Detail Rows (only non-empty relevant details)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (isFastPosMode) {
                                CompactTransactionDetailRow(
                                    label = "Entregadas",
                                    value = "${initialPosBreakdown.deliveredPieces} pz"
                                )
                                if (initialPosBreakdown.leftoverPieces > 0L) {
                                    CompactTransactionDetailRow(
                                        label = "Quedaron",
                                        value = "${initialPosBreakdown.leftoverPieces} pz"
                                    )
                                }
                                if (initialPosBreakdown.lunchPieces > 0L) {
                                    CompactTransactionDetailRow(
                                        label = "Almuerzo",
                                        value = "${initialPosBreakdown.lunchPieces} pz"
                                    )
                                }
                                CompactTransactionDetailRow(
                                    label = "Vendidas",
                                    value = "${initialPosBreakdown.soldPieces} pz ($${LedgerViewModel.formatAmount(effectivePosUnitPrice)} c/u)"
                                )
                                if (transaction.deductedExpenseAmount > 0.0) {
                                    CompactTransactionDetailRow(
                                        label = transaction.linkedExpenseReason.ifBlank { "Descuento" },
                                        value = "-$${LedgerViewModel.formatAmount(transaction.deductedExpenseAmount)}",
                                        highlightColor = OutflowCopper
                                    )
                                }
                            } else if (isInvestment && transaction.productName.isNotBlank()) {
                                val unitSpanish = translateUnitToSpanish(
                                    rawUnit = transaction.productUnit.ifBlank { "unidades" },
                                    quantity = transaction.productQuantity
                                )
                                CompactTransactionDetailRow(
                                    label = "Categoría",
                                    value = transaction.category.ifBlank { "Inversión" }
                                )
                                if (transaction.productQuantity > 0.0) {
                                    CompactTransactionDetailRow(
                                        label = "Cantidad",
                                        value = "$productQuantityText $unitSpanish ($${LedgerViewModel.formatAmount(transaction.productUnitPrice)} c/u)"
                                    )
                                }
                            } else if (transaction.category.isNotBlank()) {
                                CompactTransactionDetailRow(
                                    label = "Categoría",
                                    value = transaction.category
                                )
                            }

                            if (!isFastPosMode && reason.isNotBlank() && !reason.equals(primaryConceptTitle, ignoreCase = true)) {
                                CompactTransactionDetailRow(
                                    label = "Concepto",
                                    value = reason
                                )
                            }

                            if (details.isNotBlank()) {
                                CompactTransactionDetailRow(
                                    label = "Notas",
                                    value = details
                                )
                            }
                        }
                    }

                    if (isFastPosMode && onSendPosReceipt != null) {
                        val isDarkDetail = isDarkThemeActive
                        OutlinedButton(
                            onClick = { onSendPosReceipt(transaction) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (isDarkDetail) Color(0xFF143524) else Color(0xFFECFDF5),
                                contentColor = if (isDarkDetail) Color(0xFF4ADE80) else Color(0xFF15803D)
                            ),
                            border = BorderStroke(
                                1.2.dp,
                                if (isDarkDetail) Color(0xFF22C55E).copy(alpha = 0.55f) else Color(0xFF16A34A).copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("detail_send_pos_receipt_button")
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_whatsapp),
                                contentDescription = "Enviar comprobante",
                                tint = Color.Unspecified,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Enviar comprobante",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }

                    // 4. Compact Action Row (Eliminar / Cerrar)
                    if (showDeleteConfirm) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "¿Eliminar este registro permanentemente?",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { showDeleteConfirm = false },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(42.dp)
                                    ) {
                                        Text("Cancelar", style = MaterialTheme.typography.labelLarge)
                                    }
                                    Button(
                                        onClick = {
                                            onDelete(transaction)
                                            onDismiss()
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.error,
                                            contentColor = MaterialTheme.colorScheme.onError
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(42.dp)
                                            .testTag("confirm_delete_button")
                                    ) {
                                        Text("Sí, eliminar", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { showDeleteConfirm = true },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                ),
                                border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f)),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("delete_dialog_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "Eliminar",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (!isIncome) {
                                OutlinedButton(
                                    onClick = { isEditing = true },
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.primary
                                    ),
                                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("edit_readonly_dialog_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "Editar",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Button(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("close_readonly_dialog_button")
                            ) {
                                Text(
                                    text = "Cerrar",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            } else {
                // EDITABLE FORM FOR PENDING / NON-POS TRANSACTIONS
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    // Elegant Top Header Banner
                    val bannerColor = if (isIncome) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    } else {
                        OutflowSlateContainer.copy(alpha = 0.85f)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(bannerColor)
                            .padding(horizontal = 22.dp, vertical = 18.dp)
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
                                FlowRow(
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isIncome) InflowEmerald else OutflowSlate
                                    ) {
                                        Text(
                                            text = if (isIncome) "INGRESO" else "GASTO",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isIncome) MaterialTheme.colorScheme.onPrimary else Color.White,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    if (isPos) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer
                                        ) {
                                            Text(
                                                text = "Punto de Venta • ${transaction.posName.ifBlank { transaction.category }}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    } else if (isInvestment) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = AmberPendingContainer
                                        ) {
                                            Text(
                                                text = "Inversión",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = OnAmberPendingContainer,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    if (transaction.isFromWhatsApp) {
                                        WhatsAppOriginBadge(
                                            showLabel = true,
                                            modifier = Modifier.testTag("dialog_whatsapp_badge_${transaction.id}")
                                        )
                                    }
                                }
                                Text(
                                    text = if (isIncome) "Detalle de Ingreso" else "Detalle del Registro",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Surface(
                                onClick = onDismiss,
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Cerrar",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Date & Status Row — Spacious 2-Column Layout
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedCard(
                                onClick = { showDatePicker = true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CalendarToday,
                                        contentDescription = "Cambiar fecha",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Fecha",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = formatShortDate(dateMillis),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            // Payment Status Segmented Selector
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = paymentStatus == PaymentStatus.PAID.name,
                                    onClick = { paymentStatus = PaymentStatus.PAID.name },
                                    label = {
                                        Text(
                                            "Pagado",
                                            maxLines = 1,
                                            softWrap = false,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("edit_status_chip_paid")
                                )
                                FilterChip(
                                    selected = paymentStatus == PaymentStatus.PENDING.name,
                                    onClick = { paymentStatus = PaymentStatus.PENDING.name },
                                    label = {
                                        Text(
                                            "Pendiente",
                                            maxLines = 1,
                                            softWrap = false,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("edit_status_chip_pending")
                                )
                            }
                        }

                        // POS specific summary & editable fields
                        if (isPos) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                                        Column {
                                            Text(
                                                text = "PUNTO DE VENTA",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = transaction.posName.ifBlank { transaction.category },
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                        ) {
                                            Text(
                                                text = "$${LedgerViewModel.formatAmount(transaction.posUnitPrice)} c/u",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            )
                                        }
                                    }

                                    // 2-column inputs for pieces sold & deducted expense
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = gorditasSoldText,
                                            onValueChange = {
                                                gorditasSoldText = it
                                                val count = it.toLongOrNull() ?: 0L
                                                val unitPrice = transaction.posUnitPrice
                                                val ded = deductedExpenseText.toDoubleOrNull() ?: 0.0
                                                val gross = count * unitPrice
                                                val net = (gross - ded).coerceAtLeast(0.0)
                                                amountText = if (net % 1.0 == 0.0) net.toLong().toString() else net.toString()
                                            },
                                            label = { Text("Piezas vendidas") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(1f)
                                        )

                                        OutlinedTextField(
                                            value = deductedExpenseText,
                                            onValueChange = {
                                                deductedExpenseText = it
                                                val count = gorditasSoldText.toLongOrNull() ?: 0L
                                                val unitPrice = transaction.posUnitPrice
                                                val ded = it.toDoubleOrNull() ?: 0.0
                                                val gross = count * unitPrice
                                                val net = (gross - ded).coerceAtLeast(0.0)
                                                amountText = if (net % 1.0 == 0.0) net.toLong().toString() else net.toString()
                                            },
                                            label = { Text("Gasto en punto ($)") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    OutlinedTextField(
                                        value = linkedExpenseReason,
                                        onValueChange = { linkedExpenseReason = it },
                                        label = { Text("Motivo del gasto deducido (ej. Taxi)") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    // Clean financial breakdown strip
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = "Venta bruta: $liveGorditas × $${LedgerViewModel.formatAmount(transaction.posUnitPrice)} = $${LedgerViewModel.formatAmount(liveGross)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                if (liveDeducted > 0.0) {
                                                    Text(
                                                        text = "Descuento (${linkedExpenseReason.ifBlank { "Gasto PV" }}): -$${LedgerViewModel.formatAmount(liveDeducted)}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.error,
                                                        fontWeight = FontWeight.Medium
                                                    )
                                                }
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = "TOTAL NETO",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "$${LedgerViewModel.formatAmount(liveNet)}",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Investment specific quantity field
                        if (isInvestment && transaction.productName.isNotBlank()) {
                            val unitSpanish = translateUnitToSpanish(transaction.productUnit)
                            OutlinedTextField(
                                value = productQuantityText,
                                onValueChange = {
                                    productQuantityText = it
                                    val qty = it.toDoubleOrNull() ?: 0.0
                                    val total = qty * transaction.productUnitPrice
                                    amountText = if (total % 1.0 == 0.0) total.toLong().toString() else total.toString()
                                },
                                label = { Text("Cantidad ($unitSpanish)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        // Amount & Concept Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = amountText,
                                onValueChange = { amountText = it },
                                label = { Text("Monto total ($)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(0.95f)
                                    .testTag("edit_amount_input")
                            )

                            OutlinedTextField(
                                value = reason,
                                onValueChange = { reason = it },
                                label = { Text("Concepto o motivo") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1.35f)
                                    .testTag("edit_reason_input")
                            )
                        }

                        // Details / Notes
                        OutlinedTextField(
                            value = details,
                            onValueChange = { details = it },
                            label = { Text("Detalles u observaciones") },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edit_details_input")
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Action buttons: Eliminar & Guardar
                        if (showDeleteConfirm) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "¿Seguro que deseas eliminar este registro permanentemente?",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedButton(
                                            onClick = { showDeleteConfirm = false },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                        ) {
                                            Text("Cancelar", fontWeight = FontWeight.SemiBold)
                                        }
                                        Button(
                                            onClick = {
                                                onDelete(transaction)
                                                onDismiss()
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.error,
                                                contentColor = MaterialTheme.colorScheme.onError
                                            ),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("confirm_delete_button")
                                        ) {
                                            Text("Sí, eliminar", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = { showDeleteConfirm = true },
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error
                                    ),
                                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.7f)),
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("delete_dialog_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Eliminar",
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Button(
                                    onClick = {
                                        val parsedAmt = amountText.toDoubleOrNull() ?: transaction.amount
                                        val parsedGorditas = (gorditasSoldText.toLongOrNull() ?: transaction.gorditasSold).coerceAtLeast(0L)
                                        val parsedDeducted = (deductedExpenseText.toDoubleOrNull() ?: transaction.deductedExpenseAmount).coerceAtLeast(0.0)
                                        val parsedProductQty = roundQuantity2Decimals(
                                            (productQuantityText.toDoubleOrNull() ?: transaction.productQuantity).coerceAtLeast(0.0)
                                        )
                                        val fallbackSunday = if (isPos && SundayConsignmentCalculator.isSunday(dateMillis)) {
                                            SundayConsignmentCalculator.calculate(
                                                soldPieces = parsedGorditas,
                                                leftoverPieces = initialPosBreakdown.leftoverPieces
                                            )
                                        } else {
                                            null
                                        }
                                        val gross = fallbackSunday?.myProfitAmount
                                            ?: if (isPos) (parsedGorditas * effectivePosUnitPrice) else parsedAmt
                                        val net = if (isPos) (gross - parsedDeducted).coerceAtLeast(0.0) else parsedAmt
                                        val trimmedDetails = details.trim()
                                        val cleanExpenseReason = if (isPos && parsedDeducted > 0.009) linkedExpenseReason.trim() else ""
                                        val resolvedDetails = if (isPos) {
                                            val updatedDelivered = (parsedGorditas + initialPosBreakdown.leftoverPieces + initialPosBreakdown.lunchPieces)
                                                .coerceAtLeast(parsedGorditas)
                                            LedgerTransaction.formatPosDetailsTag(
                                                deliveredPieces = updatedDelivered,
                                                leftoverPieces = initialPosBreakdown.leftoverPieces,
                                                lunchPieces = initialPosBreakdown.lunchPieces,
                                                soldPieces = parsedGorditas,
                                                extraNotes = trimmedDetails,
                                                deductedExpenseAmount = parsedDeducted,
                                                deductedExpenseReason = cleanExpenseReason,
                                                sundaySupplierAmount = fallbackSunday?.supplierPayableAmount ?: 0.0
                                            )
                                        } else {
                                            trimmedDetails
                                        }
                                        val finalDetails = if (transaction.isFromWhatsApp && !resolvedDetails.contains("[WhatsApp]", ignoreCase = true)) {
                                            if (resolvedDetails.isBlank()) "[WhatsApp]" else "[WhatsApp] $resolvedDetails"
                                        } else {
                                            resolvedDetails
                                        }
                                        val resolvedReason = if (isPos) {
                                            "Venta PV: $posDisplayName ($parsedGorditas pz)"
                                        } else {
                                            reason.trim()
                                        }

                                        val updated = transaction.copy(
                                            dateMillis = dateMillis,
                                            categoryType = if (isPos) CategoryType.POS.name else if (isInvestment) CategoryType.INVESTMENT.name else transaction.categoryType.ifBlank { CategoryType.CUSTOM.name },
                                            amount = net,
                                            grossAmount = gross,
                                            deductedExpenseAmount = if (isPos) parsedDeducted else 0.0,
                                            gorditasSold = parsedGorditas,
                                            linkedExpenseReason = cleanExpenseReason,
                                            paymentStatus = paymentStatus,
                                            productQuantity = parsedProductQty,
                                            reason = resolvedReason.take(200),
                                            details = finalDetails.take(500)
                                        )
                                        onSave(updated)
                                        onDismiss()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("save_edit_dialog_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Save,
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Guardar",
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
        }
    }
}

@Composable
private fun PosFastQuantityStepperRow(
    label: String,
    valueText: String,
    onValueChange: (String) -> Unit,
    onDelta: (Long) -> Unit,
    accentColor: Color,
    quickValues: List<Long> = emptyList(),
    testTagPrefix: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (quickValues.isNotEmpty()) {
                val currentLong = valueText.toLongOrNull() ?: 0L
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    quickValues.forEach { preset ->
                        val selected = currentLong == preset
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) accentColor else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (selected) accentColor else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onValueChange(preset.toString()) }
                                .testTag("${testTagPrefix}_quick_$preset")
                        ) {
                            Text(
                                text = "$preset",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable { onDelta(-1L) }
                    .testTag("${testTagPrefix}_minus_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Remove,
                        contentDescription = "Restar 1 a $label",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            OutlinedTextField(
                value = valueText,
                onValueChange = onValueChange,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                textStyle = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .width(74.dp)
                    .testTag("${testTagPrefix}_input")
            )

            Surface(
                shape = CircleShape,
                color = accentColor.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable { onDelta(1L) }
                    .testTag("${testTagPrefix}_plus_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Sumar 1 a $label",
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactTransactionDetailRow(
    label: String,
    value: String,
    highlightColor: Color? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.45f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = highlightColor ?: MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.55f)
        )
    }
}

