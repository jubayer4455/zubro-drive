package com.zubro.drive.security

import android.content.Context
import com.zubro.drive.data.auth.VaultProfile
import com.zubro.drive.data.db.VaultFile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Isolated in-memory session for the currently unlocked user vault.
 * Holds derived encryption keys exclusively in RAM and zeroes them upon lock/switch.
 */
class ActiveVaultSession(
    initialProfile: VaultProfile,
    val vaultRootDir: File,
    masterKey: ByteArray,
    val isDecoyMode: Boolean = false
) {
    @Volatile
    var profile: VaultProfile = initialProfile
        private set

    private val _masterKey: ByteArray = masterKey.copyOf()
    val metadataKey: ByteArray = VaultCrypto.deriveSubKey(_masterKey, "metadata_v1")
    val fileKey: ByteArray = VaultCrypto.deriveSubKey(_masterKey, "files_v1")
    val primaryFileKeyId: String = VaultCrypto.sha256Hex(fileKey).take(16)
    val tdDbKey: ByteArray = resolveTdDbKey(initialProfile, metadataKey, _masterKey)

    private companion object {
        fun resolveTdDbKey(
            profile: VaultProfile,
            metadataKey: ByteArray,
            masterKey: ByteArray
        ): ByteArray {
            if (profile.customTdDbKeyWrappedB64.isNotBlank()) {
                val unwrapped = runCatching {
                    VaultCrypto.decryptBytes(
                        key = metadataKey,
                        ivAndCiphertext = VaultCrypto.androidBase64Decode(profile.customTdDbKeyWrappedB64),
                        aad = "ZUBRO_CUSTOM_TDKEY:${profile.vaultId}".toByteArray(Charsets.UTF_8)
                    )
                }.getOrNull()
                if (unwrapped != null && unwrapped.size == 32) {
                    return unwrapped
                }
            }
            return VaultCrypto.deriveSubKey(masterKey, "tdlib_db_v1")
        }
    }

    private val importedFileKeys = ConcurrentHashMap<String, ByteArray>()
    private val unsealedDepositKeys = ConcurrentHashMap<String, ByteArray>()

    @Volatile
    var depositPrivateKeyB64: String = ""
        private set

    val tdlibDir: File = File(vaultRootDir, "tdlib").apply { mkdirs() }
    val thumbsDir: File = File(vaultRootDir, "thumbs").apply { mkdirs() }
    val secureTmpDir: File = File(vaultRootDir, "secure_tmp").apply { mkdirs() }
    val offlineDir: File = File(vaultRootDir, "offline_vault").apply { mkdirs() }

    init {
        reloadImportedKeys(initialProfile)
        reloadDepositPrivateKey(initialProfile)
    }

    fun updateProfileInPlace(updated: VaultProfile) {
        profile = updated
        reloadImportedKeys(updated)
        if (depositPrivateKeyB64.isBlank()) {
            reloadDepositPrivateKey(updated)
        }
    }

    private fun reloadDepositPrivateKey(p: VaultProfile) {
        if (p.wrappedDepositPrivateKeyB64.isBlank()) return
        runCatching {
            val privBytes = VaultCrypto.decryptBytes(
                key = metadataKey,
                ivAndCiphertext = VaultCrypto.androidBase64Decode(p.wrappedDepositPrivateKeyB64),
                aad = "ZUBRO_DEP_PRIV:${p.vaultId}".toByteArray(Charsets.UTF_8)
            )
            depositPrivateKeyB64 = privBytes.toString(Charsets.UTF_8)
            privBytes.fill(0)
        }
    }

    private fun reloadImportedKeys(p: VaultProfile) {
        p.importedFileKeysWrappedB64.forEach { (keyId, wrappedB64) ->
            if (!importedFileKeys.containsKey(keyId)) {
                runCatching {
                    val plain = VaultCrypto.decryptBytes(
                        key = metadataKey,
                        ivAndCiphertext = VaultCrypto.androidBase64Decode(wrappedB64),
                        aad = "ZUBRO_IMPORTED_FK:$keyId".toByteArray(Charsets.UTF_8)
                    )
                    importedFileKeys[keyId] = plain
                }
            }
        }
    }

    fun masterKeyCopy(): ByteArray = _masterKey.copyOf()

    fun resolveFileKey(file: VaultFile): ByteArray {
        if (file.sealedKeyEnvelopeB64.isNotBlank() && depositPrivateKeyB64.isNotBlank()) {
            unsealedDepositKeys[file.id]?.let { return it }
            val unwrapped = runCatching {
                VaultCrypto.unsealWithDepositPrivateKey(
                    privateKeyPkcs8B64 = depositPrivateKeyB64,
                    sealedBytes = VaultCrypto.androidBase64Decode(file.sealedKeyEnvelopeB64),
                    aad = "ZUBRO_DEPOSIT_KEY:${file.id}".toByteArray(Charsets.UTF_8)
                )
            }.getOrNull()
            if (unwrapped != null && unwrapped.size == 32) {
                unsealedDepositKeys[file.id] = unwrapped
                return unwrapped
            }
        }
        return resolveFileKey(file.encryptionKeyId)
    }

    fun resolveFileKey(encryptionKeyId: String): ByteArray {
        if (encryptionKeyId.isBlank() || encryptionKeyId == primaryFileKeyId) {
            return fileKey
        }
        return importedFileKeys[encryptionKeyId] ?: fileKey
    }

    fun offlineCacheFileFor(fileId: String, chunkIndex: Int): File =
        File(offlineDir, "${fileId}_part_$chunkIndex.zdv")

    fun clearOfflineFile(fileId: String) {
        offlineDir.listFiles { f -> f.name.startsWith("${fileId}_part_") }?.forEach { it.delete() }
    }

    fun wipe() {
        _masterKey.fill(0)
        metadataKey.fill(0)
        fileKey.fill(0)
        tdDbKey.fill(0)
        depositPrivateKeyB64 = ""
        importedFileKeys.values.forEach { it.fill(0) }
        importedFileKeys.clear()
        unsealedDepositKeys.values.forEach { it.fill(0) }
        unsealedDepositKeys.clear()
        runCatching {
            secureTmpDir.listFiles()?.forEach { it.deleteRecursively() }
        }
    }
}

