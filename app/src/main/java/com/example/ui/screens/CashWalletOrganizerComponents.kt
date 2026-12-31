package com.example.ui.screens

import android.content.Context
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PaymentPlan
import com.example.ui.components.SafeModalDialog
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.isDarkThemeActive
import com.example.ui.viewmodel.LedgerViewModel.Companion.formatAmount
import com.example.ui.viewmodel.ReadyPlanForLoanUiModel
import java.util.Locale

/**
 * Lightweight local persistence for the physical cash-counting verification checklist
 * inside the "CUENTAS LISTAS" list.
 */
internal object CashCountChecklistStore {
    private const val PREFS_NAME = "cash_count_checklist_prefs"
    private const val KEY_CHECKED_PLAN_IDS = "checked_ready_plan_ids"

    fun loadCheckedPlanIds(context: Context): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getStringSet(KEY_CHECKED_PLAN_IDS, emptySet())?.toSet() ?: emptySet()
    }

    fun saveCheckedPlanIds(context: Context, ids: Set<String>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putStringSet(KEY_CHECKED_PLAN_IDS, ids.toSet()).apply()
    }
}

/**
 * Display model for "CUENTAS LISTAS": groups all "Vale" accounts into one single card
 * and sorts every entry in A1 -> A14 folder order (followed by unassigned accounts).
 */
internal sealed class ReadyAccountListEntry {
    abstract val sortFolderIndex: Int
    abstract val sortLabel: String

    data class SinglePlan(
        val item: ReadyPlanForLoanUiModel
    ) : ReadyAccountListEntry() {
        override val sortFolderIndex: Int
            get() = item.planUi.plan.walletFolderSortIndex
        override val sortLabel: String
            get() = item.planUi.plan.displayLabel.replace(" & [", " [")
    }

    data class GroupedVales(
        val items: List<ReadyPlanForLoanUiModel>
    ) : ReadyAccountListEntry() {
        val totalAvailableToLoan: Double
            get() = items.sumOf { it.availableToLoan }
        val totalTargetAmount: Double
            get() = items.sumOf { it.targetAmount }
        val totalLoanedAmount: Double
            get() = items.sumOf { it.loanedAmount }
        val totalPagadoAmount: Double
            get() = items.sumOf { it.planUi.pagadoAmount }
        val progressFraction: Float
            get() = if (totalTargetAmount > 0.0) {
                ((totalAvailableToLoan + totalLoanedAmount + totalPagadoAmount) / totalTargetAmount)
                    .toFloat()
                    .coerceIn(0f, 1f)
            } else {
                1f
            }
        val primaryFolderSlot: String
            get() = items
                .map { it.planUi.plan.normalizedWalletFolderSlot }
                .filter { it.isNotEmpty() }
                .minByOrNull { PaymentPlan.walletFolderSlotSortIndex(it) }
                .orEmpty()

        override val sortFolderIndex: Int
            get() = items.minOfOrNull { it.planUi.plan.walletFolderSortIndex } ?: Int.MAX_VALUE
        override val sortLabel: String
            get() = "Vales"
    }
}

internal fun buildOrderedReadyAccountEntries(
    readyPlans: List<ReadyPlanForLoanUiModel>
): List<ReadyAccountListEntry> {
    if (readyPlans.isEmpty()) return emptyList()
    val (valePlans, regularPlans) = readyPlans.partition { it.planUi.plan.isValePlan }
    val entries = mutableListOf<ReadyAccountListEntry>()

    regularPlans.forEach { item ->
        entries.add(ReadyAccountListEntry.SinglePlan(item))
    }
    if (valePlans.isNotEmpty()) {
        val orderedVales = valePlans.sortedWith(
            compareBy<ReadyPlanForLoanUiModel> { it.planUi.plan.walletFolderSortIndex }
                .thenBy { it.planUi.plan.displayLabel.lowercase(Locale.ROOT) }
        )
        entries.add(ReadyAccountListEntry.GroupedVales(orderedVales))
    }

    return entries.sortedWith(
        compareBy<ReadyAccountListEntry> { it.sortFolderIndex }
            .thenBy { it.sortLabel.lowercase(Locale.ROOT) }
    )
}

internal sealed class FolderSlotPickerTarget {
    abstract val title: String
    abstract val availableAmount: Double
    abstract val currentSlot: String
    abstract val excludedPlanIds: Set<String>

