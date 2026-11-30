import { useEffect, useState } from "react";

type Theme = "dark" | "light" | "system";

const storageKey = "jt808-dashboard.theme";
const colorScheme = "(prefers-color-scheme: dark)";

function initialTheme(): Theme {
  try {
    const stored =
      localStorage.getItem(storageKey) ?? localStorage.getItem("heroui-theme");

    if (stored === "light" || stored === "system") return stored;
  } catch {
    // 存储受限时，当前页面仍可使用主题和语言切换。
  }

  return "dark";
}

let preference = initialTheme();

function resolveTheme(value: Theme, prefersDark: boolean) {
  return value === "system" ? (prefersDark ? "dark" : "light") : value;
}

export function useDashboardTheme() {
  const [theme, setTheme] = useState(preference);
  const [prefersDark, setPrefersDark] = useState(
    () => matchMedia(colorScheme).matches,
  );
  const resolved = resolveTheme(theme, prefersDark);

  useEffect(() => {
    const query = matchMedia(colorScheme);
    const handleChange = (event: MediaQueryListEvent) =>
      setPrefersDark(event.matches);

    query.addEventListener("change", handleChange);

    return () => query.removeEventListener("change", handleChange);
  }, []);

  useEffect(() => {
    const root = document.documentElement;

    root.classList.toggle("dark", resolved === "dark");
    root.classList.toggle("light", resolved === "light");
    root.dataset.theme = resolved;
  }, [resolved]);

  return {
    resolved,
    setTheme(next: "dark" | "light") {
      preference = next;
      setTheme(next);

      try {
        localStorage.setItem(storageKey, next);
      } catch {
        // 当前页面继续使用内存中的选择。
      }
    },
  };
}
