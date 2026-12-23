import { createBrowserRouter, RouterProvider } from "react-router-dom";

import { LoadingPanel } from "@/components/ui/loading-panel.tsx";
import { DashboardLayout } from "@/layouts/dashboard.tsx";
import { loader as rootLoader } from "@/routes/root.tsx";
import { dashboardPaths } from "@/config/site.ts";
import { RouteErrorPage } from "@/pages/route-error.tsx";

const loadDashboard = () =>
  import("@/pages/dashboard.tsx").then(({ DashboardPage }) => ({
    Component: DashboardPage,
  }));

const router = createBrowserRouter(
  [
    {
      path: "/",
      id: "root",
      element: <DashboardLayout />,
      hydrateFallbackElement: <LoadingPanel />,
      errorElement: <RouteErrorPage />,
      loader: rootLoader,
      children: [
        {
          index: true,
          lazy: loadDashboard,
        },
        {
          path: "dashboard",
          lazy: loadDashboard,
        },
        {
          path: dashboardPaths.instructionSessions,
          lazy: () =>
            import("@/pages/instruction.tsx").then(({ InstructionPage }) => ({
              Component: InstructionPage,
            })),
        },
        {
          path: dashboardPaths.attachmentSessions,
          lazy: () =>
            import("@/pages/attachment.tsx").then(({ AttachmentPage }) => ({
              Component: AttachmentPage,
            })),
        },
        {
          path: "debug",
          lazy: () =>
            import("@/pages/debug.tsx").then(({ DebugPage }) => ({
              Component: DebugPage,
            })),
        },
        {
          path: dashboardPaths.requestMappings,
          lazy: () =>
            import("@/pages/mappings.tsx").then(({ MappingsPage }) => ({
              Component: MappingsPage,
            })),
        },
        {
          path: dashboardPaths.threadDumps,
          lazy: () =>
            import("@/pages/dump.tsx").then(({ DumpPage }) => ({
              Component: DumpPage,
            })),
        },
        {
          path: dashboardPaths.schedulers,
          lazy: () =>
            import("@/pages/threads.tsx").then(({ ThreadsPage }) => ({
              Component: ThreadsPage,
            })),
        },
        {
          path: dashboardPaths.subscribers,
          lazy: () =>
            import("@/pages/subscriber.tsx").then(({ SubscribePage }) => ({
              Component: SubscribePage,
            })),
        },
        {
          path: "configuration",
          lazy: () =>
            import("@/pages/configuration.tsx").then(
              ({ ConfigurationPage }) => ({
                Component: ConfigurationPage,
              }),
            ),
        },
        {
          path: "bean-metadata",
          lazy: () =>
            import("@/pages/bean-metadata.tsx").then(
              ({ BeanMetadataPage }) => ({
                Component: BeanMetadataPage,
              }),
            ),
        },
        {
          path: "codec-metadata",
          lazy: () =>
            import("@/pages/codec-metadata.tsx").then(
              ({ CodecMetadataPage }) => ({
                Component: CodecMetadataPage,
              }),
            ),
        },
      ],
    },
    {
      path: "*",
      element: null,
      errorElement: <RouteErrorPage />,
      loader: () => {
        throw new Response(null, { status: 404, statusText: "Not Found" });
      },
    },
  ],
  { basename: import.meta.env.BASE_URL },
);

function App() {
  return <RouterProvider router={router} />;
}

export default App;
