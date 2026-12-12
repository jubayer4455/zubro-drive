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
const RELEASES_PAGE = `https://github.com/${GH_REPO}/releases`;
const LATEST_RELEASE_PAGE = `${RELEASES_PAGE}/latest`;
const LATEST_APK_DIRECT = `${LATEST_RELEASE_PAGE}/download/ZubroDrive-Android.apk`;
const LATEST_SHA_DIRECT = `${LATEST_RELEASE_PAGE}/download/ZubroDrive-Android.apk.sha256`;

interface GitHubAsset {
  name: string;
  size: number;
  browser_download_url: string;
}

interface GitHubReleaseResponse {
  tag_name?: string;
  published_at?: string;
  html_url?: string;
  body?: string;
  assets?: GitHubAsset[];
}

async function fetchDirectFallback(): Promise<ReleaseInfo> {
  let tag = "v1.0.0";
  let releasePageUrl = RELEASES_PAGE;
  let available = false;
  let sizeBytes: number | null = null;
  let sha256: string | null = null;

  try {
    const latestRes = await fetch(LATEST_RELEASE_PAGE, {
      method: "HEAD",
      redirect: "manual",
      next: { revalidate: 60 },
    });
    const loc = latestRes.headers.get("location");
    if (loc && loc.includes("/releases/tag/")) {
      tag = loc.split("/releases/tag/").pop()?.split("?")[0] || "v1.0.0";
      releasePageUrl = loc.startsWith("http") ? loc : `https://github.com${loc}`;
    }
  } catch {
    // Keep defaults
  }

  try {
    const apkHead = await fetch(LATEST_APK_DIRECT, {
      method: "HEAD",
      redirect: "follow",
      next: { revalidate: 60 },
    });
    if (apkHead.ok) {
      available = true;
      const len = Number(apkHead.headers.get("content-length") || "0");
      if (Number.isFinite(len) && len > 0) sizeBytes = len;
    }
  } catch {
    // Keep defaults
  }

  if (available) {
    try {
      const shaRes = await fetch(LATEST_SHA_DIRECT, { next: { revalidate: 120 } });
      if (shaRes.ok) {
        const token = (await shaRes.text()).trim().split(/\s+/)[0];
        if (/^[a-f0-9]{64}$/i.test(token)) sha256 = token.toLowerCase();
      }
    } catch {
      // Optional checksum
    }
  }

  return {
    available,
    tag,
    version: tag.replace(/^v/, ""),
    publishedAt: null,
    apkUrl: available ? LATEST_APK_DIRECT : LATEST_RELEASE_PAGE,
    sha256Url: available ? LATEST_SHA_DIRECT : null,
    sizeBytes,
    sha256,
    releasePageUrl,
  };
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
      return await fetchDirectFallback();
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
          const token = (await shaRes.text()).trim().split(/\s+/)[0];
          if (/^[a-f0-9]{64}$/i.test(token)) sha256 = token.toLowerCase();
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
      apkUrl: apkAsset?.browser_download_url ?? data.html_url ?? LATEST_RELEASE_PAGE,
      sha256Url: shaAsset?.browser_download_url ?? null,
      sizeBytes: apkAsset?.size ?? null,
      sha256,
      releasePageUrl: data.html_url ?? RELEASES_PAGE,
    };
  } catch {
    return await fetchDirectFallback();
  }
}

export function formatFileSize(bytes: number | null): string {
  if (!bytes || bytes <= 0) return "~28 MB";
  const mb = bytes / (1024 * 1024);
  return `${mb.toFixed(1)} MB`;
}
