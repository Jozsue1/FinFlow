package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.LocalFinFlowThemePreset
import com.example.ui.theme.isDarkThemeActive
import com.example.ui.viewmodel.LedgerViewModel.Companion.formatAmount
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

private data class MxnBillSpec(
    val denomination: Int,
    val label: String,
    val lightAccent: Color,
    val darkAccent: Color
)

private val MXN_BILLS = listOf(
    MxnBillSpec(20, "$20", Color(0xFF0284C7), Color(0xFF38BDF8)),
    MxnBillSpec(50, "$50", Color(0xFFBE185D), Color(0xFFF472B6)),
    MxnBillSpec(100, "$100", Color(0xFFDC2626), Color(0xFFF87171)),
    MxnBillSpec(200, "$200", Color(0xFF059669), Color(0xFF34D399)),
    MxnBillSpec(500, "$500", Color(0xFF1D4ED8), Color(0xFF60A5FA)),
    MxnBillSpec(1000, "$1,000", Color(0xFF7C3AED), Color(0xFFA78BFA))
)

private val MXN_COINS = listOf(1, 2, 5, 10)
private val QUICK_DISCOUNT_STEPS = listOf(1, 2, 5)

private fun formatEditableCurrency(value: Double): String {
    val rounded = round(value * 100.0) / 100.0
    return if (abs(rounded - rounded.toLong().toDouble()) < 0.005) {
        rounded.toLong().toString()
    } else {
        String.format(Locale.US, "%.2f", rounded)
    }
}

/**
 * Interactive POS cash-payment, manual rounding/discount & change-calculator dialog.
 *
 * Behavior:
 * - "Pago con" starts pre-filled with the exact purchase total (1-tap exact payment).
 * - Tapping a bill/coin while in the default exact state replaces the pre-filled amount with that denomination.
 * - Tapping additional bills/coins accumulates their values (e.g., total $130 -> tap $100 -> "Faltan $30" -> tap $50 -> $150 -> "Cambio $20").
 * - Users can apply a manual cash deduction/rounding discount (e.g., $66 -> -$1 -> $65 so a $100 bill gives $35 change)
 *   which is persisted on the sale record for daily & historical tracking.
 */
