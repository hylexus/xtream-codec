import { useTranslation } from "react-i18next";
import { Button, Card, Tooltip, useLocale } from "@heroui/react";
import { RefreshCw } from "lucide-react";
import { type KeyboardEvent, useRef, useState } from "react";
import useSWR from "swr";

import { THREAD_LIVE_COLOR } from "@/components/dashboard/chart-theme.ts";
import {
  DashboardCard,
  DashboardCardBody,
} from "@/components/ui/dashboard-card.tsx";
import {
  formatDateTime,
  formatNumber,
  formatServerTime,
  parseServerTime,
  SERVER_TIME_ZONE,
} from "@/i18n/format.ts";
import { request } from "@/utils/request.ts";

type Bucket = {
  startTime: string;
  requestCount: number | null;
  peakOnlineSessions: number | null;
  requestPartial: boolean;
  sessionPartial: boolean;
};

type Snapshot = {
  snapshotTime: string;
  sampleIntervalSeconds: number;
  buckets: Bucket[];
};

const METRICS = {
  requestCount: {
    label: "dashboard.requests",
    partial: "requestPartial",
    color: THREAD_LIVE_COLOR,
  },
  peakOnlineSessions: {
    label: "heatmap.sessionPeak",
    partial: "sessionPartial",
    color: "var(--chart-primary)",
  },
} as const;

const HOURS = Array.from({ length: 24 }, (_, hour) =>
  String(hour).padStart(2, "0"),
);
const COLOR_LEVELS = [0, 25, 47, 70, 92];

export function DashboardHeatmaps() {
  const { t } = useTranslation();
  const { data, error, isValidating, mutate } = useSWR(
    "metrics/heatmap",
    (path) => request<Snapshot>({ path, method: "GET" }),
    {
      revalidateOnFocus: false,
      revalidateOnReconnect: false,
      shouldRetryOnError: false,
    },
  );

  return (
    <section
      aria-labelledby="dashboard-heatmaps"
      className="@container min-w-0"
    >
      <div className="mb-2 flex items-center justify-between gap-2 px-1">
        <div className="flex flex-wrap items-baseline gap-x-3 gap-y-0.5">
          <h2 className="text-sm font-semibold" id="dashboard-heatmaps">
            {t("heatmap.title")}
          </h2>
          <p className="text-xs text-muted">{t("heatmap.period")}</p>
        </div>
        <Tooltip>
          <Button
            isIconOnly
            aria-label={t("heatmap.refresh")}
            isPending={isValidating}
            size="sm"
            variant="ghost"
            onPress={() => void mutate()}
          >
            <RefreshCw
              aria-hidden="true"
              className={isValidating ? "motion-safe:animate-spin" : undefined}
            />
          </Button>
          <Tooltip.Content>{t("heatmap.refresh")}</Tooltip.Content>
        </Tooltip>
      </div>
      {data ? (
        <div className="grid grid-cols-1 gap-3 @min-[58rem]:grid-cols-2">
          <HeatmapGrid
            key={`requests-${data.buckets[0]?.startTime}`}
            metric="requestCount"
            snapshot={data}
          />
          <HeatmapGrid
            key={`sessions-${data.buckets[0]?.startTime}`}
            metric="peakOnlineSessions"
            snapshot={data}
          />
        </div>
      ) : null}
      {error || !data ? (
        <p className="px-1 py-2 text-sm text-muted" role="status">
          {error
            ? data
              ? t("heatmap.refreshFailed")
              : t("heatmap.loadFailed")
            : t("heatmap.loading")}
        </p>
      ) : null}
    </section>
  );
}

