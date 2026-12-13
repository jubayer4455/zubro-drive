package com.zubro.drive.telegram

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.drinkless.tdlib.TdApi
import java.io.File

data class TelegramUserInfo(
    val id: Long,
    val fullName: String,
    val username: String,
    val phoneNumber: String,
    val isPremium: Boolean
)

data class TelegramChannelInfo(
    val chatId: Long,
    val title: String,
    val isSavedMessages: Boolean
)

data class ChannelBackupProbe(
    val chatId: Long,
    val hasIndexBackup: Boolean,
    val indexMessageId: Long = 0L,
    val indexCaption: String = "",
    val chunkMessagesCount: Int = 0
)

data class UploadedDocumentResult(
    val messageId: Long,
    val remoteFileId: String,
    val fileSize: Long
)

/**
 * High-level Telegram operations over an isolated [VaultTdClient].
 */
class TelegramVaultRepository(private val client: VaultTdClient) {

    suspend fun sendPhoneNumber(phone: String) {
        val cleaned = phone.trim()
        client.send(
            TdApi.SetAuthenticationPhoneNumber().apply {
                phoneNumber = cleaned
                settings = TdApi.PhoneNumberAuthenticationSettings()
            }
        )
    }

    suspend fun verifyOtpCode(code: String) {
        client.send(TdApi.CheckAuthenticationCode(code.trim()))
    }

    suspend fun verify2FaPassword(password: String) {
        client.send(TdApi.CheckAuthenticationPassword(password))
    }

    suspend fun logout() {
        client.send(TdApi.LogOut())
    }

    suspend fun getCurrentUser(): TelegramUserInfo {
        val user = client.send(TdApi.GetMe())
        val uname = user.usernames?.activeUsernames?.firstOrNull() ?: ""
        val name = listOf(user.firstName, user.lastName).filter { it.isNotBlank() }.joinToString(" ")
        return TelegramUserInfo(
            id = user.id,
            fullName = name.ifBlank { "Telegram User" },
            username = uname,
            phoneNumber = user.phoneNumber ?: "",
            isPremium = user.isPremium
        )
    }

    suspend fun getOrCreateSavedMessagesChat(): TelegramChannelInfo {
        val me = getCurrentUser()
        val chat = client.send(TdApi.CreatePrivateChat(me.id, false))
        return TelegramChannelInfo(
            chatId = chat.id,
            title = "Saved Messages",
            isSavedMessages = true
        )
    }

    suspend fun createPrivateVaultChannel(vaultUsername: String): TelegramChannelInfo {
        val title = "ZubroDrive Vault (@$vaultUsername)"
        val chat = client.send(
            TdApi.CreateNewSupergroupChat().apply {
                this.title = title
                this.isForum = false
                this.isChannel = true
                this.description = "Encrypted personal backup storage managed by ZubroDrive. Do not delete messages manually."
                this.messageAutoDeleteTime = 0
                this.forImport = false
            }
        )
        return TelegramChannelInfo(
            chatId = chat.id,
            title = chat.title,
            isSavedMessages = false
        )
    }

    suspend fun listVaultCandidateChats(): List<TelegramChannelInfo> {
        val me = runCatching { getCurrentUser() }.getOrNull()
        val chats = client.send(TdApi.GetChats(TdApi.ChatListMain(), 60))
        val results = mutableListOf<TelegramChannelInfo>()
        for (chatId in chats.chatIds) {
            val chat = runCatching { client.send(TdApi.GetChat(chatId)) }.getOrNull() ?: continue
            val isSaved = me != null && chat.type is TdApi.ChatTypePrivate &&
                (chat.type as TdApi.ChatTypePrivate).userId == me.id
            val isChannel = chat.type is TdApi.ChatTypeSupergroup &&
                (chat.type as TdApi.ChatTypeSupergroup).isChannel
            if (isSaved || isChannel) {
                results += TelegramChannelInfo(
                    chatId = chat.id,
                    title = if (isSaved) "Saved Messages (Private)" else chat.title,
                    isSavedMessages = isSaved
                )
            }
        }
        return results
    }

