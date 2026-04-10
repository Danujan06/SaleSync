import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { FormEvent, ReactNode, useMemo, useState } from "react";
import {
  adjustStock,
  approveTransfer,
  createCategory,
  createProduct,
  createPurchaseOrder,
  createSupplier,
  createTransfer,
  getBranches,
  getCategories,
  getProducts,
  getPurchaseOrders,
  getStockLevels,
  getSuppliers,
  getTransfers
} from "../api/inventory";
import { useAuthStore } from "../store/auth-store";

type TabKey = "products" | "stock" | "suppliers" | "transfers" | "purchases";

const tabs: Array<{ key: TabKey; label: string }> = [
  { key: "products", label: "Products" },
  { key: "stock", label: "Stock" },
  { key: "suppliers", label: "Suppliers" },
  { key: "transfers", label: "Transfers" },
  { key: "purchases", label: "Purchases" }
];

export function InventoryPage() {
  const queryClient = useQueryClient();
  const user = useAuthStore((state) => state.user);
  const [activeTab, setActiveTab] = useState<TabKey>("products");
  const [selectedBranchId, setSelectedBranchId] = useState<number | undefined>(user?.branchId ?? undefined);
  const [productSearch, setProductSearch] = useState("");
  const [selectedCategoryId, setSelectedCategoryId] = useState<number | undefined>();

  const branchesQuery = useQuery({ queryKey: ["branches"], queryFn: getBranches });
  const categoriesQuery = useQuery({ queryKey: ["categories"], queryFn: getCategories });
  const suppliersQuery = useQuery({ queryKey: ["suppliers"], queryFn: getSuppliers });
  const productsQuery = useQuery({
    queryKey: ["products", selectedBranchId, selectedCategoryId, productSearch],
    queryFn: () => getProducts({ branchId: selectedBranchId, categoryId: selectedCategoryId, search: productSearch || undefined })
  });
  const stockQuery = useQuery({
    queryKey: ["stock-levels", selectedBranchId],
    queryFn: () => getStockLevels(selectedBranchId)
  });
  const transfersQuery = useQuery({ queryKey: ["transfers"], queryFn: getTransfers });
  const purchaseOrdersQuery = useQuery({
    queryKey: ["purchase-orders", selectedBranchId],
    queryFn: () => getPurchaseOrders(selectedBranchId)
  });

  const canManageInventory = useMemo(
    () =>
      !!user?.roles.some((role) =>
        ["SUPER_ADMIN", "BRANCH_MANAGER", "INVENTORY_STAFF"].includes(role)
      ),
    [user]
  );
  const canApproveTransfers = useMemo(
    () => !!user?.roles.some((role) => ["SUPER_ADMIN", "BRANCH_MANAGER"].includes(role)),
    [user]
  );

  const invalidateInventory = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ["categories"] }),
      queryClient.invalidateQueries({ queryKey: ["suppliers"] }),
      queryClient.invalidateQueries({ queryKey: ["products"] }),
      queryClient.invalidateQueries({ queryKey: ["stock-levels"] }),
      queryClient.invalidateQueries({ queryKey: ["transfers"] }),
      queryClient.invalidateQueries({ queryKey: ["purchase-orders"] })
    ]);
  };

  const categoryMutation = useMutation({
    mutationFn: createCategory,
    onSuccess: invalidateInventory
  });
  const supplierMutation = useMutation({
    mutationFn: createSupplier,
    onSuccess: invalidateInventory
  });
  const productMutation = useMutation({
    mutationFn: createProduct,
    onSuccess: invalidateInventory
  });
  const stockMutation = useMutation({
    mutationFn: adjustStock,
    onSuccess: invalidateInventory
  });
  const transferMutation = useMutation({
    mutationFn: createTransfer,
    onSuccess: invalidateInventory
  });
  const transferApprovalMutation = useMutation({
    mutationFn: approveTransfer,
    onSuccess: invalidateInventory
  });
  const purchaseOrderMutation = useMutation({
    mutationFn: createPurchaseOrder,
    onSuccess: invalidateInventory
  });

  const [categoryForm, setCategoryForm] = useState({ name: "", description: "" });
  const [supplierForm, setSupplierForm] = useState({ name: "", phone: "", email: "", address: "" });
  const [productForm, setProductForm] = useState({
    name: "",
    sku: "",
    barcode: "",
    categoryId: "",
    unit: "pcs",
    sellingPrice: "",
    costPrice: "",
    description: "",
    imageUrl: "",
    initialQuantity: "",
    reorderLevel: ""
  });
  const [stockForm, setStockForm] = useState({ productId: "", quantityDelta: "", reason: "" });
  const [transferForm, setTransferForm] = useState({ toBranchId: "", productId: "", quantity: "" });
  const [purchaseForm, setPurchaseForm] = useState({ supplierId: "", productId: "", quantity: "", unitCost: "" });

  function resetProductForm() {
    setProductForm({
      name: "",
      sku: "",
      barcode: "",
      categoryId: "",
      unit: "pcs",
      sellingPrice: "",
      costPrice: "",
      description: "",
      imageUrl: "",
      initialQuantity: "",
      reorderLevel: ""
    });
  }

  async function handleCategorySubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    await categoryMutation.mutateAsync(categoryForm);
    setCategoryForm({ name: "", description: "" });
  }

  async function handleSupplierSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    await supplierMutation.mutateAsync(supplierForm);
    setSupplierForm({ name: "", phone: "", email: "", address: "" });
  }

  async function handleProductSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    await productMutation.mutateAsync({
      name: productForm.name,
      sku: productForm.sku,
      barcode: productForm.barcode || undefined,
      categoryId: Number(productForm.categoryId),
      unit: productForm.unit,
      sellingPrice: Number(productForm.sellingPrice),
      costPrice: Number(productForm.costPrice),
      description: productForm.description || undefined,
      imageUrl: productForm.imageUrl || undefined,
      initialQuantity: productForm.initialQuantity ? Number(productForm.initialQuantity) : undefined,
      reorderLevel: productForm.reorderLevel ? Number(productForm.reorderLevel) : undefined
    });
    resetProductForm();
  }

  async function handleStockSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    await stockMutation.mutateAsync({
      productId: Number(stockForm.productId),
      branchId: selectedBranchId,
      quantityDelta: Number(stockForm.quantityDelta),
      reason: stockForm.reason
    });
    setStockForm({ productId: "", quantityDelta: "", reason: "" });
  }

  async function handleTransferSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    await transferMutation.mutateAsync({
      fromBranchId: selectedBranchId,
      toBranchId: Number(transferForm.toBranchId),
      items: [{ productId: Number(transferForm.productId), quantity: Number(transferForm.quantity) }]
    });
    setTransferForm({ toBranchId: "", productId: "", quantity: "" });
  }

  async function handlePurchaseSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    await purchaseOrderMutation.mutateAsync({
      supplierId: Number(purchaseForm.supplierId),
      branchId: selectedBranchId,
      items: [
        {
          productId: Number(purchaseForm.productId),
          quantity: Number(purchaseForm.quantity),
          unitCost: Number(purchaseForm.unitCost)
        }
      ]
    });
    setPurchaseForm({ supplierId: "", productId: "", quantity: "", unitCost: "" });
  }

  return (
    <div className="space-y-6">
      <section className="rounded-3xl border border-slate-200 bg-white p-8 shadow-sm">
        <div className="flex flex-col gap-4 lg:flex-row lg:items-end lg:justify-between">
          <div>
            <p className="text-sm font-semibold uppercase tracking-[0.25em] text-accent">Inventory</p>
            <h2 className="mt-2 text-3xl font-semibold tracking-tight">Inventory Management Workspace</h2>
            <p className="mt-3 max-w-3xl text-sm leading-6 text-slate-600">
              Manage products, stock levels, suppliers, transfers, and purchase receipts from one place.
            </p>
          </div>
          <div className="flex flex-wrap gap-3">
            {user?.roles.includes("SUPER_ADMIN") && (
              <select
                value={selectedBranchId ?? ""}
                onChange={(event) => setSelectedBranchId(event.target.value ? Number(event.target.value) : undefined)}
                className="rounded-2xl border border-slate-200 bg-slate-50 px-4 py-3 text-sm"
              >
                {(branchesQuery.data ?? []).map((branch) => (
                  <option key={branch.id} value={branch.id}>
                    {branch.name}
                  </option>
                ))}
              </select>
            )}
          </div>
        </div>
      </section>

      <section className="flex flex-wrap gap-3">
        {tabs.map((tab) => (
          <button
            key={tab.key}
            type="button"
            onClick={() => setActiveTab(tab.key)}
            className={`rounded-full px-4 py-2 text-sm font-semibold transition ${
              activeTab === tab.key
                ? "bg-slate-950 text-white"
                : "border border-slate-200 bg-white text-slate-700 hover:border-slate-400"
            }`}
          >
            {tab.label}
          </button>
        ))}
      </section>

      {activeTab === "products" && (
        <div className="grid gap-6 xl:grid-cols-[1.2fr_0.8fr]">
          <section className="rounded-3xl border border-slate-200 bg-white p-6 shadow-sm">
            <div className="flex flex-col gap-4 md:flex-row md:items-center md:justify-between">
              <h3 className="text-xl font-semibold">Products</h3>
              <div className="flex gap-3">
                <input
                  value={productSearch}
                  onChange={(event) => setProductSearch(event.target.value)}
                  placeholder="Search name, SKU, barcode"
                  className="rounded-2xl border border-slate-200 bg-slate-50 px-4 py-3 text-sm"
                />
                <select
                  value={selectedCategoryId ?? ""}
                  onChange={(event) => setSelectedCategoryId(event.target.value ? Number(event.target.value) : undefined)}
                  className="rounded-2xl border border-slate-200 bg-slate-50 px-4 py-3 text-sm"
                >
                  <option value="">All categories</option>
                  {(categoriesQuery.data ?? []).map((category) => (
                    <option key={category.id} value={category.id}>
                      {category.name}
                    </option>
                  ))}
                </select>
              </div>
            </div>

            <div className="mt-6 overflow-x-auto">
              <table className="min-w-full text-left text-sm">
                <thead className="text-slate-500">
                  <tr>
                    <th className="pb-3">Product</th>
                    <th className="pb-3">Category</th>
                    <th className="pb-3">SKU</th>
                    <th className="pb-3">Stock</th>
                    <th className="pb-3">Price</th>
                  </tr>
                </thead>
                <tbody>
                  {(productsQuery.data ?? []).map((product) => (
                    <tr key={product.id} className="border-t border-slate-100">
                      <td className="py-3">
                        <div className="font-medium">{product.name}</div>
                        <div className="text-xs text-slate-500">{product.barcode ?? "No barcode"}</div>
                      </td>
                      <td className="py-3">{product.categoryName}</td>
                      <td className="py-3">{product.sku}</td>
                      <td className="py-3">
                        <span className={product.branchQuantity <= product.reorderLevel ? "font-semibold text-amber-600" : ""}>
                          {product.branchQuantity}
                        </span>
                      </td>
                      <td className="py-3">{Number(product.sellingPrice).toFixed(2)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </section>

          <section className="space-y-6">
            <FormCard title="Create Category" onSubmit={handleCategorySubmit} disabled={!canManageInventory || categoryMutation.isPending}>
              <Input value={categoryForm.name} onChange={(value) => setCategoryForm((state) => ({ ...state, name: value }))} placeholder="Category name" />
              <Input value={categoryForm.description} onChange={(value) => setCategoryForm((state) => ({ ...state, description: value }))} placeholder="Description" />
              <SubmitButton label={categoryMutation.isPending ? "Saving..." : "Save Category"} disabled={!canManageInventory} />
            </FormCard>

            <FormCard title="Create Product" onSubmit={handleProductSubmit} disabled={!canManageInventory || productMutation.isPending}>
              <Input value={productForm.name} onChange={(value) => setProductForm((state) => ({ ...state, name: value }))} placeholder="Product name" />
              <Input value={productForm.sku} onChange={(value) => setProductForm((state) => ({ ...state, sku: value }))} placeholder="SKU" />
              <Input value={productForm.barcode} onChange={(value) => setProductForm((state) => ({ ...state, barcode: value }))} placeholder="Barcode" />
              <select
                value={productForm.categoryId}
                onChange={(event) => setProductForm((state) => ({ ...state, categoryId: event.target.value }))}
                className="w-full rounded-2xl border border-slate-200 bg-slate-50 px-4 py-3 text-sm"
              >
                <option value="">Select category</option>
                {(categoriesQuery.data ?? []).map((category) => (
                  <option key={category.id} value={category.id}>
                    {category.name}
                  </option>
                ))}
              </select>
              <div className="grid gap-3 md:grid-cols-2">
                <Input value={productForm.unit} onChange={(value) => setProductForm((state) => ({ ...state, unit: value }))} placeholder="Unit" />
                <Input value={productForm.reorderLevel} onChange={(value) => setProductForm((state) => ({ ...state, reorderLevel: value }))} placeholder="Reorder level" type="number" />
              </div>
              <div className="grid gap-3 md:grid-cols-2">
                <Input value={productForm.sellingPrice} onChange={(value) => setProductForm((state) => ({ ...state, sellingPrice: value }))} placeholder="Selling price" type="number" />
                <Input value={productForm.costPrice} onChange={(value) => setProductForm((state) => ({ ...state, costPrice: value }))} placeholder="Cost price" type="number" />
              </div>
              <Input value={productForm.initialQuantity} onChange={(value) => setProductForm((state) => ({ ...state, initialQuantity: value }))} placeholder="Initial quantity" type="number" />
              <Input value={productForm.description} onChange={(value) => setProductForm((state) => ({ ...state, description: value }))} placeholder="Description" />
              <SubmitButton label={productMutation.isPending ? "Saving..." : "Save Product"} disabled={!canManageInventory} />
            </FormCard>
          </section>
        </div>
      )}

      {activeTab === "stock" && (
        <div className="grid gap-6 xl:grid-cols-[1.2fr_0.8fr]">
          <section className="rounded-3xl border border-slate-200 bg-white p-6 shadow-sm">
            <h3 className="text-xl font-semibold">Stock Overview</h3>
            <div className="mt-6 grid gap-3">
              {(stockQuery.data ?? []).map((item) => (
                <div key={item.productId} className="rounded-2xl border border-slate-100 bg-slate-50 p-4">
                  <div className="flex items-center justify-between">
                    <div>
                      <p className="font-semibold">{item.productName}</p>
                      <p className="text-xs text-slate-500">{item.sku}</p>
                    </div>
                    <div className={`text-right ${item.lowStock ? "text-amber-600" : "text-slate-700"}`}>
                      <p className="text-lg font-semibold">{item.quantity}</p>
                      <p className="text-xs">Reorder at {item.reorderLevel}</p>
                    </div>
                  </div>
                </div>
              ))}
            </div>
          </section>
          <FormCard title="Adjust Stock" onSubmit={handleStockSubmit} disabled={!canManageInventory || stockMutation.isPending}>
            <select
              value={stockForm.productId}
              onChange={(event) => setStockForm((state) => ({ ...state, productId: event.target.value }))}
              className="w-full rounded-2xl border border-slate-200 bg-slate-50 px-4 py-3 text-sm"
            >
              <option value="">Select product</option>
              {(productsQuery.data ?? []).map((product) => (
                <option key={product.id} value={product.id}>
                  {product.name}
                </option>
              ))}
            </select>
            <Input value={stockForm.quantityDelta} onChange={(value) => setStockForm((state) => ({ ...state, quantityDelta: value }))} placeholder="Quantity delta, use negatives to reduce" type="number" />
            <Input value={stockForm.reason} onChange={(value) => setStockForm((state) => ({ ...state, reason: value }))} placeholder="Reason" />
            <SubmitButton label={stockMutation.isPending ? "Adjusting..." : "Adjust Stock"} disabled={!canManageInventory} />
          </FormCard>
        </div>
      )}

      {activeTab === "suppliers" && (
        <div className="grid gap-6 xl:grid-cols-[1.1fr_0.9fr]">
          <section className="rounded-3xl border border-slate-200 bg-white p-6 shadow-sm">
            <h3 className="text-xl font-semibold">Suppliers</h3>
            <div className="mt-6 grid gap-3">
              {(suppliersQuery.data ?? []).map((supplier) => (
                <div key={supplier.id} className="rounded-2xl border border-slate-100 bg-slate-50 p-4">
                  <p className="font-semibold">{supplier.name}</p>
                  <p className="text-sm text-slate-600">{supplier.phone ?? "No phone"} · {supplier.email ?? "No email"}</p>
                  <p className="text-xs text-slate-500">{supplier.address ?? "No address"}</p>
                </div>
              ))}
            </div>
          </section>
          <FormCard title="Create Supplier" onSubmit={handleSupplierSubmit} disabled={!canManageInventory || supplierMutation.isPending}>
            <Input value={supplierForm.name} onChange={(value) => setSupplierForm((state) => ({ ...state, name: value }))} placeholder="Supplier name" />
            <Input value={supplierForm.phone} onChange={(value) => setSupplierForm((state) => ({ ...state, phone: value }))} placeholder="Phone" />
            <Input value={supplierForm.email} onChange={(value) => setSupplierForm((state) => ({ ...state, email: value }))} placeholder="Email" />
            <Input value={supplierForm.address} onChange={(value) => setSupplierForm((state) => ({ ...state, address: value }))} placeholder="Address" />
            <SubmitButton label={supplierMutation.isPending ? "Saving..." : "Save Supplier"} disabled={!canManageInventory} />
          </FormCard>
        </div>
      )}

      {activeTab === "transfers" && (
        <div className="grid gap-6 xl:grid-cols-[1.15fr_0.85fr]">
          <section className="rounded-3xl border border-slate-200 bg-white p-6 shadow-sm">
            <h3 className="text-xl font-semibold">Transfer Queue</h3>
            <div className="mt-6 space-y-4">
              {(transfersQuery.data ?? []).map((transfer) => (
                <div key={transfer.id} className="rounded-2xl border border-slate-100 bg-slate-50 p-4">
                  <div className="flex items-center justify-between gap-4">
                    <div>
                      <p className="font-semibold">
                        {transfer.fromBranchName} to {transfer.toBranchName}
                      </p>
                      <p className="text-sm text-slate-600">
                        {transfer.items.map((item) => `${item.productName} x${item.quantity}`).join(", ")}
                      </p>
                    </div>
                    <div className="text-right">
                      <p className="text-sm font-semibold">{transfer.status}</p>
                      {transfer.status === "PENDING" && canApproveTransfers && (
                        <button
                          type="button"
                          onClick={() => transferApprovalMutation.mutate(transfer.id)}
                          className="mt-2 rounded-full bg-slate-900 px-3 py-1 text-xs font-semibold text-white"
                        >
                          Approve
                        </button>
                      )}
                    </div>
                  </div>
                </div>
              ))}
            </div>
          </section>
          <FormCard title="Create Transfer" onSubmit={handleTransferSubmit} disabled={!canManageInventory || transferMutation.isPending}>
            <select
              value={transferForm.toBranchId}
              onChange={(event) => setTransferForm((state) => ({ ...state, toBranchId: event.target.value }))}
              className="w-full rounded-2xl border border-slate-200 bg-slate-50 px-4 py-3 text-sm"
            >
              <option value="">Destination branch</option>
              {(branchesQuery.data ?? [])
                .filter((branch) => branch.id !== selectedBranchId)
                .map((branch) => (
                  <option key={branch.id} value={branch.id}>
                    {branch.name}
                  </option>
                ))}
            </select>
            <select
              value={transferForm.productId}
              onChange={(event) => setTransferForm((state) => ({ ...state, productId: event.target.value }))}
              className="w-full rounded-2xl border border-slate-200 bg-slate-50 px-4 py-3 text-sm"
            >
              <option value="">Select product</option>
              {(productsQuery.data ?? []).map((product) => (
                <option key={product.id} value={product.id}>
                  {product.name}
                </option>
              ))}
            </select>
            <Input value={transferForm.quantity} onChange={(value) => setTransferForm((state) => ({ ...state, quantity: value }))} placeholder="Quantity" type="number" />
            <SubmitButton label={transferMutation.isPending ? "Saving..." : "Create Transfer"} disabled={!canManageInventory} />
          </FormCard>
        </div>
      )}

      {activeTab === "purchases" && (
        <div className="grid gap-6 xl:grid-cols-[1.15fr_0.85fr]">
          <section className="rounded-3xl border border-slate-200 bg-white p-6 shadow-sm">
            <h3 className="text-xl font-semibold">Purchase Orders</h3>
            <div className="mt-6 space-y-4">
              {(purchaseOrdersQuery.data ?? []).map((order) => (
                <div key={order.id} className="rounded-2xl border border-slate-100 bg-slate-50 p-4">
                  <div className="flex items-center justify-between">
                    <div>
                      <p className="font-semibold">{order.supplierName}</p>
                      <p className="text-sm text-slate-600">{order.branchName}</p>
                      <p className="text-sm text-slate-500">
                        {order.items.map((item) => `${item.productName} x${item.quantity}`).join(", ")}
                      </p>
                    </div>
                    <div className="text-right">
                      <p className="font-semibold">{Number(order.totalAmount).toFixed(2)}</p>
                      <p className="text-xs text-slate-500">{order.status}</p>
                    </div>
                  </div>
                </div>
              ))}
            </div>
          </section>
          <FormCard title="Receive Goods" onSubmit={handlePurchaseSubmit} disabled={!canManageInventory || purchaseOrderMutation.isPending}>
            <select
              value={purchaseForm.supplierId}
              onChange={(event) => setPurchaseForm((state) => ({ ...state, supplierId: event.target.value }))}
              className="w-full rounded-2xl border border-slate-200 bg-slate-50 px-4 py-3 text-sm"
            >
              <option value="">Select supplier</option>
              {(suppliersQuery.data ?? []).map((supplier) => (
                <option key={supplier.id} value={supplier.id}>
                  {supplier.name}
                </option>
              ))}
            </select>
            <select
              value={purchaseForm.productId}
              onChange={(event) => setPurchaseForm((state) => ({ ...state, productId: event.target.value }))}
              className="w-full rounded-2xl border border-slate-200 bg-slate-50 px-4 py-3 text-sm"
            >
              <option value="">Select product</option>
              {(productsQuery.data ?? []).map((product) => (
                <option key={product.id} value={product.id}>
                  {product.name}
                </option>
              ))}
            </select>
            <div className="grid gap-3 md:grid-cols-2">
              <Input value={purchaseForm.quantity} onChange={(value) => setPurchaseForm((state) => ({ ...state, quantity: value }))} placeholder="Quantity" type="number" />
              <Input value={purchaseForm.unitCost} onChange={(value) => setPurchaseForm((state) => ({ ...state, unitCost: value }))} placeholder="Unit cost" type="number" />
            </div>
            <SubmitButton label={purchaseOrderMutation.isPending ? "Saving..." : "Receive Goods"} disabled={!canManageInventory} />
          </FormCard>
        </div>
      )}
    </div>
  );
}

function FormCard({
  title,
  children,
  onSubmit,
  disabled
}: {
  title: string;
  children: ReactNode;
  onSubmit: (event: FormEvent<HTMLFormElement>) => void;
  disabled?: boolean;
}) {
  return (
    <form onSubmit={onSubmit} className="rounded-3xl border border-slate-200 bg-white p-6 shadow-sm">
      <h3 className="text-xl font-semibold">{title}</h3>
      <div className={`mt-6 space-y-3 ${disabled ? "opacity-75" : ""}`}>{children}</div>
    </form>
  );
}

function Input({
  value,
  onChange,
  placeholder,
  type = "text"
}: {
  value: string;
  onChange: (value: string) => void;
  placeholder: string;
  type?: string;
}) {
  return (
    <input
      value={value}
      onChange={(event) => onChange(event.target.value)}
      placeholder={placeholder}
      type={type}
      className="w-full rounded-2xl border border-slate-200 bg-slate-50 px-4 py-3 text-sm"
    />
  );
}

function SubmitButton({ label, disabled }: { label: string; disabled?: boolean }) {
  return (
    <button
      type="submit"
      disabled={disabled}
      className="w-full rounded-2xl bg-slate-950 px-4 py-3 text-sm font-semibold text-white disabled:cursor-not-allowed disabled:opacity-60"
    >
      {label}
    </button>
  );
}
