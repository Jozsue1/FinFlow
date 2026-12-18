package com.example.ui.components

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.EmployeeRecord
import com.example.data.model.LedgerTransaction
import com.example.data.model.PointOfSale
import com.example.ui.theme.isDarkThemeActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Preview and dispatch dialog for Ultra HD Point of Sale sales receipt tickets.
 * Automatically resolves the responsible employee ("encargado del punto") and their WhatsApp number,
 * while allowing quick employee selection or manual number override if unassigned.
 */
@Composable
fun PosSalesReceiptDialog(
    transaction: LedgerTransaction,
    pointsOfSale: List<PointOfSale>,
    expenseTransactions: List<LedgerTransaction>,
    employees: List<EmployeeRecord>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isDark = isDarkThemeActive

    val posDisplayName = remember(transaction) {
        transaction.posName.trim().ifBlank {
            transaction.category.trim().ifBlank { "Punto de Venta" }
        }
    }

    val autoMatchedManager = remember(posDisplayName, employees) {
        EmployeeRecord.findManagerForPointOfSale(posDisplayName, employees)
    }

    var selectedManagerId by remember(transaction.id, autoMatchedManager?.id) {
        mutableStateOf(autoMatchedManager?.id.orEmpty())
    }
    val selectedManager = remember(selectedManagerId, employees, autoMatchedManager) {
        employees.firstOrNull { it.id == selectedManagerId } ?: autoMatchedManager
    }

    var whatsAppNumber by remember(transaction.id, selectedManager?.id) {
        mutableStateOf(selectedManager?.resolvedWhatsAppPhone().orEmpty())
    }
    var showEmployeePicker by remember(transaction.id) {
        mutableStateOf(autoMatchedManager == null)
    }

    val payload = remember(
        transaction,
        pointsOfSale,
        expenseTransactions,
        employees,
        selectedManager,
        whatsAppNumber
    ) {
        buildPosReceiptPayload(
            transaction = transaction,
            pointsOfSale = pointsOfSale,
            allExpenseTransactions = expenseTransactions,
            employees = employees,
            managerOverride = selectedManager,
            whatsAppOverride = whatsAppNumber
        )
    }

    var receiptBitmap by remember(transaction.id) { mutableStateOf<Bitmap?>(null) }
    var isRendering by remember(transaction.id) { mutableStateOf(true) }
    var isExporting by remember(transaction.id) { mutableStateOf(false) }

    LaunchedEffect(payload) {
        isRendering = true
        val generated = withContext(Dispatchers.Default) {
            generatePosSalesReceiptBitmap(payload)
        }
        receiptBitmap = generated
        isRendering = false
    }

    val activeEmployeesWithContact = remember(employees) {
        employees.filter { it.isActive }.sortedByDescending {
            it.resolvedWhatsAppPhone().isNotBlank()
        }
    }

    SafeModalDialog(
        onDismissRequest = onDismiss,
        maxWidth = 580.dp
    ) { maxAvailableHeight ->
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxAvailableHeight)
                .testTag("pos_sales_receipt_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 8.dp, top = 12.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Comprobante de Venta",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${payload.posName} • Ticket Ultra HD (1600px)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_pos_receipt_dialog_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar comprobante"
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                // Scrollable Body: Recipient Info + Ultra HD Ticket Preview
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Recipient / WhatsApp Card
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = if (isDark) Color(0xFF0F291E) else Color(0xFFF0FDF4),
                        border = BorderStroke(
                            1.dp,
                            if (isDark) Color(0xFF166534) else Color(0xFF86EFAC)
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                        painter = painterResource(id = R.drawable.ic_whatsapp),
                                        contentDescription = "WhatsApp",
                                        tint = Color.Unspecified,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text(
                                            text = if (selectedManager != null) {
                                                "Encargado: ${selectedManager.name}"
                                            } else {
                                                "Sin encargado asignado al punto"
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (whatsAppNumber.isNotBlank()) {
                                                "WhatsApp destino: $whatsAppNumber"
                                            } else {
                                                "Ingresa el número o elige un empleado abajo"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                if (activeEmployeesWithContact.isNotEmpty()) {
                                    OutlinedButton(
                                        onClick = { showEmployeePicker = !showEmployeePicker },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("toggle_receipt_manager_picker")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Person,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (showEmployeePicker) "Ocultar" else "Cambiar",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                            }

                            if (showEmployeePicker && activeEmployeesWithContact.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    activeEmployeesWithContact.forEach { emp ->
                                        val isSelected = selectedManager?.id == emp.id
                                        val empWa = emp.resolvedWhatsAppPhone()
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = {
                                                selectedManagerId = emp.id
                                                whatsAppNumber = empWa
                                            },
                                            label = {
                                                Text(
                                                    text = if (empWa.isNotBlank()) emp.name else "${emp.name} (sin WA)",
                                                    maxLines = 1
                                                )
                                            }
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = whatsAppNumber,
                                onValueChange = { whatsAppNumber = it },
                                label = { Text("Número de WhatsApp destino") },
                                placeholder = { Text("Ej. 6561234567 o 5216561234567") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pos_receipt_whatsapp_input")
                            )
                        }
                    }

                    // Ticket Ultra HD Visual Preview
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp)),
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFFE2E8F0),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        val bmp = receiptBitmap
                        if (isRendering && bmp == null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(340.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(32.dp))
                                    Text(
                                        text = "Generando ticket Ultra HD...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF334155)
                                    )
                                }
                            }
                        } else if (bmp != null) {
                            val ratio = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Vista previa del comprobante de venta de ${payload.posName}",
                                contentScale = ContentScale.Fit,
                                filterQuality = FilterQuality.High,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(ratio)
                                    .background(Color(0xFFE2E8F0))
                                    .testTag("pos_receipt_preview_image")
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                // Footer Action Buttons (all >= 48.dp touch targets)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            val bmp = receiptBitmap ?: return@OutlinedButton
                            isExporting = true
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    savePosReceiptToGallery(
                                        context = context,
                                        bitmap = bmp,
                                        posName = payload.posName,
                                        dateMillis = payload.dateMillis
                                    )
                                }
                                isExporting = false
                            }
                        },
                        enabled = receiptBitmap != null && !isExporting,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("pos_receipt_save_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = "Guardar en galería",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Guardar",
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }

                    IconButton(
                        onClick = {
                            val bmp = receiptBitmap ?: return@IconButton
                            sharePosReceiptGeneric(context, bmp, payload.posName)
                        },
                        enabled = receiptBitmap != null && !isExporting,
                        modifier = Modifier.testTag("pos_receipt_share_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Compartir comprobante",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    Button(
                        onClick = {
                            val bmp = receiptBitmap ?: return@Button
                            val digitsCount = whatsAppNumber.filter { it.isDigit() }.length
                            if (whatsAppNumber.isNotBlank() && digitsCount < 10) {
                                Toast.makeText(
                                    context,
                                    "Ingresa un número de WhatsApp válido de al menos 10 dígitos",
                                    Toast.LENGTH_SHORT
                                ).show()
                                return@Button
                            }
                            sharePosReceiptViaWhatsApp(
                                context = context,
                                bitmap = bmp,
                                posName = payload.posName,
                                rawWhatsAppPhone = whatsAppNumber
                            )
                        },
                        enabled = receiptBitmap != null && !isExporting,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF16A34A),
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pos_receipt_whatsapp_button")
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_whatsapp),
                            contentDescription = null,
                            tint = Color.Unspecified,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Enviar WhatsApp",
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
