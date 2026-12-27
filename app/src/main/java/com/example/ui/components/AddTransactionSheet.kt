package com.example.ui.components

import android.content.Context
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalTaxi
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.SyncAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.InvestmentProduct
import com.example.data.model.LedgerCategory
import com.example.data.model.LedgerTransaction
import com.example.data.model.PaymentPlan
import com.example.data.model.PaymentStatus
import com.example.data.model.PointOfSale
import com.example.data.model.SundayConsignmentCalculator
import com.example.data.model.TransactionType
import com.example.data.model.VehicleRecord
import com.example.ui.theme.AmberPendingContainer
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.OnAmberPendingContainer
import com.example.ui.viewmodel.LedgerViewModel
import com.example.ui.viewmodel.RecurringExpensePattern
import org.json.JSONArray
import org.json.JSONObject

const val SALE_CATEGORY_NAME = "Venta en Punto de Venta"
const val INVESTMENT_CATEGORY_NAME = "Inversión"
const val FOOD_CATEGORY_NAME = "Alimentos"
const val TRANSPORT_CATEGORY_NAME = "Transporte"

fun formatPlainInputAmount(value: Double): String {
    return if (value % 1.0 == 0.0) {
        value.toLong().toString()
    } else {
        value.toString()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddIncomeBottomSheet(
    pointsOfSale: List<PointOfSale>,
    customCategories: List<LedgerCategory>,
    onDismiss: () -> Unit,
    onOpenAddCategory: () -> Unit,
    onEditCategory: (LedgerCategory) -> Unit,
    onOpenAddPointOfSale: () -> Unit,
    onEditPointOfSale: (PointOfSale) -> Unit,
    onSavePosIncome: (
        dateMillis: Long,
        pos: PointOfSale,
        gorditasSold: Long,
        pointExpenseAmount: Double,
        pointExpenseReason: String,
        details: String
    ) -> Unit,
    onSaveCustomIncome: (
        dateMillis: Long,
        category: String,
        reason: String,
        amount: Double,
        details: String
    ) -> Unit,
    taxiFare: Double = AppOperationalPreferences.currentTaxiFare(),
    existingDayTaxiProvider: ((Long) -> Pair<Int, Double>)? = null,
    onSavePosIncomeWithBreakdown: ((
        dateMillis: Long,
        pos: PointOfSale,
        gorditasSold: Long,
        pointExpenseAmount: Double,
        pointExpenseReason: String,
        details: String,
        deliveredPieces: Long,
        leftoverPieces: Long,
        lunchPieces: Long
    ) -> Unit)? = null
) {
    var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }

    // Category options
    val defaultIncomeCategories = remember(customCategories) {
        val defaults = listOf(SALE_CATEGORY_NAME, "Venta Directa", "Pedido para Eventos", "Banquete")
        val userNames = customCategories
            .filter { it.type == TransactionType.INCOME.name }
            .map { it.name }
        (listOf(SALE_CATEGORY_NAME) + userNames + defaults).distinct()
    }

    var selectedCategory by remember { mutableStateOf(SALE_CATEGORY_NAME) }
    var categoryDropdownExpanded by remember { mutableStateOf(false) }

    var selectedPosId by remember { mutableStateOf<String?>(null) }
    var posDropdownExpanded by remember { mutableStateOf(false) }

    val activePointsOfSale = remember(pointsOfSale) { pointsOfSale.filter { it.isActive } }
    val isSaleCategory = selectedCategory == SALE_CATEGORY_NAME || selectedCategory == "Venta"
    val selectedPos = activePointsOfSale.find { it.id == selectedPosId } ?: pointsOfSale.find { it.id == selectedPosId }

    // POS specific inputs: delivered, leftover, lunch -> sold = delivered - leftover - lunch
    var gorditasTotalText by remember { mutableStateOf("") }
    var gorditasRemainingText by remember { mutableStateOf("") }
    var gorditasLunchText by remember { mutableStateOf("0") }
    var includeColoniaTaxi by remember { mutableStateOf(false) }
    var showTaxiConfirmDialog by remember { mutableStateOf(false) }
    var posNotes by remember { mutableStateOf("") }

    // Other category specific inputs
    var customReason by remember { mutableStateOf("") }
    var customAmountText by remember { mutableStateOf("") }
    var customDetails by remember { mutableStateOf("") }

    val gorditasTotal = gorditasTotalText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
    val gorditasRemaining = gorditasRemainingText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
    val gorditasLunch = gorditasLunchText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
    val gorditasCount = (gorditasTotal - gorditasRemaining - gorditasLunch).coerceAtLeast(0L)
    val isSundayConsignment = selectedPos != null && SundayConsignmentCalculator.isSunday(dateMillis)
    val sundayBreakdown = if (isSundayConsignment) {
        SundayConsignmentCalculator.calculate(
            soldPieces = gorditasCount,
            leftoverPieces = gorditasRemaining
        )
    } else {
        null
    }
    val grossSales = sundayBreakdown?.myProfitAmount
        ?: if (selectedPos != null) gorditasCount * selectedPos.sellingPrice else 0.0
    val isColoniaSelected = selectedPos != null && LedgerTransaction.isColoniaPosName(selectedPos.name)
    val posDeduction = if (isColoniaSelected && includeColoniaTaxi) taxiFare else 0.0
    val netPosIncome = (grossSales - posDeduction).coerceAtLeast(0.0)
    val (existingDayTaxiCount, existingDayTaxiTotal) = if (isColoniaSelected && existingDayTaxiProvider != null) {
        existingDayTaxiProvider(dateMillis)
    } else {
        0 to 0.0
    }

    val (year, week) = LedgerTransaction.computeYearAndWeek(dateMillis)

    if (showDatePicker) {
        LedgerDatePickerModal(
            initialMillis = dateMillis,
            onDismiss = { showDatePicker = false },
            onDateSelected = { dateMillis = it }
        )
    }

    if (showTaxiConfirmDialog) {
        val alreadyRegistered = existingDayTaxiCount > 0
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
                        "Ya existe $existingDayTaxiCount registro de taxi ($${LedgerViewModel.formatAmount(existingDayTaxiTotal)}). ¿Registrar uno nuevo de $${LedgerViewModel.formatAmount(taxiFare)}?"
                    } else {
                        "Se incluirá $${LedgerViewModel.formatAmount(taxiFare)} en Transporte al guardar."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        includeColoniaTaxi = true
                        showTaxiConfirmDialog = false
                    },
                    modifier = Modifier.testTag("add_income_confirm_taxi_button")
                ) {
                    Text(if (alreadyRegistered) "Registrar nuevo" else "Confirmar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showTaxiConfirmDialog = false },
                    modifier = Modifier.testTag("add_income_cancel_taxi_button")
                ) {
                    Text("Cancelar")
                }
            }
        )
    }

    SafeModalDialog(
        onDismissRequest = onDismiss,
        maxWidth = 560.dp,
        horizontalMargin = 14.dp,
        verticalMargin = 14.dp
    ) { maxAvailableHeight ->
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxAvailableHeight)
                .testTag("add_income_centered_dialog"),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Nuevo Ingreso",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Registrado en Año $year • Semana $week",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Cerrar formulario")
                }
            }

            // 1. Date Field (editable upon tapping)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showDatePicker = true }
                    .testTag("income_date_selector"),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.CalendarToday,
                            contentDescription = "Fecha de la transacción",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Fecha (Toca para editar)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${formatShortDate(dateMillis)} (Año $year • Semana $week)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Text(
                        text = "Editar",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // If a Point of Sale is selected, the corresponding POS form opens, and irrelevant fields (such as categories) are hidden!
            if (selectedPos != null) {
                // POINT OF SALE FORM OPEN
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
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
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Storefront,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = selectedPos.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "$${LedgerViewModel.formatAmount(selectedPos.sellingPrice)} por gordita",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedButton(
                                    onClick = {
                                        selectedPosId = null
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.SwapHoriz,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Cambiar", style = MaterialTheme.typography.labelSmall)
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                IconButton(
                                    onClick = { onEditPointOfSale(selectedPos) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Editar punto",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        // Entregadas, Quedaron, Almuerzo
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = gorditasTotalText,
                                onValueChange = { gorditasTotalText = it.filter { ch -> ch.isDigit() } },
                                label = { Text("Entregadas") },
                                placeholder = { Text("100") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("gorditas_sold_input")
                            )
                            OutlinedTextField(
                                value = gorditasRemainingText,
                                onValueChange = { gorditasRemainingText = it.filter { ch -> ch.isDigit() } },
                                label = { Text("Quedaron") },
                                placeholder = { Text("0") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("gorditas_remaining_input")
                            )
                            OutlinedTextField(
                                value = gorditasLunchText,
                                onValueChange = { gorditasLunchText = it.filter { ch -> ch.isDigit() } },
                                label = { Text("Almuerzo") },
                                placeholder = { Text("0") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(0.85f)
                                    .testTag("gorditas_lunch_input")
                            )
                        }

                        // Quick Almuerzo chips (0, 1, 2)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Almuerzo",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(0L, 1L, 2L).forEach { qty ->
                                    FilterChip(
                                        selected = gorditasLunch == qty,
                                        onClick = { gorditasLunchText = qty.toString() },
                                        label = { Text("$qty", fontWeight = FontWeight.Bold) },
                                        modifier = Modifier.testTag("add_income_lunch_chip_$qty")
                                    )
                                }
                            }
                        }

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isSundayConsignment) {
                                        "$gorditasCount vendidas × $8 ganancia"
                                    } else {
                                        "$gorditasCount vendidas × $${LedgerViewModel.formatAmount(selectedPos.sellingPrice)}"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.testTag("gorditas_difference_text")
                                )
                                Text(
                                    text = "$${LedgerViewModel.formatAmount(grossSales)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        if (isSundayConsignment) {
                            PosSundayConsignmentCard(
                                soldPieces = gorditasCount,
                                leftoverPieces = gorditasRemaining
                            )
                        }
                    }
                }

                // One-Tap Colonia Taxi Action (only when selected POS is Colonia)
                if (isColoniaSelected) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (includeColoniaTaxi) {
                                    includeColoniaTaxi = false
                                } else {
                                    showTaxiConfirmDialog = true
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.2.dp,
                                if (includeColoniaTaxi) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (includeColoniaTaxi) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("add_income_colonia_taxi_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocalTaxi,
                                contentDescription = "Taxi",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (includeColoniaTaxi) {
                                    "Taxi incluido (-$${LedgerViewModel.formatAmount(taxiFare)})"
                                } else {
                                    "Taxi $${LedgerViewModel.formatAmount(taxiFare)}"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Final Net Amount Banner
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (isSundayConsignment) "Mi ganancia (Ingreso)" else "Total real",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                            )
                            if (posDeduction > 0.0) {
                                Text(
                                    text = "$${LedgerViewModel.formatAmount(grossSales)} - $${LedgerViewModel.formatAmount(posDeduction)} Taxi",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f)
                                )
                            } else if (sundayBreakdown != null && gorditasCount > 0L) {
                                Text(
                                    text = "Proveedor: $${LedgerViewModel.formatAmount(sundayBreakdown.supplierPayableAmount)} ($14/pz)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f)
                                )
                            }
                        }
                        Text(
                            text = "$${LedgerViewModel.formatAmount(netPosIncome)}",
                            style = MaterialTheme.typography.headlineMedium,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("pos_final_net_amount_text")
                        )
                    }
                }

                OutlinedTextField(
                    value = posNotes,
                    onValueChange = { posNotes = it },
                    label = { Text("Notas") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        val taxiReason = if (posDeduction > 0.0) "Taxi" else ""
                        if (onSavePosIncomeWithBreakdown != null) {
                            onSavePosIncomeWithBreakdown(
                                dateMillis,
                                selectedPos,
                                gorditasCount,
                                posDeduction,
                                taxiReason,
                                posNotes.trim(),
                                gorditasTotal,
                                gorditasRemaining,
                                gorditasLunch
                            )
                        } else {
                            val formatted = LedgerTransaction.formatPosDetailsTag(
                                deliveredPieces = gorditasTotal,
                                leftoverPieces = gorditasRemaining,
                                lunchPieces = gorditasLunch,
                                soldPieces = gorditasCount,
                                extraNotes = posNotes.trim(),
                                deductedExpenseAmount = posDeduction,
                                deductedExpenseReason = taxiReason,
                                sundaySupplierAmount = sundayBreakdown?.supplierPayableAmount ?: 0.0
                            )
                            onSavePosIncome(
                                dateMillis,
                                selectedPos,
                                gorditasCount,
                                posDeduction,
                                taxiReason,
                                formatted
                            )
                        }
                        onDismiss()
                    },
                    enabled = gorditasCount > 0L,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_pos_income_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = "Guardar ($${LedgerViewModel.formatAmount(netPosIncome)})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                // Category Selector (centered popup)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Categoría",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = selectedCategory,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Seleccionar Categoría") },
                            trailingIcon = {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = "Desplegar categorías")
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        // Full-element clickable overlay so tapping anywhere opens centered popup
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { categoryDropdownExpanded = true }
                                .testTag("income_category_dropdown_trigger")
                        )
                    }
                }

                if (categoryDropdownExpanded) {
                    CenteredSelectionPopupDialog(
                        title = "Categoría de Ingreso",
                        subtitle = "Selecciona el tipo de ingreso",
                        headerIcon = Icons.Default.Category,
                        options = defaultIncomeCategories.map { catName ->
                            val customCat = customCategories.find { it.name == catName && it.type == TransactionType.INCOME.name }
                            PopupSelectorOption(
                                value = catName,
                                label = catName,
                                icon = if (catName == SALE_CATEGORY_NAME) Icons.Default.Storefront else Icons.Default.ReceiptLong,
                                isSelected = catName == selectedCategory,
                                onEdit = customCat?.let { cat ->
                                    {
                                        categoryDropdownExpanded = false
                                        onEditCategory(cat)
                                    }
                                }
                            )
                        },
                        onSelectOption = { catName ->
                            selectedCategory = catName
                            categoryDropdownExpanded = false
                        },
                        footerAction = PopupSelectorFooterAction(
                            label = "Crear nueva categoría",
                            icon = Icons.Default.Add,
                            testTag = "dropdown_create_income_category",
                            onClick = {
                                categoryDropdownExpanded = false
                                onOpenAddCategory()
                            }
                        ),
                        onDismiss = { categoryDropdownExpanded = false }
                    )
                }

                // If "sale" category is chosen, display Point of Sale selection:
                if (isSaleCategory) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Punto de Venta",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = selectedPos?.let { "${it.name} ($${LedgerViewModel.formatAmount(it.sellingPrice)})" } ?: "Seleccionar Punto de Venta...",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Punto de Venta") },
                                trailingIcon = {
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = "Desplegar puntos de venta")
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            // Full-element clickable overlay so tapping anywhere opens centered popup
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { posDropdownExpanded = true }
                                    .testTag("income_pos_dropdown_trigger")
                            )
                        }
                    }

                    if (posDropdownExpanded) {
                        CenteredSelectionPopupDialog(
                            title = "Punto de Venta",
                            subtitle = "Elige el punto de venta para registrar",
                            headerIcon = Icons.Default.Storefront,
                            options = activePointsOfSale.map { pos ->
                                PopupSelectorOption(
                                    value = pos.id,
                                    label = pos.name,
                                    badgeText = "$${LedgerViewModel.formatAmount(pos.sellingPrice)} / pz",
                                    icon = Icons.Default.Storefront,
                                    isSelected = pos.id == selectedPosId,
                                    onEdit = {
                                        posDropdownExpanded = false
                                        onEditPointOfSale(pos)
                                    }
                                )
                            },
                            emptyMessage = "No hay puntos de venta activos",
                            onSelectOption = { posId ->
                                selectedPosId = posId
                                posDropdownExpanded = false
                            },
                            footerAction = PopupSelectorFooterAction(
                                label = "Agregar Punto de Venta",
                                icon = Icons.Default.Add,
                                testTag = "dropdown_create_pos_button",
                                onClick = {
                                    posDropdownExpanded = false
                                    onOpenAddPointOfSale()
                                }
                            ),
                            onDismiss = { posDropdownExpanded = false }
                        )
                    }
                } else {
                    // ANY OTHER CATEGORY SELECTED (Reason, Amount, and Details displayed; Reason hidden if sale chosen)
                    val parsedAmount = customAmountText.toDoubleOrNull() ?: 0.0

                    OutlinedTextField(
                        value = customReason,
                        onValueChange = { customReason = it },
                        label = { Text("Motivo") },
                        placeholder = { Text("ej. Pedido especial para banquete") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_income_reason_input")
                    )

                    OutlinedTextField(
                        value = customAmountText,
                        onValueChange = { customAmountText = it },
                        label = { Text("Monto ($)") },
                        placeholder = { Text("ej. 1250.00") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_income_amount_input")
                    )

                    OutlinedTextField(
                        value = customDetails,
                        onValueChange = { customDetails = it },
                        label = { Text("Detalles") },
                        placeholder = { Text("Cliente, forma de pago o notas") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_income_details_input")
                    )

                    Button(
                        onClick = {
                            onSaveCustomIncome(
                                dateMillis,
                                selectedCategory,
                                customReason,
                                parsedAmount,
                                customDetails
                            )
                            onDismiss()
                        },
                        enabled = customReason.isNotBlank() && parsedAmount > 0.0,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("save_custom_income_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = "Guardar Ingreso ($${LedgerViewModel.formatAmount(parsedAmount)})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    }
                }
            }
        }
    }
}

