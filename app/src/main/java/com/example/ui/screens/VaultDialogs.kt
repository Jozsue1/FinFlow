package com.example.ui.screens

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PersistableBundle
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhonelinkLock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.DecryptedVaultAccount
import com.example.data.model.PasswordStrengthLevel
import com.example.data.model.TwoFactorProvider
import com.example.security.SecurePasswordGenerator
import com.example.security.VaultCryptoEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val VaultDialogBg = Color(0xFF0E1729)
private val VaultDialogCard = Color(0xFF152238)
private val VaultDialogBorder = Color(0xFF263B5E)
private val VaultAccentEmerald = Color(0xFF10E58A)
private val VaultAccentCyan = Color(0xFF22D3EE)
private val VaultAccentAmber = Color(0xFFF59E0B)
private val VaultAccentRed = Color(0xFFF87171)
private val VaultTextPrimary = Color(0xFFF8FAFC)
private val VaultTextMuted = Color(0xFF94A3B8)

private fun copyToClipboardSecure(
    context: Context,
    label: String,
    value: String,
    isSensitive: Boolean
) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    val clip = ClipData.newPlainText(label, value)
    if (isSensitive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        clip.description.extras = PersistableBundle().apply {
            putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
        }
    }
    clipboard.setPrimaryClip(clip)
    val msg = if (isSensitive) {
        "Contraseña copiada (se borrará del portapapeles en 30 s)"
    } else {
        "$label copiado"
    }
    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
}

private fun clearClipboardSafely(context: Context) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            clipboard.clearPrimaryClip()
        } else {
            clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
        }
    } catch (_: Exception) {
        // Best-effort clipboard wipe
    }
}

private fun strengthColor(level: PasswordStrengthLevel): Color = when (level) {
    PasswordStrengthLevel.FORTRESS -> VaultAccentEmerald
    PasswordStrengthLevel.STRONG -> VaultAccentCyan
    PasswordStrengthLevel.FAIR -> VaultAccentAmber
    PasswordStrengthLevel.WEAK -> VaultAccentRed
}

/**
 * Full account detail window displayed ONLY after the user taps an account in the vault list.
 * Shows URL, Username, Email, masked Password (with reveal + sensitive auto-clearing copy),
 * and 2FA details (Google Authenticator / Authy + associated email).
 */
