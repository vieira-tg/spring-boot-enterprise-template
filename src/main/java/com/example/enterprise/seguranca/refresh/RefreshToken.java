package com.example.enterprise.seguranca.refresh;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Metadados de um refresh token emitido.
 *
 * <p>Essa entidade é infraestrutura de autenticação: não usa {@code @TenantId} (o tenant vem
 * do cadastro do usuário e vai no JWT) nem {@code @Audited}. Guardamos apenas o {@code jti},
 * a família e as datas, nunca o token em texto puro. Não há associações JPA, apenas ids
 * escalares, para não misturar o domínio de negócio com o controle de sessão.</p>
 */
@Entity
@Table(name = "refresh_tokens")
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "jti", nullable = false, unique = true)
    private UUID jti;

    @Column(name = "familia_id", nullable = false)
    private UUID familiaId;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Column(name = "tenant_id", nullable = false, length = 40)
    private String tenantId;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(name = "expira_em", nullable = false)
    private Instant expiraEm;

    @Column(name = "revogado_em")
    private Instant revogadoEm;

    @Column(name = "motivo_revogacao", length = 30)
    @Enumerated(EnumType.STRING)
    private MotivoRevogacao motivoRevogacao;

    @Column(name = "substituido_por")
    private UUID substituidoPor;

    protected RefreshToken() {
    }

    /**
     * Cria o registro de um refresh recém-emitido, ainda ativo.
     */
    public RefreshToken(UUID jti, UUID familiaId, Long usuarioId, String tenantId, Instant expiraEm) {
        this.jti = jti;
        this.familiaId = familiaId;
        this.usuarioId = usuarioId;
        this.tenantId = tenantId;
        this.expiraEm = expiraEm;
    }

    @PrePersist
    void aoCriar() {
        // A data de criação é gerada aqui para não depender do valor padrão do banco.
        if (criadoEm == null) {
            criadoEm = Instant.now();
        }
    }

    /**
     * Marca a revogação de forma definitiva; registros já revogados não são alterados.
     */
    public void revogar(MotivoRevogacao motivo, Instant agora) {
        // Só o primeiro motivo é preservado, para não apagar o histórico da rotação.
        if (revogadoEm == null) {
            revogadoEm = agora;
            motivoRevogacao = motivo;
        }
    }

    /**
     * Aponta qual {@code jti} substituiu este token na rotação da família.
     */
    public void definirSubstituidoPor(UUID proximoJti) {
        this.substituidoPor = proximoJti;
    }

    public Long getId() {
        return id;
    }

    public UUID getJti() {
        return jti;
    }

    public UUID getFamiliaId() {
        return familiaId;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public String getTenantId() {
        return tenantId;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public Instant getExpiraEm() {
        return expiraEm;
    }

    public Instant getRevogadoEm() {
        return revogadoEm;
    }

    public MotivoRevogacao getMotivoRevogacao() {
        return motivoRevogacao;
    }

    public UUID getSubstituidoPor() {
        return substituidoPor;
    }
}
