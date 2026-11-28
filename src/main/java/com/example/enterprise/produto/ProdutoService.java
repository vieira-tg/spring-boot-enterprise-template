package com.example.enterprise.produto;

import com.example.enterprise.comum.erro.RecursoNaoEncontradoException;
import com.example.enterprise.comum.erro.RegraDeNegocioException;
import com.example.enterprise.comum.paginacao.PaginaResponse;
import com.example.enterprise.produto.dto.ProdutoRequest;
import com.example.enterprise.produto.dto.ProdutoResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Regras de cadastro de produtos, sempre limitadas ao tenant autenticado.
 */
@Service
public class ProdutoService {

    private final ProdutoRepository repositorio;
    private final ProdutoMapper mapper;

    public ProdutoService(ProdutoRepository repositorio, ProdutoMapper mapper) {
        this.repositorio = repositorio;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public PaginaResponse<ProdutoResponse> listar(String nome, String sku, Boolean ativo, Pageable pageable) {
        Page<Produto> pagina = repositorio.findAll(ProdutoEspecificacoes.comFiltro(nome, sku, ativo), pageable);
        return PaginaResponse.de(pagina.map(mapper::paraResponse));
    }

    @Transactional(readOnly = true)
    public ProdutoResponse buscar(Long id) {
        return mapper.paraResponse(buscarEntidade(id));
    }

    @Transactional
    public ProdutoResponse criar(ProdutoRequest requisicao) {
        // O SKU é único dentro do tenant.
        if (repositorio.existsBySkuIgnoreCase(requisicao.sku().trim())) {
            throw new RegraDeNegocioException("Já existe um produto com este SKU neste tenant.");
        }

        Produto produto = mapper.paraEntidade(requisicao);
        return mapper.paraResponse(repositorio.save(produto));
    }

    @Transactional
    public ProdutoResponse atualizar(Long id, ProdutoRequest requisicao) {
        Produto produto = buscarEntidade(id);

        // Verifica unicidade de SKU ignorando o próprio registro.
        if (repositorio.existsBySkuIgnoreCaseAndIdNot(requisicao.sku().trim(), id)) {
            throw new RegraDeNegocioException("Já existe outro produto com este SKU neste tenant.");
        }

        mapper.atualizarEntidade(produto, requisicao);
        return mapper.paraResponse(repositorio.save(produto));
    }

    @Transactional
    public void excluir(Long id) {
        Produto produto = buscarEntidade(id);
        repositorio.delete(produto);
    }

    private Produto buscarEntidade(Long id) {
        // Consulta já filtrada pelo tenant corrente via @TenantId.
        return repositorio.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Produto", id));
    }
}
