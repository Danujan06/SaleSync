import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { FormEvent, useEffect, useMemo, useState } from "react";
import {
  createBranch,
  getBranches,
  getBranchSettings,
  updateBranch,
  updateBranchSettings
} from "../api/inventory";
import { useAuthStore } from "../store/auth-store";

type BranchFormState = {
  code: string;
  name: string;
  address: string;
  phone: string;
  managerName: string;
};

type SettingsFormState = {
  taxRate: string;
  receiptHeaderText: string;
  defaultPaymentMethod: string;
};

const emptyBranchForm: BranchFormState = {
  code: "",
  name: "",
  address: "",
  phone: "",
  managerName: ""
};

export function BranchesPage() {
  const queryClient = useQueryClient();
  const user = useAuthStore((state) => state.user);
  const activeBranchId = useAuthStore((state) => state.activeBranchId);
  const isSuperAdmin = !!user?.roles.includes("SUPER_ADMIN");
  const canManageBranches = !!user?.roles.some((role) => ["SUPER_ADMIN", "BRANCH_MANAGER"].includes(role));
  const settingsBranchId = activeBranchId ?? user?.branchId ?? undefined;
  const [editingBranchId, setEditingBranchId] = useState<number | null>(null);
  const [branchForm, setBranchForm] = useState<BranchFormState>(emptyBranchForm);
  const [branchFormError, setBranchFormError] = useState<string | null>(null);
  const [settingsFormError, setSettingsFormError] = useState<string | null>(null);
  const [settingsForm, setSettingsForm] = useState<SettingsFormState>({
    taxRate: "0",
    receiptHeaderText: "",
    defaultPaymentMethod: "CASH"
  });

  const branchesQuery = useQuery({
    queryKey: ["branches"],
    queryFn: getBranches
  });

  const settingsQuery = useQuery({
    queryKey: ["branch-settings", settingsBranchId],
    queryFn: () => getBranchSettings(settingsBranchId!),
    enabled: !!settingsBranchId
  });

  useEffect(() => {
    if (settingsQuery.data) {
      setSettingsForm({
        taxRate: String(settingsQuery.data.taxRate ?? 0),
        receiptHeaderText: settingsQuery.data.receiptHeaderText ?? "",
        defaultPaymentMethod: settingsQuery.data.defaultPaymentMethod ?? "CASH"
      });
    }
  }, [settingsQuery.data]);

  const branchMutation = useMutation({
    mutationFn: async () => {
      const payload = {
        code: branchForm.code,
        name: branchForm.name,
        address: branchForm.address || undefined,
        phone: branchForm.phone || undefined,
        managerName: branchForm.managerName || undefined
      };

      if (editingBranchId) {
        return updateBranch(editingBranchId, payload);
      }
      return createBranch(payload);
    },
    onSuccess: async () => {
      setEditingBranchId(null);
      setBranchForm(emptyBranchForm);
      setBranchFormError(null);
      await queryClient.invalidateQueries({ queryKey: ["branches"] });
    }
  });

  const settingsMutation = useMutation({
    mutationFn: async () =>
      updateBranchSettings(settingsBranchId!, {
        taxRate: Number(settingsForm.taxRate || 0),
        receiptHeaderText: settingsForm.receiptHeaderText,
        defaultPaymentMethod: settingsForm.defaultPaymentMethod
      }),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ["branch-settings", settingsBranchId] });
    }
  });

  const selectedBranchName = useMemo(
    () => branchesQuery.data?.find((branch) => branch.id === settingsBranchId)?.name ?? user?.branchName ?? "Current branch",
    [branchesQuery.data, settingsBranchId, user?.branchName]
  );

  if (!canManageBranches) {
    return (
      <section className="glass-panel p-8">
        <p className="metric-label">Access</p>
        <h2 className="mt-2 text-3xl font-semibold tracking-tight">Branch settings are restricted</h2>
        <p className="mt-3 max-w-2xl text-sm leading-6 text-[rgba(47,73,112,0.8)]">
          Only branch managers and system admins can update branch details or store settings.
        </p>
      </section>
    );
  }

  function startEditBranch(branch: NonNullable<typeof branchesQuery.data>[number]) {
    setEditingBranchId(branch.id);
    setBranchFormError(null);
    setBranchForm({
      code: branch.code,
      name: branch.name,
      address: branch.address ?? "",
      phone: branch.phone ?? "",
      managerName: branch.managerName ?? ""
    });
  }

  async function handleBranchSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBranchFormError(null);

    if (!branchForm.code.trim() || !branchForm.name.trim()) {
      setBranchFormError("Branch code and branch name are required.");
      return;
    }

    await branchMutation.mutateAsync();
  }

  async function handleSettingsSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSettingsFormError(null);
    if (!settingsBranchId) {
      return;
    }
    if (settingsForm.taxRate === "" || !settingsForm.receiptHeaderText.trim() || !settingsForm.defaultPaymentMethod.trim()) {
      setSettingsFormError("Tax rate, receipt header text, and default payment method are required.");
      return;
    }
    await settingsMutation.mutateAsync();
  }

  return (
    <div className="space-y-6">
      <section className="glass-panel p-8">
        <p className="metric-label">Branch Operations</p>
        <h2 className="mt-2 text-3xl font-semibold tracking-tight">Branches & Settings</h2>
        <p className="mt-3 max-w-3xl text-sm leading-6 text-[rgba(47,73,112,0.8)]">
          Manage branch details, update store preferences, and keep each location configured the way your team needs.
        </p>
      </section>

      <section className="grid gap-6 xl:grid-cols-[1.05fr_0.95fr]">
        {isSuperAdmin && (
          <div className="space-y-6">
            <div className="glass-panel p-6">
              <div className="flex items-center justify-between">
                <h3 className="text-xl font-semibold">Branch Directory</h3>
                <button
                  type="button"
                  className="btn-secondary"
                  onClick={() => {
                    setEditingBranchId(null);
                    setBranchForm(emptyBranchForm);
                    setBranchFormError(null);
                  }}
                >
                  New Branch
                </button>
              </div>

              <div className="mt-6 space-y-3">
                {(branchesQuery.data ?? []).map((branch) => (
                  <button
                    key={branch.id}
                    type="button"
                    onClick={() => startEditBranch(branch)}
                    className="glass-subtle flex w-full items-start justify-between gap-4 p-4 text-left transition hover:border-[rgba(79,124,255,0.24)]"
                  >
                    <div>
                      <p className="font-semibold">{branch.name}</p>
                      <p className="text-sm text-[rgba(47,73,112,0.76)]">
                        {branch.code} · {branch.phone ?? "No phone"}
                      </p>
                      <p className="text-xs text-[rgba(47,73,112,0.58)]">
                        {branch.managerName ?? "No manager assigned"}
                      </p>
                    </div>
                    <span className="tag-warm">Edit</span>
                  </button>
                ))}
              </div>
            </div>

            <form onSubmit={handleBranchSubmit} className="glass-panel p-6">
              <h3 className="text-xl font-semibold">
                {editingBranchId ? "Edit Branch" : "Create Branch"}
              </h3>
              <p className="mt-2 text-sm text-[rgba(47,73,112,0.72)]">
                Required fields: <span className="font-semibold">Branch code</span> and <span className="font-semibold">Branch name</span>
              </p>
              <div className="mt-6 space-y-3">
                <label className="block">
                  <span className="mb-2 block text-sm font-medium text-cocoa">Branch code *</span>
                  <input
                    value={branchForm.code}
                    onChange={(event) => setBranchForm((state) => ({ ...state, code: event.target.value }))}
                    placeholder="Enter branch code"
                    className="app-input"
                    required
                  />
                </label>
                <label className="block">
                  <span className="mb-2 block text-sm font-medium text-cocoa">Branch name *</span>
                  <input
                    value={branchForm.name}
                    onChange={(event) => setBranchForm((state) => ({ ...state, name: event.target.value }))}
                    placeholder="Enter branch name"
                    className="app-input"
                    required
                  />
                </label>
                <label className="block">
                  <span className="mb-2 block text-sm font-medium text-cocoa">Manager name</span>
                <input
                  value={branchForm.managerName}
                  onChange={(event) => setBranchForm((state) => ({ ...state, managerName: event.target.value }))}
                  placeholder="Manager name"
                  className="app-input"
                />
                </label>
                <label className="block">
                  <span className="mb-2 block text-sm font-medium text-cocoa">Phone</span>
                <input
                  value={branchForm.phone}
                  onChange={(event) => setBranchForm((state) => ({ ...state, phone: event.target.value }))}
                  placeholder="Phone"
                  className="app-input"
                />
                </label>
                <label className="block">
                  <span className="mb-2 block text-sm font-medium text-cocoa">Address</span>
                <textarea
                  value={branchForm.address}
                  onChange={(event) => setBranchForm((state) => ({ ...state, address: event.target.value }))}
                  placeholder="Address"
                  className="app-input min-h-[110px] resize-y"
                />
                </label>
                {branchFormError && (
                  <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
                    {branchFormError}
                  </div>
                )}
                <button type="submit" disabled={branchMutation.isPending} className="btn-primary w-full">
                  {branchMutation.isPending ? "Saving..." : editingBranchId ? "Update Branch" : "Create Branch"}
                </button>
              </div>
            </form>
          </div>
        )}

        <form onSubmit={handleSettingsSubmit} className="glass-panel p-6">
          <h3 className="text-xl font-semibold">Branch Settings</h3>
          <p className="mt-2 text-sm text-[rgba(47,73,112,0.72)]">
            Updating settings for <span className="font-semibold">{selectedBranchName}</span>
          </p>
          <p className="mt-2 text-sm text-[rgba(47,73,112,0.72)]">
            Required fields: <span className="font-semibold">Tax rate</span>, <span className="font-semibold">Receipt header text</span>, and <span className="font-semibold">Default payment method</span>
          </p>

          <div className="mt-6 space-y-3">
            <input
              value={settingsForm.taxRate}
              onChange={(event) => setSettingsForm((state) => ({ ...state, taxRate: event.target.value }))}
              placeholder="Tax rate * (fraction, e.g. 0.15 = 15%)"
              title="Enter the tax rate as a fraction: 0.15 means 15%"
              type="number"
              step="0.01"
              min="0"
              max="1"
              className="app-input"
              required
            />
            <input
              value={settingsForm.receiptHeaderText}
              onChange={(event) => setSettingsForm((state) => ({ ...state, receiptHeaderText: event.target.value }))}
              placeholder="Receipt header text *"
              className="app-input"
              required
            />
            <select
              value={settingsForm.defaultPaymentMethod}
              onChange={(event) => setSettingsForm((state) => ({ ...state, defaultPaymentMethod: event.target.value }))}
              className="app-select"
              required
            >
              <option value="CASH">Cash</option>
              <option value="CARD">Card</option>
              <option value="CREDIT">Credit</option>
            </select>
            {settingsFormError && (
              <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
                {settingsFormError}
              </div>
            )}
            <button
              type="submit"
              disabled={!settingsBranchId || settingsMutation.isPending}
              className="btn-primary w-full"
            >
              {settingsMutation.isPending ? "Saving..." : "Save Settings"}
            </button>
          </div>
        </form>
      </section>
    </div>
  );
}
