package com.salesync.common.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record CustomerRequest(
        @NotBlank(message = "Customer name is required")
        @Size(max = 120, message = "Customer name must be 120 characters or fewer")
        String name,
        @Size(max = 32, message = "Phone must be 32 characters or fewer")
        String phone,
        @Email(message = "Email must be valid")
        @Size(max = 120, message = "Email must be 120 characters or fewer")
        String email,
        BigDecimal creditBalance) {
}

