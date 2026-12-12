package com.zubro.drive.engine

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.zubro.drive.data.auth.VaultProfile
import com.zubro.drive.data.db.BackupBucketConfig
import com.zubro.drive.data.db.LockedDepositRecord
import com.zubro.drive.data.db.VaultDatabase
import com.zubro.drive.data.db.VaultFolder
import com.zubro.drive.security.ActiveVaultSession
import com.zubro.drive.security.VaultCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

data class DeviceMediaBucket(
    val bucketId: String,
    val bucketName: String,
    val itemCount: Int
)

@Serializable
private data class LockedBucketConfig(
    val bucketIds: List<String> = emptyList(),
    val includeVideos: Boolean = true
)

@Serializable
private data class LockedDepositManifest(
    val records: List<LockedDepositRecord> = emptyList()
)

/**
 * Manages sealed background deposits using ONLY the vault's ECIES Public Key when the vault is locked.
 */
object LockedDepositManager {

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    fun saveLockedBucketConfig(
        vaultRootDir: File,
        enabledBuckets: List<BackupBucketConfig>,
        includeVideos: Boolean
    ) {
        val file = File(vaultRootDir, "locked_deposit_buckets.json")
        val ids = enabledBuckets.filter { it.enabled }.map { it.bucketId }
        if (ids.isEmpty()) {
            file.delete()
        } else {
            file.writeText(json.encodeToString(LockedBucketConfig(ids, includeVideos)))
        }
    }

    fun clearLockedBucketConfig(vaultRootDir: File) {
        File(vaultRootDir, "locked_deposit_buckets.json").delete()
    }

    fun listPendingDeposits(vaultRootDir: File): List<LockedDepositRecord> {
        val manifest = File(vaultRootDir, "sealed_deposits/manifest.json")
        if (!manifest.exists()) return emptyList()
        return runCatching {
            json.decodeFromString<LockedDepositManifest>(manifest.readText()).records
        }.getOrDefault(emptyList())
    }

    fun countPendingDeposits(vaultRootDir: File): Int = listPendingDeposits(vaultRootDir).size

    @Synchronized
    fun removeDeposit(vaultRootDir: File, record: LockedDepositRecord) {
        val depositDir = File(vaultRootDir, "sealed_deposits")
        record.chunkFiles.forEach { File(depositDir, it).delete() }
        val remaining = listPendingDeposits(vaultRootDir).filterNot { it.depositId == record.depositId }
        saveManifest(vaultRootDir, remaining)
    }

    @Synchronized
    fun appendDeposit(vaultRootDir: File, record: LockedDepositRecord) {
        val current = listPendingDeposits(vaultRootDir).toMutableList()
        current.add(record)
        saveManifest(vaultRootDir, current)
    }

    private fun saveManifest(vaultRootDir: File, records: List<LockedDepositRecord>) {
        val depositDir = File(vaultRootDir, "sealed_deposits").apply { mkdirs() }
        val manifest = File(depositDir, "manifest.json")
        if (records.isEmpty()) {
            manifest.delete()
        } else {
            manifest.writeText(json.encodeToString(LockedDepositManifest(records)))
        }
    }

