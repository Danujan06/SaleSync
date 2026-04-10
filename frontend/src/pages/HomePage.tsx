import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { useAuthStore } from "../store/auth-store";
import { getHealth } from "../api/health";

export function HomePage() {
  const user = useAuthStore((state) => state.user);
  const { data, isLoading, isError, refetch } = useQuery({
    queryKey: ["health"],
    queryFn: getHealth
  });

  return (
    <section className="grid gap-6 md:grid-cols-[1.2fr_0.8fr]">
      <div className="rounded-3xl border border-slate-200 bg-white p-8 shadow-sm">
        <p className="text-sm font-medium uppercase tracking-[0.25em] text-accent">Authenticated Shell</p>
        <h2 className="mt-3 text-3xl font-semibold tracking-tight">
          JWT auth, session refresh, and role-aware access are now in place.
        </h2>
        <p className="mt-4 max-w-2xl text-base leading-7 text-slate-600">
          This dashboard is protected behind login. The current user session is stored in the
          auth store, API requests carry the bearer token automatically, and the refresh token
          flow is ready for expired access tokens.
        </p>
        {user && (
          <div className="mt-6 rounded-3xl bg-slate-50 p-6">
            <p className="text-sm font-semibold text-slate-700">Signed in as</p>
            <p className="mt-2 text-2xl font-semibold">{user.fullName}</p>
            <p className="mt-1 text-sm text-slate-600">
              {user.username} · {user.email ?? "No email"} · {user.branchName ?? "No branch assigned"}
            </p>
            <div className="mt-4 flex flex-wrap gap-2">
              {user.roles.map((role) => (
                <span
                  key={role}
                  className="rounded-full bg-slate-900 px-3 py-1 text-xs font-semibold uppercase tracking-[0.15em] text-white"
                >
                  {role}
                </span>
              ))}
            </div>
            <div className="mt-6">
              <div className="flex flex-wrap gap-3">
                <Link
                  to="/inventory"
                  className="inline-flex rounded-full bg-slate-950 px-4 py-2 text-sm font-semibold text-white"
                >
                  Open Inventory Workspace
                </Link>
                <Link
                  to="/pos"
                  className="inline-flex rounded-full border border-slate-300 px-4 py-2 text-sm font-semibold text-slate-800"
                >
                  Open POS Workspace
                </Link>
              </div>
            </div>
          </div>
        )}
      </div>

      <div className="rounded-3xl border border-slate-200 bg-slate-950 p-8 text-white shadow-sm">
        <div className="flex items-center justify-between">
          <h3 className="text-lg font-semibold">API Health</h3>
          <button
            type="button"
            onClick={() => refetch()}
            className="rounded-full border border-white/20 px-3 py-1 text-sm transition hover:bg-white/10"
          >
            Refresh
          </button>
        </div>

        <div className="mt-6 rounded-2xl bg-white/5 p-5">
          {isLoading && <p className="text-sm text-slate-300">Checking backend...</p>}
          {isError && (
            <p className="text-sm text-rose-300">
              Backend unreachable. Start the Spring Boot app on port 8080.
            </p>
          )}
          {data && (
            <div className="space-y-3 text-sm">
              <div className="flex items-center justify-between">
                <span className="text-slate-400">Status</span>
                <span className="font-medium text-emerald-300">{data.status}</span>
              </div>
              <div className="flex items-center justify-between">
                <span className="text-slate-400">Service</span>
                <span className="font-medium">{data.service}</span>
              </div>
              <div className="flex items-center justify-between gap-4">
                <span className="text-slate-400">Timestamp</span>
                <span className="text-right font-medium">{data.timestamp}</span>
              </div>
            </div>
          )}
        </div>
      </div>
    </section>
  );
}
