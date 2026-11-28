package com.example.enterprise.auditoria.dto;

import java.time.Instant;

/**
 * Uma revisão do histórico de uma entidade.
 */
public record RevisaoResponse(
        String entidade,
        Long entidadeId,
        int numeroRevisao,
        Instant dataHora,
        String usuario,
        String tenant,
        String tipoAlteracao
) {
}
