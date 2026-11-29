import { useEffect, useState } from "react";
import { fetchEventSource } from "@microsoft/fetch-event-source";

import { Metrics } from "@/types";
import {
  OverviewSample,
  overviewSample,
  subscriberTotal,
  sumRequestTotal,
} from "@/utils/dashboard-metrics.ts";

const HISTORY_SIZE = 24;
const SAMPLE_TIMEOUT_MS = 15_000;
const RETRY_DELAY_MS = 1_000;

type DashboardMetrics = {
  value: Metrics;
  history: OverviewSample[];
};

type StreamStatus = "connecting" | "live" | "reconnecting" | "stale" | "paused";

function parseFrame(data: string) {
  if (!data) return;

  let frame: { time?: unknown; value?: Metrics } | null;

  try {
    frame = JSON.parse(data);
  } catch {
    return;
  }

  if (
    typeof frame?.time !== "string" ||
    !frame.value ||
    typeof frame.value !== "object" ||
    Array.isArray(frame.value)
  ) {
    return;
  }

  const { value, time } = frame;
  const sample = overviewSample(value, time);

  if (
    sample &&
    [
      sample.tcp,
      sample.udp,
      sample.live,
      sample.daemon,
      subscriberTotal(value),
      sumRequestTotal(value),
    ].some((metric) => metric != null)
  ) {
    return { value, sample };
  }
}

export function useDashboardMetrics() {
  const [data, setData] = useState<DashboardMetrics>({
    value: {},
    history: [],
  });
  const [status, setStatus] = useState<StreamStatus>("connecting");

  useEffect(() => {
    let controller: AbortController | undefined;
    let timeout: number | undefined;
    let lastReceivedAt: number | undefined;

    const scheduleTimeout = () => {
      window.clearTimeout(timeout);
      const elapsed =
        lastReceivedAt == null ? 0 : performance.now() - lastReceivedAt;

      if (elapsed >= SAMPLE_TIMEOUT_MS) {
        setStatus("stale");
      } else {
        timeout = window.setTimeout(
          () => setStatus("stale"),
          SAMPLE_TIMEOUT_MS - elapsed,
        );
      }
    };

    const stop = () => {
      controller?.abort();
      controller = undefined;
      window.clearTimeout(timeout);
    };

    const syncVisibility = () => {
      if (document.hidden) {
        stop();
        setStatus("paused");

        return;
      }
      if (controller) return;

      const ctrl = new AbortController();

      controller = ctrl;
      setStatus(lastReceivedAt == null ? "connecting" : "reconnecting");
      scheduleTimeout();

      void fetchEventSource(
        `${import.meta.env.VITE_API_DASHBOARD_V1}metrics/basic`,
        {
          signal: ctrl.signal,
          openWhenHidden: true,
          onopen: async (response) => {
            if (
              !response.ok ||
              !response.headers
                .get("content-type")
                ?.startsWith("text/event-stream")
            ) {
              throw new Error("无法连接指标流");
            }
          },
          onmessage: ({ data }) => {
            if (ctrl.signal.aborted) return;
            const frame = parseFrame(data);

            if (!frame) return;
            const { value, sample } = frame;

            lastReceivedAt = performance.now();
            scheduleTimeout();
            setStatus("live");
            setData(({ history }) => {
              const end = history.at(-1)?.time ?? -Infinity;

              if (sample.time < end) return { value, history: [sample] };
              const previous =
                sample.time === end ? history.slice(0, -1) : history;

              return {
                value,
                history: [...previous.slice(1 - HISTORY_SIZE), sample],
              };
            });
          },
          onclose: () => {
            throw new Error("指标流已结束");
          },
          onerror: () => {
            if (!ctrl.signal.aborted) {
              setStatus((current) =>
                current === "stale" ? current : "reconnecting",
              );
            }

            return RETRY_DELAY_MS;
          },
        },
      );
    };

    document.addEventListener("visibilitychange", syncVisibility);
    syncVisibility();

    return () => {
      document.removeEventListener("visibilitychange", syncVisibility);
      stop();
    };
  }, []);

  return { ...data, status, lastSample: data.history.at(-1)?.time };
}
