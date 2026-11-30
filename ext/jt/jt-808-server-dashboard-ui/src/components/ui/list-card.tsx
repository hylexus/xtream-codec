import { useTranslation } from "react-i18next";
import { Card, Chip, Input, useLocale } from "@heroui/react";
import clsx from "clsx";
import { Search } from "lucide-react";
import { ReactNode } from "react";

import {
  DashboardCard,
  DashboardCardBody,
  DashboardCardFooter,
} from "@/components/ui/dashboard-card.tsx";
import { formatNumber } from "@/i18n/format.ts";

type ListCardProps = {
  title?: string;
  total?: number;
  actions?: ReactNode;
  searchPlaceholder?: string;
  searchValue?: string;
  onSearchChange?: (value: string) => void;
  filters?: ReactNode;
  footer?: ReactNode;
  children: ReactNode;
};

export function ListCard({
  title,
  total,
  actions,
  searchPlaceholder,
  searchValue,
  onSearchChange,
  filters,
  footer,
  children,
}: ListCardProps) {
  const { t } = useTranslation();
  const { locale } = useLocale();
  const search = onSearchChange && (
    <div className="relative w-60 max-w-full">
      <Search
        className="pointer-events-none absolute top-1/2 left-2 size-4 -translate-y-1/2 text-muted"
        strokeWidth={1.75}
      />
      <Input
        fullWidth
        aria-label={t("common.search")}
        className="h-8 py-0 pl-7 text-sm"
        placeholder={searchPlaceholder ?? t("common.searchPlaceholder")}
        value={searchValue}
        variant="secondary"
        onChange={(event) => onSearchChange(event.target.value)}
      />
    </div>
  );

  return (
    <DashboardCard className="h-auto! max-h-[max(100cqh,26rem)] min-h-0 min-w-0 gap-2 p-3 sm:p-4">
      {title || search || filters || actions ? (
        <Card.Header className="flex shrink-0 flex-row flex-wrap items-center gap-2">
          {title ? (
            <Card.Title className="flex items-center gap-2">
              <span>{title}</span>
              {total != null ? (
                <Chip className="tabular-nums" size="sm" variant="soft">
                  {formatNumber(locale, total)}
                </Chip>
              ) : null}
            </Card.Title>
          ) : null}
          {search || filters ? (
            <div
              className={clsx(
                "flex min-w-0 flex-1 flex-wrap items-center gap-2",
                search ? "basis-60" : "basis-48",
              )}
            >
              {search}
              {filters}
            </div>
          ) : null}
          {actions ? (
            <div className="ml-auto flex min-w-0 flex-wrap items-center justify-end gap-2">
              {actions}
            </div>
          ) : null}
        </Card.Header>
      ) : null}
      <DashboardCardBody flush className="min-h-0 flex-1">
        {children}
      </DashboardCardBody>
      {footer ? (
        <DashboardCardFooter className="@container/footer shrink-0 pt-2">
          {footer}
        </DashboardCardFooter>
      ) : null}
    </DashboardCard>
  );
}
