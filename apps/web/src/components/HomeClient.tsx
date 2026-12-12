"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import {
  ArrowRight,
  BookOpen,
  Check,
  Copy,
  Download,
  Github,
  Lock,
  ShieldAlert,
  Terminal,
} from "lucide-react";
import { Navbar } from "@/components/Navbar";
import { Footer } from "@/components/Footer";
import { PhoneWalkthrough } from "@/components/PhoneWalkthrough";
import { Lang, copy, useToggleStorageKey } from "@/lib/i18n";
import { ReleaseInfo, formatFileSize } from "@/lib/release";

export function HomeClient({ release }: { release: ReleaseInfo }) {
  const storageKey = useToggleStorageKey();
  const [lang, setLang] = useState<Lang>("bn");
  const [copiedSha, setCopiedSha] = useState(false);

  useEffect(() => {
    const saved = window.localStorage.getItem(storageKey);
    if (saved === "bn" || saved === "en") setLang(saved);
  }, [storageKey]);

  const toggleLang = () => {
    const next: Lang = lang === "bn" ? "en" : "bn";
    setLang(next);
    window.localStorage.setItem(storageKey, next);
  };

  const t = copy[lang];

  const handleCopySha = async () => {
    if (!release.sha256) return;
    await navigator.clipboard.writeText(release.sha256);
    setCopiedSha(true);
    setTimeout(() => setCopiedSha(false), 1800);
  };

  return (
    <div className="min-h-screen bg-obsidian text-bone">
      <div className="hairline-grid pointer-events-none fixed inset-0 -z-10 opacity-70" />
      <Navbar lang={lang} onToggleLang={toggleLang} />

      <main className="mx-auto max-w-6xl px-5 pb-20">
        {/* HERO */}
        <section className="grid items-center gap-10 py-12 lg:grid-cols-12 lg:py-16">
          <div className="space-y-6 lg:col-span-7">
            <div className="inline-flex items-center gap-2 rounded-full border border-hairline bg-slatecard px-3 py-1 font-mono text-[11px] tracking-wider text-emerald-400">
              <span className="h-1.5 w-1.5 rounded-full bg-emerald-400" />
              {t.hero.eyebrow}
            </div>

            <h1 className="font-display text-3xl font-bold leading-[1.15] tracking-tight text-bone sm:text-5xl">
              {t.hero.titlePre}{" "}
              <span className="text-emerald-400">{t.hero.titleAccent}</span>
            </h1>

            <p className="max-w-2xl text-base leading-relaxed text-ash sm:text-lg">
              {t.hero.lead}
            </p>

            {/* Primary Download & Guide Actions */}
            <div className="flex flex-wrap items-center gap-3">
              <a
                href="/download/ZubroDrive-Android.apk"
                className="inline-flex items-center gap-2.5 rounded-xl bg-emerald-500 px-5 py-3 text-sm font-bold text-obsidian transition hover:bg-emerald-400"
              >
                <Download className="h-4 w-4" />
                <span>{t.hero.downloadCta}</span>
                <span className="rounded bg-obsidian/15 px-1.5 py-0.5 font-mono text-[11px]">
                  {release.tag}
                </span>
              </a>

              <Link
                href="/guide"
                className="inline-flex items-center gap-2 rounded-xl border border-hairline bg-slatecard px-4 py-3 text-sm font-semibold text-bone transition hover:border-ash/50"
              >
                <BookOpen className="h-4 w-4 text-ash" />
                {t.hero.guideCta}
              </Link>

              <a
                href="https://github.com/jubayer4455/zubro-drive"
                target="_blank"
                rel="noopener noreferrer"
                className="inline-flex items-center gap-2 rounded-xl border border-hairline bg-transparent px-4 py-3 text-sm font-medium text-ash transition hover:border-ash/50 hover:text-bone"
              >
                <Github className="h-4 w-4" />
                {t.hero.githubCta}
              </a>
            </div>

            {/* Explicit No Web App Notice */}
            <div className="flex items-start gap-3 rounded-xl border border-amber-500/30 bg-amber-500/5 p-3.5">
              <ShieldAlert className="mt-0.5 h-4 w-4 shrink-0 text-amber-400" />
              <div className="space-y-0.5 text-xs">
                <p className="font-semibold text-amber-200">{t.hero.noticeTitle}</p>
                <p className="leading-relaxed text-ash">{t.hero.noticeBody}</p>
              </div>
            </div>
          </div>

          <div className="lg:col-span-5">
            <PhoneWalkthrough lang={lang} />
          </div>
        </section>

        {/* DATA PIPELINE */}
        <section className="border-t border-hairline py-14">
          <div className="mb-8 max-w-2xl space-y-2">
            <p className="font-mono text-xs uppercase tracking-widest text-emerald-400">
              {t.pipeline.eyebrow}
            </p>
            <h2 className="font-display text-2xl font-bold text-bone sm:text-3xl">
              {t.pipeline.title}
            </h2>
          </div>

          {/* Crisp technical flow schematic */}
          <div className="mb-6 overflow-x-auto rounded-2xl border border-hairline bg-slatecard p-5">
            <div className="flex min-w-[680px] items-center justify-between gap-3 font-mono text-xs">
              <div className="rounded-xl border border-hairline bg-slatewell px-4 py-3">
                <p className="text-[10px] text-ash">SOURCE</p>
                <p className="font-semibold text-bone">Phone Media / Doc</p>
              </div>
              <ArrowRight className="h-4 w-4 text-ash" />
              <div className="rounded-xl border border-hairline bg-slatewell px-4 py-3">
                <p className="text-[10px] text-ash">KEY WRAP</p>
                <p className="font-semibold text-emerald-400">PBKDF2 210k → VRK</p>
              </div>
              <ArrowRight className="h-4 w-4 text-ash" />
              <div className="rounded-xl border border-hairline bg-slatewell px-4 py-3">
                <p className="text-[10px] text-ash">CHUNKING</p>
                <p className="font-semibold text-emerald-400">AES-256-GCM (.zdv)</p>
              </div>
              <ArrowRight className="h-4 w-4 text-ash" />
              <div className="rounded-xl border border-emerald-500/40 bg-emerald-500/10 px-4 py-3">
                <p className="text-[10px] text-emerald-300">STORAGE</p>
                <p className="font-semibold text-bone">Your Private TG Channel</p>
              </div>
            </div>
          </div>

          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            {t.pipeline.steps.map((s) => (
              <div
                key={s.step}
                className="rounded-2xl border border-hairline bg-slatecard p-5 space-y-2"
              >
                <span className="font-mono text-xs font-semibold text-emerald-400">{s.step}</span>
                <h3 className="font-display text-base font-bold text-bone">{s.name}</h3>
                <p className="text-sm leading-relaxed text-ash">{s.desc}</p>
              </div>
            ))}
          </div>
        </section>

        {/* FULL FEATURES */}
        <section id="features" className="border-t border-hairline py-14">
          <div className="mb-8 max-w-2xl space-y-2">
            <p className="font-mono text-xs uppercase tracking-widest text-emerald-400">
              {t.features.eyebrow}
            </p>
            <h2 className="font-display text-2xl font-bold text-bone sm:text-3xl">
              {t.features.title}
            </h2>
          </div>

          <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-3">
            {t.features.items.map((item) => (
              <article
                key={item.tag}
                className="flex flex-col justify-between rounded-2xl border border-hairline bg-slatecard p-6"
              >
                <div className="space-y-3">
                  <span className="inline-block rounded border border-hairline bg-slatewell px-2 py-0.5 font-mono text-[10px] tracking-wider text-emerald-400">
                    {item.tag}
                  </span>
                  <h3 className="font-display text-lg font-bold text-bone">{item.title}</h3>
                  <p className="text-sm leading-relaxed text-ash">{item.desc}</p>
                </div>
              </article>
            ))}
          </div>
        </section>

        {/* COMPARISON TABLE */}
        <section className="border-t border-hairline py-14">
          <div className="mb-8 max-w-2xl space-y-2">
            <p className="font-mono text-xs uppercase tracking-widest text-emerald-400">
              {t.comparison.eyebrow}
            </p>
            <h2 className="font-display text-2xl font-bold text-bone sm:text-3xl">
              {t.comparison.title}
            </h2>
          </div>

          <div className="overflow-x-auto rounded-2xl border border-hairline bg-slatecard">
            <table className="w-full min-w-[680px] border-collapse text-left text-sm">
              <thead>
                <tr className="border-b border-hairline bg-slatewell font-mono text-xs text-ash">
                  {t.comparison.headers.map((h, i) => (
                    <th key={h} className={`px-5 py-3.5 ${i === 1 ? "text-emerald-400" : ""}`}>
                      {h}
                    </th>
                  ))}
                </tr>
              </thead>
              <tbody className="divide-y divide-hairline">
                {t.comparison.rows.map((row) => (
                  <tr key={row[0]}>
                    <td className="px-5 py-3.5 font-medium text-bone">{row[0]}</td>
                    <td className="px-5 py-3.5 text-emerald-300 font-medium">{row[1]}</td>
                    <td className="px-5 py-3.5 text-ash">{row[2]}</td>
                    <td className="px-5 py-3.5 text-ash">{row[3]}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>

        {/* DOWNLOAD PORTAL */}
        <section id="download" className="border-t border-hairline py-14">
          <div className="rounded-2xl border border-hairline bg-slatecard p-6 sm:p-8">
            <div className="grid gap-8 lg:grid-cols-12 lg:items-center">
              <div className="space-y-4 lg:col-span-7">
                <p className="font-mono text-xs uppercase tracking-widest text-emerald-400">
                  {t.download.eyebrow}
                </p>
                <h2 className="font-display text-2xl font-bold text-bone sm:text-3xl">
                  {t.download.title}
                </h2>
                <p className="text-sm leading-relaxed text-ash">{t.download.subtitle}</p>
                <p className="font-mono text-xs text-ash">{t.download.requirements}</p>

                <div className="flex flex-wrap items-center gap-3 pt-1">
                  <a
                    href="/download/ZubroDrive-Android.apk"
                    className="inline-flex items-center gap-2.5 rounded-xl bg-emerald-500 px-5 py-3 text-sm font-bold text-obsidian transition hover:bg-emerald-400"
                  >
                    <Download className="h-4 w-4" />
                    {t.download.apkButton}
                  </a>
                  <a
                    href={release.releasePageUrl}
                    target="_blank"
                    rel="noopener noreferrer"
                    className="inline-flex items-center gap-2 rounded-xl border border-hairline bg-slatewell px-4 py-3 text-sm font-medium text-bone transition hover:border-ash/50"
                  >
                    <Github className="h-4 w-4" />
                    GitHub Releases
                  </a>
                </div>

                {!release.available && (
                  <p className="rounded-lg border border-amber-500/30 bg-amber-500/5 px-3 py-2 text-xs text-amber-200">
                    {t.download.pendingNote}
                  </p>
                )}
              </div>

              <div className="space-y-3 rounded-xl border border-hairline bg-slatewell p-4 lg:col-span-5">
                <div className="flex items-center justify-between border-b border-hairline pb-2.5 font-mono text-xs">
                  <span className="text-ash">RELEASE TAG</span>
                  <span className="text-emerald-400">{release.tag}</span>
                </div>
                <div className="flex items-center justify-between border-b border-hairline pb-2.5 font-mono text-xs">
                  <span className="text-ash">PACKAGE</span>
                  <span className="text-bone">com.zubro.drive</span>
                </div>
                <div className="flex items-center justify-between border-b border-hairline pb-2.5 font-mono text-xs">
                  <span className="text-ash">BINARY SIZE</span>
                  <span className="text-bone">{formatFileSize(release.sizeBytes)}</span>
                </div>
                <div className="space-y-1.5 pt-1">
                  <p className="font-mono text-[11px] uppercase tracking-wider text-emerald-400">
                    {lang === "bn" ? "সাম্প্রতিক রিলিজ হাইলাইটস" : "Included in Latest Build"}
                  </p>
                  <ul className="space-y-1 text-xs text-ash">
                    <li>• {lang === "bn" ? "বিল্ট-ইন এনক্রিপ্টেড PDF ভিউয়ার ও ছবি নেক্সট/প্রিভ সুইচ" : "Built-in encrypted PDF reader + photo prev/next navigation"}</li>
                    <li>• {lang === "bn" ? "মাল্টি-সিলেক্ট ব্যাচ মুভ/ট্র্যাশ ও রিকার্সিভ ফোল্ডার ডিলিট" : "Long-press multi-select batch actions & recursive trash"}</li>
                    <li>• {lang === "bn" ? "মাল্টি-কীরিং .zdidx অফলাইন এক্সপোর্ট/ইমপোর্ট ও Telegram রিস্টোর" : "Multi-keyring offline .zdidx export/import & TG restore"}</li>
                  </ul>
                </div>

                <div className="space-y-1.5 pt-1">
                  <div className="flex items-center justify-between">
                    <span className="flex items-center gap-1.5 font-mono text-[11px] text-ash">
                      <Terminal className="h-3.5 w-3.5 text-emerald-400" />
                      {t.download.checksumLabel}
                    </span>
                    {release.sha256 && (
                      <button
                        type="button"
                        onClick={handleCopySha}
                        className="inline-flex items-center gap-1 rounded border border-hairline px-2 py-0.5 font-mono text-[10px] text-bone hover:border-ash/50"
                      >
                        {copiedSha ? (
                          <>
                            <Check className="h-3 w-3 text-emerald-400" />
                            {t.download.copiedBtn}
                          </>
                        ) : (
                          <>
                            <Copy className="h-3 w-3" />
                            {t.download.copyBtn}
                          </>
                        )}
                      </button>
                    )}
                  </div>
                  <p className="break-all rounded border border-hairline bg-obsidian p-2 font-mono text-[11px] text-ash">
                    {release.sha256 ?? "Published automatically with ZubroDrive-Android.apk.sha256"}
                  </p>
                </div>
              </div>
            </div>
          </div>
        </section>

        {/* FAQ */}
        <section className="border-t border-hairline py-14">
          <div className="mb-8 max-w-2xl space-y-2">
            <p className="font-mono text-xs uppercase tracking-widest text-emerald-400">
              {t.faq.eyebrow}
            </p>
            <h2 className="font-display text-2xl font-bold text-bone sm:text-3xl">
              {t.faq.title}
            </h2>
          </div>

          <div className="space-y-3">
            {t.faq.items.map((item) => (
              <details
                key={item.q}
                className="group rounded-xl border border-hairline bg-slatecard px-5 py-4"
              >
                <summary className="flex cursor-pointer list-none items-center justify-between gap-4 font-display text-base font-semibold text-bone">
                  <span>{item.q}</span>
                  <span className="font-mono text-lg text-emerald-400 transition group-open:rotate-45">
                    +
                  </span>
                </summary>
                <p className="mt-3 border-t border-hairline pt-3 text-sm leading-relaxed text-ash">
                  {item.a}
                </p>
              </details>
            ))}
          </div>
        </section>

        {/* Footer note */}
        <div className="flex items-center gap-2.5 rounded-xl border border-hairline bg-slatecard px-4 py-3 text-xs text-ash">
          <Lock className="h-4 w-4 shrink-0 text-emerald-400" />
          <span>
            {lang === "bn"
              ? "ZubroDrive কোনো কেন্দ্রীয় সার্ভার ব্যবহার করে না। আপনার টেলিগ্রাম চ্যানেল ও ফোনের লোকাল ভল্টের মধ্যকার সম্পূর্ণ যোগাযোগ সরাসরি TDLib-এর মাধ্যমে হয়।"
              : "ZubroDrive operates with zero central backend servers. All communication occurs directly between your Android APK and Telegram via TDLib."}
          </span>
        </div>
      </main>

      <Footer lang={lang} />
    </div>
  );
}
