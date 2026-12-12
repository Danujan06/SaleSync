import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { FormEvent, useMemo, useState } from "react";
import { createCustomer, createSale, getCustomers, getTransactions, voidTransaction } from "../api/pos";
import { getBranchSettings, getBranches, getProducts } from "../api/inventory";
import { useAuthStore } from "../store/auth-store";
import { useFeatureFlag } from "../hooks/useFeatureFlag";

type CartLine = {
  productId: number;
  name: string;
  sku: string;
  unitPrice: number;
  quantity: number;
  discount: number;
};

function apiErrorMessage(error: unknown, fallback: string): string {
  const message = (error as { response?: { data?: { message?: unknown } } })?.response?.data?.message;
  return typeof message === "string" && message.trim() ? message : fallback;
}

export function PosPage() {
  const queryClient = useQueryClient();
  const user = useAuthStore((state) => state.user);
  const activeBranchId = useAuthStore((state) => state.activeBranchId);
  const branchId = activeBranchId ?? user?.branchId ?? undefined;
  const [search, setSearch] = useState("");
  const [selectedCustomerId, setSelectedCustomerId] = useState<number | undefined>();
  const [paymentMethod, setPaymentMethod] = useState("CASH");
  const [cart, setCart] = useState<CartLine[]>([]);
  const [customerForm, setCustomerForm] = useState({ name: "", phone: "", email: "" });
  const [customerFormError, setCustomerFormError] = useState<string | null>(null);
  const [smsReceiptNote, setSmsReceiptNote] = useState<string | null>(null);

  const discountsEnabled = useFeatureFlag("POS_DISCOUNTS");
  const creditPaymentEnabled = useFeatureFlag("POS_CREDIT_PAYMENT");
  const customerSelectionEnabled = useFeatureFlag("POS_CUSTOMER_SELECTION");
  const smsReceiptEnabled = useFeatureFlag("POS_SMS_RECEIPT");

  const settingsQuery = useQuery({
    queryKey: ["branch-settings", branchId],
    queryFn: () => getBranchSettings(branchId!),
    enabled: !!branchId
  });

  const productsQuery = useQuery({
    queryKey: ["pos-products", branchId, search],
    queryFn: () => getProducts({ branchId, search: search || undefined })
  });
  const customersQuery = useQuery({ queryKey: ["pos-customers"], queryFn: getCustomers });
  const branchesQuery = useQuery({ queryKey: ["branches"], queryFn: getBranches });
  const transactionsQuery = useQuery({
    queryKey: ["pos-transactions", branchId],
    queryFn: () => getTransactions(branchId)
  });

  const subtotal = useMemo(
    () => cart.reduce((sum, item) => sum + item.unitPrice * item.quantity, 0),
    [cart]
  );
  const lineDiscounts = useMemo(
    () => cart.reduce((sum, item) => sum + item.discount * item.quantity, 0),
    [cart]
  );
  const taxRate = settingsQuery.data?.taxRate ?? 0;
  const tax = useMemo(() => Number(((subtotal - lineDiscounts) * taxRate).toFixed(2)), [subtotal, lineDiscounts, taxRate]);
  const total = useMemo(() => Number((subtotal - lineDiscounts + tax).toFixed(2)), [subtotal, lineDiscounts, tax]);

  const saleMutation = useMutation({
    mutationFn: createSale,
    onSuccess: async () => {
      // Show SMS receipt note if the selected customer has a phone number
      const customer = (customersQuery.data ?? []).find((c) => c.id === selectedCustomerId);
      if (smsReceiptEnabled && customer?.phone) {
        setSmsReceiptNote(`Receipt sent to ${customer.name} (${customer.phone})`);
      } else {
        setSmsReceiptNote(null);
      }

      setCart([]);
      setSelectedCustomerId(undefined);
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ["pos-transactions"] }),
        queryClient.invalidateQueries({ queryKey: ["products"] }),
        queryClient.invalidateQueries({ queryKey: ["stock-levels"] }),
        queryClient.invalidateQueries({ queryKey: ["pos-products"] })
      ]);
    }
  });

  const customerMutation = useMutation({
    mutationFn: createCustomer,
    onSuccess: async (customer) => {
      setSelectedCustomerId(customer.id);
      setCustomerForm({ name: "", phone: "", email: "" });
      setCustomerFormError(null);
      await queryClient.invalidateQueries({ queryKey: ["pos-customers"] });
    }
  });

  const voidMutation = useMutation({
    mutationFn: voidTransaction,
    onSuccess: async () => {
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ["pos-transactions"] }),
        queryClient.invalidateQueries({ queryKey: ["stock-levels"] }),
        queryClient.invalidateQueries({ queryKey: ["pos-products"] })
      ]);
    }
  });

  function addToCart(product: Awaited<ReturnType<typeof getProducts>>[number]) {
    setCart((current) => {
      const existing = current.find((item) => item.productId === product.id);
      if (existing) {
        return current.map((item) =>
          item.productId === product.id ? { ...item, quantity: item.quantity + 1 } : item
        );
      }

      return [
        ...current,
        {
          productId: product.id,
          name: product.name,
          sku: product.sku,
          unitPrice: Number(product.sellingPrice),
          quantity: 1,
          discount: 0
        }
      ];
    });
  }

  async function handleCompleteSale() {
    if (cart.length === 0) {
      return;
    }

    saleMutation.mutate({
      branchId,
      customerId: selectedCustomerId,
      subtotal,
      discount: lineDiscounts,
      tax,
      total,
      paymentMethod,
      items: cart.map((item) => ({
        productId: item.productId,
        quantity: item.quantity,
        unitPrice: item.unitPrice,
        discount: item.discount
      }))
    });
  }

  async function handleCreateCustomer(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setCustomerFormError(null);
    if (!customerForm.name.trim()) {
      setCustomerFormError("Customer name is required.");
      return;
    }
    await customerMutation.mutateAsync(customerForm);
  }

  return (
    <div className="grid gap-6 xl:grid-cols-[1.05fr_0.95fr]">
      <section className="space-y-6">
        <div className="glass-panel p-6">
          <p className="metric-label">Point Of Sale</p>
          <h2 className="mt-2 text-3xl font-semibold tracking-tight">Checkout Counter</h2>
          <p className="mt-3 text-sm leading-6 text-[rgba(47,73,112,0.8)]">
            Search items, build the cart quickly, and complete each sale with fewer steps.
          </p>
          {branchId && (
            <p className="mt-3 text-sm font-medium text-[rgba(47,73,112,0.72)]">
              Current branch: {(branchesQuery.data ?? []).find((branch) => branch.id === branchId)?.name ?? user?.branchName ?? "Selected branch"}
            </p>
          )}
        </div>

        <div className="glass-panel p-6">
          <div className="flex flex-col gap-4 md:flex-row md:items-center md:justify-between">
            <h3 className="text-xl font-semibold">Product Search</h3>
            <div className="relative md:min-w-[320px]">
              <span className="pointer-events-none absolute inset-y-0 left-0 flex items-center pl-4 text-[rgba(47,73,112,0.52)]">
                <svg
                  xmlns="http://www.w3.org/2000/svg"
                  viewBox="0 0 24 24"
                  fill="none"
                  stroke="currentColor"
                  strokeWidth="1.8"
                  className="h-4 w-4"
                  aria-hidden="true"
                >
                  <circle cx="11" cy="11" r="7" />
                  <path strokeLinecap="round" d="M20 20l-3.5-3.5" />
                </svg>
              </span>
              <input
                autoFocus
                value={search}
                onChange={(event) => setSearch(event.target.value)}
                placeholder="Scan barcode or search name / SKU"
                className="app-input pl-11"
              />
            </div>
          </div>

          <div className="mt-6 grid gap-3">
            {(productsQuery.data ?? []).map((product) => (
              <button
                key={product.id}
                type="button"
                onClick={() => addToCart(product)}
                className="glass-subtle flex items-center justify-between px-4 py-4 text-left transition hover:border-[rgba(79,124,255,0.22)] hover:bg-[rgba(255,255,255,0.52)]"
              >
                <div>
                  <p className="font-semibold">{product.name}</p>
                  <p className="text-xs text-[rgba(47,73,112,0.58)]">
                    {product.sku} · {product.barcode ?? "No barcode"} · In stock {product.branchQuantity}
                  </p>
                </div>
                <div className="text-right">
                  <p className="font-semibold">{Number(product.sellingPrice).toFixed(2)}</p>
                  <p className="text-xs text-[rgba(47,73,112,0.58)]">{product.categoryName}</p>
                </div>
              </button>
            ))}
          </div>
        </div>

        <div className="glass-panel p-6">
          <h3 className="text-xl font-semibold">Recent Transactions</h3>
          <div className="mt-6 space-y-3">
            {(transactionsQuery.data ?? []).slice(0, 8).map((transaction) => (
              <div key={transaction.id} className="glass-subtle p-4">
                <div className="flex items-center justify-between">
                  <div>
                    <p className="font-semibold">{transaction.referenceNumber}</p>
                    <p className="text-sm text-[rgba(47,73,112,0.76)]">
                      {transaction.cashierName} · {transaction.customerName ?? "Walk-in customer"}
                    </p>
                  </div>
                  <div className="text-right">
                    <p className="font-semibold">{Number(transaction.total).toFixed(2)}</p>
                    <p className="text-xs text-[rgba(47,73,112,0.58)]">{transaction.status}</p>
                    {user?.roles.some((role) => ["SUPER_ADMIN", "BRANCH_MANAGER"].includes(role)) &&
                      transaction.status === "COMPLETED" && (
                        <button
                          type="button"
                          onClick={() => voidMutation.mutate(transaction.id)}
                          className="btn-secondary mt-2 rounded-full px-3 py-1 text-xs"
                        >
                          Void
                        </button>
                      )}
                  </div>
                </div>
              </div>
            ))}
          </div>
        </div>
      </section>

      <section className="space-y-6">
        <div className="glass-panel-strong p-6">
          <div className="flex items-center justify-between">
            <h3 className="text-xl font-semibold">Current Cart</h3>
            <button
              type="button"
              onClick={() => { setCart([]); setSmsReceiptNote(null); }}
              className="rounded-full border border-white/20 px-3 py-1 text-xs font-semibold uppercase tracking-[0.15em]"
            >
              New Sale
            </button>
          </div>

          <div className="mt-6 space-y-3">
            {cart.length === 0 && <p className="text-sm text-[rgba(232,240,255,0.82)]">No items added yet.</p>}
            {cart.map((item) => (
              <div key={item.productId} className="rounded-2xl border border-white/10 bg-[rgba(255,255,255,0.08)] p-4 backdrop-blur">
                <div className="flex items-center justify-between">
                  <div>
                    <p className="font-semibold">{item.name}</p>
                    <p className="text-xs text-[rgba(223,233,255,0.62)]">{item.sku}</p>
                  </div>
                  <button
                    type="button"
                    onClick={() => setCart((current) => current.filter((line) => line.productId !== item.productId))}
                    className="text-xs uppercase tracking-[0.15em] text-[rgba(223,233,255,0.8)]"
                  >
                    Remove
                  </button>
                </div>
                <div className={`mt-4 grid gap-3 ${discountsEnabled ? "md:grid-cols-3" : "md:grid-cols-2"}`}>
                  <input
                    type="number"
                    min={1}
                    value={item.quantity}
                    onChange={(event) =>
                      setCart((current) =>
                        current.map((line) =>
                          line.productId === item.productId
                            ? { ...line, quantity: Math.max(1, Number(event.target.value) || 1) }
                            : line
                        )
                      )
                    }
                    className="rounded-2xl border border-white/10 bg-white/10 px-4 py-3 text-sm"
                  />
                  {discountsEnabled && (
                    <input
                      type="number"
                      min={0}
                      value={item.discount}
                      onChange={(event) =>
                        setCart((current) =>
                          current.map((line) =>
                            line.productId === item.productId
                              ? { ...line, discount: Math.max(0, Number(event.target.value) || 0) }
                              : line
                          )
                        )
                      }
                      placeholder="Discount"
                      className="rounded-2xl border border-white/10 bg-white/10 px-4 py-3 text-sm"
                    />
                  )}
                  <div className="rounded-2xl border border-white/10 bg-white/10 px-4 py-3 text-sm font-semibold">
                    {(item.quantity * item.unitPrice - item.quantity * item.discount).toFixed(2)}
                  </div>
                </div>
              </div>
            ))}
          </div>

          <div className="mt-6 space-y-3 border-t border-white/10 pt-6">
            {customerSelectionEnabled && (
              <select
                value={selectedCustomerId ?? ""}
                onChange={(event) => setSelectedCustomerId(event.target.value ? Number(event.target.value) : undefined)}
                className="w-full rounded-2xl border border-white/10 bg-white/10 px-4 py-3 text-sm text-white"
              >
                <option value="">Walk-in customer</option>
                {(customersQuery.data ?? []).map((customer) => (
                  <option key={customer.id} value={customer.id}>
                    {customer.name}
                  </option>
                ))}
              </select>
            )}
            <select
              value={paymentMethod}
              onChange={(event) => setPaymentMethod(event.target.value)}
              className="w-full rounded-2xl border border-white/10 bg-white/10 px-4 py-3 text-sm text-white"
            >
              <option value="CASH">Cash</option>
              <option value="CARD">Card</option>
              {creditPaymentEnabled && <option value="CREDIT">Credit</option>}
            </select>
            <div className="space-y-2 text-sm">
              <div className="flex justify-between"><span className="text-[rgba(223,233,255,0.68)]">Subtotal</span><span>{subtotal.toFixed(2)}</span></div>
              <div className="flex justify-between"><span className="text-[rgba(223,233,255,0.68)]">Discount</span><span>{lineDiscounts.toFixed(2)}</span></div>
              <div className="flex justify-between"><span className="text-[rgba(223,233,255,0.68)]">Tax</span><span>{tax.toFixed(2)}</span></div>
              <div className="flex justify-between text-lg font-semibold"><span>Total</span><span>{total.toFixed(2)}</span></div>
            </div>
            <button
              type="button"
              disabled={cart.length === 0 || saleMutation.isPending}
              onClick={handleCompleteSale}
              className="btn-primary w-full"
            >
              {saleMutation.isPending ? "Completing..." : "Complete Sale"}
            </button>

            {saleMutation.isError && (
              <p role="alert" className="rounded-2xl border border-rose-400/30 bg-rose-400/10 px-4 py-3 text-sm text-rose-600">
                {apiErrorMessage(saleMutation.error, "The sale could not be completed. Please try again.")}
              </p>
            )}
            {voidMutation.isError && (
              <p role="alert" className="rounded-2xl border border-rose-400/30 bg-rose-400/10 px-4 py-3 text-sm text-rose-600">
                {apiErrorMessage(voidMutation.error, "The transaction could not be voided.")}
              </p>
            )}

            {smsReceiptNote && (
              <div className="flex items-center gap-2 rounded-2xl border border-emerald-400/20 bg-emerald-400/10 px-4 py-3">
                <span className="text-emerald-400">&#10003;</span>
                <p className="text-xs text-emerald-300">{smsReceiptNote}</p>
              </div>
            )}
          </div>
        </div>

        {customerSelectionEnabled && <form onSubmit={handleCreateCustomer} className="glass-panel p-6">
          <h3 className="text-xl font-semibold">Quick Customer</h3>
          <p className="mt-2 text-sm text-[rgba(47,73,112,0.72)]">
            Required field: <span className="font-semibold">Customer name</span>
          </p>
          <div className="mt-6 space-y-3">
            <input
              value={customerForm.name}
              onChange={(event) => setCustomerForm((state) => ({ ...state, name: event.target.value }))}
              placeholder="Customer name *"
              className="app-input"
              required
            />
            <input
              value={customerForm.phone}
              onChange={(event) => setCustomerForm((state) => ({ ...state, phone: event.target.value }))}
              placeholder="Phone (optional)"
              className="app-input"
            />
            <input
              value={customerForm.email}
              onChange={(event) => setCustomerForm((state) => ({ ...state, email: event.target.value }))}
              placeholder="Email (optional)"
              className="app-input"
            />
            {customerFormError && (
              <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
                {customerFormError}
              </div>
            )}
            <button
              type="submit"
              disabled={customerMutation.isPending}
              className="btn-primary w-full"
            >
              {customerMutation.isPending ? "Saving..." : "Save Customer"}
            </button>
          </div>
        </form>}
      </section>
    </div>
  );
}
