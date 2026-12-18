package com.example.ui.auth

import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.R

enum class BiometricCapabilityStatus {
    AVAILABLE,
    NONE_ENROLLED,
    NO_HARDWARE,
    UNAVAILABLE
}

enum class BiometricFrequencyMode(
    val id: String,
    val title: String,
    val description: String
) {
    EVERY_LAUNCH(
        id = "EVERY_LAUNCH",
        title = "Cada vez que inicie la aplicación",
        description = "Solicita tu huella digital o reconocimiento facial en cada apertura de la app."
    ),
    ONCE_PER_DAY(
        id = "ONCE_PER_DAY",
        title = "Solo al iniciar la primera vez del día",
        description = "Solicita tus biométricos únicamente en el primer acceso del día calendario."
    );

    companion object {
        fun fromId(id: String?): BiometricFrequencyMode {
            return entries.find { it.id.equals(id, ignoreCase = true) } ?: EVERY_LAUNCH
        }
    }
}

object BiometricAuthManager {
    private const val PREFS_NAME = "finflow_biometric_security_prefs"
    private const val KEY_BIOMETRIC_ENABLED = "biometric_startup_lock_enabled"
    private const val KEY_BIOMETRIC_FREQUENCY = "biometric_frequency_mode"
    private const val KEY_LAST_UNLOCK_DAY_MILLIS = "biometric_last_unlock_day_millis"

