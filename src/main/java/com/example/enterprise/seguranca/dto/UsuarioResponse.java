package com.example.enterprise.seguranca.dto;

import java.util.List;

/**
 * Dados públicos do usuário autenticado.
 */
public record UsuarioResponse(
        Long id,
        String nome,
        String email,
        String tenant,
        List<String> perfis
) {
}
