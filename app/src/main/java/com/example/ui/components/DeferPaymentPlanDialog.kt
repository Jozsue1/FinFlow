package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.MoreTime
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PaymentPlan
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.viewmodel.LedgerViewModel.Companion.formatAmount
import com.example.ui.viewmodel.PaymentPlanUiModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.round

/**
 * Interactive confirmation & live-preview dialog for deferring a payment plan installment
 * by 1 (or more) weeks with optional interest applied exclusively to the postponed installment,
 * automatically shifting all subsequent unpaid installments in the series forward.
 */
@Composable
fun DeferPaymentPlanDialog(
    targetPlanUi: PaymentPlanUiModel,
    subsequentUnpaidPlans: List<PaymentPlanUiModel>,
    onConfirm: (weeksToDefer: Int, interestPercent: Double, shiftSubsequentPlans: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val plan = targetPlanUi.plan
    var weeksToDefer by remember(plan.id) { mutableIntStateOf(1) }
    var interestPercentText by remember(plan.id) { mutableStateOf("10") }
    var shiftSubsequent by remember(plan.id, subsequentUnpaidPlans.size) {
        mutableStateOf(subsequentUnpaidPlans.isNotEmpty())
    }

    val parsedInterestPct = remember(interestPercentText) {
        interestPercentText.replace(",", ".").toDoubleOrNull()?.coerceIn(0.0, 200.0) ?: 0.0
    }
    val daysShift = weeksToDefer * 7
    val dateFmt = remember { SimpleDateFormat("d MMM yyyy", Locale("es", "MX")) }
    val shortDateFmt = remember { SimpleDateFormat("d MMM", Locale("es", "MX")) }

    val oldDueMillis = remember(plan.dueDateMillis) { PaymentPlan.normalizeCalendarDateMillis(plan.dueDateMillis) }
    val newDueMillis = remember(oldDueMillis, daysShift) { PaymentPlan.shiftCalendarDays(oldDueMillis, daysShift) }

    val interestAmount = remember(plan.totalAmount, parsedInterestPct) {
        round((plan.totalAmount * (parsedInterestPct / 100.0)) * 100.0) / 100.0
    }
    val newTotalAmount = remember(plan.totalAmount, interestAmount) {
        round((plan.totalAmount + interestAmount) * 100.0) / 100.0
    }

    val accentAmber = Color(0xFFF59E0B)
    val accentBlue = Color(0xFF3B82F6)
    val accentGreen = Color(0xFF10B981)

    SafeModalDialog(
        onDismissRequest = onDismiss,
        maxWidth = 480.dp
    ) { maxAvailableHeight ->
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxAvailableHeight)
                .testTag("defer_payment_plan_dialog"),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            shadowElevation = 16.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accentAmber.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreTime,
                        contentDescription = null,
                        tint = accentAmber,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Aplazar pago",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = plan.displayLabel.ifBlank { plan.name }.replace(" & [", " ["),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Weeks stepper (default 1 week)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Aplazar por",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "+$daysShift días",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = { if (weeksToDefer > 1) weeksToDefer-- },
                            enabled = weeksToDefer > 1,
                            modifier = Modifier.testTag("defer_weeks_minus_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Remove,
                                contentDescription = "Menos semanas"
                            )
                        }
                        Text(
                            text = if (weeksToDefer == 1) "1 sem" else "$weeksToDefer sem",
                            style = MaterialTheme.typography.titleSmall,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        IconButton(
                            onClick = { if (weeksToDefer < 8) weeksToDefer++ },
                            enabled = weeksToDefer < 8,
                            modifier = Modifier.testTag("defer_weeks_plus_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Más semanas"
                            )
                        }
                    }
                }
            }

            // Interest percentage selector (default 10%, applied ONLY to this payment)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Interés solo para este pago (%)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("0", "5", "10", "15").forEach { preset ->
                        val isSelected = interestPercentText.trim() == preset
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) accentAmber else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) accentAmber else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { interestPercentText = preset }
                                .testTag("defer_interest_preset_$preset")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "$preset%",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isSelected) Color.Black else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = interestPercentText,
                    onValueChange = { raw ->
                        val cleaned = raw.filter { it.isDigit() || it == '.' }
                        if (cleaned.count { it == '.' } <= 1 && cleaned.length <= 6) {
                            interestPercentText = cleaned
                        }
                    },
                    label = { Text("Porcentaje de interés (%)") },
                    suffix = { Text("%") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("defer_interest_input")
                )
            }

            // Toggle to shift subsequent installments automatically
            if (subsequentUnpaidPlans.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = accentBlue.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, accentBlue.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth()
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
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.EventRepeat,
                                contentDescription = null,
                                tint = accentBlue,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "Recorrer pagos siguientes",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${subsequentUnpaidPlans.size} ${if (subsequentUnpaidPlans.size == 1) "pago siguiente" else "pagos siguientes"} +${weeksToDefer} sem (sin interés)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = shiftSubsequent,
                            onCheckedChange = { shiftSubsequent = it },
                            modifier = Modifier.testTag("defer_shift_subsequent_switch")
                        )
                    }
                }
            }

            // Live Before -> After Preview Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "RESUMEN DE CAMBIOS",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.7.sp),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Target installment date change
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Nueva fecha límite",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = shortDateFmt.format(Date(oldDueMillis)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = accentAmber,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = dateFmt.format(Date(newDueMillis)),
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    // Target installment amount change
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Nuevo monto (este pago)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "$${formatAmount(plan.totalAmount)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = JetBrainsMonoFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = accentAmber,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "$${formatAmount(newTotalAmount)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (interestAmount > 0.009) accentAmber else accentGreen
                            )
                        }
                    }

                    if (interestAmount > 0.009) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Interés aplicado (+${if (parsedInterestPct % 1.0 == 0.0) "${parsedInterestPct.toInt()}%" else "$parsedInterestPct%"})",
                                style = MaterialTheme.typography.labelSmall,
                                color = accentAmber
                            )
                            Text(
                                text = "+$${formatAmount(interestAmount)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = accentAmber
                            )
                        }
                    }

                    // Subsequent installments preview list
                    if (shiftSubsequent && subsequentUnpaidPlans.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        Text(
                            text = "Pagos siguientes que se recorrerán (+${weeksToDefer} sem, mismo monto):",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accentBlue
                        )
                        val previewItems = subsequentUnpaidPlans.take(4)
                        previewItems.forEach { nextUi ->
                            val nextOldDue = PaymentPlan.normalizeCalendarDateMillis(nextUi.plan.dueDateMillis)
                            val nextNewDue = PaymentPlan.shiftCalendarDays(nextOldDue, daysShift)
                            val label = nextUi.plan.displayLabel
                                .ifBlank { nextUi.plan.name }
                                .replace(" & [", " [")
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${shortDateFmt.format(Date(nextOldDue))} → ${shortDateFmt.format(Date(nextNewDue))} • $${formatAmount(nextUi.plan.totalAmount)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    fontFamily = JetBrainsMonoFamily,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                        val remainingMore = subsequentUnpaidPlans.size - previewItems.size
                        if (remainingMore > 0) {
                            Text(
                                text = "... y $remainingMore ${if (remainingMore == 1) "pago más" else "pagos más"} también recorridos +${weeksToDefer} sem",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Action Buttons (48.dp minimum height)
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
                        .testTag("defer_cancel_btn")
                ) {
                    Text("Cancelar", fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = {
                        onConfirm(
                            weeksToDefer,
                            parsedInterestPct,
                            shiftSubsequent && subsequentUnpaidPlans.isNotEmpty()
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentAmber,
                        contentColor = Color.Black
                    ),
                    modifier = Modifier
                        .weight(1.35f)
                        .height(48.dp)
                        .testTag("defer_confirm_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreTime,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Aplazar",
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
            }
        }
    }
}
