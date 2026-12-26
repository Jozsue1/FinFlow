package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.isDarkThemeActive

@Immutable
data class OverduePaletteTokens(
    val accent: Color,
    val accentSecondary: Color,
    val cardBgStart: Color,
    val cardBgEnd: Color,
    val cardBorder: Color,
    val badgeBg: Color,
    val badgeText: Color,
    val heroGradientStart: Color,
    val heroGradientEnd: Color,
    val sliderStart: Color,
    val sliderEnd: Color,
    val sliderTrackDark: Color,
    val sliderTrackMid: Color,
    val sliderFillBright: Color,
    val sliderFillGlow: Color,
    val sliderThumbTint: Color
)

fun resolveOverduePaletteTokens(
    palette: OverdueHighlightPalette,
    isDark: Boolean
): OverduePaletteTokens = when (palette) {
    OverdueHighlightPalette.CRIMSON_PULSE -> if (isDark) {
        OverduePaletteTokens(
            accent = Color(0xFFFF4D6D),
            accentSecondary = Color(0xFFFF758F),
            cardBgStart = Color(0xFF28121B),
            cardBgEnd = Color(0xFF1A1018),
            cardBorder = Color(0xFFFF4D6D).copy(alpha = 0.62f),
            badgeBg = Color(0xFFFF4D6D).copy(alpha = 0.22f),
            badgeText = Color(0xFFFF8FA3),
            heroGradientStart = Color(0xFF4C0D22),
            heroGradientEnd = Color(0xFF210E19),
            sliderStart = Color(0xFFC81E4A),
            sliderEnd = Color(0xFFFF4D6D),
            sliderTrackDark = Color(0xFF330C18),
            sliderTrackMid = Color(0xFF5C152B),
            sliderFillBright = Color(0xFFE11D48),
            sliderFillGlow = Color(0xFFFF758F),
            sliderThumbTint = Color(0xFFBE123C)
        )
    } else {
        OverduePaletteTokens(
            accent = Color(0xFFE11D48),
            accentSecondary = Color(0xFFFB7185),
            cardBgStart = Color(0xFFFFF1F2),
            cardBgEnd = Color(0xFFFFE4E6),
            cardBorder = Color(0xFFE11D48).copy(alpha = 0.45f),
            badgeBg = Color(0xFFE11D48).copy(alpha = 0.14f),
            badgeText = Color(0xFFBE123C),
            heroGradientStart = Color(0xFFBE123C),
            heroGradientEnd = Color(0xFF881337),
            sliderStart = Color(0xFFBE123C),
            sliderEnd = Color(0xFFF43F5E),
            sliderTrackDark = Color(0xFF4C0519),
            sliderTrackMid = Color(0xFF881337),
            sliderFillBright = Color(0xFFE11D48),
            sliderFillGlow = Color(0xFFFB7185),
            sliderThumbTint = Color(0xFFBE123C)
        )
    }

    OverdueHighlightPalette.AMBER_WARNING -> if (isDark) {
        OverduePaletteTokens(
            accent = Color(0xFFFBBF24),
            accentSecondary = Color(0xFFFDE047),
            cardBgStart = Color(0xFF281F0C),
            cardBgEnd = Color(0xFF1A1610),
            cardBorder = Color(0xFFFBBF24).copy(alpha = 0.62f),
            badgeBg = Color(0xFFFBBF24).copy(alpha = 0.22f),
            badgeText = Color(0xFFFDE68A),
            heroGradientStart = Color(0xFF533408),
            heroGradientEnd = Color(0xFF21170B),
            sliderStart = Color(0xFFB45309),
            sliderEnd = Color(0xFFF59E0B),
            sliderTrackDark = Color(0xFF311E06),
            sliderTrackMid = Color(0xFF5C360B),
            sliderFillBright = Color(0xFFD97706),
            sliderFillGlow = Color(0xFFFBBF24),
            sliderThumbTint = Color(0xFFB45309)
        )
    } else {
        OverduePaletteTokens(
            accent = Color(0xFFD97706),
            accentSecondary = Color(0xFFF59E0B),
            cardBgStart = Color(0xFFFFFBEB),
            cardBgEnd = Color(0xFFFEF3C7),
            cardBorder = Color(0xFFD97706).copy(alpha = 0.48f),
            badgeBg = Color(0xFFD97706).copy(alpha = 0.14f),
            badgeText = Color(0xFFB45309),
            heroGradientStart = Color(0xFFB45309),
            heroGradientEnd = Color(0xFF78350F),
            sliderStart = Color(0xFFB45309),
            sliderEnd = Color(0xFFF59E0B),
            sliderTrackDark = Color(0xFF451A03),
            sliderTrackMid = Color(0xFF78350F),
            sliderFillBright = Color(0xFFD97706),
            sliderFillGlow = Color(0xFFFBBF24),
            sliderThumbTint = Color(0xFFB45309)
        )
    }

    OverdueHighlightPalette.VIVID_MAGENTA -> if (isDark) {
        OverduePaletteTokens(
            accent = Color(0xFFF472B6),
            accentSecondary = Color(0xFFE879F9),
            cardBgStart = Color(0xFF2A1125),
            cardBgEnd = Color(0xFF19101D),
            cardBorder = Color(0xFFEC4899).copy(alpha = 0.62f),
            badgeBg = Color(0xFFEC4899).copy(alpha = 0.24f),
            badgeText = Color(0xFFF9A8D4),
            heroGradientStart = Color(0xFF500F3B),
            heroGradientEnd = Color(0xFF220D23),
            sliderStart = Color(0xFFBE185D),
            sliderEnd = Color(0xFFEC4899),
            sliderTrackDark = Color(0xFF350924),
            sliderTrackMid = Color(0xFF641040),
            sliderFillBright = Color(0xFFDB2777),
            sliderFillGlow = Color(0xFFF472B6),
            sliderThumbTint = Color(0xFFBE185D)
        )
    } else {
        OverduePaletteTokens(
            accent = Color(0xFFDB2777),
            accentSecondary = Color(0xFFEC4899),
            cardBgStart = Color(0xFFFDF2F8),
            cardBgEnd = Color(0xFFFCE7F3),
            cardBorder = Color(0xFFDB2777).copy(alpha = 0.45f),
            badgeBg = Color(0xFFDB2777).copy(alpha = 0.14f),
            badgeText = Color(0xFF9D174D),
            heroGradientStart = Color(0xFFBE185D),
            heroGradientEnd = Color(0xFF831843),
            sliderStart = Color(0xFFBE185D),
            sliderEnd = Color(0xFFEC4899),
            sliderTrackDark = Color(0xFF500724),
            sliderTrackMid = Color(0xFF831843),
            sliderFillBright = Color(0xFFDB2777),
            sliderFillGlow = Color(0xFFF472B6),
            sliderThumbTint = Color(0xFFBE185D)
        )
    }

    OverdueHighlightPalette.BLAZE_ORANGE -> if (isDark) {
        OverduePaletteTokens(
            accent = Color(0xFFFB923C),
            accentSecondary = Color(0xFFFDBA74),
            cardBgStart = Color(0xFF2B170D),
            cardBgEnd = Color(0xFF1A120F),
            cardBorder = Color(0xFFF97316).copy(alpha = 0.62f),
            badgeBg = Color(0xFFF97316).copy(alpha = 0.24f),
            badgeText = Color(0xFFFED7AA),
            heroGradientStart = Color(0xFF5B220B),
            heroGradientEnd = Color(0xFF23130D),
            sliderStart = Color(0xFFC2410C),
            sliderEnd = Color(0xFFF97316),
            sliderTrackDark = Color(0xFF361206),
            sliderTrackMid = Color(0xFF6B230B),
            sliderFillBright = Color(0xFFEA580C),
            sliderFillGlow = Color(0xFFFB923C),
            sliderThumbTint = Color(0xFFC2410C)
        )
    } else {
        OverduePaletteTokens(
            accent = Color(0xFFEA580C),
            accentSecondary = Color(0xFFF97316),
            cardBgStart = Color(0xFFFFF7ED),
            cardBgEnd = Color(0xFFFFEDD5),
            cardBorder = Color(0xFFEA580C).copy(alpha = 0.45f),
            badgeBg = Color(0xFFEA580C).copy(alpha = 0.14f),
            badgeText = Color(0xFFC2410C),
            heroGradientStart = Color(0xFFC2410C),
            heroGradientEnd = Color(0xFF7C2D12),
            sliderStart = Color(0xFFC2410C),
            sliderEnd = Color(0xFFF97316),
            sliderTrackDark = Color(0xFF431407),
            sliderTrackMid = Color(0xFF7C2D12),
            sliderFillBright = Color(0xFFEA580C),
            sliderFillGlow = Color(0xFFFB923C),
            sliderThumbTint = Color(0xFFC2410C)
        )
    }

    OverdueHighlightPalette.VIOLET_URGENT -> if (isDark) {
        OverduePaletteTokens(
            accent = Color(0xFFA78BFA),
            accentSecondary = Color(0xFFC4B5FD),
            cardBgStart = Color(0xFF1F1633),
            cardBgEnd = Color(0xFF151221),
            cardBorder = Color(0xFF8B5CF6).copy(alpha = 0.62f),
            badgeBg = Color(0xFF8B5CF6).copy(alpha = 0.24f),
            badgeText = Color(0xFFDDD6FE),
            heroGradientStart = Color(0xFF3B1A78),
            heroGradientEnd = Color(0xFF1B1233),
            sliderStart = Color(0xFF6D28D9),
            sliderEnd = Color(0xFF8B5CF6),
            sliderTrackDark = Color(0xFF210E44),
            sliderTrackMid = Color(0xFF431C7D),
            sliderFillBright = Color(0xFF7C3AED),
            sliderFillGlow = Color(0xFFA78BFA),
            sliderThumbTint = Color(0xFF6D28D9)
        )
    } else {
        OverduePaletteTokens(
            accent = Color(0xFF7C3AED),
            accentSecondary = Color(0xFF8B5CF6),
            cardBgStart = Color(0xFFF5F3FF),
            cardBgEnd = Color(0xFFEDE9FE),
            cardBorder = Color(0xFF7C3AED).copy(alpha = 0.45f),
            badgeBg = Color(0xFF7C3AED).copy(alpha = 0.14f),
            badgeText = Color(0xFF5B21B6),
            heroGradientStart = Color(0xFF6D28D9),
            heroGradientEnd = Color(0xFF4C1D95),
            sliderStart = Color(0xFF6D28D9),
            sliderEnd = Color(0xFF8B5CF6),
            sliderTrackDark = Color(0xFF2E1065),
            sliderTrackMid = Color(0xFF4C1D95),
            sliderFillBright = Color(0xFF7C3AED),
            sliderFillGlow = Color(0xFFA78BFA),
            sliderThumbTint = Color(0xFF6D28D9)
        )
    }
}

