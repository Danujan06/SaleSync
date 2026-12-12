import { apiClient } from "./client";
import type {
  CashierSales,
  DashboardReport,
  FinancialSummary,
  StockMovementReport,
  TopProductSales
} from "../types/reports";

type ReportParams = {
  branchId?: number;
  from?: string;
  to?: string;
};

export async function getDashboardReport(params?: ReportParams) {
  const response = await apiClient.get<DashboardReport>("/reports/dashboard", { params });
  return response.data;
}

export async function getTopProductsReport(params?: ReportParams & { limit?: number }) {
  const response = await apiClient.get<TopProductSales[]>("/reports/sales/top-products", { params });
  return response.data;
}

export async function getCashierSalesReport(params?: ReportParams) {
  const response = await apiClient.get<CashierSales[]>("/reports/sales/by-cashier", { params });
  return response.data;
}

export async function getFinancialSummaryReport(params?: ReportParams) {
  const response = await apiClient.get<FinancialSummary>("/reports/financial/summary", { params });
  return response.data;
}

export async function getStockMovementReport(params?: ReportParams & { productId?: number }) {
  const response = await apiClient.get<StockMovementReport[]>("/reports/inventory/movements", { params });
  return response.data;
}
