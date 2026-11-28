package com.example.enterprise.cliente;

import com.example.enterprise.cliente.dto.ClienteRequest;
import com.example.enterprise.cliente.dto.ClienteResponse;
import com.example.enterprise.comum.erro.RecursoNaoEncontradoException;
import com.example.enterprise.comum.erro.RegraDeNegocioException;
import com.example.enterprise.comum.paginacao.PaginaResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Regras de cadastro de clientes. O isolamento por tenant é garantido pelo Hibernate.
 */
@Service
public class ClienteService {

    private final ClienteRepository repositorio;
    private final ClienteMapper mapper;

    public ClienteService(ClienteRepository repositorio, ClienteMapper mapper) {
        this.repositorio = repositorio;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public PaginaResponse<ClienteResponse> listar(String nome, Boolean ativo, Pageable pageable) {
        Page<Cliente> pagina = repositorio.findAll(ClienteEspecificacoes.comFiltro(nome, ativo), pageable);
        return PaginaResponse.de(pagina.map(mapper::paraResponse));
    }

    @Transactional(readOnly = true)
    public ClienteResponse buscar(Long id) {
        return mapper.paraResponse(buscarEntidade(id));
    }

    @Transactional
    public ClienteResponse criar(ClienteRequest requisicao) {
        // Normaliza o e-mail antes das verificações de unicidade.
        String email = requisicao.email().trim().toLowerCase();
        String documento = requisicao.documento().trim();

        // O e-mail deve ser único dentro do tenant.
        if (repositorio.existsByEmailIgnoreCase(email)) {
            throw new RegraDeNegocioException("Já existe um cliente com este e-mail neste tenant.");
        }

        // O documento deve ser único dentro do tenant.
        if (repositorio.existsByDocumentoIgnoreCase(documento)) {
            throw new RegraDeNegocioException("Já existe um cliente com este documento neste tenant.");
        }

        Cliente cliente = mapper.paraEntidade(requisicao);
        return mapper.paraResponse(repositorio.save(cliente));
    }

    @Transactional
    public ClienteResponse atualizar(Long id, ClienteRequest requisicao) {
        Cliente cliente = buscarEntidade(id);

        // Verifica unicidade de e-mail ignorando o próprio registro.
        if (repositorio.existsByEmailIgnoreCaseAndIdNot(requisicao.email().trim().toLowerCase(), id)) {
            throw new RegraDeNegocioException("Já existe outro cliente com este e-mail neste tenant.");
        }

        // Verifica unicidade de documento ignorando o próprio registro.
        if (repositorio.existsByDocumentoIgnoreCaseAndIdNot(requisicao.documento().trim(), id)) {
            throw new RegraDeNegocioException("Já existe outro cliente com este documento neste tenant.");
        }

        mapper.atualizarEntidade(cliente, requisicao);
        return mapper.paraResponse(repositorio.save(cliente));
    }

    @Transactional
    public void excluir(Long id) {
        Cliente cliente = buscarEntidade(id);
        repositorio.delete(cliente);
    }

    private Cliente buscarEntidade(Long id) {
        // O @TenantId faz o findById retornar vazio quando o id pertence a outro tenant.
        return repositorio.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Cliente", id));
    }
}
