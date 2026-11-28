package com.example.enterprise.pedido;

import com.example.enterprise.cliente.Cliente;
import com.example.enterprise.cliente.ClienteRepository;
import com.example.enterprise.comum.erro.RecursoNaoEncontradoException;
import com.example.enterprise.comum.erro.RegraDeNegocioException;
import com.example.enterprise.pedido.dto.CriarPedidoRequest;
import com.example.enterprise.pedido.dto.ItemPedidoRequest;
import com.example.enterprise.pedido.dto.PedidoResponse;
import com.example.enterprise.produto.Produto;
import com.example.enterprise.produto.ProdutoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Testes unitários das regras de negócio de pedido, sem banco de dados.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PedidoServiceTest {

    @Mock
    private PedidoRepository pedidoRepository;

    @Mock
    private ClienteRepository clienteRepository;

    @Mock
    private ProdutoRepository produtoRepository;

    private PedidoService service;

    @BeforeEach
    void configurar() {
        service = new PedidoService(pedidoRepository, clienteRepository, produtoRepository, new PedidoMapper());
    }

    @Test
    @DisplayName("cria pedido aberto e calcula o total com os preços do servidor")
    void deveCalcularTotalDoPedido() {
        Cliente cliente = cliente(1L, true);
        Produto produtoA = produto(10L, "Produto A", "10.50", true);
        Produto produtoB = produto(20L, "Produto B", "5.00", true);

        // Os mocks são criados antes do stubbing para não aninhar chamadas do Mockito.
        when(clienteRepository.findById(1L)).thenReturn(Optional.of(cliente));
        when(produtoRepository.findById(10L)).thenReturn(Optional.of(produtoA));
        when(produtoRepository.findById(20L)).thenReturn(Optional.of(produtoB));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invacao -> invacao.getArgument(0));

        CriarPedidoRequest requisicao = new CriarPedidoRequest(
                1L,
                "Pedido de teste",
                List.of(new ItemPedidoRequest(10L, 2), new ItemPedidoRequest(20L, 3))
        );

        PedidoResponse resposta = service.criar(requisicao);

        assertThat(resposta.status()).isEqualTo(StatusPedido.ABERTO);
        assertThat(resposta.valorTotal()).isEqualByComparingTo("36.00");
        assertThat(resposta.itens()).hasSize(2);
        assertThat(resposta.itens().get(0).subtotal()).isEqualByComparingTo("21.00");
        assertThat(resposta.itens().get(1).subtotal()).isEqualByComparingTo("15.00");
        verify(pedidoRepository).save(any(Pedido.class));
    }

    @Test
    @DisplayName("rejeita produto repetido no mesmo pedido")
    void deveRejeitarProdutoDuplicado() {
        Cliente cliente = cliente(1L, true);
        Produto produto = produto(10L, "Produto A", "10.00", true);
        when(clienteRepository.findById(1L)).thenReturn(Optional.of(cliente));
        when(produtoRepository.findById(10L)).thenReturn(Optional.of(produto));

        CriarPedidoRequest requisicao = new CriarPedidoRequest(
                1L,
                null,
                List.of(new ItemPedidoRequest(10L, 1), new ItemPedidoRequest(10L, 2))
        );

        assertThatThrownBy(() -> service.criar(requisicao))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("mais de uma vez");

        verify(pedidoRepository, never()).save(any());
    }

    @Test
    @DisplayName("rejeita produto inativo")
    void deveRejeitarProdutoInativo() {
        Cliente cliente = cliente(1L, true);
        Produto produto = produto(10L, "Produto Inativo", "10.00", false);
        when(clienteRepository.findById(1L)).thenReturn(Optional.of(cliente));
        when(produtoRepository.findById(10L)).thenReturn(Optional.of(produto));

        CriarPedidoRequest requisicao = new CriarPedidoRequest(
                1L, null, List.of(new ItemPedidoRequest(10L, 1))
        );

        assertThatThrownBy(() -> service.criar(requisicao))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("inativo");
    }

    @Test
    @DisplayName("rejeita cliente inativo")
    void deveRejeitarClienteInativo() {
        Cliente cliente = cliente(1L, false);
        when(clienteRepository.findById(1L)).thenReturn(Optional.of(cliente));

        CriarPedidoRequest requisicao = new CriarPedidoRequest(
                1L, null, List.of(new ItemPedidoRequest(10L, 1))
        );

        assertThatThrownBy(() -> service.criar(requisicao))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("cliente informado está inativo");
    }

    @Test
    @DisplayName("recurso de outro tenant é tratado como inexistente")
    void deveTratarProdutoInexistenteNoTenant() {
        Cliente cliente = cliente(1L, true);
        when(clienteRepository.findById(1L)).thenReturn(Optional.of(cliente));
        when(produtoRepository.findById(99L)).thenReturn(Optional.empty());

        CriarPedidoRequest requisicao = new CriarPedidoRequest(
                1L, null, List.of(new ItemPedidoRequest(99L, 1))
        );

        assertThatThrownBy(() -> service.criar(requisicao))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    @DisplayName("rejeita pedido acima do limite de valor")
    void deveRejeitarPedidoAcimaDoLimite() {
        Cliente cliente = cliente(1L, true);
        Produto produto = produto(10L, "Produto Caro", "1000000.01", true);
        when(clienteRepository.findById(1L)).thenReturn(Optional.of(cliente));
        when(produtoRepository.findById(10L)).thenReturn(Optional.of(produto));

        CriarPedidoRequest requisicao = new CriarPedidoRequest(
                1L, null, List.of(new ItemPedidoRequest(10L, 1))
        );

        assertThatThrownBy(() -> service.criar(requisicao))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("1.000.000,00");
    }

    @Test
    @DisplayName("confirma apenas pedido aberto")
    void deveConfirmarPedidoAberto() {
        Pedido pedido = pedidoExistente(5L);
        when(pedidoRepository.findById(5L)).thenReturn(Optional.of(pedido));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invacao -> invacao.getArgument(0));

        PedidoResponse resposta = service.confirmar(5L);

        assertThat(resposta.status()).isEqualTo(StatusPedido.CONFIRMADO);
    }

    @Test
    @DisplayName("não confirma pedido já confirmado")
    void naoDeveConfirmarPedidoJaConfirmado() {
        Pedido pedido = pedidoExistente(5L);
        pedido.confirmar();
        when(pedidoRepository.findById(5L)).thenReturn(Optional.of(pedido));

        assertThatThrownBy(() -> service.confirmar(5L))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("ABERTO");
    }

    @Test
    @DisplayName("não cancela pedido confirmado")
    void naoDeveCancelarPedidoConfirmado() {
        Pedido pedido = pedidoExistente(5L);
        pedido.confirmar();
        when(pedidoRepository.findById(5L)).thenReturn(Optional.of(pedido));

        assertThatThrownBy(() -> service.cancelar(5L))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("confirmado");
    }

    @Test
    @DisplayName("cancela pedido aberto")
    void deveCancelarPedidoAberto() {
        Pedido pedido = pedidoExistente(5L);
        when(pedidoRepository.findById(5L)).thenReturn(Optional.of(pedido));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invacao -> invacao.getArgument(0));

        PedidoResponse resposta = service.cancelar(5L);

        assertThat(resposta.status()).isEqualTo(StatusPedido.CANCELADO);
    }

    private Cliente cliente(Long id, boolean ativo) {
        Cliente cliente = org.mockito.Mockito.mock(Cliente.class);
        when(cliente.getId()).thenReturn(id);
        when(cliente.getNome()).thenReturn("Cliente " + id);
        when(cliente.getAtivo()).thenReturn(ativo);
        return cliente;
    }

    private Produto produto(Long id, String nome, String preco, boolean ativo) {
        Produto produto = org.mockito.Mockito.mock(Produto.class);
        when(produto.getId()).thenReturn(id);
        when(produto.getNome()).thenReturn(nome);
        when(produto.getPreco()).thenReturn(new BigDecimal(preco));
        when(produto.getAtivo()).thenReturn(ativo);
        return produto;
    }

    private Pedido pedidoExistente(Long id) {
        Cliente cliente = cliente(1L, true);
        Produto produto = produto(10L, "Produto", "10.00", true);

        Pedido pedido = new Pedido(cliente, null);
        // Usa reflexão apenas para simular um pedido já persistido em teste unitário.
        org.springframework.test.util.ReflectionTestUtils.setField(pedido, "id", id);
        pedido.adicionarItem(new PedidoItem(produto, 1, new BigDecimal("10.00")));
        pedido.definirValorTotal(new BigDecimal("10.00"));
        return pedido;
    }
}
