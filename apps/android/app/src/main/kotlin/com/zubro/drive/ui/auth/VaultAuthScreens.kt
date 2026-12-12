package com.zubro.drive.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.zubro.drive.data.auth.VaultProfile
import com.zubro.drive.data.db.AppThemeMode
import com.zubro.drive.security.BiometricKeyManager
import com.zubro.drive.ui.common.StatusPill
import com.zubro.drive.ui.common.evaluatePasswordStrength
import com.zubro.drive.ui.theme.VaultAmber
import com.zubro.drive.ui.theme.VaultBorder
import com.zubro.drive.ui.theme.VaultCanvas
import com.zubro.drive.ui.theme.VaultDanger
import com.zubro.drive.ui.theme.VaultEmerald
import com.zubro.drive.ui.theme.VaultOnAccent
import com.zubro.drive.ui.theme.VaultSurface
import com.zubro.drive.ui.theme.VaultSurfaceElevated
import com.zubro.drive.ui.theme.VaultTextDim
import com.zubro.drive.ui.theme.VaultTextMuted
import com.zubro.drive.ui.theme.VaultTextPrimary

@Composable
fun VaultAuthScreen(
    accounts: List<VaultProfile>,
    themeMode: AppThemeMode,
    errorMessage: String?,
    isBusy: Boolean,
    onToggleTheme: () -> Unit,
    onCreateAccount: (username: String, displayName: String, password: String, hint: String) -> Unit,
    onUnlockPassword: (vaultId: String, password: String) -> Unit,
    onUnlockBiometrics: (activity: FragmentActivity, profile: VaultProfile) -> Unit,
    onDeleteAccount: (vaultId: String) -> Unit,
    onDismissError: () -> Unit
) {
    var creatingNew by remember(accounts.isEmpty()) { mutableStateOf(accounts.isEmpty()) }
    var selectedAccount by remember(accounts) { mutableStateOf(accounts.firstOrNull()) }
    var pendingDelete by remember { mutableStateOf<VaultProfile?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VaultCanvas)
            .safeDrawingPadding()
            .imePadding()
    ) {
        if (creatingNew) {
            CreateVaultView(
                hasExistingAccounts = accounts.isNotEmpty(),
                themeMode = themeMode,
                errorMessage = errorMessage,
                onToggleTheme = onToggleTheme,
                onBackToLogin = {
                    onDismissError()
                    creatingNew = false
                },
                onCreate = onCreateAccount
            )
        } else {
            UnlockVaultView(
                accounts = accounts,
                selected = selectedAccount ?: accounts.first(),
                themeMode = themeMode,
                errorMessage = errorMessage,
                isBusy = isBusy,
                onToggleTheme = onToggleTheme,
                onSelectAccount = {
                    onDismissError()
                    selectedAccount = it
                },
                onUnlockPassword = onUnlockPassword,
                onUnlockBiometrics = onUnlockBiometrics,
                onCreateNewClick = {
                    onDismissError()
                    creatingNew = true
                },
                onRequestDelete = { pendingDelete = it }
            )
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = VaultSurfaceElevated,
            title = { Text("Delete local vault @${target.username}?") },
            text = {
                Text(
                    "This wipes all local encrypted databases, thumbnails, offline pins, and Telegram session files for @${target.username} from this device. Files already stored in Telegram remain intact.",
                    color = VaultTextMuted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteAccount(target.vaultId)
                        pendingDelete = null
                    }
                ) {
                    Text("Wipe Local Account", color = VaultDanger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel", color = VaultTextPrimary)
                }
            }
        )
    }
}

