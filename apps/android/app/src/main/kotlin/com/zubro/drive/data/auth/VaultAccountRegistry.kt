package com.zubro.drive.data.auth

import android.content.Context
import com.zubro.drive.security.BiometricKeyManager
import com.zubro.drive.security.VaultCrypto
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID
import javax.crypto.Cipher

@Serializable
data class VaultProfile(
    val vaultId: String,
    val username: String,
    val displayName: String,
    val saltB64: String,
    val wrappedRootKeyByPasswordB64: String,
    val keyCheckMacB64: String,
    val passwordHint: String = "",
    val biometricEnabled: Boolean = false,
    val wrappedRootKeyByBioB64: String? = null,
    val wrappedBioIvB64: String? = null,
    val flagSecureEnabled: Boolean = true,
    val autoLockMinutes: Int = 1,
    val telegramApiId: Int = 0,
    val telegramApiHash: String = "",
    val vaultChatId: Long = 0L,
    val vaultChatTitle: String = "",
    val autoBackupWifiOnly: Boolean = true,
    val autoBackupChargingOnly: Boolean = false,
    val autoBackupIncludeVideos: Boolean = true,
    val importedFileKeysWrappedB64: Map<String, String> = emptyMap(),
    val createdAtMs: Long = System.currentTimeMillis(),
    val lastOpenedAtMs: Long = System.currentTimeMillis()
)

@Serializable
private data class RegistryPayload(
    val accounts: List<VaultProfile> = emptyList()
)

/**
 * Manages completely isolated local user accounts inside app-private storage.
 *
 * Uses a two-tier key hierarchy:
 * - Each vault owns a random 256-bit VaultRootKey (VRK) used to derive file/DB/TDLib subkeys.
 * - VRK is wrapped (AES-256-GCM) by a PBKDF2-derived password key and optionally by AndroidKeyStore biometrics.
 * - Changing master password only re-wraps VRK without re-encrypting Telegram backups.
 */