data class OccasionalExpenseShortcut(
    val key: String,
    val label: String,
    val category: String,
    val productId: String? = null,
    val isPinned: Boolean = false,
    val lastAmount: Double? = null,
    val recentAmounts: List<Double> = emptyList(),
    val recentQuantities: List<Double> = emptyList(),
    val isStarter: Boolean = false
)

object OccasionalExpenseShortcutStore {
    private const val PREFS_NAME = "occasional_expense_shortcuts_prefs"
    private const val KEY_PINNED_JSON = "pinned_shortcuts_json"

    fun loadPinnedShortcuts(context: Context): List<OccasionalExpenseShortcut> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_PINNED_JSON, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val label = obj.optString("label").trim()
                    if (label.isBlank()) continue
                    val category = obj.optString("category").trim().ifBlank { FOOD_CATEGORY_NAME }
                    val productId = obj.optString("productId").trim().ifBlank { null }
                    add(
                        OccasionalExpenseShortcut(
                            key = "pin_${LedgerViewModel.normalizePatternText(label)}_${productId.orEmpty()}",
                            label = label,
                            category = category,
                            productId = productId,
                            isPinned = true
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun savePinnedShortcuts(context: Context, shortcuts: List<OccasionalExpenseShortcut>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val arr = JSONArray()
        shortcuts.distinctBy {
            "${LedgerViewModel.normalizePatternText(it.label)}|${it.productId.orEmpty()}"
        }.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("label", item.label.trim())
                    put("category", item.category.trim())
                    put("productId", item.productId.orEmpty())
                }
            )
        }
        prefs.edit().putString(KEY_PINNED_JSON, arr.toString()).apply()
    }
}

