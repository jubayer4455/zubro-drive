"use client";

import { useState } from "react";
import Link from "next/link";
import {
  ArrowUpRight,
  BookOpen,
  Check,
  Copy,
  Download,
  Github,
  Lock,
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
      <div className="hairline-grid pointer-events-none fixed inset-0 -z-10 opacity-70" />
      <Navbar lang={lang} theme={theme} onToggleLang={toggleLang} onToggleTheme={toggleTheme} />

      <main className="mx-auto max-w-5xl px-5 pb-16">
        {/* HERO */}
        <section className="grid items-center gap-10 py-10 lg:grid-cols-12 lg:py-14">
          <div className="space-y-5 lg:col-span-6">
            <div className="inline-flex items-center gap-2 rounded-full border border-line bg-surface px-3 py-1 font-mono text-[11px] font-medium tracking-wider text-ink">
              <span className="h-1.5 w-1.5 rounded-full bg-ink" />
              {t.hero.eyebrow}
            </div>

            <h1 className="font-display text-3xl font-bold leading-[1.16] tracking-tight text-ink sm:text-5xl">
              {t.hero.titlePre}
              <br />
              <span className="underline decoration-2 underline-offset-4">{t.hero.titleAccent}</span>
            </h1>

            <p className="max-w-lg text-base leading-relaxed text-muted">
              {t.hero.lead}
            </p>

            <div className="flex flex-wrap items-center gap-3 pt-1">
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
            </div>

            <p className="flex items-center gap-2 text-xs text-muted">
              <Lock className="h-3.5 w-3.5 shrink-0 text-ink" />
              <span>{t.hero.noticeLine}</span>
            </p>
          </div>

          <div className="lg:col-span-6">
            <PhoneWalkthrough lang={lang} />
          </div>
        </section>

        {/* 3 SIMPLE STEPS */}
        <section className="border-t border-line py-8">
          <div className="grid gap-3 sm:grid-cols-3">
            {t.quickSteps.map((s) => (
              <div
                key={s.num}
                className="flex items-start gap-3 rounded-2xl border border-line bg-surface p-4"
              >
                <span className="rounded-lg bg-accent px-2 py-1 font-mono text-[11px] font-bold text-onaccent">
                  {s.num}
                </span>
                <div>
                  <h2 className="font-display text-sm font-bold text-ink">{s.title}</h2>
                  <p className="mt-0.5 text-xs text-muted">{s.sub}</p>
                </div>
              </div>
            ))}
          </div>
        </section>

        {/* 4 CLEAN HIGHLIGHTS */}
        <section id="features" className="border-t border-line py-10">
          <div className="grid gap-4 sm:grid-cols-2">
            {t.highlights.map((item) => (
              <article
                key={item.tag}
                className="rounded-2xl border border-line bg-surface p-5 space-y-2"
              >
                <span className="inline-block rounded border border-line bg-canvas px-2 py-0.5 font-mono text-[10px] font-semibold tracking-wider text-ink">
                  {item.tag}
                </span>
                <h3 className="font-display text-base font-bold text-ink">{item.title}</h3>
                <p className="text-sm leading-relaxed text-muted">{item.desc}</p>
              </article>
            ))}
          </div>

          <div className="mt-5 flex flex-wrap items-center justify-end gap-4 text-xs font-medium text-muted">
            <Link href="/security" className="inline-flex items-center gap-1 hover:text-ink">
              {t.moreLinks.security}
              <ArrowUpRight className="h-3.5 w-3.5" />
            </Link>
            <Link href="/guide" className="inline-flex items-center gap-1 hover:text-ink">
              {t.moreLinks.guide}
              <ArrowUpRight className="h-3.5 w-3.5" />
            </Link>
          </div>
        </section>

        {/* CLEAN DOWNLOAD CARD */}
        <section id="download" className="border-t border-line py-10">
          <div className="rounded-2xl border border-line bg-surface p-6 sm:p-7 space-y-5">
            <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
              <div className="space-y-1.5">
                <p className="font-mono text-[11px] font-semibold uppercase tracking-widest text-muted">
                  {t.download.eyebrow} · {release.tag}
                </p>
                <h2 className="font-display text-2xl font-bold text-ink">{t.download.title}</h2>
                <p className="max-w-xl text-sm text-muted">{t.download.subtitle}</p>
              </div>
            </div>

            <div className="flex flex-wrap items-center gap-3">
              {release.arm64Url && (
                <a
                  href="/download/ZubroDrive-arm64-v8a.apk"
                  className="inline-flex items-center gap-2 rounded-xl bg-accent px-5 py-3 text-sm font-bold text-onaccent transition hover:opacity-90"
                >
                  <Smartphone className="h-4 w-4" />
                  <span>arm64-v8a ({formatFileSize(release.arm64SizeBytes)})</span>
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
                  className="inline-flex items-center gap-2 rounded-xl border border-line bg-canvas px-4 py-3 font-mono text-xs font-medium text-muted transition hover:border-ink/40 hover:text-ink"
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
                GitHub
              </a>
            </div>

            {!release.available && (
              <p className="rounded-lg border border-line bg-canvas px-3 py-2 text-xs text-muted">
                {t.download.pendingNote}
              </p>
            )}

            <div className="flex flex-wrap items-center justify-between gap-3 border-t border-line pt-4 text-xs text-muted">
              <span className="font-mono">{t.download.requirements}</span>
              <details className="w-full sm:w-auto">
                <summary className="inline-flex cursor-pointer list-none items-center gap-1.5 font-mono text-xs font-semibold text-ink hover:underline">
                  <Terminal className="h-3.5 w-3.5" />
                  {t.download.checksumToggle}
                </summary>
                <div className="mt-3 space-y-2 rounded-xl border border-line bg-canvas p-3">
                  {release.arm64Sha256 && (
                    <div className="space-y-1">
                      <div className="flex items-center justify-between gap-4">
                        <span className="font-mono text-[11px] text-muted">arm64-v8a</span>
                        <button
                          type="button"
                          onClick={() => handleCopySha(release.arm64Sha256, "arm64")}
                          className="inline-flex items-center gap-1 rounded border border-line px-2 py-0.5 font-mono text-[10px] text-ink"
                        >
                          {copiedSha === "arm64" ? (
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
                      </div>
                      <p className="break-all font-mono text-[10px] text-muted">{release.arm64Sha256}</p>
                    </div>
                  )}
                  {release.sha256 && (
                    <div className="space-y-1 border-t border-line pt-2">
                      <div className="flex items-center justify-between gap-4">
                        <span className="font-mono text-[11px] text-muted">Universal</span>
                        <button
                          type="button"
                          onClick={() => handleCopySha(release.sha256, "univ")}
                          className="inline-flex items-center gap-1 rounded border border-line px-2 py-0.5 font-mono text-[10px] text-ink"
                        >
                          {copiedSha === "univ" ? t.download.copiedBtn : t.download.copyBtn}
                        </button>
                      </div>
                      <p className="break-all font-mono text-[10px] text-muted">{release.sha256}</p>
                    </div>
                  )}
                </div>
              </details>
            </div>
          </div>
        </section>
      </main>

      <Footer lang={lang} />
    </div>
  );
}
