package com.example.enterprise.auditoria;

import com.example.enterprise.auditoria.dto.RevisaoResponse;
import com.example.enterprise.tenant.TenantContext;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.hibernate.envers.AuditReader;
import org.hibernate.envers.AuditReaderFactory;
import org.hibernate.envers.RevisionType;
import org.hibernate.envers.query.AuditEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Consulta o histórico de revisões de uma entidade.
 *
 * <p>As tabelas de auditoria não são entidades de negócio e, portanto, não recebem o filtro
 * automático do {@code @TenantId}. O tenant é aplicado explicitamente sobre a revisão.</p>
 */
@Service
public class AuditoriaService {

    @PersistenceContext
    private EntityManager entityManager;

    @Transactional(readOnly = true)
    public List<RevisaoResponse> historico(String entidade, Long entidadeId) {
        EntidadeAuditada alvo = EntidadeAuditada.porCaminho(entidade);
        AuditReader leitor = AuditReaderFactory.get(entityManager);

        // Projeta apenas número e tipo da revisão, sem carregar a entidade auditada.
        List<?> linhas = leitor.createQuery()
                .forRevisionsOfEntity(alvo.getClasse(), false, true)
                .add(AuditEntity.id().eq(entidadeId))
                .addProjection(AuditEntity.revisionNumber())
                .addProjection(AuditEntity.revisionType())
                .addOrder(AuditEntity.revisionNumber().desc())
                .getResultList();

        String tenantAtual = TenantContext.obterOuPadrao();
        List<RevisaoResponse> respostas = new ArrayList<>();

        // Converte cada linha e aplica explicitamente o isolamento por tenant.
        for (Object linha : linhas) {
            Object[] valores = (Object[]) linha;
            int numeroRevisao = ((Number) valores[0]).intValue();
            RevisionType tipo = (RevisionType) valores[1];

            Revisao revisao = leitor.findRevision(Revisao.class, numeroRevisao);

            // Revisão de outro tenant nunca é exposta, mesmo que o id seja adivinhado.
            if (revisao == null || !tenantAtual.equals(revisao.getTenant())) {
                continue;
            }

            respostas.add(new RevisaoResponse(
                    alvo.getNome(),
                    entidadeId,
                    numeroRevisao,
                    Instant.ofEpochMilli(revisao.getTimestamp()),
                    revisao.getUsuario(),
                    revisao.getTenant(),
                    tipo.name()
            ));
        }

        return respostas;
    }
}
