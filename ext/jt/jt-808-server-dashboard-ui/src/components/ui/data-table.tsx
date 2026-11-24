import { Table } from "@heroui/react";
import clsx from "clsx";
import { ComponentProps, CSSProperties, Key, ReactNode } from "react";

import { PagePagination } from "@/components/page-pagination.tsx";
import { LoadingPanel } from "@/components/ui/loading-panel.tsx";
import { TableCard } from "@/components/ui/table-card.tsx";

export type DataTableColumn<T> = {
  key: keyof T | string;
  label: string;
  isRowHeader?: boolean;
  width?: CSSProperties["width"];
};

type DataTableProps<T extends { id?: string }> = {
  label?: string;
  total: number;
  columns: DataTableColumn<T>[];
  items: T[];
  ariaLabel: string;
  page: number;
  pages: number;
  onPageChange: (page: number) => void;
  renderCell: (item: T, columnKey: Key) => ReactNode;
  searchAction?: ReactNode;
  searchPlaceholder?: string;
  searchValue?: string;
  onSearchChange?: (value: string) => void;
  loading?: boolean;
  toolbar?: ReactNode;
  paginationControls?: ReactNode;
  fitAvailableHeight?: boolean;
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
  onPageChange,
  renderCell,
  searchAction,
  searchPlaceholder,
  searchValue,
  onSearchChange,
  loading,
  toolbar,
  paginationControls,
  fitAvailableHeight,
  stickyHeader,
  fixedLayoutMinWidth,
  tableRootProps,
}: DataTableProps<T>) {
  const fixedLayout = fixedLayoutMinWidth != null;

  return (
    <TableCard
      fitAvailableHeight={fitAvailableHeight}
      footer={
        <>
          <p className="text-sm text-muted">共 {total} 条</p>
          {pages > 0 ? (
            <div
              className={
                paginationControls ? "min-w-0 flex-[1_1_15rem]" : "contents"
              }
            >
              <PagePagination
                page={page}
                total={pages}
                onChange={onPageChange}
              />
            </div>
          ) : null}
          {paginationControls}
        </>
      }
      footerClassName={paginationControls ? "pt-2" : undefined}
      searchAction={searchAction}
      searchPlaceholder={searchPlaceholder}
      searchValue={searchValue}
      title={label}
      toolbar={toolbar}
      total={total}
      onSearchChange={onSearchChange}
    >
      {loading && items.length === 0 ? (
        <LoadingPanel />
      ) : (
        <Table.Root
          {...tableRootProps}
          className={clsx(
            "w-full",
            fitAvailableHeight && "flex min-h-0 flex-col",
            tableRootProps?.className,
          )}
        >
          <Table.ScrollContainer
            className={clsx(
              fitAvailableHeight ? "min-h-0" : "max-h-[70vh]",
              fixedLayout && "[scrollbar-gutter:stable]",
            )}
          >
            <Table.Content
              aria-label={ariaLabel}
              className={fixedLayout ? "table-fixed" : undefined}
              style={{ minWidth: fixedLayoutMinWidth }}
            >
              <Table.Header
                className={stickyHeader ? "sticky top-0 z-10" : undefined}
              >
                {columns.map((column) => (
                  <Table.Column
                    key={String(column.key)}
                    className={fixedLayout ? "whitespace-nowrap" : undefined}
                    isRowHeader={column.isRowHeader}
                    style={{ width: column.width }}
                  >
                    {column.label}
                  </Table.Column>
                ))}
              </Table.Header>
              <Table.Body items={items}>
                {(item) => (
                  <Table.Row id={String(item?.id ?? "")}>
                    {columns.map((column) => (
                      <Table.Cell key={String(column.key)}>
                        {renderCell(item, column.key as Key)}
                      </Table.Cell>
                    ))}
                  </Table.Row>
                )}
              </Table.Body>
            </Table.Content>
          </Table.ScrollContainer>
        </Table.Root>
      )}
    </TableCard>
  );
}
