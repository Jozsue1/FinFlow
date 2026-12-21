package com.example.ui.screens.summary

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.PaymentPlan
import com.example.ui.theme.JetBrainsMonoFamily
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SummaryFilterBottomSheet(
    currentFilters: SummaryLocalFilters,
    availableYears: List<Int>,
    availableCategories: List<String>,
    matchingCountPreview: (SummaryLocalFilters) -> Int,
    onApply: (SummaryLocalFilters) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var draft by remember(currentFilters) { mutableStateOf(currentFilters) }
    var showDateRangePicker by remember { mutableStateOf(false) }

    val previewCount = remember(draft) { matchingCountPreview(draft) }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale("es", "MX")) }

    if (showDateRangePicker) {
        val pickerState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = draft.customStartMillis,
            initialSelectedEndDateMillis = draft.customEndMillis
        )
        DatePickerDialog(
            onDismissRequest = { showDateRangePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val s = pickerState.selectedStartDateMillis?.let {
                            PaymentPlan.utcPickerMillisToLocalNoonMillis(it)
                        }
                        val e = pickerState.selectedEndDateMillis?.let {
                            PaymentPlan.utcPickerMillisToLocalNoonMillis(it)
                        }
                        draft = draft.copy(
                            periodMode = SummaryPeriodMode.CUSTOM,
                            customStartMillis = s,
                            customEndMillis = e ?: s
                        )
                        showDateRangePicker = false
                    }
                ) {
                    Text("Aplicar rango", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDateRangePicker = false }) {
                    Text("Cancelar")
                }
            }
        ) {
            DateRangePicker(
                state = pickerState,
                modifier = Modifier.height(440.dp),
                title = {
                    Text(
                        text = "Selecciona rango de fechas",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                    )
                }
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
        ) {
            // Sheet header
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
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Icon(
                            imageVector = Icons.Default.FilterAlt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Filtros del Resumen",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$previewCount movimiento(s) coinciden",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("summary_filter_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cerrar filtros"
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // 1. Search
                OutlinedTextField(
                    value = draft.searchQuery,
                    onValueChange = { draft = draft.copy(searchQuery = it) },
                    label = { Text("Buscar concepto, punto de venta o producto") },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (draft.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { draft = draft.copy(searchQuery = "") }) {
                                Icon(Icons.Default.Close, contentDescription = "Limpiar búsqueda")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("summary_filter_search_input")
                )

                // 2. Period Mode
                FilterSectionBlock(title = "Periodo de análisis") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SummaryPeriodMode.entries.forEach { mode ->
                            val selected = draft.periodMode == mode
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    if (mode == SummaryPeriodMode.CUSTOM) {
                                        showDateRangePicker = true
                                    } else {
                                        draft = draft.copy(periodMode = mode)
                                    }
                                },
                                label = {
                                    Text(
                                        text = mode.label,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                modifier = Modifier.testTag("summary_filter_period_${mode.name.lowercase()}")
                            )
                        }
                    }

                    if (draft.periodMode == SummaryPeriodMode.CUSTOM) {
                        Spacer(modifier = Modifier.height(8.dp))
                        val sText = draft.customStartMillis?.let { dateFmt.format(Date(it)) } ?: "Inicio"
                        val eText = draft.customEndMillis?.let { dateFmt.format(Date(it)) } ?: "Fin"
                        OutlinedButton(
                            onClick = { showDateRangePicker = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("$sText  →  $eText")
                        }
                    }
                }

                // 3. Year & Month selectors when relevant
                if (draft.periodMode == SummaryPeriodMode.MONTH ||
                    draft.periodMode == SummaryPeriodMode.QUARTER ||
                    draft.periodMode == SummaryPeriodMode.FULL_YEAR
                ) {
                    FilterSectionBlock(title = "Año fiscal") {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            availableYears.forEach { year ->
                                val selected = draft.selectedYear == year
                                FilterChip(
                                    selected = selected,
                                    onClick = { draft = draft.copy(selectedYear = year) },
                                    label = {
                                        Text(
                                            text = year.toString(),
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    modifier = Modifier.testTag("summary_filter_year_$year")
                                )
                            }
                        }
                    }
                }

                if (draft.periodMode == SummaryPeriodMode.MONTH) {
                    FilterSectionBlock(title = "Mes") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = draft.selectedMonth == -1,
                                onClick = { draft = draft.copy(selectedMonth = -1) },
                                label = { Text("Todos") },
                                modifier = Modifier.testTag("summary_filter_month_all")
                            )
                            SummaryAnalyticsEngine.SHORT_MONTHS.forEachIndexed { idx, shortName ->
                                val selected = draft.selectedMonth == idx
                                FilterChip(
                                    selected = selected,
                                    onClick = { draft = draft.copy(selectedMonth = idx) },
                                    label = { Text(shortName) },
                                    modifier = Modifier.testTag("summary_filter_month_$idx")
                                )
                            }
                        }
                    }
                } else if (draft.periodMode == SummaryPeriodMode.QUARTER) {
                    FilterSectionBlock(title = "Trimestre") {
                        val currentQ = (if (draft.selectedMonth in 0..11) draft.selectedMonth else 0) / 3
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("T1 (Ene–Mar)", "T2 (Abr–Jun)", "T3 (Jul–Sep)", "T4 (Oct–Dic)").forEachIndexed { qIdx, label ->
                                FilterChip(
                                    selected = currentQ == qIdx,
                                    onClick = { draft = draft.copy(selectedMonth = qIdx * 3) },
                                    label = { Text("T${qIdx + 1}") }
                                )
                            }
                        }
                    }
                }

                // 4. Movement Type
                FilterSectionBlock(title = "Tipo de movimiento") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SummaryMovementFilter.entries.forEach { move ->
                            val selected = draft.movementFilter == move
                            FilterChip(
                                selected = selected,
                                onClick = { draft = draft.copy(movementFilter = move) },
                                label = { Text(move.label) },
                                modifier = Modifier.testTag("summary_filter_type_${move.name.lowercase()}")
                            )
                        }
                    }
                }

                // 5. Payment Status
                FilterSectionBlock(title = "Estado de pago") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SummaryStatusFilter.entries.forEach { st ->
                            val selected = draft.statusFilter == st
                            FilterChip(
                                selected = selected,
                                onClick = { draft = draft.copy(statusFilter = st) },
                                label = { Text(st.label) },
                                modifier = Modifier.testTag("summary_filter_status_${st.name.lowercase()}")
                            )
                        }
                    }
                }

                // 6. Categories (dynamic)
                if (availableCategories.isNotEmpty()) {
                    FilterSectionBlock(title = "Categorías") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            availableCategories.forEach { cat ->
                                val selected = cat in draft.selectedCategories
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        val next = if (selected) draft.selectedCategories - cat
                                        else draft.selectedCategories + cat
                                        draft = draft.copy(selectedCategories = next)
                                    },
                                    label = { Text(cat) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    ),
                                    modifier = Modifier.testTag("summary_filter_cat_$cat")
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val now = Calendar.getInstance(Locale("es", "MX"))
                OutlinedButton(
                    onClick = {
                        draft = SummaryLocalFilters(
                            selectedMonth = now.get(Calendar.MONTH),
                            selectedYear = now.get(Calendar.YEAR)
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.42f)
                        .height(50.dp)
                        .testTag("summary_filter_reset_btn")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Limpiar")
                }
                Button(
                    onClick = { onApply(draft) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.58f)
                        .height(50.dp)
                        .testTag("summary_filter_apply_btn")
                ) {
                    Text("Aplicar ($previewCount)", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun FilterSectionBlock(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        content()
    }
}

/**
 * Compact strip rendered below the header ONLY when extra filters are active.
 */
@Composable
fun ActiveSummaryFiltersBar(
    filters: SummaryLocalFilters,
    onRemoveCategory: (String) -> Unit,
    onClearMovement: () -> Unit,
    onClearStatus: () -> Unit,
    onClearSearch: () -> Unit,
    onResetPeriod: () -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!filters.hasNonDefaultFilters) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (filters.periodMode != SummaryPeriodMode.MONTH) {
            RemovableFilterBadge(
                label = filters.activePeriodLabel(SummaryAnalyticsEngine.SPANISH_MONTHS),
                onRemove = onResetPeriod
            )
        }
        if (filters.movementFilter != SummaryMovementFilter.ALL) {
            RemovableFilterBadge(label = filters.movementFilter.label, onRemove = onClearMovement)
        }
        if (filters.statusFilter != SummaryStatusFilter.ALL) {
            RemovableFilterBadge(label = filters.statusFilter.label, onRemove = onClearStatus)
        }
        if (filters.searchQuery.isNotBlank()) {
            RemovableFilterBadge(label = "“${filters.searchQuery.trim()}”", onRemove = onClearSearch)
        }
        filters.selectedCategories.forEach { cat ->
            RemovableFilterBadge(label = cat, onRemove = { onRemoveCategory(cat) })
        }
        TextButton(
            onClick = onClearAll,
            modifier = Modifier.testTag("summary_active_filters_clear_all")
        ) {
            Text("Limpiar todo", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun RemovableFilterBadge(
    label: String,
    onRemove: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onRemove)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Quitar filtro $label",
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}
