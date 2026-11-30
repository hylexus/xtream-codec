import type { ReactNode } from "react";

import { I18nProvider } from "@heroui/react";
import { I18nextProvider, useTranslation } from "react-i18next";

import { i18n } from "./index.ts";
import { defaultLocale, isLocale } from "./locale.ts";

function ComponentLocale({ children }: { children: ReactNode }) {
  const { i18n } = useTranslation();
  const locale = i18n.resolvedLanguage;

  return (
    <I18nProvider locale={isLocale(locale) ? locale : defaultLocale}>
      {children}
    </I18nProvider>
  );
}

export function LocaleProvider({ children }: { children: ReactNode }) {
  return (
    <I18nextProvider i18n={i18n}>
      <ComponentLocale>{children}</ComponentLocale>
    </I18nextProvider>
  );
}
