import { useTranslation } from "react-i18next";
import { Button } from "@heroui/react";
import confetti from "canvas-confetti";
import { Menu, PanelLeft } from "lucide-react";
import { ReactNode } from "react";
import { useLocation } from "react-router-dom";

import { ExternalLink } from "@/components/external-link.tsx";
import { LanguageSwitch } from "@/components/language-switch.tsx";
import { DashboardGreeting } from "@/components/dashboard/dashboard-widgets.tsx";
import { QuickNavigation } from "@/components/layout/quick-navigation.tsx";
import { GiteeIcon, GithubIcon, LuHeatIcon } from "@/components/icons";
import { ThemeSwitch } from "@/components/theme-switch";
import { metaForPath } from "@/config/routes.ts";
import { siteConfig } from "@/config/site";

type MainHeaderProps = {
  monitorAction: ReactNode;
  onCloseMobileNav: () => void;
  onOpenMobileNav: () => void;
  onToggleSidebar: () => void;
};

export function MainHeader({
  monitorAction,
  onCloseMobileNav,
  onOpenMobileNav,
  onToggleSidebar,
}: MainHeaderProps) {
  const { t } = useTranslation();
  const { pathname } = useLocation();
  const meta = metaForPath(pathname);

  const handleSponsor = () => {
    confetti({
      particleCount: 80,
      spread: 90,
      origin: { y: 0.65 },
    });
    window.open(siteConfig.links.sponsor, "_blank", "noopener,noreferrer");
  };

  return (
    <div className="flex items-center justify-between gap-2 sm:gap-4">
      <div className="flex min-w-0 flex-1 items-center gap-2 sm:gap-3">
        <Button
          isIconOnly
          aria-label={t("nav.openMenu")}
          className="md:hidden"
          size="sm"
          variant="ghost"
          onPress={onOpenMobileNav}
        >
          <Menu className="size-5" strokeWidth={1.75} />
        </Button>
        <Button
          isIconOnly
          aria-label={t("nav.toggleSidebar")}
          className="hidden md:flex"
          size="sm"
          variant="ghost"
          onPress={onToggleSidebar}
        >
          <PanelLeft className="size-5" strokeWidth={1.75} />
        </Button>
        <div className="min-w-0 flex-1">
          {meta.showGreeting ? (
            <DashboardGreeting />
          ) : (
            <div className="@min-[36rem]:flex @min-[36rem]:flex-wrap @min-[36rem]:items-baseline @min-[36rem]:gap-x-3 @min-[36rem]:gap-y-0.5">
              <h1 className="line-clamp-2 min-w-0 text-sm/5 font-semibold tracking-tight text-foreground @min-[36rem]:line-clamp-1 @min-[36rem]:text-xl/7">
                {t(meta.title ?? "app.name")}
              </h1>
              {meta.description ? (
                <p className="mt-0.5 line-clamp-1 min-w-0 text-xs/4 text-muted @min-[36rem]:mt-0 @min-[36rem]:line-clamp-2">
                  {t(meta.description)}
                </p>
              ) : null}
            </div>
          )}
        </div>
      </div>

      <div className="flex shrink-0 items-center gap-1 sm:gap-2">
        <QuickNavigation onNavigate={onCloseMobileNav} />
        {monitorAction}
        <ExternalLink
          unstyled
          aria-label="GitHub"
          className="hidden size-9 items-center justify-center rounded-lg text-muted transition-colors hover:bg-default/60 hover:text-foreground sm:inline-flex"
          href={siteConfig.links.github}
        >
          <GithubIcon size={20} />
        </ExternalLink>
        <ExternalLink
          unstyled
          aria-label="Gitee"
          className="hidden size-9 items-center justify-center rounded-lg text-muted transition-colors hover:bg-default/60 hover:text-foreground sm:inline-flex"
          href={siteConfig.links.gitee}
        >
          <GiteeIcon className="size-5" />
        </ExternalLink>
        <LanguageSwitch />
        <ThemeSwitch />
        <Button
          className="hidden sm:flex"
          size="sm"
          variant="primary"
          onPress={handleSponsor}
        >
          <span className="flex items-center gap-1.5">
            <LuHeatIcon className="size-4" />
            {t("nav.sponsor")}
          </span>
        </Button>
        <Button
          isIconOnly
          aria-label={t("nav.sponsor")}
          className="sm:hidden"
          size="sm"
          variant="primary"
          onPress={handleSponsor}
        >
          <LuHeatIcon className="size-4" />
        </Button>
      </div>
    </div>
  );
}
