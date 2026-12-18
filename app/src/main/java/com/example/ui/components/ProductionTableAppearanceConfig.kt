package com.example.ui.components

import android.content.Context
import android.graphics.Color as AndroidColor
import android.graphics.Typeface
import androidx.annotation.FontRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.res.ResourcesCompat
import com.example.R
import java.util.Locale

enum class ProductionTableFontOption(
    val id: String,
    val displayName: String,
    val subtitle: String,
    @FontRes val fontResId: Int
) {
    PLUS_JAKARTA(
        id = "PLUS_JAKARTA",
        displayName = "Plus Jakarta",
        subtitle = "Sans corporativa",
        fontResId = R.font.plus_jakarta_sans
    ),
    MONTSERRAT(
        id = "MONTSERRAT",
        displayName = "Montserrat",
        subtitle = "Geométrica moderna",
        fontResId = R.font.montserrat
    ),
    JETBRAINS_MONO(
        id = "JETBRAINS_MONO",
        displayName = "JetBrains Mono",
        subtitle = "Tabular precisa",
        fontResId = R.font.jetbrains_mono
    ),
    ROBOTO_MONO(
        id = "ROBOTO_MONO",
        displayName = "Roboto Mono",
        subtitle = "Monoespaciada técnica",
        fontResId = R.font.roboto_mono
    ),
    OSWALD(
        id = "OSWALD",
        displayName = "Oswald",
        subtitle = "Condensada compacta",
        fontResId = R.font.oswald
    ),
    PLAYFAIR(
        id = "PLAYFAIR",
        displayName = "Playfair Display",
        subtitle = "Editorial clásica",
        fontResId = R.font.playfair_display
    );

    val composeFontFamily: FontFamily
        get() = FontFamily(
            Font(fontResId, FontWeight.Normal),
            Font(fontResId, FontWeight.Medium),
            Font(fontResId, FontWeight.SemiBold),
            Font(fontResId, FontWeight.Bold),
            Font(fontResId, FontWeight.ExtraBold)
        )

    fun resolveAndroidTypeface(
        context: Context,
        isBold: Boolean,
        isItalic: Boolean
    ): Typeface {
        val base = try {
            ResourcesCompat.getFont(context, fontResId) ?: Typeface.DEFAULT
        } catch (_: Exception) {
            Typeface.DEFAULT
        }
        val style = when {
            isBold && isItalic -> Typeface.BOLD_ITALIC
            isBold -> Typeface.BOLD
            isItalic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        return Typeface.create(base, style)
    }

    companion object {
        fun fromId(raw: String): ProductionTableFontOption {
            return entries.firstOrNull { it.id.equals(raw.trim(), ignoreCase = true) } ?: PLUS_JAKARTA
        }
    }
}

enum class ProductionTableRowDensity(
    val id: String,
    val label: String,
    val rowHeightDp: Int,
    val fullScreenRowHeightDp: Int,
    val bitmapRowHeightPx: Float
) {
    COMPACT(
        id = "COMPACT",
        label = "Compacta",
        rowHeightDp = 38,
        fullScreenRowHeightDp = 44,
        bitmapRowHeightPx = 58f
    ),
    STANDARD(
        id = "STANDARD",
        label = "Estándar",
        rowHeightDp = 46,
        fullScreenRowHeightDp = 52,
        bitmapRowHeightPx = 68f
    ),
    COMFORTABLE(
        id = "COMFORTABLE",
        label = "Amplia",
        rowHeightDp = 54,
        fullScreenRowHeightDp = 60,
        bitmapRowHeightPx = 78f
    );

    companion object {
        fun fromId(raw: String): ProductionTableRowDensity {
            return entries.firstOrNull { it.id.equals(raw.trim(), ignoreCase = true) } ?: STANDARD
        }
    }
}

enum class ProductionTableColorTheme(
    val id: String,
    val label: String,
    val headerBgHex: String,
    val headerTextHex: String,
    val comidaEvenBgHex: String,
    val comidaOddBgHex: String,
    val valueEvenBgHex: String,
    val valueOddBgHex: String,
    val bodyTextHex: String,
    val borderHex: String,
    val accentHex: String
) {
    CLASSIC_AMBER(
        id = "CLASSIC_AMBER",
        label = "Clásico Ámbar",
        headerBgHex = "#000000",
        headerTextHex = "#FFFFFF",
        comidaEvenBgHex = "#FFEE77",
        comidaOddBgHex = "#FFF8CC",
        valueEvenBgHex = "#FDE2BA",
        valueOddBgHex = "#FFF3E0",
        bodyTextHex = "#000000",
        borderHex = "#E5E7EB",
        accentHex = "#FFEE77"
    ),
    EXECUTIVE_LIGHT(
        id = "EXECUTIVE_LIGHT",
        label = "Ejecutivo Pizarra",
        headerBgHex = "#0F172A",
        headerTextHex = "#F8FAFC",
        comidaEvenBgHex = "#CBD5E1",
        comidaOddBgHex = "#E2E8F0",
        valueEvenBgHex = "#F8FAFC",
        valueOddBgHex = "#FFFFFF",
        bodyTextHex = "#0F172A",
        borderHex = "#94A3B8",
        accentHex = "#38BDF8"
    ),
    EMERALD_FINFLOW(
        id = "EMERALD_FINFLOW",
        label = "Esmeralda FinFlow",
        headerBgHex = "#064E3B",
        headerTextHex = "#ECFDF5",
        comidaEvenBgHex = "#A7F3D0",
        comidaOddBgHex = "#D1FAE5",
        valueEvenBgHex = "#ECFDF5",
        valueOddBgHex = "#FFFFFF",
        bodyTextHex = "#064E3B",
        borderHex = "#6EE7B7",
        accentHex = "#34D399"
    ),
    DARK_PREMIUM(
        id = "DARK_PREMIUM",
        label = "Oscuro Elegante",
        headerBgHex = "#090D16",
        headerTextHex = "#F8FAFC",
        comidaEvenBgHex = "#1E293B",
        comidaOddBgHex = "#162032",
        valueEvenBgHex = "#0F172A",
        valueOddBgHex = "#131C2E",
        bodyTextHex = "#F1F5F9",
        borderHex = "#334155",
        accentHex = "#FBBF24"
    );

    val headerBgColor: Color get() = Color(AndroidColor.parseColor(headerBgHex))
    val headerTextColor: Color get() = Color(AndroidColor.parseColor(headerTextHex))
    val comidaEvenBgColor: Color get() = Color(AndroidColor.parseColor(comidaEvenBgHex))
    val comidaOddBgColor: Color get() = Color(AndroidColor.parseColor(comidaOddBgHex))
    val valueEvenBgColor: Color get() = Color(AndroidColor.parseColor(valueEvenBgHex))
    val valueOddBgColor: Color get() = Color(AndroidColor.parseColor(valueOddBgHex))
    val bodyTextColor: Color get() = Color(AndroidColor.parseColor(bodyTextHex))
    val borderColor: Color get() = Color(AndroidColor.parseColor(borderHex))
    val accentColor: Color get() = Color(AndroidColor.parseColor(accentHex))

    companion object {
        fun fromId(raw: String): ProductionTableColorTheme {
            return entries.firstOrNull { it.id.equals(raw.trim(), ignoreCase = true) } ?: CLASSIC_AMBER
        }
    }
}

@Immutable
data class ProductionTableAppearanceConfig(
    val fontOption: ProductionTableFontOption = ProductionTableFontOption.PLUS_JAKARTA,
    val baseFontSizeSp: Int = 17,
    val isBold: Boolean = true,
    val isItalic: Boolean = false,
    val isUppercase: Boolean = false,
    val isUnderlineHeaders: Boolean = false,
    val rowDensity: ProductionTableRowDensity = ProductionTableRowDensity.STANDARD,
    val colorTheme: ProductionTableColorTheme = ProductionTableColorTheme.CLASSIC_AMBER
) {
    val bodyFontWeight: FontWeight
        get() = if (isBold) FontWeight.Bold else FontWeight.Normal

    val headerFontWeight: FontWeight
        get() = if (isBold) FontWeight.ExtraBold else FontWeight.SemiBold

    val composeFontStyle: FontStyle
        get() = if (isItalic) FontStyle.Italic else FontStyle.Normal

    val headerTextDecoration: TextDecoration
        get() = if (isUnderlineHeaders) TextDecoration.Underline else TextDecoration.None

    fun formatCellText(raw: String): String {
        return if (isUppercase) raw.uppercase(Locale.getDefault()) else raw
    }

    fun encode(): String {
        val b = if (isBold) "1" else "0"
        val i = if (isItalic) "1" else "0"
        val u = if (isUppercase) "1" else "0"
        val ul = if (isUnderlineHeaders) "1" else "0"
        return "${fontOption.id};${baseFontSizeSp.coerceIn(12, 24)};$b;$i;$u;$ul;${rowDensity.id};${colorTheme.id}"
    }

    companion object {
        fun decode(raw: String?): ProductionTableAppearanceConfig {
            if (raw.isNullOrBlank()) return ProductionTableAppearanceConfig()
            val parts = raw.split(";")
            if (parts.size < 6) return ProductionTableAppearanceConfig()
            return ProductionTableAppearanceConfig(
                fontOption = ProductionTableFontOption.fromId(parts.getOrNull(0).orEmpty()),
                baseFontSizeSp = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(12, 24) ?: 17,
                isBold = parts.getOrNull(2) != "0",
                isItalic = parts.getOrNull(3) == "1",
                isUppercase = parts.getOrNull(4) == "1",
                isUnderlineHeaders = parts.getOrNull(5) == "1",
                rowDensity = ProductionTableRowDensity.fromId(parts.getOrNull(6).orEmpty()),
                colorTheme = ProductionTableColorTheme.fromId(parts.getOrNull(7).orEmpty())
            )
        }
    }
}

/**
 * Professional appearance configuration modal for the generated Production tables.
 * Lets the user customize typography, font size, bold, italic, uppercase, underline headers,
 * row density, and color theme with an instant live preview.
 */
@Composable
fun ProductionTableAppearanceDialog(
    initialConfig: ProductionTableAppearanceConfig,
    onSaveConfig: (ProductionTableAppearanceConfig) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedFont by remember(initialConfig) { mutableStateOf(initialConfig.fontOption) }
    var fontSizeSp by remember(initialConfig) { mutableIntStateOf(initialConfig.baseFontSizeSp.coerceIn(12, 24)) }
    var isBold by remember(initialConfig) { mutableStateOf(initialConfig.isBold) }
    var isItalic by remember(initialConfig) { mutableStateOf(initialConfig.isItalic) }
    var isUppercase by remember(initialConfig) { mutableStateOf(initialConfig.isUppercase) }
    var isUnderlineHeaders by remember(initialConfig) { mutableStateOf(initialConfig.isUnderlineHeaders) }
    var selectedDensity by remember(initialConfig) { mutableStateOf(initialConfig.rowDensity) }
    var selectedColorTheme by remember(initialConfig) { mutableStateOf(initialConfig.colorTheme) }

    val draftConfig = remember(
        selectedFont,
        fontSizeSp,
        isBold,
        isItalic,
        isUppercase,
        isUnderlineHeaders,
        selectedDensity,
        selectedColorTheme
    ) {
        ProductionTableAppearanceConfig(
            fontOption = selectedFont,
            baseFontSizeSp = fontSizeSp,
            isBold = isBold,
            isItalic = isItalic,
            isUppercase = isUppercase,
            isUnderlineHeaders = isUnderlineHeaders,
            rowDensity = selectedDensity,
            colorTheme = selectedColorTheme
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
                .testTag("production_table_appearance_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            shadowElevation = 20.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                // Pinned Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 10.dp),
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
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Text(
                            text = "Apariencia de Tablas",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                // Scrollable Body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                // Live Preview Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF0A0A0A),
                    border = BorderStroke(1.dp, draftConfig.colorTheme.borderColor.copy(alpha = 0.6f)),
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
                            Text(
                                text = "VISTA PREVIA EN VIVO",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = draftConfig.colorTheme.accentColor
                            )
                            Text(
                                text = "${draftConfig.fontOption.displayName} • ${draftConfig.baseFontSizeSp} sp",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        }

                        LivePreviewMiniTable(config = draftConfig)
                    }
                }

                // 1. Typography Family Selection
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.TextFields,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Tipografía de la Tabla",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    val fontOptions = ProductionTableFontOption.entries
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        fontOptions.chunked(2).forEach { rowFonts ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowFonts.forEach { fontOpt ->
                                    val isSelected = selectedFont == fontOpt
                                    Surface(
                                        onClick = { selectedFont = fontOpt },
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                        },
                                        border = BorderStroke(
                                            width = if (isSelected) 1.8.dp else 1.dp,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant
                                            }
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("font_option_${fontOpt.id}")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = fontOpt.displayName,
                                                fontFamily = fontOpt.composeFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
                                                fontSize = 15.sp,
                                                color = if (isSelected) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = fontOpt.subtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isSelected) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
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

                // 2. Font Size Slider & Step Controls
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FormatSize,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Tamaño de Tipografía",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = "$fontSizeSp sp",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalIconButton(
                                onClick = { if (fontSizeSp > 12) fontSizeSp -= 1 },
                                enabled = fontSizeSp > 12,
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("decrease_table_font_size_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Remove,
                                    contentDescription = "Reducir tamaño",
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Slider(
                                value = fontSizeSp.toFloat(),
                                onValueChange = { fontSizeSp = it.toInt().coerceIn(12, 24) },
                                valueRange = 12f..24f,
                                steps = 11,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("table_font_size_slider")
                            )

                            FilledTonalIconButton(
                                onClick = { if (fontSizeSp < 24) fontSizeSp += 1 },
                                enabled = fontSizeSp < 24,
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("increase_table_font_size_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Aumentar tamaño",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // 3. Text Formatting Toggles (Negrita, Cursiva, Mayúsculas, Subrayado)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Estilos de Formato",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StyleToggleChip(
                            label = "Negrita",
                            icon = Icons.Default.FormatBold,
                            selected = isBold,
                            onClick = { isBold = !isBold },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("toggle_table_bold_chip")
                        )

                        StyleToggleChip(
                            label = "Cursiva",
                            icon = Icons.Default.FormatItalic,
                            selected = isItalic,
                            onClick = { isItalic = !isItalic },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("toggle_table_italic_chip")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StyleToggleChip(
                            label = "MAYÚSCULAS",
                            icon = Icons.Default.TextFields,
                            selected = isUppercase,
                            onClick = { isUppercase = !isUppercase },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("toggle_table_uppercase_chip")
                        )

                        StyleToggleChip(
                            label = "Subrayar Títulos",
                            icon = Icons.Default.FormatUnderlined,
                            selected = isUnderlineHeaders,
                            onClick = { isUnderlineHeaders = !isUnderlineHeaders },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("toggle_table_underline_chip")
                        )
                    }
                }

                // 4. Row Density / Cell Height
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Altura de Celdas",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ProductionTableRowDensity.entries.forEach { density ->
                            val isSelected = selectedDensity == density
                            Surface(
                                onClick = { selectedDensity = density },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                },
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .testTag("density_option_${density.id}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = density.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. Table Color Theme
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Esquema de Color de Tabla",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ProductionTableColorTheme.entries.forEach { theme ->
                            val isSelected = selectedColorTheme == theme
                            Surface(
                                onClick = { selectedColorTheme = theme },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                },
                                border = BorderStroke(
                                    width = if (isSelected) 1.8.dp else 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                ),
                                modifier = Modifier.testTag("color_theme_${theme.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(theme.comidaEvenBgColor)
                                            .border(1.5.dp, theme.headerBgColor, CircleShape)
                                    )
                                    Text(
                                        text = theme.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                // Pinned Action Footer (Reset & Apply — balanced width, never clips off-screen)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val defaults = ProductionTableAppearanceConfig()
                            selectedFont = defaults.fontOption
                            fontSizeSp = defaults.baseFontSizeSp
                            isBold = defaults.isBold
                            isItalic = defaults.isItalic
                            isUppercase = defaults.isUppercase
                            isUnderlineHeaders = defaults.isUnderlineHeaders
                            selectedDensity = defaults.rowDensity
                            selectedColorTheme = defaults.colorTheme
                        },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("reset_table_appearance_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Restablecer",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = {
                            onSaveConfig(draftConfig)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_table_appearance_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Aplicar",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StyleToggleChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = modifier.height(44.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LivePreviewMiniTable(
    config: ProductionTableAppearanceConfig
) {
    val fontFamily = config.fontOption.composeFontFamily
    val rowHeight = (config.rowDensity.rowHeightDp - 4).coerceAtLeast(32).dp
    val headerFontSize = (config.baseFontSizeSp + 1).sp
    val bodyFontSize = config.baseFontSizeSp.sp
    val numFontSize = (config.baseFontSizeSp + 1).sp
    val theme = config.colorTheme

    val sampleRows = listOf(
        Triple("Rajas", "10", "15"),
        Triple("Prensado", "16", "36")
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, theme.borderColor)
    ) {
        // Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(rowHeight)
                .background(theme.headerBgColor)
        ) {
            PreviewCell(
                text = config.formatCellText("Comidas"),
                weight = 1.6f,
                rowHeight = rowHeight,
                bgColor = theme.headerBgColor,
                textColor = theme.headerTextColor,
                fontFamily = fontFamily,
                fontSize = headerFontSize,
                fontWeight = config.headerFontWeight,
                fontStyle = config.composeFontStyle,
                textDecoration = config.headerTextDecoration,
                alignStart = true,
                borderColor = theme.borderColor
            )
            PreviewCell(
                text = "H1",
                weight = 1f,
                rowHeight = rowHeight,
                bgColor = theme.headerBgColor,
                textColor = theme.headerTextColor,
                fontFamily = fontFamily,
                fontSize = headerFontSize,
                fontWeight = config.headerFontWeight,
                fontStyle = config.composeFontStyle,
                textDecoration = config.headerTextDecoration,
                alignStart = false,
                borderColor = theme.borderColor
            )
            PreviewCell(
                text = "H2",
                weight = 1f,
                rowHeight = rowHeight,
                bgColor = theme.headerBgColor,
                textColor = theme.headerTextColor,
                fontFamily = fontFamily,
                fontSize = headerFontSize,
                fontWeight = config.headerFontWeight,
                fontStyle = config.composeFontStyle,
                textDecoration = config.headerTextDecoration,
                alignStart = false,
                borderColor = theme.borderColor
            )
        }

        sampleRows.forEachIndexed { idx, (comida, h1, h2) ->
            val isEven = idx % 2 == 0
            val comidaBg = if (isEven) theme.comidaEvenBgColor else theme.comidaOddBgColor
            val valBg = if (isEven) theme.valueEvenBgColor else theme.valueOddBgColor

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(rowHeight)
            ) {
                PreviewCell(
                    text = config.formatCellText(comida),
                    weight = 1.6f,
                    rowHeight = rowHeight,
                    bgColor = comidaBg,
                    textColor = theme.bodyTextColor,
                    fontFamily = fontFamily,
                    fontSize = bodyFontSize,
                    fontWeight = config.bodyFontWeight,
                    fontStyle = config.composeFontStyle,
                    textDecoration = TextDecoration.None,
                    alignStart = true,
                    borderColor = theme.borderColor
                )
                PreviewCell(
                    text = h1,
                    weight = 1f,
                    rowHeight = rowHeight,
                    bgColor = valBg,
                    textColor = theme.bodyTextColor,
                    fontFamily = fontFamily,
                    fontSize = numFontSize,
                    fontWeight = config.bodyFontWeight,
                    fontStyle = config.composeFontStyle,
                    textDecoration = TextDecoration.None,
                    alignStart = false,
                    borderColor = theme.borderColor
                )
                PreviewCell(
                    text = h2,
                    weight = 1f,
                    rowHeight = rowHeight,
                    bgColor = valBg,
                    textColor = theme.bodyTextColor,
                    fontFamily = fontFamily,
                    fontSize = numFontSize,
                    fontWeight = config.bodyFontWeight,
                    fontStyle = config.composeFontStyle,
                    textDecoration = TextDecoration.None,
                    alignStart = false,
                    borderColor = theme.borderColor
                )
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.PreviewCell(
    text: String,
    weight: Float,
    rowHeight: androidx.compose.ui.unit.Dp,
    bgColor: Color,
    textColor: Color,
    fontFamily: FontFamily,
    fontSize: androidx.compose.ui.unit.TextUnit,
    fontWeight: FontWeight,
    fontStyle: FontStyle,
    textDecoration: TextDecoration,
    alignStart: Boolean,
    borderColor: Color
) {
    Box(
        modifier = Modifier
            .weight(weight)
            .height(rowHeight)
            .background(bgColor)
            .border(0.5.dp, borderColor)
            .padding(horizontal = 10.dp),
        contentAlignment = if (alignStart) Alignment.CenterStart else Alignment.Center
    ) {
        Text(
            text = text,
            color = textColor,
            fontFamily = fontFamily,
            fontSize = fontSize,
            fontWeight = fontWeight,
            fontStyle = fontStyle,
            textDecoration = textDecoration,
            textAlign = if (alignStart) TextAlign.Start else TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
