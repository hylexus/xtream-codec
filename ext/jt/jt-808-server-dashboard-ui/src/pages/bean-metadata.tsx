import { useLocale } from "@heroui/react";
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

import { formatNumber } from "@/i18n/format.ts";
import { FilterOptionGroup } from "@/components/filter-option-group.tsx";
import { PageSection } from "@/components/page-header.tsx";
import { DataTable, DataTableColumn } from "@/components/ui/data-table.tsx";
import { usePageList } from "@/hooks/use-page-list.ts";
import { Dic } from "@/types";

type BeanMetadata = {
  rawClass: string;
  type: "CLASS" | "RECORD";
  constructor: string;
  properties?: Dic[];
};

type BeanTableItem = BeanMetadata & { id: string };

const SORT_DIRECTION_STORAGE_KEY =
  "jt808-dashboard.bean-metadata.sortDirection";

const columns: DataTableColumn<BeanTableItem>[] = [
  {
    key: "rawClass",
    label: "metadata.className",
    isRowHeader: true,
    allowsSorting: true,
  },
  { key: "type", label: "metadata.declarationType", width: "17%" },
  { key: "source", label: "metadata.source", width: "15%" },
  { key: "properties", label: "metadata.attributes", width: "15%" },
];

const getSimpleClassName = (fullName: string) => {
  return fullName.includes(".")
    ? fullName.slice(fullName.lastIndexOf(".") + 1)
    : fullName;
};

const getSimpleTypeName = (type: string) => {
  if (type.includes(".")) {
    return type.slice(type.lastIndexOf(".") + 1);
  }
  if (type.startsWith("[B")) {
    return "byte[]";
  }
  if (type.startsWith("[")) {
    return type.slice(1) + "[]";
  }

  return type;
};

/** 伪代码语法高亮：全部使用主题语义色，浅色 / 深色自动一致 */
const BEAN_CODE_SYNTAX = {
  keyword: "text-accent",
  type: "text-warning",
  field: "text-foreground",
  number: "text-success",
  annotation: "text-muted",
  comment: "text-muted",
} as const;

const getImplDetail = (
  impl: string,
  detail: Dic | undefined,
): string | undefined => {
  if (!detail || !impl) return undefined;
  const d = detail as Dic;

  switch (impl) {
    case "LambdaMetaFactory":
      return d?.method as string | undefined;
    case "VarHandle":
      return d?.field as string | undefined;
    case "MethodHandle":
      return (d?.field ?? d?.method) as string | undefined;
    case "Reflection":
      return (d?.field ?? d?.method) as string | undefined;
    default:
      return undefined;
  }
};

