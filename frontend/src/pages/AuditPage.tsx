import { useQuery } from "@tanstack/react-query";
import { FormEvent, useState } from "react";
import { getAuditLogs } from "../api/audit";
import { getBranches } from "../api/inventory";
import { useAuthStore } from "../store/auth-store";

const ALL_EVENT_TYPES = [
  "LOGIN_SUCCESS",
  "LOGIN_FAILURE",
  "LOGOUT",
  "TOKEN_REFRESHED",
  "USER_CREATED",
  "USER_UPDATED",
  "USER_DEACTIVATED",
  "BRANCH_CREATED",
  "BRANCH_UPDATED",
  "BRANCH_SETTINGS_UPDATED",
  "PRODUCT_CREATED",
  "PRODUCT_UPDATED",
  "PRODUCT_DEACTIVATED",
  "STOCK_ADJUSTED",
  "TRANSFER_CREATED",
  "TRANSFER_APPROVED",
  "PURCHASE_ORDER_CREATED",
  "TRANSACTION_COMPLETED",
  "TRANSACTION_VOIDED",
  "RETURN_PROCESSED"
];

function eventTypeBadge(eventType: string, outcome: string) {
  if (outcome === "FAILURE") {
    return "inline-block rounded-full bg-red-100 px-2 py-0.5 text-xs font-semibold text-red-700";
  }
  if (eventType.startsWith("LOGIN") || eventType === "LOGOUT" || eventType === "TOKEN_REFRESHED") {
    return "inline-block rounded-full bg-blue-100 px-2 py-0.5 text-xs font-semibold text-blue-700";
  }
  if (eventType.startsWith("USER_")) {
    return "inline-block rounded-full bg-purple-100 px-2 py-0.5 text-xs font-semibold text-purple-700";
  }
  if (eventType.startsWith("BRANCH_")) {
    return "inline-block rounded-full bg-orange-100 px-2 py-0.5 text-xs font-semibold text-orange-700";
  }
  if (
    eventType.startsWith("PRODUCT_") ||
    eventType.startsWith("STOCK_") ||
    eventType.startsWith("TRANSFER_") ||
    eventType.startsWith("PURCHASE_")
  ) {
    return "inline-block rounded-full bg-amber-100 px-2 py-0.5 text-xs font-semibold text-amber-700";
  }
  if (eventType.startsWith("TRANSACTION_") || eventType.startsWith("RETURN_")) {
    return "inline-block rounded-full bg-emerald-100 px-2 py-0.5 text-xs font-semibold text-emerald-700";
  }
  return "inline-block rounded-full bg-gray-100 px-2 py-0.5 text-xs font-semibold text-gray-600";
}

function formatDate(iso: string) {
  return new Date(iso).toLocaleString(undefined, {
    year: "numeric",
    month: "short",
    day: "numeric",
    hour: "2-digit",
    minute: "2-digit",
    second: "2-digit"
  });
}

function formatEventType(eventType: string) {
  return eventType
    .toLowerCase()
    .split("_")
    .map((w) => w.charAt(0).toUpperCase() + w.slice(1))
    .join(" ");
}

