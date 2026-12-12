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
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.UploadFile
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.zubro.drive.DriveUiState
import com.zubro.drive.engine.DeviceMediaBucket
import com.zubro.drive.telegram.TgAuthState
import com.zubro.drive.ui.common.SectionCard
import com.zubro.drive.ui.common.formatBytes
import com.zubro.drive.ui.theme.VaultAmber
import com.zubro.drive.ui.theme.VaultBlue
import com.zubro.drive.ui.theme.VaultBorder
import com.zubro.drive.ui.theme.VaultCanvas
import com.zubro.drive.ui.theme.VaultDanger
import com.zubro.drive.ui.theme.VaultEmerald
import com.zubro.drive.ui.theme.VaultSurface
import com.zubro.drive.ui.theme.VaultSurfaceElevated
import com.zubro.drive.ui.theme.VaultTextMuted
import com.zubro.drive.ui.theme.VaultTextPrimary

@Composable
fun VaultSettingsScreen(
    state: DriveUiState,
    onToggleBiometrics: (FragmentActivity, Boolean) -> Unit,
    onChangeMasterPassword: (oldPw: String, newPw: String) -> Unit,
    onUpdateSecurityPrefs: (flagSecure: Boolean, autoLockMinutes: Int) -> Unit,
    onToggleBucket: (DeviceMediaBucket) -> Unit,
    onUpdateAutoBackupPrefs: (wifiOnly: Boolean, chargingOnly: Boolean, includeVideos: Boolean) -> Unit,
    onRunAutoBackupNow: () -> Unit,
    onBackupIndexToTelegram: (masterPassword: String) -> Unit,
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
                            "@${profile.username} · Keyring ${profile.importedFileKeysWrappedB64.size + 1} key(s)",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = VaultEmerald
                        )
                    }
                    OutlinedButton(onClick = onLockOrSwitchAccount, shape = RoundedCornerShape(10.dp)) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Lock / Switch")
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatMiniTile("Encrypted Storage", formatBytes(state.stats.totalBytesStoredOnTelegram), Modifier.weight(1f))
                    StatMiniTile("Files / Folders", "${state.stats.totalFiles} / ${state.stats.totalFolders}", Modifier.weight(1f))
                    StatMiniTile("Local Cache", formatBytes(state.stats.localCacheBytes), Modifier.weight(1f))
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
                                state.stats.videoBytes to VaultBlue,
                                state.stats.documentBytes to VaultAmber,
                                state.stats.audioBytes to Color(0xFFA78BFA),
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

        // Telegram Connection Status
        SectionCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.CloudDone, contentDescription = null, tint = VaultEmerald)
                    Text("Telegram Vault Channel", style = MaterialTheme.typography.titleMedium)
                }
                if (state.tgAuthState is TgAuthState.Ready && profile.vaultChatId != 0L) {
                    Text(
                        "Connected as ${state.tgUser?.fullName ?: "Telegram User"} → ${profile.vaultChatTitle}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VaultTextMuted
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onOpenTelegramSetup, shape = RoundedCornerShape(10.dp)) {
                            Text("Change Channel")
                        }
                        OutlinedButton(onClick = onDisconnectTelegram, shape = RoundedCornerShape(10.dp)) {
                            Text("Disconnect", color = VaultDanger)
                        }
                    }
                } else {
                    Text("Not connected to a Telegram storage channel yet.", style = MaterialTheme.typography.bodyMedium, color = VaultAmber)
                    Button(
                        onClick = onOpenTelegramSetup,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = VaultEmerald, contentColor = VaultCanvas)
                    ) {
                        Text("Connect Telegram", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Security Controls
        SectionCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Security, contentDescription = null, tint = VaultEmerald)
                    Text("Privacy & Zero-Leak Controls", style = MaterialTheme.typography.titleMedium)
                }

                if (activity != null) {
                    SettingSwitchRow(
                        title = "Fingerprint / Biometric Unlock",
                        subtitle = "Hardware-backed AndroidKeyStore AES wrapping",
                        checked = profile.biometricEnabled,
                        onCheckedChange = { onToggleBiometrics(activity, it) }
                    )
                }

                SettingSwitchRow(
                    title = "Block Screenshots & Recents (FLAG_SECURE)",
                    subtitle = "Prevents screen capture & hides app preview in switcher",
                    checked = profile.flagSecureEnabled,
                    onCheckedChange = { onUpdateSecurityPrefs(it, profile.autoLockMinutes) }
                )

                Text("Auto-Lock When Backgrounded", style = MaterialTheme.typography.bodyLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Instant", 1 to "1 min", 5 to "5 min", -1 to "Manual").forEach { (mins, lbl) ->
                        val active = profile.autoLockMinutes == mins
                        Surface(
                            modifier = Modifier.clickable { onUpdateSecurityPrefs(profile.flagSecureEnabled, mins) },
                            color = if (active) VaultEmerald.copy(alpha = 0.16f) else VaultSurface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (active) VaultEmerald else VaultBorder)
                        ) {
                            Text(
                                text = lbl,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) VaultEmerald else VaultTextMuted,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = { showChangePwDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Outlined.Password, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Change Master Password")
                }
            }
        }

        // Auto-Backup Folders
        SectionCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.PhotoCamera, contentDescription = null, tint = VaultEmerald)
                    Text("Device Auto-Backup Folders", style = MaterialTheme.typography.titleMedium)
                }

                SettingSwitchRow(
                    title = "Wi-Fi Only",
                    subtitle = "Avoid mobile data charges during sync",
                    checked = profile.autoBackupWifiOnly,
                    onCheckedChange = { onUpdateAutoBackupPrefs(it, profile.autoBackupChargingOnly, profile.autoBackupIncludeVideos) }
                )
                SettingSwitchRow(
                    title = "While Charging Only",
                    subtitle = "Run heavy encryption while plugged in",
                    checked = profile.autoBackupChargingOnly,
                    onCheckedChange = { onUpdateAutoBackupPrefs(profile.autoBackupWifiOnly, it, profile.autoBackupIncludeVideos) }
                )
                SettingSwitchRow(
                    title = "Include Videos",
                    subtitle = "Back up original quality MP4/MOV clips",
                    checked = profile.autoBackupIncludeVideos,
                    onCheckedChange = { onUpdateAutoBackupPrefs(profile.autoBackupWifiOnly, profile.autoBackupChargingOnly, it) }
                )

                if (state.deviceBuckets.isEmpty()) {
                    Text(
                        "Grant media permission to view Camera / WhatsApp / Screenshots folders.",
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

                Button(
                    onClick = onRunAutoBackupNow,
                    enabled = !state.isBusy && profile.vaultChatId != 0L,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VaultEmerald, contentColor = VaultCanvas)
                ) {
                    Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Scan & Back Up New Media Now", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Disaster Recovery (Telegram + Offline .zdidx) & Cache
        SectionCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Backup, contentDescription = null, tint = VaultAmber)
                    Text("Vault Catalog Recovery & Cache", style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    "Back up your encrypted folder tree & decryption keyring either to a pinned Telegram message or as an offline .zdidx file.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VaultTextMuted
                )
                Button(
                    onClick = { pendingIndexAction = "tg_backup" },
                    enabled = !state.isBusy && profile.vaultChatId != 0L,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VaultAmber, contentColor = VaultCanvas)
                ) {
                    Text("Back Up & Pin Index to Telegram", fontWeight = FontWeight.Bold)
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { pendingIndexAction = "export_file" },
                        enabled = !state.isBusy,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Export .zdidx")
                    }
                    OutlinedButton(
                        onClick = { pendingIndexAction = "import_file" },
                        enabled = !state.isBusy,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Import .zdidx")
                    }
                }

                OutlinedButton(
                    onClick = onClearTempCache,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Outlined.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Clear Decrypted Temp Cache (${formatBytes(state.stats.localCacheBytes)})")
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
                        "Only the key wrapper is re-encrypted; your files already on Telegram remain intact.",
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
                    onClick = {
                        onChangeMasterPassword(oldPw, newPw)
                        showChangePwDialog = false
                    },
                    enabled = oldPw.isNotEmpty() && newPw.length >= 8
                ) { Text("Update", color = VaultEmerald) }
            },
            dismissButton = { TextButton(onClick = { showChangePwDialog = false }) { Text("Cancel") } }
        )
    }

    pendingIndexAction?.let { action ->
        var pw by remember { mutableStateOf("") }
        val title = when (action) {
            "tg_backup" -> "Seal & Pin Telegram Index"
            "export_file" -> "Seal Offline .zdidx Backup"
            else -> "Unlock Imported .zdidx Backup"
        }
        val subtitle = if (action == "import_file") {
            "Enter the Master Password that was used when creating that .zdidx backup file."
        } else {
            "Enter a Master Password (8+ chars) to encrypt the recovery envelope."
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
                            "tg_backup" -> onBackupIndexToTelegram(pw)
                            "export_file" -> onExportOfflineIndexRequest(pw)
                            "import_file" -> onImportOfflineIndexRequest(pw)
                        }
                        pendingIndexAction = null
                    },
                    enabled = pw.length >= 8
                ) { Text("Continue", color = VaultEmerald) }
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
