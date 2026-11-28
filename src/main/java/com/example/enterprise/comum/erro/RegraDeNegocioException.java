package com.example.enterprise.comum.erro;

/**
 * Exceção para violações de regras de negócio que devem resultar em HTTP 422.
 */
public class RegraDeNegocioException extends RuntimeException {

    public RegraDeNegocioException(String mensagem) {
        super(mensagem);
    }
}
