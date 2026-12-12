export interface ReleaseInfo {
  available: boolean;
  tag: string;
  version: string;
  publishedAt: string | null;
  apkUrl: string;
  sha256Url: string | null;
  sizeBytes: number | null;
  sha256: string | null;
  releasePageUrl: string;
}

const GH_REPO = "jubayer4455/zubro-drive";
const FALLBACK_RELEASES_URL = `https://github.com/${GH_REPO}/releases`;

interface GitHubAsset {
  name: string;
  size: number;
  browser_download_url: string;
}

interface GitHubReleaseResponse {
  tag_name?: string;
  name?: string;
  published_at?: string;
  html_url?: string;
  body?: string;
  assets?: GitHubAsset[];
}

export async function getLatestReleaseInfo(): Promise<ReleaseInfo> {
  try {
    const res = await fetch(`https://api.github.com/repos/${GH_REPO}/releases/latest`, {
      headers: {
        Accept: "application/vnd.github+json",
        "User-Agent": "ZubroDrive-Web",
      },
      next: { revalidate: 60 },
    });

    if (!res.ok) {
      return {
        available: false,
        tag: "v1.0.0",
        version: "1.0.0",
        publishedAt: null,
        apkUrl: `${FALLBACK_RELEASES_URL}/latest`,
        sha256Url: null,
        sizeBytes: null,
        sha256: null,
        releasePageUrl: FALLBACK_RELEASES_URL,
      };
    }

    const data = (await res.json()) as GitHubReleaseResponse;
    const assets = data.assets ?? [];
    const apkAsset =
      assets.find((a) => a.name === "ZubroDrive-Android.apk") ??
      assets.find((a) => a.name.endsWith(".apk"));
    const shaAsset = assets.find((a) => a.name.endsWith(".sha256"));

    let sha256: string | null = null;
    if (data.body) {
      const match = data.body.match(/SHA-256:\*\*?\s*`?([a-f0-9]{64})`?/i);
      if (match) sha256 = match[1].toLowerCase();
    }

    if (!sha256 && shaAsset?.browser_download_url) {
      try {
        const shaRes = await fetch(shaAsset.browser_download_url, {
          next: { revalidate: 300 },
        });
        if (shaRes.ok) {
          const text = await shaRes.text();
          const token = text.trim().split(/\s+/)[0];
          if (/^[a-f0-9]{64}$/i.test(token)) {
            sha256 = token.toLowerCase();
          }
        }
      } catch {
        // Optional checksum fetch fallback
      }
    }

    const tag = data.tag_name ?? "v1.0.0";
    return {
      available: Boolean(apkAsset),
      tag,
      version: tag.replace(/^v/, ""),
      publishedAt: data.published_at ?? null,
      apkUrl: apkAsset?.browser_download_url ?? data.html_url ?? FALLBACK_RELEASES_URL,
      sha256Url: shaAsset?.browser_download_url ?? null,
      sizeBytes: apkAsset?.size ?? null,
      sha256,
      releasePageUrl: data.html_url ?? FALLBACK_RELEASES_URL,
    };
  } catch {
    return {
      available: false,
      tag: "v1.0.0",
      version: "1.0.0",
      publishedAt: null,
      apkUrl: FALLBACK_RELEASES_URL,
      sha256Url: null,
      sizeBytes: null,
      sha256: null,
      releasePageUrl: FALLBACK_RELEASES_URL,
    };
  }
}

export function formatFileSize(bytes: number | null): string {
  if (!bytes || bytes <= 0) return "~28 MB";
  const mb = bytes / (1024 * 1024);
  return `${mb.toFixed(1)} MB`;
}
