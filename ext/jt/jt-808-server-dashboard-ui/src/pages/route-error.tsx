import { Button, Card, buttonVariants, useTheme } from "@heroui/react";
import clsx from "clsx";
import { House, RotateCw } from "lucide-react";
import { isRouteErrorResponse, Link, useRouteError } from "react-router-dom";

import { LogoIcon } from "@/components/icons.tsx";
import { siteConfig } from "@/config/site.ts";

export function RouteErrorPage() {
  const error = useRouteError();
  const isNotFound = isRouteErrorResponse(error) && error.status === 404;

  useTheme("dark");

  return (
    <main className="grid min-h-dvh place-items-center bg-background px-4 py-8 text-foreground">
      <Card className="w-full max-w-md items-center gap-4 rounded-3xl border border-separator bg-surface px-6 py-8 text-center shadow-lg shadow-black/5 sm:px-10 sm:py-12">
        <div className="flex items-center gap-2.5 text-sm font-medium text-muted">
          <LogoIcon aria-hidden="true" className="size-7" focusable="false" />
          {siteConfig.name}
        </div>
        <h1 className="mt-2 flex flex-col items-center gap-2 text-2xl font-semibold tracking-tight">
          <span
            className={clsx(
              "text-6xl leading-none tracking-tighter tabular-nums sm:text-7xl",
              isNotFound ? "text-accent" : "text-danger",
            )}
          >
            {isNotFound ? "404" : "500"}
          </span>
          {isNotFound ? "页面未找到" : "页面加载失败"}
        </h1>
        <p className="max-w-xs text-sm leading-relaxed text-muted">
          {isNotFound
            ? "链接可能已变更，返回首页后可从菜单重新进入。"
            : "控制台遇到了异常，请重新加载页面。"}
        </p>
        <div className="mt-2 flex flex-wrap justify-center gap-2">
          <Link
            className={buttonVariants({ variant: "primary" })}
            to="/dashboard"
          >
            <House aria-hidden="true" className="size-4" />
            返回首页
          </Link>
          {!isNotFound && (
            <Button
              variant="secondary"
              onPress={() => window.location.reload()}
            >
              <RotateCw aria-hidden="true" className="size-4" />
              重新加载
            </Button>
          )}
        </div>
      </Card>
    </main>
  );
}
