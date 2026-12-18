package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.example.data.model.AttendanceDayState
import com.example.data.model.ContributionStatus
import com.example.data.model.PaymentContribution
import com.example.data.model.PaymentPlan
import com.example.data.model.PaymentStatus
import com.example.data.model.PayrollRecord
import com.example.ui.theme.isDarkThemeActive
import com.example.ui.viewmodel.EmployeePayrollPlanRow
import com.example.ui.viewmodel.LedgerViewModel.Companion.formatAmount
import com.example.ui.viewmodel.PaymentPlanUiModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Compact referenced payroll table displayed inside a Payroll PaymentPlanDetailScreen.
 * Lists every pending employee with their exact pending balance and an inline action button
 * to pay/liquidate or register a partial contribution directly for that employee.
 */
@Composable
fun PayrollPlanReferencedTableCard(
    planUi: PaymentPlanUiModel,
    payrollWeekPair: Pair<Long, Long>,
    employeeRows: List<EmployeePayrollPlanRow>,
    isPlanMarkedAsPaid: Boolean,
    onSelectEmployeeAction: (EmployeePayrollPlanRow) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isDarkThemeActive
    val greenColor = if (isDark) Color(0xFF34D399) else Color(0xFF10B981)
    val greenBg = if (isDark) Color(0xFF1C352C) else Color(0xFFDCFCE7)
    val amberColor = if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706)
    val amberBg = if (isDark) Color(0xFF3B2A14) else Color(0xFFFEF3C7)

    val (payYear, payWeek) = payrollWeekPair
    val weekTitle = remember(payYear, payWeek) {
        PaymentPlan.formatPayrollWeekTitle(payYear, payWeek)
    }

    val pendingRows = remember(employeeRows) {
        employeeRows
            .filter { it.officialReceipt == null && it.pendingNetPay > 0.009 }
            .sortedWith(
                compareByDescending<EmployeePayrollPlanRow> { it.pendingNetPay }
                    .thenBy { it.employee.name.lowercase() }
            )
    }
    val liquidatedRows = remember(employeeRows) {
        employeeRows
            .filter { it.officialReceipt != null || it.pendingNetPay <= 0.009 }
            .sortedBy { it.employee.name.lowercase() }
    }
    val totalPendingEmployees = remember(pendingRows) {
        pendingRows.sumOf { it.pendingNetPay }
    }
    var showLiquidatedSection by rememberSaveable(planUi.plan.id) { mutableStateOf(false) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("payroll_referenced_table_card_${planUi.plan.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (pendingRows.isNotEmpty()) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
            } else {
                greenColor.copy(alpha = 0.35f)
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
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
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Icon(
                            imageVector = Icons.Default.Groups,
                            contentDescription = "Nómina referenciada",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Nómina • $weekTitle",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (pendingRows.isEmpty()) {
                                "Sin saldos pendientes (${employeeRows.size} empleados)"
                            } else {
                                "${pendingRows.size} pendiente${if (pendingRows.size == 1) "" else "s"} de ${employeeRows.size} empleado${if (employeeRows.size == 1) "" else "s"}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (pendingRows.isNotEmpty()) amberBg else greenBg
                ) {
                    Text(
                        text = if (pendingRows.isNotEmpty()) {
                            "$${formatAmount(totalPendingEmployees)}"
                        } else {
                            "Al día ✓"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (pendingRows.isNotEmpty()) amberColor else greenColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            if (pendingRows.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Compact table header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "EMPLEADO",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "PENDIENTE",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!isPlanMarkedAsPaid) {
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "ACCIÓN",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.width(84.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

                        pendingRows.forEachIndexed { index, row ->
                            val emp = row.employee
                            val detailSubtitle = remember(row) {
                                buildString {
                                    when {
                                        row.alreadyPaidTotal > 0.009 && row.enCajaTotal > 0.009 -> {
                                            append("Pagado $${formatAmount(row.alreadyPaidTotal)} • En caja $${formatAmount(row.enCajaTotal)}")
                                        }
                                        row.alreadyPaidTotal > 0.009 -> {
                                            append("De $${formatAmount(row.totalEarned)} • Pagado $${formatAmount(row.alreadyPaidTotal)}")
                                        }
                                        row.enCajaTotal > 0.009 -> {
                                            val rest = (row.pendingNetPay - row.enCajaTotal).coerceAtLeast(0.0)
                                            append("En caja $${formatAmount(row.enCajaTotal)} • Resta $${formatAmount(rest)}")
                                        }
                                        else -> {
                                            append("${row.daysWorked.toInt()} días • Base $${formatAmount(row.totalEarned)}")
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("payroll_table_row_${emp.id}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = emp.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = detailSubtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Text(
                                    text = "$${formatAmount(row.pendingNetPay)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                )

                                if (!isPlanMarkedAsPaid) {
                                    Spacer(modifier = Modifier.width(10.dp))
                                    FilledTonalButton(
                                        onClick = { onSelectEmployeeAction(row) },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 84.dp, minHeight = 48.dp)
                                            .testTag("payroll_table_pay_btn_${emp.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Payments,
                                            contentDescription = "Pagar o abonar a ${emp.name}",
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Pagar",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            if (index < pendingRows.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                )
                            }
                        }
                    }
                }
            } else if (employeeRows.isEmpty()) {
                Text(
                    text = "No hay empleados activos registrados en la sección de Nómina.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (liquidatedRows.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = greenBg.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, greenColor.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showLiquidatedSection = !showLiquidatedSection }
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("payroll_table_liquidated_toggle_${planUi.plan.id}")
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = greenColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Ya liquidados (${liquidatedRows.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = greenColor
                                )
                            }
                            Icon(
                                imageVector = if (showLiquidatedSection) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (showLiquidatedSection) "Ocultar liquidados" else "Ver liquidados",
                                tint = greenColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        AnimatedVisibility(
                            visible = showLiquidatedSection,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                HorizontalDivider(color = greenColor.copy(alpha = 0.22f))
                                liquidatedRows.forEach { row ->
                                    val paidAmount = row.officialReceipt?.netPay?.takeIf { it > 0.0 }
                                        ?: row.totalEarned
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = row.employee.name,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "$${formatAmount(paidAmount)} ✓",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = greenColor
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

/**
 * Dialog opened when tapping the inline "Pagar" button next to an employee in the referenced
 * payroll table inside PaymentPlanDetailScreen. Lets the user either liquidate the employee's
 * full pending balance (creating PayrollRecord + Contribution + Expense) or register a partial
 * payment / cash reserve (Pagado or En caja) linked directly to that employee.
 */
@Composable
fun PayrollPlanEmployeeActionDialog(
    planUi: PaymentPlanUiModel,
    row: EmployeePayrollPlanRow,
    onDismiss: () -> Unit,
    onLiquidateEmployee: (PayrollRecord) -> Unit,
    onRecordEmployeeAbono: (amount: Double, status: ContributionStatus, note: String) -> Unit
) {
    val emp = row.employee
    val remainingToReserve = (row.pendingNetPay - row.enCajaTotal).coerceAtLeast(0.0)
    val initialEditableAmount = remember(row) {
        val defaultVal = if (remainingToReserve > 0.009) remainingToReserve else row.pendingNetPay
        if (defaultVal % 1.0 == 0.0) {
            defaultVal.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", defaultVal)
        }
    }

    var isFullLiquidationMode by rememberSaveable(emp.id, row.year, row.weekOfYear) { mutableStateOf(true) }
    var amountText by rememberSaveable(emp.id, row.year, row.weekOfYear) { mutableStateOf(initialEditableAmount) }
    var noteText by rememberSaveable(emp.id, row.year, row.weekOfYear) { mutableStateOf("") }
    var selectedStatusName by rememberSaveable(emp.id, row.year, row.weekOfYear) {
        mutableStateOf(ContributionStatus.PAGADO.name)
    }
    val selectedStatus = runCatching { ContributionStatus.valueOf(selectedStatusName) }
        .getOrDefault(ContributionStatus.PAGADO)

    val parsedAmount = amountText.replace(",", ".").trim().toDoubleOrNull() ?: 0.0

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
                        text = emp.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Pendiente: $${formatAmount(row.pendingNetPay)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (row.alreadyPaidTotal > 0.009 || row.enCajaTotal > 0.009) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Base semanal: $${formatAmount(row.totalEarned)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (row.alreadyPaidTotal > 0.009) {
                                Text(
                                    text = "Ya pagado / adelantos: $${formatAmount(row.alreadyPaidTotal)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (row.enCajaTotal > 0.009) {
                                Text(
                                    text = "Ya apartado en caja: $${formatAmount(row.enCajaTotal)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                // Mode toggle: Full Liquidation vs Partial Payment / Reserve
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isFullLiquidationMode) {
                        Button(
                            onClick = { isFullLiquidationMode = true },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("payroll_emp_mode_liquidate_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ReceiptLong,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Liquidar",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = { isFullLiquidationMode = true },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("payroll_emp_mode_liquidate_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ReceiptLong,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Liquidar",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }

                    if (!isFullLiquidationMode) {
                        Button(
                            onClick = { isFullLiquidationMode = false },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("payroll_emp_mode_abono_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Savings,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Abonar",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = { isFullLiquidationMode = false },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("payroll_emp_mode_abono_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Savings,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Abonar",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }

                if (isFullLiquidationMode) {
                    Text(
                        text = "Se liquidará el saldo pendiente de $${formatAmount(row.pendingNetPay)} a ${emp.name}, generando su recibo oficial de nómina y el registro de gasto correspondiente.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Monto a abonar ($)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("payroll_emp_abono_amount_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val isPagado = selectedStatus == ContributionStatus.PAGADO
                        Surface(
                            onClick = { selectedStatusName = ContributionStatus.PAGADO.name },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isPagado) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isPagado) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("payroll_emp_status_pagado_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = if (isPagado) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Pagado",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isPagado) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Surface(
                            onClick = { selectedStatusName = ContributionStatus.EN_CAJA.name },
                            shape = RoundedCornerShape(10.dp),
                            color = if (!isPagado) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (!isPagado) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("payroll_emp_status_encaja_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Savings,
                                    contentDescription = null,
                                    tint = if (!isPagado) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "En caja",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (!isPagado) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = { Text("Nota (opcional)") },
                        placeholder = { Text("Ej. Abono parcial ${emp.name}") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("payroll_emp_abono_note_input")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isFullLiquidationMode) {
                        val nowMs = System.currentTimeMillis()
                        val (periodStartMillis, periodEndMillis) = PaymentPlan.computeWeekMondayToSaturdayNoonMillis(
                            row.year,
                            row.weekOfYear
                        )
                        val dayKeys = listOf("LUN", "MAR", "MIE", "JUE", "VIE", "SAB")
                        val shortDateFmt = SimpleDateFormat("d MMM", Locale("es", "MX"))
                        val attSummary = dayKeys.joinToString(", ") { day ->
                            val label = when (row.weekAttendance[day].orEmpty()) {
                                AttendanceDayState.PRESENT.name -> "Asistió"
                                AttendanceDayState.ABSENT.name -> "Falta"
                                else -> "Sin asignar"
                            }
                            "$day: $label"
                        }
                        val priorSummary = buildList {
                            row.weekAdvances.forEach { adv ->
                                val dStr = shortDateFmt.format(Date(adv.dateMillis.takeIf { it > 0L } ?: nowMs))
                                add("$dStr (-$${formatAmount(adv.amount)}: ${adv.reason.ifBlank { "Adelanto" }})")
                            }
                            row.priorPaidAbons.forEach { abono ->
                                val dStr = shortDateFmt.format(Date(abono.dateMillis.takeIf { it > 0L } ?: nowMs))
                                val cleanNote = PaymentContribution.cleanStatusMarkers(abono.note).ifBlank { "Abono previo" }
                                add("$dStr (-$${formatAmount(abono.amount)}: $cleanNote)")
                            }
                        }
                        val advSuffix = if (priorSummary.isNotEmpty()) {
                            " | Adelantos: " + priorSummary.joinToString("; ")
                        } else {
                            ""
                        }
                        val totalDeductions = emp.deductions + row.alreadyPaidTotal
                        val record = PayrollRecord(
                            id = UUID.randomUUID().toString(),
                            userId = planUi.plan.userId,
                            employeeId = emp.id,
                            employeeName = emp.name,
                            employeeRole = emp.role.ifBlank { "Operativo" },
                            employeePhone = emp.phone,
                            periodLabel = planUi.plan.displayLabel,
                            year = row.year,
                            weekOfYear = row.weekOfYear,
                            daysWorked = row.daysWorked,
                            basePay = row.baseEarned,
                            bonusAmount = emp.bonuses,
                            deductionAmount = totalDeductions,
                            netAmount = row.pendingNetPay,
                            status = PaymentStatus.PAID.name,
                            notes = "Asistencia: $attSummary$advSuffix".take(490),
                            paidAtMillis = nowMs,
                            periodStartMillis = periodStartMillis,
                            periodEndMillis = periodEndMillis,
                            bonuses = emp.bonuses,
                            deductions = totalDeductions,
                            netPay = row.pendingNetPay,
                            paymentStatus = PaymentStatus.PAID.name
                        ).normalized()
                        onLiquidateEmployee(record)
                    } else if (parsedAmount > 0.0) {
                        val effectiveNote = noteText.trim().ifBlank {
                            if (selectedStatus == ContributionStatus.EN_CAJA) {
                                "Apartado nómina: ${emp.name}"
                            } else {
                                "Pago nómina: ${emp.name}"
                            }
                        }
                        onRecordEmployeeAbono(parsedAmount, selectedStatus, effectiveNote)
                    }
                },
                enabled = isFullLiquidationMode || parsedAmount > 0.0,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("payroll_emp_action_confirm_btn")
            ) {
                Text(
                    text = if (isFullLiquidationMode) {
                        "Liquidar $${formatAmount(row.pendingNetPay)}"
                    } else {
                        "Guardar abono"
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("payroll_emp_action_cancel_btn")
            ) {
                Text("Cancelar")
            }
        }
    )
}
