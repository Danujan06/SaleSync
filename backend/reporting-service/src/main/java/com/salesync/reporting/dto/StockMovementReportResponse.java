package com.salesync.reporting.dto;

import java.time.Instant;

public record StockMovementReportResponse(
        Long movementId,
        Long productId,
        String productName,
        String sku,
        Long branchId,
        String branchName,
        String movementType,
        String referenceType,
        Long referenceId,
        Integer quantity,
        Integer quantityBefore,
        Integer quantityAfter,
        String reason,
        String createdBy,
        Instant createdAt) {}
