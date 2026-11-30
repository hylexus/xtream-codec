import type { TFunction } from "i18next";

import { Tooltip, useLocale } from "@heroui/react";
import { useTranslation } from "react-i18next";

import { formatNumber, formatServerTime } from "@/i18n/format.ts";

const SESSION_TIMESTAMP = /^\d{4}-\d{2}-\d{2} \d{2}:\d{2}:\d{2}\.\d{3}$/;
const preciseTime: Intl.DateTimeFormatOptions = {
  year: "numeric",
  month: "short",
  day: "numeric",
  hour: "numeric",
  minute: "2-digit",
  second: "2-digit",
  fractionalSecondDigits: 3,
};

function formatElapsedTime(elapsedMs: number, locale: string, t: TFunction) {
  const seconds = Math.floor(elapsedMs / 1000);

  if (seconds < 1) return t("time.justNow");
  if (seconds < 60)
    return t("time.secondsAgo", { value: formatNumber(locale, seconds) });

  const minutes = Math.floor(seconds / 60);
  const remainingSeconds = seconds % 60;

  if (minutes < 60) {
    return remainingSeconds
      ? t("time.minutesSecondsAgo", {
          minutes: formatNumber(locale, minutes),
          seconds: formatNumber(locale, remainingSeconds),
        })
      : t("time.minutesAgo", { value: formatNumber(locale, minutes) });
  }

  const hours = Math.floor(minutes / 60);

  if (hours < 24)
    return t("time.hoursAgo", {
      count: hours,
      value: formatNumber(locale, hours),
    });

  const days = Math.floor(hours / 24);

  return t("time.daysAgo", { count: days, value: formatNumber(locale, days) });
}

export function SessionTime({
  value,
  receivedAt,
}: {
  value?: string | null;
  receivedAt?: number;
}) {
  const { t } = useTranslation();
  const { locale } = useLocale();
  const iso = value ? `${value.replace(" ", "T")}+08:00` : "";
  const timestamp =
    value && SESSION_TIMESTAMP.test(value) ? Date.parse(iso) : NaN;

  if (!value || Number.isNaN(timestamp)) {
    return (
      <span
        className="block truncate text-sm text-muted"
        title={value || undefined}
      >
        {value || "—"}
      </span>
    );
  }

  const relativeTime =
    receivedAt == null
      ? "—"
      : formatElapsedTime(receivedAt - timestamp, locale, t);

  return (
    <Tooltip>
      <Tooltip.Trigger className="block max-w-full">
        <time className="flex flex-col text-left tabular-nums" dateTime={iso}>
          <span className="truncate text-sm leading-5">{relativeTime}</span>
          <span className="truncate text-[11px] leading-4 text-muted">
            {formatServerTime(locale, value)}
          </span>
        </time>
      </Tooltip.Trigger>
      <Tooltip.Content>
        {formatServerTime(locale, value, preciseTime)} · UTC+08:00
      </Tooltip.Content>
    </Tooltip>
  );
}
