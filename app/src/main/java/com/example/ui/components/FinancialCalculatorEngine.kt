package com.example.ui.components

import android.content.Context
import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

@Immutable
data class CalculatorHistoryEntry(
    val id: String,
    val expression: String,
    val resultFormatted: String,
    val rawResult: String,
    val timestampMillis: Long,
    val isBillCount: Boolean = false
)

@Immutable
data class CashDenominationSpec(
    val value: Int,
    val isBill: Boolean,
    val accentColorHex: Long
)

val STANDARD_CASH_DENOMINATIONS: List<CashDenominationSpec> = listOf(
    CashDenominationSpec(1000, isBill = true, accentColorHex = 0xFF7C3AED),
    CashDenominationSpec(500, isBill = true, accentColorHex = 0xFF2563EB),
    CashDenominationSpec(200, isBill = true, accentColorHex = 0xFF059669),
    CashDenominationSpec(100, isBill = true, accentColorHex = 0xFFDC2626),
    CashDenominationSpec(50, isBill = true, accentColorHex = 0xFFDB2777),
    CashDenominationSpec(20, isBill = true, accentColorHex = 0xFFD97706),
    CashDenominationSpec(10, isBill = false, accentColorHex = 0xFFB45309),
    CashDenominationSpec(5, isBill = false, accentColorHex = 0xFF64748B),
    CashDenominationSpec(2, isBill = false, accentColorHex = 0xFF64748B),
    CashDenominationSpec(1, isBill = false, accentColorHex = 0xFF64748B)
)

object FinancialCalculatorStorage {
    private const val PREFS_NAME = "gorditas_financial_calculator_prefs"
    private const val KEY_HISTORY_JSON = "calc_history_json_v1"
    private const val KEY_MEMORY_VALUE = "calc_memory_bd_v1"
    private const val KEY_BILL_COUNTS_JSON = "calc_bill_counts_v1"
    private const val MAX_HISTORY_ITEMS = 60

    fun loadHistory(context: Context): List<CalculatorHistoryEntry> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_HISTORY_JSON, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val list = ArrayList<CalculatorHistoryEntry>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                list.add(
                    CalculatorHistoryEntry(
                        id = obj.optString("id", "h_$i"),
                        expression = obj.optString("expression", ""),
                        resultFormatted = obj.optString("resultFormatted", "0"),
                        rawResult = obj.optString("rawResult", "0"),
                        timestampMillis = obj.optLong("timestampMillis", 0L),
                        isBillCount = obj.optBoolean("isBillCount", false)
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }

    fun saveHistory(context: Context, entries: List<CalculatorHistoryEntry>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val trimmed = entries.take(MAX_HISTORY_ITEMS)
        val arr = JSONArray()
        trimmed.forEach { entry ->
            val obj = JSONObject().apply {
                put("id", entry.id)
                put("expression", entry.expression)
                put("resultFormatted", entry.resultFormatted)
                put("rawResult", entry.rawResult)
                put("timestampMillis", entry.timestampMillis)
                put("isBillCount", entry.isBillCount)
            }
            arr.put(obj)
        }
        prefs.edit().putString(KEY_HISTORY_JSON, arr.toString()).apply()
    }

    fun loadMemory(context: Context): BigDecimal {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_MEMORY_VALUE, "0") ?: "0"
        return runCatching { BigDecimal(raw) }.getOrDefault(BigDecimal.ZERO)
    }

    fun saveMemory(context: Context, value: BigDecimal) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_MEMORY_VALUE, value.stripTrailingZeros().toPlainString()).apply()
    }

    fun loadBillCounts(context: Context): Map<Int, String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_BILL_COUNTS_JSON, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val result = mutableMapOf<Int, String>()
            STANDARD_CASH_DENOMINATIONS.forEach { spec ->
                val countStr = obj.optString(spec.value.toString(), "")
                if (countStr.isNotBlank()) {
                    result[spec.value] = countStr
                }
            }
            result
        }.getOrDefault(emptyMap())
    }

    fun saveBillCounts(context: Context, counts: Map<Int, String>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val obj = JSONObject()
        counts.forEach { (denom, countStr) ->
            if (countStr.isNotBlank()) {
                obj.put(denom.toString(), countStr)
            }
        }
        prefs.edit().putString(KEY_BILL_COUNTS_JSON, obj.toString()).apply()
    }
}

/**
 * High-precision financial expression engine backed by [BigDecimal].
 * Supports +, -, ×, ÷, %, parentheses, unary minus, and financial percentage semantics
 * (e.g., `1000 + 16% = 1160`, `500 - 10% = 450`, `200 × 15% = 30`).
 */
object FinancialCalculatorEngine {
    private val SYMBOLS = DecimalFormatSymbols(Locale.US)
    private val DISPLAY_FORMATTER = DecimalFormat("#,##0.########", SYMBOLS)
    private val CURRENCY_FORMATTER = DecimalFormat("#,##0.##", SYMBOLS)

    sealed class EvalOutcome {
        data class Success(val value: BigDecimal) : EvalOutcome()
        data class Error(val message: String) : EvalOutcome()
    }

