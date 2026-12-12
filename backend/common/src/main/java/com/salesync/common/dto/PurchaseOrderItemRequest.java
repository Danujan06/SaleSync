package com.salesync.common.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

public record PurchaseOrderItemRequest(
        @NotNull(message = "Product is required")
        Long productId,
        @NotNull(message = "Quantity is required")
        @Positive(message = "Quantity must be greater than zero")
        Integer quantity,
        @NotNull(message = "Unit cost is required")
        @DecimalMin(value = "0.0", inclusive = true, message = "Unit cost must be non-negative")
        BigDecimal unitCost) {
}

