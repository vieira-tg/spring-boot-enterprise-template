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
import java.util.UUID;

/**
 * Emite os tokens de acesso e de refresh a partir do usuário autenticado.
 *
 * <p>O refresh carrega {@code tipo=refresh}, um {@code jti} único e a família da sessão;
 * o access carrega apenas {@code tipo=access}. A expiração do refresh é devolvida
 * junto para que o AuthService possa persistir o registro sem recalcular o prazo.</p>
 */
@Service
public class JwtService {

    private static final String TIPO_ACCESS = "access";
    private static final String TIPO_REFRESH = "refresh";

    private final JwtEncoder encoder;
    private final JwtProperties propriedades;

    public JwtService(JwtEncoder encoder, JwtProperties propriedades) {
        this.encoder = encoder;
        this.propriedades = propriedades;
    }

    /**
     * Emite o par de tokens para um {@code jti} e uma família já escolhidos pelo chamador.
     */
    public TokensEmitidos emitir(Usuario usuario, UUID familiaId, UUID jti) {
        Instant agora = Instant.now();
        Instant accessExpiraEm = agora.plus(propriedades.accessTokenTtl());
        Instant refreshExpiraEm = agora.plus(propriedades.refreshTokenTtl());

        // Access e refresh tem prazos distintos; cada um recebe o seu tipo de claim.
        String accessToken = gerarToken(usuario, agora, accessExpiraEm, TIPO_ACCESS, null, null);
        String refreshToken = gerarToken(usuario, agora, refreshExpiraEm, TIPO_REFRESH, jti, familiaId);

        TokenResponse resposta = new TokenResponse(
                accessToken,
                refreshToken,
                "Bearer",
                propriedades.accessTokenTtl().toSeconds(),
                propriedades.refreshTokenTtl().toSeconds()
        );
        return new TokensEmitidos(resposta, jti, familiaId, refreshExpiraEm);
    }

    private String gerarToken(Usuario usuario, Instant emitidoEm, Instant expiraEm, String tipo,
                              UUID jti, UUID familiaId) {
        JwtClaimsSet.Builder construtor = JwtClaimsSet.builder()
                .issuer(propriedades.issuer())
                .subject(String.valueOf(usuario.getId()))
                .issuedAt(emitidoEm)
                .expiresAt(expiraEm);

        // Converte o conjunto de perfis em uma lista estável para o claim.
        List<String> perfis = new ArrayList<>();
        for (Perfil perfil : usuario.getPerfis()) {
            perfis.add(perfil.name());
        }

        // O access token carrega o tenant usado pelo filtro e pelo Hibernate.
        construtor.claim("email", usuario.getEmail())
                .claim("nome", usuario.getNome())
                .claim("tenant", usuario.getTenantId())
                .claim("perfis", perfis)
                .claim("tipo", tipo);

        // Somente o refresh identifica a sessão para permitir rotação e detecção de reuso.
        if (jti != null) {
            construtor.claim("jti", jti.toString());
        }
        if (familiaId != null) {
            construtor.claim("familia", familiaId.toString());
        }

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, construtor.build())).getTokenValue();
    }
}
