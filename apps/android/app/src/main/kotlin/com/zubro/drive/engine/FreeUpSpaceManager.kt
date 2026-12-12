package com.zubro.drive.engine

import android.app.PendingIntent
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.zubro.drive.data.db.VaultDatabase
import com.zubro.drive.security.VaultCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ReclaimableLocalMedia(
    val uri: Uri,
    val displayName: String,
    val sizeBytes: Long,
    val bucketName: String,
    val matchedVaultFileId: String
)

data class SpaceCleanerSummary(
    val items: List<ReclaimableLocalMedia> = emptyList(),
    val totalReclaimableBytes: Long = 0L
)

/**
 * Safely finds local MediaStore images/videos whose SHA-256 matches an active, verified
 * Telegram backup in the user's vault, allowing one-tap space reclamation without data loss.
 */
object FreeUpSpaceManager {

    suspend fun scanReclaimableMedia(
        context: Context,
        db: VaultDatabase
    ): SpaceCleanerSummary = withContext(Dispatchers.IO) {
        val verifiedBySha = db.files.value
            .filter { !it.isTrashed && it.telegramChatId != 0L && it.chunks.isNotEmpty() && it.chunks.all { c -> c.messageId > 0L } }
            .associateBy { it.sha256 }

        if (verifiedBySha.isEmpty()) return@withContext SpaceCleanerSummary()

        val found = mutableListOf<ReclaimableLocalMedia>()
        val mediaUri = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.BUCKET_DISPLAY_NAME,
            MediaStore.Files.FileColumns.MEDIA_TYPE
        )
        val selection = "${MediaStore.Files.FileColumns.MEDIA_TYPE}=? OR ${MediaStore.Files.FileColumns.MEDIA_TYPE}=?"
        val args = arrayOf(
            MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
            MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString()
        )

        runCatching {
            context.contentResolver.query(
                mediaUri,
                projection,
                selection,
                args,
                "${MediaStore.Files.FileColumns.DATE_ADDED} DESC"
            )?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val nameCol = c.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val sizeCol = c.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
                val bucketCol = c.getColumnIndex(MediaStore.Files.FileColumns.BUCKET_DISPLAY_NAME)
                val typeCol = c.getColumnIndex(MediaStore.Files.FileColumns.MEDIA_TYPE)

                val verifiedSizes = verifiedBySha.values.map { it.sizeBytes }.toHashSet()
                while (c.moveToNext()) {
                    val size = if (sizeCol >= 0) c.getLong(sizeCol) else 0L
                    if (size <= 0L || size !in verifiedSizes) continue

                    val rowId = c.getLong(idCol)
                    val mType = if (typeCol >= 0) c.getInt(typeCol) else MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE
                    val itemUri = if (mType == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO) {
                        ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, rowId)
                    } else {
                        ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, rowId)
                    }

                    val sha = runCatching {
                        context.contentResolver.openInputStream(itemUri)?.use { s ->
                            VaultCrypto.sha256Hex(s).first
                        }
                    }.getOrNull() ?: continue

                    val match = verifiedBySha[sha] ?: continue
                    val name = if (nameCol >= 0) c.getString(nameCol) ?: match.name else match.name
                    val bucket = if (bucketCol >= 0) c.getString(bucketCol) ?: "Gallery" else "Gallery"
                    found += ReclaimableLocalMedia(
                        uri = itemUri,
                        displayName = name,
                        sizeBytes = size,
                        bucketName = bucket,
                        matchedVaultFileId = match.id
                    )
                }
            }
        }

        SpaceCleanerSummary(
            items = found,
            totalReclaimableBytes = found.sumOf { it.sizeBytes }
        )
    }

    fun buildPlatformDeletePendingIntent(context: Context, uris: List<Uri>): PendingIntent? {
        if (uris.isEmpty() || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return MediaStore.createDeleteRequest(context.contentResolver, uris)
    }

    suspend fun deleteLegacyDirect(context: Context, uris: List<Uri>): Int = withContext(Dispatchers.IO) {
        var removed = 0
        for (uri in uris) {
            runCatching {
                if (context.contentResolver.delete(uri, null, null) > 0) removed++
            }
        }
        removed
    }
}
