import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import {
  getFeatureFlags,
  removeBranchOverride,
  setBranchOverride,
  updateGlobalFlag
} from "../api/featureFlags";
import { getBranches } from "../api/inventory";
import { useAuthStore } from "../store/auth-store";
import type { FeatureFlag, FeatureFlagKey } from "../types/featureFlags";

// ─────────────────────────────────────────────────────────────────────────────
// Helpers
// ─────────────────────────────────────────────────────────────────────────────

function formatKey(key: string) {
  return key
    .toLowerCase()
    .split("_")
    .map((w) => w.charAt(0).toUpperCase() + w.slice(1))
    .join(" ");
}

function groupLabel(key: string) {
  if (key.startsWith("POS_")) return "Point of Sale";
  if (key.startsWith("INVENTORY_")) return "Inventory";
  if (key.startsWith("REPORTS_")) return "Reports";
  return "General";
}

// ─────────────────────────────────────────────────────────────────────────────
// Sub-components
// ─────────────────────────────────────────────────────────────────────────────

function Toggle({
  enabled,
  onChange,
  disabled = false,
  size = "md"
}: {
  enabled: boolean;
  onChange: (next: boolean) => void;
  disabled?: boolean;
  size?: "sm" | "md";
}) {
  const w = size === "sm" ? "w-8 h-4" : "w-11 h-6";
  const dot = size === "sm" ? "w-3 h-3" : "w-4 h-4";
  const translate = size === "sm"
    ? (enabled ? "translate-x-4" : "translate-x-0.5")
    : (enabled ? "translate-x-6" : "translate-x-1");

  return (
    <button
      type="button"
      role="switch"
      aria-checked={enabled}
      disabled={disabled}
      onClick={() => onChange(!enabled)}
      className={`relative inline-flex shrink-0 cursor-pointer items-center rounded-full transition-colors duration-200 focus:outline-none ${w} ${
        enabled ? "bg-[rgba(79,124,255,0.85)]" : "bg-[rgba(47,73,112,0.18)]"
      } ${disabled ? "cursor-not-allowed opacity-50" : ""}`}
    >
      <span
        className={`inline-block rounded-full bg-white shadow transition-transform duration-200 ${dot} ${translate}`}
      />
    </button>
  );
}

