package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocalTaxi
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Tune
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.assistant.QuickCommandFloatingIconStyle
import com.example.assistant.QuickCommandNotificationManager
import com.example.assistant.VoiceExpenseLauncherHelper
import com.example.assistant.WhatsAppAssistantStorage
import com.example.assistant.WhatsAppConnectionConfig
import com.example.reminders.PaymentPlanReminderManager
import com.example.ui.auth.BiometricAuthManager
import com.example.ui.auth.BiometricCapabilityStatus
import com.example.ui.auth.BiometricFrequencyMode
import com.example.ui.components.AppOperationalPreferences
import com.example.ui.components.DailyReserveScope
import com.example.ui.components.FloatingCommandIconStylePreviewOrb
import com.example.ui.components.LongPressSuccessBurstController
import com.example.ui.components.PaymentPlanPreferences
import com.example.ui.components.ProductionFireTimerManager
import com.example.ui.components.ProductionTableFontOption
import com.example.ui.components.StopwatchAppearanceConfig
import com.example.ui.components.StopwatchColorPreset
import com.example.ui.components.LiquidGlassVariant
import com.example.ui.components.VoiceExpenseSettingsCard
import com.example.ui.components.liquidGlassButtonColors
import com.example.ui.components.liquidGlassIfEnabled
import com.example.ui.components.liquidGlassOutlinedButtonColors
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.OutflowCopper
import com.example.ui.viewmodel.LedgerViewModel
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    userDisplayName: String,
    isWhatsAppAssistantEnabled: Boolean,
    onToggleWhatsAppAssistant: (Boolean) -> Unit,
    onOpenWhatsAppAssistantPanel: () -> Unit,
    onLockAppNow: () -> Unit,
    onReminderSettingsChanged: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var isBiometricEnabled by remember {
        mutableStateOf(BiometricAuthManager.isBiometricLockEnabled(context))
    }
    var biometricFrequency by remember {
        mutableStateOf(BiometricAuthManager.getBiometricFrequencyMode(context))
    }
    var biometricCapability by remember {
        mutableStateOf(BiometricAuthManager.checkBiometricStatus(context))
    }
    var biometricFeedbackMessage by remember { mutableStateOf<String?>(null) }

    var whatsAppConfig by remember {
        mutableStateOf(WhatsAppAssistantStorage.loadConfig(context))
    }
    var isNotificationListenerGranted by remember {
        mutableStateOf(WhatsAppAssistantStorage.isNotificationListenerEnabled(context))
    }

    var isPlanRemindersEnabled by remember {
        mutableStateOf(PaymentPlanReminderManager.isRemindersEnabled(context))
    }
    var reminderLeadHours by remember {
        mutableStateOf(PaymentPlanReminderManager.getReminderLeadHours(context))
    }
    var reminderFeedbackMessage by remember { mutableStateOf<String?>(null) }

    val quickCommandBarEnabled by QuickCommandNotificationManager.enabledFlow.collectAsState()
    val selectedFloatingIconStyle by QuickCommandNotificationManager.selectedIconStyleFlow.collectAsState()
    var quickCommandFeedbackMessage by remember { mutableStateOf<String?>(null) }

    val showTrafficLightChart by PaymentPlanPreferences.showTrafficLightChartFlow.collectAsState()
    val dailyReserveScope by PaymentPlanPreferences.dailyReserveScopeFlow.collectAsState()
    val taxiFare by AppOperationalPreferences.taxiFareFlow.collectAsState()
    val stopwatchConfig by AppOperationalPreferences.stopwatchConfigFlow.collectAsState()
    val expenseWhatsAppPhone by AppOperationalPreferences.expenseWhatsAppPhoneFlow.collectAsState()
    val includePriorDebtInExpenseWhatsApp by AppOperationalPreferences.expenseWhatsAppIncludePriorDebtFlow.collectAsState()
    val surplusMemoryEnabledInExpenseWhatsApp by AppOperationalPreferences.expenseWhatsAppSurplusMemoryEnabledFlow.collectAsState()
    val savedSurplusInExpenseWhatsApp by AppOperationalPreferences.expenseWhatsAppSavedSurplusFlow.collectAsState()
    val voiceAutoSaveEnabled by AppOperationalPreferences.voiceAutoSaveEnabledFlow.collectAsState()
    val voiceTtsFeedbackEnabled by AppOperationalPreferences.voiceTtsFeedbackEnabledFlow.collectAsState()
    val voiceCarModeOnLaunchEnabled by AppOperationalPreferences.voiceCarModeOnLaunchFlow.collectAsState()
    val lastVoiceAssistantTrace by AppOperationalPreferences.lastVoiceAssistantTraceFlow.collectAsState()
    val liquidGlassButtonsEnabled by AppOperationalPreferences.liquidGlassButtonsEnabledFlow.collectAsState()
    val longPressBurstEnabled by AppOperationalPreferences.longPressBurstEnabledFlow.collectAsState()
    var voiceLauncherAliasEnabled by remember {
        mutableStateOf(VoiceExpenseLauncherHelper.isVoiceLauncherAliasEnabled(context))
    }
    var voiceSettingsFeedback by remember { mutableStateOf<String?>(null) }

    val quickNotifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            QuickCommandNotificationManager.setEnabled(context, true)
            quickCommandFeedbackMessage = "Botón flotante activo al salir de la aplicación."
        } else {
            QuickCommandNotificationManager.setEnabled(context, false)
            quickCommandFeedbackMessage = "Se requiere permiso para mostrar el botón."
        }
    }

    DisposableEffect(lifecycleOwner) {
        QuickCommandNotificationManager.isEnabled(context)
        PaymentPlanPreferences.ensureLoaded(context)
        AppOperationalPreferences.ensureLoaded(context)
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                biometricCapability = BiometricAuthManager.checkBiometricStatus(context)
                isNotificationListenerGranted = WhatsAppAssistantStorage.isNotificationListenerEnabled(context)
                whatsAppConfig = WhatsAppAssistantStorage.loadConfig(context)
                isPlanRemindersEnabled = PaymentPlanReminderManager.isRemindersEnabled(context)
                reminderLeadHours = PaymentPlanReminderManager.getReminderLeadHours(context)
                QuickCommandNotificationManager.isEnabled(context)
                PaymentPlanPreferences.ensureLoaded(context)
                AppOperationalPreferences.ensureLoaded(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 0. Efectos Visuales y Botones (Liquid Glass + Explosión de Éxito)
        item(key = "settings_visual_effects_section") {
            VisualEffectsConfigurationCard(
                liquidGlassEnabled = liquidGlassButtonsEnabled,
                longPressBurstEnabled = longPressBurstEnabled,
                onToggleLiquidGlass = { enabled ->
                    AppOperationalPreferences.setLiquidGlassButtonsEnabled(context, enabled)
                },
                onToggleLongPressBurst = { enabled ->
                    AppOperationalPreferences.setLongPressBurstEnabled(context, enabled)
                },
                onPreviewBurst = {
                    LongPressSuccessBurstController.trigger(
                        accentColor = Color(0xFF10B981),
                        label = "¡Registrado!"
                    )
                }
            )
        }

        // 1. Seguridad y Desbloqueo Biométrico
        item(key = "settings_biometrics_section") {
            BiometricSecurityConfigurationCard(
                isBiometricEnabled = isBiometricEnabled,
                biometricFrequency = biometricFrequency,
                biometricCapability = biometricCapability,
                feedbackMessage = biometricFeedbackMessage,
                onToggleBiometricEnabled = { enabled ->
                    isBiometricEnabled = enabled
                    BiometricAuthManager.setBiometricLockEnabled(context, enabled)
                    if (enabled) {
                        BiometricAuthManager.recordSuccessfulUnlockToday(context)
                        biometricFeedbackMessage = "Desbloqueo biométrico activado (${biometricFrequency.title.lowercase()})."
                    } else {
                        biometricFeedbackMessage = "Desbloqueo biométrico desactivado."
                    }
                },
                onSelectFrequency = { mode ->
                    biometricFrequency = mode
                    BiometricAuthManager.setBiometricFrequencyMode(context, mode)
                    biometricFeedbackMessage = "Frecuencia actualizada: ${mode.title}."
                },
                onTestBiometricUnlock = {
                    onLockAppNow()
                }
            )
        }

        // 3. Asistente de WhatsApp
        item(key = "settings_whatsapp_section") {
            WhatsAppAssistantConfigurationCard(
                isEnabled = isWhatsAppAssistantEnabled,
                config = whatsAppConfig,
                isNotificationListenerGranted = isNotificationListenerGranted,
                onToggleEnabled = { enabled ->
                    val updated = whatsAppConfig.copy(autoProcessNotifications = enabled)
                    whatsAppConfig = updated
                    WhatsAppAssistantStorage.saveConfig(context, updated)
                    onToggleWhatsAppAssistant(enabled)
                },
                onOpenAssistantPanel = onOpenWhatsAppAssistantPanel,
                onOpenNotificationSettings = {
                    try {
                        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                    } catch (_: Exception) {
                    }
                }
            )
        }

        // 4. Botón Flotante de Comandos y Selección de Icono
        item(key = "settings_quick_command_bar_section") {
            QuickCommandNotificationConfigurationCard(
                isEnabled = quickCommandBarEnabled,
                selectedIconStyle = selectedFloatingIconStyle,
                feedbackMessage = quickCommandFeedbackMessage,
                onToggleEnabled = { enabled ->
                    QuickCommandNotificationManager.setEnabled(context, enabled)
                    if (enabled) {
                        if (!QuickCommandNotificationManager.canDrawSystemOverlay(context)) {
                            QuickCommandNotificationManager.requestSystemOverlayPermission(context)
                            quickCommandFeedbackMessage = "Autoriza 'Mostrar sobre otras apps' para que aparezca fuera de la app."
                        } else {
                            quickCommandFeedbackMessage = "Activo: se mostrará sobre otras apps al salir de esta aplicación."
                        }
                    } else {
                        quickCommandFeedbackMessage = "Botón flotante desactivado."
                    }
                },
                onSelectIconStyle = { newStyle ->
                    QuickCommandNotificationManager.setSelectedIconStyle(context, newStyle)
                    quickCommandFeedbackMessage = "Icono flotante cambiado a: ${newStyle.title}."
                },
                onShowNowInNotificationBar = {
                    if (!QuickCommandNotificationManager.canDrawSystemOverlay(context)) {
                        QuickCommandNotificationManager.setEnabled(context, true)
                        QuickCommandNotificationManager.requestSystemOverlayPermission(context)
                        quickCommandFeedbackMessage = "Autoriza el permiso de superposición para flotar sobre otras apps."
                    } else {
                        QuickCommandNotificationManager.resetFloatingPosition(context)
                        QuickCommandNotificationManager.setEnabled(context, true)
                        quickCommandFeedbackMessage = "Posición restablecida. El icono aparecerá al salir de la aplicación."
                    }
                }
            )
        }

        // 5. Recordatorios de Planes de Pago (Configurable Activation & Lead Time)
        item(key = "settings_plan_reminders_section") {
            PaymentPlanRemindersConfigurationCard(
                isEnabled = isPlanRemindersEnabled,
                leadHours = reminderLeadHours,
                feedbackMessage = reminderFeedbackMessage,
                onToggleEnabled = { enabled ->
                    isPlanRemindersEnabled = enabled
                    PaymentPlanReminderManager.setRemindersEnabled(context, enabled)
                    onReminderSettingsChanged()
                    reminderFeedbackMessage = if (enabled) {
                        "Recordatorios activados (${PaymentPlanReminderManager.formatLeadTimeLabel(reminderLeadHours)})."
                    } else {
                        "Recordatorios de planes de pago desactivados."
                    }
                },
                onUpdateLeadHours = { newHours ->
                    val clamped = newHours.coerceIn(1, 168)
                    reminderLeadHours = clamped
                    PaymentPlanReminderManager.setReminderLeadHours(context, clamped)
                    onReminderSettingsChanged()
                    reminderFeedbackMessage = "Tiempo ajustado: ${PaymentPlanReminderManager.formatLeadTimeLabel(clamped)}."
                },
                onTestReminder = {
                    PaymentPlanReminderManager.triggerTestReminder(context)
                    reminderFeedbackMessage = "Notificación de prueba enviada (${reminderLeadHours}h antes)."
                }
            )
        }

        // 6. Gráfica de semáforo en Pagos
        item(key = "settings_traffic_light_section") {
            TrafficLightChartConfigurationCard(
                isEnabled = showTrafficLightChart,
                onToggleEnabled = { enabled ->
                    PaymentPlanPreferences.setTrafficLightChartEnabled(context, enabled)
                }
            )
        }

        // 6b. Cálculo de "Total a apartar hoy" en Pagos
        item(key = "settings_daily_reserve_scope_section") {
            DailyReserveScopeConfigurationCard(
                selectedScope = dailyReserveScope,
                onSelectScope = { scope ->
                    PaymentPlanPreferences.setDailyReserveScope(context, scope)
                }
            )
        }

        // 7. Tarifa de Taxi (Colonia)
        item(key = "settings_taxi_fare_section") {
            TaxiFareConfigurationCard(
                taxiFare = taxiFare,
                onUpdateTaxiFare = { newFare ->
                    AppOperationalPreferences.setTaxiFare(context, newFare)
                }
            )
        }

        // 8. Cronómetro
        item(key = "settings_stopwatch_section") {
            StopwatchConfigurationCard(
                config = stopwatchConfig,
                onUpdateConfig = { nextConfig ->
                    AppOperationalPreferences.setStopwatchConfig(context, nextConfig)
                    ProductionFireTimerManager.refreshOverlayAppearance()
                },
                onResetConfig = {
                    AppOperationalPreferences.resetStopwatchConfig(context)
                    ProductionFireTimerManager.refreshOverlayAppearance()
                }
            )
        }

        // 9. Enviar gastos (WhatsApp)
        item(key = "settings_expense_whatsapp_section") {
            ExpenseWhatsAppConfigurationCard(
                phone = expenseWhatsAppPhone,
                includePriorDebt = includePriorDebtInExpenseWhatsApp,
                surplusMemoryEnabled = surplusMemoryEnabledInExpenseWhatsApp,
                savedSurplusAmount = savedSurplusInExpenseWhatsApp,
                onSavePhone = { newPhone ->
                    AppOperationalPreferences.setExpenseWhatsAppPhone(context, newPhone)
                },
                onToggleIncludePriorDebt = { enabled ->
                    AppOperationalPreferences.setExpenseWhatsAppIncludePriorDebtEnabled(context, enabled)
                },
                onToggleSurplusMemory = { enabled ->
                    AppOperationalPreferences.setExpenseWhatsAppSurplusMemoryEnabled(context, enabled)
                },
                onClearSavedSurplus = {
                    AppOperationalPreferences.clearExpenseWhatsAppSavedSurplus(context)
                }
            )
        }

        // 10. Gasto por Voz (Auto / Asistente de Google)
        item(key = "settings_voice_expense_section") {
            VoiceExpenseSettingsCard(
                carModeOnLaunchEnabled = voiceCarModeOnLaunchEnabled,
                autoSaveEnabled = voiceAutoSaveEnabled,
                ttsFeedbackEnabled = voiceTtsFeedbackEnabled,
                launcherAliasEnabled = voiceLauncherAliasEnabled,
                feedbackMessage = voiceSettingsFeedback,
                lastAssistantTrace = lastVoiceAssistantTrace,
                onToggleCarModeOnLaunch = { enabled ->
                    AppOperationalPreferences.setVoiceCarModeOnLaunchEnabled(context, enabled)
                    voiceSettingsFeedback = if (enabled) {
                        "Modo Auto activo: al decir 'Hey Google, abre FinFlow' (o usar tu rutina con FinFlow) abrirá el micrófono directo."
                    } else {
                        "Modo Auto desactivado: FinFlow abrirá normalmente."
                    }
                },
                onToggleAutoSave = { enabled ->
                    AppOperationalPreferences.setVoiceAutoSaveEnabled(context, enabled)
                    voiceSettingsFeedback = if (enabled) {
                        "Guardado automático manos libres activado."
                    } else {
                        "Se pedirá tocar 'Guardar' antes de registrar."
                    }
                },
                onToggleTtsFeedback = { enabled ->
                    AppOperationalPreferences.setVoiceTtsFeedbackEnabled(context, enabled)
                    voiceSettingsFeedback = if (enabled) {
                        "Confirmación hablada activada."
                    } else {
                        "Confirmación hablada silenciada."
                    }
                },
                onToggleLauncherAlias = { enabled ->
                    val ok = VoiceExpenseLauncherHelper.setVoiceLauncherAliasEnabled(context, enabled)
                    if (ok) {
                        voiceLauncherAliasEnabled = enabled
                        voiceSettingsFeedback = if (enabled) {
                            "Acceso 'Gasto por Voz' activado. Ya puedes seleccionarlo en Rutinas de Google o decir 'Hey Google, abre Gasto por Voz'."
                        } else {
                            "Acceso independiente 'Gasto por Voz' desactivado."
                        }
                    } else {
                        voiceSettingsFeedback = "No se pudo cambiar el acceso directo."
                    }
                },
                onTestVoiceNow = {
                    VoiceExpenseLauncherHelper.launchVoiceExpenseCapture(context)
                },
                onPinShortcut = {
                    val pinned = VoiceExpenseLauncherHelper.requestPinVoiceShortcut(context)
                    voiceSettingsFeedback = if (pinned) {
                        "Solicitud enviada para fijar 'Gasto por Voz' en tu pantalla de inicio."
                    } else {
                        "Mantén presionado el ícono de FinFlow en tu inicio y arrastra 'Gasto por Voz'."
                    }
                }
            )
        }
    }
}

