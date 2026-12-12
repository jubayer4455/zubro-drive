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
import com.zubro.drive.telegram.TelegramChannelInfo
import com.zubro.drive.telegram.TelegramUserInfo
import com.zubro.drive.telegram.TgAuthState
import com.zubro.drive.ui.common.SectionCard
import com.zubro.drive.ui.common.StatusPill
import com.zubro.drive.ui.theme.VaultAmber
import com.zubro.drive.ui.theme.VaultBorder
import com.zubro.drive.ui.theme.VaultCanvas
import com.zubro.drive.ui.theme.VaultEmerald
import com.zubro.drive.ui.theme.VaultSurface
import com.zubro.drive.ui.theme.VaultTextMuted
import com.zubro.drive.ui.theme.VaultTextPrimary

@Composable
fun TelegramConnectPanel(
    profile: VaultProfile,
    authState: TgAuthState,
    tgUser: TelegramUserInfo?,
    candidateChannels: List<TelegramChannelInfo>,
    isBusy: Boolean,
    onSaveApiCredentials: (apiId: Int, apiHash: String) -> Unit,
    onResetApiCredentials: () -> Unit,
    onSendPhone: (String) -> Unit,
    onVerifyOtp: (String) -> Unit,
    onVerify2Fa: (String) -> Unit,
    onCreatePrivateChannel: () -> Unit,
    onBindSavedMessages: () -> Unit,
    onSelectChannel: (TelegramChannelInfo) -> Unit,
    onRestoreFromChannel: (chatId: Long, password: String) -> Unit
) {
    val context = LocalContext.current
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
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Change API Keys")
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
            var apiIdText by remember { mutableStateOf("") }
            var apiHashText by remember { mutableStateOf("") }
            var showHowTo by remember { mutableStateOf(true) }

            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Key, contentDescription = null, tint = VaultEmerald)
                        Text("Telegram API ID & Hash", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "Enter your personal Telegram app credentials so you never hit shared third-party rate limits.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VaultTextMuted
                    )

                    TextButton(onClick = { showHowTo = !showHowTo }) {
                        Text(if (showHowTo) "Hide 3-step guide" else "How to get free API ID in 1 minute")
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
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Open my.telegram.org")
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = apiIdText,
                        onValueChange = { apiIdText = it.filter(Char::isDigit) },
                        label = { Text("App api_id (numbers)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = apiHashText,
                        onValueChange = { apiHashText = it.trim() },
                        label = { Text("App api_hash (32-char hex)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onSaveApiCredentials(apiIdText.toIntOrNull() ?: 0, apiHashText) },
                        enabled = (apiIdText.toIntOrNull() ?: 0) > 0 && apiHashText.length >= 16,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = VaultEmerald, contentColor = VaultCanvas)
                    ) {
                        Text("Save & Start Telegram Client", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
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
                                Icon(Icons.Outlined.PhoneAndroid, contentDescription = null, tint = VaultEmerald)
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
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = { onSendPhone(phone) },
                                enabled = !isBusy && phone.length >= 8,
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = VaultEmerald, contentColor = VaultCanvas)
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
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = { onVerifyOtp(otp) },
                                enabled = !isBusy && otp.length >= 4,
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = VaultEmerald, contentColor = VaultCanvas)
                            ) {
                                Text(if (isBusy) "Verifying..." else "Verify Code", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                is TgAuthState.WaitPassword -> {
                    var tg2fa by remember { mutableStateOf("") }
                    SectionCard {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Two-Step Verification Password", style = MaterialTheme.typography.titleMedium)
                            if (authState.passwordHint.isNotBlank()) {
                                Text("Hint: ${authState.passwordHint}", style = MaterialTheme.typography.bodyMedium, color = VaultAmber)
                            }
                            OutlinedTextField(
                                value = tg2fa,
                                onValueChange = { tg2fa = it },
                                label = { Text("Telegram 2FA Password") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = { onVerify2Fa(tg2fa) },
                                enabled = !isBusy && tg2fa.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = VaultEmerald, contentColor = VaultCanvas)
                            ) {
                                Text("Complete Login", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                is TgAuthState.Ready -> {
                    SectionCard {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = VaultEmerald)
                                Column {
                                    Text(tgUser?.fullName ?: "Telegram Connected", style = MaterialTheme.typography.titleMedium)
                                    val limitLabel = if (tgUser?.isPremium == true) "4 GB/file limit (Premium)" else "2 GB/file limit (Standard)"
                                    Text(
                                        "${if (tgUser?.username?.isNotBlank() == true) "@${tgUser.username} · " else ""}$limitLabel",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = FontFamily.Monospace,
                                        color = VaultEmerald
                                    )
                                }
                            }

                            Text("Choose or Create Private Vault Storage", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Recommended: create a dedicated Private Channel so personal backups stay completely separate from your regular chats.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = VaultTextMuted
                            )

                            Button(
                                onClick = onCreatePrivateChannel,
                                enabled = !isBusy,
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = VaultEmerald, contentColor = VaultCanvas)
                            ) {
                                Icon(Icons.Outlined.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Create Private Vault Channel", fontWeight = FontWeight.Bold)
                            }

                            OutlinedButton(
                                onClick = onBindSavedMessages,
                                enabled = !isBusy,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Outlined.BookmarkBorder, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Or Use Saved Messages")
                            }

                            if (candidateChannels.isNotEmpty()) {
                                Text("Or pick an existing private channel:", style = MaterialTheme.typography.bodyMedium, color = VaultTextMuted)
                                candidateChannels.forEach { ch ->
                                    val selected = ch.chatId == profile.vaultChatId
                                    Surface(
                                        modifier = Modifier.fillMaxWidth().clickable { onSelectChannel(ch) },
                                        color = if (selected) VaultEmerald.copy(alpha = 0.14f) else VaultSurface,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, if (selected) VaultEmerald else VaultBorder)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(ch.title, style = MaterialTheme.typography.bodyLarge, color = VaultTextPrimary)
                                            if (selected) {
                                                Text("ACTIVE", style = MaterialTheme.typography.labelMedium, color = VaultEmerald)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Restore existing encrypted backup on new phone
                    if (candidateChannels.isNotEmpty()) {
                        var restoreChatId by remember(candidateChannels) {
                            mutableStateOf(
                                candidateChannels.firstOrNull { it.title.contains("ZubroDrive", ignoreCase = true) }?.chatId
                                    ?: candidateChannels.first().chatId
                            )
                        }
                        var restorePw by remember { mutableStateOf("") }
                        SectionCard {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Outlined.Restore, contentDescription = null, tint = VaultAmber)
                                    Text("Switching Phones? Restore Backup Index", style = MaterialTheme.typography.titleMedium)
                                }
                                Text(
                                    "If you previously pinned an encrypted ZubroDrive Vault Index in a private channel, pick that channel and enter its original Master Password. Keyring automatically links old encrypted files.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VaultTextMuted
                                )
                                OutlinedTextField(
                                    value = restorePw,
                                    onValueChange = { restorePw = it },
                                    label = { Text("Original Vault Master Password") },
                                    visualTransformation = PasswordVisualTransformation(),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedButton(
                                    onClick = { onRestoreFromChannel(restoreChatId, restorePw) },
                                    enabled = !isBusy && restorePw.length >= 8 && restoreChatId != 0L,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Restore Catalog from Selected Channel")
                                }
                            }
                        }
                    }
                }

                is TgAuthState.Error -> {
                    SectionCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Telegram connection error: ${authState.message}", color = VaultAmber)
                            OutlinedButton(onClick = onResetApiCredentials, shape = RoundedCornerShape(10.dp)) {
                                Text("Reset API Credentials & Retry")
                            }
                        }
                    }
                }

                is TgAuthState.LoggingOut,
                is TgAuthState.Closed -> {
                    SectionCard {
                        Text("Telegram session closed.", color = VaultTextMuted)
                    }
                }
            }
        }
    }
}