@Composable
fun VaultAccountDetailDialog(
    account: DecryptedVaultAccount,
    onDismiss: () -> Unit,
    onEdit: (DecryptedVaultAccount) -> Unit,
    onDelete: (DecryptedVaultAccount) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showPassword by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var clipboardClearSeconds by remember { mutableIntStateOf(0) }

    val strength = remember(account.password) {
        SecurePasswordGenerator.analyzeStrength(account.password)
    }
    val safeUrl = remember(account.url) { VaultCryptoEngine.sanitizeWebUrl(account.url) }

    LaunchedEffect(clipboardClearSeconds) {
        if (clipboardClearSeconds > 0) {
            delay(1000L)
            clipboardClearSeconds -= 1
            if (clipboardClearSeconds == 0) {
                clearClipboardSafely(context)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .testTag("vault_account_detail_dialog"),
            shape = RoundedCornerShape(26.dp),
            color = VaultDialogBg,
            border = BorderStroke(1.dp, VaultDialogBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(VaultAccentEmerald.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = account.name.trim().take(2).uppercase().ifEmpty { "CT" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = VaultAccentEmerald
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = account.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = VaultTextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = VaultAccentEmerald,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Cifrado AES-256-GCM",
                                style = MaterialTheme.typography.labelSmall,
                                color = VaultAccentEmerald
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("vault_detail_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar detalle",
                            tint = VaultTextMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = VaultDialogBorder.copy(alpha = 0.7f))
                Spacer(modifier = Modifier.height(14.dp))

                // URL Field
                if (account.url.isNotBlank()) {
                    VaultDetailInfoRow(
                        icon = Icons.Default.Language,
                        label = "URL / Sitio Web",
                        value = account.url,
                        onCopy = {
                            copyToClipboardSecure(context, "URL", account.url, isSensitive = false)
                        },
                        trailingExtra = {
                            if (safeUrl != null) {
                                IconButton(
                                    onClick = {
                                        try {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)))
                                        } catch (_: Exception) {
                                            Toast.makeText(context, "No se pudo abrir el enlace", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier.testTag("vault_detail_open_url_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = "Abrir URL segura",
                                        tint = VaultAccentCyan,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }

                // Username
                if (account.username.isNotBlank()) {
                    VaultDetailInfoRow(
                        icon = Icons.Default.Person,
                        label = "Usuario",
                        value = account.username,
                        onCopy = {
                            copyToClipboardSecure(context, "Usuario", account.username, isSensitive = false)
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }

                // Email
                if (account.email.isNotBlank()) {
                    VaultDetailInfoRow(
                        icon = Icons.Default.AlternateEmail,
                        label = "Correo electrónico",
                        value = account.email,
                        onCopy = {
                            copyToClipboardSecure(context, "Correo", account.email, isSensitive = false)
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }

                // Password Card (Masked by default)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = VaultDialogCard,
                    border = BorderStroke(1.dp, VaultAccentEmerald.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Key,
                                contentDescription = null,
                                tint = VaultAccentEmerald,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Contraseña",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = VaultTextMuted,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = strengthColor(strength.level).copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "${strength.level.label} • ${strength.entropyBits.toInt()}b",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = strengthColor(strength.level),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (showPassword) account.password else "•".repeat(account.password.length.coerceIn(12, 24)),
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = if (showPassword) 0.5.sp else 2.sp
                                ),
                                color = VaultTextPrimary,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("vault_detail_password_value")
                            )
                            IconButton(
                                onClick = { showPassword = !showPassword },
                                modifier = Modifier.testTag("vault_detail_toggle_password_button")
                            ) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showPassword) "Ocultar contraseña" else "Ver contraseña",
                                    tint = VaultAccentCyan
                                )
                            }
                            IconButton(
                                onClick = {
                                    copyToClipboardSecure(context, "Contraseña", account.password, isSensitive = true)
                                    clipboardClearSeconds = 30
                                },
                                modifier = Modifier.testTag("vault_detail_copy_password_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "Copiar contraseña",
                                    tint = VaultAccentEmerald
                                )
                            }
                        }

                        AnimatedVisibility(visible = clipboardClearSeconds > 0) {
                            Text(
                                text = "Portapapeles protegido: se limpiará automáticamente en ${clipboardClearSeconds}s",
                                style = MaterialTheme.typography.labelSmall,
                                color = VaultAccentAmber,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // 2FA Details Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = VaultDialogCard,
                    border = BorderStroke(
                        1.dp,
                        if (account.hasTwoFactor) VaultAccentCyan.copy(alpha = 0.4f) else VaultDialogBorder
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhonelinkLock,
                                contentDescription = null,
                                tint = if (account.hasTwoFactor) VaultAccentCyan else VaultTextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Verificación en dos pasos (2FA)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = VaultTextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (account.hasTwoFactor) {
                                    VaultAccentEmerald.copy(alpha = 0.18f)
                                } else {
                                    VaultTextMuted.copy(alpha = 0.16f)
                                }
                            ) {
                                Text(
                                    text = if (account.hasTwoFactor) "ACTIVA" else "NO ACTIVA",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (account.hasTwoFactor) VaultAccentEmerald else VaultTextMuted,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        if (account.hasTwoFactor) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Aplicación de verificación",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VaultTextMuted
                                    )
                                    Text(
                                        text = account.twoFactorProvider.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = VaultAccentCyan
                                    )
                                }
                            }
                            if (account.twoFactorEmail.isNotBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Correo asociado a ${account.twoFactorProvider.displayName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VaultTextMuted
                                        )
                                        Text(
                                            text = account.twoFactorEmail,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = VaultTextPrimary
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            copyToClipboardSecure(
                                                context,
                                                "Correo 2FA",
                                                account.twoFactorEmail,
                                                isSensitive = false
                                            )
                                        },
                                        modifier = Modifier.testTag("vault_detail_copy_2fa_email_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ContentCopy,
                                            contentDescription = "Copiar correo 2FA",
                                            tint = VaultAccentCyan,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (account.notes.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = VaultDialogCard,
                        border = BorderStroke(1.dp, VaultDialogBorder)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Notas cifradas",
                                style = MaterialTheme.typography.labelSmall,
                                color = VaultTextMuted
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = account.notes,
                                style = MaterialTheme.typography.bodyMedium,
                                color = VaultTextPrimary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Delete confirmation or Action Buttons
                if (confirmDelete) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF3A141C),
                        border = BorderStroke(1.dp, VaultAccentRed.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "¿Eliminar permanentemente \"${account.name}\"?",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFECACA)
                            )
                            Text(
                                text = "Esta acción borrará la credencial cifrada de tu bóveda y no se puede deshacer.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFFCA5A5)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { confirmDelete = false },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("vault_detail_cancel_delete_button"),
                                    border = BorderStroke(1.dp, VaultDialogBorder)
                                ) {
                                    Text("Cancelar", color = VaultTextPrimary)
                                }
                                Button(
                                    onClick = {
                                        scope.launch {
                                            clearClipboardSafely(context)
                                            onDelete(account)
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("vault_detail_confirm_delete_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = VaultAccentRed,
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
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("vault_detail_delete_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, VaultAccentRed.copy(alpha = 0.5f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = VaultAccentRed)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Eliminar", fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = { onEdit(account) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("vault_detail_edit_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VaultAccentEmerald,
                                contentColor = Color(0xFF042216)
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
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
private fun VaultDetailInfoRow(
    icon: ImageVector,
    label: String,
    value: String,
    onCopy: () -> Unit,
    trailingExtra: (@Composable () -> Unit)? = null
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = VaultDialogCard,
        border = BorderStroke(1.dp, VaultDialogBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = VaultAccentCyan,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = VaultTextMuted
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = VaultTextPrimary
                )
            }
            if (trailingExtra != null) {
                trailingExtra()
            }
            IconButton(onClick = onCopy) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = "Copiar $label",
                    tint = VaultTextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * Create / Edit Account modal with:
 * - Name, URL, Username, Email, Password
 * - Built-in cryptographic SecureRandom Password Generator that AUTOMATICALLY assigns
 *   the generated password into the account's password field by default when invoked
 * - 2FA Switch asking which app (Google Authenticator or Authy) + the email associated with that 2FA app
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VaultAccountEditorDialog(
    initialAccount: DecryptedVaultAccount?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (DecryptedVaultAccount) -> Unit
) {
    val isEditing = initialAccount != null && initialAccount.id.isNotBlank()

    var name by remember(initialAccount) { mutableStateOf(initialAccount?.name.orEmpty()) }
    var url by remember(initialAccount) { mutableStateOf(initialAccount?.url.orEmpty()) }
    var username by remember(initialAccount) { mutableStateOf(initialAccount?.username.orEmpty()) }
    var email by remember(initialAccount) { mutableStateOf(initialAccount?.email.orEmpty()) }
    var password by remember(initialAccount) { mutableStateOf(initialAccount?.password.orEmpty()) }
    var showPassword by remember { mutableStateOf(false) }
    var generatedAssignedFlag by remember { mutableStateOf(false) }

    var hasTwoFactor by remember(initialAccount) { mutableStateOf(initialAccount?.hasTwoFactor ?: false) }
    var twoFactorProvider by remember(initialAccount) {
        mutableStateOf(
            if (initialAccount?.hasTwoFactor == true && initialAccount.twoFactorProvider != TwoFactorProvider.NONE) {
                initialAccount.twoFactorProvider
            } else {
                TwoFactorProvider.GOOGLE_AUTHENTICATOR
            }
        )
    }
    var twoFactorEmail by remember(initialAccount) { mutableStateOf(initialAccount?.twoFactorEmail.orEmpty()) }
    var notes by remember(initialAccount) { mutableStateOf(initialAccount?.notes.orEmpty()) }

    // Cryptographic password generator options
    var showGeneratorOptions by remember { mutableStateOf(false) }
    var genLength by remember { mutableFloatStateOf(24f) }
    var genUpper by remember { mutableStateOf(true) }
    var genLower by remember { mutableStateOf(true) }
    var genDigits by remember { mutableStateOf(true) }
    var genSymbols by remember { mutableStateOf(true) }

    var validationError by remember { mutableStateOf<String?>(null) }

    val strength = remember(password) { SecurePasswordGenerator.analyzeStrength(password) }

    fun generateAndAssignPassword() {
        val opts = SecurePasswordGenerator.Options(
            length = genLength.roundToInt().coerceIn(16, 48),
            includeUpper = genUpper,
            includeLower = genLower,
            includeDigits = genDigits,
            includeSymbols = genSymbols
        )
        password = SecurePasswordGenerator.generate(opts)
        generatedAssignedFlag = true
        showPassword = true
        validationError = null
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = VaultTextPrimary,
        unfocusedTextColor = VaultTextPrimary,
        focusedBorderColor = VaultAccentEmerald,
        unfocusedBorderColor = VaultDialogBorder,
        focusedLabelColor = VaultAccentEmerald,
        unfocusedLabelColor = VaultTextMuted,
        cursorColor = VaultAccentEmerald,
        focusedContainerColor = VaultDialogCard,
        unfocusedContainerColor = VaultDialogCard
    )

    Dialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .testTag("vault_account_editor_dialog"),
            shape = RoundedCornerShape(26.dp),
            color = VaultDialogBg,
            border = BorderStroke(1.dp, VaultDialogBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(VaultAccentEmerald.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = VaultAccentEmerald,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isEditing) "Editar Cuenta Segura" else "Nueva Cuenta Segura",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = VaultTextPrimary
                        )
                        Text(
                            text = "Todos los campos se cifran antes de guardarse",
                            style = MaterialTheme.typography.labelSmall,
                            color = VaultTextMuted
                        )
                    }
                    IconButton(
                        onClick = { if (!isBusy) onDismiss() },
                        modifier = Modifier.testTag("vault_editor_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar",
                            tint = VaultTextMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        validationError = null
                    },
                    label = { Text("Nombre de la cuenta *") },
                    placeholder = { Text("Ej. Gmail, BBVA, Amazon, SAT", color = VaultTextMuted) },
                    leadingIcon = { Icon(Icons.Default.Security, null, tint = VaultAccentEmerald) },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_editor_name_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("URL / Sitio Web") },
                    placeholder = { Text("https://ejemplo.com", color = VaultTextMuted) },
                    leadingIcon = { Icon(Icons.Default.Language, null, tint = VaultAccentCyan) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_editor_url_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Usuario") },
                    placeholder = { Text("Nombre de usuario o alias", color = VaultTextMuted) },
                    leadingIcon = { Icon(Icons.Default.Person, null, tint = VaultAccentCyan) },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_editor_username_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Correo electrónico") },
                    placeholder = { Text("correo@dominio.com", color = VaultTextMuted) },
                    leadingIcon = { Icon(Icons.Default.AlternateEmail, null, tint = VaultAccentCyan) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_editor_email_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Password Field + Integrated Unbreakable Password Generator
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        generatedAssignedFlag = false
                        validationError = null
                    },
                    label = { Text("Contraseña *") },
                    placeholder = { Text("Escribe o genera una clave blindada", color = VaultTextMuted) },
                    leadingIcon = { Icon(Icons.Default.Key, null, tint = VaultAccentEmerald) },
                    trailingIcon = {
                        IconButton(
                            onClick = { showPassword = !showPassword },
                            modifier = Modifier.testTag("vault_editor_toggle_password_visibility")
                        ) {
                            Icon(
                                imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showPassword) "Ocultar contraseña" else "Mostrar contraseña",
                                tint = VaultTextMuted
                            )
                        }
                    },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                    singleLine = false,
                    maxLines = 2,
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_editor_password_input")
                )

                // Strength meter + Auto-assigned badge
                if (password.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { strength.scoreFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = strengthColor(strength.level),
                        trackColor = VaultDialogBorder
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = strength.crackResistanceSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = strengthColor(strength.level),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (generatedAssignedFlag) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = VaultAccentEmerald.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, VaultAccentEmerald.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = VaultAccentEmerald,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Contraseña segura asignada por defecto a esta cuenta",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = VaultAccentEmerald
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Cryptographic Password Generator Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = VaultDialogCard,
                    border = BorderStroke(1.dp, VaultAccentEmerald.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { generateAndAssignPassword() },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("vault_generate_password_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VaultAccentEmerald.copy(alpha = 0.2f),
                                    contentColor = VaultAccentEmerald
                                ),
                                border = BorderStroke(1.dp, VaultAccentEmerald.copy(alpha = 0.55f))
                            ) {
                                Icon(
                                    imageVector = if (generatedAssignedFlag) Icons.Default.Refresh else Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (generatedAssignedFlag) "Regenerar clave blindada" else "Generar contraseña segura",
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            IconButton(
                                onClick = { showGeneratorOptions = !showGeneratorOptions },
                                modifier = Modifier.testTag("vault_generator_options_toggle")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = "Ajustar generador de contraseñas",
                                    tint = if (showGeneratorOptions) VaultAccentEmerald else VaultTextMuted
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = showGeneratorOptions,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column(modifier = Modifier.padding(top = 10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Longitud criptográfica",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = VaultTextMuted
                                    )
                                    Text(
                                        text = "${genLength.roundToInt()} caracteres",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = VaultAccentEmerald
                                    )
                                }
                                Slider(
                                    value = genLength,
                                    onValueChange = {
                                        genLength = it
                                        if (generatedAssignedFlag) generateAndAssignPassword()
                                    },
                                    valueRange = 16f..48f,
                                    steps = 31,
                                    colors = SliderDefaults.colors(
                                        thumbColor = VaultAccentEmerald,
                                        activeTrackColor = VaultAccentEmerald,
                                        inactiveTrackColor = VaultDialogBorder
                                    ),
                                    modifier = Modifier.testTag("vault_generator_length_slider")
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    GeneratorFilterChip("A-Z", genUpper) {
                                        genUpper = it
                                        if (generatedAssignedFlag) generateAndAssignPassword()
                                    }
                                    GeneratorFilterChip("a-z", genLower) {
                                        genLower = it
                                        if (generatedAssignedFlag) generateAndAssignPassword()
                                    }
                                    GeneratorFilterChip("0-9", genDigits) {
                                        genDigits = it
                                        if (generatedAssignedFlag) generateAndAssignPassword()
                                    }
                                    GeneratorFilterChip("!@#\$%", genSymbols) {
                                        genSymbols = it
                                        if (generatedAssignedFlag) generateAndAssignPassword()
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 2FA Configuration Card (Google Authenticator / Authy + Associated Email)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = VaultDialogCard,
                    border = BorderStroke(
                        1.dp,
                        if (hasTwoFactor) VaultAccentCyan.copy(alpha = 0.55f) else VaultDialogBorder
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhonelinkLock,
                                contentDescription = null,
                                tint = if (hasTwoFactor) VaultAccentCyan else VaultTextMuted,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Verificación en dos pasos (2FA)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = VaultTextPrimary
                                )
                                Text(
                                    text = "¿Esta cuenta usa app autenticadora?",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VaultTextMuted
                                )
                            }
                            Switch(
                                checked = hasTwoFactor,
                                onCheckedChange = { checked ->
                                    hasTwoFactor = checked
                                    if (checked && twoFactorProvider == TwoFactorProvider.NONE) {
                                        twoFactorProvider = TwoFactorProvider.GOOGLE_AUTHENTICATOR
                                    }
                                    if (checked && twoFactorEmail.isBlank() && email.isNotBlank()) {
                                        twoFactorEmail = email
                                    }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFF042216),
                                    checkedTrackColor = VaultAccentCyan,
                                    uncheckedTrackColor = VaultDialogBg
                                ),
                                modifier = Modifier.testTag("vault_editor_2fa_switch")
                            )
                        }

                        AnimatedVisibility(
                            visible = hasTwoFactor,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column(modifier = Modifier.padding(top = 12.dp)) {
                                Text(
                                    text = "¿Con qué aplicación tienes el servicio 2FA?",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = VaultAccentCyan
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    TwoFactorAppOptionCard(
                                        title = "Google Authenticator",
                                        subtitle = "Cuenta Google",
                                        selected = twoFactorProvider == TwoFactorProvider.GOOGLE_AUTHENTICATOR,
                                        onClick = { twoFactorProvider = TwoFactorProvider.GOOGLE_AUTHENTICATOR },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("vault_2fa_google_option")
                                    )
                                    TwoFactorAppOptionCard(
                                        title = "Authy",
                                        subtitle = "Cuenta Authy",
                                        selected = twoFactorProvider == TwoFactorProvider.AUTHY,
                                        onClick = { twoFactorProvider = TwoFactorProvider.AUTHY },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("vault_2fa_authy_option")
                                    )
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                OutlinedTextField(
                                    value = twoFactorEmail,
                                    onValueChange = {
                                        twoFactorEmail = it
                                        validationError = null
                                    },
                                    label = {
                                        Text("Correo asociado a ${twoFactorProvider.displayName} *")
                                    },
                                    placeholder = {
                                        Text("correo.autenticador@gmail.com", color = VaultTextMuted)
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.AlternateEmail, null, tint = VaultAccentCyan)
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    colors = fieldColors,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("vault_editor_2fa_email_input")
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notas adicionales (opcional)") },
                    placeholder = { Text("Códigos de respaldo, preguntas de seguridad...", color = VaultTextMuted) },
                    minLines = 2,
                    maxLines = 4,
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_editor_notes_input")
                )

                if (validationError != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF3A141C),
                        border = BorderStroke(1.dp, VaultAccentRed.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Warning, null, tint = VaultAccentRed, modifier = Modifier.size(18.dp))
                            Text(
                                text = validationError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFFECACA)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { if (!isBusy) onDismiss() },
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("vault_editor_cancel_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, VaultDialogBorder)
                    ) {
                        Text("Cancelar", color = VaultTextPrimary)
                    }
                    Button(
                        onClick = {
                            when {
                                name.trim().isBlank() -> {
                                    validationError = "Ingresa el nombre de la cuenta."
                                }
                                password.isBlank() -> {
                                    validationError = "Ingresa o genera una contraseña segura."
                                }
                                hasTwoFactor && twoFactorEmail.trim().isBlank() -> {
                                    validationError = "Ingresa el correo asociado a ${twoFactorProvider.displayName}."
                                }
                                else -> {
                                    onSave(
                                        DecryptedVaultAccount(
                                            id = initialAccount?.id.orEmpty(),
                                            name = name.trim(),
                                            url = url.trim(),
                                            username = username.trim(),
                                            email = email.trim(),
                                            password = password,
                                            hasTwoFactor = hasTwoFactor,
                                            twoFactorProvider = if (hasTwoFactor) twoFactorProvider else TwoFactorProvider.NONE,
                                            twoFactorEmail = if (hasTwoFactor) twoFactorEmail.trim() else "",
                                            notes = notes.trim(),
                                            createdAtMillis = initialAccount?.createdAtMillis ?: System.currentTimeMillis(),
                                            updatedAtMillis = System.currentTimeMillis()
                                        )
                                    )
                                }
                            }
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1.3f)
                            .heightIn(min = 50.dp)
                            .testTag("vault_editor_save_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VaultAccentEmerald,
                            contentColor = Color(0xFF042216)
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isEditing) "Guardar Cifrado" else "Guardar Cuenta",
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GeneratorFilterChip(
    label: String,
    selected: Boolean,
    onToggle: (Boolean) -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = { onToggle(!selected) },
        label = {
            Text(
                text = label,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = VaultAccentEmerald.copy(alpha = 0.22f),
            selectedLabelColor = VaultAccentEmerald,
            containerColor = VaultDialogBg,
            labelColor = VaultTextMuted
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = VaultDialogBorder,
            selectedBorderColor = VaultAccentEmerald
        )
    )
}

@Composable
private fun TwoFactorAppOptionCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) VaultAccentCyan.copy(alpha = 0.16f) else VaultDialogBg,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) VaultAccentCyan else VaultDialogBorder
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (selected) Icons.Default.CheckCircle else Icons.Default.Shield,
                    contentDescription = null,
                    tint = if (selected) VaultAccentCyan else VaultTextMuted,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) VaultTextPrimary else VaultTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) VaultAccentCyan else VaultTextMuted.copy(alpha = 0.7f)
            )
        }
    }
}

/**
 * Vault Security Settings Modal:
 * - Enable / disable hardware-backed Device Biometrics (Fingerprint / Face)
 * - Rotate Master Key without losing any encrypted accounts
 */
@Composable
fun VaultSecuritySettingsDialog(
    biometricHardwareReady: Boolean,
    biometricEnrolled: Boolean,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onEnableBiometrics: () -> Unit,
    onDisableBiometrics: () -> Unit,
    onRotateMasterKey: (currentKey: String, newKey: String, confirmKey: String, onDone: () -> Unit) -> Unit
) {
    var showChangeMasterForm by remember { mutableStateOf(false) }
    var currentMaster by remember { mutableStateOf("") }
    var newMaster by remember { mutableStateOf("") }
    var confirmNewMaster by remember { mutableStateOf("") }
    var showKeys by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = VaultTextPrimary,
        unfocusedTextColor = VaultTextPrimary,
        focusedBorderColor = VaultAccentEmerald,
        unfocusedBorderColor = VaultDialogBorder,
        focusedLabelColor = VaultAccentEmerald,
        unfocusedLabelColor = VaultTextMuted,
        cursorColor = VaultAccentEmerald,
        focusedContainerColor = VaultDialogCard,
        unfocusedContainerColor = VaultDialogCard
    )

    Dialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .testTag("vault_security_settings_dialog"),
            shape = RoundedCornerShape(26.dp),
            color = VaultDialogBg,
            border = BorderStroke(1.dp, VaultDialogBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = null,
                        tint = VaultAccentEmerald,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Seguridad de la Bóveda",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = VaultTextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = VaultTextMuted)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Biometric toggle card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = VaultDialogCard),
                    border = BorderStroke(1.dp, VaultDialogBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(VaultAccentCyan.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Fingerprint,
                                contentDescription = null,
                                tint = VaultAccentCyan,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Desbloqueo Biométrico",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = VaultTextPrimary
                            )
                            Text(
                                text = when {
                                    !biometricHardwareReady -> "No hay huella o rostro configurado en Android."
                                    biometricEnrolled -> "Activo • Llave protegida en Android Keystore"
                                    else -> "Usa tu huella digital o rostro para abrir la bóveda"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (biometricEnrolled) VaultAccentEmerald else VaultTextMuted
                            )
                        }
                        Switch(
                            checked = biometricEnrolled,
                            enabled = biometricHardwareReady && !isBusy,
                            onCheckedChange = { wantEnable ->
                                if (wantEnable) onEnableBiometrics() else onDisableBiometrics()
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF042216),
                                checkedTrackColor = VaultAccentEmerald
                            ),
                            modifier = Modifier.testTag("vault_settings_biometric_switch")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Rotate Master Key card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = VaultDialogCard),
                    border = BorderStroke(1.dp, VaultDialogBorder)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Key,
                                contentDescription = null,
                                tint = VaultAccentAmber,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Cambiar Llave Maestra",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = VaultTextPrimary
                                )
                                Text(
                                    text = "Re-cifra la llave de la bóveda sin perder tus cuentas",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VaultTextMuted
                                )
                            }
                            TextButton(
                                onClick = { showChangeMasterForm = !showChangeMasterForm },
                                modifier = Modifier.testTag("vault_settings_toggle_rotate_button")
                            ) {
                                Text(
                                    text = if (showChangeMasterForm) "Ocultar" else "Cambiar",
                                    color = VaultAccentCyan,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        AnimatedVisibility(visible = showChangeMasterForm) {
                            Column(modifier = Modifier.padding(top = 12.dp)) {
                                OutlinedTextField(
                                    value = currentMaster,
                                    onValueChange = { currentMaster = it },
                                    label = { Text("Llave Maestra actual") },
                                    visualTransformation = if (showKeys) VisualTransformation.None else PasswordVisualTransformation(),
                                    singleLine = true,
                                    colors = fieldColors,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = newMaster,
                                    onValueChange = { newMaster = it },
                                    label = { Text("Nueva Llave Maestra (mín. 8 caracteres)") },
                                    visualTransformation = if (showKeys) VisualTransformation.None else PasswordVisualTransformation(),
                                    singleLine = true,
                                    colors = fieldColors,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = confirmNewMaster,
                                    onValueChange = { confirmNewMaster = it },
                                    label = { Text("Confirmar nueva Llave Maestra") },
                                    visualTransformation = if (showKeys) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        IconButton(onClick = { showKeys = !showKeys }) {
                                            Icon(
                                                imageVector = if (showKeys) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                contentDescription = "Mostrar llaves",
                                                tint = VaultTextMuted
                                            )
                                        }
                                    },
                                    singleLine = true,
                                    colors = fieldColors,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(
                                    onClick = {
                                        onRotateMasterKey(currentMaster, newMaster, confirmNewMaster) {
                                            currentMaster = ""
                                            newMaster = ""
                                            confirmNewMaster = ""
                                            showChangeMasterForm = false
                                        }
                                    },
                                    enabled = !isBusy && currentMaster.isNotBlank() && newMaster.length >= 8,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("vault_settings_save_rotate_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = VaultAccentEmerald,
                                        contentColor = Color(0xFF042216)
                                    )
                                ) {
                                    Text("Actualizar Llave Maestra", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Architecture assurance note
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = VaultAccentEmerald.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, VaultAccentEmerald.copy(alpha = 0.25f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Blindaje Zero-Knowledge Activo",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = VaultAccentEmerald
                        )
                        Text(
                            text = "• Cifrado AES-256-GCM autenticado por cuenta\n• Derivación PBKDF2-HMAC-SHA256 (210,000 rondas)\n• Bloqueo de capturas de pantalla (FLAG_SECURE)\n• Auto-bloqueo inmediato al salir de la bóveda",
                            style = MaterialTheme.typography.bodySmall,
                            color = VaultTextMuted
                        )
                    }
                }
            }
        }
    }
}
