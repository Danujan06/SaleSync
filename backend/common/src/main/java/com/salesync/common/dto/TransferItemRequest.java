package com.salesync.common.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record TransferItemRequest(
        @NotNull(message = "Product is required")
        Long productId,
        @Positive(message = "Quantity must be greater than zero")
        Integer quantity) {
}

