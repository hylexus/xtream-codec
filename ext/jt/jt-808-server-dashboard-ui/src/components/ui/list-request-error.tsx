import { useTranslation } from "react-i18next";
import { Button, useLocale } from "@heroui/react";
import { CircleAlert } from "lucide-react";

import { formatDateTime } from "@/i18n/format.ts";

type ListRequestErrorProps = {
  receivedAt?: number;
  retrying: boolean;
  onRetry: () => void;
};

export function ListRequestError({
  receivedAt,
  retrying,
  onRetry,
}: ListRequestErrorProps) {
  const { t } = useTranslation();
  const { locale } = useLocale();
  const lastResult = receivedAt == null ? undefined : new Date(receivedAt);

  return (
    <div className="mb-2 flex shrink-0 flex-wrap items-center gap-x-3 gap-y-2 rounded-xl bg-danger-soft px-3 py-2 text-sm">
      <div
        className="flex grow flex-wrap items-center gap-x-2 gap-y-1"
        role="status"
      >
        <CircleAlert
          aria-hidden="true"
          className="size-4 shrink-0 text-danger"
        />
        <span className="font-medium text-danger">
          {lastResult ? t("common.refreshFailed") : t("common.loadFailed")}
        </span>
        {lastResult ? (
          <time
            className="text-xs text-muted tabular-nums"
            dateTime={lastResult.toISOString()}
          >
            {t("common.lastUpdated", {
              time: formatDateTime(locale, lastResult, { timeStyle: "medium" }),
            })}
          </time>
        ) : null}
      </div>
      <Button
        isPending={retrying}
        size="sm"
        variant="secondary"
        onPress={onRetry}
      >
        {t("common.retry")}
      </Button>
    </div>
  );
}
