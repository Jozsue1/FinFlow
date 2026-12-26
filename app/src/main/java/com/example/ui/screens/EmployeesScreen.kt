package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.AttendanceDayState
import com.example.data.model.EmployeeRecord
import com.example.data.model.PaymentFrequencyType
import com.example.data.model.PointOfSale
import com.example.ui.components.KeyboardDismissOnBackHandler
import com.example.ui.components.SafeModalDialog
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFinFlowThemePreset
import com.example.ui.theme.isDarkThemeActive
import com.example.ui.viewmodel.LedgerViewModel
import java.util.Locale
import java.util.UUID
import kotlin.math.round

val STANDARD_WEEK_DAYS = listOf(
    "LUN" to "Lun",
    "MAR" to "Mar",
    "MIE" to "Mié",
    "JUE" to "Jue",
    "VIE" to "Vie",
    "SAB" to "Sáb"
)

@Composable
fun EmployeesScreen(
    employees: List<EmployeeRecord>,
    pointsOfSale: List<PointOfSale>,
    onSaveEmployee: (EmployeeRecord) -> Unit,
    onDeleteEmployee: (String) -> Unit,
    onNavigateToPayroll: () -> Unit,
    onCloseScreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onCloseScreen() }
    KeyboardDismissOnBackHandler()

    var showCreateEmployeeDialog by rememberSaveable { mutableStateOf(false) }
    var editingEmployee by remember { mutableStateOf<EmployeeRecord?>(null) }
    var deletingEmployee by remember { mutableStateOf<EmployeeRecord?>(null) }

    val activeEmployees = remember(employees) { employees.filter { it.isActive } }
    val totalBasePayroll = remember(activeEmployees) {
        activeEmployees.sumOf { emp -> emp.baseSalary }
    }

    if (showCreateEmployeeDialog || editingEmployee != null) {
        EmployeeEditorDialog(
            initialEmployee = editingEmployee,
            pointsOfSale = pointsOfSale,
            onDismiss = {
                showCreateEmployeeDialog = false
                editingEmployee = null
            },
            onSave = { updated ->
                onSaveEmployee(updated)
                showCreateEmployeeDialog = false
                editingEmployee = null
            },
            onDelete = { id ->
                onDeleteEmployee(id)
                showCreateEmployeeDialog = false
                editingEmployee = null
            }
        )
    }

    if (deletingEmployee != null) {
        val target = deletingEmployee!!
        AlertDialog(
            onDismissRequest = { deletingEmployee = null },
            title = { Text("Eliminar empleado", fontWeight = FontWeight.Bold) },
            text = { Text("¿Seguro que deseas eliminar a \"${target.name}\" del padrón de empleados?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteEmployee(target.id)
                        deletingEmployee = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingEmployee = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("employees_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Hero Summary Card
        item(key = "employees_hero_card") {
            val preset = LocalFinFlowThemePreset.current
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("employees_hero_card"),
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            brush = Brush.linearGradient(
                                colors = preset.incomeHeroGradient
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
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
                                    color = Color.White.copy(alpha = 0.16f),
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Groups,
                                            contentDescription = null,
                                            tint = Color.White
                                        )
                                    }
                                }
                                Text(
                                    text = "Padrón de Empleados",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.12f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "Empleados Activos",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.78f)
                                    )
                                    Text(
                                        text = "${activeEmployees.size} de ${employees.size}",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.12f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "Sueldo Base Total",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.78f)
                                    )
                                    Text(
                                        text = "$${LedgerViewModel.formatAmount(totalBasePayroll)}",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF6EE7B7)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { showCreateEmployeeDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = Color(0xFF0F172A)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("add_employee_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Nuevo Empleado", fontWeight = FontWeight.Bold)
                            }

                            OutlinedButton(
                                onClick = onNavigateToPayroll,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("go_to_payroll_from_employees_button")
                            ) {
                                Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Asistencia y Nómina", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // 2. Empty state or Employees list
        if (employees.isEmpty()) {
            item(key = "employees_empty_state") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Badge,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "Aún no hay empleados registrados",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Registra a tu equipo con su sueldo base o diario y punto de venta asignado. El pase de lista rápido y cálculo semanal se gestionan en la sección Nómina o desde el Asistente.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = { showCreateEmployeeDialog = true }) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Registrar Primer Empleado")
                        }
                    }
                }
            }
        } else {
            val sortedEmployees = employees.sortedWith(
                compareByDescending<EmployeeRecord> { it.isActive }
                    .thenBy { it.name.trim().lowercase() }
            )
            items(sortedEmployees, key = { it.id }) { employee ->
                EmployeeCatalogCard(
                    employee = employee,
                    onEdit = { editingEmployee = employee },
                    onDelete = { deletingEmployee = employee },
                    onToggleActive = { newActive ->
                        onSaveEmployee(employee.copy(isActive = newActive).normalized())
                    }
                )
            }
        }
    }
}

