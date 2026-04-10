package com.salesync.reporting.dto;

import java.util.List;

public record DashboardReportResponse(
        SummaryKpiResponse summary,
        FinancialSummaryResponse financial,
        List<TopProductSalesResponse> topProducts,
        List<CashierSalesResponse> cashierPerformance,
        List<LowStockAlertResponse> lowStockItems,
        List<RecentTransactionReportResponse> recentTransactions,
        List<BranchComparisonPointResponse> branchComparison) {}
