package com.example.enterprise.seguranca.jwt;

/**
 * Par de tokens devolvido pelo login e pelo refresh.
 */
public record TokenResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn
) {
}
