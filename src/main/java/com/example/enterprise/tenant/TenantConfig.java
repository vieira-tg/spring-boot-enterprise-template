package com.example.enterprise.tenant;

import org.hibernate.cfg.AvailableSettings;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Registra o resolver de tenant no Hibernate 6.
 */
@Configuration
public class TenantConfig {

    @Bean
    public HibernatePropertiesCustomizer configurarResolverDeTenant(TenantIdentifierResolver resolver) {
        return propriedades -> propriedades.put(AvailableSettings.MULTI_TENANT_IDENTIFIER_RESOLVER, resolver);
    }
}
