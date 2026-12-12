import type { Config } from "tailwindcss";

const config: Config = {
  content: ["./src/**/*.{js,ts,jsx,tsx,mdx}"],
  theme: {
    extend: {
      fontFamily: {
        sans: ["var(--font-hind)", "var(--font-sans)", "system-ui", "sans-serif"],
        display: ["var(--font-display)", "var(--font-hind)", "sans-serif"],
        mono: ["var(--font-mono)", "monospace"],
      },
      colors: {
        obsidian: "#08090C",
        slatecard: "#101318",
        slatewell: "#0C0E13",
        hairline: "#1E242E",
        bone: "#EFECE6",
        ash: "#949BA7",
        signal: "#22C55E",
      },
    },
  },
  plugins: [],
};

export default config;
