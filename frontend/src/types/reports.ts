export type SummaryKpi = {
  revenue: number;
  previousRevenue: number;
  revenueDeltaPercent: number;
  transactionsCount: number;
  productsSold: number;
  lowStockCount: number;
};

export type FinancialSummary = {
  revenue: number;
  estimatedCost: number;
  grossProfit: number;
  averageTransactionValue: number;
};

export type TopProductSales = {
  productId: number;
  productName: string;
  sku: string;
  quantitySold: number;
  revenue: number;
};

export type CashierSales = {
  cashierId: number;
  cashierName: string;
  revenue: number;
  transactionsCount: number;
};

export type LowStockAlert = {
  productId: number;
  productName: string;
  sku: string;
  branchId: number;
  branchName: string;
  quantity: number;
  reorderLevel: number;
};

export type RecentTransactionReport = {
  transactionId: number;
  referenceNumber: string;
  branchName: string;
  cashierName: string;
  customerName: string | null;
  paymentMethod: string;
  status: string;
  total: number;
  createdAt: string;
};

export type BranchComparisonPoint = {
  branchId: number;
  branchName: string;
  revenue: number;
  transactionsCount: number;
};

export type StockMovementReport = {
  movementId: number;
  productId: number;
  productName: string;
  sku: string;
  branchId: number;
  branchName: string;
  movementType: string;
  referenceType: string | null;
  referenceId: number | null;
  quantity: number;
  quantityBefore: number;
  quantityAfter: number;
  reason: string | null;
  createdBy: string | null;
  createdAt: string;
};

export type DashboardReport = {
  summary: SummaryKpi;
  financial: FinancialSummary;
  topProducts: TopProductSales[];
  cashierPerformance: CashierSales[];
  lowStockItems: LowStockAlert[];
  recentTransactions: RecentTransactionReport[];
  branchComparison: BranchComparisonPoint[];
};
