package com.salesync.common.dto;

public record StockLevelResponse(
        Long productId,
        String productName,
        String sku,
        Long branchId,
        String branchName,
        Integer quantity,
        Integer reorderLevel,
        boolean lowStock) {
}

