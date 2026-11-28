package com.example.enterprise.produto;

import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

/**
 * Filtros dinâmicos de produto, sempre combinados com o discriminador de tenant do Hibernate.
 */
public final class ProdutoEspecificacoes {

    private ProdutoEspecificacoes() {
    }

    public static Specification<Produto> comFiltro(String nome, String sku, Boolean ativo) {
        return (root, consulta, builder) -> {
            List<Predicate> predicados = new ArrayList<>();

            // Filtra parte do nome sem diferenciar caixa.
            if (nome != null && !nome.isBlank()) {
                predicados.add(builder.like(builder.lower(root.get("nome")), "%" + nome.trim().toLowerCase() + "%"));
            }

            // Filtra parte do SKU sem diferenciar caixa.
            if (sku != null && !sku.isBlank()) {
                predicados.add(builder.like(builder.lower(root.get("sku")), "%" + sku.trim().toLowerCase() + "%"));
            }

            // Filtra situação quando informada.
            if (ativo != null) {
                predicados.add(builder.equal(root.get("ativo"), ativo));
            }

            return builder.and(predicados.toArray(new Predicate[0]));
        };
    }
}
