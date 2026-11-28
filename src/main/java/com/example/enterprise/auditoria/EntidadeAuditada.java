package com.example.enterprise.auditoria;

import com.example.enterprise.cliente.Cliente;
import com.example.enterprise.comum.erro.ParametroInvalidoException;
import com.example.enterprise.pedido.Pedido;
import com.example.enterprise.produto.Produto;

import java.util.Arrays;

/**
 * Lista fechada de entidades cujo histórico pode ser consultado.
 * Evita carregamento arbitrário de classes a partir da URL.
 */
public enum EntidadeAuditada {

    CLIENTES("clientes", "Cliente", Cliente.class),
    PRODUTOS("produtos", "Produto", Produto.class),
    PEDIDOS("pedidos", "Pedido", Pedido.class);

    private final String caminho;
    private final String nome;
    private final Class<?> classe;

    EntidadeAuditada(String caminho, String nome, Class<?> classe) {
        this.caminho = caminho;
        this.nome = nome;
        this.classe = classe;
    }

    public static EntidadeAuditada porCaminho(String valor) {
        // Percorre a allowlist com for explícito; qualquer outro valor é rejeitado.
        for (EntidadeAuditada entidade : values()) {
            if (entidade.caminho.equalsIgnoreCase(valor)) {
                return entidade;
            }
        }
        throw new ParametroInvalidoException(
                "Entidade inválida. Valores aceitos: " + Arrays.toString(valoresPermitidos()) + ".");
    }

    private static String[] valoresPermitidos() {
        String[] valores = new String[values().length];
        for (int i = 0; i < values().length; i++) {
            valores[i] = values()[i].caminho;
        }
        return valores;
    }

    public String getCaminho() {
        return caminho;
    }

    public String getNome() {
        return nome;
    }

    public Class<?> getClasse() {
        return classe;
    }
}
