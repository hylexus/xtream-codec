import { useTranslation } from "react-i18next";
import { useLocale } from "@heroui/react";
import { curveMonotoneX } from "@visx/curve";
import { ParentSize } from "@visx/responsive";
import {
  AreaSeries,
  Axis,
  GlyphSeries,
  Grid,
  lightTheme,
  Tooltip,
  XYChart,
} from "@visx/xychart";
import { useId, useState } from "react";

import { ChartCard } from "@/components/dashboard/chart-card.tsx";
import {
  CHART_TCP,
  CHART_UDP,
  THREAD_DAEMON_COLOR,
  THREAD_LIVE_COLOR,
} from "@/components/dashboard/chart-theme.ts";
import { LegendDot } from "@/components/dashboard/chart-ui.tsx";
import { ChartMiniStatProps } from "@/components/dashboard/dashboard-widgets.tsx";
import { formatNumber } from "@/i18n/format.ts";
import { formatSampleTime, OverviewSample } from "@/utils/dashboard-metrics.ts";

const CHART_SERIES = {
  threads: [
    { key: "live", label: "dashboard.liveThreads", color: THREAD_LIVE_COLOR },
    {
      key: "daemon",
      label: "dashboard.daemonThreads",
      color: THREAD_DAEMON_COLOR,
    },
  ],
  sessions: [
    { key: "tcp", label: "TCP", color: CHART_TCP },
    { key: "udp", label: "UDP", color: CHART_UDP },
  ],
} as const;

type TrendKind = keyof typeof CHART_SERIES;
type TrendSeries = Omit<(typeof CHART_SERIES)[TrendKind][number], "label"> & {
  label: string;
};

export function DashboardTrendCard({
  className,
  kind,
  samples,
  stats,
  title,
}: {
  className: string;
  kind: TrendKind;
  samples: OverviewSample[];
  stats?: ChartMiniStatProps[];
  title: string;
}) {
  const { t } = useTranslation();
  const [hidden, setHidden] = useState<TrendSeries["key"][]>([]);
  const series: TrendSeries[] = CHART_SERIES[kind].map((item) => ({
    ...item,
    label: kind === "threads" ? t(item.label) : item.label,
  }));

  return (
    <ChartCard
      className={className}
      legend={
        <div className="flex flex-wrap items-center gap-1">
          {series.map(({ key, label, color }) => (
            <button
              key={key}
              aria-pressed={!hidden.includes(key)}
              className="cursor-pointer rounded-md px-1.5 py-1 transition-colors hover:bg-default focus-visible:outline-2 focus-visible:outline-focus aria-[pressed=false]:line-through"
              type="button"
              onClick={() =>
                setHidden((current) =>
                  current.includes(key)
                    ? current.filter((item) => item !== key)
                    : [...current, key],
                )
              }
            >
              <LegendDot
                color={hidden.includes(key) ? "var(--muted)" : color}
                label={label}
              />
            </button>
          ))}
        </div>
      }
      stats={stats}
      title={title}
    >
      <DashboardTrendChart
        kind={kind}
        samples={samples}
        series={series.filter(({ key }) => !hidden.includes(key))}
      />
    </ChartCard>
  );
}

const tickColor = "var(--muted)";
const tickLabelStyle = {
  fill: tickColor,
  fontSize: 11,
  fontWeight: 500,
  letterSpacing: 0,
};
const chartMargin = { top: 8, right: 14, bottom: 30, left: 44 };
const timeLabelWidth = 76;
const timeLabelGap = 10;
const trendChartTheme = {
  ...lightTheme,
  gridStyles: { stroke: "var(--chart-grid)", strokeWidth: 1 },
};
// 鼠标越过最后一个采样时，Visx 仍会读取右侧候选点的时间。
const timestamp = (sample?: OverviewSample) => sample?.time ?? Infinity;

function timeTicks(
  samples: OverviewSample[],
  plotWidth: number,
  padding: number,
) {
  const first = samples[0].time;
  const last = samples[samples.length - 1].time;
  const duration = last - first;
  const scale = plotWidth / (duration + 2 * padding);
  const span = duration * scale;

  if (duration < 1000 || span < 2 * timeLabelWidth + timeLabelGap) {
    return [last];
  }

  const ticks = [first];
  const step = Math.max(span / 4, timeLabelWidth + timeLabelGap);
  // 首尾标签向图内对齐，与居中的标签之间需要额外留出半个标签的宽度。
  const edgeGap = 1.5 * timeLabelWidth + timeLabelGap;
  let previous = first;

  for (const { time } of samples.slice(1, -1)) {
    const gap = time - previous;
    const distanceToEnd = last - time;
    const minGap = previous === first ? Math.max(step, edgeGap) : step;

    if (
      gap >= 1000 &&
      distanceToEnd >= 1000 &&
      gap * scale >= minGap &&
      distanceToEnd * scale >= edgeGap
    ) {
      ticks.push(time);
      previous = time;
    }
  }

  return [...ticks, last];
}

