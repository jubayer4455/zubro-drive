import type { Metadata, Viewport } from "next";
import { Hind_Siliguri, JetBrains_Mono, Plus_Jakarta_Sans, Space_Grotesk } from "next/font/google";
import "./globals.css";

const hind = Hind_Siliguri({
  subsets: ["bengali", "latin"],
  weight: ["400", "500", "600", "700"],
  variable: "--font-hind",
  display: "swap",
});

const jakarta = Plus_Jakarta_Sans({
  subsets: ["latin"],
  weight: ["400", "500", "600", "700"],
  variable: "--font-sans",
  display: "swap",
});

const display = Space_Grotesk({
  subsets: ["latin"],
  weight: ["500", "600", "700"],
  variable: "--font-display",
  display: "swap",
});

const mono = JetBrains_Mono({
  subsets: ["latin"],
  weight: ["400", "500", "600"],
  variable: "--font-mono",
  display: "swap",
});

export const viewport: Viewport = {
  themeColor: [
    { media: "(prefers-color-scheme: light)", color: "#ffffff" },
    { media: "(prefers-color-scheme: dark)", color: "#000000" },
  ],
  width: "device-width",
  initialScale: 1,
};

export const metadata: Metadata = {
  metadataBase: new URL("https://zubrodrive.vercel.app"),
  title: {
    default: "ZubroDrive — এনক্রিপ্টেড ব্যক্তিগত টেলিগ্রাম ক্লাউড ভল্ট (Android APK)",
    template: "%s · ZubroDrive",
  },
  description:
    "আপনার নিজের Telegram অ্যাকাউন্টকে সম্পূর্ণ এনক্রিপ্টেড ব্যক্তিগত ড্রাইভে পরিণত করুন। আলাদা ইউজার ভল্ট, AES-256-GCM এনক্রিপশন ও অটো গ্যালারি ব্যাকআপ — কেবল Android APK-তে।",
  icons: {
    icon: "/icon.svg",
  },
  openGraph: {
    title: "ZubroDrive — Encrypted Telegram Vault Drive",
    description:
      "Local-first multi-account Android vault backed by your own Private Telegram Channel. Zero web login, zero central storage servers.",
    url: "https://zubrodrive.vercel.app",
    siteName: "ZubroDrive",
    type: "website",
  },
};

const themeInitScript = `
try {
  var t = localStorage.getItem('zubrodrive_theme');
  var r = (t === 'light' || t === 'dark')
    ? t
    : (window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light');
  document.documentElement.setAttribute('data-theme', r);
} catch (e) {}
`;

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html
      lang="bn"
      className={`${hind.variable} ${jakarta.variable} ${display.variable} ${mono.variable}`}
      suppressHydrationWarning
    >
      <head>
        <script dangerouslySetInnerHTML={{ __html: themeInitScript }} />
      </head>
      <body className="font-sans antialiased selection:bg-accent selection:text-onaccent">
        {children}
      </body>
    </html>
  );
}
