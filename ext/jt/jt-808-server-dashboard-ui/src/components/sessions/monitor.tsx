import {
  Button,
  Chip,
  Dropdown,
  Label,
  NumberField,
  type Selection,
  Tooltip,
} from "@heroui/react";
import clsx from "clsx";
import { ArrowDown, Bell, ChevronDown, Minus } from "lucide-react";
import { useLayoutEffect, useRef, useState } from "react";

import {
  LinkMonitor,
  MAX_LINK_MONITOR_ENTRIES,
} from "@/hooks/use-link-monitor.ts";
import { Event, EventType } from "@/types";

const limitFormatOptions = { useGrouping: false };

const statusLabels: Record<LinkMonitor["status"], string> = {
  idle: "未开始",
  connecting: "连接中",
  listening: "监听中",
  reconnecting: "重连中",
  stopped: "已停止",
  error: "连接失败",
};

const eventLabels: Record<number, string> = {
  [EventType.AFTER_REQUEST_RECEIVED]: "收到请求",
  [EventType.BEFORE_RESPONSE_SEND]: "发送响应",
  [EventType.AFTER_SUB_REQUEST_MERGED]: "合并请求",
  [EventType.BEFORE_COMMAND_SEND]: "指令下发",
  [EventType.AFTER_SESSION_CREATED]: "会话创建",
  [EventType.BEFORE_SESSION_CLOSED]: "会话关闭",
};
const eventOptions = Object.entries(eventLabels);

const statusColors = {
  idle: "default",
  connecting: "accent",
  listening: "success",
  reconnecting: "warning",
  stopped: "default",
  error: "danger",
} as const;

export function LinkMonitorButton({ monitor }: { monitor: LinkMonitor }) {
  const status = statusLabels[monitor.status];
  const unread = monitor.unread > 0 ? `，${monitor.unread} 条新事件` : "";
  const label = `链路监控 · ${status}${unread}`;

  return (
    <Tooltip>
      <Button
        isIconOnly
        aria-controls="link-monitor-panel"
        aria-expanded={monitor.expanded}
        aria-label={label}
        className="relative shrink-0"
        id="link-monitor-trigger"
        size="sm"
        variant="ghost"
        onPress={() => monitor.setExpanded(!monitor.expanded)}
      >
        <Bell
          aria-hidden="true"
          className={clsx(
            "size-[1.125rem]",
            monitor.connection ? "text-accent" : "text-muted",
          )}
          strokeWidth={1.75}
        />
        {monitor.unread > 0 ? (
          <span
            aria-hidden="true"
            className="absolute top-0 right-0 min-w-3.5 rounded-full bg-accent px-0.5 text-center text-[9px] leading-3.5 font-medium text-accent-foreground tabular-nums"
          >
            {monitor.unread > 99 ? "99+" : monitor.unread}
          </span>
        ) : null}
      </Button>
      <Tooltip.Content>{label}</Tooltip.Content>
    </Tooltip>
  );
}

function MonitorEvent({ event }: { event: Event }) {
  const incoming =
    event.type === EventType.AFTER_REQUEST_RECEIVED ||
    event.type === EventType.AFTER_SUB_REQUEST_MERGED;
  const outgoing =
    event.type === EventType.BEFORE_RESPONSE_SEND ||
    event.type === EventType.BEFORE_COMMAND_SEND;
  const payload = event.hexString ?? event.mergedHexString ?? event.command;

  return (
    <article className="rounded-xl border border-separator bg-surface px-3 py-2.5">
      <div className="flex flex-wrap items-center gap-x-2 gap-y-1">
        <Chip
          color={incoming ? "success" : outgoing ? "accent" : "default"}
          size="sm"
          variant="soft"
        >
          {eventLabels[event.type] ?? `事件 ${event.type}`}
        </Chip>
        {typeof event.messageId === "number" ? (
          <code className="text-xs text-foreground">
            {`0x${event.messageId.toString(16).toUpperCase().padStart(4, "0")}`}
          </code>
        ) : null}
        {event.messageDesc ? (
          <span className="text-xs text-muted">{event.messageDesc}</span>
        ) : null}
      </div>
      {payload ? (
        <div className="mt-2 rounded-lg bg-background-secondary px-2 py-1.5">
          <code className="block text-xs leading-relaxed wrap-anywhere">
            {payload}
          </code>
        </div>
      ) : null}
      {event.remoteAddress || event.reason ? (
        <p className="mt-2 text-xs wrap-anywhere text-muted">
          {[event.remoteAddress, event.reason].filter(Boolean).join(" · ")}
        </p>
      ) : null}
      {event.eventTime ? (
        <p className="mt-1.5 text-xs text-muted tabular-nums">
          {event.eventTime}
        </p>
      ) : null}
    </article>
  );
}

