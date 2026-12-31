package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PaymentPlan
import com.example.ui.components.formatShortDate
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.isDarkThemeActive
import com.example.ui.viewmodel.CashAccountsSummaryUiModel
import com.example.ui.viewmodel.LedgerViewModel.Companion.formatAmount
import com.example.ui.viewmodel.ManualAccountMovementUiModel
import com.example.ui.viewmodel.QuickLoanUiModel
import com.example.ui.viewmodel.ReadyPlanForLoanUiModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Immutable
internal data class NotebookLedgerColors(
    val deskBackdrop: Color,
    val paperSurface: Color,
    val paperSurfaceAlt: Color,
    val pageBorder: Color,
    val pageEdgeStack: Color,
    val ruledLine: Color,
    val marginRule: Color,
    val holeFill: Color,
    val ringMetal: Color,
    val ringHighlight: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val emeraldInk: Color,
    val emeraldWash: Color,
    val crimsonInk: Color,
    val crimsonWash: Color,
    val indigoInk: Color,
    val indigoWash: Color,
    val blueInk: Color,
    val tabInactiveBg: Color
)

@Composable
internal fun rememberNotebookLedgerColors(): NotebookLedgerColors {
    val isDark = isDarkThemeActive
    return remember(isDark) {
        if (isDark) {
            NotebookLedgerColors(
                deskBackdrop = Color(0xFF0A0E17),
                paperSurface = Color(0xFF131A26),
                paperSurfaceAlt = Color(0xFF192232),
                pageBorder = Color(0xFF283548),
                pageEdgeStack = Color(0xFF1E293B),
                ruledLine = Color(0xFF334155).copy(alpha = 0.45f),
                marginRule = Color(0xFFFB7185).copy(alpha = 0.28f),
                holeFill = Color(0xFF0A0E17),
                ringMetal = Color(0xFF64748B),
                ringHighlight = Color(0xFF94A3B8),
                inkPrimary = Color(0xFFF1F5F9),
                inkSecondary = Color(0xFF94A3B8),
                inkMuted = Color(0xFF64748B),
                emeraldInk = Color(0xFF34D399),
                emeraldWash = Color(0xFF064E3B).copy(alpha = 0.34f),
                crimsonInk = Color(0xFFF87171),
                crimsonWash = Color(0xFF7F1D1D).copy(alpha = 0.32f),
                indigoInk = Color(0xFFA5B4FC),
                indigoWash = Color(0xFF312E81).copy(alpha = 0.55f),
                blueInk = Color(0xFF60A5FA),
                tabInactiveBg = Color(0xFF0F1622)
            )
        } else {
            NotebookLedgerColors(
                deskBackdrop = Color(0xFFEBE6DD),
                paperSurface = Color(0xFFFDFBF7),
                paperSurfaceAlt = Color(0xFFF6F2EA),
                pageBorder = Color(0xFFD6CFC2),
                pageEdgeStack = Color(0xFFE5DFD4),
                ruledLine = Color(0xFFCBD5E1).copy(alpha = 0.55f),
                marginRule = Color(0xFFE11D48).copy(alpha = 0.24f),
                holeFill = Color(0xFFDCD5C9),
                ringMetal = Color(0xFF475569),
                ringHighlight = Color(0xFF94A3B8),
                inkPrimary = Color(0xFF1E293B),
                inkSecondary = Color(0xFF64748B),
                inkMuted = Color(0xFF94A3B8),
                emeraldInk = Color(0xFF047857),
                emeraldWash = Color(0xFFECFDF5),
                crimsonInk = Color(0xFFDC2626),
                crimsonWash = Color(0xFFFEF2F2),
                indigoInk = Color(0xFF4338CA),
                indigoWash = Color(0xFFEEF2FF),
                blueInk = Color(0xFF1D4ED8),
                tabInactiveBg = Color(0xFFF1ECE2)
            )
        }
    }
}

/**
 * Tactile minimalist executive notebook canvas:
 * - Warm archival paper (or obsidian ledger in dark mode)
 * - Left binder ring spine + punched holes + vertical margin rule
 * - Subtle right page-stack depth edge
 */
