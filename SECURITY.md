# Security Policy

## Cryptographic Design & Threat Model

ZubroDrive is built around **local-first, zero-knowledge vault isolation**:

1. **No Central User Server:** User vault accounts, master keys, thumbnails, and Telegram sessions live strictly inside app-private storage (`Context.filesDir/vaults/<vaultId>/`) on the user's Android device. The showcase website (`zubrodrive.vercel.app`) never accepts logins, never stores credentials, and never touches user files.
2. **Key Derivation:** Master passwords are never stored in plaintext or reversible form. Keys are derived via `PBKDF2WithHmacSHA256` (210,000 iterations, 16-byte random salt) and verified using an HMAC-SHA256 key-check tag.
3. **Biometric Hardware Wrapping:** Fingerprint/Face unlock uses `AndroidKeyStore` AES-256-GCM hardware-backed keys requiring user authentication prior to cipher use.
4. **End-to-End File & Metadata Encryption:** Every uploaded file chunk, thumbnail, and SQLite metadata payload is encrypted with `AES-256-GCM` using a unique 12-byte random IV and authenticated associated data (AAD) binding vault/file/chunk identity.
5. **TDLib Storage Isolation:** Each vault account initializes TDLib in an isolated directory with a per-vault 32-byte `databaseEncryptionKey` derived via HKDF-SHA256.
6. **Screen & Recents Protection:** `WindowManager.LayoutParams.FLAG_SECURE` is enabled by default to block screenshots, screen recording, and Android recent-apps thumbnail previews.

## Reporting a Vulnerability

If you discover a security issue in ZubroDrive, please open a private security advisory on GitHub or contact the maintainer directly before publishing exploit details.
