package com.example.enterprise.seguranca;

import com.example.enterprise.comum.erro.TokenInvalidoException;
import com.example.enterprise.seguranca.jwt.JwtService;
import com.example.enterprise.seguranca.jwt.TokenResponse;
import com.example.enterprise.seguranca.jwt.TokensEmitidos;
import com.example.enterprise.seguranca.mapper.UsuarioMapper;
import com.example.enterprise.seguranca.refresh.MotivoRevogacao;
import com.example.enterprise.seguranca.refresh.RefreshToken;
import com.example.enterprise.seguranca.refresh.RefreshTokenRepository;
import com.example.enterprise.seguranca.usuario.Usuario;
import com.example.enterprise.seguranca.usuario.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Testes unitários das regras de rotação, reuso e logout, sem dependência de banco.
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final Long USUARIO_ID = 1L;
    private static final String TENANT = "tenant-alfa";

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @Mock
    private JwtDecoder jwtDecoder;

    @Mock
    private UsuarioMapper usuarioMapper;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private PlatformTransactionManager transactionManager;

    private AuthService authService;

    @BeforeEach
    void preparar() {
        lenient().when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        authService = new AuthService(
                usuarioRepository, passwordEncoder, jwtService, jwtDecoder, usuarioMapper,
                refreshTokenRepository, transactionManager);
    }

    @Test
    @DisplayName("renovação revoga o token atual, aponta o substituto e salva o novo da mesma família")
    void deveRotacionarToken() {
        UUID familiaId = UUID.randomUUID();
        UUID jtiAntigo = UUID.randomUUID();
        Instant agora = Instant.now();
        RefreshToken registro = new RefreshToken(
                jtiAntigo, familiaId, USUARIO_ID, TENANT, agora.plus(Duration.ofDays(2)));

        Usuario usuario = usuarioAtivo();
        when(jwtDecoder.decode("refresh-antigo")).thenReturn(jwtRefresh(jtiAntigo, familiaId, agora));
        when(refreshTokenRepository.buscarPorJti(jtiAntigo)).thenReturn(Optional.of(registro));
        when(usuarioRepository.buscarPorIdComPerfis(USUARIO_ID)).thenReturn(Optional.of(usuario));
        when(jwtService.emitir(any(Usuario.class), eq(familiaId), any(UUID.class)))
                .thenAnswer(invocacao -> new TokensEmitidos(
                        new TokenResponse("access-novo", "refresh-novo", "Bearer", 900, 604800),
                        invocacao.getArgument(2),
                        invocacao.getArgument(1),
                        agora.plus(Duration.ofDays(2))));

        TokenResponse resposta = authService.renovar("refresh-antigo");

        assertEquals("refresh-novo", resposta.refreshToken());
        assertNotNull(registro.getRevogadoEm());
        assertSame(MotivoRevogacao.ROTACAO, registro.getMotivoRevogacao());

        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(captor.capture());
        RefreshToken salvo = captor.getValue();
        assertEquals(jtiAntigo, registro.getJti());
        assertNotEquals(jtiAntigo, salvo.getJti());
        assertEquals(salvo.getJti(), registro.getSubstituidoPor());
        assertEquals(familiaId, salvo.getFamiliaId());
        assertEquals(TENANT, salvo.getTenantId());
        verify(transactionManager).commit(any());
    }

    @Test
    @DisplayName("reuso revoga toda a família antes de devolver 401")
    void deveRevogarFamiliaEmCasoDeReuso() {
        UUID familiaId = UUID.randomUUID();
        UUID jtiAntigo = UUID.randomUUID();
        Instant agora = Instant.now();
        RefreshToken registro = new RefreshToken(
                jtiAntigo, familiaId, USUARIO_ID, TENANT, agora.plus(Duration.ofDays(2)));
        registro.revogar(MotivoRevogacao.ROTACAO, agora.minusSeconds(30));

        when(jwtDecoder.decode("refresh-reutilizado")).thenReturn(jwtRefresh(jtiAntigo, familiaId, agora));
        when(refreshTokenRepository.buscarPorJti(jtiAntigo)).thenReturn(Optional.of(registro));

        assertThrows(TokenInvalidoException.class, () -> authService.renovar("refresh-reutilizado"));

        verify(refreshTokenRepository).revogarFamilia(eq(familiaId), eq(MotivoRevogacao.REUSO), any(Instant.class));
        verify(refreshTokenRepository, never()).save(any());
        verify(transactionManager).commit(any());
        verify(transactionManager, never()).rollback(any());
    }

    @Test
    @DisplayName("logout delega a revogação idempotente pelo jti do refresh")
    void deveRevogarNoLogout() {
        UUID familiaId = UUID.randomUUID();
        UUID jti = UUID.randomUUID();
        Instant agora = Instant.now();

        when(jwtDecoder.decode("refresh-logout")).thenReturn(jwtRefresh(jti, familiaId, agora));

        authService.logout("refresh-logout");

        verify(refreshTokenRepository).revogarPorJti(eq(jti), eq(MotivoRevogacao.LOGOUT), any(Instant.class));
    }

    private Jwt jwtRefresh(UUID jti, UUID familiaId, Instant agora) {
        return Jwt.withTokenValue("jwt-de-teste")
                .header("alg", "HS256")
                .subject(String.valueOf(USUARIO_ID))
                .issuedAt(agora)
                .expiresAt(agora.plus(Duration.ofHours(1)))
                .claim("tipo", "refresh")
                .claim("jti", jti.toString())
                .claim("familia", familiaId.toString())
                .claim("tenant", TENANT)
                .build();
    }

    private Usuario usuarioAtivo() {
        Usuario usuario = org.mockito.Mockito.mock(Usuario.class);
        when(usuario.getTenantId()).thenReturn(TENANT);
        when(usuario.getAtivo()).thenReturn(true);
        return usuario;
    }
}
