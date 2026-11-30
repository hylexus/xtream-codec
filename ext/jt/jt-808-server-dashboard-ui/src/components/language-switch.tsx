import { Button, Dropdown, Label } from "@heroui/react";
import { Languages } from "lucide-react";
import { useTranslation } from "react-i18next";

import { isLocale, locales, saveLocale } from "@/i18n/locale.ts";

export function LanguageSwitch() {
  const { t, i18n } = useTranslation();
  const label = t("app.language");

  return (
    <Dropdown>
      <Dropdown.Trigger>
        <Button isIconOnly aria-label={label} size="sm" variant="ghost">
          <Languages aria-hidden="true" className="size-5" strokeWidth={1.75} />
        </Button>
      </Dropdown.Trigger>
      <Dropdown.Popover className="min-w-48" placement="bottom end">
        <Dropdown.Menu
          disallowEmptySelection
          aria-label={label}
          selectedKeys={[i18n.resolvedLanguage ?? i18n.language]}
          selectionMode="single"
          onSelectionChange={(keys) => {
            if (keys === "all") return;

            const [locale] = keys;

            if (isLocale(locale)) {
              void i18n.changeLanguage(locale);
              saveLocale(locale);
            }
          }}
        >
          {Object.entries(locales).map(([locale, name]) => (
            <Dropdown.Item key={locale} id={locale} textValue={name}>
              <Label className="whitespace-nowrap" lang={locale}>
                {name}
              </Label>
              <Dropdown.ItemIndicator />
            </Dropdown.Item>
          ))}
        </Dropdown.Menu>
      </Dropdown.Popover>
    </Dropdown>
  );
}
