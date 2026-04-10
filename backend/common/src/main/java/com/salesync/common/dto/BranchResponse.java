package com.salesync.common.dto;

public record BranchResponse(
        Long id,
        String code,
        String name,
        String address,
        String phone,
        String managerName) {
}
