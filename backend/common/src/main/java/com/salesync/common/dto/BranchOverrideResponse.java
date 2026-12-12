package com.salesync.common.dto;

public record BranchOverrideResponse(
        Long branchId,
        String branchName,
        boolean enabled) {
}
