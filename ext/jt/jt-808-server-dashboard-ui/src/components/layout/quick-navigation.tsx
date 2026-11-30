import { useTranslation } from "react-i18next";
import {
  Autocomplete,
  Button,
  ListBox,
  Modal,
  SearchField,
} from "@heroui/react";
import { ArrowUpRight, Search } from "lucide-react";
import { useCallback, useEffect, useState } from "react";
import { useNavigate, useRouteLoaderData } from "react-router-dom";

import { getDashboardNavigation } from "@/config/site.ts";
import { ServerInfo } from "@/types";

export function QuickNavigation({ onNavigate }: { onNavigate: () => void }) {
  const { t } = useTranslation();
  const [isOpen, setIsOpen] = useState(false);
  const navigate = useNavigate();
  const { config } = useRouteLoaderData("root") as { config: ServerInfo };
  const focusSearch = useCallback((input: HTMLInputElement | null) => {
    input?.focus({ preventScroll: true });
  }, []);
  const pages = getDashboardNavigation(config.jt808ServerConfig).flatMap(
    ({ items }) => items.map((item) => ({ ...item, name: t(item.name) })),
  );
  const searchText = new Map(
    pages.map(({ href, name, keywords }) => [
      href,
      [name, href, keywords ? t(keywords) : ""].join(" ").toLowerCase(),
    ]),
  );

  useEffect(() => {
    const openFromKeyboard = (event: KeyboardEvent) => {
      if (
        event.defaultPrevented ||
        event.isComposing ||
        event.altKey ||
        event.shiftKey ||
        !(event.metaKey || event.ctrlKey) ||
        event.key.toLowerCase() !== "k"
      ) {
        return;
      }

      event.preventDefault();
      setIsOpen(true);
    };

    window.addEventListener("keydown", openFromKeyboard);

    return () => window.removeEventListener("keydown", openFromKeyboard);
  }, []);

  return (
    <Modal isOpen={isOpen} onOpenChange={setIsOpen}>
      <Button
        isIconOnly
        aria-keyshortcuts="Meta+K Control+K"
        aria-label={t("nav.quick")}
        className="shrink-0"
        size="sm"
        variant="ghost"
      >
        <Search
          aria-hidden="true"
          className="size-[1.125rem] text-muted"
          strokeWidth={1.75}
        />
      </Button>
      <Modal.Backdrop>
        <Modal.Container placement="top" scroll="inside">
          <Modal.Dialog className="max-w-lg gap-3 border border-separator p-4 sm:mt-16 sm:p-5">
            <Modal.Heading className="pr-8 text-base font-semibold">
              {t("nav.quick")}
            </Modal.Heading>
            <Autocomplete.Filter
              filter={(_name, inputValue, node) => {
                const text = searchText.get(String(node.key)) ?? "";

                return inputValue
                  .trim()
                  .toLowerCase()
                  .split(/\s+/)
                  .every((word) => text.includes(word));
              }}
            >
              <SearchField
                fullWidth
                aria-label={t("nav.jump")}
                className="shrink-0"
                variant="secondary"
                onKeyDown={(event) => {
                  if (
                    event.key === "Escape" &&
                    !event.nativeEvent.isComposing
                  ) {
                    setIsOpen(false);
                  } else {
                    event.continuePropagation();
                  }
                }}
              >
                <SearchField.Group>
                  <SearchField.SearchIcon />
                  <SearchField.Input
                    ref={focusSearch}
                    placeholder={t("nav.jumpPlaceholder")}
                  />
                </SearchField.Group>
              </SearchField>
              <ListBox
                aria-label={t("nav.availablePages")}
                className="min-h-0 overflow-y-auto"
                items={pages}
                renderEmptyState={() => (
                  <p className="px-2 py-4 text-center text-sm text-muted">
                    {t("nav.noMatch")}
                  </p>
                )}
              >
                {({ href, name, icon: Icon }) => (
                  <ListBox.Item
                    className="gap-2.5 rounded-lg px-3 py-2"
                    id={href}
                    textValue={name}
                    onAction={() => {
                      setIsOpen(false);
                      onNavigate();
                      navigate(href);
                    }}
                  >
                    <Icon aria-hidden="true" className="size-4 text-muted" />
                    <span className="min-w-0 flex-1 truncate">{name}</span>
                    <ArrowUpRight
                      aria-hidden="true"
                      className="size-3.5 shrink-0 text-muted"
                    />
                  </ListBox.Item>
                )}
              </ListBox>
            </Autocomplete.Filter>
            <Modal.CloseTrigger aria-label={t("nav.closeQuick")} />
          </Modal.Dialog>
        </Modal.Container>
      </Modal.Backdrop>
    </Modal>
  );
}
