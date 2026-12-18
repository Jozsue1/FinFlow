package com.example.ui.components

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.widget.Toast
import kotlin.math.roundToInt
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.model.ProductionPreset
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Normalizes a phone number into WhatsApp's internal JID format (`@s.whatsapp.net`).
 * Note: For Mexican numbers (+52), WhatsApp's internal JID system requires the `521` prefix
 * followed by the 10-digit number (e.g. `5216564660429@s.whatsapp.net`) to match the registered
 * WhatsApp contact (such as "Marlencita ♥"). Using `52` without `1` causes WhatsApp to open
 * an unregistered phantom number.
 */
fun formatPhoneToWhatsAppJid(rawPhone: String): String? {
    val digits = rawPhone.filter { it.isDigit() }
    if (digits.length < 10) return null
    val normalized = when {
        digits.length == 10 -> "521$digits"
        digits.length == 12 && digits.startsWith("52") && !digits.startsWith("521") ->
            "521${digits.substring(2)}"
        digits.length == 11 && digits.startsWith("1") && digits.drop(1).startsWith("656") ->
            "52$digits"
        else -> digits
    }
    return "$normalized@s.whatsapp.net"
}

enum class ProductionShareMode {
    TWO_SEPARATE_IMAGES,
    COMBINED_SINGLE_IMAGE,
    ONLY_POINTS_TABLE,
    ONLY_BATCH_TABLE
}

/**
 * Represents a single Horneada column (e.g., H1, H2, H3, H4...) that has active production (> 0 pieces).
 */
data class ActiveBatchColumn(
    val batchNumber: Int,
    val headerLabel: String,
    val quantitiesByComida: Map<String, Long>,
    val totalPieces: Long
)

/**
 * Represents a single Point-of-Sale column belonging to a specific Horneada (H1, H2, H3...).
 * Keeping columns grouped per horneada prevents summing the same POS globally across batches
 * (e.g., Josue H1 = 64 and Josue H2 = 48 remain separate columns with a batch divider between them).
 */
data class ActivePointBatchColumn(
    val batchNumber: Int,
    val batchLabel: String,
    val posDisplayName: String,
    val shortHeader: String,
    val distribution: Map<String, Long>
)

/**
 * Compact, inline module displayed in the Production screen to register/update the destination
 * WhatsApp number where production table images will be sent.
 */
