package com.portfolio.ecommerce.user.dto;

import java.time.Instant;
import java.util.UUID;

/** DTO de saída de um endereço de usuário. */
public record AddressResponse(
        UUID id,
        String label,
        String street,
        String number,
        String complement,
        String district,
        String city,
        String state,
        String zipCode,
        boolean isDefault,
        Instant createdAt,
        Instant updatedAt
) {
}
