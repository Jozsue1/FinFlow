package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

// ---------------------------------------------------------------------------
// 1. ESMERALDA IMPERIAL (Executive Light Emerald & Warm Gold)
// ---------------------------------------------------------------------------
val EmeraldPrimary = Color(0xFF065F46)
val EmeraldPrimaryContainer = Color(0xFFD1FAE5)
val OnEmeraldPrimaryContainer = Color(0xFF022C22)

val GoldSecondary = Color(0xFFD97706)
val GoldSecondaryContainer = Color(0xFFFEF3C7)
val OnGoldSecondaryContainer = Color(0xFF451A03)

val TealTertiary = Color(0xFF0D9488)
val TealTertiaryContainer = Color(0xFFCCFBF1)
val OnTealTertiaryContainer = Color(0xFF134E4A)

val TerracottaExpense = Color(0xFFDC2626)
val TerracottaExpenseContainer = Color(0xFFFEE2E2)
val OnTerracottaExpenseContainer = Color(0xFF7F1D1D)

// ---------------------------------------------------------------------------
// 2. ZAFIRO MEDIANOCHE (Deep Fintech Navy & Luminous Mint-Cyan)
// ---------------------------------------------------------------------------
val EmeraldDarkPrimary = Color(0xFF34D399)
val EmeraldDarkPrimaryContainer = Color(0xFF064E3B)
val OnEmeraldDarkPrimaryContainer = Color(0xFFD1FAE5)

// ---------------------------------------------------------------------------
// Dynamic Semantic Helpers
// ---------------------------------------------------------------------------
val isDarkThemeActive: Boolean
    @Composable
    get() = MaterialTheme.colorScheme.background.luminance() < 0.5f

val AmberPending: Color
    @Composable
    get() = if (isDarkThemeActive) Color(0xFFFBBF24) else Color(0xFFD97706)

val AmberPendingContainer: Color
    @Composable
    get() = if (isDarkThemeActive) Color(0xFF3F2E12) else Color(0xFFFEF3C7)

val OnAmberPendingContainer: Color
    @Composable
    get() = if (isDarkThemeActive) Color(0xFFFDE68A) else Color(0xFF78350F)

// Light Mode Base Surfaces (Alabaster & Pure White Hierarchy)
val SurfaceLight = Color(0xFFF4F7F6)
val SurfaceCardLight = Color(0xFFFFFFFF)
val SurfaceVariantLight = Color(0xFFE8F0ED)
val OnSurfaceLight = Color(0xFF0F172A)
val OnSurfaceVariantLight = Color(0xFF475569)

// Dark Mode Base Surfaces (Abyssal Slate Hierarchy)
val SurfaceDark = Color(0xFF0B111E)
val SurfaceCardDark = Color(0xFF131C2E)
val SurfaceVariantDark = Color(0xFF1E293B)
val OnSurfaceDark = Color(0xFFF1F5F9)
val OnSurfaceVariantDark = Color(0xFF94A3B8)
