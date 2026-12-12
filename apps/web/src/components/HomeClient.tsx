"use client";

import { useState } from "react";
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
  Smartphone,
  Terminal,
} from "lucide-react";
import { Navbar } from "@/components/Navbar";
import { Footer } from "@/components/Footer";
import { PhoneWalkthrough } from "@/components/PhoneWalkthrough";
import { copy } from "@/lib/i18n";
import { ReleaseInfo, formatFileSize } from "@/lib/release";
import { useWebPreferences } from "@/lib/usePreferences";

export function HomeClient({ release }: { release: ReleaseInfo }) {
  const { lang, theme, toggleLang, toggleTheme } = useWebPreferences();
  const [copiedSha, setCopiedSha] = useState<string | null>(null);

  const t = copy[lang];

  const handleCopySha = async (sha: string | null, key: string) => {
    if (!sha) return;
    await navigator.clipboard.writeText(sha);
    setCopiedSha(key);
    setTimeout(() => setCopiedSha(null), 1800);
  };

  const primaryApkHref = release.arm64Url
    ? "/download/ZubroDrive-arm64-v8a.apk"
    : "/download/ZubroDrive-Android.apk";

  return (
    <div className="min-h-screen bg-canvas text-ink">
      <div className="hairline-grid pointer-events-none fixed inset-0 -z-10 opacity-75" />
      <Navbar lang={lang} theme={theme} onToggleLang={toggleLang} onToggleTheme={toggleTheme} />

      <main className="mx-auto max-w-6xl px-5 pb-20">
        {/* HERO */}
        <section className="grid items-center gap-10 py-12 lg:grid-cols-12 lg:py-16">
          <div className="space-y-6 lg:col-span-7">
            <div className="inline-flex items-center gap-2 rounded-full border border-line bg-surface px-3 py-1 font-mono text-[11px] font-medium tracking-wider text-ink">
              <span className="h-1.5 w-1.5 rounded-full bg-ink" />
              {t.hero.eyebrow}
            </div>

            <h1 className="font-display text-3xl font-bold leading-[1.15] tracking-tight text-ink sm:text-5xl">
              {t.hero.titlePre}{" "}
              <span className="underline decoration-2 underline-offset-4">{t.hero.titleAccent}</span>
            </h1>

            <p className="max-w-2xl text-base leading-relaxed text-muted sm:text-lg">
              {t.hero.lead}
            </p>

            {/* Primary Download & Guide Actions */}
            <div className="flex flex-wrap items-center gap-3">
              <a
                href={primaryApkHref}
                className="inline-flex items-center gap-2.5 rounded-xl bg-accent px-5 py-3 text-sm font-bold text-onaccent transition hover:opacity-90"
              >
                <Download className="h-4 w-4" />
                <span>{t.hero.downloadCta}</span>
                <span className="rounded border border-onaccent/25 px-1.5 py-0.5 font-mono text-[11px]">
                  {release.tag}
                </span>
              </a>

              <Link
                href="/guide"
                className="inline-flex items-center gap-2 rounded-xl border border-line bg-surface px-4 py-3 text-sm font-semibold text-ink transition hover:border-ink/40"
              >
                <BookOpen className="h-4 w-4 text-muted" />
                {t.hero.guideCta}
              </Link>

              <a
                href="https://github.com/jubayer4455/zubro-drive"
                target="_blank"
                rel="noopener noreferrer"
                className="inline-flex items-center gap-2 rounded-xl border border-line bg-canvas px-4 py-3 text-sm font-medium text-muted transition hover:border-ink/40 hover:text-ink"
              >
                <Github className="h-4 w-4" />
                {t.hero.githubCta}
              </a>
            </div>

            {/* Explicit No Web App Notice */}
            <div className="flex items-start gap-3 rounded-xl border border-line bg-surface p-3.5">
              <ShieldAlert className="mt-0.5 h-4 w-4 shrink-0 text-ink" />
              <div className="space-y-0.5 text-xs">
                <p className="font-semibold text-ink">{t.hero.noticeTitle}</p>
                <p className="leading-relaxed text-muted">{t.hero.noticeBody}</p>
              </div>
            </div>
          </div>

          <div className="lg:col-span-5">
            <PhoneWalkthrough lang={lang} />
          </div>
        </section>

        {/* DATA PIPELINE */}
        <section className="border-t border-line py-14">
          <div className="mb-8 max-w-2xl space-y-2">
            <p className="font-mono text-xs font-semibold uppercase tracking-widest text-muted">
              {t.pipeline.eyebrow}
            </p>
            <h2 className="font-display text-2xl font-bold text-ink sm:text-3xl">
              {t.pipeline.title}
            </h2>
          </div>

          <div className="mb-6 overflow-x-auto rounded-2xl border border-line bg-surface p-5">
            <div className="flex min-w-[680px] items-center justify-between gap-3 font-mono text-xs">
              <div className="rounded-xl border border-line bg-canvas px-4 py-3">
                <p className="text-[10px] text-muted">SOURCE + OCR</p>
                <p className="font-semibold text-ink">Media / PDF / Notes</p>
              </div>
              <ArrowRight className="h-4 w-4 text-muted" />
              <div className="rounded-xl border border-line bg-canvas px-4 py-3">
                <p className="text-[10px] text-muted">KEY HIERARCHY</p>
                <p className="font-semibold text-ink">PBKDF2 210k · ECIES</p>
              </div>
              <ArrowRight className="h-4 w-4 text-muted" />
              <div className="rounded-xl border border-line bg-canvas px-4 py-3">
                <p className="text-[10px] text-muted">PERSISTENT FGS</p>
                <p className="font-semibold text-ink">32 MB AES-GCM (.zdv)</p>
              </div>
              <ArrowRight className="h-4 w-4 text-muted" />
              <div className="rounded-xl bg-accent px-4 py-3 text-onaccent">
                <p className="text-[10px] opacity-75">STORAGE</p>
                <p className="font-semibold">Your Private TG Channel</p>
              </div>
            </div>
          </div>

          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            {t.pipeline.steps.map((s) => (
              <div
                key={s.step}
                className="rounded-2xl border border-line bg-surface p-5 space-y-2"
              >
                <span className="font-mono text-xs font-bold text-ink">{s.step}</span>
                <h3 className="font-display text-base font-bold text-ink">{s.name}</h3>
                <p className="text-sm leading-relaxed text-muted">{s.desc}</p>
              </div>
            ))}
          </div>
        </section>

        {/* FULL FEATURES */}
        <section id="features" className="border-t border-line py-14">
          <div className="mb-8 max-w-2xl space-y-2">
            <p className="font-mono text-xs font-semibold uppercase tracking-widest text-muted">
              {t.features.eyebrow}
            </p>
            <h2 className="font-display text-2xl font-bold text-ink sm:text-3xl">
              {t.features.title}
            </h2>
          </div>

          <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-3">
            {t.features.items.map((item) => (
              <article
                key={item.tag}
                className="flex flex-col justify-between rounded-2xl border border-line bg-surface p-6"
              >
                <div className="space-y-3">
                  <span className="inline-block rounded border border-line bg-canvas px-2 py-0.5 font-mono text-[10px] font-semibold tracking-wider text-ink">
                    {item.tag}
                  </span>
                  <h3 className="font-display text-lg font-bold text-ink">{item.title}</h3>
                  <p className="text-sm leading-relaxed text-muted">{item.desc}</p>
                </div>
              </article>
            ))}
          </div>
        </section>

        {/* COMPARISON TABLE */}
        <section className="border-t border-line py-14">
          <div className="mb-8 max-w-2xl space-y-2">
            <p className="font-mono text-xs font-semibold uppercase tracking-widest text-muted">
              {t.comparison.eyebrow}
            </p>
            <h2 className="font-display text-2xl font-bold text-ink sm:text-3xl">
              {t.comparison.title}
            </h2>
          </div>

          <div className="overflow-x-auto rounded-2xl border border-line bg-surface">
            <table className="w-full min-w-[680px] border-collapse text-left text-sm">
              <thead>
                <tr className="border-b border-line bg-well font-mono text-xs text-muted">
                  {t.comparison.headers.map((h, i) => (
                    <th key={h} className={`px-5 py-3.5 ${i === 1 ? "font-bold text-ink" : ""}`}>
                      {h}
                    </th>
                  ))}
                </tr>
              </thead>
              <tbody className="divide-y divide-line">
                {t.comparison.rows.map((row) => (
                  <tr key={row[0]}>
                    <td className="px-5 py-3.5 font-medium text-ink">{row[0]}</td>
                    <td className="px-5 py-3.5 font-semibold text-ink">{row[1]}</td>
                    <td className="px-5 py-3.5 text-muted">{row[2]}</td>
                    <td className="px-5 py-3.5 text-muted">{row[3]}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>

        {/* DOWNLOAD PORTAL (Multi-ABI) */}
        <section id="download" className="border-t border-line py-14">
          <div className="rounded-2xl border border-line bg-surface p-6 sm:p-8">
            <div className="grid gap-8 lg:grid-cols-12 lg:items-center">
              <div className="space-y-4 lg:col-span-7">
                <p className="font-mono text-xs font-semibold uppercase tracking-widest text-muted">
                  {t.download.eyebrow}
                </p>
                <h2 className="font-display text-2xl font-bold text-ink sm:text-3xl">
                  {t.download.title}
                </h2>
                <p className="text-sm leading-relaxed text-muted">{t.download.subtitle}</p>
                <p className="font-mono text-xs text-muted">{t.download.requirements}</p>

                <div className="flex flex-wrap items-center gap-3 pt-1">
                  {release.arm64Url && (
                    <a
                      href="/download/ZubroDrive-arm64-v8a.apk"
                      className="inline-flex items-center gap-2 rounded-xl bg-accent px-5 py-3 text-sm font-bold text-onaccent transition hover:opacity-90"
                    >
                      <Smartphone className="h-4 w-4" />
                      <span>
                        arm64-v8a ({formatFileSize(release.arm64SizeBytes)})
                      </span>
                    </a>
                  )}
                  <a
                    href="/download/ZubroDrive-Android.apk"
                    className={`inline-flex items-center gap-2 rounded-xl px-4 py-3 text-sm font-semibold transition ${
                      release.arm64Url
                        ? "border border-line bg-canvas text-ink hover:border-ink/40"
                        : "bg-accent text-onaccent font-bold hover:opacity-90"
                    }`}
                  >
                    <Download className="h-4 w-4" />
                    {t.download.apkButton} ({formatFileSize(release.sizeBytes)})
                  </a>
                  {release.armv7Url && (
                    <a
                      href="/download/ZubroDrive-armeabi-v7a.apk"
                      className="inline-flex items-center gap-2 rounded-xl border border-line bg-canvas px-4 py-3 text-xs font-mono font-medium text-muted transition hover:border-ink/40 hover:text-ink"
                    >
                      armeabi-v7a ({formatFileSize(release.armv7SizeBytes)})
                    </a>
                  )}
                  <a
                    href={release.releasePageUrl}
                    target="_blank"
                    rel="noopener noreferrer"
                    className="inline-flex items-center gap-2 rounded-xl border border-line bg-canvas px-4 py-3 text-sm font-medium text-ink transition hover:border-ink/40"
                  >
                    <Github className="h-4 w-4" />
                    GitHub Releases
                  </a>
                </div>

                {!release.available && (
                  <p className="rounded-lg border border-line bg-canvas px-3 py-2 text-xs text-muted">
                    {t.download.pendingNote}
                  </p>
                )}
              </div>

              <div className="space-y-3 rounded-xl border border-line bg-canvas p-4 lg:col-span-5">
                <div className="flex items-center justify-between border-b border-line pb-2.5 font-mono text-xs">
                  <span className="text-muted">RELEASE TAG</span>
                  <span className="font-bold text-ink">{release.tag}</span>
                </div>
                <div className="flex items-center justify-between border-b border-line pb-2.5 font-mono text-xs">
                  <span className="text-muted">PACKAGE</span>
                  <span className="text-ink">com.zubro.drive</span>
                </div>
                <div className="flex items-center justify-between border-b border-line pb-2.5 font-mono text-xs">
                  <span className="text-muted">ARM64 / UNIVERSAL</span>
                  <span className="text-ink">
                    {release.arm64SizeBytes
                      ? `${formatFileSize(release.arm64SizeBytes)} / ${formatFileSize(release.sizeBytes)}`
                      : formatFileSize(release.sizeBytes)}
                  </span>
                </div>

                <div className="space-y-1.5 pt-1">
                  <div className="flex items-center justify-between">
                    <span className="flex items-center gap-1.5 font-mono text-[11px] text-muted">
                      <Terminal className="h-3.5 w-3.5 text-ink" />
                      {t.download.checksumLabel} (Universal)
                    </span>
                    {release.sha256 && (
                      <button
                        type="button"
                        onClick={() => handleCopySha(release.sha256, "univ")}
                        className="inline-flex items-center gap-1 rounded border border-line px-2 py-0.5 font-mono text-[10px] text-ink hover:border-ink/40"
                      >
                        {copiedSha === "univ" ? (
                          <>
                            <Check className="h-3 w-3" />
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
                  <p className="break-all rounded border border-line bg-surface p-2 font-mono text-[11px] text-muted">
                    {release.sha256 ?? "Published automatically with ZubroDrive-Android.apk.sha256"}
                  </p>
                </div>

                {release.arm64Sha256 && (
                  <div className="space-y-1">
                    <div className="flex items-center justify-between">
                      <span className="font-mono text-[11px] text-muted">arm64-v8a SHA-256</span>
                      <button
                        type="button"
                        onClick={() => handleCopySha(release.arm64Sha256, "arm64")}
                        className="inline-flex items-center gap-1 rounded border border-line px-2 py-0.5 font-mono text-[10px] text-ink hover:border-ink/40"
                      >
                        {copiedSha === "arm64" ? t.download.copiedBtn : t.download.copyBtn}
                      </button>
                    </div>
                    <p className="break-all rounded border border-line bg-surface p-2 font-mono text-[10px] text-muted">
                      {release.arm64Sha256}
                    </p>
                  </div>
                )}
              </div>
            </div>
          </div>
        </section>

        {/* FAQ */}
        <section className="border-t border-line py-14">
          <div className="mb-8 max-w-2xl space-y-2">
            <p className="font-mono text-xs font-semibold uppercase tracking-widest text-muted">
              {t.faq.eyebrow}
            </p>
            <h2 className="font-display text-2xl font-bold text-ink sm:text-3xl">
              {t.faq.title}
            </h2>
          </div>

          <div className="space-y-3">
            {t.faq.items.map((item) => (
              <details
                key={item.q}
                className="group rounded-xl border border-line bg-surface px-5 py-4"
              >
                <summary className="flex cursor-pointer list-none items-center justify-between gap-4 font-display text-base font-semibold text-ink">
                  <span>{item.q}</span>
                  <span className="font-mono text-lg text-ink transition group-open:rotate-45">
                    +
                  </span>
                </summary>
                <p className="mt-3 border-t border-line pt-3 text-sm leading-relaxed text-muted">
                  {item.a}
                </p>
              </details>
            ))}
          </div>
        </section>

        <div className="flex items-center gap-2.5 rounded-xl border border-line bg-surface px-4 py-3 text-xs text-muted">
          <Lock className="h-4 w-4 shrink-0 text-ink" />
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
