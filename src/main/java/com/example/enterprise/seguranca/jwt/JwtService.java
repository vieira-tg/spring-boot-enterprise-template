package com.example.enterprise.seguranca.jwt;

import com.example.enterprise.seguranca.usuario.Perfil;
import com.example.enterprise.seguranca.usuario.Usuario;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Emite os tokens de acesso e de refresh a partir do usuário autenticado.
 */
@Service
public class JwtService {

    private final JwtEncoder encoder;
    private final JwtProperties propriedades;

    public JwtService(JwtEncoder encoder, JwtProperties propriedades) {
        this.encoder = encoder;
        this.propriedades = propriedades;
    }

    public TokenResponse emitir(Usuario usuario) {
        Instant agora = Instant.now();

        // O access token carrega o tenant que será usado pelo filtro e pelo Hibernate.
        String accessToken = gerarToken(usuario, agora, agora.plus(propriedades.accessTokenTtl()), "access");

        // O refresh token tem vida maior e o claim tipo impede seu uso como credencial de API.
        String refreshToken = gerarToken(usuario, agora, agora.plus(propriedades.refreshTokenTtl()), "refresh");

        return new TokenResponse(
                accessToken,
                refreshToken,
                "Bearer",
                propriedades.accessTokenTtl().toSeconds()
        );
    }

    private String gerarToken(Usuario usuario, Instant emitidoEm, Instant expiraEm, String tipo) {
        // Converte o conjunto de perfis em uma lista estável para o claim.
        List<String> perfis = new ArrayList<>();
        for (Perfil perfil : usuario.getPerfis()) {
            perfis.add(perfil.name());
        }

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(propriedades.issuer())
                .subject(String.valueOf(usuario.getId()))
                .issuedAt(emitidoEm)
                .expiresAt(expiraEm)
                .claim("email", usuario.getEmail())
                .claim("nome", usuario.getNome())
                .claim("tenant", usuario.getTenantId())
                .claim("perfis", perfis)
                .claim("tipo", tipo)
                .build();

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
