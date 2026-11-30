import { createInstance } from "i18next";
import { initReactI18next } from "react-i18next";

import { defaultLocale, initialLocale, isLocale, locales } from "./locale.ts";
import en from "./locales/en.json";
import zhCN from "./locales/zh-CN.json";
import zhHK from "./locales/zh-HK.json";
import zhTW from "./locales/zh-TW.json";

export const i18n = createInstance();

void i18n.use(initReactI18next).init({
  lng: initialLocale(),
  fallbackLng: defaultLocale,
  supportedLngs: Object.keys(locales),
  load: "currentOnly",
  initAsync: false,
  keySeparator: false,
  resources: {
    en: { translation: en },
    "zh-CN": { translation: zhCN },
    "zh-HK": { translation: zhHK },
    "zh-TW": { translation: zhTW },
  },
  interpolation: { escapeValue: false },
});

function updateDocument(language: string) {
  document.documentElement.lang = isLocale(language) ? language : defaultLocale;
  document.title = i18n.t("app.name");
}

i18n.on("languageChanged", updateDocument);
updateDocument(i18n.language);