class VaultAccountRegistry(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
    }

    private val registryFile: File
        get() = File(context.filesDir, "vaults_registry.json")

    @Synchronized
    fun listAccounts(): List<VaultProfile> {
        if (!registryFile.exists()) return emptyList()
        return runCatching {
            json.decodeFromString<RegistryPayload>(registryFile.readText()).accounts
                .sortedByDescending { it.lastOpenedAtMs }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun getAccount(vaultId: String): VaultProfile? =
        listAccounts().firstOrNull { it.vaultId == vaultId }

    @Synchronized
    fun createAccount(
        username: String,
        displayName: String,
        password: CharArray,
        passwordHint: String = "",
        defaultApiId: Int = 0,
        defaultApiHash: String = ""
    ): Pair<VaultProfile, ByteArray> {
        val cleanUsername = username.trim().lowercase().replace(Regex("[^a-z0-9._-]"), "")
        require(cleanUsername.length >= 3) { "Username must be at least 3 characters (a-z, 0-9, ., _, -)" }
        require(password.size >= 8) { "Master password must be at least 8 characters" }

        val existing = listAccounts()
        require(existing.none { it.username == cleanUsername }) {
            "An account with username @$cleanUsername already exists on this device"
        }

        val vaultId = UUID.randomUUID().toString()
        val salt = VaultCrypto.randomBytes(16)
        val wrappingKey = VaultCrypto.deriveMasterKey(password, salt)
        val rootKey = VaultCrypto.randomBytes(32)
        val wrappedRootKey = try {
            VaultCrypto.encryptBytes(
                key = wrappingKey,
                plaintext = rootKey,
                aad = "ZUBRO_VRK:$vaultId".toByteArray(Charsets.UTF_8)
            )
        } finally {
            wrappingKey.fill(0)
        }
        val keyCheckMac = VaultCrypto.computeKeyCheckMac(rootKey)

        val profile = VaultProfile(
            vaultId = vaultId,
            username = cleanUsername,
            displayName = displayName.trim().ifBlank { cleanUsername },
            saltB64 = VaultCrypto.androidBase64Encode(salt),
            wrappedRootKeyByPasswordB64 = VaultCrypto.androidBase64Encode(wrappedRootKey),
            keyCheckMacB64 = VaultCrypto.androidBase64Encode(keyCheckMac),
            passwordHint = passwordHint.trim(),
            telegramApiId = defaultApiId,
            telegramApiHash = defaultApiHash
        )

        File(context.filesDir, "vaults/$vaultId").mkdirs()
        saveAccounts(existing + profile)
        return profile to rootKey
    }

    @Synchronized
    fun unlockWithPassword(vaultId: String, password: CharArray): Pair<VaultProfile, ByteArray> {
        val profile = getAccount(vaultId) ?: throw IllegalStateException("Vault account not found")
        val salt = VaultCrypto.androidBase64Decode(profile.saltB64)
        val wrappingKey = VaultCrypto.deriveMasterKey(password, salt)
        val rootKey = try {
            VaultCrypto.decryptBytes(
                key = wrappingKey,
                ivAndCiphertext = VaultCrypto.androidBase64Decode(profile.wrappedRootKeyByPasswordB64),
                aad = "ZUBRO_VRK:${profile.vaultId}".toByteArray(Charsets.UTF_8)
            )
        } catch (_: Exception) {
            throw SecurityException("Incorrect master password")
        } finally {
            wrappingKey.fill(0)
        }

        val expectedMac = VaultCrypto.androidBase64Decode(profile.keyCheckMacB64)
        val actualMac = VaultCrypto.computeKeyCheckMac(rootKey)
        if (!VaultCrypto.constantTimeEquals(actualMac, expectedMac)) {
            rootKey.fill(0)
            throw SecurityException("Vault integrity verification failed")
        }

        val updated = profile.copy(lastOpenedAtMs = System.currentTimeMillis())
        updateAccount(updated)
        return updated to rootKey
    }

    @Synchronized
    fun changeMasterPassword(
        vaultId: String,
        oldPassword: CharArray,
        newPassword: CharArray
    ): VaultProfile {
        require(newPassword.size >= 8) { "New password must be at least 8 characters" }
        val (profile, rootKey) = unlockWithPassword(vaultId, oldPassword)
        val newSalt = VaultCrypto.randomBytes(16)
        val newWrappingKey = VaultCrypto.deriveMasterKey(newPassword, newSalt)
        return try {
            val rewrapped = VaultCrypto.encryptBytes(
                key = newWrappingKey,
                plaintext = rootKey,
                aad = "ZUBRO_VRK:${profile.vaultId}".toByteArray(Charsets.UTF_8)
            )
            val updated = profile.copy(
                saltB64 = VaultCrypto.androidBase64Encode(newSalt),
                wrappedRootKeyByPasswordB64 = VaultCrypto.androidBase64Encode(rewrapped)
            )
            updateAccount(updated)
            updated
        } finally {
            newWrappingKey.fill(0)
            rootKey.fill(0)
        }
    }

    @Synchronized
    fun enableBiometrics(vaultId: String, rootKey: ByteArray, encryptCipher: Cipher): VaultProfile {
        val profile = getAccount(vaultId) ?: throw IllegalStateException("Account not found")
        val encryptedKey = encryptCipher.doFinal(rootKey)
        val iv = encryptCipher.iv
        val updated = profile.copy(
            biometricEnabled = true,
            wrappedRootKeyByBioB64 = VaultCrypto.androidBase64Encode(encryptedKey),
            wrappedBioIvB64 = VaultCrypto.androidBase64Encode(iv)
        )
        updateAccount(updated)
        return updated
    }

    @Synchronized
    fun disableBiometrics(vaultId: String): VaultProfile {
        val profile = getAccount(vaultId) ?: throw IllegalStateException("Account not found")
        BiometricKeyManager.deleteKey(vaultId)
        val updated = profile.copy(
            biometricEnabled = false,
            wrappedRootKeyByBioB64 = null,
            wrappedBioIvB64 = null
        )
        updateAccount(updated)
        return updated
    }

    @Synchronized
    fun unlockWithBiometricCipher(vaultId: String, decryptCipher: Cipher): Pair<VaultProfile, ByteArray> {
        val profile = getAccount(vaultId) ?: throw IllegalStateException("Account not found")
        val wrapped = profile.wrappedRootKeyByBioB64
            ?: throw IllegalStateException("Biometric unlock is not configured for this account")
        val rootKey = decryptCipher.doFinal(VaultCrypto.androidBase64Decode(wrapped))
        val expectedMac = VaultCrypto.androidBase64Decode(profile.keyCheckMacB64)
        val actualMac = VaultCrypto.computeKeyCheckMac(rootKey)
        if (!VaultCrypto.constantTimeEquals(actualMac, expectedMac)) {
            rootKey.fill(0)
            throw SecurityException("Biometric key verification failed")
        }
        val updated = profile.copy(lastOpenedAtMs = System.currentTimeMillis())
        updateAccount(updated)
        return updated to rootKey
    }

    @Synchronized
    fun updateAccount(updated: VaultProfile) {
        val current = listAccounts().toMutableList()
        val idx = current.indexOfFirst { it.vaultId == updated.vaultId }
        if (idx >= 0) {
            current[idx] = updated
            saveAccounts(current)
        }
    }

    @Synchronized
    fun deleteAccount(vaultId: String) {
        BiometricKeyManager.deleteKey(vaultId)
        File(context.filesDir, "vaults/$vaultId").deleteRecursively()
        val remaining = listAccounts().filterNot { it.vaultId == vaultId }
        saveAccounts(remaining)
    }

    /**
     * Imports a recovered account profile when restoring from a pinned Telegram Vault index on a new phone.
     */
    @Synchronized
    fun importRecoveredAccount(
        username: String,
        displayName: String,
        password: CharArray,
        recoveredRootKey: ByteArray,
        telegramApiId: Int,
        telegramApiHash: String,
        vaultChatId: Long,
        vaultChatTitle: String
    ): VaultProfile {
        val cleanUsername = username.trim().lowercase().replace(Regex("[^a-z0-9._-]"), "")
            .ifBlank { "restored_${System.currentTimeMillis() % 10000}" }
        val existing = listAccounts()
        val finalUsername = if (existing.none { it.username == cleanUsername }) cleanUsername
        else "${cleanUsername}_${System.currentTimeMillis() % 1000}"

        val vaultId = UUID.randomUUID().toString()
        val salt = VaultCrypto.randomBytes(16)
        val wrappingKey = VaultCrypto.deriveMasterKey(password, salt)
        val wrappedRootKey = try {
            VaultCrypto.encryptBytes(
                key = wrappingKey,
                plaintext = recoveredRootKey,
                aad = "ZUBRO_VRK:$vaultId".toByteArray(Charsets.UTF_8)
            )
        } finally {
            wrappingKey.fill(0)
        }
        val profile = VaultProfile(
            vaultId = vaultId,
            username = finalUsername,
            displayName = displayName.ifBlank { finalUsername },
            saltB64 = VaultCrypto.androidBase64Encode(salt),
            wrappedRootKeyByPasswordB64 = VaultCrypto.androidBase64Encode(wrappedRootKey),
            keyCheckMacB64 = VaultCrypto.androidBase64Encode(VaultCrypto.computeKeyCheckMac(recoveredRootKey)),
            telegramApiId = telegramApiId,
            telegramApiHash = telegramApiHash,
            vaultChatId = vaultChatId,
            vaultChatTitle = vaultChatTitle
        )
        File(context.filesDir, "vaults/$vaultId").mkdirs()
        saveAccounts(existing + profile)
        return profile
    }

    @Synchronized
    fun addImportedFileKey(
        vaultId: String,
        metadataKey: ByteArray,
        keyId: String,
        importedFileKey: ByteArray
    ): VaultProfile {
        val profile = getAccount(vaultId) ?: throw IllegalStateException("Account not found")
        val wrapped = VaultCrypto.encryptBytes(
            key = metadataKey,
            plaintext = importedFileKey,
            aad = "ZUBRO_IMPORTED_FK:$keyId".toByteArray(Charsets.UTF_8)
        )
        val nextMap = profile.importedFileKeysWrappedB64.toMutableMap().apply {
            put(keyId, VaultCrypto.androidBase64Encode(wrapped))
        }
        val updated = profile.copy(importedFileKeysWrappedB64 = nextMap)
        updateAccount(updated)
        return updated
    }

    private fun saveAccounts(accounts: List<VaultProfile>) {
        val tmp = File(context.filesDir, "vaults_registry.json.tmp")
        tmp.writeText(json.encodeToString(RegistryPayload(accounts)))
        if (!tmp.renameTo(registryFile)) {
            registryFile.writeText(tmp.readText())
            tmp.delete()
        }
    }
}
