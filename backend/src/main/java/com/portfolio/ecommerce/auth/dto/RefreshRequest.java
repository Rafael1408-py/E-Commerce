package com.portfolio.ecommerce.auth.dto;

import jakarta.validation.constraints.NotBlank;

/** DTO de entrada para renovação do access token via refresh token. */
public record RefreshRequest(
        @NotBlank(message = "O refresh token é obrigatório")
        String refreshToken
) {
}
