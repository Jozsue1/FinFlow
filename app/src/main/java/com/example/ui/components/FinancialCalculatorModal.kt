package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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

    // 0 = Calculadora, 1 = Contar Billetes
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showHistoryPanel by rememberSaveable { mutableStateOf(false) }

    var expression by rememberSaveable { mutableStateOf("") }
    var lastEvaluatedFormula by rememberSaveable { mutableStateOf("") }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var justEvaluated by rememberSaveable { mutableStateOf(false) }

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
            }
            is FinancialCalculatorEngine.EvalOutcome.Error -> {
                errorMessage = outcome.message
            }
        }
    }

    SafeModalDialog(
        onDismissRequest = onDismiss,
        maxWidth = 540.dp
    ) { maxAvailableHeight ->
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxAvailableHeight)
                .testTag("financial_calculator_modal"),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Icon(
                                imageVector = Icons.Default.Calculate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier
                                    .padding(7.dp)
                                    .size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Calculadora y Contador",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Precisión financiera • Historial guardado",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            onClick = { showHistoryPanel = !showHistoryPanel },
                            shape = RoundedCornerShape(10.dp),
                            color = if (showHistoryPanel) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                            },
                            modifier = Modifier.testTag("calc_toggle_history_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.History,
                                    contentDescription = "Historial de operaciones",
                                    tint = if (showHistoryPanel) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${historyList.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (showHistoryPanel) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("close_financial_calculator_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Cerrar calculadora")
                        }
                    }
                }

                // Segmented Tab Switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isCalcTab = selectedTab == 0
                    Surface(
                        onClick = { selectedTab = 0 },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isCalcTab) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("calc_tab_calculator")
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 9.dp, horizontal = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Calculate,
                                contentDescription = null,
                                tint = if (isCalcTab) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Calculadora",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (isCalcTab) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    val isBillsTab = selectedTab == 1
                    Surface(
                        onClick = { selectedTab = 1 },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isBillsTab) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("calc_tab_bill_counter")
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 9.dp, horizontal = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Payments,
                                contentDescription = null,
                                tint = if (isBillsTab) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Contar Billetes",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (isBillsTab) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Expandable Persistent History Drawer
                AnimatedVisibility(visible = showHistoryPanel) {
                    CalculatorHistoryDrawer(
                        historyList = historyList,
                        onSelectEntry = { entry ->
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

                HorizontalDivider(
                    modifier = Modifier.padding(top = 4.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )

                if (selectedTab == 0) {
                    StandardCalculatorContent(
                        expression = expression,
                        lastEvaluatedFormula = lastEvaluatedFormula,
                        errorMessage = errorMessage,
                        hasOperatorInExpression = hasOperatorInExpression,
                        liveOutcome = liveOutcome,
                        memoryValue = memoryValue,
                        onMemoryClear = {
                            memoryValue = BigDecimal.ZERO
                            FinancialCalculatorStorage.saveMemory(context, memoryValue)
                        },
                        onMemoryRecall = {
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
                            val currentVal = currentNumericValue()
                            memoryValue = memoryValue.add(currentVal)
                            FinancialCalculatorStorage.saveMemory(context, memoryValue)
                        },
                        onMemorySubtract = {
                            val currentVal = currentNumericValue()
                            memoryValue = memoryValue.subtract(currentVal)
                            FinancialCalculatorStorage.saveMemory(context, memoryValue)
                        },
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
                            STANDARD_CASH_DENOMINATIONS.forEach { billCounts[it.value] = "" }
                            persistBillCounts()
                        },
                        onSaveCountToHistory = { summaryFormula, totalBd ->
                            recordHistoryEntry(summaryFormula, totalBd, isBillCount = true)
                        },
                        onSendTotalToCalculator = { summaryFormula, totalBd ->
                            recordHistoryEntry(summaryFormula, totalBd, isBillCount = true)
                            expression = FinancialCalculatorEngine.toPlainNumberString(totalBd)
                            lastEvaluatedFormula = "$summaryFormula ="
                            justEvaluated = true
                            selectedTab = 0
                        }
                    )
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
    val timeFormatter = remember { SimpleDateFormat("dd MMM, HH:mm", Locale("es", "MX")) }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag("calc_history_drawer"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Memoria de Historial (${historyList.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
                if (historyList.isNotEmpty()) {
                    TextButton(
                        onClick = onClearAll,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier
                            .height(28.dp)
                            .testTag("calc_clear_history_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Limpiar", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            if (historyList.isEmpty()) {
                Text(
                    text = "Tus operaciones y conteos de billetes se guardarán aquí automáticamente. Toca cualquier resultado para reutilizarlo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 185.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(historyList, key = { it.id }) { entry ->
                        Surface(
                            onClick = { onSelectEntry(entry) },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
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
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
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
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    IconButton(
                                        onClick = { onDeleteEntry(entry.id) },
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Eliminar del historial",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp)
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
    hasOperatorInExpression: Boolean,
    liveOutcome: FinancialCalculatorEngine.EvalOutcome,
    memoryValue: BigDecimal,
    onMemoryClear: () -> Unit,
    onMemoryRecall: () -> Unit,
    onMemoryAdd: () -> Unit,
    onMemorySubtract: () -> Unit,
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Main Screen Display
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("calc_display_screen"),
            shape = RoundedCornerShape(18.dp),
            color = if (isDarkThemeActive) Color(0xFF0F172A) else Color(0xFFF1F5F9),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.End
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (hasMemory) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "MEM: $${FinancialCalculatorEngine.formatBigDecimal(memoryValue)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(4.dp))
                    }

                    Text(
                        text = lastEvaluatedFormula,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = JetBrainsMonoFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = displayExpr,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = when {
                            displayExpr.length > 18 -> 20.sp
                            displayExpr.length > 12 -> 24.sp
                            else -> 30.sp
                        }
                    ),
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.End,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calc_main_expression_text")
                )

                val previewText = when {
                    errorMessage != null -> errorMessage
                    hasOperatorInExpression && liveOutcome is FinancialCalculatorEngine.EvalOutcome.Success ->
                        "= $${FinancialCalculatorEngine.formatBigDecimal(liveOutcome.value)}"
                    else -> ""
                }

                Text(
                    text = previewText.ifEmpty { " " },
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    color = if (errorMessage != null) {
                        MaterialTheme.colorScheme.error
                    } else {
                        Color(0xFF10B981)
                    },
                    textAlign = TextAlign.End,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calc_live_preview_text")
                )
            }
        }

        // Memory + Backspace Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CalcMemoryChip(
                label = "MC",
                enabled = hasMemory,
                onClick = onMemoryClear,
                modifier = Modifier.weight(1f)
            )
            CalcMemoryChip(
                label = "MR",
                enabled = hasMemory,
                onClick = onMemoryRecall,
                modifier = Modifier.weight(1f)
            )
            CalcMemoryChip(
                label = "M-",
                enabled = true,
                onClick = onMemorySubtract,
                modifier = Modifier.weight(1f)
            )
            CalcMemoryChip(
                label = "M+",
                enabled = true,
                onClick = onMemoryAdd,
                modifier = Modifier.weight(1f)
            )
            Surface(
                onClick = onBackspace,
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                modifier = Modifier
                    .weight(1.1f)
                    .height(36.dp)
                    .testTag("calc_btn_backspace")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Backspace,
                        contentDescription = "Borrar último dígito",
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Keypad Rows
        val numBg = if (isDarkThemeActive) Color(0xFF1E293B) else Color(0xFFF8FAFC)
        val numText = MaterialTheme.colorScheme.onSurface
        val funcBg = MaterialTheme.colorScheme.secondaryContainer
        val funcText = MaterialTheme.colorScheme.onSecondaryContainer
        val opBg = MaterialTheme.colorScheme.primaryContainer
        val opText = MaterialTheme.colorScheme.onPrimaryContainer

        // Row 1: AC, ±, %, ÷
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CalcKeyButton("AC", Color(0xFFFEE2E2), Color(0xFFDC2626), onClearAll, Modifier.weight(1f), "calc_btn_ac")
            CalcKeyButton("±", funcBg, funcText, onToggleSign, Modifier.weight(1f), "calc_btn_sign")
            CalcKeyButton("%", funcBg, funcText, onPercent, Modifier.weight(1f), "calc_btn_percent")
            CalcKeyButton("÷", opBg, opText, { onOperator('/') }, Modifier.weight(1f), "calc_btn_div")
        }
        // Row 2: 7, 8, 9, ×
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CalcKeyButton("7", numBg, numText, { onDigit("7") }, Modifier.weight(1f), "calc_btn_7")
            CalcKeyButton("8", numBg, numText, { onDigit("8") }, Modifier.weight(1f), "calc_btn_8")
            CalcKeyButton("9", numBg, numText, { onDigit("9") }, Modifier.weight(1f), "calc_btn_9")
            CalcKeyButton("×", opBg, opText, { onOperator('*') }, Modifier.weight(1f), "calc_btn_mul")
        }
        // Row 3: 4, 5, 6, −
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CalcKeyButton("4", numBg, numText, { onDigit("4") }, Modifier.weight(1f), "calc_btn_4")
            CalcKeyButton("5", numBg, numText, { onDigit("5") }, Modifier.weight(1f), "calc_btn_5")
            CalcKeyButton("6", numBg, numText, { onDigit("6") }, Modifier.weight(1f), "calc_btn_6")
            CalcKeyButton("−", opBg, opText, { onOperator('-') }, Modifier.weight(1f), "calc_btn_sub")
        }
        // Row 4: 1, 2, 3, +
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CalcKeyButton("1", numBg, numText, { onDigit("1") }, Modifier.weight(1f), "calc_btn_1")
            CalcKeyButton("2", numBg, numText, { onDigit("2") }, Modifier.weight(1f), "calc_btn_2")
            CalcKeyButton("3", numBg, numText, { onDigit("3") }, Modifier.weight(1f), "calc_btn_3")
            CalcKeyButton("+", opBg, opText, { onOperator('+') }, Modifier.weight(1f), "calc_btn_add")
        }
        // Row 5: 0, 00, ., =
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CalcKeyButton("0", numBg, numText, { onDigit("0") }, Modifier.weight(1f), "calc_btn_0")
            CalcKeyButton("00", numBg, numText, { onDigit("00") }, Modifier.weight(1f), "calc_btn_00")
            CalcKeyButton(".", numBg, numText, onDecimal, Modifier.weight(1f), "calc_btn_dot")
            CalcKeyButton(
                label = "=",
                bgColor = Color(0xFF10B981),
                contentColor = Color.White,
                onClick = onEquals,
                modifier = Modifier.weight(1f),
                testTag = "calc_btn_equals"
            )
        }
    }
}

@Composable
private fun CalcMemoryChip(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (enabled) 0.7f else 0.3f),
        modifier = modifier.height(36.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                }
            )
        }
    }
}

