import { useTranslation } from "react-i18next";
import { Spinner } from "@heroui/react";

export function LoadingPanel() {
  const { t } = useTranslation();

  return (
    <div
      className="flex min-h-48 items-center justify-center p-12"
      role="status"
    >
      <Spinner aria-label={t("common.loading")} size="lg" />
    </div>
  );
}
