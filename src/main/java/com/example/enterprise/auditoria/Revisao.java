package com.example.enterprise.auditoria;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.envers.DefaultRevisionEntity;
import org.hibernate.envers.RevisionEntity;

/**
 * Revisão do Envers enriquecida com usuário e tenant.
 *
 * <p>O Envers grava uma linha por transação auditada; esta entidade permite responder
 * "quem alterou" e "em qual tenant" sem depender do estado atual da entidade.</p>
 */
@Entity
@Table(name = "revisoes")
@RevisionEntity(RevisaoListener.class)
public class Revisao extends DefaultRevisionEntity {

    private static final long serialVersionUID = 1L;

    @Column(nullable = false, length = 180)
    private String usuario;

    @Column(nullable = false, length = 40)
    private String tenant;

    public String getUsuario() {
        return usuario;
    }

    public void setUsuario(String usuario) {
        this.usuario = usuario;
    }

    public String getTenant() {
        return tenant;
    }

    public void setTenant(String tenant) {
        this.tenant = tenant;
    }
}
