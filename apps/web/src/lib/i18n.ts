export type Lang = "bn" | "en";
export type WebTheme = "light" | "dark";

export function useToggleStorageKey() {
  return "zubrodrive_lang";
}

export function useThemeStorageKey() {
  return "zubrodrive_theme";
}

export const copy = {
  bn: {
    brandSub: "ZUBRO VAULT ECOSYSTEM",
    nav: {
      features: "ফিচার",
      architecture: "নিরাপত্তা",
      guide: "সেটআপ গাইড",
      download: "APK নামান",
      noWebBadge: "কেবল Android APK · ওয়েবে লগইন নেই",
    },
    hero: {
      eyebrow: "ওপেন সোর্স · জিরো-নলেজ · সাদা-কালো মিনিমাল UX",
      titlePre: "আপনার ফাইল থাকবে টেলিগ্রামে,",
      titleAccent: "নিয়ন্ত্রণ থাকবে শুধু আপনার হাতে।",
      lead: "ZubroDrive আপনার ফোনের ছবি, ভিডিও, PDF ও নোটস AES-256-GCM দিয়ে লক করে আপনার নিজস্ব প্রাইভেট Telegram চ্যানেলে ব্যাকআপ রাখে। ব্রাউজারে লগইন করার কোনো ব্যবস্থা নেই — পুরো ভল্ট চলে শুধু আপনার ফোনের APK-তে।",
      downloadCta: "ZubroDrive APK নামান",
      guideCta: "সেটআপ গাইড",
      githubCta: "GitHub সোর্স",
      noticeTitle: "ওয়েবসাইট থেকে অ্যাপে ঢোকা যাবে না",
      noticeBody:
        "নিরাপত্তার স্বার্থে এই ওয়েবসাইটে কোনো লগইন বা ফাইল রিডার নেই। ফাইল, এনক্রিপশন কী ও Telegram সেশন শুধু আপনার Android ফোনেই থাকে।",
    },
    walkthrough: {
      title: "অ্যাপের ভেতরের ডিজাইন (White & Black)",
      subtitle: "ডাউনলোডের আগে ৪টি ধাপ ক্লিক করে দেখুন:",
      tabs: [
        { id: "accounts", label: "১. ভল্ট ও Duress" },
        { id: "telegram", label: "২. TG কানেক্ট" },
        { id: "drive", label: "৩. ড্রাইভ ও নোটস" },
        { id: "backup", label: "৪. সিংক ও স্পেস" },
      ],
    },
    pipeline: {
      eyebrow: "ডেটা পাইপলাইন",
      title: "একটি বাইটও এনক্রিপ্ট না হয়ে ফোন থেকে বের হয় না",
      steps: [
        {
          step: "01",
          name: "SHA-256 ও অন-ডিভাইস OCR",
          desc: "আগে থেকেই একই ফাইল থাকলে ডুপ্লিকেট এড়ায় এবং রসিদ/ডকুমেন্টের লেখা অফলাইনে ইনডেক্স করে রাখে।",
        },
        {
          step: "02",
          name: "32 MB চাংক + AES-256-GCM",
          desc: "বড় ফাইল ৩২ MB খণ্ডে ভাগ হয়ে র‍্যান্ডম ১২-বাইট IV সহ এনক্রিপ্ট হয়; SQLite-এ চাংক প্রোগ্রেস সেভ থাকে।",
        },
        {
          step: "03",
          name: "Foreground Service + স্ট্রিমিং",
          desc: "স্ক্রিন অফ থাকলেও ব্যাকগ্রাউন্ডে আপলোড চলে এবং Media3 প্লেয়ারে অপেক্ষা ছাড়াই ভিডিও স্ট্রিম হয়।",
        },
        {
          step: "04",
          name: "ECIES Sealed Deposit ও পিন",
          desc: "ভল্ট লক অবস্থায় শুধু Public Key দিয়ে ব্যাকআপ স্টেজ হয় ও প্রতি ৫ আপলোডে অটো .zdidx পিন হয়।",
        },
      ],
    },
    features: {
      eyebrow: "সম্পূর্ণ ফিচার",
      title: "সাদা ও কালো মিনিমাল ডিজাইনে প্রো-গ্রেড প্রাইভেসি",
      items: [
        {
          tag: "WHITE / OLED BLACK + STEALTH",
          title: "সাদা-কালো ক্লিন থিম ও আইকন ছদ্মবেশ",
          desc: "ডিফল্ট পরিচ্ছন্ন White মোড অথবা এক ট্যাপে OLED Black। চাইলে হোম-স্ক্রিনে অ্যাপের নাম/আইকন 'Quick Notes' বা 'Unit Calc'-এ বদলে রাখা যায়।",
        },
        {
          tag: "DURESS / DECOY VAULT",
          title: "ইমারজেন্সি Duress পিন ও নকল ভল্ট",
          desc: "কেউ জোর করে পাসওয়ার্ড চাইলেও আলাদা Duress পাসওয়ার্ড দিলে আসল ফাইল লুকিয়ে পরিষ্কার একটি ডামি ভল্ট ওপেন হবে।",
        },
        {
          tag: "ZERO-WAIT STREAM + PDF + NOTES",
          title: "Media3 স্ট্রিমিং, PDF ও এনক্রিপ্টেড নোটস",
          desc: "পুরো ভিডিও নামা পর্যন্ত অপেক্ষা না করেই প্লে/স্ক্রাব করুন, বিল্ট-ইন রেন্ডারারে PDF পড়ুন এবং গোপন নোটস এনক্রিপ্টেড অবস্থায় রাখুন।",
        },
        {
          tag: "OFFLINE PIN + .ZDPACK SHARE",
          title: "Keep Offline ও .zdpack শেয়ার প্যাক",
          desc: "জরুরি NID/পাসপোর্ট ইন্টারনেট ছাড়াই দেখার জন্য এনক্রিপ্টেড অবস্থায় ফোনে পিন করুন এবং পাসওয়ার্ড-লকড .zdpack ফাইলে ফাইল শেয়ার করুন।",
        },
        {
          tag: "RESUMABLE FGS + ECIES LOCKED SYNC",
          title: "রিজিউমেবল কিউ ও লকড ব্যাকআপ",
          desc: "অ্যাপ রিস্টার্ট বা নেট কাটলেও মাঝের চাংক থেকেই আপলোড শুরু হয়। ভল্ট লক থাকলে কেবল ECIES Public Key দিয়ে ছবি স্টেজ হয়।",
        },
        {
          tag: "FREE SPACE + IN-APP UPDATER",
          title: "এক-ট্যাপ স্পেস ক্লিনার ও অটো-আপডেটার",
          desc: "Telegram-এ ভেরিফাইড ছবিগুলোর লোকাল কপি ডিলিট করে ফোনের মেমরি খালি করুন, আর অ্যাপ থেকেই SHA-256 ভেরিফাইড আপডেট ইনস্টল করুন।",
        },
      ],
    },
    comparison: {
      eyebrow: "তুলনামূলক পার্থক্য",
      title: "কেন সাধারণ ক্লাউড ড্রাইভের চেয়ে আলাদা",
      headers: ["বৈশিষ্ট্য", "ZubroDrive APK", "Google Drive", "Telegram Saved Messages"],
      rows: [
        ["স্টোরেজ ক্যাপ", "Telegram আনলিমিটেড (ফাইল প্রতি ২–৪ GB)", "ফ্রি ১৫ GB (তারপর মাসিক ফি)", "আনলিমিটেড (ফাইল প্রতি ২–৪ GB)"],
        ["এনক্রিপশন + Duress", "AES-256-GCM + ECIES + Decoy", "না (সার্ভার কী ধরে রাখে)", "না (সাধারণ ক্লাউড চ্যাট)"],
        ["স্ট্রিমিং + OCR + নোটস", "হ্যাঁ · Chunk Seek + Offline OCR", "আংশিক", "নেই"],
        ["অরিজিনাল ফটো ও স্পেস ক্লিন", "লসলেস + ১-ট্যাপ গ্যালারি ক্লিনার", "কোটাসহ", "Photo পাঠালে কম্প্রেস হয়"],
        ["মাল্টি-ভল্ট আইসোলেশন", "সম্পূর্ণ আলাদা DB, কী ও থিম", "অ্যাকাউন্ট সুইচ", "সেশন মিক্স হওয়ার ঝুঁকি"],
      ],
    },
    download: {
      eyebrow: "অফিশিয়াল রিলিজ ও ABI ডাউনলোড",
      title: "ZubroDrive Android APK নামান",
      subtitle:
        "GitHub Actions থেকে বিল্ড করা APK। আধুনিক ৬৪-বিট ফোনের জন্য ছোট arm64-v8a বিল্ড অথবা সব ডিভাইসের জন্য Universal APK বেছে নিন।",
      apkButton: "ZubroDrive APK ডাউনলোড",
      checksumLabel: "SHA-256 চেকসাম",
      copyBtn: "কপি করুন",
      copiedBtn: "কপি হয়েছে",
      pendingNote:
        "প্রথম GitHub Release তৈরি হওয়া মাত্র সরাসরি APK নামা শুরু হবে — আপনি GitHub Actions থেকেও বিল্ড দেখতে পারবেন।",
      requirements: "Android 8.0 (API 26)+ · Universal / arm64-v8a / armeabi-v7a · In-App SHA-256 Updater",
    },
    faq: {
      eyebrow: "সাধারণ প্রশ্ন",
      title: "ব্যবহারের আগে যা জানা প্রয়োজন",
      items: [
        {
          q: "ওয়েবসাইট থেকে কি আমার ফাইল দেখা বা অ্যাকাউন্টে লগইন করা যাবে?",
          a: "না। ZubroDrive ওয়েবসাইটে কোনো লগইন, ডেটাবেস বা ফাইল রিডার নেই। সব চাবি ও সেশন শুধু আপনার Android ফোনে থাকে।",
        },
        {
          q: "কেউ জোর করে ভল্ট খুলতে বললে কীভাবে নিরাপদ থাকব?",
          a: "Vault Settings থেকে Duress Password সেট করে রাখুন। লগইনে ওই Duress পিন দিলে আসল ফোল্ডার না খুলে নিরীহ নোটসহ একটি নকল ভল্ট খুলবে।",
        },
        {
          q: "ভল্ট লক থাকলে কি নতুন ছবি চুরি হওয়ার সুযোগ ছাড়াই ব্যাকআপ হবে?",
          a: "হ্যাঁ। ECIES Sealed Deposit চালু থাকলে ব্যাকগ্রাউন্ড ওয়ার্কার কেবল আপনার Public Key দিয়ে ছবি লক করে রাখে; আসল Private Key থাকে শুধু আপনি আনলক করলে।",
        },
        {
          q: "কোন APK ফাইলটি আমার ফোনের জন্য ডাউনলোড করব?",
          a: "বেশিরভাগ আধুনিক Android ফোনের জন্য ZubroDrive-arm64-v8a.apk (কম সাইজ) সবচেয়ে ভালো। নিশ্চিত না হলে Universal ZubroDrive-Android.apk নামান।",
        },
        {
          q: "নতুন ফোনে কীভাবে পুরোনো সব ফোল্ডার, নোট ও কী ফেরত পাব?",
          a: "প্রতি ৫/১০ আপলোডে অটো .zdidx প্রাইভেট চ্যানেলে পিন হয় (অথবা অফলাইনে Export .zdidx করুন)। নতুন ফোনে Telegram কানেক্ট করে Restore চাপলেই সব ফিরে আসবে।",
        },
      ],
    },
  },
  en: {
    brandSub: "ZUBRO VAULT ECOSYSTEM",
    nav: {
      features: "Features",
      architecture: "Security",
      guide: "Setup Guide",
      download: "Download APK",
      noWebBadge: "Android APK Only · No Web Login",
    },
    hero: {
      eyebrow: "OPEN SOURCE · ZERO-KNOWLEDGE · WHITE & BLACK UX",
      titlePre: "Stored on your Telegram,",
      titleAccent: "readable only on your phone.",
      lead: "ZubroDrive seals your photos, videos, PDFs, and encrypted notes with AES-256-GCM inside your own Private Telegram Channel. Browser login is strictly omitted — everything runs offline-first inside the Android APK.",
      downloadCta: "Download ZubroDrive APK",
      guideCta: "Setup Guide",
      githubCta: "GitHub Source",
      noticeTitle: "No Browser Login or Web Portal",
      noticeBody:
        "This website showcases capabilities, security architecture, and signed APK releases. Your Master Key, Telegram session, and files never touch any web server.",
    },
    walkthrough: {
      title: "Inside the App (White & Black)",
      subtitle: "Inspect the 4 core screens before downloading:",
      tabs: [
        { id: "accounts", label: "1. Vault & Duress" },
        { id: "telegram", label: "2. TG Connect" },
        { id: "drive", label: "3. Drive & Notes" },
        { id: "backup", label: "4. Sync & Cleaner" },
      ],
    },
    pipeline: {
      eyebrow: "DATA PIPELINE",
      title: "Nothing leaves your device unencrypted",
      steps: [
        {
          step: "01",
          name: "SHA-256 Dedupe & On-Device OCR",
          desc: "Deduplicates uploads before encryption and indexes text inside documents/images locally for instant encrypted search.",
        },
        {
          step: "02",
          name: "32 MB Chunking + Persistent Queue",
          desc: "Splits large backups into 32 MB AES-256-GCM chunks while saving progress to SQLite for exact chunk-level resume.",
        },
        {
          step: "03",
          name: "Foreground Service & Zero-Wait Stream",
          desc: "Keeps heavy syncs alive off-screen and lets Media3 ExoPlayer scrub 2 GB+ encrypted videos without full download first.",
        },
        {
          step: "04",
          name: "ECIES Sealed Deposit & Auto .zdidx",
          desc: "Stages locked-state backups using only the vault's Public Key and auto-pins .zdidx catalog snapshots every N uploads.",
        },
      ],
    },
    features: {
      eyebrow: "CAPABILITIES",
      title: "Built in crisp White & Black minimalism",
      items: [
        {
          tag: "WHITE / OLED BLACK + STEALTH",
          title: "Monochrome UI & Launcher Disguise",
          desc: "Crisp Daylight White by default with 1-tap OLED Black mode. Disguise your home-screen icon and app label as 'Quick Notes' or 'Unit Calc'.",
        },
        {
          tag: "DURESS / DECOY VAULT",
          title: "Plausible Deniability Vault",
          desc: "Set an optional Duress Password inside Vault Settings. Entering it at unlock silently opens an isolated decoy workspace with starter notes.",
        },
        {
          tag: "ZERO-WAIT STREAM + PDF + NOTES",
          title: "Chunked Media3 Streamer, PDF & Notes",
          desc: "Start watching multi-gigabyte videos after chunk 0 decrypts, read PDFs inside FLAG_SECURE, and keep AES-encrypted notes alongside files.",
        },
        {
          tag: "OFFLINE PIN + .ZDPACK SHARE",
          title: "Offline Vault & Encrypted Share Packs",
          desc: "Pin critical IDs locally in an encrypted offline vault and share selected files via password-locked .zdpack bundles.",
        },
        {
          tag: "RESUMABLE FGS + ECIES LOCKED SYNC",
          title: "Background Service & Locked Staging",
          desc: "Survives screen-off with Android DataSync Foreground Service, resumes mid-chunk after restarts, and stages locked photos with ECIES.",
        },
        {
          tag: "FREE SPACE + IN-APP UPDATER",
          title: "1-Tap Space Cleaner & Self-Updater",
          desc: "Safely delete local gallery copies already SHA-256 verified in Telegram, and verify APK updates inside the app before installing.",
        },
      ],
    },
    comparison: {
      eyebrow: "COMPARISON",
      title: "How ZubroDrive compares",
      headers: ["Capability", "ZubroDrive APK", "Google Drive", "Telegram Saved Messages"],
      rows: [
        ["Storage cap", "Telegram unlimited (2–4 GB/file)", "15 GB free, then paid", "Unlimited (2–4 GB/file)"],
        ["E2EE + Duress", "AES-256-GCM + ECIES + Decoy", "No (provider holds keys)", "No (standard cloud chat)"],
        ["Streaming, OCR & Notes", "Yes · Seekable chunks + Local OCR", "Partial", "None"],
        ["Lossless + Space Cleaner", "100% original + 1-tap cleanup", "Counts toward quota", "Compressed if sent as photo"],
        ["Multi-user isolation", "Isolated DB, keys, icons & theme", "Account switcher", "Single session only"],
      ],
    },
    download: {
      eyebrow: "OFFICIAL MULTI-ABI RELEASE",
      title: "Download ZubroDrive APK",
      subtitle:
        "Choose the lightweight arm64-v8a build for modern phones or Universal APK for any Android 8.0+ device. Every binary includes a SHA-256 checksum.",
      apkButton: "Download Universal APK",
      checksumLabel: "SHA-256 Digest",
      copyBtn: "Copy",
      copiedBtn: "Copied",
      pendingNote:
        "Once GitHub Actions publishes the next release, direct ABI APKs appear here automatically.",
      requirements: "Android 8.0 (API 26)+ · Universal / arm64-v8a / armeabi-v7a · Built-in SHA-256 Updater",
    },
    faq: {
      eyebrow: "FAQ",
      title: "Common Questions",
      items: [
        {
          q: "Can I log into my vault from a web browser?",
          a: "No. Keeping authentication, keys, notes, and TDLib strictly inside the APK eliminates web server breaches completely.",
        },
        {
          q: "How does the Duress / Decoy Vault work?",
          a: "Inside Vault Settings, configure a separate Duress Password. Entering it at unlock silently opens a clean decoy sandbox without revealing your real vault.",
        },
        {
          q: "How can auto-backup stage photos while the vault is locked?",
          a: "When ECIES Sealed Deposits are enabled, the worker only accesses your secp256r1 Public Key to encrypt staged media; decryption stays impossible until unlocked.",
        },
        {
          q: "Which APK variant should I install?",
          a: "Modern 64-bit Android devices should pick ZubroDrive-arm64-v8a.apk for a much smaller download. If unsure, download Universal ZubroDrive-Android.apk.",
        },
        {
          q: "How do I recover my catalog on a lost or new phone?",
          a: "ZubroDrive can auto-pin your encrypted .zdidx catalog every 5 or 10 uploads (or export offline). Connect Telegram on a new phone and restore with your Master Password.",
        },
      ],
    },
  },
} as const;