    data class SinglePlan(
        val item: ReadyPlanForLoanUiModel
    ) : FolderSlotPickerTarget() {
        override val title: String
            get() = item.planUi.plan.displayLabel.replace(" & [", " [")
        override val availableAmount: Double
            get() = item.availableToLoan
        override val currentSlot: String
            get() = item.planUi.plan.normalizedWalletFolderSlot
        override val excludedPlanIds: Set<String>
            get() = setOf(item.planUi.plan.id)
    }

    data class GroupedVales(
        val group: ReadyAccountListEntry.GroupedVales
    ) : FolderSlotPickerTarget() {
        override val title: String
            get() = "Vales (${group.items.size} ${if (group.items.size == 1) "cuenta" else "cuentas"})"
        override val availableAmount: Double
            get() = group.totalAvailableToLoan
        override val currentSlot: String
            get() = group.primaryFolderSlot
        override val excludedPlanIds: Set<String>
            get() = group.items.map { it.planUi.plan.id }.toSet()
    }
}

@Composable
internal fun CashCountProgressSummaryCard(
    checkedCount: Int,
    totalCount: Int,
    verifiedAmount: Double,
    unverifiedAmount: Double,
    assignedFolderCount: Int,
    onResetChecklist: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isDarkThemeActive
    val allVerified = totalCount > 0 && checkedCount >= totalCount
    val targetProgress = if (totalCount > 0) (checkedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f) else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 320),
        label = "cashCountProgress"
    )
    val accentEmerald = Color(0xFF10B981)
    val borderColor by animateColorAsState(
        targetValue = if (allVerified) {
            accentEmerald.copy(alpha = 0.6f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
        },
        label = "cashCountBorder"
    )
    val containerColor by animateColorAsState(
        targetValue = if (allVerified) {
            if (isDark) Color(0xFF064E3B).copy(alpha = 0.35f) else Color(0xFFECFDF5)
        } else {
            MaterialTheme.colorScheme.surface
        },
        label = "cashCountBg"
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("cash_count_summary_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = if (allVerified) accentEmerald else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = if (allVerified) "¡Caja verificada al 100%!" else "Conteo de Caja",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (allVerified) {
                                if (isDark) Color(0xFF6EE7B7) else Color(0xFF047857)
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                        Text(
                            text = "$checkedCount de $totalCount confirmadas • Orden A1–A14 ($assignedFolderCount con hoja)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Reiniciar",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = if (isDark) Color(0xFF0F172A).copy(alpha = 0.6f) else Color(0xFFF0FDF4),
                    border = BorderStroke(1.dp, accentEmerald.copy(alpha = 0.25f))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "Confirmado en caja",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$${formatAmount(verifiedAmount)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = JetBrainsMonoFamily,
                            color = accentEmerald,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("cash_count_verified_total")
                        )
                    }
                }

                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "Por confirmar",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$${formatAmount(unverifiedAmount)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = JetBrainsMonoFamily,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("cash_count_unverified_total")
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = accentEmerald,
                trackColor = if (isDark) Color(0xFF1E293B) else Color(0xFFE2E8F0)
            )
        }
    }
}