const PropertyDetail: FC<{ property: Dic }> = ({ property }) => {
  const { keyword, type, field, number, annotation, comment } =
    BEAN_CODE_SYNTAX;
  const p = property as Dic;
  const getterImpl = p.getter?.implementation as string;
  const setterImpl = p.setter?.implementation as string;
  const getterDetail = getImplDetail(getterImpl, p.getter?.[getterImpl] as Dic);
  const setterDetail = getImplDetail(setterImpl, p.setter?.[setterImpl] as Dic);

  const lengthDesc = useMemo(() => {
    const length = p.length as Dic;

    if (!length) return "-";
    switch (length.type) {
      case "constant":
        return `constant(${length.constant?.value})`;
      case "expression":
        return `expression(${length.expression?.value})`;
      case "placeholder":
        return `placeholder(${length.placeholder?.value})`;
      case "prepend":
        return `prepend(${length.prepend?.value})`;
      case "custom":
        return `custom(${length.custom?.value})`;
      default:
        return length.type;
    }
  }, [p.length]);

  const conditionDesc = useMemo(() => {
    const cond = p.condition as Dic;

    if (!cond) return "-";
    switch (cond.type) {
      case "always":
        return "always";
      case "never":
        return "never";
      case "expression":
        return `expr(${cond.expression?.value})`;
      case "custom":
        return `custom(${cond.custom?.value})`;
      default:
        return cond.type;
    }
  }, [p.condition]);

  return (
    <div className="flex flex-col gap-2 rounded-md border border-border bg-background-tertiary/90 p-3 font-mono text-xs wrap-anywhere">
      {p.desc && (
        <div className={comment + " italic"}>
          {"// "}
          {p.desc}
        </div>
      )}
      <div className="flex flex-wrap gap-x-4 gap-y-1">
        <span>
          <span className={keyword}>name</span>
          <span className="text-muted">=</span>
          <span className={field}>{p.name}</span>
        </span>
        <span>
          <span className={keyword}>type</span>
          <span className="text-muted">=</span>
          <span className={type}>{getSimpleTypeName(p.type as string)}</span>
        </span>
      </div>
      <div className="flex flex-wrap gap-x-4 gap-y-1">
        <span>
          <span className={keyword}>codec</span>
          <span className="text-muted">=</span>
          <span className={type}>
            {getSimpleClassName(p.codec?.name)}
            {p.codec?.isBuiltIn !== true && " (custom)"}
          </span>
        </span>
        <span>
          <span className={keyword}>length</span>
          <span className="text-muted">=</span>
          <span className={annotation}>{lengthDesc}</span>
        </span>
      </div>
      <div className="flex flex-wrap gap-x-4 gap-y-1">
        <span>
          <span className={keyword}>version</span>
          <span className="text-muted">=</span>
          <span
            className={
              p.version?.isDefault === true
                ? "text-muted"
                : number + " font-semibold"
            }
          >
            {p.version?.isDefault === true ? "default" : p.version?.value}
          </span>
        </span>
        <span>
          <span className={keyword}>order</span>
          <span className="text-muted">=</span>
          <span className={field}>
            {p.order?.isDefault === true ? "default" : p.order?.value}
          </span>
        </span>
        <span>
          <span className={keyword}>dataType</span>
          <span className="text-muted">=</span>
          <span className={annotation}>{p.dataType}</span>
        </span>
        {(p.recordClass || p.recordComponent) && (
          <span>
            <span className={keyword}>record</span>
            <span className="text-muted">=</span>
            <span className={number}>
              {p.recordComponent ? "component" : ""}
              {p.recordClass ? " class" : ""}
            </span>
          </span>
        )}
      </div>
      <div className="flex flex-wrap gap-x-4 gap-y-1">
        <span>
          <span className={keyword}>condition</span>
          <span className="text-muted">=</span>
          <span className={number}>{conditionDesc}</span>
        </span>
      </div>
      <div className="flex flex-wrap gap-x-4 gap-y-1">
        <span>
          <span className={keyword}>getter</span>
          <span className="text-muted">=</span>
          <span className={annotation}>
            {getterImpl}({getterDetail || "-"})
          </span>
        </span>
        <span>
          <span className={keyword}>setter</span>
          <span className="text-muted">=</span>
          <span className={annotation}>
            {setterImpl}({setterDetail || "-"})
          </span>
        </span>
      </div>
    </div>
  );
};

const PropertyRow: FC<{ property: Dic }> = ({ property }) => {
  const [expanded, setExpanded] = useState(false);
  const { keyword, type, field, comment: commentColor } = BEAN_CODE_SYNTAX;

  const typeName = getSimpleTypeName(property.type as string);
  const propName = property.name as string;
  const desc = property.desc as string | undefined;
  const getterImpl = property.getter?.implementation as string;

  return (
    <div className="border-b border-border last:border-b-0">
      <Button
        aria-expanded={expanded}
        className="h-auto min-h-8 w-full flex-wrap justify-between gap-y-1 px-2 py-1 text-left whitespace-normal"
        size="sm"
        variant="ghost"
        onPress={() => setExpanded(!expanded)}
      >
        <span className="min-w-0 font-mono text-sm wrap-anywhere">
          <span className={keyword}>private</span>{" "}
          <span className={type}>{typeName}</span>{" "}
          <span className={field}>{propName}</span>
          {desc && (
            <span className={`text-xs italic ${commentColor}`}>
              {"// "}
              {desc}
            </span>
          )}
        </span>
        <span className="flex min-w-0 flex-wrap gap-1">
          {getterImpl && (
            <Chip color="accent" size="sm" variant="soft">
              {getterImpl}
            </Chip>
          )}
          {property.codec?.name && (
            <Chip
              className="max-w-full wrap-anywhere"
              color={property.codec?.isBuiltIn === true ? "success" : "warning"}
              size="sm"
              variant="soft"
            >
              {getSimpleClassName(property.codec.name)}
            </Chip>
          )}
          {property.length?.type === "constant" && (
            <Chip color="success" size="sm" variant="soft">
              {property.length.constant?.value}B
            </Chip>
          )}
          {property.length?.type === "placeholder" && (
            <Chip color="accent" size="sm" variant="soft">
              placeholder
            </Chip>
          )}
          {property.length?.type === "expression" && (
            <Chip color="default" size="sm" variant="soft">
              expr
            </Chip>
          )}
          {property.length?.type === "prepend" && (
            <Chip color="warning" size="sm" variant="soft">
              prepend
            </Chip>
          )}
          {property.length?.type === "custom" && (
            <Chip color="danger" size="sm" variant="soft">
              custom
            </Chip>
          )}
          {property.version?.isDefault !== true && (
            <Chip color="danger" size="sm" variant="soft">
              v{property.version?.value}
            </Chip>
          )}
          {property.condition?.type !== "always" && (
            <Chip color="warning" size="sm" variant="soft">
              {property.condition?.type}
            </Chip>
          )}
        </span>
      </Button>
      {expanded && (
        <div className="pl-4">
          <PropertyDetail property={property} />
        </div>
      )}
    </div>
  );
};

