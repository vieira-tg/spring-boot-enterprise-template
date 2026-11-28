package com.example.enterprise.tenant;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.autoconfigure.security.SecurityProperties;
import org.springframework.core.annotation.Order;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Copia o claim {@code tenant} do JWT de acesso para o {@link TenantContext}.
 *
 * <p>Executa dentro da cadeia do Spring Security (ordem imediatamente após o filtro de segurança),
 * garantindo que a autenticação já esteja disponível e que o contexto seja limpo ao final.</p>
 */
@Component
@Order(SecurityProperties.DEFAULT_FILTER_ORDER + 10)
public class TenantFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        try {
            // Lê a autenticação já validada pelo resource server.
            Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();

            // Apenas tokens de acesso carregam o tenant para o contexto de negócio.
            if (autenticacao instanceof JwtAuthenticationToken tokenJwt) {
                String tenant = tokenJwt.getToken().getClaimAsString("tenant");
                if (tenant != null && !tenant.isBlank()) {
                    TenantContext.definir(tenant);
                }
            }

            filterChain.doFilter(request, response);
        } finally {
            // Evita vazamento de tenant entre requisições que reutilizam a mesma thread.
            TenantContext.limpar();
        }
    }
}
