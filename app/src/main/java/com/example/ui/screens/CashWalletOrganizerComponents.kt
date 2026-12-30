package com.example.ui.screens

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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

/**
 * Lightweight local persistence for the physical cash-counting verification checklist
 * and folder-order sorting preference inside the "CUENTAS LISTAS" list.
 */
internal object CashCountChecklistStore {
    private const val PREFS_NAME = "cash_count_checklist_prefs"
    private const val KEY_CHECKED_PLAN_IDS = "checked_ready_plan_ids"
    private const val KEY_SORT_BY_FOLDER = "sort_ready_plans_by_folder"

    fun loadCheckedPlanIds(context: Context): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getStringSet(KEY_CHECKED_PLAN_IDS, emptySet())?.toSet() ?: emptySet()
    }

    fun saveCheckedPlanIds(context: Context, ids: Set<String>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putStringSet(KEY_CHECKED_PLAN_IDS, ids.toSet()).apply()
    }

    fun loadSortByFolder(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_SORT_BY_FOLDER, false)
    }

    fun saveSortByFolder(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_SORT_BY_FOLDER, enabled).apply()
    }
}

@Composable
internal fun CashCountProgressSummaryCard(
    checkedCount: Int,
    totalCount: Int,
    verifiedAmount: Double,
    unverifiedAmount: Double,
    assignedFolderCount: Int,
    sortByFolder: Boolean,
    onToggleSortByFolder: () -> Unit,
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
                            text = "$checkedCount de $totalCount confirmadas • $assignedFolderCount con hoja",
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (sortByFolder) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (sortByFolder) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                        }
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(role = Role.Switch) { onToggleSortByFolder() }
                        .testTag("sort_by_folder_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (sortByFolder) Icons.Default.Folder else Icons.Default.SortByAlpha,
                            contentDescription = "Ordenar por hoja A1 a A14",
                            tint = if (sortByFolder) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (sortByFolder) "Orden: Hoja A1–A14" else "Ordenar por hoja (A1–A14)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (sortByFolder) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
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
    targetItem: ReadyPlanForLoanUiModel,
    allReadyPlans: List<ReadyPlanForLoanUiModel>,
    onSelectSlot: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = isDarkThemeActive
    val targetPlan = targetItem.planUi.plan
    val currentSlot = targetPlan.normalizedWalletFolderSlot
    val slotOccupantsMap = allReadyPlans
        .filter { it.planUi.plan.id != targetPlan.id && it.planUi.plan.normalizedWalletFolderSlot.isNotEmpty() }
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
                                text = "${targetPlan.displayLabel.replace(" & [", " [")} • $${formatAmount(targetItem.availableToLoan)}",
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
