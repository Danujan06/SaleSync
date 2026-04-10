package com.salesync.common.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;

public record TransactionRequest(
        Long branchId,
        Long customerId,
        @NotNull(message = "Subtotal is required")
        @DecimalMin(value = "0.0", inclusive = true, message = "Subtotal must be non-negative")
        BigDecimal subtotal,
        @DecimalMin(value = "0.0", inclusive = true, message = "Discount must be non-negative")
        BigDecimal discount,
        @DecimalMin(value = "0.0", inclusive = true, message = "Tax must be non-negative")
        BigDecimal tax,
        @NotNull(message = "Total is required")
        @DecimalMin(value = "0.0", inclusive = true, message = "Total must be non-negative")
        BigDecimal total,
        @NotBlank(message = "Payment method is required")
        String paymentMethod,
        @NotEmpty(message = "At least one item is required")
        List<@Valid TransactionItemRequest> items) {
}

