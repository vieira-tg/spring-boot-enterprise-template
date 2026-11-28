package com.example.enterprise.suporte;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Base dos testes de integração. Sobe um PostgreSQL real via Testcontainers, reutilizado
 * por todas as classes para reduzir o tempo de execução.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class TesteIntegracaoBase {

    protected static final PostgreSQLContainer POSTGRES;

    static {
        // O container é único por JVM; as classes de teste compartilham o mesmo banco.
        POSTGRES = new PostgreSQLContainer("postgres:17-alpine")
                .withDatabaseName("enterprise")
                .withUsername("enterprise")
                .withPassword("enterprise");
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void configurarBanco(DynamicPropertyRegistry registry) {
        // A aplicação conecta com a role sem BYPASSRLS; o Flyway conecta como admin do container.
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", () -> "enterprise_app");
        registry.add("spring.datasource.password", () -> "enterprise_app");

        // URL própria faz o Boot 4 criar um SimpleDriverDataSource só para o Flyway
        // (FlywayAutoConfiguration#getMigrationDataSource), sem tocar no Hikari da aplicação.
        registry.add("spring.flyway.url", POSTGRES::getJdbcUrl);
        registry.add("spring.flyway.user", POSTGRES::getUsername);
        registry.add("spring.flyway.password", POSTGRES::getPassword);
    }

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    protected String login(String email, String senha) throws Exception {
        String corpo = objectMapper.writeValueAsString(Map.of("email", email, "senha", senha));

        MvcResult resultado = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode json = objectMapper.readTree(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8));
        return json.get("accessToken").asText();
    }

    protected String bearer(String token) {
        return "Bearer " + token;
    }
}
