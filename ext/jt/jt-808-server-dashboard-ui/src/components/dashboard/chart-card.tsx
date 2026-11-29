import { ReactNode } from "react";
import clsx from "clsx";

import {
  ChartMiniStat,
  ChartMiniStatProps,
} from "@/components/dashboard/dashboard-widgets.tsx";
import {
  DashboardCard,
  DashboardCardBody,
} from "@/components/ui/dashboard-card.tsx";

type ChartCardProps = {
  title: string;
  legend: ReactNode;
  stats?: ChartMiniStatProps[];
  children: ReactNode;
  className?: string;
};

export function ChartCard({
  title,
  legend,
  stats,
  children,
  className,
}: ChartCardProps) {
  return (
    <DashboardCard
      className={clsx("@container flex min-w-0 flex-col gap-1 p-0", className)}
    >
      <div className="flex flex-wrap items-center justify-between gap-x-3 gap-y-1 px-4 py-2 sm:px-5">
        <h2 className="shrink-0 text-base font-semibold tracking-tight text-foreground">
          {title}
        </h2>
        {stats?.length ? (
          <dl className="order-last m-0 flex basis-full flex-wrap items-center gap-x-3 gap-y-1 @min-[34rem]:order-none @min-[34rem]:basis-auto">
            {stats.map((stat) => (
              <ChartMiniStat key={stat.label} {...stat} />
            ))}
          </dl>
        ) : null}
        <div className="ml-auto">{legend}</div>
      </div>
      <DashboardCardBody className="px-3 pt-0 pb-3 sm:px-4">
        <div className="relative h-44 sm:h-48 2xl:h-56">
          <div aria-label={title} className="absolute inset-0" role="group">
            {children}
          </div>
        </div>
      </DashboardCardBody>
    </DashboardCard>
  );
}
