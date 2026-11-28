package com.example.enterprise.seguranca.jwt;

import java.time.Instant;
import java.util.UUID;

/**
 * Resultado da emissão: resposta HTTP mais os metadados que o serviço precisa persistir.
 */
public record TokensEmitidos(
        TokenResponse resposta,
        UUID jti,
        UUID familiaId,
        Instant expiraEm
) {
}
