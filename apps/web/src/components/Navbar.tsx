"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { Github, Lock, Download } from "lucide-react";
import { Lang, copy } from "@/lib/i18n";

interface NavbarProps {
  lang: Lang;
  onToggleLang: () => void;
}

export function Navbar({ lang, onToggleLang }: NavbarProps) {
  const pathname = usePathname();
  const t = copy[lang];

  const navItems = [
    { href: "/#features", label: t.nav.features, active: pathname === "/" },
    { href: "/security", label: t.nav.architecture, active: pathname === "/security" },
    { href: "/guide", label: t.nav.guide, active: pathname === "/guide" },
  ];

  return (
    <header className="sticky top-0 z-40 border-b border-hairline bg-obsidian/90 backdrop-blur-md">
      <div className="mx-auto flex h-16 max-w-6xl items-center justify-between gap-4 px-5">
        <Link href="/" className="flex items-center gap-3 group">
          <img
            src="/icon.svg"
            alt="ZubroDrive"
            className="h-9 w-9 rounded-lg border border-hairline transition-transform group-hover:scale-105"
          />
          <div>
            <div className="flex items-center gap-2">
              <span className="font-display text-lg font-bold tracking-tight text-bone">
                ZubroDrive
              </span>
              <span className="hidden rounded border border-emerald-500/30 bg-emerald-500/10 px-1.5 py-0.5 font-mono text-[10px] font-medium text-emerald-400 sm:inline-block">
                APK
              </span>
            </div>
            <p className="font-mono text-[10px] tracking-[0.18em] text-ash">{t.brandSub}</p>
          </div>
        </Link>

        <nav className="hidden items-center gap-1 md:flex">
          {navItems.map((item) => (
            <Link
              key={item.href}
              href={item.href}
              className={`rounded-lg px-3 py-1.5 text-sm font-medium transition-colors ${
                item.active ? "text-bone bg-white/5" : "text-ash hover:text-bone hover:bg-white/5"
              }`}
            >
              {item.label}
            </Link>
          ))}
        </nav>

        <div className="flex items-center gap-2">
          <span className="hidden items-center gap-1.5 rounded-full border border-hairline bg-slatecard px-2.5 py-1 text-xs text-ash lg:inline-flex">
            <Lock className="h-3 w-3 text-emerald-400" />
            {t.nav.noWebBadge}
          </span>

          <button
            type="button"
            onClick={onToggleLang}
            className="rounded-lg border border-hairline bg-slatecard px-2.5 py-1.5 font-mono text-xs font-medium text-bone transition hover:border-ash/50"
            aria-label="Toggle language"
          >
            {lang === "bn" ? "EN" : "বাং"}
          </button>

          <a
            href="https://github.com/jubayer4455/zubro-drive"
            target="_blank"
            rel="noopener noreferrer"
            className="hidden items-center gap-1.5 rounded-lg border border-hairline bg-slatecard px-3 py-1.5 text-xs font-medium text-ash transition hover:border-ash/50 hover:text-bone sm:inline-flex"
          >
            <Github className="h-3.5 w-3.5" />
            GitHub
          </a>

          <Link
            href="/#download"
            className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-500 px-3.5 py-1.5 text-xs font-bold text-obsidian transition hover:bg-emerald-400"
          >
            <Download className="h-3.5 w-3.5" />
            {t.nav.download}
          </Link>
        </div>
      </div>
    </header>
  );
}
