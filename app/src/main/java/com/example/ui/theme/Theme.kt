package com.example.ui.theme

import android.app.Activity
import android.content.Context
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
 * 6 professionally structured, production-grade architectural themes for FinFlow:
 * - Light Themes:
 *   1. EMERALD_CLARITY: Executive forest emerald, warm gold & alabaster surfaces
 *   2. NORDIC_INDIGO: Corporate royal indigo, emerald accent & cool porcelain surfaces
 *   3. TERRACOTTA_WARM: Artisanal roasted terracotta, golden ochre & warm linen surfaces
 * - Dark Themes:
 *   4. MIDNIGHT_SAPPHIRE: Deep fintech navy-sapphire with luminous mint-emerald & cyan
 *   5. OBSIDIAN_GOLD: Luxury carbon-obsidian with brushed champagne gold & warm platinum
 *   6. ROYAL_AMETHYST: Modern gunmetal slate with electric cobalt-indigo & teal
 */
enum class FinFlowThemePreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val categoryBadge: String,
    val isDark: Boolean,
    val previewBackground: Color,
    val previewSurface: Color,
    val previewPrimary: Color,
    val previewSecondary: Color,
    val previewTertiary: Color,
    val incomeHeroGradient: List<Color>,
    val expenseHeroGradient: List<Color>
) {
    EMERALD_CLARITY(
        id = "EMERALD_CLARITY",
        title = "Esmeralda Imperial",
        subtitle = "Verde bosque ejecutivo, oro cálido y superficies de alabastro",
        categoryBadge = "Claro Ejecutivo",
        isDark = false,
        previewBackground = Color(0xFFF4F7F6),
        previewSurface = Color(0xFFFFFFFF),
        previewPrimary = Color(0xFF065F46),
        previewSecondary = Color(0xFFD97706),
        previewTertiary = Color(0xFF0D9488),
        incomeHeroGradient = listOf(
            Color(0xFF042F24),
            Color(0xFF064E3B),
            Color(0xFF059669)
        ),
        expenseHeroGradient = listOf(
            Color(0xFF0F172A),
            Color(0xFF1E293B),
            Color(0xFF334155)
        )
    ),
    NORDIC_INDIGO(
        id = "NORDIC_INDIGO",
        title = "Índigo Corporativo",
        subtitle = "Azul real financiero, esmeralda nórdico y porcelana fría",
        categoryBadge = "Claro Corporativo",
        isDark = false,
        previewBackground = Color(0xFFF4F6FB),
        previewSurface = Color(0xFFFFFFFF),
        previewPrimary = Color(0xFF1D4ED8),
        previewSecondary = Color(0xFF059669),
        previewTertiary = Color(0xFF6D28D9),
        incomeHeroGradient = listOf(
            Color(0xFF0F172A),
            Color(0xFF1E3A8A),
            Color(0xFF2563EB)
        ),
        expenseHeroGradient = listOf(
            Color(0xFF0F172A),
            Color(0xFF1E293B),
            Color(0xFF3B4D66)
        )
    ),
    TERRACOTTA_WARM(
        id = "TERRACOTTA_WARM",
        title = "Arena y Terracota",
        subtitle = "Terracota tostado, ocre dorado y lino crema artesanal",
        categoryBadge = "Claro Cálido",
        isDark = false,
        previewBackground = Color(0xFFFAF5EE),
        previewSurface = Color(0xFFFFFDF9),
        previewPrimary = Color(0xFF9A3412),
        previewSecondary = Color(0xFFD97706),
        previewTertiary = Color(0xFF3F6212),
        incomeHeroGradient = listOf(
            Color(0xFF431407),
            Color(0xFF7C2D12),
            Color(0xFFB45309)
        ),
        expenseHeroGradient = listOf(
            Color(0xFF1C1917),
            Color(0xFF292524),
            Color(0xFF44403C)
        )
    ),
    MIDNIGHT_SAPPHIRE(
        id = "MIDNIGHT_SAPPHIRE",
        title = "Zafiro Medianoche",
        subtitle = "Azul abisal profundo con jade luminoso y cian acero",
        categoryBadge = "Oscuro Fintech",
        isDark = true,
        previewBackground = Color(0xFF0B111E),
        previewSurface = Color(0xFF131C2E),
        previewPrimary = Color(0xFF34D399),
        previewSecondary = Color(0xFF38BDF8),
        previewTertiary = Color(0xFF818CF8),
        incomeHeroGradient = listOf(
            Color(0xFF071923),
            Color(0xFF0B2938),
            Color(0xFF0F3D3E)
        ),
        expenseHeroGradient = listOf(
            Color(0xFF0B1120),
            Color(0xFF162235),
            Color(0xFF24344D)
        )
    ),
    OBSIDIAN_GOLD(
        id = "OBSIDIAN_GOLD",
        title = "Obsidiana y Oro",
        subtitle = "Carbón obsidiana de alto contraste con oro champán y platino",
        categoryBadge = "Oscuro Luxury",
        isDark = true,
        previewBackground = Color(0xFF0E0E11),
        previewSurface = Color(0xFF17171C),
        previewPrimary = Color(0xFFE5C158),
        previewSecondary = Color(0xFFC4B5A6),
        previewTertiary = Color(0xFF6EE7B7),
        incomeHeroGradient = listOf(
            Color(0xFF171511),
            Color(0xFF262118),
            Color(0xFF382F1E)
        ),
        expenseHeroGradient = listOf(
            Color(0xFF0E0E11),
            Color(0xFF1C1C22),
            Color(0xFF2E2E38)
        )
    ),
    ROYAL_AMETHYST(
        id = "ROYAL_AMETHYST",
        title = "Cobalto y Grafito",
        subtitle = "Pizarra titanio con índigo eléctrico y turquesa mineral",
        categoryBadge = "Oscuro Moderno",
        isDark = true,
        previewBackground = Color(0xFF0D0F17),
        previewSurface = Color(0xFF161926),
        previewPrimary = Color(0xFF818CF8),
        previewSecondary = Color(0xFF2DD4BF),
        previewTertiary = Color(0xFFF472B6),
        incomeHeroGradient = listOf(
            Color(0xFF131629),
            Color(0xFF1E2243),
            Color(0xFF282D5C)
        ),
        expenseHeroGradient = listOf(
            Color(0xFF0E1019),
            Color(0xFF1A1F33),
            Color(0xFF2C3454)
        )
    );

    companion object {
        fun fromId(id: String?): FinFlowThemePreset {
            return entries.find { it.id.equals(id, ignoreCase = true) } ?: EMERALD_CLARITY
        }
    }
}

