package com.zubro.drive.security

import com.zubro.drive.data.db.TelegramChunkRef
import com.zubro.drive.data.db.VaultFile
import com.zubro.drive.data.db.VaultFolder
import com.zubro.drive.data.db.VaultIndexSnapshot
import com.zubro.drive.engine.EncryptedRecoveryEnvelope
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

class VaultKeyringAndRecoveryTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `two-tier key wrapping preserves root key across password rotation`() {
        val originalPw = "OldVaultPass!2026".toCharArray()
        val newPw = "RotatedVaultPass!2027".toCharArray()

        val rootKey = VaultCrypto.randomBytes(32)
        val salt1 = VaultCrypto.randomBytes(16)
        val pwk1 = VaultCrypto.deriveMasterKey(originalPw, salt1)
        val wrapped1 = VaultCrypto.encryptBytes(pwk1, rootKey, "ZUBRO_VRK:v1".toByteArray())

        // Rotate password
        val unwrapped1 = VaultCrypto.decryptBytes(pwk1, wrapped1, "ZUBRO_VRK:v1".toByteArray())
        val salt2 = VaultCrypto.randomBytes(16)
        val pwk2 = VaultCrypto.deriveMasterKey(newPw, salt2)
        val wrapped2 = VaultCrypto.encryptBytes(pwk2, unwrapped1, "ZUBRO_VRK:v1".toByteArray())

        val unwrapped2 = VaultCrypto.decryptBytes(pwk2, wrapped2, "ZUBRO_VRK:v1".toByteArray())
        assertArrayEquals(rootKey, unwrapped2)

        val fileKeyBefore = VaultCrypto.deriveSubKey(rootKey, "files_v1")
        val fileKeyAfter = VaultCrypto.deriveSubKey(unwrapped2, "files_v1")
        assertArrayEquals(fileKeyBefore, fileKeyAfter)
    }

    @Test(expected = SecurityException::class)
    fun `wrong recovery password fails envelope unwrap`() {
        val rootKey = VaultCrypto.randomBytes(32)
        val salt = VaultCrypto.randomBytes(16)
        val pwk = VaultCrypto.deriveMasterKey("RightRecoveryPass1!".toCharArray(), salt)
        val wrappedVrk = VaultCrypto.encryptBytes(pwk, rootKey, "ZUBRO_RECOVERY_VRK".toByteArray())

        val snapshot = VaultIndexSnapshot(
            vaultUsername = "jubayer",
            vaultDisplayName = "Jubayer",
            vaultChatId = -100123456L,
            vaultChatTitle = "ZubroDrive Vault",
            folders = listOf(VaultFolder(id = "f1", name = "Docs")),
            files = listOf(
                VaultFile(
                    id = "file1",
                    folderId = "f1",
                    name = "nid.pdf",
                    mimeType = "application/pdf",
                    sizeBytes = 2048,
                    sha256 = "abc123",
                    telegramChatId = -100123456L,
                    chunks = listOf(TelegramChunkRef(0, 99L, "u1", 2048, 2080))
                )
            ),
            backupBuckets = emptyList(),
            sourceFileKeyFingerprint = "deadbeef12345678"
        )

        val compressed = ByteArrayOutputStream().use { bos ->
            GZIPOutputStream(bos).use { gz -> gz.write(json.encodeToString(snapshot).toByteArray()) }
            bos.toByteArray()
        }
        val encSnap = VaultCrypto.encryptBytes(rootKey, compressed, "ZUBRO_RECOVERY_SNAPSHOT".toByteArray())
        val env = EncryptedRecoveryEnvelope(
            saltB64 = VaultCrypto.androidBase64Encode(salt),
            wrappedRootKeyB64 = VaultCrypto.androidBase64Encode(wrappedVrk),
            encryptedSnapshotB64 = VaultCrypto.androidBase64Encode(encSnap)
        )

        val wrongKey = VaultCrypto.deriveMasterKey("WrongPass999!".toCharArray(), VaultCrypto.androidBase64Decode(env.saltB64))
        try {
            VaultCrypto.decryptBytes(
                wrongKey,
                VaultCrypto.androidBase64Decode(env.wrappedRootKeyB64),
                "ZUBRO_RECOVERY_VRK".toByteArray()
            )
        } catch (_: Exception) {
            throw SecurityException("Rejected wrong recovery password")
        }
    }

    @Test
    fun `keyring isolates imported file subkeys cleanly`() {
        val rootA = VaultCrypto.randomBytes(32)
        val rootB = VaultCrypto.randomBytes(32)

        val fileKeyA = VaultCrypto.deriveSubKey(rootA, "files_v1")
        val fileKeyB = VaultCrypto.deriveSubKey(rootB, "files_v1")
        val metaKeyB = VaultCrypto.deriveSubKey(rootB, "metadata_v1")

        val keyIdA = VaultCrypto.sha256Hex(fileKeyA).take(16)
        val keyIdB = VaultCrypto.sha256Hex(fileKeyB).take(16)
        assertNotEquals(keyIdA, keyIdB)

        // Wrap key A inside vault B's metadata key
        val wrappedA = VaultCrypto.encryptBytes(metaKeyB, fileKeyA, "ZUBRO_IMPORTED_FK:$keyIdA".toByteArray())
        val unwrappedA = VaultCrypto.decryptBytes(metaKeyB, wrappedA, "ZUBRO_IMPORTED_FK:$keyIdA".toByteArray())
        assertArrayEquals(fileKeyA, unwrappedA)

        // Verify GZIP snapshot roundtrip works
        val raw = "zubro-snapshot-ok".toByteArray()
        val gzBytes = ByteArrayOutputStream().use { bos ->
            GZIPOutputStream(bos).use { it.write(raw) }
            bos.toByteArray()
        }
        val restored = GZIPInputStream(ByteArrayInputStream(gzBytes)).use { it.readBytes() }
        assertEquals("zubro-snapshot-ok", restored.toString(Charsets.UTF_8))
    }
}