private fun buildOccasionalExpenseShortcuts(
    pinnedShortcuts: List<OccasionalExpenseShortcut>,
    expenseHistory: List<LedgerTransaction>,
    investmentProducts: List<InvestmentProduct>
): List<OccasionalExpenseShortcut> {
    val result = mutableListOf<OccasionalExpenseShortcut>()
    val seenNormKeys = mutableSetOf<String>()

    fun recentAmountsForConcept(label: String, productId: String?): List<Double> {
        val normLabel = LedgerViewModel.normalizePatternText(label)
        return expenseHistory
            .asSequence()
            .filter { tx ->
                tx.amount > 0.0 && (
                    (!productId.isNullOrBlank() && tx.productId == productId) ||
                        LedgerViewModel.normalizePatternText(tx.productName.ifBlank { tx.reason }) == normLabel ||
                        LedgerViewModel.normalizePatternText(tx.reason) == normLabel
                    )
            }
            .sortedByDescending { it.dateMillis }
            .map { kotlin.math.round(it.amount * 100.0) / 100.0 }
            .distinct()
            .take(3)
            .toList()
    }

    fun recentQuantitiesForProduct(product: InvestmentProduct): List<Double> {
        return expenseHistory
            .asSequence()
            .filter { tx ->
                !product.isFreeSale &&
                    tx.productQuantity > 0.0 &&
                    (tx.productId == product.id ||
                        LedgerViewModel.normalizePatternText(tx.productName) == LedgerViewModel.normalizePatternText(product.name))
            }
            .sortedByDescending { it.dateMillis }
            .map { kotlin.math.round(it.productQuantity * 100.0) / 100.0 }
            .distinct()
            .take(3)
            .toList()
    }

    // 1. User-pinned occasional shortcuts first (with live recent reference amounts)
    pinnedShortcuts.forEach { pinned ->
        val normKey = LedgerViewModel.normalizePatternText(pinned.label)
        if (normKey.isNotBlank() && seenNormKeys.add(normKey)) {
            val matchedProd = pinned.productId?.let { pid -> investmentProducts.find { it.id == pid } }
                ?: investmentProducts.find { LedgerViewModel.normalizePatternText(it.name) == normKey }
            val recents = recentAmountsForConcept(pinned.label, matchedProd?.id)
            val recentQtys = matchedProd?.let { recentQuantitiesForProduct(it) }.orEmpty()
            result.add(
                pinned.copy(
                    productId = matchedProd?.id ?: pinned.productId,
                    category = matchedProd?.category?.ifBlank { pinned.category } ?: pinned.category,
                    lastAmount = recents.firstOrNull(),
                    recentAmounts = recents,
                    recentQuantities = recentQtys
                )
            )
        }
    }

    // 2. Real frequent / recent occasional expenses extracted from user's history
    val historyGroups = expenseHistory
        .filter { it.amount > 0.0 }
        .groupBy { tx ->
            val rawLabel = tx.productName.ifBlank { tx.reason }.trim()
            LedgerViewModel.normalizePatternText(rawLabel)
        }
        .filter { it.key.isNotBlank() }
        .entries
        .sortedWith(
            compareByDescending<Map.Entry<String, List<LedgerTransaction>>> { it.value.size }
                .thenByDescending { entry -> entry.value.maxOfOrNull { it.dateMillis } ?: 0L }
        )

    historyGroups.forEach { (normKey, txs) ->
        if (result.size >= 10) return@forEach
        if (seenNormKeys.add(normKey)) {
            val latest = txs.maxByOrNull { it.dateMillis } ?: txs.first()
            val matchedProd = investmentProducts.find {
                (latest.productId.isNotBlank() && it.id == latest.productId) ||
                    LedgerViewModel.normalizePatternText(it.name) == normKey
            }
            val label = matchedProd?.name ?: latest.productName.ifBlank { latest.reason }.trim()
            val recents = txs
                .sortedByDescending { it.dateMillis }
                .map { kotlin.math.round(it.amount * 100.0) / 100.0 }
                .distinct()
                .take(3)
            val recentQtys = matchedProd?.let { recentQuantitiesForProduct(it) }.orEmpty()
            result.add(
                OccasionalExpenseShortcut(
                    key = "hist_${normKey}_${matchedProd?.id.orEmpty()}",
                    label = label,
                    category = matchedProd?.category?.ifBlank { latest.category } ?: latest.category.ifBlank { FOOD_CATEGORY_NAME },
                    productId = matchedProd?.id,
                    isPinned = false,
                    lastAmount = recents.firstOrNull(),
                    recentAmounts = recents,
                    recentQuantities = recentQtys
                )
            )
        }
    }

    // 3. Configured products that haven't been logged yet
    investmentProducts.forEach { prod ->
        if (result.size >= 10) return@forEach
        val normKey = LedgerViewModel.normalizePatternText(prod.name)
        if (normKey.isNotBlank() && seenNormKeys.add(normKey)) {
            result.add(
                OccasionalExpenseShortcut(
                    key = "prod_${prod.id}",
                    label = prod.name,
                    category = prod.category.ifBlank { INVESTMENT_CATEGORY_NAME },
                    productId = prod.id,
                    isPinned = false
                )
            )
        }
    }

    // 4. First-launch starter concepts only if user has no history, products, or pinned shortcuts yet
    if (result.isEmpty()) {
        listOf(
            OccasionalExpenseShortcut("starter_gasolina", "Gasolina", TRANSPORT_CATEGORY_NAME, isStarter = true),
            OccasionalExpenseShortcut("starter_queso", "Queso", INVESTMENT_CATEGORY_NAME, isStarter = true),
            OccasionalExpenseShortcut("starter_flete", "Flete", TRANSPORT_CATEGORY_NAME, isStarter = true),
            OccasionalExpenseShortcut("starter_empaques", "Empaques", FOOD_CATEGORY_NAME, isStarter = true)
        ).forEach { result.add(it) }
    }

    return result
}

