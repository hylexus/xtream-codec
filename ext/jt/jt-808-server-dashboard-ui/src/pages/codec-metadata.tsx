import { useTranslation } from "react-i18next";
import {
  Button,
  Chip,
  Input,
  Label,
  type SortDescriptor,
  TextField,
} from "@heroui/react";
import { ChevronRight } from "lucide-react";
import { FC, Key, useCallback, useMemo, useState } from "react";

import { FilterOptionGroup } from "@/components/filter-option-group.tsx";
import { PageSection } from "@/components/page-header.tsx";
import { DataTable, DataTableColumn } from "@/components/ui/data-table.tsx";
import { usePageList } from "@/hooks/use-page-list.ts";

type CodecMetadata = {
  key: string;
  rawClassName: string;
  signedness: "SIGNED" | "UNSIGNED" | "NONE";
  endian: "BIG_ENDIAN" | "LITTLE_ENDIAN" | "NONE";
  charset?: string;
  isBuiltin: boolean;
};

const SORT_STORAGE_KEY = "jt808-dashboard.codec-metadata.sort";

const DEFAULT_SORT: SortDescriptor = {
  column: "key",
  direction: "ascending",
};

function readSort(): SortDescriptor {
  try {
    const saved = window.sessionStorage.getItem(SORT_STORAGE_KEY);

    if (saved) {
      const { column, direction } = JSON.parse(saved);

      if (
        (column === "key" || column === "rawClassName") &&
        (direction === "ascending" || direction === "descending")
      ) {
        return { column, direction };
      }
    }
  } catch {
    // 会话存储不可用或内容无效时使用默认顺序。
  }

  return DEFAULT_SORT;
}

const columns: DataTableColumn<CodecMetadata>[] = [
  { key: "key", label: "metadata.key", isRowHeader: true, allowsSorting: true },
  {
    key: "rawClassName",
    label: "metadata.implementation",
    width: "34%",
    allowsSorting: true,
  },
  { key: "isBuiltin", label: "metadata.source", width: "6rem" },
  { key: "signedness", label: "metadata.signedness", width: "6.5rem" },
  { key: "endian", label: "metadata.endian", width: "6rem" },
  { key: "charset", label: "metadata.charset", width: "7rem" },
];

const signednessOptions = [
  { key: "", label: "common.all" },
  { key: "SIGNED", label: "metadata.signed" },
  { key: "UNSIGNED", label: "metadata.unsigned" },
];

const endianOptions = [
  { key: "", label: "common.all" },
  { key: "BIG_ENDIAN", label: "metadata.bigEndian" },
  { key: "LITTLE_ENDIAN", label: "metadata.littleEndian" },
];

const builtinOptions = [
  { key: "", label: "common.all" },
  { key: "true", label: "metadata.builtin" },
  { key: "false", label: "metadata.custom" },
];

const getSimpleClassName = (fullName: string) => {
  return fullName.includes(".")
    ? fullName.slice(fullName.lastIndexOf(".") + 1)
    : fullName;
};

const CodecDetail: FC<{ item: CodecMetadata }> = ({ item }) => {
  const { t } = useTranslation();

  return (
    <div className="flex flex-col gap-2 rounded-md border border-border bg-background-tertiary/90 p-3 font-mono text-xs wrap-anywhere">
      <div className="flex flex-wrap gap-x-4 gap-y-1">
        <span>
          <span className="text-accent">key</span>
          <span className="text-muted">=</span>
          <span className="text-foreground">{item.key}</span>
        </span>
        <span>
          <span className="text-accent">implementation</span>
          <span className="text-muted">=</span>
          <span className="text-success">
            {getSimpleClassName(item.rawClassName)}
          </span>
        </span>
        <span>
          <span className="text-accent">signedness</span>
          <span className="text-muted">=</span>
          <span className="text-warning">{item.signedness}</span>
        </span>
        <span>
          <span className="text-accent">endian</span>
          <span className="text-muted">=</span>
          <span className="text-muted">{item.endian}</span>
        </span>
      </div>
      <div className="flex flex-wrap gap-x-4 gap-y-1">
        <span>
          <span className="text-accent">charset</span>
          <span className="text-muted">=</span>
          <span className="text-muted">{item.charset}</span>
        </span>
        <span>
          <span className="text-accent">isBuiltin</span>
          <span className="text-muted">=</span>
          <span className={item.isBuiltin ? "text-success" : "text-muted"}>
            {String(item.isBuiltin)}
          </span>
        </span>
      </div>
      <div className="flex flex-col gap-1">
        <span className="text-xs text-muted">
          {t("metadata.fullClassName")}
        </span>
        <span className="break-all text-xs text-foreground">
          {item.rawClassName}
        </span>
      </div>
    </div>
  );
};

