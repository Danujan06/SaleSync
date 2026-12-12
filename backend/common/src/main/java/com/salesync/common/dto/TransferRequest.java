package com.salesync.common.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record TransferRequest(
        Long fromBranchId,
        @NotNull(message = "Destination branch is required")
        Long toBranchId,
        @NotEmpty(message = "At least one transfer item is required")
        List<@Valid TransferItemRequest> items) {
}

