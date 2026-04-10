package com.salesync.reporting.service;

import com.salesync.auth.security.AuthUser;
import com.salesync.reporting.dto.BranchComparisonPointResponse;
import com.salesync.reporting.dto.CashierSalesResponse;
import com.salesync.reporting.dto.DashboardReportResponse;
import com.salesync.reporting.dto.FinancialSummaryResponse;
import com.salesync.reporting.dto.LowStockAlertResponse;
import com.salesync.reporting.dto.RecentTransactionReportResponse;
import com.salesync.reporting.dto.StockMovementReportResponse;
import com.salesync.reporting.dto.SummaryKpiResponse;
import com.salesync.reporting.dto.TopProductSalesResponse;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;

@Service
public class ReportingService {

    private static final ZoneId REPORT_ZONE = ZoneId.of("Asia/Colombo");

    private final JdbcTemplate jdbcTemplate;
    private final ReportingAccessService reportingAccessService;

    public ReportingService(JdbcTemplate jdbcTemplate, ReportingAccessService reportingAccessService) {
        this.jdbcTemplate = jdbcTemplate;
        this.reportingAccessService = reportingAccessService;
    }

    public DashboardReportResponse getDashboard(AuthUser currentUser, Long branchId, LocalDate from, LocalDate to) {
        Long scopedBranchId = reportingAccessService.resolveBranchScope(branchId, currentUser);
        ReportRange range = resolveRange(from, to);

        SummaryKpiResponse summary = buildSummary(scopedBranchId, range);
        FinancialSummaryResponse financial = queryFinancialSummary(scopedBranchId, range.currentFrom(), range.currentTo());

        return new DashboardReportResponse(
                summary,
                financial,
                getTopProducts(currentUser, branchId, range.currentFrom(), range.currentTo(), 5),
                getCashierPerformance(currentUser, branchId, range.currentFrom(), range.currentTo()),
                getLowStockAlerts(currentUser, branchId),
                getRecentTransactions(currentUser, branchId, range.currentFrom(), range.currentTo(), 8),
                currentUser.hasRole(com.salesync.auth.domain.RoleName.SUPER_ADMIN)
                        ? getBranchComparison(currentUser, range.currentFrom(), range.currentTo())
                        : List.of());
    }

    public FinancialSummaryResponse getFinancialSummary(
            AuthUser currentUser, Long branchId, LocalDate from, LocalDate to) {
        Long scopedBranchId = reportingAccessService.resolveBranchScope(branchId, currentUser);
        ReportRange range = resolveRange(from, to);
        return queryFinancialSummary(scopedBranchId, range.currentFrom(), range.currentTo());
    }

    public List<TopProductSalesResponse> getTopProducts(
            AuthUser currentUser, Long branchId, LocalDate from, LocalDate to, int limit) {
        Long scopedBranchId = reportingAccessService.resolveBranchScope(branchId, currentUser);
        ReportRange range = resolveRange(from, to);
        return jdbcTemplate.query(
                """
                SELECT
                    p.id AS product_id,
                    p.name AS product_name,
                    p.sku,
                    COALESCE(SUM(ti.quantity), 0) AS quantity_sold,
                    COALESCE(SUM(ti.line_total), 0) AS revenue
                FROM transaction_items ti
                JOIN transactions t ON t.id = ti.transaction_id
                JOIN products p ON p.id = ti.product_id
                WHERE t.status <> 'VOIDED'
                  AND t.created_at BETWEEN ? AND ?
                  AND (? IS NULL OR t.branch_id = ?)
                GROUP BY p.id, p.name, p.sku
                ORDER BY quantity_sold DESC, revenue DESC
                LIMIT ?
                """,
                topProductRowMapper(),
                atStartOfDay(range.currentFrom()),
                atEndOfDay(range.currentTo()),
                scopedBranchId,
                scopedBranchId,
                limit);
    }

