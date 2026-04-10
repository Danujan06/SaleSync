package com.salesync.common.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record PurchaseOrderRequest(
        @NotNull(message = "Supplier is required")
        Long supplierId,
        Long branchId,
        @NotEmpty(message = "At least one purchase item is required")
        List<@Valid PurchaseOrderItemRequest> items) {
}

