import { type SortDescriptor, Table } from "@heroui/react";
import clsx from "clsx";
import { ComponentProps, CSSProperties, Fragment, Key, ReactNode } from "react";
import { useTranslation } from "react-i18next";

import { ListPageFooter } from "@/components/list-page-footer.tsx";
import { ListCard } from "@/components/ui/list-card.tsx";
import { ListRequestError } from "@/components/ui/list-request-error.tsx";
import { LoadingPanel } from "@/components/ui/loading-panel.tsx";

export type DataTableColumn<T> = {
  key: keyof T | string;
  label: string;
  isRowHeader?: boolean;
  allowsSorting?: boolean;
  width?: CSSProperties["width"];
};

type DataTableProps<T extends { id?: string }> = {
  label?: string;
  total?: number;
  columns: DataTableColumn<T>[];
  items: T[];
  ariaLabel: string;
  page: number;
  pages: number;
  pageSize: number;
  onPageChange: (page: number) => void;
  onPageSizeChange: (pageSize: number) => void;
  sortDescriptor?: SortDescriptor;
  onSortChange?: (sort: SortDescriptor) => void;
  renderCell: (item: T, columnKey: Key) => ReactNode;
  renderRowDetails?: (item: T) => ReactNode;
  actions?: ReactNode;
  searchPlaceholder?: string;
  searchValue?: string;
  onSearchChange?: (value: string) => void;
  loading?: boolean;
  loadFailure?: ComponentProps<typeof ListRequestError>;
  emptyMessage?: string;
  filters?: ReactNode;
  stickyHeader?: boolean;
  fixedLayoutMinWidth?: CSSProperties["minWidth"];
  tableRootProps?: Pick<
    ComponentProps<typeof Table.Root>,
    "className" | "variant"
  >;
};

export function DataTable<T extends { id?: string }>({
  label,
  total,
  columns,
  items,
  ariaLabel,
  page,
  pages,
  pageSize,
  onPageChange,
  onPageSizeChange,
  sortDescriptor,
  onSortChange,
  renderCell,
  renderRowDetails,
  actions,
  searchPlaceholder,
  searchValue,
  onSearchChange,
  loading,
  loadFailure,
  emptyMessage,
  filters,
  stickyHeader,
  fixedLayoutMinWidth,
  tableRootProps,
}: DataTableProps<T>) {
  const { t } = useTranslation();
  const fixedLayout = fixedLayoutMinWidth != null;
  const hasResult = total != null;

  return (
    <ListCard
      actions={actions}
      filters={filters}
      footer={
        <ListPageFooter
          page={page}
          pageSize={pageSize}
          pages={pages}
          total={total}
          onPageChange={onPageChange}
          onPageSizeChange={onPageSizeChange}
        />
      }
      searchPlaceholder={searchPlaceholder}
      searchValue={searchValue}
      title={label}
      total={total}
      onSearchChange={onSearchChange}
    >
      {loadFailure ? <ListRequestError {...loadFailure} /> : null}
      {loading && !hasResult && !loadFailure ? <LoadingPanel /> : null}
      {hasResult ? (
        <Table.Root
          {...tableRootProps}
          className={clsx(
            "flex min-h-0 w-full flex-col",
            renderRowDetails && "@container",
            tableRootProps?.className,
          )}
        >
          <Table.ScrollContainer
            className={clsx(
              "min-h-0",
              fixedLayout && "[scrollbar-gutter:stable]",
            )}
          >
            <Table.Content
              aria-label={ariaLabel}
              className={fixedLayout ? "table-fixed" : undefined}
              sortDescriptor={sortDescriptor}
              style={{ minWidth: fixedLayoutMinWidth }}
              onSortChange={onSortChange}
            >
              <Table.Header
                className={stickyHeader ? "sticky top-0 z-10" : undefined}
              >
                {columns.map((column) => (
                  <Table.Column
                    key={String(column.key)}
                    allowsSorting={column.allowsSorting}
                    className={fixedLayout ? "whitespace-nowrap" : undefined}
                    id={column.allowsSorting ? String(column.key) : undefined}
                    isRowHeader={column.isRowHeader}
                    style={{ width: column.width }}
                  >
                    {column.allowsSorting
                      ? ({ sortDirection }) => (
                          <Table.SortableColumnHeader
                            className={
                              sortDirection ? "text-accent" : undefined
                            }
                            sortDirection={sortDirection}
                          >
                            {column.label}
                          </Table.SortableColumnHeader>
                        )
                      : column.label}
                  </Table.Column>
                ))}
              </Table.Header>
              <Table.Body
                renderEmptyState={() => (
                  <p
                    className="px-4 py-8 text-center text-sm text-muted"
                    role="status"
                  >
                    {emptyMessage ?? t("common.noData")}
                  </p>
                )}
              >
                {items.map((item) => {
                  const id = String(item?.id ?? "");
                  const details = renderRowDetails?.(item);

                  return (
                    <Fragment key={id}>
                      <Table.Row id={id} value={item}>
                        {columns.map((column) => (
                          <Table.Cell key={String(column.key)}>
                            {renderCell(item, column.key as Key)}
                          </Table.Cell>
                        ))}
                      </Table.Row>
                      {details != null ? (
                        <Table.Row id={`details:${id}`}>
                          <Table.Cell colSpan={columns.length}>
                            <div className="max-w-[calc(100cqw-2.5rem)]">
                              {details}
                            </div>
                          </Table.Cell>
                        </Table.Row>
                      ) : null}
                    </Fragment>
                  );
                })}
              </Table.Body>
            </Table.Content>
          </Table.ScrollContainer>
        </Table.Root>
      ) : null}
    </ListCard>
  );
}
