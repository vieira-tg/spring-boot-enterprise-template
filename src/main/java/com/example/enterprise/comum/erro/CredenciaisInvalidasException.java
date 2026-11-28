package com.example.enterprise.comum.erro;

/**
 * Exceção para credenciais de login inválidas. Sempre retorna HTTP 401 com mensagem genérica.
 */
public class CredenciaisInvalidasException extends RuntimeException {

    public CredenciaisInvalidasException() {
        super("Credenciais inválidas.");
    }
}