@Composable
private fun CalcKeyButton(
    label: String,
    bgColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        modifier = modifier
            .height(52.dp)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleLarge,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.ExtraBold,
                color = contentColor
            )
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
        // Grand Total Banner
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("bill_counter_total_card"),
            shape = RoundedCornerShape(18.dp),
            color = if (isDarkThemeActive) Color(0xFF064E3B) else Color(0xFFDCFCE7),
            border = BorderStroke(1.5.dp, Color(0xFF10B981).copy(alpha = 0.6f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "TOTAL CONTADO",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkThemeActive) Color(0xFF6EE7B7) else Color(0xFF047857)
                        )
                        Text(
                            text = "$${FinancialCalculatorEngine.formatBigDecimal(totalAmountBd, currencyStyle = true)}",
                            style = MaterialTheme.typography.headlineMedium,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkThemeActive) Color.White else Color(0xFF065F46),
                            modifier = Modifier.testTag("bill_counter_grand_total_text")
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF10B981).copy(alpha = 0.22f)
                        ) {
                            Text(
                                text = "$totalPiecesCount pzas",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDarkThemeActive) Color(0xFFA7F3D0) else Color(0xFF065F46),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        if (totalPiecesCount > 0L) {
                            TextButton(
                                onClick = onClearAllCounts,
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(26.dp)
                                    .testTag("bill_counter_clear_btn")
                            ) {
                                Text(
                                    text = "Limpiar",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDarkThemeActive) Color(0xFFFCA5A5) else Color(0xFFDC2626)
                                )
                            }
                        }
                    }
                }

                if (totalPiecesCount > 0L) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = activeFormulaSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isDarkThemeActive) Color(0xFFD1FAE5) else Color(0xFF047857),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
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
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(STANDARD_CASH_DENOMINATIONS, key = { it.value }) { spec ->
                val rawText = billCounts[spec.value].orEmpty()
                val qty = rawText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                val subtotalBd = BigDecimal.valueOf(spec.value.toLong()).multiply(BigDecimal.valueOf(qty))
                val accentColor = Color(spec.accentColorHex)

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (qty > 0L) {
                        accentColor.copy(alpha = if (isDarkThemeActive) 0.16f else 0.08f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    },
                    border = BorderStroke(
                        width = if (qty > 0L) 1.5.dp else 1.dp,
                        color = if (qty > 0L) accentColor.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Denomination Badge
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.width(86.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = accentColor.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = "$${spec.value}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = accentColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }

                        // Quantity Controls (- [Input] +)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                onClick = {
                                    val next = (qty - 1L).coerceAtLeast(0L)
                                    onUpdateCount(spec.value, if (next == 0L) "" else next.toString())
                                },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.size(30.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Remove,
                                        contentDescription = "Restar",
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (qty > 0L) accentColor else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .width(66.dp)
                                    .height(32.dp)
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

                            Surface(
                                onClick = {
                                    val next = (qty + 1L).coerceAtMost(999_999L)
                                    onUpdateCount(spec.value, next.toString())
                                },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Sumar",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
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
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            },
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(96.dp)
                        )
                    }
                }
            }
        }

        // Bottom Actions: Save to History or Transfer to Calculator
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    if (totalAmountBd.compareTo(BigDecimal.ZERO) > 0) {
                        onSaveCountToHistory(activeFormulaSummary, totalAmountBd)
                    }
                },
                enabled = totalAmountBd.compareTo(BigDecimal.ZERO) > 0,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .testTag("bill_counter_save_history_btn")
            ) {
                Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Guardar conteo", fontWeight = FontWeight.Bold, maxLines = 1)
            }

            Button(
                onClick = {
                    if (totalAmountBd.compareTo(BigDecimal.ZERO) > 0) {
                        onSendTotalToCalculator(activeFormulaSummary, totalAmountBd)
                    }
                },
                enabled = totalAmountBd.compareTo(BigDecimal.ZERO) > 0,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF10B981),
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .testTag("bill_counter_use_in_calc_btn")
            ) {
                Icon(Icons.Default.Calculate, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Usar en Calc", fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }
}
