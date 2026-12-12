package com.zubro.drive.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val ZubroVaultColorScheme = darkColorScheme(
    primary = VaultEmerald,
    onPrimary = VaultCanvas,
    primaryContainer = VaultEmeraldContainer,
    onPrimaryContainer = VaultTextPrimary,
    secondary = VaultAmber,
    onSecondary = VaultCanvas,
    secondaryContainer = VaultAmberContainer,
    onSecondaryContainer = VaultTextPrimary,
    tertiary = VaultBlue,
    background = VaultCanvas,
    onBackground = VaultTextPrimary,
    surface = VaultSurface,
    onSurface = VaultTextPrimary,
    surfaceVariant = VaultSurfaceElevated,
    onSurfaceVariant = VaultTextMuted,
    outline = VaultBorder,
    outlineVariant = VaultBorder,
    error = VaultDanger,
    onError = VaultTextPrimary,
    errorContainer = VaultDangerContainer
)

@Composable
fun ZubroDriveTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ZubroVaultColorScheme,
        typography = Typography,
        content = content
    )
}
