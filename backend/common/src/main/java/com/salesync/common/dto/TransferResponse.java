package com.salesync.common.dto;

import java.time.Instant;
import java.util.List;

public record TransferResponse(
        Long id,
        Long fromBranchId,
        String fromBranchName,
        Long toBranchId,
        String toBranchName,
        String status,
        Instant createdAt,
        String approvedBy,
        List<TransferItemResponse> items) {
}