function DashboardTrendChart({
  kind,
  samples,
  series,
}: {
  kind: TrendKind;
  samples: OverviewSample[];
  series: TrendSeries[];
}) {
  const { t } = useTranslation();
  const { locale } = useLocale();
  const gradientId = useId();
  const stacked = kind === "sessions" && series.length === 2;
  const hasObservations = samples.some((sample) =>
    stacked
      ? sample.sessions != null
      : series.some(({ key }) => sample[key] != null),
  );

  if (!hasObservations) {
    return (
      <div
        className="grid h-full place-items-center text-sm text-muted"
        role="status"
      >
        {series.length === 0
          ? t("dashboard.showSeries")
          : t("dashboard.waitingSamples")}
      </div>
    );
  }

  return (
    <ParentSize debounceTime={10}>
      {({ width, height }) => {
        if (width < 1 || height < 1) return null;

        const firstTime = samples[0].time;
        const lastTime = samples[samples.length - 1].time;
        const xPadding = Math.max(500, (lastTime - firstTime) * 0.008);
        const plotWidth = width - chartMargin.left - chartMargin.right;
        const ticks = timeTicks(samples, plotWidth, xPadding);

        return (
          <XYChart
            key={series.map(({ key }) => key).join("-")}
            captureEvents
            height={height}
            margin={chartMargin}
            theme={trendChartTheme}
            width={width}
            xScale={{
              type: "linear",
              zero: false,
              domain: [firstTime - xPadding, lastTime + xPadding],
            }}
            yScale={{ type: "linear", nice: true, zero: true }}
          >
            <Grid columns={false} numTicks={4} />
            <Axis
              hideAxisLine
              hideTicks
              numTicks={4}
              orientation="left"
              tickFormat={(value) =>
                Number.isInteger(value)
                  ? formatNumber(locale, Number(value))
                  : ""
              }
              tickLabelProps={tickLabelStyle}
            />
            <Axis
              hideAxisLine
              hideTicks
              orientation="bottom"
              tickFormat={(value) => formatSampleTime(locale, Number(value))}
              tickLabelProps={(value) => ({
                ...tickLabelStyle,
                textAnchor:
                  firstTime === lastTime
                    ? "middle"
                    : value === firstTime
                      ? "start"
                      : value === lastTime
                        ? "end"
                        : "middle",
              })}
              tickValues={ticks}
            />
            <defs>
              {series.map(({ key, color }) => {
                const subtleFill = key === "daemon" && series.length > 1;

                return (
                  <linearGradient
                    key={key}
                    id={`${gradientId}-${key}`}
                    x1="0"
                    x2="0"
                    y1="0"
                    y2="1"
                  >
                    <stop
                      offset="0%"
                      stopColor={color}
                      stopOpacity={subtleFill ? 0.13 : 0.29}
                    />
                    <stop
                      offset="100%"
                      stopColor={color}
                      stopOpacity={subtleFill ? 0.025 : 0.06}
                    />
                  </linearGradient>
                );
              })}
            </defs>
            {series.map(({ key, color }) => {
              const props = {
                data: samples,
                dataKey: key,
                xAccessor: timestamp,
                yAccessor: (sample: OverviewSample) => {
                  if (stacked && sample.sessions == null) return NaN;

                  const value =
                    stacked && key === "udp" ? sample.sessions : sample[key];

                  return value ?? NaN;
                },
              };

              if (samples.length === 1) {
                return (
                  <GlyphSeries
                    {...props}
                    key={key}
                    renderGlyph={({ x, y }) => (
                      <circle cx={x} cy={y} fill={color} r={3} />
                    )}
                  />
                );
              }

              return (
                <AreaSeries
                  {...props}
                  key={key}
                  curve={curveMonotoneX}
                  fill={`url(#${gradientId}-${key})`}
                  lineProps={{
                    stroke: color,
                    strokeWidth: key === "daemon" ? 1.75 : 2,
                  }}
                  y0Accessor={
                    stacked && key === "udp"
                      ? (sample) => sample.tcp ?? NaN
                      : undefined
                  }
                />
              );
            })}
            <Tooltip<OverviewSample>
              applyPositionStyle
              detectBounds
              showDatumGlyph
              showVerticalCrosshair
              snapTooltipToDatumX
              className="pointer-events-none z-20 shadow-lg"
              renderGlyph={({ x, y, datum, key }) => (
                <circle
                  cx={x}
                  cy={y}
                  fill={series.find((item) => item.key === key)?.color}
                  r={datum ? 4 : 0}
                  stroke="var(--surface)"
                  strokeWidth={2}
                />
              )}
              renderTooltip={({ tooltipData }) => {
                const sample = tooltipData?.nearestDatum?.datum;

                if (!sample) return null;

                return (
                  <div className="min-w-28 text-xs tabular-nums" role="tooltip">
                    <p className="mb-1.5 text-muted">
                      {formatSampleTime(locale, sample.time)}
                    </p>
                    {series.map(({ key, color, label }) => (
                      <div
                        key={key}
                        className="flex items-center justify-between gap-4"
                      >
                        <LegendDot color={color} label={label} />
                        <span className="font-semibold">
                          {formatNumber(locale, sample[key])}
                        </span>
                      </div>
                    ))}
                    {stacked ? (
                      <div className="mt-1 flex justify-between border-t border-separator pt-1">
                        <span>{t("common.total")}</span>
                        <span className="font-semibold">
                          {formatNumber(locale, sample.sessions)}
                        </span>
                      </div>
                    ) : null}
                  </div>
                );
              }}
              style={{
                background: "var(--surface)",
                border: "1px solid var(--separator)",
                borderRadius: 10,
                color: "var(--foreground)",
                padding: "8px 10px",
              }}
              verticalCrosshairStyle={{
                stroke: tickColor,
                strokeOpacity: 0.35,
              }}
            />
          </XYChart>
        );
      }}
    </ParentSize>
  );
}
