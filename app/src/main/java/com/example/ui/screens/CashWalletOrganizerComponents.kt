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
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.LinkOff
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
import com.example.data.model.PaymentPlanStatus
import com.example.ui.components.SafeModalDialog
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.isDarkThemeActive
import com.example.ui.viewmodel.LedgerViewModel.Companion.formatAmount
import com.example.ui.viewmodel.PaymentPlanUiModel
import com.example.ui.viewmodel.ReadyPlanForLoanUiModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
 * Reactive local store for user-approved custom grouping rules in "CUENTAS LISTAS"
 * (in addition to the built-in "Vales" and "Nelo" groups).
 */
internal object ReadyAccountGroupStore {
    private const val PREFS_NAME = "cash_count_checklist_prefs"
    private const val KEY_CUSTOM_GROUPS = "custom_ready_account_groups"

    @Volatile
    private var initialized = false
    private val _customGroups = MutableStateFlow<Set<String>>(emptySet())

    fun observeCustomGroups(context: Context): StateFlow<Set<String>> {
        ensureLoaded(context)
        return _customGroups.asStateFlow()
    }

    fun getCustomGroups(context: Context): Set<String> {
        ensureLoaded(context)
        return _customGroups.value
    }

    fun addCustomGroup(context: Context, groupLabel: String) {
        ensureLoaded(context)
        val clean = groupLabel.trim()
        if (clean.length < 2) return
        val normClean = PaymentPlan.normalizeMotivoText(clean)
        if (normClean == "vale" || normClean == "vales" || normClean == "nelo" || normClean == "nelos") {
            return
        }
        val current = _customGroups.value
        if (current.any { PaymentPlan.normalizeMotivoText(it) == normClean }) return
        val next = current + clean
        _customGroups.value = next
        persist(context, next)
    }

    fun removeCustomGroup(context: Context, groupLabel: String) {
        ensureLoaded(context)
        val normTarget = PaymentPlan.normalizeMotivoText(groupLabel)
        val next = _customGroups.value.filterNot {
            PaymentPlan.normalizeMotivoText(it) == normTarget
        }.toSet()
        _customGroups.value = next
        persist(context, next)
    }

    private fun ensureLoaded(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (!initialized) {
                val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val stored = prefs.getStringSet(KEY_CUSTOM_GROUPS, emptySet())
                    ?.map { it.trim() }
                    ?.filter { it.length >= 2 }
                    ?.toSet()
                    ?: emptySet()
                _customGroups.value = stored
                initialized = true
            }
        }
    }

    private fun persist(context: Context, groups: Set<String>) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putStringSet(KEY_CUSTOM_GROUPS, groups.toSet()).apply()
    }
}

