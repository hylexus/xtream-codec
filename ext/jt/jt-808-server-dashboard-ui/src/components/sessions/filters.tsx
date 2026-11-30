import { useTranslation } from "react-i18next";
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
  { key: "VERSION_2011", label: "2011" },
  { key: "VERSION_2013", label: "2013" },
  { key: "VERSION_2019", label: "2019" },
];

const protocolTypeOptions: readonly FilterOption[] = [
  { key: "TCP", label: "TCP" },
  { key: "UDP", label: "UDP" },
];

export function SessionFilters({
  value,
  onChange,
  onReset,
}: SessionFiltersProps) {
  const { t } = useTranslation();
  const all = { key: "", label: t("common.all") };

  return (
    <div className="flex flex-wrap items-center gap-2">
      <FilterOptionGroup
        compact
        label={t("common.version")}
        options={[all, ...protocolVersionOptions]}
        value={value.protocolVersion}
        onChange={(nextValue) => onChange("protocolVersion", nextValue)}
      />
      <FilterOptionGroup
        compact
        label={t("common.protocol")}
        options={[all, ...protocolTypeOptions]}
        value={value.protocolType}
        onChange={(nextValue) => onChange("protocolType", nextValue)}
      />
      <Button
        aria-label={t("sessions.resetFilters")}
        className="h-8 px-2.5 text-xs"
        size="sm"
        variant="secondary"
        onPress={onReset}
      >
        {t("common.reset")}
      </Button>
    </div>
  );
}
