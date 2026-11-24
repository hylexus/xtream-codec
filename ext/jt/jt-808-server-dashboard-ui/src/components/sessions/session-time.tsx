import { Tooltip } from "@heroui/react";

const SESSION_TIMESTAMP = /^\d{4}-\d{2}-\d{2} \d{2}:\d{2}:\d{2}\.\d{3}$/;

function formatElapsedTime(elapsedMs: number) {
  const seconds = Math.floor(elapsedMs / 1000);

  if (seconds < 1) return "刚刚";
  if (seconds < 60) return `${seconds}秒前`;

  const minutes = Math.floor(seconds / 60);
  const remainingSeconds = seconds % 60;

  if (minutes < 60) {
    return remainingSeconds
      ? `${minutes}分${remainingSeconds}秒前`
      : `${minutes}分钟前`;
  }

  const hours = Math.floor(minutes / 60);

  if (hours < 24) return `${hours}小时前`;

  return `${Math.floor(hours / 24)}天前`;
}

export function SessionTime({
  value,
  receivedAt,
}: {
  value?: string | null;
  receivedAt?: number;
}) {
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
    receivedAt == null ? "—" : formatElapsedTime(receivedAt - timestamp);

  return (
    <Tooltip>
      <Tooltip.Trigger className="block max-w-full">
        <time className="flex flex-col text-left tabular-nums" dateTime={iso}>
          <span className="truncate text-sm leading-5">{relativeTime}</span>
          <span className="truncate text-[11px] leading-4 text-muted">
            {value.slice(0, 19)}
          </span>
        </time>
      </Tooltip.Trigger>
      <Tooltip.Content>{value} (GMT+8)</Tooltip.Content>
    </Tooltip>
  );
}
