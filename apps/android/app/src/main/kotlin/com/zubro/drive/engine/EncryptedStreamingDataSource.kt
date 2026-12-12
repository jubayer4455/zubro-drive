package com.zubro.drive.engine

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import com.zubro.drive.data.db.TelegramChunkRef
import com.zubro.drive.data.db.VaultFile
import com.zubro.drive.security.ActiveVaultSession
import com.zubro.drive.security.VaultCrypto
import com.zubro.drive.telegram.TelegramVaultRepository
import kotlinx.coroutines.runBlocking
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import kotlin.math.min

data class ChunkOffsetSlice(
    val chunk: TelegramChunkRef,
    val startOffsetInFile: Long,
    val offsetInChunk: Long,
    val bytesAvailableInChunk: Long
)

object ChunkOffsetPlanner {
    fun locatePosition(sortedChunks: List<TelegramChunkRef>, position: Long): ChunkOffsetSlice? {
        if (sortedChunks.isEmpty() || position < 0L) return null
        var cursor = 0L
        for (chunk in sortedChunks) {
            val end = cursor + chunk.plainSizeBytes
            if (position < end) {
                val offsetInChunk = position - cursor
                val remainingInChunk = chunk.plainSizeBytes - offsetInChunk
                return ChunkOffsetSlice(
                    chunk = chunk,
                    startOffsetInFile = cursor,
                    offsetInChunk = offsetInChunk,
                    bytesAvailableInChunk = remainingInChunk
                )
            }
            cursor = end
        }
        return null
    }
}

/**
 * Media3 Seekable DataSource that streams & scrubs encrypted Telegram video/audio chunk-by-chunk
 * without waiting for the entire file download to finish first.
 */
@UnstableApi
class EncryptedVaultMediaDataSource(
    private val vaultFile: VaultFile,
    private val session: ActiveVaultSession,
    private val telegramRepo: TelegramVaultRepository?
) : BaseDataSource(true) {

    private val sortedChunks = vaultFile.chunks.sortedBy { it.chunkIndex }
    private var currentUri: Uri? = null
    private var currentPosition: Long = 0L
    private var bytesRemainingTotal: Long = 0L
    private var openedChunkIndex: Int = -1
    private var activeRaf: RandomAccessFile? = null

    class Factory(
        private val vaultFile: VaultFile,
        private val session: ActiveVaultSession,
        private val telegramRepo: TelegramVaultRepository?
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource =
            EncryptedVaultMediaDataSource(vaultFile, session, telegramRepo)
    }

    override fun open(dataSpec: DataSpec): Long {
        transferInitializing(dataSpec)
        currentUri = dataSpec.uri
        currentPosition = dataSpec.position
        val totalLen = vaultFile.sizeBytes
        if (currentPosition >= totalLen) {
            bytesRemainingTotal = 0L
            transferStarted(dataSpec)
            return 0L
        }
        bytesRemainingTotal = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
            min(dataSpec.length, totalLen - currentPosition)
        } else {
            totalLen - currentPosition
        }
        transferStarted(dataSpec)
        return bytesRemainingTotal
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (bytesRemainingTotal <= 0L) return C.RESULT_END_OF_INPUT

        val slice = ChunkOffsetPlanner.locatePosition(sortedChunks, currentPosition)
            ?: return C.RESULT_END_OF_INPUT

        ensureChunkReady(slice.chunk)
        val raf = activeRaf ?: return C.RESULT_END_OF_INPUT
        raf.seek(slice.offsetInChunk)

        val toRead = min(length.toLong(), min(slice.bytesAvailableInChunk, bytesRemainingTotal)).toInt()
        val read = raf.read(buffer, offset, toRead)
        if (read <= 0) return C.RESULT_END_OF_INPUT

        currentPosition += read
        bytesRemainingTotal -= read
        bytesTransferred(read)
        return read
    }

    private fun ensureChunkReady(chunk: TelegramChunkRef) {
        if (openedChunkIndex == chunk.chunkIndex && activeRaf != null) return
        activeRaf?.close()
        activeRaf = null
        openedChunkIndex = -1

        val plainChunkFile = File(session.secureTmpDir, "${vaultFile.id}_stream_part_${chunk.chunkIndex}.plain")
        if (!plainChunkFile.exists() || plainChunkFile.length() != chunk.plainSizeBytes) {
            val offlineEnc = session.offlineCacheFileFor(vaultFile.id, chunk.chunkIndex)
            val encFile = if (offlineEnc.exists() && offlineEnc.length() > 16L) {
                offlineEnc
            } else {
                val repo = telegramRepo
                    ?: throw java.io.IOException("Telegram offline & file chunk not pinned locally")
                runBlocking {
                    repo.downloadDocumentForMessage(
                        chatId = vaultFile.telegramChatId,
                        messageId = chunk.messageId
                    ) { _, _ -> }
                }
            }
            val tmpPlain = File(session.secureTmpDir, "${vaultFile.id}_stream_part_${chunk.chunkIndex}.tmp")
            val decryptKey = session.resolveFileKey(vaultFile)
            val aad = "${vaultFile.id}:${chunk.chunkIndex}".toByteArray(Charsets.UTF_8)
            FileOutputStream(tmpPlain).use { fos ->
                VaultCrypto.decryptFileToStream(
                    key = decryptKey,
                    encryptedFile = encFile,
                    outputStream = fos,
                    aad = aad
                )
            }
            if (plainChunkFile.exists()) plainChunkFile.delete()
            if (!tmpPlain.renameTo(plainChunkFile)) {
                tmpPlain.copyTo(plainChunkFile, overwrite = true)
                tmpPlain.delete()
            }
        }

        activeRaf = RandomAccessFile(plainChunkFile, "r")
        openedChunkIndex = chunk.chunkIndex
    }

    override fun getUri(): Uri? = currentUri

    override fun close() {
        runCatching { activeRaf?.close() }
        activeRaf = null
        openedChunkIndex = -1
        currentUri = null
        transferEnded()
    }
}
