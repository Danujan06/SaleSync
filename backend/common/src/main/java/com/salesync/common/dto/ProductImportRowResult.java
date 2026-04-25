package com.salesync.common.dto;

import java.util.List;

public record ProductImportRowResult(
        Integer rowNumber,
        String status,
        String operation,
        List<String> errors,
        ProductImportRowPayload payload) {
}
