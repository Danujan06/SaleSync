package com.salesync.common.dto;

import java.math.BigDecimal;

public record PurchaseOrderItemResponse(
        Long productId,
        String productName,
        Integer quantity,
        BigDecimal unitCost) {
}

