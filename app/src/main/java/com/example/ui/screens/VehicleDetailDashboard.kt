package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalCarWash
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.model.LedgerTransaction
import com.example.data.model.SuautoConceptSummary
import com.example.data.model.SuautoInstallmentLiveRow
import com.example.data.model.SuautoStatementCatalog
import com.example.data.model.SuautoVehicleLiveSummary
import com.example.data.model.VehicleRecord
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFinFlowThemePreset
import com.example.ui.viewmodel.PaymentPlanUiModel
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private data class MonthlyFuelBucket(
    val key: String,
    val shortLabel: String,
    val totalAmount: Double,
    val loadsCount: Int
)

@Composable
fun VehicleDetailDashboard(
    vehicle: VehicleRecord,
    totalVehicleCount: Int,
    allPlans: List<PaymentPlanUiModel>,
    allExpenses: List<LedgerTransaction>,
    onBack: () -> Unit,
    onEditVehicle: () -> Unit,
    onRefreshPhoto: () -> Unit,
    onDeleteVehicle: () -> Unit,
    onAddFuelLoad: () -> Unit,
    onAddVehicleExpense: () -> Unit = onAddFuelLoad,
    onOpenPaymentPlan: (String) -> Unit,
    onSelectFuelTransaction: (LedgerTransaction) -> Unit,
    onSyncSuautoStatement: () -> Unit = {}
) {
    val isDark = LocalFinFlowThemePreset.current.isDark
    val colorScheme = MaterialTheme.colorScheme
    val emerald = if (isDark) Color(0xFF34D399) else Color(0xFF059669)
    val copper = if (isDark) Color(0xFFE3A174) else Color(0xFFB45E3B)
    val gold = if (isDark) Color(0xFFE5C158) else Color(0xFFD97706)
    val cobalt = if (isDark) Color(0xFF60A5FA) else Color(0xFF2563EB)
    val violet = if (isDark) Color(0xFFA78BFA) else Color(0xFF7C3AED)
    val teal = if (isDark) Color(0xFF2DD4BF) else Color(0xFF0D9488)
    val slateTrack = if (isDark) Color(0xFF26354D) else Color(0xFFE2E8F0)

    val currencyFormatter = remember {
        NumberFormat.getCurrencyInstance(Locale("es", "MX")).apply {
            maximumFractionDigits = 0
        }
    }
    val preciseCurrencyFormatter = remember {
        NumberFormat.getCurrencyInstance(Locale("es", "MX")).apply {
            maximumFractionDigits = 2
        }
    }
    val shortDateFormat = remember { SimpleDateFormat("dd MMM yy", Locale("es", "MX")) }
    val monthLabelFormat = remember { SimpleDateFormat("MMM", Locale("es", "MX")) }

    val linkedPlans = remember(vehicle, allPlans) {
        allPlans
            .filter { VehicleRecord.matchesPaymentPlan(vehicle, it.plan) }
            .sortedWith(
                compareBy<PaymentPlanUiModel> { it.plan.installmentNumber }
                    .thenBy { it.plan.dueDateMillis }
            )
    }

    val suautoSummary = remember(vehicle, linkedPlans) {
        if (SuautoStatementCatalog.isSuautoAveoVehicle(vehicle)) {
            SuautoStatementCatalog.computeLiveSummary(linkedPlans)
        } else {
            null
        }
    }

    var inspectedSuautoRow by remember { mutableStateOf<SuautoInstallmentLiveRow?>(null) }

    val fuelLoads = remember(vehicle, allExpenses, totalVehicleCount) {
        allExpenses
            .filter { VehicleRecord.matchesFuelTransaction(vehicle, it, totalVehicleCount) }
            .sortedByDescending { it.dateMillis }
    }

    val otherVehicleExpenses = remember(vehicle, allExpenses, totalVehicleCount) {
        allExpenses
            .filter { VehicleRecord.matchesVehicleOtherExpense(vehicle, it, totalVehicleCount) }
            .sortedByDescending { it.dateMillis }
    }

    val paymentHistory = remember(suautoSummary, linkedPlans) {
        buildVehiclePaymentHistory(
            suautoSummary = suautoSummary,
            linkedPlans = linkedPlans,
            shortDateFormat = shortDateFormat
        )
    }

    val totalFinanced = suautoSummary?.totalContractCapital ?: remember(linkedPlans) {
        linkedPlans.sumOf { it.plan.totalAmount }
    }
    val totalPaidFinanced = suautoSummary?.totalPaidCapital ?: remember(linkedPlans) {
        linkedPlans.sumOf { planUi ->
            val settled = planUi.isMarkedAsPaid || planUi.plan.status.equals("PAID", ignoreCase = true)
            if (settled) {
                planUi.plan.totalAmount
            } else {
                planUi.paidAmount.coerceAtMost(planUi.plan.totalAmount)
            }
        }
    }
    val remainingFinanced = suautoSummary?.totalRemainingCapital ?: (totalFinanced - totalPaidFinanced).coerceAtLeast(0.0)
    val paidCount = suautoSummary?.paidInstallmentsCount ?: remember(linkedPlans) {
        linkedPlans.count { it.isMarkedAsPaid || it.plan.status.equals("PAID", ignoreCase = true) || it.isCompleted }
    }
    val totalInstallmentsCount = suautoSummary?.totalInstallmentsCount ?: linkedPlans.size
    val nextDuePlan = remember(linkedPlans) {
        linkedPlans.firstOrNull { !it.isMarkedAsPaid && !it.plan.status.equals("PAID", ignoreCase = true) }
    }
    val paymentProgressTarget = suautoSummary?.progressFraction ?: if (totalFinanced > 0.0) {
        (totalPaidFinanced / totalFinanced).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }
    val animatedPaymentProgress by animateFloatAsState(
        targetValue = paymentProgressTarget,
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "vehicle_payment_progress"
    )

    val conceptColorMap = remember(emerald, cobalt, copper, gold, violet, teal) {
        mapOf(
            "cuota_auto" to emerald,
            "seguro_auto" to cobalt,
            "gastos_adm" to copper,
            "iva" to gold,
            "localizador" to violet,
            "seguro_vida" to teal
        )
    }

    val totalFuelSpend = remember(fuelLoads) { fuelLoads.sumOf { it.amount } }
    val averageFuelLoad = if (fuelLoads.isNotEmpty()) totalFuelSpend / fuelLoads.size else 0.0
    val currentMonthFuelSpend = remember(fuelLoads) {
        val nowCal = Calendar.getInstance()
        val currYear = nowCal.get(Calendar.YEAR)
        val currMonth = nowCal.get(Calendar.MONTH)
        fuelLoads.filter { tx ->
            val txCal = Calendar.getInstance().apply { timeInMillis = tx.dateMillis }
            txCal.get(Calendar.YEAR) == currYear && txCal.get(Calendar.MONTH) == currMonth
        }.sumOf { it.amount }
    }
    val totalOtherVehicleSpend = remember(otherVehicleExpenses) { otherVehicleExpenses.sumOf { it.amount } }
    val currentMonthOtherSpend = remember(otherVehicleExpenses) {
        val nowCal = Calendar.getInstance()
        val currYear = nowCal.get(Calendar.YEAR)
        val currMonth = nowCal.get(Calendar.MONTH)
        otherVehicleExpenses.filter { tx ->
            val txCal = Calendar.getInstance().apply { timeInMillis = tx.dateMillis }
            txCal.get(Calendar.YEAR) == currYear && txCal.get(Calendar.MONTH) == currMonth
        }.sumOf { it.amount }
    }

    val monthlyFuelBuckets = remember(fuelLoads) {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val buckets = mutableListOf<MonthlyFuelBucket>()
        for (offset in 5 downTo 0) {
            val monthCal = (cal.clone() as Calendar).apply { add(Calendar.MONTH, -offset) }
            val y = monthCal.get(Calendar.YEAR)
            val m = monthCal.get(Calendar.MONTH)
            val monthTxs = fuelLoads.filter { tx ->
                val txCal = Calendar.getInstance().apply { timeInMillis = tx.dateMillis }
                txCal.get(Calendar.YEAR) == y && txCal.get(Calendar.MONTH) == m
            }
            val rawLabel = monthLabelFormat.format(monthCal.time)
                .replace(".", "")
                .replaceFirstChar { it.uppercase() }
            buckets.add(
                MonthlyFuelBucket(
                    key = "$y-$m",
                    shortLabel = rawLabel,
                    totalAmount = monthTxs.sumOf { it.amount },
                    loadsCount = monthTxs.size
                )
            )
        }
        buckets
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("vehicle_detail_dashboard"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Full-Bleed Cinematic HD Hero Card
        item(key = "vehicle_hero_banner") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0B1120)),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(248.dp)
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
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF0B1120), Color(0xFF1E293B), Color(0xFF334155))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DirectionsCar,
                                contentDescription = vehicle.displayTitle,
                                tint = Color.White.copy(alpha = 0.2f),
                                modifier = Modifier.size(96.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.0f to Color(0xFF090F1C).copy(alpha = 0.56f),
                                        0.42f to Color.Transparent,
                                        1.0f to Color(0xFF090F1C).copy(alpha = 0.94f)
                                    )
                                )
                            )
                    )

                    // Top Floating Controls (48.dp touch targets)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                            .align(Alignment.TopCenter),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("vehicle_detail_back_button")
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF0F172A).copy(alpha = 0.72f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Volver",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onRefreshPhoto,
                                modifier = Modifier.testTag("vehicle_refresh_photo_button")
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFF0F172A).copy(alpha = 0.72f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = "Actualizar foto HD",
                                            tint = Color.White,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            }

                            IconButton(
                                onClick = onEditVehicle,
                                modifier = Modifier.testTag("vehicle_edit_button")
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFF0F172A).copy(alpha = 0.72f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = "Editar vehículo",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Bottom Identity Header
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f))
                            ) {
                                Text(
                                    text = vehicle.year.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            if (vehicle.financingName.isNotBlank()) {
                                Surface(
                                    shape = CircleShape,
                                    color = emerald.copy(alpha = 0.22f),
                                    border = BorderStroke(1.dp, emerald.copy(alpha = 0.6f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AccountBalance,
                                            contentDescription = null,
                                            tint = Color(0xFF6EE7B7),
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = vehicle.financingName.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 0.9.sp,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                            if (suautoSummary != null) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                                ) {
                                    Text(
                                        text = suautoSummary.groupIntegranteDv,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 10.sp,
                                        color = Color.White.copy(alpha = 0.9f),
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = "${vehicle.make} ${vehicle.model}",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 2. Dynamic Executive KPI Strip
        item(key = "vehicle_kpi_strip") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                VehicleKpiTile(
                    label = "AVANCE",
                    value = "${String.format(Locale.US, "%.1f", animatedPaymentProgress * 100f)}%",
                    subValue = if (totalInstallmentsCount > 0) "$paidCount/$totalInstallmentsCount cuotas" else "0 planes",
                    accentColor = emerald,
                    modifier = Modifier.weight(1f)
                )
                VehicleKpiTile(
                    label = "SALDO",
                    value = currencyFormatter.format(remainingFinanced),
                    subValue = if (totalFinanced > 0.0) "de ${currencyFormatter.format(totalFinanced)}" else "--",
                    accentColor = colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                VehicleKpiTile(
                    label = "GASOLINA",
                    value = currencyFormatter.format(totalFuelSpend),
                    subValue = if (fuelLoads.size == 1) "1 carga" else "${fuelLoads.size} cargas",
                    accentColor = copper,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 3. Financing Progress Module (Radial Donut + Installment Bar Chart)
        item(key = "vehicle_financing_card") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
                border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = if (isDark) 0.45f else 0.7f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = emerald.copy(alpha = 0.14f),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.AccountBalance,
                                        contentDescription = null,
                                        tint = emerald,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = vehicle.financingName.ifBlank { "Financiamiento" }.uppercase(),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.6.sp
                                )
                                if (suautoSummary != null) {
                                    Text(
                                        text = "${suautoSummary.contractPlanName} • ${suautoSummary.vigencia}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        if (suautoSummary != null && suautoSummary.missingPastPlansCount > 0) {
                            Surface(
                                onClick = onSyncSuautoStatement,
                                shape = CircleShape,
                                color = emerald.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, emerald.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("sync_suauto_past_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Sync,
                                        contentDescription = "Sincronizar pagos",
                                        tint = emerald,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Sincronizar",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = emerald
                                    )
                                }
                            }
                        } else {
                            Surface(
                                onClick = onEditVehicle,
                                shape = CircleShape,
                                color = colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                modifier = Modifier.heightIn(min = 36.dp)
                            ) {
                                Text(
                                    text = if (totalInstallmentsCount == 0) "Vincular plan" else "$paidCount/$totalInstallmentsCount",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    if (suautoSummary != null || linkedPlans.isNotEmpty()) {
                        // Donut Ring + Breakdown
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.size(116.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val strokeWidth = 13.dp.toPx()
                                    val inset = strokeWidth / 2f
                                    val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                                    drawArc(
                                        color = slateTrack,
                                        startAngle = -90f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        topLeft = Offset(inset, inset),
                                        size = arcSize,
                                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                    )
                                    drawArc(
                                        brush = Brush.sweepGradient(
                                            colors = listOf(emerald, Color(0xFF10B981), Color(0xFF34D399), emerald)
                                        ),
                                        startAngle = -90f,
                                        sweepAngle = 360f * animatedPaymentProgress,
                                        useCenter = false,
                                        topLeft = Offset(inset, inset),
                                        size = arcSize,
                                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "${String.format(Locale.US, "%.1f", animatedPaymentProgress * 100f)}%",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = colorScheme.onSurface
                                    )
                                    Text(
                                        text = "$paidCount/$totalInstallmentsCount",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFamily,
                                        color = colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FinanceMetricRow(
                                    label = "Pagado",
                                    amount = preciseCurrencyFormatter.format(totalPaidFinanced),
                                    dotColor = emerald
                                )
                                FinanceMetricRow(
                                    label = "Por pagar",
                                    amount = preciseCurrencyFormatter.format(remainingFinanced),
                                    dotColor = copper
                                )
                                FinanceMetricRow(
                                    label = "Total plan",
                                    amount = preciseCurrencyFormatter.format(totalFinanced),
                                    dotColor = colorScheme.primary
                                )
                            }
                        }

                        // Next Due Installment Quick Action
                        val nextSuautoRow = suautoSummary?.nextDueRow
                        if (nextSuautoRow != null) {
                            Surface(
                                onClick = {
                                    if (nextSuautoRow.linkedPlanUi != null) {
                                        onOpenPaymentPlan(nextSuautoRow.linkedPlanUi.plan.id)
                                    } else {
                                        inspectedSuautoRow = nextSuautoRow
                                    }
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.30f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("vehicle_next_installment_card")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CalendarMonth,
                                            contentDescription = null,
                                            tint = colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Column {
                                            Text(
                                                text = "PRÓXIMA #${nextSuautoRow.entry.installmentNumber}/${nextSuautoRow.entry.actoNumber} • ${nextSuautoRow.entry.statementDueDateLabel}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = preciseCurrencyFormatter.format(nextSuautoRow.remainingAmount),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = colorScheme.onSurface
                                                )
                                                if (nextSuautoRow.paidAmount > 0.0) {
                                                    Text(
                                                        text = "Abono ${preciseCurrencyFormatter.format(nextSuautoRow.paidAmount)}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontFamily = JetBrainsMonoFamily,
                                                        fontWeight = FontWeight.Bold,
                                                        color = emerald
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
                                        contentDescription = null,
                                        tint = colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        } else if (nextDuePlan != null) {
                            val nextProgress = if (nextDuePlan.plan.totalAmount > 0.0) {
                                (nextDuePlan.paidAmount / nextDuePlan.plan.totalAmount).toFloat().coerceIn(0f, 1f)
                            } else 0f

                            Surface(
                                onClick = { onOpenPaymentPlan(nextDuePlan.plan.id) },
                                shape = RoundedCornerShape(16.dp),
                                color = colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.30f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("vehicle_next_installment_card")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CalendarMonth,
                                            contentDescription = null,
                                            tint = colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Column {
                                            Text(
                                                text = "PRÓXIMA MENSUALIDAD • ${shortDateFormat.format(Date(nextDuePlan.plan.dueDateMillis))}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = preciseCurrencyFormatter.format(nextDuePlan.plan.totalAmount),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = colorScheme.onSurface
                                                )
                                                if (nextProgress > 0f) {
                                                    Text(
                                                        text = "${(nextProgress * 100).toInt()}%",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontFamily = JetBrainsMonoFamily,
                                                        fontWeight = FontWeight.Bold,
                                                        color = emerald
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
                                        contentDescription = null,
                                        tint = colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }

                        // Installments Timeline Bar Chart
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "MENSUALIDADES",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.8.sp,
                                    color = colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    MiniLegendDot("Pagada", emerald)
                                    MiniLegendDot("Abono", gold)
                                    MiniLegendDot("Pend.", slateTrack)
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                if (suautoSummary != null) {
                                    suautoSummary.rows.forEach { row ->
                                        val barColor = when {
                                            row.isPaid -> emerald
                                            row.progressFraction > 0f -> gold
                                            else -> slateTrack
                                        }
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { inspectedSuautoRow = row }
                                                .padding(horizontal = 2.dp, vertical = 4.dp)
                                                .testTag("suauto_installment_bar_${row.entry.installmentNumber}")
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(24.dp)
                                                    .height(64.dp)
                                                    .clip(RoundedCornerShape(7.dp))
                                                    .background(slateTrack.copy(alpha = 0.55f)),
                                                contentAlignment = Alignment.BottomCenter
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height((64f * row.progressFraction.coerceAtLeast(if (row.isPaid) 1f else 0.14f)).dp)
                                                        .clip(RoundedCornerShape(7.dp))
                                                        .background(barColor)
                                                )
                                            }
                                            Text(
                                                text = "#${row.entry.installmentNumber}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = JetBrainsMonoFamily,
                                                fontSize = 10.sp,
                                                fontWeight = if (row.isPaid || row.progressFraction > 0f) FontWeight.Bold else FontWeight.Medium,
                                                color = if (row.isPaid) emerald else colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                } else {
                                    linkedPlans.forEachIndexed { idx, planUi ->
                                        val isPaid = planUi.isMarkedAsPaid || planUi.plan.status.equals("PAID", ignoreCase = true)
                                        val pct = if (isPaid) {
                                            1f
                                        } else if (planUi.plan.totalAmount > 0.0) {
                                            (planUi.paidAmount / planUi.plan.totalAmount).toFloat().coerceIn(0f, 1f)
                                        } else 0f

                                        val barColor = when {
                                            isPaid -> emerald
                                            pct > 0f -> gold
                                            else -> slateTrack
                                        }
                                        val labelIdx = if (planUi.plan.installmentNumber > 0L) planUi.plan.installmentNumber else (idx + 1).toLong()

                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { onOpenPaymentPlan(planUi.plan.id) }
                                                .padding(horizontal = 2.dp, vertical = 4.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(24.dp)
                                                    .height(64.dp)
                                                    .clip(RoundedCornerShape(7.dp))
                                                    .background(slateTrack.copy(alpha = 0.55f)),
                                                contentAlignment = Alignment.BottomCenter
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height((64f * pct.coerceAtLeast(if (isPaid) 1f else 0.14f)).dp)
                                                        .clip(RoundedCornerShape(7.dp))
                                                        .background(barColor)
                                                )
                                            }
                                            Text(
                                                text = "#$labelIdx",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = JetBrainsMonoFamily,
                                                fontSize = 10.sp,
                                                fontWeight = if (isPaid || pct > 0f) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isPaid) emerald else colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Surface(
                            onClick = onEditVehicle,
                            shape = RoundedCornerShape(16.dp),
                            color = colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Seleccionar plan en Pagos",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.primary
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
                                    contentDescription = null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Itemized Concept Breakdown Module (Cuota Auto, Seguro Auto, Gastos Adm, IVA, Localizador, Seguro Vida)
        if (suautoSummary != null) {
            item(key = "vehicle_suauto_concepts_card") {
                SuautoConceptBreakdownCard(
                    summary = suautoSummary,
                    conceptColorMap = conceptColorMap,
                    trackColor = slateTrack,
                    isDark = isDark,
                    currencyFormatter = currencyFormatter,
                    preciseCurrencyFormatter = preciseCurrencyFormatter
                )
            }
        }

        // 5. Fuel Analytics Module (Monthly Trend Chart + KPIs + Quick Add)
        item(key = "vehicle_fuel_analytics") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
                border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = if (isDark) 0.45f else 0.7f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = copper.copy(alpha = 0.16f),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalGasStation,
                                        contentDescription = null,
                                        tint = copper,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = "COMBUSTIBLE",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.6.sp
                            )
                        }

                        Button(
                            onClick = onAddFuelLoad,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = copper,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("vehicle_add_fuel_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Cargar",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FuelMiniStat(
                            label = "Este mes",
                            value = currencyFormatter.format(currentMonthFuelSpend),
                            modifier = Modifier.weight(1f)
                        )
                        FuelMiniStat(
                            label = "Promedio",
                            value = currencyFormatter.format(averageFuelLoad),
                            modifier = Modifier.weight(1f)
                        )
                        FuelMiniStat(
                            label = "Acumulado",
                            value = currencyFormatter.format(totalFuelSpend),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    MonthlyFuelChart(
                        buckets = monthlyFuelBuckets,
                        accentColor = copper,
                        trackColor = slateTrack,
                        labelColor = colorScheme.onSurfaceVariant,
                        currencyFormatter = currencyFormatter
                    )
                }
            }
        }

        // 6. Car Care, Wash & Maintenance Expenses Module
        item(key = "vehicle_care_expenses") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vehicle_care_expenses_card"),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
                border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = if (isDark) 0.45f else 0.7f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = cobalt.copy(alpha = 0.14f),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalCarWash,
                                        contentDescription = null,
                                        tint = cobalt,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "CUIDADO Y GASTOS",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.6.sp
                                )
                                Text(
                                    text = "Autolavado, servicio y otros",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Button(
                            onClick = onAddVehicleExpense,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = cobalt,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("vehicle_add_other_expense_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Gasto",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FuelMiniStat(
                            label = "Este mes",
                            value = currencyFormatter.format(currentMonthOtherSpend),
                            modifier = Modifier.weight(1f)
                        )
                        FuelMiniStat(
                            label = "Registros",
                            value = otherVehicleExpenses.size.toString(),
                            modifier = Modifier.weight(1f)
                        )
                        FuelMiniStat(
                            label = "Acumulado",
                            value = currencyFormatter.format(totalOtherVehicleSpend),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 7. Compact Unified History Hub (Pagos + Cargas + Gastos with expandable bottom sheet)
        item(key = "vehicle_history_hub") {
            VehicleHistoryHubCard(
                paymentHistory = paymentHistory,
                fuelLoads = fuelLoads,
                otherVehicleExpenses = otherVehicleExpenses,
                totalPaidAmount = totalPaidFinanced,
                totalFuelAmount = totalFuelSpend,
                totalOtherVehicleAmount = totalOtherVehicleSpend,
                emerald = emerald,
                copper = copper,
                cobalt = cobalt,
                gold = gold,
                isDark = isDark,
                currencyFormatter = currencyFormatter,
                preciseCurrencyFormatter = preciseCurrencyFormatter,
                shortDateFormat = shortDateFormat,
                onAddFuelLoad = onAddFuelLoad,
                onAddVehicleExpense = onAddVehicleExpense,
                onSelectFuelTransaction = onSelectFuelTransaction,
                onSelectPaymentHistoryItem = { item ->
                    when {
                        item.suautoRow != null -> inspectedSuautoRow = item.suautoRow
                        item.planId != null -> onOpenPaymentPlan(item.planId)
                    }
                }
            )
        }
    }

    // Per-Installment Itemized Concept Breakdown Dialog
    inspectedSuautoRow?.let { row ->
        SuautoInstallmentBreakdownDialog(
            row = row,
            conceptColorMap = conceptColorMap,
            emerald = emerald,
            preciseCurrencyFormatter = preciseCurrencyFormatter,
            onDismiss = { inspectedSuautoRow = null },
            onOpenInPagos = row.linkedPlanUi?.let { linked ->
                {
                    inspectedSuautoRow = null
                    onOpenPaymentPlan(linked.plan.id)
                }
            }
        )
    }
}

@Composable
private fun SuautoConceptBreakdownCard(
    summary: SuautoVehicleLiveSummary,
    conceptColorMap: Map<String, Color>,
    trackColor: Color,
    isDark: Boolean,
    currencyFormatter: NumberFormat,
    preciseCurrencyFormatter: NumberFormat
) {
    val colorScheme = MaterialTheme.colorScheme
    val totalAllConcepts = remember(summary.concepts) {
        summary.concepts.sumOf { it.totalAmount }.coerceAtLeast(1.0)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("suauto_concept_breakdown_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
        border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = if (isDark) 0.45f else 0.7f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colorScheme.primaryContainer,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.PieChart,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        text = "DESGLOSE DE CONCEPTOS",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.6.sp
                    )
                }

                Text(
                    text = currencyFormatter.format(summary.totalContractCapital),
                    style = MaterialTheme.typography.labelLarge,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.ExtraBold,
                    color = colorScheme.onSurfaceVariant
                )
            }

            // Proportional Stacked Composition Bar
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(CircleShape)
            ) {
                var startX = 0f
                summary.concepts.forEach { concept ->
                    val segWidth = ((concept.totalAmount / totalAllConcepts) * size.width).toFloat()
                    if (segWidth > 0f) {
                        drawRect(
                            color = conceptColorMap[concept.key] ?: colorScheme.primary,
                            topLeft = Offset(startX, 0f),
                            size = Size(segWidth, size.height)
                        )
                        startX += segWidth
                    }
                }
            }

            // Concept-by-Concept Live Progress List
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                summary.concepts.forEach { concept ->
                    val accent = conceptColorMap[concept.key] ?: colorScheme.primary
                    SuautoConceptRow(
                        concept = concept,
                        accentColor = accent,
                        trackColor = trackColor,
                        preciseCurrencyFormatter = preciseCurrencyFormatter
                    )
                }
            }

            HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.45f))

            // Compact Contract Highlights Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ContractHighlightChip(
                    label = "Adjudicación",
                    value = currencyFormatter.format(summary.pagoExtraordinarioAdjudicacion)
                )
                ContractHighlightChip(
                    label = "Saldo a Favor",
                    value = currencyFormatter.format(summary.saldoAFavorFactura)
                )
                ContractHighlightChip(
                    label = "Bono Seguro",
                    value = currencyFormatter.format(summary.bonoSeguroAutomotriz)
                )
                ContractHighlightChip(
                    label = "Promo Mes 1",
                    value = "-${currencyFormatter.format(summary.bonificacionPrimeraMensualidad)}"
                )
                if (summary.interesesMoratoriosPagados > 0.0) {
                    ContractHighlightChip(
                        label = "Intereses",
                        value = preciseCurrencyFormatter.format(summary.interesesMoratoriosPagados)
                    )
                }
            }
        }
    }
}

@Composable
private fun SuautoConceptRow(
    concept: SuautoConceptSummary,
    accentColor: Color,
    trackColor: Color,
    preciseCurrencyFormatter: NumberFormat
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Text(
                    text = concept.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = colorScheme.onSurface
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${(concept.progressFraction * 100f).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.ExtraBold,
                    color = accentColor
                )
                Text(
                    text = preciseCurrencyFormatter.format(concept.paidAmount),
                    style = MaterialTheme.typography.labelLarge,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.ExtraBold,
                    color = colorScheme.onSurface
                )
            }
        }

        LinearProgressIndicator(
            progress = { concept.progressFraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape),
            color = accentColor,
            trackColor = trackColor.copy(alpha = 0.65f)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Restante: ${preciseCurrencyFormatter.format(concept.remainingAmount)}",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                color = colorScheme.onSurfaceVariant
            )
            Text(
                text = "Total: ${preciseCurrencyFormatter.format(concept.totalAmount)}",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                color = colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ContractHighlightChip(
    label: String,
    value: String
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.ExtraBold,
                color = colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun SuautoInstallmentBreakdownDialog(
    row: SuautoInstallmentLiveRow,
    conceptColorMap: Map<String, Color>,
    emerald: Color,
    preciseCurrencyFormatter: NumberFormat,
    onDismiss: () -> Unit,
    onOpenInPagos: (() -> Unit)?
) {
    val entry = row.entry
    val colorScheme = MaterialTheme.colorScheme

    val lineItems = remember(entry) {
        buildList {
            if (entry.cuotaAuto > 0.0) add(Triple("Cuota Auto", entry.cuotaAuto, "cuota_auto"))
            if (entry.seguroAuto > 0.0) add(Triple("Seguro Auto", entry.seguroAuto, "seguro_auto"))
            if (entry.seguroVida > 0.0) add(Triple("Seguro de Vida", entry.seguroVida, "seguro_vida"))
            if (entry.gastosAdministrativos > 0.0) add(Triple("Gastos Administrativos", entry.gastosAdministrativos, "gastos_adm"))
            if (entry.iva > 0.0) add(Triple("IVA", entry.iva, "iva"))
            if (entry.localizador > 0.0) add(Triple("Localizador", entry.localizador, "localizador"))
            if (entry.interesesMoratorios > 0.0) add(Triple("Intereses Moratorios", entry.interesesMoratorios, "iva"))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(26.dp),
        containerColor = colorScheme.surface,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Mensualidad #${entry.installmentNumber} / ${entry.actoNumber}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = buildString {
                            append("Vence ${entry.statementDueDateLabel}")
                            if (!entry.paidDateLabel.isNullOrBlank()) {
                                append(" • Pagada ${entry.paidDateLabel}")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily,
                        color = colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = if (row.isPaid) emerald.copy(alpha = 0.16f) else colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (row.isPaid) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = emerald,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = if (row.isPaid) "Pagada" else "Pendiente",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (row.isPaid) emerald else colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                lineItems.forEach { (label, amount, key) ->
                    val dotColor = conceptColorMap[key] ?: colorScheme.primary
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurface
                            )
                        }
                        Text(
                            text = preciseCurrencyFormatter.format(amount),
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSurface
                        )
                    }
                }

                if (entry.prepaidAppliedInStatement > 0.0 && !row.isPaid) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Anticipo aplicado",
                            style = MaterialTheme.typography.labelMedium,
                            color = emerald,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "-${preciseCurrencyFormatter.format(entry.prepaidAppliedInStatement)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.ExtraBold,
                            color = emerald
                        )
                    }
                }

                if (entry.saldoAFavorFactura > 0.0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Saldo a Favor Factura",
                            style = MaterialTheme.typography.labelMedium,
                            color = emerald,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "-${preciseCurrencyFormatter.format(entry.saldoAFavorFactura)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.ExtraBold,
                            color = emerald
                        )
                    }
                }

                if (entry.promoTag.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = emerald.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = entry.promoTag,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = emerald,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.5f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (row.isPaid) "Total pagado" else "Total mes",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = preciseCurrencyFormatter.format(
                            if (row.isPaid) entry.consolidatedMonthlyTotal else row.remainingAmount
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (row.isPaid) emerald else colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            if (onOpenInPagos != null) {
                Button(
                    onClick = onOpenInPagos,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Abrir en Pagos", fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cerrar", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = if (onOpenInPagos != null) {
            {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cerrar")
                }
            }
        } else null
    )
}

@Composable
private fun VehicleKpiTile(
    label: String,
    value: String,
    subValue: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
        border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.55f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.7.sp,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.ExtraBold,
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subValue,
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FinanceMetricRow(
    label: String,
    amount: String,
    dotColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = amount,
            style = MaterialTheme.typography.titleSmall,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun MiniLegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun FuelMiniStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MonthlyFuelChart(
    buckets: List<MonthlyFuelBucket>,
    accentColor: Color,
    trackColor: Color,
    labelColor: Color,
    currencyFormatter: NumberFormat
) {
    val maxVal = remember(buckets) {
        buckets.maxOfOrNull { it.totalAmount }?.coerceAtLeast(1.0) ?: 1.0
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val count = buckets.size.coerceAtLeast(1)
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.44f).coerceIn(14.dp.toPx(), 32.dp.toPx())
                val chartHeight = size.height - 12.dp.toPx()

                listOf(0.25f, 0.6f, 1f).forEach { frac ->
                    val y = chartHeight * frac
                    drawLine(
                        color = trackColor.copy(alpha = 0.45f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                val points = mutableListOf<Offset>()
                buckets.forEachIndexed { idx, bucket ->
                    val ratio = (bucket.totalAmount / maxVal).toFloat().coerceIn(0f, 1f)
                    val barHeight = (chartHeight * ratio).coerceAtLeast(if (bucket.totalAmount > 0.0) 8.dp.toPx() else 3.dp.toPx())
                    val centerX = slotWidth * idx + slotWidth / 2f
                    val topY = chartHeight - barHeight

                    drawRoundRect(
                        brush = if (bucket.totalAmount > 0.0) {
                            Brush.verticalGradient(
                                colors = listOf(accentColor, accentColor.copy(alpha = 0.45f)),
                                startY = topY,
                                endY = chartHeight
                            )
                        } else {
                            Brush.verticalGradient(listOf(trackColor, trackColor))
                        },
                        topLeft = Offset(centerX - barWidth / 2f, topY),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx())
                    )
                    points.add(Offset(centerX, topY))
                }

                if (points.size >= 2 && buckets.any { it.totalAmount > 0.0 }) {
                    val linePath = Path().apply {
                        moveTo(points.first().x, points.first().y)
                        for (i in 1 until points.size) {
                            val prev = points[i - 1]
                            val curr = points[i]
                            val midX = (prev.x + curr.x) / 2f
                            cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                        }
                    }
                    drawPath(
                        path = linePath,
                        color = accentColor.copy(alpha = 0.85f),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            buckets.forEach { bucket ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = bucket.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = labelColor,
                        maxLines = 1
                    )
                    if (bucket.totalAmount > 0.0) {
                        Text(
                            text = currencyFormatter.format(bucket.totalAmount),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 9.sp,
                            color = accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