object VaultSessionManager {
    private val _activeSession = MutableStateFlow<ActiveVaultSession?>(null)
    val activeSession: StateFlow<ActiveVaultSession?> = _activeSession.asStateFlow()

    private val _flagSecure = MutableStateFlow(true)
    val flagSecure: StateFlow<Boolean> = _flagSecure.asStateFlow()

    private var backgroundEnteredAtMs: Long = 0L

    fun openSession(
        context: Context,
        profile: VaultProfile,
        masterKey: ByteArray,
        isDecoyMode: Boolean = false
    ): ActiveVaultSession {
        lockCurrentSession()
        val vaultRoot = File(context.filesDir, "vaults/${profile.vaultId}").apply { mkdirs() }
        val session = ActiveVaultSession(profile, vaultRoot, masterKey, isDecoyMode)
        _flagSecure.value = profile.flagSecureEnabled
        _activeSession.value = session
        return session
    }

    fun updateFlagSecure(enabled: Boolean) {
        _flagSecure.value = enabled
    }

    /**
     * Updates profile metadata in place without tearing down active TDLib or TransferEngine instances.
     */
    fun refreshProfile(updated: VaultProfile) {
        val current = _activeSession.value ?: return
        if (current.profile.vaultId != updated.vaultId) return
        current.updateProfileInPlace(updated)
        _flagSecure.value = updated.flagSecureEnabled
    }

    fun onAppBackgrounded() {
        backgroundEnteredAtMs = System.currentTimeMillis()
    }

    fun onAppForegrounded() {
        val current = _activeSession.value ?: return
        val timeoutMinutes = current.profile.autoLockMinutes
        if (timeoutMinutes < 0) return
        if (backgroundEnteredAtMs == 0L) return
        val elapsedMs = System.currentTimeMillis() - backgroundEnteredAtMs
        backgroundEnteredAtMs = 0L
        if (timeoutMinutes == 0 || elapsedMs >= timeoutMinutes * 60_000L) {
            lockCurrentSession()
        }
    }

    fun lockCurrentSession() {
        _activeSession.value?.wipe()
        _activeSession.value = null
    }
}
