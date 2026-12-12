/** @type {import('next').NextConfig} */
const nextConfig = {
  reactStrictMode: true,
  async redirects() {
    return [
      {
        source: "/apk",
        destination: "/download/ZubroDrive-Android.apk",
        permanent: false,
      },
    ];
  },
};

export default nextConfig;
