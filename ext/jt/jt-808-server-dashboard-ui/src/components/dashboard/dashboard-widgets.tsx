import { Table, Tooltip } from "@heroui/react";
import { useEffect, useMemo, useRef, useState, type RefObject } from "react";
import { useCountUp } from "react-countup";

import { TrendChip } from "@/components/ui/trend-chip.tsx";
import { formatMetric } from "@/utils/dashboard-metrics.ts";

/** 数字滚动动画（KPI / 图表大数） */
export function CountNumber({ end }: { end: number }) {
  const countUpRef = useRef<HTMLSpanElement>(null);
  const { update } = useCountUp({
    ref: countUpRef as unknown as RefObject<HTMLElement>,
    start: 0,
    end,
  });

  useEffect(() => {
    update(end);
  }, [end, update]);

  return <span ref={countUpRef} />;
}

/** 自启动时间起的运行时长 */
export function CountTime({ start }: { start: number }) {
  const [timeLeft, setTimeLeft] = useState("");

  useEffect(() => {
    let timer: ReturnType<typeof setTimeout> | undefined;

    const tick = () => {
      const distance = Math.max(0, Date.now() - start);
      const days = Math.floor(distance / (1000 * 60 * 60 * 24));
      const hours = Math.floor(
        (distance % (1000 * 60 * 60 * 24)) / (1000 * 60 * 60),
      );
      const minutes = Math.floor((distance % (1000 * 60 * 60)) / (1000 * 60));
      const seconds = Math.floor((distance % (1000 * 60)) / 1000);

      setTimeLeft(
        `${days > 0 ? `${days}d ` : ""}${hours > 0 ? `${hours}h ` : ""}${minutes}m ${seconds}s`,
      );
      timer = setTimeout(tick, 1000);
    };

    tick();

    return () => clearTimeout(timer);
  }, [start]);

  return <span>{timeLeft}</span>;
}

const requestShareFormatter = new Intl.NumberFormat("zh-CN", {
  style: "percent",
  maximumFractionDigits: 2,
});

/** 通道请求明细及各消息类型的占比 */
export function MsgMiniTable({
  data,
  color,
}: {
  data: unknown;
  color: string;
}) {
  const tableData = useMemo(() => {
    if (!data || typeof data !== "object") {
      return [];
    }

    return Object.entries(data)
      .flatMap(([id, detail]) => {
        if (!detail || typeof detail !== "object") return [];

        const { messageIdAsHexString, desc, count } = detail as {
          messageIdAsHexString?: unknown;
          desc?: unknown;
          count?: unknown;
        };

        if (typeof count !== "number" || !Number.isFinite(count) || count < 0) {
          return [];
        }

        return [
          {
            id,
            messageId:
              typeof messageIdAsHexString === "string"
                ? messageIdAsHexString
                : id,
            description: typeof desc === "string" && desc ? desc : "—",
            count,
          },
        ];
      })
      .sort((left, right) => right.count - left.count);
  }, [data]);
  const total = tableData.reduce((sum, row) => sum + row.count, 0);

  return (
    <Table.Root className="w-full shadow-none">
      <Table.ScrollContainer className="max-h-[min(24rem,55dvh)]">
        <Table.Content aria-label="消息请求构成" className="table-fixed">
          <Table.Header className="sticky top-0 z-10">
            <Table.Column isRowHeader className="w-18 px-2 whitespace-nowrap">
              消息 ID
            </Table.Column>
            <Table.Column className="px-2">消息描述</Table.Column>
            <Table.Column className="w-[44%] px-2 text-right">
              请求数 / 占比
            </Table.Column>
          </Table.Header>
          <Table.Body
            items={tableData}
            renderEmptyState={() => (
              <p className="px-3 py-5 text-center text-xs text-muted">
                暂无消息明细
              </p>
            )}
          >
            {({ id, messageId, description, count }) => {
              const share = total > 0 ? count / total : null;
              const shareText =
                share == null
                  ? "—"
                  : share > 0 && share < 0.0001
                    ? "<0.01%"
                    : requestShareFormatter.format(share);

              return (
                <Table.Row id={id}>
                  <Table.Cell className="px-2 py-2 font-mono text-xs wrap-anywhere">
                    {messageId}
                  </Table.Cell>
                  <Table.Cell className="px-2 py-2 text-xs wrap-anywhere">
                    {description}
                  </Table.Cell>
                  <Table.Cell className="px-2 py-2 text-xs tabular-nums">
                    <div className="flex flex-wrap items-baseline justify-end gap-x-2">
                      <span className="font-medium wrap-anywhere text-foreground">
                        {formatMetric(count)}
                      </span>
                      <span className="whitespace-nowrap text-muted">
                        {shareText}
                      </span>
                    </div>
                    {share != null ? (
                      <div
                        aria-hidden="true"
                        className="mt-1.5 h-1 overflow-hidden rounded-full bg-default"
                      >
                        <div
                          className="h-full rounded-full"
                          style={{
                            width: `${share * 100}%`,
                            backgroundColor: color,
                          }}
                        />
                      </div>
                    ) : null}
                  </Table.Cell>
                </Table.Row>
              );
            }}
          </Table.Body>
        </Table.Content>
      </Table.ScrollContainer>
    </Table.Root>
  );
}

export type ChartMiniStatTrend = {
  value: string;
  direction: "up" | "down";
};

export type ChartMiniStatProps = {
  label: string;
  value: number | string;
  description?: string;
  valueClassName?: string;
  trend?: ChartMiniStatTrend;
};

/** 图表卡片顶栏子指标 */
export function ChartMiniStat({
  label,
  value,
  description,
  valueClassName = "text-foreground",
  trend,
}: ChartMiniStatProps) {
  const numeric = typeof value === "number";

  return (
    <div className="flex items-baseline gap-1.5 text-xs whitespace-nowrap">
      <dt className="text-muted">
        {description ? (
          <Tooltip>
            <Tooltip.Trigger className="cursor-help rounded-sm underline decoration-dotted underline-offset-2 focus-visible:outline-2 focus-visible:outline-focus">
              {label}
            </Tooltip.Trigger>
            <Tooltip.Content>{description}</Tooltip.Content>
          </Tooltip>
        ) : (
          label
        )}
      </dt>
      <dd className="m-0 flex items-center gap-1.5">
        <span className={`font-semibold tabular-nums ${valueClassName}`}>
          {numeric ? <CountNumber end={value} /> : value}
        </span>
        {trend ? (
          <TrendChip direction={trend.direction} value={trend.value} />
        ) : null}
      </dd>
    </div>
  );
}

function greetingLabel() {
  const h = new Date().getHours();

  if (h < 12) {
    return "早上好";
  }
  if (h < 18) {
    return "下午好";
  }

  return "晚上好";
}

export function DashboardGreeting() {
  return (
    <h1 className="text-[13px] font-semibold tracking-tight text-foreground min-[360px]:text-base @min-[46rem]:text-2xl">
      <span className="whitespace-nowrap @min-[46rem]:hidden">仪表盘</span>
      <span className="hidden @min-[46rem]:inline">
        {greetingLabel()}，欢迎回来
      </span>
    </h1>
  );
}
