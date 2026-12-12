import { useQuery } from "@tanstack/react-query";
import { useEffect } from "react";
import { NavLink, Outlet } from "react-router-dom";
import { getBranches } from "../api/inventory";
import { logout } from "../api/auth";
import { getFeatureFlags } from "../api/featureFlags";
import { useAuthStore } from "../store/auth-store";

function formatRoleLabel(role: string) {
  switch (role) {
    case "SUPER_ADMIN":
      return "System Admin";
    case "BRANCH_MANAGER":
      return "Branch Manager";
    case "INVENTORY_STAFF":
      return "Inventory Staff";
    case "CASHIER":
      return "Cashier";
    default:
      return role
        .toLowerCase()
        .split("_")
        .map((part) => part.charAt(0).toUpperCase() + part.slice(1))
        .join(" ");
  }
}

export function AppShell() {
  const user = useAuthStore((state) => state.user);
  const refreshToken = useAuthStore((state) => state.refreshToken);
  const clearSession = useAuthStore((state) => state.clearSession);
  const activeBranchId = useAuthStore((state) => state.activeBranchId);
  const setActiveBranch = useAuthStore((state) => state.setActiveBranch);
  const isSuperAdmin = !!user?.roles.includes("SUPER_ADMIN");
  const canManageBranches = !!user?.roles.some((role) => ["SUPER_ADMIN", "BRANCH_MANAGER"].includes(role));
  const branchId = activeBranchId ?? user?.branchId ?? null;

  const branchesQuery = useQuery({
    queryKey: ["branches"],
    queryFn: getBranches,
    enabled: isSuperAdmin
  });

  // Prefetch feature flags so useFeatureFlag() reads from a warm cache on every page
  useQuery({
    queryKey: ["feature-flags", branchId],
    queryFn: () => getFeatureFlags(branchId),
    staleTime: 5 * 60 * 1000,
    enabled: !!user
  });

  const activeBranchName = branchesQuery.data?.find((branch) => branch.id === activeBranchId)?.name ?? user?.branchName;

  useEffect(() => {
    if (isSuperAdmin && !activeBranchId && branchesQuery.data?.length) {
      setActiveBranch(branchesQuery.data[0].id);
    }
  }, [activeBranchId, branchesQuery.data, isSuperAdmin, setActiveBranch]);

  async function handleLogout() {
    try {
      if (refreshToken) {
        await logout(refreshToken);
      }
    } finally {
      clearSession();
    }
  }

  return (
    <div className="min-h-screen text-ink">
      <div className="pointer-events-none fixed inset-0 bg-[radial-gradient(circle_at_top_left,rgba(255,255,255,0.55),transparent_28%),radial-gradient(circle_at_bottom_right,rgba(79,124,255,0.12),transparent_22%)]" />
      <header className="sticky top-0 z-10 border-b border-white/20 bg-[rgba(247,250,255,0.34)] backdrop-blur-xl">
        <div className="mx-auto flex max-w-[1600px] flex-wrap items-center justify-between gap-4 px-4 py-4 sm:px-6 xl:px-8">
          <div>
            <p className="text-xs font-semibold uppercase tracking-[0.3em] text-[rgba(47,73,112,0.68)]">
              SaleSync
            </p>
            <h1 className="text-xl font-semibold">Store Operations Dashboard</h1>
          </div>
          <div className="flex flex-wrap items-center justify-end gap-3">
            <div className="text-right">
              <p className="text-sm font-semibold">{user?.fullName}</p>
              <p className="text-xs text-[rgba(47,73,112,0.68)]">
                {activeBranchName ?? "Branch not assigned"} · {user?.roles.map(formatRoleLabel).join(", ")}
              </p>
            </div>
            {isSuperAdmin && (
              <label className="flex items-center gap-2 text-xs text-[rgba(47,73,112,0.68)]">
                <span className="font-semibold uppercase tracking-[0.2em]">Branch</span>
                <select
                  value={activeBranchId ?? ""}
                  onChange={(event) => setActiveBranch(event.target.value ? Number(event.target.value) : null)}
                  className="app-select min-w-[12rem] py-2"
                >
                  {(branchesQuery.data ?? []).map((branch) => (
                    <option key={branch.id} value={branch.id}>
                      {branch.name}
                    </option>
                  ))}
                </select>
              </label>
            )}
            <button
              type="button"
              onClick={handleLogout}
              className="shell-chip text-xs uppercase tracking-[0.2em]"
            >
              Sign Out
            </button>
          </div>
        </div>
        <div className="mx-auto flex max-w-[1600px] flex-wrap gap-3 px-4 pb-4 sm:px-6 xl:px-8">
          <NavLink
            to="/"
            end
            className={({ isActive }) =>
              `${
                isActive ? "shell-chip-active" : "shell-chip"
              }`
            }
          >
            Home
          </NavLink>
          <NavLink
            to="/inventory"
            className={({ isActive }) =>
              `${
                isActive ? "shell-chip-active" : "shell-chip"
              }`
            }
          >
            Inventory
          </NavLink>
          <NavLink
            to="/pos"
            className={({ isActive }) =>
              `${
                isActive ? "shell-chip-active" : "shell-chip"
              }`
            }
          >
            Checkout
          </NavLink>
          <NavLink
            to="/reports"
            className={({ isActive }) =>
              `${
                isActive ? "shell-chip-active" : "shell-chip"
              }`
            }
          >
            Reports
          </NavLink>
          {canManageBranches && (
            <NavLink
              to="/branches"
              className={({ isActive }) =>
                `${
                  isActive ? "shell-chip-active" : "shell-chip"
                }`
              }
            >
              Branches
            </NavLink>
          )}
          {canManageBranches && (
            <NavLink
              to="/audit"
              className={({ isActive }) =>
                `${
                  isActive ? "shell-chip-active" : "shell-chip"
                }`
              }
            >
              Audit
            </NavLink>
          )}
          {canManageBranches && (
            <NavLink
              to="/feature-flags"
              className={({ isActive }) =>
                `${
                  isActive ? "shell-chip-active" : "shell-chip"
                }`
              }
            >
              Flags
            </NavLink>
          )}
        </div>
      </header>
      <main className="relative mx-auto max-w-[1600px] px-4 py-8 sm:px-6 xl:px-8">
        <Outlet />
      </main>
    </div>
  );
}
