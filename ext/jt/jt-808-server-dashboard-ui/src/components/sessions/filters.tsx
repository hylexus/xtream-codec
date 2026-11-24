import { Button } from "@heroui/react";

import {
  FilterOptionGroup,
  FilterOption,
} from "@/components/filter-option-group.tsx";

export interface SessionFilterValues {
  protocolVersion: string;
  protocolType: string;
}

interface SessionFiltersProps {
  value: SessionFilterValues;
  onChange: (key: keyof SessionFilterValues, value: string) => void;
  onReset: () => void;
}

const protocolVersionOptions: readonly FilterOption[] = [
  { key: "", label: "全部" },
  { key: "VERSION_2011", label: "2011" },
  { key: "VERSION_2013", label: "2013" },
  { key: "VERSION_2019", label: "2019" },
];

const protocolTypeOptions: readonly FilterOption[] = [
  { key: "", label: "全部" },
  { key: "TCP", label: "TCP" },
  { key: "UDP", label: "UDP" },
];

export function SessionFilters({
  value,
  onChange,
  onReset,
}: SessionFiltersProps) {
  return (
    <div className="flex flex-wrap items-center gap-2">
      <FilterOptionGroup
        compact
        label="版本"
        options={protocolVersionOptions}
        value={value.protocolVersion}
        onChange={(nextValue) => onChange("protocolVersion", nextValue)}
      />
      <FilterOptionGroup
        compact
        label="协议"
        options={protocolTypeOptions}
        value={value.protocolType}
        onChange={(nextValue) => onChange("protocolType", nextValue)}
      />
      <Button
        aria-label="重置会话筛选"
        className="h-8 px-2.5 text-xs"
        size="sm"
        variant="secondary"
        onPress={onReset}
      >
        重置
      </Button>
    </div>
  );
}
