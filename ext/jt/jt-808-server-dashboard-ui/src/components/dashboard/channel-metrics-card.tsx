import { useTranslation } from "react-i18next";
import { Chip, Popover, useLocale } from "@heroui/react";
import clsx from "clsx";
import { ArrowUpRight, Paperclip, RadioTower } from "lucide-react";

import { CHART_TCP, CHART_UDP } from "@/components/dashboard/chart-theme.ts";
import { MsgMiniTable } from "@/components/dashboard/dashboard-widgets.tsx";
import {
  dashboardLabel,
  dashboardMetricSuccess,
  dashboardValue,
} from "@/components/ui/dashboard-typography.tsx";
import { formatNumber } from "@/i18n/format.ts";
import {
  Metrics,
  ServerInfo,
  TcpServerProperties,
  UdpServerProperties,
} from "@/types";
import { CHANNEL_METRIC_ROWS, sliceForKey } from "@/utils/dashboard-metrics.ts";

type ChannelMetricCellProps = {
  session: (typeof CHANNEL_METRIC_ROWS)[number]["session"];
  transport?: TcpServerProperties | UdpServerProperties;
  current?: number;
  max?: number;
  requestTotal?: number;
  requestDetails?: unknown;
};

function ChannelMetricCell({
  session,
  transport,
  current,
  max,
  requestTotal,
  requestDetails,
}: ChannelMetricCellProps) {
  const { t } = useTranslation();
  const { locale } = useLocale();
  const { protocolType, serverKey } = session;
  const isTcp = protocolType === "TCP";
  const isInstruction = serverKey === "instructionServer";
  const color = isTcp ? CHART_TCP : CHART_UDP;
  const valueColor = isTcp ? "text-accent" : dashboardMetricSuccess;
  const Icon = isInstruction ? RadioTower : Paperclip;
  const role = t(
    isInstruction ? "dashboard.instruction" : "dashboard.attachment",
  );
  const label = `${protocolType} · ${role}`;
  const requestCount = formatNumber(locale, requestTotal);

  return (
    <article
      aria-label={label}
      className="flex min-w-0 flex-col rounded-2xl border border-separator bg-surface px-3 py-3 sm:px-4"
      style={{
        backgroundImage: `radial-gradient(ellipse at top left, color-mix(in oklab, ${color} 10%, transparent), transparent 72%)`,
      }}
    >
      <div className="flex flex-wrap items-center gap-1.5 sm:gap-2">
        <span
          aria-hidden="true"
          className="grid size-6 shrink-0 place-items-center rounded-lg sm:size-8"
          style={{
            color,
            backgroundColor: `color-mix(in oklab, ${color} 14%, transparent)`,
          }}
        >
          <Icon className="size-3.5 sm:size-4" />
        </span>
        <h3 className={dashboardLabel}>{role}</h3>
        <Chip
          className="ml-auto px-1.5 font-mono text-[10px] font-semibold sm:px-2 sm:text-xs"
          color={isTcp ? "accent" : "success"}
          size="sm"
          variant="soft"
        >
          {protocolType}
        </Chip>
      </div>
      <div className="mt-2 flex flex-1 flex-wrap items-baseline justify-between gap-x-2 gap-y-0.5">
        <p
          className={clsx(
            dashboardValue,
            "min-w-0 wrap-anywhere leading-tight",
          )}
        >
          <span className={current == null ? "text-muted" : valueColor}>
            {formatNumber(locale, current)}
          </span>
          <span className="ml-1 text-xs font-normal text-muted">
            {t("dashboard.sessions")}
          </span>
        </p>
        {transport?.enabled === false ? (
          <span className="text-xs text-muted">{t("dashboard.disabled")}</span>
        ) : transport?.port != null ? (
          <span
            className="text-xs whitespace-nowrap text-muted"
            title={t("dashboard.configuredPort")}
          >
            {t("common.port")}{" "}
            <span className="font-mono">{transport.port}</span>
          </span>
        ) : null}
      </div>
      <div className="mt-2 flex flex-col items-start gap-y-0.5 border-t border-separator pt-2 text-xs tabular-nums text-muted sm:flex-row sm:flex-wrap sm:items-center sm:justify-between sm:gap-x-2">
        <span className="wrap-anywhere">
          {t("dashboard.peakValue", { value: formatNumber(locale, max) })}
        </span>
        {requestTotal != null && requestTotal > 0 ? (
          <Popover>
            <Popover.Trigger>
              <button
                aria-label={t("dashboard.requestDetailsCount", {
                  label,
                  count: requestTotal,
                  value: requestCount,
                })}
                className="inline-flex max-w-full items-center gap-0.5 rounded-sm font-medium text-foreground underline-offset-2 hover:text-accent hover:underline focus-visible:outline-2 focus-visible:outline-focus"
                type="button"
              >
                <span className="min-w-0 wrap-anywhere">
                  {t("dashboard.requestValue", { value: requestCount })}
                </span>
                <ArrowUpRight
                  aria-hidden="true"
                  className="size-3 shrink-0 text-muted"
                />
              </button>
            </Popover.Trigger>
            <Popover.Content className="w-[min(26rem,calc(100vw_-_1.5rem))] p-2">
              <Popover.Dialog
                aria-label={t("dashboard.requestDetails", { label })}
                className="p-0"
              >
                <MsgMiniTable color={color} data={requestDetails} />
              </Popover.Dialog>
            </Popover.Content>
          </Popover>
        ) : (
          <span className="wrap-anywhere">
            {t("dashboard.requestValue", { value: requestCount })}
          </span>
        )}
      </div>
    </article>
  );
}

export function ChannelMetricsCard({
  config,
  metrics,
}: {
  config: ServerInfo["jt808ServerConfig"];
  metrics: Metrics;
}) {
  const { t } = useTranslation();

  return (
    <section aria-labelledby="overview-channels">
      <h2 className="mb-2 px-1 text-sm font-semibold" id="overview-channels">
        {t("dashboard.channelMetrics")}
      </h2>
      <div className="grid grid-cols-2 gap-2 sm:gap-3 xl:grid-cols-4 xl:gap-4">
        {CHANNEL_METRIC_ROWS.map(({ session, request }) => {
          const sessionSlice = sliceForKey(metrics, session.key);
          const requestSlice = sliceForKey(metrics, request.key);
          const transport =
            session.protocolType === "TCP" ? "tcpServer" : "udpServer";

          return (
            <ChannelMetricCell
              key={session.key}
              current={sessionSlice.current}
              max={sessionSlice.max}
              requestDetails={requestSlice.details}
              requestTotal={requestSlice.total}
              session={session}
              transport={config?.[session.serverKey]?.[transport]}
            />
          );
        })}
      </div>
    </section>
  );
}
