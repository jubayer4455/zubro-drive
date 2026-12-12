import { NextRequest, NextResponse } from "next/server";
import { getLatestReleaseInfo } from "@/lib/release";

export async function GET(
  req: NextRequest,
  context: { params: Promise<{ file: string }> }
) {
  const { file } = await context.params;
  const info = await getLatestReleaseInfo();

  if (file === "ZubroDrive-arm64-v8a.apk.sha256" && info.arm64Sha256Url) {
    return NextResponse.redirect(info.arm64Sha256Url, 302);
  }
  if (file === "ZubroDrive-armeabi-v7a.apk.sha256" && info.armv7Sha256Url) {
    return NextResponse.redirect(info.armv7Sha256Url, 302);
  }
  if (file.endsWith(".sha256") && info.sha256Url) {
    return NextResponse.redirect(info.sha256Url, 302);
  }
  if (file === "ZubroDrive-arm64-v8a.apk" && info.arm64Url) {
    return NextResponse.redirect(info.arm64Url, 302);
  }
  if (file === "ZubroDrive-armeabi-v7a.apk" && info.armv7Url) {
    return NextResponse.redirect(info.armv7Url, 302);
  }
  if (info.available && info.apkUrl.startsWith("https://")) {
    return NextResponse.redirect(info.apkUrl, 302);
  }

  const origin = req.nextUrl.origin;
  return NextResponse.redirect(`${origin}/?release=pending#download`, 302);
}
