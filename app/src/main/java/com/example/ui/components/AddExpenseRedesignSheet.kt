package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import com.example.data.model.InvestmentProduct
import com.example.data.model.LedgerCategory
import com.example.data.model.LedgerTransaction
import com.example.data.model.PaymentPlan
import com.example.data.model.PaymentStatus
import com.example.data.model.TransactionType
import com.example.data.model.VehicleRecord
import com.example.ui.theme.AmberPendingContainer
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.OnAmberPendingContainer
import com.example.ui.viewmodel.LedgerViewModel
import com.example.ui.viewmodel.RecurringExpensePattern

private enum class ExpenseEntryMode {
    RECURRING,
    BY_CATEGORY
}

@Composable
internal fun RedesignedAddExpenseDialog(
    investmentProducts: List<InvestmentProduct>,
    customCategories: List<LedgerCategory>,
    expenseHistory: List<LedgerTransaction>,
    recurringPatterns: List<RecurringExpensePattern>,
    vehicles: List<VehicleRecord>,
    initialFuelVehicle: VehicleRecord?,
    initialVehicleExpenseIsFuel: Boolean = true,
    onDismiss: () -> Unit,
    onOpenAddCategory: () -> Unit,
    onEditCategory: (LedgerCategory) -> Unit,
    onOpenAddProduct: () -> Unit,
    onOpenAddProductForCategory: ((String) -> Unit)?,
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

    val expenseCategories = remember(customCategories, investmentProducts) {
        val coreCategories = listOf(
            INVESTMENT_CATEGORY_NAME,
            FOOD_CATEGORY_NAME,
            TRANSPORT_CATEGORY_NAME,
            VEHICLE_CATEGORY_NAME
        )
        val userCats = customCategories
            .filter { it.type == TransactionType.EXPENSE.name }
            .map { it.name.trim() }
            .filter { it.isNotBlank() }
        val productCats = investmentProducts
            .map { it.category.trim() }
            .filter { it.isNotBlank() }
        (coreCategories + userCats + productCats).distinctBy { it.lowercase() }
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

    val sortedRecurringPatterns = remember(recurringPatterns) {
        recurringPatterns.sortedWith(
            compareByDescending<RecurringExpensePattern> { it.isMarkedRecurring }
                .thenByDescending { it.occurrences }
                .thenByDescending { it.lastUsedMillis }
        ).take(12)
    }

    var entryMode by remember {
        mutableStateOf(
            when {
                initialFuelVehicle != null -> ExpenseEntryMode.BY_CATEGORY
                sortedRecurringPatterns.isNotEmpty() || pinnedShortcuts.isNotEmpty() -> ExpenseEntryMode.RECURRING
                else -> ExpenseEntryMode.BY_CATEGORY
            }
        )
    }

    var selectedCategory by remember {
        mutableStateOf(
            when {
                initialFuelVehicle != null && initialVehicleExpenseIsFuel -> TRANSPORT_CATEGORY_NAME
                initialFuelVehicle != null -> VEHICLE_CATEGORY_NAME
                else -> INVESTMENT_CATEGORY_NAME
            }
        )
    }
    var selectedProductId by remember { mutableStateOf<String?>(null) }
    var activeRecurringKey by remember { mutableStateOf<String?>(null) }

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

    var customReason by remember {
        mutableStateOf(if (initialFuelVehicle != null && initialVehicleExpenseIsFuel) "Gasolina" else "")
    }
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

    fun resolveMatchingCategory(rawCategory: String): String {
        val clean = rawCategory.trim()
        if (clean.isBlank()) return FOOD_CATEGORY_NAME
        return expenseCategories.firstOrNull { it.equals(clean, ignoreCase = true) } ?: clean
    }

    fun applyRecurringPattern(pattern: RecurringExpensePattern) {
        activeRecurringKey = pattern.key
        val matchedProd = if (pattern.isInvestmentProduct) {
            investmentProducts.firstOrNull { it.id == pattern.productId && pattern.productId.isNotBlank() }
                ?: investmentProducts.firstOrNull {
                    LedgerViewModel.normalizePatternText(it.name) ==
                        LedgerViewModel.normalizePatternText(pattern.productName.ifBlank { pattern.reason })
                }
        } else {
            null
        }
        if (matchedProd != null) {
            selectedCategory = resolveMatchingCategory(matchedProd.category.ifBlank { INVESTMENT_CATEGORY_NAME })
            selectedProductId = matchedProd.id
            quantityText = when {
                matchedProd.isFreeSale && pattern.suggestedAmount > 0.0 -> formatPlainInputAmount(pattern.suggestedAmount)
                !matchedProd.isFreeSale && pattern.suggestedQuantity > 0.0 -> formatPlainInputAmount(pattern.suggestedQuantity)
                else -> ""
            }
            requestQtyFocusTrigger = System.currentTimeMillis()
        } else {
            selectedProductId = null
            selectedCategory = resolveMatchingCategory(pattern.category)
            customReason = pattern.reason.trim()
            customAmountText = if (pattern.suggestedAmount > 0.0) {
                formatPlainInputAmount(pattern.suggestedAmount)
            } else {
                ""
            }
            requestAmountFocusTrigger = System.currentTimeMillis()
        }
    }

    fun applyOccasionalShortcut(shortcut: OccasionalExpenseShortcut) {
        activeRecurringKey = shortcut.key
        val matchedProd = shortcut.productId?.let { pid ->
            investmentProducts.find { it.id == pid }
        }
        if (matchedProd != null) {
            selectedCategory = resolveMatchingCategory(matchedProd.category.ifBlank { INVESTMENT_CATEGORY_NAME })
            selectedProductId = matchedProd.id
            quantityText = when {
                matchedProd.isFreeSale && (shortcut.lastAmount ?: 0.0) > 0.0 ->
                    formatPlainInputAmount(shortcut.lastAmount!!)
                !matchedProd.isFreeSale && shortcut.recentQuantities.isNotEmpty() ->
                    formatPlainInputAmount(shortcut.recentQuantities.first())
                else -> ""
            }
            requestQtyFocusTrigger = System.currentTimeMillis()
        } else {
            selectedProductId = null
            selectedCategory = resolveMatchingCategory(shortcut.category)
            customReason = shortcut.label
            customAmountText = if ((shortcut.lastAmount ?: 0.0) > 0.0) {
                formatPlainInputAmount(shortcut.lastAmount!!)
            } else {
                ""
            }
            requestAmountFocusTrigger = System.currentTimeMillis()
        }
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
    val todayStart = PaymentPlan.startOfDayMillis(System.currentTimeMillis())
    val selectedDayStart = PaymentPlan.startOfDayMillis(dateMillis)
    val isTodayDate = selectedDayStart == todayStart
    val isYesterdayDate = selectedDayStart == todayStart - 86_400_000L

    if (showDatePicker) {
        LedgerDatePickerModal(
            initialMillis = dateMillis,
            onDismiss = { showDatePicker = false },
            onDateSelected = { dateMillis = it }
        )
    }

    SafeModalDialog(
        onDismissRequest = onDismiss,
        maxWidth = 560.dp,
        horizontalMargin = 12.dp,
        verticalMargin = 12.dp
    ) { maxAvailableHeight ->
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxAvailableHeight)
                .testTag("add_expense_centered_dialog"),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                // 1. Modern Header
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
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.ReceiptLong,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "Registrar Gasto",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                            Text(
                                text = "Año $year • Sem $week • $selectedCategory",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar formulario de gasto"
                        )
                    }
                }

                // 2. 1-Tap Date Bar (Hoy | Ayer | Fecha)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DateQuickPill(
                        label = "Hoy",
                        isSelected = isTodayDate,
                        onClick = { dateMillis = System.currentTimeMillis() },
                        modifier = Modifier.weight(1f)
                    )
                    DateQuickPill(
                        label = "Ayer",
                        isSelected = isYesterdayDate,
                        onClick = { dateMillis = System.currentTimeMillis() - 86_400_000L },
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        onClick = { showDatePicker = true },
                        shape = RoundedCornerShape(12.dp),
                        color = if (!isTodayDate && !isYesterdayDate) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        },
                        border = BorderStroke(
                            width = if (!isTodayDate && !isYesterdayDate) 1.5.dp else 1.dp,
                            color = if (!isTodayDate && !isYesterdayDate) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        modifier = Modifier
                            .weight(1.3f)
                            .heightIn(min = 48.dp)
                            .testTag("expense_date_selector")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarToday,
                                contentDescription = "Elegir otra fecha",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (!isTodayDate && !isYesterdayDate) formatShortCompactDate(dateMillis) else "Otra fecha",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // 3. Mode Switcher: Recurrentes vs Por Categoría
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ModeSegmentButton(
                            label = "Recurrentes",
                            badgeCount = sortedRecurringPatterns.size,
                            icon = Icons.Default.Repeat,
                            selected = entryMode == ExpenseEntryMode.RECURRING,
                            onClick = { entryMode = ExpenseEntryMode.RECURRING },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("expense_mode_recurring_tab")
                        )
                        ModeSegmentButton(
                            label = "Por categoría",
                            badgeCount = expenseCategories.size,
                            icon = Icons.Default.Category,
                            selected = entryMode == ExpenseEntryMode.BY_CATEGORY,
                            onClick = { entryMode = ExpenseEntryMode.BY_CATEGORY },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("expense_mode_category_tab")
                        )
                    }
                }

                // 4. Contextual Fast Picker (Recurrentes OR Visual Category + Product Chips)
                AnimatedContent(
                    targetState = entryMode,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "expense_mode_content"
                ) { mode ->
                    if (mode == ExpenseEntryMode.RECURRING) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (sortedRecurringPatterns.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Gastos recurrentes (1 toque)",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Text(
                                        text = "Prellena monto",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("recurring_expense_patterns_row")
                                ) {
                                    items(
                                        items = sortedRecurringPatterns,
                                        key = { it.key }
                                    ) { pattern ->
                                        val isActive = activeRecurringKey == pattern.key
                                        val icon = resolveExpenseConceptIcon(
                                            label = pattern.productName.ifBlank { pattern.reason },
                                            category = pattern.category
                                        )
                                        val amountSubtitle = when {
                                            pattern.isInvestmentProduct && pattern.suggestedQuantity > 0.0 ->
                                                "${formatPlainInputAmount(pattern.suggestedQuantity)} ${translateUnitToSpanish(pattern.productUnit, pattern.suggestedQuantity)} • $${LedgerViewModel.formatAmount(pattern.suggestedAmount)}"
                                            pattern.suggestedAmount > 0.0 ->
                                                "$${LedgerViewModel.formatAmount(pattern.suggestedAmount)}"
                                            else -> pattern.category
                                        }
                                        Surface(
                                            onClick = { applyRecurringPattern(pattern) },
                                            shape = RoundedCornerShape(16.dp),
                                            color = if (isActive) {
                                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f)
                                            },
                                            border = BorderStroke(
                                                width = if (isActive) 1.6.dp else 1.dp,
                                                color = if (isActive) {
                                                    MaterialTheme.colorScheme.error
                                                } else {
                                                    MaterialTheme.colorScheme.outlineVariant
                                                }
                                            ),
                                            modifier = Modifier
                                                .widthIn(min = 148.dp, max = 210.dp)
                                                .heightIn(min = 66.dp)
                                                .testTag("recurring_pattern_card_${pattern.key}")
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = if (isActive) {
                                                            MaterialTheme.colorScheme.error.copy(alpha = 0.18f)
                                                        } else {
                                                            MaterialTheme.colorScheme.surface
                                                        },
                                                        modifier = Modifier.size(30.dp)
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Icon(
                                                                imageVector = if (isActive) Icons.Default.Check else icon,
                                                                contentDescription = null,
                                                                tint = MaterialTheme.colorScheme.error,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    }
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = pattern.productName.ifBlank { pattern.reason },
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = "${pattern.category} • ${pattern.occurrences}x",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = amountSubtitle,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (isActive) {
                                                        MaterialTheme.colorScheme.error
                                                    } else {
                                                        MaterialTheme.colorScheme.primary
                                                    },
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Pinned & Quick Occasional Shortcuts
                            val recurringNormNames = remember(sortedRecurringPatterns) {
                                sortedRecurringPatterns.map {
                                    LedgerViewModel.normalizePatternText(it.productName.ifBlank { it.reason })
                                }.toSet()
                            }
                            val extraShortcuts = remember(occasionalShortcuts, recurringNormNames) {
                                occasionalShortcuts.filter {
                                    it.isPinned || LedgerViewModel.normalizePatternText(it.label) !in recurringNormNames
                                }
                            }
                            if (extraShortcuts.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Bolt,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "Fijados y recientes",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("occasional_expense_shortcuts_row")
                                    ) {
                                        items(extraShortcuts, key = { it.key }) { shortcut ->
                                            val isSelected = activeRecurringKey == shortcut.key
                                            Surface(
                                                onClick = { applyOccasionalShortcut(shortcut) },
                                                shape = RoundedCornerShape(14.dp),
                                                color = if (isSelected) {
                                                    MaterialTheme.colorScheme.primaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                                                },
                                                border = BorderStroke(
                                                    width = if (isSelected) 1.5.dp else 1.dp,
                                                    color = if (isSelected) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.outlineVariant
                                                    }
                                                ),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("occasional_shortcut_${shortcut.key}")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = resolveExpenseConceptIcon(shortcut.label, shortcut.category),
                                                        contentDescription = null,
                                                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        text = if (shortcut.lastAmount != null) {
                                                            "${shortcut.label} • $${formatPlainInputAmount(shortcut.lastAmount)}"
                                                        } else {
                                                            shortcut.label
                                                        },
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
                                                            modifier = Modifier.size(13.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // Direct Visual Category & Product Selection (Zero nested popups!)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Categoría",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val editableCustomCat = customCategories.firstOrNull {
                                    it.name.equals(selectedCategory, ignoreCase = true) && it.type == TransactionType.EXPENSE.name
                                }
                                if (editableCustomCat != null) {
                                    Surface(
                                        onClick = { onEditCategory(editableCustomCat) },
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = "Editar categoría",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "Editar",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }

                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("expense_category_strip")
                            ) {
                                items(expenseCategories, key = { it.lowercase() }) { catName ->
                                    val isSelected = catName.equals(selectedCategory, ignoreCase = true)
                                    val catProdCount = investmentProducts.count { prod ->
                                        val pCat = prod.category.ifBlank { INVESTMENT_CATEGORY_NAME }
                                        pCat.equals(catName, ignoreCase = true) ||
                                            (catName.equals(INVESTMENT_CATEGORY_NAME, ignoreCase = true) && pCat.equals("Investment", ignoreCase = true))
                                    }
                                    Surface(
                                        onClick = {
                                            selectedCategory = catName
                                            selectedProductId = null
                                            activeRecurringKey = null
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.errorContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                        },
                                        border = BorderStroke(
                                            width = if (isSelected) 1.6.dp else 1.dp,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.error
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant
                                            }
                                        ),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("expense_category_chip_${catName.lowercase()}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                                        ) {
                                            Icon(
                                                imageVector = resolveExpenseConceptIcon(catName, catName),
                                                contentDescription = null,
                                                tint = if (isSelected) {
                                                    MaterialTheme.colorScheme.error
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = if (catProdCount > 0) "$catName ($catProdCount)" else catName,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                color = if (isSelected) {
                                                    MaterialTheme.colorScheme.onErrorContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                                item(key = "add_new_expense_cat") {
                                    Surface(
                                        onClick = onOpenAddCategory,
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("expense_add_category_chip")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Add,
                                                contentDescription = "Nueva categoría",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(17.dp)
                                            )
                                            Text(
                                                text = "Nueva",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }

                            // Inline Product Chips for the chosen category
                            if (categoryFilteredProducts.isNotEmpty() || isInvestment) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "Artículos en $selectedCategory",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("expense_product_strip")
                                    ) {
                                        item(key = "direct_free_amount") {
                                            val isDirect = selectedProductId == null
                                            Surface(
                                                onClick = {
                                                    selectedProductId = null
                                                    quantityText = ""
                                                    requestAmountFocusTrigger = System.currentTimeMillis()
                                                },
                                                shape = RoundedCornerShape(13.dp),
                                                color = if (isDirect) {
                                                    MaterialTheme.colorScheme.primaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                                },
                                                border = BorderStroke(
                                                    width = if (isDirect) 1.5.dp else 1.dp,
                                                    color = if (isDirect) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.outlineVariant
                                                    }
                                                ),
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.SwapHoriz,
                                                        contentDescription = null,
                                                        tint = if (isDirect) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        text = "Monto libre",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = if (isDirect) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }

                                        items(categoryFilteredProducts, key = { it.id }) { prod ->
                                            val isPicked = selectedProductId == prod.id
                                            Surface(
                                                onClick = {
                                                    selectedProductId = prod.id
                                                    quantityText = ""
                                                    activeRecurringKey = null
                                                    requestQtyFocusTrigger = System.currentTimeMillis()
                                                },
                                                shape = RoundedCornerShape(13.dp),
                                                color = if (isPicked) {
                                                    MaterialTheme.colorScheme.primaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.surface
                                                },
                                                border = BorderStroke(
                                                    width = if (isPicked) 1.6.dp else 1.dp,
                                                    color = if (isPicked) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.outlineVariant
                                                    }
                                                ),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("expense_product_chip_${prod.id}")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = resolveExpenseConceptIcon(prod.name, selectedCategory),
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Column {
                                                        Text(
                                                            text = prod.name,
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            maxLines = 1
                                                        )
                                                        Text(
                                                            text = if (prod.isFreeSale) {
                                                                "Monto variable"
                                                            } else {
                                                                "$${LedgerViewModel.formatAmount(prod.pricePerUnit)} / ${translateUnitToSpanish(prod.unit, 1.0)}"
                                                            },
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontFamily = JetBrainsMonoFamily,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        item(key = "add_new_product_in_cat") {
                                            Surface(
                                                onClick = {
                                                    if (onOpenAddProductForCategory != null) {
                                                        onOpenAddProductForCategory(selectedCategory)
                                                    } else {
                                                        onOpenAddProduct()
                                                    }
                                                },
                                                shape = RoundedCornerShape(13.dp),
                                                color = MaterialTheme.colorScheme.surface,
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("expense_add_product_chip")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Inventory2,
                                                        contentDescription = "Nuevo artículo",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        text = "+ Artículo",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.primary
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

                // 5. Focused Entry Card (Catalog Product Calculator OR Direct Amount Form)
                if (selectedProduct != null) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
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
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        Text(
                                            text = if (selectedProduct.isFreeSale) {
                                                "$selectedCategory • Venta libre"
                                            } else {
                                                "$selectedCategory • $${LedgerViewModel.formatAmount(selectedProduct.pricePerUnit)} / ${translateUnitToSpanish(selectedProduct.unit, 1.0)}"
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
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("Libre", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    }
                                    IconButton(onClick = { onEditProduct(selectedProduct) }) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Editar artículo",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(19.dp)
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
                                                    selectedProduct.unit.equals("kilo", ignoreCase = true) -> "Peso (kg)"
                                                selectedProduct.unit.equals("liters", ignoreCase = true) ||
                                                    selectedProduct.unit.equals("litros", ignoreCase = true) -> "Litros (L)"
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
                                            Icon(Icons.Default.Close, contentDescription = "Limpiar cantidad", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                } else null,
                                textStyle = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(quantityFocusRequester)
                                    .testTag("investment_quantity_input")
                            )

                            val quickProductPills = if (selectedProductRecentValues.isNotEmpty()) {
                                selectedProductRecentValues
                            } else if (selectedProduct.isFreeSale) {
                                listOf(100.0, 200.0, 350.0, 500.0)
                            } else {
                                listOf(1.0, 2.0, 3.0, 5.0)
                            }
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                                        onClick = { quantityText = formatPlainInputAmount(valChip) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            if (isRecentFromHistory) {
                                                Icon(
                                                    imageVector = Icons.Default.History,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                            Text(
                                                text = chipLabel,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(15.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = if (selectedProduct.isFreeSale) "Monto Total" else "Total Calculado",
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
                                leadingIcon = { Icon(Icons.Default.Notes, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                } else {
                    // Direct Expense Entry Card
                    val conceptIsPinned = isConceptPinned(customReason)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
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
                                            Icon(Icons.Default.Close, contentDescription = "Limpiar monto", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                } else null,
                                textStyle = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                shape = RoundedCornerShape(15.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(amountFocusRequester)
                                    .testTag("custom_expense_amount_input")
                            )

                            // 1-tap recent & quick-add amount chips
                            val quickDeltas = if (parsedCustomAmount > 0.0) {
                                listOf(50.0, 100.0, 200.0, 500.0)
                            } else {
                                listOf(100.0, 200.0, 300.0, 500.0)
                            }
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(matchingConceptRecentAmounts, key = { "hist_amt_$it" }) { recentAmt ->
                                    Surface(
                                        onClick = { customAmountText = formatPlainInputAmount(recentAmt) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("recent_amount_chip_${formatPlainInputAmount(recentAmt)}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.History,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "$${formatPlainInputAmount(recentAmt)}",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                }
                                items(quickDeltas, key = { "delta_$it" }) { stepVal ->
                                    val isAdditive = parsedCustomAmount > 0.0
                                    Surface(
                                        onClick = {
                                            val next = if (isAdditive) parsedCustomAmount + stepVal else stepVal
                                            customAmountText = formatPlainInputAmount(next)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                        ) {
                                            Text(
                                                text = if (isAdditive) "+$${formatPlainInputAmount(stepVal)}" else "$${formatPlainInputAmount(stepVal)}",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = customReason,
                                onValueChange = {
                                    customReason = it
                                    activeRecurringKey = null
                                },
                                label = { Text("Concepto del gasto") },
                                placeholder = { Text("ej. Gasolina, Queso, Flete, Renta...") },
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
                                                contentDescription = if (conceptIsPinned) "Quitar de fijados" else "Fijar en atajos rápidos",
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
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    items(conceptTypeaheadMatches, key = { "auto_${it.key}" }) { match ->
                                        Surface(
                                            onClick = { applyOccasionalShortcut(match) },
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = resolveExpenseConceptIcon(match.label, match.category),
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.secondary,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Text(
                                                    text = "${match.label} • ${match.category}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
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
                                label = { Text("Notas / Proveedor (Opcional)") },
                                placeholder = { Text("Folio, proveedor o detalle") },
                                leadingIcon = { Icon(Icons.Default.Notes, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("custom_expense_details_input")
                            )
                        }
                    }
                }

                // 6. Payment Status Toggle (Pagado / Pendiente)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isPaidSelected = selectedPaymentStatus == PaymentStatus.PAID
                    Surface(
                        onClick = { selectedPaymentStatus = PaymentStatus.PAID },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isPaidSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        },
                        border = BorderStroke(
                            width = if (isPaidSelected) 1.6.dp else 1.dp,
                            color = if (isPaidSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("expense_status_paid_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = if (isPaidSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Pagado",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isPaidSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (isPaidSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    val isPendingSelected = selectedPaymentStatus == PaymentStatus.PENDING
                    Surface(
                        onClick = { selectedPaymentStatus = PaymentStatus.PENDING },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isPendingSelected) {
                            AmberPendingContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        },
                        border = BorderStroke(
                            width = if (isPendingSelected) 1.6.dp else 1.dp,
                            color = if (isPendingSelected) OnAmberPendingContainer.copy(alpha = 0.75f) else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("expense_status_pending_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.PendingActions,
                                contentDescription = null,
                                tint = if (isPendingSelected) OnAmberPendingContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Pendiente",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isPendingSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (isPendingSelected) OnAmberPendingContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // 7. Auto-Detected Vehicle Selector (Fuel + Car Care / Maintenance)
                val isFuelOnlyExpense = remember(
                    selectedCategory,
                    customReason,
                    selectedProduct?.name,
                    customDetails,
                    investmentDetails,
                    initialFuelVehicle,
                    initialVehicleExpenseIsFuel
                ) {
                    (initialFuelVehicle != null && initialVehicleExpenseIsFuel) || VehicleRecord.isFuelExpense(
                        category = selectedCategory,
                        reason = customReason,
                        productName = selectedProduct?.name.orEmpty(),
                        details = "$customDetails $investmentDetails"
                    )
                }

                val isVehicleExpenseDetected = remember(
                    selectedCategory,
                    customReason,
                    selectedProduct?.name,
                    customDetails,
                    investmentDetails,
                    initialFuelVehicle
                ) {
                    initialFuelVehicle != null || VehicleRecord.isAnyVehicleExpense(
                        category = selectedCategory,
                        reason = customReason,
                        productName = selectedProduct?.name.orEmpty(),
                        details = "$customDetails $investmentDetails"
                    )
                }

                val selectedVehicle = remember(vehicles, selectedVehicleId, isVehicleExpenseDetected) {
                    if (!isVehicleExpenseDetected || vehicles.isEmpty()) {
                        null
                    } else if (vehicles.size == 1) {
                        vehicles.first()
                    } else {
                        vehicles.firstOrNull { it.id == selectedVehicleId }
                    }
                }

                if (isVehicleExpenseDetected && vehicles.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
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
                                    imageVector = if (isFuelOnlyExpense) {
                                        Icons.Default.LocalGasStation
                                    } else {
                                        Icons.Default.DirectionsCar
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (vehicles.size == 1) {
                                        "Auto vinculado: ${vehicles.first().displayTitle}"
                                    } else if (isFuelOnlyExpense) {
                                        "¿A qué auto se carga la gasolina?"
                                    } else {
                                        "¿A qué auto corresponde este gasto?"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            if (vehicles.size > 1) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(vehicles, key = { it.id }) { vehicle ->
                                        val isPicked = selectedVehicleId == vehicle.id
                                        Surface(
                                            onClick = { selectedVehicleId = vehicle.id },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (isPicked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(
                                                width = if (isPicked) 1.5.dp else 1.dp,
                                                color = if (isPicked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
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
                                                    tint = if (isPicked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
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

                // 8. Prominent Save CTA
                val needsMultiVehicleChoice = isVehicleExpenseDetected && vehicles.size > 1 && selectedVehicle == null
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
                        .height(54.dp)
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
                    shape = RoundedCornerShape(16.dp),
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
                    Text(
                        text = buildString {
                            append(if (selectedPaymentStatus == PaymentStatus.PENDING) "Guardar Pendiente" else "Guardar Gasto")
                            if (effectiveTotal > 0.0) {
                                append(" • $${LedgerViewModel.formatAmount(effectiveTotal)}")
                            }
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}

@Composable
private fun DateQuickPill(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        },
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = if (isSelected) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ModeSegmentButton(
    label: String,
    badgeCount: Int,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(13.dp),
        color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surface.copy(alpha = 0f),
        shadowElevation = if (selected) 2.dp else 0.dp,
        border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)) else null,
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (badgeCount > 0) "$label ($badgeCount)" else label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
