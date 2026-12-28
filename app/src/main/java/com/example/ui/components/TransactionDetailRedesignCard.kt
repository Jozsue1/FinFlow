package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.LocalTaxi
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PendingActions
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.CategoryType
import com.example.data.model.LedgerTransaction
import com.example.data.model.PaymentStatus
import com.example.data.model.PointOfSale
import com.example.data.model.SundayConsignmentCalculator
import com.example.data.model.TransactionType
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.OutflowCopper
import com.example.ui.theme.OutflowSlateContainer
import com.example.ui.theme.isDarkThemeActive
import com.example.ui.viewmodel.LedgerViewModel
import java.util.Locale

private data class MovementVisualTheme(
    val badgeLabel: String,
    val titleLabel: String,
    val icon: ImageVector,
    val heroGradient: List<Color>,
    val accentLight: Color,
    val accentDark: Color,
    val chipBgLight: Color,
    val chipBgDark: Color
) {
    fun accent(isDark: Boolean): Color = if (isDark) accentDark else accentLight
    fun chipBg(isDark: Boolean): Color = if (isDark) chipBgDark else chipBgLight
}

private fun resolveMovementVisualTheme(
    transaction: LedgerTransaction,
    isIncome: Boolean,
    isPos: Boolean,
    isInvestment: Boolean
): MovementVisualTheme {
    val combined = "${transaction.category} ${transaction.reason} ${transaction.details}".lowercase(Locale.ROOT)
    return when {
        isIncome && isPos -> MovementVisualTheme(
            badgeLabel = "INGRESO • PUNTO DE VENTA",
            titleLabel = "Venta en Punto",
            icon = Icons.Rounded.Storefront,
            heroGradient = listOf(Color(0xFF065F46), Color(0xFF10B981)),
            accentLight = Color(0xFF047857),
            accentDark = Color(0xFF34D399),
            chipBgLight = Color(0xFFECFDF5),
            chipBgDark = Color(0xFF064E3B)
        )
        isIncome -> MovementVisualTheme(
            badgeLabel = "INGRESO GENERAL",
            titleLabel = "Detalle de Ingreso",
            icon = Icons.AutoMirrored.Rounded.TrendingUp,
            heroGradient = listOf(Color(0xFF15803D), Color(0xFF22C55E)),
            accentLight = Color(0xFF15803D),
            accentDark = Color(0xFF4ADE80),
            chipBgLight = Color(0xFFF0FDF4),
            chipBgDark = Color(0xFF14532D)
        )
        isInvestment -> MovementVisualTheme(
            badgeLabel = "GASTO • INVERSIÓN",
            titleLabel = "Inversión / Insumo",
            icon = Icons.Rounded.Inventory2,
            heroGradient = listOf(Color(0xFFB45309), Color(0xFFF59E0B)),
            accentLight = Color(0xFFB45309),
            accentDark = Color(0xFFFBBF24),
            chipBgLight = Color(0xFFFFFBEB),
            chipBgDark = Color(0xFF451A03)
        )
        combined.contains("taxi") || combined.contains("transporte") || combined.contains("uber") || combined.contains("pasaje") -> MovementVisualTheme(
            badgeLabel = "GASTO • TRANSPORTE",
            titleLabel = "Transporte / Taxi",
            icon = Icons.Rounded.LocalTaxi,
            heroGradient = listOf(Color(0xFF0E7490), Color(0xFF06B6D4)),
            accentLight = Color(0xFF0E7490),
            accentDark = Color(0xFF22D3EE),
            chipBgLight = Color(0xFFECFEFF),
            chipBgDark = Color(0xFF164E63)
        )
        combined.contains("gasolina") || combined.contains("combustible") -> MovementVisualTheme(
            badgeLabel = "GASTO • COMBUSTIBLE",
            titleLabel = "Gasolina / Vehículo",
            icon = Icons.Rounded.LocalGasStation,
            heroGradient = listOf(Color(0xFF1D4ED8), Color(0xFF3B82F6)),
            accentLight = Color(0xFF1D4ED8),
            accentDark = Color(0xFF60A5FA),
            chipBgLight = Color(0xFFEFF6FF),
            chipBgDark = Color(0xFF1E3A8A)
        )
        combined.contains("vehic") || combined.contains("carro") || combined.contains("auto") ||
            combined.contains("camioneta") || combined.contains("moto") || combined.contains("llanta") ||
            combined.contains("aceite") || combined.contains("taller") -> MovementVisualTheme(
            badgeLabel = "GASTO • VEHÍCULO",
            titleLabel = "Mantenimiento Vehicular",
            icon = Icons.Rounded.DirectionsCar,
            heroGradient = listOf(Color(0xFF1E40AF), Color(0xFF3B82F6)),
            accentLight = Color(0xFF1D4ED8),
            accentDark = Color(0xFF60A5FA),
            chipBgLight = Color(0xFFEFF6FF),
            chipBgDark = Color(0xFF1E3A8A)
        )
        combined.contains("nomina") || combined.contains("nómina") || combined.contains("sueldo") ||
            combined.contains("empleado") || combined.contains("personal") -> MovementVisualTheme(
            badgeLabel = "GASTO • NÓMINA",
            titleLabel = "Pago de Nómina",
            icon = Icons.Rounded.Payments,
            heroGradient = listOf(Color(0xFF6D28D9), Color(0xFF8B5CF6)),
            accentLight = Color(0xFF6D28D9),
            accentDark = Color(0xFFA78BFA),
            chipBgLight = Color(0xFFF5F3FF),
            chipBgDark = Color(0xFF2E1065)
        )
        else -> MovementVisualTheme(
            badgeLabel = "GASTO GENERAL",
            titleLabel = "Detalle de Gasto",
            icon = Icons.Rounded.ReceiptLong,
            heroGradient = listOf(Color(0xFFBE123C), Color(0xFFF43F5E)),
            accentLight = Color(0xFFBE123C),
            accentDark = Color(0xFFFB7185),
            chipBgLight = Color(0xFFFFF1F2),
            chipBgDark = Color(0xFF4C0519)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransactionDetailEditDialogRedesigned(
    transaction: LedgerTransaction,
    onDismiss: () -> Unit,
    onSave: (LedgerTransaction) -> Unit,
    onDelete: (LedgerTransaction) -> Unit,
    pointsOfSale: List<PointOfSale> = emptyList(),
    taxiFare: Double = AppOperationalPreferences.currentTaxiFare(),
    existingDayTaxiProvider: ((Long) -> Pair<Int, Double>)? = null,
    onRecordPosTaxi: ((updatedIncomeDraft: LedgerTransaction, taxiAmount: Double) -> Unit)? = null,
    onSendPosReceipt: ((LedgerTransaction) -> Unit)? = null
) {
    val isDark = isDarkThemeActive
    val isIncome = transaction.type.equals(TransactionType.INCOME.name, ignoreCase = true)
    val matchedPos = remember(transaction.id, pointsOfSale) { transaction.findMatchingPos(pointsOfSale) }
    val isPos = if (isIncome) {
        transaction.isPosSaleTransaction(pointsOfSale)
    } else {
        transaction.categoryType == CategoryType.POS.name || transaction.posName.isNotBlank()
    }
    val isFastPosMode = isIncome && isPos
    val isInvestment = transaction.categoryType == CategoryType.INVESTMENT.name ||
        transaction.category.equals("Investment", ignoreCase = true) ||
        transaction.category.equals("Inversión", ignoreCase = true)
    val movementTheme = remember(transaction.id, isIncome, isPos, isInvestment) {
        resolveMovementVisualTheme(transaction, isIncome, isPos, isInvestment)
    }
    val accentColor = movementTheme.accent(isDark)

    val effectivePosUnitPrice = remember(transaction.id, pointsOfSale) {
        transaction.resolvePosUnitPrice(pointsOfSale)
    }
    val isInitiallyConfirmed = transaction.paymentStatus.equals(PaymentStatus.PAID.name, ignoreCase = true)
    var isEditing by remember(transaction.id) { mutableStateOf(!isInitiallyConfirmed) }

    var dateMillis by remember(transaction.id) { mutableStateOf(transaction.dateMillis) }
    var showDatePicker by remember(transaction.id) { mutableStateOf(false) }

    val initialPosBreakdown = remember(transaction.id, effectivePosUnitPrice) {
        transaction.parsePosPieceBreakdown(fallbackUnitPrice = effectivePosUnitPrice)
    }
    var reason by remember(transaction.id) { mutableStateOf(translateUnitsInText(cleanWhatsAppMarker(transaction.reason))) }
    var details by remember(transaction.id) {
        mutableStateOf(
            if (isFastPosMode) initialPosBreakdown.userNotes
            else translateUnitsInText(cleanWhatsAppMarker(transaction.details))
        )
    }
    var amountText by remember(transaction.id) {
        mutableStateOf(
            if (transaction.amount % 1.0 == 0.0) transaction.amount.toLong().toString()
            else transaction.amount.toString()
        )
    }

    var deliveredPiecesText by remember(transaction.id) { mutableStateOf(initialPosBreakdown.deliveredPieces.toString()) }
    var leftoverPiecesText by remember(transaction.id) { mutableStateOf(initialPosBreakdown.leftoverPieces.toString()) }
    var lunchPiecesText by remember(transaction.id) { mutableStateOf(initialPosBreakdown.lunchPieces.toString()) }
    var gorditasSoldText by remember(transaction.id) { mutableStateOf(transaction.gorditasSold.toString()) }
    var deductedExpenseAmount by remember(transaction.id) {
        mutableStateOf(transaction.deductedExpenseAmount.coerceAtLeast(0.0))
    }
    var deductedExpenseText by remember(transaction.id) {
        mutableStateOf(
            if (transaction.deductedExpenseAmount % 1.0 == 0.0) transaction.deductedExpenseAmount.toLong().toString()
            else transaction.deductedExpenseAmount.toString()
        )
    }
    var linkedExpenseReason by remember(transaction.id) { mutableStateOf(transaction.linkedExpenseReason) }
    var showTaxiConfirmDialog by remember(transaction.id) { mutableStateOf(false) }
    var fallbackExtraTaxiCount by remember(transaction.id) { mutableStateOf(0) }

    var paymentStatus by remember(transaction.id) { mutableStateOf(transaction.paymentStatus) }
    var productQuantityText by remember(transaction.id) {
        mutableStateOf(
            if (transaction.productQuantity > 0.0) {
                formatQuantityMax2Decimals(transaction.productQuantity)
            } else {
                "0"
            }
        )
    }
    var showDeleteConfirm by remember(transaction.id) { mutableStateOf(false) }

    // Subtle entrance spring animation for the icon medallion
    var appeared by remember(transaction.id) { mutableStateOf(false) }
    LaunchedEffect(transaction.id) { appeared = true }
    val medallionScale by animateFloatAsState(
        targetValue = if (appeared) 1f else 0.72f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "detail_medallion_scale"
    )

    if (showDatePicker && isEditing) {
        LedgerDatePickerModal(
            initialMillis = dateMillis,
            onDismiss = { showDatePicker = false },
            onDateSelected = { dateMillis = it }
        )
    }

    val fastDelivered = (deliveredPiecesText.toLongOrNull() ?: 0L).coerceAtLeast(0L)
    val fastLeftover = (leftoverPiecesText.toLongOrNull() ?: 0L).coerceAtLeast(0L)
    val fastLunch = (lunchPiecesText.toLongOrNull() ?: 0L).coerceAtLeast(0L)
    val fastSold = (fastDelivered - fastLeftover - fastLunch).coerceAtLeast(0L)

    val liveGorditas = if (isFastPosMode) fastSold else (gorditasSoldText.toLongOrNull() ?: transaction.gorditasSold)
    val liveDeducted = if (isFastPosMode) deductedExpenseAmount.coerceAtLeast(0.0) else (deductedExpenseText.toDoubleOrNull() ?: transaction.deductedExpenseAmount)
    val isSundayConsignment = isPos && SundayConsignmentCalculator.isSunday(dateMillis)
    val liveSundayBreakdown = if (isSundayConsignment) {
        SundayConsignmentCalculator.calculate(
            soldPieces = liveGorditas,
            leftoverPieces = if (isFastPosMode) fastLeftover else initialPosBreakdown.leftoverPieces
        )
    } else {
        null
    }
    val liveGross = when {
        liveSundayBreakdown != null -> liveSundayBreakdown.myProfitAmount
        isPos -> liveGorditas * effectivePosUnitPrice
        else -> amountText.toDoubleOrNull() ?: transaction.amount
    }
    val liveNet = if (isPos) (liveGross - liveDeducted).coerceAtLeast(0.0) else (amountText.toDoubleOrNull() ?: transaction.amount)

    val posDisplayName = transaction.posName
        .ifBlank { matchedPos?.name.orEmpty() }
        .ifBlank { transaction.category }
        .ifBlank { "Punto de Venta" }
    val resolvedPosId = transaction.posId.ifBlank { matchedPos?.id.orEmpty() }
    val isColoniaPos = isFastPosMode && LedgerTransaction.isColoniaPosName(posDisplayName, transaction.posName, transaction.category)
    val (providerTaxiCount, providerTaxiTotal) = if (isColoniaPos && existingDayTaxiProvider != null) {
        existingDayTaxiProvider(dateMillis)
    } else {
        0 to 0.0
    }
    val dayTaxiCount = if (existingDayTaxiProvider != null) providerTaxiCount else fallbackExtraTaxiCount
    val dayTaxiTotal = if (existingDayTaxiProvider != null) providerTaxiTotal else (fallbackExtraTaxiCount * taxiFare)

    val livePosAutoDescription = LedgerTransaction.formatPosDetailsTag(
        deliveredPieces = fastDelivered,
        leftoverPieces = fastLeftover,
        lunchPieces = fastLunch,
        soldPieces = fastSold,
        extraNotes = details.trim(),
        deductedExpenseAmount = liveDeducted,
        deductedExpenseReason = if (liveDeducted > 0.009) linkedExpenseReason.trim() else "",
        sundaySupplierAmount = liveSundayBreakdown?.supplierPayableAmount ?: 0.0
    )

    val posSellProgressTarget = if (fastDelivered > 0L) {
        (fastSold.toFloat() / fastDelivered.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val animatedPosProgress by animateFloatAsState(
        targetValue = if (appeared) posSellProgressTarget else 0f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessLow),
        label = "detail_pos_progress"
    )

    fun buildFastPosDraft(): LedgerTransaction {
        val taggedDetails = livePosAutoDescription
        val finalDetails = if (transaction.isFromWhatsApp && !taggedDetails.contains("[WhatsApp]", ignoreCase = true)) {
            "[WhatsApp] $taggedDetails"
        } else {
            taggedDetails
        }
        return transaction.copy(
            dateMillis = dateMillis,
            category = transaction.category.ifBlank { posDisplayName },
            categoryType = CategoryType.POS.name,
            amount = liveNet,
            grossAmount = liveGross,
            deductedExpenseAmount = liveDeducted,
            gorditasSold = fastSold,
            posId = resolvedPosId,
            posName = posDisplayName,
            posUnitPrice = effectivePosUnitPrice,
            linkedExpenseReason = if (liveDeducted > 0.009) linkedExpenseReason.trim() else "",
            paymentStatus = paymentStatus,
            reason = "Venta PV: $posDisplayName ($fastSold pz)",
            details = finalDetails.take(500)
        )
    }

    if (showTaxiConfirmDialog) {
        val alreadyRegistered = dayTaxiCount > 0
        AlertDialog(
            onDismissRequest = { showTaxiConfirmDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.LocalTaxi,
                    contentDescription = "Taxi",
                    tint = Color(0xFF0891B2)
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
                        "Ya existe $dayTaxiCount registro de taxi ($${LedgerViewModel.formatAmount(dayTaxiTotal)}). ¿Registrar uno nuevo de $${LedgerViewModel.formatAmount(taxiFare)}?"
                    } else {
                        "Se registrará $${LedgerViewModel.formatAmount(taxiFare)} en Transporte para $posDisplayName."
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val draftBeforeTaxi = buildFastPosDraft()
                        val nextDeducted = (deductedExpenseAmount + taxiFare).coerceAtLeast(0.0)
                        if (onRecordPosTaxi != null) {
                            onRecordPosTaxi(draftBeforeTaxi, taxiFare)
                            deductedExpenseAmount = nextDeducted
                            deductedExpenseText = if (nextDeducted % 1.0 == 0.0) nextDeducted.toLong().toString() else nextDeducted.toString()
                            linkedExpenseReason = "Taxi"
                            if (existingDayTaxiProvider == null) {
                                fallbackExtraTaxiCount += 1
                            }
                        } else {
                            deductedExpenseAmount = nextDeducted
                            deductedExpenseText = if (nextDeducted % 1.0 == 0.0) nextDeducted.toLong().toString() else nextDeducted.toString()
                            linkedExpenseReason = "Taxi"
                            fallbackExtraTaxiCount += 1
                        }
                        showTaxiConfirmDialog = false
                    },
                    modifier = Modifier.testTag("confirm_pos_taxi_dialog_button")
                ) {
                    Text(
                        text = if (alreadyRegistered) "Registrar nuevo" else "Confirmar",
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showTaxiConfirmDialog = false },
                    modifier = Modifier.testTag("cancel_pos_taxi_dialog_button")
                ) {
                    Text("Cancelar")
                }
            }
        )
    }

    val primaryConceptTitle = when {
        isPos && posDisplayName.isNotBlank() -> posDisplayName
        isInvestment && transaction.productName.isNotBlank() -> transaction.productName
        reason.isNotBlank() -> reason
        transaction.category.isNotBlank() -> transaction.category
        else -> if (isIncome) "Ingreso" else "Gasto"
    }

    SafeModalDialog(
        onDismissRequest = onDismiss,
        maxWidth = if (isFastPosMode || !isEditing) 460.dp else 560.dp
    ) { maxAvailableHeight ->
        KeyboardDismissOnBackHandler()
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxAvailableHeight)
                .testTag("transaction_detail_dialog_card"),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 12.dp),
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.25f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // =============================================================
                // MODERN COLORED HERO BANNER (Adapts to Movement Type)
                // =============================================================
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(movementTheme.heroGradient))
                        .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 18.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Top Row: Icon Medallion + Badges + 48dp Close Button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(top = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color.White.copy(alpha = 0.20f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.30f)),
                                    modifier = Modifier
                                        .size(48.dp)
                                        .scale(medallionScale)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = movementTheme.icon,
                                            contentDescription = movementTheme.titleLabel,
                                            tint = Color.White,
                                            modifier = Modifier.size(25.dp)
                                        )
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color.White.copy(alpha = 0.22f)
                                        ) {
                                            Text(
                                                text = movementTheme.badgeLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                letterSpacing = 0.6.sp,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        if (transaction.isFromWhatsApp) {
                                            WhatsAppOriginBadge(
                                                showLabel = false,
                                                modifier = Modifier.testTag("dialog_whatsapp_badge_${transaction.id}")
                                            )
                                        }
                                    }
                                    Text(
                                        text = primaryConceptTitle,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("close_pos_detail_dialog_button")
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.18f),
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Cerrar",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Hero Amount Readout & Live Breakdown
                        val displayedHeroAmount = if (isEditing) liveNet else transaction.amount
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = when {
                                        isFastPosMode && isSundayConsignment -> "MI GANANCIA (INGRESO)"
                                        isFastPosMode -> "TOTAL REAL NETO"
                                        isIncome -> "MONTO DEL INGRESO"
                                        else -> "MONTO DEL GASTO"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                    color = Color.White.copy(alpha = 0.78f)
                                )
                                Text(
                                    text = "${if (isIncome) "+" else "-"}$${LedgerViewModel.formatAmount(displayedHeroAmount)}",
                                    style = MaterialTheme.typography.headlineLarge.copy(
                                        fontSize = 34.sp,
                                        letterSpacing = (-0.8).sp
                                    ),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    modifier = Modifier.testTag("pos_live_net_total_text")
                                )
                                if (isFastPosMode) {
                                    val mathText = buildString {
                                        val soldNow = if (isEditing) fastSold else initialPosBreakdown.soldPieces
                                        if (isSundayConsignment) {
                                            append("$soldNow pz × $8 gan")
                                        } else {
                                            append("$soldNow pz × $${LedgerViewModel.formatAmount(effectivePosUnitPrice)}")
                                        }
                                        val dedNow = if (isEditing) liveDeducted else transaction.deductedExpenseAmount
                                        if (dedNow > 0.0) {
                                            append("  -$${LedgerViewModel.formatAmount(dedNow)}")
                                        }
                                    }
                                    Text(
                                        text = mathText,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFamily,
                                        color = Color.White.copy(alpha = 0.88f),
                                        modifier = Modifier.testTag("pos_live_math_text")
                                    )
                                }
                            }

                            // Status Pill inside Hero
                            val currentStatusPaid = (if (isEditing) paymentStatus else transaction.paymentStatus)
                                .equals(PaymentStatus.PAID.name, ignoreCase = true)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White.copy(alpha = 0.20f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.30f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = when {
                                            currentStatusPaid && isFastPosMode -> Icons.Rounded.Lock
                                            currentStatusPaid -> Icons.Rounded.Verified
                                            else -> Icons.Rounded.PendingActions
                                        },
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = when {
                                            currentStatusPaid && isIncome -> "Confirmado"
                                            currentStatusPaid -> "Pagado"
                                            else -> "Pendiente"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        // Animated sales progress bar for POS Incomes
                        if (isFastPosMode && fastDelivered > 0L) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(end = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Avance de venta ($fastSold / $fastDelivered pz)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.86f),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${(animatedPosProgress * 100f).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFamily,
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { animatedPosProgress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                    color = Color.White,
                                    trackColor = Color.White.copy(alpha = 0.25f)
                                )
                            }
                        }
                    }
                }

                // =============================================================
                // BODY: ANIMATED SWITCH BETWEEN READ-ONLY SUMMARY & EDIT MODE
                // =============================================================
                AnimatedContent(
                    targetState = isEditing,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "detail_edit_mode_switch"
                ) { editMode ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (!editMode) {
                            // -------------------------------------------------
                            // MODERN READ-ONLY DETAIL SUMMARY
                            // -------------------------------------------------
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.28f else 0.42f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    ModernDetailInfoRow(
                                        icon = Icons.Rounded.CalendarToday,
                                        iconTint = accentColor,
                                        label = "Fecha",
                                        value = formatShortDate(dateMillis)
                                    )

                                    if (isFastPosMode) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                                        ModernDetailInfoRow(
                                            icon = Icons.Rounded.ShoppingBag,
                                            iconTint = accentColor,
                                            label = "Entregadas",
                                            value = "${initialPosBreakdown.deliveredPieces} pz"
                                        )
                                        ModernDetailInfoRow(
                                            icon = Icons.Rounded.CheckCircle,
                                            iconTint = Color(0xFF10B981),
                                            label = "Vendidas",
                                            value = "${initialPosBreakdown.soldPieces} pz ($${LedgerViewModel.formatAmount(effectivePosUnitPrice)} c/u)"
                                        )
                                        if (initialPosBreakdown.lunchPieces > 0L) {
                                            ModernDetailInfoRow(
                                                icon = Icons.Rounded.Restaurant,
                                                iconTint = Color(0xFFD97706),
                                                label = "Almuerzo",
                                                value = "${initialPosBreakdown.lunchPieces} pz"
                                            )
                                        }
                                        if (initialPosBreakdown.leftoverPieces > 0L) {
                                            ModernDetailInfoRow(
                                                icon = Icons.Rounded.Inventory2,
                                                iconTint = Color(0xFFD97706),
                                                label = "Quedaron",
                                                value = "${initialPosBreakdown.leftoverPieces} pz"
                                            )
                                        }
                                        if (transaction.deductedExpenseAmount > 0.0) {
                                            ModernDetailInfoRow(
                                                icon = Icons.Rounded.LocalOffer,
                                                iconTint = OutflowCopper,
                                                label = transaction.linkedExpenseReason.ifBlank { "Descuento" },
                                                value = "-$${LedgerViewModel.formatAmount(transaction.deductedExpenseAmount)}",
                                                valueColor = OutflowCopper
                                            )
                                        }
                                    } else if (isInvestment && transaction.productName.isNotBlank()) {
                                        val unitSpanish = translateUnitToSpanish(
                                            rawUnit = transaction.productUnit.ifBlank { "unidades" },
                                            quantity = transaction.productQuantity
                                        )
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                                        ModernDetailInfoRow(
                                            icon = Icons.Rounded.Category,
                                            iconTint = accentColor,
                                            label = "Categoría",
                                            value = transaction.category.ifBlank { "Inversión" }
                                        )
                                        if (transaction.productQuantity > 0.0) {
                                            ModernDetailInfoRow(
                                                icon = Icons.Rounded.Inventory2,
                                                iconTint = accentColor,
                                                label = "Cantidad",
                                                value = "$productQuantityText $unitSpanish ($${LedgerViewModel.formatAmount(transaction.productUnitPrice)} c/u)"
                                            )
                                        }
                                    } else if (transaction.category.isNotBlank()) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                                        ModernDetailInfoRow(
                                            icon = Icons.Rounded.Category,
                                            iconTint = accentColor,
                                            label = "Categoría",
                                            value = transaction.category
                                        )
                                    }

                                    if (!isFastPosMode && reason.isNotBlank() && !reason.equals(primaryConceptTitle, ignoreCase = true)) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                                        ModernDetailInfoRow(
                                            icon = Icons.Rounded.ReceiptLong,
                                            iconTint = accentColor,
                                            label = "Concepto",
                                            value = reason
                                        )
                                    }

                                    if (details.isNotBlank()) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                                        ModernDetailInfoRow(
                                            icon = Icons.Rounded.Notes,
                                            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            label = "Notas",
                                            value = details
                                        )
                                    }
                                }
                            }

                            if (isFastPosMode && isSundayConsignment) {
                                PosSundayConsignmentCard(
                                    soldPieces = initialPosBreakdown.soldPieces,
                                    leftoverPieces = initialPosBreakdown.leftoverPieces
                                )
                            }

                            if (isFastPosMode) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = movementTheme.chipBg(isDark),
                                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.3f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = accentColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Ingreso confirmado: el punto de venta está bloqueado para ediciones. Toca Editar si necesitas modificar o desbloquear.",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = accentColor
                                        )
                                    }
                                }
                            }

                            if (isFastPosMode && onSendPosReceipt != null) {
                                OutlinedButton(
                                    onClick = { onSendPosReceipt(transaction) },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (isDark) Color(0xFF143524) else Color(0xFFECFDF5),
                                        contentColor = if (isDark) Color(0xFF4ADE80) else Color(0xFF15803D)
                                    ),
                                    border = BorderStroke(
                                        1.2.dp,
                                        if (isDark) Color(0xFF22C55E).copy(alpha = 0.55f) else Color(0xFF16A34A).copy(alpha = 0.45f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("detail_send_pos_receipt_button")
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_whatsapp),
                                        contentDescription = "Enviar comprobante",
                                        tint = Color.Unspecified,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Enviar comprobante",
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }

                            // Action Footer (Delete / Edit / Close)
                            DeleteOrActionFooter(
                                showDeleteConfirm = showDeleteConfirm,
                                onConfirmDelete = {
                                    onDelete(transaction)
                                    onDismiss()
                                },
                                onCancelDelete = { showDeleteConfirm = false }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = { showDeleteConfirm = true },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f)),
                                        shape = RoundedCornerShape(14.dp),
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("delete_dialog_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = "Eliminar",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = { isEditing = true },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = accentColor),
                                        border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.7f)),
                                        shape = RoundedCornerShape(14.dp),
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("edit_readonly_dialog_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = "Editar",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Button(
                                        onClick = onDismiss,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = accentColor,
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(14.dp),
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("close_readonly_dialog_button")
                                    ) {
                                        Text(
                                            text = "Cerrar",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        } else if (isFastPosMode) {
                            // -------------------------------------------------
                            // MODERN FAST POS INCOME EDIT FORM
                            // -------------------------------------------------
                            DateAndStatusSelectorSection(
                                dateMillis = dateMillis,
                                paymentStatus = paymentStatus,
                                isIncome = true,
                                isPos = true,
                                accentColor = accentColor,
                                isDark = isDark,
                                onOpenDatePicker = { showDatePicker = true },
                                onSelectStatus = { paymentStatus = it }
                            )

                            // Animated confirmation lock helper when Admin selects Confirmado
                            AnimatedVisibility(
                                visible = paymentStatus == PaymentStatus.PAID.name,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically()
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = movementTheme.chipBg(isDark),
                                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = accentColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Al guardar como Confirmado, el punto de venta $posDisplayName quedará bloqueado para modificaciones hoy.",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = accentColor
                                        )
                                    }
                                }
                            }

                            // Steppers Card
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.25f else 0.38f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    RedesignPosStepperRow(
                                        label = "Entregadas",
                                        valueText = deliveredPiecesText,
                                        onValueChange = { deliveredPiecesText = it.filter(Char::isDigit).take(5) },
                                        onDelta = { delta ->
                                            deliveredPiecesText = (fastDelivered + delta).coerceAtLeast(0L).toString()
                                        },
                                        accentColor = accentColor,
                                        testTagPrefix = "pos_delivered"
                                    )

                                    RedesignPosStepperRow(
                                        label = "Quedaron",
                                        valueText = leftoverPiecesText,
                                        onValueChange = { leftoverPiecesText = it.filter(Char::isDigit).take(5) },
                                        onDelta = { delta ->
                                            leftoverPiecesText = (fastLeftover + delta).coerceAtLeast(0L).toString()
                                        },
                                        accentColor = Color(0xFFD97706),
                                        testTagPrefix = "pos_leftover"
                                    )

                                    RedesignPosStepperRow(
                                        label = "Almuerzo",
                                        valueText = lunchPiecesText,
                                        onValueChange = { lunchPiecesText = it.filter(Char::isDigit).take(4) },
                                        onDelta = { delta ->
                                            lunchPiecesText = (fastLunch + delta).coerceAtLeast(0L).toString()
                                        },
                                        accentColor = Color(0xFF6366F1),
                                        quickValues = listOf(0L, 1L, 2L),
                                        testTagPrefix = "pos_lunch"
                                    )

                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Vendidas calculadas",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = movementTheme.chipBg(isDark)
                                        ) {
                                            Text(
                                                text = "$fastSold pz",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = accentColor,
                                                modifier = Modifier
                                                    .padding(horizontal = 12.dp, vertical = 5.dp)
                                                    .testTag("pos_sold_pieces_badge")
                                            )
                                        }
                                    }
                                }
                            }

                            if (isSundayConsignment) {
                                PosSundayConsignmentCard(
                                    soldPieces = fastSold,
                                    leftoverPieces = fastLeftover
                                )
                            }

                            if (isColoniaPos) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = { showTaxiConfirmDialog = true },
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.2.dp, Color(0xFF0891B2).copy(alpha = 0.65f)),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = Color(0xFF0891B2).copy(alpha = if (isDark) 0.18f else 0.08f),
                                            contentColor = if (isDark) Color(0xFF22D3EE) else Color(0xFF0E7490)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("pos_colonia_taxi_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.LocalTaxi,
                                            contentDescription = "Taxi",
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Taxi $${LedgerViewModel.formatAmount(taxiFare)}",
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1
                                        )
                                        if (dayTaxiCount > 0) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                shape = CircleShape,
                                                color = Color(0xFF0891B2)
                                            ) {
                                                Text(
                                                    text = "$dayTaxiCount",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }

                                    if (liveDeducted > 0.0) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = OutflowSlateContainer,
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(horizontal = 12.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "-$${LedgerViewModel.formatAmount(liveDeducted)}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    color = OutflowCopper
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Expense deduction inputs
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = deductedExpenseText,
                                    onValueChange = { raw ->
                                        val filtered = raw.filter { it.isDigit() || it == '.' }
                                        deductedExpenseText = filtered
                                        deductedExpenseAmount = (filtered.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                                    },
                                    label = { Text("Gasto ($)") },
                                    placeholder = { Text("0") },
                                    prefix = { Text("-$") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(0.9f)
                                        .testTag("pos_fast_deducted_amount_input")
                                )

                                OutlinedTextField(
                                    value = linkedExpenseReason,
                                    onValueChange = { linkedExpenseReason = it },
                                    label = { Text("Motivo gasto") },
                                    placeholder = { Text("Ej. Taxi") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1.1f)
                                        .testTag("pos_fast_deducted_reason_input")
                                )
                            }

                            // Auto-generated description preview
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Descripción automática",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = accentColor
                                    )
                                    Text(
                                        text = livePosAutoDescription,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.testTag("pos_auto_description_preview")
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = details,
                                onValueChange = { details = it },
                                label = { Text("Notas adicionales") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("edit_details_input")
                            )

                            if (onSendPosReceipt != null) {
                                OutlinedButton(
                                    onClick = { onSendPosReceipt(buildFastPosDraft()) },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (isDark) Color(0xFF143524) else Color(0xFFECFDF5),
                                        contentColor = if (isDark) Color(0xFF4ADE80) else Color(0xFF15803D)
                                    ),
                                    border = BorderStroke(
                                        1.2.dp,
                                        if (isDark) Color(0xFF22C55E).copy(alpha = 0.55f) else Color(0xFF16A34A).copy(alpha = 0.45f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("detail_send_pos_receipt_button")
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_whatsapp),
                                        contentDescription = "Enviar comprobante",
                                        tint = Color.Unspecified,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Enviar comprobante", fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }

                            DeleteOrActionFooter(
                                showDeleteConfirm = showDeleteConfirm,
                                onConfirmDelete = {
                                    onDelete(transaction)
                                    onDismiss()
                                },
                                onCancelDelete = { showDeleteConfirm = false }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = { showDeleteConfirm = true },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f)),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(0.9f)
                                            .height(48.dp)
                                            .testTag("delete_dialog_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Eliminar",
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Eliminar", fontWeight = FontWeight.Bold, maxLines = 1)
                                    }

                                    Button(
                                        onClick = {
                                            onSave(buildFastPosDraft())
                                            onDismiss()
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = accentColor,
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1.25f)
                                            .height(48.dp)
                                            .testTag("save_edit_dialog_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Save,
                                            contentDescription = "Guardar",
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (paymentStatus == PaymentStatus.PAID.name) "Guardar y confirmar" else "Guardar",
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        } else {
                            // -------------------------------------------------
                            // MODERN GENERAL INCOME / EXPENSE / INVESTMENT EDIT FORM
                            // -------------------------------------------------
                            DateAndStatusSelectorSection(
                                dateMillis = dateMillis,
                                paymentStatus = paymentStatus,
                                isIncome = isIncome,
                                isPos = false,
                                accentColor = accentColor,
                                isDark = isDark,
                                onOpenDatePicker = { showDatePicker = true },
                                onSelectStatus = { paymentStatus = it }
                            )

                            if (isInvestment && transaction.productName.isNotBlank()) {
                                val unitSpanish = translateUnitToSpanish(transaction.productUnit)
                                OutlinedTextField(
                                    value = productQuantityText,
                                    onValueChange = {
                                        productQuantityText = it
                                        val qty = it.toDoubleOrNull() ?: 0.0
                                        val total = qty * transaction.productUnitPrice
                                        amountText = if (total % 1.0 == 0.0) total.toLong().toString() else total.toString()
                                    },
                                    label = { Text("Cantidad ($unitSpanish)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = amountText,
                                    onValueChange = { amountText = it },
                                    label = { Text("Monto ($)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(0.95f)
                                        .testTag("edit_amount_input")
                                )

                                OutlinedTextField(
                                    value = reason,
                                    onValueChange = { reason = it },
                                    label = { Text("Concepto o motivo") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1.35f)
                                        .testTag("edit_reason_input")
                                )
                            }

                            OutlinedTextField(
                                value = details,
                                onValueChange = { details = it },
                                label = { Text("Detalles u observaciones") },
                                minLines = 2,
                                maxLines = 4,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("edit_details_input")
                            )

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                            DeleteOrActionFooter(
                                showDeleteConfirm = showDeleteConfirm,
                                onConfirmDelete = {
                                    onDelete(transaction)
                                    onDismiss()
                                },
                                onCancelDelete = { showDeleteConfirm = false }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = { showDeleteConfirm = true },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f)),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("delete_dialog_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = null,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Eliminar", fontWeight = FontWeight.Bold, maxLines = 1)
                                    }

                                    Button(
                                        onClick = {
                                            val parsedAmt = amountText.toDoubleOrNull() ?: transaction.amount
                                            val parsedGorditas = (gorditasSoldText.toLongOrNull() ?: transaction.gorditasSold).coerceAtLeast(0L)
                                            val parsedDeducted = (deductedExpenseText.toDoubleOrNull() ?: transaction.deductedExpenseAmount).coerceAtLeast(0.0)
                                            val parsedProductQty = roundQuantity2Decimals(
                                                (productQuantityText.toDoubleOrNull() ?: transaction.productQuantity).coerceAtLeast(0.0)
                                            )
                                            val fallbackSunday = if (isPos && SundayConsignmentCalculator.isSunday(dateMillis)) {
                                                SundayConsignmentCalculator.calculate(
                                                    soldPieces = parsedGorditas,
                                                    leftoverPieces = initialPosBreakdown.leftoverPieces
                                                )
                                            } else {
                                                null
                                            }
                                            val gross = fallbackSunday?.myProfitAmount
                                                ?: if (isPos) (parsedGorditas * effectivePosUnitPrice) else parsedAmt
                                            val net = if (isPos) (gross - parsedDeducted).coerceAtLeast(0.0) else parsedAmt
                                            val trimmedDetails = details.trim()
                                            val cleanExpenseReason = if (isPos && parsedDeducted > 0.009) linkedExpenseReason.trim() else ""
                                            val resolvedDetails = if (isPos) {
                                                val updatedDelivered = (parsedGorditas + initialPosBreakdown.leftoverPieces + initialPosBreakdown.lunchPieces)
                                                    .coerceAtLeast(parsedGorditas)
                                                LedgerTransaction.formatPosDetailsTag(
                                                    deliveredPieces = updatedDelivered,
                                                    leftoverPieces = initialPosBreakdown.leftoverPieces,
                                                    lunchPieces = initialPosBreakdown.lunchPieces,
                                                    soldPieces = parsedGorditas,
                                                    extraNotes = trimmedDetails,
                                                    deductedExpenseAmount = parsedDeducted,
                                                    deductedExpenseReason = cleanExpenseReason,
                                                    sundaySupplierAmount = fallbackSunday?.supplierPayableAmount ?: 0.0
                                                )
                                            } else {
                                                trimmedDetails
                                            }
                                            val finalDetails = if (transaction.isFromWhatsApp && !resolvedDetails.contains("[WhatsApp]", ignoreCase = true)) {
                                                if (resolvedDetails.isBlank()) "[WhatsApp]" else "[WhatsApp] $resolvedDetails"
                                            } else {
                                                resolvedDetails
                                            }
                                            val resolvedReason = if (isPos) {
                                                "Venta PV: $posDisplayName ($parsedGorditas pz)"
                                            } else {
                                                reason.trim()
                                            }

                                            val updated = transaction.copy(
                                                dateMillis = dateMillis,
                                                categoryType = if (isPos) CategoryType.POS.name else if (isInvestment) CategoryType.INVESTMENT.name else transaction.categoryType.ifBlank { CategoryType.CUSTOM.name },
                                                amount = net,
                                                grossAmount = gross,
                                                deductedExpenseAmount = if (isPos) parsedDeducted else 0.0,
                                                gorditasSold = parsedGorditas,
                                                linkedExpenseReason = cleanExpenseReason,
                                                paymentStatus = paymentStatus,
                                                productQuantity = parsedProductQty,
                                                reason = resolvedReason.take(200),
                                                details = finalDetails.take(500)
                                            )
                                            onSave(updated)
                                            onDismiss()
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = accentColor,
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("save_edit_dialog_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Save,
                                            contentDescription = null,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Guardar", fontWeight = FontWeight.Bold, maxLines = 1)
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
private fun DateAndStatusSelectorSection(
    dateMillis: Long,
    paymentStatus: String,
    isIncome: Boolean,
    isPos: Boolean,
    accentColor: Color,
    isDark: Boolean,
    onOpenDatePicker: () -> Unit,
    onSelectStatus: (String) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            onClick = onOpenDatePicker,
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .testTag("pos_detail_date_button")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarToday,
                        contentDescription = "Fecha",
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Fecha del movimiento",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatShortDate(dateMillis),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Text(
                    text = "Cambiar",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
            }
        }

        // Modern 2-pill Status Selector (>= 48.dp height)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val isPaidSelected = paymentStatus == PaymentStatus.PAID.name
            val isPendingSelected = paymentStatus == PaymentStatus.PENDING.name
            val amberColor = if (isDark) Color(0xFFFBBF24) else Color(0xFFB45309)

            Surface(
                onClick = { onSelectStatus(PaymentStatus.PAID.name) },
                shape = RoundedCornerShape(14.dp),
                color = if (isPaidSelected) accentColor else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                border = BorderStroke(
                    width = if (isPaidSelected) 1.5.dp else 1.dp,
                    color = if (isPaidSelected) accentColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("edit_status_chip_paid")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isPos) Icons.Rounded.Lock else Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = if (isPaidSelected) Color.White else accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isIncome) "Confirmado" else "Pagado",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isPaidSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }

            Surface(
                onClick = { onSelectStatus(PaymentStatus.PENDING.name) },
                shape = RoundedCornerShape(14.dp),
                color = if (isPendingSelected) amberColor.copy(alpha = if (isDark) 0.25f else 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                border = BorderStroke(
                    width = if (isPendingSelected) 1.5.dp else 1.dp,
                    color = if (isPendingSelected) amberColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("edit_status_chip_pending")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PendingActions,
                        contentDescription = null,
                        tint = if (isPendingSelected) amberColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Pendiente",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isPendingSelected) amberColor else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun ModernDetailInfoRow(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = iconTint.copy(alpha = 0.14f),
            modifier = Modifier.size(32.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.58f)
        )
    }
}

@Composable
private fun DeleteOrActionFooter(
    showDeleteConfirm: Boolean,
    onConfirmDelete: () -> Unit,
    onCancelDelete: () -> Unit,
    content: @Composable () -> Unit
) {
    AnimatedContent(
        targetState = showDeleteConfirm,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "delete_confirm_footer"
    ) { confirming ->
        if (confirming) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "¿Eliminar este registro permanentemente?",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onCancelDelete,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Cancelar", fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = onConfirmDelete,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("confirm_delete_button")
                        ) {
                            Text("Sí, eliminar", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            content()
        }
    }
}

@Composable
private fun RedesignPosStepperRow(
    label: String,
    valueText: String,
    onValueChange: (String) -> Unit,
    onDelta: (Long) -> Unit,
    accentColor: Color,
    quickValues: List<Long> = emptyList(),
    testTagPrefix: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (quickValues.isNotEmpty()) {
                val currentLong = valueText.toLongOrNull() ?: 0L
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    quickValues.forEach { preset ->
                        val selected = currentLong == preset
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) accentColor else MaterialTheme.colorScheme.surface)
                                .clickable { onValueChange(preset.toString()) }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .testTag("${testTagPrefix}_quick_$preset")
                        ) {
                            Text(
                                text = "$preset",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = { onDelta(-1L) },
                modifier = Modifier.testTag("${testTagPrefix}_minus_button")
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = "Restar 1 a $label",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = valueText,
                onValueChange = onValueChange,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                textStyle = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .width(74.dp)
                    .testTag("${testTagPrefix}_input")
            )

            IconButton(
                onClick = { onDelta(1L) },
                modifier = Modifier.testTag("${testTagPrefix}_plus_button")
            ) {
                Surface(
                    shape = CircleShape,
                    color = accentColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Sumar 1 a $label",
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
