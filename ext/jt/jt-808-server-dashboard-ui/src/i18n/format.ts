// Etc/GMT 时区名沿用 POSIX 的符号约定，Etc/GMT-8 表示 UTC+08:00。
export const SERVER_TIME_ZONE = "Etc/GMT-8";

const numbers = new Map<string, Intl.NumberFormat>();
const dates = new Map<string, Intl.DateTimeFormat>();

export function formatNumber(
  locale: string,
  value: number | null | undefined,
  options: Intl.NumberFormatOptions = {},
): string {
  if (value == null || !Number.isFinite(value)) return "—";

  const key = JSON.stringify([locale, options]);
  let formatter = numbers.get(key);

  if (!formatter) {
    formatter = new Intl.NumberFormat(locale, {
      ...options,
      useGrouping: locale === "zh-CN" ? false : options.useGrouping,
    });
    numbers.set(key, formatter);
  }

  if (locale !== "zh-CN") return formatter.format(value);

  return formatter
    .formatToParts(value)
    .map(({ type, value: part }) =>
      type === "integer" ? part.replace(/\B(?=(\d{4})+$)/g, ",") : part,
    )
    .join("");
}

export function formatDateTime(
  locale: string,
  value: number | Date,
  options: Intl.DateTimeFormatOptions,
): string {
  if (!Number.isFinite(Number(value))) return "—";

  const key = JSON.stringify([locale, options]);
  let formatter = dates.get(key);

  if (!formatter) {
    formatter = new Intl.DateTimeFormat(locale, options);
    dates.set(key, formatter);
  }

  return formatter.format(value);
}

export function parseServerTime(value: string): number {
  const iso = value.replace(" ", "T");

  return Date.parse(
    /(?:Z|[+-]\d{2}:?\d{2})$/i.test(iso) ? iso : `${iso}+08:00`,
  );
}

export function formatServerTime(
  locale: string,
  value: string,
  options: Intl.DateTimeFormatOptions = {
    dateStyle: "medium",
    timeStyle: "medium",
  },
): string {
  const timestamp = parseServerTime(value);

  return Number.isFinite(timestamp)
    ? formatDateTime(locale, timestamp, {
        timeZone: SERVER_TIME_ZONE,
        ...options,
      })
    : value;
}
