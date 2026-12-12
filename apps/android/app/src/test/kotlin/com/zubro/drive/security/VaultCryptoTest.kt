package com.zubro.drive.security

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import javax.crypto.AEADBadTagException

class VaultCryptoTest {

    @Test
    fun `derived subkeys are domain-separated and deterministic`() {
        val salt = VaultCrypto.randomBytes(16)
        val masterA = VaultCrypto.deriveMasterKey("ZubroSecret!2026".toCharArray(), salt)
        val masterB = VaultCrypto.deriveMasterKey("ZubroSecret!2026".toCharArray(), salt)

        assertArrayEquals(masterA, masterB)

        val metaKey = VaultCrypto.deriveSubKey(masterA, "metadata_v1")
        val fileKey = VaultCrypto.deriveSubKey(masterA, "files_v1")
        val tdKey = VaultCrypto.deriveSubKey(masterA, "tdlib_db_v1")

        assertEquals(32, metaKey.size)
        assertFalse(metaKey.contentEquals(fileKey))
        assertFalse(fileKey.contentEquals(tdKey))
        assertTrue(VaultCrypto.constantTimeEquals(VaultCrypto.computeKeyCheckMac(masterA), VaultCrypto.computeKeyCheckMac(masterB)))
    }

    @Test(expected = AEADBadTagException::class)
    fun `aad tampering breaks decryption`() {
        val key = VaultCrypto.randomBytes(32)
        val encrypted = VaultCrypto.encryptBytes(key, "secret-photo.jpg".toByteArray(), "file:1".toByteArray())
        VaultCrypto.decryptBytes(key, encrypted, "file:2".toByteArray())
    }

    @Test
    fun `stream chunk encryption round-trips large payload cleanly`() {
        val key = VaultCrypto.randomBytes(32)
        val raw = ByteArray(150_000) { (it % 251).toByte() }
        val tmpEnc = File.createTempFile("zubro_test_", ".zdv")
        try {
            val aad = "file123:0".toByteArray()
            val written = VaultCrypto.encryptStreamRangeToFile(
                key = key,
                inputStream = ByteArrayInputStream(raw),
                maxBytes = raw.size.toLong(),
                outputFile = tmpEnc,
                aad = aad
            )
            assertEquals(raw.size.toLong(), written)

            val out = ByteArrayOutputStream()
            VaultCrypto.decryptFileToStream(key, tmpEnc, out, aad)
            assertArrayEquals(raw, out.toByteArray())
            assertNotEquals(0L, tmpEnc.length())
        } finally {
            tmpEnc.delete()
        }
    }
}
