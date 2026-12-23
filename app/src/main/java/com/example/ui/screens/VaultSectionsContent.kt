package com.example.ui.screens

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.PersistableBundle
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.DecryptedSatProfile
import com.example.data.model.DecryptedVaultDocument
import com.example.data.model.SatSubAccount
import com.example.data.model.VaultFileRef
import com.example.data.model.VaultItemBucket
import com.example.data.model.VaultSection
import com.example.ui.viewmodel.SatFileSlot
import com.example.ui.viewmodel.VaultUiState
import kotlinx.coroutines.delay
import java.util.Arrays
import java.util.Locale

private val SecBgDark = Color(0xFF0E1729)
private val SecCardSurface = Color(0xFF132038)
private val SecCardBorder = Color(0xFF243A5E)
private val SecEmerald = Color(0xFF10E58A)
private val SecCyan = Color(0xFF22D3EE)
private val SecAmber = Color(0xFFF59E0B)
private val SecViolet = Color(0xFFA78BFA)
private val SecDanger = Color(0xFFF87171)
private val SecTextPrimary = Color(0xFFF8FAFC)
private val SecTextMuted = Color(0xFF94A3B8)

private data class VaultGalleryCardSpec(
    val section: VaultSection,
    val icon: ImageVector,
    val accent: Color,
    val secondaryAccent: Color,
    val badgeText: String,
    val testTag: String
)

private fun formatFileSizeLabel(bytes: Long): String {
    return when {
        bytes <= 0L -> "0 B"
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
    }
}

private fun copyVaultSecret(
    context: Context,
    label: String,
    value: String,
    sensitive: Boolean
) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    val clip = ClipData.newPlainText(label, value)
    if (sensitive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        clip.description.extras = PersistableBundle().apply {
            putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
        }
    }
    clipboard.setPrimaryClip(clip)
    val msg = if (sensitive) {
        "$label copiada (se limpiará en 30 s)"
    } else {
        "$label copiado"
    }
    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
}

private fun wipeVaultClipboard(context: Context) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            clipboard.clearPrimaryClip()
        } else {
            clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
        }
    } catch (_: Exception) {
    }
}

/**
 * Visual Gallery Menu inside the unlocked Vault allowing quick entry into:
 * 1. Cuentas
 * 2. SAT (Marlen & Josué)
 * 3. Documentos de Identidad
 * 4. Propiedades y Contratos
 */
