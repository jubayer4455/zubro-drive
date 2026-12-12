package com.zubro.drive.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zubro.drive.data.db.AppThemeMode
import com.zubro.drive.ui.theme.VaultBorder
import com.zubro.drive.ui.theme.VaultEmerald
import com.zubro.drive.ui.theme.VaultEmeraldContainer
import com.zubro.drive.ui.theme.VaultSurface
import com.zubro.drive.ui.theme.VaultSurfaceElevated
import com.zubro.drive.ui.theme.VaultTextPrimary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var idx = 0
    while (value >= 1024.0 && idx < units.lastIndex) {
        value /= 1024.0
        idx++
    }
    return if (idx == 0) "$bytes B" else String.format(Locale.US, "%.1f %s", value, units[idx])
}

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return ""
    val totalSec = ms / 1000L
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%d:%02d", m, s)
}

fun formatDateShort(epochMs: Long): String {
    val sdf = SimpleDateFormat("dd MMM yyyy", Locale.US)
    return sdf.format(Date(epochMs))
}

fun formatDateGroupHeader(epochMs: Long): String {
    val sdf = SimpleDateFormat("MMMM yyyy", Locale.US)
    return sdf.format(Date(epochMs))
}

data class PasswordStrength(val score: Int, val label: String, val color: Color)

fun evaluatePasswordStrength(
    pw: String,
    strongColor: Color = Color(0xFF09090B),
    midColor: Color = Color(0xFF52525B)
): PasswordStrength {
    if (pw.isEmpty()) return PasswordStrength(0, "Minimum 8 characters", Color(0xFF71717A))
    var score = 0
    if (pw.length >= 8) score++
    if (pw.length >= 12) score++
    if (pw.any { it.isUpperCase() } && pw.any { it.isLowerCase() }) score++
    if (pw.any { it.isDigit() }) score++
    if (pw.any { !it.isLetterOrDigit() }) score++

    return when {
        pw.length < 8 -> PasswordStrength(1, "Too short (min 8 chars)", Color(0xFFDC2626))
        score <= 2 -> PasswordStrength(2, "Fair — add numbers or symbols", Color(0xFFB45309))
        score == 3 -> PasswordStrength(3, "Good", midColor)
        else -> PasswordStrength(4, "Strong 256-bit Vault Key", strongColor)
    }
}

@Composable
fun StatusPill(
    text: String,
    icon: ImageVector? = null,
    accent: Color = VaultEmerald,
    container: Color = VaultEmeraldContainer,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = container,
        shape = RoundedCornerShape(99.dp),
        border = BorderStroke(1.dp, VaultBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                color = accent
            )
        }
    }
}

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        color = VaultSurfaceElevated,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, VaultBorder)
    ) {
        Box(modifier = Modifier.padding(16.dp)) {
            content()
        }
    }
}

fun themeModeIcon(mode: AppThemeMode): ImageVector = when (mode) {
    AppThemeMode.SYSTEM -> Icons.Outlined.BrightnessAuto
    AppThemeMode.LIGHT_WHITE -> Icons.Outlined.LightMode
    AppThemeMode.OLED_BLACK -> Icons.Outlined.DarkMode
}

fun themeModeShortLabel(mode: AppThemeMode): String = when (mode) {
    AppThemeMode.SYSTEM -> "Auto"
    AppThemeMode.LIGHT_WHITE -> "Light"
    AppThemeMode.OLED_BLACK -> "Dark"
}

@Composable
fun ThemeModeCycleButton(
    themeMode: AppThemeMode,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        color = VaultSurface,
        shape = RoundedCornerShape(99.dp),
        border = BorderStroke(1.dp, VaultBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = themeModeIcon(themeMode),
                contentDescription = "Theme: ${themeModeShortLabel(themeMode)}",
                tint = VaultTextPrimary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = themeModeShortLabel(themeMode),
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                color = VaultTextPrimary
            )
        }
    }
}
