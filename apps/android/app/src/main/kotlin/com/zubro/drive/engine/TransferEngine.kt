package com.zubro.drive.engine

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.zubro.drive.data.db.TelegramChunkRef
import com.zubro.drive.data.db.TransferDirection
import com.zubro.drive.data.db.TransferItem
import com.zubro.drive.data.db.TransferStatus
import com.zubro.drive.data.db.VaultDatabase
import com.zubro.drive.data.db.VaultFile
import com.zubro.drive.security.ActiveVaultSession
import com.zubro.drive.security.VaultCrypto
import com.zubro.drive.telegram.TdException
import com.zubro.drive.telegram.TelegramVaultRepository
import com.zubro.drive.telegram.UploadedDocumentResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * FloodWait-safe, AES-256-GCM chunked upload & download engine.
 * Supports SHA-256 deduplication, bounded concurrency (max 2 parallel transfers), pause/resume,
 * and automatic Telegram FLOOD_WAIT backoff with live countdown.
 */
class TransferEngine(
    private val context: Context,
    private val session: ActiveVaultSession,
    private val db: VaultDatabase,
    private val telegramRepo: TelegramVaultRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val concurrencySemaphore = Semaphore(MAX_CONCURRENT_TRANSFERS)

    private val _transfers = MutableStateFlow<List<TransferItem>>(emptyList())
    val transfers: StateFlow<List<TransferItem>> = _transfers.asStateFlow()

    private val activeJobs = ConcurrentHashMap<String, Job>()

    fun enqueueUpload(uri: Uri, targetFolderId: String?, sourceBucket: String? = null): String {
        val (displayName, sizeBytes, mimeType) = queryUriMeta(uri)
        val id = UUID.randomUUID().toString()
        val totalChunks = if (sizeBytes <= 0L) 1 else ((sizeBytes + CHUNK_SIZE_BYTES - 1) / CHUNK_SIZE_BYTES).toInt()
        val item = TransferItem(
            id = id,
            direction = TransferDirection.UPLOAD,
            fileName = displayName,
            mimeType = mimeType,
            totalBytes = sizeBytes,
            totalChunks = totalChunks,
            status = TransferStatus.QUEUED,
            targetFolderId = targetFolderId,
            localUriString = uri.toString()
        )
        _transfers.update { listOf(item) + it }
        launchUploadJob(id, uri, targetFolderId, sourceBucket)
        return id
    }

    fun enqueueDownloadToSecureCache(
        vaultFile: VaultFile,
        onReady: (File) -> Unit = {},
        onError: (String) -> Unit = {}
    ): String {
        val cached = getExistingDecryptedFile(vaultFile)
        if (cached != null) {
            onReady(cached)
            return "cached_${vaultFile.id}"
        }

        val id = UUID.randomUUID().toString()
        val item = TransferItem(
            id = id,
            direction = TransferDirection.DOWNLOAD,
            fileName = vaultFile.name,
            mimeType = vaultFile.mimeType,
            totalBytes = vaultFile.sizeBytes,
            totalChunks = vaultFile.chunks.size.coerceAtLeast(1),
            status = TransferStatus.QUEUED,
            fileId = vaultFile.id
        )
        _transfers.update { listOf(item) + it }
        launchDownloadJob(id, vaultFile, onReady, onError)
        return id
    }

    fun getExistingDecryptedFile(vaultFile: VaultFile): File? {
        val safeName = vaultFile.name.replace(Regex("[^a-zA-Z0-9._ -]"), "_")
        val target = File(session.secureTmpDir, "${vaultFile.id}_$safeName")
        return if (target.exists() && target.length() == vaultFile.sizeBytes) target else null
    }

    fun pauseTransfer(id: String) {
        activeJobs.remove(id)?.cancel()
        updateItem(id) { it.copy(status = TransferStatus.PAUSED, errorMessage = null) }
    }

    fun cancelTransfer(id: String) {
        activeJobs.remove(id)?.cancel()
        updateItem(id) { it.copy(status = TransferStatus.CANCELLED) }
    }

    fun resumeOrRetry(id: String) {
        val item = _transfers.value.firstOrNull { it.id == id } ?: return
        when (item.direction) {
            TransferDirection.UPLOAD -> {
                val uriStr = item.localUriString ?: return
                updateItem(id) { it.copy(status = TransferStatus.QUEUED, errorMessage = null) }
                launchUploadJob(id, Uri.parse(uriStr), item.targetFolderId, null)
            }
            TransferDirection.DOWNLOAD -> {
                val fileId = item.fileId ?: return
                val vf = db.files.value.firstOrNull { it.id == fileId } ?: return
                updateItem(id) { it.copy(status = TransferStatus.QUEUED, errorMessage = null) }
                launchDownloadJob(id, vf, {}, {})
            }
        }
    }

    fun clearFinished() {
        _transfers.update { list ->
            list.filterNot {
                it.status == TransferStatus.COMPLETED || it.status == TransferStatus.CANCELLED
            }
        }
    }

    private fun launchUploadJob(
        transferId: String,
        uri: Uri,
        targetFolderId: String?,
        sourceBucket: String?
    ) {
        val job = scope.launch {
            try {
                concurrencySemaphore.withPermit {
                    performUpload(transferId, uri, targetFolderId, sourceBucket)
                }
            } catch (_: CancellationException) {
                // Paused or cancelled cleanly
            } catch (e: Exception) {
                updateItem(transferId) {
                    it.copy(status = TransferStatus.FAILED, errorMessage = e.message ?: "Upload failed")
                }
            } finally {
                activeJobs.remove(transferId)
            }
        }
        activeJobs[transferId] = job
    }

    private suspend fun performUpload(
        transferId: String,
        uri: Uri,
        targetFolderId: String?,
        sourceBucket: String?
    ) {
        val chatId = session.profile.vaultChatId
        require(chatId != 0L) { "Connect Telegram & select a Vault channel first" }

        val (fileName, reportedSize, mimeType) = queryUriMeta(uri)
        updateItem(transferId) { it.copy(status = TransferStatus.ENCRYPTING) }

        val (sha256, actualSize) = context.contentResolver.openInputStream(uri)?.use { stream ->
            VaultCrypto.sha256Hex(stream)
        } ?: throw IllegalStateException("Cannot read selected file")

        val effectiveSize = if (actualSize > 0L) actualSize else reportedSize

        // Deduplication check inside current vault
        val existing = db.findActiveBySha256(sha256)
        if (existing != null) {
            if (existing.folderId == targetFolderId) {
                updateItem(transferId) {
                    it.copy(
                        status = TransferStatus.COMPLETED,
                        processedBytes = effectiveSize,
                        totalBytes = effectiveSize,
                        errorMessage = "Skipped duplicate (SHA-256 matched existing backup)"
                    )
                }
                return
            } else {
                // Pointer reuse without re-uploading bytes!
                val pointerCopy = existing.copy(
                    id = UUID.randomUUID().toString(),
                    folderId = targetFolderId,
                    name = fileName,
                    createdAtMs = System.currentTimeMillis(),
                    updatedAtMs = System.currentTimeMillis()
                )
                db.upsertFile(pointerCopy)
                updateItem(transferId) {
                    it.copy(
                        status = TransferStatus.COMPLETED,
                        processedBytes = effectiveSize,
                        totalBytes = effectiveSize,
                        fileId = pointerCopy.id
                    )
                }
                return
            }
        }

        val fileId = UUID.randomUUID().toString()
        val mediaInfo = ThumbnailCryptoHelper.extractAndSaveEncryptedThumb(
            context = context,
            uri = uri,
            mimeType = mimeType,
            fileId = fileId,
            thumbsDir = session.thumbsDir,
            fileKey = session.fileKey
        )

        val totalChunks = if (effectiveSize <= 0L) 1
        else ((effectiveSize + CHUNK_SIZE_BYTES - 1) / CHUNK_SIZE_BYTES).toInt()

        val uploadedChunks = mutableListOf<TelegramChunkRef>()
        var bytesCompletedBeforeChunk = 0L

        context.contentResolver.openInputStream(uri)?.use { input ->
            for (chunkIndex in 0 until totalChunks) {
                val encChunkFile = File(session.secureTmpDir, "${fileId}_part_$chunkIndex.zdv")
                try {
                    updateItem(transferId) {
                        it.copy(
                            status = TransferStatus.ENCRYPTING,
                            currentChunk = chunkIndex + 1,
                            totalChunks = totalChunks,
                            totalBytes = effectiveSize
                        )
                    }
                    val aad = "$fileId:$chunkIndex".toByteArray(Charsets.UTF_8)
                    val plainChunkLen = VaultCrypto.encryptStreamRangeToFile(
                        key = session.fileKey,
                        inputStream = input,
                        maxBytes = CHUNK_SIZE_BYTES,
                        outputFile = encChunkFile,
                        aad = aad
                    )

                    updateItem(transferId) { it.copy(status = TransferStatus.RUNNING) }

                    val uploaded = uploadChunkWithFloodWait(
                        transferId = transferId,
                        chatId = chatId,
                        encFile = encChunkFile,
                        caption = "ZUBRODRIVE_CHUNK · $fileId · #$chunkIndex",
                        baseOffset = bytesCompletedBeforeChunk,
                        plainChunkLen = plainChunkLen,
                        totalFileBytes = effectiveSize
                    )

                    uploadedChunks += TelegramChunkRef(
                        chunkIndex = chunkIndex,
                        messageId = uploaded.messageId,
                        remoteFileId = uploaded.remoteFileId,
                        plainSizeBytes = plainChunkLen,
                        encryptedSizeBytes = encChunkFile.length()
                    )
                    bytesCompletedBeforeChunk += plainChunkLen
                } finally {
                    encChunkFile.delete()
                }
            }
        } ?: throw IllegalStateException("Unable to open input stream")

        val vaultFile = VaultFile(
            id = fileId,
            folderId = targetFolderId,
            name = fileName,
            mimeType = mimeType,
            sizeBytes = effectiveSize,
            sha256 = sha256,
            isEncrypted = true,
            chunkSizeBytes = CHUNK_SIZE_BYTES,
            telegramChatId = chatId,
            chunks = uploadedChunks,
            localThumbFile = mediaInfo.thumbFileName,
            mediaWidth = mediaInfo.width,
            mediaHeight = mediaInfo.height,
            durationMs = mediaInfo.durationMs,
            sourceBucket = sourceBucket,
            encryptionKeyId = session.primaryFileKeyId
        )
        db.upsertFile(vaultFile)

        updateItem(transferId) {
            it.copy(
                status = TransferStatus.COMPLETED,
                processedBytes = effectiveSize,
                totalBytes = effectiveSize,
                fileId = fileId
            )
        }
    }

    private suspend fun uploadChunkWithFloodWait(
        transferId: String,
        chatId: Long,
        encFile: File,
        caption: String,
        baseOffset: Long,
        plainChunkLen: Long,
        totalFileBytes: Long
    ): UploadedDocumentResult {
        var attempt = 0
        while (true) {
            try {
                return telegramRepo.uploadEncryptedDocument(
                    chatId = chatId,
                    localEncryptedFile = encFile,
                    caption = caption
                ) { uploadedEncBytes, totalEncBytes ->
                    val ratio = if (totalEncBytes <= 0L) 0.0
                    else (uploadedEncBytes.toDouble() / totalEncBytes.toDouble()).coerceIn(0.0, 1.0)
                    val estimatedPlainDone = baseOffset + (plainChunkLen * ratio).toLong()
                    updateItem(transferId) {
                        it.copy(
                            status = TransferStatus.RUNNING,
                            processedBytes = estimatedPlainDone.coerceAtMost(totalFileBytes)
                        )
                    }
                }
            } catch (e: TdException) {
                if (e.isFloodWait && attempt < 4) {
                    attempt++
                    val waitSec = e.floodWaitSeconds.coerceIn(5L, 300L) + 2L
                    val untilMs = System.currentTimeMillis() + waitSec * 1000L
                    updateItem(transferId) {
                        it.copy(
                            status = TransferStatus.FLOOD_WAIT,
                            floodWaitUntilMs = untilMs,
                            errorMessage = "Telegram rate limit — auto-resuming in ${waitSec}s"
                        )
                    }
                    delay(waitSec * 1000L)
                } else {
                    throw e
                }
            }
        }
    }

    private fun launchDownloadJob(
        transferId: String,
        vaultFile: VaultFile,
        onReady: (File) -> Unit,
        onError: (String) -> Unit
    ) {
        val job = scope.launch {
            try {
                concurrencySemaphore.withPermit {
                    val outFile = performDownload(transferId, vaultFile)
                    onReady(outFile)
                }
            } catch (_: CancellationException) {
                // Paused or cancelled cleanly
            } catch (e: Exception) {
                val msg = e.message ?: "Download failed"
                updateItem(transferId) { it.copy(status = TransferStatus.FAILED, errorMessage = msg) }
                onError(msg)
            } finally {
                activeJobs.remove(transferId)
            }
        }
        activeJobs[transferId] = job
    }

    private suspend fun performDownload(transferId: String, vaultFile: VaultFile): File {
        val safeName = vaultFile.name.replace(Regex("[^a-zA-Z0-9._ -]"), "_")
        val destFile = File(session.secureTmpDir, "${vaultFile.id}_$safeName")
        val tempOut = File(session.secureTmpDir, "${vaultFile.id}_assembling.tmp")

        val sortedChunks = vaultFile.chunks.sortedBy { it.chunkIndex }
        require(sortedChunks.isNotEmpty()) { "Missing Telegram chunk references for ${vaultFile.name}" }

        var doneBeforeChunk = 0L
        FileOutputStream(tempOut).use { fos ->
            for (chunk in sortedChunks) {
                updateItem(transferId) {
                    it.copy(
                        status = TransferStatus.RUNNING,
                        currentChunk = chunk.chunkIndex + 1,
                        totalChunks = sortedChunks.size
                    )
                }
                val encFile = telegramRepo.downloadDocumentForMessage(
                    chatId = vaultFile.telegramChatId,
                    messageId = chunk.messageId
                ) { dlBytes, totalEnc ->
                    val ratio = if (totalEnc <= 0L) 0.0 else (dlBytes.toDouble() / totalEnc.toDouble()).coerceIn(0.0, 1.0)
                    val est = doneBeforeChunk + (chunk.plainSizeBytes * ratio).toLong()
                    updateItem(transferId) {
                        it.copy(processedBytes = est.coerceAtMost(vaultFile.sizeBytes))
                    }
                }
                val aad = "${vaultFile.id}:${chunk.chunkIndex}".toByteArray(Charsets.UTF_8)
                val decryptKey = session.resolveFileKey(vaultFile.encryptionKeyId)
                VaultCrypto.decryptFileToStream(
                    key = decryptKey,
                    encryptedFile = encFile,
                    outputStream = fos,
                    aad = aad
                )
                doneBeforeChunk += chunk.plainSizeBytes
            }
        }

        if (destFile.exists()) destFile.delete()
        if (!tempOut.renameTo(destFile)) {
            tempOut.copyTo(destFile, overwrite = true)
            tempOut.delete()
        }

        updateItem(transferId) {
            it.copy(
                status = TransferStatus.COMPLETED,
                processedBytes = vaultFile.sizeBytes
            )
        }
        return destFile
    }

    private fun queryUriMeta(uri: Uri): Triple<String, Long, String> {
        var name = "backup_${System.currentTimeMillis()}"
        var size = 0L
        val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
            if (c.moveToFirst()) {
                if (nameIdx >= 0) name = c.getString(nameIdx) ?: name
                if (sizeIdx >= 0 && !c.isNull(sizeIdx)) size = c.getLong(sizeIdx)
            }
        }
        return Triple(name, size, mime)
    }

    private fun updateItem(id: String, transform: (TransferItem) -> TransferItem) {
        _transfers.update { list ->
            val next = list.map { if (it.id == id) transform(it) else it }
            TransferNotificationHelper.updateFromTransfers(context, next)
            next
        }
    }

    fun close() {
        scope.cancel()
        activeJobs.clear()
        TransferNotificationHelper.clear(context)
    }

    companion object {
        private const val MAX_CONCURRENT_TRANSFERS = 2
        const val CHUNK_SIZE_BYTES = 32L * 1024L * 1024L // 32 MB encrypted chunks
    }
}
