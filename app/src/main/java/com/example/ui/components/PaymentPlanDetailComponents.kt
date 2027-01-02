package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ContributionStatus
import com.example.data.model.FinancialAccount
import com.example.data.model.PaymentContribution
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.viewmodel.LedgerViewModel.Companion.formatAmount
import java.util.Locale

@Immutable
data class PaymentAccountLocationBreakdownItem(
    val key: String,
    val accountId: String,
    val accountName: String,
    val amount: Double,
    val count: Int,
    val isPaidOut: Boolean
)

@Immutable
data class ContributionHistoryGroup(
    val key: String,
    val title: String,
    val locationLabel: String,
    val isPaidOut: Boolean,
    val totalAmount: Double,
    val contributions: List<PaymentContribution>
)

fun resolveContributionAccountIdAndLabel(
    contribution: PaymentContribution,
    accountOptions: List<FinancialAccount>
): Pair<String, String> {
    val validById = accountOptions.associateBy { it.id }
    val rawId = contribution.accountId.trim().ifBlank { PaymentContribution.DEFAULT_CASH_ACCOUNT_ID }
    val resolvedId = if (validById.isEmpty() || rawId in validById) {
        rawId
    } else {
        PaymentContribution.DEFAULT_CASH_ACCOUNT_ID
    }
    val resolvedLabel = validById[resolvedId]?.name?.trim()?.takeIf { it.isNotBlank() }
        ?: contribution.accountName.trim().takeIf {
            it.isNotBlank() && !it.equals(PaymentContribution.DIRECT_PAID_ACCOUNT_NAME, ignoreCase = true)
        }
        ?: PaymentContribution.DEFAULT_CASH_ACCOUNT_NAME
    return resolvedId to resolvedLabel
}

fun resolveContributionAccountLabel(
    contribution: PaymentContribution,
    accountOptions: List<FinancialAccount>
): String = resolveContributionAccountIdAndLabel(contribution, accountOptions).second

fun buildPaymentAccountLocationBreakdown(
    contributions: List<PaymentContribution>,
    accountOptions: List<FinancialAccount>
): List<PaymentAccountLocationBreakdownItem> {
    if (contributions.isEmpty()) return emptyList()
    val enCajaByAccountId = linkedMapOf<String, Pair<String, MutableList<PaymentContribution>>>()
    contributions
        .filter { it.contributionStatus == ContributionStatus.EN_CAJA && it.amount > 0.009 }
        .forEach { contrib ->
            val (accId, label) = resolveContributionAccountIdAndLabel(contrib, accountOptions)
            val entry = enCajaByAccountId.getOrPut(accId) { label to mutableListOf() }
            entry.second.add(contrib)
        }

    return enCajaByAccountId.entries
        .map { (accId, pair) ->
            val (name, items) = pair
            PaymentAccountLocationBreakdownItem(
                key = "en_caja_${accId.lowercase(Locale.ROOT).replace(" ", "_")}",
                accountId = accId,
                accountName = name,
                amount = items.sumOf { it.amount },
                count = items.size,
                isPaidOut = false
            )
        }
        .sortedByDescending { it.amount }
}

fun buildContributionHistoryGroups(
    contributions: List<PaymentContribution>,
    accountOptions: List<FinancialAccount>
): List<ContributionHistoryGroup> {
    if (contributions.isEmpty()) return emptyList()

    val enCajaMap = linkedMapOf<String, MutableList<PaymentContribution>>()
    val paidItems = mutableListOf<PaymentContribution>()

    contributions.forEach { contrib ->
        if (contrib.contributionStatus == ContributionStatus.PAGADO) {
            paidItems.add(contrib)
        } else {
            val label = resolveContributionAccountLabel(contrib, accountOptions)
            val normalized = label.lowercase(Locale("es", "MX"))
            val existing = enCajaMap.keys.firstOrNull { it.lowercase(Locale("es", "MX")) == normalized }
            val bucketName = existing ?: label
            enCajaMap.getOrPut(bucketName) { mutableListOf() }.add(contrib)
        }
    }

    val groups = mutableListOf<ContributionHistoryGroup>()
    enCajaMap.entries
        .sortedByDescending { entry -> entry.value.sumOf { it.amount } }
        .forEach { (accountName, list) ->
            val sortedItems = list.sortedByDescending { it.dateMillis }
            groups.add(
                ContributionHistoryGroup(
                    key = "caja_${accountName.lowercase(Locale.ROOT).replace(" ", "_")}",
                    title = "En caja • $accountName",
                    locationLabel = accountName,
                    isPaidOut = false,
                    totalAmount = sortedItems.sumOf { it.amount },
                    contributions = sortedItems
                )
            )
        }

    if (paidItems.isNotEmpty()) {
        val sortedPaid = paidItems.sortedByDescending { it.dateMillis }
        groups.add(
            ContributionHistoryGroup(
                key = "status_pagado",
                title = "Pagado",
                locationLabel = "Pagado",
                isPaidOut = true,
                totalAmount = sortedPaid.sumOf { it.amount },
                contributions = sortedPaid
            )
        )
    }

    return groups
}

