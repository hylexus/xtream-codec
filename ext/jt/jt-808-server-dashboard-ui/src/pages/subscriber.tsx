import { Button, Chip, Popover, Tooltip } from "@heroui/react";
import { Braces, RefreshCw } from "lucide-react";
import { Key, useState } from "react";

import { PageSection } from "@/components/page-header.tsx";
import { DataTable, DataTableColumn } from "@/components/ui/data-table.tsx";
import { usePageList } from "@/hooks/use-page-list.ts";

type Subscriber = {
  id: string;
  interestedEvents?: { code: number; description?: string }[] | null;
  metadata?: Record<string, unknown> | null;
  createdAt?: string | null;
};

const columns: DataTableColumn<Subscriber>[] = [
  { key: "id", label: "订阅 ID", isRowHeader: true, width: "16.5rem" },
  { key: "interestedEvents", label: "订阅事件", width: "15rem" },
  { key: "metadata", label: "元数据" },
  { key: "createdAt", label: "创建时间", width: "11rem" },
];

function SubscriberMetadata({
  metadata,
}: {
  metadata: Subscriber["metadata"];
}) {
  if (!metadata || Object.keys(metadata).length === 0) {
    return <span className="text-muted">—</span>;
  }

  const source = typeof metadata.source === "string" ? metadata.source : "";
  const clientIp =
    typeof metadata.clientIp === "string" ? metadata.clientIp : "";

  return (
    <div className="flex min-w-0 items-center gap-2">
      <div className="flex min-w-0 flex-wrap items-center gap-x-2 gap-y-0.5">
        {source && (
          <Chip className="max-w-full" size="sm" variant="soft">
            <span className="block truncate">{source}</span>
          </Chip>
        )}
        {clientIp && (
          <span className="max-w-full truncate font-mono text-xs text-muted">
            {clientIp}
          </span>
        )}
      </div>
      <Popover>
        <Popover.Trigger>
          <Button
            isIconOnly
            aria-label="查看完整元数据"
            className="size-7 shrink-0 text-muted hover:text-foreground"
            size="sm"
            variant="ghost"
          >
            <Braces aria-hidden="true" className="size-4" />
          </Button>
        </Popover.Trigger>
        <Popover.Content className="w-[min(28rem,90vw)]">
          <Popover.Dialog>
            <Popover.Heading>元数据</Popover.Heading>
            <pre className="mt-2 max-h-72 overflow-auto rounded-lg bg-background-secondary p-3 text-xs wrap-anywhere whitespace-pre-wrap">
              {JSON.stringify(metadata, null, 2)}
            </pre>
          </Popover.Dialog>
        </Popover.Content>
      </Popover>
    </div>
  );
}

function renderSubscriberCell(item: Subscriber, columnKey: Key) {
  switch (columnKey) {
    case "id":
      return (
        <Tooltip>
          <Tooltip.Trigger className="block max-w-full truncate font-mono text-xs text-muted">
            {item.id}
          </Tooltip.Trigger>
          <Tooltip.Content>{item.id}</Tooltip.Content>
        </Tooltip>
      );
    case "interestedEvents":
      return item.interestedEvents?.length ? (
        <div className="flex flex-wrap gap-1">
          {item.interestedEvents.map((event) => (
            <Chip
              key={event.code}
              className="max-w-full"
              color={event.code === -1 ? "accent" : "default"}
              size="sm"
              title={`事件代码 ${event.code}`}
              variant="soft"
            >
              <span className="block truncate">
                {event.description || event.code}
              </span>
            </Chip>
          ))}
        </div>
      ) : (
        <span className="text-muted">—</span>
      );
    case "metadata":
      return <SubscriberMetadata metadata={item.metadata} />;
    case "createdAt":
      return (
        <span className="text-sm whitespace-nowrap tabular-nums">
          {item.createdAt?.replace(/\.\d{3}$/, "") || "—"}
        </span>
      );
    default:
      return null;
  }
}

export const SubscribePage = () => {
  const [pageSize, setPageSize] = useState(10);
  const {
    setPage,
    page,
    pages,
    tableData,
    error,
    isLoading,
    isValidating,
    mutate,
  } = usePageList<Subscriber>(
    "event-publisher/subscribers",
    pageSize,
    undefined,
    { dedupingInterval: 0 },
  );
  const items = tableData?.data ?? [];

  return (
    <PageSection>
      <DataTable
        stickyHeader
        actions={
          <Button
            aria-label="刷新订阅列表"
            className="h-8 shrink-0 gap-1.5 px-2.5 text-xs"
            isPending={isValidating}
            size="sm"
            variant="secondary"
            onPress={() => void mutate()}
          >
            <RefreshCw
              aria-hidden="true"
              className={isValidating ? "motion-safe:animate-spin" : undefined}
            />
            刷新
          </Button>
        }
        ariaLabel="事件订阅列表"
        columns={columns}
        emptyMessage="暂无订阅"
        fixedLayoutMinWidth="52rem"
        items={items}
        loadFailure={
          error
            ? {
                receivedAt: tableData?.receivedAt,
                retrying: isValidating,
                onRetry: () => void mutate(),
              }
            : undefined
        }
        loading={isLoading}
        page={page}
        pageSize={pageSize}
        pages={pages}
        renderCell={renderSubscriberCell}
        tableRootProps={{
          variant: "primary",
          className: "[&_[data-slot=table-cell]]:py-1.5",
        }}
        total={tableData?.total}
        onPageChange={setPage}
        onPageSizeChange={setPageSize}
      />
    </PageSection>
  );
};