export function AuditPage() {
  const user = useAuthStore((state) => state.user);
  const activeBranchId = useAuthStore((state) => state.activeBranchId);
  const isSuperAdmin = !!user?.roles.includes("SUPER_ADMIN");

  const [eventType, setEventType] = useState("");
  const [actorUsername, setActorUsername] = useState("");
  const [from, setFrom] = useState("");
  const [to, setTo] = useState("");
  const [branchId, setBranchId] = useState<number | undefined>(
    isSuperAdmin ? undefined : (activeBranchId ?? user?.branchId ?? undefined)
  );
  const [appliedFilters, setAppliedFilters] = useState<{
    eventType?: string;
    actorUsername?: string;
    from?: string;
    to?: string;
    branchId?: number;
  }>({
    branchId: isSuperAdmin ? undefined : (activeBranchId ?? user?.branchId ?? undefined)
  });

  const branchesQuery = useQuery({
    queryKey: ["branches"],
    queryFn: getBranches,
    enabled: isSuperAdmin
  });

  const logsQuery = useQuery({
    queryKey: ["audit-logs", appliedFilters],
    queryFn: () =>
      getAuditLogs({
        ...appliedFilters,
        limit: 200
      })
  });

  function handleApplyFilters(event: FormEvent) {
    event.preventDefault();
    setAppliedFilters({
      eventType: eventType || undefined,
      actorUsername: actorUsername || undefined,
      from: from || undefined,
      to: to || undefined,
      branchId
    });
  }

  function handleClearFilters() {
    setEventType("");
    setActorUsername("");
    setFrom("");
    setTo("");
    setBranchId(isSuperAdmin ? undefined : (activeBranchId ?? user?.branchId ?? undefined));
    setAppliedFilters({
      branchId: isSuperAdmin ? undefined : (activeBranchId ?? user?.branchId ?? undefined)
    });
  }

  const logs = logsQuery.data ?? [];

  return (
    <div className="space-y-6">
      <section className="glass-panel p-8">
        <p className="metric-label">Security & Compliance</p>
        <h2 className="mt-2 text-3xl font-semibold tracking-tight">Audit Log</h2>
        <p className="mt-3 max-w-3xl text-sm leading-6 text-[rgba(47,73,112,0.8)]">
          Every login, data change, and system action is recorded here. Use filters to investigate
          specific events or track a user's activity over a time window.
        </p>
      </section>

      {/* Filters */}
      <form onSubmit={handleApplyFilters} className="glass-panel p-6">
        <h3 className="text-lg font-semibold">Filters</h3>
        <div className="mt-4 grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
          {isSuperAdmin && (
            <div className="flex flex-col gap-1">
              <label className="text-xs font-semibold uppercase tracking-[0.15em] text-[rgba(47,73,112,0.68)]">
                Branch
              </label>
              <select
                value={branchId ?? ""}
                onChange={(e) => setBranchId(e.target.value ? Number(e.target.value) : undefined)}
                className="app-select"
              >
                <option value="">All branches</option>
                {(branchesQuery.data ?? []).map((branch) => (
                  <option key={branch.id} value={branch.id}>
                    {branch.name}
                  </option>
                ))}
              </select>
            </div>
          )}

          <div className="flex flex-col gap-1">
            <label className="text-xs font-semibold uppercase tracking-[0.15em] text-[rgba(47,73,112,0.68)]">
              Event type
            </label>
            <select
              value={eventType}
              onChange={(e) => setEventType(e.target.value)}
              className="app-select"
            >
              <option value="">All events</option>
              {ALL_EVENT_TYPES.map((type) => (
                <option key={type} value={type}>
                  {formatEventType(type)}
                </option>
              ))}
            </select>
          </div>

          <div className="flex flex-col gap-1">
            <label className="text-xs font-semibold uppercase tracking-[0.15em] text-[rgba(47,73,112,0.68)]">
              Actor username
            </label>
            <input
              value={actorUsername}
              onChange={(e) => setActorUsername(e.target.value)}
              placeholder="e.g. admin"
              className="app-input"
            />
          </div>

          <div className="flex flex-col gap-1">
            <label className="text-xs font-semibold uppercase tracking-[0.15em] text-[rgba(47,73,112,0.68)]">
              From
            </label>
            <input
              type="datetime-local"
              value={from}
              onChange={(e) => setFrom(e.target.value)}
              className="app-input"
            />
          </div>

          <div className="flex flex-col gap-1">
            <label className="text-xs font-semibold uppercase tracking-[0.15em] text-[rgba(47,73,112,0.68)]">
              To
            </label>
            <input
              type="datetime-local"
              value={to}
              onChange={(e) => setTo(e.target.value)}
              className="app-input"
            />
          </div>
        </div>

        <div className="mt-4 flex gap-3">
          <button type="submit" className="btn-primary">
            Apply filters
          </button>
          <button type="button" onClick={handleClearFilters} className="btn-secondary">
            Clear
          </button>
        </div>
      </form>

      {/* Results */}
      <section className="glass-panel p-6">
        <div className="flex items-center justify-between">
          <h3 className="text-lg font-semibold">
            {logsQuery.isFetching
              ? "Loading..."
              : `${logs.length} event${logs.length !== 1 ? "s" : ""}${logs.length === 200 ? " (limit reached)" : ""}`}
          </h3>
        </div>

        {logsQuery.isError && (
          <p className="mt-4 text-sm text-red-600">Failed to load audit logs. Please try again.</p>
        )}

        <div className="mt-6 space-y-2">
          {logs.length === 0 && !logsQuery.isFetching && (
            <p className="text-sm text-[rgba(47,73,112,0.6)]">No events match the current filters.</p>
          )}

          {logs.map((log) => (
            <div key={log.id} className="glass-subtle p-4">
              <div className="flex flex-wrap items-start justify-between gap-3">
                {/* Left: event type + entity */}
                <div className="min-w-0 flex-1">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className={eventTypeBadge(log.eventType, log.outcome)}>
                      {formatEventType(log.eventType)}
                    </span>
                    {log.outcome === "FAILURE" && (
                      <span className="inline-block rounded-full bg-red-50 px-2 py-0.5 text-xs font-semibold text-red-600">
                        FAILED
                      </span>
                    )}
                    {log.entityName && (
                      <span className="text-sm font-semibold text-[rgba(47,73,112,0.9)]">
                        {log.entityName}
                      </span>
                    )}
                    {log.entityType && !log.entityName && (
                      <span className="text-sm text-[rgba(47,73,112,0.6)]">
                        {log.entityType} #{log.entityId}
                      </span>
                    )}
                  </div>

                  <div className="mt-1.5 flex flex-wrap gap-x-4 gap-y-0.5 text-xs text-[rgba(47,73,112,0.65)]">
                    <span>
                      Actor: <span className="font-medium text-[rgba(47,73,112,0.85)]">{log.actorUsername}</span>
                    </span>
                    {log.ipAddress && (
                      <span>
                        IP: <span className="font-medium">{log.ipAddress}</span>
                      </span>
                    )}
                    {log.failureReason && (
                      <span className="text-red-600">
                        Reason: {log.failureReason}
                      </span>
                    )}
                  </div>

                  {log.details && (
                    <pre className="mt-2 overflow-x-auto rounded-lg bg-[rgba(47,73,112,0.05)] px-3 py-2 text-xs text-[rgba(47,73,112,0.75)]">
                      {log.details}
                    </pre>
                  )}
                </div>

                {/* Right: timestamp */}
                <time className="shrink-0 text-xs text-[rgba(47,73,112,0.55)]">
                  {formatDate(log.createdAt)}
                </time>
              </div>
            </div>
          ))}
        </div>
      </section>
    </div>
  );
}
