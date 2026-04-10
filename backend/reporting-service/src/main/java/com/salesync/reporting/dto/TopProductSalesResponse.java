package com.salesync.reporting.dto;

import java.math.BigDecimal;

public record TopProductSalesResponse(
        Long productId,
        String productName,
        String sku,
        Long quantitySold,
        BigDecimal revenue) {}
