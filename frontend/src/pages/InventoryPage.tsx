import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { isAxiosError } from "axios";
import { FormEvent, ReactNode, useEffect, useMemo, useRef, useState } from "react";
import {
  adjustStock,
  approveTransfer,
  commitProductImport,
  createCategory,
  createProduct,
  createPurchaseOrder,
  createSupplier,
  createTransfer,
  downloadProductImportTemplate,
  getBranches,
  getCategories,
  getProducts,
  getPurchaseOrders,
  getStockLevels,
  getSuppliers,
  getTransfers,
  previewProductImport
} from "../api/inventory";
import { useAuthStore } from "../store/auth-store";
import type { ProductImportCommitResponse, ProductImportPreviewResponse } from "../types/inventory";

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
  const importFileInputRef = useRef<HTMLInputElement | null>(null);
  const user = useAuthStore((state) => state.user);
  const activeBranchId = useAuthStore((state) => state.activeBranchId);
  const [activeTab, setActiveTab] = useState<TabKey>("products");
  const [selectedBranchId, setSelectedBranchId] = useState<number | undefined>(activeBranchId ?? user?.branchId ?? undefined);
  const [productSearch, setProductSearch] = useState("");
  const [selectedCategoryId, setSelectedCategoryId] = useState<number | undefined>();

  useEffect(() => {
    setSelectedBranchId(activeBranchId ?? user?.branchId ?? undefined);
  }, [activeBranchId, user?.branchId]);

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
    onSuccess: async (createdCategory) => {
      queryClient.setQueryData(["categories"], (current: Array<{ id: number; name: string; description: string | null }> | undefined) => {
        const next = [...(current ?? []).filter((category) => category.id !== createdCategory.id), createdCategory];
        return next.sort((left, right) => left.name.localeCompare(right.name));
      });
      await invalidateInventory();
    }
  });
  const supplierMutation = useMutation({
    mutationFn: createSupplier,
    onSuccess: async (createdSupplier) => {
      queryClient.setQueryData(["suppliers"], (current: Array<{ id: number; name: string; phone: string | null; email: string | null; address: string | null }> | undefined) => {
        const next = [...(current ?? []).filter((supplier) => supplier.id !== createdSupplier.id), createdSupplier];
        return next.sort((left, right) => left.name.localeCompare(right.name));
      });
      await invalidateInventory();
    }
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
  const importPreviewMutation = useMutation({
    mutationFn: previewProductImport
  });
  const importCommitMutation = useMutation({
    mutationFn: commitProductImport,
    onSuccess: async () => {
      await invalidateInventory();
    }
  });

  const [categoryForm, setCategoryForm] = useState({ name: "", description: "" });
  const [categoryFormError, setCategoryFormError] = useState<string | null>(null);
  const [supplierForm, setSupplierForm] = useState({ name: "", phone: "", email: "", address: "" });
  const [supplierFormError, setSupplierFormError] = useState<string | null>(null);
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
  const [productFormError, setProductFormError] = useState<string | null>(null);
  const [stockForm, setStockForm] = useState({ productId: "", quantityDelta: "", reason: "" });
  const [stockFormError, setStockFormError] = useState<string | null>(null);
  const [transferForm, setTransferForm] = useState({ toBranchId: "", productId: "", quantity: "" });
  const [transferFormError, setTransferFormError] = useState<string | null>(null);
  const [purchaseForm, setPurchaseForm] = useState({ supplierId: "", productId: "", quantity: "", unitCost: "" });
  const [purchaseFormError, setPurchaseFormError] = useState<string | null>(null);
  const [importFile, setImportFile] = useState<File | null>(null);
  const [importPreview, setImportPreview] = useState<ProductImportPreviewResponse | null>(null);
  const [importError, setImportError] = useState<string | null>(null);
  const [importSuccess, setImportSuccess] = useState<ProductImportCommitResponse | null>(null);
  const [templateDownloadError, setTemplateDownloadError] = useState<string | null>(null);
  const [selectedImportRows, setSelectedImportRows] = useState<number[]>([]);

  const validImportRows = useMemo(
    () => importPreview?.rows.filter((row) => row.status === "VALID") ?? [],
    [importPreview]
  );
  const invalidImportRows = useMemo(
    () => importPreview?.rows.filter((row) => row.status === "INVALID") ?? [],
    [importPreview]
  );
  const selectedValidImportRows = useMemo(
    () => validImportRows.filter((row) => selectedImportRows.includes(row.rowNumber)),
    [selectedImportRows, validImportRows]
  );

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
    setProductFormError(null);
  }

  function buildPreviewResponse(rows: ProductImportPreviewResponse["rows"]): ProductImportPreviewResponse {
    const validRows = rows.filter((row) => row.status === "VALID").length;
    return {
      totalRows: rows.length,
      validRows,
      invalidRows: rows.length - validRows,
      fileErrors: [],
      rows
    };
  }

  function resetImportState() {
    setImportFile(null);
    setImportPreview(null);
    setImportError(null);
    setImportSuccess(null);
    setTemplateDownloadError(null);
    setSelectedImportRows([]);
    if (importFileInputRef.current) {
      importFileInputRef.current.value = "";
    }
  }

  function toggleImportRowSelection(rowNumber: number) {
    setSelectedImportRows((current) =>
      current.includes(rowNumber) ? current.filter((value) => value !== rowNumber) : [...current, rowNumber]
    );
    setImportError(null);
  }

  function selectAllValidImportRows() {
    setSelectedImportRows(validImportRows.map((row) => row.rowNumber));
    setImportError(null);
  }

  function clearImportRowSelection() {
    setSelectedImportRows([]);
    setImportError(null);
  }

  function getUniqueImportErrors(errors: string[]) {
    return [...new Set(errors.map((error) => error.trim()).filter(Boolean))];
  }

  function downloadFailedImportRows() {
    if (invalidImportRows.length === 0) {
      return;
    }

    const headers = [
      "rowNumber",
      "status",
      "operation",
      "errors",
      "sku",
      "name",
      "barcode",
      "categoryId",
      "categoryName",
      "unit",
      "sellingPrice",
      "costPrice",
      "description",
      "imageUrl",
      "branchId",
      "branchName",
      "quantity",
      "reorderLevel"
    ];
    const escapeCsvValue = (value: string | number | null | undefined) =>
      `"${String(value ?? "").replace(/"/g, "\"\"")}"`;
    const lines = invalidImportRows.map((row) =>
      [
        row.rowNumber,
        row.status,
        row.operation,
        getUniqueImportErrors(row.errors).join(" | "),
        row.payload.sku,
        row.payload.name,
        row.payload.barcode,
        row.payload.categoryId,
        row.payload.categoryName,
        row.payload.unit,
        row.payload.sellingPrice,
        row.payload.costPrice,
        row.payload.description,
        row.payload.imageUrl,
        row.payload.branchId,
        row.payload.branchName,
        row.payload.quantity,
        row.payload.reorderLevel
      ]
        .map(escapeCsvValue)
        .join(",")
    );
    const csv = [headers.join(","), ...lines].join("\n");
    const blob = new Blob([csv], { type: "text/csv;charset=utf-8;" });
    const url = window.URL.createObjectURL(blob);
    const link = document.createElement("a");
    link.href = url;
    link.download = "product-import-failed-rows.csv";
    document.body.appendChild(link);
    link.click();
    link.remove();
    window.URL.revokeObjectURL(url);
  }

  async function handleCategorySubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setCategoryFormError(null);
    const trimmedName = categoryForm.name.trim();
    const trimmedDescription = categoryForm.description.trim();

    if (!trimmedName) {
      setCategoryFormError("Category name is required.");
      return;
    }

    try {
      await categoryMutation.mutateAsync({
        name: trimmedName,
        description: trimmedDescription || undefined
      });
      setCategoryForm({ name: "", description: "" });
      setCategoryFormError(null);
    } catch (error) {
      if (isAxiosError<{ message?: string }>(error)) {
        const status = error.response?.status;
        if (status === 401 || status === 403) {
          setCategoryFormError("Your session is no longer allowed to create categories. Please sign out and sign back in with a real account.");
          return;
        }
        setCategoryFormError(error.response?.data?.message ?? "Unable to save category right now.");
      } else {
        setCategoryFormError("Unable to save category right now.");
      }
    }
  }

  async function handleSupplierSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSupplierFormError(null);
    if (!supplierForm.name.trim()) {
      setSupplierFormError("Supplier name is required.");
      return;
    }
    await supplierMutation.mutateAsync(supplierForm);
    setSupplierForm({ name: "", phone: "", email: "", address: "" });
    setSupplierFormError(null);
  }

  async function handleProductSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setProductFormError(null);

    if (
      !productForm.name.trim() ||
      !productForm.sku.trim() ||
      !productForm.categoryId ||
      !productForm.unit.trim() ||
      productForm.sellingPrice === "" ||
      productForm.costPrice === ""
    ) {
      setProductFormError("Product name, SKU, category, unit, selling price, and cost price are required.");
      return;
    }

    const sellingPrice = Number(productForm.sellingPrice);
    const costPrice = Number(productForm.costPrice);
    const initialQuantity = productForm.initialQuantity ? Number(productForm.initialQuantity) : undefined;
    const reorderLevel = productForm.reorderLevel ? Number(productForm.reorderLevel) : undefined;

    if (!Number.isInteger(sellingPrice) || !Number.isInteger(costPrice)) {
      setProductFormError("Selling price and cost price must be whole numbers.");
      return;
    }

    if (sellingPrice < 0 || costPrice < 0 || (initialQuantity != null && initialQuantity < 0) || (reorderLevel != null && reorderLevel < 0)) {
      setProductFormError("Selling price, cost price, initial quantity, and reorder level must be zero or greater.");
      return;
    }

    await productMutation.mutateAsync({
      name: productForm.name,
      sku: productForm.sku,
      barcode: productForm.barcode || undefined,
      categoryId: Number(productForm.categoryId),
      unit: productForm.unit,
      sellingPrice,
      costPrice,
      description: productForm.description || undefined,
      imageUrl: productForm.imageUrl || undefined,
      initialQuantity,
      reorderLevel
    });
    resetProductForm();
  }

  async function handleStockSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setStockFormError(null);
    if (!stockForm.productId || stockForm.quantityDelta === "" || !stockForm.reason.trim()) {
      setStockFormError("Product, quantity delta, and reason are required.");
      return;
    }
    await stockMutation.mutateAsync({
      productId: Number(stockForm.productId),
      branchId: selectedBranchId,
      quantityDelta: Number(stockForm.quantityDelta),
      reason: stockForm.reason
    });
    setStockForm({ productId: "", quantityDelta: "", reason: "" });
    setStockFormError(null);
  }

  async function handleTransferSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setTransferFormError(null);
    if (!transferForm.toBranchId || !transferForm.productId || Number(transferForm.quantity) <= 0) {
      setTransferFormError("Destination branch, product, and a quantity greater than zero are required.");
      return;
    }
    await transferMutation.mutateAsync({
      fromBranchId: selectedBranchId,
      toBranchId: Number(transferForm.toBranchId),
      items: [{ productId: Number(transferForm.productId), quantity: Number(transferForm.quantity) }]
    });
    setTransferForm({ toBranchId: "", productId: "", quantity: "" });
    setTransferFormError(null);
  }

  async function handlePurchaseSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setPurchaseFormError(null);
    if (
      !purchaseForm.supplierId ||
      !purchaseForm.productId ||
      Number(purchaseForm.quantity) <= 0 ||
      purchaseForm.unitCost === ""
    ) {
      setPurchaseFormError("Supplier, product, quantity, and unit cost are required.");
      return;
    }
    if (!Number.isInteger(Number(purchaseForm.unitCost))) {
      setPurchaseFormError("Unit cost must be a whole number.");
      return;
    }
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
    setPurchaseFormError(null);
  }

  async function handleImportPreview(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setImportError(null);
    setImportSuccess(null);

    if (!importFile) {
      setImportError("Please choose an .xlsx file to preview.");
      return;
    }

    try {
      const preview = await importPreviewMutation.mutateAsync(importFile);
      setImportPreview(preview);
      setSelectedImportRows(preview.rows.filter((row) => row.status === "VALID").map((row) => row.rowNumber));
      if (preview.fileErrors.length > 0) {
        setImportError(preview.fileErrors.join(" "));
      } else if (preview.validRows === 0) {
        setImportError("No valid rows were found in the uploaded file.");
      } else if (preview.invalidRows > 0) {
        setImportError("Some rows are invalid. Download the failed rows if needed, then choose which valid rows to commit.");
      }
    } catch (error) {
      if (isAxiosError<{ message?: string }>(error)) {
        setImportError(error.response?.data?.message ?? "Unable to preview the import file right now.");
      } else {
        setImportError("Unable to preview the import file right now.");
      }
      setImportPreview(null);
    }
  }

  async function handleImportCommit() {
    if (!importPreview) {
      setImportError("Preview the Excel sheet before importing.");
      return;
    }

    if (importPreview.fileErrors.length > 0 || importPreview.validRows === 0) {
      setImportError("This preview cannot be committed until the file-level issues are fixed.");
      return;
    }

    if (selectedValidImportRows.length === 0) {
      setImportError("Select at least one valid row to commit.");
      return;
    }

    try {
      const committedRowNumbers = new Set(selectedValidImportRows.map((row) => row.rowNumber));
      const result = await importCommitMutation.mutateAsync(selectedValidImportRows.map((row) => row.payload));
      setImportSuccess(result);
      setImportError(null);
      const remainingRows = importPreview.rows.filter((row) => !committedRowNumbers.has(row.rowNumber));
      setImportPreview(remainingRows.length > 0 ? buildPreviewResponse(remainingRows) : null);
      setSelectedImportRows([]);
      if (remainingRows.length === 0 && importFileInputRef.current) {
        importFileInputRef.current.value = "";
        setImportFile(null);
      }
    } catch (error) {
      if (isAxiosError<{ message?: string }>(error)) {
        setImportError(error.response?.data?.message ?? "Unable to import the Excel sheet right now.");
      } else {
        setImportError("Unable to import the Excel sheet right now.");
      }
    }
  }

  async function handleTemplateDownload() {
    setTemplateDownloadError(null);
    try {
      const blob = await downloadProductImportTemplate();
      const url = window.URL.createObjectURL(blob);
      const link = document.createElement("a");
      link.href = url;
      link.download = "product-import-template.xlsx";
      document.body.appendChild(link);
      link.click();
      link.remove();
      window.URL.revokeObjectURL(url);
    } catch (error) {
      if (isAxiosError<{ message?: string }>(error)) {
        setTemplateDownloadError(error.response?.data?.message ?? "Unable to download the template right now.");
      } else {
        setTemplateDownloadError("Unable to download the template right now.");
      }
    }
  }

  return (
    <div className="space-y-6">
      <section className="glass-panel p-8">
        <div className="flex flex-col gap-4 lg:flex-row lg:items-end lg:justify-between">
          <div>
            <p className="metric-label">Inventory</p>
            <h2 className="mt-2 text-3xl font-semibold tracking-tight">Stock & Supply Center</h2>
            <p className="mt-3 max-w-3xl text-sm leading-6 text-[rgba(47,73,112,0.8)]">
              Keep products, stock levels, suppliers, branch transfers, and received goods organized in one place.
            </p>
          </div>
          <div className="flex flex-wrap gap-3">
            {selectedBranchId && (
              <div className="glass-subtle px-4 py-3 text-sm text-[rgba(47,73,112,0.78)]">
                Working branch: <span className="font-semibold">{(branchesQuery.data ?? []).find((branch) => branch.id === selectedBranchId)?.name ?? user?.branchName ?? "Selected branch"}</span>
              </div>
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
            className={`px-4 py-2 text-sm font-semibold transition ${
              activeTab === tab.key
                ? "shell-chip-active"
                : "shell-chip hover:border-[rgba(79,124,255,0.24)]"
            }`}
          >
            {tab.label}
          </button>
        ))}
      </section>

      {activeTab === "products" && (
        <div className="grid gap-6 xl:grid-cols-[1.2fr_0.8fr]">
          <section className="glass-panel p-6">
            <div className="flex flex-col gap-4 md:flex-row md:items-center md:justify-between">
              <h3 className="text-xl font-semibold">Products</h3>
              <div className="flex w-full flex-col gap-3 md:w-auto md:min-w-[28rem] md:flex-row md:items-center">
                <div className="relative md:min-w-[14rem] md:flex-1">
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
                    value={productSearch}
                    onChange={(event) => setProductSearch(event.target.value)}
                    placeholder="Search name, SKU, barcode"
                    className="app-input pl-11"
                  />
                </div>
                <select
                  value={selectedCategoryId ?? ""}
                  onChange={(event) => setSelectedCategoryId(event.target.value ? Number(event.target.value) : undefined)}
                  className="app-select md:min-w-[12.5rem]"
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

            <div className="warm-scroll mt-6 overflow-x-auto">
              <table className="min-w-full text-left text-sm">
                <thead className="text-[rgba(47,73,112,0.64)]">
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
                    <tr key={product.id} className="border-t border-[rgba(47,73,112,0.08)]">
                      <td className="py-3">
                        <div className="font-medium">{product.name}</div>
                        <div className="text-xs text-[rgba(47,73,112,0.58)]">{product.barcode ?? "No barcode"}</div>
                      </td>
                      <td className="py-3">{product.categoryName}</td>
                      <td className="py-3">{product.sku}</td>
                      <td className="py-3">
                        <span className={product.branchQuantity <= product.reorderLevel ? "font-semibold text-plum" : ""}>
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
              <p className="text-sm text-[rgba(47,73,112,0.72)]">
                Required field: <span className="font-semibold">Category name</span>
              </p>
              <label className="block">
                <span className="mb-2 block text-sm font-medium text-cocoa">Category name *</span>
                <Input
                  value={categoryForm.name}
                  onChange={(value) => setCategoryForm((state) => ({ ...state, name: value }))}
                  placeholder="Enter category name"
                  required
                />
              </label>
              <label className="block">
                <span className="mb-2 block text-sm font-medium text-cocoa">Description</span>
                <Input
                  value={categoryForm.description}
                  onChange={(value) => setCategoryForm((state) => ({ ...state, description: value }))}
                  placeholder="Enter description (optional)"
                />
              </label>
              {categoryFormError && (
                <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
                  {categoryFormError}
                </div>
              )}
              <SubmitButton label={categoryMutation.isPending ? "Saving..." : "Save Category"} disabled={!canManageInventory} />
            </FormCard>

            <FormCard title="Create Product" onSubmit={handleProductSubmit} disabled={!canManageInventory || productMutation.isPending}>
              <p className="text-sm text-[rgba(47,73,112,0.72)]">
                Required fields: <span className="font-semibold">Product name</span>, <span className="font-semibold">SKU</span>, <span className="font-semibold">Category</span>, <span className="font-semibold">Unit</span>, <span className="font-semibold">Selling price</span>, and <span className="font-semibold">Cost price</span>
              </p>
              <Input value={productForm.name} onChange={(value) => setProductForm((state) => ({ ...state, name: value }))} placeholder="Product name *" required />
              <Input value={productForm.sku} onChange={(value) => setProductForm((state) => ({ ...state, sku: value }))} placeholder="SKU *" required />
              <Input value={productForm.barcode} onChange={(value) => setProductForm((state) => ({ ...state, barcode: value }))} placeholder="Barcode (optional)" />
              <select
                value={productForm.categoryId}
                onChange={(event) => setProductForm((state) => ({ ...state, categoryId: event.target.value }))}
                className="app-select"
                required
              >
                <option value="">Select category *</option>
                {(categoriesQuery.data ?? []).map((category) => (
                  <option key={category.id} value={category.id}>
                    {category.name}
                  </option>
                ))}
              </select>
              <div className="grid gap-3 md:grid-cols-2">
                <Input value={productForm.unit} onChange={(value) => setProductForm((state) => ({ ...state, unit: value }))} placeholder="Unit *" required />
                <Input value={productForm.reorderLevel} onChange={(value) => setProductForm((state) => ({ ...state, reorderLevel: value }))} placeholder="Reorder level (optional)" type="number" min={0} step="1" />
              </div>
              <div className="grid gap-3 md:grid-cols-2">
                <Input value={productForm.sellingPrice} onChange={(value) => setProductForm((state) => ({ ...state, sellingPrice: value }))} placeholder="Selling price *" type="number" min={0} step="1" required />
                <Input value={productForm.costPrice} onChange={(value) => setProductForm((state) => ({ ...state, costPrice: value }))} placeholder="Cost price *" type="number" min={0} step="1" required />
              </div>
              <Input value={productForm.initialQuantity} onChange={(value) => setProductForm((state) => ({ ...state, initialQuantity: value }))} placeholder="Initial quantity (optional)" type="number" min={0} step="1" />
              <Input value={productForm.description} onChange={(value) => setProductForm((state) => ({ ...state, description: value }))} placeholder="Description (optional)" />
              {productFormError && (
                <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
                  {productFormError}
                </div>
              )}
              <SubmitButton label={productMutation.isPending ? "Saving..." : "Save Product"} disabled={!canManageInventory} />
            </FormCard>

            <FormCard title="Bulk Import Products" onSubmit={handleImportPreview} disabled={!canManageInventory || importPreviewMutation.isPending || importCommitMutation.isPending}>
              <div className="flex items-start justify-between gap-4">
                <p className="text-sm text-[rgba(47,73,112,0.72)]">
                Upload a single <span className="font-semibold">.xlsx</span> sheet to create or update products across branches. Required columns: <span className="font-semibold">sku</span>, <span className="font-semibold">name</span>, <span className="font-semibold">category</span>, <span className="font-semibold">unit</span>, <span className="font-semibold">sellingPrice</span>, <span className="font-semibold">costPrice</span>, <span className="font-semibold">quantity</span>, and either <span className="font-semibold">branchId</span> or <span className="font-semibold">branchName</span>. Uploaded quantities are added to the branch's current stock.
                </p>
                <button
                  type="button"
                  onClick={resetImportState}
                  className="inline-flex h-11 w-11 shrink-0 items-center justify-center rounded-full border border-[rgba(47,73,112,0.14)] bg-[rgba(255,255,255,0.8)] text-[rgba(47,73,112,0.72)] shadow-sm transition hover:border-[rgba(79,124,255,0.3)] hover:text-[rgba(79,124,255,1)] hover:shadow-[0_12px_24px_rgba(79,124,255,0.16)]"
                  aria-label="Reset import"
                  title="Reset import"
                >
                  <svg
                    xmlns="http://www.w3.org/2000/svg"
                    viewBox="0 0 24 24"
                    fill="none"
                    stroke="currentColor"
                    strokeWidth="1.9"
                    className="h-5 w-5"
                    aria-hidden="true"
                  >
                    <path strokeLinecap="round" strokeLinejoin="round" d="M21 12a9 9 0 1 1-2.64-6.36" />
                    <path strokeLinecap="round" strokeLinejoin="round" d="M21 3v6h-6" />
                  </svg>
                </button>
              </div>
              <div className="grid gap-3 md:grid-cols-[1fr_auto]">
                <label className="group flex cursor-pointer items-center justify-between gap-4 rounded-[1.7rem] border border-[rgba(47,73,112,0.12)] bg-[linear-gradient(135deg,rgba(255,255,255,0.75),rgba(235,242,255,0.9))] px-4 py-4 shadow-sm transition hover:border-[rgba(79,124,255,0.32)] hover:shadow-[0_18px_34px_rgba(79,124,255,0.12)]">
                  <div className="min-w-0">
                    <p className="text-sm font-semibold text-cocoa">Choose Excel File</p>
                    <p className="truncate text-xs text-[rgba(47,73,112,0.62)]">
                      {importFile ? importFile.name : "No file selected yet. Upload a .xlsx inventory sheet."}
                    </p>
                  </div>
                  <span className="btn-secondary shrink-0 px-4 py-2">Browse</span>
                  <input
                    ref={importFileInputRef}
                    type="file"
                    accept=".xlsx"
                    onChange={(event) => {
                      setImportFile(event.target.files?.[0] ?? null);
                      setImportPreview(null);
                      setImportError(null);
                      setImportSuccess(null);
                      setTemplateDownloadError(null);
                      setSelectedImportRows([]);
                    }}
                    className="sr-only"
                  />
                </label>
                <button
                  type="button"
                  onClick={handleTemplateDownload}
                  className="btn-secondary w-full md:w-auto"
                >
                  Download Sample File
                </button>
              </div>
              {templateDownloadError && (
                <div className="rounded-2xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-800">
                  {templateDownloadError}
                </div>
              )}
              {importSuccess && (
                <div className="overflow-hidden rounded-[1.8rem] border border-emerald-200 bg-[linear-gradient(135deg,rgba(236,253,245,0.98),rgba(209,250,229,0.92))] shadow-[0_20px_40px_rgba(16,185,129,0.16)]">
                  <div className="flex items-start gap-3 border-b border-emerald-200/70 px-5 py-4">
                    <div className="mt-0.5 flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-emerald-600 text-white shadow-[0_10px_20px_rgba(5,150,105,0.25)]">
                      <svg
                        xmlns="http://www.w3.org/2000/svg"
                        viewBox="0 0 24 24"
                        fill="none"
                        stroke="currentColor"
                        strokeWidth="2.2"
                        className="h-5 w-5"
                        aria-hidden="true"
                      >
                        <path strokeLinecap="round" strokeLinejoin="round" d="M5 13l4 4L19 7" />
                      </svg>
                    </div>
                    <div className="min-w-0">
                      <p className="text-sm font-semibold uppercase tracking-[0.2em] text-emerald-700">Import Completed</p>
                      <p className="mt-1 text-base font-semibold text-emerald-950">
                        {importSuccess.totalRowsProcessed} selected rows were imported successfully.
                      </p>
                      <p className="mt-1 text-sm text-emerald-800">
                        Your inventory data has been updated and the preview has been refreshed accordingly.
                      </p>
                    </div>
                  </div>
                  <div className="grid gap-3 px-5 py-4 md:grid-cols-3">
                    <div className="rounded-2xl border border-emerald-200/80 bg-white/60 px-4 py-3">
                      <p className="text-xs font-semibold uppercase tracking-[0.16em] text-emerald-700">Created</p>
                      <p className="mt-2 text-2xl font-semibold text-emerald-950">{importSuccess.createdProductCount}</p>
                      <p className="mt-1 text-xs text-emerald-800">New product records added</p>
                    </div>
                    <div className="rounded-2xl border border-emerald-200/80 bg-white/60 px-4 py-3">
                      <p className="text-xs font-semibold uppercase tracking-[0.16em] text-emerald-700">Updated</p>
                      <p className="mt-2 text-2xl font-semibold text-emerald-950">{importSuccess.updatedProductCount}</p>
                      <p className="mt-1 text-xs text-emerald-800">Existing products refreshed</p>
                    </div>
                    <div className="rounded-2xl border border-emerald-200/80 bg-white/60 px-4 py-3">
                      <p className="text-xs font-semibold uppercase tracking-[0.16em] text-emerald-700">Stock Synced</p>
                      <p className="mt-2 text-2xl font-semibold text-emerald-950">{importSuccess.branchStockUpdatedCount}</p>
                      <p className="mt-1 text-xs text-emerald-800">Branch stock rows updated</p>
                    </div>
                  </div>
                </div>
              )}
              {importError && (
                <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
                  {importError}
                </div>
              )}
              {importPreview && (
                <div className="space-y-3">
                  <div className="rounded-2xl border border-[rgba(47,73,112,0.12)] bg-[rgba(255,255,255,0.55)] px-4 py-3 text-sm text-[rgba(47,73,112,0.78)]">
                    Preview summary: {importPreview.validRows} valid / {importPreview.invalidRows} invalid / {importPreview.totalRows} total rows
                  </div>
                  <div className="flex flex-wrap gap-3">
                    <button
                      type="button"
                      onClick={selectAllValidImportRows}
                      disabled={validImportRows.length === 0}
                      className="btn-secondary"
                    >
                      Select All Valid
                    </button>
                    <button
                      type="button"
                      onClick={clearImportRowSelection}
                      disabled={selectedImportRows.length === 0}
                      className="btn-secondary"
                    >
                      Clear Selection
                    </button>
                    <button
                      type="button"
                      onClick={downloadFailedImportRows}
                      disabled={invalidImportRows.length === 0}
                      className="btn-secondary"
                    >
                      Download Failed Rows
                    </button>
                  </div>
                  <div className="rounded-2xl border border-[rgba(47,73,112,0.08)] bg-[rgba(255,255,255,0.52)] px-4 py-3 text-sm text-[rgba(47,73,112,0.78)]">
                    Selected for commit: {selectedValidImportRows.length} of {validImportRows.length} valid rows
                  </div>
                  <div className="warm-scroll overflow-x-auto rounded-2xl border border-[rgba(47,73,112,0.08)] bg-[rgba(255,255,255,0.52)]">
                    <table className="min-w-full text-left text-sm">
                      <thead className="bg-[rgba(250,246,239,0.85)] text-[rgba(47,73,112,0.7)]">
                        <tr>
                          <th className="px-4 py-3">Commit</th>
                          <th className="px-4 py-3">Row</th>
                          <th className="px-4 py-3">Status</th>
                          <th className="px-4 py-3">Operation</th>
                          <th className="px-4 py-3">SKU</th>
                          <th className="px-4 py-3">Branch</th>
                          <th className="px-4 py-3">Category</th>
                          <th className="px-4 py-3">Quantity</th>
                          <th className="px-4 py-3">Errors</th>
                        </tr>
                      </thead>
                      <tbody>
                        {importPreview.rows.map((row) => (
                          <tr key={row.rowNumber} className="border-t border-[rgba(47,73,112,0.08)] align-top">
                            <td className="px-4 py-3">
                              <input
                                type="checkbox"
                                checked={selectedImportRows.includes(row.rowNumber)}
                                onChange={() => toggleImportRowSelection(row.rowNumber)}
                                disabled={row.status !== "VALID" || importCommitMutation.isPending}
                                className="h-4 w-4 rounded border-[rgba(47,73,112,0.24)] text-[rgba(79,124,255,1)] focus:ring-[rgba(79,124,255,0.3)]"
                                aria-label={`Select row ${row.rowNumber} for commit`}
                              />
                            </td>
                            <td className="px-4 py-3">{row.rowNumber}</td>
                            <td className="px-4 py-3">
                              <span className={row.status === "VALID" ? "font-semibold text-emerald-700" : "font-semibold text-rose-700"}>
                                {row.status}
                              </span>
                            </td>
                            <td className="px-4 py-3">{row.operation}</td>
                            <td className="px-4 py-3">{row.payload.sku || "—"}</td>
                            <td className="px-4 py-3">{row.payload.branchName ?? row.payload.branchId ?? "—"}</td>
                            <td className="px-4 py-3">{row.payload.categoryName ?? row.payload.categoryId ?? "—"}</td>
                            <td className="px-4 py-3">{row.payload.quantity ?? "—"}</td>
                            <td className="px-4 py-3 text-xs text-[rgba(47,73,112,0.72)]">
                              {row.errors.length > 0 ? getUniqueImportErrors(row.errors).join(" ") : "Ready to import"}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                  <button
                    type="button"
                    onClick={handleImportCommit}
                    disabled={!canManageInventory || importCommitMutation.isPending || importPreview.fileErrors.length > 0 || selectedValidImportRows.length === 0}
                    className="btn-primary w-full disabled:cursor-not-allowed disabled:opacity-60"
                  >
                    {importCommitMutation.isPending ? "Importing..." : `Commit Selected Rows (${selectedValidImportRows.length})`}
                  </button>
                </div>
              )}
              <SubmitButton label={importPreviewMutation.isPending ? "Previewing..." : "Preview Excel Import"} disabled={!canManageInventory || !importFile} />
            </FormCard>
          </section>
        </div>
      )}

      {activeTab === "stock" && (
        <div className="grid gap-6 xl:grid-cols-[1.2fr_0.8fr]">
          <section className="glass-panel p-6">
            <h3 className="text-xl font-semibold">Stock Overview</h3>
            <div className="mt-6 grid gap-3">
              {(stockQuery.data ?? []).map((item) => (
                <div key={item.productId} className="glass-subtle p-4">
                  <div className="flex items-center justify-between">
                    <div>
                      <p className="font-semibold">{item.productName}</p>
                      <p className="text-xs text-[rgba(47,73,112,0.58)]">{item.sku}</p>
                    </div>
                    <div className={`text-right ${item.lowStock ? "text-plum" : "text-cocoa"}`}>
                      <p className="text-lg font-semibold">{item.quantity}</p>
                      <p className="text-xs">Reorder at {item.reorderLevel}</p>
                    </div>
                  </div>
                </div>
              ))}
            </div>
          </section>
          <FormCard title="Adjust Stock" onSubmit={handleStockSubmit} disabled={!canManageInventory || stockMutation.isPending}>
            <p className="text-sm text-[rgba(47,73,112,0.72)]">
              Required fields: <span className="font-semibold">Product</span>, <span className="font-semibold">Quantity delta</span>, and <span className="font-semibold">Reason</span>
            </p>
            <select
              value={stockForm.productId}
              onChange={(event) => setStockForm((state) => ({ ...state, productId: event.target.value }))}
              className="app-select"
              required
            >
              <option value="">Select product *</option>
              {(productsQuery.data ?? []).map((product) => (
                <option key={product.id} value={product.id}>
                  {product.name}
                </option>
              ))}
            </select>
            <Input value={stockForm.quantityDelta} onChange={(value) => setStockForm((state) => ({ ...state, quantityDelta: value }))} placeholder="Quantity delta *" type="number" required />
            <p className="text-xs text-[rgba(47,73,112,0.68)]">
              Quantity delta is the amount to change current stock by. Use a positive number to add stock and a negative number to reduce stock.
            </p>
            <Input value={stockForm.reason} onChange={(value) => setStockForm((state) => ({ ...state, reason: value }))} placeholder="Reason *" required />
            {stockFormError && (
              <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
                {stockFormError}
              </div>
            )}
            <SubmitButton label={stockMutation.isPending ? "Adjusting..." : "Adjust Stock"} disabled={!canManageInventory} />
          </FormCard>
        </div>
      )}

      {activeTab === "suppliers" && (
        <div className="grid gap-6 xl:grid-cols-[1.1fr_0.9fr]">
          <section className="glass-panel p-6">
            <h3 className="text-xl font-semibold">Suppliers</h3>
            <div className="mt-6 grid gap-3">
              {(suppliersQuery.data ?? []).map((supplier) => (
                <div key={supplier.id} className="glass-subtle p-4">
                  <p className="font-semibold">{supplier.name}</p>
                  <p className="text-sm text-[rgba(47,73,112,0.76)]">{supplier.phone ?? "No phone"} · {supplier.email ?? "No email"}</p>
                  <p className="text-xs text-[rgba(47,73,112,0.58)]">{supplier.address ?? "No address"}</p>
                </div>
              ))}
            </div>
          </section>
          <FormCard title="Create Supplier" onSubmit={handleSupplierSubmit} disabled={!canManageInventory || supplierMutation.isPending}>
            <p className="text-sm text-[rgba(47,73,112,0.72)]">
              Required field: <span className="font-semibold">Supplier name</span>
            </p>
            <Input value={supplierForm.name} onChange={(value) => setSupplierForm((state) => ({ ...state, name: value }))} placeholder="Supplier name *" required />
            <Input value={supplierForm.phone} onChange={(value) => setSupplierForm((state) => ({ ...state, phone: value }))} placeholder="Phone (optional)" />
            <Input value={supplierForm.email} onChange={(value) => setSupplierForm((state) => ({ ...state, email: value }))} placeholder="Email (optional)" />
            <Input value={supplierForm.address} onChange={(value) => setSupplierForm((state) => ({ ...state, address: value }))} placeholder="Address (optional)" />
            {supplierFormError && (
              <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
                {supplierFormError}
              </div>
            )}
            <SubmitButton label={supplierMutation.isPending ? "Saving..." : "Save Supplier"} disabled={!canManageInventory} />
          </FormCard>
        </div>
      )}

      {activeTab === "transfers" && (
        <div className="grid gap-6 xl:grid-cols-[1.15fr_0.85fr]">
          <section className="glass-panel p-6">
            <h3 className="text-xl font-semibold">Transfer Queue</h3>
            <div className="mt-6 space-y-4">
              {(transfersQuery.data ?? []).map((transfer) => (
                <div key={transfer.id} className="glass-subtle p-4">
                  <div className="flex items-center justify-between gap-4">
                    <div>
                      <p className="font-semibold">
                        {transfer.fromBranchName} to {transfer.toBranchName}
                      </p>
                      <p className="text-sm text-[rgba(47,73,112,0.76)]">
                        {transfer.items.map((item) => `${item.productName} x${item.quantity}`).join(", ")}
                      </p>
                    </div>
                    <div className="text-right">
                      <p className="text-sm font-semibold">{transfer.status}</p>
                      {transfer.status === "PENDING" && canApproveTransfers && (
                        <button
                          type="button"
                          onClick={() => transferApprovalMutation.mutate(transfer.id)}
                          className="btn-primary mt-2 rounded-full px-3 py-1 text-xs"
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
            <p className="text-sm text-[rgba(47,73,112,0.72)]">
              Required fields: <span className="font-semibold">Destination branch</span>, <span className="font-semibold">Product</span>, and <span className="font-semibold">Quantity</span>
            </p>
            <select
              value={transferForm.toBranchId}
              onChange={(event) => setTransferForm((state) => ({ ...state, toBranchId: event.target.value }))}
              className="app-select"
              required
            >
              <option value="">Destination branch *</option>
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
              className="app-select"
              required
            >
              <option value="">Select product *</option>
              {(productsQuery.data ?? []).map((product) => (
                <option key={product.id} value={product.id}>
                  {product.name}
                </option>
              ))}
            </select>
            <Input value={transferForm.quantity} onChange={(value) => setTransferForm((state) => ({ ...state, quantity: value }))} placeholder="Quantity *" type="number" min={1} step="1" required />
            {transferFormError && (
              <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
                {transferFormError}
              </div>
            )}
            <SubmitButton label={transferMutation.isPending ? "Saving..." : "Create Transfer"} disabled={!canManageInventory} />
          </FormCard>
        </div>
      )}

      {activeTab === "purchases" && (
        <div className="grid gap-6 xl:grid-cols-[1.15fr_0.85fr]">
          <section className="glass-panel p-6">
            <h3 className="text-xl font-semibold">Purchase Orders</h3>
            <div className="mt-6 space-y-4">
              {(purchaseOrdersQuery.data ?? []).map((order) => (
                <div key={order.id} className="glass-subtle p-4">
                  <div className="flex items-center justify-between">
                    <div>
                      <p className="font-semibold">{order.supplierName}</p>
                      <p className="text-sm text-[rgba(47,73,112,0.76)]">{order.branchName}</p>
                      <p className="text-sm text-[rgba(47,73,112,0.58)]">
                        {order.items.map((item) => `${item.productName} x${item.quantity}`).join(", ")}
                      </p>
                    </div>
                    <div className="text-right">
                      <p className="font-semibold">{Number(order.totalAmount).toFixed(2)}</p>
                      <p className="text-xs text-[rgba(47,73,112,0.58)]">{order.status}</p>
                    </div>
                  </div>
                </div>
              ))}
            </div>
          </section>
          <FormCard title="Receive Goods" onSubmit={handlePurchaseSubmit} disabled={!canManageInventory || purchaseOrderMutation.isPending}>
            <p className="text-sm text-[rgba(47,73,112,0.72)]">
              Required fields: <span className="font-semibold">Supplier</span>, <span className="font-semibold">Product</span>, <span className="font-semibold">Quantity</span>, and <span className="font-semibold">Unit cost</span>
            </p>
            <select
              value={purchaseForm.supplierId}
              onChange={(event) => setPurchaseForm((state) => ({ ...state, supplierId: event.target.value }))}
              className="app-select"
              required
            >
              <option value="">Select supplier *</option>
              {(suppliersQuery.data ?? []).map((supplier) => (
                <option key={supplier.id} value={supplier.id}>
                  {supplier.name}
                </option>
              ))}
            </select>
            <select
              value={purchaseForm.productId}
              onChange={(event) => setPurchaseForm((state) => ({ ...state, productId: event.target.value }))}
              className="app-select"
              required
            >
              <option value="">Select product *</option>
              {(productsQuery.data ?? []).map((product) => (
                <option key={product.id} value={product.id}>
                  {product.name}
                </option>
              ))}
            </select>
            <div className="grid gap-3 md:grid-cols-2">
              <Input value={purchaseForm.quantity} onChange={(value) => setPurchaseForm((state) => ({ ...state, quantity: value }))} placeholder="Quantity *" type="number" min={1} step="1" required />
              <Input value={purchaseForm.unitCost} onChange={(value) => setPurchaseForm((state) => ({ ...state, unitCost: value }))} placeholder="Unit cost *" type="number" min={0} step="1" required />
            </div>
            {purchaseFormError && (
              <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
                {purchaseFormError}
              </div>
            )}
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
    <form onSubmit={onSubmit} className="glass-panel p-6">
      <h3 className="text-xl font-semibold">{title}</h3>
      <div className={`mt-6 space-y-3 ${disabled ? "opacity-75" : ""}`}>{children}</div>
    </form>
  );
}

function Input({
  value,
  onChange,
  placeholder,
  type = "text",
  min,
  step,
  required
}: {
  value: string;
  onChange: (value: string) => void;
  placeholder: string;
  type?: string;
  min?: number;
  step?: string;
  required?: boolean;
}) {
  return (
    <input
      value={value}
      onChange={(event) => onChange(event.target.value)}
      placeholder={placeholder}
      type={type}
      min={min}
      step={step}
      required={required}
      className="app-input"
    />
  );
}

function SubmitButton({ label, disabled }: { label: string; disabled?: boolean }) {
  return (
    <button
      type="submit"
      disabled={disabled}
      className="btn-primary w-full"
    >
      {label}
    </button>
  );
}
