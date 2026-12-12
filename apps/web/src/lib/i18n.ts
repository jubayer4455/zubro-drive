export type Lang = "bn" | "en";
export type WebTheme = "system" | "light" | "dark";

export function useToggleStorageKey() {
  return "zubrodrive_lang";
}

export function useThemeStorageKey() {
  return "zubrodrive_theme";
}

export const copy = {
  bn: {
    brandSub: "PRIVATE TELEGRAM VAULT",
    nav: {
      features: "ফিচার",
      architecture: "নিরাপত্তা",
      guide: "গাইড",
      download: "APK নামান",
      themeLabels: {
        system: "অটো",
        light: "সাদা",
        dark: "কালো",
      },
    },
    hero: {
      eyebrow: "ANDROID APK · ZERO SERVER",
      titlePre: "আপনার ফাইল টেলিগ্রামে,",
      titleAccent: "তালা শুধু আপনার হাতে।",
      lead: "ছবি, ভিডিও ও ডকুমেন্ট AES-256-GCM দিয়ে ফোনেই লক করে আপনার নিজস্ব প্রাইভেট Telegram চ্যানেলে ব্যাকআপ রাখুন।",
      downloadCta: "APK ডাউনলোড করুন",
      guideCta: "ব্যবহার গাইড",
      noticeLine: "ওয়েবসাইট থেকে লগইন করা যায় না — পুরো ভল্ট শুধু আপনার Android অ্যাপে চলে।",
    },
    walkthrough: {
      title: "অ্যাপ প্রিভিউ",
      subtitle: "ক্লিক করে ভেতরের ডিজাইন দেখুন",
      tabs: [
        { id: "accounts", label: "ভল্ট ও রিস্টোর" },
        { id: "telegram", label: "টেলিগ্রাম" },
        { id: "drive", label: "ড্রাইভ" },
        { id: "backup", label: "অটো ব্যাকআপ" },
      ],
    },
    quickSteps: [
      { num: "01", title: "ভল্ট খুলুন বা রিস্টোর করুন", sub: "লোকাল একাউন্ট তৈরি কিংবা আগের ব্যাকআপ ফেরত" },
      { num: "02", title: "নিজের Telegram যুক্ত করুন", sub: "ফোন + OTP দিয়ে নিজস্ব প্রাইভেট চ্যানেল বাইন্ড" },
      { num: "03", title: "এনক্রিপ্টেড ব্যাকআপ ও স্ট্রিম", sub: "প্রতি আপলোডে অটো .zdidx পিন ও Media3 স্ট্রিমিং" },
    ],
    highlights: [
      {
        tag: "AES-256-GCM",
        title: "শূন্য-ফাঁস এনক্রিপশন",
        desc: "ফোনেই লক হয়ে টেলিগ্রামে যায় — চ্যানেলে কেউ ঢুকলেও কিছুই পড়তে পারবে না।",
      },
      {
        tag: "1-TAP RESTORE",
        title: "আনইনস্টল করলেও নিরাপদ",
        desc: "প্রতিটি আপলোডে ক্যাটালগ পিন থাকে; নতুন ফোনে বা রিস্টল করেই সব ফিরে পাবেন।",
      },
      {
        tag: "AUTO · LIGHT · BLACK",
        title: "সিস্টেম থিম ও Duress ভল্ট",
        desc: "ডিভাইসের সাথে অটো লাইট/ডার্ক, ইমার্জেন্সি ডিকয় পিন ও ছদ্মবেশী আইকন।",
      },
      {
        tag: "STREAM · OCR · CLEAN",
        title: "অটো ব্যাকআপ ও স্পেস ক্লিনার",
        desc: "ডাউনলোড ছাড়াই ভিডিও স্ট্রিম, অফলাইন OCR সার্চ ও ফোনের জায়গা খালি করার সুবিধা।",
      },
    ],
    moreLinks: {
      security: "নিরাপত্তা বিস্তারিত",
      guide: "সেটআপ গাইড",
    },
    download: {
      eyebrow: "অফিশিয়াল Android রিলিজ",
      title: "ZubroDrive APK নামান",
      subtitle: "আধুনিক ফোনের জন্য ছোট arm64-v8a বিল্ড বেছে নিন অথবা সব ফোনের জন্য Universal APK।",
      apkButton: "Universal APK",
      checksumToggle: "SHA-256 চেকসাম দেখুন",
      copyBtn: "কপি",
      copiedBtn: "কপি হয়েছে",
      pendingNote: "GitHub রিলিজ প্রকাশিত হলেই এখান থেকে সরাসরি নামানো যাবে।",
      requirements: "Android 8.0+ · বিল্ট-ইন SHA-256 ইন-অ্যাপ আপডেটার",
    },
  },
  en: {
    brandSub: "PRIVATE TELEGRAM VAULT",
    nav: {
      features: "Features",
      architecture: "Security",
      guide: "Guide",
      download: "Get APK",
      themeLabels: {
        system: "Auto",
        light: "Light",
        dark: "Dark",
      },
    },
    hero: {
      eyebrow: "ANDROID APK · ZERO SERVER",
      titlePre: "Stored on Telegram,",
      titleAccent: "locked only to you.",
      lead: "Encrypt photos, videos, PDFs, and notes on-device with AES-256-GCM inside your own Private Telegram Channel.",
      downloadCta: "Download APK",
      guideCta: "Setup Guide",
      noticeLine: "No web login or central server — everything stays strictly inside the Android APK.",
    },
    walkthrough: {
      title: "Inside the App",
      subtitle: "Tap steps to preview",
      tabs: [
        { id: "accounts", label: "Vault & Restore" },
        { id: "telegram", label: "Telegram" },
        { id: "drive", label: "Drive" },
        { id: "backup", label: "Sync" },
      ],
    },
    quickSteps: [
      { num: "01", title: "Create or Restore Vault", sub: "Isolated local keys or instant Telegram restore" },
      { num: "02", title: "Sign Into Your Telegram", sub: "Phone + OTP directly to your Private Channel" },
      { num: "03", title: "Backup & Stream Safely", sub: "Auto-pinned .zdidx recovery + zero-wait streaming" },
    ],
    highlights: [
      {
        tag: "AES-256-GCM",
        title: "Zero-Leak Encryption",
        desc: "Encrypted locally before upload — Telegram only ever holds opaque .zdv chunks.",
      },
      {
        tag: "1-TAP RESTORE",
        title: "Seamless Reinstall",
        desc: "Auto-pinned catalog lets you restore all folders, photos & keys right at login.",
      },
      {
        tag: "AUTO · LIGHT · BLACK",
        title: "Adaptive Theme & Duress",
        desc: "Matches system Light/Dark, OLED Black toggle, Duress decoy PIN & stealth icon.",
      },
      {
        tag: "STREAM · OCR · CLEAN",
        title: "Stream, Search & Free Space",
        desc: "Seekable Media3 playback, local OCR search, offline pins, and gallery cleaner.",
      },
    ],
    moreLinks: {
      security: "Security Architecture",
      guide: "Full Setup Guide",
    },
    download: {
      eyebrow: "OFFICIAL ANDROID RELEASE",
      title: "Download ZubroDrive APK",
      subtitle: "Pick the compact arm64-v8a build for modern devices, or Universal APK for any Android 8.0+ phone.",
      apkButton: "Universal APK",
      checksumToggle: "View SHA-256 Checksums",
      copyBtn: "Copy",
      copiedBtn: "Copied",
      pendingNote: "Direct APK links appear here automatically from GitHub Releases.",
      requirements: "Android 8.0+ · Built-in SHA-256 In-App Updater",
    },
  },
} as const;
