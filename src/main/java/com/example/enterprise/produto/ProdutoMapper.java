package com.example.enterprise.produto;

import com.example.enterprise.produto.dto.ProdutoRequest;
import com.example.enterprise.produto.dto.ProdutoResponse;
import org.springframework.stereotype.Component;

/**
 * Mapeamento manual entre Produto e seus DTOs.
 */
@Component
public class ProdutoMapper {

    public Produto paraEntidade(ProdutoRequest requisicao) {
        Produto produto = new Produto();
        aplicarDados(produto, requisicao);
        return produto;
    }

    public void atualizarEntidade(Produto produto, ProdutoRequest requisicao) {
        aplicarDados(produto, requisicao);
    }

    public ProdutoResponse paraResponse(Produto produto) {
        return new ProdutoResponse(
                produto.getId(),
                produto.getNome(),
                produto.getDescricao(),
                produto.getPreco(),
                produto.getSku(),
                produto.getAtivo(),
                produto.getCriadoEm(),
                produto.getAtualizadoEm()
        );
    }

    private void aplicarDados(Produto produto, ProdutoRequest requisicao) {
        // Normaliza nome e SKU; descrição vazia vira nulo para não poluir a resposta.
        produto.setNome(requisicao.nome().trim());
        produto.setDescricao(requisicao.descricao() == null || requisicao.descricao().isBlank()
                ? null
                : requisicao.descricao().trim());
        produto.setPreco(requisicao.preco());
        produto.setSku(requisicao.sku().trim().toUpperCase());
        produto.setAtivo(requisicao.ativo());
    }
}
