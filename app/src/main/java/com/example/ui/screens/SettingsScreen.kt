package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.LocalTaxi
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.example.ui.components.VoiceExpenseSettingsCard
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.viewmodel.LedgerViewModel

@Composable
fun SettingsScreen(
    userDisplayName: String,
    isWhatsAppAssistantEnabled: Boolean,
    onToggleWhatsAppAssistant: (Boolean) -> Unit,
    onOpenWhatsAppAssistantPanel: () -> Unit,
    onLockAppNow: () -> Unit,
    onRequestSignOut: () -> Unit = {},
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
    val longPressBurstEnabled by AppOperationalPreferences.longPressBurstEnabledFlow.collectAsState()
    val aguinaldoWeeklyPercent by AppOperationalPreferences.aguinaldoWeeklyPercentFlow.collectAsState()
    var showAguinaldoPercentDialog by remember { mutableStateOf(false) }
    var voiceLauncherAliasEnabled by remember {
        mutableStateOf(VoiceExpenseLauncherHelper.isVoiceLauncherAliasEnabled(context))
    }
    var voiceSettingsFeedback by remember { mutableStateOf<String?>(null) }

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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // ── HERRAMIENTAS Y OPERACIÓN ──
        item(key = "header_operations") {
            SettingsSectionLabel(title = "Herramientas y operación")
        }

        item(key = "settings_stopwatch_section") {
            StopwatchConfigurationSection(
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

        item(key = "settings_daily_reserve_scope_section") {
            DailyReserveScopeSettingsSection(
                selectedScope = dailyReserveScope,
                onSelectScope = { scope ->
                    PaymentPlanPreferences.setDailyReserveScope(context, scope)
                }
            )
        }

        item(key = "settings_traffic_light_section") {
            TrafficLightSettingsSection(
                isEnabled = showTrafficLightChart,
                onToggleEnabled = { enabled ->
                    PaymentPlanPreferences.setTrafficLightChartEnabled(context, enabled)
                }
            )
        }

        item(key = "settings_taxi_fare_section") {
            TaxiFareSettingsSection(
                taxiFare = taxiFare,
                onUpdateTaxiFare = { newFare ->
                    AppOperationalPreferences.setTaxiFare(context, newFare)
                }
            )
        }

        item(key = "settings_aguinaldo_percent_section") {
            AguinaldoPercentSettingsSection(
                currentPercent = aguinaldoWeeklyPercent,
                onSelectPercent = { newPct ->
                    AppOperationalPreferences.setAguinaldoWeeklyPercent(context, newPct)
                },
                onOpenCustomDialog = { showAguinaldoPercentDialog = true }
            )
            if (showAguinaldoPercentDialog) {
                AguinaldoPercentageSettingsDialog(
                    currentPercent = aguinaldoWeeklyPercent,
                    onDismiss = { showAguinaldoPercentDialog = false },
                    onSavePercent = { newPct ->
                        AppOperationalPreferences.setAguinaldoWeeklyPercent(context, newPct)
                        showAguinaldoPercentDialog = false
                    }
                )
            }
        }

        item(key = "settings_visual_effects_section") {
            VisualEffectsSettingsSection(
                longPressBurstEnabled = longPressBurstEnabled,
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

        // ── ASISTENTES Y NOTIFICACIONES ──
        item(key = "header_assistants") {
            SettingsSectionLabel(title = "Asistentes y notificaciones")
        }

        item(key = "settings_plan_reminders_section") {
            PaymentPlanRemindersSettingsSection(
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
                        "Recordatorios desactivados."
                    }
                },
                onUpdateLeadHours = { newHours ->
                    val clamped = newHours.coerceIn(1, 168)
                    reminderLeadHours = clamped
                    PaymentPlanReminderManager.setReminderLeadHours(context, clamped)
                    onReminderSettingsChanged()
                    reminderFeedbackMessage = "Anticipación ajustada: ${PaymentPlanReminderManager.formatLeadTimeLabel(clamped)}."
                },
                onTestReminder = {
                    PaymentPlanReminderManager.triggerTestReminder(context)
                    reminderFeedbackMessage = "Notificación de prueba enviada (${reminderLeadHours}h antes)."
                }
            )
        }

        item(key = "settings_expense_whatsapp_section") {
            ExpenseWhatsAppSettingsSection(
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

        item(key = "settings_whatsapp_section") {
            WhatsAppAssistantSettingsSection(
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

        item(key = "settings_quick_command_bar_section") {
            QuickCommandSettingsSection(
                isEnabled = quickCommandBarEnabled,
                selectedIconStyle = selectedFloatingIconStyle,
                feedbackMessage = quickCommandFeedbackMessage,
                onToggleEnabled = { enabled ->
                    QuickCommandNotificationManager.setEnabled(context, enabled)
                    if (enabled) {
                        if (!QuickCommandNotificationManager.canDrawSystemOverlay(context)) {
                            QuickCommandNotificationManager.requestSystemOverlayPermission(context)
                            quickCommandFeedbackMessage = "Autoriza 'Mostrar sobre otras apps' para usarlo fuera de la app."
                        } else {
                            quickCommandFeedbackMessage = "Activo: aparecerá sobre otras apps al salir."
                        }
                    } else {
                        quickCommandFeedbackMessage = "Botón flotante desactivado."
                    }
                },
                onSelectIconStyle = { newStyle ->
                    QuickCommandNotificationManager.setSelectedIconStyle(context, newStyle)
                    quickCommandFeedbackMessage = "Icono cambiado a: ${newStyle.title}."
                },
                onResetPosition = {
                    if (!QuickCommandNotificationManager.canDrawSystemOverlay(context)) {
                        QuickCommandNotificationManager.setEnabled(context, true)
                        QuickCommandNotificationManager.requestSystemOverlayPermission(context)
                        quickCommandFeedbackMessage = "Autoriza el permiso de superposición para flotar sobre otras apps."
                    } else {
                        QuickCommandNotificationManager.resetFloatingPosition(context)
                        QuickCommandNotificationManager.setEnabled(context, true)
                        quickCommandFeedbackMessage = "Posición restablecida."
                    }
                }
            )
        }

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
                        "Modo Auto activo: solo se activa conectado a Android Auto."
                    } else {
                        "Modo Auto desactivado."
                    }
                },
                onToggleAutoSave = { enabled ->
                    AppOperationalPreferences.setVoiceAutoSaveEnabled(context, enabled)
                    voiceSettingsFeedback = if (enabled) {
                        "Guardado automático manos libres activado."
                    } else {
                        "Se pedirá confirmar antes de guardar."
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
                            "Acceso 'Gasto por Voz' activado en el menú de apps."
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
                        "Solicitud enviada para fijar 'Gasto por Voz' en tu inicio."
                    } else {
                        "Mantén presionado el ícono de FinFlow en tu inicio para arrastrar 'Gasto por Voz'."
                    }
                }
            )
        }

        // ── SEGURIDAD Y CUENTA ──
        item(key = "header_security_account") {
            SettingsSectionLabel(title = "Seguridad y cuenta")
        }

        item(key = "settings_biometrics_section") {
            BiometricSecuritySettingsSection(
                isBiometricEnabled = isBiometricEnabled,
                biometricFrequency = biometricFrequency,
                biometricCapability = biometricCapability,
                feedbackMessage = biometricFeedbackMessage,
                onToggleBiometricEnabled = { enabled ->
                    isBiometricEnabled = enabled
                    BiometricAuthManager.setBiometricLockEnabled(context, enabled)
                    if (enabled) {
                        BiometricAuthManager.recordSuccessfulUnlockToday(context)
                        biometricFeedbackMessage = "Desbloqueo activado (${biometricFrequency.title.lowercase()})."
                    } else {
                        biometricFeedbackMessage = "Desbloqueo biométrico desactivado."
                    }
                },
                onSelectFrequency = { mode ->
                    biometricFrequency = mode
                    BiometricAuthManager.setBiometricFrequencyMode(context, mode)
                    biometricFeedbackMessage = "Frecuencia actualizada: ${mode.title}."
                },
                onTestBiometricUnlock = onLockAppNow
            )
        }

        item(key = "settings_account_sign_out_section") {
            AccountSignOutCard(
                userDisplayName = userDisplayName,
                onRequestSignOut = onRequestSignOut
            )
        }
    }
}

@Composable
private fun DailyReserveScopeSettingsSection(
    selectedScope: DailyReserveScope,
    onSelectScope: (DailyReserveScope) -> Unit
) {
    SettingsAccordionCard(
        title = "Total a apartar hoy",
        subtitle = selectedScope.badgeLabel,
        iconVector = Icons.Default.Schedule,
        cardTestTag = "settings_daily_reserve_scope_card",
        headerTestTag = "settings_daily_reserve_scope_header_toggle"
    ) {
        Text(
            text = "Define qué semanas se suman en el indicador principal de Pagos.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        SettingsDropdownSelector(
            label = "Alcance del cálculo",
            selectedItem = selectedScope,
            items = DailyReserveScope.entries,
            itemLabel = { it.title },
            itemSubtitle = { it.description },
            onItemSelected = onSelectScope,
            anchorTestTag = "settings_daily_reserve_scope_dropdown",
            itemTestTagPrefix = "settings_daily_reserve_scope",
            itemId = { it.storageKey }
        )
    }
}

@Composable
private fun TrafficLightSettingsSection(
    isEnabled: Boolean,
    onToggleEnabled: (Boolean) -> Unit
) {
    val greenDot = Color(0xFF10B981)
    val amberDot = Color(0xFFF59E0B)
    val redDot = Color(0xFFEF4444)
    val neutralDot = MaterialTheme.colorScheme.outlineVariant

    SettingsAccordionCard(
        title = "Gráfica de semáforo",
        subtitle = if (isEnabled) "Visible en Pagos" else "Oculta",
        iconVector = Icons.Default.Tune,
        headerSwitchChecked = isEnabled,
        onHeaderSwitchChange = onToggleEnabled,
        headerSwitchTag = "settings_traffic_light_chart_switch",
        cardTestTag = "settings_traffic_light_card",
        headerTestTag = "settings_traffic_light_header_toggle"
    ) {
        Text(
            text = if (isEnabled) {
                "Muestra los indicadores diarios (L–S) en tarjetas y detalle de Pagos."
            } else {
                "Oculta los indicadores diarios para tarjetas más compactas."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Vista previa (L–S)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(
                        "L" to greenDot,
                        "M" to greenDot,
                        "M" to redDot,
                        "J" to greenDot,
                        "V" to amberDot,
                        "S" to neutralDot
                    ).forEach { (day, dotColor) ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = day,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                                    alpha = if (isEnabled) 0.9f else 0.4f
                                )
                            )
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(dotColor.copy(alpha = if (isEnabled) 0.9f else 0.3f))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TaxiFareSettingsSection(
    taxiFare: Double,
    onUpdateTaxiFare: (Double) -> Unit
) {
    var customFareText by remember(taxiFare) {
        mutableStateOf(
            if (taxiFare % 1.0 == 0.0) taxiFare.toLong().toString() else taxiFare.toString()
        )
    }
    val presetFares = remember { listOf(20.0, 25.0, 30.0, 35.0, 40.0) }
    val selectedPreset = presetFares.firstOrNull { kotlin.math.abs(it - taxiFare) < 0.01 } ?: taxiFare
    val dropdownOptions = remember(taxiFare) {
        (presetFares + taxiFare).distinctBy { (it * 100).toLong() }.sorted()
    }

    SettingsAccordionCard(
        title = "Tarifa de Taxi",
        subtitle = "Colonia POS",
        trailingSummary = "$${LedgerViewModel.formatAmount(taxiFare)}",
        iconVector = Icons.Default.LocalTaxi,
        cardTestTag = "settings_taxi_fare_card",
        headerTestTag = "settings_taxi_fare_header_toggle"
    ) {
        SettingsDropdownSelector(
            label = "Tarifa rápida",
            selectedItem = selectedPreset,
            items = dropdownOptions,
            itemLabel = { "$${LedgerViewModel.formatAmount(it)}" },
            itemFontFamily = { JetBrainsMonoFamily },
            onItemSelected = onUpdateTaxiFare,
            anchorTestTag = "settings_taxi_fare_dropdown",
            itemTestTagPrefix = "settings_taxi_preset",
            itemId = { it.toInt().toString() }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SettingsStepperIconButton(
                icon = Icons.Default.Remove,
                contentDescription = "Restar 5",
                onClick = { onUpdateTaxiFare((taxiFare - 5.0).coerceAtLeast(1.0)) },
                testTag = "settings_taxi_minus_btn"
            )
            OutlinedTextField(
                value = customFareText,
                onValueChange = { raw ->
                    customFareText = raw.filter { it.isDigit() || it == '.' }
                },
                label = { Text("Monto ($)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.SemiBold
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("settings_taxi_fare_input")
            )
            SettingsStepperIconButton(
                icon = Icons.Default.Add,
                contentDescription = "Sumar 5",
                onClick = { onUpdateTaxiFare((taxiFare + 5.0).coerceAtMost(5000.0)) },
                testTag = "settings_taxi_plus_btn"
            )
            OutlinedButton(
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
                Text("Aplicar", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun AguinaldoPercentSettingsSection(
    currentPercent: Double,
    onSelectPercent: (Double) -> Unit,
    onOpenCustomDialog: () -> Unit
) {
    val pctLabel = if (currentPercent % 1.0 == 0.0) "${currentPercent.toInt()}%" else "$currentPercent%"
    val presetPercentages = remember(currentPercent) {
        (listOf(5.0, 8.0, 10.0, 12.0, 15.0, 20.0) + currentPercent)
            .distinctBy { (it * 10).toInt() }
            .sorted()
    }

    SettingsAccordionCard(
        title = "Porcentaje de Aguinaldo",
        subtitle = "Aporte semanal sobre salario",
        trailingSummary = pctLabel,
        iconVector = Icons.Default.CardGiftcard,
        cardTestTag = "settings_aguinaldo_percent_card",
        headerTestTag = "settings_aguinaldo_percent_header_toggle"
    ) {
        SettingsDropdownSelector(
            label = "Porcentaje semanal",
            selectedItem = currentPercent,
            items = presetPercentages,
            itemLabel = { pct -> if (pct % 1.0 == 0.0) "${pct.toInt()}%" else "$pct%" },
            itemFontFamily = { JetBrainsMonoFamily },
            onItemSelected = onSelectPercent,
            anchorTestTag = "settings_aguinaldo_percent_dropdown",
            itemTestTagPrefix = "settings_aguinaldo_pct",
            itemId = { it.toString().replace(".", "_") }
        )

        OutlinedButton(
            onClick = onOpenCustomDialog,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("settings_aguinaldo_custom_btn")
        ) {
            Text("Definir porcentaje personalizado", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun VisualEffectsSettingsSection(
    longPressBurstEnabled: Boolean,
    onToggleLongPressBurst: (Boolean) -> Unit,
    onPreviewBurst: () -> Unit
) {
    SettingsAccordionCard(
        title = "Animación de Confirmación",
        subtitle = if (longPressBurstEnabled) "Activa al confirmar" else "Desactivada",
        iconVector = Icons.Default.AutoAwesome,
        headerSwitchChecked = longPressBurstEnabled,
        onHeaderSwitchChange = onToggleLongPressBurst,
        headerSwitchTag = "switch_long_press_burst",
        cardTestTag = "settings_visual_effects_card",
        headerTestTag = "settings_visual_effects_header_toggle"
    ) {
        Text(
            text = "Muestra una confirmación visual animada en el centro al completar pulsaciones largas.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedButton(
            onClick = {
                if (!longPressBurstEnabled) onToggleLongPressBurst(true)
                onPreviewBurst()
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("preview_success_burst_button")
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Probar animación", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun PaymentPlanRemindersSettingsSection(
    isEnabled: Boolean,
    leadHours: Int,
    feedbackMessage: String?,
    onToggleEnabled: (Boolean) -> Unit,
    onUpdateLeadHours: (Int) -> Unit,
    onTestReminder: () -> Unit
) {
    val presetHourOptions = remember(leadHours) {
        (PaymentPlanReminderManager.PRESET_REMINDER_HOURS + leadHours).distinct().sorted()
    }

    SettingsAccordionCard(
        title = "Recordatorios de Pagos",
        subtitle = if (isEnabled) PaymentPlanReminderManager.formatLeadTimeLabel(leadHours) else "Desactivados",
        iconVector = Icons.Default.NotificationsActive,
        headerSwitchChecked = isEnabled,
        onHeaderSwitchChange = onToggleEnabled,
        headerSwitchTag = "settings_reminders_enable_switch",
        cardTestTag = "settings_plan_reminders_card",
        headerTestTag = "settings_reminders_header_toggle"
    ) {
        SettingsDropdownSelector(
            label = "Anticipación del recordatorio",
            selectedItem = leadHours,
            items = presetHourOptions,
            itemLabel = { h -> PaymentPlanReminderManager.formatLeadTimeLabel(h) },
            onItemSelected = onUpdateLeadHours,
            anchorTestTag = "settings_reminders_lead_dropdown",
            itemTestTagPrefix = "reminder_hours_chip",
            itemId = { it.toString() }
        )

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Ajuste fino (horas)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = PaymentPlanReminderManager.formatLeadTimeLabel(leadHours),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    SettingsStepperIconButton(
                        icon = Icons.Default.Remove,
                        contentDescription = "Disminuir 1 hora",
                        onClick = { if (leadHours > 1) onUpdateLeadHours(leadHours - 1) },
                        testTag = "reminder_hours_decrease_button"
                    )
                    Text(
                        text = "${leadHours}h",
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    SettingsStepperIconButton(
                        icon = Icons.Default.Add,
                        contentDescription = "Aumentar 1 hora",
                        onClick = { if (leadHours < 168) onUpdateLeadHours(leadHours + 1) },
                        testTag = "reminder_hours_increase_button"
                    )
                }
            }
        }

        OutlinedButton(
            onClick = onTestReminder,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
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
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (!feedbackMessage.isNullOrBlank()) {
            Text(
                text = feedbackMessage,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ExpenseWhatsAppSettingsSection(
    phone: String,
    includePriorDebt: Boolean,
    surplusMemoryEnabled: Boolean,
    savedSurplusAmount: Double,
    onSavePhone: (String) -> Unit,
    onToggleIncludePriorDebt: (Boolean) -> Unit,
    onToggleSurplusMemory: (Boolean) -> Unit,
    onClearSavedSurplus: () -> Unit
) {
    var phoneInput by remember(phone) { mutableStateOf(phone) }
    var justSaved by remember { mutableStateOf(false) }

    SettingsAccordionCard(
        title = "Enviar gastos",
        subtitle = phone,
        leadingIcon = {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_whatsapp),
                    contentDescription = "Enviar gastos",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }
        },
        cardTestTag = "settings_expense_whatsapp_card",
        headerTestTag = "settings_expense_whatsapp_header_toggle"
    ) {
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
                label = { Text("WhatsApp destino") },
                placeholder = { Text(AppOperationalPreferences.DEFAULT_EXPENSE_WHATSAPP_PHONE) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.SemiBold
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("settings_expense_whatsapp_input")
            )

            OutlinedButton(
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
                    fontWeight = FontWeight.SemiBold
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
                Text("Restablecer número predeterminado")
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

        SettingsSwitchRow(
            title = "Compartir deuda anterior",
            checked = includePriorDebt,
            onCheckedChange = onToggleIncludePriorDebt,
            switchTestTag = "settings_expense_whatsapp_prior_debt_switch"
        )

        SettingsSwitchRow(
            title = "Recordar y descontar sobrante",
            subtitle = "Guarda el sobrante de un pago para descontarlo en el siguiente.",
            checked = surplusMemoryEnabled,
            onCheckedChange = onToggleSurplusMemory,
            switchTestTag = "settings_expense_whatsapp_surplus_memory_switch"
        )

        if (savedSurplusAmount > 0.009) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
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
                        color = MaterialTheme.colorScheme.onSurface,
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
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WhatsAppAssistantSettingsSection(
    isEnabled: Boolean,
    config: WhatsAppConnectionConfig,
    isNotificationListenerGranted: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onOpenAssistantPanel: () -> Unit,
    onOpenNotificationSettings: () -> Unit
) {
    SettingsAccordionCard(
        title = "Asistente de WhatsApp",
        subtitle = if (isEnabled) "Activo" else "Desactivado",
        leadingIcon = {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_whatsapp),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }
        },
        headerSwitchChecked = isEnabled,
        onHeaderSwitchChange = onToggleEnabled,
        headerSwitchTag = "settings_whatsapp_enable_switch",
        cardTestTag = "settings_whatsapp_card",
        headerTestTag = "settings_whatsapp_header_toggle"
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Remitente: ${config.personalSenderContactName} (${WhatsAppConnectionConfig.formatPhoneDisplay(config.personalSenderPhoneNumber)})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (isNotificationListenerGranted) {
                        "Notificaciones: Conectadas"
                    } else {
                        "Notificaciones: Permiso pendiente"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onOpenAssistantPanel,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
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
                Text("Reglas", fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            if (!isNotificationListenerGranted) {
                OutlinedButton(
                    onClick = onOpenNotificationSettings,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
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
                    Text("Permiso", fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun QuickCommandSettingsSection(
    isEnabled: Boolean,
    selectedIconStyle: QuickCommandFloatingIconStyle,
    feedbackMessage: String?,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectIconStyle: (QuickCommandFloatingIconStyle) -> Unit,
    onResetPosition: () -> Unit
) {
    SettingsAccordionCard(
        title = "Botón Flotante",
        subtitle = "Icono: ${selectedIconStyle.title}",
        leadingIcon = {
            FloatingCommandIconStylePreviewOrb(
                style = selectedIconStyle,
                modifier = Modifier.size(34.dp)
            )
        },
        headerSwitchChecked = isEnabled,
        onHeaderSwitchChange = onToggleEnabled,
        headerSwitchTag = "settings_quick_command_bar_switch",
        cardTestTag = "settings_quick_command_bar_card",
        headerTestTag = "settings_quick_command_bar_header_toggle"
    ) {
        Text(
            text = "Se oculta dentro de FinFlow y aparece automáticamente al salir a otras aplicaciones.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SettingsDropdownSelector(
            label = "Diseño del ícono flotante",
            selectedItem = selectedIconStyle,
            items = QuickCommandFloatingIconStyle.entries,
            itemLabel = { it.title },
            itemSubtitle = { it.subtitle },
            leadingItemContent = { styleOption ->
                FloatingCommandIconStylePreviewOrb(
                    style = styleOption,
                    modifier = Modifier.size(24.dp)
                )
            },
            onItemSelected = onSelectIconStyle,
            anchorTestTag = "settings_floating_icon_style_dropdown",
            itemTestTagPrefix = "floating_icon_style",
            itemId = { it.id.lowercase() }
        )

        OutlinedButton(
            onClick = onResetPosition,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("settings_show_quick_command_bar_btn")
        ) {
            Text(
                text = "Restablecer posición",
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (!feedbackMessage.isNullOrBlank()) {
            Text(
                text = feedbackMessage,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BiometricSecuritySettingsSection(
    isBiometricEnabled: Boolean,
    biometricFrequency: BiometricFrequencyMode,
    biometricCapability: BiometricCapabilityStatus,
    feedbackMessage: String?,
    onToggleBiometricEnabled: (Boolean) -> Unit,
    onSelectFrequency: (BiometricFrequencyMode) -> Unit,
    onTestBiometricUnlock: () -> Unit
) {
    SettingsAccordionCard(
        title = "Desbloqueo Biométrico",
        subtitle = if (isBiometricEnabled) biometricFrequency.title else "Desactivado",
        iconVector = Icons.Default.Fingerprint,
        headerSwitchChecked = isBiometricEnabled,
        onHeaderSwitchChange = onToggleBiometricEnabled,
        headerSwitchTag = "settings_biometric_enable_switch",
        cardTestTag = "settings_biometric_card",
        headerTestTag = "settings_biometric_header_toggle"
    ) {
        val capabilityText = when (biometricCapability) {
            BiometricCapabilityStatus.AVAILABLE ->
                "Huella digital o reconocimiento facial disponible."
            BiometricCapabilityStatus.NONE_ENROLLED ->
                "Sin huella registrada en Android (respaldo activo)."
            BiometricCapabilityStatus.NO_HARDWARE ->
                "Sin lector biométrico físico (respaldo activo)."
            BiometricCapabilityStatus.UNAVAILABLE ->
                "Verificación de seguridad del dispositivo lista."
        }
        Text(
            text = capabilityText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (isBiometricEnabled) {
            SettingsDropdownSelector(
                label = "Frecuencia de verificación",
                selectedItem = biometricFrequency,
                items = BiometricFrequencyMode.entries,
                itemLabel = { it.title },
                itemSubtitle = { it.description },
                onItemSelected = onSelectFrequency,
                anchorTestTag = "settings_biometric_frequency_dropdown",
                itemTestTagPrefix = "biometric_freq",
                itemId = { it.id }
            )

            OutlinedButton(
                onClick = onTestBiometricUnlock,
                shape = RoundedCornerShape(12.dp),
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
                Text("Probar bloqueo ahora", fontWeight = FontWeight.SemiBold)
            }
        }

        if (!feedbackMessage.isNullOrBlank()) {
            Text(
                text = feedbackMessage,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AccountSignOutCard(
    userDisplayName: String,
    onRequestSignOut: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_account_card"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sesión activa",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = userDisplayName.ifBlank { "Cuenta conectada" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            OutlinedButton(
                onClick = onRequestSignOut,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("settings_sign_out_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                    contentDescription = "Cerrar sesión",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Cerrar sesión",
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
