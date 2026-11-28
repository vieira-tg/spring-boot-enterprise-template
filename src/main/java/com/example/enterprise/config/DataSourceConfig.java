package com.example.enterprise.config;

import com.example.enterprise.tenant.TenantAwareDataSource;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import javax.sql.DataSource;

/**
 * Configuração explícita do pool da aplicação.
 *
 * <p>O Hikari é construído com as credenciais do usuário da aplicação (sem BYPASSRLS) e
 * embrulhado no {@link TenantAwareDataSource}, que é o bean {@code @Primary} usado por JPA,
 * JdbcTemplate e pelo actuator. O Flyway usa um DataSource próprio, com as credenciais de
 * migração, definido por {@code spring.flyway.url/user/password}.</p>
 */
@Configuration
@EnableConfigurationProperties(DataSourceProperties.class)
public class DataSourceConfig {

    @Bean
    @ConfigurationProperties("spring.datasource.hikari")
    public HikariDataSource hikariDataSource(DataSourceProperties properties) {
        return properties.initializeDataSourceBuilder()
                .type(HikariDataSource.class)
                .build();
    }

    @Bean
    @Primary
    public DataSource dataSource(HikariDataSource hikariDataSource) {
        return new TenantAwareDataSource(hikariDataSource);
    }
}
