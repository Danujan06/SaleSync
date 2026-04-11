import { apiClient } from "./client";
import type { FeatureFlag, FeatureFlagKey } from "../types/featureFlags";

export async function getFeatureFlags(branchId?: number | null) {
  const response = await apiClient.get<FeatureFlag[]>("/feature-flags", {
    params: branchId != null ? { branchId } : undefined
  });
  return response.data;
}

export async function updateGlobalFlag(key: FeatureFlagKey, enabled: boolean) {
  const response = await apiClient.put<FeatureFlag>(`/feature-flags/${key}`, { enabled });
  return response.data;
}

export async function setBranchOverride(key: FeatureFlagKey, branchId: number, enabled: boolean) {
  const response = await apiClient.put<FeatureFlag>(
    `/feature-flags/${key}/branches/${branchId}`,
    { enabled }
  );
  return response.data;
}

export async function removeBranchOverride(key: FeatureFlagKey, branchId: number) {
  const response = await apiClient.delete<FeatureFlag>(
    `/feature-flags/${key}/branches/${branchId}`
  );
  return response.data;
}
