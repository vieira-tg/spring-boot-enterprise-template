package com.example.enterprise.seguranca.jwt;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;

/**
 * Configura a assinatura e a validação HMAC-SHA256 dos tokens.
 */
@Configuration
public class JwtConfig {

    private static final int TAMANHO_MINIMO_BYTES = 32;

    @Bean
    public SecretKey chaveJwt(JwtProperties propriedades) {
        // A chave é recebida em Base64; o decode falha rápido se o valor for inválido.
        byte[] bytes = Base64.getDecoder().decode(propriedades.secret());

        // Exige o mínimo de 256 bits para HS256.
        if (bytes.length < TAMANHO_MINIMO_BYTES) {
            throw new IllegalStateException("JWT_SECRET deve ter pelo menos 32 bytes após o decode Base64.");
        }

        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    public JwtEncoder jwtEncoder(SecretKey chave) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(chave));
    }

    @Bean
    public JwtDecoder jwtDecoder(SecretKey chave) {
        return NimbusJwtDecoder.withSecretKey(chave)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
    }
}
