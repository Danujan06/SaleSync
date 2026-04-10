package com.salesync.common.dto;

import java.util.Set;

public record UserResponse(
        Long id,
        Long branchId,
        String branchName,
        String username,
        String fullName,
        String email,
        boolean active,
        Set<String> roles) {
}

