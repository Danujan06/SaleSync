export type Branch = {
  id: number;
  code: string;
  name: string;
  address: string | null;
  phone: string | null;
  managerName: string | null;
};

export type BranchSettings = {
  branchId: number;
  branchName: string;
  taxRate: number;
  receiptHeaderText: string;
  defaultPaymentMethod: string;
};

export type Category = {
  id: number;
  name: string;
  description: string | null;
};

export type Supplier = {
  id: number;
  name: string;
  phone: string | null;
  email: string | null;
  address: string | null;
};

export type Product = {
  id: number;
  name: string;
  sku: string;
  barcode: string | null;
  categoryId: number;
  categoryName: string;
  unit: string;
  sellingPrice: number;
  costPrice: number;
  description: string | null;
  imageUrl: string | null;
  active: boolean;
  branchQuantity: number;
  reorderLevel: number;
};

export type ProductImportRowPayload = {
  rowNumber: number;
  sku: string;
  name: string;
  barcode: string | null;
  categoryId: number | null;
  categoryName: string | null;
  unit: string;
  sellingPrice: number | null;
  costPrice: number | null;
  description: string | null;
  imageUrl: string | null;
  branchId: number | null;
  branchName: string | null;
  quantity: number | null;
  reorderLevel: number | null;
};

export type ProductImportRowResult = {
  rowNumber: number;
  status: "VALID" | "INVALID";
  operation: "CREATE" | "UPDATE";
  errors: string[];
  payload: ProductImportRowPayload;
};

export type ProductImportPreviewResponse = {
  totalRows: number;
  validRows: number;
  invalidRows: number;
  fileErrors: string[];
  rows: ProductImportRowResult[];
};

export type ProductImportCommitResponse = {
  totalRowsProcessed: number;
  createdProductCount: number;
  updatedProductCount: number;
  branchStockUpdatedCount: number;
  skippedCount: number;
};

export type StockLevel = {
  productId: number;
  productName: string;
  sku: string;
  branchId: number;
  branchName: string;
  quantity: number;
  reorderLevel: number;
  lowStock: boolean;
};

export type TransferItem = {
  productId: number;
  productName: string;
  quantity: number;
};

export type Transfer = {
  id: number;
  fromBranchId: number;
  fromBranchName: string;
  toBranchId: number;
  toBranchName: string;
  status: string;
  createdAt: string;
  approvedBy: string | null;
  items: TransferItem[];
};

export type PurchaseOrderItem = {
  productId: number;
  productName: string;
  quantity: number;
  unitCost: number;
};

export type PurchaseOrder = {
  id: number;
  supplierId: number;
  supplierName: string;
  branchId: number;
  branchName: string;
  status: string;
  totalAmount: number;
  createdAt: string;
  items: PurchaseOrderItem[];
};
