package com.example.enterprise.produto.dto;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Representação pública de produto.
 */
public record ProdutoResponse(
        Long id,
        String nome,
        String descricao,
        BigDecimal preco,
        String sku,
        Boolean ativo,
        Instant criadoEm,
        Instant atualizadoEm
) {
}
