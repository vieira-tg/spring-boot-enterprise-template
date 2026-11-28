package com.example.enterprise.pedido.dto;

import java.math.BigDecimal;

/**
 * Item devolvido na representação detalhada do pedido.
 */
public record ItemPedidoResponse(
        Long produtoId,
        String produtoNome,
        Integer quantidade,
        BigDecimal precoUnitario,
        BigDecimal subtotal
) {
}
