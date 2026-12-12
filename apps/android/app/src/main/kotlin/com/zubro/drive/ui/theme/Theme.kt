package com.zubro.drive.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.zubro.drive.data.db.AppThemeMode

private fun buildLightColorScheme(tokens: ZubroColorTokens) = lightColorScheme(
    primary = tokens.accent,
    onPrimary = tokens.onAccent,
    primaryContainer = tokens.accentContainer,
    onPrimaryContainer = tokens.textPrimary,
    secondary = tokens.textMuted,
    onSecondary = tokens.canvas,
    secondaryContainer = tokens.surface,
    onSecondaryContainer = tokens.textPrimary,
    tertiary = tokens.blue,
    background = tokens.canvas,
    onBackground = tokens.textPrimary,
    surface = tokens.surfaceElevated,
    onSurface = tokens.textPrimary,
    surfaceVariant = tokens.surface,
    onSurfaceVariant = tokens.textMuted,
    outline = tokens.border,
    outlineVariant = tokens.border,
    error = tokens.danger,
    onError = tokens.canvas,
    errorContainer = tokens.dangerContainer
)

private fun buildDarkColorScheme(tokens: ZubroColorTokens) = darkColorScheme(
    primary = tokens.accent,
    onPrimary = tokens.onAccent,
    primaryContainer = tokens.accentContainer,
    onPrimaryContainer = tokens.textPrimary,
    secondary = tokens.textMuted,
    onSecondary = tokens.canvas,
    secondaryContainer = tokens.surfaceElevated,
    onSecondaryContainer = tokens.textPrimary,
    tertiary = tokens.blue,
    background = tokens.canvas,
    onBackground = tokens.textPrimary,
    surface = tokens.surface,
    onSurface = tokens.textPrimary,
    surfaceVariant = tokens.surfaceElevated,
    onSurfaceVariant = tokens.textMuted,
    outline = tokens.border,
    outlineVariant = tokens.border,
    error = tokens.danger,
    onError = tokens.canvas,
    errorContainer = tokens.dangerContainer
)

@Composable
fun ZubroDriveTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT_WHITE -> false
        AppThemeMode.OLED_BLACK -> true
    }
    val tokens = if (isDark) OledBlackTokens else LightWhiteTokens
    val colorScheme = if (tokens.isDark) buildDarkColorScheme(tokens) else buildLightColorScheme(tokens)

    CompositionLocalProvider(LocalZubroColors provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
