package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.model.LedgerTransaction
import com.example.data.model.SuautoStatementCatalog
import com.example.data.model.VehicleRecord
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFinFlowThemePreset
import com.example.ui.viewmodel.LedgerDashboardData
import com.example.ui.viewmodel.LedgerViewModel
import com.example.ui.viewmodel.PaymentPlanUiModel
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale

data class LinkablePlanGroupOption(
    val groupId: String,
    val label: String,
    val count: Int
)

@Composable
fun VehiclesScreen(
    vehicles: List<VehicleRecord>,
    data: LedgerDashboardData,
    onSaveVehicle: (VehicleRecord) -> Unit,
    onRefreshVehiclePhoto: (VehicleRecord) -> Unit,
    onDeleteVehicle: (String) -> Unit,
    onOpenFuelExpenseForVehicle: (VehicleRecord) -> Unit,
    onOpenVehicleExpenseForVehicle: (VehicleRecord) -> Unit = onOpenFuelExpenseForVehicle,
    onOpenPaymentPlanDetail: (String) -> Unit,
    onSelectTransaction: (LedgerTransaction) -> Unit,
    onSyncSuautoStatement: () -> Unit = {},
    onDetailVisibilityChanged: (Boolean) -> Unit = {}
) {
    var selectedVehicleId by rememberSaveable { mutableStateOf<String?>(null) }
    var showAddVehicleDialog by rememberSaveable { mutableStateOf(false) }
    var editingVehicle by remember { mutableStateOf<VehicleRecord?>(null) }
    var deletingVehicle by remember { mutableStateOf<VehicleRecord?>(null) }

    val selectedVehicle = remember(vehicles, selectedVehicleId) {
        selectedVehicleId?.let { id -> vehicles.firstOrNull { it.id == id } }
    }

    LaunchedEffect(selectedVehicle) {
        onDetailVisibilityChanged(selectedVehicle != null)
        if (selectedVehicleId != null && selectedVehicle == null) {
            selectedVehicleId = null
        }
    }

    BackHandler(enabled = selectedVehicle != null) {
        selectedVehicleId = null
    }

    val allPlans = remember(data.paymentPlans, data.completedPaymentPlans) {
        (data.paymentPlans + data.completedPaymentPlans).distinctBy { it.plan.id }
    }

    val linkablePlanGroups = remember(allPlans) {
        allPlans
            .groupBy { planUi -> planUi.plan.groupId.ifBlank { planUi.plan.name.trim().lowercase() } }
            .map { (groupKey, items) ->
                val sample = items.first().plan
                val actualGroupId = sample.groupId.ifBlank { sample.id }
                LinkablePlanGroupOption(
                    groupId = actualGroupId,
                    label = sample.name.trim().ifBlank { sample.displayLabel },
                    count = items.size
                )
            }
            .sortedByDescending { it.count }
    }

    AnimatedContent(
        targetState = selectedVehicle,
        transitionSpec = {
            if (targetState != null) {
                (slideInHorizontally { it / 3 } + fadeIn()) togetherWith
                    (slideOutHorizontally { -it / 4 } + fadeOut())
            } else {
                (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith
                    (slideOutHorizontally { it / 4 } + fadeOut())
            }
        },
        label = "vehicles_screen_transition"
    ) { detailVehicle ->
        if (detailVehicle != null) {
            VehicleDetailDashboard(
                vehicle = detailVehicle,
                totalVehicleCount = vehicles.size,
                allPlans = allPlans,
                allExpenses = data.expenseTransactions,
                onBack = { selectedVehicleId = null },
                onEditVehicle = { editingVehicle = detailVehicle },
                onRefreshPhoto = { onRefreshVehiclePhoto(detailVehicle) },
                onDeleteVehicle = { deletingVehicle = detailVehicle },
                onAddFuelLoad = { onOpenFuelExpenseForVehicle(detailVehicle) },
                onAddVehicleExpense = { onOpenVehicleExpenseForVehicle(detailVehicle) },
                onOpenPaymentPlan = onOpenPaymentPlanDetail,
                onSelectFuelTransaction = onSelectTransaction,
                onSyncSuautoStatement = onSyncSuautoStatement
            )
        } else {
            VehiclesGarageList(
                vehicles = vehicles,
                allPlans = allPlans,
                allExpenses = data.expenseTransactions,
                onSelectVehicle = { selectedVehicleId = it.id },
                onAddVehicle = { showAddVehicleDialog = true }
            )
        }
    }

    if (showAddVehicleDialog || editingVehicle != null) {
        AddEditVehicleDialog(
            initialVehicle = editingVehicle,
            linkablePlanGroups = linkablePlanGroups,
            onDismiss = {
                showAddVehicleDialog = false
                editingVehicle = null
            },
            onSave = { updated ->
                onSaveVehicle(updated)
                showAddVehicleDialog = false
                editingVehicle = null
            },
            onDelete = editingVehicle?.let { target ->
                {
                    editingVehicle = null
                    deletingVehicle = target
                }
            }
        )
    }

    deletingVehicle?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingVehicle = null },
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = "Eliminar vehículo",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Text(
                    text = target.displayTitle,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteVehicle(target.id)
                        if (selectedVehicleId == target.id) {
                            selectedVehicleId = null
                        }
                        deletingVehicle = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("confirm_delete_vehicle_button")
                ) {
                    Text("Eliminar", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingVehicle = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun VehiclesGarageList(
    vehicles: List<VehicleRecord>,
    allPlans: List<PaymentPlanUiModel>,
    allExpenses: List<LedgerTransaction>,
    onSelectVehicle: (VehicleRecord) -> Unit,
    onAddVehicle: () -> Unit
) {
    val isDark = LocalFinFlowThemePreset.current.isDark
    val colorScheme = MaterialTheme.colorScheme
    val currencyFormatter = remember {
        NumberFormat.getCurrencyInstance(Locale("es", "MX")).apply {
            maximumFractionDigits = 0
        }
    }

    val totalFuelAll = remember(vehicles, allExpenses) {
        allExpenses.filter { VehicleRecord.isFuelTransaction(it) }.sumOf { it.amount }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("vehicles_garage_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "garage_top_bar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.25f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DirectionsCar,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (vehicles.size == 1) "1 auto" else "${vehicles.size} autos",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    if (totalFuelAll > 0.0) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalGasStation,
                                    contentDescription = null,
                                    tint = colorScheme.secondary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = currencyFormatter.format(totalFuelAll),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = onAddVehicle,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("add_vehicle_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Nuevo auto",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        items(vehicles, key = { it.id }) { vehicle ->
            val matchedPlans = remember(vehicle, allPlans) {
                allPlans.filter { VehicleRecord.matchesPaymentPlan(vehicle, it.plan) }
            }
            val matchedFuel = remember(vehicle, allExpenses, vehicles.size) {
                allExpenses.filter { VehicleRecord.matchesFuelTransaction(vehicle, it, vehicles.size) }
            }
            val matchedOtherExpenses = remember(vehicle, allExpenses, vehicles.size) {
                allExpenses.filter { VehicleRecord.matchesVehicleOtherExpense(vehicle, it, vehicles.size) }
            }

            VehicleShowcaseCard(
                vehicle = vehicle,
                matchedPlans = matchedPlans,
                fuelTransactions = matchedFuel,
                otherVehicleTransactions = matchedOtherExpenses,
                isDark = isDark,
                currencyFormatter = currencyFormatter,
                onClick = { onSelectVehicle(vehicle) }
            )
        }
    }
}

@Composable
private fun VehicleShowcaseCard(
    vehicle: VehicleRecord,
    matchedPlans: List<PaymentPlanUiModel>,
    fuelTransactions: List<LedgerTransaction>,
    otherVehicleTransactions: List<LedgerTransaction> = emptyList(),
    isDark: Boolean,
    currencyFormatter: NumberFormat,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val emerald = if (isDark) Color(0xFF34D399) else Color(0xFF059669)
    val copper = if (isDark) Color(0xFFE3A174) else Color(0xFFB45E3B)

    val suautoSummary = remember(vehicle, matchedPlans) {
        if (SuautoStatementCatalog.isSuautoAveoVehicle(vehicle)) {
            SuautoStatementCatalog.computeLiveSummary(matchedPlans)
        } else {
            null
        }
    }

    val totalFinanced = suautoSummary?.totalContractCapital ?: matchedPlans.sumOf { it.plan.totalAmount }
    val totalPaid = suautoSummary?.totalPaidCapital ?: matchedPlans.sumOf {
        val settled = it.isMarkedAsPaid || it.plan.status.equals("PAID", ignoreCase = true)
        if (settled) it.plan.totalAmount else it.paidAmount.coerceAtMost(it.plan.totalAmount)
    }
    val paidInstallments = suautoSummary?.paidInstallmentsCount ?: matchedPlans.count {
        it.isMarkedAsPaid || it.plan.status.equals("PAID", ignoreCase = true) || it.isCompleted
    }
    val totalInstallmentsCount = suautoSummary?.totalInstallmentsCount ?: matchedPlans.size
    val progressFraction = suautoSummary?.progressFraction ?: if (totalFinanced > 0.0) {
        (totalPaid / totalFinanced).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }
    val fuelTotal = fuelTransactions.sumOf { it.amount }
    val otherExpensesTotal = otherVehicleTransactions.sumOf { it.amount }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .clickable(onClick = onClick)
            .testTag("vehicle_card_${vehicle.id}"),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
        border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = if (isDark) 0.45f else 0.7f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column {
            // HD Hero Vehicle Photo Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(206.dp)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color(0xFF0B1120),
                                Color(0xFF1E293B),
                                Color(0xFF334155)
                            )
                        )
                    )
            ) {
                if (vehicle.imageUrl.isNotBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(vehicle.imageUrl)
                            .crossfade(350)
                            .build(),
                        contentDescription = vehicle.displayTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DirectionsCar,
                            contentDescription = vehicle.displayTitle,
                            tint = Color.White.copy(alpha = 0.22f),
                            modifier = Modifier.size(84.dp)
                        )
                    }
                }

                // Cinematic Bottom Scrim
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Black.copy(alpha = 0.22f),
                                    0.45f to Color.Transparent,
                                    1.0f to Color(0xFF090F1C).copy(alpha = 0.92f)
                                )
                            )
                        )
                )

                // Top Badges: Year + Financing Lender
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF0F172A).copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                    ) {
                        Text(
                            text = vehicle.year.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }

                    if (vehicle.financingName.isNotBlank()) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF0F172A).copy(alpha = 0.80f),
                            border = BorderStroke(1.dp, emerald.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountBalance,
                                    contentDescription = null,
                                    tint = Color(0xFF6EE7B7),
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = vehicle.financingName.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.8.sp,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                // Bottom Vehicle Title Overlay
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = vehicle.make.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                        Text(
                            text = vehicle.model,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "Abrir dashboard",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Compact Live Telemetry Strip
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        color = colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = vehicle.financingName.ifBlank { "CRÉDITO" }.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (totalInstallmentsCount > 0) "${(progressFraction * 100).toInt()}%" else "--",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = emerald
                                )
                            }
                            Text(
                                text = if (totalInstallmentsCount > 0) {
                                    "$paidInstallments/$totalInstallmentsCount cuotas"
                                } else {
                                    "Sin vincular"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.ExtraBold,
                                color = colorScheme.onSurface
                            )
                            LinearProgressIndicator(
                                progress = { progressFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(CircleShape),
                                color = emerald,
                                trackColor = colorScheme.outlineVariant.copy(alpha = 0.35f)
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        color = colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalGasStation,
                                    contentDescription = null,
                                    tint = copper,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "GASOLINA",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = currencyFormatter.format(fuelTotal),
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.ExtraBold,
                                color = colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val fuelCountText = if (fuelTransactions.size == 1) "1 carga" else "${fuelTransactions.size} cargas"
                            Text(
                                text = if (otherExpensesTotal > 0.0) {
                                    "$fuelCountText • ${currencyFormatter.format(otherExpensesTotal)} otros"
                                } else {
                                    fuelCountText
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurfaceVariant,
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

@Composable
fun AddEditVehicleDialog(
    initialVehicle: VehicleRecord?,
    linkablePlanGroups: List<LinkablePlanGroupOption>,
    onDismiss: () -> Unit,
    onSave: (VehicleRecord) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val currentYear = remember { Calendar.getInstance().get(Calendar.YEAR) }
    var make by remember(initialVehicle) { mutableStateOf(initialVehicle?.make.orEmpty()) }
    var model by remember(initialVehicle) { mutableStateOf(initialVehicle?.model.orEmpty()) }
    var yearText by remember(initialVehicle) {
        mutableStateOf((initialVehicle?.year ?: currentYear).toString())
    }
    var financingName by remember(initialVehicle) {
        mutableStateOf(initialVehicle?.financingName.orEmpty())
    }
    var linkedGroupId by remember(initialVehicle) {
        mutableStateOf(initialVehicle?.linkedPlanGroupId.orEmpty())
    }
    var linkedKeyword by remember(initialVehicle) {
        mutableStateOf(initialVehicle?.linkedPlanKeyword.orEmpty())
    }
    var customImageUrl by remember(initialVehicle) {
        mutableStateOf(initialVehicle?.imageUrl.orEmpty())
    }

    val parsedYear = yearText.trim().toIntOrNull()
    val isValid = make.isNotBlank() && model.isNotBlank() && parsedYear != null && parsedYear in 1950..2050

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(26.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.DirectionsCar,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Text(
                        text = if (initialVehicle == null) "Nuevo auto" else "Editar auto",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                if (onDelete != null) {
                    TextButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Eliminar auto",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = make,
                    onValueChange = { make = it },
                    label = { Text("Marca") },
                    placeholder = { Text("Chevrolet") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vehicle_make_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = model,
                        onValueChange = { model = it },
                        label = { Text("Modelo") },
                        placeholder = { Text("Aveo Sedán") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.6f)
                            .testTag("vehicle_model_input")
                    )

                    OutlinedTextField(
                        value = yearText,
                        onValueChange = { raw -> yearText = raw.filter { it.isDigit() }.take(4) },
                        label = { Text("Año") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vehicle_year_input")
                    )
                }

                OutlinedTextField(
                    value = financingName,
                    onValueChange = { financingName = it },
                    label = { Text("Financiamiento") },
                    placeholder = { Text("SUAUTO") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vehicle_financing_input")
                )

                if (linkablePlanGroups.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Plan de pagos vinculado",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(linkablePlanGroups, key = { it.groupId }) { option ->
                            val isSelected = linkedGroupId == option.groupId
                            Surface(
                                onClick = {
                                    if (isSelected) {
                                        linkedGroupId = ""
                                    } else {
                                        linkedGroupId = option.groupId
                                        if (linkedKeyword.isBlank()) {
                                            linkedKeyword = option.label.lowercase()
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) {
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
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = "${option.label} (${option.count})",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = customImageUrl,
                    onValueChange = { customImageUrl = it },
                    label = { Text("URL foto HD (opcional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val yearVal = parsedYear ?: currentYear
                    val cleanFinancing = financingName.trim()
                    val cleanKeyword = linkedKeyword.trim().ifBlank { cleanFinancing.lowercase() }
                    val record = (initialVehicle ?: VehicleRecord()).copy(
                        make = make.trim(),
                        model = model.trim(),
                        year = yearVal,
                        financingName = cleanFinancing,
                        linkedPlanGroupId = linkedGroupId.trim(),
                        linkedPlanKeyword = cleanKeyword,
                        imageUrl = if (
                            initialVehicle != null &&
                            customImageUrl.trim() == initialVehicle.imageUrl &&
                            (make.trim() != initialVehicle.make || model.trim() != initialVehicle.model || yearVal != initialVehicle.year)
                        ) {
                            ""
                        } else {
                            customImageUrl.trim()
                        }
                    )
                    onSave(record)
                },
                enabled = isValid,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("save_vehicle_button")
            ) {
                Text("Guardar", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancelar")
            }
        }
    )
}
