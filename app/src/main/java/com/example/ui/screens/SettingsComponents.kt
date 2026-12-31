package com.example.ui.screens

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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.ProductionTableFontOption
import com.example.ui.components.StopwatchAppearanceConfig
import com.example.ui.components.StopwatchColorPreset
import com.example.ui.theme.JetBrainsMonoFamily
import kotlin.math.roundToInt

@Composable
internal fun SettingsSectionLabel(
    title: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(start = 4.dp, top = 6.dp, bottom = 2.dp)
    )
}

@Composable
internal fun SettingsAccordionCard(
    title: String,
    subtitle: String? = null,
    trailingSummary: String? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    iconVector: ImageVector? = null,
    headerSwitchChecked: Boolean? = null,
    onHeaderSwitchChange: ((Boolean) -> Unit)? = null,
    headerSwitchTag: String? = null,
    cardTestTag: String,
    headerTestTag: String,
    initiallyExpanded: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    var isExpanded by remember { mutableStateOf(initiallyExpanded) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "accordion_chevron_$cardTestTag"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(cardTestTag),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isExpanded) {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            }
        ),
        tonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 58.dp)
                    .clickable(role = Role.Button) { isExpanded = !isExpanded }
                    .padding(horizontal = 14.dp, vertical = 11.dp)
                    .testTag(headerTestTag),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (leadingIcon != null) {
                        leadingIcon()
                    } else if (iconVector != null) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = iconVector,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!trailingSummary.isNullOrBlank()) {
                        Text(
                            text = trailingSummary,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (headerSwitchChecked != null && onHeaderSwitchChange != null) {
                        Switch(
                            checked = headerSwitchChecked,
                            onCheckedChange = { enabled ->
                                onHeaderSwitchChange(enabled)
                                if (enabled) isExpanded = true
                            },
                            modifier = if (headerSwitchTag != null) {
                                Modifier.testTag(headerSwitchTag)
                            } else {
                                Modifier
                            }
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ExpandMore,
                        contentDescription = if (isExpanded) "Ocultar $title" else "Mostrar $title",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(20.dp)
                            .rotate(chevronRotation)
                    )
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                ) + fadeIn(animationSpec = tween(durationMillis = 160)),
                exit = shrinkVertically(
                    animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing)
                ) + fadeOut(animationSpec = tween(durationMillis = 130))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    )
                    content()
                }
            }
        }
    }
}

@Composable
internal fun <T> SettingsDropdownSelector(
    label: String,
    selectedItem: T,
    items: List<T>,
    itemLabel: (T) -> String,
    onItemSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    itemSubtitle: ((T) -> String?)? = null,
    itemFontFamily: ((T) -> FontFamily?)? = null,
    leadingItemContent: (@Composable (T) -> Unit)? = null,
    anchorTestTag: String? = null,
    itemTestTagPrefix: String? = null,
    itemId: ((T) -> String)? = null
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedFont = itemFontFamily?.invoke(selectedItem)
    val selectedSub = itemSubtitle?.invoke(selectedItem)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 50.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.DropdownList) { expanded = true }
                    .let { base -> if (anchorTestTag != null) base.testTag(anchorTestTag) else base },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (expanded) {
                        MaterialTheme.colorScheme.outline
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                    }
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (leadingItemContent != null) {
                            leadingItemContent(selectedItem)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = itemLabel(selectedItem),
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = selectedFont ?: MaterialTheme.typography.bodyMedium.fontFamily,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!selectedSub.isNullOrBlank()) {
                                Text(
                                    text = selectedSub,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Icon(
                        imageVector = Icons.Default.ExpandMore,
                        contentDescription = "Abrir lista de $label",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier
                    .fillMaxWidth(0.84f)
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                items.forEach { option ->
                    val isSelected = option == selectedItem
                    val optFont = itemFontFamily?.invoke(option)
                    val optSub = itemSubtitle?.invoke(option)
                    val optTag = if (itemTestTagPrefix != null && itemId != null) {
                        "${itemTestTagPrefix}_${itemId(option)}"
                    } else {
                        null
                    }
                    DropdownMenuItem(
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = itemLabel(option),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontFamily = optFont ?: MaterialTheme.typography.bodyMedium.fontFamily,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!optSub.isNullOrBlank()) {
                                    Text(
                                        text = optSub,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        },
                        leadingIcon = if (leadingItemContent != null) {
                            { leadingItemContent(option) }
                        } else {
                            null
                        },
                        trailingIcon = if (isSelected) {
                            {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Seleccionado",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else {
                            null
                        },
                        onClick = {
                            expanded = false
                            onItemSelected(option)
                        },
                        modifier = if (optTag != null) Modifier.testTag(optTag) else Modifier
                    )
                }
            }
        }
    }
}

@Composable
internal fun SettingsSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTestTag: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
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
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (switchTestTag != null) Modifier.testTag(switchTestTag) else Modifier
        )
    }
}

