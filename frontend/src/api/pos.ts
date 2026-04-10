import { apiClient } from "./client";
import type { Customer, SaleTransaction } from "../types/pos";

export async function getCustomers() {
  const response = await apiClient.get<Customer[]>("/pos/customers");
  return response.data;
}

export async function createCustomer(payload: {
  name: string;
  phone?: string;
  email?: string;
  creditBalance?: number;
}) {
  const response = await apiClient.post<Customer>("/pos/customers", payload);
  return response.data;
}

export async function createSale(payload: {
  branchId?: number;
  customerId?: number;
  subtotal: number;
  discount: number;
  tax: number;
  total: number;
  paymentMethod: string;
  items: Array<{
    productId: number;
    quantity: number;
    unitPrice: number;
    discount: number;
  }>;
}) {
  const response = await apiClient.post<SaleTransaction>("/pos/transactions", payload);
  return response.data;
}

export async function getTransactions(branchId?: number) {
  const response = await apiClient.get<SaleTransaction[]>("/pos/transactions", {
    params: branchId ? { branchId } : undefined
  });
  return response.data;
}

export async function voidTransaction(transactionId: number) {
  const response = await apiClient.put<SaleTransaction>(`/pos/transactions/${transactionId}/void`);
  return response.data;
}