@Composable
fun rememberOverduePaletteTokens(palette: OverdueHighlightPalette): OverduePaletteTokens {
    return resolveOverduePaletteTokens(palette = palette, isDark = isDarkThemeActive)
}

/**
 * Circular animated progress ring used on the redesigned Plan de Pagos overview & detail hero cards.
 */
@Composable
fun PaymentProgressRing(
    progress: Float,
    ringColor: Color,
    trackColor: Color,
    centerLabel: String,
    centerSubLabel: String? = null,
    labelColor: Color = Color.White,
    size: Dp = 74.dp,
    strokeWidth: Dp = 7.dp,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "paymentProgressRingAnim"
    )
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            if (animatedProgress > 0.005f) {
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = 360f * animatedProgress,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerLabel,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = labelColor,
                fontSize = if (size >= 76.dp) 18.sp else 14.sp
            )
            if (!centerSubLabel.isNullOrBlank()) {
                Text(
                    text = centerSubLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = labelColor.copy(alpha = 0.78f),
                    fontSize = 9.sp
                )
            }
        }
    }
}

/**
 * Interactive overdue highlight alert strip shown in Overview when overdue payments exist,
 * giving 1-tap access to customize the overdue highlight color palette.
 */
@Composable
fun OverdueAlertQuickStrip(
    overdueCount: Int,
    overdueTotalAmountText: String,
    palette: OverdueHighlightPalette,
    onOpenPalettePicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (overdueCount <= 0) return
    val tokens = rememberOverduePaletteTokens(palette)
    Surface(
        onClick = onOpenPalettePicker,
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        border = BorderStroke(1.2.dp, tokens.cardBorder),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(tokens.cardBgStart, tokens.cardBgEnd)
                )
            )
            .testTag("overdue_alert_palette_strip")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = tokens.badgeBg,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = "Pagos vencidos",
                            tint = tokens.accent,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = "$overdueCount ${if (overdueCount == 1) "pago vencido" else "pagos vencidos"}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = tokens.accent
                    )
                    Text(
                        text = "Saldo vencido: $overdueTotalAmountText",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = tokens.badgeBg,
                border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = "Cambiar color de vencidos",
                        tint = tokens.badgeText,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Estilo",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = tokens.badgeText
                    )
                }
            }
        }
    }
}