    /**
     * Uploads an already-encrypted document file to Telegram and awaits final server confirmation
     * ([TdApi.UpdateMessageSendSucceeded]), reporting real byte-level progress.
     */
    suspend fun uploadEncryptedDocument(
        chatId: Long,
        localEncryptedFile: File,
        caption: String,
        onProgressBytes: (uploaded: Long, total: Long) -> Unit
    ): UploadedDocumentResult = coroutineScope {
        val completion = CompletableDeferred<TdApi.Message>()

        val pendingMsg = client.send(
            TdApi.SendMessage().apply {
                this.chatId = chatId
                this.inputMessageContent = TdApi.InputMessageDocument().apply {
                    this.document = TdApi.InputDocument().apply {
                        this.document = TdApi.InputFileLocal(localEncryptedFile.absolutePath)
                        this.disableContentTypeDetection = true
                    }
                    this.caption = TdApi.FormattedText(caption, emptyArray())
                }
            }
        )

        val tempMsgId = pendingMsg.id
        val fileId = (pendingMsg.content as? TdApi.MessageDocument)?.document?.document?.id ?: 0

        val progressJob = launch {
            if (fileId > 0) {
                client.trackFile(fileId).collect { f ->
                    onProgressBytes(f.remote.uploadedSize, f.size.coerceAtLeast(localEncryptedFile.length()))
                }
            }
        }

        val sendResultJob = launch {
            client.updates.collect { upd ->
                when (upd) {
                    is TdApi.UpdateMessageSendSucceeded -> {
                        if (upd.oldMessageId == tempMsgId && upd.message.chatId == chatId) {
                            completion.complete(upd.message)
                        }
                    }
                    is TdApi.UpdateMessageSendFailed -> {
                        if (upd.oldMessageId == tempMsgId && upd.message.chatId == chatId) {
                            completion.completeExceptionally(
                                TdException(upd.error?.code ?: 500, upd.error?.message ?: "Message send failed")
                            )
                        }
                    }
                }
            }
        }

        try {
            val confirmed = completion.await()
            val remote = (confirmed.content as? TdApi.MessageDocument)?.document?.document?.remote
            UploadedDocumentResult(
                messageId = confirmed.id,
                remoteFileId = remote?.uniqueId ?: "",
                fileSize = localEncryptedFile.length()
            )
        } finally {
            progressJob.cancel()
            sendResultJob.cancel()
        }
    }

    /**
     * Downloads a Telegram message's document file synchronously via TDLib updates, returning the local path.
     */
    suspend fun downloadDocumentForMessage(
        chatId: Long,
        messageId: Long,
        onProgressBytes: (downloaded: Long, total: Long) -> Unit
    ): File = coroutineScope {
        val message = client.send(TdApi.GetMessage(chatId, messageId))
        val docFile = (message.content as? TdApi.MessageDocument)?.document?.document
            ?: throw IllegalStateException("Telegram message $messageId does not contain a document")

        if (docFile.local.isDownloadingCompleted && docFile.local.path.isNotBlank()) {
            val existing = File(docFile.local.path)
            if (existing.exists()) {
                onProgressBytes(existing.length(), existing.length())
                return@coroutineScope existing
            }
        }

        val trackJob = launch {
            client.trackFile(docFile.id).collect { f ->
                onProgressBytes(f.local.downloadedSize, f.size)
            }
        }

        try {
            val resultFile = client.send(
                TdApi.DownloadFile().apply {
                    this.fileId = docFile.id
                    this.priority = 32
                    this.offset = 0
                    this.limit = 0
                    this.synchronous = true
                }
            )
            val path = resultFile.local.path
            require(path.isNotBlank() && File(path).exists()) {
                "Downloaded file path unavailable"
            }
            File(path)
        } finally {
            trackJob.cancel()
        }
    }

    suspend fun deleteMessages(chatId: Long, messageIds: List<Long>) {
        if (messageIds.isEmpty()) return
        client.send(
            TdApi.DeleteMessages().apply {
                this.chatId = chatId
                this.messageIds = messageIds.toLongArray()
                this.revoke = true
            }
        )
    }