/**
 * Display model for "CUENTAS LISTAS": groups "Vales", "Nelo", and any user-approved custom motivo
 * into consolidated cards and sorts every entry in A1 -> A14 folder order.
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

    data class GroupedAccounts(
        val groupLabel: String,
        val isCustomGroup: Boolean,
        val items: List<ReadyPlanForLoanUiModel>
    ) : ReadyAccountListEntry() {
        val groupKey: String
            get() = PaymentPlan.normalizeMotivoText(groupLabel).replace(" ", "_")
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
            get() = groupLabel
    }
}

internal fun buildOrderedReadyAccountEntries(
    readyPlans: List<ReadyPlanForLoanUiModel>,
    customGroupLabels: Collection<String> = emptyList()
): List<ReadyAccountListEntry> {
    if (readyPlans.isEmpty()) return emptyList()
    val groupedMap = linkedMapOf<String, MutableList<ReadyPlanForLoanUiModel>>()
    val entries = mutableListOf<ReadyAccountListEntry>()

    readyPlans.forEach { item ->
        val plan = item.planUi.plan
        val resolvedGroup = PaymentPlan.resolveReadyAccountGroupLabel(
            name = plan.name,
            displayLabel = plan.displayLabel,
            customGroupLabels = customGroupLabels
        )
        if (resolvedGroup != null) {
            groupedMap.getOrPut(resolvedGroup) { mutableListOf() }.add(item)
        } else {
            entries.add(ReadyAccountListEntry.SinglePlan(item))
        }
    }

    groupedMap.forEach { (groupLabel, groupItems) ->
        val orderedItems = groupItems.sortedWith(
            compareBy<ReadyPlanForLoanUiModel> { it.planUi.plan.walletFolderSortIndex }
                .thenBy { it.planUi.plan.displayLabel.lowercase(Locale.ROOT) }
        )
        val isBuiltIn = groupLabel.equals("Vales", ignoreCase = true) ||
            groupLabel.equals("Nelo", ignoreCase = true)
        entries.add(
            ReadyAccountListEntry.GroupedAccounts(
                groupLabel = groupLabel,
                isCustomGroup = !isBuiltIn,
                items = orderedItems
            )
        )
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

    data class GroupedAccounts(
        val group: ReadyAccountListEntry.GroupedAccounts
    ) : FolderSlotPickerTarget() {
        override val title: String
            get() = "${group.groupLabel} (${group.items.size} ${if (group.items.size == 1) "cuenta" else "cuentas"})"
        override val availableAmount: Double
            get() = group.totalAvailableToLoan
        override val currentSlot: String
            get() = group.primaryFolderSlot
        override val excludedPlanIds: Set<String>
            get() = group.items.map { it.planUi.plan.id }.toSet()
    }

    data class ContributionPlanTarget(
        override val title: String,
        override val availableAmount: Double,
        override val currentSlot: String,
        override val excludedPlanIds: Set<String>
    ) : FolderSlotPickerTarget()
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
internal fun GroupedReadyAccountsCard(
    group: ReadyAccountListEntry.GroupedAccounts,
    checkedPlanIds: Set<String>,
    onToggleAllChecked: (Boolean) -> Unit,
    onToggleItemChecked: (planId: String, checked: Boolean) -> Unit,
    onFolderSlotClick: () -> Unit,
    onSelectItemForQuickLoan: (ReadyPlanForLoanUiModel) -> Unit,
    onUngroupCustomGroup: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isDark = isDarkThemeActive
    var isExpanded by rememberSaveable(group.groupKey) { mutableStateOf(false) }

    val totalCount = group.items.size
    val checkedInGroup = group.items.count { it.planUi.plan.id in checkedPlanIds }
    val allChecked = totalCount > 0 && checkedInGroup == totalCount
    val accentEmerald = Color(0xFF10B981)

    val isValesGroup = group.groupLabel.equals("Vales", ignoreCase = true)
    val isNeloGroup = group.groupLabel.equals("Nelo", ignoreCase = true)
    val groupAccent = when {
        isValesGroup -> if (isDark) Color(0xFFC084FC) else Color(0xFF7C3AED)
        isNeloGroup -> if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7)
        else -> if (isDark) Color(0xFF818CF8) else Color(0xFF4F46E5)
    }
    val groupIcon = when {
        isValesGroup -> Icons.Default.ConfirmationNumber
        isNeloGroup -> Icons.Default.CreditCard
        else -> Icons.Default.FolderCopy
    }
    val countUnitSingular = if (isValesGroup) "vale" else "cuenta"
    val countUnitPlural = if (isValesGroup) "vales" else "cuentas"

    val cardContainerColor = if (allChecked) {
        if (isDark) Color(0xFF064E3B).copy(alpha = 0.28f) else Color(0xFFF0FDF4)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val cardBorderColor = when {
        allChecked -> accentEmerald.copy(alpha = 0.55f)
        else -> groupAccent.copy(alpha = 0.35f)
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ready_grouped_card_${group.groupKey}"),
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
                                "Desmarcar todas las cuentas de ${group.groupLabel}"
                            } else {
                                "Confirmar que el monto total de ${group.groupLabel} coincide en caja"
                            }
                        }
                        .testTag("ready_group_checkbox_${group.groupKey}")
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
                            imageVector = groupIcon,
                            contentDescription = null,
                            tint = groupAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = group.groupLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = groupAccent.copy(alpha = if (isDark) 0.22f else 0.12f)
                        ) {
                            Text(
                                text = "$totalCount ${if (totalCount == 1) countUnitSingular else countUnitPlural}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = groupAccent,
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
                            contentDescription = if (isExpanded) "Ocultar cuentas de ${group.groupLabel}" else "Mostrar cuentas de ${group.groupLabel}",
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
                    planId = "group_${group.groupKey}",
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
                    group.items.forEach { subItem ->
                        val plan = subItem.planUi.plan
                        val itemChecked = plan.id in checkedPlanIds
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectItemForQuickLoan(subItem) }
                                .testTag("ready_group_subitem_${plan.id}"),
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
                                        text = "Meta: $${formatAmount(subItem.targetAmount)} • Toca para prestar",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "$${formatAmount(subItem.availableToLoan)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = accentEmerald
                                    )
                                    if (subItem.loanedAmount > 0.009) {
                                        Text(
                                            text = "-$${formatAmount(subItem.loanedAmount)} prestado",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFEF4444)
                                        )
                                    }
                                }
                            }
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
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Separar tarjetas",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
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
        if (isDark) Color(0xFF4F46E5) else Color(0xFF4338CA)
    } else {
        if (isDark) Color(0xFF312E81).copy(alpha = 0.42f) else Color(0xFFEEF2FF)
    }
    val contentColor = if (hasSlot) {
        Color.White
    } else {
        if (isDark) Color(0xFFC7D2FE) else Color(0xFF4338CA)
    }
    val borderColor = if (hasSlot) {
        if (isDark) Color(0xFF818CF8) else Color(0xFF3730A3)
    } else {
        if (isDark) Color(0xFF6366F1).copy(alpha = 0.7f) else Color(0xFFA5B4FC)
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
            border = BorderStroke(if (hasSlot) 1.5.dp else 1.dp, borderColor),
            shadowElevation = if (hasSlot) 3.dp else 0.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = if (hasSlot) Icons.Default.Folder else Icons.Default.FolderOpen,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (hasSlot) "Hoja $folderSlot" else "+ Hoja",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = if (hasSlot) 13.sp else 12.sp
                    ),
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = if (hasSlot) JetBrainsMonoFamily else MaterialTheme.typography.labelMedium.fontFamily,
                    color = contentColor,
                    letterSpacing = if (hasSlot) 0.6.sp else 0.sp
                )
            }
        }
    }
}

@Composable
internal fun WalletFolderSlotPickerDialog(
    target: FolderSlotPickerTarget,
    allReadyPlans: List<ReadyPlanForLoanUiModel>,
    customGroupLabels: Collection<String> = emptyList(),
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
                                val occupantGroupLabels = occupants.mapNotNull { occ ->
                                    PaymentPlan.resolveReadyAccountGroupLabel(
                                        name = occ.planUi.plan.name,
                                        displayLabel = occ.planUi.plan.displayLabel,
                                        customGroupLabels = customGroupLabels
                                    )
                                }.distinct()
                                val subtitle = when {
                                    isSelected -> "Hoja actual"
                                    occupants.isNotEmpty() && occupantGroupLabels.size == 1 &&
                                        occupants.all {
                                            PaymentPlan.resolveReadyAccountGroupLabel(
                                                it.planUi.plan.name,
                                                it.planUi.plan.displayLabel,
                                                customGroupLabels
                                            ) == occupantGroupLabels.first()
                                        } -> "${occupantGroupLabels.first()} (${occupants.size})"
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

data class ResolvedContributionFolderInfo(
    val folderSlot: String,
    val groupLabel: String?,
    val inheritedFromGroupOrSeries: Boolean = false
)

internal fun resolveEffectiveContributionFolder(
    plan: PaymentPlan,
    allPlans: List<PaymentPlanUiModel>,
    customGroupLabels: Collection<String> = emptyList()
): ResolvedContributionFolderInfo {
    val groupLabel = PaymentPlan.resolveReadyAccountGroupLabel(
        name = plan.name,
        displayLabel = plan.displayLabel,
        customGroupLabels = customGroupLabels
    )
    val directSlot = plan.normalizedWalletFolderSlot
    if (directSlot.isNotEmpty()) {
        return ResolvedContributionFolderInfo(
            folderSlot = directSlot,
            groupLabel = groupLabel,
            inheritedFromGroupOrSeries = false
        )
    }

    val activeUnpaidPlans = allPlans.filter { candidate ->
        !candidate.isMarkedAsPaid && candidate.plan.status != PaymentPlanStatus.PAID.name
    }

    if (groupLabel != null) {
        val groupSlot = activeUnpaidPlans
            .asSequence()
            .filter { candidate ->
                candidate.plan.normalizedWalletFolderSlot.isNotEmpty() &&
                    PaymentPlan.resolveReadyAccountGroupLabel(
                        name = candidate.plan.name,
                        displayLabel = candidate.plan.displayLabel,
                        customGroupLabels = customGroupLabels
                    ).equals(groupLabel, ignoreCase = true)
            }
            .map { it.plan.normalizedWalletFolderSlot }
            .minByOrNull { PaymentPlan.walletFolderSlotSortIndex(it) }
        if (!groupSlot.isNullOrEmpty()) {
            return ResolvedContributionFolderInfo(
                folderSlot = groupSlot,
                groupLabel = groupLabel,
                inheritedFromGroupOrSeries = true
            )
        }
    }

    if (plan.groupId.isNotBlank()) {
        val seriesSlot = activeUnpaidPlans
            .asSequence()
            .filter { candidate ->
                candidate.plan.groupId == plan.groupId &&
                    candidate.plan.normalizedWalletFolderSlot.isNotEmpty()
            }
            .map { it.plan.normalizedWalletFolderSlot }
            .minByOrNull { PaymentPlan.walletFolderSlotSortIndex(it) }
        if (!seriesSlot.isNullOrEmpty()) {
            return ResolvedContributionFolderInfo(
                folderSlot = seriesSlot,
                groupLabel = groupLabel,
                inheritedFromGroupOrSeries = true
            )
        }
    }

    return ResolvedContributionFolderInfo(
        folderSlot = "",
        groupLabel = groupLabel,
        inheritedFromGroupOrSeries = false
    )
}

internal data class ContributionFolderDestination(
    val key: String,
    val displayLabel: String,
    val folderSlot: String,
    val amount: Double,
    val itemCount: Int,
    val isGroupedCategory: Boolean
) {
    val sortFolderIndex: Int
        get() = PaymentPlan.walletFolderSlotSortIndex(folderSlot)
}

internal fun buildMultiSelectFolderDestinations(
    selectedPlansWithAmounts: List<Pair<PaymentPlanUiModel, Double>>,
    allPlans: List<PaymentPlanUiModel>,
    customGroupLabels: Collection<String> = emptyList()
): List<ContributionFolderDestination> {
    if (selectedPlansWithAmounts.isEmpty()) return emptyList()

    val groupedBuckets = linkedMapOf<String, MutableList<Pair<PaymentPlanUiModel, Double>>>()
    val destinations = mutableListOf<ContributionFolderDestination>()

    selectedPlansWithAmounts.forEach { entry ->
        val plan = entry.first.plan
        val resolvedGroup = PaymentPlan.resolveReadyAccountGroupLabel(
            name = plan.name,
            displayLabel = plan.displayLabel,
            customGroupLabels = customGroupLabels
        )
        if (resolvedGroup != null) {
            groupedBuckets.getOrPut(resolvedGroup) { mutableListOf() }.add(entry)
        } else {
            val resolved = resolveEffectiveContributionFolder(
                plan = plan,
                allPlans = allPlans,
                customGroupLabels = customGroupLabels
            )
            val cleanTitle = plan.displayLabel
                .ifBlank { plan.name }
                .replace(" & [", " [")
            destinations.add(
                ContributionFolderDestination(
                    key = "plan_${plan.id}",
                    displayLabel = cleanTitle,
                    folderSlot = resolved.folderSlot,
                    amount = entry.second,
                    itemCount = 1,
                    isGroupedCategory = false
                )
            )
        }
    }

    groupedBuckets.forEach { (groupLabel, entries) ->
        val directOrResolvedSlot = entries
            .mapNotNull { (planUi, _) ->
                resolveEffectiveContributionFolder(
                    plan = planUi.plan,
                    allPlans = allPlans,
                    customGroupLabels = customGroupLabels
                ).folderSlot.takeIf { it.isNotEmpty() }
            }
            .minByOrNull { PaymentPlan.walletFolderSlotSortIndex(it) }
            .orEmpty()
        val sumAmount = entries.sumOf { it.second }
        val count = entries.size
        val formattedGroupTitle = if (count > 1) "$groupLabel ($count)" else groupLabel
        destinations.add(
            ContributionFolderDestination(
                key = "group_${PaymentPlan.normalizeMotivoText(groupLabel)}",
                displayLabel = formattedGroupTitle,
                folderSlot = directOrResolvedSlot,
                amount = sumAmount,
                itemCount = count,
                isGroupedCategory = true
            )
        )
    }

    return destinations.sortedWith(
        compareBy<ContributionFolderDestination> { it.sortFolderIndex }
            .thenBy { it.displayLabel.lowercase(Locale.ROOT) }
    )
}

@Composable
internal fun CompactContributionFolderPill(
    folderInfo: ResolvedContributionFolderInfo,
    modifier: Modifier = Modifier
) {
    if (folderInfo.folderSlot.isBlank()) return
    val isDark = isDarkThemeActive
    val bgColor = if (isDark) Color(0xFF4F46E5) else Color(0xFF4338CA)
    val fgColor = Color.White
    val borderColor = if (isDark) Color(0xFF818CF8) else Color(0xFF3730A3)

    val labelText = if (folderInfo.groupLabel != null) {
        "Hoja ${folderInfo.folderSlot} • ${folderInfo.groupLabel}"
    } else {
        "Hoja ${folderInfo.folderSlot}"
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Folder,
                contentDescription = "Guardar en $labelText",
                tint = fgColor,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = labelText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = JetBrainsMonoFamily,
                color = fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun SingleContributionFolderGuideBanner(
    folderInfo: ResolvedContributionFolderInfo,
    isEnCajaStatus: Boolean,
    onAssignOrChangeFolder: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = isEnCajaStatus,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically()
    ) {
        val isDark = isDarkThemeActive
        val hasSlot = folderInfo.folderSlot.isNotBlank()
        val containerColor = if (hasSlot) {
            if (isDark) Color(0xFF1E1B4B).copy(alpha = 0.78f) else Color(0xFFEEF2FF)
        } else {
            if (isDark) Color(0xFF451A03).copy(alpha = 0.45f) else Color(0xFFFFFBEB)
        }
        val borderColor = if (hasSlot) {
            if (isDark) Color(0xFF818CF8).copy(alpha = 0.6f) else Color(0xFFA5B4FC)
        } else {
            if (isDark) Color(0xFFF59E0B).copy(alpha = 0.55f) else Color(0xFFFCD34D)
        }
        val accentColor = if (hasSlot) {
            if (isDark) Color(0xFFC7D2FE) else Color(0xFF3730A3)
        } else {
            if (isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
        }

        val headline = if (hasSlot) {
            "Guardar aportación en hoja ${folderInfo.folderSlot}"
        } else {
            "Sin hoja de cartera asignada"
        }
        val subtitle = when {
            hasSlot && folderInfo.groupLabel != null ->
                "Carpeta compartida de ${folderInfo.groupLabel}" +
                    if (onAssignOrChangeFolder != null) " • Toca para cambiar" else ""
            hasSlot ->
                "Cartera organizadora" +
                    if (onAssignOrChangeFolder != null) " • Toca para cambiar" else ""
            folderInfo.groupLabel != null ->
                "Toca para elegir hoja (A1–A14) para ${folderInfo.groupLabel}"
            else ->
                "Toca para asignar una hoja (A1–A14) a esta cuenta"
        }

        val clickableModifier = if (onAssignOrChangeFolder != null) {
            Modifier
                .clip(RoundedCornerShape(14.dp))
                .clickable(role = Role.Button) { onAssignOrChangeFolder() }
        } else {
            Modifier
        }

        Surface(
            modifier = modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .then(clickableModifier)
                .semantics {
                    contentDescription = "$headline. $subtitle"
                }
                .testTag("single_contribution_folder_guide_banner"),
            shape = RoundedCornerShape(14.dp),
            color = containerColor,
            border = BorderStroke(1.dp, borderColor)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = if (isDark) 0.22f else 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (hasSlot) Icons.Default.Folder else Icons.Default.FolderOpen,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = if (hasSlot) {
                        if (isDark) Color(0xFF4338CA) else Color(0xFF4F46E5)
                    } else {
                        accentColor.copy(alpha = if (isDark) 0.24f else 0.16f)
                    }
                ) {
                    Text(
                        text = if (hasSlot) folderInfo.folderSlot else "+ Hoja",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = if (hasSlot) JetBrainsMonoFamily else MaterialTheme.typography.labelMedium.fontFamily,
                        color = if (hasSlot) Color.White else accentColor,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun MultiSelectFolderDestinationsStrip(
    destinations: List<ContributionFolderDestination>,
    modifier: Modifier = Modifier
) {
    if (destinations.isEmpty()) return

    val indigoLight = Color(0xFFC7D2FE)
    val indigoBorder = Color(0xFF818CF8).copy(alpha = 0.4f)
    val emeraldLight = Color(0xFF34D399)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("multi_select_folder_destinations_strip"),
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, indigoBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Folder,
                    contentDescription = null,
                    tint = indigoLight,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Dónde guardar en tu cartera:",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = indigoLight
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 116.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                destinations.forEach { dest ->
                    val hasSlot = dest.folderSlot.isNotBlank()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("multi_select_folder_dest_${dest.key}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(7.dp),
                            color = if (hasSlot) Color(0xFF4338CA) else Color.White.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = if (hasSlot) dest.folderSlot else "Sin hoja",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = if (hasSlot) JetBrainsMonoFamily else MaterialTheme.typography.labelSmall.fontFamily,
                                color = if (hasSlot) Color.White else Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }

                        Text(
                            text = dest.displayLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.94f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )

                        Text(
                            text = "$${formatAmount(dest.amount)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = JetBrainsMonoFamily,
                            color = emeraldLight
                        )
                    }
                }
            }
        }
    }
}

