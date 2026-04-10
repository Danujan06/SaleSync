package com.salesync.common.dto;

public record TransferItemResponse(
        Long productId,
        String productName,
        Integer quantity) {
}

