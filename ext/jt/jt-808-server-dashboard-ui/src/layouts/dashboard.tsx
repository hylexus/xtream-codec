import type { loader } from "@/routes/root.tsx";

import { useTranslation } from "react-i18next";
import { Alert, CloseButton, ProgressBar } from "@heroui/react";
import clsx from "clsx";
import { useEffect, useState } from "react";
import { Outlet, useLoaderData, useNavigation } from "react-router-dom";

import { MainHeader } from "@/components/layout/main-header.tsx";
import {
  LinkMonitorButton,
  SessionMonitor,
} from "@/components/sessions/monitor.tsx";
import { Sidebar } from "@/components/sidebar.tsx";
import { useLinkMonitor } from "@/hooks/use-link-monitor.ts";

export const DashboardLayout = () => {
  const { t } = useTranslation();
  const { config } = useLoaderData() as Awaited<ReturnType<typeof loader>>;
  const notice = config?.dashboardFeatures?.notice;
  const noticeKey = notice
    ? JSON.stringify([notice.status, notice.title, notice.content])
    : undefined;
  const [dismissedNotice, setDismissedNotice] = useState<string>();
  const [sidebarCompact, setSidebarCompact] = useState(false);
  const [mobileNavOpen, setMobileNavOpen] = useState(false);
  const monitor = useLinkMonitor();
  const navigation = useNavigation();

  useEffect(() => {
    const mq = window.matchMedia("(min-width: 768px)");
    const closeMobile = () => {
      if (mq.matches) {
        setMobileNavOpen(false);
      }
    };

    mq.addEventListener("change", closeMobile);

    return () => mq.removeEventListener("change", closeMobile);
  }, []);

  return (
    <div
      className={clsx(
        "dashboard-shell",
        monitor.expanded &&
          "max-lg:[&>.dashboard-sidebar]:hidden max-lg:[&>.dashboard-main]:hidden",
      )}
    >
      {mobileNavOpen && !monitor.expanded ? (
        <button
          aria-label={t("nav.closeNavigation")}
          className="fixed inset-0 z-40 bg-backdrop backdrop-blur-sm md:hidden"
          type="button"
          onClick={() => setMobileNavOpen(false)}
        />
      ) : null}
      <Sidebar
        compact={sidebarCompact}
        mobileOpen={mobileNavOpen}
        onCloseMobile={() => setMobileNavOpen(false)}
        onToggleCompact={() => setSidebarCompact((v) => !v)}
      />
      <div className="dashboard-main flex min-w-0 flex-col">
        {navigation.state === "loading" ? (
          <ProgressBar
            isIndeterminate
            aria-label={t("common.loadingPage")}
            className="pointer-events-none absolute inset-x-0 top-0 z-20"
            size="sm"
          >
            <ProgressBar.Track>
              <ProgressBar.Fill />
            </ProgressBar.Track>
          </ProgressBar>
        ) : null}
        <header className="shrink-0 px-3 py-2 sm:px-6 sm:py-3">
          <div className="@container mx-auto w-full max-w-[1600px]">
            <MainHeader
              monitorAction={<LinkMonitorButton monitor={monitor} />}
              onCloseMobileNav={() => setMobileNavOpen(false)}
              onOpenMobileNav={() => setMobileNavOpen(true)}
              onToggleSidebar={() => setSidebarCompact((v) => !v)}
            />
          </div>
        </header>
        <main className="min-h-0 flex-1 overflow-y-auto px-6 pb-3 [container-type:size]">
          <div className="mx-auto w-full max-w-[1600px]">
            {notice && noticeKey !== dismissedNotice ? (
              <Alert
                className="mb-3 items-start gap-2 rounded-2xl px-3 py-2"
                role="note"
                status={notice.status}
              >
                <Alert.Indicator aria-hidden="true" className="shrink-0" />
                <Alert.Content className="min-w-0">
                  <Alert.Title
                    className={clsx(
                      "whitespace-pre-wrap wrap-anywhere",
                      notice.title && "text-base",
                    )}
                  >
                    {notice.title || notice.content}
                  </Alert.Title>
                  {notice.title && notice.content ? (
                    <Alert.Description className="whitespace-pre-wrap wrap-anywhere">
                      {notice.content}
                    </Alert.Description>
                  ) : null}
                </Alert.Content>
                <CloseButton
                  aria-label={t("dashboard.dismissNotice")}
                  onPress={() => setDismissedNotice(noticeKey)}
                />
              </Alert>
            ) : null}
            <Outlet context={monitor.start} />
          </div>
        </main>
      </div>
      <SessionMonitor
        monitor={monitor}
        onMinimize={() => {
          monitor.setExpanded(false);
          window.requestAnimationFrame(() => {
            document.getElementById("link-monitor-trigger")?.focus();
          });
        }}
      />
    </div>
  );
};
