package com.example.enterprise.seguranca.refresh;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Acesso aos metadados dos refresh tokens.
 *
 * <p>A consulta por {@code jti} usa bloqueio pessimista para que duas rotações concorrentes
 * não aceitem o mesmo token. As revogações em massa só tocam registros ainda ativos.</p>
 */
@Repository
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    /**
     * Carrega o token pelo identificador do JWT com lock exclusivo enquanto a transação durar.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select token from RefreshToken token where token.jti = :jti")
    Optional<RefreshToken> buscarPorJti(@Param("jti") UUID jti);

    /**
     * Revoga todos os tokens ativos da família, usado quando um token antigo é reutilizado.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update RefreshToken token
               set token.revogadoEm = :agora, token.motivoRevogacao = :motivo
             where token.familiaId = :familiaId
               and token.revogadoEm is null
            """)
    int revogarFamilia(@Param("familiaId") UUID familiaId,
                       @Param("motivo") MotivoRevogacao motivo,
                       @Param("agora") Instant agora);

    /**
     * Revoga um token específico de forma idempotente: se já estava revogado, não altera nada.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update RefreshToken token
               set token.revogadoEm = :agora, token.motivoRevogacao = :motivo
             where token.jti = :jti
               and token.revogadoEm is null
            """)
    int revogarPorJti(@Param("jti") UUID jti,
                      @Param("motivo") MotivoRevogacao motivo,
                      @Param("agora") Instant agora);
}
