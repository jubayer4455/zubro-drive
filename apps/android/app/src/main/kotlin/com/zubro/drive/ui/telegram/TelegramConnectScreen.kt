package com.zubro.drive.ui.telegram

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.zubro.drive.data.auth.VaultProfile
import com.zubro.drive.telegram.ChannelBackupProbe
import com.zubro.drive.telegram.TelegramChannelInfo
import com.zubro.drive.telegram.TelegramUserInfo
import com.zubro.drive.telegram.TgAuthState
import com.zubro.drive.ui.common.SectionCard
import com.zubro.drive.ui.common.StatusPill
import com.zubro.drive.ui.theme.VaultAmber
import com.zubro.drive.ui.theme.VaultBorder
import com.zubro.drive.ui.theme.VaultEmerald
import com.zubro.drive.ui.theme.VaultOnAccent
import com.zubro.drive.ui.theme.VaultSurface
import com.zubro.drive.ui.theme.VaultTextMuted
import com.zubro.drive.ui.theme.VaultTextPrimary

@Composable
fun TelegramConnectPanel(
    profile: VaultProfile,
    authState: TgAuthState,
    tgUser: TelegramUserInfo?,
    candidateChannels: List<TelegramChannelInfo>,
    isProbingChannel: Boolean,
    channelBackupProbe: ChannelBackupProbe?,
    isBusy: Boolean,
    onSaveApiCredentials: (apiId: Int, apiHash: String) -> Unit,
    onResetApiCredentials: () -> Unit,
    onSendPhone: (String) -> Unit,
    onVerifyOtp: (String) -> Unit,
    onVerify2Fa: (String) -> Unit,
    onCreatePrivateChannel: () -> Unit,
    onBindSavedMessages: () -> Unit,
    onSelectChannel: (TelegramChannelInfo) -> Unit,
    onRestoreFromChannel: (chatId: Long, password: String) -> Unit,
    onDoneClose: () -> Unit
) {
    val hasApiKeys = profile.telegramApiId > 0 && profile.telegramApiHash.isNotBlank()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill(text = "TELEGRAM STORAGE", icon = Icons.Outlined.CloudSync)
            if (hasApiKeys) {
                TextButton(onClick = onResetApiCredentials) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(15.dp), tint = VaultTextMuted)
                    Spacer(Modifier.width(4.dp))
                    Text("Change API Keys", color = VaultTextMuted)
                }
            }
        }

        Text("Connect Your Telegram Account", style = MaterialTheme.typography.headlineMedium, color = VaultTextPrimary)
        Text(
            "ZubroDrive encrypts your files locally and stores them only in your own private Telegram channel. Your session stays inside @${profile.username}'s isolated sandbox.",
            style = MaterialTheme.typography.bodyMedium,
            color = VaultTextMuted
        )

        if (!hasApiKeys) {
            TelegramApiCredentialsCard(
                isBusy = isBusy,
                onSaveApiCredentials = onSaveApiCredentials
            )
        } else {
            TelegramAuthStepCards(
                authState = authState,
                isBusy = isBusy,
                onSendPhone = onSendPhone,
                onVerifyOtp = onVerifyOtp,
                onVerify2Fa = onVerify2Fa
            )

            if (authState is TgAuthState.Ready) {
                if (isProbingChannel) {
                    SectionCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = VaultEmerald, strokeWidth = 2.dp)
                            Text("Scanning ${profile.vaultChatTitle} for existing backups...", style = MaterialTheme.typography.bodyMedium, color = VaultTextPrimary)
                        }
                    }
                } else if (profile.vaultChatId != 0L && channelBackupProbe?.chatId == profile.vaultChatId && channelBackupProbe.hasIndexBackup) {
                    var recoverPw by remember(profile.vaultChatId) { mutableStateOf("") }
                    Surface(
                        color = VaultSurface,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(2.dp, VaultEmerald),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Outlined.Restore, contentDescription = null, tint = VaultTextPrimary)
                                Text("Previous Backup Found!", style = MaterialTheme.typography.titleMedium, color = VaultTextPrimary)
                            }
                            Text(
                                "This channel already has a ZubroDrive encrypted catalog (${channelBackupProbe.chunkMessagesCount} chunks). Enter your previous Vault Master Password to restore all your photos & videos:",
                                style = MaterialTheme.typography.bodyMedium,
                                color = VaultTextMuted
                            )
                            OutlinedTextField(
                                value = recoverPw,
                                onValueChange = { recoverPw = it },
                                label = { Text("Previous Vault Master Password") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = { onRestoreFromChannel(profile.vaultChatId, recoverPw) },
                                enabled = !isBusy && recoverPw.length >= 8,
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = VaultEmerald, contentColor = VaultOnAccent)
                            ) {
                                Text(if (isBusy) "Restoring..." else "Restore All Files & Notes", fontWeight = FontWeight.Bold)
                            }
                            TextButton(onClick = onDoneClose, modifier = Modifier.align(Alignment.End)) {
                                Text("Skip & Open Drive", color = VaultTextMuted)
                            }
                        }
                    }
                } else if (profile.vaultChatId != 0L && channelBackupProbe?.chatId == profile.vaultChatId && !channelBackupProbe.hasIndexBackup && channelBackupProbe.chunkMessagesCount > 0) {
                    SectionCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Outlined.Lock, contentDescription = null, tint = VaultAmber)
                                Text("${channelBackupProbe.chunkMessagesCount} Encrypted Chunk(s) Seen, No Index Found", style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                "This channel has encrypted .zdv chunks from an older install, but no ZUBRODRIVE_INDEX catalog was pinned before uninstalling (v1.0.7+ auto-pins after every upload). You can continue using this channel for new uploads or import a saved .zdidx file in Vault Settings.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = VaultTextMuted
                            )
                            OutlinedButton(
                                onClick = onDoneClose,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, VaultBorder)
                            ) {
                                Text("Continue to Drive", color = VaultTextPrimary)
                            }
                        }
                    }
                }

                SectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = VaultTextPrimary)
                            Text(
                                text = tgUser?.let { "Connected: ${it.fullName} (@${it.username})" } ?: "Telegram Authorized",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        if (profile.vaultChatId != 0L) {
                            Text(
                                text = "Active Storage Channel: ${profile.vaultChatTitle}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = VaultTextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Button(
                                onClick = onDoneClose,
                                modifier = Modifier.fillMaxWidth().height(46.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = VaultEmerald, contentColor = VaultOnAccent)
                            ) {
                                Text("Done · Open Drive", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Text(
                                text = "Create a private channel, bind Saved Messages, or choose an existing channel below.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = VaultTextMuted
                            )
                        }
                        Button(
                            onClick = onCreatePrivateChannel,
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = VaultEmerald, contentColor = VaultOnAccent)
                        ) {
                            Icon(Icons.Outlined.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Create Private Vault Channel", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onBindSavedMessages,
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, VaultBorder)
                        ) {
                            Icon(Icons.Outlined.BookmarkBorder, contentDescription = null, modifier = Modifier.size(18.dp), tint = VaultTextPrimary)
                            Spacer(Modifier.width(8.dp))
                            Text("Or Use Telegram Saved Messages", color = VaultTextPrimary)
                        }
                    }
                }

                if (candidateChannels.isNotEmpty()) {
                    SectionCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Or Bind / Restore Existing Channel", style = MaterialTheme.typography.titleMedium)
                            candidateChannels.forEach { ch ->
                                val selected = ch.chatId == profile.vaultChatId
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSelectChannel(ch) },
                                    color = if (selected) VaultEmerald else VaultSurface,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (selected) VaultEmerald else VaultBorder)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = ch.title,
                                                color = if (selected) VaultOnAccent else VaultTextPrimary,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Text(
                                                text = "Chat ID: ${ch.chatId}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontFamily = FontFamily.Monospace,
                                                color = if (selected) VaultOnAccent.copy(alpha = 0.75f) else VaultTextMuted
                                            )
                                        }
                                        if (selected) {
                                            Text("ACTIVE", color = VaultOnAccent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }

                            if (profile.vaultChatId != 0L && channelBackupProbe?.hasIndexBackup != true) {
                                var recoverPassword by remember { mutableStateOf("") }
                                Spacer(Modifier.height(4.dp))
                                Text("Manual Restore (.zdidx)", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Enter your previous vault Master Password if you pinned an encrypted catalog snapshot in this channel.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VaultTextMuted
                                )
                                OutlinedTextField(
                                    value = recoverPassword,
                                    onValueChange = { recoverPassword = it },
                                    label = { Text("Backup Vault Master Password") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    visualTransformation = PasswordVisualTransformation(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedButton(
                                    onClick = { onRestoreFromChannel(profile.vaultChatId, recoverPassword) },
                                    enabled = !isBusy && recoverPassword.length >= 8,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, VaultBorder)
                                ) {
                                    Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(18.dp), tint = VaultTextPrimary)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Restore Catalog from Selected Channel", color = VaultTextPrimary)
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
fun TelegramApiCredentialsCard(
    isBusy: Boolean,
    onSaveApiCredentials: (apiId: Int, apiHash: String) -> Unit
) {
    val context = LocalContext.current
    var apiIdText by remember { mutableStateOf("") }
    var apiHashText by remember { mutableStateOf("") }
    var showHowTo by remember { mutableStateOf(true) }

    SectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Key, contentDescription = null, tint = VaultTextPrimary)
                Text("Telegram API ID & Hash", style = MaterialTheme.typography.titleMedium)
            }
            Text(
                "Enter your personal Telegram app credentials so you never hit shared third-party rate limits.",
                style = MaterialTheme.typography.bodyMedium,
                color = VaultTextMuted
            )

            TextButton(onClick = { showHowTo = !showHowTo }) {
                Text(
                    text = if (showHowTo) "Hide 3-step guide" else "How to get free API ID in 1 minute",
                    color = VaultTextPrimary
                )
            }

            if (showHowTo) {
                Surface(
                    color = VaultSurface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, VaultBorder)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("1. Open my.telegram.org and log in with your phone.", style = MaterialTheme.typography.bodyMedium, color = VaultTextMuted)
                        Text("2. Tap 'API development tools' and create any app name.", style = MaterialTheme.typography.bodyMedium, color = VaultTextMuted)
                        Text("3. Copy App api_id (digits) & App api_hash (32 chars).", style = MaterialTheme.typography.bodyMedium, color = VaultTextMuted)
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://my.telegram.org")))
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, VaultBorder)
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp), tint = VaultTextPrimary)
                            Spacer(Modifier.width(6.dp))
                            Text("Open my.telegram.org", color = VaultTextPrimary)
                        }
                    }
                }
            }

            OutlinedTextField(
                value = apiIdText,
                onValueChange = { apiIdText = it.filter(Char::isDigit) },
                label = { Text("App api_id (numbers)") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = apiHashText,
                onValueChange = { apiHashText = it.trim() },
                label = { Text("App api_hash (32-char hex)") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { onSaveApiCredentials(apiIdText.toIntOrNull() ?: 0, apiHashText) },
                enabled = !isBusy && (apiIdText.toIntOrNull() ?: 0) > 0 && apiHashText.length >= 16,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = VaultEmerald, contentColor = VaultOnAccent)
            ) {
                Text("Save & Start Telegram Client", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun TelegramAuthStepCards(
    authState: TgAuthState,
    isBusy: Boolean,
    onSendPhone: (String) -> Unit,
    onVerifyOtp: (String) -> Unit,
    onVerify2Fa: (String) -> Unit
) {
    when (authState) {
        is TgAuthState.Uninitialized,
        is TgAuthState.Initializing -> {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = VaultEmerald, strokeWidth = 2.dp)
                    Text("Initializing encrypted TDLib session...", color = VaultTextPrimary)
                }
            }
        }

        is TgAuthState.WaitPhoneNumber -> {
            var phone by remember { mutableStateOf("+880") }
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.PhoneAndroid, contentDescription = null, tint = VaultTextPrimary)
                        Text("Log In to Telegram", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "Enter your phone number with country code (e.g. +8801XXXXXXXXX). Telegram will send a login code to your Telegram app.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VaultTextMuted
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Phone Number") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onSendPhone(phone) },
                        enabled = !isBusy && phone.length >= 8,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = VaultEmerald, contentColor = VaultOnAccent)
                    ) {
                        Text(if (isBusy) "Sending code..." else "Send Login Code", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        is TgAuthState.WaitCode -> {
            var otp by remember { mutableStateOf("") }
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Enter Telegram Verification Code", style = MaterialTheme.typography.titleMedium)
                    Text("Check your active Telegram messages or SMS for ${authState.phoneHint}.", style = MaterialTheme.typography.bodyMedium, color = VaultTextMuted)
                    OutlinedTextField(
                        value = otp,
                        onValueChange = { otp = it.filter(Char::isDigit) },
                        label = { Text("5-digit OTP code") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onVerifyOtp(otp) },
                        enabled = !isBusy && otp.length >= 4,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = VaultEmerald, contentColor = VaultOnAccent)
                    ) {
                        Text("Verify OTP", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        is TgAuthState.WaitPassword -> {
            var pw by remember { mutableStateOf("") }
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Telegram 2-Step Verification", style = MaterialTheme.typography.titleMedium)
                    if (authState.passwordHint.isNotBlank()) {
                        Text("Hint: ${authState.passwordHint}", color = VaultAmber, style = MaterialTheme.typography.bodyMedium)
                    }
                    OutlinedTextField(
                        value = pw,
                        onValueChange = { pw = it },
                        label = { Text("2FA Cloud Password") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onVerify2Fa(pw) },
                        enabled = !isBusy && pw.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = VaultEmerald, contentColor = VaultOnAccent)
                    ) {
                        Text("Verify 2FA Password", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        is TgAuthState.Error -> {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Telegram Session Error", style = MaterialTheme.typography.titleMedium)
                    Text(authState.message, style = MaterialTheme.typography.bodyMedium, color = VaultTextMuted)
                }
            }
        }

        is TgAuthState.LoggingOut,
        is TgAuthState.Closed -> {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Telegram Session Closed", style = MaterialTheme.typography.titleMedium)
                    Text("Reset API keys or re-open your vault to reconnect.", style = MaterialTheme.typography.bodyMedium, color = VaultTextMuted)
                }
            }
        }

        is TgAuthState.Ready -> Unit
    }
}
