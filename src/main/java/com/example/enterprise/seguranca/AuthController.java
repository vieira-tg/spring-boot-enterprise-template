package com.example.enterprise.seguranca;

import com.example.enterprise.seguranca.dto.LoginRequest;
import com.example.enterprise.seguranca.dto.RefreshRequest;
import com.example.enterprise.seguranca.dto.UsuarioResponse;
import com.example.enterprise.seguranca.jwt.TokenResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints públicos de autenticação e consulta do usuário autenticado.
 */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Autenticação", description = "Login, renovação de token e dados do usuário atual")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    @Operation(summary = "Autentica com e-mail e senha e devolve access/refresh tokens")
    public TokenResponse login(@Valid @RequestBody LoginRequest requisicao) {
        return authService.login(requisicao);
    }

    @PostMapping("/refresh")
    @Operation(summary = "Renova o par de tokens a partir de um refresh token válido")
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest requisicao) {
        return authService.renovar(requisicao.refreshToken());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Revoga o refresh token informado e encerra a renovação da sessão")
    public void logout(@Valid @RequestBody RefreshRequest requisicao) {
        authService.logout(requisicao.refreshToken());
    }

    @GetMapping("/me")
    @Operation(summary = "Retorna os dados do usuário autenticado")
    public UsuarioResponse eu(@AuthenticationPrincipal Jwt jwt) {
        return authService.usuarioAtual(jwt);
    }
}
