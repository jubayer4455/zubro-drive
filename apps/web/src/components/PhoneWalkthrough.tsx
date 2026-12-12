"use client";

import { useState } from "react";
import {
  CheckCircle2,
  Fingerprint,
  Folder,
  Image as ImageIcon,
  Lock,
  Phone,
  RefreshCw,
  ShieldCheck,
  StickyNote,
  UploadCloud,
} from "lucide-react";
import { Lang, copy } from "@/lib/i18n";

export function PhoneWalkthrough({ lang }: { lang: Lang }) {
  const [activeTab, setActiveTab] = useState<"accounts" | "telegram" | "drive" | "backup">("accounts");
  const tabs = copy[lang].walkthrough.tabs;

  return (
    <div className="rounded-2xl border border-line bg-surface p-4 sm:p-5">
      <div className="mb-4 flex flex-wrap items-center justify-between gap-2">
        <div>
          <p className="font-mono text-[11px] font-semibold uppercase tracking-wider text-ink">
            {copy[lang].walkthrough.title}
          </p>
          <p className="text-xs text-muted">{copy[lang].walkthrough.subtitle}</p>
        </div>
      </div>

      {/* Step selector */}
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
                  ? "border-accent bg-accent text-onaccent font-semibold"
                  : "border-line bg-canvas text-muted hover:border-ink/40 hover:text-ink"
              }`}
            >
              {tab.label}
            </button>
          );
        })}
      </div>

      {/* Minimalist Monochrome Phone Mockup */}
      <div className="mx-auto max-w-[330px] rounded-[30px] border-[3px] border-ink bg-canvas p-3 shadow-lg">
        {/* Status bar */}
        <div className="mb-2.5 flex items-center justify-between px-2 font-mono text-[10px] text-muted">
          <span>09:42</span>
          <div className="h-3 w-16 rounded-full bg-well" />
          <span className="flex items-center gap-1 font-semibold text-ink">
            <ShieldCheck className="h-3 w-3" /> AES-256
          </span>
        </div>

        {/* Viewport */}
        <div className="min-h-[365px] rounded-[18px] border border-line bg-surface p-3.5">
          {activeTab === "accounts" && (
            <div className="space-y-3">
              <div className="flex items-center justify-between">
                <div>
                  <p className="font-display text-sm font-bold text-ink">ZubroDrive Vaults</p>
                  <p className="text-[11px] text-muted">
                    {lang === "bn" ? "আইসোলেটেড ভল্ট ও Duress পিন" : "Isolated vaults + Duress PIN"}
                  </p>
                </div>
                <span className="rounded border border-line bg-canvas px-2 py-0.5 font-mono text-[10px] font-semibold text-ink">
                  FLAG_SECURE
                </span>
              </div>

              <div className="space-y-2">
                <div className="flex items-center justify-between rounded-xl border-2 border-ink bg-canvas p-2.5">
                  <div className="flex items-center gap-2.5">
                    <div className="flex h-8 w-8 items-center justify-center rounded-full bg-accent font-bold text-onaccent text-xs">
                      J
                    </div>
                    <div>
                      <p className="text-xs font-semibold text-ink">Jubayer Personal</p>
                      <p className="font-mono text-[10px] text-muted">@jubayer · TG Ready</p>
                    </div>
                  </div>
                  <Lock className="h-3.5 w-3.5 text-ink" />
                </div>

                <div className="flex items-center justify-between rounded-xl border border-line bg-canvas p-2.5">
                  <div className="flex items-center gap-2.5">
                    <div className="flex h-8 w-8 items-center justify-center rounded-full bg-well font-bold text-ink text-xs">
                      W
                    </div>
                    <div>
                      <p className="text-xs font-semibold text-ink">Work Documents</p>
                      <p className="font-mono text-[10px] text-muted">@work_vault · Offline Pin</p>
                    </div>
                  </div>
                </div>
              </div>

              <div className="rounded-xl border border-line bg-canvas p-3 space-y-2">
                <div className="flex items-center justify-between">
                  <p className="text-[11px] font-semibold text-ink">
                    {lang === "bn" ? "@jubayer আনলক করুন" : "Unlock @jubayer"}
                  </p>
                  <span className="font-mono text-[9px] text-muted">Duress Active</span>
                </div>
                <div className="rounded-lg border border-line bg-surface px-2.5 py-2 font-mono text-xs text-muted">
                  ••••••••••••••••
                </div>
                <div className="grid grid-cols-2 gap-2">
                  <div className="rounded-lg bg-accent py-1.5 text-center text-[11px] font-bold text-onaccent">
                    Unlock / Restore
                  </div>
                  <div className="flex items-center justify-center gap-1 rounded-lg border border-line py-1.5 text-[11px] text-ink">
                    <Fingerprint className="h-3.5 w-3.5" /> Biometric
                  </div>
                </div>
              </div>
            </div>
          )}

          {activeTab === "telegram" && (
            <div className="space-y-3">
              <div>
                <span className="rounded border border-line bg-canvas px-1.5 py-0.5 font-mono text-[10px] font-semibold text-ink">
                  TDLIB 1.8.72 · MTPROTO
                </span>
                <p className="mt-1.5 font-display text-sm font-bold text-ink">
                  {lang === "bn" ? "টেলিগ্রাম ভল্ট কানেক্ট" : "Connect Your Telegram"}
                </p>
                <p className="text-[11px] text-muted">
                  {lang === "bn"
                    ? "ফোন + OTP + 2FA দিয়ে নিজের প্রাইভেট চ্যানেল বাইন্ড করুন"
                    : "Sign in via phone + OTP + 2FA and bind a private channel"}
                </p>
              </div>

              <div className="rounded-xl border border-line bg-canvas p-3 space-y-2.5">
                <div className="flex items-center gap-2 text-xs text-ink">
                  <Phone className="h-3.5 w-3.5" />
                  <span className="font-mono">+880 17XX-XXXXXX</span>
                  <CheckCircle2 className="ml-auto h-3.5 w-3.5 text-ink" />
                </div>
                <div className="flex items-center justify-between rounded-lg border border-line bg-surface px-2.5 py-1.5 font-mono text-[11px]">
                  <span className="text-muted">OTP + 2FA</span>
                  <span className="font-semibold text-ink">VERIFIED</span>
                </div>
              </div>

              <div className="rounded-xl border-2 border-ink bg-canvas p-3 space-y-2">
                <p className="text-[11px] font-semibold text-ink">
                  {lang === "bn" ? "অ্যাক্টিভ ভল্ট চ্যানেল" : "Active Storage Channel"}
                </p>
                <div className="flex items-center justify-between rounded-lg bg-accent px-2.5 py-2 text-onaccent">
                  <div>
                    <p className="text-xs font-semibold">ZubroDrive Vault (@jubayer)</p>
                    <p className="font-mono text-[10px] opacity-80">Private Channel · Lossless Docs</p>
                  </div>
                  <span className="font-mono text-[10px] font-bold">ACTIVE</span>
                </div>
                <p className="font-mono text-[10px] text-muted">
                  Auto-.zdidx pins after every upload batch
                </p>
              </div>
            </div>
          )}

          {activeTab === "drive" && (
            <div className="space-y-2.5">
              <div className="flex items-center justify-between">
                <p className="font-display text-sm font-bold text-ink">Vault · Search OCR</p>
                <span className="font-mono text-[10px] font-semibold text-ink">14.8 GB</span>
              </div>

              <div className="grid grid-cols-2 gap-2">
                <div className="flex items-center gap-2 rounded-lg border border-line bg-canvas p-2">
                  <Folder className="h-4 w-4 text-ink" />
                  <span className="truncate text-xs font-medium text-ink">NID & Passport</span>
                </div>
                <div className="flex items-center gap-2 rounded-lg border border-line bg-canvas p-2">
                  <StickyNote className="h-4 w-4 text-ink" />
                  <span className="truncate text-xs font-medium text-ink">Recovery Keys</span>
                </div>
              </div>

              <div className="space-y-1.5">
                {[
                  { name: "IMG_20261210_RAW.jpg", size: "6.4 MB · Offline Pin", icon: ImageIcon },
                  { name: "Contract_Signed.pdf", size: "1.9 MB · PDF + OCR", icon: Lock },
                  { name: "Trip_4K_Clip.mp4", size: "1.4 GB · Streamable", icon: UploadCloud },
                ].map((f) => (
                  <div
                    key={f.name}
                    className="flex items-center gap-2.5 rounded-xl border border-line bg-canvas p-2"
                  >
                    <div className="flex h-8 w-8 items-center justify-center rounded-lg bg-well text-ink">
                      <f.icon className="h-4 w-4" />
                    </div>
                    <div className="min-w-0 flex-1">
                      <p className="truncate text-xs font-semibold text-ink">{f.name}</p>
                      <p className="font-mono text-[10px] text-muted">{f.size}</p>
                    </div>
                  </div>
                ))}
              </div>
            </div>
          )}

          {activeTab === "backup" && (
            <div className="space-y-3">
              <div className="flex items-center justify-between">
                <p className="font-display text-sm font-bold text-ink">Sync, ECIES & Cleaner</p>
                <RefreshCw className="h-3.5 w-3.5 text-ink" />
              </div>

              <div className="rounded-xl border border-line bg-canvas p-2.5 space-y-2">
                <div className="flex items-center justify-between text-xs">
                  <span className="text-ink font-medium">DCIM/Camera</span>
                  <span className="rounded bg-accent px-1.5 py-0.5 font-mono text-[10px] font-semibold text-onaccent">
                    FGS ACTIVE
                  </span>
                </div>
                <div className="flex items-center justify-between text-xs">
                  <span className="text-ink font-medium">Locked ECIES Staging</span>
                  <span className="rounded border border-line bg-surface px-1.5 py-0.5 font-mono text-[10px] text-ink">
                    PUBLIC KEY
                  </span>
                </div>
                <div className="border-t border-line pt-2 font-mono text-[10px] text-muted">
                  Wi-Fi Only · Chunk-Resumable Queue
                </div>
              </div>

              <div className="rounded-xl border-2 border-ink bg-canvas p-2.5 space-y-1.5">
                <p className="text-[11px] font-bold text-ink">
                  Free Up 4.2 GB Phone Space
                </p>
                <p className="text-[10px] text-muted">
                  {lang === "bn"
                    ? "Telegram-এ ভেরিফাইড কপি রেখে ১ ক্লিকে ফোনের গ্যালারি খালি করুন।"
                    : "Safely wipe local copies verified via SHA-256 on your Telegram channel."}
                </p>
              </div>
            </div>
          )}
        </div>

        {/* Bottom app nav */}
        <div className="mt-2.5 grid grid-cols-4 gap-1 px-2 text-center font-mono text-[9px] text-muted">
          <span className={activeTab === "drive" ? "font-bold text-ink" : ""}>Drive</span>
          <span>Photos</span>
          <span>Queue</span>
          <span className={activeTab === "backup" ? "font-bold text-ink" : ""}>Vault</span>
        </div>
      </div>
    </div>
  );
}
