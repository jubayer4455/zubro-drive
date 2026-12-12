<div align="center">

# জুব্রো ড্রাইভ · ZubroDrive

**Encrypted Personal Cloud Backup Powered by Your Own Telegram Vault**

[![Build Android APK](https://github.com/jubayer4455/zubro-drive/actions/workflows/build.yml/badge.svg)](https://github.com/jubayer4455/zubro-drive/actions)
[![License: MIT](https://img.shields.io/badge/License-MIT-16a34a.svg)](LICENSE)

🌐 [Website & Guide](https://zubrodrive.vercel.app) · ⬇️ [Download Latest APK](https://github.com/jubayer4455/zubro-drive/releases/latest) · 🔒 [Security Model](SECURITY.md)

</div>

---

## Architecture Overview

ZubroDrive separates public distribution from private storage:

- **Website (`apps/web`):** Informational showcase, setup guide, cryptographic breakdown, and GitHub Release APK downloader (`zubrodrive.vercel.app`). **Users cannot sign in or access files from the web** — the browser never touches your files or Telegram credentials.
- **Android App (`apps/android`):** Native Kotlin + Jetpack Compose + TDLib application supporting isolated multi-user vaults, Telegram OTP/2FA login, AES-256-GCM chunk encryption, lossless photo/document backup, WorkManager background sync, Media3 video/audio playback, and encrypted Telegram index recovery.

## Repository Layout

```text
zubro-drive/
├── apps/
│   ├── android/        # Native Kotlin + Jetpack Compose + TDLib Android APK
│   └── web/            # Next.js showcase, setup guide & APK release portal
├── .github/workflows/  # CI: Web build check + Android tests + Signed Release APK
├── SECURITY.md         # Threat model & cryptographic architecture
└── vercel.json         # Vercel deployment configuration
```

## Key Features (Android APK)

- **Isolated Multi-Account Vaults:** Create multiple separate accounts on one device, each with its own encrypted metadata DB, TDLib session directory, and `PBKDF2WithHmacSHA256` master key + optional `BiometricPrompt` TEE unlock.
- **Direct Telegram Connection (`TDLib`):** Connect your own Telegram account via phone number, SMS/app OTP, and 2FA password — then bind a Private Vault Channel or Saved Messages.
- **Lossless + Zero-Knowledge Encryption:** Photos, videos, and documents are encrypted client-side (`AES-256-GCM`) and uploaded as lossless Telegram Documents with 32 MB chunking, SHA-256 deduplication, pause/resume, and automatic `FLOOD_WAIT` backoff.
- **Full Drive Experience:** Folders & subfolders, date-grouped Photos timeline, encrypted local WebP thumbnails, built-in zoomable Image Viewer & Media3 ExoPlayer, Starred, Search, Trash (with remote Telegram message deletion), Share-to-ZubroDrive intent receiver, Background Auto-Backup (`WorkManager`), and 1-tap Pinned Vault Index Backup/Restore.
