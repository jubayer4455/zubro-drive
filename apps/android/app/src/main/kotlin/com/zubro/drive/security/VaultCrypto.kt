package com.zubro.drive.security

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Cryptographic primitives for ZubroDrive.
 *
 * - Key derivation: PBKDF2WithHmacSHA256 (210,000 iterations, 16-byte random salt).
 * - Domain subkey expansion: HMAC-SHA256 HKDF-Expand style key separation.
 * - Authenticated encryption: AES-256-GCM (12-byte random IV + 128-bit tag + optional AAD).
 * - Sealed background deposit: Ephemeral-Static ECDH (secp256r1) + HKDF + AES-256-GCM so background
 *   backup workers can seal new files using only the vault's public key while locked.
 */
object VaultCrypto {

    private const val PBKDF2_ITERATIONS = 210_000
    private const val KEY_BITS = 256
    private const val KEY_BYTES = 32
    private const val GCM_IV_BYTES = 12
    private const val GCM_TAG_BITS = 128
    private const val STREAM_BUFFER_SIZE = 64 * 1024

    private val secureRandom = SecureRandom()

    fun randomBytes(length: Int): ByteArray =
        ByteArray(length).also { secureRandom.nextBytes(it) }

    fun deriveMasterKey(password: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password, salt, PBKDF2_ITERATIONS, KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun computeKeyCheckMac(masterKey: ByteArray): ByteArray =
        hmacSha256(masterKey, "ZUBRODRIVE_KEY_CHECK_V1".toByteArray(Charsets.UTF_8))

    fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean =
        MessageDigest.isEqual(a, b)

    /**
     * Derives domain-separated 256-bit keys (metadata DB, TDLib local DB, file chunk encryption).
     */
    fun deriveSubKey(masterKey: ByteArray, domain: String): ByteArray =
        hmacSha256(masterKey, "ZUBRODRIVE_SUBKEY:$domain".toByteArray(Charsets.UTF_8))

    private fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(data)
    }

