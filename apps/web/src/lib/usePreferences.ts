"use client";

import { useEffect, useState } from "react";
import { Lang, WebTheme, useThemeStorageKey, useToggleStorageKey } from "@/lib/i18n";

export function useWebPreferences() {
  const langKey = useToggleStorageKey();
  const themeKey = useThemeStorageKey();
  const [lang, setLang] = useState<Lang>("bn");
  const [theme, setTheme] = useState<WebTheme>("light");

  useEffect(() => {
    const savedLang = window.localStorage.getItem(langKey);
    if (savedLang === "bn" || savedLang === "en") setLang(savedLang);

    const savedTheme = window.localStorage.getItem(themeKey);
    const resolvedTheme: WebTheme = savedTheme === "dark" ? "dark" : "light";
    setTheme(resolvedTheme);
    document.documentElement.setAttribute("data-theme", resolvedTheme);
  }, [langKey, themeKey]);

  const toggleLang = () => {
    const next: Lang = lang === "bn" ? "en" : "bn";
    setLang(next);
    window.localStorage.setItem(langKey, next);
  };

  const toggleTheme = () => {
    const next: WebTheme = theme === "light" ? "dark" : "light";
    setTheme(next);
    window.localStorage.setItem(themeKey, next);
    document.documentElement.setAttribute("data-theme", next);
  };

  return { lang, theme, toggleLang, toggleTheme };
}
