package com.example.enterprise.comum.erro;

/**
 * Erro de validação de um campo específico, exposto no ProblemDetail.
 */
public record ErroCampo(String campo, String mensagem) {
}