@Composable
internal fun SettingsStepperIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
internal fun StopwatchConfigurationSection(
    config: StopwatchAppearanceConfig,
    onUpdateConfig: (StopwatchAppearanceConfig) -> Unit,
    onResetConfig: () -> Unit
) {
    val preset = config.colorPreset
    val visibilitySubtitle = if (config.alwaysShowTopBarIcon) {
        "Siempre visible en barra superior"
    } else {
        "Horario 5:00 a.m. – 1:00 p.m."
    }

    SettingsAccordionCard(
        title = "Cronómetro",
        subtitle = visibilitySubtitle,
        trailingSummary = "${config.scalePercent}%",
        iconVector = Icons.Default.Timer,
        cardTestTag = "settings_stopwatch_card",
        headerTestTag = "settings_stopwatch_header_toggle"
    ) {
        // 1. Always Show in Top Bar Switch (5:00 AM - 1:00 PM schedule when OFF)
        SettingsSwitchRow(
            title = "Mostrar siempre",
            subtitle = if (config.alwaysShowTopBarIcon) {
                "El ícono del cronómetro aparece todo el día en la barra superior."
            } else {
                "Desactivado: el ícono solo aparece en la barra superior de 5:00 a.m. a 1:00 p.m."
            },
            checked = config.alwaysShowTopBarIcon,
            onCheckedChange = { alwaysShow ->
                onUpdateConfig(config.copy(alwaysShowTopBarIcon = alwaysShow))
            },
            switchTestTag = "settings_stopwatch_always_show_switch"
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

        // 2. Compact Live Mini Preview Pill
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
                    .height((40f * previewScale).dp)
            ) {
                Box(contentAlignment = Alignment.CenterStart) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.58f)
                            .height((40f * previewScale).dp)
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocalFireDepartment,
                            contentDescription = null,
                            tint = preset.sparkColor,
                            modifier = Modifier.size((17f * previewScale).dp)
                        )
                        Text(
                            text = "06:45",
                            fontFamily = config.fontOption.composeFontFamily,
                            fontWeight = if (config.isBold) FontWeight.ExtraBold else FontWeight.Medium,
                            fontSize = (15f * previewScale).sp,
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

        // 3. Typography Dropdown List
        SettingsDropdownSelector(
            label = "Tipografía",
            selectedItem = config.fontOption,
            items = ProductionTableFontOption.entries,
            itemLabel = { it.displayName },
            itemSubtitle = { it.subtitle },
            itemFontFamily = { it.composeFontFamily },
            onItemSelected = { fontOpt ->
                onUpdateConfig(config.copy(fontOption = fontOpt))
            },
            anchorTestTag = "settings_stopwatch_font_dropdown",
            itemTestTagPrefix = "settings_stopwatch_font",
            itemId = { it.id }
        )

        // 4. Color Preset Dropdown List
        SettingsDropdownSelector(
            label = "Estilo de color",
            selectedItem = config.colorPreset,
            items = StopwatchColorPreset.entries,
            itemLabel = { it.label },
            leadingItemContent = { colorOpt ->
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(colorOpt.primaryColor)
                )
            },
            onItemSelected = { colorOpt ->
                onUpdateConfig(config.copy(colorPreset = colorOpt))
            },
            anchorTestTag = "settings_stopwatch_color_dropdown",
            itemTestTagPrefix = "settings_stopwatch_color",
            itemId = { it.id }
        )

        // 5. Size (80% - 135%)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tamaño",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${config.scalePercent}%",
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SettingsStepperIconButton(
                    icon = Icons.Default.Remove,
                    contentDescription = "Reducir tamaño",
                    onClick = {
                        onUpdateConfig(config.copy(scalePercent = (config.scalePercent - 5).coerceIn(80, 135)))
                    },
                    testTag = "settings_stopwatch_size_minus"
                )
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
                SettingsStepperIconButton(
                    icon = Icons.Default.Add,
                    contentDescription = "Ampliar tamaño",
                    onClick = {
                        onUpdateConfig(config.copy(scalePercent = (config.scalePercent + 5).coerceIn(80, 135)))
                    },
                    testTag = "settings_stopwatch_size_plus"
                )
            }
        }

        // 6. Opacity Slider
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Opacidad",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${(config.backgroundAlpha * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Slider(
                value = config.backgroundAlpha,
                onValueChange = { alphaVal ->
                    onUpdateConfig(config.copy(backgroundAlpha = alphaVal.coerceIn(0.55f, 1.0f)))
                },
                valueRange = 0.55f..1.0f,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_stopwatch_alpha_slider")
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

        // 7. Visual Style Toggles
        SettingsSwitchRow(
            title = "Texto en negrita",
            checked = config.isBold,
            onCheckedChange = { onUpdateConfig(config.copy(isBold = it)) },
            switchTestTag = "settings_stopwatch_bold_chip"
        )
        SettingsSwitchRow(
            title = "Efecto fuego",
            checked = config.showFireEffect,
            onCheckedChange = { onUpdateConfig(config.copy(showFireEffect = it)) },
            switchTestTag = "settings_stopwatch_fire_chip"
        )
        SettingsSwitchRow(
            title = "Mostrar borde",
            checked = config.showBorder,
            onCheckedChange = { onUpdateConfig(config.copy(showBorder = it)) },
            switchTestTag = "settings_stopwatch_border_chip"
        )

        OutlinedButton(
            onClick = onResetConfig,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("settings_stopwatch_reset_btn")
        ) {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = "Restablecer cronómetro",
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Restablecer valores", fontWeight = FontWeight.SemiBold)
        }
    }
}
