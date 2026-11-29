import { Button } from "@heroui/react";
import clsx from "clsx";
import { BookOpen, FolderGit2, PanelLeftClose } from "lucide-react";
import { Link, useLocation, useRouteLoaderData } from "react-router-dom";

import { ExternalLink } from "@/components/external-link.tsx";
import { LogoIcon } from "@/components/icons";
import { getDashboardNavigation, siteConfig } from "@/config/site.ts";
import { ServerInfo } from "@/types";

function pathMatches(pathname: string, href: string): boolean {
  if (href === "/dashboard") {
    return pathname === "/" || pathname === "/dashboard";
  }

  return pathname === href || pathname.startsWith(`${href}/`);
}

type SidebarProps = {
  compact: boolean;
  onToggleCompact: () => void;
  mobileOpen: boolean;
  onCloseMobile: () => void;
};

export const Sidebar = ({
  compact: desktopCompact,
  mobileOpen,
  onCloseMobile,
}: SidebarProps) => {
  const { pathname } = useLocation();
  const { config } = useRouteLoaderData("root") as { config: ServerInfo };
  const currentPath = pathname.replace(/\/+$/, "") || "/";
  const compact = desktopCompact && !mobileOpen;
  const version = config.dependencies?.xtreamCodec?.version?.trim();
  const versionLabel =
    version && version !== "Unknown" ? version : "· 版本未知";

  const groups = getDashboardNavigation(config.jt808ServerConfig);

  const asideWidth = compact ? "w-[76px]" : "w-[260px] md:w-56";

  return (
    <aside
      className={clsx(
        asideWidth,
        "dashboard-sidebar z-50 flex h-full shrink-0 flex-col transition-[width] duration-200 ease-out",
        "md:translate-x-0",
        "fixed left-0 top-0 md:static",
        mobileOpen
          ? "translate-x-0 shadow-[0_24px_48px_-12px_rgb(0_0_0/0.65)] dark:shadow-[0_24px_48px_-12px_rgb(0_0_0/0.75)]"
          : "invisible -translate-x-full md:visible md:translate-x-0",
      )}
    >
      <div className="flex shrink-0 items-center justify-end gap-1 px-2 pt-3 md:hidden">
        <Button
          isIconOnly
          aria-label="关闭菜单"
          className="text-muted hover:bg-background-tertiary hover:text-foreground"
          size="sm"
          variant="ghost"
          onPress={onCloseMobile}
        >
          <PanelLeftClose className="size-5" strokeWidth={1.75} />
        </Button>
      </div>

      <div
        className={clsx(
          "min-h-0 overflow-y-auto px-3 pt-2 pb-4 md:pb-6",
          compact ? "md:px-2" : "md:px-4",
        )}
      >
        <Link
          aria-label={compact ? `返回 ${siteConfig.name}首页` : undefined}
          className={clsx(
            "mb-3 flex w-full items-center gap-3 rounded-2xl px-2 py-1 ring-1 ring-black/5 transition-colors hover:bg-background-tertiary md:mb-2 dark:ring-0",
            compact ? "justify-center" : "",
          )}
          to="/dashboard"
          onClick={onCloseMobile}
        >
          <span className="grid size-11 shrink-0 place-items-center">
            <LogoIcon
              aria-hidden="true"
              className="size-9 rounded-[25%] ring-1 ring-separator"
              focusable="false"
            />
          </span>
          {!compact ? (
            <div className="min-w-0 flex-1 text-left">
              <p className="truncate text-sm font-semibold text-foreground">
                {siteConfig.name}
              </p>
              <p className="text-xs wrap-anywhere text-muted">
                Xtream Codec {versionLabel}
              </p>
            </div>
          ) : null}
        </Link>

        <nav aria-label="主导航" className="flex flex-col gap-2">
          {groups.map(({ label, items }) => (
            <div
              key={label ?? "dashboard"}
              aria-label={label}
              className={clsx(
                "flex flex-col gap-0.5",
                label && compact && "border-t border-separator pt-2",
              )}
              role={label ? "group" : undefined}
            >
              {label && !compact ? (
                <p
                  aria-hidden="true"
                  className="px-3 py-1 text-xs font-medium text-muted"
                >
                  {label}
                </p>
              ) : null}
              {items.map(({ href, name, icon: Icon }) => {
                const active = pathMatches(currentPath, href);

                return (
                  <Link
                    key={href}
                    aria-current={active ? "page" : undefined}
                    aria-label={compact ? name : undefined}
                    className={clsx(
                      "flex items-center gap-3 rounded-xl px-3 py-2 text-sm font-medium transition-colors",
                      compact && "justify-center",
                      active
                        ? "bg-accent-soft text-accent"
                        : "text-muted hover:bg-background-tertiary hover:text-foreground",
                    )}
                    title={compact ? name : undefined}
                    to={href}
                    onClick={onCloseMobile}
                  >
                    <Icon
                      aria-hidden="true"
                      className="size-[1.15rem] shrink-0"
                    />
                    {!compact ? <span className="truncate">{name}</span> : null}
                  </Link>
                );
              })}
            </div>
          ))}
        </nav>

        <div
          className={clsx(
            "mt-3 border-t border-separator pt-2",
            compact
              ? "flex w-full flex-col items-center gap-2"
              : "flex flex-col gap-1",
          )}
        >
          <ExternalLink
            unstyled
            aria-label={compact ? "帮助与文档" : undefined}
            className={clsx(
              "flex items-center gap-2 rounded-2xl px-3 py-2 text-sm text-muted transition-colors hover:bg-background-tertiary hover:text-foreground",
              compact ? "justify-center px-0" : "",
            )}
            href={siteConfig.links.docs}
            title={compact ? "帮助与文档" : undefined}
          >
            <BookOpen
              aria-hidden="true"
              className="size-4 shrink-0"
              strokeWidth={1.75}
            />
            {!compact ? <span>帮助与文档</span> : null}
          </ExternalLink>
          <ExternalLink
            unstyled
            aria-label={compact ? "项目仓库" : undefined}
            className={clsx(
              "flex items-center gap-2 rounded-2xl px-3 py-2 text-sm text-muted transition-colors hover:bg-background-tertiary hover:text-foreground",
              compact ? "justify-center px-0" : "",
            )}
            href={siteConfig.links.github}
            title={compact ? "项目仓库" : undefined}
          >
            <FolderGit2
              aria-hidden="true"
              className="size-4 shrink-0"
              strokeWidth={1.75}
            />
            {!compact ? <span>项目仓库</span> : null}
          </ExternalLink>
        </div>
      </div>
    </aside>
  );
};
