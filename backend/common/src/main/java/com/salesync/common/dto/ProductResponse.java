package com.salesync.common.dto;

import java.math.BigDecimal;

public record ProductResponse(
        Long id,
        String name,
        String sku,
        String barcode,
        Long categoryId,
        String categoryName,
        String unit,
        BigDecimal sellingPrice,
        BigDecimal costPrice,
        String description,
        String imageUrl,
        boolean active,
        Integer branchQuantity,
        Integer reorderLevel) {
}

