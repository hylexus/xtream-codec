import { Switch } from "@heroui/react";
import { useTranslation } from "react-i18next";

import { LuMoonIcon, LuSunIcon } from "@/components/icons.tsx";
import { useDashboardTheme } from "@/hooks/use-dashboard-theme.ts";

export const ThemeSwitch = () => {
  const { t } = useTranslation();
  const { resolved, setTheme } = useDashboardTheme();

  return (
    <Switch
      aria-label={t("app.lightTheme")}
      isSelected={resolved === "light"}
      size="lg"
      onChange={(isSelected) => {
        setTheme(isSelected ? "light" : "dark");
      }}
    >
      <Switch.Content>
        <Switch.Control>
          <Switch.Thumb>
            {resolved === "light" ? (
              <LuSunIcon className="text-sm" />
            ) : (
              <LuMoonIcon className="text-sm" />
            )}
          </Switch.Thumb>
        </Switch.Control>
      </Switch.Content>
    </Switch>
  );
};
