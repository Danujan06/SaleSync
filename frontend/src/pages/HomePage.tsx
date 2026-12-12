import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { useAuthStore } from "../store/auth-store";
import { getHealth } from "../api/health";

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

export function HomePage() {
  const user = useAuthStore((state) => state.user);
  const { data, isLoading, isError, refetch } = useQuery({
    queryKey: ["health"],
    queryFn: getHealth
  });

  return (
    <section className="grid gap-6 md:grid-cols-[1.2fr_0.8fr]">
      <div className="glass-panel p-8">
        <p className="metric-label">Daily Operations</p>
        <h2 className="mt-3 text-3xl font-semibold tracking-tight">
          Your store dashboard is ready.
        </h2>
        <p className="mt-4 max-w-2xl text-base leading-7 text-[rgba(47,73,112,0.8)]">
          Use this space to manage stock, handle sales, and review business performance with the
          tools available for your role.
        </p>
        {user && (
          <div className="glass-subtle mt-6 p-6">
            <p className="text-sm font-semibold text-cocoa">Current user</p>
            <p className="mt-2 text-2xl font-semibold">{user.fullName}</p>
            <p className="mt-1 text-sm text-[rgba(47,73,112,0.76)]">
              {user.branchName ?? "Branch not assigned"} · {user.email ?? "No email on file"}
            </p>
            <div className="mt-4 flex flex-wrap gap-2">
              {user.roles.map((role) => (
                <span key={role} className="tag-warm">
                  {formatRoleLabel(role)}
                </span>
              ))}
            </div>
            <div className="mt-6">
              <div className="flex flex-wrap gap-3">
                <Link
                  to="/inventory"
                  className="btn-primary inline-flex rounded-full px-4 py-2"
                >
                  Open Stock Center
                </Link>
                <Link
                  to="/pos"
                  className="btn-secondary inline-flex rounded-full px-4 py-2"
                >
                  Open Checkout
                </Link>
              </div>
            </div>
          </div>
        )}
      </div>

      <div className="glass-panel-strong p-8">
        <div className="flex items-center justify-between">
          <h3 className="text-lg font-semibold">System Status</h3>
          <button
            type="button"
            onClick={() => refetch()}
            className="rounded-full border border-white/20 px-3 py-1 text-sm transition hover:bg-white/10"
          >
            Refresh
          </button>
        </div>

        <div className="mt-6 rounded-2xl border border-white/10 bg-[rgba(255,255,255,0.08)] p-5 backdrop-blur">
          {isLoading && <p className="text-sm text-[rgba(232,240,255,0.82)]">Checking system status...</p>}
          {isError && (
            <p className="text-sm text-[rgb(255,203,214)]">
              We couldn't reach the service right now. Please make sure the server is running.
            </p>
          )}
          {data && (
            <div className="space-y-3 text-sm">
              <div className="flex items-center justify-between">
                <span className="text-[rgba(223,233,255,0.68)]">Status</span>
                <span className="font-medium text-[rgb(183,208,255)]">{data.status}</span>
              </div>
              <div className="flex items-center justify-between">
                <span className="text-[rgba(223,233,255,0.68)]">Service</span>
                <span className="font-medium">{data.service}</span>
              </div>
              <div className="flex items-center justify-between gap-4">
                <span className="text-[rgba(223,233,255,0.68)]">Last updated</span>
                <span className="text-right font-medium">{data.timestamp}</span>
              </div>
            </div>
          )}
        </div>
      </div>
    </section>
  );
}
