package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.isDarkThemeActive
import kotlinx.coroutines.delay
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@Composable
fun FinancialCalculatorModal(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isDark = isDarkThemeActive

    // 0 = Calculadora, 1 = Contar Billetes
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showHistoryPanel by rememberSaveable { mutableStateOf(false) }

    var expression by rememberSaveable { mutableStateOf("") }
    var lastEvaluatedFormula by rememberSaveable { mutableStateOf("") }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var justEvaluated by rememberSaveable { mutableStateOf(false) }
    var evalCommitSeq by rememberSaveable { mutableIntStateOf(0) }
    var copiedFeedbackActive by remember { mutableStateOf(false) }

    LaunchedEffect(copiedFeedbackActive) {
        if (copiedFeedbackActive) {
            delay(1500L)
            copiedFeedbackActive = false
        }
    }

    var historyList by remember {
        mutableStateOf(FinancialCalculatorStorage.loadHistory(context))
    }
    var memoryValue by remember {
        mutableStateOf(FinancialCalculatorStorage.loadMemory(context))
    }

    val billCounts = remember {
        val loaded = FinancialCalculatorStorage.loadBillCounts(context)
        mutableStateMapOf<Int, String>().apply {
            STANDARD_CASH_DENOMINATIONS.forEach { spec ->
                put(spec.value, loaded[spec.value] ?: "")
            }
        }
    }

    fun persistBillCounts() {
        FinancialCalculatorStorage.saveBillCounts(context, billCounts.toMap())
    }

    fun recordHistoryEntry(exprText: String, resultBd: BigDecimal, isBillCount: Boolean = false) {
        val formattedRes = FinancialCalculatorEngine.formatBigDecimal(resultBd, currencyStyle = isBillCount)
        val rawRes = FinancialCalculatorEngine.toPlainNumberString(resultBd)
        val newEntry = CalculatorHistoryEntry(
            id = UUID.randomUUID().toString(),
            expression = exprText,
            resultFormatted = formattedRes,
            rawResult = rawRes,
            timestampMillis = System.currentTimeMillis(),
            isBillCount = isBillCount
        )
        val updated = listOf(newEntry) + historyList
        historyList = updated.take(60)
        FinancialCalculatorStorage.saveHistory(context, historyList)
    }

    val liveOutcome = remember(expression) {
        FinancialCalculatorEngine.evaluate(expression)
    }
    val hasOperatorInExpression = remember(expression) {
        expression.drop(if (expression.startsWith("-")) 1 else 0).any {
            it in charArrayOf('+', '-', '*', '/', '%')
        }
    }

    fun currentNumericValue(): BigDecimal {
        return when (val out = FinancialCalculatorEngine.evaluate(expression)) {
            is FinancialCalculatorEngine.EvalOutcome.Success -> out.value
            is FinancialCalculatorEngine.EvalOutcome.Error -> BigDecimal.ZERO
        }
    }

    fun currentNumberSegment(expr: String): String {
        var i = expr.length - 1
        while (i >= 0 && (expr[i].isDigit() || expr[i] == '.')) {
            i--
        }
        return expr.substring(i + 1)
    }

    fun appendDigitOrZero(digits: String) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        errorMessage = null
        if (justEvaluated) {
            expression = if (digits == "00") "0" else digits
            justEvaluated = false
            return
        }
        val seg = currentNumberSegment(expression)
        if (seg == "0") {
            if (digits == "0" || digits == "00") return
            expression = expression.dropLast(1) + digits
            return
        }
        if (seg.isEmpty() && digits == "00") {
            expression += "0"
            return
        }
        if (seg.length >= 15) return
        expression += digits
    }

    fun appendDecimalPoint() {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        errorMessage = null
        if (justEvaluated) {
            expression = "0."
            justEvaluated = false
            return
        }
        val seg = currentNumberSegment(expression)
        if (seg.contains('.')) return
        expression += if (seg.isEmpty()) "0." else "."
    }

    fun appendOperator(op: Char) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        errorMessage = null
        justEvaluated = false
        if (expression.isEmpty()) {
            if (op == '-') expression = "-"
            return
        }
        val last = expression.last()
        if (last in charArrayOf('+', '-', '*', '/')) {
            if (expression.length == 1 && last == '-') return
            expression = expression.dropLast(1) + op
        } else if (last == '.') {
            expression = expression.dropLast(1) + op
        } else {
            expression += op
        }
    }

    fun applyPercent() {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        errorMessage = null
        justEvaluated = false
        if (expression.isEmpty()) return
        val last = expression.last()
        if (last.isDigit() || last == ')') {
            expression += "%"
        }
    }

    fun applyQuickIva16() {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        errorMessage = null
        if (expression.isBlank()) return
        val baseVal = currentNumericValue()
        if (baseVal.compareTo(BigDecimal.ZERO) == 0) return
        val basePlain = FinancialCalculatorEngine.toPlainNumberString(baseVal)
        val exprWithIva = "$basePlain+16%"
        val displayFormula = FinancialCalculatorEngine.formatExpressionForDisplay(exprWithIva)
        when (val outcome = FinancialCalculatorEngine.evaluate(exprWithIva)) {
            is FinancialCalculatorEngine.EvalOutcome.Success -> {
                val plainResult = FinancialCalculatorEngine.toPlainNumberString(outcome.value)
                recordHistoryEntry(displayFormula, outcome.value, isBillCount = false)
                lastEvaluatedFormula = "$displayFormula ="
                expression = plainResult
                justEvaluated = true
                evalCommitSeq += 1
            }
            is FinancialCalculatorEngine.EvalOutcome.Error -> {
                errorMessage = outcome.message
            }
        }
    }

    fun toggleSign() {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        errorMessage = null
        if (expression.isEmpty()) {
            expression = "-"
            justEvaluated = false
            return
        }
        if (justEvaluated || !hasOperatorInExpression) {
            expression = if (expression.startsWith("-")) {
                expression.removePrefix("-")
            } else {
                "-$expression"
            }
            return
        }
        var i = expression.length - 1
        while (i >= 0 && (expression[i].isDigit() || expression[i] == '.')) {
            i--
        }
        if (i >= 0 && expression[i] == '-') {
            val beforeMinus = expression.getOrNull(i - 1)
            if (beforeMinus == null || beforeMinus in charArrayOf('+', '-', '*', '/', '(')) {
                expression = expression.removeRange(i, i + 1)
                return
            }
        }
        val insertPos = i + 1
        expression = expression.substring(0, insertPos) + "-" + expression.substring(insertPos)
    }

    fun backspace() {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        errorMessage = null
        justEvaluated = false
        if (expression.isNotEmpty()) {
            expression = expression.dropLast(1)
        }
    }

    fun clearAll() {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        errorMessage = null
        expression = ""
        lastEvaluatedFormula = ""
        justEvaluated = false
        evalCommitSeq += 1
    }

    fun evaluateEquals() {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        if (expression.isBlank()) return
        val displayFormula = FinancialCalculatorEngine.formatExpressionForDisplay(expression)
        when (val outcome = FinancialCalculatorEngine.evaluate(expression)) {
            is FinancialCalculatorEngine.EvalOutcome.Success -> {
                val plainResult = FinancialCalculatorEngine.toPlainNumberString(outcome.value)
                recordHistoryEntry(displayFormula, outcome.value, isBillCount = false)
                lastEvaluatedFormula = "$displayFormula ="
                expression = plainResult
                errorMessage = null
                justEvaluated = true
                evalCommitSeq += 1
            }
            is FinancialCalculatorEngine.EvalOutcome.Error -> {
                errorMessage = outcome.message
            }
        }
    }

    fun copyCurrentResultToClipboard() {
        val valueToCopy = when {
            liveOutcome is FinancialCalculatorEngine.EvalOutcome.Success && expression.isNotBlank() ->
                FinancialCalculatorEngine.toPlainNumberString(liveOutcome.value)
            expression.isNotBlank() -> expression
            else -> "0"
        }
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Resultado Calculadora", valueToCopy))
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        copiedFeedbackActive = true
    }

    SafeModalDialog(
        onDismissRequest = onDismiss,
        maxWidth = 540.dp
    ) { maxAvailableHeight ->
        val modalBg = if (isDark) Color(0xFF0D1321) else Color(0xFFF8FAFC)
        val modalBorder = if (isDark) Color(0xFF1F2B42) else Color(0xFFCBD5E1)

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxAvailableHeight)
                .testTag("financial_calculator_modal"),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = modalBg),
            elevation = CardDefaults.cardElevation(defaultElevation = 14.dp),
            border = BorderStroke(1.dp, modalBorder)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Studio Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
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
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(Color(0xFF2563EB), Color(0xFF0F172A))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Calculate,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Calculadora Pro",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Precisión financiera • Efectivo",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        val historyBtnBg by animateColorAsState(
                            targetValue = if (showHistoryPanel) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                if (isDark) Color(0xFF182235) else Color(0xFFE2E8F0)
                            },
                            animationSpec = tween(180),
                            label = "calc_hist_btn_bg"
                        )
                        val historyBtnContent by animateColorAsState(
                            targetValue = if (showHistoryPanel) {
                                Color.White
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            animationSpec = tween(180),
                            label = "calc_hist_btn_fg"
                        )
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showHistoryPanel = !showHistoryPanel
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = historyBtnBg,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(36.dp)
                                .testTag("calc_toggle_history_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.History,
                                    contentDescription = "Historial de operaciones",
                                    tint = historyBtnContent,
                                    modifier = Modifier.size(16.dp)
                                )
                                AnimatedContent(
                                    targetState = historyList.size,
                                    transitionSpec = {
                                        (slideInVertically { -it } + fadeIn()) togetherWith
                                            (slideOutVertically { it } + fadeOut())
                                    },
                                    label = "calc_hist_count_anim"
                                ) { count ->
                                    Text(
                                        text = "$count",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = historyBtnContent
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("close_financial_calculator_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cerrar calculadora",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Spring-Gliding Segmented Switcher
                CalcSlidingTabSwitcher(
                    selectedTab = selectedTab,
                    onSelectTab = { newTab ->
                        if (newTab != selectedTab) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedTab = newTab
                        }
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )

                // Spring-Animated Persistent History Tape Drawer
                AnimatedVisibility(
                    visible = showHistoryPanel,
                    enter = expandVertically(
                        animationSpec = spring(
                            dampingRatio = 0.82f,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) + fadeIn(tween(180)),
                    exit = shrinkVertically(tween(180)) + fadeOut(tween(130))
                ) {
                    CalculatorHistoryDrawer(
                        historyList = historyList,
                        onSelectEntry = { entry ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (justEvaluated || expression.isEmpty()) {
                                expression = entry.rawResult
                                justEvaluated = false
                            } else {
                                val last = expression.lastOrNull()
                                if (last != null && last in charArrayOf('+', '-', '*', '/', '(')) {
                                    expression += entry.rawResult
                                } else {
                                    expression = entry.rawResult
                                }
                            }
                            selectedTab = 0
                            showHistoryPanel = false
                        },
                        onDeleteEntry = { targetId ->
                            historyList = historyList.filterNot { it.id == targetId }
                            FinancialCalculatorStorage.saveHistory(context, historyList)
                        },
                        onClearAll = {
                            historyList = emptyList()
                            FinancialCalculatorStorage.saveHistory(context, emptyList())
                        }
                    )
                }

                // Smooth Directional Slide Transition Between Calculator & Bill Counter
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        val direction = if (targetState > initialState) 1 else -1
                        (slideInHorizontally(
                            animationSpec = spring(
                                dampingRatio = 0.84f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        ) { it / 3 * direction } + fadeIn(tween(200))) togetherWith
                            (slideOutHorizontally(tween(160)) { -it / 4 * direction } + fadeOut(tween(140)))
                    },
                    label = "calc_tab_content_transition"
                ) { activeTab ->
                    if (activeTab == 0) {
                        StandardCalculatorContent(
                            expression = expression,
                            lastEvaluatedFormula = lastEvaluatedFormula,
                            errorMessage = errorMessage,
                            justEvaluated = justEvaluated,
                            evalCommitSeq = evalCommitSeq,
                            hasOperatorInExpression = hasOperatorInExpression,
                            liveOutcome = liveOutcome,
                            memoryValue = memoryValue,
                            copiedFeedbackActive = copiedFeedbackActive,
                            onCopyResult = ::copyCurrentResultToClipboard,
                            onMemoryClear = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                memoryValue = BigDecimal.ZERO
                                FinancialCalculatorStorage.saveMemory(context, memoryValue)
                            },
                            onMemoryRecall = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (memoryValue.compareTo(BigDecimal.ZERO) != 0) {
                                    val memPlain = FinancialCalculatorEngine.toPlainNumberString(memoryValue)
                                    if (justEvaluated || expression.isEmpty()) {
                                        expression = memPlain
                                        justEvaluated = false
                                    } else {
                                        val last = expression.last()
                                        if (last in charArrayOf('+', '-', '*', '/', '(')) {
                                            expression += memPlain
                                        } else {
                                            expression = memPlain
                                        }
                                    }
                                }
                            },
                            onMemoryAdd = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val currentVal = currentNumericValue()
                                memoryValue = memoryValue.add(currentVal)
                                FinancialCalculatorStorage.saveMemory(context, memoryValue)
                            },
                            onMemorySubtract = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val currentVal = currentNumericValue()
                                memoryValue = memoryValue.subtract(currentVal)
                                FinancialCalculatorStorage.saveMemory(context, memoryValue)
                            },
                            onQuickIva = ::applyQuickIva16,
                            onDigit = ::appendDigitOrZero,
                            onDecimal = ::appendDecimalPoint,
                            onOperator = ::appendOperator,
                            onPercent = ::applyPercent,
                            onToggleSign = ::toggleSign,
                            onBackspace = ::backspace,
                            onClearAll = ::clearAll,
                            onEquals = ::evaluateEquals
                        )
                    } else {
                        BillCounterContent(
                            billCounts = billCounts,
                            onUpdateCount = { denom, newCount ->
                                billCounts[denom] = newCount
                                persistBillCounts()
                            },
                            onClearAllCounts = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                STANDARD_CASH_DENOMINATIONS.forEach { billCounts[it.value] = "" }
                                persistBillCounts()
                            },
                            onSaveCountToHistory = { summaryFormula, totalBd ->
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                recordHistoryEntry(summaryFormula, totalBd, isBillCount = true)
                            },
                            onSendTotalToCalculator = { summaryFormula, totalBd ->
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                recordHistoryEntry(summaryFormula, totalBd, isBillCount = true)
                                expression = FinancialCalculatorEngine.toPlainNumberString(totalBd)
                                lastEvaluatedFormula = "$summaryFormula ="
                                justEvaluated = true
                                evalCommitSeq += 1
                                selectedTab = 0
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CalculatorHistoryDrawer(
    historyList: List<CalculatorHistoryEntry>,
    onSelectEntry: (CalculatorHistoryEntry) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onClearAll: () -> Unit
) {
    val isDark = isDarkThemeActive
    val timeFormatter = remember { SimpleDateFormat("dd MMM, HH:mm", Locale("es", "MX")) }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag("calc_history_drawer"),
        shape = RoundedCornerShape(18.dp),
        color = if (isDark) Color(0xFF131C2E) else Color(0xFFF1F5F9),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "HISTORIAL RECIENTE (${historyList.size})",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
                if (historyList.isNotEmpty()) {
                    TextButton(
                        onClick = onClearAll,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(30.dp)
                            .testTag("calc_clear_history_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Limpiar", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (historyList.isEmpty()) {
                Text(
                    text = "Tus operaciones y conteos de billetes se guardarán aquí automáticamente. Toca cualquiera para reutilizarlo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(historyList, key = { it.id }) { entry ->
                        Surface(
                            onClick = { onSelectEntry(entry) },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (entry.isBillCount) {
                                            Surface(
                                                shape = RoundedCornerShape(5.dp),
                                                color = Color(0xFF10B981).copy(alpha = 0.16f)
                                            ) {
                                                Text(
                                                    text = "CONTEO",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color(0xFF10B981),
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = timeFormatter.format(Date(entry.timestampMillis)),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = entry.expression,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = JetBrainsMonoFamily,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "= $${entry.resultFormatted}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF10B981)
                                    )
                                    IconButton(
                                        onClick = { onDeleteEntry(entry.id) }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Eliminar del historial",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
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
private fun StandardCalculatorContent(
    expression: String,
    lastEvaluatedFormula: String,
    errorMessage: String?,
    justEvaluated: Boolean,
    evalCommitSeq: Int,
    hasOperatorInExpression: Boolean,
    liveOutcome: FinancialCalculatorEngine.EvalOutcome,
    memoryValue: BigDecimal,
    copiedFeedbackActive: Boolean,
    onCopyResult: () -> Unit,
    onMemoryClear: () -> Unit,
    onMemoryRecall: () -> Unit,
    onMemoryAdd: () -> Unit,
    onMemorySubtract: () -> Unit,
    onQuickIva: () -> Unit,
    onDigit: (String) -> Unit,
    onDecimal: () -> Unit,
    onOperator: (Char) -> Unit,
    onPercent: () -> Unit,
    onToggleSign: () -> Unit,
    onBackspace: () -> Unit,
    onClearAll: () -> Unit,
    onEquals: () -> Unit
) {
    val hasMemory = memoryValue.compareTo(BigDecimal.ZERO) != 0
    val displayExpr = remember(expression) {
        FinancialCalculatorEngine.formatExpressionForDisplay(expression)
    }
    val previewText = when {
        errorMessage != null -> errorMessage
        hasOperatorInExpression && liveOutcome is FinancialCalculatorEngine.EvalOutcome.Success ->
            "= $${FinancialCalculatorEngine.formatBigDecimal(liveOutcome.value)}"
        else -> ""
    }
    val trailingOperator = expression.lastOrNull()?.takeIf {
        it in charArrayOf('+', '-', '*', '/') && !(expression.length == 1 && it == '-')
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Flagship OLED Precision Display
        CalcPrecisionOledDisplay(
            displayExpr = displayExpr,
            lastEvaluatedFormula = lastEvaluatedFormula,
            previewText = previewText,
            errorMessage = errorMessage,
            justEvaluated = justEvaluated,
            evalCommitSeq = evalCommitSeq,
            memoryValue = memoryValue,
            copiedFeedbackActive = copiedFeedbackActive,
            onRecallMemory = onMemoryRecall,
            onCopyResult = onCopyResult
        )

        // 2. Tactile Memory + Quick +IVA + Backspace Utility Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CalcTactileUtilityChip(
                label = "MC",
                enabled = hasMemory,
                onClick = onMemoryClear,
                modifier = Modifier.weight(1f)
            )
            CalcTactileUtilityChip(
                label = "MR",
                enabled = hasMemory,
                highlighted = hasMemory,
                onClick = onMemoryRecall,
                modifier = Modifier.weight(1f)
            )
            CalcTactileUtilityChip(
                label = "M−",
                enabled = true,
                onClick = onMemorySubtract,
                modifier = Modifier.weight(1f)
            )
            CalcTactileUtilityChip(
                label = "M+",
                enabled = true,
                onClick = onMemoryAdd,
                modifier = Modifier.weight(1f)
            )
            CalcTactileUtilityChip(
                label = "+IVA",
                enabled = expression.isNotBlank(),
                highlighted = expression.isNotBlank(),
                onClick = onQuickIva,
                modifier = Modifier.weight(1.15f),
                testTag = "calc_btn_quick_iva"
            )
            CalcTactileBackspaceKey(
                onBackspace = onBackspace,
                onLongClearAll = onClearAll,
                modifier = Modifier.weight(1.15f)
            )
        }

        // 3. Material 3 Expressive Morphing Keypad (5x4)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            // Row 1: AC, ±, %, ÷
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                ExpressiveCalcKeyButton("AC", CalcKeyRole.CLEAR, false, onClearAll, Modifier.weight(1f), testTag = "calc_btn_ac")
                ExpressiveCalcKeyButton("±", CalcKeyRole.FUNCTION, false, onToggleSign, Modifier.weight(1f), testTag = "calc_btn_sign")
                ExpressiveCalcKeyButton("%", CalcKeyRole.FUNCTION, false, onPercent, Modifier.weight(1f), testTag = "calc_btn_percent")
                ExpressiveCalcKeyButton("÷", CalcKeyRole.OPERATOR, trailingOperator == '/', { onOperator('/') }, Modifier.weight(1f), testTag = "calc_btn_div")
            }
            // Row 2: 7, 8, 9, ×
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                ExpressiveCalcKeyButton("7", CalcKeyRole.DIGIT, false, { onDigit("7") }, Modifier.weight(1f), testTag = "calc_btn_7")
                ExpressiveCalcKeyButton("8", CalcKeyRole.DIGIT, false, { onDigit("8") }, Modifier.weight(1f), testTag = "calc_btn_8")
                ExpressiveCalcKeyButton("9", CalcKeyRole.DIGIT, false, { onDigit("9") }, Modifier.weight(1f), testTag = "calc_btn_9")
                ExpressiveCalcKeyButton("×", CalcKeyRole.OPERATOR, trailingOperator == '*', { onOperator('*') }, Modifier.weight(1f), testTag = "calc_btn_mul")
            }
            // Row 3: 4, 5, 6, −
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                ExpressiveCalcKeyButton("4", CalcKeyRole.DIGIT, false, { onDigit("4") }, Modifier.weight(1f), testTag = "calc_btn_4")
                ExpressiveCalcKeyButton("5", CalcKeyRole.DIGIT, false, { onDigit("5") }, Modifier.weight(1f), testTag = "calc_btn_5")
                ExpressiveCalcKeyButton("6", CalcKeyRole.DIGIT, false, { onDigit("6") }, Modifier.weight(1f), testTag = "calc_btn_6")
                ExpressiveCalcKeyButton("−", CalcKeyRole.OPERATOR, trailingOperator == '-', { onOperator('-') }, Modifier.weight(1f), testTag = "calc_btn_sub")
            }
            // Row 4: 1, 2, 3, +
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                ExpressiveCalcKeyButton("1", CalcKeyRole.DIGIT, false, { onDigit("1") }, Modifier.weight(1f), testTag = "calc_btn_1")
                ExpressiveCalcKeyButton("2", CalcKeyRole.DIGIT, false, { onDigit("2") }, Modifier.weight(1f), testTag = "calc_btn_2")
                ExpressiveCalcKeyButton("3", CalcKeyRole.DIGIT, false, { onDigit("3") }, Modifier.weight(1f), testTag = "calc_btn_3")
                ExpressiveCalcKeyButton("+", CalcKeyRole.OPERATOR, trailingOperator == '+', { onOperator('+') }, Modifier.weight(1f), testTag = "calc_btn_add")
            }
            // Row 5: 0, 00, ., =
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                ExpressiveCalcKeyButton("0", CalcKeyRole.DIGIT, false, { onDigit("0") }, Modifier.weight(1f), testTag = "calc_btn_0")
                ExpressiveCalcKeyButton("00", CalcKeyRole.DIGIT, false, { onDigit("00") }, Modifier.weight(1f), testTag = "calc_btn_00")
                ExpressiveCalcKeyButton(".", CalcKeyRole.DIGIT, false, onDecimal, Modifier.weight(1f), testTag = "calc_btn_dot")
                ExpressiveCalcKeyButton("=", CalcKeyRole.EQUALS, false, onEquals, Modifier.weight(1f), testTag = "calc_btn_equals")
            }
        }
    }
}

@Composable
private fun BillCounterContent(
    billCounts: Map<Int, String>,
    onUpdateCount: (denom: Int, newCount: String) -> Unit,
    onClearAllCounts: () -> Unit,
    onSaveCountToHistory: (summaryFormula: String, totalBd: BigDecimal) -> Unit,
    onSendTotalToCalculator: (summaryFormula: String, totalBd: BigDecimal) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val isDark = isDarkThemeActive

    val denominationBreakdowns = remember(billCounts.toMap()) {
        STANDARD_CASH_DENOMINATIONS.map { spec ->
            val rawStr = billCounts[spec.value].orEmpty()
            val qty = rawStr.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
            val subtotal = BigDecimal.valueOf(spec.value.toLong()).multiply(BigDecimal.valueOf(qty))
            Triple(spec, qty, subtotal)
        }
    }

    val totalAmountBd = remember(denominationBreakdowns) {
        denominationBreakdowns.fold(BigDecimal.ZERO) { acc, triple -> acc.add(triple.third) }
    }
    val totalPiecesCount = remember(denominationBreakdowns) {
        denominationBreakdowns.sumOf { it.second }
    }
    val activeFormulaSummary = remember(denominationBreakdowns) {
        val activeParts = denominationBreakdowns
            .filter { it.second > 0L }
            .map { (spec, qty, _) -> "$qty de $${spec.value}" }
        if (activeParts.isEmpty()) "Sin billetes ingresados" else activeParts.joinToString(" + ")
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Obsidian-Emerald Studio Grand Total Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF062C22),
                            Color(0xFF064E3B),
                            Color(0xFF0F172A)
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    color = Color(0xFF34D399).copy(alpha = 0.45f),
                    shape = RoundedCornerShape(22.dp)
                )
                .testTag("bill_counter_total_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "TOTAL CONTADO",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF6EE7B7)
                        )
                        AnimatedContent(
                            targetState = FinancialCalculatorEngine.formatBigDecimal(totalAmountBd, currencyStyle = true),
                            transitionSpec = {
                                (slideInVertically { it / 2 } + fadeIn(tween(150))) togetherWith
                                    (slideOutVertically { -it / 2 } + fadeOut(tween(100)))
                            },
                            label = "bill_counter_total_anim"
                        ) { formattedTotal ->
                            Text(
                                text = "$$formattedTotal",
                                style = MaterialTheme.typography.headlineMedium,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("bill_counter_grand_total_text")
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF10B981).copy(alpha = 0.25f),
                            border = BorderStroke(1.dp, Color(0xFF34D399).copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "$totalPiecesCount pzas",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFA7F3D0),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        AnimatedVisibility(
                            visible = totalPiecesCount > 0L,
                            enter = scaleIn() + fadeIn(),
                            exit = scaleOut() + fadeOut()
                        ) {
                            TextButton(
                                onClick = onClearAllCounts,
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(28.dp)
                                    .testTag("bill_counter_clear_btn")
                            ) {
                                Text(
                                    text = "Limpiar",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFCA5A5)
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = totalPiecesCount > 0L) {
                    Text(
                        text = activeFormulaSummary,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = JetBrainsMonoFamily,
                        color = Color(0xFFD1FAE5).copy(alpha = 0.88f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        }

        // Scrollable Denominations List
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 290.dp)
                .testTag("bill_counter_denominations_list"),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            items(STANDARD_CASH_DENOMINATIONS, key = { it.value }) { spec ->
                val rawText = billCounts[spec.value].orEmpty()
                val qty = rawText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                val subtotalBd = BigDecimal.valueOf(spec.value.toLong()).multiply(BigDecimal.valueOf(qty))
                val accentColor = Color(spec.accentColorHex)

                val rowBg by animateColorAsState(
                    targetValue = if (qty > 0L) {
                        accentColor.copy(alpha = if (isDark) 0.18f else 0.10f)
                    } else {
                        if (isDark) Color(0xFF151E30) else Color.White
                    },
                    animationSpec = tween(180),
                    label = "bill_row_bg_${spec.value}"
                )
                val rowBorder by animateColorAsState(
                    targetValue = if (qty > 0L) {
                        accentColor.copy(alpha = 0.65f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    },
                    animationSpec = tween(180),
                    label = "bill_row_border_${spec.value}"
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = rowBg,
                    border = BorderStroke(if (qty > 0L) 1.5.dp else 1.dp, rowBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Denomination Badge
                        Box(modifier = Modifier.width(78.dp)) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = accentColor.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = "$${spec.value}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = accentColor,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }

                        // Quantity Controls (- [Input] +)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            CalcSpringStepperButton(
                                icon = Icons.Default.Remove,
                                contentDescription = "Restar billete de $${spec.value}",
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                borderColor = MaterialTheme.colorScheme.outlineVariant,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    val next = (qty - 1L).coerceAtLeast(0L)
                                    onUpdateCount(spec.value, if (next == 0L) "" else next.toString())
                                }
                            )

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (qty > 0L) accentColor else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .width(62.dp)
                                    .height(34.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                ) {
                                    BasicTextField(
                                        value = rawText,
                                        onValueChange = { input ->
                                            val digitsOnly = input.filter { it.isDigit() }.take(6)
                                            onUpdateCount(
                                                spec.value,
                                                digitsOnly.trimStart('0').ifEmpty {
                                                    if (digitsOnly.isNotEmpty()) "0" else ""
                                                }
                                            )
                                        },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        textStyle = TextStyle(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 14.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Center
                                        ),
                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("bill_input_${spec.value}")
                                    )
                                    if (rawText.isEmpty()) {
                                        Text(
                                            text = "0",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontFamily = JetBrainsMonoFamily,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                        )
                                    }
                                }
                            }

                            CalcSpringStepperButton(
                                icon = Icons.Default.Add,
                                contentDescription = "Sumar billete de $${spec.value}",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    val next = (qty + 1L).coerceAtMost(999_999L)
                                    onUpdateCount(spec.value, next.toString())
                                }
                            )
                        }

                        // Subtotal for Denomination
                        Text(
                            text = "$${FinancialCalculatorEngine.formatBigDecimal(subtotalBd, currencyStyle = true)}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = if (qty > 0L) FontWeight.ExtraBold else FontWeight.Normal,
                            color = if (qty > 0L) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                            },
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(92.dp)
                        )
                    }
                }
            }
        }

        // Bottom Actions: Save to History or Transfer to Calculator
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = {
                    if (totalAmountBd.compareTo(BigDecimal.ZERO) > 0) {
                        onSaveCountToHistory(activeFormulaSummary, totalAmountBd)
                    }
                },
                enabled = totalAmountBd.compareTo(BigDecimal.ZERO) > 0,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("bill_counter_save_history_btn")
            ) {
                Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Guardar", fontWeight = FontWeight.Bold, maxLines = 1)
            }

            Button(
                onClick = {
                    if (totalAmountBd.compareTo(BigDecimal.ZERO) > 0) {
                        onSendTotalToCalculator(activeFormulaSummary, totalAmountBd)
                    }
                },
                enabled = totalAmountBd.compareTo(BigDecimal.ZERO) > 0,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF10B981),
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("bill_counter_use_in_calc_btn")
            ) {
                Icon(Icons.Default.Calculate, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Usar en Calc", fontWeight = FontWeight.ExtraBold, maxLines = 1)
            }
        }
    }
}
