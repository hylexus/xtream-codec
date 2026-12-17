import type { ReactNode } from "react";

import { type SortDescriptor, Table } from "@heroui/react";
import clsx from "clsx";
import { ChevronUp, ChevronsUpDown } from "lucide-react";

export function SortableColumnHeader({
  children,
  sortDirection,
}: {
  children: ReactNode;
  sortDirection?: SortDescriptor["direction"];
}) {
  return (
    <Table.SortableColumnHeader
      className={clsx("inline-flex gap-1.5", sortDirection && "text-accent")}
      indicator={<ChevronUp aria-hidden="true" className="shrink-0" />}
      sortDirection={sortDirection}
    >
      {children}
      {!sortDirection && (
        <ChevronsUpDown
          aria-hidden="true"
          className="size-3 shrink-0 opacity-80"
          data-slot="table-sortable-column-indicator"
        />
      )}
    </Table.SortableColumnHeader>
  );
}