@Composable
fun ProductionWhatsAppNumberModule(
    whatsappName: String = ProductionPreset.DEFAULT_PRODUCTION_WA_NAME,
    whatsappPhone: String = ProductionPreset.DEFAULT_PRODUCTION_WA_PHONE,
    onSaveWhatsAppContact: (name: String, phone: String) -> Unit,
    onClickShareTables: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val effectiveName = whatsappName.ifBlank { ProductionPreset.DEFAULT_PRODUCTION_WA_NAME }
    val effectivePhone = whatsappPhone.ifBlank { ProductionPreset.DEFAULT_PRODUCTION_WA_PHONE }

    var isEditing by rememberSaveable { mutableStateOf(false) }
    var draftName by rememberSaveable(effectiveName) { mutableStateOf(effectiveName) }
    var draftPhone by rememberSaveable(effectivePhone) { mutableStateOf(effectivePhone) }

    val formattedDisplay = remember(effectivePhone) {
        val digits = effectivePhone.filter { it.isDigit() }
        val local10 = when {
            digits.length == 10 -> digits
            digits.length == 12 && digits.startsWith("52") -> digits.substring(2)
            digits.length == 13 && digits.startsWith("521") -> digits.substring(3)
            else -> digits
        }
        if (local10.length == 10) {
            "${local10.substring(0, 3)} ${local10.substring(3, 6)} ${local10.substring(6)}"
        } else {
            digits
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("production_whatsapp_module"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, Color(0xFF25D366).copy(alpha = 0.45f))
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
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            draftName = effectiveName
                            draftPhone = effectivePhone
                            isEditing = !isEditing
                        }
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF25D366).copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, Color(0xFF25D366).copy(alpha = 0.6f)),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_whatsapp),
                                contentDescription = "WhatsApp Producción",
                                tint = Color(0xFF25D366),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = effectiveName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "WhatsApp: $formattedDisplay",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            draftName = effectiveName
                            draftPhone = effectivePhone
                            isEditing = !isEditing
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(38.dp)
                            .testTag("toggle_edit_production_whatsapp_button")
                    ) {
                        Icon(
                            imageVector = if (isEditing) Icons.Default.Close else Icons.Default.Edit,
                            contentDescription = "Cambiar contacto o número",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isEditing) "Cerrar" else "Cambiar",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Button(
                        onClick = onClickShareTables,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF1DA851),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .height(38.dp)
                            .testTag("share_production_tables_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Compartir tablas por WhatsApp",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Compartir",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            AnimatedVisibility(visible = isEditing) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = draftName,
                        onValueChange = { draftName = it.take(50) },
                        label = { Text("Nombre del contacto") },
                        placeholder = { Text("Ej. Marlencita ♥") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("production_whatsapp_name_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = draftPhone,
                            onValueChange = { raw ->
                                draftPhone = raw.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' }.take(18)
                            },
                            label = { Text("Número de WhatsApp (10 dígitos)") },
                            placeholder = { Text("Ej. 6564660429") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Phone,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("production_whatsapp_phone_input")
                        )

                        Button(
                            onClick = {
                                val clean = draftPhone.filter { it.isDigit() }
                                if (clean.length < 10) {
                                    Toast.makeText(
                                        context,
                                        "Ingresa un número válido de al menos 10 dígitos",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    val finalName = draftName.trim().ifBlank { ProductionPreset.DEFAULT_PRODUCTION_WA_NAME }
                                    onSaveWhatsAppContact(finalName, clean)
                                    isEditing = false
                                    Toast.makeText(
                                        context,
                                        "Contacto guardado: $finalName ($clean)",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF1DA851),
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("save_production_whatsapp_phone_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Guardar número",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Guardar", fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Modal dialog triggered by the "Compartir" button in ProductionScreen.
 * Pre-configured for "Marlencita ♥" (6564660429) with the option to change the contact/number
 * anytime, previewing the rendered table images, and sending directly via WhatsApp.
 */
@Composable
fun ProductionShareWhatsAppDialog(
    whatsappName: String = ProductionPreset.DEFAULT_PRODUCTION_WA_NAME,
    whatsappPhone: String = ProductionPreset.DEFAULT_PRODUCTION_WA_PHONE,
    onSaveWhatsAppContact: (name: String, phone: String) -> Unit,
    comidas: List<String>,
    pointColumns: List<ActivePointBatchColumn>,
    batchTotals: Map<String, Triple<Long, Long, Long>> = emptyMap(),
    h1Total: Long = 0L,
    h2Total: Long = 0L,
    h3Total: Long = 0L,
    showH3: Boolean = false,
    activeBatchColumns: List<ActiveBatchColumn> = emptyList(),
    appearanceConfig: ProductionTableAppearanceConfig = ProductionTableAppearanceConfig(),
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val effectiveName = whatsappName.ifBlank { ProductionPreset.DEFAULT_PRODUCTION_WA_NAME }
    val effectivePhone = whatsappPhone.ifBlank { ProductionPreset.DEFAULT_PRODUCTION_WA_PHONE }

    var isEditingContact by rememberSaveable { mutableStateOf(false) }
    var nameInput by rememberSaveable(effectiveName) { mutableStateOf(effectiveName) }
    var phoneInput by rememberSaveable(effectivePhone) { mutableStateOf(effectivePhone) }

    val resolvedBatchColumns = remember(activeBatchColumns, comidas, batchTotals, h1Total, h2Total, h3Total) {
        if (activeBatchColumns.isNotEmpty()) {
            val nonZero = activeBatchColumns.filter { it.totalPieces > 0L }
            nonZero.ifEmpty { listOf(activeBatchColumns.first()) }
        } else {
            val fallback = buildList {
                if (h1Total > 0L) {
                    add(
                        ActiveBatchColumn(
                            batchNumber = 1,
                            headerLabel = "H1",
                            quantitiesByComida = comidas.associateWith { batchTotals[it]?.first ?: 0L },
                            totalPieces = h1Total
                        )
                    )
                }
                if (h2Total > 0L) {
                    add(
                        ActiveBatchColumn(
                            batchNumber = 2,
                            headerLabel = "H2",
                            quantitiesByComida = comidas.associateWith { batchTotals[it]?.second ?: 0L },
                            totalPieces = h2Total
                        )
                    )
                }
                if (h3Total > 0L) {
                    add(
                        ActiveBatchColumn(
                            batchNumber = 3,
                            headerLabel = "H3",
                            quantitiesByComida = comidas.associateWith { batchTotals[it]?.third ?: 0L },
                            totalPieces = h3Total
                        )
                    )
                }
            }
            fallback.ifEmpty {
                listOf(
                    ActiveBatchColumn(
                        batchNumber = 1,
                        headerLabel = "H1",
                        quantitiesByComida = comidas.associateWith { 0L },
                        totalPieces = 0L
                    )
                )
            }
        }
    }

    val pointsBitmap = remember(comidas, pointColumns, appearanceConfig) {
        renderProductionMatrixByPointBitmap(
            comidas = comidas,
            pointColumns = pointColumns,
            appearanceConfig = appearanceConfig,
            context = context
        )
    }
    val batchBitmap = remember(comidas, resolvedBatchColumns, appearanceConfig) {
        renderProductionSumByBatchBitmap(
            comidas = comidas,
            activeBatchColumns = resolvedBatchColumns,
            appearanceConfig = appearanceConfig,
            context = context
        )
    }
    val combinedBitmap = remember(pointsBitmap, batchBitmap) {
        renderCombinedProductionTablesBitmap(pointsBitmap, batchBitmap)
    }

    val pointsImageBitmap = remember(pointsBitmap) { pointsBitmap.asImageBitmap() }
    val batchImageBitmap = remember(batchBitmap) { batchBitmap.asImageBitmap() }

    fun saveContactIfModifiedAndSend(mode: ProductionShareMode) {
        val cleanPhone = phoneInput.filter { it.isDigit() }
        val cleanName = nameInput.trim().ifBlank { effectiveName }
        if (cleanPhone.length >= 10 && (cleanPhone != effectivePhone || cleanName != effectiveName)) {
            onSaveWhatsAppContact(cleanName, cleanPhone)
        }
        val targetPhone = if (cleanPhone.length >= 10) cleanPhone else effectivePhone
        shareProductionTablesViaWhatsApp(
            context = context,
            pointsBitmap = pointsBitmap,
            batchBitmap = batchBitmap,
            combinedBitmap = combinedBitmap,
            rawPhone = targetPhone,
            mode = mode
        )
    }

    SafeModalDialog(
        onDismissRequest = onDismiss,
        maxWidth = 560.dp
    ) { maxAvailableHeight ->
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxAvailableHeight)
                .testTag("production_share_whatsapp_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            shadowElevation = 18.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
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
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF25D366).copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, Color(0xFF25D366)),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_whatsapp),
                                    contentDescription = null,
                                    tint = Color(0xFF25D366),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "Enviar a $effectiveName",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "WhatsApp directo: $effectivePhone",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar")
                    }
                }

                // Contact Card with "Cambiar número" toggle inside Modal
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "📱 Destinatario: $effectiveName",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Número: $effectivePhone",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            FilledTonalButton(
                                onClick = {
                                    nameInput = effectiveName
                                    phoneInput = effectivePhone
                                    isEditingContact = !isEditingContact
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Icon(
                                    imageVector = if (isEditingContact) Icons.Default.Close else Icons.Default.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isEditingContact) "Ocultar" else "Cambiar número",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        AnimatedVisibility(visible = isEditingContact) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                OutlinedTextField(
                                    value = nameInput,
                                    onValueChange = { nameInput = it.take(50) },
                                    label = { Text("Nombre del contacto") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Person,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = phoneInput,
                                        onValueChange = { raw ->
                                            phoneInput = raw.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' }.take(18)
                                        },
                                        label = { Text("Número (10 dígitos)") },
                                        placeholder = { Text("6564660429") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Phone,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("modal_production_whatsapp_phone_input")
                                    )

                                    Button(
                                        onClick = {
                                            val clean = phoneInput.filter { it.isDigit() }
                                            if (clean.length < 10) {
                                                Toast.makeText(
                                                    context,
                                                    "Ingresa al menos 10 dígitos",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            } else {
                                                val cleanName = nameInput.trim().ifBlank { ProductionPreset.DEFAULT_PRODUCTION_WA_NAME }
                                                onSaveWhatsAppContact(cleanName, clean)
                                                isEditingContact = false
                                                Toast.makeText(
                                                    context,
                                                    "Guardado: $cleanName ($clean)",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFF1DA851),
                                            contentColor = Color.White
                                        ),
                                        modifier = Modifier
                                            .height(50.dp)
                                            .testTag("modal_save_production_whatsapp_button")
                                    ) {
                                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Guardar", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                // Image Previews (Side-by-Side Thumbnails)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Vista previa de imágenes a enviar",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFF1DA851).copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, Color(0xFF1DA851))
                    ) {
                        Text(
                            text = "ULTRA HD 2400px",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF1DA851),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF0A0A0A),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(max = 220.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(6.dp)
                        ) {
                            Image(
                                bitmap = pointsImageBitmap,
                                contentDescription = "Vista previa Matriz Puntos de Venta HD",
                                contentScale = ContentScale.Fit,
                                filterQuality = androidx.compose.ui.graphics.FilterQuality.High,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = false)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "1. Matriz Puntos (HD)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFFEE77)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF0A0A0A),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(max = 220.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(6.dp)
                        ) {
                            Image(
                                bitmap = batchImageBitmap,
                                contentDescription = "Vista previa Suma por Horneada HD",
                                contentScale = ContentScale.Fit,
                                filterQuality = androidx.compose.ui.graphics.FilterQuality.High,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = false)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "2. Suma Horneada (HD)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFFEE77)
                            )
                        }
                    }
                }

                HorizontalDivider()

                // Primary Action: Send Both Tables (2 Images) via WhatsApp
                Button(
                    onClick = { saveContactIfModifiedAndSend(ProductionShareMode.TWO_SEPARATE_IMAGES) },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF1DA851),
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("send_both_production_images_whatsapp_button")
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_whatsapp),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Enviar 2 Tablas HD a $effectiveName",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Secondary Action: Send Both Tables in 1 Single Combined Image
                FilledTonalButton(
                    onClick = { saveContactIfModifiedAndSend(ProductionShareMode.COMBINED_SINGLE_IMAGE) },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag("send_combined_production_image_whatsapp_button")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Enviar en 1 Imagen HD",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Individual Table Send Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { saveContactIfModifiedAndSend(ProductionShareMode.ONLY_POINTS_TABLE) },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("send_only_points_table_button")
                    ) {
                        Text(
                            text = "Solo Puntos",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = { saveContactIfModifiedAndSend(ProductionShareMode.ONLY_BATCH_TABLE) },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("send_only_batch_table_button")
                    ) {
                        Text(
                            text = "Solo Horneada",
                            style = MaterialTheme.typography.labelMedium,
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

/**
 * Renders Table 1 (MATRIZ PUNTOS DE VENTA) into an Ultra-HD (2400px wide, 6.0x density) PNG Bitmap
 * that preserves the exact visual layout, column weights (1.6f : 1.0f), row heights, font sizes,
 * borders, and colors displayed on the device in ProductionScreen for crisp WhatsApp HD sharing.
 */
fun renderProductionMatrixByPointBitmap(
    comidas: List<String>,
    pointColumns: List<ActivePointBatchColumn>,
    appearanceConfig: ProductionTableAppearanceConfig = ProductionTableAppearanceConfig(),
    context: Context? = null
): Bitmap {
    // Ultra-HD 2400px width (400dp @ 6.0x density) for razor-sharp WhatsApp HD image transmission
    val densityScale = 6.0f
    val bmpWidth = 2400
    val cardPadPx = (14f * densityScale).roundToInt().toFloat()
    val titleRowHeightPx = (36f * densityScale).roundToInt().toFloat()
    val titleBottomGapPx = (12f * densityScale).roundToInt().toFloat()
    val rowHeight = (appearanceConfig.rowDensity.rowHeightDp * densityScale).roundToInt().toFloat()
    val totalRows = comidas.size + 2 // Header + Comidas + Footer ("Total")

    val tableTop = cardPadPx + titleRowHeightPx + titleBottomGapPx
    val tableWidth = bmpWidth - (cardPadPx * 2f)
    val bmpHeight = (tableTop + (totalRows * rowHeight) + cardPadPx).roundToInt().coerceAtLeast(800)

    // Reserve subtle vertical separators between distinct horneada groups (H1 | H2 | H3...)
    val batchDividerW = (3.5f * densityScale).roundToInt().toFloat()
    val separatorBeforeIndices = buildSet {
        for (i in 1 until pointColumns.size) {
            if (pointColumns[i].batchNumber != pointColumns[i - 1].batchNumber) {
                add(i)
            }
        }
    }
    val totalSeparatorW = separatorBeforeIndices.size * batchDividerW
    val usableTableWidth = (tableWidth - totalSeparatorW).coerceAtLeast(100f)

    // Responsive weight so Comidas names (Choriqueso, Chorichile, etc.) always stay crisp and legible
    val colCount = pointColumns.size.coerceAtLeast(1)
    val comidaWeight = maxOf(1.95f, colCount * 0.36f).coerceAtMost(2.85f)
    val pointWeight = 1.0f
    val totalWeight = comidaWeight + (colCount * pointWeight)
    val comidaColW = usableTableWidth * (comidaWeight / totalWeight)
    val pointColW = usableTableWidth * (pointWeight / totalWeight)

    val columnLefts = FloatArray(pointColumns.size)
    val separatorLefts = mutableListOf<Float>()
    var runningX = cardPadPx + comidaColW
    pointColumns.indices.forEach { cIdx ->
        if (cIdx in separatorBeforeIndices) {
            separatorLefts.add(runningX)
            runningX += batchDividerW
        }
        columnLefts[cIdx] = runningX
        runningX += pointColW
    }

    val bitmap = Bitmap.createBitmap(bmpWidth, bmpHeight, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    val theme = appearanceConfig.colorTheme
    val headerBgInt = AndroidColor.parseColor(theme.headerBgHex)
    val headerTextInt = AndroidColor.parseColor(theme.headerTextHex)
    val comidaEvenInt = AndroidColor.parseColor(theme.comidaEvenBgHex)
    val comidaOddInt = AndroidColor.parseColor(theme.comidaOddBgHex)
    val valEvenInt = AndroidColor.parseColor(theme.valueEvenBgHex)
    val valOddInt = AndroidColor.parseColor(theme.valueOddBgHex)
    val bodyTextInt = AndroidColor.parseColor(theme.bodyTextHex)
    val borderInt = AndroidColor.parseColor(theme.borderHex)
    val accentInt = AndroidColor.parseColor(theme.accentHex)

    val resolvedBodyTypeface = if (context != null) {
        appearanceConfig.fontOption.resolveAndroidTypeface(
            context = context,
            isBold = appearanceConfig.isBold,
            isItalic = appearanceConfig.isItalic
        )
    } else {
        val style = when {
            appearanceConfig.isBold && appearanceConfig.isItalic -> Typeface.BOLD_ITALIC
            appearanceConfig.isBold -> Typeface.BOLD
            appearanceConfig.isItalic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        Typeface.create(Typeface.DEFAULT, style)
    }

    val resolvedHeaderTypeface = if (context != null) {
        appearanceConfig.fontOption.resolveAndroidTypeface(
            context = context,
            isBold = true,
            isItalic = appearanceConfig.isItalic
        )
    } else {
        Typeface.create(
            Typeface.DEFAULT,
            if (appearanceConfig.isItalic) Typeface.BOLD_ITALIC else Typeface.BOLD
        )
    }

    // Card background (#0A0A0A) matching ProductionScreen Card container
    canvas.drawColor(AndroidColor.parseColor("#0A0A0A"))

    val baseSp = appearanceConfig.baseFontSizeSp.coerceIn(12, 24)
    val fontSizePx = baseSp * densityScale
    val numberFontSizePx = (baseSp + 1) * densityScale
    val headerFontSizePx = (baseSp + 1) * densityScale
    val cellHorizontalPadPx = 7.5f * densityScale

    val textRenderFlags = Paint.ANTI_ALIAS_FLAG or
        Paint.SUBPIXEL_TEXT_FLAG or
        Paint.LINEAR_TEXT_FLAG or
        Paint.FILTER_BITMAP_FLAG

    val titlePaint = Paint(textRenderFlags).apply {
        color = AndroidColor.WHITE
        textSize = 16.5f * densityScale
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        hinting = Paint.HINTING_ON
    }
    val titleMetrics = titlePaint.fontMetrics
    val titleBaselineY = cardPadPx + (titleRowHeightPx / 2f) - ((titleMetrics.ascent + titleMetrics.descent) / 2f)
    canvas.drawText("MATRIZ PUNTOS DE VENTA", cardPadPx, titleBaselineY, titlePaint)

    val cellFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        isDither = true
    }
    val batchSeparatorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = AndroidColor.argb(
            218,
            AndroidColor.red(accentInt),
            AndroidColor.green(accentInt),
            AndroidColor.blue(accentInt)
        )
    }
    val cellBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 0.65f * densityScale
        color = borderInt
    }
    val outerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f * densityScale
        color = borderInt
    }
    val headerTextPaint = Paint(textRenderFlags).apply {
        color = headerTextInt
        textSize = headerFontSizePx
        typeface = resolvedHeaderTypeface
        isUnderlineText = appearanceConfig.isUnderlineHeaders
        hinting = Paint.HINTING_ON
    }
    val footerTextPaint = Paint(headerTextPaint).apply {
        isUnderlineText = false
        hinting = Paint.HINTING_ON
    }
    val bodyComidaPaint = Paint(textRenderFlags).apply {
        color = bodyTextInt
        textSize = fontSizePx
        typeface = resolvedBodyTypeface
        hinting = Paint.HINTING_ON
    }
    val bodyValPaint = Paint(textRenderFlags).apply {
        color = bodyTextInt
        textSize = numberFontSizePx
        typeface = resolvedBodyTypeface
        textAlign = Paint.Align.CENTER
        hinting = Paint.HINTING_ON
    }

    fun drawCell(
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        bgColor: Int,
        text: String,
        textPaint: Paint,
        alignStart: Boolean
    ) {
        val snappedLeft = left.roundToInt().toFloat()
        val snappedTop = top.roundToInt().toFloat()
        val snappedRight = (left + width).roundToInt().toFloat()
        val snappedBottom = (top + height).roundToInt().toFloat()
        cellFillPaint.color = bgColor
        val rect = RectF(snappedLeft, snappedTop, snappedRight, snappedBottom)
        canvas.drawRect(rect, cellFillPaint)
        canvas.drawRect(rect, cellBorderPaint)

        val cellWidth = snappedRight - snappedLeft
        val cellHeight = snappedBottom - snappedTop
        val origSize = textPaint.textSize
        val origScaleX = textPaint.textScaleX

        if (alignStart) {
            textPaint.textAlign = Paint.Align.LEFT
            val availWidth = cellWidth - (cellHorizontalPadPx * 1.75f)
            val measured = textPaint.measureText(text)
            if (measured > availWidth && availWidth > 10f) {
                val targetSize = (origSize * (availWidth / measured)).coerceAtLeast(9.5f * densityScale)
                textPaint.textSize = targetSize
                val remeasured = textPaint.measureText(text)
                if (remeasured > availWidth) {
                    textPaint.textScaleX = (availWidth / remeasured).coerceIn(0.76f, 1f)
                }
            }
            val adjMetrics = textPaint.fontMetrics
            val adjY = snappedTop + (cellHeight / 2f) - ((adjMetrics.ascent + adjMetrics.descent) / 2f)
            canvas.drawText(text, snappedLeft + cellHorizontalPadPx, adjY, textPaint)
        } else {
            textPaint.textAlign = Paint.Align.CENTER
            val availWidth = cellWidth - (4f * densityScale)
            val measured = textPaint.measureText(text)
            if (measured > availWidth && availWidth > 10f) {
                val targetSize = (origSize * (availWidth / measured)).coerceAtLeast(8.5f * densityScale)
                textPaint.textSize = targetSize
                val remeasured = textPaint.measureText(text)
                if (remeasured > availWidth) {
                    textPaint.textScaleX = (availWidth / remeasured).coerceIn(0.76f, 1f)
                }
            }
            val adjMetrics = textPaint.fontMetrics
            val adjY = snappedTop + (cellHeight / 2f) - ((adjMetrics.ascent + adjMetrics.descent) / 2f)
            canvas.drawText(text, (snappedLeft + snappedRight) / 2f, adjY, textPaint)
        }

        textPaint.textSize = origSize
        textPaint.textScaleX = origScaleX
    }

    // 1. Header Row
    var curY = tableTop
    drawCell(
        left = cardPadPx,
        top = curY,
        width = comidaColW,
        height = rowHeight,
        bgColor = headerBgInt,
        text = appearanceConfig.formatCellText("Comidas"),
        textPaint = headerTextPaint,
        alignStart = true
    )
    if (pointColumns.isEmpty()) {
        drawCell(
            left = cardPadPx + comidaColW,
            top = curY,
            width = pointColW,
            height = rowHeight,
            bgColor = headerBgInt,
            text = "SIN PUNTOS",
            textPaint = headerTextPaint,
            alignStart = false
        )
    } else {
        pointColumns.forEachIndexed { cIdx, col ->
            drawCell(
                left = columnLefts[cIdx],
                top = curY,
                width = pointColW,
                height = rowHeight,
                bgColor = headerBgInt,
                text = appearanceConfig.formatCellText(col.shortHeader),
                textPaint = headerTextPaint,
                alignStart = false
            )
        }
    }

    // 2. Body Rows
    comidas.forEachIndexed { idx, comida ->
        curY += rowHeight
        val isEven = idx % 2 == 0
        val comidaBg = if (isEven) comidaEvenInt else comidaOddInt
        val valueBg = if (isEven) valEvenInt else valOddInt

        drawCell(
            left = cardPadPx,
            top = curY,
            width = comidaColW,
            height = rowHeight,
            bgColor = comidaBg,
            text = appearanceConfig.formatCellText(comida),
            textPaint = bodyComidaPaint,
            alignStart = true
        )
        if (pointColumns.isEmpty()) {
            drawCell(
                left = cardPadPx + comidaColW,
                top = curY,
                width = pointColW,
                height = rowHeight,
                bgColor = valueBg,
                text = "0",
                textPaint = bodyValPaint,
                alignStart = false
            )
        } else {
            pointColumns.forEachIndexed { cIdx, col ->
                val qty = col.distribution[comida] ?: 0L
                drawCell(
                    left = columnLefts[cIdx],
                    top = curY,
                    width = pointColW,
                    height = rowHeight,
                    bgColor = valueBg,
                    text = qty.toString(),
                    textPaint = bodyValPaint,
                    alignStart = false
                )
            }
        }
    }

    // 3. Footer Total Row
    curY += rowHeight
    drawCell(
        left = cardPadPx,
        top = curY,
        width = comidaColW,
        height = rowHeight,
        bgColor = headerBgInt,
        text = appearanceConfig.formatCellText("Total"),
        textPaint = footerTextPaint,
        alignStart = true
    )
    if (pointColumns.isEmpty()) {
        drawCell(
            left = cardPadPx + comidaColW,
            top = curY,
            width = pointColW,
            height = rowHeight,
            bgColor = headerBgInt,
            text = "0",
            textPaint = footerTextPaint,
            alignStart = false
        )
    } else {
        pointColumns.forEachIndexed { cIdx, col ->
            val colTotal = col.distribution.values.sum()
            drawCell(
                left = columnLefts[cIdx],
                top = curY,
                width = pointColW,
                height = rowHeight,
                bgColor = headerBgInt,
                text = colTotal.toString(),
                textPaint = footerTextPaint,
                alignStart = false
            )
        }
    }

    val tableBottom = curY + rowHeight

    // Draw sleek vertical separators between H1, H2, H3... point groups
    separatorLefts.forEach { sepLeft ->
        val snappedSepLeft = sepLeft.roundToInt().toFloat()
        val snappedSepRight = (sepLeft + batchDividerW).roundToInt().toFloat()
        canvas.drawRect(
            RectF(snappedSepLeft, tableTop, snappedSepRight, tableBottom),
            batchSeparatorPaint
        )
    }

    // Draw outer table border matching Modifier.border(1.dp, borderColor)
    canvas.drawRect(
        RectF(cardPadPx, tableTop, cardPadPx + tableWidth, tableBottom),
        outerBorderPaint
    )

    return bitmap
}

/**
 * Renders Table 2 (SUMA POR HORNEADA) into an Ultra-HD (2400px wide, 6.0x density) PNG Bitmap
 * that preserves the exact visual layout, column weights (1.8f : 1.0f), active horneada columns
 * (only those with production), row heights, font sizes, borders, and colors displayed on the device.
 */
fun renderProductionSumByBatchBitmap(
    comidas: List<String>,
    activeBatchColumns: List<ActiveBatchColumn>,
    appearanceConfig: ProductionTableAppearanceConfig = ProductionTableAppearanceConfig(),
    context: Context? = null
): Bitmap {
    fun formatCarteras(totalPieces: Long): String {
        val ratio = totalPieces.toDouble() / 16.0
        return if (totalPieces % 16L == 0L) {
            (totalPieces / 16L).toString()
        } else {
            String.format(Locale.US, "%.1f", ratio)
        }
    }

    val columnsToRender = activeBatchColumns.filter { it.totalPieces > 0L }.ifEmpty {
        listOf(
            activeBatchColumns.firstOrNull() ?: ActiveBatchColumn(
                batchNumber = 1,
                headerLabel = "H1",
                quantitiesByComida = comidas.associateWith { 0L },
                totalPieces = 0L
            )
        )
    }

    // Ultra-HD 2400px width (400dp @ 6.0x density) for razor-sharp WhatsApp HD image transmission
    val densityScale = 6.0f
    val bmpWidth = 2400
    val cardPadPx = (14f * densityScale).roundToInt().toFloat()
    val titleRowHeightPx = (36f * densityScale).roundToInt().toFloat()
    val titleBottomGapPx = (12f * densityScale).roundToInt().toFloat()
    val rowHeight = (appearanceConfig.rowDensity.rowHeightDp * densityScale).roundToInt().toFloat()
    val totalRows = comidas.size + 3 // Header + Comidas + Pzs Totales + Carteras (16pz)

    val tableTop = cardPadPx + titleRowHeightPx + titleBottomGapPx
    val tableWidth = bmpWidth - (cardPadPx * 2f)
    val bmpHeight = (tableTop + (totalRows * rowHeight) + cardPadPx).roundToInt().coerceAtLeast(800)

    // Responsive Comidas column weight so long names (Choriqueso, Chorichile, Carteras (16pz)) stay crisp
    val batchColsCount = columnsToRender.size.coerceAtLeast(1)
    val comidaWeight = maxOf(1.95f, batchColsCount * 0.42f).coerceAtMost(2.85f)
    val batchWeight = 1.0f
    val totalWeight = comidaWeight + (batchColsCount * batchWeight)
    val comidaColW = tableWidth * (comidaWeight / totalWeight)
    val batchColW = tableWidth * (batchWeight / totalWeight)

    val bitmap = Bitmap.createBitmap(bmpWidth, bmpHeight, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(AndroidColor.parseColor("#0A0A0A"))

    val theme = appearanceConfig.colorTheme
    val headerBgInt = AndroidColor.parseColor(theme.headerBgHex)
    val headerTextInt = AndroidColor.parseColor(theme.headerTextHex)
    val comidaEvenInt = AndroidColor.parseColor(theme.comidaEvenBgHex)
    val comidaOddInt = AndroidColor.parseColor(theme.comidaOddBgHex)
    val valEvenInt = AndroidColor.parseColor(theme.valueEvenBgHex)
    val valOddInt = AndroidColor.parseColor(theme.valueOddBgHex)
    val bodyTextInt = AndroidColor.parseColor(theme.bodyTextHex)
    val borderInt = AndroidColor.parseColor(theme.borderHex)
    val accentInt = AndroidColor.parseColor(theme.accentHex)

    val resolvedBodyTypeface = if (context != null) {
        appearanceConfig.fontOption.resolveAndroidTypeface(
            context = context,
            isBold = appearanceConfig.isBold,
            isItalic = appearanceConfig.isItalic
        )
    } else {
        val style = when {
            appearanceConfig.isBold && appearanceConfig.isItalic -> Typeface.BOLD_ITALIC
            appearanceConfig.isBold -> Typeface.BOLD
            appearanceConfig.isItalic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        Typeface.create(Typeface.DEFAULT, style)
    }

    val resolvedHeaderTypeface = if (context != null) {
        appearanceConfig.fontOption.resolveAndroidTypeface(
            context = context,
            isBold = true,
            isItalic = appearanceConfig.isItalic
        )
    } else {
        Typeface.create(
            Typeface.DEFAULT,
            if (appearanceConfig.isItalic) Typeface.BOLD_ITALIC else Typeface.BOLD
        )
    }

    val baseSp = appearanceConfig.baseFontSizeSp.coerceIn(12, 24)
    val fontSizePx = baseSp * densityScale
    val numberFontSizePx = (baseSp + 1) * densityScale
    val headerFontSizePx = (baseSp + 1) * densityScale
    val cellHorizontalPadPx = 7.5f * densityScale

    val textRenderFlags = Paint.ANTI_ALIAS_FLAG or
        Paint.SUBPIXEL_TEXT_FLAG or
        Paint.LINEAR_TEXT_FLAG or
        Paint.FILTER_BITMAP_FLAG

    val titlePaint = Paint(textRenderFlags).apply {
        color = AndroidColor.WHITE
        textSize = 16.5f * densityScale
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        hinting = Paint.HINTING_ON
    }
    val titleMetrics = titlePaint.fontMetrics
    val titleBaselineY = cardPadPx + (titleRowHeightPx / 2f) - ((titleMetrics.ascent + titleMetrics.descent) / 2f)
    canvas.drawText("SUMA POR HORNEADA", cardPadPx, titleBaselineY, titlePaint)

    val cellFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        isDither = true
    }
    val cellBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 0.65f * densityScale
        color = borderInt
    }
    val outerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f * densityScale
        color = borderInt
    }
    val headerTextPaint = Paint(textRenderFlags).apply {
        color = headerTextInt
        textSize = headerFontSizePx
        typeface = resolvedHeaderTypeface
        isUnderlineText = appearanceConfig.isUnderlineHeaders
        hinting = Paint.HINTING_ON
    }
    val footerTextPaint = Paint(headerTextPaint).apply {
        isUnderlineText = false
        hinting = Paint.HINTING_ON
    }
    val carterasTextPaint = Paint(textRenderFlags).apply {
        color = accentInt
        textSize = headerFontSizePx
        typeface = resolvedHeaderTypeface
        isUnderlineText = false
        hinting = Paint.HINTING_ON
    }
    val bodyComidaPaint = Paint(textRenderFlags).apply {
        color = bodyTextInt
        textSize = fontSizePx
        typeface = resolvedBodyTypeface
        hinting = Paint.HINTING_ON
    }
    val bodyValPaint = Paint(textRenderFlags).apply {
        color = bodyTextInt
        textSize = numberFontSizePx
        typeface = resolvedBodyTypeface
        textAlign = Paint.Align.CENTER
        hinting = Paint.HINTING_ON
    }

    fun drawCell(
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        bgColor: Int,
        text: String,
        textPaint: Paint,
        alignStart: Boolean
    ) {
        val snappedLeft = left.roundToInt().toFloat()
        val snappedTop = top.roundToInt().toFloat()
        val snappedRight = (left + width).roundToInt().toFloat()
        val snappedBottom = (top + height).roundToInt().toFloat()
        cellFillPaint.color = bgColor
        val rect = RectF(snappedLeft, snappedTop, snappedRight, snappedBottom)
        canvas.drawRect(rect, cellFillPaint)
        canvas.drawRect(rect, cellBorderPaint)

        val cellWidth = snappedRight - snappedLeft
        val cellHeight = snappedBottom - snappedTop
        val origSize = textPaint.textSize
        val origScaleX = textPaint.textScaleX

        if (alignStart) {
            textPaint.textAlign = Paint.Align.LEFT
            val availWidth = cellWidth - (cellHorizontalPadPx * 1.75f)
            val measured = textPaint.measureText(text)
            if (measured > availWidth && availWidth > 10f) {
                val targetSize = (origSize * (availWidth / measured)).coerceAtLeast(9.5f * densityScale)
                textPaint.textSize = targetSize
                val remeasured = textPaint.measureText(text)
                if (remeasured > availWidth) {
                    textPaint.textScaleX = (availWidth / remeasured).coerceIn(0.76f, 1f)
                }
            }
            val adjMetrics = textPaint.fontMetrics
            val adjY = snappedTop + (cellHeight / 2f) - ((adjMetrics.ascent + adjMetrics.descent) / 2f)
            canvas.drawText(text, snappedLeft + cellHorizontalPadPx, adjY, textPaint)
        } else {
            textPaint.textAlign = Paint.Align.CENTER
            val availWidth = cellWidth - (4f * densityScale)
            val measured = textPaint.measureText(text)
            if (measured > availWidth && availWidth > 10f) {
                val targetSize = (origSize * (availWidth / measured)).coerceAtLeast(8.5f * densityScale)
                textPaint.textSize = targetSize
                val remeasured = textPaint.measureText(text)
                if (remeasured > availWidth) {
                    textPaint.textScaleX = (availWidth / remeasured).coerceIn(0.76f, 1f)
                }
            }
            val adjMetrics = textPaint.fontMetrics
            val adjY = snappedTop + (cellHeight / 2f) - ((adjMetrics.ascent + adjMetrics.descent) / 2f)
            canvas.drawText(text, (snappedLeft + snappedRight) / 2f, adjY, textPaint)
        }

        textPaint.textSize = origSize
        textPaint.textScaleX = origScaleX
    }

    // 1. Header Row (Comidas + only active H columns)
    var curY = tableTop
    drawCell(cardPadPx, curY, comidaColW, rowHeight, headerBgInt, appearanceConfig.formatCellText("Comidas"), headerTextPaint, true)
    columnsToRender.forEachIndexed { bIdx, batchCol ->
        drawCell(
            left = cardPadPx + comidaColW + bIdx * batchColW,
            top = curY,
            width = batchColW,
            height = rowHeight,
            bgColor = headerBgInt,
            text = appearanceConfig.formatCellText(batchCol.headerLabel),
            textPaint = headerTextPaint,
            alignStart = false
        )
    }

    // 2. Body Rows
    comidas.forEachIndexed { idx, comida ->
        curY += rowHeight
        val isEven = idx % 2 == 0
        val comidaBg = if (isEven) comidaEvenInt else comidaOddInt
        val valueBg = if (isEven) valEvenInt else valOddInt

        drawCell(cardPadPx, curY, comidaColW, rowHeight, comidaBg, appearanceConfig.formatCellText(comida), bodyComidaPaint, true)
        columnsToRender.forEachIndexed { bIdx, batchCol ->
            val qty = batchCol.quantitiesByComida[comida] ?: 0L
            drawCell(
                left = cardPadPx + comidaColW + bIdx * batchColW,
                top = curY,
                width = batchColW,
                height = rowHeight,
                bgColor = valueBg,
                text = qty.toString(),
                textPaint = bodyValPaint,
                alignStart = false
            )
        }
    }

    // 3. Footer Row 1: Pzs Totales
    curY += rowHeight
    drawCell(cardPadPx, curY, comidaColW, rowHeight, headerBgInt, appearanceConfig.formatCellText("Pzs Totales"), footerTextPaint, true)
    columnsToRender.forEachIndexed { bIdx, batchCol ->
        drawCell(
            left = cardPadPx + comidaColW + bIdx * batchColW,
            top = curY,
            width = batchColW,
            height = rowHeight,
            bgColor = headerBgInt,
            text = batchCol.totalPieces.toString(),
            textPaint = footerTextPaint,
            alignStart = false
        )
    }

    // 4. Footer Row 2: Carteras (16pz) — exact match to device (headerBgInt + accentInt)
    curY += rowHeight
    drawCell(cardPadPx, curY, comidaColW, rowHeight, headerBgInt, appearanceConfig.formatCellText("Carteras (16pz)"), carterasTextPaint, true)
    columnsToRender.forEachIndexed { bIdx, batchCol ->
        drawCell(
            left = cardPadPx + comidaColW + bIdx * batchColW,
            top = curY,
            width = batchColW,
            height = rowHeight,
            bgColor = headerBgInt,
            text = formatCarteras(batchCol.totalPieces),
            textPaint = carterasTextPaint,
            alignStart = false
        )
    }

    // Draw outer table border matching Modifier.border(1.dp, borderColor)
    canvas.drawRect(
        RectF(cardPadPx, tableTop, cardPadPx + tableWidth, curY + rowHeight),
        outerBorderPaint
    )

    return bitmap
}

/**
 * Overload for backward compatibility with Triple<Long, Long, Long> batchTotals.
 */
fun renderProductionSumByBatchBitmap(
    comidas: List<String>,
    batchTotals: Map<String, Triple<Long, Long, Long>>,
    h1Total: Long,
    h2Total: Long,
    h3Total: Long,
    showH3: Boolean,
    appearanceConfig: ProductionTableAppearanceConfig = ProductionTableAppearanceConfig(),
    context: Context? = null
): Bitmap {
    val activeCols = buildList {
        if (h1Total > 0L) {
            add(
                ActiveBatchColumn(
                    batchNumber = 1,
                    headerLabel = "H1",
                    quantitiesByComida = comidas.associateWith { batchTotals[it]?.first ?: 0L },
                    totalPieces = h1Total
                )
            )
        }
        if (h2Total > 0L) {
            add(
                ActiveBatchColumn(
                    batchNumber = 2,
                    headerLabel = "H2",
                    quantitiesByComida = comidas.associateWith { batchTotals[it]?.second ?: 0L },
                    totalPieces = h2Total
                )
            )
        }
        if (h3Total > 0L || (showH3 && h3Total > 0L)) {
            add(
                ActiveBatchColumn(
                    batchNumber = 3,
                    headerLabel = "H3",
                    quantitiesByComida = comidas.associateWith { batchTotals[it]?.third ?: 0L },
                    totalPieces = h3Total
                )
            )
        }
    }
    return renderProductionSumByBatchBitmap(
        comidas = comidas,
        activeBatchColumns = activeCols,
        appearanceConfig = appearanceConfig,
        context = context
    )
}

/**
 * Combines both Production Table bitmaps vertically into a single Ultra-HD PNG.
 */
fun renderCombinedProductionTablesBitmap(
    pointsBitmap: Bitmap,
    batchBitmap: Bitmap
): Bitmap {
    val gap = 48
    val width = maxOf(pointsBitmap.width, batchBitmap.width)
    val height = pointsBitmap.height + gap + batchBitmap.height
    val combined = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(combined)
    canvas.drawColor(AndroidColor.parseColor("#0A0A0A"))

    val highQualityPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    val pointsLeft = (width - pointsBitmap.width) / 2f
    val batchLeft = (width - batchBitmap.width) / 2f
    canvas.drawBitmap(pointsBitmap, pointsLeft, 0f, highQualityPaint)
    canvas.drawBitmap(batchBitmap, batchLeft, (pointsBitmap.height + gap).toFloat(), highQualityPaint)
    return combined
}

/**
 * Saves the requested production bitmap(s) into the FileProvider cache directory and launches
 * WhatsApp (or WhatsApp Business) directly addressed to [rawPhone] via "jid" without extra text.
 */
fun shareProductionTablesViaWhatsApp(
    context: Context,
    pointsBitmap: Bitmap,
    batchBitmap: Bitmap,
    combinedBitmap: Bitmap,
    rawPhone: String,
    mode: ProductionShareMode = ProductionShareMode.TWO_SEPARATE_IMAGES
) {
    try {
        val dir = File(context.cacheDir, "shared_reports").apply { mkdirs() }

        fun saveBitmapToUri(bmp: Bitmap, fileName: String): Uri {
            val file = File(dir, fileName)
            FileOutputStream(file).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            return FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
        }

        val jid = formatPhoneToWhatsAppJid(rawPhone.ifBlank { ProductionPreset.DEFAULT_PRODUCTION_WA_PHONE })

        val uris: ArrayList<Uri> = when (mode) {
            ProductionShareMode.TWO_SEPARATE_IMAGES -> arrayListOf(
                saveBitmapToUri(pointsBitmap, "Produccion_1_Matriz_Puntos.png"),
                saveBitmapToUri(batchBitmap, "Produccion_2_Suma_Horneada.png")
            )
            ProductionShareMode.COMBINED_SINGLE_IMAGE -> arrayListOf(
                saveBitmapToUri(combinedBitmap, "Tablas_Produccion_Completa.png")
            )
            ProductionShareMode.ONLY_POINTS_TABLE -> arrayListOf(
                saveBitmapToUri(pointsBitmap, "Produccion_Matriz_Puntos.png")
            )
            ProductionShareMode.ONLY_BATCH_TABLE -> arrayListOf(
                saveBitmapToUri(batchBitmap, "Produccion_Suma_Horneada.png")
            )
        }

        fun buildWhatsAppIntent(pkg: String?): Intent {
            return if (uris.size == 1) {
                val singleUri = uris.first()
                Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, singleUri)
                    clipData = ClipData.newRawUri("", singleUri)
                    if (jid != null) {
                        putExtra("jid", jid)
                    }
                    if (pkg != null) {
                        setPackage(pkg)
                    }
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            } else {
                val clip = ClipData.newRawUri("", uris.first()).apply {
                    for (i in 1 until uris.size) {
                        addItem(ClipData.Item(uris[i]))
                    }
                }
                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = "image/png"
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                    clipData = clip
                    if (jid != null) {
                        putExtra("jid", jid)
                    }
                    if (pkg != null) {
                        setPackage(pkg)
                    }
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
        }

        try {
            context.startActivity(buildWhatsAppIntent("com.whatsapp"))
        } catch (_: Exception) {
            try {
                context.startActivity(buildWhatsAppIntent("com.whatsapp.w4b"))
            } catch (_: Exception) {
                context.startActivity(
                    Intent.createChooser(
                        buildWhatsAppIntent(null),
                        "Compartir Tablas de Producción"
                    )
                )
            }
        }
    } catch (e: Exception) {
        Toast.makeText(
            context,
            "Error al compartir tablas: ${e.localizedMessage}",
            Toast.LENGTH_SHORT
        ).show()
    }
}
