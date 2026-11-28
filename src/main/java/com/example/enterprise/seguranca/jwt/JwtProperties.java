package com.example.enterprise.seguranca.jwt;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Configuração do JWT, alimentada por variáveis de ambiente.
 */
@ConfigurationProperties(prefix = "app.seguranca.jwt")
public record JwtProperties(
        String issuer,
        String secret,
        Duration accessTokenTtl,
        Duration refreshTokenTtl
) {

    public JwtProperties {
        // Falha cedo quando a chave não foi configurada, em vez de subir com segurança fraca.
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("A variável de ambiente JWT_SECRET é obrigatória.");
        }
        // Define padrões seguros apenas para os tempos de vida.
        if (accessTokenTtl == null) {
            accessTokenTtl = Duration.ofMinutes(15);
        }
        if (refreshTokenTtl == null) {
            refreshTokenTtl = Duration.ofDays(7);
        }
        if (issuer == null || issuer.isBlank()) {
            issuer = "spring-boot-enterprise-template";
        }
    }
}
