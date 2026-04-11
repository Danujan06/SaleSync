import { useQuery } from "@tanstack/react-query";
import { getFeatureFlags } from "../api/featureFlags";
import { useAuthStore } from "../store/auth-store";
import type { FeatureFlagKey } from "../types/featureFlags";

/**
 * Returns the resolved value of a single feature flag for the active branch.
 *
 * Resolution order (handled server-side):
 *   branch override → global flag → false
 *
 * Defaults to `true` while the initial fetch is in-flight so that the UI
 * doesn't flash a disabled state before the data arrives. AppShell prefetches
 * the flags immediately after login, so the cache is warm before any page
 * component mounts.
 */
export function useFeatureFlag(key: FeatureFlagKey, defaultValue = true): boolean {
  const activeBranchId = useAuthStore((s) => s.activeBranchId);
  const user = useAuthStore((s) => s.user);
  const branchId = activeBranchId ?? user?.branchId ?? null;

  const { data } = useQuery({
    queryKey: ["feature-flags", branchId],
    queryFn: () => getFeatureFlags(branchId),
    staleTime: 5 * 60 * 1000  // treat flags as fresh for 5 minutes
  });

  if (!data) return defaultValue;
  const flag = data.find((f) => f.key === key);
  return flag?.resolvedEnabled ?? false;
}