    public List<CashierSalesResponse> getCashierPerformance(
            AuthUser currentUser, Long branchId, LocalDate from, LocalDate to) {
        Long scopedBranchId = reportingAccessService.resolveBranchScope(branchId, currentUser);
        ReportRange range = resolveRange(from, to);
        return jdbcTemplate.query(
                """
                SELECT
                    u.id AS cashier_id,
                    u.full_name AS cashier_name,
                    COALESCE(SUM(t.total), 0) AS revenue,
                    COUNT(t.id) AS transactions_count
                FROM transactions t
                JOIN users u ON u.id = t.cashier_id
                WHERE t.status <> 'VOIDED'
                  AND t.created_at BETWEEN ? AND ?
                  AND (? IS NULL OR t.branch_id = ?)
                GROUP BY u.id, u.full_name
                ORDER BY revenue DESC, transactions_count DESC
                """,
                (rs, rowNum) -> new CashierSalesResponse(
                        rs.getLong("cashier_id"),
                        rs.getString("cashier_name"),
                        safeBigDecimal(rs.getBigDecimal("revenue")),
                        rs.getLong("transactions_count")),
                atStartOfDay(range.currentFrom()),
                atEndOfDay(range.currentTo()),
                scopedBranchId,
                scopedBranchId);
    }

    public List<LowStockAlertResponse> getLowStockAlerts(AuthUser currentUser, Long branchId) {
        Long scopedBranchId = reportingAccessService.resolveBranchScope(branchId, currentUser);
        return jdbcTemplate.query(
                """
                SELECT
                    p.id AS product_id,
                    p.name AS product_name,
                    p.sku,
                    b.id AS branch_id,
                    b.name AS branch_name,
                    ps.quantity,
                    ps.reorder_level
                FROM product_stock ps
                JOIN products p ON p.id = ps.product_id
                JOIN branches b ON b.id = ps.branch_id
                WHERE ps.quantity <= ps.reorder_level
                  AND (? IS NULL OR ps.branch_id = ?)
                ORDER BY (ps.reorder_level - ps.quantity) DESC, p.name ASC
                LIMIT 10
                """,
                (rs, rowNum) -> new LowStockAlertResponse(
                        rs.getLong("product_id"),
                        rs.getString("product_name"),
                        rs.getString("sku"),
                        rs.getLong("branch_id"),
                        rs.getString("branch_name"),
                        rs.getInt("quantity"),
                        rs.getInt("reorder_level")),
                scopedBranchId,
                scopedBranchId);
    }

    public List<RecentTransactionReportResponse> getRecentTransactions(
            AuthUser currentUser, Long branchId, LocalDate from, LocalDate to, int limit) {
        Long scopedBranchId = reportingAccessService.resolveBranchScope(branchId, currentUser);
        ReportRange range = resolveRange(from, to);
        return jdbcTemplate.query(
                """
                SELECT
                    t.id AS transaction_id,
                    t.reference_number,
                    b.name AS branch_name,
                    u.full_name AS cashier_name,
                    c.name AS customer_name,
                    t.payment_method,
                    t.status,
                    t.total,
                    t.created_at
                FROM transactions t
                JOIN branches b ON b.id = t.branch_id
                JOIN users u ON u.id = t.cashier_id
                LEFT JOIN customers c ON c.id = t.customer_id
                WHERE t.created_at BETWEEN ? AND ?
                  AND (? IS NULL OR t.branch_id = ?)
                ORDER BY t.created_at DESC
                LIMIT ?
                """,
                recentTransactionRowMapper(),
                atStartOfDay(range.currentFrom()),
                atEndOfDay(range.currentTo()),
                scopedBranchId,
                scopedBranchId,
                limit);
    }

    public List<BranchComparisonPointResponse> getBranchComparison(
            AuthUser currentUser, LocalDate from, LocalDate to) {
        reportingAccessService.resolveBranchScope(null, currentUser);
        ReportRange range = resolveRange(from, to);
        return jdbcTemplate.query(
                """
                SELECT
                    b.id AS branch_id,
                    b.name AS branch_name,
                    COALESCE(SUM(t.total), 0) AS revenue,
                    COUNT(t.id) AS transactions_count
                FROM branches b
                LEFT JOIN transactions t
                    ON t.branch_id = b.id
                   AND t.status <> 'VOIDED'
                   AND t.created_at BETWEEN ? AND ?
                GROUP BY b.id, b.name
                ORDER BY revenue DESC, b.name ASC
                """,
                (rs, rowNum) -> new BranchComparisonPointResponse(
                        rs.getLong("branch_id"),
                        rs.getString("branch_name"),
                        safeBigDecimal(rs.getBigDecimal("revenue")),
                        rs.getLong("transactions_count")),
                atStartOfDay(range.currentFrom()),
                atEndOfDay(range.currentTo()));
    }

