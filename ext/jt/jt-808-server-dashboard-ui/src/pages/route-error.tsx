import { useTranslation } from "react-i18next";
import { Button, Card, buttonVariants } from "@heroui/react";
import clsx from "clsx";
import { House, RotateCw } from "lucide-react";
import { isRouteErrorResponse, Link, useRouteError } from "react-router-dom";

import { LogoIcon } from "@/components/icons.tsx";
import { siteConfig } from "@/config/site.ts";
import { useDashboardTheme } from "@/hooks/use-dashboard-theme.ts";

export function RouteErrorPage() {
  const { t } = useTranslation();
  const error = useRouteError();
  const isNotFound = isRouteErrorResponse(error) && error.status === 404;

  useDashboardTheme();

  return (
    <main className="grid min-h-dvh place-items-center bg-background px-4 py-8 text-foreground">
      <Card className="w-full max-w-md items-center gap-4 rounded-3xl border border-separator bg-surface px-6 py-8 text-center shadow-lg shadow-black/5 sm:px-10 sm:py-12">
        <div className="flex items-center gap-2.5 text-sm font-medium text-muted">
          <LogoIcon aria-hidden="true" className="size-7" focusable="false" />
          {t(siteConfig.name)}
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
          {isNotFound ? t("error.notFound") : t("error.serverError")}
        </h1>
        <p className="max-w-xs text-sm leading-relaxed text-muted">
          {isNotFound
            ? t("error.notFoundDetail")
            : t("error.serverErrorDetail")}
        </p>
        <div className="mt-2 flex flex-wrap justify-center gap-2">
          <Link
            className={buttonVariants({ variant: "primary" })}
            to="/dashboard"
          >
            <House aria-hidden="true" className="size-4" />
            {t("error.home")}
          </Link>
          {!isNotFound && (
            <Button
              variant="secondary"
              onPress={() => window.location.reload()}
            >
              <RotateCw aria-hidden="true" className="size-4" />
              {t("error.reload")}
            </Button>
          )}
        </div>
      </Card>
    </main>
  );
}
