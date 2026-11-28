package com.example.enterprise.comum.erro;

/**
 * Exceção lançada quando um recurso não existe no tenant atual.
 * A resposta HTTP não diferencia "inexistente" de "pertence a outro tenant".
 */
public class RecursoNaoEncontradoException extends RuntimeException {

    public RecursoNaoEncontradoException(String recurso, Object identificador) {
        super(recurso + " não encontrado(a) para o identificador informado: " + identificador);
    }
}
