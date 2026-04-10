package com.salesync.reporting.dto;

import java.math.BigDecimal;

public record SummaryKpiResponse(
        BigDecimal revenue,
        BigDecimal previousRevenue,
        BigDecimal revenueDeltaPercent,
        Long transactionsCount,
        Long productsSold,
        Long lowStockCount) {}
