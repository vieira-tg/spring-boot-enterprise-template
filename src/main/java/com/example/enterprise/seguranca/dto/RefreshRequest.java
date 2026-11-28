package com.example.enterprise.seguranca.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Solicitação de renovação do par de tokens.
 */
public record RefreshRequest(
        @NotBlank(message = "O refresh token é obrigatório.")
        String refreshToken
) {
}
