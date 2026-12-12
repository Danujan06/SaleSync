package com.salesync.common.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;

public record ProductImportRowPayload(
        @NotNull(message = "Row number is required")
        Integer rowNumber,
        @NotBlank(message = "SKU is required")
        String sku,
        @NotBlank(message = "Product name is required")
        String name,
        String barcode,
        @NotNull(message = "Category is required")
        Long categoryId,
        String categoryName,
        @NotBlank(message = "Unit is required")
        String unit,
        @NotNull(message = "Selling price is required")
        @DecimalMin(value = "0.0", inclusive = true, message = "Selling price must be non-negative")
        BigDecimal sellingPrice,
        @NotNull(message = "Cost price is required")
        @DecimalMin(value = "0.0", inclusive = true, message = "Cost price must be non-negative")
        BigDecimal costPrice,
        String description,
        String imageUrl,
        @NotNull(message = "Branch is required")
        Long branchId,
        String branchName,
        @NotNull(message = "Quantity is required")
        @PositiveOrZero(message = "Quantity must be zero or greater")
        Integer quantity,
        @PositiveOrZero(message = "Reorder level must be zero or greater")
        Integer reorderLevel) {
}
