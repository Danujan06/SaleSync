package com.salesync.common.dto;

import java.math.BigDecimal;

public record TransactionItemResponse(
        Long id,
        Long productId,
        String productName,
        Integer quantity,
        BigDecimal unitPrice,
        BigDecimal discount,
        BigDecimal lineTotal) {
}

