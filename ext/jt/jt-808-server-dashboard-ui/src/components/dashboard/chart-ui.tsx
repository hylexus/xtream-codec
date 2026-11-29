import clsx from "clsx";

import { dashboardMeta } from "@/components/ui/dashboard-typography.tsx";

export function LegendDot({ color, label }: { color: string; label: string }) {
  return (
    <span className={clsx("flex items-center gap-1.5", dashboardMeta)}>
      <span
        aria-hidden="true"
        className="size-2 rounded-full"
        style={{ backgroundColor: color }}
      />
      {label}
    </span>
  );
}