@Composable
internal fun GroupedValesReadyCard(
    group: ReadyAccountListEntry.GroupedVales,
    checkedPlanIds: Set<String>,
    onToggleAllChecked: (Boolean) -> Unit,
    onToggleItemChecked: (planId: String, checked: Boolean) -> Unit,
    onFolderSlotClick: () -> Unit,
    onSelectItemForQuickLoan: (ReadyPlanForLoanUiModel) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isDarkThemeActive
    var isExpanded by rememberSaveable { mutableStateOf(false) }

    val totalCount = group.items.size
    val checkedInGroup = group.items.count { it.planUi.plan.id in checkedPlanIds }
    val allChecked = totalCount > 0 && checkedInGroup == totalCount
    val accentEmerald = Color(0xFF10B981)
    val valeAccent = if (isDark) Color(0xFFC084FC) else Color(0xFF7C3AED)

    val cardContainerColor = if (allChecked) {
        if (isDark) Color(0xFF064E3B).copy(alpha = 0.28f) else Color(0xFFF0FDF4)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val cardBorderColor = when {
        allChecked -> accentEmerald.copy(alpha = 0.55f)
        else -> valeAccent.copy(alpha = 0.35f)
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ready_vales_grouped_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardContainerColor),
        border = BorderStroke(if (allChecked) 1.5.dp else 1.25.dp, cardBorderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { isExpanded = !isExpanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Checkbox(
                    checked = allChecked,
                    onCheckedChange = onToggleAllChecked,
                    colors = CheckboxDefaults.colors(
                        checkedColor = accentEmerald,
                        checkmarkColor = Color.White,
                        uncheckedColor = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .semantics {
                            contentDescription = if (allChecked) {
                                "Desmarcar todas las cuentas de Vales"
                            } else {
                                "Confirmar que el monto total de Vales coincide en caja"
                            }
                        }
                        .testTag("ready_vales_group_checkbox")
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ConfirmationNumber,
                            contentDescription = null,
                            tint = valeAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Vales",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = valeAccent.copy(alpha = if (isDark) 0.22f else 0.12f)
                        ) {
                            Text(
                                text = "$totalCount ${if (totalCount == 1) "vale" else "vales"}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = valeAccent,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = "Meta total: $${formatAmount(group.totalTargetAmount)}" +
                            if (group.totalPagadoAmount > 0.009) {
                                " • Pagado: $${formatAmount(group.totalPagadoAmount)}"
                            } else {
                                ""
                            },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (checkedInGroup > 0) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = accentEmerald,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (allChecked) {
                                    "Todos confirmados en caja"
                                } else {
                                    "$checkedInGroup de $totalCount confirmados en caja"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) Color(0xFF6EE7B7) else Color(0xFF047857)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    Text(
                        text = "$${formatAmount(group.totalAvailableToLoan)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = accentEmerald
                    )
                    if (group.totalLoanedAmount > 0.009) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFFFEE2E2)
                        ) {
                            Text(
                                text = "-$${formatAmount(group.totalLoanedAmount)} prestado",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFEF4444),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Text(
                            text = if (isExpanded) "Ocultar" else "Ver detalle",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Icon(
                            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (isExpanded) "Ocultar vales" else "Mostrar vales",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            val progressPercent = Math.round(group.progressFraction * 100f).coerceIn(0, 100)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WalletFolderSlotBadgeButton(
                    folderSlot = group.primaryFolderSlot,
                    planId = "vales_group",
                    onClick = onFolderSlotClick
                )

                LinearProgressIndicator(
                    progress = { group.progressFraction },
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = accentEmerald,
                    trackColor = if (isDark) Color(0xFF1E293B) else Color(0xFFE2E8F0)
                )
                Text(
                    text = "$progressPercent%",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (progressPercent >= 100) accentEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    )
                    group.items.forEach { valeItem ->
                        val plan = valeItem.planUi.plan
                        val itemChecked = plan.id in checkedPlanIds
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectItemForQuickLoan(valeItem) }
                                .testTag("ready_vale_subitem_${plan.id}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (itemChecked) {
                                if (isDark) Color(0xFF064E3B).copy(alpha = 0.28f) else Color(0xFFECFDF5)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (itemChecked) {
                                    accentEmerald.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(end = 12.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Checkbox(
                                    checked = itemChecked,
                                    onCheckedChange = { checked ->
                                        onToggleItemChecked(plan.id, checked)
                                    },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = accentEmerald,
                                        checkmarkColor = Color.White,
                                        uncheckedColor = MaterialTheme.colorScheme.outline
                                    ),
                                    modifier = Modifier
                                        .semantics {
                                            contentDescription = "Confirmar efectivo de ${plan.displayLabel}"
                                        }
                                        .testTag("ready_plan_checkbox_${plan.id}")
                                )

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = plan.displayLabel.replace(" & [", " ["),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Meta: $${formatAmount(valeItem.targetAmount)} • Toca para prestar",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "$${formatAmount(valeItem.availableToLoan)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = accentEmerald
                                    )
                                    if (valeItem.loanedAmount > 0.009) {
                                        Text(
                                            text = "-$${formatAmount(valeItem.loanedAmount)} prestado",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFEF4444)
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

@Composable
internal fun WalletFolderSlotBadgeButton(
    folderSlot: String,
    planId: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isDarkThemeActive
    val hasSlot = folderSlot.isNotBlank()
    val containerColor = if (hasSlot) {
        if (isDark) Color(0xFF312E81).copy(alpha = 0.8f) else Color(0xFFEEF2FF)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    }
    val contentColor = if (hasSlot) {
        if (isDark) Color(0xFFC7D2FE) else Color(0xFF4338CA)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val borderColor = if (hasSlot) {
        if (isDark) Color(0xFF6366F1).copy(alpha = 0.6f) else Color(0xFFA5B4FC)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button) { onClick() }
            .semantics {
                contentDescription = if (hasSlot) {
                    "Carpeta asignada $folderSlot, tocar para cambiar hoja"
                } else {
                    "Asignar hoja de cartera A1 a A14"
                }
            }
            .testTag("ready_plan_folder_btn_$planId"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = containerColor,
            border = BorderStroke(1.dp, borderColor)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = if (hasSlot) Icons.Default.Folder else Icons.Default.FolderOpen,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (hasSlot) folderSlot else "+ Hoja",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = if (hasSlot) JetBrainsMonoFamily else MaterialTheme.typography.labelMedium.fontFamily,
                    color = contentColor,
                    letterSpacing = if (hasSlot) 0.5.sp else 0.sp
                )
            }
        }
    }
}

@Composable
internal fun WalletFolderSlotPickerDialog(
    target: FolderSlotPickerTarget,
    allReadyPlans: List<ReadyPlanForLoanUiModel>,
    onSelectSlot: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = isDarkThemeActive
    val currentSlot = target.currentSlot
    val excludedIds = target.excludedPlanIds
    val slotOccupantsMap = allReadyPlans
        .filter { it.planUi.plan.id !in excludedIds && it.planUi.plan.normalizedWalletFolderSlot.isNotEmpty() }
        .groupBy { it.planUi.plan.normalizedWalletFolderSlot }

    SafeModalDialog(
        onDismissRequest = onDismiss,
        maxWidth = 480.dp,
        horizontalMargin = 16.dp,
        verticalMargin = 14.dp
    ) { maxAvailableHeight ->
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxAvailableHeight)
                .testTag("wallet_folder_slot_picker_dialog"),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isDark) Color(0xFF312E81) else Color(0xFFEEF2FF)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Folder,
                                contentDescription = null,
                                tint = if (isDark) Color(0xFFC7D2FE) else Color(0xFF4338CA),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Hoja de Cartera (A1–A14)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "${target.title} • $${formatAmount(target.availableAmount)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_wallet_folder_picker_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar selector de hoja"
                        )
                    }
                }

                Text(
                    text = "Selecciona la hoja folder de tu cartera organizadora donde guardas este dinero para ubicarla al instante.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val slotRows = PaymentPlan.WALLET_FOLDER_SLOTS.chunked(2)
                    slotRows.forEach { rowSlots ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowSlots.forEach { slot ->
                                val isSelected = currentSlot == slot
                                val occupants = slotOccupantsMap[slot].orEmpty()
                                val isOccupied = occupants.isNotEmpty()
                                val subtitle = when {
                                    isSelected -> "Hoja actual"
                                    occupants.all { it.planUi.plan.isValePlan } && occupants.isNotEmpty() ->
                                        "Vales (${occupants.size})"
                                    occupants.size == 1 -> occupants.first().planUi.plan.displayLabel
                                        .replace(" & [", " [")
                                    occupants.size > 1 -> "${occupants.size} cuentas aquí"
                                    else -> "Hoja libre"
                                }

                                val tileBg = when {
                                    isSelected -> if (isDark) Color(0xFF312E81) else Color(0xFFEEF2FF)
                                    isOccupied -> if (isDark) Color(0xFF1E293B) else Color(0xFFFFFBEB)
                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                }
                                val tileBorder = when {
                                    isSelected -> if (isDark) Color(0xFF818CF8) else Color(0xFF4F46E5)
                                    isOccupied -> if (isDark) Color(0xFFF59E0B).copy(alpha = 0.45f) else Color(0xFFFCD34D)
                                    else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                }
                                val badgeColor = when {
                                    isSelected -> if (isDark) Color(0xFFC7D2FE) else Color(0xFF4338CA)
                                    isOccupied -> if (isDark) Color(0xFFFBBF24) else Color(0xFFB45309)
                                    else -> MaterialTheme.colorScheme.onSurface
                                }

                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 58.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable(role = Role.RadioButton) { onSelectSlot(slot) }
                                        .testTag("wallet_folder_slot_option_$slot"),
                                    shape = RoundedCornerShape(14.dp),
                                    color = tileBg,
                                    border = BorderStroke(if (isSelected) 1.75.dp else 1.dp, tileBorder)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(badgeColor.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = when {
                                                    isSelected -> Icons.Default.Check
                                                    isOccupied -> Icons.Default.Folder
                                                    else -> Icons.Default.FolderOpen
                                                },
                                                contentDescription = null,
                                                tint = badgeColor,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = slot,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontFamily = JetBrainsMonoFamily,
                                                color = badgeColor
                                            )
                                            Text(
                                                text = subtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (currentSlot.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { onSelectSlot("") },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("clear_wallet_folder_slot_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Quitar etiqueta", fontWeight = FontWeight.Bold)
                        }
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Cerrar", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