    suspend fun uploadAndPinVaultIndex(
        chatId: Long,
        encryptedIndexFile: File,
        caption: String
    ): Long {
        val result = uploadEncryptedDocument(
            chatId = chatId,
            localEncryptedFile = encryptedIndexFile,
            caption = caption,
            onProgressBytes = { _, _ -> }
        )
        runCatching {
            client.send(
                TdApi.PinChatMessage().apply {
                    this.chatId = chatId
                    this.messageId = result.messageId
                    this.disableNotification = true
                    this.onlyForSelf = false
                }
            )
        }
        return result.messageId
    }

    private fun isVaultIndexMessage(msg: TdApi.Message?): Boolean {
        if (msg == null) return false
        val doc = (msg.content as? TdApi.MessageDocument) ?: return false
        val caption = doc.caption?.text ?: ""
        val fileName = doc.document?.fileName ?: ""
        return caption.contains("ZUBRODRIVE_INDEX", ignoreCase = true) ||
            fileName.endsWith(".zdidx", ignoreCase = true)
    }

    private fun isVaultChunkMessage(msg: TdApi.Message?): Boolean {
        if (msg == null) return false
        val doc = (msg.content as? TdApi.MessageDocument) ?: return false
        val caption = doc.caption?.text ?: ""
        val fileName = doc.document?.fileName ?: ""
        return caption.contains("ZUBRODRIVE_CHUNK", ignoreCase = true) ||
            fileName.endsWith(".zdv", ignoreCase = true)
    }

    suspend fun probeChannelBackup(chatId: Long): ChannelBackupProbe {
        runCatching { client.send(TdApi.OpenChat(chatId)) }
        return try {
            var latestIndexId = 0L
            var latestCaption = ""
            var chunkCount = 0

            val pinned = runCatching { client.send(TdApi.GetChatPinnedMessage(chatId)) }.getOrNull()
            if (isVaultIndexMessage(pinned)) {
                latestIndexId = pinned!!.id
                latestCaption = (pinned.content as? TdApi.MessageDocument)?.caption?.text ?: ""
            }

            val searched = runCatching {
                client.send(
                    TdApi.SearchChatMessages().apply {
                        this.chatId = chatId
                        this.query = "ZUBRODRIVE_INDEX"
                        this.fromMessageId = 0L
                        this.offset = 0
                        this.limit = 10
                        this.filter = TdApi.SearchMessagesFilterDocument()
                    }
                )
            }.getOrNull()
            searched?.messages?.firstOrNull { isVaultIndexMessage(it) }?.let { msg ->
                if (msg.id > latestIndexId) {
                    latestIndexId = msg.id
                    latestCaption = (msg.content as? TdApi.MessageDocument)?.caption?.text ?: ""
                }
            }

            var fromMsgId = 0L
            repeat(3) {
                val history = runCatching {
                    client.send(TdApi.GetChatHistory(chatId, fromMsgId, 0, 50, false))
                }.getOrNull() ?: return@repeat
                val msgs = history.messages
                if (msgs.isEmpty()) return@repeat
                for (m in msgs) {
                    if (isVaultIndexMessage(m) && m.id > latestIndexId) {
                        latestIndexId = m.id
                        latestCaption = (m.content as? TdApi.MessageDocument)?.caption?.text ?: ""
                    } else if (isVaultChunkMessage(m)) {
                        chunkCount++
                    }
                }
                val oldestId = msgs.lastOrNull()?.id ?: 0L
                if (oldestId == 0L || oldestId == fromMsgId) return@repeat
                fromMsgId = oldestId
            }

            ChannelBackupProbe(
                chatId = chatId,
                hasIndexBackup = latestIndexId > 0L,
                indexMessageId = latestIndexId,
                indexCaption = latestCaption,
                chunkMessagesCount = chunkCount
            )
        } finally {
            runCatching { client.send(TdApi.CloseChat(chatId)) }
        }
    }

    suspend fun findLatestVaultIndexFile(chatId: Long): File? {
        val probe = probeChannelBackup(chatId)
        if (!probe.hasIndexBackup || probe.indexMessageId == 0L) return null
        return downloadDocumentForMessage(chatId, probe.indexMessageId) { _, _ -> }
    }
}
