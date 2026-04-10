package com.salesync.reporting.dto;

public record LowStockAlertResponse(
        Long productId,
        String productName,
        String sku,
        Long branchId,
        String branchName,
        Integer quantity,
        Integer reorderLevel) {}
