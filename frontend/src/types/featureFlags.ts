/** Mirror of the Java FeatureFlagKey enum — update both when adding a new flag. */
export const FEATURE_FLAG_KEYS = [
  "POS_DISCOUNTS",
  "POS_CREDIT_PAYMENT",
  "POS_CUSTOMER_SELECTION",
  "POS_SMS_RECEIPT",
  "INVENTORY_TRANSFERS",
  "INVENTORY_PURCHASE_ORDERS",
  "REPORTS_FINANCIAL",
  "REPORTS_CASHIER_PERFORMANCE"
] as const;

export type FeatureFlagKey = (typeof FEATURE_FLAG_KEYS)[number];

export type BranchOverride = {
  branchId: number;
  branchName: string;
  enabled: boolean;
};

export type FeatureFlag = {
  key: FeatureFlagKey;
  description: string;
  globalEnabled: boolean;
  branchOverride: boolean | null; // null = no override set for this branch
  resolvedEnabled: boolean;       // the effective value — what the UI acts on
  branchOverrides: BranchOverride[]; // populated only for SUPER_ADMIN
};
