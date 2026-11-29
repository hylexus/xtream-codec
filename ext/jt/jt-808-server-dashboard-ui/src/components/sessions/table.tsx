import { AlertDialog, Button, Chip, Tooltip } from "@heroui/react";
import { RefreshCw, Unplug } from "lucide-react";
import { FC, Key, useEffect, useId, useMemo, useRef, useState } from "react";
import { useOutletContext } from "react-router-dom";

import { SessionFilters, SessionFilterValues } from "./filters.tsx";
import { SessionTime } from "./session-time.tsx";

import { DataTable } from "@/components/ui/data-table.tsx";
import { usePageList } from "@/hooks/use-page-list.ts";
import { LinkMonitor } from "@/hooks/use-link-monitor.ts";
import { Session, SessionType } from "@/types";
import { request } from "@/utils/request.ts";
import { LuEyeIcon } from "@/components/icons.tsx";

const ServerMap = {
  INSTRUCTION_SERVER: "808 服务",
  ATTACHMENT_SERVER: "附件服务",
};

const TABLE_LABEL: Record<SessionType, string> = {
  instruction: "指令会话列表",
  attachment: "附件会话列表",
};

interface CellProps {
  handleMonitor: (session: Session) => void;
  handleDisconnect: (session: Session) => void;
  session: Session;
  columnKey: Key;
  receivedAt?: number;
}

const SessionCell: FC<CellProps> = ({
  handleMonitor,
  handleDisconnect,
  session,
  columnKey,
  receivedAt,
}) => {
  const cellValue = session[columnKey as keyof Session];

  switch (columnKey) {
    case "id":
      if (!cellValue) {
        return <span className="text-xs text-muted">—</span>;
      }

      return (
        <Tooltip>
          <Tooltip.Trigger className="block truncate font-mono text-xs text-muted">
            {cellValue}
          </Tooltip.Trigger>
          <Tooltip.Content>{cellValue}</Tooltip.Content>
        </Tooltip>
      );
    case "remoteIp":
      return (
        <div className="flex flex-col whitespace-nowrap tabular-nums">
          {session.remoteIp ? (
            <Tooltip>
              <Tooltip.Trigger className="block max-w-full truncate text-left font-mono text-sm leading-5">
                {session.remoteIp}
              </Tooltip.Trigger>
              <Tooltip.Content>{session.remoteIp}</Tooltip.Content>
            </Tooltip>
          ) : (
            <span className="text-sm leading-5 text-muted">—</span>
          )}
          {session.remotePort != null && (
            <span className="text-xs leading-4 text-muted">
              端口 {session.remotePort}
            </span>
          )}
        </div>
      );
    case "terminalId":
      return (
        <span className="font-mono text-sm font-semibold whitespace-nowrap">
          {cellValue == null ? "—" : String(cellValue)}
        </span>
      );
    case "serverType":
      return (
        <span className="text-sm text-foreground">
          {ServerMap[cellValue as keyof typeof ServerMap]}
        </span>
      );
    case "protocolVersion":
      return (
        <Chip
          className={
            cellValue === "VERSION_2019"
              ? "bg-violet-500/15 text-violet-700 dark:text-violet-300"
              : undefined
          }
          color={cellValue === "VERSION_2013" ? "warning" : "default"}
          size="sm"
          variant="soft"
        >
          {session.protocolVersion?.replace(/^VERSION_/, "") || "—"}
        </Chip>
      );
    case "protocolType":
      return (
        <Chip
          color={cellValue === "UDP" ? "success" : "accent"}
          size="sm"
          variant="soft"
        >
          {String(cellValue)}
        </Chip>
      );
    case "creationTime":
    case "lastCommunicateTime":
      return <SessionTime receivedAt={receivedAt} value={session[columnKey]} />;
    case "operation":
      return (
        <div className="flex items-center justify-center gap-1">
          <Tooltip>
            <Button
              isIconOnly
              aria-label="链路监控"
              className="size-8 shrink-0 text-muted hover:text-foreground"
              size="sm"
              variant="ghost"
              onPress={() => handleMonitor(session)}
            >
              <LuEyeIcon />
            </Button>
            <Tooltip.Content>链路监控</Tooltip.Content>
          </Tooltip>
          <Tooltip>
            <Button
              isIconOnly
              aria-label="断开会话"
              className="size-8 shrink-0 text-muted hover:bg-danger-soft hover:text-danger focus-visible:text-danger"
              size="sm"
              variant="ghost"
              onPress={() => handleDisconnect(session)}
            >
              <Unplug aria-hidden="true" />
            </Button>
            <Tooltip.Content>断开会话</Tooltip.Content>
          </Tooltip>
        </div>
      );
    default:
      return (
        <span className="line-clamp-1 text-sm text-foreground">
          {cellValue == null ? "—" : String(cellValue)}
        </span>
      );
  }
};

