package com.example.enterprise.pedido.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Entrada para criação de pedido. O tenant e o valor total não são aceitos do cliente.
 */
public record CriarPedidoRequest(
        @NotNull(message = "O cliente é obrigatório.")
        Long clienteId,

        @Size(max = 500, message = "A observação deve ter no máximo 500 caracteres.")
        String observacao,

        @NotEmpty(message = "O pedido deve ter pelo menos um item.")
        @Size(max = 50, message = "O pedido deve ter no máximo 50 itens.")
        List<@Valid ItemPedidoRequest> itens
) {
}
