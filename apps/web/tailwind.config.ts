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
        canvas: "var(--bg)",
        surface: "var(--surface)",
        well: "var(--well)",
        line: "var(--border)",
        ink: "var(--fg)",
        muted: "var(--muted)",
        accent: "var(--accent)",
        onaccent: "var(--on-accent)",
      },
    },
  },
  plugins: [],
};

export default config;
