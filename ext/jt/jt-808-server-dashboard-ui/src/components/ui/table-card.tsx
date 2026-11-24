import { Card, Chip, Input } from "@heroui/react";
import clsx from "clsx";
import { Search } from "lucide-react";
import { ReactNode } from "react";

import { ListTableToolbar } from "@/components/ui/list-table-toolbar.tsx";
import {
  DashboardCard,
  DashboardCardBody,
  DashboardCardFooter,
  DashboardCardHeader,
} from "@/components/ui/dashboard-card.tsx";

type TableCardProps = {
  title?: string;
  total?: number;
  searchAction?: ReactNode;
  searchPlaceholder?: string;
  searchValue?: string;
  onSearchChange?: (value: string) => void;
  toolbar?: ReactNode;
  fitAvailableHeight?: boolean;
  footer?: ReactNode;
  footerClassName?: string;
  children: ReactNode;
};

export function TableCard({
  title,
  total,
  searchAction,
  searchPlaceholder = "搜索...",
  searchValue,
  onSearchChange,
  toolbar,
  fitAvailableHeight,
  footer,
  footerClassName,
  children,
}: TableCardProps) {
  const search = (
    <div
      className={clsx(
        "relative w-full",
        title ? "min-w-[10rem]" : "min-w-0",
        title || searchAction ? "sm:w-48" : "sm:w-40",
      )}
    >
      <Search
        className={clsx(
          "pointer-events-none absolute top-1/2 size-4 -translate-y-1/2 text-muted",
          title ? "left-3" : "left-2",
        )}
        strokeWidth={1.75}
      />
      <Input
        aria-label="搜索"
        className={title ? "pl-9" : "h-8 py-0 pl-7 text-sm"}
        fullWidth={Boolean(searchAction)}
        placeholder={searchPlaceholder}
        value={searchValue}
        variant="secondary"
        onChange={
          onSearchChange
            ? (event) => onSearchChange(event.target.value)
            : undefined
        }
      />
    </div>
  );
  const actions = (
    <div className="flex flex-wrap items-center gap-2">
      {toolbar ?? <ListTableToolbar />}
      {searchAction ? (
        <div className="flex w-full min-w-0 items-center gap-2 sm:w-auto">
          {search}
          {searchAction}
        </div>
      ) : (
        search
      )}
    </div>
  );

  return (
    <DashboardCard
      className={clsx(
        "flex h-full min-h-0 flex-col",
        !title && "gap-2",
        fitAvailableHeight && "max-h-[max(100cqh,20rem)]",
      )}
    >
      {title ? (
        <DashboardCardHeader
          actions={actions}
          className="py-2.5"
          title={
            <span className="flex flex-wrap items-center gap-2">
              <span>{title}</span>
              {total != null ? (
                <Chip className="tabular-nums" size="sm" variant="soft">
                  {total}
                </Chip>
              ) : null}
            </span>
          }
        />
      ) : (
        <Card.Header>{actions}</Card.Header>
      )}
      <DashboardCardBody flush className="min-h-0 flex-1">
        {children}
      </DashboardCardBody>
      {footer ? (
        <DashboardCardFooter className={footerClassName}>
          {footer}
        </DashboardCardFooter>
      ) : null}
    </DashboardCard>
  );
}
