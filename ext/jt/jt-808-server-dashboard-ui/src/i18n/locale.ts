export const locales = {
  "zh-CN": "简体中文",
  "zh-TW": "繁體中文（台灣）",
  "zh-HK": "繁體中文（香港）",
  en: "English",
} as const;

export type Locale = keyof typeof locales;

export const defaultLocale: Locale = "zh-CN";
const storageKey = "jt808-dashboard.locale";

export function isLocale(value: unknown): value is Locale {
  return typeof value === "string" && Object.hasOwn(locales, value);
}

export function resolveLocale(languages: readonly string[]): Locale {
  for (const language of languages) {
    try {
      const { language: code, region, script } = new Intl.Locale(language);

      if (code === "en") return "en";
      if (code !== "zh") continue;
      if (region === "TW") return "zh-TW";
      if (region === "HK") return "zh-HK";

      return script === "Hant" ? "zh-TW" : "zh-CN";
    } catch {
      // 跳过无法解析的语言标签。
    }
  }

  return defaultLocale;
}

export function initialLocale(): Locale {
  try {
    const saved = localStorage.getItem(storageKey);

    if (isLocale(saved)) return saved;
  } catch {
    // 浏览器限制本地存储时，仍可按浏览器语言初始化。
  }

  return resolveLocale(
    navigator.languages.length ? navigator.languages : [navigator.language],
  );
}

export function saveLocale(locale: Locale) {
  try {
    localStorage.setItem(storageKey, locale);
  } catch {
    // 当前页面的语言选择由翻译实例保存。
  }
}
