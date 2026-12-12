"use client";

import { useState } from "react";
import {
  CheckCircle2,
  Folder,
  Fingerprint,
  Image as ImageIcon,
  Lock,
  Phone,
  RefreshCw,
  ShieldCheck,
  UploadCloud,
} from "lucide-react";
import { Lang, copy } from "@/lib/i18n";

export function PhoneWalkthrough({ lang }: { lang: Lang }) {
  const [activeTab, setActiveTab] = useState<"accounts" | "telegram" | "drive" | "backup">("accounts");
  const tabs = copy[lang].walkthrough.tabs;

  return (
    <div className="rounded-2xl border border-hairline bg-slatecard p-4 sm:p-5">
      <div className="mb-4 flex flex-wrap items-center justify-between gap-2">
        <div>
          <p className="font-mono text-[11px] uppercase tracking-wider text-emerald-400">
            {copy[lang].walkthrough.title}
          </p>
          <p className="text-xs text-ash">{copy[lang].walkthrough.subtitle}</p>
        </div>
      </div>

      {/* Interactive step pills */}
      <div className="mb-4 grid grid-cols-2 gap-1.5 sm:grid-cols-4">
        {tabs.map((tab) => {
          const selected = activeTab === tab.id;
          return (
            <button
              key={tab.id}
              type="button"
              onClick={() => setActiveTab(tab.id)}
              className={`rounded-lg border px-2.5 py-2 text-left text-xs font-medium transition ${
                selected
                  ? "border-emerald-500/60 bg-emerald-500/10 text-emerald-300"
                  : "border-hairline bg-slatewell text-ash hover:border-ash/40 hover:text-bone"
              }`}
            >
              {tab.label}
            </button>
          );
        })}
      </div>

      {/* Realistic Android Device Shell */}
      <div className="mx-auto max-w-[330px] rounded-[28px] border-[3px] border-[#272D38] bg-[#08090B] p-3 shadow-2xl">
        {/* Status bar */}
        <div className="mb-2.5 flex items-center justify-between px-2 font-mono text-[10px] text-ash">
          <span>09:42</span>
          <div className="h-3 w-16 rounded-full bg-[#151921]" />
          <span className="flex items-center gap-1 text-emerald-400">
            <ShieldCheck className="h-3 w-3" /> AES-256
          </span>
        </div>

        {/* Screen viewport */}
        <div className="min-h-[360px] rounded-[18px] border border-hairline bg-[#0D1015] p-3.5">
          {activeTab === "accounts" && (
            <div className="space-y-3">
              <div className="flex items-center justify-between">
                <div>
                  <p className="font-display text-sm font-bold text-bone">ZubroDrive Vaults</p>
                  <p className="text-[11px] text-ash">
                    {lang === "bn" ? "প্রতিটা ইউজার সম্পূর্ণ আইসোলেটেড" : "Isolated per-user encryption"}
                  </p>
                </div>
                <span className="rounded border border-hairline bg-slatecard px-2 py-0.5 font-mono text-[10px] text-emerald-400">
                  FLAG_SECURE
                </span>
              </div>

              <div className="space-y-2">
                <div className="flex items-center justify-between rounded-xl border border-emerald-500/60 bg-emerald-500/10 p-2.5">
                  <div className="flex items-center gap-2.5">
                    <div className="flex h-8 w-8 items-center justify-center rounded-full bg-emerald-500 font-bold text-obsidian text-xs">
                      J
                    </div>
                    <div>
                      <p className="text-xs font-semibold text-bone">Jubayer Personal</p>
                      <p className="font-mono text-[10px] text-emerald-400">@jubayer · TG Connected</p>
                    </div>
                  </div>
                  <Lock className="h-3.5 w-3.5 text-emerald-400" />
                </div>

                <div className="flex items-center justify-between rounded-xl border border-hairline bg-slatecard p-2.5">
                  <div className="flex items-center gap-2.5">
                    <div className="flex h-8 w-8 items-center justify-center rounded-full bg-[#1E242E] font-bold text-bone text-xs">
                      W
                    </div>
                    <div>
                      <p className="text-xs font-semibold text-bone">Work Documents</p>
                      <p className="font-mono text-[10px] text-ash">@work_vault · Separate DB</p>
                    </div>
                  </div>
                </div>
              </div>

              <div className="rounded-xl border border-hairline bg-slatewell p-3 space-y-2">
                <p className="text-[11px] font-medium text-bone">
                  {lang === "bn" ? "@jubayer আনলক করুন" : "Unlock @jubayer"}
                </p>
                <div className="rounded-lg border border-hairline bg-[#08090B] px-2.5 py-2 font-mono text-xs text-ash">
                  ••••••••••••••••
                </div>
                <div className="grid grid-cols-2 gap-2">
                  <div className="rounded-lg bg-emerald-500 py-1.5 text-center text-[11px] font-bold text-obsidian">
                    Unlock
                  </div>
                  <div className="flex items-center justify-center gap-1 rounded-lg border border-emerald-500/40 py-1.5 text-[11px] text-emerald-400">
                    <Fingerprint className="h-3.5 w-3.5" /> Biometric
                  </div>
                </div>
              </div>
            </div>
          )}

          {activeTab === "telegram" && (
            <div className="space-y-3">
              <div>
                <span className="rounded bg-emerald-500/15 px-1.5 py-0.5 font-mono text-[10px] text-emerald-400">
                  TDLIB 1.8.72 · MTPROTO
                </span>
                <p className="mt-1.5 font-display text-sm font-bold text-bone">
                  {lang === "bn" ? "টেলিগ্রাম ভল্ট কানেক্ট" : "Connect Your Telegram"}
                </p>
                <p className="text-[11px] text-ash">
                  {lang === "bn"
                    ? "ফোন + OTP + 2FA দিয়ে নিজের প্রাইভেট চ্যানেল বাইন্ড করুন"
                    : "Sign in via phone + OTP + 2FA and bind a private channel"}
                </p>
              </div>

              <div className="rounded-xl border border-hairline bg-slatecard p-3 space-y-2.5">
                <div className="flex items-center gap-2 text-xs text-bone">
                  <Phone className="h-3.5 w-3.5 text-emerald-400" />
                  <span className="font-mono">+880 17XX-XXXXXX</span>
                  <CheckCircle2 className="ml-auto h-3.5 w-3.5 text-emerald-400" />
                </div>
                <div className="flex items-center justify-between rounded-lg border border-hairline bg-slatewell px-2.5 py-1.5 font-mono text-[11px]">
                  <span className="text-ash">OTP + 2FA</span>
                  <span className="text-emerald-400">VERIFIED</span>
                </div>
              </div>

              <div className="rounded-xl border border-emerald-500/40 bg-emerald-500/5 p-3 space-y-2">
                <p className="text-[11px] font-semibold text-bone">
                  {lang === "bn" ? "অ্যাক্টিভ ভল্ট চ্যানেল" : "Active Storage Channel"}
                </p>
                <div className="flex items-center justify-between rounded-lg border border-emerald-500/40 bg-[#08090B] px-2.5 py-2">
                  <div>
                    <p className="text-xs font-medium text-bone">ZubroDrive Vault (@jubayer)</p>
                    <p className="font-mono text-[10px] text-ash">Private Channel · Lossless Docs</p>
                  </div>
                  <span className="font-mono text-[10px] text-emerald-400">ACTIVE</span>
                </div>
                <p className="font-mono text-[10px] text-ash">
                  TDLib DB encrypted with HKDF subkey
                </p>
              </div>
            </div>
          )}

          {activeTab === "drive" && (
            <div className="space-y-2.5">
              <div className="flex items-center justify-between">
                <p className="font-display text-sm font-bold text-bone">Vault / Camera</p>
                <span className="font-mono text-[10px] text-emerald-400">14.8 GB · 0 B Server</span>
              </div>

              <div className="grid grid-cols-2 gap-2">
                <div className="flex items-center gap-2 rounded-lg border border-hairline bg-slatecard p-2">
                  <Folder className="h-4 w-4 text-amber-400" />
                  <span className="truncate text-xs text-bone">NID & Passport</span>
                </div>
                <div className="flex items-center gap-2 rounded-lg border border-hairline bg-slatecard p-2">
                  <Folder className="h-4 w-4 text-amber-400" />
                  <span className="truncate text-xs text-bone">Coxs Bazar 26</span>
                </div>
              </div>

              <div className="space-y-1.5">
                {[
                  { name: "IMG_20261210_RAW.jpg", size: "6.4 MB · 1 chunk", icon: ImageIcon },
                  { name: "Contract_Signed.pdf", size: "1.9 MB · 1 chunk", icon: Lock },
                  { name: "Trip_4K_Clip.mp4", size: "420 MB · 14 chunks", icon: UploadCloud },
                ].map((f) => (
                  <div
                    key={f.name}
                    className="flex items-center gap-2.5 rounded-xl border border-hairline bg-slatecard p-2"
                  >
                    <div className="flex h-8 w-8 items-center justify-center rounded-lg bg-slatewell text-emerald-400">
                      <f.icon className="h-4 w-4" />
                    </div>
                    <div className="min-w-0 flex-1">
                      <p className="truncate text-xs font-medium text-bone">{f.name}</p>
                      <p className="font-mono text-[10px] text-ash">{f.size} · AES-256</p>
                    </div>
                  </div>
                ))}
              </div>
            </div>
          )}

          {activeTab === "backup" && (
            <div className="space-y-3">
              <div className="flex items-center justify-between">
                <p className="font-display text-sm font-bold text-bone">Auto-Backup & Recovery</p>
                <RefreshCw className="h-3.5 w-3.5 text-emerald-400" />
              </div>

              <div className="rounded-xl border border-hairline bg-slatecard p-2.5 space-y-2">
                <div className="flex items-center justify-between text-xs">
                  <span className="text-bone">DCIM/Camera (412 items)</span>
                  <span className="rounded bg-emerald-500/20 px-1.5 py-0.5 font-mono text-[10px] text-emerald-400">
                    ON
                  </span>
                </div>
                <div className="flex items-center justify-between text-xs">
                  <span className="text-bone">WhatsApp Images</span>
                  <span className="rounded bg-emerald-500/20 px-1.5 py-0.5 font-mono text-[10px] text-emerald-400">
                    ON
                  </span>
                </div>
                <div className="border-t border-hairline pt-2 font-mono text-[10px] text-ash">
                  Constraint: Wi-Fi Only · SHA-256 Dedupe
                </div>
              </div>

              <div className="rounded-xl border border-amber-500/40 bg-amber-500/5 p-2.5 space-y-1.5">
                <p className="text-[11px] font-semibold text-amber-300">
                  Pinned Recovery Index (.zdidx)
                </p>
                <p className="text-[10px] text-ash">
                  {lang === "bn"
                    ? "অ্যাকাউন্টের ফোল্ডার ম্যাপ এনক্রিপ্টেড অবস্থায় টেলিগ্রামে পিন থাকে — নতুন ফোনে ১ ক্লিকেই রিস্টোর।"
                    : "Encrypted catalog snapshot pinned in your TG channel for 1-tap restore on a new phone."}
                </p>
              </div>
            </div>
          )}
        </div>

        {/* Bottom app nav */}
        <div className="mt-2.5 grid grid-cols-4 gap-1 px-2 text-center font-mono text-[9px] text-ash">
          <span className={activeTab === "drive" ? "text-emerald-400" : ""}>Drive</span>
          <span>Photos</span>
          <span>Queue</span>
          <span className={activeTab === "backup" ? "text-emerald-400" : ""}>Vault</span>
        </div>
      </div>
    </div>
  );
}
