package com.example.enterprise.seguranca;

import com.example.enterprise.comum.erro.CredenciaisInvalidasException;
import com.example.enterprise.comum.erro.TokenInvalidoException;
import com.example.enterprise.seguranca.dto.LoginRequest;
import com.example.enterprise.seguranca.dto.UsuarioResponse;
import com.example.enterprise.seguranca.jwt.JwtService;
import com.example.enterprise.seguranca.jwt.TokenResponse;
import com.example.enterprise.seguranca.mapper.UsuarioMapper;
import com.example.enterprise.seguranca.usuario.Usuario;
import com.example.enterprise.seguranca.usuario.UsuarioRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Regras de autenticação: login, renovação e consulta do usuário atual.
 */
@Service
public class AuthService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final JwtDecoder jwtDecoder;
    private final UsuarioMapper usuarioMapper;

    public AuthService(
            UsuarioRepository usuarioRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            JwtDecoder jwtDecoder,
            UsuarioMapper usuarioMapper
    ) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.jwtDecoder = jwtDecoder;
        this.usuarioMapper = usuarioMapper;
    }

    @Transactional(readOnly = true)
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

        return jwtService.emitir(usuario);
    }

    @Transactional(readOnly = true)
    public TokenResponse renovar(String refreshToken) {
        try {
            // Valida assinatura e expiração do refresh token.
            Jwt jwt = jwtDecoder.decode(refreshToken);

            // Rejeita access tokens apresentados no endpoint de refresh.
            if (!"refresh".equals(jwt.getClaimAsString("tipo"))) {
                throw new TokenInvalidoException();
            }

            // Recarrega o usuário para refletir usuário inativado ou perfis alterados.
            Long usuarioId = Long.valueOf(jwt.getSubject());
            Usuario usuario = usuarioRepository.buscarPorIdComPerfis(usuarioId)
                    .orElseThrow(TokenInvalidoException::new);

            if (!Boolean.TRUE.equals(usuario.getAtivo())) {
                throw new TokenInvalidoException();
            }

            return jwtService.emitir(usuario);
        } catch (JwtException | IllegalArgumentException excecao) {
            // Qualquer falha de decodificação/subject resulta em 401, sem detalhes internos.
            throw new TokenInvalidoException();
        }
    }

    @Transactional(readOnly = true)
    public UsuarioResponse usuarioAtual(Jwt jwt) {
        // O subject é o id do usuário; recarregar mantém os dados sempre atualizados.
        Long usuarioId = Long.valueOf(jwt.getSubject());
        Usuario usuario = usuarioRepository.buscarPorIdComPerfis(usuarioId)
                .orElseThrow(TokenInvalidoException::new);
        return usuarioMapper.paraResponse(usuario);
    }
}
