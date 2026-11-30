import React from "react";
import ReactDOM from "react-dom/client";

import App from "./App.tsx";

import { LocaleProvider } from "@/i18n/locale-provider.tsx";
import "@/styles/globals.css";

ReactDOM.createRoot(document.getElementById("root")!).render(
  <React.StrictMode>
    <LocaleProvider>
      <App />
    </LocaleProvider>
  </React.StrictMode>,
);