function HeatmapGrid({
  metric,
  snapshot,
}: {
  metric: keyof typeof METRICS;
  snapshot: Snapshot;
}) {
  const { t } = useTranslation();
  const { locale } = useLocale();
  const { buckets, snapshotTime } = snapshot;
  const table = useRef<HTMLTableElement>(null);
  const [active, setActive] = useState(buckets.length - 1);
  const [hovered, setHovered] = useState<number>();
  const { label: labelKey, partial, color } = METRICS[metric];
  const label = t(labelKey);
  const maximum = Math.max(0, ...buckets.map((bucket) => bucket[metric] ?? 0));
  const heatColor = (strength: number) =>
    `color-mix(in oklab, ${color} ${strength}%, var(--default))`;
  const dates = new Map<string, Map<string, number>>();

  buckets.forEach(({ startTime }, index) => {
    const date = startTime.slice(0, 10);
    const hours = dates.get(date) ?? new Map<string, number>();

    hours.set(startTime.slice(11, 13), index);
    dates.set(date, hours);
  });

  const current = buckets[hovered ?? active];

  function describe(bucket: Bucket) {
    const start = parseServerTime(bucket.startTime);
    const end = start + 3_600_000;
    const options = { timeZone: SERVER_TIME_ZONE, timeStyle: "short" } as const;
    const date = formatDateTime(locale, start, {
      timeZone: SERVER_TIME_ZONE,
      dateStyle: "medium",
    });
    const timeRange = `${formatDateTime(locale, start, options)}–${formatDateTime(locale, end, options)}`;
    const value = bucket[metric];
    const summary =
      value == null
        ? t("heatmap.noSample")
        : `${label} ${formatNumber(locale, value)}`;
    const coverage = bucket[partial] ? ` · ${t("heatmap.partial")}` : "";

    return `${date} ${timeRange} · ${summary}${coverage}`;
  }

  function moveFocus(event: KeyboardEvent<HTMLButtonElement>, index: number) {
    const steps: Record<string, number> = {
      ArrowLeft: -1,
      ArrowRight: 1,
      ArrowUp: -24,
      ArrowDown: 24,
    };
    const step = steps[event.key];

    if (step == null) return;

    event.preventDefault();
    setHovered(undefined);
    const next = Math.min(buckets.length - 1, Math.max(0, index + step));

    table.current
      ?.querySelector<HTMLButtonElement>(`[data-bucket-index="${next}"]`)
      ?.focus();
  }

  return (
    <DashboardCard className="min-w-0 gap-1 p-3 sm:p-4">
      <Card.Header className="flex-row flex-wrap items-baseline gap-x-3">
        <Card.Title className="font-semibold">{label}</Card.Title>
        {metric === "peakOnlineSessions" ? (
          <Card.Description className="text-xs">
            {t("heatmap.interval", {
              count: snapshot.sampleIntervalSeconds,
              seconds: formatNumber(locale, snapshot.sampleIntervalSeconds),
            })}
          </Card.Description>
        ) : null}
      </Card.Header>
      <DashboardCardBody>
        <div className="max-w-full overflow-x-auto pb-1">
          <table
            ref={table}
            aria-label={t("heatmap.hourly", { label })}
            className="w-full min-w-[26rem] table-fixed border-separate border-spacing-[3px] text-[0.625rem] tabular-nums"
            onMouseLeave={() => setHovered(undefined)}
          >
            <thead>
              <tr className="text-muted">
                <th className="w-14 text-left font-medium" scope="col">
                  {t("heatmap.date")}
                </th>
                {HOURS.map((hour) => (
                  <th key={hour} className="font-normal" scope="col">
                    {hour}
                  </th>
                ))}
              </tr>
            </thead>
            <tbody>
              {[...dates].map(([date, hours]) => (
                <tr key={date}>
                  <th
                    className="text-left text-xs font-medium text-muted"
                    scope="row"
                  >
                    {formatServerTime(locale, `${date}T00:00:00`, {
                      month: "numeric",
                      day: "numeric",
                    })}
                  </th>
                  {HOURS.map((hour) => {
                    const index = hours.get(hour);

                    if (index == null) return <td key={hour} />;

                    const bucket = buckets[index];
                    const value = bucket[metric];
                    const level =
                      value == null || value === 0
                        ? 0
                        : Math.ceil(
                            Math.sqrt(value / maximum) *
                              (COLOR_LEVELS.length - 1),
                          );

                    return (
                      <td key={hour} className="p-0">
                        <button
                          aria-label={describe(bucket)}
                          className="block aspect-square w-full rounded-[3px] border border-separator focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-focus"
                          data-bucket-index={index}
                          style={{
                            background:
                              value == null
                                ? "repeating-linear-gradient(135deg, transparent 0 4px, var(--separator) 4px 5px)"
                                : heatColor(COLOR_LEVELS[level]),
                            borderStyle:
                              value != null && bucket[partial]
                                ? "dashed"
                                : undefined,
                          }}
                          tabIndex={index === active ? 0 : -1}
                          type="button"
                          onClick={() => setActive(index)}
                          onFocus={() => setActive(index)}
                          onKeyDown={(event) => moveFocus(event, index)}
                          onMouseEnter={() => setHovered(index)}
                        />
                      </td>
                    );
                  })}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        <div className="mt-1 flex flex-col gap-2 px-[3px] text-xs text-muted">
          {current ? (
            <div className="tabular-nums text-foreground">
              {describe(current)}
              {current.startTime.slice(0, 13) === snapshotTime.slice(0, 13)
                ? ` · ${t("heatmap.asOf", { time: formatServerTime(locale, snapshotTime, { timeStyle: "medium" }) })}`
                : null}
            </div>
          ) : null}
          <div className="flex flex-wrap items-center justify-end gap-1.5">
            <span>0</span>
            <span aria-hidden="true" className="flex gap-[3px]">
              {COLOR_LEVELS.map((strength) => (
                <span
                  key={strength}
                  className="size-2.5 rounded-[2px]"
                  style={{ background: heatColor(strength) }}
                />
              ))}
            </span>
            <span>{formatNumber(locale, maximum)}</span>
            <span className="ml-2">{t("heatmap.legend")}</span>
          </div>
        </div>
      </DashboardCardBody>
    </DashboardCard>
  );
}
