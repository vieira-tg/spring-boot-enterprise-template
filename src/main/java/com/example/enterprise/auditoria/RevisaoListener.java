package com.example.enterprise.auditoria;

import com.example.enterprise.seguranca.UsuarioAtual;
import com.example.enterprise.tenant.TenantContext;
import org.hibernate.envers.RevisionListener;

/**
 * Preenche usuário e tenant em cada nova revisão do Envers.
 */
public class RevisaoListener implements RevisionListener {

    @Override
    public void newRevision(Object revisionEntity) {
        Revisao revisao = (Revisao) revisionEntity;

        // O usuário vem do JWT autenticado; rotinas internas ficam identificadas como "sistema".
        revisao.setUsuario(UsuarioAtual.emailOuSistema());

        // O tenant vem do TenantContext, alimentado exclusivamente pelo claim do JWT.
        revisao.setTenant(TenantContext.obterOuPadrao());
    }
}