@Composable
internal fun NotebookPageFrame(
    colors: NotebookLedgerColors,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.deskBackdrop)
            .padding(start = 8.dp, end = 10.dp, top = 8.dp, bottom = 0.dp)
    ) {
        // Subtle stacked-page edge peeking on the right side
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 8.dp, top = 3.dp)
                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 14.dp))
                .background(colors.pageEdgeStack)
        )

        // Primary ruled notebook sheet with minimalist left binder rings
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(end = 3.dp),
            shape = RoundedCornerShape(topStart = 4.dp, topEnd = 14.dp),
            color = colors.paperSurface,
            border = BorderStroke(1.dp, colors.pageBorder),
            shadowElevation = 3.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val spineMarginX = 24.dp.toPx()
                        val ringCenterX = 11.dp.toPx()
                        val holeRadius = 3.8.dp.toPx()
                        val ringSpacing = 40.dp.toPx()

                        // Classic delicate vertical margin rule
                        drawLine(
                            color = colors.marginRule,
                            start = Offset(spineMarginX, 0f),
                            end = Offset(spineMarginX, size.height),
                            strokeWidth = 1.dp.toPx()
                        )

                        // Minimalist binder holes and metallic dual-wire rings along the left edge
                        var y = 26.dp.toPx()
                        while (y < size.height - 16.dp.toPx()) {
                            // Punched paper hole
                            drawCircle(
                                color = colors.holeFill,
                                radius = holeRadius,
                                center = Offset(ringCenterX + 2.dp.toPx(), y)
                            )
                            drawCircle(
                                color = colors.pageBorder,
                                radius = holeRadius,
                                center = Offset(ringCenterX + 2.dp.toPx(), y),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 0.8.dp.toPx())
                            )
                            // Sleek wire loop bridging from page edge into hole
                            drawRoundRect(
                                color = colors.ringMetal,
                                topLeft = Offset(0f, y - 1.6.dp.toPx()),
                                size = Size(ringCenterX + 2.5.dp.toPx(), 3.2.dp.toPx()),
                                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                            )
                            drawLine(
                                color = colors.ringHighlight,
                                start = Offset(1.dp.toPx(), y - 0.6.dp.toPx()),
                                end = Offset(ringCenterX + 1.5.dp.toPx(), y - 0.6.dp.toPx()),
                                strokeWidth = 0.8.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            y += ringSpacing
                        }
                    }
                    .padding(start = 26.dp)
            ) {
                content()
            }
        }
    }
}

@Composable
internal fun NotebookLedgerMasthead(
    summary: CashAccountsSummaryUiModel,
    colors: NotebookLedgerColors,
    modifier: Modifier = Modifier
) {
    val dateStamp = remember {
        SimpleDateFormat("dd MMM yyyy", Locale("es", "MX"))
            .format(Date())
            .uppercase(Locale.ROOT)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("cash_accounts_summary_card")
            .padding(top = 6.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Editorial Ledger Header Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "LIBRETA DE CUENTAS",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = JetBrainsMonoFamily,
                letterSpacing = 1.4.sp,
                color = colors.inkPrimary
            )
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = colors.paperSurfaceAlt,
                border = BorderStroke(0.75.dp, colors.pageBorder)
            ) {
                Text(
                    text = dateStamp,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    fontFamily = JetBrainsMonoFamily,
                    letterSpacing = 0.6.sp,
                    color = colors.inkSecondary,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
        }

        HorizontalDivider(thickness = 1.25.dp, color = colors.inkPrimary.copy(alpha = 0.25f))

        // Main Total Balance with classic double-line bookkeeping underline
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "DINERO FÍSICO / VIRTUAL TOTAL",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.9.sp,
                color = colors.inkSecondary
            )
            Text(
                text = "$${formatAmount(summary.totalAvailableAcrossAccounts)}",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = 34.sp,
                    letterSpacing = (-0.8).sp
                ),
                fontWeight = FontWeight.ExtraBold,
                fontFamily = JetBrainsMonoFamily,
                color = colors.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("total_available_across_accounts_text")
            )
            Spacer(modifier = Modifier.height(2.dp))
            // Classic bookkeeping double-underline accent
            HorizontalDivider(thickness = 1.25.dp, color = colors.emeraldInk.copy(alpha = 0.7f))
            Spacer(modifier = Modifier.height(2.dp))
            HorizontalDivider(thickness = 0.75.dp, color = colors.emeraldInk.copy(alpha = 0.35f))
        }

        // Clean 2-column ruled breakdown: De Aportaciones | Ingresos Manuales
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "DE APORTACIONES",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp,
                    color = colors.inkSecondary
                )
                Text(
                    text = "$${formatAmount(summary.netContributionsAvailable)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = JetBrainsMonoFamily,
                    color = colors.emeraldInk,
                    modifier = Modifier.testTag("net_contributions_available_text")
                )
            }

            Box(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .width(1.dp)
                    .height(34.dp)
                    .background(colors.ruledLine)
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "INGRESOS MANUALES",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp,
                    color = colors.inkSecondary
                )
                Text(
                    text = "$${formatAmount(summary.manualIncomesTotal)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = JetBrainsMonoFamily,
                    color = colors.blueInk,
                    modifier = Modifier.testTag("manual_incomes_total_text")
                )
            }
        }

        HorizontalDivider(thickness = 1.dp, color = colors.ruledLine)
    }
}

