package com.salesync.common.dto;

public record ProductImportCommitResponse(
        int totalRowsProcessed,
        int createdProductCount,
        int updatedProductCount,
        int branchStockUpdatedCount,
        int skippedCount) {
}
