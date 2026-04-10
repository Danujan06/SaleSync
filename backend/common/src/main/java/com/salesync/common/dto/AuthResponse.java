package com.salesync.common.dto;

public record AuthResponse(
        String accessToken,
        String refreshToken,
        UserResponse user) {
}

