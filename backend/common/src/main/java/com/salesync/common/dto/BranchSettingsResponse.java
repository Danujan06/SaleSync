package com.salesync.common.dto;

import java.math.BigDecimal;

public record BranchSettingsResponse(
        Long branchId,
        String branchName,
        BigDecimal taxRate,
        String receiptHeaderText,
        String defaultPaymentMethod) {
}