/**
 * Modal dialog presenting 5 distinct, high-craft overdue highlight themes with live mini-card previews.
 */
@Composable
fun OverduePalettePickerDialog(
    selectedPalette: OverdueHighlightPalette,
    onSelectPalette: (OverdueHighlightPalette) -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = isDarkThemeActive
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        icon = {
            Icon(
                imageVector = Icons.Rounded.Palette,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Estilo para pagos vencidos",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Elige cómo deseas resaltar las tarjetas y alertas de pagos vencidos:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OverdueHighlightPalette.entries.forEach { option ->
                    val tokens = resolveOverduePaletteTokens(option, isDark)
                    val isSelected = option == selectedPalette
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.Transparent,
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) tokens.accent else tokens.cardBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(tokens.cardBgStart, tokens.cardBgEnd)
                                )
                            )
                            .clickable {
                                onSelectPalette(option)
                                onDismiss()
                            }
                            .testTag("overdue_palette_option_${option.storageKey}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 64.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Left vertical accent stripe preview
                            Box(
                                modifier = Modifier
                                    .width(6.dp)
                                    .height(64.dp)
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(tokens.accent, tokens.accentSecondary)
                                        )
                                    )
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(tokens.accent)
                                        )
                                        Text(
                                            text = option.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Text(
                                        text = option.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = tokens.badgeBg,
                                        border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.45f))
                                    ) {
                                        Text(
                                            text = "VENCIDO",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = tokens.badgeText,
                                            fontSize = 10.sp,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Seleccionado",
                                            tint = tokens.accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Listo", fontWeight = FontWeight.Bold)
            }
        }
    )
}
