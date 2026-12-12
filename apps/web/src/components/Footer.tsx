import Link from "next/link";
import { Lang } from "@/lib/i18n";

export function Footer({ lang }: { lang: Lang }) {
  return (
    <footer className="border-t border-line bg-canvas py-10">
      <div className="mx-auto flex max-w-6xl flex-col gap-6 px-5 sm:flex-row sm:items-center sm:justify-between">
        <div className="space-y-1">
          <div className="flex items-center gap-2.5">
            <img src="/icon.svg" alt="ZubroDrive" className="h-6 w-6 rounded-md border border-line" />
            <span className="font-display text-sm font-bold text-ink">ZubroDrive</span>
            <span className="font-mono text-xs text-muted">· MIT Open Source</span>
          </div>
          <p className="text-xs text-muted">
            {lang === "bn"
              ? "Zubro ইকোসিস্টেম — zubrobooks, zubrotv, zubrotracker ও ZubroDrive। কোনো ওয়েব সার্ভার স্টোরেজ নেই।"
              : "Part of the Zubro ecosystem — zubrobooks, zubrotv, zubrotracker & ZubroDrive. Zero central storage servers."}
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-5 text-xs text-muted">
          <Link href="/" className="hover:text-ink">
            {lang === "bn" ? "হোম" : "Home"}
          </Link>
          <Link href="/guide" className="hover:text-ink">
            {lang === "bn" ? "সেটআপ গাইড" : "Guide"}
          </Link>
          <Link href="/security" className="hover:text-ink">
            {lang === "bn" ? "সিকিউরিটি মডেল" : "Security"}
          </Link>
          <a
            href="https://github.com/jubayer4455/zubro-drive"
            target="_blank"
            rel="noopener noreferrer"
            className="hover:text-ink"
          >
            GitHub
          </a>
          <a
            href="https://github.com/jubayer4455/zubro-drive/releases"
            target="_blank"
            rel="noopener noreferrer"
            className="hover:text-ink"
          >
            Releases
          </a>
        </div>
      </div>
    </footer>
  );
}
