import { useTranslation } from "react-i18next";
import {
  Button,
  Chip,
  Drawer,
  type SortDescriptor,
  Table,
  useLocale,
} from "@heroui/react";
import { fetchEventSource } from "@microsoft/fetch-event-source";
import clsx from "clsx";
import {
  Activity,
  ChevronRight,
  CircleCheck,
  Clock3,
  Timer,
} from "lucide-react";
import { useEffect, useMemo, useState } from "react";

import { JsonPreview } from "@/components/json-preview.tsx";
import { PageSection } from "@/components/page-header.tsx";
import { dashboardMetricSuccess } from "@/components/ui/dashboard-typography.tsx";
import { ListCard } from "@/components/ui/list-card.tsx";
import { formatNumber, formatServerTime } from "@/i18n/format.ts";

type CompletedMetrics = { count?: number; total?: number; max?: number };

type Scheduler = {
  name: string;
  remark?: string;
  metadata?: Record<string, unknown>;
  value?: {
    active?: { tasks?: number; duration?: number };
    pending?: { active?: number; duration?: number };
    completed?: CompletedMetrics;
    submitted?: {
      direct?: number;
      delayed?: number;
      periodicInitial?: number;
      periodicIteration?: number;
    };
  };
};

type SchedulerSample = { time: string; value: Scheduler };
type StreamStatus = "connecting" | "live" | "reconnecting" | "closed";

const schedulerNames = new Map([
  ["xtreamEventPublisherScheduler", "scheduler.eventPublisher"],
  ["xtreamHandlerAdapterNonBlockingScheduler", "scheduler.nonBlockingHandler"],
  ["xtreamHandlerAdapterBlockingScheduler", "scheduler.blockingHandler"],
  ["xtreamRequestDispatcherScheduler", "scheduler.dispatcher"],
]);

const activeColor =
  "text-[color:color-mix(in_oklab,var(--accent)_68%,var(--foreground))] dark:text-[color:color-mix(in_oklab,var(--accent)_85%,var(--foreground))]";
const pendingColor =
  "text-[color:color-mix(in_oklab,var(--warning)_52%,var(--foreground))] dark:text-warning";
const completedTone = `bg-success-soft ${dashboardMetricSuccess}`;
const activeTone = `bg-accent-soft ${activeColor}`;
const pendingTone = `bg-warning-soft ${pendingColor}`;

const metricColumns = [
  {
    label: "scheduler.active",
    icon: Activity,
    tone: activeTone,
    allowsSorting: false,
  },
  {
    label: "scheduler.pending",
    icon: Clock3,
    tone: pendingTone,
    allowsSorting: true,
  },
  {
    label: "scheduler.completed",
    icon: CircleCheck,
    tone: completedTone,
    allowsSorting: false,
  },
  {
    label: "scheduler.averageDuration",
    icon: Timer,
    tone: "bg-surface-secondary text-muted",
    allowsSorting: true,
  },
];

const durationOptions = { maximumFractionDigits: 2 };

function formatDuration(locale: string, seconds: number | undefined) {
  if (seconds == null || !Number.isFinite(seconds) || seconds < 0) return "—";
  if (seconds >= 1)
    return `${formatNumber(locale, seconds, durationOptions)} s`;
  if (seconds === 0 || seconds >= 0.00001) {
    return `${formatNumber(locale, seconds * 1_000, durationOptions)} ms`;
  }
  if (seconds < 0.00000001)
    return `<${formatNumber(locale, 0.01, durationOptions)} µs`;

  return `${formatNumber(locale, seconds * 1_000_000, durationOptions)} µs`;
}

function averageDuration(completed: CompletedMetrics | undefined) {
  const { count, total } = completed ?? {};

  return count != null && count > 0 && total != null
    ? total / count
    : undefined;
}

