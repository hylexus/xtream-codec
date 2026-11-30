import { useTranslation } from "react-i18next";
import { Chip, useLocale } from "@heroui/react";
import { ArrowUpRight } from "lucide-react";
import { ReactNode } from "react";
import { Link } from "react-router-dom";

import { CountTime } from "@/components/dashboard/dashboard-widgets.tsx";
import { DashboardCard } from "@/components/ui/dashboard-card.tsx";
import {
  dashboardMeta,
  dashboardSectionTitle,
  dashboardValue,
} from "@/components/ui/dashboard-typography.tsx";
import { formatServerTime, parseServerTime } from "@/i18n/format.ts";
import { ServerInfo } from "@/types";

function EnvironmentGroup({
  title,
  children,
}: {
  title: string;
  children: ReactNode;
}) {
  return (
    <section className="min-w-0 py-3 first:pt-0 last:pb-0 @min-[45rem]:px-5 @min-[45rem]:py-0 @min-[45rem]:first:pl-0 @min-[45rem]:last:pr-0">
      <h3 className="mb-2 text-sm font-medium text-muted">{title}</h3>
      {children}
    </section>
  );
}

export function ServerInfoSection({ config }: { config: ServerInfo }) {
  const { t } = useTranslation();
  const { locale } = useLocale();
  const { dependencies, java, os } = config;
  const publisherType = config.jt808ServerConfig?.eventPublisher?.publisherType;
  const startupTime = config.serverStartupTime ?? "";
  // 接口的墙钟时间使用 GMT+8，带时区的 ISO 时间按原值解析。
  const startedAt = parseServerTime(startupTime);
  const hasStartupTime = Number.isFinite(startedAt);
  const osDetails = [os?.arch, os?.version].filter(Boolean).join(" ");
  const components = [
    {
      label: "Xtream Codec",
      version: dependencies?.xtreamCodec?.version,
      color: "accent",
    },
    {
      label: "Spring Boot",
      version: dependencies?.springBoot?.version,
      color: "success",
    },
    {
      label: "Spring",
      version: dependencies?.spring?.version,
      color: "success",
    },
    {
      label: "Netty",
      version: dependencies?.netty?.nettyBuffer?.version,
      color: "default",
    },
  ] as const;

  return (
    <section aria-labelledby="dashboard-runtime" className="@container min-w-0">
      <div className="mb-2 flex flex-wrap items-center justify-between gap-x-3 gap-y-1 px-1">
        <h2 className={dashboardSectionTitle} id="dashboard-runtime">
          {t("dashboard.runtime")}
        </h2>
        <div className="flex flex-wrap items-center gap-x-2 gap-y-1">
          {publisherType ? (
            <Chip color="default" size="sm" variant="soft">
              {t("dashboard.eventPublishing")}{" "}
              <span className="ml-1 font-mono">{publisherType}</span>
            </Chip>
          ) : null}
          <Link
            className="inline-flex items-center gap-0.5 rounded-sm text-xs font-medium whitespace-nowrap text-muted hover:text-accent focus-visible:outline-2 focus-visible:outline-focus"
            to="/configuration"
          >
            {t("dashboard.viewConfig")}
            <ArrowUpRight aria-hidden="true" className="size-3" />
          </Link>
        </div>
      </div>
      <DashboardCard className="h-auto px-4 sm:px-5">
        <div className="grid divide-y divide-separator @min-[45rem]:grid-cols-[1.12fr_0.88fr_1.2fr] @min-[45rem]:divide-x @min-[45rem]:divide-y-0">
          <EnvironmentGroup title={t("dashboard.host")}>
            <div className="flex flex-wrap items-center justify-between gap-x-2 gap-y-1">
              <p className={dashboardValue}>
                {hasStartupTime ? (
                  <span className="text-success">
                    <CountTime start={startedAt} />
                  </span>
                ) : (
                  "—"
                )}
              </p>
              {os?.name ? (
                <Chip
                  className="max-w-full wrap-anywhere [--chip-bg:color-mix(in_oklab,var(--overview-thread-daemon)_16%,transparent)] [--chip-fg:var(--overview-thread-daemon)]"
                  variant="soft"
                >
                  {os.name}
                </Chip>
              ) : null}
            </div>
            {hasStartupTime || osDetails ? (
              <div
                className={`${dashboardMeta} mt-0.5 flex flex-wrap items-baseline gap-x-3 gap-y-0.5`}
              >
                {hasStartupTime ? (
                  <p className="min-w-0 wrap-anywhere">
                    <time dateTime={new Date(startedAt).toISOString()}>
                      {t("dashboard.startedAt", {
                        time: formatServerTime(locale, startupTime),
                      })}
                    </time>
                  </p>
                ) : null}
                {osDetails ? (
                  <p className="min-w-0 wrap-anywhere font-mono">{osDetails}</p>
                ) : null}
              </div>
            ) : null}
          </EnvironmentGroup>
          <EnvironmentGroup title="Java">
            <div className="flex flex-wrap items-center justify-between gap-x-2 gap-y-1">
              <p className={`${dashboardValue} wrap-anywhere`}>
                {java?.version ?? "—"}
              </p>
              {java?.vendor?.name ? (
                <Chip
                  className="max-w-full wrap-anywhere [--chip-bg:color-mix(in_oklab,var(--overview-thread-live)_16%,transparent)] [--chip-fg:var(--overview-thread-live)]"
                  variant="soft"
                >
                  {java.vendor.name}
                </Chip>
              ) : null}
            </div>
            {java?.vendor?.version ? (
              <p className="mt-0.5 wrap-anywhere font-mono text-xs text-muted">
                {java.vendor.version}
              </p>
            ) : null}
          </EnvironmentGroup>
          <EnvironmentGroup title={t("dashboard.componentVersions")}>
            <dl className="grid gap-x-3 gap-y-2 sm:grid-cols-2">
              {components.map(({ label, version, color }) => (
                <div
                  key={label}
                  className="flex min-w-0 flex-wrap content-start items-center justify-between gap-x-2 gap-y-0.5 sm:justify-start"
                >
                  <dt className="flex min-w-0 max-w-full">
                    <Chip
                      className="max-w-full px-2 wrap-anywhere"
                      color={color}
                      size="sm"
                      variant="soft"
                    >
                      {label}
                    </Chip>
                  </dt>
                  <dd className="min-w-0 wrap-anywhere font-mono text-sm font-medium">
                    {version ?? "—"}
                  </dd>
                </div>
              ))}
            </dl>
          </EnvironmentGroup>
        </div>
      </DashboardCard>
    </section>
  );
}
