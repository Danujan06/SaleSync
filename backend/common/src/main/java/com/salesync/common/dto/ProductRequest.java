package com.salesync.common.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record ProductRequest(
        @NotBlank(message = "Product name is required")
        @Size(max = 150, message = "Product name must be 150 characters or fewer")
        String name,
        @NotBlank(message = "SKU is required")
        @Size(max = 64, message = "SKU must be 64 characters or fewer")
        String sku,
        @Size(max = 64, message = "Barcode must be 64 characters or fewer")
        String barcode,
        @NotNull(message = "Category is required")
        Long categoryId,
        @NotBlank(message = "Unit is required")
        @Size(max = 32, message = "Unit must be 32 characters or fewer")
        String unit,
        @NotNull(message = "Selling price is required")
        @DecimalMin(value = "0.0", inclusive = true, message = "Selling price must be non-negative")
        BigDecimal sellingPrice,
        @NotNull(message = "Cost price is required")
        @DecimalMin(value = "0.0", inclusive = true, message = "Cost price must be non-negative")
        BigDecimal costPrice,
        @Size(max = 1000, message = "Description must be 1000 characters or fewer")
        String description,
        @Size(max = 255, message = "Image URL must be 255 characters or fewer")
        String imageUrl,
        @PositiveOrZero(message = "Initial quantity must be zero or greater")
        Integer initialQuantity,
        @PositiveOrZero(message = "Reorder level must be zero or greater")
        Integer reorderLevel) {
}