@Composable
private fun CreateVaultView(
    hasExistingAccounts: Boolean,
    themeMode: AppThemeMode,
    errorMessage: String?,
    onToggleTheme: () -> Unit,
    onBackToLogin: () -> Unit,
    onCreate: (username: String, displayName: String, password: String, hint: String) -> Unit
) {
    var displayName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var hint by remember { mutableStateOf("") }
    var showPw by remember { mutableStateOf(false) }

    val strongTone = VaultEmerald
    val midTone = VaultTextMuted
    val strength = remember(password, strongTone, midTone) {
        evaluatePasswordStrength(password, strongColor = strongTone, midColor = midTone)
    }
    val mismatch = confirm.isNotEmpty() && password != confirm

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill(text = "ZERO-KNOWLEDGE VAULT", icon = Icons.Outlined.Shield)
            IconButton(onClick = onToggleTheme) {
                Icon(
                    imageVector = if (themeMode == AppThemeMode.OLED_BLACK) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                    contentDescription = "Switch theme",
                    tint = VaultTextPrimary
                )
            }
        }

        Text(
            text = "Create Isolated Account",
            style = MaterialTheme.typography.headlineMedium,
            color = VaultTextPrimary
        )
        Text(
            text = "Each account gets its own encrypted index, separate AES-256-GCM keys, and an isolated Telegram session on this phone.",
            style = MaterialTheme.typography.bodyMedium,
            color = VaultTextMuted
        )

        if (!errorMessage.isNullOrBlank()) {
            Surface(
                color = VaultDanger.copy(alpha = 0.08f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, VaultDanger.copy(alpha = 0.4f))
            ) {
                Text(
                    text = errorMessage,
                    color = VaultDanger,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        OutlinedTextField(
            value = displayName,
            onValueChange = { displayName = it },
            label = { Text("Display Name") },
            placeholder = { Text("e.g. Jubayer Personal") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = username,
            onValueChange = { username = it.lowercase().filter { ch -> ch.isLetterOrDigit() || ch in "._-" } },
            label = { Text("Account Username") },
            placeholder = { Text("e.g. jubayer") },
            prefix = { Text("@", color = VaultTextMuted) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Master Password (min 8 chars)") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            visualTransformation = if (showPw) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { showPw = !showPw }) {
                    Icon(
                        imageVector = if (showPw) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = "Toggle password"
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            LinearProgressIndicator(
                progress = { (strength.score / 4f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(99.dp)),
                color = strength.color,
                trackColor = VaultBorder
            )
            Text(
                text = strength.label,
                style = MaterialTheme.typography.labelMedium,
                color = strength.color
            )
        }

        OutlinedTextField(
            value = confirm,
            onValueChange = { confirm = it },
            label = { Text("Confirm Master Password") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            isError = mismatch,
            supportingText = if (mismatch) {
                { Text("Passwords do not match", color = VaultDanger) }
            } else null,
            visualTransformation = if (showPw) VisualTransformation.None else PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = hint,
            onValueChange = { hint = it },
            label = { Text("Optional Hint (never stores password)") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Surface(
            color = VaultSurface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, VaultBorder)
        ) {
            Text(
                text = "Important: ZubroDrive never uploads your Master Password to any server. If you forget it without biometrics enabled, encrypted files cannot be recovered.",
                style = MaterialTheme.typography.bodyMedium,
                color = VaultTextMuted,
                modifier = Modifier.padding(12.dp)
            )
        }

        Button(
            onClick = { onCreate(username, displayName, password, hint) },
            enabled = username.length >= 3 && password.length >= 8 && password == confirm,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = VaultEmerald, contentColor = VaultOnAccent)
        ) {
            Text("Create Encrypted Vault", fontWeight = FontWeight.Bold)
        }

        if (hasExistingAccounts) {
            OutlinedButton(
                onClick = onBackToLogin,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, VaultBorder)
            ) {
                Text("Back to Existing Accounts", color = VaultTextPrimary)
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun UnlockVaultView(
    accounts: List<VaultProfile>,
    selected: VaultProfile,
    themeMode: AppThemeMode,
    errorMessage: String?,
    isBusy: Boolean,
    onToggleTheme: () -> Unit,
    onSelectAccount: (VaultProfile) -> Unit,
    onUnlockPassword: (vaultId: String, password: String) -> Unit,
    onUnlockBiometrics: (activity: FragmentActivity, profile: VaultProfile) -> Unit,
    onCreateNewClick: () -> Unit,
    onRequestDelete: (VaultProfile) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val bioReady = remember(selected.vaultId, selected.biometricEnabled) {
        selected.biometricEnabled && BiometricKeyManager.isBiometricAvailable(context)
    }

    var password by remember(selected.vaultId) { mutableStateOf("") }
    var showPw by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("ZubroDrive", style = MaterialTheme.typography.headlineMedium, color = VaultTextPrimary)
                Text("Select an isolated account to unlock", style = MaterialTheme.typography.bodyMedium, color = VaultTextMuted)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(onClick = onToggleTheme) {
                    Icon(
                        imageVector = if (themeMode == AppThemeMode.OLED_BLACK) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                        contentDescription = "Toggle Light/Dark theme",
                        tint = VaultTextPrimary
                    )
                }
                OutlinedButton(
                    onClick = onCreateNewClick,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, VaultBorder)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = VaultTextPrimary)
                    Spacer(Modifier.width(4.dp))
                    Text("New", color = VaultTextPrimary)
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(accounts, key = { it.vaultId }) { acc ->
                val isSelected = acc.vaultId == selected.vaultId
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectAccount(acc) },
                    color = if (isSelected) VaultSurfaceElevated else VaultSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) VaultEmerald else VaultBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) VaultEmerald else VaultBorder),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = acc.displayName.take(1).uppercase(),
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) VaultOnAccent else VaultTextPrimary
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(acc.displayName, style = MaterialTheme.typography.titleMedium, color = VaultTextPrimary)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "@${acc.username}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = FontFamily.Monospace,
                                    color = VaultTextMuted
                                )
                                Text(
                                    if (acc.vaultChatId != 0L) "• TG Ready" else "• Local Only",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (acc.vaultChatId != 0L) VaultTextPrimary else VaultTextDim
                                )
                            }
                        }
                        IconButton(onClick = { onRequestDelete(acc) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete local vault", tint = VaultTextDim)
                        }
                    }
                }
            }
        }

        Surface(
            color = VaultSurfaceElevated,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, VaultBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Lock, contentDescription = null, tint = VaultTextPrimary, modifier = Modifier.size(18.dp))
                    Text("Unlock @${selected.username}", style = MaterialTheme.typography.titleMedium, color = VaultTextPrimary)
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(errorMessage, color = VaultDanger, style = MaterialTheme.typography.bodyMedium)
                }

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Master Password") },
                    supportingText = if (selected.passwordHint.isNotBlank()) {
                        { Text("Hint: ${selected.passwordHint}", color = VaultTextMuted) }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    visualTransformation = if (showPw) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPw = !showPw }) {
                            Icon(
                                imageVector = if (showPw) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = "Toggle visibility"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onUnlockPassword(selected.vaultId, password) },
                        enabled = !isBusy && password.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = VaultEmerald, contentColor = VaultOnAccent)
                    ) {
                        Text(if (isBusy) "Decrypting..." else "Unlock Vault", fontWeight = FontWeight.Bold)
                    }

                    if (bioReady && activity != null) {
                        OutlinedButton(
                            onClick = { onUnlockBiometrics(activity, selected) },
                            modifier = Modifier.height(50.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, VaultBorder)
                        ) {
                            Icon(Icons.Outlined.Fingerprint, contentDescription = "Biometric unlock", tint = VaultTextPrimary)
                        }
                    }
                }
            }
        }
    }
}
