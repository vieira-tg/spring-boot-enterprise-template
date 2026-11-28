package com.example.enterprise.seguranca;

import com.example.enterprise.comum.erro.CredenciaisInvalidasException;
import com.example.enterprise.comum.erro.TokenInvalidoException;
import com.example.enterprise.seguranca.dto.LoginRequest;
import com.example.enterprise.seguranca.dto.UsuarioResponse;
import com.example.enterprise.seguranca.jwt.JwtService;
import com.example.enterprise.seguranca.jwt.TokenResponse;
import com.example.enterprise.seguranca.jwt.TokensEmitidos;
import com.example.enterprise.seguranca.mapper.UsuarioMapper;
import com.example.enterprise.seguranca.refresh.MotivoRevogacao;
import com.example.enterprise.seguranca.refresh.RefreshToken;
import com.example.enterprise.seguranca.refresh.RefreshTokenRepository;
import com.example.enterprise.seguranca.usuario.Usuario;
import com.example.enterprise.seguranca.usuario.UsuarioRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.UUID;

/**
 * Regras de autenticação: login, renovação com rotação de refresh, logout e usuário atual.
 *
 * <p>A revogação do refresh encerra a renovação, mas <b>não invalida access tokens já
 * emitidos</b>: eles continuam válidos até a própria expiração, como é usual em JWT stateless.</p>
 */
@Service
public class AuthService {

    private static final String TIPO_REFRESH = "refresh";

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final JwtDecoder jwtDecoder;
    private final UsuarioMapper usuarioMapper;
    private final RefreshTokenRepository refreshTokenRepository;
    private final TransactionTemplate transacao;

