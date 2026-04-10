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
    <div className="min-h-screen bg-[radial-gradient(circle_at_top,_#dbeafe,_#f8fafc_55%)] text-ink">
      <header className="border-b border-slate-200/80 bg-white/70 backdrop-blur">
        <div className="mx-auto flex max-w-5xl items-center justify-between px-6 py-4">
          <div>
            <p className="text-xs font-semibold uppercase tracking-[0.3em] text-slate-500">
              SaleSync
            </p>
            <h1 className="text-xl font-semibold">POS + Inventory Management System</h1>
          </div>
          <div className="flex items-center gap-3">
            <div className="text-right">
              <p className="text-sm font-semibold">{user?.fullName}</p>
              <p className="text-xs text-slate-500">
                {user?.branchName ?? "No branch"} · {user?.roles.join(", ")}
              </p>
            </div>
            <button
              type="button"
              onClick={handleLogout}
              className="rounded-full border border-slate-300 px-4 py-2 text-xs font-semibold uppercase tracking-[0.2em] text-slate-700 transition hover:border-slate-900 hover:text-slate-900"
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
              `rounded-full px-4 py-2 text-sm font-semibold transition ${
                isActive ? "bg-slate-950 text-white" : "bg-white text-slate-700"
              }`
            }
          >
            Overview
          </NavLink>
          <NavLink
            to="/inventory"
            className={({ isActive }) =>
              `rounded-full px-4 py-2 text-sm font-semibold transition ${
                isActive ? "bg-slate-950 text-white" : "bg-white text-slate-700"
              }`
            }
          >
            Inventory
          </NavLink>
          <NavLink
            to="/pos"
            className={({ isActive }) =>
              `rounded-full px-4 py-2 text-sm font-semibold transition ${
                isActive ? "bg-slate-950 text-white" : "bg-white text-slate-700"
              }`
            }
          >
            POS
          </NavLink>
        </div>
      </header>
      <main className="mx-auto max-w-5xl px-6 py-10">
        <Outlet />
      </main>
    </div>
  );
}
