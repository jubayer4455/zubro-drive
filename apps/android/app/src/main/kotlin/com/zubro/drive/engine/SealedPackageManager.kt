package com.zubro.drive.engine

import com.zubro.drive.data.db.VaultDatabase
import com.zubro.drive.data.db.VaultFile
import com.zubro.drive.security.ActiveVaultSession
import com.zubro.drive.security.VaultCrypto
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
data class SharedPackPayload(
    val packageId: String = UUID.randomUUID().toString(),
    val createdAtMs: Long = System.currentTimeMillis(),
    val senderUsername: String,
    val files: List<SharedPackItem>
)

@Serializable
data class SharedPackItem(
    val file: VaultFile,
    val plainFileKeyB64: String
)

@Serializable
private data class EncryptedPackEnvelope(
    val magic: String = "ZUBRO_SHARE_PACK_V1",
    val saltB64: String,
    val encryptedPayloadB64: String
)

/**
 * Exports/imports password-protected `.zdpack` encrypted share bundles containing selected
 * VaultFiles and their unwrapped decryption keys so recipients using the same Telegram chat
 * (or shared access) can import only those items without seeing the sender's Master Key or other files.
 */
object SealedPackageManager {

    private val json = Json { ignoreUnknownKeys = true }

    fun createSharePackBytes(
        session: ActiveVaultSession,
        files: List<VaultFile>,
        sharePassword: CharArray
    ): ByteArray {
        require(files.isNotEmpty()) { "Select at least one file to share" }
        require(sharePassword.size >= 6) { "Share password must be at least 6 characters" }

        val items = files.map { f ->
            val key = session.resolveFileKey(f)
            SharedPackItem(
                file = f.copy(sealedKeyEnvelopeB64 = "", encryptionKeyId = ""),
                plainFileKeyB64 = VaultCrypto.androidBase64Encode(key)
            )
        }
        val payloadJson = json.encodeToString(
            SharedPackPayload(senderUsername = session.profile.username, files = items)
        ).toByteArray(Charsets.UTF_8)

        val salt = VaultCrypto.randomBytes(16)
        val wrapKey = VaultCrypto.deriveMasterKey(sharePassword, salt)
        return try {
            val enc = VaultCrypto.encryptBytes(
                key = wrapKey,
                plaintext = payloadJson,
                aad = "ZUBRO_SHARE_PACK_V1".toByteArray(Charsets.UTF_8)
            )
            val env = EncryptedPackEnvelope(
                saltB64 = VaultCrypto.androidBase64Encode(salt),
                encryptedPayloadB64 = VaultCrypto.androidBase64Encode(enc)
            )
            json.encodeToString(env).toByteArray(Charsets.UTF_8)
        } finally {
            wrapKey.fill(0)
        }
    }

    fun importSharePackBytes(
        packBytes: ByteArray,
        sharePassword: CharArray,
        session: ActiveVaultSession,
        db: VaultDatabase,
        targetFolderId: String?
    ): Int {
        val env = json.decodeFromString<EncryptedPackEnvelope>(packBytes.toString(Charsets.UTF_8))
        require(env.magic == "ZUBRO_SHARE_PACK_V1") { "Invalid .zdpack share format" }

        val salt = VaultCrypto.androidBase64Decode(env.saltB64)
        val wrapKey = VaultCrypto.deriveMasterKey(sharePassword, salt)
        val payloadBytes = try {
            VaultCrypto.decryptBytes(
                key = wrapKey,
                ivAndCiphertext = VaultCrypto.androidBase64Decode(env.encryptedPayloadB64),
                aad = "ZUBRO_SHARE_PACK_V1".toByteArray(Charsets.UTF_8)
            )
        } catch (_: Exception) {
            throw SecurityException("Incorrect share pack password")
        } finally {
            wrapKey.fill(0)
        }

        val payload = json.decodeFromString<SharedPackPayload>(payloadBytes.toString(Charsets.UTF_8))
        var imported = 0
        for (item in payload.files) {
            val newId = UUID.randomUUID().toString()
            val rawKey = VaultCrypto.androidBase64Decode(item.plainFileKeyB64)
            val sealedKey = VaultCrypto.sealForDepositPublicKey(
                publicKeySpkiB64 = session.profile.depositPublicKeyB64,
                plaintext = rawKey,
                aad = "ZUBRO_DEPOSIT_KEY:$newId".toByteArray(Charsets.UTF_8)
            )
            rawKey.fill(0)

            val newFile = item.file.copy(
                id = newId,
                folderId = targetFolderId,
                isTrashed = false,
                localThumbFile = null,
                keepOffline = false,
                sealedKeyEnvelopeB64 = VaultCrypto.androidBase64Encode(sealedKey),
                encryptionKeyId = "",
                createdAtMs = System.currentTimeMillis(),
                updatedAtMs = System.currentTimeMillis()
            )
            db.upsertFile(newFile)
            imported++
        }
        return imported
    }
}
