package com.salesync.common.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record StockAdjustmentRequest(
        @NotNull(message = "Product is required")
        Long productId,
        Long branchId,
        @NotNull(message = "Quantity delta is required")
        Integer quantityDelta,
        @NotBlank(message = "Reason is required")
        String reason) {
}