// 1. Esmeralda Imperial (Executive Light)
private val EmeraldClarityColorScheme = lightColorScheme(
    primary = Color(0xFF065F46),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1FAE5),
    onPrimaryContainer = Color(0xFF022C22),
    secondary = Color(0xFFD97706),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFEF3C7),
    onSecondaryContainer = Color(0xFF451A03),
    tertiary = Color(0xFF0D9488),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCCFBF1),
    onTertiaryContainer = Color(0xFF134E4A),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    background = Color(0xFFF4F7F6),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE8F0ED),
    onSurfaceVariant = Color(0xFF475569),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8FAF9),
    surfaceContainer = Color(0xFFF1F5F3),
    surfaceContainerHigh = Color(0xFFE8F0ED),
    surfaceContainerHighest = Color(0xFFDFE8E4),
    outline = Color(0xFF94A3B8),
    outlineVariant = Color(0xFFDCE5E1),
    inverseSurface = Color(0xFF0F172A),
    inverseOnSurface = Color(0xFFF8FAFC),
    inversePrimary = Color(0xFF34D399)
)

// 2. Índigo Corporativo (Corporate Light)
private val NordicIndigoColorScheme = lightColorScheme(
    primary = Color(0xFF1D4ED8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = Color(0xFF059669),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF064E3B),
    tertiary = Color(0xFF6D28D9),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEDE9FE),
    onTertiaryContainer = Color(0xFF4C1D95),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    background = Color(0xFFF4F6FB),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE9EEF7),
    onSurfaceVariant = Color(0xFF475569),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = Color(0xFFF1F5F9),
    surfaceContainerHigh = Color(0xFFE2E8F0),
    surfaceContainerHighest = Color(0xFFCBD5E1),
    outline = Color(0xFF94A3B8),
    outlineVariant = Color(0xFFDCE3EE),
    inverseSurface = Color(0xFF0F172A),
    inverseOnSurface = Color(0xFFF8FAFC),
    inversePrimary = Color(0xFF60A5FA)
)

