import { NavLink, Outlet } from "react-router-dom";
import { logout } from "../api/auth";
import { useAuthStore } from "../store/auth-store";

export function AppShell() {
  const user = useAuthStore((state) => state.user);
  const refreshToken = useAuthStore((state) => state.refreshToken);
  const clearSession = useAuthStore((state) => state.clearSession);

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
        <div className="mx-auto flex max-w-5xl items-center justify-between px-6 py-4">
          <div>
            <p className="text-xs font-semibold uppercase tracking-[0.3em] text-[rgba(47,73,112,0.68)]">
              SaleSync
            </p>
            <h1 className="text-xl font-semibold">POS + Inventory Management System</h1>
          </div>
          <div className="flex items-center gap-3">
            <div className="text-right">
              <p className="text-sm font-semibold">{user?.fullName}</p>
              <p className="text-xs text-[rgba(47,73,112,0.68)]">
                {user?.branchName ?? "No branch"} · {user?.roles.join(", ")}
              </p>
            </div>
            <button
              type="button"
              onClick={handleLogout}
              className="shell-chip text-xs uppercase tracking-[0.2em]"
            >
              Logout
            </button>
          </div>
        </div>
        <div className="mx-auto flex max-w-5xl gap-3 px-6 pb-4">
          <NavLink
            to="/"
            end
            className={({ isActive }) =>
              `${
                isActive ? "shell-chip-active" : "shell-chip"
              }`
            }
          >
            Overview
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
            POS
          </NavLink>
        </div>
      </header>
      <main className="relative mx-auto max-w-5xl px-6 py-10">
        <Outlet />
      </main>
    </div>
  );
}
