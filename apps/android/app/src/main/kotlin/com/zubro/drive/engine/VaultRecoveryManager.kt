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
 * Backs up and restores the entire encrypted folder/file catalog to/from a pinned document
 * in the user's own Private Telegram Vault Channel. Enables zero-server recovery on new phones.
 */
object VaultRecoveryManager {

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun backupVaultIndexToTelegram(
        session: ActiveVaultSession,
        db: VaultDatabase,
        repo: TelegramVaultRepository,
        masterPassword: CharArray
    ): Long {
        val chatId = session.profile.vaultChatId
        require(chatId != 0L) { "Connect a Telegram Vault channel first" }

        val snapshot = VaultIndexSnapshot(
            vaultUsername = session.profile.username,
            vaultDisplayName = session.profile.displayName,
            vaultChatId = chatId,
            vaultChatTitle = session.profile.vaultChatTitle,
            folders = db.folders.value,
            files = db.files.value,
            backupBuckets = db.backupBuckets.value
        )

        val rawJsonBytes = json.encodeToString(snapshot).toByteArray(Charsets.UTF_8)
        val compressed = ByteArrayOutputStream().use { bos ->
            GZIPOutputStream(bos).use { gz -> gz.write(rawJsonBytes) }
            bos.toByteArray()
        }

        val salt = VaultCrypto.randomBytes(16)
        val wrappingKey = VaultCrypto.deriveMasterKey(masterPassword, salt)
        val rootKey = session.masterKeyCopy()

        val envelope = try {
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
            EncryptedRecoveryEnvelope(
                saltB64 = VaultCrypto.androidBase64Encode(salt),
                wrappedRootKeyB64 = VaultCrypto.androidBase64Encode(wrappedRootKey),
                encryptedSnapshotB64 = VaultCrypto.androidBase64Encode(encSnapshot)
            )
        } finally {
            wrappingKey.fill(0)
            rootKey.fill(0)
        }

        val outFile = File(session.secureTmpDir, "zubrodrive-index-${session.profile.username}.zdidx")
        outFile.writeText(json.encodeToString(envelope))
        return try {
            repo.uploadAndPinVaultIndex(
                chatId = chatId,
                encryptedIndexFile = outFile,
                caption = "ZUBRODRIVE_INDEX · @${session.profile.username} · ${snapshot.files.size} files"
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

        val envelope = json.decodeFromString<EncryptedRecoveryEnvelope>(indexFile.readText())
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
            throw SecurityException("Master password does not match this encrypted Telegram backup")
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

    fun applySnapshotToCurrentVault(
        db: VaultDatabase,
        registry: VaultAccountRegistry,
        currentProfile: VaultProfile,
        snapshot: VaultIndexSnapshot
    ): VaultProfile {
        db.importSnapshot(snapshot)
        val updated = currentProfile.copy(
            vaultChatId = snapshot.vaultChatId,
            vaultChatTitle = snapshot.vaultChatTitle
        )
        registry.updateAccount(updated)
        return updated
    }
}
