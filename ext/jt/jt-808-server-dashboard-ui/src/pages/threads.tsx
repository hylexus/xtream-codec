import { Button, Chip, Drawer, Table } from "@heroui/react";
import { fetchEventSource } from "@microsoft/fetch-event-source";
import clsx from "clsx";
import {
  Activity,
  ChevronRight,
  CircleCheck,
  Clock3,
  Timer,
} from "lucide-react";
import { useEffect, useState } from "react";

import { JsonPreview } from "@/components/json-preview.tsx";
import { PageSection } from "@/components/page-header.tsx";
import { dashboardMetricSuccess } from "@/components/ui/dashboard-typography.tsx";
import { ListCard } from "@/components/ui/list-card.tsx";
import { formatMetric } from "@/utils/dashboard-metrics.ts";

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
  ["xtreamEventPublisherScheduler", "事件发布器"],
  ["xtreamHandlerAdapterNonBlockingScheduler", "非阻塞处理器"],
  ["xtreamHandlerAdapterBlockingScheduler", "阻塞处理器"],
  ["xtreamRequestDispatcherScheduler", "请求分发器"],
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
    label: "执行中",
    icon: Activity,
    tone: activeTone,
  },
  {
    label: "待执行",
    icon: Clock3,
    tone: pendingTone,
  },
  {
    label: "累计完成",
    icon: CircleCheck,
    tone: completedTone,
  },
  {
    label: "平均执行耗时",
    icon: Timer,
    tone: "bg-surface-secondary text-muted",
  },
];

const durationFormatter = new Intl.NumberFormat("zh-CN", {
  maximumFractionDigits: 2,
});

function formatDuration(seconds: number | undefined) {
  if (seconds == null || !Number.isFinite(seconds) || seconds < 0) return "—";
  if (seconds >= 1) return `${durationFormatter.format(seconds)} s`;
  if (seconds === 0 || seconds >= 0.00001) {
    return `${durationFormatter.format(seconds * 1_000)} ms`;
  }
  if (seconds < 0.00000001) return "<0.01 µs";

  return `${durationFormatter.format(seconds * 1_000_000)} µs`;
}

function averageDuration(completed: CompletedMetrics | undefined) {
  const { count, total } = completed ?? {};

  return count != null && count > 0 && total != null
    ? formatDuration(total / count)
    : "—";
}

function SchedulerDetails({ scheduler }: { scheduler: Scheduler }) {
  const { active, pending, completed, submitted } = scheduler.value ?? {};
  const displayName = schedulerNames.get(scheduler.name) ?? scheduler.name;
  const groups = [
    {
      title: "任务耗时",
      metrics: [
        ["执行中任务累计耗时", formatDuration(active?.duration), activeTone],
        ["待执行任务累计等待", formatDuration(pending?.duration), pendingTone],
        ["已完成任务累计耗时", formatDuration(completed?.total), completedTone],
        ["窗口最大执行耗时", formatDuration(completed?.max)],
      ],
    },
    {
      title: "提交次数",
      metrics: [
        ["直接提交", formatMetric(submitted?.direct)],
        ["延迟提交", formatMetric(submitted?.delayed)],
        ["周期任务首次提交", formatMetric(submitted?.periodicInitial)],
        ["周期任务后续执行", formatMetric(submitted?.periodicIteration)],
      ],
    },
  ];

  return (
    <>
      <Drawer.Header className="relative border-b border-separator bg-linear-to-br from-accent-soft to-transparent pr-12">
        <Drawer.Heading className="wrap-anywhere">{displayName}</Drawer.Heading>
        {displayName !== scheduler.name && (
          <p className="font-mono text-xs wrap-anywhere text-muted">
            {scheduler.name}
          </p>
        )}
        {scheduler.remark && (
          <p className="text-sm text-muted">{scheduler.remark}</p>
        )}
        <Drawer.CloseTrigger aria-label="关闭调度器详情" />
      </Drawer.Header>
      <Drawer.Body className="space-y-4">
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
              元数据
            </h3>
            <JsonPreview json={scheduler.metadata} page="threads-metadata" />
          </section>
        )}
      </Drawer.Body>
    </>
  );
}

export const ThreadsPage = () => {
  const [samples, setSamples] = useState(new Map<string, SchedulerSample>());
  const [selected, setSelected] = useState<string | null>(null);
  const [streamStatus, setStreamStatus] = useState<StreamStatus>("connecting");
  const rows = [...samples.values()];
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
    connecting: "正在连接…",
    live: rows.length ? "实时" : "等待首条采样…",
    reconnecting: "正在重连…",
    closed: rows.length ? "指标流已结束" : "暂无调度器指标",
  }[streamStatus];

  return (
    <PageSection>
      <ListCard
        actions={
          latestTime && (
            <div className="flex flex-wrap items-center gap-2 text-xs text-muted tabular-nums">
              <span>最近采样 {latestTime.replace(/\.\d{3}$/, "")}</span>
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
        title="任务总览"
        total={rows.length}
      >
        <Table.Root className="flex min-h-0 flex-col">
          <Table.ScrollContainer className="min-h-0">
            <Table.Content
              aria-label="调度器任务总览"
              className="min-w-[41rem]"
            >
              <Table.Header className="sticky top-0 z-10">
                <Table.Column isRowHeader>调度器</Table.Column>
                {metricColumns.map(({ label, icon: Icon, tone }) => (
                  <Table.Column key={label} className="text-right">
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
                      {label}
                    </span>
                  </Table.Column>
                ))}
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
                  const displayName = schedulerNames.get(name) ?? name;
                  const { active, pending, completed } = scheduler.value ?? {};
                  const average = averageDuration(completed);

                  return (
                    <Table.Row id={name}>
                      <Table.Cell className="py-2.5">
                        <Button
                          aria-haspopup="dialog"
                          aria-label={`查看 ${displayName} 详情`}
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
                              {formatMetric(value)}
                            </Chip>
                          ) : (
                            <span className="text-muted">
                              {formatMetric(value)}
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
                          {formatMetric(completed?.count)}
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
            <Drawer.Dialog className="w-full max-w-lg">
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
