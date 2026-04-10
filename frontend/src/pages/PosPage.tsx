import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { FormEvent, useMemo, useState } from "react";
import { createCustomer, createSale, getCustomers, getTransactions, voidTransaction } from "../api/pos";
import { getProducts } from "../api/inventory";
import { useAuthStore } from "../store/auth-store";

type CartLine = {
  productId: number;
  name: string;
  sku: string;
  unitPrice: number;
  quantity: number;
  discount: number;
};

export function PosPage() {
  const queryClient = useQueryClient();
  const user = useAuthStore((state) => state.user);
  const branchId = user?.branchId ?? undefined;
  const [search, setSearch] = useState("");
  const [selectedCustomerId, setSelectedCustomerId] = useState<number | undefined>();
  const [paymentMethod, setPaymentMethod] = useState("CASH");
  const [cart, setCart] = useState<CartLine[]>([]);
  const [customerForm, setCustomerForm] = useState({ name: "", phone: "", email: "" });

  const productsQuery = useQuery({
    queryKey: ["pos-products", branchId, search],
    queryFn: () => getProducts({ branchId, search: search || undefined })
  });
  const customersQuery = useQuery({ queryKey: ["pos-customers"], queryFn: getCustomers });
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
  const tax = useMemo(() => Number(((subtotal - lineDiscounts) * 0.08).toFixed(2)), [subtotal, lineDiscounts]);
  const total = useMemo(() => Number((subtotal - lineDiscounts + tax).toFixed(2)), [subtotal, lineDiscounts, tax]);

  const saleMutation = useMutation({
    mutationFn: createSale,
    onSuccess: async () => {
      setCart([]);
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

    await saleMutation.mutateAsync({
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
    await customerMutation.mutateAsync(customerForm);
  }

  return (
    <div className="grid gap-6 xl:grid-cols-[1.05fr_0.95fr]">
      <section className="space-y-6">
        <div className="rounded-3xl border border-slate-200 bg-white p-6 shadow-sm">
          <p className="text-sm font-semibold uppercase tracking-[0.25em] text-accent">Point Of Sale</p>
          <h2 className="mt-2 text-3xl font-semibold tracking-tight">Checkout Workspace</h2>
          <p className="mt-3 text-sm leading-6 text-slate-600">
            Search by name, SKU, or barcode, build the cart quickly, and complete a branch-aware sale.
          </p>
        </div>

        <div className="rounded-3xl border border-slate-200 bg-white p-6 shadow-sm">
          <div className="flex flex-col gap-4 md:flex-row md:items-center md:justify-between">
            <h3 className="text-xl font-semibold">Product Search</h3>
            <input
              autoFocus
              value={search}
              onChange={(event) => setSearch(event.target.value)}
              placeholder="Scan barcode or search name / SKU"
              className="rounded-2xl border border-slate-200 bg-slate-50 px-4 py-3 text-sm md:min-w-[320px]"
            />
          </div>

          <div className="mt-6 grid gap-3">
            {(productsQuery.data ?? []).map((product) => (
              <button
                key={product.id}
                type="button"
                onClick={() => addToCart(product)}
                className="flex items-center justify-between rounded-2xl border border-slate-100 bg-slate-50 px-4 py-4 text-left transition hover:border-slate-300 hover:bg-white"
              >
                <div>
                  <p className="font-semibold">{product.name}</p>
                  <p className="text-xs text-slate-500">
                    {product.sku} · {product.barcode ?? "No barcode"} · In stock {product.branchQuantity}
                  </p>
                </div>
                <div className="text-right">
                  <p className="font-semibold">{Number(product.sellingPrice).toFixed(2)}</p>
                  <p className="text-xs text-slate-500">{product.categoryName}</p>
                </div>
              </button>
            ))}
          </div>
        </div>

        <div className="rounded-3xl border border-slate-200 bg-white p-6 shadow-sm">
          <h3 className="text-xl font-semibold">Recent Transactions</h3>
          <div className="mt-6 space-y-3">
            {(transactionsQuery.data ?? []).slice(0, 8).map((transaction) => (
              <div key={transaction.id} className="rounded-2xl border border-slate-100 bg-slate-50 p-4">
                <div className="flex items-center justify-between">
                  <div>
                    <p className="font-semibold">{transaction.referenceNumber}</p>
                    <p className="text-sm text-slate-600">
                      {transaction.cashierName} · {transaction.customerName ?? "Walk-in customer"}
                    </p>
                  </div>
                  <div className="text-right">
                    <p className="font-semibold">{Number(transaction.total).toFixed(2)}</p>
                    <p className="text-xs text-slate-500">{transaction.status}</p>
                    {user?.roles.some((role) => ["SUPER_ADMIN", "BRANCH_MANAGER"].includes(role)) &&
                      transaction.status === "COMPLETED" && (
                        <button
                          type="button"
                          onClick={() => voidMutation.mutate(transaction.id)}
                          className="mt-2 rounded-full border border-slate-300 px-3 py-1 text-xs font-semibold"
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
        <div className="rounded-3xl border border-slate-200 bg-slate-950 p-6 text-white shadow-sm">
          <div className="flex items-center justify-between">
            <h3 className="text-xl font-semibold">Current Cart</h3>
            <button
              type="button"
              onClick={() => setCart([])}
              className="rounded-full border border-white/20 px-3 py-1 text-xs font-semibold uppercase tracking-[0.15em]"
            >
              New Sale
            </button>
          </div>

          <div className="mt-6 space-y-3">
            {cart.length === 0 && <p className="text-sm text-slate-300">No items added yet.</p>}
            {cart.map((item) => (
              <div key={item.productId} className="rounded-2xl bg-white/5 p-4">
                <div className="flex items-center justify-between">
                  <div>
                    <p className="font-semibold">{item.name}</p>
                    <p className="text-xs text-slate-400">{item.sku}</p>
                  </div>
                  <button
                    type="button"
                    onClick={() => setCart((current) => current.filter((line) => line.productId !== item.productId))}
                    className="text-xs uppercase tracking-[0.15em] text-slate-300"
                  >
                    Remove
                  </button>
                </div>
                <div className="mt-4 grid gap-3 md:grid-cols-3">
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
                    className="rounded-2xl border border-white/10 bg-white/10 px-4 py-3 text-sm"
                  />
                  <div className="rounded-2xl border border-white/10 bg-white/10 px-4 py-3 text-sm font-semibold">
                    {(item.quantity * item.unitPrice - item.quantity * item.discount).toFixed(2)}
                  </div>
                </div>
              </div>
            ))}
          </div>

          <div className="mt-6 space-y-3 border-t border-white/10 pt-6">
            <select
              value={selectedCustomerId ?? ""}
              onChange={(event) => setSelectedCustomerId(event.target.value ? Number(event.target.value) : undefined)}
              className="w-full rounded-2xl border border-white/10 bg-white/10 px-4 py-3 text-sm"
            >
              <option value="">Walk-in customer</option>
              {(customersQuery.data ?? []).map((customer) => (
                <option key={customer.id} value={customer.id}>
                  {customer.name}
                </option>
              ))}
            </select>
            <select
              value={paymentMethod}
              onChange={(event) => setPaymentMethod(event.target.value)}
              className="w-full rounded-2xl border border-white/10 bg-white/10 px-4 py-3 text-sm"
            >
              <option value="CASH">Cash</option>
              <option value="CARD">Card</option>
              <option value="CREDIT">Credit</option>
            </select>
            <div className="space-y-2 text-sm">
              <div className="flex justify-between"><span className="text-slate-400">Subtotal</span><span>{subtotal.toFixed(2)}</span></div>
              <div className="flex justify-between"><span className="text-slate-400">Discount</span><span>{lineDiscounts.toFixed(2)}</span></div>
              <div className="flex justify-between"><span className="text-slate-400">Tax</span><span>{tax.toFixed(2)}</span></div>
              <div className="flex justify-between text-lg font-semibold"><span>Total</span><span>{total.toFixed(2)}</span></div>
            </div>
            <button
              type="button"
              disabled={cart.length === 0 || saleMutation.isPending}
              onClick={handleCompleteSale}
              className="w-full rounded-2xl bg-emerald-500 px-4 py-4 text-sm font-semibold text-slate-950 disabled:cursor-not-allowed disabled:opacity-60"
            >
              {saleMutation.isPending ? "Completing..." : "Complete Sale"}
            </button>
          </div>
        </div>

        <form onSubmit={handleCreateCustomer} className="rounded-3xl border border-slate-200 bg-white p-6 shadow-sm">
          <h3 className="text-xl font-semibold">Quick Customer</h3>
          <div className="mt-6 space-y-3">
            <input
              value={customerForm.name}
              onChange={(event) => setCustomerForm((state) => ({ ...state, name: event.target.value }))}
              placeholder="Customer name"
              className="w-full rounded-2xl border border-slate-200 bg-slate-50 px-4 py-3 text-sm"
            />
            <input
              value={customerForm.phone}
              onChange={(event) => setCustomerForm((state) => ({ ...state, phone: event.target.value }))}
              placeholder="Phone"
              className="w-full rounded-2xl border border-slate-200 bg-slate-50 px-4 py-3 text-sm"
            />
            <input
              value={customerForm.email}
              onChange={(event) => setCustomerForm((state) => ({ ...state, email: event.target.value }))}
              placeholder="Email"
              className="w-full rounded-2xl border border-slate-200 bg-slate-50 px-4 py-3 text-sm"
            />
            <button
              type="submit"
              disabled={customerMutation.isPending}
              className="w-full rounded-2xl bg-slate-950 px-4 py-3 text-sm font-semibold text-white"
            >
              {customerMutation.isPending ? "Saving..." : "Save Customer"}
            </button>
          </div>
        </form>
      </section>
    </div>
  );
}
