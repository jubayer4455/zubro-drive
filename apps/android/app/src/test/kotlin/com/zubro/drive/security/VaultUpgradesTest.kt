package com.zubro.drive.security

import com.zubro.drive.data.auth.AppUiPreferences
import com.zubro.drive.data.auth.VaultProfile
import com.zubro.drive.data.db.AppThemeMode
import com.zubro.drive.data.db.EncryptedNote
import com.zubro.drive.data.db.TelegramChunkRef
import com.zubro.drive.data.db.TransferDirection
import com.zubro.drive.data.db.TransferItem
import com.zubro.drive.data.db.TransferStatus
import com.zubro.drive.data.db.VaultFile
import com.zubro.drive.data.db.VaultIndexSnapshot
import com.zubro.drive.engine.ChunkOffsetPlanner
import com.zubro.drive.engine.SemVerComparator
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.crypto.AEADBadTagException

class VaultUpgradesTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `ecies sealed deposit round-trips cleanly using only public key to seal`() {
        val (pubB64, privB64) = VaultCrypto.generateDepositKeyPair()
        val contentKey = VaultCrypto.randomBytes(32)
        val aad = "ZUBRO_DEPOSIT_KEY:file-abc".toByteArray(Charsets.UTF_8)

        val sealed = VaultCrypto.sealForDepositPublicKey(pubB64, contentKey, aad)
        val unsealed = VaultCrypto.unsealWithDepositPrivateKey(privB64, sealed, aad)
        assertArrayEquals(contentKey, unsealed)
    }

    @Test(expected = AEADBadTagException::class)
    fun `ecies sealed deposit rejects modified aad`() {
        val (pubB64, privB64) = VaultCrypto.generateDepositKeyPair()
        val contentKey = VaultCrypto.randomBytes(32)
        val sealed = VaultCrypto.sealForDepositPublicKey(pubB64, contentKey, "ZUBRO_DEPOSIT_KEY:1".toByteArray())
        VaultCrypto.unsealWithDepositPrivateKey(privB64, sealed, "ZUBRO_DEPOSIT_KEY:2".toByteArray())
    }

    @Test
    fun `chunk offset planner maps seeks across 32mb chunks accurately`() {
        val c0 = TelegramChunkRef(chunkIndex = 0, messageId = 10L, plainSizeBytes = 1000L, encryptedSizeBytes = 1032L)
        val c1 = TelegramChunkRef(chunkIndex = 1, messageId = 11L, plainSizeBytes = 1000L, encryptedSizeBytes = 1032L)
        val c2 = TelegramChunkRef(chunkIndex = 2, messageId = 12L, plainSizeBytes = 500L, encryptedSizeBytes = 532L)
        val chunks = listOf(c0, c1, c2)

        val s0 = ChunkOffsetPlanner.locatePosition(chunks, 0L)
        assertNotNull(s0)
        assertEquals(0, s0!!.chunk.chunkIndex)
        assertEquals(0L, s0.offsetInChunk)
        assertEquals(1000L, s0.bytesAvailableInChunk)

        val s1 = ChunkOffsetPlanner.locatePosition(chunks, 1250L)
        assertNotNull(s1)
        assertEquals(1, s1!!.chunk.chunkIndex)
        assertEquals(250L, s1.offsetInChunk)
        assertEquals(750L, s1.bytesAvailableInChunk)

        val s2 = ChunkOffsetPlanner.locatePosition(chunks, 2400L)
        assertNotNull(s2)
        assertEquals(2, s2!!.chunk.chunkIndex)
        assertEquals(400L, s2.offsetInChunk)
        assertEquals(100L, s2.bytesAvailableInChunk)

        assertNull(ChunkOffsetPlanner.locatePosition(chunks, 2500L))
    }

    @Test
    fun `semver comparator handles multi-segment tags cleanly`() {
        assertTrue(SemVerComparator.isNewer("v1.0.5", "1.0.4"))
        assertTrue(SemVerComparator.isNewer("1.1.0", "1.0.99"))
        assertTrue(SemVerComparator.isNewer("v1.0.10", "1.0.9"))
        assertFalse(SemVerComparator.isNewer("v1.0.4", "1.0.4"))
        assertFalse(SemVerComparator.isNewer("1.0.3", "1.0.4"))
    }

    @Test
    fun `persistent transfer item and v2 snapshot with notes serialize cleanly`() {
        val transfer = TransferItem(
            id = "tx1",
            direction = TransferDirection.UPLOAD,
            fileName = "holiday_4k.mp4",
            mimeType = "video/mp4",
            totalBytes = 70_000_000L,
            processedBytes = 33_554_432L,
            currentChunk = 2,
            totalChunks = 3,
            status = TransferStatus.PAUSED,
            fileId = "file-99",
            completedChunks = listOf(
                TelegramChunkRef(0, 501L, "r1", 33_554_432L, 33_554_464L)
            )
        )
        val decodedTx = json.decodeFromString<TransferItem>(json.encodeToString(transfer))
        assertEquals(1, decodedTx.completedChunks.size)
        assertEquals(TransferStatus.PAUSED, decodedTx.status)

        val snapshot = VaultIndexSnapshot(
            vaultUsername = "jubayer",
            vaultDisplayName = "Jubayer",
            vaultChatId = -1001L,
            vaultChatTitle = "Private",
            folders = emptyList(),
            files = listOf(
                VaultFile(
                    id = "f1",
                    name = "nid_scan.pdf",
                    mimeType = "application/pdf",
                    sizeBytes = 1024L,
                    sha256 = "abc",
                    telegramChatId = -1001L,
                    keepOffline = true,
                    ocrText = "NATIONAL ID CARD"
                )
            ),
            notes = listOf(EncryptedNote(id = "n1", title = "PIN", content = "8899", isPinned = true)),
            backupBuckets = emptyList()
        )
        val decodedSnap = json.decodeFromString<VaultIndexSnapshot>(json.encodeToString(snapshot))
        assertEquals(1, decodedSnap.notes.size)
        assertTrue(decodedSnap.files.first().keepOffline)
        assertEquals("NATIONAL ID CARD", decodedSnap.files.first().ocrText)
    }

    @Test
    fun `defaults use system theme, auto-pin every upload, and custom tdlib key unwraps cleanly`() {
        assertEquals(AppThemeMode.SYSTEM, AppUiPreferences().themeMode)

        val rootKey = VaultCrypto.randomBytes(32)
        val metaKey = VaultCrypto.deriveSubKey(rootKey, "metadata_v1")
        val customTdKey = VaultCrypto.randomBytes(32)
        val vaultId = "vault-restore-1"
        val wrappedTd = VaultCrypto.encryptBytes(
            key = metaKey,
            plaintext = customTdKey,
            aad = "ZUBRO_CUSTOM_TDKEY:$vaultId".toByteArray(Charsets.UTF_8)
        )
        val profile = VaultProfile(
            vaultId = vaultId,
            username = "restored_user",
            displayName = "Restored",
            saltB64 = "c2FsdA==",
            wrappedRootKeyByPasswordB64 = "d3Jr",
            keyCheckMacB64 = "bWFj",
            customTdDbKeyWrappedB64 = VaultCrypto.androidBase64Encode(wrappedTd)
        )
        assertEquals(1, profile.autoIndexPinEveryN)

        val tmpDir = File(System.getProperty("java.io.tmpdir"), "zubro_test_$vaultId")
        val session = ActiveVaultSession(profile, tmpDir, rootKey)
        try {
            assertArrayEquals(customTdKey, session.tdDbKey)
        } finally {
            session.wipe()
            tmpDir.deleteRecursively()
        }
    }

    @Test
    fun `recovery code wrapping round-trips root key and inlineThumbsB64 persists in snapshot`() {
        val code = com.zubro.drive.data.auth.VaultAccountRegistry.generateRecoveryKeyCode()
        assertTrue(code.startsWith("ZBR-"))
        val normalized = com.zubro.drive.data.auth.VaultAccountRegistry.normalizeRecoveryCode(" ${code.lowercase()} ")
        assertFalse(normalized.contains("-"))
        assertFalse(normalized.contains(" "))
        assertTrue(normalized.length >= 16)

        val rootKey = VaultCrypto.randomBytes(32)
        val vaultId = "vault-rec-1"
        val (rSaltB64, wrappedB64) = com.zubro.drive.data.auth.VaultAccountRegistry.wrapRootKeyWithRecoveryCode(
            aadVaultId = vaultId,
            rootKey = rootKey,
            recoveryCode = code
        )
        val unwrapped = com.zubro.drive.data.auth.VaultAccountRegistry.unwrapRootKeyWithRecoveryCode(
            vaultId = vaultId,
            recoverySaltB64 = rSaltB64,
            wrappedRootKeyB64 = wrappedB64,
            recoveryCode = " ${code.lowercase().replace("-", " ")} "
        )
        assertArrayEquals(rootKey, unwrapped)

        var wrongFailed = false
        try {
            com.zubro.drive.data.auth.VaultAccountRegistry.unwrapRootKeyWithRecoveryCode(
                vaultId = vaultId,
                recoverySaltB64 = rSaltB64,
                wrappedRootKeyB64 = wrappedB64,
                recoveryCode = "ZBR-AAAA-BBBB-CCCC-DDDD-EEEE"
            )
        } catch (e: Exception) {
            if (e is SecurityException || e is java.security.GeneralSecurityException) {
                wrongFailed = true
            } else {
                throw e
            }
        }
        assertTrue(wrongFailed)

        val snapshot = VaultIndexSnapshot(
            vaultUsername = "jubayer",
            vaultDisplayName = "Jubayer",
            vaultChatId = -1001L,
            vaultChatTitle = "Private",
            folders = emptyList(),
            files = emptyList(),
            backupBuckets = emptyList(),
            inlineThumbsB64 = mapOf("file-1" to "YWJj")
        )
        val encoded = json.encodeToString(snapshot)
        val decoded = json.decodeFromString<VaultIndexSnapshot>(encoded)
        assertEquals("YWJj", decoded.inlineThumbsB64["file-1"])
    }
}
