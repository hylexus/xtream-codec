import { useTranslation } from "react-i18next";
import { Chip, useLocale } from "@heroui/react";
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
import { formatNumber } from "@/i18n/format.ts";
import { ServerInfo } from "@/types";
import {
  formatSampleTime,
  subscriberTotal,
  sumRequestTotal,
  sumSessionCurrent,
  threadCounts,
} from "@/utils/dashboard-metrics.ts";

const METRICS_STATUS = {
  connecting: { label: "stream.connecting", color: "default" },
  live: { label: "stream.live", color: "success" },
  reconnecting: { label: "stream.reconnecting", color: "warning" },
  stale: { label: "stream.timeout", color: "warning" },
  paused: { label: "stream.paused", color: "default" },
} as const;

export function DashboardOverview() {
  const { t } = useTranslation();
  const { locale } = useLocale();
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
            {t(stream.label)}
          </Chip>
          {lastSample != null && status !== "live" ? (
            <span>{t("dashboard.lastSnapshot")}</span>
          ) : null}
        </div>
        <span className="tabular-nums">
          {lastSample == null
            ? t("dashboard.waiting")
            : t("dashboard.lastSample", {
                time: formatSampleTime(locale, lastSample),
              })}
        </span>
      </div>
      <dl
        aria-label={t("dashboard.overviewMetrics")}
        className="m-0 grid grid-cols-2 gap-2 sm:gap-3 xl:grid-cols-4 xl:gap-4"
      >
        <MetricCard
          action={
            <NavLink
              aria-label={t("dashboard.subscriberDetails")}
              className="inline-flex items-center gap-0.5 rounded-sm text-xs font-medium whitespace-nowrap text-muted transition-colors hover:text-accent focus-visible:outline-2 focus-visible:outline-focus"
              to={dashboardPaths.subscribers}
            >
              {t("common.details")}
              <ArrowUpRight aria-hidden="true" className="size-3" />
            </NavLink>
          }
          color={THREAD_DAEMON_COLOR}
          icon={<Radio />}
          label={t("dashboard.subscribers")}
          value={subscriberTotal(metrics)}
          valueClassName="text-muted"
        />
        <MetricCard
          color={CHART_TCP}
          icon={<Cable />}
          label={t("dashboard.onlineSessions")}
          sparkline={{ samples: history, field: "sessions" }}
          value={totalSessions}
          valueClassName="text-accent"
        />
        <MetricCard
          color="var(--overview-requests)"
          icon={<Layers3 />}
          label={t("dashboard.totalRequests")}
          value={sumRequestTotal(metrics)}
          valueClassName="text-accent"
        />
        <MetricCard
          color={THREAD_LIVE_COLOR}
          icon={<Workflow />}
          label={t("dashboard.liveThreads")}
          sparkline={{ samples: history, field: "live" }}
          value={threads.live}
          valueClassName={dashboardMetricSuccess}
        />
      </dl>

      <ChannelMetricsCard config={config.jt808ServerConfig} metrics={metrics} />

      <section
        aria-label={t("dashboard.charts")}
        className="grid grid-cols-1 items-stretch gap-3 xl:grid-cols-12 xl:gap-4"
      >
        <DashboardTrendCard
          className="xl:col-span-7"
          kind="threads"
          samples={history}
          stats={[
            {
              id: "peak",
              label: t("dashboard.peakThreads"),
              description: t("dashboard.peakThreadsHelp"),
              value: formatNumber(locale, threads.peak),
              valueClassName: threads.peak == null ? undefined : "text-danger",
            },
            {
              id: "started",
              label: t("dashboard.startedThreads"),
              description: t("dashboard.startedThreadsHelp"),
              value: formatNumber(locale, threads.started),
            },
          ]}
          title={t("dashboard.threadTrend")}
        />

        <DashboardTrendCard
          className="xl:col-span-5"
          kind="sessions"
          samples={history}
          title={t("dashboard.sessionTrend")}
        />
      </section>

      {config.dashboardFeatures?.metricsHeatmapEnabled === true ? (
        <DashboardHeatmaps />
      ) : null}
      <ServerInfoSection config={config} />
    </PageShell>
  );
}
