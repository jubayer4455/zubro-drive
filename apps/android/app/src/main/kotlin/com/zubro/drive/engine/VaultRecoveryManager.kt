package com.zubro.drive.engine

import com.zubro.drive.data.auth.VaultAccountRegistry
import com.zubro.drive.data.auth.VaultProfile
import com.zubro.drive.data.db.VaultDatabase
import com.zubro.drive.data.db.VaultIndexSnapshot
import com.zubro.drive.security.ActiveVaultSession
import com.zubro.drive.security.VaultCrypto
import com.zubro.drive.telegram.TelegramVaultRepository
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

@Serializable
data class EncryptedRecoveryEnvelope(
    val magic: String = "ZUBRODRIVE_RECOVERY_V1",
    val saltB64: String,
    val wrappedRootKeyB64: String,
    val encryptedSnapshotB64: String
)

/**
 * Backs up and restores the entire encrypted folder/file catalog + file decryption keyring
 * to/from a pinned document in Telegram or an offline .zdidx file.
 */
object VaultRecoveryManager {

    private val json = Json { ignoreUnknownKeys = true }

    fun createRecoveryEnvelopeBytes(
        session: ActiveVaultSession,
        db: VaultDatabase,
        masterPassword: CharArray
    ): ByteArray {
        val snapshot = VaultIndexSnapshot(
            vaultUsername = session.profile.username,
            vaultDisplayName = session.profile.displayName,
            vaultChatId = session.profile.vaultChatId,
            vaultChatTitle = session.profile.vaultChatTitle,
            folders = db.folders.value,
            files = db.files.value,
            backupBuckets = db.backupBuckets.value,
            sourceFileKeyFingerprint = session.primaryFileKeyId
        )

        val rawJsonBytes = json.encodeToString(snapshot).toByteArray(Charsets.UTF_8)
        val compressed = ByteArrayOutputStream().use { bos ->
            GZIPOutputStream(bos).use { gz -> gz.write(rawJsonBytes) }
            bos.toByteArray()
        }

        val salt = VaultCrypto.randomBytes(16)
        val wrappingKey = VaultCrypto.deriveMasterKey(masterPassword, salt)
        val rootKey = session.masterKeyCopy()

        return try {
            val wrappedRootKey = VaultCrypto.encryptBytes(
                key = wrappingKey,
                plaintext = rootKey,
                aad = "ZUBRO_RECOVERY_VRK".toByteArray(Charsets.UTF_8)
            )
            val encSnapshot = VaultCrypto.encryptBytes(
                key = rootKey,
                plaintext = compressed,
                aad = "ZUBRO_RECOVERY_SNAPSHOT".toByteArray(Charsets.UTF_8)
            )
            val envelope = EncryptedRecoveryEnvelope(
                saltB64 = VaultCrypto.androidBase64Encode(salt),
                wrappedRootKeyB64 = VaultCrypto.androidBase64Encode(wrappedRootKey),
                encryptedSnapshotB64 = VaultCrypto.androidBase64Encode(encSnapshot)
            )
            json.encodeToString(envelope).toByteArray(Charsets.UTF_8)
        } finally {
            wrappingKey.fill(0)
            rootKey.fill(0)
        }
    }

