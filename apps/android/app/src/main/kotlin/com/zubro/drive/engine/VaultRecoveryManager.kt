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
    val magic: String = "ZUBRODRIVE_RECOVERY_V2",
    val vaultId: String = "",
    val saltB64: String,
    val wrappedRootKeyB64: String,
    val encryptedSnapshotB64: String
)

/**
 * Backs up and restores the entire encrypted folder/file/note catalog + decryption keyring
 * to/from a pinned document in Telegram or an offline .zdidx file.
 *
 * Supports:
 * - Password-prompted V1/V2 envelopes
 * - Zero-prompt auto-pinned V2 envelopes reusing the profile's existing PBKDF2-wrapped VaultRootKey
 *   so background catalog pins work seamlessly while still requiring the Master Password on restore.
 */
object VaultRecoveryManager {

    private val json = Json { ignoreUnknownKeys = true }

    fun createRecoveryEnvelopeBytes(
        session: ActiveVaultSession,
        db: VaultDatabase,
        masterPassword: CharArray? = null
    ): ByteArray {
        val snapshot = VaultIndexSnapshot(
            schemaVersion = 2,
            vaultUsername = session.profile.username,
            vaultDisplayName = session.profile.displayName,
            vaultChatId = session.profile.vaultChatId,
            vaultChatTitle = session.profile.vaultChatTitle,
            folders = db.folders.value,
            files = db.files.value,
            notes = db.notes.value,
            backupBuckets = db.backupBuckets.value,
            sourceFileKeyFingerprint = session.primaryFileKeyId,
            depositPrivateKeyB64 = session.depositPrivateKeyB64
        )

        val rawJsonBytes = json.encodeToString(snapshot).toByteArray(Charsets.UTF_8)
        val compressed = ByteArrayOutputStream().use { bos ->
            GZIPOutputStream(bos).use { gz -> gz.write(rawJsonBytes) }
            bos.toByteArray()
        }

        val rootKey = session.masterKeyCopy()
        return try {
            val encSnapshot = VaultCrypto.encryptBytes(
                key = rootKey,
                plaintext = compressed,
                aad = "ZUBRO_RECOVERY_SNAPSHOT".toByteArray(Charsets.UTF_8)
            )

            val envelope = if (masterPassword != null && masterPassword.isNotEmpty()) {
                val salt = VaultCrypto.randomBytes(16)
                val wrappingKey = VaultCrypto.deriveMasterKey(masterPassword, salt)
                try {
                    val wrappedRootKey = VaultCrypto.encryptBytes(
                        key = wrappingKey,
                        plaintext = rootKey,
                        aad = "ZUBRO_RECOVERY_VRK".toByteArray(Charsets.UTF_8)
                    )
                    EncryptedRecoveryEnvelope(
                        magic = "ZUBRODRIVE_RECOVERY_V1",
                        saltB64 = VaultCrypto.androidBase64Encode(salt),
                        wrappedRootKeyB64 = VaultCrypto.androidBase64Encode(wrappedRootKey),
                        encryptedSnapshotB64 = VaultCrypto.androidBase64Encode(encSnapshot)
                    )
                } finally {
                    wrappingKey.fill(0)
                }
            } else {
                EncryptedRecoveryEnvelope(
                    magic = "ZUBRODRIVE_RECOVERY_V2",
                    vaultId = session.profile.vaultId,
                    saltB64 = session.profile.saltB64,
                    wrappedRootKeyB64 = session.profile.wrappedRootKeyByPasswordB64,
                    encryptedSnapshotB64 = VaultCrypto.androidBase64Encode(encSnapshot)
                )
            }
            json.encodeToString(envelope).toByteArray(Charsets.UTF_8)
        } finally {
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
        val aad = when (envelope.magic) {
            "ZUBRODRIVE_RECOVERY_V1" -> "ZUBRO_RECOVERY_VRK".toByteArray(Charsets.UTF_8)
            "ZUBRODRIVE_RECOVERY_V2" -> "ZUBRO_VRK:${envelope.vaultId}".toByteArray(Charsets.UTF_8)
            else -> throw IllegalArgumentException("Unsupported recovery envelope format")
        }

        val salt = VaultCrypto.androidBase64Decode(envelope.saltB64)
        val wrappingKey = VaultCrypto.deriveMasterKey(masterPassword, salt)
        val rootKey = try {
            VaultCrypto.decryptBytes(
                key = wrappingKey,
                ivAndCiphertext = VaultCrypto.androidBase64Decode(envelope.wrappedRootKeyB64),
                aad = aad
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
        masterPassword: CharArray? = null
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
                caption = "ZUBRODRIVE_INDEX · @${session.profile.username} · ${db.files.value.size} files · ${db.notes.value.size} notes"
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

    fun applyRecoveredSnapshotWithKeyring(
        session: ActiveVaultSession,
        db: VaultDatabase,
        registry: VaultAccountRegistry,
        snapshot: VaultIndexSnapshot,
        recoveredRootKey: ByteArray
    ): VaultProfile = applyRecoveredSnapshot(
        vaultId = session.profile.vaultId,
        currentProfile = session.profile,
        metadataKey = session.metadataKey,
        currentPrimaryFileKeyId = session.primaryFileKeyId,
        db = db,
        registry = registry,
        snapshot = snapshot,
        recoveredRootKey = recoveredRootKey
    )

    fun applyRecoveredSnapshot(
        vaultId: String,
        currentProfile: VaultProfile,
        metadataKey: ByteArray,
        currentPrimaryFileKeyId: String,
        db: VaultDatabase,
        registry: VaultAccountRegistry,
        snapshot: VaultIndexSnapshot,
        recoveredRootKey: ByteArray
    ): VaultProfile {
        val recoveredFileKey = VaultCrypto.deriveSubKey(recoveredRootKey, "files_v1")
        val keyId = snapshot.sourceFileKeyFingerprint.ifBlank {
            VaultCrypto.sha256Hex(recoveredFileKey).take(16)
        }

        val extraDepositKeys = mutableListOf<Pair<String, ByteArray>>()
        val resolvedFiles = snapshot.files.map { f ->
            if (f.sealedKeyEnvelopeB64.isNotBlank() && snapshot.depositPrivateKeyB64.isNotBlank()) {
                val unsealed = runCatching {
                    VaultCrypto.unsealWithDepositPrivateKey(
                        privateKeyPkcs8B64 = snapshot.depositPrivateKeyB64,
                        sealedBytes = VaultCrypto.androidBase64Decode(f.sealedKeyEnvelopeB64),
                        aad = "ZUBRO_DEPOSIT_KEY:${f.id}".toByteArray(Charsets.UTF_8)
                    )
                }.getOrNull()
                if (unsealed != null && unsealed.size == 32) {
                    val depKeyId = "dep_${f.id.take(12)}"
                    extraDepositKeys += depKeyId to unsealed
                    f.copy(encryptionKeyId = depKeyId)
                } else {
                    f
                }
            } else if (keyId != currentPrimaryFileKeyId && f.encryptionKeyId.isBlank() && f.sealedKeyEnvelopeB64.isBlank()) {
                f.copy(encryptionKeyId = keyId)
            } else {
                f
            }
        }
        val taggedSnapshot = snapshot.copy(files = resolvedFiles)

        db.importSnapshot(taggedSnapshot)

        var profileWithKey = if (keyId != currentPrimaryFileKeyId) {
            registry.addImportedFileKey(
                vaultId = vaultId,
                metadataKey = metadataKey,
                keyId = keyId,
                importedFileKey = recoveredFileKey
            )
        } else {
            currentProfile
        }
        extraDepositKeys.forEach { (depKeyId, rawKey) ->
            profileWithKey = registry.addImportedFileKey(
                vaultId = vaultId,
                metadataKey = metadataKey,
                keyId = depKeyId,
                importedFileKey = rawKey
            )
            rawKey.fill(0)
        }
        recoveredFileKey.fill(0)

        return if (profileWithKey.vaultChatId == 0L && snapshot.vaultChatId != 0L) {
            profileWithKey.copy(
                vaultChatId = snapshot.vaultChatId,
                vaultChatTitle = snapshot.vaultChatTitle
            ).also { registry.updateAccount(it) }
        } else {
            profileWithKey
        }
    }
}
