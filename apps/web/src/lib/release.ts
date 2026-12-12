export interface ReleaseInfo {
  available: boolean;
  tag: string;
  version: string;
  publishedAt: string | null;
  apkUrl: string;
  arm64Url: string | null;
  armv7Url: string | null;
  sha256Url: string | null;
  arm64Sha256Url: string | null;
  armv7Sha256Url: string | null;
  sizeBytes: number | null;
  arm64SizeBytes: number | null;
  armv7SizeBytes: number | null;
  sha256: string | null;
  arm64Sha256: string | null;
  armv7Sha256: string | null;
  releasePageUrl: string;
}

const GH_REPO = "jubayer4455/zubro-drive";
const RELEASES_PAGE = `https://github.com/${GH_REPO}/releases`;
const LATEST_RELEASE_PAGE = `${RELEASES_PAGE}/latest`;
const LATEST_APK_DIRECT = `${LATEST_RELEASE_PAGE}/download/ZubroDrive-Android.apk`;
const LATEST_ARM64_DIRECT = `${LATEST_RELEASE_PAGE}/download/ZubroDrive-arm64-v8a.apk`;
const LATEST_ARMV7_DIRECT = `${LATEST_RELEASE_PAGE}/download/ZubroDrive-armeabi-v7a.apk`;
const LATEST_SHA_DIRECT = `${LATEST_RELEASE_PAGE}/download/ZubroDrive-Android.apk.sha256`;
const LATEST_ARM64_SHA_DIRECT = `${LATEST_RELEASE_PAGE}/download/ZubroDrive-arm64-v8a.apk.sha256`;
const LATEST_ARMV7_SHA_DIRECT = `${LATEST_RELEASE_PAGE}/download/ZubroDrive-armeabi-v7a.apk.sha256`;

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

async function fetchShaText(url: string | null): Promise<string | null> {
  if (!url) return null;
  try {
    const res = await fetch(url, { next: { revalidate: 180 } });
    if (!res.ok) return null;
    const token = (await res.text()).trim().split(/\s+/)[0];
    return /^[a-f0-9]{64}$/i.test(token) ? token.toLowerCase() : null;
  } catch {
    return null;
  }
}

async function probeAssetHead(url: string): Promise<number | null> {
  try {
    const res = await fetch(url, {
      method: "HEAD",
      redirect: "follow",
      next: { revalidate: 60 },
    });
    if (!res.ok) return null;
    const len = Number(res.headers.get("content-length") || "0");
    return Number.isFinite(len) && len > 0 ? len : 0;
  } catch {
    return null;
  }
}

async function fetchDirectFallback(): Promise<ReleaseInfo> {
  let tag = "v1.0.0";
  let releasePageUrl = RELEASES_PAGE;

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

  const [univSize, arm64Size, armv7Size, univSha, arm64Sha, armv7Sha] = await Promise.all([
    probeAssetHead(LATEST_APK_DIRECT),
    probeAssetHead(LATEST_ARM64_DIRECT),
    probeAssetHead(LATEST_ARMV7_DIRECT),
    fetchShaText(LATEST_SHA_DIRECT),
    fetchShaText(LATEST_ARM64_SHA_DIRECT),
    fetchShaText(LATEST_ARMV7_SHA_DIRECT),
  ]);

  const available = univSize !== null;
  return {
    available,
    tag,
    version: tag.replace(/^v/, ""),
    publishedAt: null,
    apkUrl: available ? LATEST_APK_DIRECT : LATEST_RELEASE_PAGE,
    arm64Url: arm64Size !== null ? LATEST_ARM64_DIRECT : null,
    armv7Url: armv7Size !== null ? LATEST_ARMV7_DIRECT : null,
    sha256Url: available ? LATEST_SHA_DIRECT : null,
    arm64Sha256Url: arm64Size !== null ? LATEST_ARM64_SHA_DIRECT : null,
    armv7Sha256Url: armv7Size !== null ? LATEST_ARMV7_SHA_DIRECT : null,
    sizeBytes: univSize && univSize > 0 ? univSize : null,
    arm64SizeBytes: arm64Size && arm64Size > 0 ? arm64Size : null,
    armv7SizeBytes: armv7Size && armv7Size > 0 ? armv7Size : null,
    sha256: univSha,
    arm64Sha256: arm64Sha,
    armv7Sha256: armv7Sha,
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
    const arm64Asset = assets.find((a) => a.name === "ZubroDrive-arm64-v8a.apk");
    const armv7Asset = assets.find((a) => a.name === "ZubroDrive-armeabi-v7a.apk");
    const shaAsset = assets.find((a) => a.name === "ZubroDrive-Android.apk.sha256") ?? assets.find((a) => a.name.endsWith(".sha256"));
    const arm64ShaAsset = assets.find((a) => a.name === "ZubroDrive-arm64-v8a.apk.sha256");
    const armv7ShaAsset = assets.find((a) => a.name === "ZubroDrive-armeabi-v7a.apk.sha256");

    let sha256: string | null = null;
    if (data.body) {
      const match = data.body.match(/SHA-256:\*\*?\s*`?([a-f0-9]{64})`?/i);
      if (match) sha256 = match[1].toLowerCase();
    }

    const [fetchedSha, arm64Sha, armv7Sha] = await Promise.all([
      sha256 ? Promise.resolve(sha256) : fetchShaText(shaAsset?.browser_download_url ?? null),
      fetchShaText(arm64ShaAsset?.browser_download_url ?? null),
      fetchShaText(armv7ShaAsset?.browser_download_url ?? null),
    ]);

    const tag = data.tag_name ?? "v1.0.0";
    return {
      available: Boolean(apkAsset),
      tag,
      version: tag.replace(/^v/, ""),
      publishedAt: data.published_at ?? null,
      apkUrl: apkAsset?.browser_download_url ?? data.html_url ?? LATEST_RELEASE_PAGE,
      arm64Url: arm64Asset?.browser_download_url ?? null,
      armv7Url: armv7Asset?.browser_download_url ?? null,
      sha256Url: shaAsset?.browser_download_url ?? null,
      arm64Sha256Url: arm64ShaAsset?.browser_download_url ?? null,
      armv7Sha256Url: armv7ShaAsset?.browser_download_url ?? null,
      sizeBytes: apkAsset?.size ?? null,
      arm64SizeBytes: arm64Asset?.size ?? null,
      armv7SizeBytes: armv7Asset?.size ?? null,
      sha256: fetchedSha,
      arm64Sha256: arm64Sha,
      armv7Sha256: armv7Sha,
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