    public List<StockMovementReportResponse> getStockMovements(
            AuthUser currentUser, Long branchId, Long productId, LocalDate from, LocalDate to) {
        Long scopedBranchId = reportingAccessService.resolveBranchScope(branchId, currentUser);
        ReportRange range = resolveRange(from, to);
        return jdbcTemplate.query(
                """
                SELECT
                    sm.id AS movement_id,
                    p.id AS product_id,
                    p.name AS product_name,
                    p.sku,
                    b.id AS branch_id,
                    b.name AS branch_name,
                    sm.movement_type,
                    sm.reference_type,
                    sm.reference_id,
                    sm.quantity,
                    sm.quantity_before,
                    sm.quantity_after,
                    sm.reason,
                    u.full_name AS created_by,
                    sm.created_at
                FROM stock_movements sm
                JOIN products p ON p.id = sm.product_id
                JOIN branches b ON b.id = sm.branch_id
                LEFT JOIN users u ON u.id = sm.created_by
                WHERE sm.created_at BETWEEN ? AND ?
                  AND (? IS NULL OR sm.branch_id = ?)
                  AND (? IS NULL OR sm.product_id = ?)
                ORDER BY sm.created_at DESC
                LIMIT 100
                """,
                movementRowMapper(),
                atStartOfDay(range.currentFrom()),
                atEndOfDay(range.currentTo()),
                scopedBranchId,
                scopedBranchId,
                productId,
                productId);
    }

    private SummaryKpiResponse buildSummary(Long branchId, ReportRange range) {
        BigDecimal currentRevenue = queryRevenue(branchId, range.currentFrom(), range.currentTo());
        BigDecimal previousRevenue = queryRevenue(branchId, range.previousFrom(), range.previousTo());
        BigDecimal revenueDeltaPercent = BigDecimal.ZERO;

        if (previousRevenue.compareTo(BigDecimal.ZERO) > 0) {
            revenueDeltaPercent = currentRevenue.subtract(previousRevenue)
                    .multiply(BigDecimal.valueOf(100))
                    .divide(previousRevenue, 2, RoundingMode.HALF_UP);
        } else if (currentRevenue.compareTo(BigDecimal.ZERO) > 0) {
            revenueDeltaPercent = BigDecimal.valueOf(100);
        }

        return new SummaryKpiResponse(
                currentRevenue,
                previousRevenue,
                revenueDeltaPercent,
                queryTransactionsCount(branchId, range.currentFrom(), range.currentTo()),
                queryProductsSold(branchId, range.currentFrom(), range.currentTo()),
                queryLowStockCount(branchId));
    }

    private FinancialSummaryResponse queryFinancialSummary(Long branchId, LocalDate from, LocalDate to) {
        return jdbcTemplate.query(
                """
                SELECT
                    COALESCE(SUM(t.total), 0) AS revenue,
                    COALESCE(SUM(ti.quantity * p.cost_price), 0) AS estimated_cost,
                    COALESCE(AVG(t.total), 0) AS average_transaction_value
                FROM transactions t
                JOIN transaction_items ti ON ti.transaction_id = t.id
                JOIN products p ON p.id = ti.product_id
                WHERE t.status <> 'VOIDED'
                  AND t.created_at BETWEEN ? AND ?
                  AND (? IS NULL OR t.branch_id = ?)
                """,
                rs -> {
                    if (!rs.next()) {
                        return new FinancialSummaryResponse(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
                    }
                    BigDecimal revenue = safeBigDecimal(rs.getBigDecimal("revenue"));
                    BigDecimal estimatedCost = safeBigDecimal(rs.getBigDecimal("estimated_cost"));
                    return new FinancialSummaryResponse(
                            revenue,
                            estimatedCost,
                            revenue.subtract(estimatedCost),
                            safeBigDecimal(rs.getBigDecimal("average_transaction_value")));
                },
                atStartOfDay(from),
                atEndOfDay(to),
                branchId,
                branchId);
    }

    private BigDecimal queryRevenue(Long branchId, LocalDate from, LocalDate to) {
        BigDecimal value = jdbcTemplate.queryForObject(
                """
                SELECT COALESCE(SUM(total), 0)
                FROM transactions
                WHERE status <> 'VOIDED'
                  AND created_at BETWEEN ? AND ?
                  AND (? IS NULL OR branch_id = ?)
                """,
                BigDecimal.class,
                atStartOfDay(from),
                atEndOfDay(to),
                branchId,
                branchId);
        return safeBigDecimal(value);
    }

    private long queryTransactionsCount(Long branchId, LocalDate from, LocalDate to) {
        Long count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM transactions
                WHERE status <> 'VOIDED'
                  AND created_at BETWEEN ? AND ?
                  AND (? IS NULL OR branch_id = ?)
                """,
                Long.class,
                atStartOfDay(from),
                atEndOfDay(to),
                branchId,
                branchId);
        return count != null ? count : 0L;
    }

    private long queryProductsSold(Long branchId, LocalDate from, LocalDate to) {
        Long count = jdbcTemplate.queryForObject(
                """
                SELECT COALESCE(SUM(ti.quantity), 0)
                FROM transaction_items ti
                JOIN transactions t ON t.id = ti.transaction_id
                WHERE t.status <> 'VOIDED'
                  AND t.created_at BETWEEN ? AND ?
                  AND (? IS NULL OR t.branch_id = ?)
                """,
                Long.class,
                atStartOfDay(from),
                atEndOfDay(to),
                branchId,
                branchId);
        return count != null ? count : 0L;
    }

    private long queryLowStockCount(Long branchId) {
        Long count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM product_stock
                WHERE quantity <= reorder_level
                  AND (? IS NULL OR branch_id = ?)
                """,
                Long.class,
                branchId,
                branchId);
        return count != null ? count : 0L;
    }