@Composable
fun VaultGalleryMenuView(
    uiState: VaultUiState,
    onSelectSection: (VaultSection) -> Unit
) {
    val totalSatFiles = uiState.satProfiles.values.sumOf { it.totalStoredFiles }
    val allCards = remember(
        uiState.accounts.size,
        totalSatFiles,
        uiState.identityDocuments.size,
        uiState.propertyDocuments.size
    ) {
        listOf(
            VaultGalleryCardSpec(
                section = VaultSection.ACCOUNTS,
                icon = Icons.Default.Key,
                accent = SecEmerald,
                secondaryAccent = Color(0xFF065F46),
                badgeText = if (uiState.accounts.size == 1) "1 cuenta" else "${uiState.accounts.size} cuentas",
                testTag = "vault_gallery_accounts_card"
            ),
            VaultGalleryCardSpec(
                section = VaultSection.SAT,
                icon = Icons.Default.AccountBalance,
                accent = SecCyan,
                secondaryAccent = Color(0xFF0E4A6F),
                badgeText = if (totalSatFiles > 0) "Marlen • Josué ($totalSatFiles)" else "Marlen • Josué",
                testTag = "vault_gallery_sat_card"
            ),
            VaultGalleryCardSpec(
                section = VaultSection.IDENTITY,
                icon = Icons.Default.Badge,
                accent = SecAmber,
                secondaryAccent = Color(0xFF78350F),
                badgeText = if (uiState.identityDocuments.size == 1) "1 documento" else "${uiState.identityDocuments.size} documentos",
                testTag = "vault_gallery_identity_card"
            ),
            VaultGalleryCardSpec(
                section = VaultSection.PROPERTY,
                icon = Icons.Default.Description,
                accent = SecViolet,
                secondaryAccent = Color(0xFF4C1D95),
                badgeText = if (uiState.propertyDocuments.size == 1) "1 documento" else "${uiState.propertyDocuments.size} documentos",
                testTag = "vault_gallery_property_card"
            )
        )
    }

    val query = uiState.searchQuery.trim().lowercase()
    val filteredCards = remember(allCards, query) {
        if (query.isEmpty()) allCards
        else allCards.filter {
            it.section.title.lowercase().contains(query) ||
                it.section.subtitle.lowercase().contains(query) ||
                it.badgeText.lowercase().contains(query)
        }
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier
            .fillMaxSize()
            .testTag("vault_gallery_grid"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(items = filteredCards, key = { it.section.name }) { spec ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.86f)
                    .clip(RoundedCornerShape(24.dp))
                    .clickable { onSelectSection(spec.section) }
                    .testTag(spec.testTag),
                shape = RoundedCornerShape(24.dp),
                color = SecCardSurface,
                border = BorderStroke(1.dp, spec.accent.copy(alpha = 0.38f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    spec.secondaryAccent.copy(alpha = 0.42f),
                                    SecCardSurface,
                                    Color(0xFF0B1424)
                                )
                            )
                        )
                        .padding(16.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(spec.accent.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = spec.icon,
                                    contentDescription = spec.section.title,
                                    tint = spec.accent,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = spec.accent.copy(alpha = 0.8f),
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = spec.section.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = SecTextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = spec.section.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = SecTextMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = spec.accent.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = spec.badgeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = spec.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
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
 * SAT Vault Section with dedicated encrypted sub-accounts for Marlen and Josué.
 * Stores e.firma (.cer + .key + private FIEL password), CSD (.cer + .key + private CSD password),
 * RFC, SAT portal password, and extra fiscal documents — 100% client-side AES-256-GCM encrypted.
 */
@Composable
fun VaultSatSectionView(
    uiState: VaultUiState,
    onSelectSubAccount: (SatSubAccount) -> Unit,
    onSaveMetadata: (
        sub: SatSubAccount,
        rfc: String,
        portalPass: String,
        fielPass: String,
        csdPass: String,
        notes: String
    ) -> Unit,
    onUploadFile: (SatSubAccount, SatFileSlot, Uri) -> Unit,
    onRemoveFile: (SatSubAccount, SatFileSlot, VaultFileRef) -> Unit,
    onExportFile: (VaultFileRef, Uri) -> Unit
) {
    val context = LocalContext.current
    val activeSub = uiState.selectedSatSubAccount
    val profile = uiState.satProfiles[activeSub]
        ?: DecryptedSatProfile(profileId = activeSub.docId, ownerName = activeSub.displayName)

    var rfc by remember(activeSub, profile.rfc) { mutableStateOf(profile.rfc) }
    var portalPassword by remember(activeSub, profile.portalPassword) { mutableStateOf(profile.portalPassword) }
    var fielPassword by remember(activeSub, profile.fielPassword) { mutableStateOf(profile.fielPassword) }
    var csdPassword by remember(activeSub, profile.csdPassword) { mutableStateOf(profile.csdPassword) }
    var notes by remember(activeSub, profile.notes) { mutableStateOf(profile.notes) }

    var showPortalPass by remember(activeSub) { mutableStateOf(false) }
    var showFielPass by remember(activeSub) { mutableStateOf(false) }
    var showCsdPass by remember(activeSub) { mutableStateOf(false) }
    var clipboardCountdown by remember { mutableIntStateOf(0) }

    var pendingUploadSlot by remember { mutableStateOf<SatFileSlot?>(null) }
    var pendingExportRef by remember { mutableStateOf<VaultFileRef?>(null) }

    LaunchedEffect(clipboardCountdown) {
        if (clipboardCountdown > 0) {
            delay(1000L)
            clipboardCountdown -= 1
            if (clipboardCountdown == 0) wipeVaultClipboard(context)
        }
    }

    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val slot = pendingUploadSlot
        pendingUploadSlot = null
        if (uri != null && slot != null) {
            onUploadFile(activeSub, slot, uri)
        }
    }

    val createExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { destUri ->
        val ref = pendingExportRef
        pendingExportRef = null
        if (destUri != null && ref != null) {
            onExportFile(ref, destUri)
        }
    }

    val hasUnsavedChanges = rfc != profile.rfc ||
        portalPassword != profile.portalPassword ||
        fielPassword != profile.fielPassword ||
        csdPassword != profile.csdPassword ||
        notes != profile.notes

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = SecTextPrimary,
        unfocusedTextColor = SecTextPrimary,
        focusedBorderColor = SecCyan,
        unfocusedBorderColor = SecCardBorder,
        focusedLabelColor = SecCyan,
        unfocusedLabelColor = SecTextMuted,
        cursorColor = SecCyan,
        focusedContainerColor = SecBgDark,
        unfocusedContainerColor = SecBgDark
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Sub-account switcher: Marlen / Josué
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SatSubAccount.entries.forEach { sub ->
                val isSelected = sub == activeSub
                val subProfile = uiState.satProfiles[sub]
                val fileCount = subProfile?.totalStoredFiles ?: 0
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 66.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onSelectSubAccount(sub) }
                        .testTag("vault_sat_sub_${sub.name.lowercase()}"),
                    shape = RoundedCornerShape(18.dp),
                    color = if (isSelected) SecCyan.copy(alpha = 0.18f) else SecCardSurface,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) SecCyan else SecCardBorder
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) SecCyan.copy(alpha = 0.24f) else SecCardBorder.copy(alpha = 0.5f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = if (isSelected) SecCyan else SecTextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = sub.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = SecTextPrimary
                            )
                            Text(
                                text = if (fileCount > 0) "$fileCount archivos" else "Sin archivos",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) SecCyan else SecTextMuted
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = clipboardCountdown > 0) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = SecAmber.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, SecAmber.copy(alpha = 0.4f))
            ) {
                Text(
                    text = "Portapapeles protegido: se limpiará automáticamente en ${clipboardCountdown}s",
                    style = MaterialTheme.typography.labelSmall,
                    color = SecAmber,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        // Card 1: e.firma (FIEL) — .cer, .key & Private FIEL Password
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = SecCardSurface),
            border = BorderStroke(1.dp, SecEmerald.copy(alpha = 0.4f))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.VerifiedUser, null, tint = SecEmerald, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "e.firma (FIEL) — ${activeSub.displayName}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = SecTextPrimary
                        )
                        Text(
                            text = "Certificado .cer, llave privada .key y contraseña privada",
                            style = MaterialTheme.typography.labelSmall,
                            color = SecTextMuted
                        )
                    }
                }

                SatEncryptedFileSlotRow(
                    title = "Certificado e.firma (.cer)",
                    fileRef = profile.fielCerFile,
                    isBusy = uiState.isBusy,
                    accentColor = SecEmerald,
                    uploadTag = "sat_upload_fiel_cer",
                    onUpload = {
                        pendingUploadSlot = SatFileSlot.FIEL_CER
                        openDocLauncher.launch(arrayOf("*/*"))
                    },
                    onExport = { ref ->
                        pendingExportRef = ref
                        createExportLauncher.launch(ref.fileName)
                    },
                    onDelete = { ref -> onRemoveFile(activeSub, SatFileSlot.FIEL_CER, ref) }
                )

                SatEncryptedFileSlotRow(
                    title = "Llave privada e.firma (.key)",
                    fileRef = profile.fielKeyFile,
                    isBusy = uiState.isBusy,
                    accentColor = SecEmerald,
                    uploadTag = "sat_upload_fiel_key",
                    onUpload = {
                        pendingUploadSlot = SatFileSlot.FIEL_KEY
                        openDocLauncher.launch(arrayOf("*/*"))
                    },
                    onExport = { ref ->
                        pendingExportRef = ref
                        createExportLauncher.launch(ref.fileName)
                    },
                    onDelete = { ref -> onRemoveFile(activeSub, SatFileSlot.FIEL_KEY, ref) }
                )

                OutlinedTextField(
                    value = fielPassword,
                    onValueChange = { fielPassword = it },
                    label = { Text("Contraseña privada de la e.firma (FIEL)") },
                    leadingIcon = { Icon(Icons.Default.VpnKey, null, tint = SecEmerald) },
                    trailingIcon = {
                        Row {
                            IconButton(onClick = { showFielPass = !showFielPass }) {
                                Icon(
                                    imageVector = if (showFielPass) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Mostrar contraseña FIEL",
                                    tint = SecTextMuted
                                )
                            }
                            if (fielPassword.isNotBlank()) {
                                IconButton(
                                    onClick = {
                                        copyVaultSecret(context, "Contraseña FIEL", fielPassword, sensitive = true)
                                        clipboardCountdown = 30
                                    }
                                ) {
                                    Icon(Icons.Default.ContentCopy, "Copiar contraseña FIEL", tint = SecEmerald)
                                }
                            }
                        }
                    },
                    visualTransformation = if (showFielPass) VisualTransformation.None else PasswordVisualTransformation(),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sat_fiel_password_input")
                )
            }
        }

        // Card 2: Certificados de Sellos Digitales (CSD) — .cer, .key & Private CSD Password
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = SecCardSurface),
            border = BorderStroke(1.dp, SecCyan.copy(alpha = 0.4f))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Lock, null, tint = SecCyan, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sellos Digitales (CSD) — ${activeSub.displayName}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = SecTextPrimary
                        )
                        Text(
                            text = "Certificado CSD .cer, llave privada .key y contraseña privada",
                            style = MaterialTheme.typography.labelSmall,
                            color = SecTextMuted
                        )
                    }
                }

                SatEncryptedFileSlotRow(
                    title = "Certificado de Sello Digital (.cer)",
                    fileRef = profile.csdCerFile,
                    isBusy = uiState.isBusy,
                    accentColor = SecCyan,
                    uploadTag = "sat_upload_csd_cer",
                    onUpload = {
                        pendingUploadSlot = SatFileSlot.CSD_CER
                        openDocLauncher.launch(arrayOf("*/*"))
                    },
                    onExport = { ref ->
                        pendingExportRef = ref
                        createExportLauncher.launch(ref.fileName)
                    },
                    onDelete = { ref -> onRemoveFile(activeSub, SatFileSlot.CSD_CER, ref) }
                )

                SatEncryptedFileSlotRow(
                    title = "Llave privada de Sello Digital (.key)",
                    fileRef = profile.csdKeyFile,
                    isBusy = uiState.isBusy,
                    accentColor = SecCyan,
                    uploadTag = "sat_upload_csd_key",
                    onUpload = {
                        pendingUploadSlot = SatFileSlot.CSD_KEY
                        openDocLauncher.launch(arrayOf("*/*"))
                    },
                    onExport = { ref ->
                        pendingExportRef = ref
                        createExportLauncher.launch(ref.fileName)
                    },
                    onDelete = { ref -> onRemoveFile(activeSub, SatFileSlot.CSD_KEY, ref) }
                )

                OutlinedTextField(
                    value = csdPassword,
                    onValueChange = { csdPassword = it },
                    label = { Text("Contraseña privada de Sellos Digitales (CSD)") },
                    leadingIcon = { Icon(Icons.Default.VpnKey, null, tint = SecCyan) },
                    trailingIcon = {
                        Row {
                            IconButton(onClick = { showCsdPass = !showCsdPass }) {
                                Icon(
                                    imageVector = if (showCsdPass) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Mostrar contraseña CSD",
                                    tint = SecTextMuted
                                )
                            }
                            if (csdPassword.isNotBlank()) {
                                IconButton(
                                    onClick = {
                                        copyVaultSecret(context, "Contraseña CSD", csdPassword, sensitive = true)
                                        clipboardCountdown = 30
                                    }
                                ) {
                                    Icon(Icons.Default.ContentCopy, "Copiar contraseña CSD", tint = SecCyan)
                                }
                            }
                        }
                    },
                    visualTransformation = if (showCsdPass) VisualTransformation.None else PasswordVisualTransformation(),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sat_csd_password_input")
                )
            }
        }

        // Card 3: Datos Fiscales y Otros Archivos SAT (RFC, CIEC, Constancia CSF)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = SecCardSurface),
            border = BorderStroke(1.dp, SecCardBorder)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Datos Fiscales y Constancias",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = SecTextPrimary
                )

                OutlinedTextField(
                    value = rfc,
                    onValueChange = { rfc = it.uppercase() },
                    label = { Text("RFC de ${activeSub.displayName}") },
                    trailingIcon = {
                        if (rfc.isNotBlank()) {
                            IconButton(onClick = { copyVaultSecret(context, "RFC", rfc, sensitive = false) }) {
                                Icon(Icons.Default.ContentCopy, "Copiar RFC", tint = SecTextMuted)
                            }
                        }
                    },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sat_rfc_input")
                )

                OutlinedTextField(
                    value = portalPassword,
                    onValueChange = { portalPassword = it },
                    label = { Text("Contraseña Portal SAT (CIEC)") },
                    trailingIcon = {
                        Row {
                            IconButton(onClick = { showPortalPass = !showPortalPass }) {
                                Icon(
                                    imageVector = if (showPortalPass) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Mostrar contraseña portal SAT",
                                    tint = SecTextMuted
                                )
                            }
                            if (portalPassword.isNotBlank()) {
                                IconButton(
                                    onClick = {
                                        copyVaultSecret(context, "Contraseña CIEC", portalPassword, sensitive = true)
                                        clipboardCountdown = 30
                                    }
                                ) {
                                    Icon(Icons.Default.ContentCopy, "Copiar contraseña CIEC", tint = SecCyan)
                                }
                            }
                        }
                    },
                    visualTransformation = if (showPortalPass) VisualTransformation.None else PasswordVisualTransformation(),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sat_portal_password_input")
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notas fiscales (vigencias, régimen, etc.)") },
                    minLines = 2,
                    maxLines = 3,
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (profile.extraFiles.isNotEmpty()) {
                    HorizontalDivider(color = SecCardBorder)
                    Text(
                        text = "Documentos SAT adjuntos (${profile.extraFiles.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = SecTextMuted
                    )
                    profile.extraFiles.forEach { extraRef ->
                        SatEncryptedFileSlotRow(
                            title = extraRef.fileName,
                            fileRef = extraRef,
                            isBusy = uiState.isBusy,
                            accentColor = SecAmber,
                            uploadTag = "sat_extra_${extraRef.fileId}",
                            onUpload = {},
                            showReplaceButton = false,
                            onExport = { ref ->
                                pendingExportRef = ref
                                createExportLauncher.launch(ref.fileName)
                            },
                            onDelete = { ref -> onRemoveFile(activeSub, SatFileSlot.EXTRA_DOC, ref) }
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        pendingUploadSlot = SatFileSlot.EXTRA_DOC
                        openDocLauncher.launch(arrayOf("*/*"))
                    },
                    enabled = !uiState.isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("sat_upload_extra_doc_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, SecCardBorder)
                ) {
                    Icon(Icons.Default.UploadFile, null, tint = SecCyan, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Adjuntar Constancia / PDF SAT", color = SecTextPrimary)
                }
            }
        }

        // Save Encrypted Changes Button
        Button(
            onClick = {
                onSaveMetadata(activeSub, rfc, portalPassword, fielPassword, csdPassword, notes)
            },
            enabled = !uiState.isBusy && hasUnsavedChanges,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("sat_save_profile_button"),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = SecEmerald,
                contentColor = Color(0xFF042216),
                disabledContainerColor = SecCardBorder.copy(alpha = 0.5f),
                disabledContentColor = SecTextMuted
            )
        ) {
            if (uiState.isBusy) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color(0xFF042216))
            } else {
                Icon(Icons.Default.Save, null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (hasUnsavedChanges) {
                        "Guardar contraseñas de ${activeSub.displayName} cifradas"
                    } else {
                        "Perfil de ${activeSub.displayName} guardado y cifrado"
                    },
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun SatEncryptedFileSlotRow(
    title: String,
    fileRef: VaultFileRef?,
    isBusy: Boolean,
    accentColor: Color,
    uploadTag: String,
    onUpload: () -> Unit,
    onExport: (VaultFileRef) -> Unit,
    onDelete: (VaultFileRef) -> Unit,
    showReplaceButton: Boolean = true
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = SecBgDark,
        border = BorderStroke(
            1.dp,
            if (fileRef != null) accentColor.copy(alpha = 0.45f) else SecCardBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (fileRef != null) Icons.Default.CheckCircle else Icons.Default.UploadFile,
                contentDescription = null,
                tint = if (fileRef != null) accentColor else SecTextMuted,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = SecTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (fileRef != null) {
                        "${fileRef.fileName} • ${formatFileSizeLabel(fileRef.sizeBytes)}"
                    } else {
                        "Sin archivo cargado"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (fileRef != null) accentColor else SecTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (fileRef != null) {
                IconButton(
                    onClick = { onExport(fileRef) },
                    enabled = !isBusy
                ) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = "Guardar copia descifrada",
                        tint = SecCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }
                if (showReplaceButton) {
                    IconButton(
                        onClick = onUpload,
                        enabled = !isBusy,
                        modifier = Modifier.testTag(uploadTag)
                    ) {
                        Icon(
                            imageVector = Icons.Default.UploadFile,
                            contentDescription = "Reemplazar archivo",
                            tint = accentColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                IconButton(
                    onClick = { onDelete(fileRef) },
                    enabled = !isBusy
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Eliminar archivo",
                        tint = SecDanger,
                        modifier = Modifier.size(19.dp)
                    )
                }
            } else if (showReplaceButton) {
                OutlinedButton(
                    onClick = onUpload,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.6f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag(uploadTag)
                ) {
                    Text(
                        text = "Subir",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                }
            }
        }
    }
}

/**
 * Encrypted Document Vault Section shared cleanly by:
 * - Documentos de Identidad (VaultItemBucket.IDENTITY)
 * - Propiedades y Contratos (VaultItemBucket.PROPERTY)
 */
@Composable
fun VaultDocumentsSectionView(
    bucket: VaultItemBucket,
    documents: List<DecryptedVaultDocument>,
    searchQuery: String,
    isBusy: Boolean,
    onAddDocumentClick: () -> Unit,
    onDocumentClick: (DecryptedVaultDocument) -> Unit
) {
    val accent = if (bucket == VaultItemBucket.IDENTITY) SecAmber else SecViolet
    val emptyTitle = if (bucket == VaultItemBucket.IDENTITY) {
        "Sin documentos de identidad"
    } else {
        "Sin documentos de propiedades"
    }
    val emptySubtitle = if (bucket == VaultItemBucket.IDENTITY) {
        "Guarda INE, pasaporte, CURP, actas o licencias con cifrado AES-256-GCM."
    } else {
        "Resguarda escrituras, contratos, facturas de vehículos y pólizas de forma privada."
    }

    val filtered = remember(documents, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) documents
        else documents.filter { doc ->
            doc.title.lowercase().contains(q) ||
                doc.category.lowercase().contains(q) ||
                doc.holderOrSubject.lowercase().contains(q)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (documents.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (bucket == VaultItemBucket.IDENTITY) Icons.Default.Badge else Icons.Default.Description,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = emptyTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = SecTextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = emptySubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = SecTextMuted,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Button(
                        onClick = onAddDocumentClick,
                        enabled = !isBusy,
                        modifier = Modifier
                            .heightIn(min = 50.dp)
                            .testTag("vault_empty_add_doc_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = Color(0xFF0A0F1D)
                        )
                    ) {
                        Icon(Icons.Default.Add, null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Agregar documento", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        } else if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Sin resultados para \"$searchQuery\"",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SecTextMuted
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
                    .testTag("vault_documents_list"),
                contentPadding = PaddingValues(top = 10.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(items = filtered, key = { it.id }) { doc ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onDocumentClick(doc) }
                            .testTag("vault_doc_card_${doc.id}"),
                        shape = RoundedCornerShape(18.dp),
                        color = SecCardSurface,
                        border = BorderStroke(1.dp, SecCardBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(accent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (bucket == VaultItemBucket.IDENTITY) Icons.Default.Badge else Icons.Default.Description,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = doc.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = SecTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (doc.attachedFile != null) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = SecEmerald.copy(alpha = 0.16f)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    Icons.Default.AttachFile,
                                                    contentDescription = "Archivo adjunto",
                                                    tint = SecEmerald,
                                                    modifier = Modifier.size(11.dp)
                                                )
                                                Text(
                                                    text = "Cifrado",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = SecEmerald,
                                                    fontSize = 10.sp
                                                )
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                val subtitleText = buildList {
                                    if (doc.category.isNotBlank()) add(doc.category)
                                    if (doc.holderOrSubject.isNotBlank()) add(doc.holderOrSubject)
                                }.joinToString(" • ").ifBlank { "Toca para ver detalles cifrados" }
                                Text(
                                    text = subtitleText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SecTextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Abrir documento",
                                tint = SecTextMuted
                            )
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = onAddDocumentClick,
            containerColor = accent,
            contentColor = Color(0xFF0A0F1D),
            shape = RoundedCornerShape(18.dp),
            icon = { Icon(Icons.Default.Add, contentDescription = null) },
            text = { Text("Nuevo documento", fontWeight = FontWeight.ExtraBold) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 20.dp)
                .testTag("vault_add_document_fab")
        )
    }
}

/**
 * Detail modal for an Identity or Property/Contract document.
 * Decrypts attached image previews in RAM inside FLAG_SECURE and supports exporting any encrypted file via SAF.
 */
@Composable
fun VaultDocumentDetailDialog(
    document: DecryptedVaultDocument,
    onDismiss: () -> Unit,
    onEdit: (DecryptedVaultDocument) -> Unit,
    onDelete: (DecryptedVaultDocument) -> Unit,
    onDecryptFileForPreview: (VaultFileRef, (ByteArray) -> Unit, (String) -> Unit) -> Unit,
    onExportFile: (VaultFileRef, Uri) -> Unit
) {
    val context = LocalContext.current
    val accent = if (document.bucket == VaultItemBucket.IDENTITY) SecAmber else SecViolet
    var showNumber by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var previewBitmap by remember(document.id) { mutableStateOf<ImageBitmap?>(null) }
    var isLoadingPreview by remember(document.id) { mutableStateOf(false) }
    var previewError by remember(document.id) { mutableStateOf<String?>(null) }

    val attached = document.attachedFile
    val isImageAttachment = attached?.mimeType?.startsWith("image/", ignoreCase = true) == true

    LaunchedEffect(attached?.fileId) {
        if (attached != null && isImageAttachment) {
            isLoadingPreview = true
            previewError = null
            onDecryptFileForPreview(
                attached,
                { bytes ->
                    val bmp = try {
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                    } catch (_: Exception) {
                        null
                    } finally {
                        Arrays.fill(bytes, 0)
                    }
                    previewBitmap = bmp
                    isLoadingPreview = false
                    if (bmp == null) previewError = "No se pudo previsualizar la imagen."
                },
                { err ->
                    isLoadingPreview = false
                    previewError = err
                }
            )
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(attached?.mimeType ?: "*/*")
    ) { destUri ->
        if (destUri != null && attached != null) {
            onExportFile(attached, destUri)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 22.dp)
                .testTag("vault_document_detail_dialog"),
            shape = RoundedCornerShape(26.dp),
            color = SecBgDark,
            border = BorderStroke(1.dp, SecCardBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (document.bucket == VaultItemBucket.IDENTITY) Icons.Default.Badge else Icons.Default.Description,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = document.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = SecTextPrimary
                        )
                        if (document.category.isNotBlank()) {
                            Text(
                                text = document.category,
                                style = MaterialTheme.typography.labelMedium,
                                color = accent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = SecTextMuted)
                    }
                }

                if (document.holderOrSubject.isNotBlank()) {
                    DocumentMetaRow(
                        label = if (document.bucket == VaultItemBucket.IDENTITY) "Titular" else "Propiedad / Contraparte",
                        value = document.holderOrSubject,
                        onCopy = { copyVaultSecret(context, "Referencia", document.holderOrSubject, sensitive = false) }
                    )
                }

                if (document.documentNumber.isNotBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = SecCardSurface,
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Número / Folio / Clave", style = MaterialTheme.typography.labelSmall, color = SecTextMuted)
                                Text(
                                    text = if (showNumber) document.documentNumber else "•".repeat(document.documentNumber.length.coerceIn(8, 18)),
                                    style = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                                    fontWeight = FontWeight.Bold,
                                    color = SecTextPrimary
                                )
                            }
                            IconButton(onClick = { showNumber = !showNumber }) {
                                Icon(
                                    imageVector = if (showNumber) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Ver folio",
                                    tint = SecCyan
                                )
                            }
                            IconButton(onClick = { copyVaultSecret(context, "Folio", document.documentNumber, sensitive = true) }) {
                                Icon(Icons.Default.ContentCopy, "Copiar folio", tint = SecEmerald)
                            }
                        }
                    }
                }

                if (document.expirationDate.isNotBlank()) {
                    DocumentMetaRow(
                        label = if (document.bucket == VaultItemBucket.IDENTITY) "Vigencia / Vencimiento" else "Fecha clave / Vigencia",
                        value = document.expirationDate,
                        onCopy = { copyVaultSecret(context, "Fecha", document.expirationDate, sensitive = false) }
                    )
                }

                if (document.notes.isNotBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = SecCardSurface,
                        border = BorderStroke(1.dp, SecCardBorder)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Notas cifradas", style = MaterialTheme.typography.labelSmall, color = SecTextMuted)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(document.notes, style = MaterialTheme.typography.bodyMedium, color = SecTextPrimary)
                        }
                    }
                }

                // Encrypted File Attachment Preview & Export
                if (attached != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = SecCardSurface,
                        border = BorderStroke(1.dp, SecEmerald.copy(alpha = 0.4f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.AttachFile, null, tint = SecEmerald, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = attached.fileName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = SecTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${formatFileSizeLabel(attached.sizeBytes)} • Cifrado AES-256-GCM",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SecEmerald
                                    )
                                }
                            }

                            if (isImageAttachment) {
                                when {
                                    isLoadingPreview -> {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(140.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CircularProgressIndicator(color = SecEmerald)
                                        }
                                    }
                                    previewBitmap != null -> {
                                        Image(
                                            bitmap = previewBitmap!!,
                                            contentDescription = "Vista previa cifrada",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(max = 260.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(Color.Black.copy(alpha = 0.3f))
                                        )
                                    }
                                    previewError != null -> {
                                        Text(
                                            text = previewError.orEmpty(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SecDanger
                                        )
                                    }
                                }
                            }

                            OutlinedButton(
                                onClick = { exportLauncher.launch(attached.fileName) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("vault_doc_export_file_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, SecCyan.copy(alpha = 0.6f))
                            ) {
                                Icon(Icons.Default.Download, null, tint = SecCyan, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Guardar copia descifrada", color = SecCyan, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Delete confirmation or Edit/Delete buttons
                if (confirmDelete) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF3A141C),
                        border = BorderStroke(1.dp, SecDanger.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "¿Eliminar \"${document.title}\" permanentemente?",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFECACA)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = { confirmDelete = false },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Text("Cancelar", color = SecTextPrimary)
                                }
                                Button(
                                    onClick = { onDelete(document) },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SecDanger,
                                        contentColor = Color(0xFF2B080E)
                                    )
                                ) {
                                    Text("Eliminar", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { confirmDelete = true },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, SecDanger.copy(alpha = 0.5f))
                        ) {
                            Icon(Icons.Default.Delete, null, tint = SecDanger, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Eliminar", color = SecDanger)
                        }
                        Button(
                            onClick = { onEdit(document) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = Color(0xFF0A0F1D)
                            )
                        ) {
                            Icon(Icons.Default.Edit, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Editar", fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DocumentMetaRow(
    label: String,
    value: String,
    onCopy: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = SecCardSurface,
        border = BorderStroke(1.dp, SecCardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = SecTextMuted)
                Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = SecTextPrimary)
            }
            IconButton(onClick = onCopy) {
                Icon(Icons.Default.ContentCopy, "Copiar $label", tint = SecTextMuted, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/**
 * Create / Edit Modal for Identity Documents and Property/Contract Documents.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VaultDocumentEditorDialog(
    bucket: VaultItemBucket,
    initialDocument: DecryptedVaultDocument?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (document: DecryptedVaultDocument, pendingFileUri: Uri?, removeExistingFile: Boolean) -> Unit
) {
    val accent = if (bucket == VaultItemBucket.IDENTITY) SecAmber else SecViolet
    val presetCategories = remember(bucket) {
        if (bucket == VaultItemBucket.IDENTITY) {
            listOf("INE / IFE", "Pasaporte", "CURP", "Acta Nacimiento", "Licencia", "Cédula", "Otro")
        } else {
            listOf("Escritura", "Contrato", "Factura Vehículo", "Póliza Seguro", "Poder Notarial", "Predial", "Otro")
        }
    }

    var title by remember(initialDocument) { mutableStateOf(initialDocument?.title.orEmpty()) }
    var category by remember(initialDocument) { mutableStateOf(initialDocument?.category ?: presetCategories.first()) }
    var holderOrSubject by remember(initialDocument) { mutableStateOf(initialDocument?.holderOrSubject.orEmpty()) }
    var documentNumber by remember(initialDocument) { mutableStateOf(initialDocument?.documentNumber.orEmpty()) }
    var expirationDate by remember(initialDocument) { mutableStateOf(initialDocument?.expirationDate.orEmpty()) }
    var notes by remember(initialDocument) { mutableStateOf(initialDocument?.notes.orEmpty()) }
    var pendingFileUri by remember { mutableStateOf<Uri?>(null) }
    var removeExistingFile by remember { mutableStateOf(false) }

    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingFileUri = uri
            removeExistingFile = false
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = SecTextPrimary,
        unfocusedTextColor = SecTextPrimary,
        focusedBorderColor = accent,
        unfocusedBorderColor = SecCardBorder,
        focusedLabelColor = accent,
        unfocusedLabelColor = SecTextMuted,
        cursorColor = accent,
        focusedContainerColor = SecCardSurface,
        unfocusedContainerColor = SecCardSurface
    )

    Dialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .testTag("vault_document_editor_dialog"),
            shape = RoundedCornerShape(26.dp),
            color = SecBgDark,
            border = BorderStroke(1.dp, SecCardBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (initialDocument != null) {
                            "Editar Documento"
                        } else if (bucket == VaultItemBucket.IDENTITY) {
                            "Nuevo Documento de Identidad"
                        } else {
                            "Nueva Propiedad o Contrato"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = SecTextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { if (!isBusy) onDismiss() }) {
                        Icon(Icons.Default.Close, "Cerrar", tint = SecTextMuted)
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    presetCategories.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat, fontWeight = FontWeight.SemiBold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accent.copy(alpha = 0.22f),
                                selectedLabelColor = accent,
                                containerColor = SecCardSurface,
                                labelColor = SecTextMuted
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título del documento *") },
                    placeholder = {
                        Text(
                            if (bucket == VaultItemBucket.IDENTITY) "Ej. INE Marlen, Pasaporte Josué"
                            else "Ej. Escritura Casa, Contrato Local",
                            color = SecTextMuted
                        )
                    },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_doc_title_input")
                )

                OutlinedTextField(
                    value = holderOrSubject,
                    onValueChange = { holderOrSubject = it },
                    label = {
                        Text(if (bucket == VaultItemBucket.IDENTITY) "Titular" else "Propiedad / Contraparte")
                    },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = documentNumber,
                    onValueChange = { documentNumber = it },
                    label = { Text("Número / Folio / Clave (cifrado)") },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = expirationDate,
                    onValueChange = { expirationDate = it },
                    label = { Text("Vigencia o fecha importante (opcional)") },
                    placeholder = { Text("Ej. 2032 / 15-Dic-2028", color = SecTextMuted) },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // File attachment picker (PDF / Image / Doc)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = SecCardSurface,
                    border = BorderStroke(1.dp, SecCardBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val currentLabel = when {
                            pendingFileUri != null -> "Nuevo archivo listo para cifrar y subir"
                            !removeExistingFile && initialDocument?.attachedFile != null ->
                                "Adjunto actual: ${initialDocument.attachedFile.fileName}"
                            else -> "Ningún archivo PDF o imagen adjunto"
                        }
                        Text(
                            text = currentLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (pendingFileUri != null || (!removeExistingFile && initialDocument?.attachedFile != null)) {
                                SecEmerald
                            } else {
                                SecTextMuted
                            }
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    openDocLauncher.launch(arrayOf("application/pdf", "image/*", "*/*"))
                                },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("vault_doc_pick_file_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.6f))
                            ) {
                                Icon(Icons.Default.UploadFile, null, tint = accent, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Adjuntar PDF / Imagen", color = accent, fontWeight = FontWeight.Bold)
                            }
                            if (pendingFileUri != null || (!removeExistingFile && initialDocument?.attachedFile != null)) {
                                IconButton(
                                    onClick = {
                                        pendingFileUri = null
                                        removeExistingFile = true
                                    }
                                ) {
                                    Icon(Icons.Default.Delete, "Quitar archivo adjunto", tint = SecDanger)
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notas privadas (opcional)") },
                    minLines = 2,
                    maxLines = 4,
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { if (!isBusy) onDismiss() },
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f).heightIn(min = 50.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Cancelar", color = SecTextPrimary)
                    }
                    Button(
                        onClick = {
                            if (title.trim().isNotBlank()) {
                                onSave(
                                    DecryptedVaultDocument(
                                        id = initialDocument?.id.orEmpty(),
                                        bucket = bucket,
                                        title = title.trim(),
                                        category = category.trim(),
                                        holderOrSubject = holderOrSubject.trim(),
                                        documentNumber = documentNumber.trim(),
                                        expirationDate = expirationDate.trim(),
                                        notes = notes.trim(),
                                        attachedFile = initialDocument?.attachedFile,
                                        createdAtMillis = initialDocument?.createdAtMillis ?: System.currentTimeMillis(),
                                        updatedAtMillis = System.currentTimeMillis()
                                    ),
                                    pendingFileUri,
                                    removeExistingFile
                                )
                            }
                        },
                        enabled = !isBusy && title.trim().isNotBlank(),
                        modifier = Modifier
                            .weight(1.3f)
                            .heightIn(min = 50.dp)
                            .testTag("vault_doc_save_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = Color(0xFF0A0F1D)
                        )
                    ) {
                        Icon(Icons.Default.Lock, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Guardar Cifrado", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}
