import { getLatestReleaseInfo } from "@/lib/release";
import { HomeClient } from "@/components/HomeClient";

export const revalidate = 60;

export default async function HomePage() {
  const release = await getLatestReleaseInfo();
  return <HomeClient release={release} />;
}
