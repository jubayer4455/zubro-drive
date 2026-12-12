"use client";

import { useEffect, useState } from "react";
import { Key, Lock, Shield, ShieldCheck } from "lucide-react";
import { Navbar } from "@/components/Navbar";
import { Footer } from "@/components/Footer";
import { Lang, useToggleStorageKey } from "@/lib/i18n";

export default function SecurityPage() {
  const storageKey = useToggleStorageKey();
  const [lang, setLang] = useState<Lang>("bn");

  useEffect(() => {
    const saved = window.localStorage.getItem(storageKey);
    if (saved === "bn" || saved === "en") setLang(saved);
  }, [storageKey]);

  const toggleLang = () => {
    const next: Lang = lang === "bn" ? "en" : "bn";
    setLang(next);
    window.localStorage.setItem(storageKey, next);
  };

  const specs = [
    {
      layer: "KEY DERIVATION",
      algo: "PBKDF2WithHmacSHA256 · 210,000 iterations",
      detail:
        lang === "bn"
          ? "মাস্টার পাসওয়ার্ড ও ১৬-বাইট র‍্যান্ডম সল্ট দিয়ে Key Wrapping Key তৈরি হয়। প্লেইনটেক্সট পাসওয়ার্ড কখনোই ডিস্কে লেখা হয় না।"
          : "Derives a 256-bit wrapping key from your master password and 16-byte random salt. Plaintext passwords are never written to storage.",
    },
    {
      layer: "TWO-TIER KEY WRAPPING",
      algo: "Random 256-bit VaultRootKey + HKDF Subkeys",
      detail:
        lang === "bn"
          ? "প্রতিটি ভল্ট একটি র‍্যান্ডম Root Key দিয়ে ফাইল, SQLite মেটাডেটা ও TDLib ডেটাবেস এনক্রিপ্ট করে। পাসওয়ার্ড পরিবর্তন করলেও Telegram-এর ব্যাকআপ অটুট থাকে।"
          : "Separates password wrapping from data encryption keys (metadata_v1, files_v1, tdlib_db_v1), allowing instant password rotation without re-uploading backups.",
    },
    {
      layer: "CHUNK & FILE CIPHER",
      algo: "AES-256-GCM · ZDV1 Streaming Header",
      detail:
        lang === "bn"
          ? "প্রতিটি ৩২ MB চাংকের সাথে আলাদা ১২-বাইট র‍্যান্ডম IV ও fileId:chunkIndex AAD থাকে। ফাইল বদলালে বা টেম্পার করলে ডিক্রিপশন সঙ্গে সঙ্গে ধরা পড়ে।"
          : "Every 32 MB chunk and thumbnail uses a unique 12-byte SecureRandom IV and authenticated associated data (AAD) preventing tampering or chunk reordering.",
    },
    {
      layer: "HARDWARE BIOMETRICS",
      algo: "AndroidKeyStore AES-GCM + BiometricPrompt",
      detail:
        lang === "bn"
          ? "ফিঙ্গারপ্রিন্ট চালু করলে কী Android হার্ডওয়্যার TEE-এর ভেতর লক থাকে — বায়োমেট্রিক যাচাই ছাড়া সাইফার কাজ করে না।"
          : "Hardware-backed keys require BiometricPrompt authentication before decrypting the wrapped VaultRootKey.",
    },
    {
      layer: "UI & RUNTIME HARDENING",
      algo: "FLAG_SECURE · Auto-Lock RAM Zeroing · allowBackup=false",
      detail:
        lang === "bn"
          ? "অ্যাপ ব্যাকগ্রাউন্ডে গেলে টাইমার অনুযায়ী RAM থেকে সব কী শূন্য (zero-wipe) করে দেয়, টেম্প ফাইল মুছে দেয় এবং Android Cloud Backup নিষ্ক্রিয় রাখে।"
          : "Blocks screenshots and recent-apps snapshots, scrubs key ByteArrays in memory on lock, clears decrypted temp cache, and disables Android ADB/Cloud backups.",
    },
  ];

  return (
    <div className="min-h-screen bg-obsidian text-bone">
      <div className="hairline-grid pointer-events-none fixed inset-0 -z-10 opacity-70" />
      <Navbar lang={lang} onToggleLang={toggleLang} />

      <main className="mx-auto max-w-4xl px-5 py-14 space-y-10">
        <div className="space-y-3 border-b border-hairline pb-8">
          <span className="inline-flex items-center gap-1.5 font-mono text-xs text-emerald-400">
            <ShieldCheck className="h-4 w-4" />
            CRYPTOGRAPHIC ARCHITECTURE
          </span>
          <h1 className="font-display text-3xl font-bold text-bone sm:text-4xl">
            {lang === "bn"
              ? "জিরো-লিক নিরাপত্তা কীভাবে নিশ্চিত করা হয়েছে"
              : "How ZubroDrive Prevents Data Leaks"}
          </h1>
          <p className="text-sm leading-relaxed text-ash sm:text-base">
            {lang === "bn"
              ? "অন্য কারো হাতে আপনার ফোন বা Telegram চ্যানেল চলে গেলেও যেন কোনো ফাইল, ফাইলের নাম বা সেশন ফাঁস না হয়, তার পূর্ণাঙ্গ আর্কিটেকচার।"
              : "Threat model and encryption primitives protecting local vaults, metadata catalogs, and Telegram channel blobs."}
          </p>
        </div>

        <div className="grid gap-4">
          {specs.map((spec) => (
            <div
              key={spec.layer}
              className="rounded-2xl border border-hairline bg-slatecard p-6 space-y-2"
            >
              <div className="flex flex-wrap items-center justify-between gap-2">
                <span className="font-mono text-xs text-emerald-400">{spec.layer}</span>
                <span className="rounded border border-hairline bg-slatewell px-2.5 py-0.5 font-mono text-xs text-bone">
                  {spec.algo}
                </span>
              </div>
              <p className="text-sm leading-relaxed text-ash">{spec.detail}</p>
            </div>
          ))}
        </div>

        <div className="rounded-2xl border border-hairline bg-slatecard p-6 space-y-4">
          <div className="flex items-center gap-2 text-bone">
            <Shield className="h-5 w-5 text-emerald-400" />
            <h2 className="font-display text-lg font-bold">
              {lang === "bn" ? "থ্রেট মডেল সারাংশ" : "Threat Model Matrix"}
            </h2>
          </div>
          <div className="grid gap-3 sm:grid-cols-3 text-xs">
            <div className="rounded-xl border border-hairline bg-slatewell p-4 space-y-1.5">
              <Lock className="h-4 w-4 text-emerald-400" />
              <p className="font-semibold text-bone">Telegram Channel Compromised</p>
              <p className="text-ash">
                {lang === "bn"
                  ? "শুধু র‍্যান্ডম .zdv বাইনারি দেখা যাবে — ফাইলের নাম, ছবি বা কন্টেন্ট পড়া অসম্ভব।"
                  : "Attacker only sees opaque .zdv ciphertext chunks with no readable filenames or thumbnails."}
              </p>
            </div>
            <div className="rounded-xl border border-hairline bg-slatewell p-4 space-y-1.5">
              <Key className="h-4 w-4 text-emerald-400" />
              <p className="font-semibold text-bone">Phone Shared Between Users</p>
              <p className="text-ash">
                {lang === "bn"
                  ? "ইউজার A ও ইউজার B-এর ভল্ট ফোল্ডার, SQLite ডেটা ও TDLib কী সম্পূর্ণ আলাদা।"
                  : "Separate UUID storage sandboxes and separate TDLib databaseEncryptionKeys per profile."}
              </p>
            </div>
            <div className="rounded-xl border border-hairline bg-slatewell p-4 space-y-1.5">
              <ShieldCheck className="h-4 w-4 text-emerald-400" />
              <p className="font-semibold text-bone">Website / Server Breach</p>
              <p className="text-ash">
                {lang === "bn"
                  ? "কোনো কেন্দ্রীয় ইউজার সার্ভারই নেই — তাই সার্ভার হ্যাক হয়ে ডেটা লিক হওয়ার সুযোগ শূন্য।"
                  : "There is no backend user database or web portal, eliminating server-side breach risk."}
              </p>
            </div>
          </div>
        </div>
      </main>

      <Footer lang={lang} />
    </div>
  );
}
