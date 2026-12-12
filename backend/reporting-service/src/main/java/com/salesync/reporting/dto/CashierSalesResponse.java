package com.salesync.reporting.dto;

import java.math.BigDecimal;

public record CashierSalesResponse(
        Long cashierId,
        String cashierName,
        BigDecimal revenue,
        Long transactionsCount) {}
