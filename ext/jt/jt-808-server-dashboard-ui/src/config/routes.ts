import { dashboardPaths, siteConfig } from "@/config/site.ts";

export type RouteMeta = {
  showGreeting?: boolean;
  title?: string;
  description?: string;
};

const titleByPath = new Map(
  siteConfig.sidenav.flatMap(({ items }) =>
    items.map(({ href, name }) => [href, name] as const),
  ),
);

const routeMetaByPath: Record<string, RouteMeta> = {
  "/": { showGreeting: true },
  "/dashboard": { showGreeting: true },
  [dashboardPaths.instructionSessions]: {
    description: "808 指令通道上的活跃会话列表",
  },
  [dashboardPaths.attachmentSessions]: {
    description: "808 附件通道上的活跃会话列表",
  },
  [dashboardPaths.subscribers]: {
    description: "事件发布器上的订阅方列表及元数据",
  },
  [dashboardPaths.requestMappings]: {
    description:
      "按消息 ID、协议版本、处理器等维度查看 JT/T 808 处理器注册情况",
  },
  [dashboardPaths.threadDumps]: {
    description: "线程实时状态",
  },
  [dashboardPaths.schedulers]: {
    description: "各调度器的实时任务统计",
  },
  "/codec-metadata": {
    description: "JT/T 808 消息编解码器元数据",
  },
  "/bean-metadata": {
    description: "Spring Bean 与组件元数据",
  },
  "/configuration": {
    description: "当前 JT/T 808 服务配置树",
  },
  "/debug": {
    description: "报文编解码调试工具",
  },
};

export function metaForPath(pathname: string): RouteMeta {
  const path = pathname.replace(/\/+$/, "") || "/";

  return {
    ...routeMetaByPath[path],
    title: titleByPath.get(path) ?? siteConfig.name,
  };
}
