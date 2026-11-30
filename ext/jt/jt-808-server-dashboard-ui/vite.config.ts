import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
import tsconfigPaths from "vite-tsconfig-paths";
import { visualizer } from "rollup-plugin-visualizer";
import tailwindcss from "@tailwindcss/vite";

import { frontendNotices } from "../../../build-script/license/frontend-notices.mjs";

// https://vite.dev/config/
export default defineConfig({
  plugins: [
    react(),
    tsconfigPaths(),
    visualizer(),
    tailwindcss(),
    frontendNotices(),
  ],
  base: process.env.VITE_BASE_PATH || "/dashboard-ui/",
  server: {
    proxy: {
      "/dashboard-api/jt808": {
        target: "http://localhost:8888",
        changeOrigin: true,
        rewrite: (path) =>
          path.replace(/^\/dashboard-api\/jt808/, "/dashboard-api/jt808/v1"),
      },
    },
  },
  build: {
    chunkSizeWarningLimit: 600,
    rollupOptions: {
      output: {
        manualChunks(id) {
          if (
            /\/node_modules\/(i18next|react-i18next)\//.test(id) ||
            /\/src\/i18n\/locales\/[^/]+\.json$/.test(id)
          ) {
            return "i18n";
          }
          if (
            /\/node_modules\/(react|react-dom|react-router|react-router-dom)\//.test(
              id,
            )
          ) {
            return "react-vendor";
          }
        },
      },
    },
  },
});