export interface SessionTableProps {
  type: SessionType;
}

export const SessionTable: FC<SessionTableProps> = ({ type }) => {
  const startMonitor = useOutletContext<LinkMonitor["start"]>();
  const [pageSize, setPageSize] = useState(10);
  const [searchInput, setSearchInput] = useState("");
  const [searchTerm, setSearchTerm] = useState("");
  const [disconnectTarget, setDisconnectTarget] = useState<Session>();
  const [disconnecting, setDisconnecting] = useState(false);
  const [disconnectError, setDisconnectError] = useState("");
  const [disconnectSuccess, setDisconnectSuccess] = useState("");
  const disconnectLock = useRef(false);
  const disconnectDescriptionId = useId();
  const [filters, setFilters] = useState<SessionFilterValues>({
    protocolVersion: "",
    protocolType: "",
  });
  const queryParams = useMemo(() => {
    const params: Record<string, string> = {};

    if (searchTerm) params.keyword = searchTerm;
    if (filters.protocolVersion) {
      params.protocolVersion = filters.protocolVersion;
    }
    if (filters.protocolType) params.protocolType = filters.protocolType;

    return params;
  }, [filters, searchTerm]);
  const {
    setPage,
    page,
    pages,
    tableData,
    error,
    isLoading,
    isValidating,
    mutate,
  } = usePageList(`session/${type}-sessions`, pageSize, queryParams);

  useEffect(() => {
    const nextSearchTerm = searchInput.trim();

    if (nextSearchTerm === searchTerm) return;

    const timeout = window.setTimeout(() => {
      setSearchTerm(nextSearchTerm);
      setPage(1);
    }, 250);

    return () => window.clearTimeout(timeout);
  }, [searchInput, searchTerm, setPage]);

  const columns = [
    { key: "id", label: "会话 ID", isRowHeader: true, width: "10.25rem" },
    { key: "terminalId", label: "终端", width: "12.25rem" },
    { key: "remoteIp", label: "客户端地址", width: "10.5rem" },
    { key: "protocolVersion", label: "协议版本", width: "5.5rem" },
    { key: "protocolType", label: "协议", width: "5rem" },
    { key: "creationTime", label: "创建时间", width: "9.5rem" },
    { key: "lastCommunicateTime", label: "最后通信", width: "9.5rem" },
    { key: "operation", label: "操作", width: "6.5rem" },
  ];

  const handleFilterChange = (
    key: keyof SessionFilterValues,
    value: string,
  ) => {
    setFilters((current) => ({ ...current, [key]: value }));
    setPage(1);
  };

  const handleFilterReset = () => {
    setSearchInput("");
    setSearchTerm("");
    setFilters({
      protocolVersion: "",
      protocolType: "",
    });
    setPage(1);
  };

  const handleRefresh = () => {
    const nextSearchTerm = searchInput.trim();

    if (nextSearchTerm !== searchTerm) {
      setSearchTerm(nextSearchTerm);
      setPage(1);

      return;
    }

    void mutate();
  };

  const openDisconnect = (session: Session) => {
    setDisconnectError("");
    setDisconnectSuccess("");
    setDisconnectTarget(session);
  };

  const confirmDisconnect = async () => {
    if (!disconnectTarget || disconnectLock.current) return;
    disconnectLock.current = true;
    setDisconnecting(true);
    setDisconnectError("");

    try {
      const res = await request<{ closed?: boolean }>({
        path: `session/${type}-session/${encodeURIComponent(disconnectTarget.id)}`,
        method: "DELETE",
      });

      if (res.closed !== true) {
        setDisconnectError("服务端未能断开该会话，可以重试。");

        return;
      }
    } catch {
      setDisconnectError("断开请求失败，可以重试。");

      return;
    } finally {
      disconnectLock.current = false;
      setDisconnecting(false);
    }

    setDisconnectTarget(undefined);
    setDisconnectSuccess("会话已断开");
    void mutate();
  };

  const items = tableData?.data ?? [];

  return (
    <>
      <DataTable
        stickyHeader
        actions={
          <>
            {disconnectSuccess ? (
              <span className="text-xs font-medium text-success" role="status">
                {disconnectSuccess}
              </span>
            ) : null}
            <Button
              aria-label="刷新会话列表"
              className="h-8 shrink-0 gap-1.5 px-2.5 text-xs"
              isPending={isValidating}
              size="sm"
              variant="secondary"
              onPress={handleRefresh}
            >
              <RefreshCw
                aria-hidden="true"
                className={
                  isValidating ? "motion-safe:animate-spin" : undefined
                }
              />
              刷新
            </Button>
          </>
        }
        ariaLabel={TABLE_LABEL[type]}
        columns={columns}
        emptyMessage={
          Object.keys(queryParams).length > 0 ? "没有匹配结果" : "暂无会话"
        }
        filters={
          <SessionFilters
            value={filters}
            onChange={handleFilterChange}
            onReset={handleFilterReset}
          />
        }
        fixedLayoutMinWidth="69rem"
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
        renderCell={(item, columnKey) => (
          <SessionCell
            columnKey={columnKey}
            handleDisconnect={openDisconnect}
            handleMonitor={(session) => startMonitor(session.terminalId)}
            receivedAt={tableData?.receivedAt}
            session={item}
          />
        )}
        searchPlaceholder="终端号 / 会话 ID"
        searchValue={searchInput}
        tableRootProps={{
          variant: "primary",
          className:
            "[&_[data-slot=table-cell]]:py-1.5 [&_[data-slot=table-cell]:nth-child(2)]:pe-2 [&_[data-slot=table-column]:last-child]:text-center",
        }}
        total={tableData?.total}
        onPageChange={setPage}
        onPageSizeChange={setPageSize}
        onSearchChange={setSearchInput}
      />
      <AlertDialog.Backdrop
        isKeyboardDismissDisabled={disconnecting}
        isOpen={disconnectTarget != null}
        onOpenChange={(open) => {
          if (!open && !disconnectLock.current) setDisconnectTarget(undefined);
        }}
      >
        <AlertDialog.Container size="sm">
          <AlertDialog.Dialog
            aria-describedby={disconnectDescriptionId}
            role="alertdialog"
          >
            <AlertDialog.Header>
              <AlertDialog.Icon />
              <AlertDialog.Heading>断开会话</AlertDialog.Heading>
            </AlertDialog.Header>
            <AlertDialog.Body>
              <dl
                className="grid grid-cols-[auto_1fr] gap-x-3 gap-y-1 text-sm"
                id={disconnectDescriptionId}
              >
                <dt>终端号</dt>
                <dd className="font-mono wrap-anywhere text-foreground">
                  {disconnectTarget?.terminalId || "—"}
                </dd>
                <dt>会话 ID</dt>
                <dd className="font-mono wrap-anywhere text-foreground">
                  {disconnectTarget?.id}
                </dd>
              </dl>
              {disconnectError ? (
                <p className="mt-3 text-sm text-danger" role="alert">
                  {disconnectError}
                </p>
              ) : null}
            </AlertDialog.Body>
            <AlertDialog.Footer>
              {/* eslint-disable jsx-a11y/no-autofocus -- 断开确认框打开后优先聚焦取消。 */}
              <Button
                autoFocus
                isDisabled={disconnecting}
                variant="secondary"
                onPress={() => setDisconnectTarget(undefined)}
              >
                取消
              </Button>
              {/* eslint-enable jsx-a11y/no-autofocus */}
              <Button
                isPending={disconnecting}
                variant="danger"
                onPress={confirmDisconnect}
              >
                {disconnecting
                  ? "正在断开…"
                  : disconnectError
                    ? "重试断开"
                    : "确认断开"}
              </Button>
            </AlertDialog.Footer>
          </AlertDialog.Dialog>
        </AlertDialog.Container>
      </AlertDialog.Backdrop>
    </>
  );
};
