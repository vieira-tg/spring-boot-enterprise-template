package com.example.enterprise.comum.erro;

/**
 * Exceção para refresh token inválido, expirado ou do tipo errado.
 */
public class TokenInvalidoException extends RuntimeException {

    public TokenInvalidoException() {
        super("Token inválido ou expirado.");
    }
}
