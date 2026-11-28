package com.example.enterprise.pedido.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Item solicitado na criação do pedido. Preço e subtotal são calculados no servidor.
 */
public record ItemPedidoRequest(
        @NotNull(message = "O produto é obrigatório.")
        Long produtoId,

        @NotNull(message = "A quantidade é obrigatória.")
        @Min(value = 1, message = "A quantidade deve ser no mínimo 1.")
        @Max(value = 999, message = "A quantidade deve ser no máximo 999.")
        Integer quantidade
) {
}
