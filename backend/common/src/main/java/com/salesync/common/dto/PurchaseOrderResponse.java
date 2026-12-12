package com.salesync.common.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record PurchaseOrderResponse(
        Long id,
        Long supplierId,
        String supplierName,
        Long branchId,
        String branchName,
        String status,
        BigDecimal totalAmount,
        Instant createdAt,
        List<PurchaseOrderItemResponse> items) {
}
