import { useLocale } from "@heroui/react";
import { useTranslation } from "react-i18next";
import {
  EventSourceMessage,
  fetchEventSource,
} from "@microsoft/fetch-event-source";
import { LegendOrdinal } from "@visx/legend";
import { scaleOrdinal } from "@visx/scale";
import { useCallback, useEffect, useState } from "react";

import {
  DumpViewMode,
  MAX_DUMPS_PER_THREAD,
  STACK_KEYS,
  THREAD_STATE_STYLES,
} from "./constants.ts";
import { DumpDetailDrawer } from "./dump-ui.tsx";
import { DumpTimelineChart } from "./dump-timeline-chart.tsx";
import { Dump, Group, SelectedDumpContext, ThreadDumpEntry } from "./types.ts";
import { DumpBarSegment, collectThreadsAtDump } from "./utils.ts";

import { formatNumber } from "@/i18n/format.ts";
import { Segment } from "@/components/ui/segment.tsx";
import { ListCard } from "@/components/ui/list-card.tsx";

const legendScale = scaleOrdinal({
  domain: STACK_KEYS,
  range: STACK_KEYS.map((state) => THREAD_STATE_STYLES[state].color),
});

/** Thread Dump 页：SSE 订阅 + 时间轴 + 详情抽屉 */
export function DumpView() {
  const { t } = useTranslation();
  const { locale } = useLocale();
  const [windowStartMs] = useState(() => Date.now());
  const [groups, setGroups] = useState<Group[]>([]);
  const [viewMode, setViewMode] = useState<DumpViewMode>("grouped");
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [selectedDump, setSelectedDump] = useState<SelectedDumpContext | null>(
    null,
  );
  const [hoveredSegment, setHoveredSegment] = useState<DumpBarSegment | null>(
    null,
  );

  const handleBarClick = useCallback(
    (segment: DumpBarSegment) => {
      const group = groups.find((g) => g.name === segment.groupName);

      if (!group) {
        return;
      }
      const threads = collectThreadsAtDump(
        group,
        segment.time,
        segment.threadState,
      );

      if (threads.length === 0) {
        return;
      }

      setSelectedDump({
        groupName: segment.groupName,
        time: segment.time,
        threadState: segment.threadState,
        focusedThreadName: segment.threadName,
        threads,
      });
      setDrawerOpen(true);
      setHoveredSegment(segment);
    },
    [groups],
  );

  const handleDrawerThreadHover = useCallback(
    (threadName: string | null) => {
      if (!selectedDump) {
        setHoveredSegment(null);

        return;
      }
      if (!threadName) {
        setHoveredSegment({
          groupName: selectedDump.groupName,
          threadName: selectedDump.focusedThreadName,
          time: selectedDump.time,
          threadState: selectedDump.threadState,
        });

        return;
      }
      setHoveredSegment({
        groupName: selectedDump.groupName,
        threadName,
        time: selectedDump.time,
        threadState: selectedDump.threadState,
      });
    },
    [selectedDump],
  );

  useEffect(() => {
    const ctrl = new AbortController();

    fetchEventSource(
      `${import.meta.env.VITE_API_DASHBOARD_V1}metrics/thread-dump`,
      {
        method: "GET",
        signal: ctrl.signal,
        onmessage: (event: EventSourceMessage) => {
          if (event.event === "dumpInfo") {
            const data: Dump = JSON.parse(event.data);

            setGroups((prevState) => {
              const groupIndex = prevState.findIndex(
                (g) => g.name === data.value.group,
              );
              const entry: ThreadDumpEntry = {
                time: data.time,
                dumpInfo: data.value.dumpInfo,
              };

              if (groupIndex > -1) {
                const tempGroup = { ...prevState[groupIndex] };
                const threadIndex = tempGroup.threads.findIndex(
                  (t) => t.threadName === data.value.dumpInfo.threadName,
                );

                if (threadIndex > -1) {
                  const tempThread = { ...tempGroup.threads[threadIndex] };
                  const dumps = [...tempThread.dumps];

                  if (dumps.length >= MAX_DUMPS_PER_THREAD) {
                    dumps.shift();
                  }
                  const existingIndex = dumps.findIndex(
                    (d) => d.time === data.time,
                  );

                  if (existingIndex > -1) {
                    dumps[existingIndex] = entry;
                  } else {
                    dumps.push(entry);
                  }
                  tempThread.dumps = dumps;
                  tempGroup.threads = tempGroup.threads.toSpliced(
                    threadIndex,
                    1,
                    tempThread,
                  );
                } else {
                  tempGroup.threads = [
                    ...tempGroup.threads,
                    {
                      threadName: data.value.dumpInfo.threadName,
                      threadId: data.value.dumpInfo.threadId,
                      dumps: [entry],
                    },
                  ];
                }

                return prevState.toSpliced(groupIndex, 1, tempGroup);
              }

              return prevState.concat([
                {
                  name: data.value.group,
                  threads: [
                    {
                      threadName: data.value.dumpInfo.threadName,
                      threadId: data.value.dumpInfo.threadId,
                      dumps: [entry],
                    },
                  ],
                },
              ]);
            });
          }
        },
      },
    ).then(() => {
      // stream ended
    });

    return () => {
      ctrl.abort();
    };
  }, []);

  return (
    <>
      <ListCard
        actions={
          <span className="text-xs text-muted">
            {t("dump.summary", {
              groups: formatNumber(locale, groups.length),
              threads: formatNumber(
                locale,
                groups.reduce((n, g) => n + g.threads.length, 0),
              ),
            })}
          </span>
        }
        filters={
          <>
            <Segment
              aria-label={t("dump.viewMode")}
              selectedKey={viewMode}
              variant="default"
              onSelectionChange={(key) => setViewMode(key as DumpViewMode)}
            >
              <Segment.Item id="grouped">{t("dump.grouped")}</Segment.Item>
              <Segment.Item id="flat">
                <Segment.Separator />
                {t("dump.flat")}
              </Segment.Item>
            </Segment>
            <ul className="flex max-w-full flex-wrap items-center gap-x-3 gap-y-1 text-xs text-muted-foreground sm:pl-2">
              <LegendOrdinal scale={legendScale}>
                {(labels) =>
                  labels.map((label) => (
                    <li
                      key={label.datum}
                      className="inline-flex items-center gap-1.5 whitespace-nowrap"
                    >
                      <span
                        aria-hidden="true"
                        className="size-2.5 rounded-sm"
                        style={{ backgroundColor: label.value }}
                      />
                      {t(`dump.state.${label.datum}`)}
                    </li>
                  ))
                }
              </LegendOrdinal>
            </ul>
          </>
        }
      >
        <div className="min-h-0 overflow-auto border-t border-separator">
          <DumpTimelineChart
            groups={groups}
            hoveredSegment={hoveredSegment}
            selectedDump={selectedDump}
            viewMode={viewMode}
            windowStartMs={windowStartMs}
            onBarClick={handleBarClick}
            onBarHover={setHoveredSegment}
          />
        </div>
      </ListCard>
      <DumpDetailDrawer
        context={selectedDump}
        isOpen={drawerOpen}
        onOpenChange={(open) => {
          setDrawerOpen(open);
          if (!open) {
            setHoveredSegment(null);
            setSelectedDump(null);
          }
        }}
        onThreadHover={handleDrawerThreadHover}
      />
    </>
  );
}
