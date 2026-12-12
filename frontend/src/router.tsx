import { createBrowserRouter } from "react-router-dom";
import { AppShell } from "./components/AppShell";
import { ProtectedRoute } from "./components/ProtectedRoute";
import { PublicOnlyRoute } from "./components/PublicOnlyRoute";
import { AuditPage } from "./pages/AuditPage";
import { FeatureFlagsPage } from "./pages/FeatureFlagsPage";
import { BranchesPage } from "./pages/BranchesPage";
import { HomePage } from "./pages/HomePage";
import { InventoryPage } from "./pages/InventoryPage";
import { LoginPage } from "./pages/LoginPage";
import { PosPage } from "./pages/PosPage";
import { ReportsPage } from "./pages/ReportsPage";

export const router = createBrowserRouter([
  {
    element: <PublicOnlyRoute />,
    children: [
      {
        path: "/login",
        element: <LoginPage />
      }
    ]
  },
  {
    element: <ProtectedRoute />,
    children: [
      {
        path: "/",
        element: <AppShell />,
        children: [
          {
            index: true,
            element: <HomePage />
          },
          {
            path: "inventory",
            element: <InventoryPage />
          },
          {
            path: "pos",
            element: <PosPage />
          },
          {
            path: "reports",
            element: <ReportsPage />
          },
          {
            path: "branches",
            element: <BranchesPage />
          },
          {
            path: "audit",
            element: <AuditPage />
          },
          {
            path: "feature-flags",
            element: <FeatureFlagsPage />
          }
        ]
      }
    ]
  }
]);