internal fun accountLocationVisuals(accountName: String, isPaidOut: Boolean): Pair<ImageVector, Color> {
    if (isPaidOut) {
        return Icons.Default.CheckCircle to Color(0xFF60A5FA)
    }
    val lower = accountName.lowercase(Locale("es", "MX"))
    return when {
        lower.contains("efectivo") || lower.contains("caja") || lower.contains("cartera") || lower.contains("cash") ->
            Icons.Default.Payments to Color(0xFF34D399)
        lower.contains("bbva") || lower.contains("banamex") || lower.contains("santander") ||
            lower.contains("banorte") || lower.contains("hsbc") || lower.contains("scotiabank") ||
            lower.contains("azteca") || lower.contains("banco") || lower.contains("inbursa") ->
            Icons.Default.AccountBalance to Color(0xFF38BDF8)
        lower.contains("nu") || lower.contains("mercado") || lower.contains("tarjeta") ||
            lower.contains("débito") || lower.contains("debito") || lower.contains("crédito") ||
            lower.contains("credito") || lower.contains("klar") || lower.contains("spin") ->
            Icons.Default.CreditCard to Color(0xFFC084FC)
        else ->
            Icons.Default.AccountBalanceWallet to Color(0xFFFBBF24)
    }
}

/**
 * Hero-card-themed account location breakdown rendered inside the payment detail overview card.
 * Displays where the plan's reserved money lives (e.g., "$100 en Efectivo", "$3,000 en BBVA").
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailOverviewAccountBreakdownSection(
    items: List<PaymentAccountLocationBreakdownItem>,
    canTransfer: Boolean = false,
    onTransferClick: ((fromAccountId: String) -> Unit)? = null,
    onDeliverFundsClick: ((sourceAccountId: String?) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return

    val totalInBoxes = remember(items) { items.sumOf { it.amount }.coerceAtLeast(0.01) }
    val showTransferAction = canTransfer && onTransferClick != null
    val showDeliverAction = onDeliverFundsClick != null

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("detail_account_location_breakdown"),
        shape = RoundedCornerShape(16.dp),
        color = Color.Black.copy(alpha = 0.24f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
                        imageVector = Icons.Default.AccountBalanceWallet,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (items.size > 1) {
                            "UBICACIÓN EN CAJA (${items.size} CUENTAS)"
                        } else {
                            "UBICACIÓN EN CAJA"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 0.6.sp,
                            fontSize = 10.sp
                        ),
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                }
                Text(
                    text = "$${formatAmount(totalInBoxes)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF6EE7B7)
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items.forEach { item ->
                    val (icon, tint) = accountLocationVisuals(item.accountName, item.isPaidOut)
                    val sharePct = ((item.amount / totalInBoxes) * 100.0).toInt().coerceIn(1, 100)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, tint.copy(alpha = 0.40f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .then(
                                if (showTransferAction) {
                                    Modifier.clickable { onTransferClick?.invoke(item.accountId) }
                                } else {
                                    Modifier
                                }
                            )
                            .testTag("detail_location_pill_${item.key}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(tint.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = item.accountName,
                                    tint = tint,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = "$${formatAmount(item.amount)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                    if (items.size > 1) {
                                        Text(
                                            text = "$sharePct%",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            color = tint
                                        )
                                    }
                                }
                                Text(
                                    text = "en ${item.accountName}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White.copy(alpha = 0.84f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (showTransferAction || showDeliverAction) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showTransferAction) {
                        Surface(
                            onClick = { onTransferClick?.invoke(items.first().accountId) },
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF38BDF8).copy(alpha = 0.20f),
                            border = BorderStroke(1.dp, Color(0xFF7DD3FC).copy(alpha = 0.55f)),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("detail_transfer_funds_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SwapHoriz,
                                    contentDescription = "Transferir fondos entre cuentas",
                                    tint = Color(0xFFBAE6FD),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Transferir",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (showDeliverAction) {
                        Surface(
                            onClick = {
                                val defaultSource = if (items.size == 1) items.first().accountId else null
                                onDeliverFundsClick?.invoke(defaultSource)
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF34D399).copy(alpha = 0.20f),
                            border = BorderStroke(1.dp, Color(0xFF6EE7B7).copy(alpha = 0.55f)),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("detail_deliver_partial_funds_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Payments,
                                    contentDescription = "Marcar aporte como entregado",
                                    tint = Color(0xFFA7F3D0),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Entregar",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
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
}

/**
 * Collapsible grouped contribution history card for PaymentPlanDetailScreen.
 * Groups contributions by box location (e.g., En caja • Efectivo, En caja • BBVA) and Paid status.
 */