function FlagCard({
  flag,
  isSuperAdmin,
  branchId,
  branchName,
  allBranches,
  onGlobalToggle,
  onOverrideToggle,
  onOverrideRemove,
  isMutating
}: {
  flag: FeatureFlag;
  isSuperAdmin: boolean;
  branchId: number | null | undefined;
  branchName: string | undefined;
  allBranches: Array<{ id: number; name: string }>;
  onGlobalToggle: (key: FeatureFlagKey, enabled: boolean) => void;
  onOverrideToggle: (key: FeatureFlagKey, branchId: number, enabled: boolean) => void;
  onOverrideRemove: (key: FeatureFlagKey, branchId: number) => void;
  isMutating: boolean;
}) {
  const [expanded, setExpanded] = useState(false);
  const hasOverride = flag.branchOverride !== null;

  return (
    <div className="glass-subtle overflow-hidden">
      {/* Main row */}
      <div className="flex items-center gap-4 p-4">
        {/* Effective status dot */}
        <span
          className={`mt-0.5 h-2.5 w-2.5 shrink-0 rounded-full ${
            flag.resolvedEnabled ? "bg-emerald-400" : "bg-[rgba(47,73,112,0.2)]"
          }`}
        />

        {/* Label */}
        <div className="min-w-0 flex-1">
          <p className="font-semibold">{formatKey(flag.key)}</p>
          <p className="mt-0.5 text-xs text-[rgba(47,73,112,0.6)]">{flag.description}</p>
          {hasOverride && (
            <p className="mt-1 text-xs text-amber-600">
              Branch override: {flag.branchOverride ? "enabled" : "disabled"}
            </p>
          )}
        </div>

        {/* Global toggle — SUPER_ADMIN only */}
        {isSuperAdmin && (
          <div className="flex flex-col items-center gap-1">
            <span className="text-[10px] font-semibold uppercase tracking-[0.15em] text-[rgba(47,73,112,0.5)]">
              Global
            </span>
            <Toggle
              enabled={flag.globalEnabled}
              onChange={(next) => onGlobalToggle(flag.key, next)}
              disabled={isMutating}
            />
          </div>
        )}

        {/* Branch override toggle */}
        {branchId != null && (
          <div className="flex flex-col items-center gap-1">
            <span className="text-[10px] font-semibold uppercase tracking-[0.15em] text-[rgba(47,73,112,0.5)]">
              {branchName ?? "Branch"}
            </span>
            <Toggle
              enabled={flag.resolvedEnabled}
              onChange={(next) => onOverrideToggle(flag.key, branchId, next)}
              disabled={isMutating}
            />
          </div>
        )}

        {/* Remove override button */}
        {branchId != null && hasOverride && (
          <button
            type="button"
            onClick={() => onOverrideRemove(flag.key, branchId)}
            disabled={isMutating}
            title="Reset to global value"
            className="text-xs text-[rgba(47,73,112,0.45)] transition hover:text-[rgba(47,73,112,0.8)] disabled:opacity-40"
          >
            Reset
          </button>
        )}

        {/* Expand for branch overrides list (SUPER_ADMIN) */}
        {isSuperAdmin && (
          <button
            type="button"
            onClick={() => setExpanded((x) => !x)}
            className="text-xs text-[rgba(47,73,112,0.45)] transition hover:text-[rgba(47,73,112,0.8)]"
          >
            {expanded ? "▲" : "▼"}
          </button>
        )}
      </div>

      {/* Branch overrides detail panel — SUPER_ADMIN only */}
      {isSuperAdmin && expanded && (
        <div className="border-t border-[rgba(47,73,112,0.08)] bg-[rgba(247,250,255,0.5)] px-4 pb-4 pt-3">
          <p className="mb-3 text-xs font-semibold uppercase tracking-[0.15em] text-[rgba(47,73,112,0.55)]">
            Branch overrides
          </p>

          {allBranches.length === 0 && (
            <p className="text-xs text-[rgba(47,73,112,0.5)]">No branches defined.</p>
          )}

          <div className="space-y-2">
            {allBranches.map((branch) => {
              const existing = flag.branchOverrides.find((o) => o.branchId === branch.id);
              return (
                <div key={branch.id} className="flex items-center gap-3">
                  <span className="min-w-0 flex-1 text-sm">{branch.name}</span>

                  {existing ? (
                    <>
                      <Toggle
                        size="sm"
                        enabled={existing.enabled}
                        onChange={(next) => onOverrideToggle(flag.key, branch.id, next)}
                        disabled={isMutating}
                      />
                      <span className="w-16 text-xs text-[rgba(47,73,112,0.5)]">
                        {existing.enabled ? "Enabled" : "Disabled"}
                      </span>
                      <button
                        type="button"
                        onClick={() => onOverrideRemove(flag.key, branch.id)}
                        disabled={isMutating}
                        className="text-xs text-[rgba(47,73,112,0.4)] hover:text-[rgba(47,73,112,0.75)]"
                      >
                        Remove
                      </button>
                    </>
                  ) : (
                    <>
                      <span className="w-16 text-xs text-[rgba(47,73,112,0.35)]">Inheriting</span>
                      <button
                        type="button"
                        onClick={() => onOverrideToggle(flag.key, branch.id, !flag.globalEnabled)}
                        disabled={isMutating}
                        className="text-xs text-[rgba(79,124,255,0.7)] hover:text-[rgba(79,124,255,1)]"
                      >
                        Add override
                      </button>
                    </>
                  )}
                </div>
              );
            })}
          </div>
        </div>
      )}
    </div>
  );
}

// ─────────────────────────────────────────────────────────────────────────────
// Page
// ─────────────────────────────────────────────────────────────────────────────

