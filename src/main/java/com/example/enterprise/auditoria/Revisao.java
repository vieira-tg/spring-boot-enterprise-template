package com.example.enterprise.auditoria;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.envers.RevisionEntity;
import org.hibernate.envers.RevisionMapping;

/**
 * Revisão do Envers enriquecida com usuário e tenant.
 *
 * <p>O Envers grava uma linha por transação auditada; esta entidade permite responder
 * "quem alterou" e "em qual tenant" sem depender do estado atual da entidade.</p>
 */
@Entity
@Table(name = "revisoes")
@RevisionEntity(RevisaoListener.class)
// No Hibernate 7, DefaultRevisionEntity é final; RevisionMapping é a classe base
// mapeada (@MappedSuperclass) com id e timestamp usados pelo Envers.
public class Revisao extends RevisionMapping {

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