@Composable
internal fun NotebookDividerTabs(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    colors: NotebookLedgerColors,
    modifier: Modifier = Modifier
) {
    val tabs = listOf("Planes Completados", "Ingresos Manuales")
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            tabs.forEachIndexed { idx, label ->
                val selected = selectedTab == idx
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                        .clickable { onSelectTab(idx) }
                        .testTag(if (idx == 0) "tab_planes_completados" else "tab_ingresos_manuales"),
                    shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
                    color = if (selected) colors.paperSurface else colors.tabInactiveBg,
                    border = BorderStroke(
                        width = if (selected) 1.25.dp else 0.75.dp,
                        color = if (selected) colors.inkPrimary.copy(alpha = 0.35f) else colors.pageBorder
                    )
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (selected) 3.dp else 0.dp)
                                .background(colors.indigoInk)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 11.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                color = if (selected) colors.inkPrimary else colors.inkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = colors.inkPrimary.copy(alpha = 0.28f))
    }
}

@Composable
internal fun NotebookCashCountBar(
    checkedCount: Int,
    totalCount: Int,
    verifiedAmount: Double,
    unverifiedAmount: Double,
    assignedFolderCount: Int,
    onResetChecklist: () -> Unit,
    colors: NotebookLedgerColors,
    modifier: Modifier = Modifier
) {
    val allVerified = totalCount > 0 && checkedCount >= totalCount
    val targetProgress = if (totalCount > 0) (checkedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f) else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 300),
        label = "notebookCashCountProgress"
    )
    val bgColor by animateColorAsState(
        targetValue = if (allVerified) colors.emeraldWash else colors.paperSurfaceAlt,
        label = "notebookCashCountBg"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("cash_count_summary_card"),
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        border = BorderStroke(
            width = 1.dp,
            color = if (allVerified) colors.emeraldInk.copy(alpha = 0.45f) else colors.pageBorder
        )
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
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = if (allVerified) colors.emeraldInk else colors.indigoInk,
                        modifier = Modifier.size(16.dp)
                    )
                    Column {
                        Text(
                            text = if (allVerified) "CAJA VERIFICADA AL 100%" else "CONTEO DE CAJA",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = JetBrainsMonoFamily,
                            letterSpacing = 0.6.sp,
                            color = if (allVerified) colors.emeraldInk else colors.inkPrimary
                        )
                        Text(
                            text = "$checkedCount/$totalCount confirmadas • $assignedFolderCount hojas asignadas",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkSecondary
                        )
                    }
                }

                if (checkedCount > 0) {
                    TextButton(
                        onClick = onResetChecklist,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("reset_cash_count_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Reiniciar conteo de caja",
                            tint = colors.inkSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Reiniciar",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.inkSecondary
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "Confirmado:",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkSecondary
                    )
                    Text(
                        text = "$${formatAmount(verifiedAmount)}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = JetBrainsMonoFamily,
                        color = colors.emeraldInk,
                        modifier = Modifier.testTag("cash_count_verified_total")
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "Pendiente:",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkSecondary
                    )
                    Text(
                        text = "$${formatAmount(unverifiedAmount)}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = JetBrainsMonoFamily,
                        color = colors.inkPrimary,
                        modifier = Modifier.testTag("cash_count_unverified_total")
                    )
                }
            }

            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = colors.emeraldInk,
                trackColor = colors.ruledLine
            )
        }
    }
}

