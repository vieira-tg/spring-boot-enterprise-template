package com.example.enterprise.tenant;

import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.springframework.stereotype.Component;

/**
 * Informa ao Hibernate qual é o tenant da sessão atual.
 *
 * <p>O Hibernate chama este resolver no momento em que a sessão é criada. Por isso o filtro
 * HTTP precisa definir o {@link TenantContext} antes de qualquer acesso a dados.</p>
 */
@Component
public class TenantIdentifierResolver implements CurrentTenantIdentifierResolver<String> {

    @Override
    public String resolveCurrentTenantIdentifier() {
        // Fora de uma requisição autenticada usa o tenant técnico, que não acessa dados de negócio.
        return TenantContext.obterOuPadrao();
    }

    @Override
    public boolean validateExistingCurrentSessions() {
        // Impede que uma sessão aberta para um tenant seja reutilizada por outro.
        return true;
    }
}