    fun decryptRecoveryEnvelopeBytes(
        envelopeBytes: ByteArray,
        masterPassword: CharArray
    ): Pair<VaultIndexSnapshot, ByteArray> {
        val envelope = json.decodeFromString<EncryptedRecoveryEnvelope>(
            envelopeBytes.toString(Charsets.UTF_8)
        )
        require(envelope.magic == "ZUBRODRIVE_RECOVERY_V1") { "Unsupported recovery envelope format" }

        val salt = VaultCrypto.androidBase64Decode(envelope.saltB64)
        val wrappingKey = VaultCrypto.deriveMasterKey(masterPassword, salt)
        val rootKey = try {
            VaultCrypto.decryptBytes(
                key = wrappingKey,
                ivAndCiphertext = VaultCrypto.androidBase64Decode(envelope.wrappedRootKeyB64),
                aad = "ZUBRO_RECOVERY_VRK".toByteArray(Charsets.UTF_8)
            )
        } catch (_: Exception) {
            throw SecurityException("Master password does not match this encrypted backup")
        } finally {
            wrappingKey.fill(0)
        }

        val compressed = VaultCrypto.decryptBytes(
            key = rootKey,
            ivAndCiphertext = VaultCrypto.androidBase64Decode(envelope.encryptedSnapshotB64),
            aad = "ZUBRO_RECOVERY_SNAPSHOT".toByteArray(Charsets.UTF_8)
        )
        val rawJson = GZIPInputStream(ByteArrayInputStream(compressed)).use {
            it.readBytes().toString(Charsets.UTF_8)
        }
        val snapshot = json.decodeFromString<VaultIndexSnapshot>(rawJson)
        return snapshot to rootKey
    }

    suspend fun backupVaultIndexToTelegram(
        session: ActiveVaultSession,
        db: VaultDatabase,
        repo: TelegramVaultRepository,
        masterPassword: CharArray
    ): Long {
        val chatId = session.profile.vaultChatId
        require(chatId != 0L) { "Connect a Telegram Vault channel first" }

        val payload = createRecoveryEnvelopeBytes(session, db, masterPassword)
        val outFile = File(session.secureTmpDir, "zubrodrive-index-${session.profile.username}.zdidx")
        outFile.writeBytes(payload)
        return try {
            repo.uploadAndPinVaultIndex(
                chatId = chatId,
                encryptedIndexFile = outFile,
                caption = "ZUBRODRIVE_INDEX · @${session.profile.username} · ${db.files.value.size} files"
            )
        } finally {
            outFile.delete()
        }
    }

    suspend fun restoreVaultIndexFromTelegram(
        repo: TelegramVaultRepository,
        chatId: Long,
        masterPassword: CharArray
    ): Pair<VaultIndexSnapshot, ByteArray> {
        val indexFile = repo.findLatestVaultIndexFile(chatId)
            ?: throw IllegalStateException("No ZubroDrive Vault Index backup found in this channel")
        return decryptRecoveryEnvelopeBytes(indexFile.readBytes(), masterPassword)
    }

    /**
     * Imports a recovered snapshot into the active vault without disturbing its TDLib DB encryption key.
     * Registers the recovered file subkey inside the vault's encrypted keyring and binds files to it.
     */
    fun applyRecoveredSnapshotWithKeyring(
        session: ActiveVaultSession,
        db: VaultDatabase,
        registry: VaultAccountRegistry,
        snapshot: VaultIndexSnapshot,
        recoveredRootKey: ByteArray
    ): VaultProfile {
        val recoveredFileKey = VaultCrypto.deriveSubKey(recoveredRootKey, "files_v1")
        val keyId = snapshot.sourceFileKeyFingerprint.ifBlank {
            VaultCrypto.sha256Hex(recoveredFileKey).take(16)
        }

        val taggedSnapshot = if (keyId == session.primaryFileKeyId) {
            snapshot
        } else {
            snapshot.copy(
                files = snapshot.files.map { f ->
                    if (f.encryptionKeyId.isBlank()) f.copy(encryptionKeyId = keyId) else f
                }
            )
        }

        db.importSnapshot(taggedSnapshot)

        val profileWithKey = if (keyId != session.primaryFileKeyId) {
            registry.addImportedFileKey(
                vaultId = session.profile.vaultId,
                metadataKey = session.metadataKey,
                keyId = keyId,
                importedFileKey = recoveredFileKey
            )
        } else {
            session.profile
        }
        recoveredFileKey.fill(0)

        val finalProfile = if (profileWithKey.vaultChatId == 0L && snapshot.vaultChatId != 0L) {
            profileWithKey.copy(
                vaultChatId = snapshot.vaultChatId,
                vaultChatTitle = snapshot.vaultChatTitle
            ).also { registry.updateAccount(it) }
        } else {
            profileWithKey
        }
        return finalProfile
    }
}
