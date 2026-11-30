import { useTranslation } from "react-i18next";
import {
  Button,
  Chip,
  Input,
  Label,
  TextField,
  Tooltip,
  useLocale,
} from "@heroui/react";
import { FC, useEffect, useMemo, useState } from "react";
import useSWR from "swr";

import { Segment } from "@/components/ui/segment.tsx";
import { ListCard } from "@/components/ui/list-card.tsx";
import { ListRequestError } from "@/components/ui/list-request-error.tsx";
import { LoadingPanel } from "@/components/ui/loading-panel.tsx";
import { PageShell } from "@/components/ui/page-shell.tsx";
import { formatNumber } from "@/i18n/format.ts";
import { request } from "@/utils/request.ts";

interface HandlerInfo {
  handler: string;
  nonBlocking: boolean;
  handlerDesc: string;
  messageId: number;
  messageIdAsHexString: string;
  messageIdDesc: string;
  version: string;
  scheduler: string;
  rejectBlockingTask: boolean;
  virtualThread: boolean;
}

type GroupKey = string;

interface GroupData {
  key: GroupKey;
  label: string;
  subLabel?: string;
  handlers: HandlerInfo[];
}

/** 避免 `?? []` 每次渲染新引用，触发 groupedData / expandedKeys 连锁更新与 effect 死循环 */
const EMPTY_HANDLER_LIST: HandlerInfo[] = [];

const statusColors = {
  "mappings.virtualThread": "success",
  "mappings.nonBlocking": "success",
  "mappings.syncAllowed": "warning",
  "mappings.checkScheduler": "danger",
  "mappings.blocking": "success",
} as const;

const statusKey = ({
  virtualThread,
  nonBlocking,
  rejectBlockingTask,
}: HandlerInfo) => {
  if (virtualThread) return "mappings.virtualThread";
  if (nonBlocking)
    return rejectBlockingTask ? "mappings.nonBlocking" : "mappings.syncAllowed";

  return rejectBlockingTask ? "mappings.checkScheduler" : "mappings.blocking";
};

const getVersionLabel = (version: string) => {
  const map: Record<string, string> = {
    VERSION_2011: "2011",
    VERSION_2013: "2013",
    VERSION_2019: "2019",
  };

  return map[version] ?? version;
};

const getVersionChipColor = (
  version: string,
): "accent" | "default" | "success" | "warning" | "danger" => {
  const map: Record<
    string,
    "accent" | "default" | "success" | "warning" | "danger"
  > = {
    VERSION_2011: "warning",
    VERSION_2013: "default",
    VERSION_2019: "accent",
    AUTO_DETECTION: "success",
  };

  return map[version] ?? "default";
};

const StatusChip: FC<{ item: HandlerInfo }> = ({ item }) => {
  const { t } = useTranslation();
  const status = statusKey(item);

  return (
    <Chip color={statusColors[status]} size="sm" variant="soft">
      {t(status)}
    </Chip>
  );
};

const VersionChip: FC<{ version: string }> = ({ version }) => {
  const { t } = useTranslation();

  return (
    <Chip color={getVersionChipColor(version)} size="sm" variant="soft">
      {version === "AUTO_DETECTION"
        ? t("mappings.auto")
        : getVersionLabel(version)}
    </Chip>
  );
};

const getHandlerClassName = (handler: string): string => {
  const parts = handler.split("#");

  return parts[0].replace(/^.*\./, "");
};

const GROUP_BY_OPTIONS = [
  { id: "messageId", label: "common.messageId" },
  { id: "version", label: "common.protocolVersion" },
  { id: "className", label: "common.handler" },
  { id: "status", label: "common.status" },
  { id: "scheduler", label: "common.scheduler" },
] as const;

