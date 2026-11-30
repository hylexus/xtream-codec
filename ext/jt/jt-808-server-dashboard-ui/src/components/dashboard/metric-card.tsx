import { useLocale } from "@heroui/react";
import { useTranslation } from "react-i18next";
import { curveMonotoneX } from "@visx/curve";
import { scaleLinear } from "@visx/scale";
import { AreaClosed, LinePath } from "@visx/shape";
import clsx from "clsx";
import { ReactNode, useId, useState } from "react";

import { formatNumber } from "@/i18n/format.ts";
import { formatSampleTime, OverviewSample } from "@/utils/dashboard-metrics.ts";

type MetricCardProps = {
  label: string;
  value: number | null | undefined;
  icon: ReactNode;
  color: string;
  valueClassName: string;
  action?: ReactNode;
  sparkline?: { samples: OverviewSample[]; field: "sessions" | "live" };
};

function MetricSparkline({
  samples,
  field,
  color,
  label,
}: NonNullable<MetricCardProps["sparkline"]> & {
  color: string;
  label: string;
}) {
  const { t } = useTranslation();
  const { locale } = useLocale();
  const id = useId();
  const [pointIndex, setPointIndex] = useState<number | null>(null);
  const observations = samples.flatMap(({ time, [field]: value }) =>
    value == null ? [] : [{ time, value }],
  );

  if (observations.length < 2) return null;

  const values = observations.map(({ value }) => value);
  const min = Math.min(...values);
  const max = Math.max(...values);
  const padding = Math.max(2, (max - min) * 0.2);
  const lastTime = samples[samples.length - 1].time;
  const x = scaleLinear({
    domain: [samples[0].time, lastTime],
    range: [1, 87],
  });
  const y = scaleLinear({
    domain: [min - padding, max + padding],
    range: [37, 2],
  });
  const paths = {
    curve: curveMonotoneX,
    data: samples,
    defined: (sample: OverviewSample) => sample[field] != null,
    x: (sample: OverviewSample) => x(sample.time),
    y: (sample: OverviewSample) => y(sample[field] ?? NaN),
  };
  const lastIndex = observations.length - 1;
  const selectedIndex = Math.min(pointIndex ?? lastIndex, lastIndex);
  const selected = observations[selectedIndex];
  const latest = observations[lastIndex];
  const marker =
    pointIndex != null || latest.time === lastTime ? selected : null;
  const sampleTime = formatSampleTime(locale, selected.time);
  const sampleValue = formatNumber(locale, selected.value);

  return (
    <div className="relative ml-auto hidden min-w-0 max-w-[60%] flex-1 rounded-md focus-within:outline-2 focus-within:outline-focus min-[360px]:block">
      <svg
        aria-hidden="true"
        className="h-9 w-full sm:h-12"
        preserveAspectRatio="none"
        style={{
          maskImage:
            "linear-gradient(to right, transparent, black 12%, black 90%, #0008)",
        }}
        viewBox="0 0 88 38"
      >
        <defs>
          <linearGradient id={id} x1="0" x2="0" y1="0" y2="1">
            <stop offset="0%" stopColor={color} stopOpacity={0.32} />
            <stop offset="100%" stopColor={color} stopOpacity={0} />
          </linearGradient>
        </defs>
        <AreaClosed {...paths} fill={`url(#${id})`} yScale={y} />
        <LinePath
          {...paths}
          fill="none"
          stroke={color}
          strokeLinecap="round"
          strokeWidth={1.75}
          vectorEffect="non-scaling-stroke"
        />
      </svg>
      {marker ? (
        <span
          aria-hidden="true"
          className="pointer-events-none absolute size-1.5 rounded-full bg-current shadow-[0_0_8px_currentColor] ring-2 ring-surface"
          style={{
            color,
            left: `clamp(0px, ${(x(marker.time) / 88) * 100}% - 0.1875rem, 100% - 0.375rem)`,
            top: `calc(${(y(marker.value) / 38) * 100}% - 0.1875rem)`,
          }}
        />
      ) : null}
      <input
        aria-label={t("dashboard.metricTrend", { label })}
        aria-valuetext={`${sampleTime} · ${sampleValue}`}
        className="absolute inset-0 m-0 w-full cursor-crosshair opacity-0"
        max={lastIndex}
        min={0}
        type="range"
        value={selectedIndex}
        onBlur={() => setPointIndex(null)}
        onChange={(event) => setPointIndex(event.currentTarget.valueAsNumber)}
        onFocus={() => setPointIndex((index) => index ?? lastIndex)}
        onKeyDown={(event) => {
          if (event.key === "Escape") setPointIndex(null);
        }}
        onPointerLeave={(event) => {
          if (event.currentTarget !== document.activeElement)
            setPointIndex(null);
        }}
        onPointerMove={(event) => {
          if (event.pointerType !== "mouse") return;

          const { left, width } = event.currentTarget.getBoundingClientRect();
          const time = x.invert(((event.clientX - left) / width) * 88);
          const nearest = observations.reduce(
            (index, point, candidate) =>
              Math.abs(point.time - time) <
              Math.abs(observations[index].time - time)
                ? candidate
                : index,
            0,
          );

          setPointIndex(nearest);
        }}
      />
      {pointIndex != null ? (
        <span
          className="pointer-events-none absolute right-0 bottom-full z-10 mb-1 flex items-center gap-2 rounded-lg border border-separator bg-surface px-2 py-1 text-xs whitespace-nowrap tabular-nums shadow-md"
          role="tooltip"
        >
          <span className="text-muted">{sampleTime}</span>
          <span className="font-semibold" style={{ color }}>
            {sampleValue}
          </span>
        </span>
      ) : null}
    </div>
  );
}

export function MetricCard({
  label,
  value,
  icon,
  color,
  valueClassName,
  action,
  sparkline,
}: MetricCardProps) {
  const { locale } = useLocale();

  return (
    <div
      className="min-w-0 rounded-2xl border border-separator bg-surface p-3 sm:p-4 lg:px-5"
      style={{
        backgroundImage: `radial-gradient(ellipse at top left, color-mix(in oklab, ${color} 8%, transparent), transparent 65%)`,
      }}
    >
      <dt className="flex items-center gap-1.5 text-sm font-medium text-muted sm:gap-2.5">
        <span
          aria-hidden="true"
          className="grid size-7 shrink-0 place-items-center rounded-lg sm:size-8 [&>svg]:size-4"
          style={{
            color,
            backgroundColor: `color-mix(in oklab, ${color} 12%, transparent)`,
          }}
        >
          {icon}
        </span>
        {label}
      </dt>
      <dd className="m-0 mt-2 flex min-h-9 items-center gap-2 sm:mt-3 sm:min-h-12">
        <span
          className={clsx(
            "max-w-full min-w-0 wrap-anywhere text-[clamp(1.125rem,5vw,1.5rem)] font-semibold leading-tight tracking-tight tabular-nums sm:text-3xl 2xl:text-4xl",
            value == null ? "text-muted" : valueClassName,
          )}
        >
          {formatNumber(locale, value)}
        </span>
        {sparkline ? (
          <MetricSparkline {...sparkline} color={color} label={label} />
        ) : null}
        {action ? <span className="ml-auto self-center">{action}</span> : null}
      </dd>
    </div>
  );
}
