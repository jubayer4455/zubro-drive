import { NextRequest, NextResponse } from "next/server";
import { getLatestReleaseInfo } from "@/lib/release";

export async function GET(
  req: NextRequest,
  context: { params: Promise<{ file: string }> }
) {
  const { file } = await context.params;
  const info = await getLatestReleaseInfo();

  if (file.endsWith(".sha256") && info.sha256Url) {
    return NextResponse.redirect(info.sha256Url, 302);
  }

  if (info.available && info.apkUrl.startsWith("https://")) {
    return NextResponse.redirect(info.apkUrl, 302);
  }

  const origin = req.nextUrl.origin;
  return NextResponse.redirect(`${origin}/?release=pending#download`, 302);
}
