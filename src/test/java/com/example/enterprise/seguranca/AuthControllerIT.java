package com.example.enterprise.seguranca;

import com.example.enterprise.suporte.TesteIntegracaoBase;
import com.example.enterprise.seguranca.jwt.JwtProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes de autenticação: login, rotação e revogação de refresh, reuso, logout,
 * token expirado e uso indevido do refresh token como credencial de API.
 */
class AuthControllerIT extends TesteIntegracaoBase {

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private JwtDecoder jwtDecoder;

    @Autowired
    private JwtProperties jwtProperties;

    @Autowired
    private JdbcTemplate jdbcTemplate;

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

    @Test
    @DisplayName("refresh rotaciona o par de tokens e o token antigo é rejeitado")
    void deveRotacionarRefreshETornarAntigoInvalido() throws Exception {
        Tokens tokens = loginComTokens("usuario@alfa.exemplo.com", "Senha@123");
        String jtiAntigo = jtiDe(tokens.refreshToken());
        String familia = jwtDecoder.decode(tokens.refreshToken()).getClaimAsString("familia");

        String novoRefresh = refresh(tokens.refreshToken());
        String jtiNovo = jtiDe(novoRefresh);
        assertNotEquals(tokens.refreshToken(), novoRefresh);

        // A família é preservada na rotação e o novo token é utilizável.
        assertEquals(familia, jwtDecoder.decode(novoRefresh).getClaimAsString("familia"));
        refresh(novoRefresh);

        // O banco registra quem substituiu o token e por qual motivo.
        Map<String, Object> linhaAntiga = jdbcTemplate.queryForMap(
                "select revogado_em, motivo_revogacao, substituido_por from refresh_tokens where jti = ?",
                UUID.fromString(jtiAntigo));
        assertNotNull(linhaAntiga.get("revogado_em"));
        assertEquals("ROTACAO", linhaAntiga.get("motivo_revogacao"));
        assertEquals(jtiNovo, String.valueOf(linhaAntiga.get("substituido_por")));

        // O token antigo não serve mais para renovar.
        mockMvc.perform(requisicaoRefresh(tokens.refreshToken()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("reutilizar o token antigo revoga a família e o token novo também é rejeitado")
    void deveRevogarFamiliaQuandoTokenAntigoForReutilizado() throws Exception {
        Tokens tokens = loginComTokens("admin@alfa.exemplo.com", "Senha@123");
        String novoRefresh = refresh(tokens.refreshToken());

        // O token antigo já foi revogado pela rotação; reapresentá-lo dispara o reuso.
        mockMvc.perform(requisicaoRefresh(tokens.refreshToken()))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"));

        // O token gerado na rotação também deixa de ser aceito.
        mockMvc.perform(requisicaoRefresh(novoRefresh))
                .andExpect(status().isUnauthorized());

        Map<String, Object> linhaNova = jdbcTemplate.queryForMap(
                "select revogado_em, motivo_revogacao from refresh_tokens where jti = ?",
                UUID.fromString(jtiDe(novoRefresh)));
        assertNotNull(linhaNova.get("revogado_em"));
        assertEquals("REUSO", linhaNova.get("motivo_revogacao"));
    }

    @Test
    @DisplayName("logout revoga o refresh, é idempotente e o refresh posterior devolve 401")
    void deveRevogarRefreshNoLogout() throws Exception {
        Tokens tokens = loginComTokens("usuario@alfa.exemplo.com", "Senha@123");
        String jti = jtiDe(tokens.refreshToken());

        mockMvc.perform(requisicaoLogout(tokens.refreshToken()))
                .andExpect(status().isNoContent());

        // Segundo logout não revela se o token ainda existia.
        mockMvc.perform(requisicaoLogout(tokens.refreshToken()))
                .andExpect(status().isNoContent());

        mockMvc.perform(requisicaoRefresh(tokens.refreshToken()))
                .andExpect(status().isUnauthorized());

        Map<String, Object> linha = jdbcTemplate.queryForMap(
                "select revogado_em, motivo_revogacao from refresh_tokens where jti = ?",
                UUID.fromString(jti));
        assertNotNull(linha.get("revogado_em"));
        assertEquals("LOGOUT", linha.get("motivo_revogacao"));
    }

    @Test
    @DisplayName("logout com token inválido ou access token devolve 401")
    void deveRecusarLogoutComTokenInvalido() throws Exception {
        Tokens tokens = loginComTokens("admin@alfa.exemplo.com", "Senha@123");

        mockMvc.perform(requisicaoLogout("token-que-nao-e-jwt"))
                .andExpect(status().isUnauthorized());

        // Um access token assinado corretamente também não é refresh.
        mockMvc.perform(requisicaoLogout(tokens.accessToken()))
                .andExpect(status().isUnauthorized());
    }

    private Tokens loginComTokens(String email, String senha) throws Exception {
        String corpo = objectMapper.writeValueAsString(Map.of("email", email, "senha", senha));
        String resposta = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        var json = objectMapper.readTree(resposta);
        return new Tokens(json.get("accessToken").asText(), json.get("refreshToken").asText());
    }

    private String refresh(String refreshToken) throws Exception {
        MvcResult resultado = mockMvc.perform(requisicaoRefresh(refreshToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshExpiresIn").isNumber())
                .andReturn();
        String corpo = resultado.getResponse().getContentAsString(StandardCharsets.UTF_8);
        return objectMapper.readTree(corpo).get("refreshToken").asText();
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder requisicaoRefresh(String token) {
        return post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpoRefresh(token));
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder requisicaoLogout(String token) {
        return post("/api/v1/auth/logout")
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpoRefresh(token));
    }

    private String corpoRefresh(String token) {
        try {
            return objectMapper.writeValueAsString(Map.of("refreshToken", token));
        } catch (Exception excecao) {
            throw new IllegalStateException("Não foi possível serializar a requisição de refresh.", excecao);
        }
    }

    private String jtiDe(String token) {
        return jwtDecoder.decode(token).getClaimAsString("jti");
    }

    private record Tokens(String accessToken, String refreshToken) {
    }
}