// 3. Arena y Terracota (Artisanal Warm Light)
private val TerracottaWarmColorScheme = lightColorScheme(
    primary = Color(0xFF9A3412),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFEDD5),
    onPrimaryContainer = Color(0xFF431407),
    secondary = Color(0xFFB45309),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFEF3C7),
    onSecondaryContainer = Color(0xFF78350F),
    tertiary = Color(0xFF3F6212),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFECFCCB),
    onTertiaryContainer = Color(0xFF1A2E05),
    error = Color(0xFFB91C1C),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    background = Color(0xFFFAF5EE),
    onBackground = Color(0xFF271710),
    surface = Color(0xFFFFFDF9),
    onSurface = Color(0xFF271710),
    surfaceVariant = Color(0xFFF3E9DC),
    onSurfaceVariant = Color(0xFF6B5344),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFCF8F2),
    surfaceContainer = Color(0xFFF6EFE6),
    surfaceContainerHigh = Color(0xFFEEE4D7),
    surfaceContainerHighest = Color(0xFFE5D8C8),
    outline = Color(0xFFC4B09D),
    outlineVariant = Color(0xFFE6D8C8),
    inverseSurface = Color(0xFF271710),
    inverseOnSurface = Color(0xFFFAF5EE),
    inversePrimary = Color(0xFFFB923C)
)

// 4. Zafiro Medianoche (Fintech Navy Dark)
private val MidnightSapphireColorScheme = darkColorScheme(
    primary = Color(0xFF34D399),
    onPrimary = Color(0xFF022C22),
    primaryContainer = Color(0xFF064E3B),
    onPrimaryContainer = Color(0xFFD1FAE5),
    secondary = Color(0xFF38BDF8),
    onSecondary = Color(0xFF082F49),
    secondaryContainer = Color(0xFF0C4A6E),
    onSecondaryContainer = Color(0xFFE0F2FE),
    tertiary = Color(0xFF818CF8),
    onTertiary = Color(0xFF1E1B4B),
    tertiaryContainer = Color(0xFF312E81),
    onTertiaryContainer = Color(0xFFE0E7FF),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
    background = Color(0xFF0B111E),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF131C2E),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF1E293B),
    onSurfaceVariant = Color(0xFF94A3B8),
    surfaceContainerLowest = Color(0xFF080D17),
    surfaceContainerLow = Color(0xFF0F1726),
    surfaceContainer = Color(0xFF162033),
    surfaceContainerHigh = Color(0xFF1E2B42),
    surfaceContainerHighest = Color(0xFF283752),
    outline = Color(0xFF334155),
    outlineVariant = Color(0xFF1E293B),
    inverseSurface = Color(0xFFF1F5F9),
    inverseOnSurface = Color(0xFF0F172A),
    inversePrimary = Color(0xFF059669)
)

// 5. Obsidiana y Oro (Luxury Obsidian Dark)
private val ObsidianGoldColorScheme = darkColorScheme(
    primary = Color(0xFFE5C158),
    onPrimary = Color(0xFF261C04),
    primaryContainer = Color(0xFF423310),
    onPrimaryContainer = Color(0xFFFEF0C7),
    secondary = Color(0xFFC4B5A6),
    onSecondary = Color(0xFF241E18),
    secondaryContainer = Color(0xFF383028),
    onSecondaryContainer = Color(0xFFEDE4DB),
    tertiary = Color(0xFF6EE7B7),
    onTertiary = Color(0xFF052E16),
    tertiaryContainer = Color(0xFF14532D),
    onTertiaryContainer = Color(0xFFD1FAE5),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF691B1B),
    onErrorContainer = Color(0xFFFEE2E2),
    background = Color(0xFF0E0E11),
    onBackground = Color(0xFFF3EFEA),
    surface = Color(0xFF17171C),
    onSurface = Color(0xFFF3EFEA),
    surfaceVariant = Color(0xFF24242C),
    onSurfaceVariant = Color(0xFFA8A29E),
    surfaceContainerLowest = Color(0xFF09090B),
    surfaceContainerLow = Color(0xFF131317),
    surfaceContainer = Color(0xFF1B1B21),
    surfaceContainerHigh = Color(0xFF24242C),
    surfaceContainerHighest = Color(0xFF2F2F38),
    outline = Color(0xFF44403C),
    outlineVariant = Color(0xFF292830),
    inverseSurface = Color(0xFFF3EFEA),
    inverseOnSurface = Color(0xFF17171C),
    inversePrimary = Color(0xFFB45309)
)

