package com.zubro.drive.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

data class ZubroColorTokens(
    val isDark: Boolean,
    val canvas: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val border: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val textDim: Color,
    val accent: Color,
    val onAccent: Color,
    val accentContainer: Color,
    val amber: Color,
    val amberContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val blue: Color
)

val LightWhiteTokens = ZubroColorTokens(
    isDark = false,
    canvas = Color(0xFFFFFFFF),
    surface = Color(0xFFF6F6F8),
    surfaceElevated = Color(0xFFFFFFFF),
    border = Color(0xFFE4E4E9),
    textPrimary = Color(0xFF09090B),
    textMuted = Color(0xFF52525B),
    textDim = Color(0xFF71717A),
    accent = Color(0xFF09090B),
    onAccent = Color(0xFFFFFFFF),
    accentContainer = Color(0xFFEEEEF2),
    amber = Color(0xFFB45309),
    amberContainer = Color(0xFFFEF3C7),
    danger = Color(0xFFDC2626),
    dangerContainer = Color(0xFFFEE2E2),
    blue = Color(0xFF27272A)
)

val OledBlackTokens = ZubroColorTokens(
    isDark = true,
    canvas = Color(0xFF000000),
    surface = Color(0xFF0B0B0D),
    surfaceElevated = Color(0xFF141418),
    border = Color(0xFF24242B),
    textPrimary = Color(0xFFFAFAFA),
    textMuted = Color(0xFFA1A1AA),
    textDim = Color(0xFF71717A),
    accent = Color(0xFFFFFFFF),
    onAccent = Color(0xFF09090B),
    accentContainer = Color(0xFF1E1E24),
    amber = Color(0xFFF59E0B),
    amberContainer = Color(0xFF2A200B),
    danger = Color(0xFFF87171),
    dangerContainer = Color(0xFF2B1214),
    blue = Color(0xFFD4D4D8)
)

val LocalZubroColors = staticCompositionLocalOf { LightWhiteTokens }

val VaultCanvas: Color @Composable @ReadOnlyComposable get() = LocalZubroColors.current.canvas
val VaultSurface: Color @Composable @ReadOnlyComposable get() = LocalZubroColors.current.surface
val VaultSurfaceElevated: Color @Composable @ReadOnlyComposable get() = LocalZubroColors.current.surfaceElevated
val VaultBorder: Color @Composable @ReadOnlyComposable get() = LocalZubroColors.current.border
val VaultTextPrimary: Color @Composable @ReadOnlyComposable get() = LocalZubroColors.current.textPrimary
val VaultTextMuted: Color @Composable @ReadOnlyComposable get() = LocalZubroColors.current.textMuted
val VaultTextDim: Color @Composable @ReadOnlyComposable get() = LocalZubroColors.current.textDim
val VaultEmerald: Color @Composable @ReadOnlyComposable get() = LocalZubroColors.current.accent
val VaultOnAccent: Color @Composable @ReadOnlyComposable get() = LocalZubroColors.current.onAccent
val VaultEmeraldContainer: Color @Composable @ReadOnlyComposable get() = LocalZubroColors.current.accentContainer
val VaultAmber: Color @Composable @ReadOnlyComposable get() = LocalZubroColors.current.amber
val VaultAmberContainer: Color @Composable @ReadOnlyComposable get() = LocalZubroColors.current.amberContainer
val VaultDanger: Color @Composable @ReadOnlyComposable get() = LocalZubroColors.current.danger
val VaultDangerContainer: Color @Composable @ReadOnlyComposable get() = LocalZubroColors.current.dangerContainer
val VaultBlue: Color @Composable @ReadOnlyComposable get() = LocalZubroColors.current.blue