    private ReportRange resolveRange(LocalDate from, LocalDate to) {
        LocalDate resolvedTo = to != null ? to : LocalDate.now(REPORT_ZONE);
        LocalDate resolvedFrom = from != null ? from : resolvedTo.withDayOfMonth(1);
        if (resolvedFrom.isAfter(resolvedTo)) {
            throw new IllegalArgumentException("'from' date must be on or before 'to' date");
        }
        long span = ChronoUnit.DAYS.between(resolvedFrom, resolvedTo) + 1;
        LocalDate previousTo = resolvedFrom.minusDays(1);
        LocalDate previousFrom = previousTo.minusDays(span - 1);
        return new ReportRange(resolvedFrom, resolvedTo, previousFrom, previousTo);
    }

    private Instant atStartOfDay(LocalDate date) {
        return date.atStartOfDay(REPORT_ZONE).toInstant();
    }

    private Instant atEndOfDay(LocalDate date) {
        return LocalDateTime.of(date, LocalTime.MAX).atZone(REPORT_ZONE).toInstant();
    }

    private BigDecimal safeBigDecimal(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    private RowMapper<TopProductSalesResponse> topProductRowMapper() {
        return (rs, rowNum) -> new TopProductSalesResponse(
                rs.getLong("product_id"),
                rs.getString("product_name"),
                rs.getString("sku"),
                rs.getLong("quantity_sold"),
                safeBigDecimal(rs.getBigDecimal("revenue")));
    }

    private RowMapper<RecentTransactionReportResponse> recentTransactionRowMapper() {
        return (rs, rowNum) -> new RecentTransactionReportResponse(
                rs.getLong("transaction_id"),
                rs.getString("reference_number"),
                rs.getString("branch_name"),
                rs.getString("cashier_name"),
                rs.getString("customer_name"),
                rs.getString("payment_method"),
                rs.getString("status"),
                safeBigDecimal(rs.getBigDecimal("total")),
                getInstant(rs, "created_at"));
    }

    private RowMapper<StockMovementReportResponse> movementRowMapper() {
        return (rs, rowNum) -> new StockMovementReportResponse(
                rs.getLong("movement_id"),
                rs.getLong("product_id"),
                rs.getString("product_name"),
                rs.getString("sku"),
                rs.getLong("branch_id"),
                rs.getString("branch_name"),
                rs.getString("movement_type"),
                rs.getString("reference_type"),
                rs.getObject("reference_id", Long.class),
                rs.getInt("quantity"),
                rs.getInt("quantity_before"),
                rs.getInt("quantity_after"),
                rs.getString("reason"),
                rs.getString("created_by"),
                getInstant(rs, "created_at"));
    }

    private Instant getInstant(ResultSet rs, String column) throws SQLException {
        java.sql.Timestamp timestamp = rs.getTimestamp(column);
        return timestamp != null ? timestamp.toInstant() : null;
    }
}
