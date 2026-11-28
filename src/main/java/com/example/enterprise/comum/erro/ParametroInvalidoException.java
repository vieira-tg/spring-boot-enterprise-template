package com.example.enterprise.comum.erro;

/**
 * Exceção para parâmetros de consulta inválidos, como ordenação não permitida.
 */
public class ParametroInvalidoException extends RuntimeException {

    public ParametroInvalidoException(String mensagem) {
        super(mensagem);
    }
}