export const CodecMetadataPage = () => {
  const { t } = useTranslation();
  const [pageSize, setPageSize] = useState(10);
  const [sort, setSort] = useState(readSort);
  const [filterKey, setFilterKey] = useState("");
  const [filterClassName, setFilterClassName] = useState("");
  const [filterCharset, setFilterCharset] = useState("");
  const [filterSignedness, setFilterSignedness] = useState("");
  const [filterEndian, setFilterEndian] = useState("");
  const [filterBuiltin, setFilterBuiltin] = useState("");
  const [expandedKeys, setExpandedKeys] = useState<Set<string>>(
    () => new Set(),
  );

  const filters = useMemo(() => {
    const params: Record<string, string> = {};

    if (filterKey) params.key = filterKey;
    if (filterClassName) params.className = filterClassName;
    if (filterCharset) params.charset = filterCharset;
    if (filterSignedness) params.signedness = filterSignedness;
    if (filterEndian) params.endian = filterEndian;
    if (filterBuiltin) params.builtin = filterBuiltin;

    return params;
  }, [
    filterKey,
    filterClassName,
    filterCharset,
    filterSignedness,
    filterEndian,
    filterBuiltin,
  ]);

  const {
    setPage,
    page,
    pages,
    tableData,
    error,
    isLoading,
    isValidating,
    mutate,
  } = usePageList<CodecMetadata>("codec/codec-metadata", pageSize, {
    ...filters,
    sortBy: String(sort.column),
    sortDirection: sort.direction === "ascending" ? "asc" : "desc",
  });

  const onFilterChange = useCallback(
    (setter: (v: string) => void) => (value: string) => {
      setter(value);
      setExpandedKeys(new Set());
      setPage(1);
    },
    [setPage],
  );

  const topContent = useMemo(() => {
    return (
      <>
        <TextField
          className="w-40 max-w-full"
          value={filterKey}
          onChange={onFilterChange(setFilterKey)}
        >
          <Label className="sr-only">{t("metadata.key")}</Label>
          <Input
            className="h-8 py-0 text-sm"
            placeholder={t("metadata.keyPlaceholder")}
            variant="secondary"
          />
        </TextField>
        <TextField
          className="w-52 max-w-full"
          value={filterClassName}
          onChange={onFilterChange(setFilterClassName)}
        >
          <Label className="sr-only">{t("metadata.implementation")}</Label>
          <Input
            className="h-8 py-0 text-sm"
            placeholder={t("metadata.implementationPlaceholder")}
            variant="secondary"
          />
        </TextField>
        <TextField
          className="w-32 max-w-full"
          value={filterCharset}
          onChange={onFilterChange(setFilterCharset)}
        >
          <Label className="sr-only">{t("metadata.charset")}</Label>
          <Input
            className="h-8 py-0 text-sm"
            placeholder={t("metadata.charsetPlaceholder")}
            variant="secondary"
          />
        </TextField>
        <FilterOptionGroup
          compact
          label={t("metadata.signedness")}
          options={signednessOptions.map((option) => ({
            ...option,
            label: t(option.label),
          }))}
          value={filterSignedness}
          onChange={onFilterChange(setFilterSignedness)}
        />
        <FilterOptionGroup
          compact
          label={t("metadata.endian")}
          options={endianOptions.map((option) => ({
            ...option,
            label: t(option.label),
          }))}
          value={filterEndian}
          onChange={onFilterChange(setFilterEndian)}
        />
        <FilterOptionGroup
          compact
          label={t("metadata.source")}
          options={builtinOptions.map((option) => ({
            ...option,
            label: t(option.label),
          }))}
          value={filterBuiltin}
          onChange={onFilterChange(setFilterBuiltin)}
        />
      </>
    );
  }, [
    filterKey,
    filterClassName,
    filterCharset,
    filterSignedness,
    filterEndian,
    filterBuiltin,
    onFilterChange,
    t,
  ]);

  const items =
    tableData?.data.map((item) => ({ ...item, id: item.key })) ?? [];

  const renderCell = (item: CodecMetadata, column: Key) => {
    switch (column) {
      case "key": {
        const expanded = expandedKeys.has(item.key);

        return (
          <Button
            aria-expanded={expanded}
            className="h-auto min-h-8 w-full min-w-0 justify-start gap-1.5 bg-transparent px-0 text-left text-foreground data-[hovered=true]:bg-transparent data-[hovered=true]:text-accent"
            variant="ghost"
            onPress={() =>
              setExpandedKeys((current) => {
                const next = new Set(current);

                if (next.has(item.key)) next.delete(item.key);
                else next.add(item.key);

                return next;
              })
            }
          >
            <ChevronRight
              aria-hidden="true"
              className={`size-4 shrink-0 text-accent transition-transform ${expanded ? "rotate-90" : ""}`}
            />
            <span
              className="truncate font-mono text-xs font-semibold"
              title={item.key}
            >
              {item.key}
            </span>
          </Button>
        );
      }
      case "rawClassName":
        return (
          <span
            className="block truncate font-mono text-xs"
            title={item.rawClassName}
          >
            {getSimpleClassName(item.rawClassName)}
          </span>
        );
      case "isBuiltin":
        return (
          <Chip
            color={item.isBuiltin ? "success" : "default"}
            size="sm"
            variant="soft"
          >
            {item.isBuiltin ? t("metadata.builtin") : t("metadata.custom")}
          </Chip>
        );
      case "signedness":
        return item.signedness === "NONE" ? (
          <span className="text-muted">—</span>
        ) : (
          <Chip
            color={item.signedness === "SIGNED" ? "default" : "accent"}
            size="sm"
            variant="soft"
          >
            {item.signedness === "SIGNED"
              ? t("metadata.signed")
              : t("metadata.unsigned")}
          </Chip>
        );
      case "endian":
        return item.endian === "NONE" ? (
          <span className="text-muted">—</span>
        ) : (
          <Chip
            color={item.endian === "BIG_ENDIAN" ? "accent" : "default"}
            size="sm"
            variant="soft"
          >
            {item.endian === "BIG_ENDIAN"
              ? t("metadata.bigEndian")
              : t("metadata.littleEndian")}
          </Chip>
        );
      case "charset":
        return item.charset && item.charset !== "NONE" ? (
          <span className="font-mono text-xs">{item.charset}</span>
        ) : (
          <span className="text-muted">—</span>
        );
    }
  };

  return (
    <PageSection>
      <DataTable
        stickyHeader
        ariaLabel={t("metadata.codecList")}
        columns={columns.map((column) => ({
          ...column,
          label: t(column.label),
        }))}
        emptyMessage={
          Object.keys(filters).length > 0
            ? t("common.noMatch")
            : t("common.noData")
        }
        filters={topContent}
        fixedLayoutMinWidth="56rem"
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
        renderCell={renderCell}
        renderRowDetails={(item) =>
          expandedKeys.has(item.key) ? <CodecDetail item={item} /> : null
        }
        sortDescriptor={sort}
        tableRootProps={{
          variant: "primary",
          className: "[&_[data-slot=table-cell]]:py-1.5",
        }}
        total={tableData?.total}
        onPageChange={(nextPage) => {
          setExpandedKeys(new Set());
          setPage(nextPage);
        }}
        onPageSizeChange={setPageSize}
        onSortChange={(nextSort) => {
          setSort(nextSort);
          setExpandedKeys(new Set());
          setPage(1);

          try {
            window.sessionStorage.setItem(
              SORT_STORAGE_KEY,
              JSON.stringify(nextSort),
            );
          } catch {
            // 会话存储不可用时仍可在当前页面排序。
          }
        }}
      />
    </PageSection>
  );
};
