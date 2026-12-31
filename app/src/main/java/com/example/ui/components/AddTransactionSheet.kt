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
const val VEHICLE_CATEGORY_NAME = VehicleRecord.VEHICLE_CATEGORY_NAME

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

internal fun buildOccasionalExpenseShortcuts(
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

internal fun formatShortCompactDate(millis: Long): String {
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
    recurringPatterns: List<RecurringExpensePattern> = emptyList(),
    vehicles: List<VehicleRecord> = emptyList(),
    initialFuelVehicle: VehicleRecord? = null,
    initialVehicleExpenseIsFuel: Boolean = true,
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
    RedesignedAddExpenseDialog(
        investmentProducts = investmentProducts,
        customCategories = customCategories,
        expenseHistory = expenseHistory,
        recurringPatterns = recurringPatterns,
        vehicles = vehicles,
        initialFuelVehicle = initialFuelVehicle,
        initialVehicleExpenseIsFuel = initialVehicleExpenseIsFuel,
        onDismiss = onDismiss,
        onOpenAddCategory = onOpenAddCategory,
        onEditCategory = onEditCategory,
        onOpenAddProduct = onOpenAddProduct,
        onOpenAddProductForCategory = onOpenAddProductForCategory,
        onEditProduct = onEditProduct,
        onSaveInvestmentExpense = onSaveInvestmentExpense,
        onSaveCustomExpense = onSaveCustomExpense
    )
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
