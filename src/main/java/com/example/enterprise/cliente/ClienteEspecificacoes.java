package com.example.enterprise.cliente;

import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

/**
 * Filtros dinâmicos de cliente. O {@code @TenantId} do Hibernate é aplicado automaticamente.
 */
public final class ClienteEspecificacoes {

    private ClienteEspecificacoes() {
    }

    public static Specification<Cliente> comFiltro(String nome, Boolean ativo) {
        return (root, consulta, builder) -> {
            List<Predicate> predicados = new ArrayList<>();

            // Filtra por parte do nome, sem diferenciar maiúsculas de minúsculas.
            if (nome != null && !nome.isBlank()) {
                predicados.add(builder.like(builder.lower(root.get("nome")), "%" + nome.trim().toLowerCase() + "%"));
            }

            // Filtra por situação quando informada.
            if (ativo != null) {
                predicados.add(builder.equal(root.get("ativo"), ativo));
            }

            return builder.and(predicados.toArray(new Predicate[0]));
        };
    }
}
