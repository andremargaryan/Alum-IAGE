package com.example.backend.service;

import com.example.backend.repository.JournalAuditRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PurgeJournal {

    private final JournalAuditRepository journal;
    private final int joursRequetes;
    private final int joursActions;

    public PurgeJournal(JournalAuditRepository journal,
                        @Value("${app.audit.retention-requetes-jours}") int joursRequetes,
                        @Value("${app.audit.retention-actions-jours}") int joursActions) {
        if (joursRequetes < 1 || joursActions < 1) {
            throw new IllegalArgumentException("La rétention du journal doit être d'au moins un jour.");
        }
        this.journal = journal;
        this.joursRequetes = joursRequetes;
        this.joursActions = joursActions;
    }

    @Scheduled(cron = "${app.audit.purge-cron}", zone = "Europe/Paris")
    @Transactional
    public void supprimerEntreesExpirees() {
        journal.supprimerEntreesExpirees(joursRequetes, joursActions);
    }
}
