package com.example.backend.controller;

import com.example.backend.dto.response.AuditResponseDto;
import com.example.backend.security.JwtInterceptor;
import com.example.backend.security.UtilisateurConnecte;
import com.example.backend.service.AuditService;
import com.example.backend.service.AuditService.PageJournal;
import com.example.backend.service.AuditService.VueJournal;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// Consultation du journal d'audit : réservée aux ADMIN (vérifié dans AuditService)
@RestController
@RequestMapping("/api/audit")
@RequiredArgsConstructor
public class AuditController {

    private final AuditService auditService;

    @GetMapping
    public ResponseEntity<List<AuditResponseDto>> journal(
            @RequestAttribute(JwtInterceptor.UTILISATEUR) UtilisateurConnecte moi,
            @RequestParam(name = "vue", defaultValue = "TOUT") VueJournal vue,
            @RequestParam(name = "jours", defaultValue = "0") @Min(0) @Max(365) int jours,
            @RequestParam(name = "avantId", defaultValue = "0") @Min(0) int avantId,
            @RequestParam(name = "taille", defaultValue = "100") @Min(1) @Max(100) int taille) {
        PageJournal page = auditService.lire(moi, vue, jours, avantId, taille);
        ResponseEntity.BodyBuilder reponse = ResponseEntity.ok();
        if (page.prochainCurseur() != null) {
            reponse.header("X-Prochain-Curseur", page.prochainCurseur().toString());
        }
        return reponse.body(page.lignes());
    }
}