@Composable
fun GroupedContributionsHistoryCard(
    contributions: List<PaymentContribution>,
    accountOptions: List<FinancialAccount>,
    onEditContribution: (PaymentContribution) -> Unit,
    onToggleContributionStatus: (PaymentContribution) -> Unit,
    formatDateLabel: (Long) -> String,
    cleanNote: (String) -> String,
    statusBadgeContent: @Composable (
        contribution: PaymentContribution,
        resolvedAccountName: String?,
        onToggle: () -> Unit
    ) -> Unit,
    whatsAppBadgeContent: @Composable (contributionId: String) -> Unit,
    footerContent: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val groups = remember(contributions, accountOptions) {
        buildContributionHistoryGroups(contributions, accountOptions)
    }

    var expandedKeysCsv by rememberSaveable(contributions.size) { mutableStateOf("") }
    val expandedKeys = remember(expandedKeysCsv) {
        expandedKeysCsv.split("||").filter { it.isNotBlank() }.toSet()
    }
    fun toggleGroup(key: String) {
        val next = if (expandedKeys.contains(key)) expandedKeys - key else expandedKeys + key
        expandedKeysCsv = next.joinToString("||")
    }
    val allExpanded = groups.isNotEmpty() && groups.all { expandedKeys.contains(it.key) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("account_contributions_history_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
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
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Historial de Aportaciones",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (groups.isNotEmpty()) {
                            Text(
                                text = "${contributions.size} mov. en ${groups.size} ${if (groups.size == 1) "grupo" else "grupos"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (groups.size > 1) {
                    Surface(
                        onClick = {
                            expandedKeysCsv = if (allExpanded) {
                                ""
                            } else {
                                groups.joinToString("||") { it.key }
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("toggle_all_contribution_groups_btn")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (allExpanded) "Ocultar" else "Ver todo",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                } else {
                    Text(
                        text = "${contributions.size}",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = JetBrainsMonoFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (groups.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Sin aportaciones registradas",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    groups.forEach { group ->
                        val isExpanded = expandedKeys.contains(group.key)
                        val chevronRotation by animateFloatAsState(
                            targetValue = if (isExpanded) 180f else 0f,
                            animationSpec = tween(durationMillis = 220),
                            label = "group_chevron_${group.key}"
                        )
                        val (icon, accentColor) = accountLocationVisuals(
                            accountName = group.locationLabel,
                            isPaidOut = group.isPaidOut
                        )

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isExpanded) {
                                    accentColor.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("contribution_group_${group.key}")
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 56.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { toggleGroup(group.key) }
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                        .testTag("contribution_group_header_${group.key}"),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(accentColor.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = group.title,
                                                tint = accentColor,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = group.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${group.contributions.size} ${if (group.contributions.size == 1) "aportación" else "aportaciones"}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "$${formatAmount(group.totalAmount)}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = accentColor
                                        )
                                        Icon(
                                            imageVector = Icons.Default.ExpandMore,
                                            contentDescription = if (isExpanded) "Contraer grupo" else "Desplegar grupo",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .size(20.dp)
                                                .rotate(chevronRotation)
                                        )
                                    }
                                }

                                AnimatedVisibility(
                                    visible = isExpanded,
                                    enter = expandVertically(animationSpec = tween(220)) + fadeIn(animationSpec = tween(180)),
                                    exit = shrinkVertically(animationSpec = tween(180)) + fadeOut(animationSpec = tween(140))
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        HorizontalDivider(
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                            modifier = Modifier.padding(horizontal = 4.dp)
                                        )

                                        group.contributions.forEach { contrib ->
                                            val resolvedAccount = remember(contrib.accountId, contrib.accountName, accountOptions) {
                                                resolveContributionAccountLabel(contrib, accountOptions)
                                            }
                                            Surface(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .clickable { onEditContribution(contrib) }
                                                    .testTag("contribution_item_${contrib.id}"),
                                                shape = RoundedCornerShape(14.dp),
                                                color = MaterialTheme.colorScheme.surface,
                                                border = BorderStroke(
                                                    1.dp,
                                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                                )
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            Text(
                                                                text = cleanNote(contrib.note).ifBlank { "Aporte" },
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = MaterialTheme.colorScheme.onSurface,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                                modifier = Modifier.weight(1f, fill = false)
                                                            )
                                                            if (contrib.isFromWhatsApp) {
                                                                whatsAppBadgeContent(contrib.id)
                                                            }
                                                        }
                                                        Spacer(modifier = Modifier.height(3.dp))
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                        ) {
                                                            Text(
                                                                text = formatDateLabel(contrib.dateMillis),
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                            statusBadgeContent(
                                                                contrib,
                                                                if (contrib.contributionStatus == ContributionStatus.EN_CAJA) {
                                                                    resolvedAccount
                                                                } else {
                                                                    null
                                                                },
                                                                { onToggleContributionStatus(contrib) }
                                                            )
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Text(
                                                            text = "+$${formatAmount(contrib.amount)}",
                                                            style = MaterialTheme.typography.titleSmall,
                                                            fontFamily = JetBrainsMonoFamily,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = if (group.isPaidOut) {
                                                                Color(0xFF3B82F6)
                                                            } else {
                                                                Color(0xFF10B981)
                                                            }
                                                        )
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Icon(
                                                            imageVector = Icons.Default.Edit,
                                                            contentDescription = "Editar o eliminar aporte",
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.size(18.dp)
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
            }

            if (footerContent != null) {
                footerContent()
            }
        }
    }
}
