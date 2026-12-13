package com.zubro.drive.data.auth

import android.content.Context
import com.zubro.drive.data.db.AppThemeMode
import com.zubro.drive.data.db.StealthLauncherAlias
import com.zubro.drive.security.BiometricKeyManager
import com.zubro.drive.security.VaultCrypto
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Cipher

data class CreatedVaultAccount(
    val profile: VaultProfile,
    val rootKey: ByteArray,
    val recoveryCode: String
)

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
    val autoBackupWhileLockedEnabled: Boolean = false,
    val autoIndexPinEveryN: Int = 1,
    val depositPublicKeyB64: String = "",
    val wrappedDepositPrivateKeyB64: String = "",
    val duressEnabled: Boolean = false,
    val duressSaltB64: String = "",
    val duressCheckMacB64: String = "",
    val duressLinkedVaultId: String = "",
    val isHiddenDecoy: Boolean = false,
    val recoveryKeyEnabled: Boolean = false,
    val recoverySaltB64: String = "",
    val recoveryWrappedRootKeyB64: String = "",
    val customTdDbKeyWrappedB64: String = "",
    val importedFileKeysWrappedB64: Map<String, String> = emptyMap(),
    val createdAtMs: Long = System.currentTimeMillis(),
    val lastOpenedAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class AppUiPreferences(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val stealthAlias: StealthLauncherAlias = StealthLauncherAlias.DEFAULT,
    val dismissedUpdateTag: String = ""
)

@Serializable
private data class RegistryPayload(
    val accounts: List<VaultProfile> = emptyList()
)

class AppUiPreferencesStore(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val prefsFile: File
        get() = File(context.filesDir, "zubro_ui_prefs.json")

    @Synchronized
    fun load(): AppUiPreferences {
        if (!prefsFile.exists()) return AppUiPreferences()
        return runCatching { json.decodeFromString<AppUiPreferences>(prefsFile.readText()) }
            .getOrDefault(AppUiPreferences())
    }

    @Synchronized
    fun save(prefs: AppUiPreferences) {
        val tmp = File(context.filesDir, "zubro_ui_prefs.json.tmp")
        tmp.writeText(json.encodeToString(prefs))
        if (!tmp.renameTo(prefsFile)) {
            prefsFile.writeText(tmp.readText())
            tmp.delete()
        }
    }
}

sealed class UnlockOutcome {
    data class Unlocked(
        val profile: VaultProfile,
        val rootKey: ByteArray,
        val isDecoy: Boolean
    ) : UnlockOutcome()
}

/**
 * Manages completely isolated local user accounts inside app-private storage.
 *
 * Uses a two-tier key hierarchy + optional EC Sealed Deposit keys + optional Duress/Decoy sandbox.
 */
