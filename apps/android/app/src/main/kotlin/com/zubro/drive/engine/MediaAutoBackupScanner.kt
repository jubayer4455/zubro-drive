package com.zubro.drive.engine

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.zubro.drive.data.db.BackupBucketConfig
import com.zubro.drive.data.db.VaultDatabase
import com.zubro.drive.data.db.VaultFolder
import com.zubro.drive.security.ActiveVaultSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

data class DeviceMediaBucket(
    val bucketId: String,
    val bucketName: String,
    val itemCount: Int
)

/**
 * Scans device MediaStore buckets (Camera, Screenshots, WhatsApp Images, etc.) and queues
 * unbacked-up photos/videos into the active vault's [TransferEngine].
 */
object MediaAutoBackupScanner {

    fun listMediaBuckets(context: Context): List<DeviceMediaBucket> {
        val counts = linkedMapOf<String, Pair<String, Int>>()
        val uri = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(
            MediaStore.Files.FileColumns.BUCKET_ID,
            MediaStore.Files.FileColumns.BUCKET_DISPLAY_NAME,
            MediaStore.Files.FileColumns.MEDIA_TYPE
        )
        val selection = "${MediaStore.Files.FileColumns.MEDIA_TYPE}=? OR ${MediaStore.Files.FileColumns.MEDIA_TYPE}=?"
        val args = arrayOf(
            MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
            MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString()
        )
        runCatching {
            context.contentResolver.query(uri, projection, selection, args, null)?.use { c ->
                val idCol = c.getColumnIndex(MediaStore.Files.FileColumns.BUCKET_ID)
                val nameCol = c.getColumnIndex(MediaStore.Files.FileColumns.BUCKET_DISPLAY_NAME)
                while (c.moveToNext()) {
                    val bId = if (idCol >= 0) c.getString(idCol) ?: continue else continue
                    val bName = if (nameCol >= 0) c.getString(nameCol) ?: "Folder" else "Folder"
                    val prev = counts[bId]
                    counts[bId] = bName to ((prev?.second ?: 0) + 1)
                }
            }
        }
        return counts.map { (id, pair) ->
            DeviceMediaBucket(bucketId = id, bucketName = pair.first, itemCount = pair.second)
        }.sortedByDescending { it.itemCount }
    }

    suspend fun runBackupPass(
        context: Context,
        session: ActiveVaultSession,
        db: VaultDatabase,
        engine: TransferEngine,
        enabledBuckets: List<BackupBucketConfig>,
        includeVideos: Boolean
    ): Int = withContext(Dispatchers.IO) {
        val bucketIds = enabledBuckets.filter { it.enabled }.map { it.bucketId }.toSet()
        if (bucketIds.isEmpty() || session.profile.vaultChatId == 0L) return@withContext 0

        // Ensure a "Device Auto-Backup" root folder exists cleanly
        val autoRoot = db.folders.value.firstOrNull { !it.isTrashed && it.parentId == null && it.name == "Auto-Backup" }
            ?: VaultFolder(id = UUID.randomUUID().toString(), parentId = null, name = "Auto-Backup").also {
                db.upsertFolder(it)
            }

        val existingHashes = db.files.value.filterNot { it.isTrashed }.map { it.sha256 }.toHashSet()
        val itemsToUpload = mutableListOf<Triple<Uri, String, String>>()

        val mediaUri = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.BUCKET_ID,
            MediaStore.Files.FileColumns.BUCKET_DISPLAY_NAME,
            MediaStore.Files.FileColumns.MEDIA_TYPE
        )
        val selection = if (includeVideos) {
            "${MediaStore.Files.FileColumns.MEDIA_TYPE}=? OR ${MediaStore.Files.FileColumns.MEDIA_TYPE}=?"
        } else {
            "${MediaStore.Files.FileColumns.MEDIA_TYPE}=?"
        }
        val args = if (includeVideos) {
            arrayOf(
                MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
                MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString()
            )
        } else {
            arrayOf(MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString())
        }

        runCatching {
            context.contentResolver.query(
                mediaUri,
                projection,
                selection,
                args,
                "${MediaStore.Files.FileColumns.DATE_ADDED} DESC"
            )?.use { c ->
                val idCol = c.getColumnIndex(MediaStore.Files.FileColumns._ID)
                val bIdCol = c.getColumnIndex(MediaStore.Files.FileColumns.BUCKET_ID)
                val bNameCol = c.getColumnIndex(MediaStore.Files.FileColumns.BUCKET_DISPLAY_NAME)
                val typeCol = c.getColumnIndex(MediaStore.Files.FileColumns.MEDIA_TYPE)
                while (c.moveToNext()) {
                    val rowId = c.getLong(idCol)
                    val bId = c.getString(bIdCol) ?: continue
                    if (bId !in bucketIds) continue
                    val bName = c.getString(bNameCol) ?: "Media"
                    val mType = c.getInt(typeCol)
                    val itemUri = if (mType == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO) {
                        ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, rowId)
                    } else {
                        ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, rowId)
                    }
                    itemsToUpload += Triple(itemUri, bId, bName)
                }
            }
        }

        var queued = 0
        val bucketFolders = mutableMapOf<String, VaultFolder>()
        for ((itemUri, _, bucketName) in itemsToUpload) {
            val hash = context.contentResolver.openInputStream(itemUri)?.use { stream ->
                com.zubro.drive.security.VaultCrypto.sha256Hex(stream).first
            } ?: continue
            if (hash in existingHashes) continue

            val subFolder = bucketFolders.getOrPut(bucketName) {
                db.folders.value.firstOrNull {
                    !it.isTrashed && it.parentId == autoRoot.id && it.name == bucketName
                } ?: VaultFolder(
                    id = UUID.randomUUID().toString(),
                    parentId = autoRoot.id,
                    name = bucketName
                ).also { db.upsertFolder(it) }
            }
            existingHashes += hash
            engine.enqueueUpload(itemUri, subFolder.id, sourceBucket = bucketName)
            queued++
        }
        return@withContext queued
    }
}
