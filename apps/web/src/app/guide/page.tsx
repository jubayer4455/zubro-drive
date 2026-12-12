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
            title: "আইসোলেটেড Vault, Duress ও থিম সেটআপ",
            points: [
              "অ্যাপ খুলে 'Create Isolated Account'-এ যান ও অন্তত ৮ অক্ষরের মাস্টার পাসওয়ার্ড দিন। ডিফল্ট থিম White বা OLED Black থেকে বেছে নিন।",
              "Vault Settings থেকে Fingerprint আনলক, জরুরি নিরাপত্তার জন্য Duress / Decoy Password ও চাইলে Stealth App Icon ('Quick Notes' / 'Unit Calc') চালু করুন।",
            ],
          },
          {
            num: "STEP 03",
            icon: KeyRound,
            title: "Telegram API ও প্রাইভেট চ্যানেল কানেক্ট",
            points: [
              "উপরের ক্লাউড আইকনে চাপুন। আপনার নিজের Telegram app credentials (api_id & api_hash) দিতে my.telegram.org-এ লগইন করে একটি অ্যাপ তৈরি করুন (যদি বিল্টে ইন না থাকে)।",
              "ফোন নম্বর + OTP + 2FA দিয়ে লগইন করে 'Create Private Vault Channel' চাপুন।",
            ],
          },
          {
            num: "STEP 04",
            icon: RefreshCw,
            title: "স্ট্রিমিং, অটো-ব্যাকআপ, স্পেস ক্লিন ও রিকভারি",
            points: [
              "Vault ট্যাব থেকে Camera/WhatsApp ফোল্ডার সিলেক্ট করুন এবং চাইলে ভল্ট লক অবস্থায় ECIES Sealed Backup ও Auto-.zdidx পিন (প্রতি ৫/১০ আপলোড) চালু রাখুন।",
              "ফোনের জায়গা ভরলে Photos বা Settings থেকে 'Free Space' চাপুন — ভেরিফাইড লোকাল কপি মুছে যাবে।",
              "নতুন ফোনে অ্যাপ নামিয়ে Telegram কানেক্ট করে 'Restore Catalog' চাপলেই সব ফাইল, নোট ও কী ফেরত পাবেন।",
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
            title: "Create Vault, Duress PIN & Appearance",
            points: [
              "Tap 'Create Isolated Account' with a unique username and an 8+ character Master Password.",
              "In Vault Settings, enable Biometrics, switch between White Mode / OLED Black, optionally configure a Duress Decoy PIN, or set a Stealth App Icon.",
            ],
          },
          {
            num: "STEP 03",
            icon: KeyRound,
            title: "Connect Telegram (my.telegram.org)",
            points: [
              "Tap the Cloud icon in the top bar. Sign in at my.telegram.org for free api_id & api_hash if not preconfigured in the build.",
              "Verify your phone + OTP + optional 2FA, then tap 'Create Private Vault Channel'.",
            ],
          },
          {
            num: "STEP 04",
            icon: RefreshCw,
            title: "Streaming, Sealed Backups & Space Cleanup",
            points: [
              "Select Camera / WhatsApp folders, toggle ECIES Sealed Staging for locked background backups, and keep Auto-Pin .zdidx enabled.",
              "Tap 'Free Space' in Photos or Settings to reclaim gigabytes after SHA-256 upload confirmation.",
              "On a new device, reconnect Telegram and restore your pinned .zdidx snapshot with your Master Password.",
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
