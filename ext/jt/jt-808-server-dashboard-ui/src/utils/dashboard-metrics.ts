import { formatDateTime } from "@/i18n/format.ts";
import { Metrics } from "@/types";
import { getKeyValue } from "@/utils/get-key-value.ts";

export type MetricSlice = {
  current?: number;
  max?: number;
  total?: number;
  details?: unknown;
};

export const SESSION_METRIC_KEYS = [
  {
    key: "tcpInstructionSession",
    protocolType: "TCP",
    serverKey: "instructionServer",
  },
  {
    key: "tcpAttachmentSession",
    protocolType: "TCP",
    serverKey: "attachmentServer",
  },
  {
    key: "udpInstructionSession",
    protocolType: "UDP",
    serverKey: "instructionServer",
  },
  {
    key: "udpAttachmentSession",
    protocolType: "UDP",
    serverKey: "attachmentServer",
  },
] as const;

export const REQUEST_METRIC_KEYS = [
  {
    key: "tcpInstructionRequest",
    protocolType: "TCP",
  },
  {
    key: "tcpAttachmentRequest",
    protocolType: "TCP",
  },
  {
    key: "udpInstructionRequest",
    protocolType: "UDP",
  },
  {
    key: "udpAttachmentRequest",
    protocolType: "UDP",
  },
] as const;

export const CHANNEL_METRIC_ROWS = SESSION_METRIC_KEYS.map(
  (session, index) => ({
    session,
    request: REQUEST_METRIC_KEYS[index],
  }),
);

export function asMetricSlice(value: unknown): MetricSlice {
  if (value != null && typeof value === "object") {
    return value as MetricSlice;
  }

  return {};
}

export function sliceForKey(metrics: Metrics, key: string): MetricSlice {
  return asMetricSlice(getKeyValue(metrics, key));
}

export function formatSampleTime(locale: string, time: number): string {
  return formatDateTime(locale, time, { timeZone: "UTC", timeStyle: "medium" });
}

function metricNumber(value: unknown): number | null {
  return typeof value === "number" && Number.isFinite(value) ? value : null;
}

function sumMetric(
  metrics: Metrics,
  keys: readonly { key: string }[],
  field: "current" | "total",
): number | null {
  let total = 0;

  for (const { key } of keys) {
    const value = metricNumber(sliceForKey(metrics, key)[field]);

    if (value == null) return null;
    total += value;
  }

  return total;
}

export function sumSessionCurrent(
  metrics: Metrics,
  protocol: "TCP" | "UDP",
): number | null {
  return sumMetric(
    metrics,
    SESSION_METRIC_KEYS.filter((item) => item.protocolType === protocol),
    "current",
  );
}

export function sumRequestTotal(metrics: Metrics): number | null {
  return sumMetric(metrics, REQUEST_METRIC_KEYS, "total");
}

export function subscriberTotal(metrics: Metrics): number | null {
  return metricNumber(metrics.eventPublisher?.subscriber?.total);
}

export function threadCounts(metrics: Metrics) {
  return {
    live: metricNumber(metrics.threads?.live),
    daemon: metricNumber(metrics.threads?.daemon),
    peak: metricNumber(metrics.threads?.peak),
    started: metricNumber(metrics.threads?.started),
  };
}

export type OverviewSample = {
  time: number;
  tcp: number | null;
  udp: number | null;
  sessions: number | null;
  live: number | null;
  daemon: number | null;
};

export function overviewSample(
  metrics: Metrics,
  time: string,
): OverviewSample | null {
  // 服务端时间没有时区，按原始墙钟时间显示，避免浏览器时区影响坐标。
  const timestamp = Date.parse(time.replace(" ", "T") + "Z");

  if (!Number.isFinite(timestamp)) return null;

  const tcp = sumSessionCurrent(metrics, "TCP");
  const udp = sumSessionCurrent(metrics, "UDP");
  const { live, daemon } = threadCounts(metrics);

  return {
    time: timestamp,
    tcp,
    udp,
    sessions: tcp == null || udp == null ? null : tcp + udp,
    live,
    daemon,
  };
}
