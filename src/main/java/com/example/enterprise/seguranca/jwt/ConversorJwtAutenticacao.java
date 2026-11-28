package com.example.enterprise.seguranca.jwt;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Converte o JWT validado em autenticação Spring Security.
 *
 * <p>Além de mapear os perfis para {@code ROLE_*}, rejeita refresh tokens na API.</p>
 */
@Component
public class ConversorJwtAutenticacao implements Converter<Jwt, AbstractAuthenticationToken> {

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        // Somente tokens do tipo access podem autenticar requisições de negócio.
        if (!"access".equals(jwt.getClaimAsString("tipo"))) {
            throw new InvalidBearerTokenException("O token informado não é um token de acesso.");
        }

        // Converte cada perfil em uma authority com o prefixo esperado pelo Spring Security.
        List<GrantedAuthority> autoridades = new ArrayList<>();
        List<String> perfis = jwt.getClaimAsStringList("perfis");
        if (perfis != null) {
            for (String perfil : perfis) {
                autoridades.add(new SimpleGrantedAuthority("ROLE_" + perfil));
            }
        }

        // Usa o e-mail como nome do principal para logs e para o Envers.
        String email = jwt.getClaimAsString("email");
        return new JwtAuthenticationToken(jwt, autoridades, email);
    }
}
