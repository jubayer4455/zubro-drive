package com.zubro.drive.data.db

import kotlinx.serialization.Serializable

@Serializable
data class TelegramChunkRef(
    val chunkIndex: Int,
    val messageId: Long,
    val remoteFileId: String = "",
    val plainSizeBytes: Long,
    val encryptedSizeBytes: Long
)

@Serializable
data class VaultFolder(
    val id: String,
    val parentId: String? = null,
    val name: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
    val isStarred: Boolean = false,
    val isTrashed: Boolean = false,
    val trashedAtMs: Long? = null
)

enum class MediaCategory {
    IMAGE,
    VIDEO,
    AUDIO,
    DOCUMENT,
    ARCHIVE,
    OTHER
}

@Serializable
data class VaultFile(
    val id: String,
    val folderId: String? = null,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val sha256: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
    val isStarred: Boolean = false,
    val isTrashed: Boolean = false,
    val trashedAtMs: Long? = null,
    val isEncrypted: Boolean = true,
    val chunkSizeBytes: Long = 32L * 1024L * 1024L,
    val telegramChatId: Long,
    val chunks: List<TelegramChunkRef> = emptyList(),
    val localThumbFile: String? = null,
    val mediaWidth: Int = 0,
    val mediaHeight: Int = 0,
    val durationMs: Long = 0L,
    val sourceBucket: String? = null,
    val encryptionKeyId: String = "",
    val keepOffline: Boolean = false,
    val ocrText: String = "",
    val sealedKeyEnvelopeB64: String = ""
) {
    val category: MediaCategory
        get() = when {
            mimeType.startsWith("image/") -> MediaCategory.IMAGE
            mimeType.startsWith("video/") -> MediaCategory.VIDEO
            mimeType.startsWith("audio/") -> MediaCategory.AUDIO
            mimeType in setOf(
                "application/zip",
                "application/x-rar-compressed",
                "application/x-7z-compressed",
                "application/gzip"
            ) -> MediaCategory.ARCHIVE
            mimeType.startsWith("text/") ||
                mimeType == "application/pdf" ||
                mimeType.contains("document") ||
                mimeType.contains("spreadsheet") ||
                mimeType.contains("presentation") -> MediaCategory.DOCUMENT
            else -> MediaCategory.OTHER
        }
}

@Serializable
data class EncryptedNote(
    val id: String,
    val folderId: String? = null,
    val title: String,
    val content: String,
    val isPinned: Boolean = false,
    val isTrashed: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Serializable
enum class TransferDirection { UPLOAD, DOWNLOAD }

@Serializable
enum class TransferStatus {
    QUEUED,
    ENCRYPTING,
    RUNNING,
    PAUSED,
    FLOOD_WAIT,
    COMPLETED,
    FAILED,
    CANCELLED
}

@Serializable
data class TransferItem(
    val id: String,
    val direction: TransferDirection,
    val fileName: String,
    val mimeType: String,
    val totalBytes: Long,
    val processedBytes: Long = 0L,
    val currentChunk: Int = 0,
    val totalChunks: Int = 1,
    val status: TransferStatus = TransferStatus.QUEUED,
    val errorMessage: String? = null,
    val floodWaitUntilMs: Long = 0L,
    val targetFolderId: String? = null,
    val fileId: String? = null,
    val localUriString: String? = null,
    val sourceBucket: String? = null,
    val targetChatId: Long = 0L,
    val sha256Hint: String = "",
    val completedChunks: List<TelegramChunkRef> = emptyList(),
    val speedBytesPerSec: Long = 0L,
    val createdAtMs: Long = System.currentTimeMillis()
) {
    val progress: Float
        get() = if (totalBytes <= 0L) 0f else (processedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
}

@Serializable
data class LockedDepositRecord(
    val depositId: String,
    val sealedMetaB64: String,
    val sealedKeyB64: String,
    val sha256: String,
    val chunkFiles: List<String>,
    val chunkPlainSizes: List<Long>,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class BackupBucketConfig(
    val bucketId: String,
    val bucketName: String,
    val enabled: Boolean
)

@Serializable
data class VaultIndexSnapshot(
    val schemaVersion: Int = 2,
    val exportedAtMs: Long = System.currentTimeMillis(),
    val vaultUsername: String,
    val vaultDisplayName: String,
    val vaultChatId: Long,
    val vaultChatTitle: String,
    val folders: List<VaultFolder>,
    val files: List<VaultFile>,
    val notes: List<EncryptedNote> = emptyList(),
    val backupBuckets: List<BackupBucketConfig>,
    val sourceFileKeyFingerprint: String = "",
    val depositPrivateKeyB64: String = "",
    val inlineThumbsB64: Map<String, String> = emptyMap()
)

@Serializable
enum class AppThemeMode {
    SYSTEM,
    LIGHT_WHITE,
    OLED_BLACK
}

@Serializable
enum class StealthLauncherAlias(val aliasClass: String, val displayLabel: String) {
    DEFAULT("com.zubro.drive.AliasDefault", "ZubroDrive (Default)"),
    NOTES("com.zubro.drive.AliasNotes", "Quick Notes"),
    CALCULATOR("com.zubro.drive.AliasCalc", "Unit Calc")
}

data class VaultStorageStats(
    val totalFiles: Int = 0,
    val totalFolders: Int = 0,
    val totalNotes: Int = 0,
    val offlinePinnedFiles: Int = 0,
    val ocrIndexedFiles: Int = 0,
    val trashedFiles: Int = 0,
    val totalBytesStoredOnTelegram: Long = 0L,
    val imageCount: Int = 0,
    val videoCount: Int = 0,
    val documentCount: Int = 0,
    val imageBytes: Long = 0L,
    val videoBytes: Long = 0L,
    val documentBytes: Long = 0L,
    val audioBytes: Long = 0L,
    val trashedBytes: Long = 0L,
    val localCacheBytes: Long = 0L,
    val offlinePinnedBytes: Long = 0L
)
