import { apiClient } from "./client";
import type {
  Branch,
  BranchSettings,
  Category,
  Product,
  ProductImportCommitResponse,
  ProductImportPreviewResponse,
  ProductImportRowPayload,
  PurchaseOrder,
  StockLevel,
  Supplier,
  Transfer
} from "../types/inventory";

export async function getBranches() {
  const response = await apiClient.get<Branch[]>("/branches");
  return response.data;
}

export async function createBranch(payload: {
  code: string;
  name: string;
  address?: string;
  phone?: string;
  managerName?: string;
}) {
  const response = await apiClient.post<Branch>("/branches", payload);
  return response.data;
}

export async function updateBranch(
  branchId: number,
  payload: {
    code: string;
    name: string;
    address?: string;
    phone?: string;
    managerName?: string;
  }
) {
  const response = await apiClient.put<Branch>(`/branches/${branchId}`, payload);
  return response.data;
}

export async function getBranchSettings(branchId: number) {
  const response = await apiClient.get<BranchSettings>(`/branches/${branchId}/settings`);
  return response.data;
}

export async function updateBranchSettings(
  branchId: number,
  payload: {
    taxRate: number;
    receiptHeaderText: string;
    defaultPaymentMethod: string;
  }
) {
  const response = await apiClient.put<BranchSettings>(`/branches/${branchId}/settings`, payload);
  return response.data;
}

export async function getCategories() {
  const response = await apiClient.get<Category[]>("/inventory/categories");
  return response.data;
}

export async function createCategory(payload: { name: string; description?: string }) {
  const response = await apiClient.post<Category>("/inventory/categories", payload);
  return response.data;
}

export async function getSuppliers() {
  const response = await apiClient.get<Supplier[]>("/inventory/suppliers");
  return response.data;
}

export async function createSupplier(payload: {
  name: string;
  phone?: string;
  email?: string;
  address?: string;
}) {
  const response = await apiClient.post<Supplier>("/inventory/suppliers", payload);
  return response.data;
}

export async function getProducts(params?: {
  branchId?: number;
  categoryId?: number;
  search?: string;
}) {
  const response = await apiClient.get<Product[]>("/inventory/products", { params });
  return response.data;
}

export async function createProduct(payload: {
  name: string;
  sku: string;
  barcode?: string;
  categoryId: number;
  unit: string;
  sellingPrice: number;
  costPrice: number;
  description?: string;
  imageUrl?: string;
  initialQuantity?: number;
  reorderLevel?: number;
}) {
  const response = await apiClient.post<Product>("/inventory/products", payload);
  return response.data;
}

export async function previewProductImport(file: File) {
  const formData = new FormData();
  formData.append("file", file);
  const response = await apiClient.post<ProductImportPreviewResponse>("/inventory/products/import/preview", formData);
  return response.data;
}

export async function downloadProductImportTemplate() {
  const response = await apiClient.get<Blob>("/inventory/products/import/template", {
    responseType: "blob"
  });
  return response.data;
}

export async function commitProductImport(rows: ProductImportRowPayload[]) {
  const response = await apiClient.post<ProductImportCommitResponse>("/inventory/products/import/commit", { rows });
  return response.data;
}

export async function getStockLevels(branchId?: number) {
  const response = await apiClient.get<StockLevel[]>("/inventory/stock", {
    params: branchId ? { branchId } : undefined
  });
  return response.data;
}

export async function adjustStock(payload: {
  productId: number;
  branchId?: number;
  quantityDelta: number;
  reason: string;
}) {
  const response = await apiClient.post<StockLevel>("/inventory/stock/adjust", payload);
  return response.data;
}

export async function getTransfers() {
  const response = await apiClient.get<Transfer[]>("/inventory/transfers");
  return response.data;
}

export async function createTransfer(payload: {
  fromBranchId?: number;
  toBranchId: number;
  items: Array<{ productId: number; quantity: number }>;
}) {
  const response = await apiClient.post<Transfer>("/inventory/transfers", payload);
  return response.data;
}

export async function approveTransfer(transferId: number) {
  const response = await apiClient.put<Transfer>(`/inventory/transfers/${transferId}/approve`);
  return response.data;
}

export async function getPurchaseOrders(branchId?: number) {
  const response = await apiClient.get<PurchaseOrder[]>("/inventory/purchase-orders", {
    params: branchId ? { branchId } : undefined
  });
  return response.data;
}

export async function createPurchaseOrder(payload: {
  supplierId: number;
  branchId?: number;
  items: Array<{ productId: number; quantity: number; unitCost: number }>;
}) {
  const response = await apiClient.post<PurchaseOrder>("/inventory/purchase-orders", payload);
  return response.data;
}