    fun stageLockedDepositsForProfile(context: Context, profile: VaultProfile): Int {
        if (!profile.autoBackupWhileLockedEnabled || profile.depositPublicKeyB64.isBlank() || profile.vaultChatId == 0L) {
            return 0
        }
        val vaultRoot = File(context.filesDir, "vaults/${profile.vaultId}")
        val cfgFile = File(vaultRoot, "locked_deposit_buckets.json")
        if (!cfgFile.exists()) return 0
        val cfg = runCatching { json.decodeFromString<LockedBucketConfig>(cfgFile.readText()) }.getOrNull() ?: return 0
        if (cfg.bucketIds.isEmpty()) return 0

        val bucketSet = cfg.bucketIds.toSet()
        val seenHashesFile = File(vaultRoot, "seen_deposit_hashes.txt")
        val knownHashes = if (seenHashesFile.exists()) {
            seenHashesFile.readLines().map { it.trim() }.filter { it.isNotEmpty() }.toHashSet()
        } else {
            hashSetOf()
        }
        listPendingDeposits(vaultRoot).forEach { knownHashes += it.sha256 }

        val candidates = MediaAutoBackupScanner.queryMediaItemsForBuckets(
            context = context,
            bucketIds = bucketSet,
            includeVideos = cfg.includeVideos
        ).take(15) // bounded per locked pass to preserve battery

        var stagedCount = 0
        val depositDir = File(vaultRoot, "sealed_deposits").apply { mkdirs() }

        for ((itemUri, _, bucketName) in candidates) {
            val shaResult = runCatching {
                context.contentResolver.openInputStream(itemUri)?.use { s -> VaultCrypto.sha256Hex(s) }
            }.getOrNull() ?: continue
            val sha = shaResult.first
            val sizeBytes = shaResult.second
            if (sha in knownHashes || sizeBytes <= 0L) continue

            val (displayName, mimeType) = queryNameAndMime(context, itemUri)
            val depositId = UUID.randomUUID().toString()
            val contentKey = VaultCrypto.randomBytes(32)

            try {
                val sealedKeyBytes = VaultCrypto.sealForDepositPublicKey(
                    publicKeySpkiB64 = profile.depositPublicKeyB64,
                    plaintext = contentKey,
                    aad = "ZUBRO_DEPOSIT_KEY:$depositId".toByteArray(Charsets.UTF_8)
                )
                val metaJson = json.encodeToString(
                    SealedDepositMetadata(
                        fileName = displayName,
                        mimeType = mimeType,
                        sizeBytes = sizeBytes,
                        sourceBucket = bucketName
                    )
                ).toByteArray(Charsets.UTF_8)
                val sealedMetaBytes = VaultCrypto.sealForDepositPublicKey(
                    publicKeySpkiB64 = profile.depositPublicKeyB64,
                    plaintext = metaJson,
                    aad = "ZUBRO_DEPOSIT_META:$depositId".toByteArray(Charsets.UTF_8)
                )

                val chunkNames = mutableListOf<String>()
                val chunkSizes = mutableListOf<Long>()
                val totalChunks = ((sizeBytes + TransferEngine.CHUNK_SIZE_BYTES - 1) / TransferEngine.CHUNK_SIZE_BYTES).toInt().coerceAtLeast(1)

                context.contentResolver.openInputStream(itemUri)?.use { input ->
                    for (idx in 0 until totalChunks) {
                        val cName = "${depositId}_part_$idx.zdv"
                        val outFile = File(depositDir, cName)
                        val plainLen = VaultCrypto.encryptStreamRangeToFile(
                            key = contentKey,
                            inputStream = input,
                            maxBytes = TransferEngine.CHUNK_SIZE_BYTES,
                            outputFile = outFile,
                            aad = "$depositId:$idx".toByteArray(Charsets.UTF_8)
                        )
                        chunkNames += cName
                        chunkSizes += plainLen
                    }
                }

                appendDeposit(
                    vaultRoot,
                    LockedDepositRecord(
                        depositId = depositId,
                        sealedMetaB64 = VaultCrypto.androidBase64Encode(sealedMetaBytes),
                        sealedKeyB64 = VaultCrypto.androidBase64Encode(sealedKeyBytes),
                        sha256 = sha,
                        chunkFiles = chunkNames,
                        chunkPlainSizes = chunkSizes
                    )
                )
                knownHashes += sha
                seenHashesFile.appendText("$sha\n")
                stagedCount++
            } finally {
                contentKey.fill(0)
            }
        }
        return stagedCount
    }

    private fun queryNameAndMime(context: Context, uri: Uri): Pair<String, String> {
        var name = "media_${System.currentTimeMillis()}"
        val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (c.moveToFirst() && idx >= 0) {
                name = c.getString(idx) ?: name
            }
        }
        return name to mime
    }
}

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

    fun queryMediaItemsForBuckets(
        context: Context,
        bucketIds: Set<String>,
        includeVideos: Boolean
    ): List<Triple<Uri, String, String>> {
        val items = mutableListOf<Triple<Uri, String, String>>()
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
                    items += Triple(itemUri, bId, bName)
                }
            }
        }
        return items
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

        val autoRoot = db.folders.value.firstOrNull { !it.isTrashed && it.parentId == null && it.name == "Auto-Backup" }
            ?: VaultFolder(id = UUID.randomUUID().toString(), parentId = null, name = "Auto-Backup").also {
                db.upsertFolder(it)
            }

        val existingHashes = db.files.value.filterNot { it.isTrashed }.map { it.sha256 }.toHashSet()
        val itemsToUpload = queryMediaItemsForBuckets(context, bucketIds, includeVideos)

        var queued = 0
        val bucketFolders = mutableMapOf<String, VaultFolder>()
        val seenHashesFile = File(session.vaultRootDir, "seen_deposit_hashes.txt")

        for ((itemUri, _, bucketName) in itemsToUpload) {
            val hash = context.contentResolver.openInputStream(itemUri)?.use { stream ->
                VaultCrypto.sha256Hex(stream).first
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
            if (session.profile.autoBackupWhileLockedEnabled) {
                runCatching { seenHashesFile.appendText("$hash\n") }
            }
            engine.enqueueUpload(itemUri, subFolder.id, sourceBucket = bucketName)
            queued++
        }
        return@withContext queued
    }
}