    /**
     * Generates a P-256 (secp256r1) EC keypair for write-only sealed background deposits.
     * Returns Pair(publicKeySpkiB64, privateKeyPkcs8B64).
     */
    fun generateDepositKeyPair(): Pair<String, String> {
        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec("secp256r1"), secureRandom)
        val kp = kpg.generateKeyPair()
        return androidBase64Encode(kp.public.encoded) to androidBase64Encode(kp.private.encoded)
    }

    /**
     * Seals [plaintext] under [publicKeySpkiB64] using ephemeral-static ECDH + HKDF-SHA256 + AES-256-GCM.
     * Wire format: [4-byte "ZSC1"][4-byte ephPubLen][ephPubSPKI][AES-GCM(IV + ciphertext + tag)].
     */
    fun sealForDepositPublicKey(
        publicKeySpkiB64: String,
        plaintext: ByteArray,
        aad: ByteArray? = null
    ): ByteArray {
        val kf = KeyFactory.getInstance("EC")
        val recipientPub = kf.generatePublic(X509EncodedKeySpec(androidBase64Decode(publicKeySpkiB64)))

        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec("secp256r1"), secureRandom)
        val ephemeral = kpg.generateKeyPair()

        val ka = KeyAgreement.getInstance("ECDH")
        ka.init(ephemeral.private)
        ka.doPhase(recipientPub, true)
        val sharedSecret = ka.generateSecret()

        val ephPubBytes = ephemeral.public.encoded
        val symKey = hmacSha256(sharedSecret, "ZUBRO_ECIES_V1".toByteArray(Charsets.UTF_8) + ephPubBytes)
        return try {
            val encPayload = encryptBytes(symKey, plaintext, aad)
            ByteBuffer.allocate(4 + 4 + ephPubBytes.size + encPayload.size)
                .put("ZSC1".toByteArray(Charsets.US_ASCII))
                .putInt(ephPubBytes.size)
                .put(ephPubBytes)
                .put(encPayload)
                .array()
        } finally {
            sharedSecret.fill(0)
            symKey.fill(0)
        }
    }

    fun unsealWithDepositPrivateKey(
        privateKeyPkcs8B64: String,
        sealedBytes: ByteArray,
        aad: ByteArray? = null
    ): ByteArray {
        require(sealedBytes.size > 16) { "Corrupt sealed payload" }
        val buf = ByteBuffer.wrap(sealedBytes)
        val magic = ByteArray(4)
        buf.get(magic)
        require(magic.contentEquals("ZSC1".toByteArray(Charsets.US_ASCII))) {
            "Unsupported sealed deposit version"
        }
        val ephLen = buf.int
        require(ephLen in 32..512 && buf.remaining() > ephLen) { "Invalid ephemeral public key length" }
        val ephPubBytes = ByteArray(ephLen)
        buf.get(ephPubBytes)
        val encPayload = ByteArray(buf.remaining())
        buf.get(encPayload)

        val kf = KeyFactory.getInstance("EC")
        val privKey = kf.generatePrivate(PKCS8EncodedKeySpec(androidBase64Decode(privateKeyPkcs8B64)))
        val ephPub = kf.generatePublic(X509EncodedKeySpec(ephPubBytes))

        val ka = KeyAgreement.getInstance("ECDH")
        ka.init(privKey)
        ka.doPhase(ephPub, true)
        val sharedSecret = ka.generateSecret()
        val symKey = hmacSha256(sharedSecret, "ZUBRO_ECIES_V1".toByteArray(Charsets.UTF_8) + ephPubBytes)
        return try {
            decryptBytes(symKey, encPayload, aad)
        } finally {
            sharedSecret.fill(0)
            symKey.fill(0)
        }
    }

    fun encryptBytes(key: ByteArray, plaintext: ByteArray, aad: ByteArray? = null): ByteArray {
        require(key.size == KEY_BYTES) { "Expected 256-bit AES key" }
        val iv = randomBytes(GCM_IV_BYTES)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        if (aad != null && aad.isNotEmpty()) {
            cipher.updateAAD(aad)
        }
        val ciphertext = cipher.doFinal(plaintext)
        return ByteBuffer.allocate(GCM_IV_BYTES + ciphertext.size)
            .put(iv)
            .put(ciphertext)
            .array()
    }

    fun decryptBytes(key: ByteArray, ivAndCiphertext: ByteArray, aad: ByteArray? = null): ByteArray {
        require(key.size == KEY_BYTES) { "Expected 256-bit AES key" }
        require(ivAndCiphertext.size > GCM_IV_BYTES) { "Corrupt ciphertext payload" }
        val iv = ivAndCiphertext.copyOfRange(0, GCM_IV_BYTES)
        val ciphertext = ivAndCiphertext.copyOfRange(GCM_IV_BYTES, ivAndCiphertext.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        if (aad != null && aad.isNotEmpty()) {
            cipher.updateAAD(aad)
        }
        return cipher.doFinal(ciphertext)
    }

    fun encryptString(key: ByteArray, value: String, aad: String? = null): String {
        val encrypted = encryptBytes(
            key = key,
            plaintext = value.toByteArray(Charsets.UTF_8),
            aad = aad?.toByteArray(Charsets.UTF_8)
        )
        return androidBase64Encode(encrypted)
    }

    fun decryptString(key: ByteArray, encoded: String, aad: String? = null): String {
        val bytes = androidBase64Decode(encoded)
        val plain = decryptBytes(
            key = key,
            ivAndCiphertext = bytes,
            aad = aad?.toByteArray(Charsets.UTF_8)
        )
        return String(plain, Charsets.UTF_8)
    }

    /**
     * Encrypts a bounded slice/stream to [outputFile] using AES-256-GCM without buffering the whole file in RAM.
     * Format: [4-byte magic "ZDV1"][12-byte IV][GCM ciphertext + 16-byte tag].
     */
    fun encryptStreamRangeToFile(
        key: ByteArray,
        inputStream: InputStream,
        maxBytes: Long,
        outputFile: File,
        aad: ByteArray
    ): Long {
        require(key.size == KEY_BYTES) { "Expected 256-bit AES key" }
        val iv = randomBytes(GCM_IV_BYTES)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(aad)

        var totalRead = 0L
        val buffer = ByteArray(STREAM_BUFFER_SIZE)
        FileOutputStream(outputFile).use { fos ->
            fos.write("ZDV1".toByteArray(Charsets.US_ASCII))
            fos.write(iv)
            CipherOutputStream(fos, cipher).use { cos ->
                while (totalRead < maxBytes) {
                    val toRead = minOf(buffer.size.toLong(), maxBytes - totalRead).toInt()
                    val read = inputStream.read(buffer, 0, toRead)
                    if (read <= 0) break
                    cos.write(buffer, 0, read)
                    totalRead += read
                }
            }
        }
        return totalRead
    }

    /**
     * Decrypts a ZDV1 encrypted chunk file into [outputStream], verifying GCM authentication tag.
     */
    fun decryptFileToStream(
        key: ByteArray,
        encryptedFile: File,
        outputStream: OutputStream,
        aad: ByteArray
    ) {
        require(key.size == KEY_BYTES) { "Expected 256-bit AES key" }
        val buffer = ByteArray(STREAM_BUFFER_SIZE)
        FileInputStream(encryptedFile).use { fis ->
            val magic = ByteArray(4)
            readFully(fis, magic)
            require(magic.contentEquals("ZDV1".toByteArray(Charsets.US_ASCII))) {
                "Unsupported encrypted chunk format"
            }
            val iv = ByteArray(GCM_IV_BYTES)
            readFully(fis, iv)

            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(aad)

            CipherInputStream(fis, cipher).use { cis ->
                while (true) {
                    val read = cis.read(buffer)
                    if (read <= 0) break
                    outputStream.write(buffer, 0, read)
                }
            }
        }
    }

    fun sha256Hex(inputStream: InputStream): Pair<String, Long> {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(STREAM_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val read = inputStream.read(buffer)
            if (read <= 0) break
            digest.update(buffer, 0, read)
            total += read
        }
        return digest.digest().joinToString("") { "%02x".format(it) } to total
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun readFully(input: InputStream, target: ByteArray) {
        var offset = 0
        while (offset < target.size) {
            val n = input.read(target, offset, target.size - offset)
            if (n <= 0) throw IllegalStateException("Unexpected EOF while reading encrypted header")
            offset += n
        }
    }

    // Pure JVM Base64 so unit tests run cleanly without Android mocks.
    fun androidBase64Encode(bytes: ByteArray): String =
        java.util.Base64.getEncoder().encodeToString(bytes)

    fun androidBase64Decode(value: String): ByteArray =
        java.util.Base64.getDecoder().decode(value)
}
