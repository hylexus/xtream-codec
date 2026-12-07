import type { TFunction } from "i18next";
import type { TreeDataNode } from "antd";

import { useTranslation } from "react-i18next";
import { Tree, ConfigProvider } from "antd";
import { FC } from "react";
import clsx from "clsx";

import {
  LuChevronDownIcon,
  LuCircleCheckIcon,
  LuCubeIcon,
  LuHashtagIcon,
  LuQuoteRightIcon,
} from "@/components/icons.tsx";

const annotatedKeys = new Set([
  "features",
  "requestLogger",
  "requestDispatcherScheduler",
  "requestCombiner",
  "instructionServer",
  "attachmentServer",
  "schedulers",
  "requestDispatcher",
  "nonBlockingHandler",
  "blockingHandler",
  "eventPublisher",
  "customSchedulers",
]);
const isObject = (val: unknown) => {
  return typeof val === "object" && val !== null;
};
const valueColor = (item: unknown): string => {
  if (typeof item === "number") {
    return "text-accent";
  }
  if (typeof item === "boolean") {
    return item ? "text-success" : "text-secondary";
  }
  if (typeof item === "string") {
    return "text-secondary";
  }

  return "text-secondary";
};
const valueIcon = (item: unknown) => {
  if (typeof item === "number") {
    return <LuHashtagIcon className="text-small" />;
  }
  if (typeof item === "boolean") {
    return <LuCircleCheckIcon className="text-small" />;
  }
  if (typeof item === "string") {
    return <LuQuoteRightIcon className="text-small" />;
  }

  return <LuQuoteRightIcon className="text-small" />;
};
const generateData = (
  json: object,
  _preKey: string,
  t: TFunction,
  page?: string,
) => {
  const tree: TreeDataNode[] = [];

  Object.keys(json).forEach((key, index) => {
    const item: unknown = (json as Record<string, unknown>)[key];
    const curKey = _preKey + "-" + index;
    const annotation = annotatedKeys.has(key) ? t(`config.${key}`) : undefined;

    if (isObject(item)) {
      tree.push({
        key: curKey,
        icon: <LuCubeIcon className="text-small" />,
        title: (
          <div
            className={clsx(
              "inline-flex gap-x-12",
              page === "threads" ? "justify-between" : "justify-normal",
            )}
          >
            <span>{key}</span>
            {annotation && (
              <span className="text-small text-muted">{annotation}</span>
            )}
          </div>
        ),
        children: generateData(item as object, curKey, t, page),
      });
    } else {
      tree.push({
        key: curKey,
        icon: valueIcon(item),
        title: (
          <div
            className={clsx(
              "inline-flex gap-x-12 w-[80%] flex-grow",
              page === "threads" ? "justify-between" : "justify-normal",
            )}
          >
            <span>{key}</span>
            <span className={valueColor(item)}>
              {typeof item === "string" ||
              typeof item === "number" ||
              typeof item === "boolean"
                ? String(item)
                : JSON.stringify(item)}
            </span>
            {annotation && <span>{annotation}</span>}
          </div>
        ),
      });
    }
  });

  return tree;
};

export interface JSONPreviewProps {
  json: object;
  page?: string;
}
export const JsonPreview: FC<JSONPreviewProps> = ({ json, page }) => {
  const { t } = useTranslation();
  const treeData = generateData(json, "0", t, page);

  return (
    <ConfigProvider
      renderEmpty={() => t("common.noData")}
      theme={{
        components: {
          Tree: {
            // 新版 Tree 用禁用文字色渲染不可选节点，预览仍需保持正常对比度。
            colorTextDisabled: "var(--foreground)",
          },
        },
        token: {
          fontSize: 14,
          colorBgContainer: "var(--background)",
          colorText: "var(--foreground)",
        },
      }}
    >
      <Tree
        blockNode
        showIcon
        aria-label={t(
          page === "threads-metadata" ? "common.metadata" : "nav.configuration",
        )}
        defaultExpandedKeys={["0-0", "0-1", "0-2", "0-3"]}
        selectable={false}
        showLine={page !== "threads"}
        switcherIcon={(props) =>
          props.expanded ? (
            <LuChevronDownIcon />
          ) : (
            <LuChevronDownIcon className="-rotate-90" />
          )
        }
        treeData={treeData}
      />
    </ConfigProvider>
  );
};
