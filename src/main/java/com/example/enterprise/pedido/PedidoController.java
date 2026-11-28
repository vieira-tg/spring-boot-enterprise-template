package com.example.enterprise.pedido;

import com.example.enterprise.comum.paginacao.PaginaResponse;
import com.example.enterprise.comum.paginacao.Paginacao;
import com.example.enterprise.pedido.dto.CriarPedidoRequest;
import com.example.enterprise.pedido.dto.PedidoResponse;
import com.example.enterprise.pedido.dto.PedidoResumoResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.Set;

/**
 * API de pedidos do tenant autenticado.
 *
 * <p>USUARIO pode criar e consultar pedidos; confirmação e cancelamento são exclusivos de ADMIN.</p>
 */
@RestController
@RequestMapping("/api/v1/pedidos")
@Tag(name = "Pedidos", description = "Pedidos com cálculo de total no servidor e status controlado")
public class PedidoController {

    private static final Set<String> CAMPOS_ORDENACAO = Set.of(
            "id", "status", "valorTotal", "criadoEm", "atualizadoEm"
    );

    private final PedidoService pedidoService;

    public PedidoController(PedidoService pedidoService) {
        this.pedidoService = pedidoService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'USUARIO')")
    @Operation(summary = "Lista pedidos com paginação e filtros por status e cliente")
    public PaginaResponse<PedidoResumoResponse> listar(
            @RequestParam(required = false) StatusPedido status,
            @RequestParam(required = false) Long clienteId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "criadoEm") String sort,
            @RequestParam(defaultValue = "DESC") Sort.Direction direction
    ) {
        Pageable pageable = Paginacao.criar(page, size, sort, direction, CAMPOS_ORDENACAO);
        return pedidoService.listar(status, clienteId, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'USUARIO')")
    @Operation(summary = "Busca um pedido do tenant com seus itens")
    public PedidoResponse buscar(@PathVariable Long id) {
        return pedidoService.buscar(id);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'USUARIO')")
    @Operation(summary = "Cria um pedido calculando preços e total no servidor")
    public ResponseEntity<PedidoResponse> criar(@Valid @RequestBody CriarPedidoRequest requisicao) {
        PedidoResponse criado = pedidoService.criar(requisicao);
        return ResponseEntity.created(URI.create("/api/v1/pedidos/" + criado.id())).body(criado);
    }

    @PostMapping("/{id}/confirmar")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Confirma um pedido aberto")
    public PedidoResponse confirmar(@PathVariable Long id) {
        return pedidoService.confirmar(id);
    }

    @PostMapping("/{id}/cancelar")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Cancela um pedido aberto")
    public PedidoResponse cancelar(@PathVariable Long id) {
        return pedidoService.cancelar(id);
    }
}
