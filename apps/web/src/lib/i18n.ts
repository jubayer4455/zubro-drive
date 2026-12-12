export type Lang = "bn" | "en";

export function useToggleStorageKey() {
  return "zubrodrive_lang";
}

export const copy = {
  bn: {
    brandSub: "ZUBRO VAULT ECOSYSTEM",
    nav: {
      features: "ফিচার",
      architecture: "নিরাপত্তা",
      guide: "সেটআপ গাইড",
      download: "APK ডাউনলোড",
      noWebBadge: "কেবল Android APK · ওয়েবে লগইন নেই",
    },
    hero: {
      eyebrow: "ওপেন সোর্স · জিরো-নলেজ · কেবল Android",
      titlePre: "আপনার ফাইল থাকবে টেলিগ্রামে,",
      titleAccent: "চাবি থাকবে শুধু আপনার হাতে।",
      lead: "ZubroDrive আপনার ফোনের ছবি, ভিডিও আর ডকুমেন্ট AES-256-GCM দিয়ে লক করে আপনার নিজস্ব প্রাইভেট Telegram চ্যানেলে ব্যাকআপ রাখে। ব্রাউজার থেকে এখানে ঢোকার বা লগইন করার কোনো রাস্তা নেই — পুরো সিস্টেম চলে আপনার ফোনের APK-এর ভেতরে।",
      downloadCta: "ZubroDrive APK নামান",
      guideCta: "সেটআপ গাইড দেখুন",
      githubCta: "GitHub সোর্স কোড",
      noticeTitle: "ওয়েবসাইট থেকে অ্যাপে ঢোকা যাবে না",
      noticeBody:
        "নিরাপত্তার স্বার্থে এই ওয়েবসাইটে কোনো লগইন বা ফাইল ভিউয়ার রাখা হয়নি। ফাইল, এনক্রিপশন কী ও Telegram সেশন শুধু আপনার Android ফোনেই থাকে।",
    },
    walkthrough: {
      title: "অ্যাপের ভেতরে কী কী আছে (ইন্টার‍্যাক্টিভ প্রিভিউ)",
      subtitle: "ডাউনলোড করার আগে ফোনের ৪টি ধাপ ক্লিক করে দেখুন:",
      tabs: [
        { id: "accounts", label: "১. আলাদা অ্যাকাউন্ট" },
        { id: "telegram", label: "২. TG কানেক্ট" },
        { id: "drive", label: "৩. এনক্রিপ্টেড ড্রাইভ" },
        { id: "backup", label: "৪. অটো-ব্যাকআপ" },
      ],
    },
    pipeline: {
      eyebrow: "ডেটা কীভাবে যায়",
      title: "একটি ফাইলও এনক্রিপ্ট না হয়ে ফোন থেকে বের হয় না",
      steps: [
        {
          step: "01",
          name: "SHA-256 হ্যাশ ও ডুপ্লিকেট চেক",
          desc: "আগে থেকেই একই ছবি ব্যাকআপ থাকলে পুনরায় আপলোড করে ডেটা ও সময় নষ্ট করে না।",
        },
        {
          step: "02",
          name: "32 MB চাংক ও AES-256-GCM",
          desc: "বড় ফাইল ৩২ মেগাবাইটের খণ্ডে ভাগ হয়ে র‍্যান্ডম ১২-বাইট IV সহ এনক্রিপ্ট হয়।",
        },
        {
          step: "03",
          name: "TDLib ও FloodWait কিউ",
          desc: "একসাথে সর্বোচ্চ ২টি আপলোড চলে এবং Telegram লিমিট দিলে অটো বিরতি নিয়ে আবার শুরু করে।",
        },
        {
          step: "04",
          name: "প্রাইভেট চ্যানেলে Document স্টোরেজ",
          desc: "ফটো হিসেবে নয়, এনক্রিপ্টেড Document হিসেবে যায় — তাই রেজোলিউশন ১০০% অরিজিনাল থাকে।",
        },
      ],
    },
    features: {
      eyebrow: "অ্যাপের সম্পূর্ণ ফিচার",
      title: "গুগল ড্রাইভের মতো সহজ, তবে কোনো সার্ভার ছাড়াই",
      items: [
        {
          tag: "MULTI-ACCOUNT + BATCH",
          title: "আলাদা ইউজার ভল্ট ও ব্যাচ ম্যানেজার",
          desc: "একই ফোনে একাধিক মানুষ বা পার্সোনাল/ওয়ার্ক প্রোফাইল তৈরি করুন। লং-প্রেস করে একসাথে একাধিক ফাইল/ফোল্ডার মুভ, স্টার বা ট্র্যাশ করা ও স্টোরেজ ব্রেকডাউন দেখা যায়।",
        },
        {
          tag: "ZERO-LEAK CRYPTO",
          title: "PBKDF2 (210k) + দুই স্তরের কী র‍্যাপিং",
          desc: "আপনার মাস্টার পাসওয়ার্ড কখনোই ফোনে সেভ হয় না। র‍্যান্ডম 256-bit VaultRootKey দিয়ে ফাইল লক থাকে — পাসওয়ার্ড বদলালেও Telegram-এর পুরোনো ফাইল ভাঙতে হয় না।",
        },
        {
          tag: "BIOMETRICS + FLAG_SECURE",
          title: "ফিঙ্গারপ্রিন্ট লক ও স্ক্রিনশট ব্লক",
          desc: "AndroidKeyStore হার্ডওয়্যার দিয়ে ফিঙ্গারপ্রিন্ট আনলক। ডিফল্টভাবে FLAG_SECURE চালু থাকে, তাই অ্যাপের ভেতরে স্ক্রিনশট বা Recents প্রিভিউতে কিছুই দেখা যায় না।",
        },
        {
          tag: "LOSSLESS BACKUP",
          title: "১০০% অরিজিনাল কোয়ালিটি + WebP থাম্বনেইল",
          desc: "ছবি বা ভিডিও টেলিগ্রামের কম্প্রেশন ছাড়াই ব্যাকআপ হয়। দ্রুত গ্যালারি স্ক্রল করার জন্য ফোনে এনক্রিপ্টেড WebP থাম্বনেইল লোকাল ক্যাশে থাকে।",
        },
        {
          tag: "MEDIA3 + PDF READER",
          title: "বিল্ট-ইন PDF, ইমেজ ও ভিডিও ভিউয়ার",
          desc: "ডকুমেন্ট বা ছবি বাইরে এক্সপোর্ট না করেই অ্যাপের ভেতরের FLAG_SECURE জুম ভিউয়ার, Media3 ExoPlayer এবং নেটিভ PDF রেন্ডারারে নিরাপদে দেখা যায়।",
        },
        {
          tag: "AUTO SYNC + KEYRING",
          title: "Wi-Fi অটো-ব্যাকআপ ও .zdidx রিকভারি",
          desc: "Camera/WhatsApp অটো-ব্যাকআপ, প্রাইভেসি ট্রান্সফার নোটিফিকেশন, আর Telegram বা অফলাইন .zdidx ফাইল থেকে মাল্টি-কীরিং দিয়ে পুরোনো ফাইল ১ ক্লিকে রিস্টোর।",
        },
      ],
    },
    comparison: {
      eyebrow: "তুলনামূলক পার্থক্য",
      title: "কেন সাধারণ Saved Messages বা ক্লাউড ড্রাইভের চেয়ে আলাদা",
      headers: ["বৈশিষ্ট্য", "ZubroDrive APK", "Google Drive", "Telegram Saved Messages"],
      rows: [
        ["স্টোরেজ ক্যাপ", "Telegram আনলিমিটেড (ফাইল প্রতি ২–৪ GB)", "ফ্রি ১৫ GB (তারপর মাসিক ফি)", "আনলিমিটেড (ফাইল প্রতি ২–৪ GB)"],
        ["এনক্রিপশন (Zero-Knowledge)", "হ্যাঁ · AES-256-GCM (ক্লায়েন্ট সাইড)", "না (প্রোভাইডার কী ধরে রাখে)", "না (সাধারণ ক্লাউড চ্যাট)"],
        ["ফোল্ডার ও সাব-ফোল্ডার", "সম্পূর্ণ ড্রাইভ ট্রি + সার্চ + স্টার", "হ্যাঁ", "নেই (সব এক চ্যাটে মিশে থাকে)"],
        ["অরিজিনাল ফটো কোয়ালিটি", "হ্যাঁ · Document হিসেবে লসলেস", "হ্যাঁ (কোটাসহ)", "Photo পাঠালে কম্প্রেস করে দেয়"],
        ["একাধিক আলাদা অ্যাকাউন্ট", "সম্পূর্ণ আইসোলেটেড ভল্ট ও কী", "অ্যাকাউন্ট সুইচ", "সেশন মিক্স হওয়ার ঝুঁকি"],
      ],
    },
    download: {
      eyebrow: "অফিশিয়াল রিলিজ",
      title: "ZubroDrive Android APK নামান",
      subtitle:
        "GitHub Actions থেকে অটো-বিল্ড ও সিগনেচার করা APK। নিচের বাটন সরাসরি সর্বশেষ রিলিজ নামাবে।",
      apkButton: "ZubroDrive-Android.apk ডাউনলোড",
      checksumLabel: "SHA-256 চেকসাম",
      copyBtn: "কপি করুন",
      copiedBtn: "কপি হয়েছে",
      pendingNote:
        "প্রথম GitHub Release তৈরি হওয়া মাত্র এই বাটন থেকে সরাসরি APK নামা শুরু হবে — আপনি GitHub Actions থেকেও সরাসরি বিল্ড দেখতে পারবেন।",
      requirements: "Android 8.0 (API 26)+ · arm64-v8a / armeabi-v7a · স্থায়ী রিলিজ কীস্টোর",
    },
    faq: {
      eyebrow: "সাধারণ প্রশ্ন",
      title: "ব্যবহারের আগে যা জানা প্রয়োজন",
      items: [
        {
          q: "ওয়েবসাইট থেকে কি আমার ফাইল দেখা বা অ্যাকাউন্টে লগইন করা যাবে?",
          a: "না। ZubroDrive ওয়েবসাইটে কোনো লগইন, ডেটাবেস বা ফাইল রিডার নেই। আপনার ফাইল ও পাসওয়ার্ড যাতে কোনো ওয়েব সার্ভারে না যায়, সেজন্যই পুরো অ্যাপ শুধু Android APK হিসেবে বানানো।",
        },
        {
          q: "আমার ফোনে অন্য কেউ ZubroDrive খুললে কি আমার ছবি দেখতে পাবে?",
          a: "না। প্রতিটা ইউজার অ্যাকাউন্টের আলাদা পাসওয়ার্ড, আলাদা AES-256-GCM কী, আলাদা SQLite ইনডেক্স ও আলাদা TDLib সেশন ফোল্ডার থাকে। লক করলেই RAM থেকে কী ও টেম্প ক্যাশ মুছে যায়।",
        },
        {
          q: "একটি ফাইলের সাইজ ২ জিবির বেশি হলে কী হবে?",
          a: "ZubroDrive ফাইলকে ৩২ মেগাবাইটের ছোট চাংকে ভাগ করে এনক্রিপ্ট ও আপলোড করে, তাই ২ জিবির বড় ফাইলও স্ট্যান্ডার্ড টেলিগ্রাম অ্যাকাউন্টেই রাখা যায়।",
        },
        {
          q: "ফোন হারিয়ে গেলে বা রিসেট দিলে ফোল্ডারের সাজানো লিস্ট কি হারিয়ে যাবে?",
          a: "না। সেটিংস থেকে 'Back Up Encrypted Index to Telegram' চাপলে পুরো ফোল্ডার-ফাইলের ম্যাপ এনক্রিপ্টেড অবস্থায় আপনার প্রাইভেট চ্যানেলে পিন হয়ে থাকে। নতুন ফোনে সেই চ্যানেল ও পাসওয়ার্ড দিয়ে ১ ক্লিকে সব ফেরত আনা যায়।",
        },
        {
          q: "Telegram অ্যাকাউন্ট কি নিরাপদ থাকবে?",
          a: "অ্যাপটি অফিসিয়াল TDLib ব্যবহার করে এবং একবারে সর্বোচ্চ ২টি আপলোড চালায়, সাথে FLOOD_WAIT লিমিট দেখলে স্বয়ংক্রিয়ভাবে বিরতি নেয়। তবে কপিরাইট কনটেন্ট পাবলিক চ্যানেলে না রেখে শুধু ব্যক্তিগত প্রাইভেট চ্যানেলে ব্যাকআপ রাখা নিরাপদ।",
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
      eyebrow: "OPEN SOURCE · ZERO-KNOWLEDGE · ANDROID ONLY",
      titlePre: "Stored on your Telegram,",
      titleAccent: "readable only on your phone.",
      lead: "ZubroDrive turns your private Telegram channel into an encrypted personal drive. Every file is split and locked with AES-256-GCM before leaving your phone. Browser access is intentionally disabled — install the APK to create your isolated vault.",
      downloadCta: "Download ZubroDrive APK",
      guideCta: "Read Setup Guide",
      githubCta: "GitHub Repository",
      noticeTitle: "No Browser Login or Web Access",
      noticeBody:
        "This website only explains features, documents the threat model, and serves signed APK releases. Your master key, files, and Telegram session never touch a web server.",
    },
    walkthrough: {
      title: "Inside the Android App",
      subtitle: "Click through the 4 stages inside ZubroDrive before installing:",
      tabs: [
        { id: "accounts", label: "1. Multi-Account" },
        { id: "telegram", label: "2. TG Connect" },
        { id: "drive", label: "3. Encrypted Drive" },
        { id: "backup", label: "4. Sync & Recovery" },
      ],
    },
    pipeline: {
      eyebrow: "DATA PIPELINE",
      title: "Nothing leaves your device unencrypted",
      steps: [
        {
          step: "01",
          name: "SHA-256 Deduplication",
          desc: "Hashes incoming files before encryption so duplicate photos never waste bandwidth or Telegram quota.",
        },
        {
          step: "02",
          name: "32 MB Chunking + AES-256-GCM",
          desc: "Splits large backups into 32 MB chunks sealed with unique 12-byte IVs and authenticated tags.",
        },
        {
          step: "03",
          name: "TDLib Queue & FloodWait Guard",
          desc: "Limits concurrent uploads to 2 transfers and respects Telegram FLOOD_WAIT timers automatically.",
        },
        {
          step: "04",
          name: "Lossless Private Channel Storage",
          desc: "Uploads encrypted documents with content-type detection disabled so images keep 100% original pixels.",
        },
      ],
    },
    features: {
      eyebrow: "CAPABILITIES",
      title: "Built like a native file vault, not a chat wrapper",
      items: [
        {
          tag: "MULTI-ACCOUNT + BATCH",
          title: "Isolated Vaults & Batch File Manager",
          desc: "Create separate accounts on one device with independent AES-encrypted SQLite catalogs and TDLib dirs. Long-press to batch-move, star, or trash items cleanly.",
        },
        {
          tag: "ZERO-LEAK CRYPTO",
          title: "PBKDF2 (210k) + Two-Tier Key Wrapping",
          desc: "Master passwords never touch disk. A random 256-bit VaultRootKey encrypts your data and is wrapped by your password key — changing passwords takes milliseconds.",
        },
        {
          tag: "BIOMETRICS + FLAG_SECURE",
          title: "Hardware Keystore & Screen Privacy",
          desc: "Optional fingerprint unlock backed by AndroidKeyStore TEE. FLAG_SECURE is on by default to block screenshots and hide previews in Android recents.",
        },
        {
          tag: "LOSSLESS BACKUP",
          title: "Original Quality + Encrypted Thumbnails",
          desc: "Stores photos and videos untouched while keeping compact AES-encrypted WebP thumbnails locally for fast gallery scrolling.",
        },
        {
          tag: "MEDIA3 + PDF READER",
          title: "In-Vault PDF, Image & Media3 Viewer",
          desc: "Read encrypted PDFs via native PdfRenderer, zoom photos, and stream video/audio via Media3 ExoPlayer without exposing files to public Gallery or file apps.",
        },
        {
          tag: "AUTO SYNC + KEYRING",
          title: "Wi-Fi Auto-Backup & Multi-Keyring Restore",
          desc: "Watch Camera or WhatsApp folders automatically, export offline .zdidx catalogs, and restore old encrypted files via Telegram pinned index without re-login.",
        },
      ],
    },
    comparison: {
      eyebrow: "COMPARISON",
      title: "How ZubroDrive compares",
      headers: ["Capability", "ZubroDrive APK", "Google Drive", "Telegram Saved Messages"],
      rows: [
        ["Storage cap", "Telegram unlimited (2–4 GB/file)", "15 GB free, then paid", "Unlimited (2–4 GB/file)"],
        ["Client-side E2EE", "Yes · AES-256-GCM", "No (provider holds keys)", "No (standard cloud chat)"],
        ["Nested folders & search", "Full Drive tree + encrypted DB", "Yes", "None (flat chat timeline)"],
        ["Original photo quality", "100% lossless documents", "Yes (counts to quota)", "Compressed if sent as photo"],
        ["Multi-user isolation", "Isolated keys & TDLib dirs", "Account switcher", "Single session only"],
      ],
    },
    download: {
      eyebrow: "OFFICIAL RELEASE",
      title: "Download ZubroDrive APK",
      subtitle:
        "Compiled and signed via GitHub Actions. Always verify the SHA-256 digest after downloading.",
      apkButton: "Download ZubroDrive-Android.apk",
      checksumLabel: "SHA-256 Digest",
      copyBtn: "Copy",
      copiedBtn: "Copied",
      pendingNote:
        "Once the first GitHub Actions release publishes, this link serves the signed APK directly.",
      requirements: "Android 8.0 (API 26)+ · arm64-v8a / armeabi-v7a · Reproducible CI builds",
    },
    faq: {
      eyebrow: "FAQ",
      title: "Common Questions",
      items: [
        {
          q: "Can I log into my files from this website?",
          a: "No. ZubroDrive intentionally has no web login or server database. Keeping credentials, keys, and TDLib strictly inside the Android APK prevents web-server breaches.",
        },
        {
          q: "Can another user on the same phone see my files?",
          a: "No. Every account creates a separate UUID folder, a separate AES-256-GCM key hierarchy, and a separate encrypted TDLib session. Locking clears RAM keys immediately.",
        },
        {
          q: "What if a video or archive is larger than Telegram's 2 GB limit?",
          a: "Files are encrypted and split into 32 MB chunks on the fly, so large backups upload smoothly and reassemble locally upon viewing.",
        },
        {
          q: "What happens if I lose my phone?",
          a: "Pin your encrypted Vault Index (.zdidx) inside your private Telegram channel from Settings. On a new phone, connect Telegram, select that channel, and enter your Master Password to restore.",
        },
        {
          q: "Is my Telegram account safe from spam bans?",
          a: "ZubroDrive uses official TDLib, caps concurrent uploads to 2, and obeys FLOOD_WAIT backoffs. Store personal backups only in your own private channel.",
        },
      ],
    },
  },
} as const;
