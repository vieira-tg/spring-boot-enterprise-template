package com.example.enterprise.seguranca.jwt;

/**
 * Par de tokens devolvido pelo login e pelo refresh.
 *
 * <p>{@code expiresIn} vale para o access token e {@code refreshExpiresIn} para o refresh,
 * ambos em segundos.</p>
 */
public record TokenResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn,
        long refreshExpiresIn
) {
}
