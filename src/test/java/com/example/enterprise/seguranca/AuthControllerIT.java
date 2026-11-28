package com.example.enterprise.seguranca;

import com.example.enterprise.suporte.TesteIntegracaoBase;
import com.example.enterprise.seguranca.jwt.JwtProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes de autenticação: login, refresh, token expirado e uso indevido do refresh token.
 */
class AuthControllerIT extends TesteIntegracaoBase {

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private JwtProperties jwtProperties;

    @Test
    @DisplayName("login válido devolve access e refresh tokens e permite consultar /me")
    void deveAutenticarComCredenciaisValidas() throws Exception {
        String accessToken = login("admin@alfa.exemplo.com", "Senha@123");

        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", bearer(accessToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("admin@alfa.exemplo.com"))
                .andExpect(jsonPath("$.tenant").value("tenant-alfa"))
                .andExpect(jsonPath("$.perfis[0]").value("ADMIN"));
    }

    @Test
    @DisplayName("senha inválida devolve 401 em ProblemDetail sem revelar detalhes")
    void deveRecusarSenhaInvalida() throws Exception {
        String corpo = objectMapper.writeValueAsString(Map.of(
                "email", "admin@alfa.exemplo.com",
                "senha", "SenhaErrada@123"
        ));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.title").value("Não autenticado"))
                .andExpect(jsonPath("$.detail").value(containsString("Credenciais inválidas")));
    }

    @Test
    @DisplayName("requisição sem token devolve 401")
    void deveRecusarRequisicaoSemToken() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("refresh token renova os tokens, mas não pode ser usado como access token")
    void deveRenovarTokensENegarUsoDoRefreshComoAccess() throws Exception {
        String corpoLogin = objectMapper.writeValueAsString(Map.of(
                "email", "usuario@alfa.exemplo.com",
                "senha", "Senha@123"
        ));

        String respostaLogin = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoLogin))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        String refreshToken = objectMapper.readTree(respostaLogin).get("refreshToken").asText();

        // O refresh token é aceito apenas no endpoint de refresh.
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("refreshToken", refreshToken))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());

        // O mesmo refresh token não pode autenticar uma rota de negócio.
        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", bearer(refreshToken)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("token expirado devolve 401")
    void deveRecusarTokenExpirado() throws Exception {
        Instant agora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(jwtProperties.issuer())
                .subject("1")
                .issuedAt(agora.minusSeconds(3600))
                .expiresAt(agora.minusSeconds(60))
                .claim("email", "admin@alfa.exemplo.com")
                .claim("tenant", "tenant-alfa")
                .claim("perfis", List.of("ADMIN"))
                .claim("tipo", "access")
                .build();

        String tokenExpirado = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();

        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", bearer(tokenExpirado)))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
    }
}
