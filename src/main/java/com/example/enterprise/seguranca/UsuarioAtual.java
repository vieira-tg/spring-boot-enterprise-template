package com.example.enterprise.seguranca;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Optional;

/**
 * Acesso ao usuário autenticado na requisição atual.
 */
public final class UsuarioAtual {

    private UsuarioAtual() {
    }

    public static Optional<String> email() {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacao == null || !autenticacao.isAuthenticated()) {
            return Optional.empty();
        }
        if (autenticacao.getPrincipal() instanceof Jwt jwt) {
            return Optional.ofNullable(jwt.getClaimAsString("email"));
        }
        return Optional.ofNullable(autenticacao.getName());
    }

    public static String emailOuSistema() {
        // Usado pelo Envers quando a alteração não tem usuário HTTP (ex.: rotina interna).
        return email().orElse("sistema");
    }
}
