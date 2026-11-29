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
  keywords?: string[];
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
  name: "JT/T 808 控制台",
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
          name: "仪表盘",
          href: "/dashboard",
          icon: LuGaugeIcon,
          keywords: ["首页", "概览"],
        },
      ],
    },
    {
      label: "运行监控",
      items: [
        {
          name: "指令会话",
          href: dashboardPaths.instructionSessions,
          icon: LuCableIcon,
          keywords: ["终端", "指令服务客户端", "指令服务在线会话"],
        },
        {
          name: "附件会话",
          href: dashboardPaths.attachmentSessions,
          icon: LuPaperclipIcon,
          keywords: ["终端", "附件服务客户端", "附件服务在线会话"],
        },
        {
          name: "事件订阅",
          href: dashboardPaths.subscribers,
          icon: LuRadioIcon,
          keywords: ["事件", "订阅方", "数据订阅"],
        },
        {
          name: "调度器指标",
          href: dashboardPaths.schedulers,
          icon: LuChartSimpleIcon,
          keywords: ["线程", "线程池"],
        },
        {
          name: "线程转储",
          href: dashboardPaths.threadDumps,
          icon: LuFileStackIcon,
        },
      ],
    },
    {
      label: "开发与配置",
      items: [
        {
          name: "请求映射",
          href: dashboardPaths.requestMappings,
          icon: LuWorkflowIcon,
        },
        {
          name: "编解码器",
          href: "/codec-metadata",
          icon: LuBinaryIcon,
          keywords: ["编码", "解码"],
        },
        {
          name: "类元数据",
          href: "/bean-metadata",
          icon: LuCubesIcon,
          keywords: ["类元信息"],
        },
        { name: "编解码调试", href: "/debug", icon: LuBugIcon },
        { name: "服务配置", href: "/configuration", icon: LuGearIcon },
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