export function SessionMonitor({
  monitor,
  onMinimize,
}: {
  monitor: LinkMonitor;
  onMinimize: () => void;
}) {
  const [selected, setSelected] = useState<Selection>("all");
  const titleRef = useRef<HTMLHeadingElement>(null);
  const scrollRef = useRef<HTMLDivElement>(null);
  const { entries, expanded, following, terminalId } = monitor;
  const visibleEntries = entries.filter(
    ({ event }) => selected === "all" || selected.has(String(event.type)),
  );

  useLayoutEffect(() => {
    if (expanded) titleRef.current?.focus({ preventScroll: true });
  }, [expanded]);

  useLayoutEffect(() => {
    const scroll = scrollRef.current;

    if (expanded && following && scroll) scroll.scrollTop = scroll.scrollHeight;
  }, [entries, expanded, following, selected]);

  return (
    <aside
      aria-labelledby="link-monitor-title"
      className={clsx(
        "h-full min-h-0 w-full shrink-0 flex-col bg-background text-foreground lg:w-[min(40vw,28rem)] lg:border-l lg:border-separator",
        expanded ? "flex" : "hidden",
      )}
      id="link-monitor-panel"
    >
      <div className="shrink-0 border-b border-separator px-4 py-3">
        <div className="flex items-center justify-between gap-2">
          <div className="flex flex-wrap items-center gap-2">
            <h2
              ref={titleRef}
              className="text-base font-semibold outline-none"
              id="link-monitor-title"
              tabIndex={-1}
            >
              链路监控
            </h2>
            {terminalId ? (
              <Chip
                color={statusColors[monitor.status]}
                size="sm"
                variant="soft"
              >
                {statusLabels[monitor.status]}
              </Chip>
            ) : null}
          </div>
          <Button
            aria-label="最小化链路监控"
            size="sm"
            variant="ghost"
            onPress={onMinimize}
          >
            <Minus aria-hidden="true" className="size-4" />
            最小化
          </Button>
        </div>
        {terminalId ? (
          <div className="mt-1 flex items-baseline gap-2 text-xs text-muted">
            <span className="shrink-0">终端</span>
            <span className="font-mono wrap-anywhere text-foreground">
              {terminalId}
            </span>
          </div>
        ) : null}
      </div>
      {terminalId ? (
        <>
          <div className="flex shrink-0 flex-wrap items-end gap-2 border-b border-separator px-4 py-2">
            <NumberField
              className="shrink-0 flex-row items-center gap-2"
              formatOptions={limitFormatOptions}
              maxValue={MAX_LINK_MONITOR_ENTRIES}
              minValue={1}
              step={1}
              value={monitor.limit}
              variant="secondary"
              onChange={monitor.setLimit}
            >
              <Label
                className="text-xs whitespace-nowrap text-muted"
                title={`范围 1 至 ${MAX_LINK_MONITOR_ENTRIES} 条`}
              >
                保留条数
              </Label>
              <NumberField.Group className="h-8 w-20 grid-cols-1">
                <NumberField.Input className="h-full w-full py-0" />
              </NumberField.Group>
            </NumberField>
            <Dropdown>
              <Dropdown.Trigger>
                <Button size="sm" variant="secondary">
                  事件筛选
                  <ChevronDown aria-hidden="true" className="size-3.5" />
                </Button>
              </Dropdown.Trigger>
              <Dropdown.Popover>
                <Dropdown.Menu
                  disallowEmptySelection
                  aria-label="事件筛选"
                  selectedKeys={selected}
                  selectionMode="multiple"
                  onSelectionChange={setSelected}
                >
                  {eventOptions.map(([code, label]) => (
                    <Dropdown.Item key={code} id={code} textValue={label}>
                      {label}
                      <Dropdown.ItemIndicator />
                    </Dropdown.Item>
                  ))}
                </Dropdown.Menu>
              </Dropdown.Popover>
            </Dropdown>
            <Button
              className="ml-auto"
              size="sm"
              variant={monitor.connection ? "danger-soft" : "secondary"}
              onPress={() => {
                if (monitor.connection) monitor.stop();
                else monitor.start(terminalId);
              }}
            >
              {monitor.connection ? "停止监听" : "重新监听"}
            </Button>
          </div>
          <div
            ref={scrollRef}
            aria-label="链路事件列表"
            className="min-h-0 flex-1 space-y-2 overflow-y-auto p-3"
            role="region"
            // eslint-disable-next-line jsx-a11y/no-noninteractive-tabindex -- 为滚动区域保留键盘焦点。
            tabIndex={0}
            onScroll={(event) => {
              const { clientHeight, scrollHeight, scrollTop } =
                event.currentTarget;

              monitor.setFollowing(
                scrollHeight - scrollTop - clientHeight < 24,
              );
            }}
          >
            {visibleEntries.map(({ sequence, event }) => (
              <MonitorEvent key={`${terminalId}-${sequence}`} event={event} />
            ))}
            {visibleEntries.length === 0 ? (
              <p className="py-8 text-center text-sm text-muted">
                {entries.length > 0
                  ? "暂无符合筛选条件的事件"
                  : monitor.status === "listening"
                    ? "等待终端事件…"
                    : "暂无事件"}
              </p>
            ) : null}
          </div>
          {!following ? (
            <div className="flex shrink-0 justify-center border-t border-separator py-2">
              <Button
                size="sm"
                variant="secondary"
                onPress={() => monitor.setFollowing(true)}
              >
                <ArrowDown aria-hidden="true" className="size-4" />
                {monitor.unread > 0 ? `${monitor.unread} 条新事件` : "回到最新"}
              </Button>
            </div>
          ) : null}
        </>
      ) : (
        <p className="px-4 py-8 text-center text-sm text-muted">
          在会话列表选择要监听的终端。
        </p>
      )}
    </aside>
  );
}
