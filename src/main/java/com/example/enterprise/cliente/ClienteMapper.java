package com.example.enterprise.cliente;

import com.example.enterprise.cliente.dto.ClienteRequest;
import com.example.enterprise.cliente.dto.ClienteResponse;
import org.springframework.stereotype.Component;

/**
 * Mapeamento manual entre Cliente e seus DTOs.
 */
@Component
public class ClienteMapper {

    public Cliente paraEntidade(ClienteRequest requisicao) {
        Cliente cliente = new Cliente();
        aplicarDados(cliente, requisicao);
        return cliente;
    }

    public void atualizarEntidade(Cliente cliente, ClienteRequest requisicao) {
        aplicarDados(cliente, requisicao);
    }

    public ClienteResponse paraResponse(Cliente cliente) {
        return new ClienteResponse(
                cliente.getId(),
                cliente.getNome(),
                cliente.getEmail(),
                cliente.getDocumento(),
                cliente.getAtivo(),
                cliente.getCriadoEm(),
                cliente.getAtualizadoEm()
        );
    }

    private void aplicarDados(Cliente cliente, ClienteRequest requisicao) {
        // Normaliza texto para evitar duplicidades por caixa ou espaços.
        cliente.setNome(requisicao.nome().trim());
        cliente.setEmail(requisicao.email().trim().toLowerCase());
        cliente.setDocumento(requisicao.documento().trim());
        cliente.setAtivo(requisicao.ativo());
    }
}
