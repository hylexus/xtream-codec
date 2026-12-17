import type { TFunction } from "i18next";

import { useTranslation } from "react-i18next";
import {
  Button,
  Chip,
  Popover,
  type SortDescriptor,
  Tooltip,
  useLocale,
} from "@heroui/react";
import { Braces, RefreshCw } from "lucide-react";
import { Key, useState } from "react";

import { PageSection } from "@/components/page-header.tsx";
import { DataTable, DataTableColumn } from "@/components/ui/data-table.tsx";
import { formatServerTime } from "@/i18n/format.ts";
import { usePageList } from "@/hooks/use-page-list.ts";

type Subscriber = {
  id: string;
  interestedEvents?: { code: number; description?: string }[] | null;
  metadata?: Record<string, unknown> | null;
  createdAt?: string | null;
};

const columns: DataTableColumn<Subscriber>[] = [
  { key: "id", label: "subscriber.id", isRowHeader: true, width: "16.5rem" },
  { key: "interestedEvents", label: "subscriber.events", width: "15rem" },
  { key: "metadata", label: "common.metadata" },
  {
    key: "createdAt",
    label: "common.createdAt",
    width: "11rem",
    allowsSorting: true,
  },
];

function SubscriberMetadata({
  metadata,
}: {
  metadata: Subscriber["metadata"];
}) {
  const { t } = useTranslation();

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
            aria-label={t("subscriber.viewMetadata")}
            className="size-7 shrink-0 text-muted hover:text-foreground"
            size="sm"
            variant="ghost"
          >
            <Braces aria-hidden="true" className="size-4" />
          </Button>
        </Popover.Trigger>
        <Popover.Content className="w-[min(28rem,90vw)]">
          <Popover.Dialog>
            <Popover.Heading>{t("common.metadata")}</Popover.Heading>
            <pre className="mt-2 max-h-72 overflow-auto rounded-lg bg-background-secondary p-3 text-xs wrap-anywhere whitespace-pre-wrap">
              {JSON.stringify(metadata, null, 2)}
            </pre>
          </Popover.Dialog>
        </Popover.Content>
      </Popover>
    </div>
  );
}

function renderSubscriberCell(
  item: Subscriber,
  columnKey: Key,
  t: TFunction,
  locale: string,
) {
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
              title={t("subscriber.eventCode", { code: event.code })}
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
          {item.createdAt ? formatServerTime(locale, item.createdAt) : "—"}
        </span>
      );
    default:
      return null;
  }
}

export const SubscribePage = () => {
  const { t } = useTranslation();
  const { locale } = useLocale();
  const [pageSize, setPageSize] = useState(10);
  const [sort, setSort] = useState<SortDescriptor>({
    column: "createdAt",
    direction: "descending",
  });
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
    sort.direction === "ascending" ? { sortDirection: "asc" } : undefined,
    { dedupingInterval: 0 },
  );
  const items = tableData?.data ?? [];

  return (
    <PageSection>
      <DataTable
        stickyHeader
        actions={
          <Button
            aria-label={t("subscriber.refresh")}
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
            {t("common.refresh")}
          </Button>
        }
        ariaLabel={t("subscriber.list")}
        columns={columns.map((column) => ({
          ...column,
          label: t(column.label),
        }))}
        emptyMessage={t("subscriber.empty")}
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
        renderCell={(item, columnKey) =>
          renderSubscriberCell(item, columnKey, t, locale)
        }
        sortDescriptor={sort}
        tableRootProps={{
          variant: "primary",
          className: "[&_[data-slot=table-cell]]:py-1.5",
        }}
        total={tableData?.total}
        onPageChange={setPage}
        onPageSizeChange={setPageSize}
        onSortChange={(nextSort) => {
          setSort(nextSort);
          setPage(1);
        }}
      />
    </PageSection>
  );
};
