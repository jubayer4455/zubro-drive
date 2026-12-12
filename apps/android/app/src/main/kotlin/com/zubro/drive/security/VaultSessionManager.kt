package com.zubro.drive.security

import android.content.Context
import com.zubro.drive.data.auth.VaultProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * Isolated in-memory session for the currently unlocked user vault.
 * Holds derived encryption keys exclusively in RAM and zeroes them upon lock/switch.
 */
class ActiveVaultSession(
    val profile: VaultProfile,
    val vaultRootDir: File,
    masterKey: ByteArray
) {
    private val _masterKey: ByteArray = masterKey.copyOf()
    val metadataKey: ByteArray = VaultCrypto.deriveSubKey(_masterKey, "metadata_v1")
    val fileKey: ByteArray = VaultCrypto.deriveSubKey(_masterKey, "files_v1")
    val tdDbKey: ByteArray = VaultCrypto.deriveSubKey(_masterKey, "tdlib_db_v1")

    val tdlibDir: File = File(vaultRootDir, "tdlib").apply { mkdirs() }
    val thumbsDir: File = File(vaultRootDir, "thumbs").apply { mkdirs() }
    val secureTmpDir: File = File(vaultRootDir, "secure_tmp").apply { mkdirs() }

    fun masterKeyCopy(): ByteArray = _masterKey.copyOf()

    fun wipe() {
        _masterKey.fill(0)
        metadataKey.fill(0)
        fileKey.fill(0)
        tdDbKey.fill(0)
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

    fun openSession(context: Context, profile: VaultProfile, masterKey: ByteArray): ActiveVaultSession {
        lockCurrentSession()
        val vaultRoot = File(context.filesDir, "vaults/${profile.vaultId}").apply { mkdirs() }
        val session = ActiveVaultSession(profile, vaultRoot, masterKey)
        _flagSecure.value = profile.flagSecureEnabled
        _activeSession.value = session
        return session
    }

    fun updateFlagSecure(enabled: Boolean) {
        _flagSecure.value = enabled
    }

    fun refreshProfile(updated: VaultProfile) {
        val current = _activeSession.value ?: return
        if (current.profile.vaultId != updated.vaultId) return
        val copyKey = current.masterKeyCopy()
        val newSession = ActiveVaultSession(updated, current.vaultRootDir, copyKey)
        copyKey.fill(0)
        current.wipe()
        _flagSecure.value = updated.flagSecureEnabled
        _activeSession.value = newSession
    }

    fun onAppBackgrounded() {
        backgroundEnteredAtMs = System.currentTimeMillis()
    }

    fun onAppForegrounded() {
        val current = _activeSession.value ?: return
        val timeoutMinutes = current.profile.autoLockMinutes
        if (timeoutMinutes < 0) return // Never auto-lock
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
