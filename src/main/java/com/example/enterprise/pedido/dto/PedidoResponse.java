package com.example.enterprise.pedido.dto;

import com.example.enterprise.pedido.StatusPedido;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Representação detalhada do pedido, com itens.
 */
public record PedidoResponse(
        Long id,
        Long clienteId,
        String clienteNome,
        StatusPedido status,
        BigDecimal valorTotal,
        String observacao,
        List<ItemPedidoResponse> itens,
        Instant criadoEm,
        Instant atualizadoEm
) {
}
