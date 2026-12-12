package com.salesync.reporting.dto;

import java.math.BigDecimal;

public record BranchComparisonPointResponse(
        Long branchId,
        String branchName,
        BigDecimal revenue,
        Long transactionsCount) {}
