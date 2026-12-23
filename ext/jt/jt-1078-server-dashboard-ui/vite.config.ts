import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
import { visualizer } from "rollup-plugin-visualizer";
import tailwindcss from "@tailwindcss/vite";
import { frontendNotices } from "../../../build-script/license/frontend-notices.mjs";

// https://vite.dev/config/
export default defineConfig({
  plugins: [react(), visualizer(), tailwindcss(), frontendNotices()],
  resolve: { tsconfigPaths: true },
  base: process.env.VITE_BASE_PATH || "/dashboard-ui/",
  server: {
    proxy: {
      "/dashboard-api/jt1078": {
        target: "http://localhost:9999",
        changeOrigin: true,
        rewrite: (path) =>
          path.replace(/^\/dashboard-api\/jt1078/, "/dashboard-api/jt1078/v1"),
      },
    },
  },
  build: {
    chunkSizeWarningLimit: 600,
    rolldownOptions: {
      output: {
        codeSplitting: {
          groups: [{ name: "heroui", test: /@heroui\/react/ }],
        },
      },
    },
  },
});
