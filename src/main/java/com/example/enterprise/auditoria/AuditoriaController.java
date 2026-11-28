package com.example.enterprise.auditoria;

import com.example.enterprise.auditoria.dto.RevisaoResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Histórico de revisões das entidades de negócio. Exclusivo para ADMIN.
 */
@RestController
@RequestMapping("/api/v1/auditoria")
@Tag(name = "Auditoria", description = "Histórico de revisões do Envers com usuário e tenant")
public class AuditoriaController {

    private final AuditoriaService auditoriaService;

    public AuditoriaController(AuditoriaService auditoriaService) {
        this.auditoriaService = auditoriaService;
    }

    @GetMapping("/{entidade}/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Lista as revisões de um cliente, produto ou pedido do tenant autenticado")
    public List<RevisaoResponse> historico(
            @PathVariable String entidade,
            @PathVariable Long id
    ) {
        return auditoriaService.historico(entidade, id);
    }
}