function SchedulerDetails({ scheduler }: { scheduler: Scheduler }) {
  const { t } = useTranslation();
  const { locale } = useLocale();
  const { active, pending, completed, submitted } = scheduler.value ?? {};
  const nameKey = schedulerNames.get(scheduler.name);
  const displayName = nameKey ? t(nameKey) : scheduler.name;
  const groups = [
    {
      title: t("scheduler.timings"),
      metrics: [
        [
          t("scheduler.activeDuration"),
          formatDuration(locale, active?.duration),
          activeTone,
        ],
        [
          t("scheduler.pendingDuration"),
          formatDuration(locale, pending?.duration),
          pendingTone,
        ],
        [
          t("scheduler.completedDuration"),
          formatDuration(locale, completed?.total),
          completedTone,
        ],
        [t("scheduler.windowMax"), formatDuration(locale, completed?.max)],
      ],
    },
    {
      title: t("scheduler.submissions"),
      metrics: [
        [t("scheduler.direct"), formatNumber(locale, submitted?.direct)],
        [t("scheduler.delayed"), formatNumber(locale, submitted?.delayed)],
        [
          t("scheduler.periodicInitial"),
          formatNumber(locale, submitted?.periodicInitial),
        ],
        [
          t("scheduler.periodicIteration"),
          formatNumber(locale, submitted?.periodicIteration),
        ],
      ],
    },
  ];

  return (
    <>
      <Drawer.Header className="shrink-0 flex-row items-start gap-3 border-b border-separator pb-4">
        <span
          aria-hidden="true"
          className="grid size-8 shrink-0 place-items-center rounded-lg bg-accent-soft text-accent"
        >
          <Activity className="size-4" />
        </span>
        <div className="min-w-0 flex-1">
          <Drawer.Heading className="text-lg/8 font-semibold wrap-anywhere">
            {displayName}
          </Drawer.Heading>
          {displayName !== scheduler.name && (
            <p className="font-mono text-xs/5 wrap-anywhere text-muted">
              {scheduler.name}
            </p>
          )}
          {scheduler.remark && (
            <p className="mt-1.5 text-sm/5 wrap-anywhere text-muted">
              {scheduler.remark}
            </p>
          )}
        </div>
        <Drawer.CloseTrigger
          aria-label={t("scheduler.closeDetails")}
          className="static shrink-0"
        />
      </Drawer.Header>
      <Drawer.Body className="mt-3 space-y-4">
        {groups.map(({ title, metrics }) => (
          <section key={title}>
            <h3 className="mb-2 text-sm font-semibold text-foreground">
              {title}
            </h3>
            <dl className="grid grid-cols-2 gap-2">
              {metrics.map(([label, value, tone]) => {
                const muted =
                  value === "—" || value === "0" || value === "0 ms";

                return (
                  <div
                    key={label}
                    className={clsx(
                      "min-w-0 rounded-xl px-3 py-2.5",
                      (!muted && tone) || "bg-surface-secondary",
                    )}
                  >
                    <dt className="text-xs text-muted">{label}</dt>
                    <dd
                      className={clsx(
                        "mt-1 text-lg font-semibold wrap-anywhere tabular-nums",
                        muted ? "text-muted" : !tone && "text-foreground",
                      )}
                    >
                      {value}
                    </dd>
                  </div>
                );
              })}
            </dl>
          </section>
        ))}
        {scheduler.metadata && Object.keys(scheduler.metadata).length > 0 && (
          <section>
            <h3 className="mb-2 text-sm font-semibold text-foreground">
              {t("common.metadata")}
            </h3>
            <JsonPreview json={scheduler.metadata} page="threads-metadata" />
          </section>
        )}
      </Drawer.Body>
    </>
  );
}