const BeanDetail: FC<{ item: BeanMetadata }> = ({ item }) => {
  return (
    <div className="rounded-lg bg-background-secondary p-2">
      <div className="mb-2 space-y-1 px-2 font-mono text-xs wrap-anywhere">
        <p className="text-foreground">{item.rawClass}</p>
        <p className="text-muted">{item.constructor}</p>
      </div>
      <div className="flex flex-col gap-1">
        {item.properties?.map((prop, idx) => (
          <PropertyRow key={prop.name ?? idx} property={prop} />
        ))}
      </div>
    </div>
  );
};

const versionOptions = [
  { key: "", label: "common.all" },
  { key: "2019", label: "2019" },
  { key: "2013", label: "2013" },
  { key: "2011", label: "2011" },
];

const dataTypeOptions = [
  { key: "", label: "common.all" },
  { key: "basic", label: "basic" },
  { key: "struct", label: "struct" },
  { key: "sequence", label: "sequence" },
  { key: "map", label: "map" },
];

export const BeanMetadataPage = () => {
  const { t } = useTranslation();
  const { locale } = useLocale();
  const [pageSize, setPageSize] = useState(10);
  const [sortDirection, setSortDirection] = useState<
    SortDescriptor["direction"]
  >(() => {
    try {
      return window.sessionStorage.getItem(SORT_DIRECTION_STORAGE_KEY) ===
        "descending"
        ? "descending"
        : "ascending";
    } catch {
      return "ascending";
    }
  });
  const [filterClassName, setFilterClassName] = useState("");
  const [filterVersion, setFilterVersion] = useState("");
  const [filterDataType, setFilterDataType] = useState("");
  const [expandedIds, setExpandedIds] = useState<Set<string>>(() => new Set());

  const filters = useMemo(() => {
    const params: Record<string, string> = {};

    if (filterClassName) params.className = filterClassName;
    if (filterVersion) params.version = filterVersion;
    if (filterDataType) params.dataType = filterDataType;

    return params;
  }, [filterClassName, filterVersion, filterDataType]);

  const {
    setPage,
    page,
    pages,
    tableData,
    error,
    isLoading,
    isValidating,
    mutate,
  } = usePageList<BeanMetadata>("codec/bean-metadata", pageSize, {
    ...filters,
    sortDirection: sortDirection === "descending" ? "desc" : "asc",
  });

  const onFilterChange = useCallback(
    (setter: (v: string) => void) => (value: string) => {
      setter(value);
      setExpandedIds(new Set());
      setPage(1);
    },
    [setPage],
  );

  const topContent = useMemo(() => {
    return (
      <>
        <TextField
          className="w-56 max-w-full"
          value={filterClassName}
          onChange={onFilterChange(setFilterClassName)}
        >
          <Label className="sr-only">{t("metadata.className")}</Label>
          <Input
            className="h-8 py-0 text-sm"
            placeholder={t("metadata.classPlaceholder")}
            variant="secondary"
          />
        </TextField>
        <FilterOptionGroup
          compact
          label={t("common.version")}
          options={versionOptions.map((option) => ({
            ...option,
            label: option.key === "" ? t(option.label) : option.label,
          }))}
          value={filterVersion}
          onChange={onFilterChange(setFilterVersion)}
        />
        <FilterOptionGroup
          compact
          label={t("common.type")}
          options={dataTypeOptions.map((option) => ({
            ...option,
            label: option.key === "" ? t(option.label) : option.label,
          }))}
          value={filterDataType}
          onChange={onFilterChange(setFilterDataType)}
        />
      </>
    );
  }, [filterClassName, filterVersion, filterDataType, onFilterChange, t]);

  const items =
    tableData?.data.map((item, index) => ({
      ...item,
      id: `${index}:${item.rawClass}`,
    })) ?? [];

  const renderCell = (item: BeanTableItem, column: Key) => {
    switch (column) {
      case "rawClass": {
        const expanded = expandedIds.has(item.id);
        const packageEnd = item.rawClass.lastIndexOf(".");

        return (
          <Button
            aria-expanded={expanded}
            className="h-auto min-h-8 w-full min-w-0 justify-start gap-1.5 bg-transparent px-0 text-left text-foreground data-[hovered=true]:bg-transparent data-[hovered=true]:text-accent"
            variant="ghost"
            onPress={() => {
              setExpandedIds((current) => {
                const next = new Set(current);

                if (next.has(item.id)) next.delete(item.id);
                else next.add(item.id);

                return next;
              });
            }}
          >
            <ChevronRight
              aria-hidden="true"
              className={`size-4 shrink-0 text-accent transition-transform ${expanded ? "rotate-90" : ""}`}
            />
            <span
              className="flex min-w-0 flex-col font-mono"
              title={item.rawClass}
            >
              <span className="truncate text-xs font-semibold">
                {getSimpleClassName(item.rawClass)}
              </span>
              {packageEnd >= 0 ? (
                <span className="truncate text-xs font-normal text-muted">
                  {item.rawClass.slice(0, packageEnd)}
                </span>
              ) : null}
            </span>
          </Button>
        );
      }
      case "type":
        return (
          <Chip
            className="font-mono"
            color={item.type === "RECORD" ? "accent" : "default"}
            size="sm"
            variant="soft"
          >
            {item.type === "RECORD" ? "record" : "class"}
          </Chip>
        );
      case "source":
        if (item.rawClass.includes("io.github.hylexus.xtream.debug")) {
          return (
            <Chip color="danger" size="sm" variant="soft">
              DEBUG
            </Chip>
          );
        }
        if (
          item.rawClass.includes(
            "io.github.hylexus.xtream.codec.ext.jt808.builtin.messages",
          )
        ) {
          return (
            <Chip color="success" size="sm" variant="soft">
              {t("metadata.builtin")}
            </Chip>
          );
        }

        return <span className="text-muted">—</span>;
      case "properties":
        return (
          <Chip
            className="tabular-nums"
            color="accent"
            size="sm"
            variant="soft"
          >
            {formatNumber(locale, item.properties?.length ?? 0)}
          </Chip>
        );
    }
  };

  return (
    <PageSection>
      <DataTable
        stickyHeader
        ariaLabel={t("metadata.beanList")}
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
        fixedLayoutMinWidth="38rem"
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
          expandedIds.has(item.id) ? <BeanDetail item={item} /> : null
        }
        sortDescriptor={{ column: "rawClass", direction: sortDirection }}
        tableRootProps={{
          variant: "primary",
          className: "[&_[data-slot=table-cell]]:py-1.5",
        }}
        total={tableData?.total}
        onPageChange={(nextPage) => {
          setExpandedIds(new Set());
          setPage(nextPage);
        }}
        onPageSizeChange={setPageSize}
        onSortChange={({ direction }) => {
          setSortDirection(direction);
          setExpandedIds(new Set());
          setPage(1);

          try {
            window.sessionStorage.setItem(
              SORT_DIRECTION_STORAGE_KEY,
              direction,
            );
          } catch {
            // 会话存储不可用时仍可在当前页面排序。
          }
        }}
      />
    </PageSection>
  );
};
