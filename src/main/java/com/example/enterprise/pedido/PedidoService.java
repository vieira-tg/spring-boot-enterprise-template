package com.example.enterprise.pedido;

import com.example.enterprise.cliente.Cliente;
import com.example.enterprise.cliente.ClienteRepository;
import com.example.enterprise.comum.erro.RecursoNaoEncontradoException;
import com.example.enterprise.comum.erro.RegraDeNegocioException;
import com.example.enterprise.comum.paginacao.PaginaResponse;
import com.example.enterprise.pedido.dto.CriarPedidoRequest;
import com.example.enterprise.pedido.dto.ItemPedidoRequest;
import com.example.enterprise.pedido.dto.PedidoResponse;
import com.example.enterprise.pedido.dto.PedidoResumoResponse;
import com.example.enterprise.produto.Produto;
import com.example.enterprise.produto.ProdutoRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;

/**
 * Regras de negócio do pedido.
 *
 * <p>Os preços e o valor total são sempre calculados no servidor. O cliente envia apenas
 * produto e quantidade. O isolamento por tenant é aplicado pelos repositórios com {@code @TenantId}.</p>
 */
@Service
public class PedidoService {

    private static final BigDecimal VALOR_MAXIMO_PEDIDO = new BigDecimal("1000000.00");

    private final PedidoRepository pedidoRepository;
    private final ClienteRepository clienteRepository;
    private final ProdutoRepository produtoRepository;
    private final PedidoMapper mapper;

    public PedidoService(
            PedidoRepository pedidoRepository,
            ClienteRepository clienteRepository,
            ProdutoRepository produtoRepository,
            PedidoMapper mapper
    ) {
        this.pedidoRepository = pedidoRepository;
        this.clienteRepository = clienteRepository;
        this.produtoRepository = produtoRepository;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public PaginaResponse<PedidoResumoResponse> listar(
            StatusPedido status,
            Long clienteId,
            Pageable pageable
    ) {
        Page<Pedido> pagina;

        // Escolhe a consulta mais específica para status e cliente.
        if (status != null && clienteId != null) {
            pagina = pedidoRepository.findByStatusAndClienteId(status, clienteId, pageable);
        } else if (status != null) {
            pagina = pedidoRepository.findByStatus(status, pageable);
        } else if (clienteId != null) {
            pagina = pedidoRepository.findByClienteId(clienteId, pageable);
        } else {
            pagina = pedidoRepository.findAll(pageable);
        }

        return PaginaResponse.de(pagina.map(mapper::paraResumo));
    }

    @Transactional(readOnly = true)
    public PedidoResponse buscar(Long id) {
        return mapper.paraDetalhe(buscarEntidade(id));
    }

    @Transactional
    public PedidoResponse criar(CriarPedidoRequest requisicao) {
        // 1. Carrega o cliente do tenant atual; id de outro tenant resulta em 404.
        Cliente cliente = clienteRepository.findById(requisicao.clienteId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Cliente", requisicao.clienteId()));

        // 2. Cliente inativo não pode realizar pedidos.
        if (!Boolean.TRUE.equals(cliente.getAtivo())) {
            throw new RegraDeNegocioException("O cliente informado está inativo.");
        }

        // 3. Normaliza a observação opcional.
        String observacao = (requisicao.observacao() == null || requisicao.observacao().isBlank())
                ? null
                : requisicao.observacao().trim();

        Pedido pedido = new Pedido(cliente, observacao);
        Set<Long> produtosProcessados = new HashSet<>();
        BigDecimal total = BigDecimal.ZERO.setScale(2);

        // 4. Percorre cada item recebido, validando produto, quantidade e duplicidade.
        for (ItemPedidoRequest itemRequisicao : requisicao.itens()) {
            // 4.1. Um mesmo produto não pode aparecer duas vezes no pedido.
            if (!produtosProcessados.add(itemRequisicao.produtoId())) {
                throw new RegraDeNegocioException(
                        "O produto de id " + itemRequisicao.produtoId() + " foi informado mais de uma vez.");
            }

            // 4.2. Carrega o produto no tenant atual; produto de outro tenant resulta em 404.
            Produto produto = produtoRepository.findById(itemRequisicao.produtoId())
                    .orElseThrow(() -> new RecursoNaoEncontradoException("Produto", itemRequisicao.produtoId()));

            // 4.3. Produto inativo não pode ser vendido.
            if (!Boolean.TRUE.equals(produto.getAtivo())) {
                throw new RegraDeNegocioException("O produto '" + produto.getNome() + "' está inativo.");
            }

            // 4.4. Revalida a quantidade no service, além do Bean Validation.
            if (itemRequisicao.quantidade() == null || itemRequisicao.quantidade() < 1) {
                throw new RegraDeNegocioException("A quantidade do produto deve ser no mínimo 1.");
            }

            // 4.5. Cria o item com o preço vigente no servidor; o subtotal é calculado na entidade.
            PedidoItem item = new PedidoItem(produto, itemRequisicao.quantidade(), produto.getPreco());

            // 4.6. Acumula o subtotal no valor total do pedido.
            total = total.add(item.getSubtotal());

            // 4.7. Associa o item ao pedido para persistência em cascata.
            pedido.adicionarItem(item);
        }

        // 5. Aplica o limite de valor por pedido como regra de negócio.
        if (total.compareTo(VALOR_MAXIMO_PEDIDO) > 0) {
            throw new RegraDeNegocioException("O valor total do pedido não pode ultrapassar R$ 1.000.000,00.");
        }

        // 6. Define o total calculado e persiste o agregado.
        pedido.definirValorTotal(total);
        return mapper.paraDetalhe(pedidoRepository.save(pedido));
    }

    @Transactional
    public PedidoResponse confirmar(Long id) {
        Pedido pedido = buscarEntidade(id);

        // Somente pedidos abertos podem ser confirmados.
        if (pedido.getStatus() != StatusPedido.ABERTO) {
            throw new RegraDeNegocioException("Somente pedidos com status ABERTO podem ser confirmados.");
        }

        // Um pedido aberto sem itens não pode ser confirmado.
        if (pedido.getItens().isEmpty()) {
            throw new RegraDeNegocioException("Um pedido sem itens não pode ser confirmado.");
        }

        pedido.confirmar();
        return mapper.paraDetalhe(pedidoRepository.save(pedido));
    }

    @Transactional
    public PedidoResponse cancelar(Long id) {
        Pedido pedido = buscarEntidade(id);

        // Pedido já cancelado não pode ser cancelado novamente.
        if (pedido.getStatus() == StatusPedido.CANCELADO) {
            throw new RegraDeNegocioException("O pedido já está cancelado.");
        }

        // Pedido confirmado não pode ser cancelado por este fluxo simplificado.
        if (pedido.getStatus() == StatusPedido.CONFIRMADO) {
            throw new RegraDeNegocioException("Pedido confirmado não pode ser cancelado.");
        }

        pedido.cancelar();
        return mapper.paraDetalhe(pedidoRepository.save(pedido));
    }

    private Pedido buscarEntidade(Long id) {
        // O @TenantId garante que pedidos de outro tenant não sejam retornados.
        return pedidoRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Pedido", id));
    }
}
