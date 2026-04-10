package com.salesync.common.dto;

import java.math.BigDecimal;

public record CustomerResponse(
        Long id,
        String name,
        String phone,
        String email,
        BigDecimal creditBalance) {
}

