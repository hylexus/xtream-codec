import { useTranslation } from "react-i18next";
import { Chip } from "@heroui/react";

import { stripTraceDetails } from "../debug-utils";

import { JsonPreview } from "@/components/json-preview.tsx";
import { CodecTraceView } from "@/types";

export const RawResultPanel = ({
  trace,
  result,
}: {
  trace?: CodecTraceView;
  result?: unknown;
}) => {
  const { t } = useTranslation();

  return (
    <section className="overflow-hidden rounded-2xl border border-border/60 bg-background-secondary/50">
      <details>
        <summary className="cursor-pointer list-none border-b border-border/60 px-4 py-3 text-sm font-semibold marker:text-muted">
          {t("debug.rawResult")}
          {trace ? (
            <Chip className="ml-2" color="default" size="sm" variant="tertiary">
              {t("debug.traceCollapsed")}
            </Chip>
          ) : null}
        </summary>
        <div className="max-h-90 overflow-auto p-4">
          <div className="min-w-max rounded-xl bg-background-tertiary p-3">
            <JsonPreview
              json={stripTraceDetails((result ?? trace) as object) as object}
            />
          </div>
        </div>
      </details>
    </section>
  );
};