@Composable
private fun VisualEffectsConfigurationCard(
    liquidGlassEnabled: Boolean,
    longPressBurstEnabled: Boolean,
    onToggleLiquidGlass: (Boolean) -> Unit,
    onToggleLongPressBurst: (Boolean) -> Unit,
    onPreviewBurst: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_visual_effects_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (liquidGlassEnabled || longPressBurstEnabled) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Botones y Animaciones",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Estilo global Liquid Glass y respuesta visual al confirmar",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

            // 1. Liquid Glass Global Button Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Estilo Liquid Glass en botones",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Acabado cristalino translúcido con brillo especular en toda la app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = liquidGlassEnabled,
                    onCheckedChange = onToggleLiquidGlass,
                    modifier = Modifier.testTag("switch_liquid_glass_buttons")
                )
            }

            // Flagship Optical Liquid Glass Preview Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF0B1120),
                                Color(0xFF1E293B),
                                Color(0xFF0F172A)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(18.dp)
                    )
                    .padding(14.dp)
            ) {
                // Subtle ambient light orbs behind buttons so optical glass refraction & Fresnel rims shine
                Box(
                    modifier = Modifier
                        .size(86.dp)
                        .align(Alignment.TopStart)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFF38BDF8).copy(alpha = 0.30f),
                                    Color.Transparent
                                )
                            ),
                            shape = CircleShape
                        )
                )
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .align(Alignment.BottomEnd)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFF10B981).copy(alpha = 0.26f),
                                    Color.Transparent
                                )
                            ),
                            shape = CircleShape
                        )
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (liquidGlassEnabled) "ÓPTICA LIQUID GLASS ACTIVA" else "ESTILO SÓLIDO CLÁSICO",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (liquidGlassEnabled) Color(0xFF7DD3FC) else Color(0xFF94A3B8)
                        )
                        Text(
                            text = "Toca para alternar",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.58f)
                        )
                    }

                    Button(
                        onClick = { onToggleLiquidGlass(!liquidGlassEnabled) },
                        shape = RoundedCornerShape(16.dp),
                        colors = liquidGlassButtonColors(
                            containerColor = Color(0xFF2563EB),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .liquidGlassIfEnabled(
                                shape = RoundedCornerShape(16.dp),
                                tintColor = Color(0xFF38BDF8),
                                variant = LiquidGlassVariant.PRIMARY,
                                elevation = 8.dp
                            )
                            .testTag("preview_liquid_glass_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (liquidGlassEnabled) "Botón Primario Liquid Glass" else "Activar Liquid Glass Global",
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = { onToggleLiquidGlass(!liquidGlassEnabled) },
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFF10B981).copy(alpha = if (liquidGlassEnabled) 0.72f else 1f),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .liquidGlassIfEnabled(
                                    shape = RoundedCornerShape(14.dp),
                                    tintColor = Color(0xFF34D399),
                                    variant = LiquidGlassVariant.PRIMARY,
                                    elevation = 6.dp
                                )
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Pagado",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                        }

                        Surface(
                            onClick = { onToggleLiquidGlass(!liquidGlassEnabled) },
                            shape = RoundedCornerShape(14.dp),
                            color = OutflowCopper.copy(alpha = if (liquidGlassEnabled) 0.76f else 1f),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .liquidGlassIfEnabled(
                                    shape = RoundedCornerShape(14.dp),
                                    tintColor = Color(0xFFD98A6C),
                                    variant = LiquidGlassVariant.PRIMARY,
                                    elevation = 6.dp
                                )
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Gasto",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                        }

                        Surface(
                            onClick = { onToggleLiquidGlass(!liquidGlassEnabled) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (liquidGlassEnabled) Color.White.copy(alpha = 0.14f) else Color(0xFF334155),
                            border = if (liquidGlassEnabled) null else BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .liquidGlassIfEnabled(
                                    shape = RoundedCornerShape(14.dp),
                                    tintColor = Color(0xFF94A3B8),
                                    variant = LiquidGlassVariant.FROSTED,
                                    elevation = 4.dp
                                )
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Cristal",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

            // 2. Centered Checkmark Explosion Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Explosión de éxito al confirmar",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Muestra un check animado con partículas en el centro al completar pulsaciones largas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = longPressBurstEnabled,
                    onCheckedChange = onToggleLongPressBurst,
                    modifier = Modifier.testTag("switch_long_press_burst")
                )
            }

            OutlinedButton(
                onClick = {
                    if (!longPressBurstEnabled) {
                        onToggleLongPressBurst(true)
                    }
                    onPreviewBurst()
                },
                shape = RoundedCornerShape(14.dp),
                colors = liquidGlassOutlinedButtonColors(
                    contentColor = Color(0xFF059669),
                    tintColor = Color(0xFF10B981)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .liquidGlassIfEnabled(
                        shape = RoundedCornerShape(14.dp),
                        tintColor = Color(0xFF10B981),
                        variant = LiquidGlassVariant.FROSTED,
                        elevation = 4.dp
                    )
                    .testTag("preview_success_burst_button")
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = Color(0xFF059669),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Probar explosión de éxito",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun BiometricSecurityConfigurationCard(
    isBiometricEnabled: Boolean,
    biometricFrequency: BiometricFrequencyMode,
    biometricCapability: BiometricCapabilityStatus,
    feedbackMessage: String?,
    onToggleBiometricEnabled: (Boolean) -> Unit,
    onSelectFrequency: (BiometricFrequencyMode) -> Unit,
    onTestBiometricUnlock: () -> Unit
) {
    var isExpanded by remember { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "biometric_chevron_rotation"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_biometric_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isExpanded) 1.5.dp else 1.dp,
            color = if (isExpanded) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isExpanded = !isExpanded }
                    .padding(18.dp)
                    .testTag("settings_biometric_header_toggle"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Fingerprint,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Desbloqueo Biométrico",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isBiometricEnabled) {
                            Text(
                                text = biometricFrequency.title,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Switch(
                        checked = isBiometricEnabled,
                        onCheckedChange = { enabled ->
                            onToggleBiometricEnabled(enabled)
                            if (enabled) isExpanded = true
                        },
                        modifier = Modifier.testTag("settings_biometric_enable_switch")
                    )
                    Icon(
                        imageVector = Icons.Default.ExpandMore,
                        contentDescription = if (isExpanded) "Ocultar" else "Mostrar",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(22.dp)
                            .rotate(chevronRotation)
                    )
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(
                    animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
                ) + fadeIn(animationSpec = tween(durationMillis = 200)),
                exit = shrinkVertically(
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                ) + fadeOut(animationSpec = tween(durationMillis = 160))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Face,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            val capabilityText = when (biometricCapability) {
                                BiometricCapabilityStatus.AVAILABLE ->
                                    "Huella digital / Reconocimiento facial listo"
                                BiometricCapabilityStatus.NONE_ENROLLED ->
                                    "Sin huella registrada en Android (respaldo activo)"
                                BiometricCapabilityStatus.NO_HARDWARE ->
                                    "Sin lector biométrico físico (respaldo activo)"
                                BiometricCapabilityStatus.UNAVAILABLE ->
                                    "Verificación de seguridad lista"
                            }
                            Text(
                                text = capabilityText,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (isBiometricEnabled) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Frecuencia de verificación",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        BiometricFrequencyMode.entries.forEach { mode ->
                            val isSelected = mode == biometricFrequency
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectFrequency(mode) }
                                    .testTag("biometric_freq_${mode.id}"),
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                },
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isSelected) {
                                            Icons.Default.RadioButtonChecked
                                        } else {
                                            Icons.Default.RadioButtonUnchecked
                                        },
                                        contentDescription = mode.title,
                                        tint = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = mode.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = mode.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = onTestBiometricUnlock,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_test_biometric_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Probar bloqueo ahora",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (!feedbackMessage.isNullOrBlank()) {
                        Text(
                            text = feedbackMessage,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WhatsAppAssistantConfigurationCard(
    isEnabled: Boolean,
    config: WhatsAppConnectionConfig,
    isNotificationListenerGranted: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onOpenAssistantPanel: () -> Unit,
    onOpenNotificationSettings: () -> Unit
) {
    var isExpanded by remember { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "whatsapp_chevron_rotation"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_whatsapp_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isExpanded) 1.5.dp else 1.dp,
            color = if (isExpanded) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isExpanded = !isExpanded }
                    .padding(18.dp)
                    .testTag("settings_whatsapp_header_toggle"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF25D366).copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_whatsapp),
                            contentDescription = null,
                            tint = Color.Unspecified,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = "Asistente de WhatsApp",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Switch(
                        checked = isEnabled,
                        onCheckedChange = { enabled ->
                            onToggleEnabled(enabled)
                            if (enabled) isExpanded = true
                        },
                        modifier = Modifier.testTag("settings_whatsapp_enable_switch")
                    )
                    Icon(
                        imageVector = Icons.Default.ExpandMore,
                        contentDescription = if (isExpanded) "Ocultar" else "Mostrar",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(22.dp)
                            .rotate(chevronRotation)
                    )
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(
                    animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
                ) + fadeIn(animationSpec = tween(durationMillis = 200)),
                exit = shrinkVertically(
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                ) + fadeOut(animationSpec = tween(durationMillis = 160))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SmartToy,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (isEnabled) "Estado: Activo" else "Estado: Desactivado",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "Remitente: ${config.personalSenderContactName} (${WhatsAppConnectionConfig.formatPhoneDisplay(config.personalSenderPhoneNumber)})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (isNotificationListenerGranted) {
                                    "Notificaciones: Conectadas"
                                } else {
                                    "Notificaciones: Permiso pendiente"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isNotificationListenerGranted) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.secondary
                                }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onOpenAssistantPanel,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_open_assistant_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Reglas",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (!isNotificationListenerGranted) {
                            OutlinedButton(
                                onClick = onOpenNotificationSettings,
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_whatsapp_permission_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.NotificationsActive,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Permiso",
                                    fontWeight = FontWeight.SemiBold,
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
}

@Composable
private fun PaymentPlanRemindersConfigurationCard(
    isEnabled: Boolean,
    leadHours: Int,
    feedbackMessage: String?,
    onToggleEnabled: (Boolean) -> Unit,
    onUpdateLeadHours: (Int) -> Unit,
    onTestReminder: () -> Unit
) {
    var isExpanded by remember { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "reminders_chevron_rotation"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_plan_reminders_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isExpanded) 1.5.dp else 1.dp,
            color = if (isExpanded) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isExpanded = !isExpanded }
                    .padding(18.dp)
                    .testTag("settings_reminders_header_toggle"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Recordatorios de Pagos",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isEnabled) {
                            Text(
                                text = PaymentPlanReminderManager.formatLeadTimeLabel(leadHours),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Switch(
                        checked = isEnabled,
                        onCheckedChange = { enabled ->
                            onToggleEnabled(enabled)
                            if (enabled) isExpanded = true
                        },
                        modifier = Modifier.testTag("settings_reminders_enable_switch")
                    )
                    Icon(
                        imageVector = Icons.Default.ExpandMore,
                        contentDescription = if (isExpanded) "Ocultar" else "Mostrar",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(22.dp)
                            .rotate(chevronRotation)
                    )
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(
                    animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
                ) + fadeIn(animationSpec = tween(durationMillis = 200)),
                exit = shrinkVertically(
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                ) + fadeOut(animationSpec = tween(durationMillis = 160))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Text(
                        text = "Anticipación del recordatorio",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PaymentPlanReminderManager.PRESET_REMINDER_HOURS.forEach { presetHours ->
                            val isSelected = leadHours == presetHours
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onUpdateLeadHours(presetHours) }
                                    .testTag("reminder_hours_chip_$presetHours"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                },
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "${presetHours}h",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1
                                    )
                                    Text(
                                        text = when (presetHours) {
                                            24 -> "1d"
                                            48 -> "2d"
                                            72 -> "3d"
                                            else -> "antes"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Personalizado",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = PaymentPlanReminderManager.formatLeadTimeLabel(leadHours),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    onClick = { if (leadHours > 1) onUpdateLeadHours(leadHours - 1) },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .size(36.dp)
                                        .testTag("reminder_hours_decrease_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Remove,
                                            contentDescription = "Disminuir 1 hora",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = "${leadHours}h",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                )

                                Surface(
                                    onClick = { if (leadHours < 168) onUpdateLeadHours(leadHours + 1) },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .size(36.dp)
                                        .testTag("reminder_hours_increase_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = "Aumentar 1 hora",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onTestReminder,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("test_reminder_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Probar notificación (${leadHours}h)",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (!feedbackMessage.isNullOrBlank()) {
                        Text(
                            text = feedbackMessage,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickCommandNotificationConfigurationCard(
    isEnabled: Boolean,
    selectedIconStyle: QuickCommandFloatingIconStyle,
    feedbackMessage: String?,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectIconStyle: (QuickCommandFloatingIconStyle) -> Unit,
    onShowNowInNotificationBar: () -> Unit
) {
    var isExpanded by remember { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "quick_cmd_bar_chevron_rotation"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_quick_command_bar_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isExpanded) 1.5.dp else 1.dp,
            color = if (isExpanded) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isExpanded = !isExpanded }
                    .padding(18.dp)
                    .testTag("settings_quick_command_bar_header_toggle"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FloatingCommandIconStylePreviewOrb(
                        style = selectedIconStyle,
                        modifier = Modifier.size(40.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Botón Flotante de Comandos",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Icono activo: ${selectedIconStyle.title}",
                            style = MaterialTheme.typography.labelSmall,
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
                    Switch(
                        checked = isEnabled,
                        onCheckedChange = { enabled ->
                            onToggleEnabled(enabled)
                            if (enabled) isExpanded = true
                        },
                        modifier = Modifier.testTag("settings_quick_command_bar_switch")
                    )
                    Icon(
                        imageVector = Icons.Default.ExpandMore,
                        contentDescription = if (isExpanded) "Ocultar" else "Mostrar",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(22.dp)
                            .rotate(chevronRotation)
                    )
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(
                    animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
                ) + fadeIn(animationSpec = tween(durationMillis = 200)),
                exit = shrinkVertically(
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                ) + fadeOut(animationSpec = tween(durationMillis = 160))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = if (isEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (isEnabled) {
                                        "Visible solo sobre otras aplicaciones"
                                    } else {
                                        "Estado: Desactivado"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "Mientras tengas esta aplicación abierta el icono flotante permanece oculto. Al salir a otra aplicación o a la pantalla de inicio, aparece automáticamente.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Selección de Iconos Flotantes
                    Text(
                        text = "Selecciona el diseño del icono flotante",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    val iconStyles = QuickCommandFloatingIconStyle.entries
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        iconStyles.chunked(2).forEach { rowStyles ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowStyles.forEach { styleOption ->
                                    val isSelected = styleOption == selectedIconStyle
                                    Surface(
                                        onClick = { onSelectIconStyle(styleOption) },
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                        },
                                        border = BorderStroke(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant
                                            }
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("floating_icon_style_${styleOption.id.lowercase()}")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            FloatingCommandIconStylePreviewOrb(
                                                style = styleOption,
                                                modifier = Modifier.size(36.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = styleOption.title,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = styleOption.subtitle,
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

                    OutlinedButton(
                        onClick = onShowNowInNotificationBar,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("settings_show_quick_command_bar_btn")
                    ) {
                        FloatingCommandIconStylePreviewOrb(
                            style = selectedIconStyle,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Restablecer posición del icono flotante",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (!feedbackMessage.isNullOrBlank()) {
                        Text(
                            text = feedbackMessage,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyReserveScopeConfigurationCard(
    selectedScope: DailyReserveScope,
    onSelectScope: (DailyReserveScope) -> Unit
) {
    var isExpanded by remember { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "daily_reserve_scope_chevron_rotation"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_daily_reserve_scope_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isExpanded) 1.5.dp else 1.dp,
            color = if (isExpanded) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clickable { isExpanded = !isExpanded }
                    .padding(18.dp)
                    .testTag("settings_daily_reserve_scope_header_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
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
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = "Cálculo de Total a apartar hoy",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = "Total a apartar hoy",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = selectedScope.badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ExpandMore,
                        contentDescription = if (isExpanded) "Ocultar opciones" else "Mostrar opciones",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(22.dp)
                            .rotate(chevronRotation)
                    )
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(
                    animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
                ) + fadeIn(animationSpec = tween(durationMillis = 200)),
                exit = shrinkVertically(
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                ) + fadeOut(animationSpec = tween(durationMillis = 160))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "Define qué semanas se suman en el indicador principal de Pagos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        DailyReserveScope.entries.forEach { scope ->
                            val isSelected = selectedScope == scope
                            Surface(
                                onClick = { onSelectScope(scope) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                },
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 52.dp)
                                    .testTag("settings_daily_reserve_scope_${scope.storageKey}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isSelected) {
                                            Icons.Default.RadioButtonChecked
                                        } else {
                                            Icons.Default.RadioButtonUnchecked
                                        },
                                        contentDescription = if (isSelected) "Seleccionado" else "No seleccionado",
                                        tint = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = scope.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = scope.description,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
private fun TrafficLightChartConfigurationCard(
    isEnabled: Boolean,
    onToggleEnabled: (Boolean) -> Unit
) {
    var isExpanded by remember { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "traffic_light_chevron_rotation"
    )
    val greenDot = Color(0xFF10B981)
    val amberDot = Color(0xFFF59E0B)
    val redDot = Color(0xFFEF4444)
    val neutralDot = MaterialTheme.colorScheme.outlineVariant

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_traffic_light_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isExpanded) 1.5.dp else 1.dp,
            color = if (isExpanded) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clickable { isExpanded = !isExpanded }
                    .padding(18.dp)
                    .testTag("settings_traffic_light_header_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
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
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Gráfica de semáforo",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = "Gráfica de semáforo",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isEnabled) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                    ) {
                        Text(
                            text = if (isEnabled) "Visible" else "Oculta",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isEnabled) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ExpandMore,
                        contentDescription = if (isExpanded) "Ocultar opciones" else "Mostrar opciones",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(22.dp)
                            .rotate(chevronRotation)
                    )
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(
                    animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
                ) + fadeIn(animationSpec = tween(durationMillis = 200)),
                exit = shrinkVertically(
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                ) + fadeOut(animationSpec = tween(durationMillis = 160))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isEnabled) {
                                "Visible en las tarjetas y detalle de Pagos"
                            } else {
                                "Oculta para tarjetas más compactas"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = isEnabled,
                            onCheckedChange = onToggleEnabled,
                            modifier = Modifier.testTag("settings_traffic_light_chart_switch")
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Indicadores diarios (L–S)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val previewDots = listOf(
                                    "L" to greenDot,
                                    "M" to greenDot,
                                    "M" to redDot,
                                    "J" to greenDot,
                                    "V" to amberDot,
                                    "S" to neutralDot
                                )
                                previewDots.forEach { (day, dotColor) ->
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = day,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                                                alpha = if (isEnabled) 0.9f else 0.4f
                                            )
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    dotColor.copy(alpha = if (isEnabled) 1f else 0.32f)
                                                )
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
private fun TaxiFareConfigurationCard(
    taxiFare: Double,
    onUpdateTaxiFare: (Double) -> Unit
) {
    var isExpanded by remember { mutableStateOf(false) }
    var customFareText by remember(taxiFare) {
        mutableStateOf(
            if (taxiFare % 1.0 == 0.0) taxiFare.toLong().toString() else taxiFare.toString()
        )
    }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "taxi_chevron_rotation"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_taxi_fare_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isExpanded) 1.5.dp else 1.dp,
            color = if (isExpanded) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isExpanded = !isExpanded }
                    .padding(18.dp)
                    .testTag("settings_taxi_fare_header_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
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
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocalTaxi,
                            contentDescription = "Tarifa de Taxi",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = "Tarifa de Taxi",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "$${LedgerViewModel.formatAmount(taxiFare)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .testTag("settings_taxi_fare_badge")
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ExpandMore,
                        contentDescription = if (isExpanded) "Ocultar" else "Mostrar",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(22.dp)
                            .rotate(chevronRotation)
                    )
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(
                    animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
                ) + fadeIn(animationSpec = tween(durationMillis = 200)),
                exit = shrinkVertically(
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                ) + fadeOut(animationSpec = tween(durationMillis = 160))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable { onUpdateTaxiFare((taxiFare - 5.0).coerceAtLeast(1.0)) }
                                .testTag("settings_taxi_minus_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Remove, contentDescription = "Restar 5")
                            }
                        }

                        OutlinedTextField(
                            value = customFareText,
                            onValueChange = { raw ->
                                customFareText = raw.filter { it.isDigit() || it == '.' }
                            },
                            label = { Text("Monto ($)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            textStyle = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_taxi_fare_input")
                        )

                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable { onUpdateTaxiFare((taxiFare + 5.0).coerceAtMost(5000.0)) }
                                .testTag("settings_taxi_plus_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.Add,
                                    contentDescription = "Sumar 5",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }

                        Button(
                            onClick = {
                                val parsed = customFareText.toDoubleOrNull()
                                if (parsed != null && parsed > 0.0) {
                                    onUpdateTaxiFare(parsed)
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("settings_taxi_apply_btn")
                        ) {
                            Text("Aplicar", fontWeight = FontWeight.Bold)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(20.0, 25.0, 30.0, 35.0, 40.0).forEach { preset ->
                            val selected = kotlin.math.abs(taxiFare - preset) < 0.01
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onUpdateTaxiFare(preset) }
                                    .testTag("settings_taxi_preset_${preset.toInt()}")
                            ) {
                                Text(
                                    text = "$${preset.toInt()}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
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
private fun StopwatchConfigurationCard(
    config: StopwatchAppearanceConfig,
    onUpdateConfig: (StopwatchAppearanceConfig) -> Unit,
    onResetConfig: () -> Unit
) {
    var isExpanded by remember { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "stopwatch_chevron_rotation"
    )
    val preset = config.colorPreset

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_stopwatch_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isExpanded) 1.5.dp else 1.dp,
            color = if (isExpanded) {
                preset.borderColor.copy(alpha = 0.7f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isExpanded = !isExpanded }
                    .padding(18.dp)
                    .testTag("settings_stopwatch_header_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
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
                            .background(preset.primaryColor.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Timer,
                            contentDescription = "Cronómetro",
                            tint = preset.primaryColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = "Cronómetro",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = preset.primaryColor.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = "${config.scalePercent}%",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = preset.primaryColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ExpandMore,
                        contentDescription = if (isExpanded) "Ocultar" else "Mostrar",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(22.dp)
                            .rotate(chevronRotation)
                    )
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(
                    animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
                ) + fadeIn(animationSpec = tween(durationMillis = 200)),
                exit = shrinkVertically(
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                ) + fadeOut(animationSpec = tween(durationMillis = 160))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Live Mini Preview Pill
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        val previewScale = config.scaleFactor.coerceIn(0.80f, 1.25f)
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = preset.trackColor.copy(alpha = config.backgroundAlpha),
                            border = if (config.showBorder) BorderStroke(1.5.dp, preset.borderColor) else null,
                            modifier = Modifier
                                .fillMaxWidth((0.76f * previewScale).coerceIn(0.62f, 1f))
                                .height((42f * previewScale).dp)
                        ) {
                            Box(contentAlignment = Alignment.CenterStart) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.58f)
                                        .height((42f * previewScale).dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(preset.deepColor, preset.secondaryColor, preset.primaryColor)
                                            )
                                        )
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.LocalFireDepartment,
                                            contentDescription = null,
                                            tint = preset.sparkColor,
                                            modifier = Modifier.size((18f * previewScale).dp)
                                        )
                                        Text(
                                            text = "06:45",
                                            fontFamily = config.fontOption.composeFontFamily,
                                            fontWeight = if (config.isBold) FontWeight.ExtraBold else FontWeight.Medium,
                                            fontSize = (16f * previewScale).sp,
                                            color = preset.textColor
                                        )
                                        Text(
                                            text = "/15:00",
                                            fontFamily = config.fontOption.composeFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = (10f * previewScale).sp,
                                            color = preset.textColor.copy(alpha = 0.78f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Size (80% - 135%)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Tamaño",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${config.scalePercent}%",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        onUpdateConfig(config.copy(scalePercent = (config.scalePercent - 5).coerceIn(80, 135)))
                                    }
                                    .testTag("settings_stopwatch_size_minus")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Remove, contentDescription = "Reducir", modifier = Modifier.size(16.dp))
                                }
                            }
                            Slider(
                                value = config.scalePercent.toFloat(),
                                onValueChange = { value ->
                                    onUpdateConfig(config.copy(scalePercent = value.roundToInt().coerceIn(80, 135)))
                                },
                                valueRange = 80f..135f,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_stopwatch_size_slider")
                            )
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        onUpdateConfig(config.copy(scalePercent = (config.scalePercent + 5).coerceIn(80, 135)))
                                    }
                                    .testTag("settings_stopwatch_size_plus")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Add, contentDescription = "Ampliar", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    // Typography (6 fonts in 2-col grid)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Tipografía",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        val fontRows = ProductionTableFontOption.entries.chunked(2)
                        fontRows.forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { fontOpt ->
                                    val selected = config.fontOption == fontOpt
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                        },
                                        border = BorderStroke(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onUpdateConfig(config.copy(fontOption = fontOpt)) }
                                            .testTag("settings_stopwatch_font_${fontOpt.id}")
                                    ) {
                                        Text(
                                            text = fontOpt.displayName,
                                            fontFamily = fontOpt.composeFontFamily,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Color Presets
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Color",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        val colorRows = StopwatchColorPreset.entries.chunked(3)
                        colorRows.forEach { triple ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                triple.forEach { colorOpt ->
                                    val selected = config.colorPreset == colorOpt
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = colorOpt.trackColor,
                                        border = BorderStroke(
                                            width = if (selected) 2.dp else 1.dp,
                                            color = if (selected) colorOpt.sparkColor else colorOpt.borderColor.copy(alpha = 0.45f)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onUpdateConfig(config.copy(colorPreset = colorOpt)) }
                                            .testTag("settings_stopwatch_color_${colorOpt.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(12.dp)
                                                    .clip(CircleShape)
                                                    .background(colorOpt.primaryColor)
                                            )
                                            Text(
                                                text = colorOpt.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Style & Opacity
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = config.isBold,
                            onClick = { onUpdateConfig(config.copy(isBold = !config.isBold)) },
                            label = { Text("Negrita", fontWeight = FontWeight.Bold) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_stopwatch_bold_chip")
                        )
                        FilterChip(
                            selected = config.showFireEffect,
                            onClick = { onUpdateConfig(config.copy(showFireEffect = !config.showFireEffect)) },
                            label = { Text("Fuego", fontWeight = FontWeight.Bold) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_stopwatch_fire_chip")
                        )
                        FilterChip(
                            selected = config.showBorder,
                            onClick = { onUpdateConfig(config.copy(showBorder = !config.showBorder)) },
                            label = { Text("Borde", fontWeight = FontWeight.Bold) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_stopwatch_border_chip")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Opacidad",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Slider(
                            value = config.backgroundAlpha,
                            onValueChange = { alphaVal ->
                                onUpdateConfig(config.copy(backgroundAlpha = alphaVal.coerceIn(0.55f, 1.0f)))
                            },
                            valueRange = 0.55f..1.0f,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_stopwatch_alpha_slider")
                        )
                        Text(
                            text = "${(config.backgroundAlpha * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedButton(
                        onClick = onResetConfig,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("settings_stopwatch_reset_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Restablecer",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Restablecer", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpenseWhatsAppConfigurationCard(
    phone: String,
    includePriorDebt: Boolean,
    surplusMemoryEnabled: Boolean,
    savedSurplusAmount: Double,
    onSavePhone: (String) -> Unit,
    onToggleIncludePriorDebt: (Boolean) -> Unit,
    onToggleSurplusMemory: (Boolean) -> Unit,
    onClearSavedSurplus: () -> Unit
) {
    var isExpanded by remember { mutableStateOf(false) }
    var phoneInput by remember(phone) { mutableStateOf(phone) }
    var justSaved by remember { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "expense_wa_chevron_rotation"
    )
    val whatsAppGreen = Color(0xFF16A34A)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_expense_whatsapp_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isExpanded) 1.5.dp else 1.dp,
            color = if (isExpanded) {
                whatsAppGreen.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isExpanded = !isExpanded }
                    .padding(18.dp)
                    .testTag("settings_expense_whatsapp_header_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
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
                            .background(Color(0xFF25D366).copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_whatsapp),
                            contentDescription = "Enviar gastos",
                            tint = Color.Unspecified,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = "Enviar gastos",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF25D366).copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = phone,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = whatsAppGreen,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .testTag("settings_expense_whatsapp_badge")
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ExpandMore,
                        contentDescription = if (isExpanded) "Ocultar" else "Mostrar",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(22.dp)
                            .rotate(chevronRotation)
                    )
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(
                    animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
                ) + fadeIn(animationSpec = tween(durationMillis = 200)),
                exit = shrinkVertically(
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                ) + fadeOut(animationSpec = tween(durationMillis = 160))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = phoneInput,
                            onValueChange = { raw ->
                                phoneInput = raw.filter { it.isDigit() || it == '+' || it == ' ' }
                                justSaved = false
                            },
                            label = { Text("WhatsApp") },
                            placeholder = { Text(AppOperationalPreferences.DEFAULT_EXPENSE_WHATSAPP_PHONE) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            textStyle = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_expense_whatsapp_input")
                        )

                        Button(
                            onClick = {
                                val cleaned = phoneInput.trim().replace(" ", "")
                                val target = cleaned.ifBlank {
                                    AppOperationalPreferences.DEFAULT_EXPENSE_WHATSAPP_PHONE
                                }
                                phoneInput = target
                                onSavePhone(target)
                                justSaved = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("settings_expense_whatsapp_save_btn")
                        ) {
                            Text(
                                text = if (justSaved) "Guardado" else "Guardar",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (phone != AppOperationalPreferences.DEFAULT_EXPENSE_WHATSAPP_PHONE) {
                        TextButton(
                            onClick = {
                                phoneInput = AppOperationalPreferences.DEFAULT_EXPENSE_WHATSAPP_PHONE
                                onSavePhone(AppOperationalPreferences.DEFAULT_EXPENSE_WHATSAPP_PHONE)
                                justSaved = true
                            },
                            modifier = Modifier
                                .align(Alignment.End)
                                .testTag("settings_expense_whatsapp_reset_btn")
                        ) {
                            Text("Restablecer predeterminado")
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onToggleIncludePriorDebt(!includePriorDebt) }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Compartir deuda anterior",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = includePriorDebt,
                            onCheckedChange = onToggleIncludePriorDebt,
                            modifier = Modifier.testTag("settings_expense_whatsapp_prior_debt_switch")
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onToggleSurplusMemory(!surplusMemoryEnabled) }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Recordar y descontar sobrante",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Guarda el sobrante de un pago para descontarlo en el siguiente",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = surplusMemoryEnabled,
                            onCheckedChange = onToggleSurplusMemory,
                            modifier = Modifier.testTag("settings_expense_whatsapp_surplus_memory_switch")
                        )
                    }

                    if (savedSurplusAmount > 0.009) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF16A34A).copy(alpha = 0.10f),
                            border = BorderStroke(1.dp, Color(0xFF16A34A).copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Sobrante guardado: $${LedgerViewModel.formatAmount(savedSurplusAmount)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = whatsAppGreen,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = onClearSavedSurplus,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_expense_whatsapp_clear_surplus_btn")
                                ) {
                                    Text(
                                        text = "Limpiar",
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.error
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


