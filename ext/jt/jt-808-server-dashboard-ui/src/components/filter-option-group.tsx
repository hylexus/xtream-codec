import { Segment } from "@/components/ui/segment.tsx";

export type FilterOption = {
  key: string;
  label: string;
};

type FilterOptionGroupProps = {
  label: string;
  value: string;
  options: readonly FilterOption[];
  onChange: (key: string) => void;
  compact?: boolean;
};

/** 单选筛选：Tabs 分段样式（Segment 封装） */
export function FilterOptionGroup({
  label,
  value,
  options,
  onChange,
  compact,
}: FilterOptionGroupProps) {
  return (
    <div className="flex min-w-0 max-w-full items-center gap-1.5 overflow-x-auto">
      <span className="shrink-0 text-xs text-muted">{label}</span>
      <Segment
        aria-label={label}
        className="shrink-0"
        selectedKey={value}
        variant="default"
        onSelectionChange={(key) => onChange(String(key))}
      >
        {options.map((opt, index) => (
          <Segment.Item
            key={opt.key}
            className={compact ? "h-6 px-2.5 text-xs" : undefined}
            id={opt.key}
          >
            {index > 0 ? <Segment.Separator /> : null}
            {opt.label}
          </Segment.Item>
        ))}
      </Segment>
    </div>
  );
}
