package com.example.backend.repository;

import com.example.backend.entity.JournalAudit;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface JournalAuditRepository extends JpaRepository<JournalAudit, Integer> {

    @Query(value = """
            SELECT * FROM journal_audit
            WHERE (:avantId = 0 OR audit_id < :avantId)
              AND (:jours = 0 OR date_action >= TIMESTAMPADD(DAY, -:jours, CURRENT_TIMESTAMP(3)))
              AND (:vue = 'TOUT'
                   OR (:vue = 'ACTIVITE' AND (action <> 'REQUETE_API' OR statut_http >= 400))
                   OR (:vue = 'ACTIONS' AND action <> 'REQUETE_API')
                   OR (:vue = 'REQUETES' AND action = 'REQUETE_API')
                   OR (:vue = 'ERREURS' AND statut_http >= 400))
            ORDER BY audit_id DESC
            """, nativeQuery = true)
    List<JournalAudit> lirePage(@Param("vue") String vue, @Param("jours") int jours,
                                @Param("avantId") int avantId, Pageable page);

    @Modifying
    @Query(value = """
            DELETE FROM journal_audit
            WHERE (action = 'REQUETE_API' AND date_action < TIMESTAMPADD(DAY, -:joursRequetes, CURRENT_TIMESTAMP(3)))
               OR (action <> 'REQUETE_API' AND date_action < TIMESTAMPADD(DAY, -:joursActions, CURRENT_TIMESTAMP(3)))
            """, nativeQuery = true)
    void supprimerEntreesExpirees(@Param("joursRequetes") int joursRequetes, @Param("joursActions") int joursActions);
}
