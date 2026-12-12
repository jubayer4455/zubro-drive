"use client";

import Link from "next/link";
import { Download, KeyRound, Lock, RefreshCw, ShieldCheck } from "lucide-react";
import { Navbar } from "@/components/Navbar";
import { Footer } from "@/components/Footer";
import { useWebPreferences } from "@/lib/usePreferences";

export default function GuidePage() {
  const { lang, theme, toggleLang, toggleTheme } = useWebPreferences();

  const steps =
    lang === "bn"
      ? [
          {
            num: "STEP 01",
            icon: Download,
            title: "APK ডাউনলোড ও ইনস্টল",
            points: [
              "আধুনিক ৬৪-বিট ফোনের জন্য ছোট ZubroDrive-arm64-v8a.apk অথবা সব ডিভাইসের জন্য ZubroDrive-Android.apk নামান।",
              "ডাউনলোডের পর ফাইলটি খুলে 'Install unknown apps' পারমিশন দিন।",
              "চাইলে .sha256 হ্যাশ মিলিয়ে ফাইল ভেরিফাই করুন (পরবর্তী আপডেটগুলো অ্যাপের ভেতর থেকেই অটো-ভেরিফাই হবে)।",
            ],
          },
          {
            num: "STEP 02",
            icon: Lock,
            title: "আইসোলেটেড Vault, Duress ও অটো থিম",
            points: [
              "নতুন ফোনে বা আনইনস্টলের পর প্রথম স্ক্রিনেই দুইটি অপশন পাবেন: 'Create New Vault' অথবা 'Restore Backup'।",
              "ডিফল্ট থিম ডিভাইসের সাথে অটো ম্যাচ হয় (অথবা ম্যানুয়ালি White / OLED Black বেছে নেওয়া যায়), সাথে Duress পিন ও Stealth আইকন রয়েছে।",
            ],
          },
          {
            num: "STEP 03",
            icon: KeyRound,
            title: "সরাসরি Telegram ফোন ও চ্যানেল কানেক্ট",
            points: [
              "উপরের ক্লাউড আইকনে চাপুন — বিল্ট-ইন API থাকায় সরাসরি নিজের ফোন নম্বর + OTP + 2FA দিয়ে কানেক্ট করতে পারবেন (চাইলে নিজের my.telegram.org API-ও ব্যবহার করা যায়)।",
              "নতুন ব্যাকআপের জন্য 'Create Private Vault Channel' চাপুন, অথবা আগের চ্যানেল সিলেক্ট করলে অটো ব্যাকআপ স্ক্যান হবে।",
            ],
          },
          {
            num: "STEP 04",
            icon: RefreshCw,
            title: "অটো পিন, স্পেস ক্লিন ও রিস্টোর",
            points: [
              "Vault ট্যাব থেকে Camera/WhatsApp ফোল্ডার অন রাখুন। প্রতিটি আপলোড ও পরিবর্তন শেষে অটো এনক্রিপ্টেড .zdidx ক্যাটালগ চ্যানেলে পিন হয়।",
              "ফোনের জায়গা ভরলে 'Free Space' চাপুন, আর নতুন ফোনে অ্যাপ নামিয়ে Restore Backup থেকে সব ফাইল ফেরত আনুন।",
            ],
          },
        ]
      : [
          {
            num: "STEP 01",
            icon: Download,
            title: "Download & Install the Right ABI APK",
            points: [
              "Download ZubroDrive-arm64-v8a.apk for modern phones or Universal ZubroDrive-Android.apk from the home page.",
              "Open the APK and allow 'Install unknown apps' on Android.",
              "Compare the published SHA-256 digest if desired; future updates self-verify via the built-in updater.",
            ],
          },
          {
            num: "STEP 02",
            icon: Lock,
            title: "Create or Restore Vault + Auto Theme",
            points: [
              "On launch, pick either 'Create New Vault' or 'Restore Backup' (to recover an existing Telegram vault cleanly on a new device).",
              "The app defaults to your device's Light/Dark theme (with White & OLED Black overrides), Biometrics, Duress Decoy PIN, and Stealth Icons.",
            ],
          },
          {
            num: "STEP 03",
            icon: KeyRound,
            title: "Connect Your Telegram Account",
            points: [
              "Official builds include preconfigured client API keys, so you can sign in right away using Phone + OTP + optional 2FA (or swap to your own my.telegram.org keys).",
              "Tap 'Create Private Vault Channel', bind Saved Messages, or select an existing backup channel.",
            ],
          },
          {
            num: "STEP 04",
            icon: RefreshCw,
            title: "Auto-Pin Recovery, Streaming & Free Space",
            points: [
              "Auto-backup uploads photos & videos encrypted with AES-256-GCM and auto-pins your .zdidx catalog snapshot after every upload batch.",
              "Tap 'Free Space' anytime to delete verified local gallery duplicates, and restore cleanly from the welcome screen on reinstall.",
            ],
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
            {lang === "bn" ? "ধাপে ধাপে সেটআপ গাইড" : "STEP-BY-STEP SETUP GUIDE"}
          </span>
          <h1 className="font-display text-3xl font-bold text-ink sm:text-4xl">
            {lang === "bn"
              ? "ZubroDrive APK ইনস্টল ও ব্যবহারের সম্পূর্ণ গাইড"
              : "Installing & Configuring ZubroDrive"}
          </h1>
          <p className="text-sm leading-relaxed text-muted sm:text-base">
            {lang === "bn"
              ? "৫ মিনিটের মধ্যে নিজের আইসোলেটেড ভল্ট, টেলিগ্রাম চ্যানেল, Duress পিন এবং অটো-ব্যাকআপ চালু করুন।"
              : "Set up an isolated vault, private Telegram storage, Duress PIN, and auto-sync in under 5 minutes."}
          </p>
        </div>

        <div className="space-y-5">
          {steps.map((step) => (
            <section
              key={step.num}
              className="rounded-2xl border border-line bg-surface p-6 space-y-4"
            >
              <div className="flex items-center gap-3">
                <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-accent text-onaccent">
                  <step.icon className="h-5 w-5" />
                </div>
                <div>
                  <p className="font-mono text-[11px] font-semibold text-muted">{step.num}</p>
                  <h2 className="font-display text-xl font-bold text-ink">{step.title}</h2>
                </div>
              </div>
              <ul className="space-y-2.5 pl-1 text-sm leading-relaxed text-muted">
                {step.points.map((pt) => (
                  <li key={pt} className="flex items-start gap-2.5">
                    <span className="mt-2 h-1.5 w-1.5 shrink-0 rounded-full bg-ink" />
                    <span>{pt}</span>
                  </li>
                ))}
              </ul>
            </section>
          ))}
        </div>

        <div className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-line bg-surface p-6">
          <div>
            <p className="font-display text-lg font-bold text-ink">
              {lang === "bn" ? "শুরু করতে প্রস্তুত?" : "Ready to install?"}
            </p>
            <p className="text-sm text-muted">
              {lang === "bn"
                ? "সরাসরি অফিশিয়াল GitHub রিলিজ থেকে APK নামান।"
                : "Download the latest signed Android build directly."}
            </p>
          </div>
          <div className="flex gap-3">
            <Link
              href="/security"
              className="rounded-xl border border-line bg-canvas px-4 py-2.5 text-sm font-medium text-ink hover:border-ink/40"
            >
              {lang === "bn" ? "সিকিউরিটি মডেল দেখুন" : "Security Model"}
            </Link>
            <a
              href="/download/ZubroDrive-arm64-v8a.apk"
              className="inline-flex items-center gap-2 rounded-xl bg-accent px-4 py-2.5 text-sm font-bold text-onaccent hover:opacity-90"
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
