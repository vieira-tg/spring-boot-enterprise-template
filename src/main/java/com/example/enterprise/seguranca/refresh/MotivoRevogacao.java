package com.example.enterprise.seguranca.refresh;

/**
 * Motivo registrado quando um refresh token é revogado.
 *
 * <p>Os valores são gravados como texto na coluna {@code motivo_revogacao}.</p>
 */
public enum MotivoRevogacao {

    /** Rotação normal: o token foi trocado por um novo da mesma família. */
    ROTACAO,

    /** Um token já revogado foi apresentado novamente: toda a família é revogada. */
    REUSO,

    /** O próprio cliente solicitou o encerramento da sessão. */
    LOGOUT
}
