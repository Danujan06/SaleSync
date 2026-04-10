package com.salesync.reporting.dto;

import java.math.BigDecimal;

public record FinancialSummaryResponse(
        BigDecimal revenue,
        BigDecimal estimatedCost,
        BigDecimal grossProfit,
        BigDecimal averageTransactionValue) {}
