package com.example.enterprise;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Ponto de entrada da API corporativa multi-tenant de referência.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class EnterpriseTemplateApplication {

    public static void main(String[] args) {
        SpringApplication.run(EnterpriseTemplateApplication.class, args);
    }
}
