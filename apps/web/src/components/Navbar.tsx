"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { Download, Github, Lock, Moon, Sun } from "lucide-react";
import { Lang, WebTheme, copy } from "@/lib/i18n";

interface NavbarProps {
  lang: Lang;
  theme: WebTheme;
  onToggleLang: () => void;
  onToggleTheme: () => void;
}

export function Navbar({ lang, theme, onToggleLang, onToggleTheme }: NavbarProps) {
  const pathname = usePathname();
  const t = copy[lang];

  const navItems = [
    { href: "/#features", label: t.nav.features, active: pathname === "/" },
    { href: "/security", label: t.nav.architecture, active: pathname === "/security" },
    { href: "/guide", label: t.nav.guide, active: pathname === "/guide" },
  ];

  return (
    <header className="sticky top-0 z-40 border-b border-line bg-canvas/90 backdrop-blur-md">
      <div className="mx-auto flex h-16 max-w-6xl items-center justify-between gap-3 px-5">
        <Link href="/" className="group flex items-center gap-3">
          <img
            src="/icon.svg"
            alt="ZubroDrive"
            className="h-9 w-9 rounded-xl border border-line transition-transform group-hover:scale-105"
          />
          <div>
            <div className="flex items-center gap-2">
              <span className="font-display text-lg font-bold tracking-tight text-ink">
                ZubroDrive
              </span>
              <span className="hidden rounded border border-line bg-surface px-1.5 py-0.5 font-mono text-[10px] font-semibold text-ink sm:inline-block">
                APK
              </span>
            </div>
            <p className="font-mono text-[10px] tracking-[0.18em] text-muted">{t.brandSub}</p>
          </div>
        </Link>

        <nav className="hidden items-center gap-1 md:flex">
          {navItems.map((item) => (
            <Link
              key={item.href}
              href={item.href}
              className={`rounded-lg px-3 py-1.5 text-sm font-medium transition-colors ${
                item.active
                  ? "bg-surface text-ink font-semibold"
                  : "text-muted hover:bg-surface hover:text-ink"
              }`}
            >
              {item.label}
            </Link>
          ))}
        </nav>

        <div className="flex items-center gap-2">
          <span className="hidden items-center gap-1.5 rounded-full border border-line bg-surface px-2.5 py-1 text-xs text-muted lg:inline-flex">
            <Lock className="h-3 w-3 text-ink" />
            {t.nav.noWebBadge}
          </span>

          <button
            type="button"
            onClick={onToggleTheme}
            className="inline-flex h-8 w-8 items-center justify-center rounded-lg border border-line bg-surface text-ink transition hover:border-ink/40"
            aria-label="Toggle White / Black theme"
            title={theme === "light" ? "OLED Black" : "White Mode"}
          >
            {theme === "light" ? <Moon className="h-3.5 w-3.5" /> : <Sun className="h-3.5 w-3.5" />}
          </button>

          <button
            type="button"
            onClick={onToggleLang}
            className="rounded-lg border border-line bg-surface px-2.5 py-1.5 font-mono text-xs font-semibold text-ink transition hover:border-ink/40"
            aria-label="Toggle language"
          >
            {lang === "bn" ? "EN" : "বাং"}
          </button>

          <a
            href="https://github.com/jubayer4455/zubro-drive"
            target="_blank"
            rel="noopener noreferrer"
            className="hidden items-center gap-1.5 rounded-lg border border-line bg-surface px-3 py-1.5 text-xs font-medium text-muted transition hover:border-ink/40 hover:text-ink sm:inline-flex"
          >
            <Github className="h-3.5 w-3.5" />
            GitHub
          </a>

          <Link
            href="/#download"
            className="inline-flex items-center gap-1.5 rounded-lg bg-accent px-3.5 py-1.5 text-xs font-bold text-onaccent transition hover:opacity-90"
          >
            <Download className="h-3.5 w-3.5" />
            {t.nav.download}
          </Link>
        </div>
      </div>
    </header>
  );
}