class VaultAccountRegistry(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
    }

    private val registryFile: File
        get() = File(context.filesDir, "vaults_registry.json")

    @Synchronized
    fun listAccounts(includeHiddenDecoys: Boolean = false): List<VaultProfile> {
        if (!registryFile.exists()) return emptyList()
        return runCatching {
            json.decodeFromString<RegistryPayload>(registryFile.readText()).accounts
                .filter { includeHiddenDecoys || !it.isHiddenDecoy }
                .sortedByDescending { it.lastOpenedAtMs }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun getAccount(vaultId: String): VaultProfile? =
        listAccounts(includeHiddenDecoys = true).firstOrNull { it.vaultId == vaultId }

    @Synchronized
    fun findAccountByUsername(username: String): VaultProfile? {
        val clean = username.trim().lowercase().removePrefix("@")
        if (clean.isBlank()) return null
        return listAccounts(includeHiddenDecoys = false).firstOrNull {
            it.username.equals(clean, ignoreCase = true)
        }
    }

    @Synchronized
    fun createAccount(
        username: String,
        displayName: String,
        password: CharArray,
        passwordHint: String = "",
        defaultApiId: Int = 0,
        defaultApiHash: String = "",
        isHiddenDecoy: Boolean = false
    ): Pair<VaultProfile, ByteArray> {
        val created = createAccountWithRecovery(
            username = username,
            displayName = displayName,
            password = password,
            passwordHint = passwordHint,
            defaultApiId = defaultApiId,
            defaultApiHash = defaultApiHash,
            isHiddenDecoy = isHiddenDecoy
        )
        return created.profile to created.rootKey
    }

    @Synchronized
    fun createAccountWithRecovery(
        username: String,
        displayName: String,
        password: CharArray,
        passwordHint: String = "",
        defaultApiId: Int = 0,
        defaultApiHash: String = "",
        isHiddenDecoy: Boolean = false
    ): CreatedVaultAccount {
        val cleanUsername = username.trim().lowercase().replace(Regex("[^a-z0-9._-]"), "")
        require(cleanUsername.length >= 3) { "Username must be at least 3 characters (a-z, 0-9, ., _, -)" }
        require(password.size >= 8) { "Master password must be at least 8 characters" }

        val existing = listAccounts(includeHiddenDecoys = true)
        require(isHiddenDecoy || existing.none { !it.isHiddenDecoy && it.username == cleanUsername }) {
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

        val (recoveryCode, recoverySaltB64, recoveryWrappedB64) = if (!isHiddenDecoy) {
            val code = generateRecoveryKeyCode()
            val (rs, rw) = wrapRootKeyWithRecoveryCode(vaultId, rootKey, code)
            Triple(code, rs, rw)
        } else {
            Triple("", "", "")
        }

        val metaKey = VaultCrypto.deriveSubKey(rootKey, "metadata_v1")
        val (depPub, depPriv) = VaultCrypto.generateDepositKeyPair()
        val wrappedDepPriv = VaultCrypto.encryptBytes(
            key = metaKey,
            plaintext = depPriv.toByteArray(Charsets.UTF_8),
            aad = "ZUBRO_DEP_PRIV:$vaultId".toByteArray(Charsets.UTF_8)
        )
        metaKey.fill(0)

        val profile = VaultProfile(
            vaultId = vaultId,
            username = cleanUsername,
            displayName = displayName.trim().ifBlank { cleanUsername },
            saltB64 = VaultCrypto.androidBase64Encode(salt),
            wrappedRootKeyByPasswordB64 = VaultCrypto.androidBase64Encode(wrappedRootKey),
            keyCheckMacB64 = VaultCrypto.androidBase64Encode(keyCheckMac),
            passwordHint = passwordHint.trim(),
            telegramApiId = defaultApiId,
            telegramApiHash = defaultApiHash,
            depositPublicKeyB64 = depPub,
            wrappedDepositPrivateKeyB64 = VaultCrypto.androidBase64Encode(wrappedDepPriv),
            isHiddenDecoy = isHiddenDecoy,
            recoveryKeyEnabled = !isHiddenDecoy,
            recoverySaltB64 = recoverySaltB64,
            recoveryWrappedRootKeyB64 = recoveryWrappedB64
        )

        File(context.filesDir, "vaults/$vaultId").mkdirs()
        saveAccounts(existing + profile)
        return CreatedVaultAccount(profile = profile, rootKey = rootKey, recoveryCode = recoveryCode)
    }

    /**
     * Checks either the real master password or an optional Duress password.
     * Typing the Duress password silently opens a linked hidden decoy vault without leaking any hint.
     */
    @Synchronized
    fun unlockWithPasswordOrDuress(vaultId: String, password: CharArray): UnlockOutcome {
        val primary = getAccount(vaultId) ?: throw IllegalStateException("Vault account not found")
        if (primary.duressEnabled && primary.duressLinkedVaultId.isNotBlank() && primary.duressSaltB64.isNotBlank()) {
            val duressSalt = VaultCrypto.androidBase64Decode(primary.duressSaltB64)
            val candidateKey = VaultCrypto.deriveMasterKey(password, duressSalt)
            val candidateMac = VaultCrypto.computeKeyCheckMac(candidateKey)
            val expectedMac = VaultCrypto.androidBase64Decode(primary.duressCheckMacB64)
            val matchedDuress = VaultCrypto.constantTimeEquals(candidateMac, expectedMac)
            candidateKey.fill(0)
            if (matchedDuress) {
                val decoy = unlockWithPassword(primary.duressLinkedVaultId, password)
                return UnlockOutcome.Unlocked(decoy.first, decoy.second, isDecoy = true)
            }
        }
        val (profile, rootKey) = unlockWithPassword(vaultId, password)
        return UnlockOutcome.Unlocked(profile, rootKey, isDecoy = false)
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

        val migrated = ensureDepositKeys(profile, rootKey).copy(lastOpenedAtMs = System.currentTimeMillis())
        updateAccount(migrated)
        return migrated to rootKey
    }

    @Synchronized
    fun configureDuressVault(
        realVaultId: String,
        duressPassword: CharArray
    ): VaultProfile {
        require(duressPassword.size >= 8) { "Duress password must be at least 8 characters" }
        val real = getAccount(realVaultId) ?: throw IllegalStateException("Account not found")

        // Ensure decoy doesn't collide with real password
        val isSameAsReal = runCatching {
            val realCheck = unlockWithPassword(realVaultId, duressPassword)
            realCheck.second.fill(0)
            true
        }.getOrDefault(false)
        require(!isSameAsReal) { "Duress password must be different from your real master password" }

        // Remove previous linked decoy if reconfiguring
        if (real.duressLinkedVaultId.isNotBlank()) {
            deleteAccount(real.duressLinkedVaultId)
        }

        val (decoyProfile, decoyKey) = createAccount(
            username = "${real.username}_decoy_${System.currentTimeMillis() % 1000}",
            displayName = real.displayName,
            password = duressPassword,
            isHiddenDecoy = true
        )
        decoyKey.fill(0)

        val duressSalt = VaultCrypto.randomBytes(16)
        val checkKey = VaultCrypto.deriveMasterKey(duressPassword, duressSalt)
        val checkMac = VaultCrypto.computeKeyCheckMac(checkKey)
        checkKey.fill(0)

        val updatedReal = getAccount(realVaultId)!!.copy(
            duressEnabled = true,
            duressSaltB64 = VaultCrypto.androidBase64Encode(duressSalt),
            duressCheckMacB64 = VaultCrypto.androidBase64Encode(checkMac),
            duressLinkedVaultId = decoyProfile.vaultId
        )
        updateAccount(updatedReal)
        return updatedReal
    }

    @Synchronized
    fun disableDuressVault(realVaultId: String): VaultProfile {
        val real = getAccount(realVaultId) ?: throw IllegalStateException("Account not found")
        if (real.duressLinkedVaultId.isNotBlank()) {
            deleteAccount(real.duressLinkedVaultId)
        }
        val updated = getAccount(realVaultId)!!.copy(
            duressEnabled = false,
            duressSaltB64 = "",
            duressCheckMacB64 = "",
            duressLinkedVaultId = ""
        )
        updateAccount(updated)
        return updated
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
    fun resetPasswordWithBiometricRootKey(
        vaultId: String,
        rootKey: ByteArray,
        newPassword: CharArray
    ): VaultProfile {
        require(newPassword.size >= 8) { "New password must be at least 8 characters" }
        val profile = getAccount(vaultId) ?: throw IllegalStateException("Vault account not found")
        val expectedMac = VaultCrypto.androidBase64Decode(profile.keyCheckMacB64)
        val actualMac = VaultCrypto.computeKeyCheckMac(rootKey)
        if (!VaultCrypto.constantTimeEquals(actualMac, expectedMac)) {
            throw SecurityException("Vault key verification failed")
        }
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
        }
    }

    @Synchronized
    fun resetPasswordWithRecoveryCode(
        vaultId: String,
        recoveryCode: String,
        newPassword: CharArray
    ): Pair<VaultProfile, ByteArray> {
        require(newPassword.size >= 8) { "New password must be at least 8 characters" }
        val profile = getAccount(vaultId) ?: throw IllegalStateException("Vault account not found")
        require(profile.recoveryKeyEnabled && profile.recoverySaltB64.isNotBlank() && profile.recoveryWrappedRootKeyB64.isNotBlank()) {
            "No recovery key is configured for @${profile.username}"
        }
        val rootKey = unwrapRootKeyWithRecoveryCode(
            vaultId = profile.vaultId,
            recoverySaltB64 = profile.recoverySaltB64,
            wrappedRootKeyB64 = profile.recoveryWrappedRootKeyB64,
            recoveryCode = recoveryCode
        )
        val expectedMac = VaultCrypto.androidBase64Decode(profile.keyCheckMacB64)
        if (!VaultCrypto.constantTimeEquals(VaultCrypto.computeKeyCheckMac(rootKey), expectedMac)) {
            rootKey.fill(0)
            throw SecurityException("Recovery key verification failed")
        }
        val updated = resetPasswordWithBiometricRootKey(vaultId, rootKey, newPassword)
        return updated to rootKey
    }

    @Synchronized
    fun regenerateRecoveryCode(vaultId: String, currentRootKey: ByteArray): Pair<VaultProfile, String> {
        val profile = getAccount(vaultId) ?: throw IllegalStateException("Vault account not found")
        val newCode = generateRecoveryKeyCode()
        val (rSaltB64, rWrappedB64) = wrapRootKeyWithRecoveryCode(vaultId, currentRootKey, newCode)
        val updated = profile.copy(
            recoveryKeyEnabled = true,
            recoverySaltB64 = rSaltB64,
            recoveryWrappedRootKeyB64 = rWrappedB64
        )
        updateAccount(updated)
        return updated to newCode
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
        val migrated = ensureDepositKeys(profile, rootKey).copy(lastOpenedAtMs = System.currentTimeMillis())
        updateAccount(migrated)
        return migrated to rootKey
    }

    private fun ensureDepositKeys(profile: VaultProfile, rootKey: ByteArray): VaultProfile {
        if (profile.depositPublicKeyB64.isNotBlank() && profile.wrappedDepositPrivateKeyB64.isNotBlank()) {
            return profile
        }
        val metaKey = VaultCrypto.deriveSubKey(rootKey, "metadata_v1")
        return try {
            val (depPub, depPriv) = VaultCrypto.generateDepositKeyPair()
            val wrappedDepPriv = VaultCrypto.encryptBytes(
                key = metaKey,
                plaintext = depPriv.toByteArray(Charsets.UTF_8),
                aad = "ZUBRO_DEP_PRIV:${profile.vaultId}".toByteArray(Charsets.UTF_8)
            )
            profile.copy(
                depositPublicKeyB64 = depPub,
                wrappedDepositPrivateKeyB64 = VaultCrypto.androidBase64Encode(wrappedDepPriv)
            )
        } finally {
            metaKey.fill(0)
        }
    }

    @Synchronized
    fun updateAccount(updated: VaultProfile) {
        val current = listAccounts(includeHiddenDecoys = true).toMutableList()
        val idx = current.indexOfFirst { it.vaultId == updated.vaultId }
        if (idx >= 0) {
            current[idx] = updated
            saveAccounts(current)
        }
    }

    @Synchronized
    fun deleteAccount(vaultId: String) {
        val target = getAccount(vaultId)
        BiometricKeyManager.deleteKey(vaultId)
        File(context.filesDir, "vaults/$vaultId").deleteRecursively()
        val remaining = listAccounts(includeHiddenDecoys = true).filterNot {
            it.vaultId == vaultId || (target != null && it.vaultId == target.duressLinkedVaultId)
        }
        saveAccounts(remaining)
    }

    @Synchronized
    fun importRecoveredAccount(
        username: String,
        displayName: String,
        password: CharArray,
        recoveredRootKey: ByteArray,
        telegramApiId: Int,
        telegramApiHash: String,
        vaultChatId: Long,
        vaultChatTitle: String,
        customTdDbKey: ByteArray? = null,
        existingRecoverySaltB64: String = "",
        existingRecoveryWrappedB64: String = ""
    ): VaultProfile {
        val cleanUsername = username.trim().lowercase().replace(Regex("[^a-z0-9._-]"), "")
            .ifBlank { "restored_${System.currentTimeMillis() % 10000}" }
        val existing = listAccounts(includeHiddenDecoys = true)
        val finalUsername = if (existing.none { !it.isHiddenDecoy && it.username == cleanUsername }) cleanUsername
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
        val metaKey = VaultCrypto.deriveSubKey(recoveredRootKey, "metadata_v1")
        try {
            val (depPub, depPriv) = VaultCrypto.generateDepositKeyPair()
            val wrappedDepPriv = VaultCrypto.encryptBytes(
                key = metaKey,
                plaintext = depPriv.toByteArray(Charsets.UTF_8),
                aad = "ZUBRO_DEP_PRIV:$vaultId".toByteArray(Charsets.UTF_8)
            )
            val tdWrapped = if (customTdDbKey != null && customTdDbKey.size == 32) {
                VaultCrypto.androidBase64Encode(
                    VaultCrypto.encryptBytes(
                        key = metaKey,
                        plaintext = customTdDbKey,
                        aad = "ZUBRO_CUSTOM_TDKEY:$vaultId".toByteArray(Charsets.UTF_8)
                    )
                )
            } else ""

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
                vaultChatTitle = vaultChatTitle,
                depositPublicKeyB64 = depPub,
                wrappedDepositPrivateKeyB64 = VaultCrypto.androidBase64Encode(wrappedDepPriv),
                customTdDbKeyWrappedB64 = tdWrapped,
                recoveryKeyEnabled = existingRecoverySaltB64.isNotBlank() && existingRecoveryWrappedB64.isNotBlank(),
                recoverySaltB64 = existingRecoverySaltB64,
                recoveryWrappedRootKeyB64 = existingRecoveryWrappedB64
            )
            File(context.filesDir, "vaults/$vaultId").mkdirs()
            saveAccounts(existing + profile)
            return profile
        } finally {
            metaKey.fill(0)
        }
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

    companion object {
        private const val RECOVERY_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"

        fun normalizeRecoveryCode(raw: String): String =
            raw.uppercase().filter { it in RECOVERY_ALPHABET }

        fun generateRecoveryKeyCode(): String {
            val rnd = SecureRandom()
            val raw = StringBuilder(20)
            repeat(20) {
                raw.append(RECOVERY_ALPHABET[rnd.nextInt(RECOVERY_ALPHABET.length)])
            }
            val groups = raw.toString().chunked(4).joinToString("-")
            return "ZBR-$groups"
        }

        fun wrapRootKeyWithRecoveryCode(
            aadVaultId: String,
            rootKey: ByteArray,
            recoveryCode: String
        ): Pair<String, String> {
            val normalized = normalizeRecoveryCode(recoveryCode)
            require(normalized.length >= 16) { "Invalid recovery code" }
            val salt = VaultCrypto.randomBytes(16)
            val key = VaultCrypto.deriveMasterKey(normalized.toCharArray(), salt)
            return try {
                val wrapped = VaultCrypto.encryptBytes(
                    key = key,
                    plaintext = rootKey,
                    aad = "ZUBRO_RECOVERY_CODE:$aadVaultId".toByteArray(Charsets.UTF_8)
                )
                VaultCrypto.androidBase64Encode(salt) to VaultCrypto.androidBase64Encode(wrapped)
            } finally {
                key.fill(0)
            }
        }

        fun unwrapRootKeyWithRecoveryCode(
            vaultId: String,
            recoverySaltB64: String,
            wrappedRootKeyB64: String,
            recoveryCode: String
        ): ByteArray {
            val normalized = normalizeRecoveryCode(recoveryCode)
            require(normalized.length >= 16) { "Enter your full recovery code (e.g. ZBR-XXXX-...)" }
            val salt = VaultCrypto.androidBase64Decode(recoverySaltB64)
            val key = VaultCrypto.deriveMasterKey(normalized.toCharArray(), salt)
            return try {
                VaultCrypto.decryptBytes(
                    key = key,
                    ivAndCiphertext = VaultCrypto.androidBase64Decode(wrappedRootKeyB64),
                    aad = "ZUBRO_RECOVERY_CODE:$vaultId".toByteArray(Charsets.UTF_8)
                )
            } catch (_: Exception) {
                throw SecurityException("Recovery code does not match this vault")
            } finally {
                key.fill(0)
            }
        }
    }
}
