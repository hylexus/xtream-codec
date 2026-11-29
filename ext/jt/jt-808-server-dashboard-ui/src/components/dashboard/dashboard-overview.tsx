import { Chip } from "@heroui/react";
import { ArrowUpRight, Cable, Layers3, Radio, Workflow } from "lucide-react";
import { NavLink, useRouteLoaderData } from "react-router-dom";

import { ChannelMetricsCard } from "@/components/dashboard/channel-metrics-card.tsx";
import {
  CHART_TCP,
  THREAD_DAEMON_COLOR,
  THREAD_LIVE_COLOR,
} from "@/components/dashboard/chart-theme.ts";
import { DashboardHeatmaps } from "@/components/dashboard/dashboard-heatmap-card.tsx";
import { DashboardTrendCard } from "@/components/dashboard/dashboard-trend-chart.tsx";
import { MetricCard } from "@/components/dashboard/metric-card.tsx";
import { ServerInfoSection } from "@/components/dashboard/server-info-section.tsx";
import { dashboardMetricSuccess } from "@/components/ui/dashboard-typography.tsx";
import { PageShell } from "@/components/ui/page-shell.tsx";
import { dashboardPaths } from "@/config/site.ts";
import { useDashboardMetrics } from "@/hooks/use-dashboard-metrics.ts";
import { ServerInfo } from "@/types";
import {
  formatMetric,
  formatSampleTime,
  subscriberTotal,
  sumRequestTotal,
  sumSessionCurrent,
  threadCounts,
} from "@/utils/dashboard-metrics.ts";

const METRICS_STATUS = {
  connecting: { label: "连接中", color: "default" },
  live: { label: "实时", color: "success" },
  reconnecting: { label: "指标重连中", color: "warning" },
  stale: { label: "采样超时", color: "warning" },
  paused: { label: "指标已暂停", color: "default" },
} as const;

export function DashboardOverview() {
  const { config } = useRouteLoaderData("root") as { config: ServerInfo };
  const { value: metrics, history, status, lastSample } = useDashboardMetrics();
  const stream = METRICS_STATUS[status];

  const tcpSessions = sumSessionCurrent(metrics, "TCP");
  const udpSessions = sumSessionCurrent(metrics, "UDP");
  const totalSessions =
    tcpSessions == null || udpSessions == null
      ? null
      : tcpSessions + udpSessions;
  const threads = threadCounts(metrics);

  return (
    <PageShell className="gap-3 sm:gap-4">
      <div className="flex flex-wrap items-center gap-x-2 gap-y-1 text-xs text-muted">
        <div className="flex items-center gap-2" role="status">
          <Chip color={stream.color} size="sm" variant="soft">
            {stream.label}
          </Chip>
          {lastSample != null && status !== "live" ? (
            <span>显示上次采样</span>
          ) : null}
        </div>
        <span className="tabular-nums">
          {lastSample == null
            ? "等待首次采样"
            : `最后采样 ${formatSampleTime(lastSample)}`}
        </span>
      </div>
      <dl
        aria-label="概览指标"
        className="m-0 grid grid-cols-2 gap-2 sm:gap-3 xl:grid-cols-4 xl:gap-4"
      >
        <MetricCard
          action={
            <NavLink
              aria-label="订阅方详情"
              className="inline-flex items-center gap-0.5 rounded-sm text-xs font-medium whitespace-nowrap text-muted transition-colors hover:text-accent focus-visible:outline-2 focus-visible:outline-focus"
              to={dashboardPaths.subscribers}
            >
              详情
              <ArrowUpRight aria-hidden="true" className="size-3" />
            </NavLink>
          }
          color={THREAD_DAEMON_COLOR}
          icon={<Radio />}
          label="订阅方"
          value={subscriberTotal(metrics)}
          valueClassName="text-muted"
        />
        <MetricCard
          color={CHART_TCP}
          icon={<Cable />}
          label="在线会话"
          sparkline={{ samples: history, field: "sessions" }}
          value={totalSessions}
          valueClassName="text-accent"
        />
        <MetricCard
          color="var(--overview-requests)"
          icon={<Layers3 />}
          label="累计请求"
          value={sumRequestTotal(metrics)}
          valueClassName="text-accent"
        />
        <MetricCard
          color={THREAD_LIVE_COLOR}
          icon={<Workflow />}
          label="存活线程"
          sparkline={{ samples: history, field: "live" }}
          value={threads.live}
          valueClassName={dashboardMetricSuccess}
        />
      </dl>

      <ChannelMetricsCard config={config.jt808ServerConfig} metrics={metrics} />

      <section
        aria-label="图表"
        className="grid grid-cols-1 items-stretch gap-3 xl:grid-cols-12 xl:gap-4"
      >
        <DashboardTrendCard
          className="xl:col-span-7"
          kind="threads"
          samples={history}
          stats={[
            {
              label: "存活峰值",
              description: "JVM 启动以来，同时存活的平台线程最大数量。",
              value: formatMetric(threads.peak),
              valueClassName: threads.peak == null ? undefined : "text-danger",
            },
            {
              label: "累计启动次数",
              description:
                "JVM 启动以来启动过的平台线程总次数，包含已结束的线程。",
              value: formatMetric(threads.started),
            },
          ]}
          title="存活线程趋势"
        />

        <DashboardTrendCard
          className="xl:col-span-5"
          kind="sessions"
          samples={history}
          title="在线会话趋势"
        />
      </section>

      {config.dashboardFeatures?.metricsHeatmapEnabled === true ? (
        <DashboardHeatmaps />
      ) : null}
      <ServerInfoSection config={config} />
    </PageShell>
  );
}