export const ThreadsPage = () => {
  const { t } = useTranslation();
  const { locale } = useLocale();
  const [samples, setSamples] = useState(new Map<string, SchedulerSample>());
  const [selected, setSelected] = useState<string | null>(null);
  const [streamStatus, setStreamStatus] = useState<StreamStatus>("connecting");
  const [sort, setSort] = useState<SortDescriptor>();
  const rows = useMemo(() => {
    const nextRows = [...samples.values()];

    if (!sort) return nextRows;

    const descending = sort.direction === "descending";
    const missing = descending ? -Infinity : Infinity;
    const sortValue = ({ value: scheduler }: SchedulerSample) => {
      const metric =
        sort.column === "scheduler.pending"
          ? scheduler.value?.pending?.active
          : averageDuration(scheduler.value?.completed);

      return metric != null && metric >= 0 && Number.isFinite(metric)
        ? metric
        : missing;
    };

    return nextRows.sort((left, right) => {
      const leftMetric = sortValue(left);
      const rightMetric = sortValue(right);

      if (leftMetric === rightMetric) return 0;

      return descending ? rightMetric - leftMetric : leftMetric - rightMetric;
    });
  }, [samples, sort]);
  const latestTime = rows.reduce(
    (latest, { time }) => (time > latest ? time : latest),
    "",
  );
  const selectedScheduler = selected ? samples.get(selected)?.value : undefined;

  useEffect(() => {
    const controller = new AbortController();

    void fetchEventSource(
      `${import.meta.env.VITE_API_DASHBOARD_V1}metrics/schedulers`,
      {
        signal: controller.signal,
        async onopen(response) {
          if (response.status === 204) {
            setStreamStatus("closed");
            controller.abort();

            return;
          }
          if (
            !response.ok ||
            !response.headers
              .get("content-type")
              ?.startsWith("text/event-stream")
          ) {
            throw new Error("调度器指标接口未返回事件流");
          }
          setStreamStatus("live");
        },
        onmessage(event) {
          if (!event.data) return;

          const sample = JSON.parse(event.data) as SchedulerSample | null;

          if (
            typeof sample?.value?.name !== "string" ||
            typeof sample.time !== "string"
          )
            return;

          setSamples((previous) =>
            new Map(previous).set(sample.value.name, sample),
          );
        },
        onclose() {
          setStreamStatus("closed");
        },
        onerror() {
          setStreamStatus("reconnecting");

          return 2_500;
        },
      },
    ).catch(() => {
      if (!controller.signal.aborted) setStreamStatus("closed");
    });

    return () => controller.abort();
  }, []);

  const streamLabel = {
    connecting: t("stream.opening"),
    live: rows.length ? t("stream.live") : t("stream.firstSample"),
    reconnecting: t("stream.retrying"),
    closed: rows.length ? t("stream.ended") : t("scheduler.noMetrics"),
  }[streamStatus];

  return (
    <PageSection>
      <ListCard
        actions={
          latestTime && (
            <div className="flex flex-wrap items-center gap-2 text-xs text-muted tabular-nums">
              <span>
                {t("scheduler.lastSample", {
                  time: formatServerTime(locale, latestTime),
                })}
              </span>
              <span role="status">
                <Chip
                  className={clsx(
                    streamStatus === "live" && dashboardMetricSuccess,
                    streamStatus === "reconnecting" && pendingColor,
                  )}
                  color={
                    streamStatus === "live"
                      ? "success"
                      : streamStatus === "reconnecting"
                        ? "warning"
                        : "default"
                  }
                  size="sm"
                  variant="soft"
                >
                  <span className="inline-flex items-center gap-1.5">
                    <span
                      aria-hidden="true"
                      className="size-1.5 rounded-full bg-current"
                    />
                    {streamLabel}
                  </span>
                </Chip>
              </span>
            </div>
          )
        }
        title={t("scheduler.overview")}
        total={rows.length}
      >
        <Table.Root className="flex min-h-0 flex-col">
          <Table.ScrollContainer className="min-h-0">
            <Table.Content
              aria-label={t("scheduler.taskOverview")}
              className="min-w-[41rem]"
              sortDescriptor={sort}
              onSortChange={(nextSort) => {
                setSort(
                  nextSort.column === sort?.column
                    ? nextSort
                    : { ...nextSort, direction: "descending" },
                );
              }}
            >
              <Table.Header className="sticky top-0 z-10">
                <Table.Column isRowHeader>{t("common.scheduler")}</Table.Column>
                {metricColumns.map(
                  ({ label, icon: Icon, tone, allowsSorting }) => {
                    const content = (
                      <span className="inline-flex items-center gap-1.5 whitespace-nowrap">
                        <span
                          aria-hidden="true"
                          className={clsx(
                            "grid size-5 place-items-center rounded-md",
                            tone,
                          )}
                        >
                          <Icon className="size-3" />
                        </span>
                        {t(label)}
                      </span>
                    );

                    return (
                      <Table.Column
                        key={label}
                        allowsSorting={allowsSorting}
                        className="text-right"
                        id={label}
                      >
                        {allowsSorting
                          ? ({ sortDirection }) => (
                              <Table.SortableColumnHeader
                                className={clsx(
                                  "justify-end gap-1.5",
                                  sortDirection && "text-accent",
                                )}
                                sortDirection={sortDirection}
                              >
                                {content}
                              </Table.SortableColumnHeader>
                            )
                          : content}
                      </Table.Column>
                    );
                  },
                )}
              </Table.Header>
              <Table.Body
                items={rows}
                renderEmptyState={() => (
                  <p className="px-4 py-8 text-sm text-muted" role="status">
                    {streamLabel}
                  </p>
                )}
              >
                {({ value: scheduler }) => {
                  const { name } = scheduler;
                  const nameKey = schedulerNames.get(name);
                  const displayName = nameKey ? t(nameKey) : name;
                  const { active, pending, completed } = scheduler.value ?? {};
                  const average = formatDuration(
                    locale,
                    averageDuration(completed),
                  );

                  return (
                    <Table.Row id={name}>
                      <Table.Cell className="py-2.5">
                        <Button
                          aria-haspopup="dialog"
                          aria-label={t("scheduler.viewDetails", {
                            name: displayName,
                          })}
                          className="group h-auto max-w-sm gap-2 rounded-lg px-1 py-0.5 text-left whitespace-normal hover:text-accent"
                          variant="ghost"
                          onPress={() => setSelected(name)}
                        >
                          <span className="flex min-w-0 flex-col gap-0.5">
                            <span className="font-semibold wrap-anywhere">
                              {displayName}
                            </span>
                            {displayName !== name && (
                              <span className="font-mono text-xs wrap-anywhere text-muted">
                                {name}
                              </span>
                            )}
                          </span>
                          <ChevronRight
                            aria-hidden="true"
                            className="size-3.5 shrink-0 text-muted group-hover:text-accent"
                          />
                        </Button>
                      </Table.Cell>
                      {(
                        [
                          [active?.tasks, "accent", activeColor],
                          [pending?.active, "warning", pendingColor],
                        ] as const
                      ).map(([value, color, textColor]) => (
                        <Table.Cell
                          key={color}
                          className="text-right tabular-nums"
                        >
                          {value != null && value > 0 ? (
                            <Chip
                              className={clsx(
                                "min-w-8 justify-center font-semibold",
                                textColor,
                              )}
                              color={color}
                              size="sm"
                              variant="soft"
                            >
                              {formatNumber(locale, value)}
                            </Chip>
                          ) : (
                            <span className="text-muted">
                              {formatNumber(locale, value)}
                            </span>
                          )}
                        </Table.Cell>
                      ))}
                      <Table.Cell className="text-right tabular-nums">
                        <span
                          className={clsx(
                            completed?.count != null && completed.count > 0
                              ? ["font-semibold", dashboardMetricSuccess]
                              : "text-muted",
                          )}
                        >
                          {formatNumber(locale, completed?.count)}
                        </span>
                      </Table.Cell>
                      <Table.Cell className="text-right tabular-nums">
                        <span
                          className={
                            average === "—" || average === "0 ms"
                              ? "text-muted"
                              : "font-medium"
                          }
                        >
                          {average}
                        </span>
                      </Table.Cell>
                    </Table.Row>
                  );
                }}
              </Table.Body>
            </Table.Content>
          </Table.ScrollContainer>
        </Table.Root>
      </ListCard>
      <Drawer
        isOpen={selectedScheduler != null}
        onOpenChange={(open) => {
          if (!open) setSelected(null);
        }}
      >
        <Drawer.Backdrop>
          <Drawer.Content placement="right">
            <Drawer.Dialog className="w-full max-w-lg p-4 sm:p-6">
              {selectedScheduler && (
                <SchedulerDetails scheduler={selectedScheduler} />
              )}
            </Drawer.Dialog>
          </Drawer.Content>
        </Drawer.Backdrop>
      </Drawer>
    </PageSection>
  );
};
