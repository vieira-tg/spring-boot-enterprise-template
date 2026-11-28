package com.example.enterprise.pedido;

import com.example.enterprise.pedido.dto.ItemPedidoResponse;
import com.example.enterprise.pedido.dto.PedidoResponse;
import com.example.enterprise.pedido.dto.PedidoResumoResponse;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Mapeamento manual de pedido e itens para DTOs.
 */
@Component
public class PedidoMapper {

    public PedidoResumoResponse paraResumo(Pedido pedido) {
        return new PedidoResumoResponse(
                pedido.getId(),
                pedido.getCliente().getId(),
                pedido.getCliente().getNome(),
                pedido.getStatus(),
                pedido.getValorTotal(),
                pedido.getCriadoEm()
        );
    }

    public PedidoResponse paraDetalhe(Pedido pedido) {
        // Percorre os itens explicitamente para montar a resposta sem expor entidades.
        List<ItemPedidoResponse> itens = new ArrayList<>();
        for (PedidoItem item : pedido.getItens()) {
            itens.add(new ItemPedidoResponse(
                    item.getProduto().getId(),
                    item.getProduto().getNome(),
                    item.getQuantidade(),
                    item.getPrecoUnitario(),
                    item.getSubtotal()
            ));
        }

        return new PedidoResponse(
                pedido.getId(),
                pedido.getCliente().getId(),
                pedido.getCliente().getNome(),
                pedido.getStatus(),
                pedido.getValorTotal(),
                pedido.getObservacao(),
                itens,
                pedido.getCriadoEm(),
                pedido.getAtualizadoEm()
        );
    }
}
