package com.salesync.common.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record TransactionResponse(
        Long id,
        Long branchId,
        String branchName,
        Long cashierId,
        String cashierName,
        Long customerId,
        String customerName,
        String referenceNumber,
        BigDecimal subtotal,
        BigDecimal discount,
        BigDecimal tax,
        BigDecimal total,
        String paymentMethod,
        String status,
        Instant createdAt,
        List<TransactionItemResponse> items) {
}
