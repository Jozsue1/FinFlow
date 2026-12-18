package com.example.ui.components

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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun VoiceExpenseSettingsCard(
    carModeOnLaunchEnabled: Boolean,
    autoSaveEnabled: Boolean,
    ttsFeedbackEnabled: Boolean,
    launcherAliasEnabled: Boolean,
    feedbackMessage: String?,
    lastAssistantTrace: String = "",
    onToggleCarModeOnLaunch: (Boolean) -> Unit,
    onToggleAutoSave: (Boolean) -> Unit,
    onToggleTtsFeedback: (Boolean) -> Unit,
    onToggleLauncherAlias: (Boolean) -> Unit,
    onTestVoiceNow: () -> Unit,
    onPinShortcut: () -> Unit
) {
    var isExpanded by remember { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "voice_settings_chevron"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_voice_expense_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isExpanded || carModeOnLaunchEnabled) 1.5.dp else 1.dp,
            color = if (carModeOnLaunchEnabled) {
                Color(0xFF0284C7)
            } else if (isExpanded) {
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
                    .padding(horizontal = 18.dp, vertical = 16.dp)
                    .testTag("settings_voice_expense_toggle"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0284C7).copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = null,
                            tint = Color(0xFF0284C7),
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Gasto por Voz (Auto / Asistente)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (carModeOnLaunchEnabled) {
                                "Activo solo en Android Auto • En tu teléfono abre normal"
                            } else {
                                "Dictado rápido en Android Auto y confirmación hablada"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (carModeOnLaunchEnabled) Color(0xFF0284C7) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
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

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(tween(240, easing = FastOutSlowInEasing)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(200, easing = FastOutSlowInEasing)) + fadeOut(tween(140))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    VoiceSettingSwitchRow(
                        title = "Modo Auto (solo conectado a Android Auto)",
                        subtitle = "En tu teléfono FinFlow siempre abre en el inicio normal. Solo al conectarse a Android Auto entra directo al dictado por voz.",
                        checked = carModeOnLaunchEnabled,
                        onCheckedChange = onToggleCarModeOnLaunch,
                        testTag = "settings_voice_car_mode_switch"
                    )

                    VoiceSettingSwitchRow(
                        title = "Guardado automático manos libres",
                        subtitle = "Guarda el gasto tras 2.5s sin tocar la pantalla (ideal manejando).",
                        checked = autoSaveEnabled,
                        onCheckedChange = onToggleAutoSave,
                        testTag = "settings_voice_auto_save_switch"
                    )

                    VoiceSettingSwitchRow(
                        title = "Confirmación hablada",
                        subtitle = "Lee en voz alta el monto y concepto guardado.",
                        checked = ttsFeedbackEnabled,
                        onCheckedChange = onToggleTtsFeedback,
                        testTag = "settings_voice_tts_switch"
                    )

                    VoiceSettingSwitchRow(
                        title = "Ícono extra \"Gasto por Voz\" en menú",
                        subtitle = "Opcional: agrega un segundo ícono en tu cajón de apps para dictar sin activar Modo Auto.",
                        checked = launcherAliasEnabled,
                        onCheckedChange = onToggleLauncherAlias,
                        testTag = "settings_voice_launcher_alias_switch"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onTestVoiceNow,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_voice_test_now_button")
                        ) {
                            Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Probar ahora", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = onPinShortcut,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_voice_pin_shortcut_button")
                        ) {
                            Icon(Icons.Default.AddToHomeScreen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Fijar inicio", fontWeight = FontWeight.Bold)
                        }
                    }

                    if (!feedbackMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = feedbackMessage,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    // Reliable Google Assistant Routine instructions using FinFlow directly
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DirectionsCar,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Android Auto y \"Hey Google\"",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "• En Android Auto (1 toque, 100% confiable): abre FinFlow, toca el botón de micrófono y dicta varios gastos seguidos (ej. \"300 de prensado 4.5 de leche y 2 kg de manteca\").\n" +
                                    "• 100% manos libres con \"Hey Google\" (sin tocar la pantalla): como Google/Gemini no envía comandos internos a apps fuera de Play Store (aunque responda que sí), usa el puente de WhatsApp que FinFlow ya escucha: di \"Hey Google, manda un WhatsApp a [tu contacto Business] que diga 300 de prensado, 4.5 de leche y 2 kg de manteca\".\n" +
                                    "• También puedes activar Modo Auto arriba y decir \"Hey Google, abre FinFlow\" para abrir el micrófono al instante.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                modifier = Modifier.padding(vertical = 4.dp)
                            )

                            Text(
                                text = if (lastAssistantTrace.isNotBlank()) {
                                    "Último comando recibido por FinFlow:\n$lastAssistantTrace"
                                } else {
                                    "Último comando recibido por FinFlow: Ninguno aún (si Google respondió que lo guardó y aquí dice Ninguno, Google no se lo envió a FinFlow)."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceSettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
