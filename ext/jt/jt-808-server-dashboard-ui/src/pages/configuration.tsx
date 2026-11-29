import { useRouteLoaderData } from "react-router-dom";

import { JsonPreview } from "@/components/json-preview.tsx";
import { PageSection } from "@/components/page-header.tsx";
import {
  DashboardCard,
  DashboardCardBody,
} from "@/components/ui/dashboard-card.tsx";
import { ServerInfo } from "@/types";

export const ConfigurationPage = () => {
  const { config } = useRouteLoaderData("root") as { config: ServerInfo };

  return (
    <PageSection>
      <DashboardCard className="h-auto! min-w-0 p-3 sm:p-4">
        <DashboardCardBody flush className="min-w-0">
          <div className="overflow-x-auto rounded-lg bg-background p-2">
            <JsonPreview json={config.jt808ServerConfig} />
          </div>
        </DashboardCardBody>
      </DashboardCard>
    </PageSection>
  );
};
