export type Customer = {
  id: number;
  name: string;
  phone: string | null;
  email: string | null;
  creditBalance: number;
};

export type SaleTransactionItem = {
  id: number;
  productId: number;
  productName: string;
  quantity: number;
  unitPrice: number;
  discount: number;
  lineTotal: number;
};

export type SaleTransaction = {
  id: number;
  branchId: number;
  branchName: string;
  cashierId: number;
  cashierName: string;
  customerId: number | null;
  customerName: string | null;
  referenceNumber: string;
  subtotal: number;
  discount: number;
  tax: number;
  total: number;
  paymentMethod: string;
  status: string;
  createdAt: string;
  items: SaleTransactionItem[];
};
