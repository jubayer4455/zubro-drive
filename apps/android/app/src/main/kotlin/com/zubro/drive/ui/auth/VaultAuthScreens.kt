package com.zubro.drive.ui.auth

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import com.zubro.drive.RestoreAutoMode
import com.zubro.drive.RestoreWizardState
import com.zubro.drive.data.auth.VaultProfile
import com.zubro.drive.data.db.AppThemeMode
import com.zubro.drive.security.BiometricKeyManager
import com.zubro.drive.telegram.TelegramChannelInfo
import com.zubro.drive.telegram.TgAuthState
import com.zubro.drive.ui.common.SectionCard
import com.zubro.drive.ui.common.StatusPill
import com.zubro.drive.ui.common.ThemeModeCycleButton
import com.zubro.drive.ui.common.evaluatePasswordStrength
import com.zubro.drive.ui.telegram.TelegramApiCredentialsCard
import com.zubro.drive.ui.telegram.TelegramAuthStepCards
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

private enum class AuthScreenMode {
    SIGN_IN,
    CREATE,
    RESTORE_MANUAL,
    FORGOT_PASSWORD
}

@Composable
fun VaultAuthScreen(
    accounts: List<VaultProfile>,
    themeMode: AppThemeMode,
    restoreWizard: RestoreWizardState,
    errorMessage: String?,
    isBusy: Boolean,
    onToggleTheme: () -> Unit,
    onCreateAccount: (username: String, displayName: String, password: String, hint: String) -> Unit,
    onUnlockPassword: (vaultId: String, password: String) -> Unit,
    onUnlockBiometrics: (activity: FragmentActivity, profile: VaultProfile) -> Unit,
    onSignInWithUserId: (username: String, password: String) -> Unit,
    onResetLocalWithRecoveryCode: (vaultId: String, recoveryCode: String, newPassword: String) -> Unit,
    onResetLocalWithBiometrics: (activity: FragmentActivity, profile: VaultProfile, newPassword: String) -> Unit,
    onStartRemoteForgotRecovery: (username: String, recoveryCode: String, newPassword: String) -> Unit,
    onDeleteAccount: (vaultId: String) -> Unit,
    onStartRestoreDefault: () -> Unit,
    onStartRestoreCustomApi: (apiId: Int, apiHash: String) -> Unit,
    onRestorePhone: (String) -> Unit,
    onRestoreOtp: (String) -> Unit,
    onRestore2Fa: (String) -> Unit,
    onSelectRestoreChannel: (TelegramChannelInfo) -> Unit,
    onCompleteTelegramRestore: (String) -> Unit,
    onCompleteTelegramWithRecoveryCode: (recoveryCode: String, newPassword: String) -> Unit,
    onRestoreFromLocalFile: (Uri, String) -> Unit,
    onCancelRestore: () -> Unit,
    onDismissError: () -> Unit
) {
    var mode by remember { mutableStateOf(AuthScreenMode.SIGN_IN) }
    var selectedAccount by remember(accounts) { mutableStateOf(accounts.firstOrNull()) }
    var forceRemoteSignInForm by remember(accounts.isEmpty()) { mutableStateOf(accounts.isEmpty()) }
    var forgotTargetAccount by remember { mutableStateOf<VaultProfile?>(null) }
    var pendingDelete by remember { mutableStateOf<VaultProfile?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VaultCanvas)
            .safeDrawingPadding()
            .imePadding()
    ) {
        when (mode) {
            AuthScreenMode.CREATE -> {
                CreateVaultView(
                    hasExistingAccounts = accounts.isNotEmpty(),
                    themeMode = themeMode,
                    errorMessage = errorMessage,
                    onToggleTheme = onToggleTheme,
                    onSwitchToSignIn = {
                        onDismissError()
                        forceRemoteSignInForm = accounts.isEmpty()
                        mode = AuthScreenMode.SIGN_IN
                    },
                    onCreate = onCreateAccount
                )
            }

            AuthScreenMode.FORGOT_PASSWORD -> {
                ForgotPasswordView(
                    localAccount = forgotTargetAccount,
                    themeMode = themeMode,
                    wizard = restoreWizard,
                    errorMessage = errorMessage,
                    isBusy = isBusy,
                    onToggleTheme = onToggleTheme,
                    onResetLocalRecovery = onResetLocalWithRecoveryCode,
                    onResetLocalBiometrics = onResetLocalWithBiometrics,
                    onStartRemoteRecovery = onStartRemoteForgotRecovery,
                    onStartCustomApi = onStartRestoreCustomApi,
                    onSendPhone = onRestorePhone,
                    onVerifyOtp = onRestoreOtp,
                    onVerify2Fa = onRestore2Fa,
                    onSelectChannel = onSelectRestoreChannel,
                    onCompleteRecoveryWithCode = onCompleteTelegramWithRecoveryCode,
                    onGoToManualRestore = {
                        onDismissError()
                        mode = AuthScreenMode.RESTORE_MANUAL
                    },
                    onBack = {
                        onCancelRestore()
                        onDismissError()
                        forgotTargetAccount = null
                        mode = AuthScreenMode.SIGN_IN
                    }
                )
            }

            AuthScreenMode.RESTORE_MANUAL -> {
                RestoreVaultView(
                    themeMode = themeMode,
                    wizard = restoreWizard,
                    onToggleTheme = onToggleTheme,
                    onBackToSignIn = {
                        onCancelRestore()
                        onDismissError()
                        mode = AuthScreenMode.SIGN_IN
                    },
                    onStartRestoreDefault = onStartRestoreDefault,
                    onStartRestoreCustomApi = onStartRestoreCustomApi,
                    onSendPhone = onRestorePhone,
                    onVerifyOtp = onRestoreOtp,
                    onVerify2Fa = onRestore2Fa,
                    onSelectChannel = onSelectRestoreChannel,
                    onCompleteRestore = onCompleteTelegramRestore,
                    onCompleteWithRecoveryCode = onCompleteTelegramWithRecoveryCode,
                    onRestoreFromLocalFile = onRestoreFromLocalFile,
                    onResetWizard = onCancelRestore
                )
            }

            AuthScreenMode.SIGN_IN -> {
                if (accounts.isEmpty() || forceRemoteSignInForm || restoreWizard.active) {
                    RemoteUserIdSignInView(
                        hasExistingAccounts = accounts.isNotEmpty(),
                        themeMode = themeMode,
                        wizard = restoreWizard,
                        errorMessage = errorMessage,
                        isBusy = isBusy,
                        onToggleTheme = onToggleTheme,
                        onSwitchToCreate = {
                            onCancelRestore()
                            onDismissError()
                            mode = AuthScreenMode.CREATE
                        },
                        onBackToLocalList = {
                            onCancelRestore()
                            onDismissError()
                            forceRemoteSignInForm = false
                        },
                        onSignInWithUserId = onSignInWithUserId,
                        onForgotPasswordClick = {
                            onCancelRestore()
                            onDismissError()
                            forgotTargetAccount = null
                            mode = AuthScreenMode.FORGOT_PASSWORD
                        },
                        onManualRestoreClick = {
                            onCancelRestore()
                            onDismissError()
                            mode = AuthScreenMode.RESTORE_MANUAL
                        },
                        onStartCustomApi = onStartRestoreCustomApi,
                        onSendPhone = onRestorePhone,
                        onVerifyOtp = onRestoreOtp,
                        onVerify2Fa = onRestore2Fa,
                        onSelectChannel = onSelectRestoreChannel,
                        onCompleteTelegramRestore = onCompleteTelegramRestore,
                        onCompleteTelegramWithRecoveryCode = onCompleteTelegramWithRecoveryCode,
                        onCancelWizard = onCancelRestore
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
                        onForgotPasswordClick = { profile ->
                            onDismissError()
                            forgotTargetAccount = profile
                            mode = AuthScreenMode.FORGOT_PASSWORD
                        },
                        onOtherUserLoginClick = {
                            onDismissError()
                            forceRemoteSignInForm = true
                        },
                        onCreateNewClick = {
                            onDismissError()
                            mode = AuthScreenMode.CREATE
                        },
                        onRequestDelete = { pendingDelete = it }
                    )
                }
            }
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
private fun AuthPrimaryTabs(
    isSignInActive: Boolean,
    onSelectSignIn: () -> Unit,
    onSelectCreate: () -> Unit
) {
    Surface(
        color = VaultSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, VaultBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(true to "Sign In", false to "Create Account").forEach { (isSignIn, label) ->
                val active = isSignInActive == isSignIn
                Surface(
                    onClick = if (isSignIn) onSelectSignIn else onSelectCreate,
                    modifier = Modifier.weight(1f),
                    color = if (active) VaultEmerald else VaultSurface,
                    shape = RoundedCornerShape(9.dp)
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (active) VaultOnAccent else VaultTextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RemoteUserIdSignInView(
    hasExistingAccounts: Boolean,
    themeMode: AppThemeMode,
    wizard: RestoreWizardState,
    errorMessage: String?,
    isBusy: Boolean,
    onToggleTheme: () -> Unit,
    onSwitchToCreate: () -> Unit,
    onBackToLocalList: () -> Unit,
    onSignInWithUserId: (username: String, password: String) -> Unit,
    onForgotPasswordClick: () -> Unit,
    onManualRestoreClick: () -> Unit,
    onStartCustomApi: (apiId: Int, apiHash: String) -> Unit,
    onSendPhone: (String) -> Unit,
    onVerifyOtp: (String) -> Unit,
    onVerify2Fa: (String) -> Unit,
    onSelectChannel: (TelegramChannelInfo) -> Unit,
    onCompleteTelegramRestore: (String) -> Unit,
    onCompleteTelegramWithRecoveryCode: (String, String) -> Unit,
    onCancelWizard: () -> Unit
) {
    var userId by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPw by remember { mutableStateOf(false) }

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
            StatusPill(text = "ZUBRODRIVE VAULT", icon = Icons.Outlined.Shield)
            ThemeModeCycleButton(themeMode = themeMode, onClick = onToggleTheme)
        }

        if (!wizard.active) {
            AuthPrimaryTabs(
                isSignInActive = true,
                onSelectSignIn = {},
                onSelectCreate = onSwitchToCreate
            )

            Text(
                text = "Sign In With Your User ID",
                style = MaterialTheme.typography.headlineMedium,
                color = VaultTextPrimary
            )
            Text(
                text = "Changed phones or reinstalled? Enter your User ID and Master Password, then verify Telegram OTP once to load all your backed-up files.",
                style = MaterialTheme.typography.bodyMedium,
                color = VaultTextMuted
            )

            if (!errorMessage.isNullOrBlank()) {
                ErrorCallout(errorMessage)
            }

            OutlinedTextField(
                value = userId,
                onValueChange = { userId = it.lowercase().filter { ch -> ch.isLetterOrDigit() || ch in "._-" } },
                label = { Text("User ID / Username") },
                placeholder = { Text("e.g. jubayer") },
                prefix = { Text("@", color = VaultTextMuted) },
                leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Master Password") },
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

            Button(
                onClick = { onSignInWithUserId(userId, password) },
                enabled = !isBusy && userId.length >= 3 && password.length >= 8,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = VaultEmerald, contentColor = VaultOnAccent)
            ) {
                Text(if (isBusy) "Signing In..." else "Sign In & Load Backups", fontWeight = FontWeight.Bold)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onForgotPasswordClick) {
                    Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(16.dp), tint = VaultTextPrimary)
                    Spacer(Modifier.width(4.dp))
                    Text("Forgot Password?", color = VaultTextPrimary, fontWeight = FontWeight.Medium)
                }
                TextButton(onClick = onManualRestoreClick) {
                    Text("Manual / .zdidx Restore", color = VaultTextMuted)
                }
            }

            if (hasExistingAccounts) {
                OutlinedButton(
                    onClick = onBackToLocalList,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, VaultBorder)
                ) {
                    Text("Back to Accounts on This Phone", color = VaultTextPrimary)
                }
            }
        } else {
            // Active Telegram OTP / Auto Channel Discovery for User ID Sign-In
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (wizard.targetUsername.isNotBlank()) "Signing in as @${wizard.targetUsername}" else "Telegram Sign-In",
                    style = MaterialTheme.typography.headlineMedium,
                    color = VaultTextPrimary,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onCancelWizard) {
                    Text("Cancel", color = VaultTextMuted)
                }
            }

            Text(
                text = when {
                    wizard.tgAuthState !is TgAuthState.Ready ->
                        "Step 2 of 2: Verify your Telegram account once so ZubroDrive can securely fetch @${wizard.targetUsername}'s encrypted vault backup."
                    wizard.isScanningChannels ->
                        "Scanning your Telegram channels & Saved Messages for @${wizard.targetUsername}'s vault..."
                    else ->
                        "Verify password or pick your backup channel below."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = VaultTextMuted
            )

            if (!wizard.errorMessage.isNullOrBlank()) {
                ErrorCallout(wizard.errorMessage)
            }

            WizardTelegramAndChannelContent(
                wizard = wizard,
                defaultPassword = wizard.pendingPassword,
                onStartCustomApi = onStartCustomApi,
                onSendPhone = onSendPhone,
                onVerifyOtp = onVerifyOtp,
                onVerify2Fa = onVerify2Fa,
                onSelectChannel = onSelectChannel,
                onCompleteRestoreWithPassword = onCompleteTelegramRestore,
                onCompleteRestoreWithCode = onCompleteTelegramWithRecoveryCode
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun WizardTelegramAndChannelContent(
    wizard: RestoreWizardState,
    defaultPassword: String,
    onStartCustomApi: (Int, String) -> Unit,
    onSendPhone: (String) -> Unit,
    onVerifyOtp: (String) -> Unit,
    onVerify2Fa: (String) -> Unit,
    onSelectChannel: (TelegramChannelInfo) -> Unit,
    onCompleteRestoreWithPassword: (String) -> Unit,
    onCompleteRestoreWithCode: (String, String) -> Unit
) {
    val hasKeys = wizard.customApiId > 0 && wizard.customApiHash.isNotBlank()
    if (!hasKeys) {
        TelegramApiCredentialsCard(
            isBusy = wizard.isBusy,
            onSaveApiCredentials = onStartCustomApi
        )
        return
    }

    TelegramAuthStepCards(
        authState = wizard.tgAuthState,
        isBusy = wizard.isBusy,
        onSendPhone = onSendPhone,
        onVerifyOtp = onVerifyOtp,
        onVerify2Fa = onVerify2Fa
    )

    if (wizard.tgAuthState is TgAuthState.Ready) {
        if (wizard.isScanningChannels || wizard.isProbingChannel) {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = VaultEmerald, strokeWidth = 2.dp)
                    Text(
                        if (wizard.isScanningChannels) "Searching your Telegram backups..."
                        else "Checking ${wizard.selectedChannel?.title ?: "channel"}...",
                        color = VaultTextPrimary
                    )
                }
            }
        }

        val probe = wizard.channelProbe
        if (!wizard.isScanningChannels && !wizard.isProbingChannel && probe != null && probe.hasIndexBackup) {
            var useRecoveryMode by remember(probe.chatId) {
                mutableStateOf(wizard.autoMode == RestoreAutoMode.FORGOT_WITH_RECOVERY_CODE)
            }
            var pwRetry by remember(probe.chatId) { mutableStateOf("") }
            var recoveryCode by remember(probe.chatId) { mutableStateOf(wizard.pendingRecoveryCode) }
            var newPw by remember(probe.chatId) { mutableStateOf(wizard.newPasswordAfterRecovery) }

            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Found Backup: ${wizard.selectedChannel?.title ?: "Vault Channel"}",
                        style = MaterialTheme.typography.titleMedium,
                        color = VaultTextPrimary
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            onClick = { useRecoveryMode = false },
                            modifier = Modifier.weight(1f),
                            color = if (!useRecoveryMode) VaultEmerald else VaultSurface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (!useRecoveryMode) VaultEmerald else VaultBorder)
                        ) {
                            Box(Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                Text("Password", color = if (!useRecoveryMode) VaultOnAccent else VaultTextMuted, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Surface(
                            onClick = { useRecoveryMode = true },
                            modifier = Modifier.weight(1f),
                            color = if (useRecoveryMode) VaultEmerald else VaultSurface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (useRecoveryMode) VaultEmerald else VaultBorder)
                        ) {
                            Box(Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                Text("Forgot? Recovery Key", color = if (useRecoveryMode) VaultOnAccent else VaultTextMuted, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    if (!useRecoveryMode) {
                        OutlinedTextField(
                            value = pwRetry,
                            onValueChange = { pwRetry = it },
                            label = { Text("Vault Master Password") },
                            placeholder = { if (defaultPassword.isNotBlank()) Text("Enter correct password") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { onCompleteRestoreWithPassword(pwRetry) },
                            enabled = !wizard.isBusy && pwRetry.length >= 8,
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = VaultEmerald, contentColor = VaultOnAccent)
                        ) {
                            Text(if (wizard.isBusy) "Restoring..." else "Unlock & Restore Backup", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        OutlinedTextField(
                            value = recoveryCode,
                            onValueChange = { recoveryCode = it.uppercase() },
                            label = { Text("Recovery Key (ZBR-XXXX-...)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = newPw,
                            onValueChange = { newPw = it },
                            label = { Text("New Master Password (min 8 chars)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { onCompleteRestoreWithCode(recoveryCode, newPw) },
                            enabled = !wizard.isBusy && recoveryCode.length >= 16 && newPw.length >= 8,
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = VaultEmerald, contentColor = VaultOnAccent)
                        ) {
                            Text(if (wizard.isBusy) "Resetting..." else "Reset Password & Restore Vault", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else if (!wizard.isScanningChannels && !wizard.isProbingChannel && probe != null && !probe.hasIndexBackup) {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("No Catalog Backup (.zdidx) Found Here", style = MaterialTheme.typography.titleMedium)
                    val detail = if (probe.chunkMessagesCount > 0) {
                        "Found ${probe.chunkMessagesCount} encrypted .zdv chunk message(s) without a ZUBRODRIVE_INDEX catalog snapshot. Select another channel or use an offline .zdidx file."
                    } else {
                        "This channel has no ZubroDrive backup index. Pick another channel below."
                    }
                    Text(detail, style = MaterialTheme.typography.bodyMedium, color = VaultTextMuted)
                }
            }
        }

        if (!wizard.isScanningChannels && wizard.candidateChannels.isNotEmpty()) {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Available Telegram Channels", style = MaterialTheme.typography.titleMedium)
                    wizard.candidateChannels.forEach { ch ->
                        val selected = wizard.selectedChannel?.chatId == ch.chatId
                        Surface(
                            onClick = { onSelectChannel(ch) },
                            color = if (selected) VaultEmerald else VaultSurface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (selected) VaultEmerald else VaultBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ch.title, color = if (selected) VaultOnAccent else VaultTextPrimary, fontWeight = FontWeight.Medium)
                                    Text(
                                        "Chat ID: ${ch.chatId}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = FontFamily.Monospace,
                                        color = if (selected) VaultOnAccent.copy(alpha = 0.75f) else VaultTextMuted
                                    )
                                }
                                if (selected) {
                                    Text("SELECTED", color = VaultOnAccent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ForgotPasswordView(
    localAccount: VaultProfile?,
    themeMode: AppThemeMode,
    wizard: RestoreWizardState,
    errorMessage: String?,
    isBusy: Boolean,
    onToggleTheme: () -> Unit,
    onResetLocalRecovery: (vaultId: String, recoveryCode: String, newPassword: String) -> Unit,
    onResetLocalBiometrics: (activity: FragmentActivity, profile: VaultProfile, newPassword: String) -> Unit,
    onStartRemoteRecovery: (username: String, recoveryCode: String, newPassword: String) -> Unit,
    onStartCustomApi: (Int, String) -> Unit,
    onSendPhone: (String) -> Unit,
    onVerifyOtp: (String) -> Unit,
    onVerify2Fa: (String) -> Unit,
    onSelectChannel: (TelegramChannelInfo) -> Unit,
    onCompleteRecoveryWithCode: (String, String) -> Unit,
    onGoToManualRestore: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    var username by remember(localAccount?.vaultId) { mutableStateOf(localAccount?.username ?: "") }
    var recoveryCode by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPw by remember { mutableStateOf(false) }

    val bioReady = remember(localAccount?.vaultId, localAccount?.biometricEnabled) {
        localAccount != null && localAccount.biometricEnabled && BiometricKeyManager.isBiometricAvailable(context)
    }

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
            StatusPill(text = "FORGOT PASSWORD", icon = Icons.Outlined.Key)
            ThemeModeCycleButton(themeMode = themeMode, onClick = onToggleTheme)
        }

        Text(
            text = if (localAccount != null) "Reset @${localAccount.username}" else "Reset Forgotten Password",
            style = MaterialTheme.typography.headlineMedium,
            color = VaultTextPrimary
        )
        Text(
            text = "Reset your Master Password without losing any backed-up photos, videos, or encryption keys.",
            style = MaterialTheme.typography.bodyMedium,
            color = VaultTextMuted
        )

        val err = wizard.errorMessage ?: errorMessage
        if (!err.isNullOrBlank()) {
            ErrorCallout(err)
        }

        if (localAccount?.passwordHint?.isNotBlank() == true) {
            Surface(
                color = VaultSurface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, VaultBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Saved Password Hint: ${localAccount.passwordHint}",
                    color = VaultAmber,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        if (!wizard.active) {
            if (localAccount == null) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it.lowercase().filter { ch -> ch.isLetterOrDigit() || ch in "._-" } },
                    label = { Text("User ID / Username (optional)") },
                    prefix = { Text("@", color = VaultTextMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedTextField(
                value = newPassword,
                onValueChange = { newPassword = it },
                label = { Text("New Master Password (min 8 chars)") },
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

            OutlinedTextField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it },
                label = { Text("Confirm New Master Password") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                isError = confirmPassword.isNotEmpty() && newPassword != confirmPassword,
                visualTransformation = if (showPw) VisualTransformation.None else PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )

            val pwValid = newPassword.length >= 8 && newPassword == confirmPassword

            if (bioReady && activity != null) {
                SectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.Fingerprint, contentDescription = null, tint = VaultTextPrimary)
                            Text("Option 1 · Reset with Fingerprint", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "Enter your new password above, then confirm biometrics to reset instantly on this phone.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = VaultTextMuted
                        )
                        Button(
                            onClick = { onResetLocalBiometrics(activity, localAccount!!, newPassword) },
                            enabled = !isBusy && pwValid,
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = VaultEmerald, contentColor = VaultOnAccent)
                        ) {
                            Text("Verify Biometrics & Reset Password", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Key, contentDescription = null, tint = VaultTextPrimary)
                        Text(
                            if (bioReady) "Option 2 · Reset with Recovery Key" else "Reset with Recovery Key (ZBR-...)",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Text(
                        if (localAccount != null) {
                            "Paste the Recovery Key shown when you created @${localAccount.username}."
                        } else {
                            "Paste your saved Recovery Key (ZBR-XXXX-...). We will verify your Telegram OTP and unlock & reset your backup."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = VaultTextMuted
                    )
                    OutlinedTextField(
                        value = recoveryCode,
                        onValueChange = { recoveryCode = it.uppercase() },
                        label = { Text("Recovery Key (ZBR-XXXX-XXXX-...)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (localAccount != null) {
                                onResetLocalRecovery(localAccount.vaultId, recoveryCode, newPassword)
                            } else {
                                onStartRemoteRecovery(username, recoveryCode, newPassword)
                            }
                        },
                        enabled = !isBusy && pwValid && recoveryCode.length >= 16,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = VaultEmerald, contentColor = VaultOnAccent)
                    ) {
                        Text(
                            text = if (isBusy) "Resetting..." else if (localAccount != null) "Reset Password & Unlock" else "Connect Telegram & Reset Password",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (localAccount == null) {
                TextButton(onClick = onGoToManualRestore, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text("Or Restore Using Offline .zdidx File", color = VaultTextMuted)
                }
            }
        } else {
            WizardTelegramAndChannelContent(
                wizard = wizard,
                defaultPassword = "",
                onStartCustomApi = onStartCustomApi,
                onSendPhone = onSendPhone,
                onVerifyOtp = onVerifyOtp,
                onVerify2Fa = onVerify2Fa,
                onSelectChannel = onSelectChannel,
                onCompleteRestoreWithPassword = { _ -> },
                onCompleteRestoreWithCode = onCompleteRecoveryWithCode
            )
        }

        OutlinedButton(
            onClick = onBack,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, VaultBorder)
        ) {
            Text("Back to Sign In", color = VaultTextPrimary)
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun CreateVaultView(
    hasExistingAccounts: Boolean,
    themeMode: AppThemeMode,
    errorMessage: String?,
    onToggleTheme: () -> Unit,
    onSwitchToSignIn: () -> Unit,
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
            ThemeModeCycleButton(themeMode = themeMode, onClick = onToggleTheme)
        }

        AuthPrimaryTabs(
            isSignInActive = false,
            onSelectSignIn = onSwitchToSignIn,
            onSelectCreate = {}
        )

        Text(
            text = "Create Isolated Account",
            style = MaterialTheme.typography.headlineMedium,
            color = VaultTextPrimary
        )
        Text(
            text = "Choose a User ID & Master Password. We also generate a Recovery Key so you can reset your password on any device.",
            style = MaterialTheme.typography.bodyMedium,
            color = VaultTextMuted
        )

        if (!errorMessage.isNullOrBlank()) {
            ErrorCallout(errorMessage)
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
            label = { Text("User ID / Username (for login on new devices)") },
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
            label = { Text("Optional Hint (shown if password forgotten)") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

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
                onClick = onSwitchToSignIn,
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
private fun RestoreVaultView(
    themeMode: AppThemeMode,
    wizard: RestoreWizardState,
    onToggleTheme: () -> Unit,
    onBackToSignIn: () -> Unit,
    onStartRestoreDefault: () -> Unit,
    onStartRestoreCustomApi: (apiId: Int, apiHash: String) -> Unit,
    onSendPhone: (String) -> Unit,
    onVerifyOtp: (String) -> Unit,
    onVerify2Fa: (String) -> Unit,
    onSelectChannel: (TelegramChannelInfo) -> Unit,
    onCompleteRestore: (String) -> Unit,
    onCompleteWithRecoveryCode: (String, String) -> Unit,
    onRestoreFromLocalFile: (Uri, String) -> Unit,
    onResetWizard: () -> Unit
) {
    var pickedIndexUri by remember { mutableStateOf<Uri?>(null) }
    var offlinePw by remember { mutableStateOf("") }
    val indexPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pickedIndexUri = uri
    }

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
            StatusPill(text = "MANUAL RESTORE", icon = Icons.Outlined.Restore)
            ThemeModeCycleButton(themeMode = themeMode, onClick = onToggleTheme)
        }

        Text(
            text = "Manual Channel / .zdidx Restore",
            style = MaterialTheme.typography.headlineMedium,
            color = VaultTextPrimary
        )
        Text(
            text = "Pick a specific Telegram channel manually, or import an encrypted .zdidx backup file from storage.",
            style = MaterialTheme.typography.bodyMedium,
            color = VaultTextMuted
        )

        if (!wizard.errorMessage.isNullOrBlank()) {
            ErrorCallout(wizard.errorMessage)
        }

        if (!wizard.active) {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.CloudSync, contentDescription = null, tint = VaultTextPrimary)
                        Text("1. Browse Telegram Channels", style = MaterialTheme.typography.titleMedium)
                    }
                    Button(
                        onClick = onStartRestoreDefault,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = VaultEmerald, contentColor = VaultOnAccent)
                    ) {
                        Text("Connect Telegram", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onResetWizard) { Text("Reset Telegram", color = VaultTextMuted) }
            }
            WizardTelegramAndChannelContent(
                wizard = wizard,
                defaultPassword = "",
                onStartCustomApi = onStartRestoreCustomApi,
                onSendPhone = onSendPhone,
                onVerifyOtp = onVerifyOtp,
                onVerify2Fa = onVerify2Fa,
                onSelectChannel = onSelectChannel,
                onCompleteRestoreWithPassword = onCompleteRestore,
                onCompleteRestoreWithCode = onCompleteWithRecoveryCode
            )
        }

        SectionCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.UploadFile, contentDescription = null, tint = VaultTextPrimary)
                    Text("2. Restore from Offline .zdidx File", style = MaterialTheme.typography.titleMedium)
                }
                OutlinedButton(
                    onClick = { indexPicker.launch(arrayOf("*/*")) },
                    enabled = !wizard.isBusy,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, VaultBorder)
                ) {
                    Text(if (pickedIndexUri == null) "Select .zdidx Backup File" else "Backup File Selected ✓ (Tap to change)", color = VaultTextPrimary)
                }
                if (pickedIndexUri != null) {
                    OutlinedTextField(
                        value = offlinePw,
                        onValueChange = { offlinePw = it },
                        label = { Text("Backup Master Password") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { pickedIndexUri?.let { onRestoreFromLocalFile(it, offlinePw) } },
                        enabled = !wizard.isBusy && offlinePw.length >= 8,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = VaultEmerald, contentColor = VaultOnAccent)
                    ) {
                        Text(if (wizard.isBusy) "Restoring..." else "Decrypt & Restore File Backup", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        OutlinedButton(
            onClick = onBackToSignIn,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, VaultBorder)
        ) {
            Text("Back to Sign In", color = VaultTextPrimary)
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
    onForgotPasswordClick: (VaultProfile) -> Unit,
    onOtherUserLoginClick: () -> Unit,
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
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("ZubroDrive", style = MaterialTheme.typography.headlineMedium, color = VaultTextPrimary)
                Text("Select an account or sign in", style = MaterialTheme.typography.bodyMedium, color = VaultTextMuted)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ThemeModeCycleButton(themeMode = themeMode, onClick = onToggleTheme)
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
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, tint = VaultTextPrimary, modifier = Modifier.size(18.dp))
                        Text("Unlock @${selected.username}", style = MaterialTheme.typography.titleMedium, color = VaultTextPrimary)
                    }
                    TextButton(onClick = { onForgotPasswordClick(selected) }) {
                        Text("Forgot?", color = VaultTextPrimary, fontWeight = FontWeight.Medium)
                    }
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

        OutlinedButton(
            onClick = onOtherUserLoginClick,
            modifier = Modifier.fillMaxWidth().height(46.dp),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, VaultBorder)
        ) {
            Icon(Icons.Outlined.Person, contentDescription = null, modifier = Modifier.size(17.dp), tint = VaultTextPrimary)
            Spacer(Modifier.width(6.dp))
            Text("Sign In with Another User ID / Restore", color = VaultTextPrimary)
        }
    }
}

@Composable
private fun ErrorCallout(message: String) {
    Surface(
        color = VaultDanger.copy(alpha = 0.08f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, VaultDanger.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            color = VaultDanger,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(12.dp)
        )
    }
}