/**
 * Interactive 14-sheet folder binder index ribbon (A1–A14) letting the user see occupied vs free
 * sheets at a glance and optionally filter the ledger to a single sheet.
 */
@Composable
internal fun NotebookFolderIndexStrip(
    occupiedSlots: Set<String>,
    selectedSlotFilter: String?,
    onSelectSlotFilter: (String?) -> Unit,
    colors: NotebookLedgerColors,
    modifier: Modifier = Modifier
) {
    val freeCount = (PaymentPlan.WALLET_FOLDER_SLOTS.size - occupiedSlots.size).coerceAtLeast(0)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("notebook_folder_index_strip"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "ÍNDICE DE CARTERA (A1–A14)",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = JetBrainsMonoFamily,
                letterSpacing = 0.7.sp,
                color = colors.inkSecondary
            )
            Text(
                text = "${occupiedSlots.size} en uso • $freeCount libres",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFamily,
                color = colors.inkMuted
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val isAllSelected = selectedSlotFilter == null
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(role = Role.Tab) { onSelectSlotFilter(null) }
                    .testTag("notebook_folder_filter_all"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isAllSelected) colors.inkPrimary else colors.paperSurfaceAlt,
                    border = BorderStroke(
                        0.8.dp,
                        if (isAllSelected) colors.inkPrimary else colors.pageBorder
                    )
                ) {
                    Text(
                        text = "Todas",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isAllSelected) colors.paperSurface else colors.inkSecondary,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
            }

            PaymentPlan.WALLET_FOLDER_SLOTS.forEach { slot ->
                val isOccupied = slot in occupiedSlots
                val isSelected = selectedSlotFilter == slot
                val bg = when {
                    isSelected -> colors.indigoInk
                    isOccupied -> colors.indigoWash
                    else -> Color.Transparent
                }
                val fg = when {
                    isSelected -> Color.White
                    isOccupied -> colors.indigoInk
                    else -> colors.inkMuted.copy(alpha = 0.7f)
                }
                val border = when {
                    isSelected -> colors.indigoInk
                    isOccupied -> colors.indigoInk.copy(alpha = 0.45f)
                    else -> colors.ruledLine
                }

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(
                            enabled = isOccupied || isSelected,
                            role = Role.Tab
                        ) {
                            onSelectSlotFilter(if (isSelected) null else slot)
                        }
                        .semantics {
                            contentDescription = if (isOccupied) {
                                "Hoja $slot ocupada, tocar para filtrar"
                            } else {
                                "Hoja $slot libre"
                            }
                        }
                        .testTag("notebook_folder_index_$slot"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = bg,
                        border = BorderStroke(0.8.dp, border)
                    ) {
                        Text(
                            text = slot,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isOccupied || isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                            fontFamily = JetBrainsMonoFamily,
                            color = fg,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun NotebookLedgerColumnHeader(
    colors: NotebookLedgerColors,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "✓  HOJA",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = JetBrainsMonoFamily,
                letterSpacing = 0.6.sp,
                color = colors.inkMuted,
                modifier = Modifier.width(96.dp)
            )
            Text(
                text = "CUENTA",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = JetBrainsMonoFamily,
                letterSpacing = 0.6.sp,
                color = colors.inkMuted,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "EN CAJA",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = JetBrainsMonoFamily,
                letterSpacing = 0.6.sp,
                color = colors.inkMuted,
                textAlign = TextAlign.End
            )
        }
        HorizontalDivider(thickness = 1.25.dp, color = colors.inkPrimary.copy(alpha = 0.25f))
    }
}

@Composable
private fun NotebookFolderTabSticker(
    folderSlot: String,
    planId: String,
    colors: NotebookLedgerColors,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasSlot = folderSlot.isNotBlank()
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(6.dp))
            .clickable(role = Role.Button) { onClick() }
            .semantics {
                contentDescription = if (hasSlot) {
                    "Hoja asignada $folderSlot, tocar para cambiar"
                } else {
                    "Asignar hoja de cartera A1 a A14"
                }
            }
            .testTag("ready_plan_folder_btn_$planId"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = if (hasSlot) colors.indigoWash else Color.Transparent,
            border = BorderStroke(
                width = 0.9.dp,
                color = if (hasSlot) colors.indigoInk.copy(alpha = 0.5f) else colors.pageBorder
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = if (hasSlot) Icons.Default.Folder else Icons.Default.FolderOpen,
                    contentDescription = null,
                    tint = if (hasSlot) colors.indigoInk else colors.inkMuted,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = if (hasSlot) folderSlot else "+",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = JetBrainsMonoFamily,
                    color = if (hasSlot) colors.indigoInk else colors.inkSecondary
                )
            }
        }
    }
}

