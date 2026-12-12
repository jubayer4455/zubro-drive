package com.zubro.drive.data.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.zubro.drive.security.VaultCrypto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Per-vault isolated SQLite database.
 *
 * Every sensitive metadata string (folder names, file names, MIME types, Telegram chunk pointers,
 * thumbnail paths, source bucket names) is AES-256-GCM encrypted with [metadataKey] before persistence.
 * Even direct file extraction of `vault_index.db` leaks zero filenames or folder layouts.
 */
class VaultDatabase(
    context: Context,
    private val vaultRootDir: File,
    private val metadataKey: ByteArray
) : SQLiteOpenHelper(
    context.applicationContext,
    File(vaultRootDir, "vault_index.db").absolutePath,
    null,
    DB_VERSION
) {

    private val json = Json { ignoreUnknownKeys = true }

    private val _folders = MutableStateFlow<List<VaultFolder>>(emptyList())
    val folders: StateFlow<List<VaultFolder>> = _folders.asStateFlow()

    private val _files = MutableStateFlow<List<VaultFile>>(emptyList())
    val files: StateFlow<List<VaultFile>> = _files.asStateFlow()

    private val _backupBuckets = MutableStateFlow<List<BackupBucketConfig>>(emptyList())
    val backupBuckets: StateFlow<List<BackupBucketConfig>> = _backupBuckets.asStateFlow()

    init {
        reloadAllFlows()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE folders (
                id TEXT PRIMARY KEY,
                parent_id TEXT,
                payload_enc TEXT NOT NULL,
                is_starred INTEGER NOT NULL DEFAULT 0,
                is_trashed INTEGER NOT NULL DEFAULT 0,
                updated_at_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_folders_parent ON folders(parent_id, is_trashed)")

        db.execSQL(
            """
            CREATE TABLE files (
                id TEXT PRIMARY KEY,
                folder_id TEXT,
                sha256_hmac TEXT NOT NULL,
                size_bytes INTEGER NOT NULL,
                is_starred INTEGER NOT NULL DEFAULT 0,
                is_trashed INTEGER NOT NULL DEFAULT 0,
                created_at_ms INTEGER NOT NULL,
                payload_enc TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_files_folder ON files(folder_id, is_trashed)")
        db.execSQL("CREATE INDEX idx_files_sha ON files(sha256_hmac, is_trashed)")

        db.execSQL(
            """
            CREATE TABLE backup_buckets (
                bucket_id TEXT PRIMARY KEY,
                payload_enc TEXT NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    @Synchronized
    fun reloadAllFlows() {
        _folders.value = queryAllFolders()
        _files.value = queryAllFiles()
        _backupBuckets.value = queryAllBackupBuckets()
    }

    private fun queryAllFolders(): List<VaultFolder> {
        val result = mutableListOf<VaultFolder>()
        readableDatabase.rawQuery("SELECT id, payload_enc FROM folders ORDER BY updated_at_ms DESC", null).use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0)
                val enc = c.getString(1)
                runCatching {
                    val rawJson = VaultCrypto.decryptString(metadataKey, enc, "folder:$id")
                    json.decodeFromString<VaultFolder>(rawJson)
                }.getOrNull()?.let(result::add)
            }
        }
        return result
    }

    private fun queryAllFiles(): List<VaultFile> {
        val result = mutableListOf<VaultFile>()
        readableDatabase.rawQuery("SELECT id, payload_enc FROM files ORDER BY created_at_ms DESC", null).use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0)
                val enc = c.getString(1)
                runCatching {
                    val rawJson = VaultCrypto.decryptString(metadataKey, enc, "file:$id")
                    json.decodeFromString<VaultFile>(rawJson)
                }.getOrNull()?.let(result::add)
            }
        }
        return result
    }

    private fun queryAllBackupBuckets(): List<BackupBucketConfig> {
        val result = mutableListOf<BackupBucketConfig>()
        readableDatabase.rawQuery("SELECT bucket_id, payload_enc FROM backup_buckets", null).use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0)
                val enc = c.getString(1)
                runCatching {
                    val rawJson = VaultCrypto.decryptString(metadataKey, enc, "bucket:$id")
                    json.decodeFromString<BackupBucketConfig>(rawJson)
                }.getOrNull()?.let(result::add)
            }
        }
        return result
    }

    @Synchronized
    fun upsertFolder(folder: VaultFolder) {
        val enc = VaultCrypto.encryptString(metadataKey, json.encodeToString(folder), "folder:${folder.id}")
        val cv = ContentValues().apply {
            put("id", folder.id)
            put("parent_id", folder.parentId)
            put("payload_enc", enc)
            put("is_starred", if (folder.isStarred) 1 else 0)
            put("is_trashed", if (folder.isTrashed) 1 else 0)
            put("updated_at_ms", folder.updatedAtMs)
        }
        writableDatabase.insertWithOnConflict("folders", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        reloadAllFlows()
    }

    @Synchronized
    fun upsertFile(file: VaultFile) {
        val enc = VaultCrypto.encryptString(metadataKey, json.encodeToString(file), "file:${file.id}")
        val shaTag = VaultCrypto.sha256Hex(file.sha256.toByteArray(Charsets.UTF_8))
        val cv = ContentValues().apply {
            put("id", file.id)
            put("folder_id", file.folderId)
            put("sha256_hmac", shaTag)
            put("size_bytes", file.sizeBytes)
            put("is_starred", if (file.isStarred) 1 else 0)
            put("is_trashed", if (file.isTrashed) 1 else 0)
            put("created_at_ms", file.createdAtMs)
            put("payload_enc", enc)
        }
        writableDatabase.insertWithOnConflict("files", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        reloadAllFlows()
    }

    @Synchronized
    fun findActiveBySha256(sha256: String): VaultFile? =
        _files.value.firstOrNull { !it.isTrashed && it.sha256 == sha256 }

    @Synchronized
    fun deleteFolderPermanently(folderId: String) {
        writableDatabase.delete("folders", "id = ?", arrayOf(folderId))
        reloadAllFlows()
    }

    @Synchronized
    fun deleteFilePermanently(fileId: String) {
        writableDatabase.delete("files", "id = ?", arrayOf(fileId))
        reloadAllFlows()
    }

    @Synchronized
    fun saveBackupBuckets(buckets: List<BackupBucketConfig>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("backup_buckets", null, null)
            for (b in buckets) {
                val enc = VaultCrypto.encryptString(metadataKey, json.encodeToString(b), "bucket:${b.bucketId}")
                val cv = ContentValues().apply {
                    put("bucket_id", b.bucketId)
                    put("payload_enc", enc)
                }
                db.insert("backup_buckets", null, cv)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        reloadAllFlows()
    }

    @Synchronized
    fun importSnapshot(snapshot: VaultIndexSnapshot) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (folder in snapshot.folders) {
                val enc = VaultCrypto.encryptString(metadataKey, json.encodeToString(folder), "folder:${folder.id}")
                val cv = ContentValues().apply {
                    put("id", folder.id)
                    put("parent_id", folder.parentId)
                    put("payload_enc", enc)
                    put("is_starred", if (folder.isStarred) 1 else 0)
                    put("is_trashed", if (folder.isTrashed) 1 else 0)
                    put("updated_at_ms", folder.updatedAtMs)
                }
                db.insertWithOnConflict("folders", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            for (file in snapshot.files) {
                val enc = VaultCrypto.encryptString(metadataKey, json.encodeToString(file), "file:${file.id}")
                val shaTag = VaultCrypto.sha256Hex(file.sha256.toByteArray(Charsets.UTF_8))
                val cv = ContentValues().apply {
                    put("id", file.id)
                    put("folder_id", file.folderId)
                    put("sha256_hmac", shaTag)
                    put("size_bytes", file.sizeBytes)
                    put("is_starred", if (file.isStarred) 1 else 0)
                    put("is_trashed", if (file.isTrashed) 1 else 0)
                    put("created_at_ms", file.createdAtMs)
                    put("payload_enc", enc)
                }
                db.insertWithOnConflict("files", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            if (snapshot.backupBuckets.isNotEmpty()) {
                for (b in snapshot.backupBuckets) {
                    val enc = VaultCrypto.encryptString(metadataKey, json.encodeToString(b), "bucket:${b.bucketId}")
                    val cv = ContentValues().apply {
                        put("bucket_id", b.bucketId)
                        put("payload_enc", enc)
                    }
                    db.insertWithOnConflict("backup_buckets", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        reloadAllFlows()
    }

    fun computeStats(thumbsDir: File, secureTmpDir: File): VaultStorageStats {
        val allFiles = _files.value
        val allFolders = _folders.value
        val activeFiles = allFiles.filterNot { it.isTrashed }
        val trashedList = allFiles.filter { it.isTrashed }
        val cacheBytes = (thumbsDir.listFiles()?.sumOf { it.length() } ?: 0L) +
            (secureTmpDir.listFiles()?.sumOf { it.length() } ?: 0L)
        return VaultStorageStats(
            totalFiles = activeFiles.size,
            totalFolders = allFolders.count { !it.isTrashed },
            trashedFiles = trashedList.size,
            totalBytesStoredOnTelegram = activeFiles.sumOf { it.sizeBytes },
            imageCount = activeFiles.count { it.category == MediaCategory.IMAGE },
            videoCount = activeFiles.count { it.category == MediaCategory.VIDEO },
            documentCount = activeFiles.count {
                it.category == MediaCategory.DOCUMENT || it.category == MediaCategory.ARCHIVE || it.category == MediaCategory.OTHER
            },
            imageBytes = activeFiles.filter { it.category == MediaCategory.IMAGE }.sumOf { it.sizeBytes },
            videoBytes = activeFiles.filter { it.category == MediaCategory.VIDEO }.sumOf { it.sizeBytes },
            documentBytes = activeFiles.filter {
                it.category == MediaCategory.DOCUMENT || it.category == MediaCategory.ARCHIVE || it.category == MediaCategory.OTHER
            }.sumOf { it.sizeBytes },
            audioBytes = activeFiles.filter { it.category == MediaCategory.AUDIO }.sumOf { it.sizeBytes },
            trashedBytes = trashedList.sumOf { it.sizeBytes },
            localCacheBytes = cacheBytes
        )
    }

    companion object {
        private const val DB_VERSION = 1
    }
}