// 6. Cobalto y Grafito (Modern Titanium & Electric Cobalt Dark)
private val RoyalAmethystColorScheme = darkColorScheme(
    primary = Color(0xFF818CF8),
    onPrimary = Color(0xFF1E1B4B),
    primaryContainer = Color(0xFF312E81),
    onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = Color(0xFF2DD4BF),
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = Color(0xFF115E59),
    onSecondaryContainer = Color(0xFFCCFBF1),
    tertiary = Color(0xFFF472B6),
    onTertiary = Color(0xFF500724),
    tertiaryContainer = Color(0xFF831843),
    onTertiaryContainer = Color(0xFFFCE7F3),
    error = Color(0xFFFB7185),
    onError = Color(0xFF4C0519),
    errorContainer = Color(0xFF881337),
    onErrorContainer = Color(0xFFFFE4E6),
    background = Color(0xFF0D0F17),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF161926),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF222638),
    onSurfaceVariant = Color(0xFF94A3B8),
    surfaceContainerLowest = Color(0xFF08090F),
    surfaceContainerLow = Color(0xFF121420),
    surfaceContainer = Color(0xFF191C2B),
    surfaceContainerHigh = Color(0xFF222638),
    surfaceContainerHighest = Color(0xFF2D3248),
    outline = Color(0xFF3B425E),
    outlineVariant = Color(0xFF252A3D),
    inverseSurface = Color(0xFFF1F5F9),
    inverseOnSurface = Color(0xFF0D0F17),
    inversePrimary = Color(0xFF4F46E5)
)

fun FinFlowThemePreset.toColorScheme(): ColorScheme {
    return when (this) {
        FinFlowThemePreset.EMERALD_CLARITY -> EmeraldClarityColorScheme
        FinFlowThemePreset.NORDIC_INDIGO -> NordicIndigoColorScheme
        FinFlowThemePreset.TERRACOTTA_WARM -> TerracottaWarmColorScheme
        FinFlowThemePreset.MIDNIGHT_SAPPHIRE -> MidnightSapphireColorScheme
        FinFlowThemePreset.OBSIDIAN_GOLD -> ObsidianGoldColorScheme
        FinFlowThemePreset.ROYAL_AMETHYST -> RoyalAmethystColorScheme
    }
}

val LocalFinFlowThemePreset = staticCompositionLocalOf { FinFlowThemePreset.EMERALD_CLARITY }

object FinFlowThemePreferenceStore {
    private const val PREFS_NAME = "finflow_theme_prefs"
    private const val KEY_THEME_PRESET = "selected_theme_preset"

    fun loadThemePreset(context: Context): FinFlowThemePreset {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_THEME_PRESET, FinFlowThemePreset.EMERALD_CLARITY.id)
        return FinFlowThemePreset.fromId(raw)
    }

    fun saveThemePreset(context: Context, preset: FinFlowThemePreset) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_THEME_PRESET, preset.id).apply()
    }
}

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
    themePreset: FinFlowThemePreset? = null,
    content: @Composable () -> Unit
) {
    val systemInDark = isSystemInDarkTheme()
    val resolvedPreset = themePreset ?: when (themeMode) {
        AppThemeMode.SYSTEM -> if (systemInDark) FinFlowThemePreset.MIDNIGHT_SAPPHIRE else FinFlowThemePreset.EMERALD_CLARITY
        AppThemeMode.LIGHT -> FinFlowThemePreset.EMERALD_CLARITY
        AppThemeMode.DARK -> FinFlowThemePreset.MIDNIGHT_SAPPHIRE
    }
    val colorScheme = resolvedPreset.toColorScheme()
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = !resolvedPreset.isDark
                insetsController.isAppearanceLightNavigationBars = !resolvedPreset.isDark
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
