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

// Refined Executive Outflow Palette (replaces harsh alarm-red across normal expense UI)
val TerracottaExpense = Color(0xFFB45E3B)
val TerracottaExpenseContainer = Color(0xFFF3ECE8)
val OnTerracottaExpenseContainer = Color(0xFF3B2418)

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

// Unified Inflow / Positive semantic tokens (refined emerald)
val InflowEmerald: Color
    @Composable
    get() = if (isDarkThemeActive) Color(0xFF34D399) else Color(0xFF059669)

val InflowEmeraldContainer: Color
    @Composable
    get() = if (isDarkThemeActive) Color(0xFF0F2E25) else Color(0xFFE7F5EF)

val OnInflowEmeraldContainer: Color
    @Composable
    get() = if (isDarkThemeActive) Color(0xFF6EE7B7) else Color(0xFF065F46)

// Unified Outflow / Expense semantic tokens (calm architectural slate-indigo & warm copper)
val OutflowSlate: Color
    @Composable
    get() = if (isDarkThemeActive) Color(0xFF9FB4CE) else Color(0xFF334155)

val OutflowSlateContainer: Color
    @Composable
    get() = if (isDarkThemeActive) Color(0xFF1E293B) else Color(0xFFEDF2F7)

val OnOutflowSlateContainer: Color
    @Composable
    get() = if (isDarkThemeActive) Color(0xFFE2E8F0) else Color(0xFF1E293B)

val OutflowCopper: Color
    @Composable
    get() = if (isDarkThemeActive) Color(0xFFE3A174) else Color(0xFFB45E3B)

val OutflowCopperContainer: Color
    @Composable
    get() = if (isDarkThemeActive) Color(0xFF2E221B) else Color(0xFFF6EFEA)

// Light Mode Base Surfaces (Alabaster & Pure White Hierarchy)
val SurfaceLight = Color(0xFFF4F6F8)
val SurfaceCardLight = Color(0xFFFFFFFF)
val SurfaceVariantLight = Color(0xFFEAEFF3)
val OnSurfaceLight = Color(0xFF0F172A)
val OnSurfaceVariantLight = Color(0xFF475569)

// Dark Mode Base Surfaces (Abyssal Slate Hierarchy)
val SurfaceDark = Color(0xFF0B111E)
val SurfaceCardDark = Color(0xFF131C2E)
val SurfaceVariantDark = Color(0xFF1E293B)
val OnSurfaceDark = Color(0xFFF1F5F9)
val OnSurfaceVariantDark = Color(0xFF94A3B8)
