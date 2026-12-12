package com.salesync.reporting.web;

import com.salesync.auth.security.AuthUser;
import com.salesync.reporting.dto.CashierSalesResponse;
import com.salesync.reporting.dto.DashboardReportResponse;
import com.salesync.reporting.dto.FinancialSummaryResponse;
import com.salesync.reporting.dto.StockMovementReportResponse;
import com.salesync.reporting.dto.TopProductSalesResponse;
import com.salesync.reporting.service.ReportingService;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/reports")
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'BRANCH_MANAGER', 'VIEWER')")
public class ReportingController {

    private final ReportingService reportingService;

    public ReportingController(ReportingService reportingService) {
        this.reportingService = reportingService;
    }

    @GetMapping("/dashboard")
    public DashboardReportResponse getDashboard(
            @AuthenticationPrincipal AuthUser currentUser,
            @RequestParam(required = false) Long branchId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reportingService.getDashboard(currentUser, branchId, from, to);
    }

    @GetMapping("/sales/top-products")
    public List<TopProductSalesResponse> getTopProducts(
            @AuthenticationPrincipal AuthUser currentUser,
            @RequestParam(required = false) Long branchId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "10") int limit) {
        return reportingService.getTopProducts(currentUser, branchId, from, to, Math.min(Math.max(limit, 1), 20));
    }

    @GetMapping("/sales/by-cashier")
    public List<CashierSalesResponse> getCashierPerformance(
            @AuthenticationPrincipal AuthUser currentUser,
            @RequestParam(required = false) Long branchId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reportingService.getCashierPerformance(currentUser, branchId, from, to);
    }

    @GetMapping("/financial/summary")
    public FinancialSummaryResponse getFinancialSummary(
            @AuthenticationPrincipal AuthUser currentUser,
            @RequestParam(required = false) Long branchId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reportingService.getFinancialSummary(currentUser, branchId, from, to);
    }

    @GetMapping("/inventory/movements")
    public List<StockMovementReportResponse> getStockMovements(
            @AuthenticationPrincipal AuthUser currentUser,
            @RequestParam(required = false) Long branchId,
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reportingService.getStockMovements(currentUser, branchId, productId, from, to);
    }
}