    fun mapBiometricResultCode(resultCode: Int): BiometricCapabilityStatus {
        return when (resultCode) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricCapabilityStatus.AVAILABLE
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricCapabilityStatus.NONE_ENROLLED
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> BiometricCapabilityStatus.NO_HARDWARE
            else -> BiometricCapabilityStatus.UNAVAILABLE
        }
    }

    /**
     * Pure deterministic check for whether startup biometric authentication should be required
     * based on the user's configuration and the last calendar day unlocked.
     */
    fun shouldRequireBiometricForState(
        isEnabled: Boolean,
        frequencyMode: BiometricFrequencyMode,
        lastUnlockDayMillis: Long,
        todayStartMillis: Long
    ): Boolean {
        if (!isEnabled) return false
        return when (frequencyMode) {
            BiometricFrequencyMode.EVERY_LAUNCH -> true
            BiometricFrequencyMode.ONCE_PER_DAY -> lastUnlockDayMillis != todayStartMillis
        }
    }

    fun checkBiometricStatus(context: Context): BiometricCapabilityStatus {
        return try {
            val biometricManager = BiometricManager.from(context)
            val biometricOnlyResult = biometricManager.canAuthenticate(
                Authenticators.BIOMETRIC_STRONG or Authenticators.BIOMETRIC_WEAK
            )
            if (biometricOnlyResult == BiometricManager.BIOMETRIC_SUCCESS) {
                return BiometricCapabilityStatus.AVAILABLE
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val withCredentialResult = biometricManager.canAuthenticate(
                    Authenticators.BIOMETRIC_STRONG or
                        Authenticators.BIOMETRIC_WEAK or
                        Authenticators.DEVICE_CREDENTIAL
                )
                if (withCredentialResult == BiometricManager.BIOMETRIC_SUCCESS) {
                    return BiometricCapabilityStatus.AVAILABLE
                }
            }
            mapBiometricResultCode(biometricOnlyResult)
        } catch (_: Exception) {
            BiometricCapabilityStatus.UNAVAILABLE
        }
    }

    fun isBiometricAvailable(context: Context): Boolean {
        return checkBiometricStatus(context) == BiometricCapabilityStatus.AVAILABLE
    }

    fun isBiometricLockEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_BIOMETRIC_ENABLED, false)
    }

    fun setBiometricLockEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_BIOMETRIC_ENABLED, enabled).apply()
    }

    fun getBiometricFrequencyMode(context: Context): BiometricFrequencyMode {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_BIOMETRIC_FREQUENCY, BiometricFrequencyMode.EVERY_LAUNCH.id)
        return BiometricFrequencyMode.fromId(raw)
    }

    fun setBiometricFrequencyMode(context: Context, mode: BiometricFrequencyMode) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_BIOMETRIC_FREQUENCY, mode.id).apply()
    }

    fun getLastUnlockDayMillis(context: Context): Long {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getLong(KEY_LAST_UNLOCK_DAY_MILLIS, 0L)
    }

    fun recordSuccessfulUnlockToday(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        val todayStart = com.example.data.model.PaymentPlan.startOfDayMillis(nowMillis)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putLong(KEY_LAST_UNLOCK_DAY_MILLIS, todayStart).apply()
    }

    fun shouldRequireBiometricOnStartup(
        context: Context,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val enabled = isBiometricLockEnabled(context)
        val mode = getBiometricFrequencyMode(context)
        val lastUnlockDay = getLastUnlockDayMillis(context)
        val todayStart = com.example.data.model.PaymentPlan.startOfDayMillis(nowMillis)
        return shouldRequireBiometricForState(
            isEnabled = enabled,
            frequencyMode = mode,
            lastUnlockDayMillis = lastUnlockDay,
            todayStartMillis = todayStart
        )
    }

    fun findFragmentActivity(context: Context): FragmentActivity? {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is FragmentActivity) return current
            current = current.baseContext
        }
        return null
    }

    fun authenticate(
        context: Context,
        title: String = "Desbloqueo Biométrico FinFlow",
        subtitle: String = "Usa tu huella digital o reconocimiento facial para continuar",
        description: String = "Confirma tu identidad para acceder de forma segura a tu información financiera.",
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
        onCancelled: () -> Unit = {}
    ) {
        val activity = findFragmentActivity(context)
        if (activity == null) {
            onError("No se pudo iniciar el lector biométrico en esta ventana.")
            return
        }

        val capability = checkBiometricStatus(context)
        if (capability != BiometricCapabilityStatus.AVAILABLE) {
            val message = when (capability) {
                BiometricCapabilityStatus.NONE_ENROLLED ->
                    "No hay huella digital ni desbloqueo facial configurado en este dispositivo. Configúralo en los Ajustes de seguridad de Android."
                BiometricCapabilityStatus.NO_HARDWARE ->
                    "Este dispositivo no cuenta con sensor de huella digital o reconocimiento facial."
                else ->
                    "La autenticación biométrica no está disponible en este momento."
            }
            onError(message)
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                if (errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                    errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                    errorCode == BiometricPrompt.ERROR_CANCELED
                ) {
                    onCancelled()
                } else {
                    onError(errString.toString())
                }
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                // BiometricPrompt shows its own retry feedback on a single failed scan
            }
        }

        val biometricPrompt = BiometricPrompt(activity, executor, callback)
        val promptBuilder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setDescription(description)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            promptBuilder.setAllowedAuthenticators(
                Authenticators.BIOMETRIC_STRONG or
                    Authenticators.BIOMETRIC_WEAK or
                    Authenticators.DEVICE_CREDENTIAL
            )
        } else {
            promptBuilder
                .setAllowedAuthenticators(Authenticators.BIOMETRIC_STRONG or Authenticators.BIOMETRIC_WEAK)
                .setNegativeButtonText("Cancelar")
        }

        try {
            biometricPrompt.authenticate(promptBuilder.build())
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "Error al abrir el diálogo biométrico.")
        }
    }
}

/**
 * Startup biometric security screen shown when launching FinFlow with an active session
 * or when manually locking the session. Supports Fingerprint and Face Unlock.
 */