export const MappingsPage = () => {
  const { t } = useTranslation();
  const { locale } = useLocale();
  const [searchKey, setSearchKey] = useState("");
  const [groupBy, setGroupBy] = useState<string>("messageId");

  const { data, error, isLoading, isValidating, mutate } = useSWR(
    "mappings",
    async () => {
      const result = await request<{ dispatcherXtreamHandler: HandlerInfo[] }>({
        path: "actuator/mappings",
        method: "GET",
      });

      return { ...result, receivedAt: Date.now() };
    },
  );

  const rawData = data?.dispatcherXtreamHandler ?? EMPTY_HANDLER_LIST;

  const filteredData = useMemo(() => {
    const key = searchKey.trim().toLowerCase();

    if (!key) return rawData;

    return rawData.filter(
      (item) =>
        item.messageIdAsHexString.toLowerCase().includes(key) ||
        item.messageIdDesc.toLowerCase().includes(key) ||
        item.handler.toLowerCase().includes(key) ||
        item.scheduler.toLowerCase().includes(key),
    );
  }, [rawData, searchKey]);

  const groupedData = useMemo<GroupData[]>(() => {
    const map = new Map<GroupKey, GroupData>();

    for (const item of filteredData) {
      let key: GroupKey;
      let label: string;
      let subLabel: string | undefined;

      switch (groupBy) {
        case "messageId":
          key = String(item.messageId);
          label = item.messageIdAsHexString;
          subLabel = item.messageIdDesc;
          break;
        case "version":
          key = item.version;
          label = getVersionLabel(item.version);
          break;
        case "className":
          key = getHandlerClassName(item.handler);
          label = getHandlerClassName(item.handler);
          break;
        case "status":
          key = statusKey(item);
          label = key;
          break;
        case "scheduler":
          key = item.scheduler;
          label = item.scheduler;
          break;
        default:
          key = String(item.messageId);
          label = item.messageIdAsHexString;
      }

      const existing = map.get(key);

      if (existing) {
        existing.handlers.push(item);
      } else {
        map.set(key, { key, label, subLabel, handlers: [item] });
      }
    }

    const sorted = Array.from(map.values());

    if (groupBy === "messageId") {
      sorted.sort((a, b) => Number(a.key) - Number(b.key));
    } else {
      sorted.sort((a, b) => a.label.localeCompare(b.label));
    }

    return sorted;
  }, [filteredData, groupBy]);

  const stats = useMemo(() => {
    const total = rawData.length;
    let nonBlocking = 0;
    let blocking = 0;
    let virtualThread = 0;

    for (const item of rawData) {
      if (item.virtualThread) virtualThread++;
      else if (item.nonBlocking) nonBlocking++;
      else blocking++;
    }

    return { total, nonBlocking, blocking, virtualThread };
  }, [rawData]);

  const expandedKeys = useMemo(
    () => new Set(groupedData.map((g) => g.key)),
    [groupedData],
  );
  const [expanded, setExpanded] = useState<Set<GroupKey>>(new Set());

  useEffect(() => {
    setExpanded(expandedKeys);
  }, [expandedKeys]);

  const toggleExpand = (key: GroupKey) => {
    setExpanded((prev) => {
      const next = new Set(prev);

      if (next.has(key)) next.delete(key);
      else next.add(key);

      return next;
    });
  };

  const expandAll = () => setExpanded(expandedKeys);
  const collapseAll = () => setExpanded(new Set());

  const getGroupLabel = (group: GroupData) => {
    if (groupBy === "status") {
      return (
        <Chip
          color={statusColors[group.key as keyof typeof statusColors]}
          size="sm"
          variant="soft"
        >
          {t(group.key)}
        </Chip>
      );
    }
    if (groupBy === "version") {
      return (
        <Chip color={getVersionChipColor(group.key)} size="sm" variant="soft">
          {group.key === "AUTO_DETECTION" ? t("mappings.auto") : group.label}
        </Chip>
      );
    }

    return (
      <span className="min-w-0 font-mono wrap-anywhere">{group.label}</span>
    );
  };

  const getGroupHeader = (group: GroupData) => {
    return (
      <Button
        aria-expanded={expanded.has(group.key)}
        className="h-auto min-h-12 w-full flex-wrap justify-start rounded-lg px-3 py-2 text-left whitespace-normal"
        variant="ghost"
        onPress={() => toggleExpand(group.key)}
      >
        <span aria-hidden="true" className="text-xs text-muted">
          {expanded.has(group.key) ? "▼" : "▶"}
        </span>
        {groupBy === "messageId" ? (
          <>
            <Chip className="font-mono" size="sm" variant="soft">
              {group.label}
            </Chip>
            <span className="min-w-0 text-sm wrap-anywhere">
              {group.subLabel}
            </span>
          </>
        ) : (
          getGroupLabel(group)
        )}
        <Chip color="default" size="sm" variant="tertiary">
          {t("mappings.groupCount", {
            count: group.handlers.length,
            value: formatNumber(locale, group.handlers.length),
          })}
        </Chip>
      </Button>
    );
  };

  return (
    <PageShell>
      <ListCard
        actions={
          <>
            <Button size="sm" variant="secondary" onPress={expandAll}>
              {t("mappings.expandAll")}
            </Button>
            <Button size="sm" variant="secondary" onPress={collapseAll}>
              {t("mappings.collapseAll")}
            </Button>
          </>
        }
        filters={
          <>
            <Segment
              aria-label={t("mappings.groupBy")}
              className="max-w-full overflow-x-auto"
              selectedKey={groupBy}
              variant="default"
              onSelectionChange={(key) => setGroupBy(String(key))}
            >
              {GROUP_BY_OPTIONS.map((opt, index) => (
                <Segment.Item key={opt.id} id={opt.id}>
                  {index > 0 ? <Segment.Separator /> : null}
                  {t(opt.label)}
                </Segment.Item>
              ))}
            </Segment>
            <div className="flex w-96 max-w-full items-center gap-2">
              <TextField
                className="min-w-0 flex-1"
                value={searchKey}
                onChange={setSearchKey}
              >
                <Label className="sr-only">{t("common.search")}</Label>
                <Input
                  className="h-8 py-0 text-sm"
                  placeholder={t("mappings.searchPlaceholder")}
                  variant="secondary"
                />
              </TextField>
            </div>
          </>
        }
        footer={
          data && (
            <div className="flex flex-wrap items-center gap-2 text-sm text-muted tabular-nums">
              <span>
                {t("mappings.total", {
                  count: stats.total,
                  value: formatNumber(locale, stats.total),
                })}
              </span>
              <Chip color="success" size="sm" variant="soft">
                {t("mappings.nonBlocking")}{" "}
                {formatNumber(locale, stats.nonBlocking)}
              </Chip>
              <Chip color="warning" size="sm" variant="soft">
                {t("mappings.blocking")} {formatNumber(locale, stats.blocking)}
              </Chip>
              <Chip size="sm" variant="soft">
                {t("mappings.virtualThread")}{" "}
                {formatNumber(locale, stats.virtualThread)}
              </Chip>
            </div>
          )
        }
      >
        {error ? (
          <ListRequestError
            receivedAt={data?.receivedAt}
            retrying={isValidating}
            onRetry={() => void mutate()}
          />
        ) : null}
        {isLoading && !data && !error ? <LoadingPanel /> : null}
        <div className="min-h-0 overflow-y-auto border-t border-separator empty:border-0">
          {groupedData.length === 0 ? (
            data ? (
              <div
                className="py-8 text-center text-sm text-muted"
                role="status"
              >
                {searchKey.trim() ? t("common.noMatch") : t("mappings.empty")}
              </div>
            ) : null
          ) : (
            <div className="divide-y divide-separator">
              {groupedData.map((group) => (
                <div key={group.key}>
                  {getGroupHeader(group)}
                  {expanded.has(group.key) && (
                    <div className="mb-2 overflow-x-auto rounded-lg bg-background-secondary p-2">
                      <table
                        aria-label={
                          groupBy === "status"
                            ? t(group.key)
                            : groupBy === "version" &&
                                group.key === "AUTO_DETECTION"
                              ? t("mappings.auto")
                              : group.label
                        }
                        className="w-full min-w-[42rem] border-collapse text-sm"
                      >
                        <thead>
                          <tr className="text-left text-default-500">
                            <th className="p-2 font-medium">
                              {t("common.messageId")}
                            </th>
                            <th className="p-2 font-medium">
                              {t("common.status")}
                            </th>
                            <th className="p-2 font-medium">
                              {t("common.handler")}
                            </th>
                            <th className="p-2 font-medium">
                              {t("common.protocolVersion")}
                            </th>
                            <th className="p-2 font-medium">
                              {t("common.scheduler")}
                            </th>
                            <th className="p-2 font-medium">
                              {t("common.notes")}
                            </th>
                          </tr>
                        </thead>
                        <tbody>
                          {group.handlers.map((handler, idx) => (
                            <tr
                              key={`${group.key}-${idx}`}
                              className="border-t border-separator"
                            >
                              <td className="p-2 align-top">
                                <div className="flex items-center gap-1">
                                  <Chip
                                    className="font-mono text-xs"
                                    size="sm"
                                    variant="soft"
                                  >
                                    {handler.messageIdAsHexString}
                                  </Chip>
                                  <span className="whitespace-nowrap text-xs text-default-500">
                                    {handler.messageIdDesc}
                                  </span>
                                </div>
                              </td>
                              <td className="p-2 align-top">
                                <StatusChip item={handler} />
                              </td>
                              <td className="p-2 align-top">
                                <Tooltip>
                                  <Tooltip.Trigger>
                                    <span className="cursor-pointer font-mono text-xs">
                                      {handler.handler.replace(/^.*\./, "")}
                                    </span>
                                  </Tooltip.Trigger>
                                  <Tooltip.Content>
                                    <span className="max-w-md break-all text-xs">
                                      {handler.handler}
                                    </span>
                                  </Tooltip.Content>
                                </Tooltip>
                              </td>
                              <td className="p-2 align-top">
                                <VersionChip version={handler.version} />
                              </td>
                              <td className="p-2 align-top">
                                <span className="font-mono text-xs text-default-500">
                                  {handler.scheduler}
                                </span>
                              </td>
                              <td className="p-2 align-top">
                                <span className="text-xs text-default-400">
                                  {handler.handlerDesc || "-"}
                                </span>
                              </td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  )}
                </div>
              ))}
            </div>
          )}
        </div>
      </ListCard>
    </PageShell>
  );
};
