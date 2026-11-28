package com.example.enterprise.cliente;

import com.example.enterprise.cliente.dto.ClienteRequest;
import com.example.enterprise.cliente.dto.ClienteResponse;
import com.example.enterprise.comum.paginacao.PaginaResponse;
import com.example.enterprise.comum.paginacao.Paginacao;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.Set;

/**
 * API de clientes do tenant autenticado. Leitura para ADMIN e USUARIO; escrita apenas ADMIN.
 */
@RestController
@RequestMapping("/api/v1/clientes")
@Tag(name = "Clientes", description = "Cadastro de clientes isolado por tenant")
public class ClienteController {

    private static final Set<String> CAMPOS_ORDENACAO = Set.of(
            "id", "nome", "email", "documento", "ativo", "criadoEm", "atualizadoEm"
    );

    private final ClienteService clienteService;

    public ClienteController(ClienteService clienteService) {
        this.clienteService = clienteService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'USUARIO')")
    @Operation(summary = "Lista clientes com paginação, ordenação e filtros")
    public PaginaResponse<ClienteResponse> listar(
            @RequestParam(required = false) String nome,
            @RequestParam(required = false) Boolean ativo,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "nome") String sort,
            @RequestParam(defaultValue = "ASC") Sort.Direction direction
    ) {
        Pageable pageable = Paginacao.criar(page, size, sort, direction, CAMPOS_ORDENACAO);
        return clienteService.listar(nome, ativo, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'USUARIO')")
    @Operation(summary = "Busca um cliente do tenant pelo id")
    public ClienteResponse buscar(@PathVariable Long id) {
        return clienteService.buscar(id);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Cria um cliente no tenant autenticado")
    public ResponseEntity<ClienteResponse> criar(@Valid @RequestBody ClienteRequest requisicao) {
        ClienteResponse criado = clienteService.criar(requisicao);
        return ResponseEntity.created(URI.create("/api/v1/clientes/" + criado.id())).body(criado);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Atualiza um cliente do tenant autenticado")
    public ClienteResponse atualizar(@PathVariable Long id, @Valid @RequestBody ClienteRequest requisicao) {
        return clienteService.atualizar(id, requisicao);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Exclui um cliente do tenant autenticado")
    public ResponseEntity<Void> excluir(@PathVariable Long id) {
        clienteService.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
