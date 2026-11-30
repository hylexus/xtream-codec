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
    description: "route.instruction",
  },
  [dashboardPaths.attachmentSessions]: {
    description: "route.attachment",
  },
  [dashboardPaths.subscribers]: {
    description: "route.subscribers",
  },
  [dashboardPaths.requestMappings]: {
    description: "route.mappings",
  },
  [dashboardPaths.threadDumps]: {
    description: "route.threadDumps",
  },
  [dashboardPaths.schedulers]: {
    description: "route.schedulers",
  },
  "/codec-metadata": {
    description: "route.codecs",
  },
  "/bean-metadata": {
    description: "route.beans",
  },
  "/configuration": {
    description: "route.configuration",
  },
  "/debug": {
    description: "route.debug",
  },
};

export function metaForPath(pathname: string): RouteMeta {
  const path = pathname.replace(/\/+$/, "") || "/";

  return {
    ...routeMetaByPath[path],
    title: titleByPath.get(path) ?? siteConfig.name,
  };
}