export function FeatureFlagsPage() {
  const queryClient = useQueryClient();
  const user = useAuthStore((s) => s.user);
  const activeBranchId = useAuthStore((s) => s.activeBranchId);
  const isSuperAdmin = !!user?.roles.includes("SUPER_ADMIN");
  const branchId = activeBranchId ?? user?.branchId ?? null;

  const branchesQuery = useQuery({
    queryKey: ["branches"],
    queryFn: getBranches,
    enabled: isSuperAdmin
  });

  const flagsQuery = useQuery({
    queryKey: ["feature-flags", branchId],
    queryFn: () => getFeatureFlags(branchId),
    staleTime: 5 * 60 * 1000
  });

  const invalidate = () =>
    queryClient.invalidateQueries({ queryKey: ["feature-flags"] });

  const globalMutation = useMutation({
    mutationFn: ({ key, enabled }: { key: FeatureFlagKey; enabled: boolean }) =>
      updateGlobalFlag(key, enabled),
    onSuccess: invalidate
  });

  const overrideMutation = useMutation({
    mutationFn: ({
      key,
      targetBranchId,
      enabled
    }: {
      key: FeatureFlagKey;
      targetBranchId: number;
      enabled: boolean;
    }) => setBranchOverride(key, targetBranchId, enabled),
    onSuccess: invalidate
  });

  const removeMutation = useMutation({
    mutationFn: ({ key, targetBranchId }: { key: FeatureFlagKey; targetBranchId: number }) =>
      removeBranchOverride(key, targetBranchId),
    onSuccess: invalidate
  });

  const isMutating =
    globalMutation.isPending || overrideMutation.isPending || removeMutation.isPending;

  const flags = flagsQuery.data ?? [];
  const branches = branchesQuery.data ?? [];

  // Group flags by their functional area
  const groups = flags.reduce<Record<string, FeatureFlag[]>>((acc, flag) => {
    const label = groupLabel(flag.key);
    (acc[label] ??= []).push(flag);
    return acc;
  }, {});

  const activeBranchName =
    branches.find((b) => b.id === branchId)?.name ?? user?.branchName;

  return (
    <div className="space-y-6">
      {/* Header */}
      <section className="glass-panel p-8">
        <p className="metric-label">Configuration</p>
        <h2 className="mt-2 text-3xl font-semibold tracking-tight">Feature Flags</h2>
        <p className="mt-3 max-w-3xl text-sm leading-6 text-[rgba(47,73,112,0.8)]">
          Enable or disable features at the global level or per-branch. Branch overrides take
          priority over the global setting — useful for piloting a feature in one location before
          rolling it out everywhere.
        </p>
        {!isSuperAdmin && activeBranchName && (
          <p className="mt-3 text-sm font-medium text-[rgba(47,73,112,0.65)]">
            Managing overrides for:{" "}
            <span className="font-semibold text-[rgba(47,73,112,0.9)]">{activeBranchName}</span>
          </p>
        )}
      </section>

      {/* Legend */}
      <div className="flex flex-wrap gap-4 text-xs text-[rgba(47,73,112,0.65)]">
        <span className="flex items-center gap-1.5">
          <span className="inline-block h-2.5 w-2.5 rounded-full bg-emerald-400" />
          Enabled (effective)
        </span>
        <span className="flex items-center gap-1.5">
          <span className="inline-block h-2.5 w-2.5 rounded-full bg-[rgba(47,73,112,0.2)]" />
          Disabled (effective)
        </span>
        {isSuperAdmin && (
          <>
            <span className="flex items-center gap-1.5">
              <span className="font-semibold text-[rgba(47,73,112,0.75)]">Global</span>
              — affects all branches without an override
            </span>
            <span className="flex items-center gap-1.5">
              <span className="font-semibold text-amber-600">Override</span>
              — branch-specific value, ignores global
            </span>
          </>
        )}
      </div>

      {flagsQuery.isError && (
        <p className="text-sm text-red-600">Failed to load feature flags. Please try again.</p>
      )}

      {/* Grouped flag cards */}
      {Object.entries(groups).map(([groupName, groupFlags]) => (
        <section key={groupName} className="space-y-3">
          <h3 className="text-xs font-semibold uppercase tracking-[0.2em] text-[rgba(47,73,112,0.55)]">
            {groupName}
          </h3>
          {groupFlags.map((flag) => (
            <FlagCard
              key={flag.key}
              flag={flag}
              isSuperAdmin={isSuperAdmin}
              branchId={branchId}
              branchName={activeBranchName ?? undefined}
              allBranches={branches}
              onGlobalToggle={(key, enabled) => globalMutation.mutate({ key, enabled })}
              onOverrideToggle={(key, targetBranchId, enabled) =>
                overrideMutation.mutate({ key, targetBranchId, enabled })
              }
              onOverrideRemove={(key, targetBranchId) =>
                removeMutation.mutate({ key, targetBranchId })
              }
              isMutating={isMutating}
            />
          ))}
        </section>
      ))}
    </div>
  );
}
