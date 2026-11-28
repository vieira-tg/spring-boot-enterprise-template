package com.example.enterprise.produto.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Dados de entrada para criação e atualização de produto.
 */
public record ProdutoRequest(
        @NotBlank(message = "O nome é obrigatório.")
        @Size(max = 160, message = "O nome deve ter no máximo 160 caracteres.")
        String nome,

        @Size(max = 500, message = "A descrição deve ter no máximo 500 caracteres.")
        String descricao,

        @NotNull(message = "O preço é obrigatório.")
        @DecimalMin(value = "0.01", message = "O preço deve ser maior que zero.")
        @Digits(integer = 13, fraction = 2, message = "O preço deve ter no máximo 13 inteiros e 2 decimais.")
        BigDecimal preco,

        @NotBlank(message = "O SKU é obrigatório.")
        @Size(max = 60, message = "O SKU deve ter no máximo 60 caracteres.")
        String sku,

        @NotNull(message = "A situação (ativo) é obrigatória.")
        Boolean ativo
) {
}
