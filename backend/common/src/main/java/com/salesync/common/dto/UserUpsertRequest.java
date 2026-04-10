package com.salesync.common.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;

public record UserUpsertRequest(
        @NotNull(message = "Branch is required")
        Long branchId,
        @NotBlank(message = "Username is required")
        @Size(max = 60, message = "Username must be 60 characters or fewer")
        String username,
        @NotBlank(message = "Full name is required")
        @Size(max = 120, message = "Full name must be 120 characters or fewer")
        String fullName,
        @Email(message = "Email must be valid")
        @Size(max = 120, message = "Email must be 120 characters or fewer")
        String email,
        @Size(min = 8, message = "Password must be at least 8 characters")
        String password,
        boolean active,
        @NotEmpty(message = "At least one role is required")
        Set<@NotBlank(message = "Role cannot be blank") String> roles) {
}

