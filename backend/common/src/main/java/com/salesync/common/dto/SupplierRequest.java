package com.salesync.common.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SupplierRequest(
        @NotBlank(message = "Supplier name is required")
        @Size(max = 120, message = "Supplier name must be 120 characters or fewer")
        String name,
        @Size(max = 32, message = "Phone must be 32 characters or fewer")
        String phone,
        @Email(message = "Email must be valid")
        @Size(max = 120, message = "Email must be 120 characters or fewer")
        String email,
        @Size(max = 255, message = "Address must be 255 characters or fewer")
        String address) {
}