@Composable
internal fun NotebookLedgerSingleRow(
    item: ReadyPlanForLoanUiModel,
    isChecked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onFolderSlotClick: () -> Unit,
    onClick: () -> Unit,
    colors: NotebookLedgerColors,
    modifier: Modifier = Modifier
) {
    val plan = item.planUi.plan
    val folderSlot = plan.normalizedWalletFolderSlot
    val progressPercent = Math.round(item.progressFraction * 100f).coerceIn(0, 100)
    val rowBg by animateColorAsState(
        targetValue = if (isChecked) colors.emeraldWash else Color.Transparent,
        label = "notebookSingleRowBg"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(rowBg)
            .clickable { onClick() }
            .testTag("ready_plan_loan_card_${plan.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = isChecked,
                onCheckedChange = onCheckedChange,
                colors = CheckboxDefaults.colors(
                    checkedColor = colors.emeraldInk,
                    checkmarkColor = Color.White,
                    uncheckedColor = colors.inkMuted
                ),
                modifier = Modifier
                    .semantics {
                        contentDescription = if (isChecked) {
                            "Desmarcar verificación de efectivo para ${plan.displayLabel}"
                        } else {
                            "Confirmar que el monto de ${plan.displayLabel} coincide en caja"
                        }
                    }
                    .testTag("ready_plan_checkbox_${plan.id}")
            )

            NotebookFolderTabSticker(
                folderSlot = folderSlot,
                planId = plan.id,
                colors = colors,
                onClick = onFolderSlotClick
            )

            Spacer(modifier = Modifier.width(6.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = plan.displayLabel.replace(" & [", " ["),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val hasPartialDelivered = item.planUi.pagadoAmount > 0.009
                Text(
                    text = buildString {
                        append("Meta $${formatAmount(item.targetAmount)}")
                        if (hasPartialDelivered) {
                            append(" • Pag. $${formatAmount(item.planUi.pagadoAmount)}")
                        }
                        append(" • $progressPercent%")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                LinearProgressIndicator(
                    progress = { item.progressFraction },
                    modifier = Modifier
                        .fillMaxWidth(0.88f)
                        .height(2.5.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = colors.emeraldInk,
                    trackColor = colors.ruledLine
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "$${formatAmount(item.availableToLoan)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = JetBrainsMonoFamily,
                    color = colors.emeraldInk
                )
                if (item.loanedAmount > 0.009) {
                    Text(
                        text = "-$${formatAmount(item.loanedAmount)} prest.",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        fontFamily = JetBrainsMonoFamily,
                        color = colors.crimsonInk
                    )
                } else if (isChecked) {
                    Text(
                        text = "Verificado",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.emeraldInk
                    )
                }
            }
        }
        HorizontalDivider(thickness = 0.8.dp, color = colors.ruledLine)
    }
}

@Composable
internal fun NotebookLedgerGroupedRow(
    group: ReadyAccountListEntry.GroupedAccounts,
    checkedPlanIds: Set<String>,
    onToggleAllChecked: (Boolean) -> Unit,
    onToggleItemChecked: (planId: String, checked: Boolean) -> Unit,
    onFolderSlotClick: () -> Unit,
    onSelectItemForQuickLoan: (ReadyPlanForLoanUiModel) -> Unit,
    onUngroupCustomGroup: (() -> Unit)? = null,
    colors: NotebookLedgerColors,
    modifier: Modifier = Modifier
) {
    var isExpanded by rememberSaveable(group.groupKey) { mutableStateOf(false) }

    val totalCount = group.items.size
    val checkedInGroup = group.items.count { it.planUi.plan.id in checkedPlanIds }
    val allChecked = totalCount > 0 && checkedInGroup == totalCount
    val progressPercent = Math.round(group.progressFraction * 100f).coerceIn(0, 100)

    val isValesGroup = group.groupLabel.equals("Vales", ignoreCase = true)
    val isNeloGroup = group.groupLabel.equals("Nelo", ignoreCase = true)
    val groupIcon = when {
        isValesGroup -> Icons.Default.ConfirmationNumber
        isNeloGroup -> Icons.Default.CreditCard
        else -> Icons.Default.FolderCopy
    }
    val countUnitSingular = if (isValesGroup) "vale" else "cuenta"
    val countUnitPlural = if (isValesGroup) "vales" else "cuentas"

    val rowBg by animateColorAsState(
        targetValue = if (allChecked) colors.emeraldWash else Color.Transparent,
        label = "notebookGroupRowBg"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(rowBg)
            .testTag("ready_grouped_card_${group.groupKey}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { isExpanded = !isExpanded }
                .padding(end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = allChecked,
                onCheckedChange = onToggleAllChecked,
                colors = CheckboxDefaults.colors(
                    checkedColor = colors.emeraldInk,
                    checkmarkColor = Color.White,
                    uncheckedColor = colors.inkMuted
                ),
                modifier = Modifier
                    .semantics {
                        contentDescription = if (allChecked) {
                            "Desmarcar todas las cuentas de ${group.groupLabel}"
                        } else {
                            "Confirmar que el monto total de ${group.groupLabel} coincide en caja"
                        }
                    }
                    .testTag("ready_group_checkbox_${group.groupKey}")
            )

            NotebookFolderTabSticker(
                folderSlot = group.primaryFolderSlot,
                planId = "group_${group.groupKey}",
                colors = colors,
                onClick = onFolderSlotClick
            )

            Spacer(modifier = Modifier.width(6.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = groupIcon,
                        contentDescription = null,
                        tint = colors.indigoInk,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = group.groupLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text(
                        text = "($totalCount)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        fontFamily = JetBrainsMonoFamily,
                        color = colors.indigoInk
                    )
                }

                Text(
                    text = buildString {
                        append("$totalCount ${if (totalCount == 1) countUnitSingular else countUnitPlural}")
                        append(" • Meta $${formatAmount(group.totalTargetAmount)}")
                        if (checkedInGroup in 1 until totalCount) {
                            append(" • $checkedInGroup/$totalCount ✓")
                        } else {
                            append(" • $progressPercent%")
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                LinearProgressIndicator(
                    progress = { group.progressFraction },
                    modifier = Modifier
                        .fillMaxWidth(0.88f)
                        .height(2.5.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = colors.emeraldInk,
                    trackColor = colors.ruledLine
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "$${formatAmount(group.totalAvailableToLoan)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = JetBrainsMonoFamily,
                    color = colors.emeraldInk
                )
                if (group.totalLoanedAmount > 0.009) {
                    Text(
                        text = "-$${formatAmount(group.totalLoanedAmount)} prest.",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        fontFamily = JetBrainsMonoFamily,
                        color = colors.crimsonInk
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = if (isExpanded) "Ocultar" else "Detalle",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.indigoInk
                    )
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (isExpanded) "Ocultar ${group.groupLabel}" else "Expandir ${group.groupLabel}",
                        tint = colors.indigoInk,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.paperSurfaceAlt.copy(alpha = 0.72f))
                    .padding(start = 18.dp, end = 6.dp, top = 2.dp, bottom = 6.dp)
            ) {
                group.items.forEachIndexed { idx, subItem ->
                    val plan = subItem.planUi.plan
                    val itemChecked = plan.id in checkedPlanIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (itemChecked) colors.emeraldWash else Color.Transparent)
                            .clickable { onSelectItemForQuickLoan(subItem) }
                            .padding(end = 4.dp, top = 2.dp, bottom = 2.dp)
                            .testTag("ready_group_subitem_${plan.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (idx == group.items.lastIndex) "└" else "├",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFamily,
                            color = colors.inkMuted
                        )
                        Checkbox(
                            checked = itemChecked,
                            onCheckedChange = { checked -> onToggleItemChecked(plan.id, checked) },
                            colors = CheckboxDefaults.colors(
                                checkedColor = colors.emeraldInk,
                                checkmarkColor = Color.White,
                                uncheckedColor = colors.inkMuted
                            ),
                            modifier = Modifier
                                .semantics {
                                    contentDescription = "Confirmar efectivo de ${plan.displayLabel}"
                                }
                                .testTag("ready_plan_checkbox_${plan.id}")
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = plan.displayLabel.replace(" & [", " ["),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Meta $${formatAmount(subItem.targetAmount)} • Toca para prestar",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "$${formatAmount(subItem.availableToLoan)}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = JetBrainsMonoFamily,
                                color = colors.emeraldInk
                            )
                            if (subItem.loanedAmount > 0.009) {
                                Text(
                                    text = "-$${formatAmount(subItem.loanedAmount)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFamily,
                                    color = colors.crimsonInk
                                )
                            }
                        }
                    }
                    if (idx < group.items.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 18.dp),
                            thickness = 0.6.dp,
                            color = colors.ruledLine
                        )
                    }
                }

                if (group.isCustomGroup && onUngroupCustomGroup != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = onUngroupCustomGroup,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("ungroup_custom_group_${group.groupKey}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.LinkOff,
                                contentDescription = "Separar grupo ${group.groupLabel}",
                                tint = colors.inkSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Separar grupo",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.inkSecondary
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(thickness = 0.8.dp, color = colors.ruledLine)
    }
}

@Composable
internal fun NotebookActiveLoanRow(
    loan: QuickLoanUiModel,
    onReturnClick: () -> Unit,
    colors: NotebookLedgerColors,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onReturnClick() }
            .testTag("active_quick_loan_card_${loan.transferId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(38.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(colors.crimsonInk)
            )
            Spacer(modifier = Modifier.width(10.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = loan.reason,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "De: ${loan.planLabel} • ${formatShortDate(loan.dateMillis)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$${formatAmount(loan.amount)}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = JetBrainsMonoFamily,
                    color = colors.crimsonInk
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button) { onReturnClick() }
                    .testTag("return_quick_loan_btn_${loan.transferId}"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = colors.emeraldWash,
                    border = BorderStroke(0.9.dp, colors.emeraldInk.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Devolver",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = colors.emeraldInk
                        )
                        Icon(
                            imageVector = Icons.Default.Replay,
                            contentDescription = "Devolver dinero",
                            tint = colors.emeraldInk,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
        HorizontalDivider(thickness = 0.8.dp, color = colors.ruledLine)
    }
}

@Composable
internal fun NotebookManualMovementRow(
    movement: ManualAccountMovementUiModel,
    onDelete: () -> Unit,
    colors: NotebookLedgerColors,
    modifier: Modifier = Modifier
) {
    val accent = if (movement.isIncome) colors.emeraldInk else colors.crimsonInk
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 0.dp, top = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = movement.concept,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${movement.accountName} • ${formatShortDate(movement.dateMillis)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                    color = colors.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = (if (movement.isIncome) "+" else "-") + "$${formatAmount(movement.amount)}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = JetBrainsMonoFamily,
                    color = accent
                )
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Eliminar movimiento manual",
                        tint = colors.inkMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        HorizontalDivider(thickness = 0.8.dp, color = colors.ruledLine)
    }
}
