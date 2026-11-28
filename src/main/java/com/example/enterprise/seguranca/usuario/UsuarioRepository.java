package com.example.enterprise.seguranca.usuario;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    @Query("select u from Usuario u join fetch u.perfis where lower(u.email) = lower(:email)")
    Optional<Usuario> buscarPorEmailComPerfis(@Param("email") String email);

    @Query("select u from Usuario u join fetch u.perfis where u.id = :id")
    Optional<Usuario> buscarPorIdComPerfis(@Param("id") Long id);
}
