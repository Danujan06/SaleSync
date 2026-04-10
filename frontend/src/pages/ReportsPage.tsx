import { useQuery } from "@tanstack/react-query";
import { useEffect, useMemo, useState } from "react";
import { getBranches, getProducts } from "../api/inventory";
import { getDashboardReport, getStockMovementReport } from "../api/reports";
import { useAuthStore } from "../store/auth-store";

function isoDate(value: Date) {
  return value.toISOString().slice(0, 10);
}

export function ReportsPage() {
  const user = useAuthStore((state) => state.user);
  const activeBranchId = useAuthStore((state) => state.activeBranchId);
  const today = new Date();
  const monthStart = new Date(today.getFullYear(), today.getMonth(), 1);
  const [from, setFrom] = useState(isoDate(monthStart));
  const [to, setTo] = useState(isoDate(today));
  const [selectedBranchId, setSelectedBranchId] = useState<number | undefined>(activeBranchId ?? user?.branchId ?? undefined);
  const [selectedProductId, setSelectedProductId] = useState<number | undefined>();

  useEffect(() => {
    setSelectedBranchId(activeBranchId ?? user?.branchId ?? undefined);
  }, [activeBranchId, user?.branchId]);

  const reportParams = useMemo(
    () => ({
      branchId: selectedBranchId,
      from,
      to
    }),
    [selectedBranchId, from, to]
  );

  const branchesQuery = useQuery({ queryKey: ["branches"], queryFn: getBranches });
  const productsQuery = useQuery({
    queryKey: ["report-products", selectedBranchId],
    queryFn: () => getProducts({ branchId: selectedBranchId }),
    staleTime: 60_000
  });
  const dashboardQuery = useQuery({
    queryKey: ["report-dashboard", reportParams],
    queryFn: () => getDashboardReport(reportParams)
  });
  const movementQuery = useQuery({
    queryKey: ["report-stock-movements", reportParams, selectedProductId],
    queryFn: () => getStockMovementReport({ ...reportParams, productId: selectedProductId })
  });

  const dashboard = dashboardQuery.data;
  const topRevenue = dashboard?.topProducts[0]?.revenue ?? 1;
  const topBranchRevenue =
    Math.max(...(dashboard?.branchComparison.map((item) => Number(item.revenue)) ?? [1])) || 1;

  return (
    <div className="space-y-6">
      <section className="glass-panel p-8">
        <div className="flex flex-col gap-4 xl:flex-row xl:items-end xl:justify-between">
          <div>
            <p className="metric-label">Reporting & Analytics</p>
            <h2 className="mt-2 text-3xl font-semibold tracking-tight">Business performance dashboard</h2>
            <p className="mt-3 max-w-3xl text-sm leading-6 text-[rgba(47,73,112,0.8)]">
              Review sales, low-stock items, cashier performance, and product movement across your branches.
            </p>
          </div>
          <div className="flex w-full flex-col gap-3 sm:flex-row sm:flex-wrap xl:w-auto xl:max-w-[42rem] xl:justify-end">
            {user?.roles.includes("SUPER_ADMIN") && (
              <select
                value={selectedBranchId ?? ""}
                onChange={(event) => setSelectedBranchId(event.target.value ? Number(event.target.value) : undefined)}
                className="app-select sm:w-[12rem]"
              >
                <option value="">All branches</option>
                {(branchesQuery.data ?? []).map((branch) => (
                  <option key={branch.id} value={branch.id}>
                    {branch.name}
                  </option>
                ))}
              </select>
            )}
            <input value={from} onChange={(event) => setFrom(event.target.value)} type="date" className="app-input sm:w-[10.5rem]" />
            <input value={to} onChange={(event) => setTo(event.target.value)} type="date" className="app-input sm:w-[10.5rem]" />
            <select
              value={selectedProductId ?? ""}
              onChange={(event) => setSelectedProductId(event.target.value ? Number(event.target.value) : undefined)}
              className="app-select sm:w-[12rem]"
            >
              <option value="">All products</option>
              {(productsQuery.data ?? []).map((product) => (
                <option key={product.id} value={product.id}>
                  {product.name}
                </option>
              ))}
            </select>
          </div>
        </div>
      </section>

      {dashboard && (
        <>
          <section className="grid gap-4 md:grid-cols-2 xl:grid-cols-4">
            <MetricCard title="Revenue" value={currency(dashboard.summary.revenue)} helper={`Prev ${currency(dashboard.summary.previousRevenue)}`} />
            <MetricCard title="Revenue Delta" value={`${Number(dashboard.summary.revenueDeltaPercent).toFixed(1)}%`} helper="vs previous period" />
            <MetricCard title="Transactions" value={dashboard.summary.transactionsCount.toLocaleString()} helper={`${dashboard.summary.productsSold.toLocaleString()} items sold`} />
            <MetricCard title="Low Stock" value={dashboard.summary.lowStockCount.toLocaleString()} helper="items at reorder point" />
          </section>

          <section className="grid gap-6 xl:grid-cols-[1.1fr_0.9fr]">
            <div className="glass-panel p-6">
              <div className="flex items-center justify-between">
                <div>
                  <p className="metric-label">Sales</p>
                  <h3 className="mt-1 text-2xl font-semibold">Top products</h3>
                </div>
                <span className="tag-warm">{dashboard.topProducts.length} ranked</span>
              </div>
              <div className="mt-6 space-y-4">
                {dashboard.topProducts.map((product) => {
                  const ratio = Math.max(Number(product.revenue) / Number(topRevenue), 0.08);
                  return (
                    <div key={product.productId} className="glass-subtle p-4">
                      <div className="flex items-center justify-between gap-4">
                        <div>
                          <p className="font-semibold">{product.productName}</p>
                          <p className="text-xs text-[rgba(47,73,112,0.58)]">
                            {product.sku} · {product.quantitySold} units
                          </p>
                        </div>
                        <p className="font-semibold">{currency(product.revenue)}</p>
                      </div>
                      <div className="mt-3 h-3 rounded-full bg-[rgba(79,124,255,0.12)]">
                        <div
                          className="h-3 rounded-full bg-[linear-gradient(90deg,rgba(79,124,255,0.95),rgba(141,179,255,0.92))]"
                          style={{ width: `${Math.min(ratio * 100, 100)}%` }}
                        />
                      </div>
                    </div>
                  );
                })}
              </div>
            </div>

            <div className="glass-panel p-6">
              <p className="metric-label">Finance</p>
              <h3 className="mt-1 text-2xl font-semibold">Financial summary</h3>
              <div className="mt-6 grid gap-4">
                <FinanceTile label="Revenue" value={currency(dashboard.financial.revenue)} />
                <FinanceTile label="Estimated Cost" value={currency(dashboard.financial.estimatedCost)} />
                <FinanceTile label="Gross Profit" value={currency(dashboard.financial.grossProfit)} />
                <FinanceTile label="Avg. Transaction" value={currency(dashboard.financial.averageTransactionValue)} />
              </div>
            </div>
          </section>

          <section className="grid gap-6 xl:grid-cols-[0.95fr_1.05fr]">
            <div className="glass-panel p-6">
              <p className="metric-label">Operations</p>
              <h3 className="mt-1 text-2xl font-semibold">Cashier performance</h3>
              <div className="mt-6 space-y-3">
                {dashboard.cashierPerformance.map((cashier) => (
                  <div key={cashier.cashierId} className="glass-subtle flex items-center justify-between p-4">
                    <div>
                      <p className="font-semibold">{cashier.cashierName}</p>
                      <p className="text-xs text-[rgba(47,73,112,0.58)]">
                        {cashier.transactionsCount} transactions
                      </p>
                    </div>
                    <p className="font-semibold">{currency(cashier.revenue)}</p>
                  </div>
                ))}
              </div>
            </div>

            <div className="glass-panel p-6">
              <p className="metric-label">Inventory Alerts</p>
              <h3 className="mt-1 text-2xl font-semibold">Low stock watchlist</h3>
              <div className="mt-6 grid gap-3">
                {dashboard.lowStockItems.map((item) => (
                  <div key={`${item.branchId}-${item.productId}`} className="glass-subtle p-4">
                    <div className="flex items-center justify-between gap-4">
                      <div>
                        <p className="font-semibold">{item.productName}</p>
                        <p className="text-xs text-[rgba(47,73,112,0.58)]">
                          {item.sku} · {item.branchName}
                        </p>
                      </div>
                      <div className="text-right text-plum">
                        <p className="text-lg font-semibold">{item.quantity}</p>
                        <p className="text-xs">Reorder at {item.reorderLevel}</p>
                      </div>
                    </div>
                  </div>
                ))}
              </div>
            </div>
          </section>

          {dashboard.branchComparison.length > 0 && (
            <section className="glass-panel p-6">
              <p className="metric-label">Network View</p>
              <h3 className="mt-1 text-2xl font-semibold">Branch comparison</h3>
              <div className="mt-6 grid gap-4 md:grid-cols-2">
                {dashboard.branchComparison.map((branch) => (
                  <div key={branch.branchId} className="glass-subtle p-4">
                    <div className="flex items-center justify-between gap-4">
                      <div>
                        <p className="font-semibold">{branch.branchName}</p>
                        <p className="text-xs text-[rgba(47,73,112,0.58)]">
                          {branch.transactionsCount} transactions
                        </p>
                      </div>
                      <p className="font-semibold">{currency(branch.revenue)}</p>
                    </div>
                    <div className="mt-3 h-3 rounded-full bg-[rgba(79,124,255,0.12)]">
                      <div
                        className="h-3 rounded-full bg-[linear-gradient(90deg,rgba(79,124,255,0.95),rgba(141,179,255,0.92))]"
                        style={{ width: `${Math.min((Number(branch.revenue) / topBranchRevenue) * 100, 100)}%` }}
                      />
                    </div>
                  </div>
                ))}
              </div>
            </section>
          )}

          <section className="grid gap-6 xl:grid-cols-[1.15fr_0.85fr]">
            <div className="glass-panel p-6">
              <p className="metric-label">Inventory Audit</p>
              <h3 className="mt-1 text-2xl font-semibold">Stock movement history</h3>
              <div className="warm-scroll mt-6 overflow-x-auto">
                <table className="min-w-full text-left text-sm">
                  <thead className="text-[rgba(47,73,112,0.64)]">
                    <tr>
                      <th className="pb-3">When</th>
                      <th className="pb-3">Product</th>
                      <th className="pb-3">Branch</th>
                      <th className="pb-3">Type</th>
                      <th className="pb-3">Qty</th>
                      <th className="pb-3">Balance</th>
                    </tr>
                  </thead>
                  <tbody>
                    {(movementQuery.data ?? []).map((movement) => (
                      <tr key={movement.movementId} className="border-t border-[rgba(47,73,112,0.08)]">
                        <td className="py-3">{formatDateTime(movement.createdAt)}</td>
                        <td className="py-3">
                          <div className="font-medium">{movement.productName}</div>
                          <div className="text-xs text-[rgba(47,73,112,0.58)]">{movement.sku}</div>
                        </td>
                        <td className="py-3">{movement.branchName}</td>
                        <td className="py-3">
                          <span className="tag-warm">{movement.movementType}</span>
                        </td>
                        <td className="py-3">{movement.quantity}</td>
                        <td className="py-3">
                          {movement.quantityBefore} to {movement.quantityAfter}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>

            <div className="glass-panel p-6">
              <p className="metric-label">Sales Feed</p>
              <h3 className="mt-1 text-2xl font-semibold">Recent transactions</h3>
              <div className="mt-6 space-y-3">
                {dashboard.recentTransactions.map((transaction) => (
                  <div key={transaction.transactionId} className="glass-subtle p-4">
                    <div className="flex items-center justify-between gap-4">
                      <div>
                        <p className="font-semibold">{transaction.referenceNumber}</p>
                        <p className="text-xs text-[rgba(47,73,112,0.58)]">
                          {transaction.branchName} · {transaction.cashierName}
                        </p>
                        <p className="text-xs text-[rgba(47,73,112,0.58)]">
                          {transaction.customerName ?? "Walk-in"} · {transaction.paymentMethod}
                        </p>
                      </div>
                      <div className="text-right">
                        <p className="font-semibold">{currency(transaction.total)}</p>
                        <p className="text-xs text-[rgba(47,73,112,0.58)]">{formatDateTime(transaction.createdAt)}</p>
                      </div>
                    </div>
                  </div>
                ))}
              </div>
            </div>
          </section>
        </>
      )}
    </div>
  );
}

function MetricCard({ title, value, helper }: { title: string; value: string; helper: string }) {
  return (
    <div className="glass-panel p-5">
      <p className="metric-label">{title}</p>
      <p className="mt-3 text-3xl font-semibold">{value}</p>
      <p className="mt-2 text-sm text-[rgba(47,73,112,0.62)]">{helper}</p>
    </div>
  );
}

function FinanceTile({ label, value }: { label: string; value: string }) {
  return (
    <div className="glass-subtle flex items-center justify-between p-4">
      <p className="font-medium text-[rgba(47,73,112,0.76)]">{label}</p>
      <p className="font-semibold">{value}</p>
    </div>
  );
}

function currency(value: number) {
  return new Intl.NumberFormat("en-LK", {
    style: "currency",
    currency: "LKR",
    maximumFractionDigits: 2
  }).format(Number(value ?? 0));
}

function formatDateTime(value: string) {
  return new Intl.DateTimeFormat("en-LK", {
    dateStyle: "medium",
    timeStyle: "short"
  }).format(new Date(value));
}