    public AuthService(
            UsuarioRepository usuarioRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            JwtDecoder jwtDecoder,
            UsuarioMapper usuarioMapper,
            RefreshTokenRepository refreshTokenRepository,
            PlatformTransactionManager transactionManager
    ) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.jwtDecoder = jwtDecoder;
        this.usuarioMapper = usuarioMapper;
        this.refreshTokenRepository = refreshTokenRepository;
        this.transacao = new TransactionTemplate(transactionManager);
    }

    /**
     * Autentica e cria uma nova família de refresh tokens para a sessão.
     */
    @Transactional
    public TokenResponse login(LoginRequest requisicao) {
        // Normaliza o e-mail para evitar diferenças de caixa e espaços.
        String email = requisicao.email().trim();

        // Busca o usuário pelo e-mail global; o tenant será obtido do próprio cadastro.
        Usuario usuario = usuarioRepository.buscarPorEmailComPerfis(email)
                .orElseThrow(CredenciaisInvalidasException::new);

        // Verifica situação e senha com a mesma resposta genérica para não enumerar usuários.
        if (!Boolean.TRUE.equals(usuario.getAtivo())
                || !passwordEncoder.matches(requisicao.senha(), usuario.getSenhaHash())) {
            throw new CredenciaisInvalidasException();
        }

        // Cada login inicia uma família independente, com um jti novo para o primeiro token.
        UUID familiaId = UUID.randomUUID();
        UUID jti = UUID.randomUUID();
        TokensEmitidos emitidos = jwtService.emitir(usuario, familiaId, jti);
        salvarRegistro(emitidos, usuario.getId(), usuario.getTenantId());
        return emitidos.resposta();
    }

    /**
     * Renova o par de tokens, garantindo que cada refresh só seja usado uma vez.
     *
     * <p>A transação é gerenciada por {@link TransactionTemplate} porque o caso de reuso
     * precisa confirmar a revogação da família no banco e, somente depois, devolver 401.</p>
     */
    public TokenResponse renovar(String refreshToken) {
        Jwt jwt = decodificarRefresh(refreshToken);
        ResultadoRenovacao resultado = transacao.execute(status -> renovarNoBanco(jwt));
        if (!resultado.valido()) {
            // Lança fora da transação: assim a revogação feita no caso de reuso é confirmada.
            throw new TokenInvalidoException();
        }
        return resultado.resposta();
    }

    /**
     * Revoga o refresh da sessão atual. Não revela se o token existe ou já foi revogado.
     */
    @Transactional
    public void logout(String refreshToken) {
        Jwt jwt = decodificarRefresh(refreshToken);
        UUID jti = converterUuid(jwt.getClaimAsString("jti"));
        if (jti == null) {
            throw new TokenInvalidoException();
        }

        // Update idempotente: token já revogado permanece com o motivo original.
        refreshTokenRepository.revogarPorJti(jti, MotivoRevogacao.LOGOUT, Instant.now());
    }

    @Transactional(readOnly = true)
    public UsuarioResponse usuarioAtual(Jwt jwt) {
        // O subject é o id do usuário; recarregar mantém os dados sempre atualizados.
        Long usuarioId = Long.valueOf(jwt.getSubject());
        Usuario usuario = usuarioRepository.buscarPorIdComPerfis(usuarioId)
                .orElseThrow(TokenInvalidoException::new);
        return usuarioMapper.paraResponse(usuario);
    }

    /**
     * Valida assinatura, tipo e expiração do JWT antes de qualquer acesso ao banco.
     */
    private Jwt decodificarRefresh(String refreshToken) {
        Jwt jwt;
        try {
            jwt = jwtDecoder.decode(refreshToken);
        } catch (JwtException | IllegalArgumentException excecao) {
            // Nunca registra o token em log: ele é uma credencial válida até expirar.
            throw new TokenInvalidoException();
        }

        // Rejeita access tokens e tokens sem prazo válido apresentados no endpoint de refresh.
        if (!TIPO_REFRESH.equals(jwt.getClaimAsString("tipo"))) {
            throw new TokenInvalidoException();
        }
        Instant agora = Instant.now();
        if (jwt.getExpiresAt() == null || !jwt.getExpiresAt().isAfter(agora)) {
            throw new TokenInvalidoException();
        }
        return jwt;
    }

    /**
     * Executa a rotação dentro da transação; devolve falha em vez de lançar para permitir
     * que o caso de reuso seja commitado antes do 401.
     */
    private ResultadoRenovacao renovarNoBanco(Jwt jwt) {
        UUID jti = converterUuid(jwt.getClaimAsString("jti"));
        UUID familiaId = converterUuid(jwt.getClaimAsString("familia"));
        if (jti == null || familiaId == null) {
            return ResultadoRenovacao.invalido();
        }

        // Lock pessimista serializa duas renovações simultâneas do mesmo jti.
        RefreshToken registro = refreshTokenRepository.buscarPorJti(jti).orElse(null);
        if (registro == null || !familiaId.equals(registro.getFamiliaId())) {
            return ResultadoRenovacao.invalido();
        }

        // Usuário e tenant vêm dos claims e são conferidos com o registro persistido;
        // nenhum dado de identidade é aceito no corpo da requisição.
        Long usuarioId = converterLong(jwt.getSubject());
        String tenantClaim = jwt.getClaimAsString("tenant");
        if (usuarioId == null || !usuarioId.equals(registro.getUsuarioId())
                || tenantClaim == null || !tenantClaim.equals(registro.getTenantId())) {
            return ResultadoRenovacao.invalido();
        }

        Instant agora = Instant.now();
        if (registro.getRevogadoEm() != null) {
            // Reuso detectado: revoga toda a família e retorna normalmente para commitar.
            refreshTokenRepository.revogarFamilia(familiaId, MotivoRevogacao.REUSO, agora);
            return ResultadoRenovacao.invalido();
        }
        if (registro.getExpiraEm() == null || !registro.getExpiraEm().isAfter(agora)) {
            return ResultadoRenovacao.invalido();
        }

        // Recarrega o usuário para refletir inativação ou mudança de perfis.
        Usuario usuario = usuarioRepository.buscarPorIdComPerfis(usuarioId).orElse(null);
        if (usuario == null || !Boolean.TRUE.equals(usuario.getAtivo())
                || !tenantClaim.equals(usuario.getTenantId())) {
            return ResultadoRenovacao.invalido();
        }

        // Rotação: o token atual é revogado, aponta o substituto e nasce outro da mesma família.
        UUID novoJti = UUID.randomUUID();
        TokensEmitidos emitidos = jwtService.emitir(usuario, familiaId, novoJti);
        registro.revogar(MotivoRevogacao.ROTACAO, agora);
        registro.definirSubstituidoPor(novoJti);
        salvarRegistro(emitidos, usuarioId, registro.getTenantId());
        return ResultadoRenovacao.valido(emitidos.resposta());
    }

    private void salvarRegistro(TokensEmitidos emitidos, Long usuarioId, String tenantId) {
        // Persiste só os metadados do refresh, nunca o texto do token.
        RefreshToken registro = new RefreshToken(
                emitidos.jti(), emitidos.familiaId(), usuarioId, tenantId, emitidos.expiraEm());
        refreshTokenRepository.save(registro);
    }

    private UUID converterUuid(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(valor);
        } catch (IllegalArgumentException excecao) {
            return null;
        }
    }

    private Long converterLong(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(valor);
        } catch (NumberFormatException excecao) {
            return null;
        }
    }

    /**
     * Resultado interno da renovação: somente o caso válido carrega tokens para a resposta.
     */
    private record ResultadoRenovacao(TokenResponse resposta, boolean valido) {

        static ResultadoRenovacao valido(TokenResponse resposta) {
            return new ResultadoRenovacao(resposta, true);
        }

        static ResultadoRenovacao invalido() {
            return new ResultadoRenovacao(null, false);
        }
    }
}
