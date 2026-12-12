package com.salesync.common.dto;

import jakarta.validation.constraints.DecimalMax;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record BranchSettingsRequest(
        @NotNull(message = "Tax rate is required")
        @DecimalMin(value = "0.0", inclusive = true, message = "Tax rate must be non-negative")
        @DecimalMax(value = "1.0", inclusive = true, message = "Tax rate is a fraction: use 0.15 for 15%")
        BigDecimal taxRate,
        @NotBlank(message = "Receipt header is required")
        @Size(max = 255, message = "Receipt header must be 255 characters or fewer")
        String receiptHeaderText,
        @NotBlank(message = "Default payment method is required")
        @Size(max = 32, message = "Default payment method must be 32 characters or fewer")
        String defaultPaymentMethod) {
}
