package com.example.enterprise.cliente.dto;

import java.time.Instant;

/**
 * Representação pública de cliente. Nunca expõe a entidade JPA.
 */
public record ClienteResponse(
        Long id,
        String nome,
        String email,
        String documento,
        Boolean ativo,
        Instant criadoEm,
        Instant atualizadoEm
) {
}