@Composable
private fun EmployeeCatalogCard(
    employee: EmployeeRecord,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleActive: (Boolean) -> Unit
) {
    val freqLabel = PaymentFrequencyType.entries.find { it.name == employee.paymentFrequency }?.label ?: "Semanal"
    val dailyRate = if (employee.dailySalary > 0.0) {
        employee.dailySalary
    } else {
        when (employee.paymentFrequency) {
            PaymentFrequencyType.BIWEEKLY.name -> employee.baseSalary / 15.0
            PaymentFrequencyType.MONTHLY.name -> employee.baseSalary / 30.0
            else -> employee.baseSalary / 6.0
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onEdit() }
            .testTag("employee_card_${employee.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header: Avatar + Name + Role + POS + Switch + Actions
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
                        shape = CircleShape,
                        color = if (employee.isActive) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = employee.name.trim().take(2).uppercase(),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (employee.isActive) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = employee.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val isDark = isDarkThemeActive
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (employee.isActive) {
                                    if (isDark) Color(0xFF1F3830) else Color(0xFFDCFCE7)
                                } else {
                                    MaterialTheme.colorScheme.errorContainer
                                }
                            ) {
                                Text(
                                    text = if (employee.isActive) "Activo" else "Inactivo",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (employee.isActive) {
                                        if (isDark) Color(0xFFA7D3C5) else Color(0xFF166534)
                                    } else {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    },
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        val resolvedWa = employee.resolvedWhatsAppPhone()
                        val metaParts = buildList {
                            if (employee.role.isNotBlank()) add(employee.role)
                            if (employee.assignedPointOfSale.isNotBlank()) add("PV: ${employee.assignedPointOfSale}")
                        }
                        Text(
                            text = metaParts.joinToString(" • ").ifBlank { "Operativo" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (resolvedWa.isNotBlank()) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_whatsapp),
                                    contentDescription = "WhatsApp",
                                    tint = Color.Unspecified,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = resolvedWa,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDarkThemeActive) Color(0xFF4ADE80) else Color(0xFF15803D),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        val resolvedEmail = employee.resolvedEmail()
                        if (resolvedEmail.isNotBlank()) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Email,
                                    contentDescription = "Correo acceso POS",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = resolvedEmail,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    Switch(
                        checked = employee.isActive,
                        onCheckedChange = onToggleActive,
                        modifier = Modifier.testTag("employee_active_switch_${employee.id}")
                    )
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Editar empleado",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Eliminar empleado",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            // Salary & Configuration Footer
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Sueldo por día: $${LedgerViewModel.formatAmount(dailyRate)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val extrasText = buildList {
                            add("Frecuencia: $freqLabel")
                            if (employee.bonuses > 0.0) add("Bono +$${LedgerViewModel.formatAmount(employee.bonuses)}")
                            if (employee.deductions > 0.0) add("Desc -$${LedgerViewModel.formatAmount(employee.deductions)}")
                        }.joinToString(" • ")
                        Text(
                            text = extrasText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Sueldo Base ($freqLabel)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "$${LedgerViewModel.formatAmount(employee.baseSalary)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

/**
 * Calculates (daysWorked, dailyRate, baseEarned, netPay) for an [EmployeeRecord]
 * using the provided weekAttendance map (starting blank at the beginning of the week)
 * and subtracting any weekly payroll advances.
 */
fun calculateEstimatedPay(
    employee: EmployeeRecord,
    weekAttendanceOverride: Map<String, String>? = null,
    weekAdvancesTotal: Double = 0.0
): Quadruple<Double, Double, Double, Double> {
    val activeAttendance = weekAttendanceOverride ?: emptyMap()
    val dailyRate = if (employee.dailySalary > 0.0) {
        employee.dailySalary
    } else {
        when (employee.paymentFrequency) {
            PaymentFrequencyType.BIWEEKLY.name -> employee.baseSalary / 12.0
            PaymentFrequencyType.MONTHLY.name -> employee.baseSalary / 24.0
            else -> employee.baseSalary / 6.0
        }
    }

    var effectiveDays = 0.0
    var absentCount = 0
    STANDARD_WEEK_DAYS.forEach { (key, _) ->
        when (activeAttendance[key]) {
            AttendanceDayState.PRESENT.name -> effectiveDays += 1.0
            AttendanceDayState.ABSENT.name -> absentCount += 1
            else -> {} // UNASSIGNED / En blanco
        }
    }

    val baseEarned = if (effectiveDays >= 6.0 && absentCount == 0 && employee.baseSalary > 0.0) {
        employee.baseSalary
    } else {
        round(effectiveDays * dailyRate * 100.0) / 100.0
    }

    val netPay = round(
        (baseEarned + employee.bonuses - employee.deductions - weekAdvancesTotal)
            .coerceAtLeast(0.0) * 100.0
    ) / 100.0
    return Quadruple(
        effectiveDays,
        round(dailyRate * 100.0) / 100.0,
        round(baseEarned * 100.0) / 100.0,
        netPay
    )
}

data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)

@Composable
private fun EmployeeEditorDialog(
    initialEmployee: EmployeeRecord?,
    pointsOfSale: List<PointOfSale>,
    onDismiss: () -> Unit,
    onSave: (EmployeeRecord) -> Unit,
    onDelete: (String) -> Unit
) {
    val empKey = initialEmployee?.id ?: "new_employee"
    var name by rememberSaveable(empKey) { mutableStateOf(initialEmployee?.name ?: "") }
    var role by rememberSaveable(empKey) { mutableStateOf(initialEmployee?.role ?: "Operativo") }
    var whatsappPhone by rememberSaveable(empKey) {
        mutableStateOf(initialEmployee?.resolvedWhatsAppPhone() ?: "")
    }
    var phone by rememberSaveable(empKey) { mutableStateOf(initialEmployee?.phone ?: "") }
    var email by rememberSaveable(empKey) { mutableStateOf(initialEmployee?.resolvedEmail() ?: "") }
    var assignedPos by rememberSaveable(empKey) { mutableStateOf(initialEmployee?.assignedPointOfSale ?: "") }
    var baseSalaryStr by rememberSaveable(empKey) {
        mutableStateOf(initialEmployee?.baseSalary?.takeIf { it > 0.0 }?.toString() ?: "")
    }
    var dailySalaryStr by rememberSaveable(empKey) {
        mutableStateOf(initialEmployee?.dailySalary?.takeIf { it > 0.0 }?.toString() ?: "")
    }
    var frequency by rememberSaveable(empKey) {
        mutableStateOf(
            PaymentFrequencyType.entries.find { it.name == initialEmployee?.paymentFrequency }
                ?: PaymentFrequencyType.WEEKLY
        )
    }
    var bonusesStr by rememberSaveable(empKey) {
        mutableStateOf(initialEmployee?.bonuses?.takeIf { it > 0.0 }?.toString() ?: "0")
    }
    var deductionsStr by rememberSaveable(empKey) {
        mutableStateOf(initialEmployee?.deductions?.takeIf { it > 0.0 }?.toString() ?: "0")
    }
    var notes by rememberSaveable(empKey) { mutableStateOf(initialEmployee?.notes ?: "") }
    var isActive by rememberSaveable(empKey, initialEmployee?.isActive) {
        mutableStateOf(initialEmployee?.isActive ?: true)
    }

    val availablePosNames = remember(pointsOfSale) {
        pointsOfSale.filter { it.isActive && it.name.isNotBlank() }
            .map { it.name.trim() }
            .distinct()
    }

    SafeModalDialog(
        onDismissRequest = onDismiss,
        maxWidth = 560.dp
    ) { maxAvailableHeight ->
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxAvailableHeight)
                .testTag("employee_editor_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 8.dp, top = 12.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (initialEmployee == null) "Nuevo Empleado" else "Editar Empleado",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre completo *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("employee_name_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = role,
                        onValueChange = { role = it },
                        label = { Text("Puesto / Rol") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("employee_role_input")
                    )

                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Teléfono (opc.)") },
                        leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("employee_phone_input")
                    )
                }

                // Dedicated WhatsApp number field for POS receipts and payroll slips
                OutlinedTextField(
                    value = whatsappPhone,
                    onValueChange = { raw ->
                        whatsappPhone = raw
                        if (phone.isBlank()) {
                            phone = raw
                        }
                    },
                    label = { Text("Número de WhatsApp") },
                    placeholder = { Text("Ej. 6561234567 o 5216561234567") },
                    supportingText = {
                        Text("Usado para enviar comprobantes de venta del punto y recibos de nómina")
                    },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_whatsapp),
                            contentDescription = "WhatsApp",
                            tint = Color.Unspecified,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("employee_whatsapp_input")
                )

                // Google account email for Employee-only Point of Sale access
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Correo electrónico (acceso Punto de Venta)") },
                    placeholder = { Text("ejemplo@gmail.com") },
                    supportingText = {
                        Text("Al iniciar sesión con este correo de Google solo verá su Punto de Venta asignado y se sincronizará con tu Monitor.")
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Email,
                            contentDescription = "Correo electrónico",
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("employee_email_input")
                )

                // Point of Sale assignment
                OutlinedTextField(
                    value = assignedPos,
                    onValueChange = { assignedPos = it },
                    label = { Text("Punto de venta asignado (opcional)") },
                    leadingIcon = { Icon(Icons.Default.Storefront, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (availablePosNames.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availablePosNames.forEach { pos ->
                            FilterChip(
                                selected = assignedPos.equals(pos, ignoreCase = true),
                                onClick = {
                                    assignedPos = if (assignedPos.equals(pos, ignoreCase = true)) "" else pos
                                },
                                label = { Text(pos) }
                            )
                        }
                    }
                }

                // Payment Frequency
                Text(
                    text = "Frecuencia de Pago",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PaymentFrequencyType.entries.forEach { freq ->
                        FilterChip(
                            selected = frequency == freq,
                            onClick = { frequency = freq },
                            label = { Text(freq.label) }
                        )
                    }
                }

                // Salaries
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = baseSalaryStr,
                        onValueChange = { raw ->
                            baseSalaryStr = raw
                            val base = raw.toDoubleOrNull() ?: 0.0
                            if (base > 0.0) {
                                val divisor = when (frequency) {
                                    PaymentFrequencyType.BIWEEKLY -> 15.0
                                    PaymentFrequencyType.MONTHLY -> 30.0
                                    PaymentFrequencyType.WEEKLY -> 6.0
                                }
                                dailySalaryStr = String.format(Locale.US, "%.2f", base / divisor)
                            }
                        },
                        label = { Text("Sueldo Base ($)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("employee_base_salary_input")
                    )

                    OutlinedTextField(
                        value = dailySalaryStr,
                        onValueChange = { dailySalaryStr = it },
                        label = { Text("Sueldo por Día ($)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("employee_daily_salary_input")
                    )
                }

                // Bonuses and Deductions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = bonusesStr,
                        onValueChange = { bonusesStr = it },
                        label = { Text("Bonos / Extras ($)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )

                    OutlinedTextField(
                        value = deductionsStr,
                        onValueChange = { deductionsStr = it },
                        label = { Text("Descuentos / Faltantes ($)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notas u observaciones") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Empleado activo en nómina", fontWeight = FontWeight.SemiBold)
                    Switch(
                        checked = isActive,
                        onCheckedChange = { checked ->
                            isActive = checked
                            if (initialEmployee != null && initialEmployee.id.isNotBlank()) {
                                val base = (baseSalaryStr.toDoubleOrNull() ?: initialEmployee.baseSalary).coerceAtLeast(0.0)
                                val daily = (dailySalaryStr.toDoubleOrNull() ?: initialEmployee.dailySalary).coerceAtLeast(0.0)
                                val bonus = (bonusesStr.toDoubleOrNull() ?: initialEmployee.bonuses).coerceAtLeast(0.0)
                                val deduct = (deductionsStr.toDoubleOrNull() ?: initialEmployee.deductions).coerceAtLeast(0.0)
                                val cleanWa = whatsappPhone.trim().ifBlank { phone.trim() }
                                val cleanPhone = phone.trim().ifBlank { cleanWa }
                                onSave(
                                    initialEmployee.copy(
                                        name = name.trim().ifBlank { initialEmployee.name },
                                        role = role.trim().ifBlank { initialEmployee.role.ifBlank { "Operativo" } },
                                        phone = cleanPhone,
                                        whatsappPhone = cleanWa,
                                        email = email.trim().lowercase(Locale.ROOT),
                                        assignedPointOfSale = assignedPos.trim(),
                                        baseSalary = base,
                                        dailySalary = daily,
                                        paymentFrequency = frequency.name,
                                        isActive = checked,
                                        bonuses = bonus,
                                        deductions = deduct,
                                        notes = notes.trim()
                                    ).normalized()
                                )
                            }
                        }
                    )
                }

                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(
                            text = "Cancelar",
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = {
                            if (name.isBlank()) return@Button
                            val base = (baseSalaryStr.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                            val daily = (dailySalaryStr.toDoubleOrNull() ?: (base / 6.0)).coerceAtLeast(0.0)
                            val bonus = (bonusesStr.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                            val deduct = (deductionsStr.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                            val cleanWa = whatsappPhone.trim().ifBlank { phone.trim() }
                            val cleanPhone = phone.trim().ifBlank { cleanWa }

                            val existingAtt = initialEmployee?.attendance ?: emptyMap()
                            val existingWeekly = initialEmployee?.weeklyAttendance ?: emptyMap()
                            val existingAdvances = initialEmployee?.advances ?: emptyList()

                            onSave(
                                EmployeeRecord(
                                    id = initialEmployee?.id ?: UUID.randomUUID().toString(),
                                    userId = initialEmployee?.userId.orEmpty(),
                                    name = name.trim(),
                                    role = role.trim().ifBlank { "Operativo" },
                                    phone = cleanPhone,
                                    whatsappPhone = cleanWa,
                                    email = email.trim().lowercase(Locale.ROOT),
                                    assignedPointOfSale = assignedPos.trim(),
                                    baseSalary = base,
                                    dailySalary = daily,
                                    paymentFrequency = frequency.name,
                                    isActive = isActive,
                                    attendance = existingAtt,
                                    weeklyAttendance = existingWeekly,
                                    advances = existingAdvances,
                                    bonuses = bonus,
                                    deductions = deduct,
                                    notes = notes.trim(),
                                    hireDateMillis = initialEmployee?.hireDateMillis ?: System.currentTimeMillis(),
                                    activePeriods = initialEmployee?.activePeriods ?: emptyList(),
                                    hasActivePeriodHistory = initialEmployee?.hasActivePeriodHistory ?: false,
                                    createdAt = initialEmployee?.createdAt,
                                    updatedAt = initialEmployee?.updatedAt
                                ).normalized()
                            )
                        },
                        enabled = name.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_employee_button")
                    ) {
                        Text(
                            text = "Guardar",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
