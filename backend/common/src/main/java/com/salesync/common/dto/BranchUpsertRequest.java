package com.salesync.common.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BranchUpsertRequest(
        @NotBlank(message = "Branch code is required")
        @Size(max = 32, message = "Branch code must be 32 characters or fewer")
        String code,
        @NotBlank(message = "Branch name is required")
        @Size(max = 120, message = "Branch name must be 120 characters or fewer")
        String name,
        @Size(max = 500, message = "Address must be 500 characters or fewer")
        String address,
        @Size(max = 32, message = "Phone must be 32 characters or fewer")
        String phone,
        @Size(max = 120, message = "Manager name must be 120 characters or fewer")
        String managerName) {
}
