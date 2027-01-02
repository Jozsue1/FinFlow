package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.BookmarkRemove
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.FinancialAccount
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.viewmodel.LedgerViewModel.Companion.formatAmount
import java.util.Locale

private fun formatEditableInputAmount(amount: Double): String {
    if (amount <= 0.009) return ""
    val rounded = kotlin.math.round(amount * 100.0) / 100.0
    return if (rounded % 1.0 == 0.0) {
        rounded.toLong().toString()
    } else {
        String.format(Locale.US, "%.2f", rounded)
    }
}

/**
 * Dialog for transferring reserved (EN_CAJA) funds of a specific Payment Plan from one account to another
 * (e.g., moving $5,000 from Efectivo to BBVA inside Aveo 2025 [ 15 / 61 ]).
 * Shows live before/after balances and guarantees 100% synchronization with "¿Dónde está el dinero?".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransferPlanFundsDialog(
    planLabel: String,
    locationBreakdown: List<PaymentAccountLocationBreakdownItem>,
    availableAccounts: List<FinancialAccount>,
    initialFromAccountId: String? = null,
    onDismiss: () -> Unit,
    onConfirmTransfer: (fromAccountId: String, toAccount: FinancialAccount, amount: Double, note: String) -> Unit
) {
    if (locationBreakdown.isEmpty()) {
        onDismiss()
        return
    }

    val initialOrigin = remember(locationBreakdown, initialFromAccountId) {
        locationBreakdown.find { it.accountId == initialFromAccountId } ?: locationBreakdown.first()
    }

    var selectedFromAccountId by rememberSaveable(planLabel, initialOrigin.accountId) {
        mutableStateOf(initialOrigin.accountId)
    }
    val selectedFromItem = remember(locationBreakdown, selectedFromAccountId) {
        locationBreakdown.find { it.accountId == selectedFromAccountId } ?: locationBreakdown.first()
    }

    val destinationCandidates = remember(availableAccounts, selectedFromItem.accountId) {
        availableAccounts.filter { it.id != selectedFromItem.accountId }
    }
    var selectedToAccountId by rememberSaveable(planLabel, selectedFromItem.accountId) {
        mutableStateOf(destinationCandidates.firstOrNull()?.id.orEmpty())
    }
    val selectedToAccount = remember(destinationCandidates, selectedToAccountId) {
        destinationCandidates.find { it.id == selectedToAccountId } ?: destinationCandidates.firstOrNull()
    }

    var amountText by rememberSaveable(planLabel, selectedFromItem.accountId) {
        mutableStateOf(formatEditableInputAmount(selectedFromItem.amount))
    }
    var noteText by rememberSaveable(planLabel) { mutableStateOf("") }

    val availableInOrigin = selectedFromItem.amount
    val parsedAmount = amountText.replace(",", ".").trim().toDoubleOrNull() ?: 0.0
    val exceedsOrigin = parsedAmount > availableInOrigin + 0.009
    val canConfirm = parsedAmount > 0.009 &&
        !exceedsOrigin &&
        selectedToAccount != null &&
        selectedToAccount.id != selectedFromItem.accountId

    val destCurrentInPlan = remember(locationBreakdown, selectedToAccount?.id) {
        locationBreakdown.find { it.accountId == selectedToAccount?.id }?.amount ?: 0.0
    }
    val previewOriginAfter = (availableInOrigin - parsedAmount).coerceAtLeast(0.0)
    val previewDestAfter = destCurrentInPlan + parsedAmount.coerceAtMost(availableInOrigin).coerceAtLeast(0.0)

    SafeFormAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.SwapHoriz,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "Transferir fondos",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = planLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Origin account (accounts currently holding EN_CAJA money in this plan)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Cuenta origen (en este plan)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        locationBreakdown.forEach { item ->
                            val isSelected = item.accountId == selectedFromItem.accountId
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedFromAccountId = item.accountId
                                    amountText = formatEditableInputAmount(item.amount)
                                    if (selectedToAccountId == item.accountId) {
                                        selectedToAccountId = availableAccounts
                                            .firstOrNull { it.id != item.accountId }?.id.orEmpty()
                                    }
                                },
                                label = {
                                    Text(
                                        text = "${item.accountName} ($${formatAmount(item.amount)})",
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                modifier = Modifier.testTag("transfer_origin_chip_${item.accountId}")
                            )
                        }
                    }
                }

                // 2. Destination account
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Cuenta destino",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (destinationCandidates.isEmpty()) {
                        Text(
                            text = "Agrega otra cuenta en ¿Dónde está el dinero? para poder transferir fondos.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            destinationCandidates.forEach { acc ->
                                val isSelected = acc.id == selectedToAccount?.id
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { selectedToAccountId = acc.id },
                                    label = {
                                        Text(
                                            text = acc.name,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    modifier = Modifier.testTag("transfer_dest_chip_${acc.id}")
                                )
                            }
                        }
                    }
                }

                // 3. Amount + quick presets
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Monto a transferir ($)") },
                        supportingText = {
                            if (exceedsOrigin) {
                                Text(
                                    text = "Supera el disponible en ${selectedFromItem.accountName} ($${formatAmount(availableInOrigin)})",
                                    color = MaterialTheme.colorScheme.error
                                )
                            } else {
                                Text("Disponible en ${selectedFromItem.accountName}: $${formatAmount(availableInOrigin)}")
                            }
                        },
                        isError = exceedsOrigin,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("transfer_plan_amount_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val halfAmt = kotlin.math.round((availableInOrigin / 2.0) * 100.0) / 100.0
                        val quarterAmt = kotlin.math.round((availableInOrigin / 4.0) * 100.0) / 100.0
                        if (quarterAmt >= 1.0) {
                            FilterChip(
                                selected = kotlin.math.abs(parsedAmount - quarterAmt) <= 0.01,
                                onClick = { amountText = formatEditableInputAmount(quarterAmt) },
                                label = { Text("25%", fontWeight = FontWeight.SemiBold) }
                            )
                        }
                        if (halfAmt >= 1.0) {
                            FilterChip(
                                selected = kotlin.math.abs(parsedAmount - halfAmt) <= 0.01,
                                onClick = { amountText = formatEditableInputAmount(halfAmt) },
                                label = { Text("50%", fontWeight = FontWeight.SemiBold) }
                            )
                        }
                        FilterChip(
                            selected = kotlin.math.abs(parsedAmount - availableInOrigin) <= 0.01,
                            onClick = { amountText = formatEditableInputAmount(availableInOrigin) },
                            label = { Text("Todo ($${formatAmount(availableInOrigin)})", fontWeight = FontWeight.Bold) },
                            modifier = Modifier.testTag("transfer_plan_full_chip")
                        )
                    }
                }

                // 4. Live Synchronization Preview
                if (selectedToAccount != null && parsedAmount > 0.009 && !exceedsOrigin) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Sync,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Así quedarán tus saldos en este plan",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = selectedFromItem.accountName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "$${formatAmount(availableInOrigin)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFamily,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "$${formatAmount(previewOriginAfter)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = selectedToAccount.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "$${formatAmount(destCurrentInPlan)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFamily,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "$${formatAmount(previewDestAfter)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                            Text(
                                text = "Se actualiza automáticamente en ¿Dónde está el dinero? sin alterar tu total aportado.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Nota (opcional)") },
                    placeholder = { Text("Ej. Depósito a ${selectedToAccount?.name ?: "banco"}") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transfer_plan_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val dest = selectedToAccount ?: return@Button
                    if (canConfirm) {
                        onConfirmTransfer(selectedFromItem.accountId, dest, parsedAmount, noteText.trim())
                    }
                },
                enabled = canConfirm,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("confirm_transfer_plan_funds_btn")
            ) {
                Text(
                    text = if (canConfirm) "Transferir $${formatAmount(parsedAmount)}" else "Transferir",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("cancel_transfer_plan_funds_btn")
            ) {
                Text("Cancelar")
            }
        }
    )
}

/**
 * Dialog for marking all or part of a Payment Plan's reserved (EN_CAJA) funds as delivered/paid.
 * Lets the user pick a specific account (e.g., deliver $5,000 from BBVA while keeping $3,000 in Efectivo)
 * or deliver everything at once, deducting immediately from "¿Dónde está el dinero?".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DeliverPlanFundsDialog(
    planLabel: String,
    locationBreakdown: List<PaymentAccountLocationBreakdownItem>,
    currentPagadoAmount: Double,
    walletFolderSlot: String = "",
    initialSourceAccountId: String? = null,
    onDismiss: () -> Unit,
    onConfirmDeliver: (sourceAccountId: String?, amount: Double, note: String) -> Unit
) {
    if (locationBreakdown.isEmpty()) {
        onDismiss()
        return
    }

    val totalEnCaja = remember(locationBreakdown) {
        kotlin.math.round(locationBreakdown.sumOf { it.amount } * 100.0) / 100.0
    }
    // "" represents "Todas las cuentas"
    val initialKey = remember(locationBreakdown, initialSourceAccountId) {
        when {
            !initialSourceAccountId.isNullOrBlank() &&
                locationBreakdown.any { it.accountId == initialSourceAccountId } -> initialSourceAccountId
            locationBreakdown.size == 1 -> locationBreakdown.first().accountId
            else -> ""
        }
    }

    var selectedSourceKey by rememberSaveable(planLabel, initialKey) { mutableStateOf(initialKey) }
    val selectedSourceItem = remember(locationBreakdown, selectedSourceKey) {
        locationBreakdown.find { it.accountId == selectedSourceKey }
    }
    val maxDeliverable = selectedSourceItem?.amount ?: totalEnCaja
    val sourceLabel = selectedSourceItem?.accountName ?: "Todas las cuentas"

    var amountText by rememberSaveable(planLabel, selectedSourceKey) {
        mutableStateOf(formatEditableInputAmount(maxDeliverable))
    }
    var noteText by rememberSaveable(planLabel) { mutableStateOf("") }

    val parsedAmount = amountText.replace(",", ".").trim().toDoubleOrNull() ?: 0.0
    val exceedsAvailable = parsedAmount > maxDeliverable + 0.009
    val canConfirm = parsedAmount > 0.009 && !exceedsAvailable

    val remainingEnCajaAfter = (totalEnCaja - parsedAmount.coerceAtMost(maxDeliverable)).coerceAtLeast(0.0)
    val willReleaseFolder = remainingEnCajaAfter <= 0.009 && walletFolderSlot.isNotBlank()

    SafeFormAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Payments,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "Entregar pago",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = planLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (locationBreakdown.size > 1) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "¿De qué cuenta entregas el dinero?",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = selectedSourceKey.isEmpty(),
                                onClick = {
                                    selectedSourceKey = ""
                                    amountText = formatEditableInputAmount(totalEnCaja)
                                },
                                label = {
                                    Text(
                                        text = "Todas ($${formatAmount(totalEnCaja)})",
                                        fontWeight = if (selectedSourceKey.isEmpty()) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                modifier = Modifier.testTag("deliver_source_all_chip")
                            )
                            locationBreakdown.forEach { item ->
                                val isSel = selectedSourceKey == item.accountId
                                FilterChip(
                                    selected = isSel,
                                    onClick = {
                                        selectedSourceKey = item.accountId
                                        amountText = formatEditableInputAmount(item.amount)
                                    },
                                    label = {
                                        Text(
                                            text = "${item.accountName} ($${formatAmount(item.amount)})",
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    modifier = Modifier.testTag("deliver_source_chip_${item.accountId}")
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Monto a entregar ($)") },
                        supportingText = {
                            if (exceedsAvailable) {
                                Text(
                                    text = "Supera el resguardo en $sourceLabel ($${formatAmount(maxDeliverable)})",
                                    color = MaterialTheme.colorScheme.error
                                )
                            } else {
                                Text("En resguardo ($sourceLabel): $${formatAmount(maxDeliverable)}")
                            }
                        },
                        isError = exceedsAvailable,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("deliver_plan_amount_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val halfAmt = kotlin.math.round((maxDeliverable / 2.0) * 100.0) / 100.0
                        if (halfAmt >= 1.0) {
                            FilterChip(
                                selected = kotlin.math.abs(parsedAmount - halfAmt) <= 0.01,
                                onClick = { amountText = formatEditableInputAmount(halfAmt) },
                                label = { Text("50%", fontWeight = FontWeight.SemiBold) }
                            )
                        }
                        FilterChip(
                            selected = kotlin.math.abs(parsedAmount - maxDeliverable) <= 0.01,
                            onClick = { amountText = formatEditableInputAmount(maxDeliverable) },
                            label = { Text("Entregar todo ($${formatAmount(maxDeliverable)})", fontWeight = FontWeight.Bold) },
                            modifier = Modifier.testTag("deliver_plan_full_chip")
                        )
                    }
                }

                if (canConfirm) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "En resguardo (En caja):",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "$${formatAmount(totalEnCaja)} → $${formatAmount(remainingEnCajaAfter)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Ya entregado / pagado:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "$${formatAmount(currentPagadoAmount)} → $${formatAmount(currentPagadoAmount + parsedAmount)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (willReleaseFolder) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.BookmarkRemove,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Se liberará la hoja $walletFolderSlot automáticamente al quedar en $0.",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                            Text(
                                text = "Se descontarán $${formatAmount(parsedAmount)} de tu saldo resguardado en ¿Dónde está el dinero?.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Nota (opcional)") },
                    placeholder = { Text("Ej. Pago parcial / transferencia realizada") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("deliver_plan_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (canConfirm) {
                        onConfirmDeliver(
                            selectedSourceKey.takeIf { it.isNotBlank() },
                            parsedAmount,
                            noteText.trim()
                        )
                    }
                },
                enabled = canConfirm,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("confirm_deliver_plan_funds_btn")
            ) {
                Text(
                    text = if (canConfirm) "Entregar $${formatAmount(parsedAmount)}" else "Entregar",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("cancel_deliver_plan_funds_btn")
            ) {
                Text("Cancelar")
            }
        }
    )
}