@Composable
fun BiometricStartupScreen(
    userDisplayName: String,
    onUnlockSuccess: () -> Unit,
    onSwitchAccount: () -> Unit
) {
    val context = LocalContext.current
    val capability = remember(context) { BiometricAuthManager.checkBiometricStatus(context) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    // Automatically trigger the system biometric prompt on startup if biometrics are available
    LaunchedEffect(capability) {
        if (capability == BiometricCapabilityStatus.AVAILABLE) {
            BiometricAuthManager.authenticate(
                context = context,
                onSuccess = {
                    statusMessage = null
                    BiometricAuthManager.recordSuccessfulUnlockToday(context)
                    onUnlockSuccess()
                },
                onError = { msg ->
                    statusMessage = msg
                },
                onCancelled = {
                    statusMessage = "Autenticación cancelada. Toca el botón para intentar con tu huella o rostro."
                }
            )
        }
    }

    val deepNavyTop = Color(0xFF0A1428)
    val deepNavyMid = Color(0xFF0F1E3A)
    val deepNavyBottom = Color(0xFF091224)
    val cardSurface = Color(0xFF132342)
    val cardBorder = Color(0xFF233B66)
    val finFlowEmerald = Color(0xFF22E584)
    val finFlowCyan = Color(0xFF12B5E5)
    val textPrimary = Color(0xFFF8FAFC)
    val textSecondary = Color(0xFF94A3B8)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(deepNavyTop, deepNavyMid, deepNavyBottom)
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("biometric_startup_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // FinFlow Emblem
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(128.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                finFlowEmerald.copy(alpha = 0.20f),
                                finFlowCyan.copy(alpha = 0.08f),
                                Color.Transparent
                            )
                        ),
                        shape = CircleShape
                    )
            ) {
                Image(
                    painter = painterResource(id = R.drawable.finflow_login_logo),
                    contentDescription = "FinFlow Logo",
                    modifier = Modifier.size(108.dp),
                    contentScale = ContentScale.Fit
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = stringResource(id = R.string.app_name),
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.ExtraBold
                ),
                color = textPrimary
            )

            Spacer(modifier = Modifier.height(6.dp))

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = finFlowEmerald.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, finFlowEmerald.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = null,
                        tint = finFlowEmerald,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Protección Biométrica Activa",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = finFlowEmerald
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = cardSurface),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                border = BorderStroke(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            finFlowEmerald.copy(alpha = 0.45f),
                            finFlowCyan.copy(alpha = 0.35f),
                            cardBorder
                        )
                    )
                )
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Dual Biometric Icons (Fingerprint + Face Unlock)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(finFlowEmerald.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Fingerprint,
                                contentDescription = "Huella digital",
                                tint = finFlowEmerald,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(finFlowCyan.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Face,
                                contentDescription = "Reconocimiento facial",
                                tint = finFlowCyan,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "Desbloquea FinFlow",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "Sesión de $userDisplayName",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = finFlowCyan,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Verifica tu identidad mediante huella digital o desbloqueo facial para consultar tus ingresos, gastos y planes de pago.",
                        style = MaterialTheme.typography.bodySmall,
                        color = textSecondary,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    AnimatedVisibility(
                        visible = statusMessage != null,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 16.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFF3B1219),
                            border = BorderStroke(1.dp, Color(0xFFF87171).copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = Color(0xFFF87171),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = statusMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFFECACA)
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            statusMessage = null
                            BiometricAuthManager.authenticate(
                                context = context,
                                onSuccess = {
                                    statusMessage = null
                                    BiometricAuthManager.recordSuccessfulUnlockToday(context)
                                    onUnlockSuccess()
                                },
                                onError = { msg ->
                                    statusMessage = msg
                                },
                                onCancelled = {
                                    statusMessage = "Verificación cancelada. Intenta nuevamente."
                                }
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("biometric_unlock_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = finFlowEmerald,
                            contentColor = Color(0xFF062016)
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Fingerprint,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Desbloquear con Huella o Rostro",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp
                        )
                    }

                    if (capability != BiometricCapabilityStatus.AVAILABLE) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                BiometricAuthManager.recordSuccessfulUnlockToday(context)
                                onUnlockSuccess()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("biometric_fallback_continue_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = textPrimary
                            ),
                            border = BorderStroke(1.dp, finFlowCyan.copy(alpha = 0.6f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = finFlowCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Continuar con sesión verificada",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = cardBorder.copy(alpha = 0.8f))
                    Spacer(modifier = Modifier.height(8.dp))

                    TextButton(
                        onClick = onSwitchAccount,
                        modifier = Modifier.testTag("biometric_switch_account_button")
                    ) {
                        Text(
                            text = "Usar otra cuenta de Google",
                            style = MaterialTheme.typography.labelLarge,
                            color = textSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = textSecondary.copy(alpha = 0.8f),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "FinFlow • Seguridad Biométrica de Dispositivo",
                    style = MaterialTheme.typography.labelSmall,
                    color = textSecondary.copy(alpha = 0.8f)
                )
            }
        }
    }
}
