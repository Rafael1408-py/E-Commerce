package com.portfolio.ecommerce.auth.dto;

import com.portfolio.ecommerce.user.dto.UserResponse;

/** DTO de saída com tokens e dados do usuário autenticado. */
public record AuthResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn,
        UserResponse user
) {
}
