package com.example.enterprise.comum.paginacao;

import com.example.enterprise.comum.erro.ParametroInvalidoException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Set;

/**
 * Converte parâmetros HTTP em Pageable com validação de limites e allowlist de ordenação.
 */
public final class Paginacao {

    private static final int TAMANHO_MAXIMO = 100;

    private Paginacao() {
    }

    public static Pageable criar(int pagina, int tamanho, String ordenacao, Sort.Direction direcao, Set<String> camposPermitidos) {
        // Valida a página para evitar valores negativos vindos da query string.
        if (pagina < 0) {
            throw new ParametroInvalidoException("A página deve ser maior ou igual a zero.");
        }

        // Limita o tamanho para proteger o banco de consultas excessivamente grandes.
        if (tamanho < 1 || tamanho > TAMANHO_MAXIMO) {
            throw new ParametroInvalidoException("O tamanho da página deve estar entre 1 e " + TAMANHO_MAXIMO + ".");
        }

        // Usa um campo padrão seguro quando o cliente não informa ordenação.
        String campo = (ordenacao == null || ordenacao.isBlank()) ? "id" : ordenacao;

        // Impede ordenação por campos não mapeados ou não públicos.
        if (!camposPermitidos.contains(campo)) {
            throw new ParametroInvalidoException("Ordenação não permitida. Campos aceitos: " + String.join(", ", camposPermitidos) + ".");
        }

        return PageRequest.of(pagina, tamanho, Sort.by(direcao, campo));
    }
}
