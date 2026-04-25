package com.salesync.common.dto;

import java.util.List;

public record ProductImportPreviewResponse(
        int totalRows,
        int validRows,
        int invalidRows,
        List<String> fileErrors,
        List<ProductImportRowResult> rows) {
}
