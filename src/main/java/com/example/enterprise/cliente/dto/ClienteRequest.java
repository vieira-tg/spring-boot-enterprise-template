package com.example.enterprise.cliente.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Dados de entrada para criação e atualização de cliente.
 */
public record ClienteRequest(
        @NotBlank(message = "O nome é obrigatório.")
        @Size(max = 160, message = "O nome deve ter no máximo 160 caracteres.")
        String nome,

        @NotBlank(message = "O e-mail é obrigatório.")
        @Email(message = "O e-mail deve ser válido.")
        @Size(max = 180, message = "O e-mail deve ter no máximo 180 caracteres.")
        String email,

        @NotBlank(message = "O documento é obrigatório.")
        @Size(max = 20, message = "O documento deve ter no máximo 20 caracteres.")
        String documento,

        @NotNull(message = "A situação (ativo) é obrigatória.")
        Boolean ativo
) {
}