@Composable
fun PosPaymentCheckoutDialog(
    quantity: Int,
    unitPrice: Double,
    totalAmount: Double,
    isRecordingSale: Boolean,
    errorMessage: String? = null,
    onConfirmPayment: (manualDiscount: Double) -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val isDark = isDarkThemeActive
    val themePreset = LocalFinFlowThemePreset.current

    val grossTotal = totalAmount.coerceAtLeast(0.01)
    val maxDiscount = (grossTotal - 0.01).coerceAtLeast(0.0).coerceAtMost(10000.0)

    var manualDiscountText by remember(grossTotal) { mutableStateOf("") }
    var showCustomDiscountField by remember(grossTotal) { mutableStateOf(false) }

    val manualDiscount = (manualDiscountText.replace(",", ".").toDoubleOrNull() ?: 0.0)
        .coerceIn(0.0, maxDiscount)
        .let { round(it * 100.0) / 100.0 }
    val effectiveTotal = (round((grossTotal - manualDiscount) * 100.0) / 100.0).coerceAtLeast(0.01)
    val hasDiscount = manualDiscount > 0.005

    var paidAmountText by remember(grossTotal) {
        mutableStateOf(formatEditableCurrency(grossTotal))
    }
    var isDefaultExact by remember(grossTotal) { mutableStateOf(true) }
    var selectedDenominations by remember(grossTotal) { mutableStateOf<List<Int>>(emptyList()) }

    val applyDiscountAmount: (Double) -> Unit = { candidate ->
        val safe = (round(candidate.coerceIn(0.0, maxDiscount) * 100.0) / 100.0)
        manualDiscountText = if (safe <= 0.005) "" else formatEditableCurrency(safe)
        if (isDefaultExact) {
            val nextEffective = (round((grossTotal - safe) * 100.0) / 100.0).coerceAtLeast(0.01)
            paidAmountText = formatEditableCurrency(nextEffective)
        }
    }

    val parsedPaidAmount = paidAmountText
        .replace(",", ".")
        .toDoubleOrNull()
        ?.coerceAtLeast(0.0) ?: 0.0

    val rawDiff = parsedPaidAmount - effectiveTotal
    val isSufficient = rawDiff >= -0.005
    val changeAmount = if (rawDiff > 0.005) rawDiff else 0.0
    val missingAmount = if (rawDiff < -0.005) -rawDiff else 0.0
    val isExactMatch = isSufficient && changeAmount <= 0.005

    val countByDenomination = remember(selectedDenominations) {
        selectedDenominations.groupingBy { it }.eachCount()
    }

    val onTapDenomination: (Int) -> Unit = { denom ->
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (isDefaultExact) {
            isDefaultExact = false
            selectedDenominations = listOf(denom)
            paidAmountText = denom.toString()
        } else {
            val nextAmount = parsedPaidAmount + denom.toDouble()
            selectedDenominations = selectedDenominations + denom
            paidAmountText = formatEditableCurrency(nextAmount)
        }
    }

    Dialog(
        onDismissRequest = {
            if (!isRecordingSale) onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .padding(horizontal = 16.dp, vertical = 18.dp)
                .testTag("pos_payment_checkout_dialog"),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            shadowElevation = 12.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header banner with purchase summary + active discount indicator
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(themePreset.incomeHeroGradient))
                        .padding(start = 18.dp, end = 8.dp, top = 14.dp, bottom = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "COBRO EN EFECTIVO",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.9.sp,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "$${formatAmount(effectiveTotal)}",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    modifier = Modifier.testTag("pos_checkout_total_text")
                                )
                                if (hasDiscount) {
                                    Text(
                                        text = "$${formatAmount(grossTotal)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        textDecoration = TextDecoration.LineThrough,
                                        color = Color.White.copy(alpha = 0.65f),
                                        modifier = Modifier.padding(bottom = 4.dp)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFFF59E0B),
                                        modifier = Modifier.padding(bottom = 3.dp)
                                    ) {
                                        Text(
                                            text = "-$${formatAmount(manualDiscount)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFF1C1917),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "$quantity ${if (quantity == 1) "gordita" else "gorditas"} ($${formatAmount(unitPrice)} c/u)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White.copy(alpha = 0.85f),
                                        modifier = Modifier.padding(bottom = 4.dp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = { if (!isRecordingSale) onDismiss() },
                            enabled = !isRecordingSale,
                            modifier = Modifier.testTag("pos_checkout_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Cerrar ventana de pago",
                                tint = Color.White
                            )
                        }
                    }
                }

                // Scrollable middle body
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    // Dynamic Change / Remaining Hero Status Card
                    val statusBg = when {
                        !isSufficient -> if (isDark) Color(0xFF450A0A) else Color(0xFFFEF2F2)
                        changeAmount > 0.005 -> if (isDark) Color(0xFF064E3B) else Color(0xFFECFDF5)
                        else -> if (isDark) Color(0xFF0F293A) else Color(0xFFF0F9FF)
                    }
                    val statusBorder = when {
                        !isSufficient -> Color(0xFFEF4444).copy(alpha = 0.6f)
                        changeAmount > 0.005 -> Color(0xFF10B981).copy(alpha = 0.65f)
                        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    }
                    val statusAccent = when {
                        !isSufficient -> if (isDark) Color(0xFFFCA5A5) else Color(0xFFDC2626)
                        changeAmount > 0.005 -> if (isDark) Color(0xFF6EE7B7) else Color(0xFF047857)
                        else -> if (isDark) Color(0xFF7DD3FC) else Color(0xFF0369A1)
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pos_checkout_change_banner"),
                        shape = RoundedCornerShape(18.dp),
                        color = statusBg,
                        border = BorderStroke(1.3.dp, statusBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = when {
                                        !isSufficient -> "FALTA POR CUBRIR"
                                        changeAmount > 0.005 -> "CAMBIO A ENTREGAR"
                                        else -> "PAGO EXACTO"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.8.sp,
                                    color = statusAccent
                                )
                                Text(
                                    text = when {
                                        !isSufficient -> "Recibido: $${formatAmount(parsedPaidAmount)} • Selecciona otro billete"
                                        changeAmount > 0.005 -> "Pagó con $${formatAmount(parsedPaidAmount)} • Cobra $${formatAmount(effectiveTotal)}"
                                        else -> "Sin cambio pendiente"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = statusAccent.copy(alpha = 0.9f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when {
                                    !isSufficient -> "$${formatAmount(missingAmount)}"
                                    changeAmount > 0.005 -> "$${formatAmount(changeAmount)}"
                                    else -> "$0"
                                },
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontSize = 34.sp,
                                    letterSpacing = (-0.8).sp
                                ),
                                fontWeight = FontWeight.ExtraBold,
                                color = statusAccent,
                                modifier = Modifier.testTag("pos_checkout_change_amount_text")
                            )
                        }
                    }

                    // Manual Discount / Rounding Deduction Strip (e.g., $66 -> -$1 -> $65 for easy change)
                    val discountAccent = if (isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
                    val discountBg = if (hasDiscount) {
                        if (isDark) Color(0xFF451A03) else Color(0xFFFFFBEB)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = discountBg,
                        border = BorderStroke(
                            1.dp,
                            if (hasDiscount) discountAccent.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pos_checkout_discount_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalOffer,
                                        contentDescription = null,
                                        tint = if (hasDiscount) discountAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (hasDiscount) {
                                            "Descuento manual: -$${formatAmount(manualDiscount)}"
                                        } else {
                                            "Descontar / redondear cobro"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (hasDiscount) discountAccent else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (hasDiscount) {
                                    TextButton(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            showCustomDiscountField = false
                                            applyDiscountAmount(0.0)
                                        },
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("pos_checkout_clear_discount_btn")
                                    ) {
                                        Text(
                                            text = "Quitar",
                                            fontWeight = FontWeight.ExtraBold,
                                            color = discountAccent
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                QUICK_DISCOUNT_STEPS.forEach { step ->
                                    val canApply = manualDiscount + step.toDouble() <= maxDiscount
                                    Surface(
                                        onClick = {
                                            if (canApply) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                applyDiscountAmount(manualDiscount + step.toDouble())
                                            }
                                        },
                                        enabled = canApply,
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (hasDiscount) {
                                            discountAccent.copy(alpha = if (isDark) 0.22f else 0.14f)
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (canApply) discountAccent.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("pos_checkout_discount_minus_$step")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "-$$step",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (canApply) discountAccent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        showCustomDiscountField = !showCustomDiscountField
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (showCustomDiscountField) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (showCustomDiscountField) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("pos_checkout_discount_custom_toggle")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "Otro",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = if (showCustomDiscountField) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }

                            AnimatedVisibility(visible = showCustomDiscountField) {
                                OutlinedTextField(
                                    value = manualDiscountText,
                                    onValueChange = { input ->
                                        val filtered = input.filter { it.isDigit() || it == '.' }
                                        if (filtered.count { it == '.' } <= 1 && filtered.length <= 7) {
                                            val parsed = filtered.toDoubleOrNull()
                                            if (filtered.isEmpty()) {
                                                applyDiscountAmount(0.0)
                                            } else if (parsed != null && parsed <= maxDiscount) {
                                                manualDiscountText = filtered
                                                if (isDefaultExact) {
                                                    val nextEff = (round((grossTotal - parsed) * 100.0) / 100.0).coerceAtLeast(0.01)
                                                    paidAmountText = formatEditableCurrency(nextEff)
                                                }
                                            }
                                        }
                                    },
                                    label = { Text("Descuento manual ($)") },
                                    prefix = { Text("-$ ", fontWeight = FontWeight.Bold) },
                                    placeholder = { Text("0") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("pos_checkout_discount_custom_input")
                                )
                            }
                        }
                    }

                    // "Pago con" editable currency input
                    OutlinedTextField(
                        value = paidAmountText,
                        onValueChange = { input ->
                            val filtered = input.filter { it.isDigit() || it == '.' }
                            if (filtered.count { it == '.' } <= 1 && filtered.length <= 9) {
                                isDefaultExact = false
                                selectedDenominations = emptyList()
                                paidAmountText = filtered
                            }
                        },
                        label = {
                            Text(
                                text = "Pago con",
                                fontWeight = FontWeight.Bold
                            )
                        },
                        prefix = {
                            Text(
                                text = "$ ",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        },
                        textStyle = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.ExtraBold
                        ),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        trailingIcon = {
                            if (paidAmountText.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        isDefaultExact = false
                                        selectedDenominations = emptyList()
                                        paidAmountText = ""
                                    },
                                    modifier = Modifier.testTag("pos_checkout_clear_input_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Limpiar monto",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pos_checkout_paid_input")
                    )

                    // Quick reset / bill breakdown strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (selectedDenominations.isNotEmpty()) {
                            Text(
                                text = selectedDenominations.joinToString(" + ") { "$$it" },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Text(
                                text = "Selecciona billetes o monedas:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (selectedDenominations.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val last = selectedDenominations.last()
                                        selectedDenominations = selectedDenominations.dropLast(1)
                                        val nextVal = (parsedPaidAmount - last.toDouble()).coerceAtLeast(0.0)
                                        paidAmountText = if (nextVal <= 0.005) "" else formatEditableCurrency(nextVal)
                                    },
                                    modifier = Modifier.testTag("pos_checkout_undo_bill_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                        contentDescription = "Quitar último billete",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            if (!isDefaultExact || !isExactMatch) {
                                TextButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        isDefaultExact = true
                                        selectedDenominations = emptyList()
                                        paidAmountText = formatEditableCurrency(effectiveTotal)
                                    },
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("pos_checkout_exact_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.RestartAlt,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Exacto", fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    }

                    // Mexican Banknotes Grid (2 rows x 3 tactile banknote buttons)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MXN_BILLS.chunked(3).forEach { rowBills ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowBills.forEach { bill ->
                                    val accent = if (isDark) bill.darkAccent else bill.lightAccent
                                    val count = countByDenomination[bill.denomination] ?: 0
                                    val isSelected = count > 0

                                    Surface(
                                        onClick = { onTapDenomination(bill.denomination) },
                                        shape = RoundedCornerShape(15.dp),
                                        color = accent.copy(alpha = if (isSelected) (if (isDark) 0.28f else 0.18f) else (if (isDark) 0.13f else 0.08f)),
                                        border = BorderStroke(
                                            width = if (isSelected) 1.6.dp else 1.dp,
                                            color = accent.copy(alpha = if (isSelected) 0.85f else 0.38f)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 56.dp)
                                            .testTag("pos_checkout_bill_${bill.denomination}")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 8.dp, vertical = 10.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier.align(Alignment.Center),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Payments,
                                                    contentDescription = null,
                                                    tint = accent.copy(alpha = 0.85f),
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Text(
                                                    text = bill.label,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = accent,
                                                    maxLines = 1
                                                )
                                            }
                                            if (count > 0) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = accent,
                                                    modifier = Modifier.align(Alignment.TopEnd)
                                                ) {
                                                    Text(
                                                        text = "×$count",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = if (isDark) Color(0xFF0F172A) else Color.White,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Quick Coins Row ($1, $2, $5, $10)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val coinAccent = if (isDark) Color(0xFFFBBF24) else Color(0xFFB45309)
                        MXN_COINS.forEach { coin ->
                            val count = countByDenomination[coin] ?: 0
                            Surface(
                                onClick = { onTapDenomination(coin) },
                                shape = RoundedCornerShape(14.dp),
                                color = coinAccent.copy(alpha = if (count > 0) (if (isDark) 0.25f else 0.16f) else (if (isDark) 0.10f else 0.07f)),
                                border = BorderStroke(
                                    width = if (count > 0) 1.4.dp else 1.dp,
                                    color = coinAccent.copy(alpha = if (count > 0) 0.78f else 0.34f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("pos_checkout_coin_$coin")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = if (count > 0) "$$coin (×$count)" else "$$coin",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = coinAccent,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // Inline error feedback if saving fails
                    AnimatedVisibility(visible = errorMessage != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = errorMessage.orEmpty(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                // Pinned bottom action bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isRecordingSale,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 52.dp)
                            .testTag("pos_checkout_cancel_btn")
                    ) {
                        Text(
                            text = "Cancelar",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Button(
                        onClick = {
                            if (isSufficient && !isRecordingSale) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onConfirmPayment(manualDiscount)
                            }
                        },
                        enabled = isSufficient && !isRecordingSale,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF10B981),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("pos_checkout_confirm_btn")
                    ) {
                        if (isRecordingSale) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Guardando...",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold
                            )
                        } else if (!isSufficient) {
                            Text(
                                text = "Faltan $${formatAmount(missingAmount)}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Icon(
                                imageVector = if (changeAmount > 0.005) Icons.Rounded.CheckCircle else Icons.Rounded.ShoppingBag,
                                contentDescription = null,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (changeAmount > 0.005) {
                                    "COBRAR • CAMBIO $${formatAmount(changeAmount)}"
                                } else {
                                    "COBRAR $${formatAmount(effectiveTotal)}"
                                },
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
}
