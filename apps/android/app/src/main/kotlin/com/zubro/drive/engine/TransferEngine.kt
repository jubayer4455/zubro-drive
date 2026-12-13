package com.zubro.drive.engine

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.zubro.drive.data.db.LockedDepositRecord
import com.zubro.drive.data.db.TelegramChunkRef
import com.zubro.drive.data.db.TransferDirection
import com.zubro.drive.data.db.TransferItem
import com.zubro.drive.data.db.TransferStatus
import com.zubro.drive.data.db.VaultDatabase
import com.zubro.drive.data.db.VaultFile
import com.zubro.drive.data.db.VaultFolder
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
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

@Serializable
data class SealedDepositMetadata(
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val sourceBucket: String
)

/**
 * FloodWait-safe, persistent SQLite-backed, chunk-resumable AES-256-GCM upload & download engine.
 *
 * Upgrades included:
 * - Persists transfer state & completed chunk pointers to SQLite so interrupted large uploads resume at the exact chunk.
 * - Keeps transfers alive in the background via TransferForegroundService.
 * - Extracts local OCR/document text on upload for instant encrypted search.
 * - Supports Keep-Offline encrypted `.zdv` chunk pinning in `offline_vault/` & unsealing locked-state deposits.
 */
class TransferEngine(
    private val context: Context,
    private val session: ActiveVaultSession,
    private val db: VaultDatabase,
    private val telegramRepo: TelegramVaultRepository,
    private val onUploadCommitted: (suspend () -> Unit)? = null
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val concurrencySemaphore = Semaphore(MAX_CONCURRENT_TRANSFERS)
    private val json = Json { ignoreUnknownKeys = true }

    private val _transfers = MutableStateFlow<List<TransferItem>>(loadInitialPersistedTransfers())
    val transfers: StateFlow<List<TransferItem>> = _transfers.asStateFlow()

    private val activeJobs = ConcurrentHashMap<String, Job>()

    init {
        TransferForegroundService.currentTransfersProvider = { _transfers.value }
        TransferForegroundService.pauseAllHandler = { pauseAllActive() }
        scope.launch {
            processPendingLockedDeposits()
        }
    }

    private fun loadInitialPersistedTransfers(): List<TransferItem> {
        return db.persistedTransfers.value.map { item ->
            if (item.status == TransferStatus.RUNNING ||
                item.status == TransferStatus.ENCRYPTING ||
                item.status == TransferStatus.QUEUED ||
                item.status == TransferStatus.FLOOD_WAIT
            ) {
                item.copy(
                    status = TransferStatus.PAUSED,
                    speedBytesPerSec = 0L,
                    errorMessage = if (item.completedChunks.isNotEmpty()) {
                        "Paused at chunk ${item.completedChunks.size}/${item.totalChunks} — tap Resume"
                    } else {
                        "Paused on app restart — tap Resume"
                    }
                ).also { db.upsertTransferRecord(it) }
            } else {
                item
            }
        }
    }

    fun activeUploadUrisAndHashes(): Pair<Set<String>, Set<String>> {
        val uris = HashSet<String>()
        val hashes = HashSet<String>()
        _transfers.value.forEach { item ->
            if (item.direction == TransferDirection.UPLOAD && (
                    item.status == TransferStatus.QUEUED ||
                        item.status == TransferStatus.ENCRYPTING ||
                        item.status == TransferStatus.RUNNING ||
                        item.status == TransferStatus.FLOOD_WAIT ||
                        item.status == TransferStatus.PAUSED
                    )
            ) {
                item.localUriString?.takeIf { it.isNotBlank() }?.let { uris += it }
                item.sha256Hint.takeIf { it.isNotBlank() }?.let { hashes += it }
            }
        }
        return uris to hashes
    }

    fun enqueueUpload(
        uri: Uri,
        targetFolderId: String?,
        sourceBucket: String? = null,
        precomputedSha256: String? = null
    ): String {
        val uriString = uri.toString()
        val alreadyQueued = _transfers.value.firstOrNull { item ->
            item.direction == TransferDirection.UPLOAD &&
                item.localUriString == uriString &&
                item.status in setOf(
                    TransferStatus.QUEUED,
                    TransferStatus.ENCRYPTING,
                    TransferStatus.RUNNING,
                    TransferStatus.FLOOD_WAIT,
                    TransferStatus.PAUSED
                )
        }
        if (alreadyQueued != null) {
            return alreadyQueued.id
        }

        val (displayName, sizeBytes, mimeType) = queryUriMeta(uri)
        val id = UUID.randomUUID().toString()
        val stableFileId = UUID.randomUUID().toString()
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
            fileId = stableFileId,
            localUriString = uriString,
            sha256Hint = precomputedSha256 ?: "",
            sourceBucket = sourceBucket,
            targetChatId = session.profile.vaultChatId
        )
        _transfers.update { listOf(item) + it }
        db.upsertTransferRecord(item)
        TransferNotificationHelper.updateFromTransfers(context, _transfers.value)
        launchUploadJob(id)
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
        db.upsertTransferRecord(item)
        TransferNotificationHelper.updateFromTransfers(context, _transfers.value)
        launchDownloadJob(id, vaultFile, onReady, onError)
        return id
    }

    suspend fun pinOfflineEncryptedChunks(vaultFile: VaultFile) {
        val sorted = vaultFile.chunks.sortedBy { it.chunkIndex }
        require(sorted.isNotEmpty()) { "File has no Telegram chunks" }
        for (chunk in sorted) {
            val dest = session.offlineCacheFileFor(vaultFile.id, chunk.chunkIndex)
            if (dest.exists() && dest.length() == chunk.encryptedSizeBytes) continue
            val downloaded = telegramRepo.downloadDocumentForMessage(
                chatId = vaultFile.telegramChatId,
                messageId = chunk.messageId
            ) { _, _ -> }
            downloaded.copyTo(dest, overwrite = true)
        }
        db.upsertFile(vaultFile.copy(keepOffline = true, updatedAtMs = System.currentTimeMillis()))
    }

    fun unpinOfflineChunks(vaultFile: VaultFile) {
        session.clearOfflineFile(vaultFile.id)
        db.upsertFile(vaultFile.copy(keepOffline = false, updatedAtMs = System.currentTimeMillis()))
    }

    fun getExistingDecryptedFile(vaultFile: VaultFile): File? {
        val safeName = vaultFile.name.replace(Regex("[^a-zA-Z0-9._ -]"), "_")
        val target = File(session.secureTmpDir, "${vaultFile.id}_$safeName")
        return if (target.exists() && target.length() == vaultFile.sizeBytes) target else null
    }

    fun pauseTransfer(id: String) {
        activeJobs.remove(id)?.cancel()
        updateItem(id) { it.copy(status = TransferStatus.PAUSED, speedBytesPerSec = 0L, errorMessage = null) }
    }

    fun pauseAllActive() {
        val activeIds = activeJobs.keys.toList()
        activeIds.forEach { pauseTransfer(it) }
    }

    fun cancelTransfer(id: String) {
        activeJobs.remove(id)?.cancel()
        updateItem(id) { it.copy(status = TransferStatus.CANCELLED, speedBytesPerSec = 0L) }
    }

    fun resumeOrRetry(id: String) {
        val item = _transfers.value.firstOrNull { it.id == id } ?: return
        when (item.direction) {
            TransferDirection.UPLOAD -> {
                if (item.localUriString == null) return
                updateItem(id) { it.copy(status = TransferStatus.QUEUED, errorMessage = null) }
                launchUploadJob(id)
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
        db.clearCompletedTransferRecords()
    }

    suspend fun processPendingLockedDeposits(): Int {
        val chatId = session.profile.vaultChatId
        if (chatId == 0L || session.depositPrivateKeyB64.isBlank()) return 0
        val staged = LockedDepositManager.listPendingDeposits(session.vaultRootDir)
        if (staged.isEmpty()) return 0

        val autoRoot = db.folders.value.firstOrNull { !it.isTrashed && it.parentId == null && it.name == "Auto-Backup" }
            ?: VaultFolder(id = UUID.randomUUID().toString(), parentId = null, name = "Auto-Backup").also {
                db.upsertFolder(it)
            }

        var synced = 0
        for (record in staged) {
            if (db.findActiveBySha256(record.sha256) != null) {
                LockedDepositManager.removeDeposit(session.vaultRootDir, record)
                continue
            }

            val meta = runCatching {
                val rawMeta = VaultCrypto.unsealWithDepositPrivateKey(
                    privateKeyPkcs8B64 = session.depositPrivateKeyB64,
                    sealedBytes = VaultCrypto.androidBase64Decode(record.sealedMetaB64),
                    aad = "ZUBRO_DEPOSIT_META:${record.depositId}".toByteArray(Charsets.UTF_8)
                )
                json.decodeFromString<SealedDepositMetadata>(rawMeta.toString(Charsets.UTF_8))
            }.getOrNull() ?: continue

            val subFolder = db.folders.value.firstOrNull {
                !it.isTrashed && it.parentId == autoRoot.id && it.name == meta.sourceBucket
            } ?: VaultFolder(
                id = UUID.randomUUID().toString(),
                parentId = autoRoot.id,
                name = meta.sourceBucket
            ).also { db.upsertFolder(it) }

            val transferId = UUID.randomUUID().toString()
            val item = TransferItem(
                id = transferId,
                direction = TransferDirection.UPLOAD,
                fileName = meta.fileName,
                mimeType = meta.mimeType,
                totalBytes = meta.sizeBytes,
                totalChunks = record.chunkFiles.size.coerceAtLeast(1),
                status = TransferStatus.RUNNING,
                targetFolderId = subFolder.id,
                fileId = record.depositId,
                sourceBucket = meta.sourceBucket,
                targetChatId = chatId
            )
            _transfers.update { listOf(item) + it }
            db.upsertTransferRecord(item)

            runCatching {
                val uploadedRefs = mutableListOf<TelegramChunkRef>()
                var doneBefore = 0L
                val depositDir = File(session.vaultRootDir, "sealed_deposits")
                record.chunkFiles.forEachIndexed { idx, fileName ->
                    val chunkFile = File(depositDir, fileName)
                    val plainLen = record.chunkPlainSizes.getOrElse(idx) { 0L }
                    val uploaded = uploadChunkWithFloodWait(
                        transferId = transferId,
                        chatId = chatId,
                        encFile = chunkFile,
                        caption = "ZUBRODRIVE_CHUNK · ${record.depositId} · #$idx",
                        baseOffset = doneBefore,
                        plainChunkLen = plainLen,
                        totalFileBytes = meta.sizeBytes
                    )
                    uploadedRefs += TelegramChunkRef(
                        chunkIndex = idx,
                        messageId = uploaded.messageId,
                        remoteFileId = uploaded.remoteFileId,
                        plainSizeBytes = plainLen,
                        encryptedSizeBytes = chunkFile.length()
                    )
                    doneBefore += plainLen
                }

                val vf = VaultFile(
                    id = record.depositId,
                    folderId = subFolder.id,
                    name = meta.fileName,
                    mimeType = meta.mimeType,
                    sizeBytes = meta.sizeBytes,
                    sha256 = record.sha256,
                    isEncrypted = true,
                    chunkSizeBytes = CHUNK_SIZE_BYTES,
                    telegramChatId = chatId,
                    chunks = uploadedRefs,
                    sourceBucket = meta.sourceBucket,
                    sealedKeyEnvelopeB64 = record.sealedKeyB64
                )
                db.upsertFile(vf)
                LockedDepositManager.removeDeposit(session.vaultRootDir, record)
                updateItem(transferId) {
                    it.copy(
                        status = TransferStatus.COMPLETED,
                        processedBytes = meta.sizeBytes,
                        totalBytes = meta.sizeBytes,
                        completedChunks = uploadedRefs,
                        speedBytesPerSec = 0L
                    )
                }
                synced++
                onUploadCommitted?.invoke()
            }.onFailure { err ->
                updateItem(transferId) {
                    it.copy(status = TransferStatus.FAILED, speedBytesPerSec = 0L, errorMessage = err.message)
                }
            }
        }
        return synced
    }

    private fun launchUploadJob(transferId: String) {
        val job = scope.launch {
            try {
                concurrencySemaphore.withPermit {
                    performUpload(transferId)
                }
            } catch (_: CancellationException) {
                // Paused or cancelled cleanly
            } catch (e: Exception) {
                updateItem(transferId) {
                    it.copy(status = TransferStatus.FAILED, speedBytesPerSec = 0L, errorMessage = e.message ?: "Upload failed")
                }
            } finally {
                activeJobs.remove(transferId)
            }
        }
        activeJobs[transferId] = job
    }

    private suspend fun performUpload(transferId: String) {
        val snapshot = _transfers.value.firstOrNull { it.id == transferId } ?: return
        val uriStr = snapshot.localUriString ?: throw IllegalStateException("Missing source file URI")
        val uri = Uri.parse(uriStr)
        val chatId = if (snapshot.targetChatId != 0L) snapshot.targetChatId else session.profile.vaultChatId
        require(chatId != 0L) { "Connect Telegram & select a Vault channel first" }

        val (fileName, reportedSize, mimeType) = queryUriMeta(uri)
        updateItem(transferId) { it.copy(status = TransferStatus.ENCRYPTING) }

        val sha256: String
        val effectiveSize: Long
        if (snapshot.sha256Hint.isNotBlank() && snapshot.totalBytes > 0L) {
            sha256 = snapshot.sha256Hint
            effectiveSize = snapshot.totalBytes
        } else {
            val (h, actualSize) = context.contentResolver.openInputStream(uri)?.use { stream ->
                VaultCrypto.sha256Hex(stream)
            } ?: throw IllegalStateException("Cannot read selected file")
            sha256 = h
            effectiveSize = if (actualSize > 0L) actualSize else reportedSize
            updateItem(transferId) { it.copy(sha256Hint = sha256, totalBytes = effectiveSize) }
        }

        // Strict deduplication: never back up a file twice once its SHA-256 exists in this vault.
        if (snapshot.completedChunks.isEmpty()) {
            val existing = db.findActiveBySha256(sha256)
            if (existing != null) {
                updateItem(transferId) {
                    it.copy(
                        status = TransferStatus.COMPLETED,
                        processedBytes = effectiveSize,
                        totalBytes = effectiveSize,
                        fileId = existing.id,
                        speedBytesPerSec = 0L,
                        errorMessage = "Already backed up (SHA-256 matched — skipped 2nd upload)"
                    )
                }
                return
            }
        }

        val fileId = snapshot.fileId ?: UUID.randomUUID().toString()
        val mediaInfo = ThumbnailCryptoHelper.extractAndSaveEncryptedThumb(
            context = context,
            uri = uri,
            mimeType = mimeType,
            fileId = fileId,
            thumbsDir = session.thumbsDir,
            fileKey = session.fileKey
        )
        val extractedText = OcrTextIndexer.extractSearchableText(
            context = context,
            uri = uri,
            mimeType = mimeType,
            displayName = fileName
        )

        val totalChunks = if (effectiveSize <= 0L) 1
        else ((effectiveSize + CHUNK_SIZE_BYTES - 1) / CHUNK_SIZE_BYTES).toInt()

        val completedMap = snapshot.completedChunks.associateBy { it.chunkIndex }.toMutableMap()
        var bytesCompletedBeforeChunk = 0L

        context.contentResolver.openInputStream(uri)?.use { input ->
            // Fast-forward input stream across chunks that already uploaded in an earlier run
            val alreadyDonePrefixBytes = completedMap.entries
                .sortedBy { it.key }
                .takeWhile { it.key == 0 || completedMap.containsKey(it.key - 1) }
                .sumOf { it.value.plainSizeBytes }

            if (alreadyDonePrefixBytes > 0L) {
                skipExactly(input, alreadyDonePrefixBytes)
            }

            for (chunkIndex in 0 until totalChunks) {
                val existingRef = completedMap[chunkIndex]
                if (existingRef != null) {
                    bytesCompletedBeforeChunk += existingRef.plainSizeBytes
                    continue
                }

                val encChunkFile = File(session.secureTmpDir, "${fileId}_part_$chunkIndex.zdv")
                try {
                    updateItem(transferId) {
                        it.copy(
                            status = TransferStatus.ENCRYPTING,
                            currentChunk = chunkIndex + 1,
                            totalChunks = totalChunks,
                            totalBytes = effectiveSize,
                            processedBytes = bytesCompletedBeforeChunk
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

                    val ref = TelegramChunkRef(
                        chunkIndex = chunkIndex,
                        messageId = uploaded.messageId,
                        remoteFileId = uploaded.remoteFileId,
                        plainSizeBytes = plainChunkLen,
                        encryptedSizeBytes = encChunkFile.length()
                    )
                    completedMap[chunkIndex] = ref
                    bytesCompletedBeforeChunk += plainChunkLen

                    val orderedCompleted = completedMap.values.sortedBy { it.chunkIndex }
                    updateItem(transferId) {
                        it.copy(
                            completedChunks = orderedCompleted,
                            processedBytes = bytesCompletedBeforeChunk
                        )
                    }
                } finally {
                    encChunkFile.delete()
                }
            }
        } ?: throw IllegalStateException("Unable to open input stream")

        val finalChunks = completedMap.values.sortedBy { it.chunkIndex }
        val vaultFile = VaultFile(
            id = fileId,
            folderId = snapshot.targetFolderId,
            name = fileName,
            mimeType = mimeType,
            sizeBytes = effectiveSize,
            sha256 = sha256,
            isEncrypted = true,
            chunkSizeBytes = CHUNK_SIZE_BYTES,
            telegramChatId = chatId,
            chunks = finalChunks,
            localThumbFile = mediaInfo.thumbFileName,
            mediaWidth = mediaInfo.width,
            mediaHeight = mediaInfo.height,
            durationMs = mediaInfo.durationMs,
            sourceBucket = snapshot.sourceBucket,
            encryptionKeyId = session.primaryFileKeyId,
            ocrText = extractedText
        )
        db.upsertFile(vaultFile)

        updateItem(transferId) {
            it.copy(
                status = TransferStatus.COMPLETED,
                processedBytes = effectiveSize,
                totalBytes = effectiveSize,
                fileId = fileId,
                completedChunks = finalChunks,
                speedBytesPerSec = 0L
            )
        }
        onUploadCommitted?.invoke()
    }

    private fun skipExactly(input: InputStream, bytesToSkip: Long) {
        var remaining = bytesToSkip
        val discard = ByteArray(64 * 1024)
        while (remaining > 0L) {
            val skipped = input.skip(remaining)
            if (skipped > 0L) {
                remaining -= skipped
            } else {
                val read = input.read(discard, 0, minOf(discard.size.toLong(), remaining).toInt())
                if (read <= 0) break
                remaining -= read
            }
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
        var lastSampleTime = System.currentTimeMillis()
        var lastSampleBytes = 0L
        var currentSpeed = 0L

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

                    val now = System.currentTimeMillis()
                    val dt = now - lastSampleTime
                    if (dt >= 750L) {
                        val deltaBytes = (uploadedEncBytes - lastSampleBytes).coerceAtLeast(0L)
                        currentSpeed = (deltaBytes * 1000L) / dt
                        lastSampleTime = now
                        lastSampleBytes = uploadedEncBytes
                    }

                    updateItem(transferId) {
                        it.copy(
                            status = TransferStatus.RUNNING,
                            processedBytes = estimatedPlainDone.coerceAtMost(totalFileBytes),
                            speedBytesPerSec = currentSpeed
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
                            speedBytesPerSec = 0L,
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
                updateItem(transferId) { it.copy(status = TransferStatus.FAILED, speedBytesPerSec = 0L, errorMessage = msg) }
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
        var lastSampleTime = System.currentTimeMillis()
        var lastSampleBytes = 0L
        var currentSpeed = 0L

        FileOutputStream(tempOut).use { fos ->
            for (chunk in sortedChunks) {
                updateItem(transferId) {
                    it.copy(
                        status = TransferStatus.RUNNING,
                        currentChunk = chunk.chunkIndex + 1,
                        totalChunks = sortedChunks.size
                    )
                }
                val offlineFile = session.offlineCacheFileFor(vaultFile.id, chunk.chunkIndex)
                val encFile = if (offlineFile.exists() && offlineFile.length() > 16L) {
                    offlineFile
                } else {
                    telegramRepo.downloadDocumentForMessage(
                        chatId = vaultFile.telegramChatId,
                        messageId = chunk.messageId
                    ) { dlBytes, totalEnc ->
                        val ratio = if (totalEnc <= 0L) 0.0 else (dlBytes.toDouble() / totalEnc.toDouble()).coerceIn(0.0, 1.0)
                        val est = doneBeforeChunk + (chunk.plainSizeBytes * ratio).toLong()
                        val now = System.currentTimeMillis()
                        val dt = now - lastSampleTime
                        if (dt >= 750L) {
                            val delta = (dlBytes - lastSampleBytes).coerceAtLeast(0L)
                            currentSpeed = (delta * 1000L) / dt
                            lastSampleTime = now
                            lastSampleBytes = dlBytes
                        }
                        updateItem(transferId) {
                            it.copy(
                                processedBytes = est.coerceAtMost(vaultFile.sizeBytes),
                                speedBytesPerSec = currentSpeed
                            )
                        }
                    }
                }
                val aad = "${vaultFile.id}:${chunk.chunkIndex}".toByteArray(Charsets.UTF_8)
                val decryptKey = session.resolveFileKey(vaultFile)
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
                processedBytes = vaultFile.sizeBytes,
                speedBytesPerSec = 0L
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
            val updated = next.firstOrNull { it.id == id }
            if (updated != null && (
                    updated.status == TransferStatus.QUEUED ||
                        updated.status == TransferStatus.PAUSED ||
                        updated.status == TransferStatus.COMPLETED ||
                        updated.status == TransferStatus.FAILED ||
                        updated.status == TransferStatus.CANCELLED ||
                        updated.status == TransferStatus.FLOOD_WAIT
                    )
            ) {
                db.upsertTransferRecord(updated)
            }
            TransferNotificationHelper.updateFromTransfers(context, next)
            next
        }
    }

    fun close() {
        TransferForegroundService.currentTransfersProvider = null
        TransferForegroundService.pauseAllHandler = null
        scope.cancel()
        activeJobs.clear()
        TransferNotificationHelper.clear(context)
    }

    companion object {
        private const val MAX_CONCURRENT_TRANSFERS = 2
        const val CHUNK_SIZE_BYTES = 32L * 1024L * 1024L // 32 MB encrypted chunks
    }
}