    fun formatBigDecimal(value: BigDecimal, currencyStyle: Boolean = false): String {
        val normalized = if (value.compareTo(BigDecimal.ZERO) == 0) BigDecimal.ZERO else value.stripTrailingZeros()
        return if (currencyStyle) {
            CURRENCY_FORMATTER.format(normalized)
        } else {
            DISPLAY_FORMATTER.format(normalized)
        }
    }

    fun toPlainNumberString(value: BigDecimal): String {
        val normalized = if (value.compareTo(BigDecimal.ZERO) == 0) BigDecimal.ZERO else value.stripTrailingZeros()
        return normalized.toPlainString()
    }

    fun formatExpressionForDisplay(rawExpression: String): String {
        if (rawExpression.isBlank()) return "0"
        val sb = StringBuilder()
        var i = 0
        while (i < rawExpression.length) {
            val c = rawExpression[i]
            if (c.isDigit() || c == '.') {
                val start = i
                while (i < rawExpression.length && (rawExpression[i].isDigit() || rawExpression[i] == '.')) {
                    i++
                }
                val token = rawExpression.substring(start, i)
                sb.append(formatNumberTokenWithCommas(token))
            } else {
                when (c) {
                    '*' -> sb.append(" × ")
                    '/' -> sb.append(" ÷ ")
                    '+' -> sb.append(" + ")
                    '-' -> {
                        val prev = rawExpression.take(i).trimEnd().lastOrNull()
                        val isUnary = prev == null || prev in charArrayOf('+', '-', '*', '/', '(')
                        if (isUnary) sb.append("-") else sb.append(" − ")
                    }
                    else -> sb.append(c)
                }
                i++
            }
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    private fun formatNumberTokenWithCommas(token: String): String {
        if (token.isEmpty()) return ""
        val parts = token.split('.', limit = 2)
        val intPart = parts[0]
        val formattedInt = if (intPart.isEmpty()) {
            "0"
        } else {
            runCatching {
                BigDecimal(intPart).let { DecimalFormat("#,##0", SYMBOLS).format(it) }
            }.getOrDefault(intPart)
        }
        return if (parts.size == 2) {
            "$formattedInt.${parts[1]}"
        } else if (token.endsWith(".")) {
            "$formattedInt."
        } else {
            formattedInt
        }
    }

    private sealed class Token {
        data class Num(val value: BigDecimal, val isPercent: Boolean = false) : Token()
        data class Op(val symbol: Char) : Token()
        object LeftParen : Token()
        object RightParen : Token()
    }

    fun evaluate(rawExpression: String): EvalOutcome {
        val cleaned = rawExpression
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace(",", "")
            .replace(" ", "")
            .trim()

        if (cleaned.isEmpty()) return EvalOutcome.Success(BigDecimal.ZERO)

        val trimmedExpr = cleaned.trimEnd { it in charArrayOf('+', '-', '*', '/', '.') }
        if (trimmedExpr.isEmpty()) return EvalOutcome.Success(BigDecimal.ZERO)

        return try {
            val tokens = tokenize(trimmedExpr)
            if (tokens.isEmpty()) return EvalOutcome.Success(BigDecimal.ZERO)
            val rpn = toRpn(tokens)
            val result = evalRpn(rpn)
            EvalOutcome.Success(result)
        } catch (e: ArithmeticException) {
            EvalOutcome.Error("No se puede dividir entre 0")
        } catch (e: Exception) {
            EvalOutcome.Error("Expresión inválida")
        }
    }

    private fun tokenize(expr: String): List<Token> {
        val rawTokens = mutableListOf<Token>()
        var i = 0
        while (i < expr.length) {
            val c = expr[i]
            when {
                c.isDigit() || c == '.' -> {
                    val start = i
                    var dotCount = 0
                    while (i < expr.length && (expr[i].isDigit() || expr[i] == '.')) {
                        if (expr[i] == '.') dotCount++
                        i++
                    }
                    if (dotCount > 1) throw IllegalArgumentException("Número decimal inválido")
                    val numStr = expr.substring(start, i)
                    val bd = if (numStr == ".") BigDecimal.ZERO else BigDecimal(numStr)
                    var isPct = false
                    while (i < expr.length && expr[i] == '%') {
                        isPct = true
                        i++
                    }
                    val finalBd = if (isPct) {
                        bd.divide(BigDecimal(100), 10, RoundingMode.HALF_UP)
                    } else {
                        bd
                    }
                    if (rawTokens.lastOrNull() is Token.RightParen) {
                        rawTokens.add(Token.Op('*'))
                    }
                    rawTokens.add(Token.Num(finalBd, isPercent = isPct))
                }
                c == '(' -> {
                    val prev = rawTokens.lastOrNull()
                    if (prev is Token.Num || prev is Token.RightParen) {
                        rawTokens.add(Token.Op('*'))
                    }
                    rawTokens.add(Token.LeftParen)
                    i++
                }
                c == ')' -> {
                    rawTokens.add(Token.RightParen)
                    i++
                }
                c in charArrayOf('+', '-', '*', '/') -> {
                    val prev = rawTokens.lastOrNull()
                    val isUnary = prev == null || prev is Token.Op || prev is Token.LeftParen
                    if (isUnary) {
                        if (c == '+') {
                            i++
                            continue
                        } else if (c == '-') {
                            val nextChar = expr.getOrNull(i + 1)
                            if (nextChar != null && (nextChar.isDigit() || nextChar == '.')) {
                                i++
                                val start = i
                                var dotCount = 0
                                while (i < expr.length && (expr[i].isDigit() || expr[i] == '.')) {
                                    if (expr[i] == '.') dotCount++
                                    i++
                                }
                                if (dotCount > 1) throw IllegalArgumentException("Número inválido")
                                val numStr = expr.substring(start, i)
                                val bd = (if (numStr == ".") BigDecimal.ZERO else BigDecimal(numStr)).negate()
                                var isPct = false
                                while (i < expr.length && expr[i] == '%') {
                                    isPct = true
                                    i++
                                }
                                val finalBd = if (isPct) {
                                    bd.divide(BigDecimal(100), 10, RoundingMode.HALF_UP)
                                } else {
                                    bd
                                }
                                rawTokens.add(Token.Num(finalBd, isPercent = isPct))
                                continue
                            } else {
                                rawTokens.add(Token.Num(BigDecimal.ZERO))
                                rawTokens.add(Token.Op('-'))
                                i++
                                continue
                            }
                        } else {
                            i++
                            continue
                        }
                    }
                    rawTokens.add(Token.Op(c))
                    i++
                }
                c == '%' -> {
                    val last = rawTokens.lastOrNull()
                    if (last is Token.Num) {
                        rawTokens[rawTokens.lastIndex] = Token.Num(
                            last.value.divide(BigDecimal(100), 10, RoundingMode.HALF_UP),
                            isPercent = true
                        )
                    }
                    i++
                }
                else -> i++
            }
        }

        val openCount = rawTokens.count { it is Token.LeftParen }
        val closeCount = rawTokens.count { it is Token.RightParen }
        repeat((openCount - closeCount).coerceAtLeast(0)) {
            rawTokens.add(Token.RightParen)
        }
        return rawTokens
    }

    private fun precedence(op: Char): Int = when (op) {
        '+', '-' -> 1
        '*', '/' -> 2
        else -> 0
    }

    private fun toRpn(tokens: List<Token>): List<Token> {
        val output = mutableListOf<Token>()
        val stack = ArrayDeque<Token>()
        for (token in tokens) {
            when (token) {
                is Token.Num -> output.add(token)
                is Token.Op -> {
                    while (stack.isNotEmpty()) {
                        val top = stack.last()
                        if (top is Token.Op && precedence(top.symbol) >= precedence(token.symbol)) {
                            output.add(stack.removeLast())
                        } else {
                            break
                        }
                    }
                    stack.addLast(token)
                }
                is Token.LeftParen -> stack.addLast(token)
                is Token.RightParen -> {
                    while (stack.isNotEmpty() && stack.last() !is Token.LeftParen) {
                        output.add(stack.removeLast())
                    }
                    if (stack.isNotEmpty() && stack.last() is Token.LeftParen) {
                        stack.removeLast()
                    }
                }
            }
        }
        while (stack.isNotEmpty()) {
            val top = stack.removeLast()
            if (top !is Token.LeftParen && top !is Token.RightParen) {
                output.add(top)
            }
        }
        return output
    }

    private fun evalRpn(rpn: List<Token>): BigDecimal {
        val stack = ArrayDeque<Token.Num>()
        for (token in rpn) {
            when (token) {
                is Token.Num -> stack.addLast(token)
                is Token.Op -> {
                    if (stack.size < 2) {
                        if (stack.size == 1 && token.symbol == '-') {
                            val single = stack.removeLast()
                            stack.addLast(Token.Num(single.value.negate()))
                            continue
                        }
                        throw IllegalArgumentException("Operandos insuficientes")
                    }
                    val right = stack.removeLast()
                    val left = stack.removeLast()
                    val computed = when (token.symbol) {
                        '+' -> {
                            if (right.isPercent) {
                                left.value.add(left.value.multiply(right.value))
                            } else {
                                left.value.add(right.value)
                            }
                        }
                        '-' -> {
                            if (right.isPercent) {
                                left.value.subtract(left.value.multiply(right.value))
                            } else {
                                left.value.subtract(right.value)
                            }
                        }
                        '*' -> left.value.multiply(right.value)
                        '/' -> {
                            if (right.value.compareTo(BigDecimal.ZERO) == 0) {
                                throw ArithmeticException("Division by zero")
                            }
                            left.value.divide(right.value, 10, RoundingMode.HALF_UP)
                        }
                        else -> throw IllegalArgumentException("Operador desconocido")
                    }
                    stack.addLast(Token.Num(computed.setScale(8, RoundingMode.HALF_UP).stripTrailingZeros()))
                }
                else -> Unit
            }
        }
        return stack.lastOrNull()?.value ?: BigDecimal.ZERO
    }
}
