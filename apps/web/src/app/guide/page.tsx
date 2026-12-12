"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { Download, KeyRound, Lock, RefreshCw, ShieldCheck } from "lucide-react";
import { Navbar } from "@/components/Navbar";
import { Footer } from "@/components/Footer";
import { Lang, useToggleStorageKey } from "@/lib/i18n";

export default function GuidePage() {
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

  const steps =
    lang === "bn"
      ? [
          {
            num: "STEP 01",
            icon: Download,
            title: "APK ডাউনলোড ও ইনস্টল",
            points: [
              "হোম পেজ বা /apk থেকে সর্বশেষ ZubroDrive-Android.apk ডাউনলোড করুন।",
              "ডাউনলোডের পর ফাইলটি খুলে 'Install unknown apps' পারমিশন দিন।",
              "চাইলে GitHub Releases পেজের .sha256 ফাইলের সাথে মিলিয়ে হ্যাশ যাচাই করে নিতে পারেন।",
            ],
          },
          {
            num: "STEP 02",
            icon: Lock,
            title: "আলাদা Vault অ্যাকাউন্ট তৈরি",
            points: [
              "অ্যাপ খুলে 'Create Isolated Account'-এ যান ও আপনার নাম, ইউজারনেম এবং অন্তত ৮ অক্ষরের মাস্টার পাসওয়ার্ড দিন।",
              "এই পাসওয়ার্ড দিয়ে আপনার জন্য র‍্যান্ডম 256-bit VaultRootKey এবং আলাদা লোকাল ডিরেক্টরি তৈরি হবে।",
              "ভেতরে ঢুকে Settings থেকে Fingerprint / Biometric আনলক চালু করে নিন।",
            ],
          },
          {
            num: "STEP 03",
            icon: KeyRound,
            title: "Telegram API ও অ্যাকাউন্ট কানেক্ট",
            points: [
              "উপরের ক্লাউড আইকনে চাপুন। আপনার নিজের Telegram app credentials (api_id & api_hash) দিতে my.telegram.org-এ লগইন করে যেকোনো নাম দিয়ে একটি অ্যাপ তৈরি করুন (ফ্রি, ১ মিনিট লাগে)।",
              "api_id ও api_hash বসিয়ে আপনার ফোন নম্বর (+880...) দিন, তারপর Telegram থেকে আসা OTP কোড ও থাকলে 2FA পাসওয়ার্ড দিন।",
              "সফল হলে 'Create Private Vault Channel' চাপুন — আপনার আলাদা প্রাইভেট চ্যানেল তৈরি ও বাইন্ড হয়ে যাবে।",
            ],
          },
          {
            num: "STEP 04",
            icon: RefreshCw,
            title: "অটো-ব্যাকআপ ও নতুন ফোনে রিকভারি",
            points: [
              "Vault (Settings) ট্যাব থেকে Camera, WhatsApp বা Screenshots ফোল্ডার টিক দিয়ে দিন ও Wi-Fi Only চালু রাখুন।",
              "গুরুত্বপূর্ণ: সপ্তাহে বা বড় আপলোডের পর 'Back Up Encrypted Index to Telegram' চাপুন — এতে আপনার ফোল্ডার ম্যাপ এনক্রিপ্টেড অবস্থায় চ্যানেলে পিন হবে।",
              "নতুন ফোনে অ্যাপ নামিয়ে টেলিগ্রাম কানেক্ট করে 'Restore Catalog from Selected Channel' চাপলেই সব ফোল্ডার-ফাইল ফেরত পাবেন।",
            ],
          },
        ]
      : [
          {
            num: "STEP 01",
            icon: Download,
            title: "Download & Install the APK",
            points: [
              "Download ZubroDrive-Android.apk from the home page or /apk.",
              "Open the downloaded APK and allow 'Install unknown apps' on Android.",
              "Optionally compare your downloaded file against the published .sha256 checksum on GitHub Releases.",
            ],
          },
          {
            num: "STEP 02",
            icon: Lock,
            title: "Create Your Isolated Vault Account",
            points: [
              "Open ZubroDrive and tap 'Create Isolated Account' with a unique username and an 8+ character Master Password.",
              "The app generates a random 256-bit VaultRootKey, wraps it with PBKDF2 (210k), and isolates your local directory.",
              "Enable hardware-backed Fingerprint unlock inside Vault Settings for fast access.",
            ],
          },
          {
            num: "STEP 03",
            icon: KeyRound,
            title: "Connect Telegram (my.telegram.org)",
            points: [
              "Tap the Cloud icon in the top bar. Visit my.telegram.org, sign in, open 'API development tools', and copy your free api_id & api_hash.",
              "Enter your phone number with country code, verify the Telegram OTP code, and enter your 2FA password if enabled.",
              "Tap 'Create Private Vault Channel' so backups stay in a dedicated private channel separate from personal chats.",
            ],
          },
          {
            num: "STEP 04",
            icon: RefreshCw,
            title: "Enable Auto-Backup & New Phone Recovery",
            points: [
              "Open the Vault tab, select Camera / Screenshots / WhatsApp folders, and keep Wi-Fi Only toggled on.",
              "After major uploads, tap 'Back Up Encrypted Index to Telegram' to pin an encrypted .zdidx catalog snapshot in your channel.",
              "On a new device, connect the same Telegram account and tap 'Restore Catalog from Selected Channel' with your Master Password.",
            ],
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
            {lang === "bn" ? "ধাপে ধাপে সেটআপ গাইড" : "STEP-BY-STEP SETUP GUIDE"}
          </span>
          <h1 className="font-display text-3xl font-bold text-bone sm:text-4xl">
            {lang === "bn"
              ? "ZubroDrive APK ইনস্টল ও ব্যবহারের সম্পূর্ণ গাইড"
              : "Installing & Configuring ZubroDrive"}
          </h1>
          <p className="text-sm leading-relaxed text-ash sm:text-base">
            {lang === "bn"
              ? "৫ মিনিটের মধ্যে নিজের আইসোলেটেড ভল্ট তৈরি করুন, টেলিগ্রাম যুক্ত করুন এবং নিরাপদে ফাইল ব্যাকআপ শুরু করুন।"
              : "Set up an isolated encrypted vault, bind your private Telegram channel, and protect your catalog recovery key in under 5 minutes."}
          </p>
        </div>

        <div className="space-y-5">
          {steps.map((step) => (
            <section
              key={step.num}
              className="rounded-2xl border border-hairline bg-slatecard p-6 space-y-4"
            >
              <div className="flex items-center gap-3">
                <div className="flex h-10 w-10 items-center justify-center rounded-xl border border-emerald-500/30 bg-emerald-500/10 text-emerald-400">
                  <step.icon className="h-5 w-5" />
                </div>
                <div>
                  <p className="font-mono text-[11px] text-emerald-400">{step.num}</p>
                  <h2 className="font-display text-xl font-bold text-bone">{step.title}</h2>
                </div>
              </div>
              <ul className="space-y-2.5 pl-1 text-sm leading-relaxed text-ash">
                {step.points.map((pt) => (
                  <li key={pt} className="flex items-start gap-2.5">
                    <span className="mt-2 h-1.5 w-1.5 shrink-0 rounded-full bg-emerald-400" />
                    <span>{pt}</span>
                  </li>
                ))}
              </ul>
            </section>
          ))}
        </div>

        <div className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-hairline bg-slatecard p-6">
          <div>
            <p className="font-display text-lg font-bold text-bone">
              {lang === "bn" ? "শুরু করতে প্রস্তুত?" : "Ready to install?"}
            </p>
            <p className="text-sm text-ash">
              {lang === "bn"
                ? "সরাসরি অফিশিয়াল GitHub রিলিজ থেকে APK নামান।"
                : "Download the latest signed Android build directly."}
            </p>
          </div>
          <div className="flex gap-3">
            <Link
              href="/security"
              className="rounded-xl border border-hairline px-4 py-2.5 text-sm font-medium text-bone hover:border-ash/50"
            >
              {lang === "bn" ? "সিকিউরিটি মডেল দেখুন" : "Security Model"}
            </Link>
            <a
              href="/download/ZubroDrive-Android.apk"
              className="inline-flex items-center gap-2 rounded-xl bg-emerald-500 px-4 py-2.5 text-sm font-bold text-obsidian hover:bg-emerald-400"
            >
              <Download className="h-4 w-4" />
              APK
            </a>
          </div>
        </div>
      </main>

      <Footer lang={lang} />
    </div>
  );
}
