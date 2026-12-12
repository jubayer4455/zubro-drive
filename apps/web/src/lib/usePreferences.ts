"use client";

import { useEffect, useState } from "react";
import { Lang, WebTheme, useThemeStorageKey, useToggleStorageKey } from "@/lib/i18n";

function applyResolvedTheme(pref: WebTheme) {
  const prefersDark =
    typeof window !== "undefined" &&
    window.matchMedia("(prefers-color-scheme: dark)").matches;
  const resolved = pref === "system" ? (prefersDark ? "dark" : "light") : pref;
  document.documentElement.setAttribute("data-theme", resolved);
  document.documentElement.setAttribute("data-theme-mode", pref);
}

export function useWebPreferences() {
  const langKey = useToggleStorageKey();
  const themeKey = useThemeStorageKey();
  const [lang, setLang] = useState<Lang>("bn");
  const [theme, setTheme] = useState<WebTheme>("system");

  useEffect(() => {
    const savedLang = window.localStorage.getItem(langKey);
    if (savedLang === "bn" || savedLang === "en") setLang(savedLang);

    const savedTheme = window.localStorage.getItem(themeKey);
    const initialTheme: WebTheme =
      savedTheme === "light" || savedTheme === "dark" || savedTheme === "system"
        ? savedTheme
        : "system";
    setTheme(initialTheme);
    applyResolvedTheme(initialTheme);
  }, [langKey, themeKey]);

  useEffect(() => {
    const media = window.matchMedia("(prefers-color-scheme: dark)");
    const onSystemChange = () => {
      if (theme === "system") {
        applyResolvedTheme("system");
      }
    };
    media.addEventListener("change", onSystemChange);
    return () => media.removeEventListener("change", onSystemChange);
  }, [theme]);

  const toggleLang = () => {
    const next: Lang = lang === "bn" ? "en" : "bn";
    setLang(next);
    window.localStorage.setItem(langKey, next);
  };

  const toggleTheme = () => {
    const next: WebTheme =
      theme === "system" ? "light" : theme === "light" ? "dark" : "system";
    setTheme(next);
    window.localStorage.setItem(themeKey, next);
    applyResolvedTheme(next);
  };

  return { lang, theme, toggleLang, toggleTheme };
}
