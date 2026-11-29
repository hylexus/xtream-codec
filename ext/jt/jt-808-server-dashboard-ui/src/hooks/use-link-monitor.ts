import { fetchEventSource } from "@microsoft/fetch-event-source";
import { useCallback, useEffect, useReducer } from "react";

import { Event } from "@/types";

export const MAX_LINK_MONITOR_ENTRIES = 500;

type Connection = { terminalId: string };
type LinkStatus =
  | "idle"
  | "connecting"
  | "listening"
  | "reconnecting"
  | "stopped"
  | "error";

type MonitorState = {
  connection: Connection | null;
  terminalId: string | null;
  status: LinkStatus;
  expanded: boolean;
  following: boolean;
  unread: number;
  limit: number;
  entries: { sequence: number; event: Event }[];
};

type Action =
  | { type: "start"; terminalId: string }
  | { type: "stop" }
  | { type: "expand"; expanded: boolean }
  | { type: "follow"; following: boolean }
  | { type: "limit"; limit: number }
  | { type: "status"; connection: Connection; status: LinkStatus }
  | { type: "receive"; connection: Connection; event: Event };

const initialState: MonitorState = {
  connection: null,
  terminalId: null,
  status: "idle",
  expanded: false,
  following: true,
  unread: 0,
  limit: 100,
  entries: [],
};

function updateMonitor(state: MonitorState, action: Action): MonitorState {
  switch (action.type) {
    case "start": {
      const sameTerminal = state.terminalId === action.terminalId;

      if (sameTerminal && state.connection) {
        return updateMonitor(state, { type: "expand", expanded: true });
      }

      return {
        ...state,
        connection: { terminalId: action.terminalId },
        terminalId: action.terminalId,
        status: "connecting",
        expanded: true,
        following: sameTerminal ? state.following : true,
        unread: sameTerminal && !state.following ? state.unread : 0,
        entries: sameTerminal ? state.entries : [],
      };
    }
    case "stop":
      return { ...state, connection: null, status: "stopped" };
    case "expand":
      return {
        ...state,
        expanded: action.expanded,
        unread: action.expanded && state.following ? 0 : state.unread,
      };
    case "follow":
      if (!state.expanded || state.following === action.following) return state;

      return {
        ...state,
        following: action.following,
        unread: action.following ? 0 : state.unread,
      };
    case "limit": {
      const limit = Math.min(action.limit, MAX_LINK_MONITOR_ENTRIES);

      return {
        ...state,
        limit,
        entries: state.entries.slice(-limit),
      };
    }
    case "status":
      if (state.connection !== action.connection) return state;

      return {
        ...state,
        status: action.status,
        connection:
          action.status === "error" || action.status === "stopped"
            ? null
            : state.connection,
      };
    case "receive": {
      if (state.connection !== action.connection) return state;

      const sequence = (state.entries.at(-1)?.sequence ?? 0) + 1;

      return {
        ...state,
        entries: [...state.entries, { sequence, event: action.event }].slice(
          -state.limit,
        ),
        unread: state.expanded && state.following ? 0 : state.unread + 1,
      };
    }
  }
}

class LinkResponseError extends Error {}

export function useLinkMonitor() {
  const [state, dispatch] = useReducer(updateMonitor, initialState);
  const { connection } = state;

  useEffect(() => {
    if (!connection) return;

    const controller = new AbortController();
    const params = new URLSearchParams({ terminalId: connection.terminalId });
    const setStatus = (status: LinkStatus) => {
      dispatch({ type: "status", connection, status });
    };

    void fetchEventSource(
      `${import.meta.env.VITE_API_DASHBOARD_V1}event/link-data?${params}`,
      {
        signal: controller.signal,
        openWhenHidden: true,
        async onopen(response) {
          if (
            response.status >= 400 &&
            response.status < 500 &&
            response.status !== 429
          ) {
            throw new LinkResponseError();
          }
          if (!response.ok) throw new Error();
          if (
            !response.headers
              .get("content-type")
              ?.startsWith("text/event-stream")
          ) {
            throw new LinkResponseError();
          }
          setStatus("listening");
        },
        onmessage(packet) {
          if (!packet.data || !packet.event) return;

          try {
            const data = JSON.parse(packet.data) as Event;
            const type = Number(packet.event);

            if (data && typeof data === "object" && Number.isInteger(type)) {
              dispatch({
                type: "receive",
                connection,
                event: { ...data, type },
              });
            }
          } catch {
            // 跳过无法解析的事件，继续接收后续数据。
          }
        },
        onclose() {
          throw new Error();
        },
        onerror(error: unknown) {
          if (error instanceof LinkResponseError) throw error;

          setStatus("reconnecting");

          return 2500;
        },
      },
    ).catch(() => {
      if (!controller.signal.aborted) setStatus("error");
    });

    const stopOnPageHide = () => {
      controller.abort();
      setStatus("stopped");
    };

    window.addEventListener("pagehide", stopOnPageHide);

    return () => {
      window.removeEventListener("pagehide", stopOnPageHide);
      controller.abort();
    };
  }, [connection]);

  const start = useCallback((terminalId: string) => {
    if (terminalId) dispatch({ type: "start", terminalId });
  }, []);

  return {
    ...state,
    start,
    stop: () => dispatch({ type: "stop" }),
    setExpanded: (expanded: boolean) => dispatch({ type: "expand", expanded }),
    setFollowing: (following: boolean) =>
      dispatch({ type: "follow", following }),
    setLimit: (limit: number) => {
      if (Number.isSafeInteger(limit) && limit > 0)
        dispatch({ type: "limit", limit });
    },
  };
}

export type LinkMonitor = ReturnType<typeof useLinkMonitor>;
