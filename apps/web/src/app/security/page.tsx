"use client";

import { Key, Lock, Shield, ShieldCheck } from "lucide-react";
import { Navbar } from "@/components/Navbar";
import { Footer } from "@/components/Footer";
import { useWebPreferences } from "@/lib/usePreferences";

export default function SecurityPage() {
  const { lang, theme, toggleLang, toggleTheme } = useWebPreferences();

  const specs = [
    {
      layer: "KEY DERIVATION",
      algo: "PBKDF2WithHmacSHA256 · 210,000 iterations",
      detail:
        lang === "bn"
          ? "মাস্টার পাসওয়ার্ড ও ১৬-বাইট র‍্যান্ডম সল্ট দিয়ে Key Wrapping Key তৈরি হয়। প্লেইনটেক্সট পাসওয়ার্ড কখনোই ডিস্কে লেখা হয় না।"
          : "Derives a 256-bit wrapping key from your master password and 16-byte random salt. Plaintext passwords never touch storage.",
    },
    {
      layer: "ECIES SEALED LOCKED DEPOSITS",
      algo: "ECDH secp256r1 + Ephemeral Keys + AES-256-GCM",
      detail:
        lang === "bn"
          ? "ভল্ট লক অবস্থায় ব্যাকগ্রাউন্ড ওয়ার্কার কেবল পাবলিক কী ব্যবহার করে নতুন ছবি .zdv চাংকে এনক্রিপ্ট ও স্টেজ করে; প্রাইভেট কী আনলক ছাড়া তৈরি হয় না।"
          : "Background worker can encrypt and stage new photos using only your secp256r1 Public Key while locked; private decryption stays impossible until unlocked.",
    },
    {
      layer: "CHUNK, STREAMING & DURESS",
      algo: "AES-256-GCM (ZDV1) · Seekable DataSource · Decoy Sandbox",
      detail:
        lang === "bn"
          ? "প্রতিটি ৩২ MB চাংকে fileId:chunkIndex AAD থাকে — স্ট্রিমিং বা অফলাইন পিন অবস্থায়ও টেম্পারিং ধরা পড়ে। Duress পিন আলাদা আইসোলেটেড ডিকয় ভল্ট খোলে।"
          : "Every 32 MB chunk carries fileId:chunkIndex AAD for seekable Media3 streaming and offline Vault caching. Duress PIN silently unlocks a separate decoy directory.",
    },
    {
      layer: "HARDWARE BIOMETRICS & STEALTH",
      algo: "AndroidKeyStore TEE · Activity Alias Disguise",
      detail:
        lang === "bn"
          ? "হার্ডওয়্যার TEE বায়োমেট্রিক্স ছাড়া বায়োমেট্রিক কী আনলক হয় না। চাইলে লঞ্চার আইকন Quick Notes বা Unit Calc-এ বদলানো যায়।"
          : "Hardware-backed keys require BiometricPrompt authentication. Launcher icon aliases let you disguise ZubroDrive as Notes or Calculator.",
    },
    {
      layer: "RUNTIME HARDENING",
      algo: "FLAG_SECURE · Auto-Lock RAM Zeroing · Persistent SQLite Queue",
      detail:
        lang === "bn"
          ? "ব্যাকগ্রাউন্ডে টাইমার অনুযায়ী RAM-এর সব কী শূন্য করে, এনক্রিপ্টেড নোটস/OCR/কিউ SQLite-এ AES-256-GCM দিয়ে সেভ রাখে।"
          : "Blocks screenshots, wipes memory arrays on lock, encrypts SQLite notes/OCR/transfer checkpoints with metadataKey, and disables Android backups.",
    },
  ];

  return (
    <div className="min-h-screen bg-canvas text-ink">
      <div className="hairline-grid pointer-events-none fixed inset-0 -z-10 opacity-75" />
      <Navbar lang={lang} theme={theme} onToggleLang={toggleLang} onToggleTheme={toggleTheme} />

      <main className="mx-auto max-w-4xl px-5 py-14 space-y-10">
        <div className="space-y-3 border-b border-line pb-8">
          <span className="inline-flex items-center gap-1.5 font-mono text-xs font-semibold text-ink">
            <ShieldCheck className="h-4 w-4" />
            CRYPTOGRAPHIC ARCHITECTURE
          </span>
          <h1 className="font-display text-3xl font-bold text-ink sm:text-4xl">
            {lang === "bn"
              ? "জিরো-লিক নিরাপত্তা ও Duress আর্কিটেকচার"
              : "How ZubroDrive Prevents Data Leaks"}
          </h1>
          <p className="text-sm leading-relaxed text-muted sm:text-base">
            {lang === "bn"
              ? "অন্য কারো হাতে আপনার ফোন বা Telegram চ্যানেল চলে গেলেও যেন কোনো ফাইল, নোট বা সেশন ফাঁস না হয়, তার পূর্ণাঙ্গ আর্কিটেকচার।"
              : "Threat model and encryption primitives protecting local vaults, locked ECIES deposits, notes, and Telegram chunks."}
          </p>
        </div>

        <div className="grid gap-4">
          {specs.map((spec) => (
            <div
              key={spec.layer}
              className="rounded-2xl border border-line bg-surface p-6 space-y-2"
            >
              <div className="flex flex-wrap items-center justify-between gap-2">
                <span className="font-mono text-xs font-bold text-ink">{spec.layer}</span>
                <span className="rounded border border-line bg-canvas px-2.5 py-0.5 font-mono text-xs text-ink">
                  {spec.algo}
                </span>
              </div>
              <p className="text-sm leading-relaxed text-muted">{spec.detail}</p>
            </div>
          ))}
        </div>

        <div className="rounded-2xl border border-line bg-surface p-6 space-y-4">
          <div className="flex items-center gap-2 text-ink">
            <Shield className="h-5 w-5" />
            <h2 className="font-display text-lg font-bold">
              {lang === "bn" ? "থ্রেট মডেল সারাংশ" : "Threat Model Matrix"}
            </h2>
          </div>
          <div className="grid gap-3 sm:grid-cols-3 text-xs">
            <div className="rounded-xl border border-line bg-canvas p-4 space-y-1.5">
              <Lock className="h-4 w-4 text-ink" />
              <p className="font-semibold text-ink">Telegram Channel Compromised</p>
              <p className="text-muted">
                {lang === "bn"
                  ? "শুধু র‍্যান্ডম .zdv বাইনারি দেখা যাবে — ফাইলের নাম, ছবি বা কন্টেন্ট পড়া অসম্ভব।"
                  : "Attacker only sees opaque .zdv ciphertext chunks with no readable filenames or thumbnails."}
              </p>
            </div>
            <div className="rounded-xl border border-line bg-canvas p-4 space-y-1.5">
              <Key className="h-4 w-4 text-ink" />
              <p className="font-semibold text-ink">Phone Forced Unlock / Coercion</p>
              <p className="text-muted">
                {lang === "bn"
                  ? "Duress পিন দিলে নকল ডিকয় ভল্ট খুলবে এবং আসল ডেটা ও সেশন সম্পূর্ণ আড়ালে থাকবে।"
                  : "Entering the optional Duress Password opens a convincing decoy vault while leaving real keys untouched."}
              </p>
            </div>
            <div className="rounded-xl border border-line bg-canvas p-4 space-y-1.5">
              <ShieldCheck className="h-4 w-4 text-ink" />
              <p className="font-semibold text-ink">Website / Server Breach</p>
              <p className="text-muted">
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
