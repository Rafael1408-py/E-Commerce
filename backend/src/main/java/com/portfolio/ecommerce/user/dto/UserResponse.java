package com.portfolio.ecommerce.user.dto;

import com.portfolio.ecommerce.user.entity.UserRole;
import java.time.Instant;
import java.util.UUID;

/** DTO de saída com dados públicos do usuário (senha nunca é exposta). */
public record UserResponse(
        UUID id,
        String name,
        String email,
        UserRole role,
        boolean enabled,
        Instant createdAt,
        Instant updatedAt
) {
}
