package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

/**
 * Single unified architectural design system modeled after the Executive Slate aesthetic
 * of the Gastos section. All theme selection has been removed so every screen shares one
 * cohesive visual language.
 */
enum class FinFlowThemePreset(
    val id: String,
    val title: String,
    val isDark: Boolean,
    val previewBackground: Color,
    val previewSurface: Color,
    val previewPrimary: Color,
    val previewSecondary: Color,
    val previewTertiary: Color,
    val incomeHeroGradient: List<Color>,
    val expenseHeroGradient: List<Color>
) {
    EXECUTIVE_SLATE(
        id = "EXECUTIVE_SLATE",
        title = "Pizarra Ejecutiva",
        isDark = false,
        previewBackground = SurfaceLight,
        previewSurface = SurfaceCardLight,
        previewPrimary = Color(0xFF1E293B),
        previewSecondary = Color(0xFFB45E3B),
        previewTertiary = Color(0xFF334155),
        incomeHeroGradient = listOf(
            Color(0xFF0F172A),
            Color(0xFF1E293B),
            Color(0xFF334155)
        ),
        expenseHeroGradient = listOf(
            Color(0xFF0F172A),
            Color(0xFF1E293B),
            Color(0xFF334155)
        )
    ),
    EXECUTIVE_SLATE_DARK(
        id = "EXECUTIVE_SLATE_DARK",
        title = "Pizarra Ejecutiva",
        isDark = true,
        previewBackground = Color(0xFF0B1120),
        previewSurface = Color(0xFF131C2E),
        previewPrimary = Color(0xFF9FB4CE),
        previewSecondary = Color(0xFFE3A174),
        previewTertiary = Color(0xFF64748B),
        incomeHeroGradient = listOf(
            Color(0xFF0B1120),
            Color(0xFF162235),
            Color(0xFF24344D)
        ),
        expenseHeroGradient = listOf(
            Color(0xFF0B1120),
            Color(0xFF162235),
            Color(0xFF24344D)
        )
    );
}

private val ExecutiveSlateLightColorScheme = lightColorScheme(
    primary = Color(0xFF1E293B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE8EEF5),
    onPrimaryContainer = Color(0xFF0F172A),
    secondary = Color(0xFFB45E3B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF6EFEA),
    onSecondaryContainer = Color(0xFF3B2418),
    tertiary = Color(0xFF334155),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEDF2F7),
    onTertiaryContainer = Color(0xFF1E293B),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    background = SurfaceLight,
    onBackground = OnSurfaceLight,
    surface = SurfaceCardLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = Color(0xFFF1F5F9),
    surfaceContainerHigh = Color(0xFFE8EEF3),
    surfaceContainerHighest = Color(0xFFDFE6EE),
    outline = Color(0xFF94A3B8),
    outlineVariant = Color(0xFFDCE3EB),
    inverseSurface = Color(0xFF0F172A),
    inverseOnSurface = Color(0xFFF8FAFC),
    inversePrimary = Color(0xFF9FB4CE)
)

private val ExecutiveSlateDarkColorScheme = darkColorScheme(
    primary = Color(0xFF9FB4CE),
    onPrimary = Color(0xFF0B1120),
    primaryContainer = Color(0xFF1E293B),
    onPrimaryContainer = Color(0xFFE2E8F0),
    secondary = Color(0xFFE3A174),
    onSecondary = Color(0xFF2E1A0E),
    secondaryContainer = Color(0xFF2E221B),
    onSecondaryContainer = Color(0xFFF6E3D4),
    tertiary = Color(0xFF64748B),
    onTertiary = Color(0xFFF8FAFC),
    tertiaryContainer = Color(0xFF1E293B),
    onTertiaryContainer = Color(0xFFCBD5E1),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
    background = Color(0xFF0B1120),
    onBackground = OnSurfaceDark,
    surface = SurfaceCardDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    surfaceContainerLowest = Color(0xFF080D17),
    surfaceContainerLow = Color(0xFF0F1726),
    surfaceContainer = Color(0xFF162033),
    surfaceContainerHigh = Color(0xFF1E2B42),
    surfaceContainerHighest = Color(0xFF283752),
    outline = Color(0xFF334155),
    outlineVariant = Color(0xFF1E293B),
    inverseSurface = Color(0xFFF1F5F9),
    inverseOnSurface = Color(0xFF0F172A),
    inversePrimary = Color(0xFF1E293B)
)

fun FinFlowThemePreset.toColorScheme(): ColorScheme {
    return if (isDark) ExecutiveSlateDarkColorScheme else ExecutiveSlateLightColorScheme
}

val LocalFinFlowThemePreset = staticCompositionLocalOf { FinFlowThemePreset.EXECUTIVE_SLATE }

enum class AppThemeMode(val label: String) {
    SYSTEM("Automático"),
    LIGHT("Modo Claro"),
    DARK("Modo Oscuro")
}

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MyApplicationTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val systemInDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        AppThemeMode.SYSTEM -> systemInDark
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    val resolvedPreset = if (useDark) {
        FinFlowThemePreset.EXECUTIVE_SLATE_DARK
    } else {
        FinFlowThemePreset.EXECUTIVE_SLATE
    }
    val colorScheme = resolvedPreset.toColorScheme()
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = !useDark
                insetsController.isAppearanceLightNavigationBars = !useDark
            }
        }
    }

    CompositionLocalProvider(LocalFinFlowThemePreset provides resolvedPreset) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}
