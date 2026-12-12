import { NextResponse } from "next/server";
import { getLatestReleaseInfo } from "@/lib/release";

export const revalidate = 60;

export async function GET() {
  const info = await getLatestReleaseInfo();
  return NextResponse.json(info);
}
