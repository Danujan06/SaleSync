package com.salesync.common.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record ProductImportCommitRequest(
        @NotEmpty(message = "At least one import row is required")
        List<@Valid ProductImportRowPayload> rows) {
}
