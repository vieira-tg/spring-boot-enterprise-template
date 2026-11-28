package com.example.enterprise.pedido.dto;

import com.example.enterprise.pedido.StatusPedido;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Representação resumida usada em listagens, sem carregar os itens.
 */
public record PedidoResumoResponse(
        Long id,
        Long clienteId,
        String clienteNome,
        StatusPedido status,
        BigDecimal valorTotal,
        Instant criadoEm
) {
}
