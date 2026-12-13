package com.zubro.drive.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.zubro.drive.BuildConfig
import com.zubro.drive.DriveUiState
import com.zubro.drive.data.db.AppThemeMode
import com.zubro.drive.data.db.StealthLauncherAlias
import com.zubro.drive.engine.DeviceMediaBucket
import com.zubro.drive.telegram.TgAuthState
import com.zubro.drive.ui.common.SectionCard
import com.zubro.drive.ui.common.formatBytes
import com.zubro.drive.ui.theme.VaultAmber
import com.zubro.drive.ui.theme.VaultBorder
import com.zubro.drive.ui.theme.VaultDanger
import com.zubro.drive.ui.theme.VaultEmerald
import com.zubro.drive.ui.theme.VaultOnAccent
import com.zubro.drive.ui.theme.VaultSurface
import com.zubro.drive.ui.theme.VaultSurfaceElevated
import com.zubro.drive.ui.theme.VaultTextDim
import com.zubro.drive.ui.theme.VaultTextMuted
import com.zubro.drive.ui.theme.VaultTextPrimary

@Composable
fun VaultSettingsScreen(
    state: DriveUiState,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetStealthAlias: (StealthLauncherAlias) -> Unit,
    onToggleBiometrics: (FragmentActivity, Boolean) -> Unit,
    onChangeMasterPassword: (oldPw: String, newPw: String) -> Unit,
    onRegenerateRecoveryCode: () -> Unit,
    onConfigureDuressPassword: (duressPw: String) -> Unit,
    onDisableDuressPassword: () -> Unit,
    onUpdateSecurityPrefs: (flagSecure: Boolean, autoLockMinutes: Int) -> Unit,
    onToggleBucket: (DeviceMediaBucket) -> Unit,
    onUpdateAutoBackupPrefs: (
        wifiOnly: Boolean,
        chargingOnly: Boolean,
        includeVideos: Boolean,
        whileLocked: Boolean,
        autoIndexEveryN: Int
    ) -> Unit,
    onRunAutoBackupNow: () -> Unit,
    onScanSpaceCleaner: () -> Unit,
    onCheckForUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    onBackupIndexNowAuto: () -> Unit,
    onExportOfflineIndexRequest: (masterPassword: String) -> Unit,
    onImportOfflineIndexRequest: (masterPassword: String) -> Unit,
    onClearTempCache: () -> Unit,
    onLockOrSwitchAccount: () -> Unit,
    onDisconnectTelegram: () -> Unit,
    onOpenTelegramSetup: () -> Unit
) {
    val profile = state.activeProfile ?: return
    val context = LocalContext.current
    val activity = context as? FragmentActivity

    var showChangePwDialog by remember { mutableStateOf(false) }
    var showDuressDialog by remember { mutableStateOf(false) }
    var pendingIndexAction by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Account Identity & Storage Analytics
        SectionCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(profile.displayName, style = MaterialTheme.typography.titleLarge)
                        Text(
                            "@${profile.username} · Keyring ${profile.importedFileKeysWrappedB64.size + 1} · OCR ${state.stats.ocrIndexedFiles}",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = VaultTextMuted
                        )
                    }
                    OutlinedButton(
                        onClick = onLockOrSwitchAccount,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, VaultBorder)
                    ) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(16.dp), tint = VaultTextPrimary)
                        Spacer(Modifier.width(6.dp))
                        Text("Lock / Switch", color = VaultTextPrimary)
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatMiniTile("Encrypted Cloud", formatBytes(state.stats.totalBytesStoredOnTelegram), Modifier.weight(1f))
                    StatMiniTile("Files / Notes", "${state.stats.totalFiles} / ${state.stats.totalNotes}", Modifier.weight(1f))
                    StatMiniTile("Offline Vault", formatBytes(state.stats.offlinePinnedBytes), Modifier.weight(1f))
                }

                val totalBarBytes = (state.stats.imageBytes + state.stats.videoBytes + state.stats.documentBytes + state.stats.audioBytes + state.stats.trashedBytes).coerceAtLeast(1L)
                if (state.stats.totalFiles > 0 || state.stats.trashedFiles > 0) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(VaultSurface)
                        ) {
                            val segments = listOf(
                                state.stats.imageBytes to VaultEmerald,
                                state.stats.videoBytes to VaultTextMuted,
                                state.stats.documentBytes to VaultTextDim,
                                state.stats.audioBytes to VaultBorder,
                                state.stats.trashedBytes to VaultDanger
                            )
                            segments.forEach { (bytes, color) ->
                                val w = (bytes.toFloat() / totalBarBytes.toFloat())
                                if (w > 0.01f) {
                                    Box(modifier = Modifier.weight(w).fillMaxHeight().background(color))
                                }
                            }
                        }
                        Text(
                            text = "Photos ${formatBytes(state.stats.imageBytes)} · Video ${formatBytes(state.stats.videoBytes)} · Docs ${formatBytes(state.stats.documentBytes)} · Trash ${formatBytes(state.stats.trashedBytes)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = VaultTextMuted
                        )
                    }
                }
            }
        }

        // Monochrome White & Black Appearance + Stealth Icon
        SectionCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Contrast, contentDescription = null, tint = VaultTextPrimary)
                    Text("White & Black Appearance", style = MaterialTheme.typography.titleMedium)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(
                        AppThemeMode.SYSTEM to "Auto System",
                        AppThemeMode.LIGHT_WHITE to "White",
                        AppThemeMode.OLED_BLACK to "OLED Black"
                    ).forEach { (mode, lbl) ->
                        val active = state.uiPrefs.themeMode == mode
                        Surface(
                            modifier = Modifier.weight(1f).clickable { onSetThemeMode(mode) },
                            color = if (active) VaultEmerald else VaultSurface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (active) VaultEmerald else VaultBorder)
                        ) {
                            Text(
                                text = lbl,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (active) VaultOnAccent else VaultTextPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }
                }

                if (!state.isDecoyMode) {
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.VisibilityOff, contentDescription = null, tint = VaultTextMuted, modifier = Modifier.size(18.dp))
                        Text("Stealth App Icon Disguise", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    }
                    Text(
                        "Switch ZubroDrive's home screen launcher icon & label cleanly.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VaultTextMuted
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        StealthLauncherAlias.entries.forEach { alias ->
                            val active = state.uiPrefs.stealthAlias == alias
                            Surface(
                                modifier = Modifier.weight(1f).clickable { onSetStealthAlias(alias) },
                                color = if (active) VaultEmerald else VaultSurface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (active) VaultEmerald else VaultBorder)
                            ) {
                                Text(
                                    text = alias.displayLabel.substringBefore(" "),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) VaultOnAccent else VaultTextMuted,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // In-App Software Update Checker
        if (!state.isDecoyMode) {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.SystemUpdate, contentDescription = null, tint = VaultTextPrimary)
                            Text("App Updates", style = MaterialTheme.typography.titleMedium)
                        }
                        Text("v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelMedium, fontFamily = FontFamily.Monospace, color = VaultTextMuted)
                    }

                    if (state.updateState.updateAvailable) {
                        Text(
                            "New release ${state.updateState.tag} available (SHA-256 verified).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = VaultTextPrimary,
                            fontWeight = FontWeight.Medium
                        )
                        Button(
                            onClick = onInstallUpdate,
                            enabled = !state.updateState.isDownloading,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = VaultEmerald, contentColor = VaultOnAccent)
                        ) {
                            Text(if (state.updateState.isDownloading) "Downloading & Verifying..." else "Download & Install ${state.updateState.tag}", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        OutlinedButton(
                            onClick = onCheckForUpdate,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, VaultBorder)
                        ) {
                            Text("Check zubrodrive.vercel.app for Updates", color = VaultTextPrimary)
                        }
                    }
                }
            }
        }

        // Telegram Connection Status
        if (!state.isDecoyMode) {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.CloudDone, contentDescription = null, tint = VaultTextPrimary)
                        Text("Telegram Vault Channel", style = MaterialTheme.typography.titleMedium)
                    }
                    if (state.tgAuthState is TgAuthState.Ready && profile.vaultChatId != 0L) {
                        Text(
                            "Connected as ${state.tgUser?.fullName ?: "Telegram User"} → ${profile.vaultChatTitle}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = VaultTextMuted
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onOpenTelegramSetup, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, VaultBorder)) {
                                Text("Change Channel", color = VaultTextPrimary)
                            }
                            OutlinedButton(onClick = onDisconnectTelegram, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, VaultBorder)) {
                                Text("Disconnect", color = VaultDanger)
                            }
                        }
                    } else {
                        Text("Not connected to a Telegram storage channel yet.", style = MaterialTheme.typography.bodyMedium, color = VaultTextMuted)
                        Button(
                            onClick = onOpenTelegramSetup,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = VaultEmerald, contentColor = VaultOnAccent)
                        ) {
                            Text("Connect Telegram", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Privacy, Zero-Leak & Duress Vault Controls
        SectionCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Security, contentDescription = null, tint = VaultTextPrimary)
                    Text("Privacy & Zero-Leak Controls", style = MaterialTheme.typography.titleMedium)
                }

                if (activity != null && !state.isDecoyMode) {
                    SettingSwitchRow(
                        title = "Fingerprint / Biometric Unlock",
                        subtitle = "Hardware-backed AndroidKeyStore AES wrapping",
                        checked = profile.biometricEnabled,
                        onCheckedChange = { onToggleBiometrics(activity, it) }
                    )
                }

                SettingSwitchRow(
                    title = "Block Screenshots & Recents (FLAG_SECURE)",
                    subtitle = "Prevents screen capture & hides app preview",
                    checked = profile.flagSecureEnabled,
                    onCheckedChange = { onUpdateSecurityPrefs(it, profile.autoLockMinutes) }
                )

                Text("Auto-Lock When Backgrounded", style = MaterialTheme.typography.bodyLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Instant", 1 to "1 min", 5 to "5 min", -1 to "Manual").forEach { (mins, lbl) ->
                        val active = profile.autoLockMinutes == mins
                        Surface(
                            modifier = Modifier.clickable { onUpdateSecurityPrefs(profile.flagSecureEnabled, mins) },
                            color = if (active) VaultEmerald else VaultSurface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (active) VaultEmerald else VaultBorder)
                        ) {
                            Text(
                                text = lbl,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) VaultOnAccent else VaultTextMuted,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = { showChangePwDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, VaultBorder)
                ) {
                    Icon(Icons.Outlined.Password, contentDescription = null, modifier = Modifier.size(18.dp), tint = VaultTextPrimary)
                    Spacer(Modifier.width(8.dp))
                    Text("Change Master Password", color = VaultTextPrimary)
                }

                if (!state.isDecoyMode) {
                    OutlinedButton(
                        onClick = onRegenerateRecoveryCode,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, VaultBorder)
                    ) {
                        Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(18.dp), tint = VaultTextPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (profile.recoveryKeyEnabled) "Regenerate Forgot-Password Recovery Key" else "Generate Recovery Key (ZBR-...)",
                            color = VaultTextPrimary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { showDuressDialog = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, VaultBorder)
                        ) {
                            Text(
                                if (profile.duressEnabled) "Reset Duress PIN" else "Set Duress Vault PIN",
                                color = VaultTextPrimary
                            )
                        }
                        if (profile.duressEnabled) {
                            OutlinedButton(
                                onClick = onDisableDuressPassword,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, VaultBorder)
                            ) {
                                Text("Disable", color = VaultDanger)
                            }
                        }
                    }
                }
            }
        }

        // Auto-Backup Folders & Sealed Deposit Controls
        if (!state.isDecoyMode) {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.PhotoCamera, contentDescription = null, tint = VaultTextPrimary)
                        Text("Auto-Backup & Sealed Deposits", style = MaterialTheme.typography.titleMedium)
                    }

                    SettingSwitchRow(
                        title = "Wi-Fi Only",
                        subtitle = "Avoid mobile data charges during sync",
                        checked = profile.autoBackupWifiOnly,
                        onCheckedChange = {
                            onUpdateAutoBackupPrefs(it, profile.autoBackupChargingOnly, profile.autoBackupIncludeVideos, profile.autoBackupWhileLockedEnabled, profile.autoIndexPinEveryN)
                        }
                    )
                    SettingSwitchRow(
                        title = "While Charging Only",
                        subtitle = "Run heavy encryption while plugged in",
                        checked = profile.autoBackupChargingOnly,
                        onCheckedChange = {
                            onUpdateAutoBackupPrefs(profile.autoBackupWifiOnly, it, profile.autoBackupIncludeVideos, profile.autoBackupWhileLockedEnabled, profile.autoIndexPinEveryN)
                        }
                    )
                    SettingSwitchRow(
                        title = "Include Videos",
                        subtitle = "Back up original quality MP4/MOV clips",
                        checked = profile.autoBackupIncludeVideos,
                        onCheckedChange = {
                            onUpdateAutoBackupPrefs(profile.autoBackupWifiOnly, profile.autoBackupChargingOnly, it, profile.autoBackupWhileLockedEnabled, profile.autoIndexPinEveryN)
                        }
                    )
                    SettingSwitchRow(
                        title = "Stage Sealed Backups When Locked (ECIES)",
                        subtitle = "Uses only Public Key to encrypt new photos while locked (${state.pendingLockedDepositsCount} staged)",
                        checked = profile.autoBackupWhileLockedEnabled,
                        onCheckedChange = {
                            onUpdateAutoBackupPrefs(profile.autoBackupWifiOnly, profile.autoBackupChargingOnly, profile.autoBackupIncludeVideos, it, profile.autoIndexPinEveryN)
                        }
                    )

                    Text("Auto-Pin Recovery Index Interval", style = MaterialTheme.typography.bodyLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1 to "Every upload", 5 to "5 uploads", 10 to "10", 0 to "Manual").forEach { (n, lbl) ->
                            val active = profile.autoIndexPinEveryN == n
                            Surface(
                                modifier = Modifier.clickable {
                                    onUpdateAutoBackupPrefs(profile.autoBackupWifiOnly, profile.autoBackupChargingOnly, profile.autoBackupIncludeVideos, profile.autoBackupWhileLockedEnabled, n)
                                },
                                color = if (active) VaultEmerald else VaultSurface,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (active) VaultEmerald else VaultBorder)
                            ) {
                                Text(
                                    text = lbl,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) VaultOnAccent else VaultTextMuted,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    if (state.deviceBuckets.isEmpty()) {
                        Text(
                            "Grant media permission to select Camera / WhatsApp / Screenshots folders.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = VaultTextMuted
                        )
                    } else {
                        state.deviceBuckets.take(10).forEach { bucket ->
                            val checked = bucket.bucketId in state.enabledBucketIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onToggleBucket(bucket) }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = checked, onCheckedChange = { onToggleBucket(bucket) })
                                Text(bucket.bucketName, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                                Text("${bucket.itemCount} items", style = MaterialTheme.typography.labelMedium, color = VaultTextMuted)
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = onRunAutoBackupNow,
                            enabled = !state.isBusy && profile.vaultChatId != 0L,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = VaultEmerald, contentColor = VaultOnAccent)
                        ) {
                            Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sync Now", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onScanSpaceCleaner,
                            enabled = !state.isBusy,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, VaultBorder)
                        ) {
                            Icon(Icons.Outlined.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp), tint = VaultTextPrimary)
                            Spacer(Modifier.width(6.dp))
                            Text("Free Space", color = VaultTextPrimary)
                        }
                    }
                }
            }
        }

        // Disaster Recovery (Telegram + Offline .zdidx) & Cache
        SectionCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Backup, contentDescription = null, tint = VaultTextPrimary)
                    Text("Catalog Recovery & Cache", style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    "Pin your encrypted folders, notes & keyring snapshot to Telegram in 1 tap, or save an offline .zdidx file.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VaultTextMuted
                )
                if (!state.isDecoyMode) {
                    Button(
                        onClick = onBackupIndexNowAuto,
                        enabled = !state.isBusy && profile.vaultChatId != 0L,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = VaultEmerald, contentColor = VaultOnAccent)
                    ) {
                        Text("Back Up & Pin Index Now (1-Tap)", fontWeight = FontWeight.Bold)
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { pendingIndexAction = "export_file" },
                        enabled = !state.isBusy,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, VaultBorder)
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp), tint = VaultTextPrimary)
                        Spacer(Modifier.width(4.dp))
                        Text("Export .zdidx", color = VaultTextPrimary)
                    }
                    OutlinedButton(
                        onClick = { pendingIndexAction = "import_file" },
                        enabled = !state.isBusy,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, VaultBorder)
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp), tint = VaultTextPrimary)
                        Spacer(Modifier.width(4.dp))
                        Text("Import .zdidx", color = VaultTextPrimary)
                    }
                }

                OutlinedButton(
                    onClick = onClearTempCache,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, VaultBorder)
                ) {
                    Icon(Icons.Outlined.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp), tint = VaultTextPrimary)
                    Spacer(Modifier.width(8.dp))
                    Text("Clear Temp Cache (${formatBytes(state.stats.localCacheBytes)})", color = VaultTextPrimary)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showChangePwDialog) {
        var oldPw by remember { mutableStateOf("") }
        var newPw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showChangePwDialog = false },
            containerColor = VaultSurfaceElevated,
            title = { Text("Change Master Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Only the key wrapper is re-encrypted; files already on Telegram remain untouched.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VaultTextMuted
                    )
                    OutlinedTextField(
                        value = oldPw,
                        onValueChange = { oldPw = it },
                        label = { Text("Current Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = newPw,
                        onValueChange = { newPw = it },
                        label = { Text("New Password (min 8 chars)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { onChangeMasterPassword(oldPw, newPw); showChangePwDialog = false },
                    enabled = oldPw.isNotEmpty() && newPw.length >= 8
                ) { Text("Update", color = VaultTextPrimary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showChangePwDialog = false }) { Text("Cancel") } }
        )
    }

    if (showDuressDialog) {
        var dp by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showDuressDialog = false },
            containerColor = VaultSurfaceElevated,
            title = { Text("Configure Duress Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "If forced to unlock @${profile.username}, entering this password silently opens a clean decoy vault instead of your real data.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VaultTextMuted
                    )
                    OutlinedTextField(
                        value = dp,
                        onValueChange = { dp = it },
                        label = { Text("Duress Password (min 8 chars)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { onConfigureDuressPassword(dp); showDuressDialog = false },
                    enabled = dp.length >= 8
                ) { Text("Save Duress PIN", color = VaultTextPrimary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showDuressDialog = false }) { Text("Cancel") } }
        )
    }

    pendingIndexAction?.let { action ->
        var pw by remember { mutableStateOf("") }
        val title = if (action == "export_file") "Seal Offline .zdidx Backup" else "Unlock Imported .zdidx Backup"
        val subtitle = if (action == "import_file") {
            "Enter the Master Password used when creating that .zdidx file."
        } else {
            "Enter a password (8+ chars) to encrypt the offline recovery envelope."
        }
        AlertDialog(
            onDismissRequest = { pendingIndexAction = null },
            containerColor = VaultSurfaceElevated,
            title = { Text(title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(subtitle, color = VaultTextMuted)
                    OutlinedTextField(
                        value = pw,
                        onValueChange = { pw = it },
                        label = { Text("Master Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        when (action) {
                            "export_file" -> onExportOfflineIndexRequest(pw)
                            "import_file" -> onImportOfflineIndexRequest(pw)
                        }
                        pendingIndexAction = null
                    },
                    enabled = pw.length >= 8
                ) { Text("Continue", color = VaultTextPrimary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { pendingIndexAction = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun StatMiniTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = VaultSurface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, VaultBorder)
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(value, style = MaterialTheme.typography.titleMedium, color = VaultTextPrimary)
            Text(label, style = MaterialTheme.typography.labelMedium, color = VaultTextMuted)
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = VaultTextMuted)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