private fun formatShortCompactDate(millis: Long): String {
    val today = PaymentPlan.startOfDayMillis(System.currentTimeMillis())
    val target = PaymentPlan.startOfDayMillis(millis)
    return when {
        target == today -> "Hoy"
        target == today - 86_400_000L -> "Ayer"
        else -> formatShortDate(millis)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddExpenseBottomSheet(
    investmentProducts: List<InvestmentProduct>,
    customCategories: List<LedgerCategory>,
    expenseHistory: List<LedgerTransaction> = emptyList(),
    vehicles: List<VehicleRecord> = emptyList(),
    initialFuelVehicle: VehicleRecord? = null,
    onDismiss: () -> Unit,
    onOpenAddCategory: () -> Unit,
    onEditCategory: (LedgerCategory) -> Unit,
    onOpenAddProduct: () -> Unit,
    onOpenAddProductForCategory: ((String) -> Unit)? = null,
    onEditProduct: (InvestmentProduct) -> Unit,
    onSaveInvestmentExpense: (
        dateMillis: Long,
        product: InvestmentProduct,
        quantity: Double,
        paymentStatus: PaymentStatus,
        details: String,
        vehicleId: String,
        vehicleName: String
    ) -> Unit,
    onSaveCustomExpense: (
        dateMillis: Long,
        category: String,
        reason: String,
        amount: Double,
        details: String,
        paymentStatus: PaymentStatus,
        vehicleId: String,
        vehicleName: String
    ) -> Unit
) {
    val context = LocalContext.current
    var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }

    val expenseCategories = remember(customCategories) {
        val coreCategories = listOf(INVESTMENT_CATEGORY_NAME, FOOD_CATEGORY_NAME, TRANSPORT_CATEGORY_NAME)
        val userCats = customCategories
            .filter { it.type == TransactionType.EXPENSE.name }
            .map { it.name.trim() }
            .filter { it.isNotBlank() }
        (coreCategories + userCats).distinctBy { it.lowercase() }
    }

    var selectedCategory by remember {
        mutableStateOf(if (initialFuelVehicle != null) TRANSPORT_CATEGORY_NAME else INVESTMENT_CATEGORY_NAME)
    }
    var categoryPopupOpen by remember { mutableStateOf(false) }

    var selectedProductId by remember { mutableStateOf<String?>(null) }
    var productPopupOpen by remember { mutableStateOf(false) }

    val categoryFilteredProducts = remember(investmentProducts, selectedCategory) {
        investmentProducts.filter { prod ->
            val prodCat = prod.category.ifBlank { INVESTMENT_CATEGORY_NAME }
            prodCat.equals(selectedCategory, ignoreCase = true) ||
                (selectedCategory.equals(INVESTMENT_CATEGORY_NAME, ignoreCase = true) && prodCat.equals("Investment", ignoreCase = true))
        }
    }

    val isInvestment = selectedCategory.equals(INVESTMENT_CATEGORY_NAME, ignoreCase = true) ||
        selectedCategory.equals("Investment", ignoreCase = true)
    val selectedProduct = categoryFilteredProducts.find { it.id == selectedProductId }
        ?: investmentProducts.find { it.id == selectedProductId }

    var quantityText by remember { mutableStateOf("") }
    var investmentDetails by remember { mutableStateOf("") }

    var customReason by remember { mutableStateOf(if (initialFuelVehicle != null) "Gasolina" else "") }
    var customAmountText by remember { mutableStateOf("") }
    var customDetails by remember { mutableStateOf("") }
    var selectedPaymentStatus by remember { mutableStateOf(PaymentStatus.PAID) }
    var selectedVehicleId by remember(vehicles, initialFuelVehicle) {
        mutableStateOf(
            when {
                initialFuelVehicle != null -> initialFuelVehicle.id
                vehicles.size == 1 -> vehicles.first().id
                else -> ""
            }
        )
    }

    val amountFocusRequester = remember { FocusRequester() }
    val quantityFocusRequester = remember { FocusRequester() }
    var requestAmountFocusTrigger by remember { mutableLongStateOf(0L) }
    var requestQtyFocusTrigger by remember { mutableLongStateOf(0L) }

    LaunchedEffect(requestAmountFocusTrigger) {
        if (requestAmountFocusTrigger > 0L) {
            runCatching { amountFocusRequester.requestFocus() }
        }
    }
    LaunchedEffect(requestQtyFocusTrigger) {
        if (requestQtyFocusTrigger > 0L) {
            runCatching { quantityFocusRequester.requestFocus() }
        }
    }

    var pinnedShortcuts by remember {
        mutableStateOf(OccasionalExpenseShortcutStore.loadPinnedShortcuts(context))
    }

    val occasionalShortcuts = remember(pinnedShortcuts, expenseHistory, investmentProducts) {
        buildOccasionalExpenseShortcuts(
            pinnedShortcuts = pinnedShortcuts,
            expenseHistory = expenseHistory,
            investmentProducts = investmentProducts
        )
    }

    fun isConceptPinned(label: String): Boolean {
        val norm = LedgerViewModel.normalizePatternText(label)
        return norm.isNotBlank() && pinnedShortcuts.any {
            LedgerViewModel.normalizePatternText(it.label) == norm
        }
    }

    fun togglePinShortcut(label: String, category: String, productId: String? = null) {
        val trimmed = label.trim()
        if (trimmed.isBlank()) return
        val norm = LedgerViewModel.normalizePatternText(trimmed)
        val next = if (isConceptPinned(trimmed)) {
            pinnedShortcuts.filterNot { LedgerViewModel.normalizePatternText(it.label) == norm }
        } else {
            listOf(
                OccasionalExpenseShortcut(
                    key = "pin_${norm}_${productId.orEmpty()}",
                    label = trimmed,
                    category = category.ifBlank { FOOD_CATEGORY_NAME },
                    productId = productId,
                    isPinned = true
                )
            ) + pinnedShortcuts
        }
        pinnedShortcuts = next
        OccasionalExpenseShortcutStore.savePinnedShortcuts(context, next)
    }

    // Recent distinct variable amounts for current typed/selected concept
    val matchingConceptRecentAmounts = remember(customReason, expenseHistory) {
        val norm = LedgerViewModel.normalizePatternText(customReason)
        if (norm.length < 2) {
            emptyList()
        } else {
            expenseHistory
                .asSequence()
                .filter { tx ->
                    tx.amount > 0.0 && (
                        LedgerViewModel.normalizePatternText(tx.reason) == norm ||
                            LedgerViewModel.normalizePatternText(tx.productName) == norm
                        )
                }
                .sortedByDescending { it.dateMillis }
                .map { kotlin.math.round(it.amount * 100.0) / 100.0 }
                .distinct()
                .take(3)
                .toList()
        }
    }

    // Live concept autocomplete pills as user types reason
    val conceptTypeaheadMatches = remember(customReason, occasionalShortcuts, selectedProduct) {
        val norm = LedgerViewModel.normalizePatternText(customReason)
        if (selectedProduct != null || norm.isEmpty()) {
            emptyList()
        } else {
            occasionalShortcuts.filter {
                val itemNorm = LedgerViewModel.normalizePatternText(it.label)
                itemNorm != norm && LedgerViewModel.matchesSearchQuery(norm, listOf(it.label))
            }.take(4)
        }
    }

    // Recent distinct quantities/amounts for currently selected product
    val selectedProductRecentValues = remember(selectedProduct, expenseHistory) {
        if (selectedProduct == null) {
            emptyList()
        } else {
            expenseHistory
                .asSequence()
                .filter { tx ->
                    tx.productId == selectedProduct.id ||
                        LedgerViewModel.normalizePatternText(tx.productName) == LedgerViewModel.normalizePatternText(selectedProduct.name)
                }
                .sortedByDescending { it.dateMillis }
                .mapNotNull { tx ->
                    if (selectedProduct.isFreeSale) {
                        tx.amount.takeIf { it > 0.0 }?.let { kotlin.math.round(it * 100.0) / 100.0 }
                    } else {
                        tx.productQuantity.takeIf { it > 0.0 }?.let { kotlin.math.round(it * 100.0) / 100.0 }
                    }
                }
                .distinct()
                .take(3)
                .toList()
        }
    }

    val parsedQty = quantityText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val calculatedInvestmentTotal = if (selectedProduct != null) {
        if (selectedProduct.isFreeSale) parsedQty else parsedQty * selectedProduct.pricePerUnit
    } else {
        0.0
    }
    val parsedCustomAmount = customAmountText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val effectiveTotal = if (selectedProduct != null) calculatedInvestmentTotal else parsedCustomAmount

    val (year, week) = LedgerTransaction.computeYearAndWeek(dateMillis)

    if (showDatePicker) {
        LedgerDatePickerModal(
            initialMillis = dateMillis,
            onDismiss = { showDatePicker = false },
            onDateSelected = { dateMillis = it }
        )
    }

    if (categoryPopupOpen) {
        CenteredSelectionPopupDialog(
            title = "Categoría de Gasto",
            subtitle = "Selecciona o administra categorías",
            headerIcon = Icons.Default.Category,
            accentColor = MaterialTheme.colorScheme.error,
            options = expenseCategories.map { catName ->
                val customCat = customCategories.find {
                    it.name.equals(catName, ignoreCase = true) && it.type == TransactionType.EXPENSE.name
                }
                PopupSelectorOption(
                    value = catName,
                    label = catName,
                    icon = resolveExpenseConceptIcon(label = catName, category = catName),
                    isSelected = catName.equals(selectedCategory, ignoreCase = true),
                    onEdit = customCat?.let { cat ->
                        {
                            categoryPopupOpen = false
                            onEditCategory(cat)
                        }
                    }
                )
            },
            onSelectOption = { catName ->
                selectedCategory = catName
                selectedProductId = null
                categoryPopupOpen = false
            },
            footerAction = PopupSelectorFooterAction(
                label = "Crear nueva categoría",
                icon = Icons.Default.Add,
                testTag = "dropdown_create_expense_category",
                onClick = {
                    categoryPopupOpen = false
                    onOpenAddCategory()
                }
            ),
            onDismiss = { categoryPopupOpen = false }
        )
    }

    if (productPopupOpen) {
        val productOptions = buildList {
            if (selectedProductId != null) {
                add(
                    PopupSelectorOption(
                        value = "",
                        label = "Sin producto (monto directo)",
                        subtitle = "Escribe concepto y monto libre",
                        icon = Icons.Default.SwapHoriz,
                        isSelected = false
                    )
                )
            }
            categoryFilteredProducts.forEach { product ->
                add(
                    PopupSelectorOption(
                        value = product.id,
                        label = product.name,
                        subtitle = if (product.isFreeSale) "Venta libre (monto variable)" else "Precio por ${translateUnitToSpanish(product.unit, 1.0)}",
                        badgeText = if (product.isFreeSale) "Variable" else "$${LedgerViewModel.formatAmount(product.pricePerUnit)}",
                        icon = resolveExpenseConceptIcon(label = product.name, category = selectedCategory),
                        isSelected = product.id == selectedProductId,
                        onEdit = {
                            productPopupOpen = false
                            onEditProduct(product)
                        }
                    )
                )
            }
        }
        CenteredSelectionPopupDialog(
            title = "Artículos en $selectedCategory",
            subtitle = "Elige un artículo o registra por monto libre",
            headerIcon = Icons.Default.Inventory2,
            accentColor = MaterialTheme.colorScheme.error,
            options = productOptions,
            emptyMessage = "Sin artículos en $selectedCategory aún",
            onSelectOption = { chosenId ->
                if (chosenId.isEmpty()) {
                    selectedProductId = null
                    quantityText = ""
                    requestAmountFocusTrigger = System.currentTimeMillis()
                } else {
                    selectedProductId = chosenId
                    quantityText = ""
                    requestQtyFocusTrigger = System.currentTimeMillis()
                }
                productPopupOpen = false
            },
            footerAction = PopupSelectorFooterAction(
                label = "Crear nuevo artículo en $selectedCategory",
                icon = Icons.Default.Add,
                testTag = "dropdown_create_product_button",
                onClick = {
                    productPopupOpen = false
                    if (onOpenAddProductForCategory != null) {
                        onOpenAddProductForCategory(selectedCategory)
                    } else {
                        onOpenAddProduct()
                    }
                }
            ),
            onDismiss = { productPopupOpen = false }
        )
    }

    SafeModalDialog(
        onDismissRequest = onDismiss,
        maxWidth = 560.dp,
        horizontalMargin = 14.dp,
        verticalMargin = 14.dp
    ) { maxAvailableHeight ->
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxAvailableHeight)
                .testTag("add_expense_centered_dialog"),
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Compact Modern Header with inline tappable Date Pill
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
                                shape = RoundedCornerShape(13.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.ReceiptLong,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "Nuevo Gasto",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                Text(
                                    text = "Año $year • Sem $week",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { showDatePicker = true }
                                    .testTag("expense_date_selector"),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CalendarToday,
                                        contentDescription = "Cambiar fecha",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = formatShortCompactDate(dateMillis),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Cerrar formulario"
                                )
                            }
                        }
                    }

                    // 1. Fast Occasional Variable-Amount Shortcuts (Gasolina, Queso, etc.)
                    if (occasionalShortcuts.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Bolt,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Atajos rápidos",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = "Toca y pon el monto",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("occasional_expense_shortcuts_row")
                            ) {
                                items(
                                    items = occasionalShortcuts,
                                    key = { it.key }
                                ) { shortcut ->
                                    val isCurrentShortcut = if (shortcut.productId != null) {
                                        selectedProductId == shortcut.productId
                                    } else {
                                        selectedProductId == null &&
                                            LedgerViewModel.normalizePatternText(customReason) ==
                                            LedgerViewModel.normalizePatternText(shortcut.label)
                                    }
                                    val shortcutIcon = resolveExpenseConceptIcon(
                                        label = shortcut.label,
                                        category = shortcut.category
                                    )
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                val matchedProd = shortcut.productId?.let { pid ->
                                                    investmentProducts.find { it.id == pid }
                                                }
                                                if (matchedProd != null) {
                                                    selectedCategory = matchedProd.category.ifBlank { INVESTMENT_CATEGORY_NAME }
                                                    selectedProductId = matchedProd.id
                                                    quantityText = ""
                                                    requestQtyFocusTrigger = System.currentTimeMillis()
                                                } else {
                                                    selectedProductId = null
                                                    selectedCategory = if (expenseCategories.any { it.equals(shortcut.category, ignoreCase = true) }) {
                                                        expenseCategories.first { it.equals(shortcut.category, ignoreCase = true) }
                                                    } else {
                                                        shortcut.category.ifBlank { FOOD_CATEGORY_NAME }
                                                    }
                                                    customReason = shortcut.label
                                                    customAmountText = ""
                                                    requestAmountFocusTrigger = System.currentTimeMillis()
                                                }
                                            }
                                            .testTag("occasional_shortcut_${shortcut.key}"),
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (isCurrentShortcut) {
                                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                        },
                                        border = BorderStroke(
                                            width = if (isCurrentShortcut) 1.5.dp else 1.dp,
                                            color = if (isCurrentShortcut) {
                                                MaterialTheme.colorScheme.error
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant
                                            }
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = if (isCurrentShortcut) {
                                                    MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
                                                } else {
                                                    MaterialTheme.colorScheme.surface
                                                },
                                                modifier = Modifier.size(30.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = shortcutIcon,
                                                        contentDescription = null,
                                                        tint = if (isCurrentShortcut) {
                                                            MaterialTheme.colorScheme.error
                                                        } else {
                                                            MaterialTheme.colorScheme.primary
                                                        },
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }

                                            Column {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Text(
                                                        text = shortcut.label,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1
                                                    )
                                                    if (shortcut.isPinned) {
                                                        Icon(
                                                            imageVector = Icons.Default.Bookmark,
                                                            contentDescription = "Fijado",
                                                            tint = MaterialTheme.colorScheme.error,
                                                            modifier = Modifier.size(12.dp)
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = when {
                                                        shortcut.lastAmount != null -> "${shortcut.category} • Últ: $${LedgerViewModel.formatAmount(shortcut.lastAmount)}"
                                                        shortcut.isStarter -> "${shortcut.category} • Rápido"
                                                        else -> shortcut.category
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 2. Compact Category & Optional Product Selector Pills (Centered Popups)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { categoryPopupOpen = true }
                                .testTag("expense_category_dropdown_trigger"),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = resolveExpenseConceptIcon(selectedCategory, selectedCategory),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Categoría",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = selectedCategory,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = "Elegir categoría",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        if (categoryFilteredProducts.isNotEmpty() || isInvestment) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { productPopupOpen = true }
                                    .testTag("expense_product_dropdown_trigger"),
                                shape = RoundedCornerShape(14.dp),
                                color = if (selectedProduct != null) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                },
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (selectedProduct != null) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Inventory2,
                                            contentDescription = null,
                                            tint = if (selectedProduct != null) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Artículo",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = selectedProduct?.name ?: "Opcional (${categoryFilteredProducts.size})",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = "Elegir artículo",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    // 3. Focused Expense Entry (Product Calculator OR Variable Direct Entry)
                    if (selectedProduct != null) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f)
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = resolveExpenseConceptIcon(selectedProduct.name, selectedCategory),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = selectedProduct.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = if (selectedProduct.isFreeSale) {
                                                    "Monto variable • Venta libre"
                                                } else {
                                                    "$${LedgerViewModel.formatAmount(selectedProduct.pricePerUnit)} / ${translateUnitToSpanish(selectedProduct.unit, 1.0)}"
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        OutlinedButton(
                                            onClick = {
                                                selectedProductId = null
                                                quantityText = ""
                                                requestAmountFocusTrigger = System.currentTimeMillis()
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.height(34.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.SwapHoriz,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Directo", style = MaterialTheme.typography.labelSmall)
                                        }
                                        IconButton(
                                            onClick = { onEditProduct(selectedProduct) },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = "Editar producto",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = quantityText,
                                    onValueChange = { quantityText = it },
                                    label = {
                                        if (selectedProduct.isFreeSale) {
                                            Text("Monto pagado ($)")
                                        } else {
                                            val unitEs = translateUnitToSpanish(selectedProduct.unit)
                                            Text(
                                                when {
                                                    selectedProduct.unit.equals("kg", ignoreCase = true) ||
                                                        selectedProduct.unit.equals("kilo", ignoreCase = true) ->
                                                        "Peso (kg)"
                                                    selectedProduct.unit.equals("liters", ignoreCase = true) ||
                                                        selectedProduct.unit.equals("litros", ignoreCase = true) ->
                                                        "Litros (L)"
                                                    else -> "Cantidad ($unitEs)"
                                                }
                                            )
                                        }
                                    },
                                    placeholder = { Text(if (selectedProduct.isFreeSale) "ej. 250.00" else "ej. 2.5") },
                                    prefix = if (selectedProduct.isFreeSale) {
                                        { Text("$", fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold) }
                                    } else null,
                                    trailingIcon = if (quantityText.isNotEmpty()) {
                                        {
                                            IconButton(onClick = { quantityText = "" }) {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "Limpiar",
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    } else null,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(quantityFocusRequester)
                                        .testTag("investment_quantity_input")
                                )

                                // Quick 1-tap quantity or variable amount pills
                                val quickProductPills = if (selectedProductRecentValues.isNotEmpty()) {
                                    selectedProductRecentValues
                                } else if (selectedProduct.isFreeSale) {
                                    listOf(100.0, 200.0, 350.0, 500.0)
                                } else {
                                    listOf(1.0, 2.0, 3.0, 5.0)
                                }
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    items(quickProductPills) { valChip ->
                                        val isRecentFromHistory = selectedProductRecentValues.contains(valChip)
                                        val chipLabel = if (selectedProduct.isFreeSale) {
                                            "$${formatPlainInputAmount(valChip)}"
                                        } else {
                                            "${formatPlainInputAmount(valChip)} ${translateUnitToSpanish(selectedProduct.unit, valChip)}"
                                        }
                                        Surface(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { quantityText = formatPlainInputAmount(valChip) },
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                if (isRecentFromHistory) {
                                                    Icon(
                                                        imageVector = Icons.Default.History,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                }
                                                Text(
                                                    text = chipLabel,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }

                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = if (selectedProduct.isFreeSale) "Monto Total" else "Costo Calculado",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                            if (!selectedProduct.isFreeSale) {
                                                val unitEs = translateUnitToSpanish(selectedProduct.unit, parsedQty)
                                                Text(
                                                    text = "${formatPlainInputAmount(parsedQty)} $unitEs × $${LedgerViewModel.formatAmount(selectedProduct.pricePerUnit)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "$${LedgerViewModel.formatAmount(calculatedInvestmentTotal)}",
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.testTag("investment_calculated_total_text")
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = investmentDetails,
                                    onValueChange = { investmentDetails = it },
                                    label = { Text("Notas / Proveedor (Opcional)") },
                                    placeholder = { Text("ej. Proveedor o detalle") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Notes,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    } else {
                        // Direct / Variable-Amount Expense Entry (works for Gasolina, Queso, etc. in any category)
                        val conceptIsPinned = isConceptPinned(customReason)

                        OutlinedTextField(
                            value = customAmountText,
                            onValueChange = { customAmountText = it },
                            label = { Text("Monto del gasto ($)") },
                            placeholder = { Text("0.00") },
                            prefix = {
                                Text(
                                    text = "$",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.error
                                )
                            },
                            trailingIcon = if (customAmountText.isNotEmpty()) {
                                {
                                    IconButton(onClick = { customAmountText = "" }) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Limpiar monto",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            } else null,
                            textStyle = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(amountFocusRequester)
                                .testTag("custom_expense_amount_input")
                        )

                        // 1-tap Variable Amount Helper Strip (Recent history amounts for concept + Quick increments/presets)
                        val quickDeltas = if (parsedCustomAmount > 0.0) {
                            listOf(50.0, 100.0, 200.0, 500.0)
                        } else {
                            listOf(100.0, 200.0, 300.0, 500.0)
                        }
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(
                                items = matchingConceptRecentAmounts,
                                key = { "hist_amt_$it" }
                            ) { recentAmt ->
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { customAmountText = formatPlainInputAmount(recentAmt) }
                                        .testTag("recent_amount_chip_${formatPlainInputAmount(recentAmt)}"),
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.History,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "$${formatPlainInputAmount(recentAmt)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                            items(
                                items = quickDeltas,
                                key = { "delta_$it" }
                            ) { stepVal ->
                                val isAdditive = parsedCustomAmount > 0.0
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            val next = if (isAdditive) parsedCustomAmount + stepVal else stepVal
                                            customAmountText = formatPlainInputAmount(next)
                                        },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Text(
                                        text = if (isAdditive) "+$${formatPlainInputAmount(stepVal)}" else "$${formatPlainInputAmount(stepVal)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = customReason,
                            onValueChange = { customReason = it },
                            label = { Text("Concepto") },
                            placeholder = { Text("ej. Gasolina, Queso, Flete...") },
                            leadingIcon = {
                                Icon(
                                    imageVector = resolveExpenseConceptIcon(customReason, selectedCategory),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            trailingIcon = if (customReason.trim().length >= 2) {
                                {
                                    IconButton(
                                        onClick = { togglePinShortcut(customReason, selectedCategory) },
                                        modifier = Modifier.testTag("pin_occasional_shortcut_button")
                                    ) {
                                        Icon(
                                            imageVector = if (conceptIsPinned) Icons.Default.Bookmark else Icons.Default.BookmarkAdd,
                                            contentDescription = if (conceptIsPinned) "Quitar de atajos" else "Guardar en atajos rápidos",
                                            tint = if (conceptIsPinned) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            } else null,
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("custom_expense_reason_input")
                        )

                        AnimatedVisibility(visible = conceptTypeaheadMatches.isNotEmpty()) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(
                                    items = conceptTypeaheadMatches,
                                    key = { "auto_${it.key}" }
                                ) { match ->
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                val matchedProd = match.productId?.let { pid ->
                                                    investmentProducts.find { it.id == pid }
                                                }
                                                if (matchedProd != null) {
                                                    selectedCategory = matchedProd.category.ifBlank { INVESTMENT_CATEGORY_NAME }
                                                    selectedProductId = matchedProd.id
                                                    quantityText = ""
                                                    requestQtyFocusTrigger = System.currentTimeMillis()
                                                } else {
                                                    selectedCategory = if (expenseCategories.any { it.equals(match.category, ignoreCase = true) }) {
                                                        expenseCategories.first { it.equals(match.category, ignoreCase = true) }
                                                    } else {
                                                        match.category.ifBlank { selectedCategory }
                                                    }
                                                    customReason = match.label
                                                    requestAmountFocusTrigger = System.currentTimeMillis()
                                                }
                                            },
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = resolveExpenseConceptIcon(match.label, match.category),
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "${match.label} • ${match.category}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = customDetails,
                            onValueChange = { customDetails = it },
                            label = { Text("Notas (Opcional)") },
                            placeholder = { Text("Proveedor, folio o detalle") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Notes,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("custom_expense_details_input")
                        )
                    }

                    // 4. Unified Payment Status Segmented Selector + Single Bold Save CTA
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val isPaidSelected = selectedPaymentStatus == PaymentStatus.PAID
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .clickable { selectedPaymentStatus = PaymentStatus.PAID }
                                .testTag("expense_status_paid_pill"),
                            shape = RoundedCornerShape(13.dp),
                            color = if (isPaidSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f)
                            },
                            border = BorderStroke(
                                width = if (isPaidSelected) 1.5.dp else 1.dp,
                                color = if (isPaidSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = if (isPaidSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Pagado",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (isPaidSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (isPaidSelected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }

                        val isPendingSelected = selectedPaymentStatus == PaymentStatus.PENDING
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .clickable { selectedPaymentStatus = PaymentStatus.PENDING }
                                .testTag("expense_status_pending_pill"),
                            shape = RoundedCornerShape(13.dp),
                            color = if (isPendingSelected) {
                                AmberPendingContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f)
                            },
                            border = BorderStroke(
                                width = if (isPendingSelected) 1.5.dp else 1.dp,
                                color = if (isPendingSelected) {
                                    OnAmberPendingContainer.copy(alpha = 0.7f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PendingActions,
                                    contentDescription = null,
                                    tint = if (isPendingSelected) {
                                        OnAmberPendingContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Pendiente",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (isPendingSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (isPendingSelected) {
                                        OnAmberPendingContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }

                    val isFuelExpenseDetected = remember(
                        selectedCategory,
                        customReason,
                        selectedProduct?.name,
                        customDetails,
                        investmentDetails,
                        initialFuelVehicle
                    ) {
                        initialFuelVehicle != null || VehicleRecord.isFuelExpense(
                            category = selectedCategory,
                            reason = customReason,
                            productName = selectedProduct?.name.orEmpty(),
                            details = "$customDetails $investmentDetails"
                        )
                    }

                    val selectedVehicle = remember(vehicles, selectedVehicleId, isFuelExpenseDetected) {
                        if (!isFuelExpenseDetected || vehicles.isEmpty()) {
                            null
                        } else if (vehicles.size == 1) {
                            vehicles.first()
                        } else {
                            vehicles.firstOrNull { it.id == selectedVehicleId }
                        }
                    }

                    if (isFuelExpenseDetected && vehicles.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(15.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (vehicles.size > 1 && selectedVehicle == null) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("expense_fuel_vehicle_selector_card")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LocalGasStation,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Text(
                                        text = if (vehicles.size == 1) {
                                            "Auto vinculado: ${vehicles.first().displayTitle}"
                                        } else {
                                            "¿A qué auto se carga la gasolina?"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                if (vehicles.size > 1) {
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        items(vehicles, key = { it.id }) { vehicle ->
                                            val isPicked = selectedVehicleId == vehicle.id
                                            Surface(
                                                onClick = { selectedVehicleId = vehicle.id },
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (isPicked) {
                                                    MaterialTheme.colorScheme.primaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.surface
                                                },
                                                border = BorderStroke(
                                                    width = if (isPicked) 1.5.dp else 1.dp,
                                                    color = if (isPicked) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.outlineVariant
                                                    }
                                                ),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("fuel_vehicle_chip_${vehicle.id}")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.DirectionsCar,
                                                        contentDescription = null,
                                                        tint = if (isPicked) {
                                                            MaterialTheme.colorScheme.primary
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurfaceVariant
                                                        },
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        text = vehicle.shortTitle,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = if (isPicked) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val needsMultiVehicleChoice = isFuelExpenseDetected && vehicles.size > 1 && selectedVehicle == null

                    val canSaveExpense = !needsMultiVehicleChoice && if (selectedProduct != null) {
                        parsedQty > 0.0
                    } else {
                        customReason.isNotBlank() && parsedCustomAmount > 0.0
                    }

                    Button(
                        onClick = {
                            val attachVehicleId = selectedVehicle?.id.orEmpty()
                            val attachVehicleName = selectedVehicle?.displayTitle.orEmpty()
                            if (selectedProduct != null) {
                                onSaveInvestmentExpense(
                                    dateMillis,
                                    selectedProduct,
                                    parsedQty,
                                    selectedPaymentStatus,
                                    investmentDetails.trim(),
                                    attachVehicleId,
                                    attachVehicleName
                                )
                            } else {
                                onSaveCustomExpense(
                                    dateMillis,
                                    selectedCategory,
                                    customReason.trim(),
                                    parsedCustomAmount,
                                    customDetails.trim(),
                                    selectedPaymentStatus,
                                    attachVehicleId,
                                    attachVehicleName
                                )
                            }
                            onDismiss()
                        },
                        enabled = canSaveExpense,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag(
                                if (selectedProduct != null) {
                                    if (selectedPaymentStatus == PaymentStatus.PENDING) {
                                        "save_investment_pending_button"
                                    } else {
                                        "save_investment_paid_button"
                                    }
                                } else {
                                    "save_custom_expense_button"
                                }
                            ),
                        shape = RoundedCornerShape(15.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selectedPaymentStatus == PaymentStatus.PENDING) {
                                AmberPendingContainer
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                            contentColor = if (selectedPaymentStatus == PaymentStatus.PENDING) {
                                OnAmberPendingContainer
                            } else {
                                MaterialTheme.colorScheme.onError
                            }
                        )
                    ) {
                        Icon(
                            imageVector = if (selectedPaymentStatus == PaymentStatus.PENDING) {
                                Icons.Default.PendingActions
                            } else {
                                Icons.Default.CheckCircle
                            },
                            contentDescription = null,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (effectiveTotal > 0.0) {
                                val label = if (selectedPaymentStatus == PaymentStatus.PENDING) "Guardar Pendiente" else "Guardar Gasto"
                                "$label • $${LedgerViewModel.formatAmount(effectiveTotal)}"
                            } else {
                                "Guardar Gasto"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
}

/**
 * Dedicated Quick Expense Dialog launched from the Expenses quick-access carousel ("+" button or product card).
 * Prompts for the product (selecting from existing items via a full-width tappable dropdown, with the option
 * to create a new product directly) and then opens the input field for weight or quantity, as applicable.
 */
@Composable
fun QuickExpenseDialog(
    investmentProducts: List<InvestmentProduct>,
    recurringPatterns: List<RecurringExpensePattern> = emptyList(),
    initialProduct: InvestmentProduct? = null,
    onDismiss: () -> Unit,
    onSaveExistingProductExpense: (
        dateMillis: Long,
        product: InvestmentProduct,
        quantity: Double,
        paymentStatus: PaymentStatus,
        details: String
    ) -> Unit,
    onCreateProductAndSaveExpense: (
        dateMillis: Long,
        productName: String,
        unit: String,
        pricePerUnit: Double,
        quantity: Double,
        paymentStatus: PaymentStatus,
        details: String
    ) -> Unit
) {
    val dateMillis = remember { System.currentTimeMillis() }

    // If no products exist yet, start in "create new product" mode automatically
    var isCreatingNewProduct by remember {
        mutableStateOf(initialProduct == null && investmentProducts.isEmpty())
    }
    var selectedProductId by remember {
        mutableStateOf(initialProduct?.id ?: investmentProducts.firstOrNull()?.id)
    }
    var productDropdownExpanded by remember { mutableStateOf(false) }

    val selectedProduct = investmentProducts.find { it.id == selectedProductId }

    // New product fields when creating inline
    var newProductName by remember { mutableStateOf("") }
    var newProductUnit by remember { mutableStateOf("kg") }
    var unitDropdownExpanded by remember { mutableStateOf(false) }
    var newProductPriceText by remember { mutableStateOf("") }

    val units = listOf(
        "kg" to "Kilo (kg)",
        "pieza" to "Pieza (pz.)",
        "bulto" to "Bulto",
        "paquete" to "Paquete (paq.)",
        "litros" to "Litros (L)",
        "venta_libre" to "Venta libre (sin unidad fija)"
    )
    val selectedUnitLabel = units.find { it.first == newProductUnit }?.second ?: translateUnitToSpanish(newProductUnit)

    // Learned default quantity for the selected product
    val initialQtyStr = remember(selectedProductId, recurringPatterns) {
        val prod = investmentProducts.find { it.id == selectedProductId }
        if (prod?.isFreeSale == true) {
            ""
        } else {
            val learned = recurringPatterns.find {
                it.isInvestmentProduct && it.productId == selectedProductId && it.suggestedQuantity > 0.0
            }
            if (learned != null) formatPlainInputAmount(learned.suggestedQuantity) else "1.0"
        }
    }

    var quantityText by remember(selectedProductId) { mutableStateOf(initialQtyStr) }
    var notes by remember { mutableStateOf("") }

    val parsedQty = quantityText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val parsedNewPrice = newProductPriceText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

    val activeUnit = if (isCreatingNewProduct) newProductUnit else (selectedProduct?.unit ?: "kg")
    val activeIsFreeSale = InvestmentProduct.isFreeSaleUnit(activeUnit)
    val activeUnitSpanish = translateUnitToSpanish(activeUnit, parsedQty)
    val activeUnitPrice = if (isCreatingNewProduct) parsedNewPrice else (selectedProduct?.pricePerUnit ?: 0.0)
    val totalCalculatedCost = if (activeIsFreeSale) parsedQty else parsedQty * activeUnitPrice

    val weightOrQtyLabel = when {
        activeIsFreeSale -> "Monto pagado ($)"
        activeUnit.lowercase() == "kg" || activeUnit.lowercase() == "kilo" -> "Peso en kilogramos (kg)"
        activeUnit.lowercase() in setOf("liters", "litros") -> "Cantidad en litros (L)"
        activeUnit.lowercase() in setOf("packages", "paquetes", "paquete") -> "Cantidad de paquetes (paq.)"
        activeUnit.lowercase() in setOf("bulto", "bultos") -> "Cantidad de bultos"
        else -> "Cantidad de piezas (pz.)"
    }

    SafeFormAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Bolt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
                Text(
                    text = "Gasto Rápido",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Step 1: Select existing product from full-element tappable dropdown OR create new product
                if (!isCreatingNewProduct) {
                    Text(
                        text = "1. Selecciona el producto o insumo",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = selectedProduct?.let {
                                if (it.isFreeSale) "${it.name} (Venta libre)"
                                else "${it.name} ($${LedgerViewModel.formatAmount(it.pricePerUnit)}/${translateUnitToSpanish(it.unit)})"
                            } ?: "Seleccionar producto...",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Producto") },
                            trailingIcon = {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = "Desplegar productos")
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        // Full-element clickable overlay so tapping anywhere opens centered popup
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { productDropdownExpanded = true }
                                .testTag("quick_expense_product_dropdown_trigger")
                        )
                    }

                    if (productDropdownExpanded) {
                        CenteredSelectionPopupDialog(
                            title = "Seleccionar Producto",
                            subtitle = "Elige un producto o crea uno nuevo",
                            headerIcon = Icons.Default.Inventory2,
                            accentColor = MaterialTheme.colorScheme.error,
                            options = investmentProducts.map { prod ->
                                PopupSelectorOption(
                                    value = prod.id,
                                    label = prod.name,
                                    badgeText = if (prod.isFreeSale) "Variable" else "$${LedgerViewModel.formatAmount(prod.pricePerUnit)}/${translateUnitToSpanish(prod.unit)}",
                                    icon = resolveExpenseConceptIcon(prod.name, prod.category),
                                    isSelected = prod.id == selectedProductId
                                )
                            },
                            onSelectOption = { prodId ->
                                selectedProductId = prodId
                                productDropdownExpanded = false
                            },
                            footerAction = PopupSelectorFooterAction(
                                label = "Crear nuevo producto",
                                icon = Icons.Default.Add,
                                testTag = "quick_expense_create_new_product_option",
                                onClick = {
                                    productDropdownExpanded = false
                                    isCreatingNewProduct = true
                                }
                            ),
                            onDismiss = { productDropdownExpanded = false }
                        )
                    }

                    TextButton(
                        onClick = { isCreatingNewProduct = true },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                        modifier = Modifier.testTag("quick_expense_switch_to_new_product_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("¿No está en la lista? Crear nuevo producto")
                    }
                } else {
                    // Inline New Product Creation
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "1. Nuevo producto",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (investmentProducts.isNotEmpty()) {
                            TextButton(onClick = { isCreatingNewProduct = false }) {
                                Text("Elegir existente")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = newProductName,
                        onValueChange = { newProductName = it },
                        label = { Text("Nombre del producto") },
                        placeholder = { Text("ej. Queso, Chicharrón, Harina") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_new_product_name_input")
                    )

                    // Full-element tappable unit centered popup selector
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = selectedUnitLabel,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Unidad de medida") },
                            trailingIcon = {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = "Desplegar unidad")
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { unitDropdownExpanded = true }
                                .testTag("quick_new_product_unit_dropdown")
                        )
                    }

                    if (unitDropdownExpanded) {
                        CenteredSelectionPopupDialog(
                            title = "Unidad de medida",
                            subtitle = "Selecciona cómo se mide este producto",
                            headerIcon = Icons.Default.Scale,
                            options = units.map { (uKey, uLabel) ->
                                PopupSelectorOption(
                                    value = uKey,
                                    label = uLabel,
                                    icon = Icons.Default.Scale,
                                    isSelected = newProductUnit == uKey
                                )
                            },
                            onSelectOption = { uKey ->
                                newProductUnit = uKey
                                unitDropdownExpanded = false
                            },
                            onDismiss = { unitDropdownExpanded = false }
                        )
                    }

                    if (!activeIsFreeSale) {
                        OutlinedTextField(
                            value = newProductPriceText,
                            onValueChange = { newProductPriceText = it },
                            label = { Text("Precio por ${translateUnitToSpanish(newProductUnit, 1.0)} ($)") },
                            placeholder = { Text("ej. 100.00") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("quick_new_product_price_input")
                        )
                    }
                }

                // Step 2: Weight or Quantity input field (opens immediately once product is selected or being created)
                if (selectedProduct != null || isCreatingNewProduct) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Text(
                        text = if (activeIsFreeSale) "2. Ingresa el monto pagado" else "2. Ingresa el peso o cantidad",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    OutlinedTextField(
                        value = quantityText,
                        onValueChange = { quantityText = it },
                        label = { Text(weightOrQtyLabel) },
                        placeholder = { Text(if (activeIsFreeSale) "ej. 150.00" else "ej. 1.5") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_expense_quantity_input")
                    )

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notas (Opcional)") },
                        placeholder = { Text("Proveedor o detalle rápido") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = if (activeIsFreeSale) "Monto a Registrar" else "Total Calculado",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = if (activeIsFreeSale) {
                                        "Venta libre (sin unidad fija)"
                                    } else {
                                        "$parsedQty $activeUnitSpanish × $${LedgerViewModel.formatAmount(activeUnitPrice)}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                            }
                            Text(
                                text = "$${LedgerViewModel.formatAmount(totalCalculatedCost)}",
                                style = MaterialTheme.typography.titleLarge,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.testTag("quick_expense_total_text")
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            val canSave = if (isCreatingNewProduct) {
                newProductName.isNotBlank() && (activeIsFreeSale || parsedNewPrice > 0.0) && parsedQty > 0.0
            } else {
                selectedProduct != null && parsedQty > 0.0
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        if (isCreatingNewProduct) {
                            onCreateProductAndSaveExpense(
                                dateMillis,
                                newProductName,
                                newProductUnit,
                                parsedNewPrice,
                                parsedQty,
                                PaymentStatus.PENDING,
                                notes
                            )
                        } else if (selectedProduct != null) {
                            onSaveExistingProductExpense(
                                dateMillis,
                                selectedProduct,
                                parsedQty,
                                PaymentStatus.PENDING,
                                notes
                            )
                        }
                        onDismiss()
                    },
                    enabled = canSave,
                    modifier = Modifier.testTag("quick_expense_save_pending_button")
                ) {
                    Text("Pendiente")
                }

                Button(
                    onClick = {
                        if (isCreatingNewProduct) {
                            onCreateProductAndSaveExpense(
                                dateMillis,
                                newProductName,
                                newProductUnit,
                                parsedNewPrice,
                                parsedQty,
                                PaymentStatus.PAID,
                                notes
                            )
                        } else if (selectedProduct != null) {
                            onSaveExistingProductExpense(
                                dateMillis,
                                selectedProduct,
                                parsedQty,
                                PaymentStatus.PAID,
                                notes
                            )
                        }
                        onDismiss()
                    },
                    enabled = canSave,
                    modifier = Modifier.testTag("quick_expense_save_paid_button")
                ) {
                    Text("Guardar Pagado")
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
