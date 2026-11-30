// export type SiteConfig = typeof siteConfig;

import {
  LuBinaryIcon,
  LuBugIcon,
  LuCableIcon,
  LuChartSimpleIcon,
  LuCubesIcon,
  LuFileStackIcon,
  LuGaugeIcon,
  LuGearIcon,
  LuPaperclipIcon,
  LuRadioIcon,
  LuWorkflowIcon,
} from "@/components/icons.tsx";
import { ServerInfo } from "@/types";

type DashboardNavItem = {
  name: string;
  href: string;
  icon: typeof LuGaugeIcon;
  keywords?: string;
};

type DashboardNavGroup = {
  label?: string;
  items: DashboardNavItem[];
};

export const dashboardPaths = {
  instructionSessions: "/sessions/instruction",
  attachmentSessions: "/sessions/attachment",
  subscribers: "/events/subscribers",
  requestMappings: "/request-mappings",
  threadDumps: "/thread-dumps",
  schedulers: "/schedulers",
} as const;

export const siteConfig = {
  name: "app.name",
  description: "查看 JT/T 808 服务的在线会话与运行指标，调试报文编解码。",
  user: {
    name: "管理员",
    email: "admin@example.com",
  },
  dashboardTabs: [
    { id: "overview", label: "Overview" },
    { id: "instruction", label: "Instruction" },
    { id: "attachment", label: "Attachment" },
    { id: "subscriber", label: "Subscriber" },
  ],
  sidenav: [
    {
      items: [
        {
          name: "nav.dashboard",
          href: "/dashboard",
          icon: LuGaugeIcon,
          keywords: "nav.dashboardKeywords",
        },
      ],
    },
    {
      label: "nav.monitoring",
      items: [
        {
          name: "nav.instruction",
          href: dashboardPaths.instructionSessions,
          icon: LuCableIcon,
          keywords: "nav.instructionKeywords",
        },
        {
          name: "nav.attachment",
          href: dashboardPaths.attachmentSessions,
          icon: LuPaperclipIcon,
          keywords: "nav.attachmentKeywords",
        },
        {
          name: "nav.subscribers",
          href: dashboardPaths.subscribers,
          icon: LuRadioIcon,
          keywords: "nav.subscriberKeywords",
        },
        {
          name: "nav.schedulers",
          href: dashboardPaths.schedulers,
          icon: LuChartSimpleIcon,
          keywords: "nav.schedulerKeywords",
        },
        {
          name: "nav.threadDumps",
          href: dashboardPaths.threadDumps,
          icon: LuFileStackIcon,
        },
      ],
    },
    {
      label: "nav.development",
      items: [
        {
          name: "nav.mappings",
          href: dashboardPaths.requestMappings,
          icon: LuWorkflowIcon,
        },
        {
          name: "nav.codecs",
          href: "/codec-metadata",
          icon: LuBinaryIcon,
          keywords: "nav.codecKeywords",
        },
        {
          name: "nav.beans",
          href: "/bean-metadata",
          icon: LuCubesIcon,
          keywords: "nav.beanKeywords",
        },
        {
          name: "nav.debug",
          href: "/debug",
          icon: LuBugIcon,
          keywords: "nav.debugKeywords",
        },
        { name: "nav.configuration", href: "/configuration", icon: LuGearIcon },
      ],
    },
  ] satisfies DashboardNavGroup[],
  links: {
    gitee: "https://gitee.com/hylexus/xtream-codec",
    github: "https://github.com/hylexus/xtream-codec",
    docs: "https://hylexus.github.io/xtream-codec",
    sponsor: "https://github.com/hylexus/xtream-codec",
  },
};

export function getDashboardNavigation(
  config: ServerInfo["jt808ServerConfig"],
): DashboardNavGroup[] {
  return siteConfig.sidenav.map(({ label, items }) => ({
    label,
    items: items.filter(({ href }) => {
      if (href === dashboardPaths.attachmentSessions) {
        return (
          config?.attachmentServer?.tcpServer?.enabled ||
          config?.attachmentServer?.udpServer?.enabled
        );
      }
      if (href === dashboardPaths.instructionSessions) {
        return (
          config?.instructionServer?.tcpServer?.enabled ||
          config?.instructionServer?.udpServer?.enabled
        );
      }

      return true;
    }),
  }));
}
