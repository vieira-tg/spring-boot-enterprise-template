package com.example.enterprise.seguranca.mapper;

import com.example.enterprise.seguranca.dto.UsuarioResponse;
import com.example.enterprise.seguranca.usuario.Perfil;
import com.example.enterprise.seguranca.usuario.Usuario;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Mapeamento manual de usuário para DTO.
 */
@Component
public class UsuarioMapper {

    public UsuarioResponse paraResponse(Usuario usuario) {
        // Converte o conjunto de perfis em lista ordenada para uma resposta previsível.
        List<String> perfis = new ArrayList<>();
        for (Perfil perfil : usuario.getPerfis()) {
            perfis.add(perfil.name());
        }
        perfis.sort(String::compareTo);

        return new UsuarioResponse(
                usuario.getId(),
                usuario.getNome(),
                usuario.getEmail(),
                usuario.getTenantId(),
                perfis
        );
    }
}
