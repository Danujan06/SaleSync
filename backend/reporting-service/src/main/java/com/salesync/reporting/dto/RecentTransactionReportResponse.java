package com.salesync.reporting.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record RecentTransactionReportResponse(
        Long transactionId,
        String referenceNumber,
        String branchName,
        String cashierName,
        String customerName,
        String paymentMethod,
        String status,
        BigDecimal total,
        Instant createdAt) {}
