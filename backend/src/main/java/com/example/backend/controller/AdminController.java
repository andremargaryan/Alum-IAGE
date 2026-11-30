package com.example.backend.controller;

import com.example.backend.dto.admin.ChangementRoleDto;
import com.example.backend.dto.admin.ChangementStatutDto;
import com.example.backend.dto.admin.MembreAdminDto;
import com.example.backend.dto.admin.StatistiquesDto;
import com.example.backend.security.JwtInterceptor;
import com.example.backend.security.UtilisateurConnecte;
import com.example.backend.service.AdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// Espace administrateur. Toutes les routes répondent 403 si la personne connectée n'est pas admin
// (vérifié en base dans AdminService). Le journal d'audit reste sur GET /api/audit.
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;

    // Tous les comptes non supprimés, avec leur rôle, leur statut et leur activité
    @GetMapping("/membres")                                               // 200, ou 403
    public List<MembreAdminDto> membres(@RequestAttribute(JwtInterceptor.UTILISATEUR) UtilisateurConnecte moi) {
        return adminService.listerMembres(moi.userId());
    }

    // { "role": "ORGANISATEUR" }
    @PatchMapping("/membres/{id}/role")
    @ResponseStatus(HttpStatus.NO_CONTENT)                                // 204, ou 400 / 403 / 404 / 409
    public void changerRole(@RequestAttribute(JwtInterceptor.UTILISATEUR) UtilisateurConnecte moi,
                            @PathVariable("id") Integer id,
                            @Valid @RequestBody ChangementRoleDto dto) {
        adminService.changerRole(moi.userId(), id, dto.role());
    }

    // { "statut": "SUSPENDU" } ou { "statut": "ACTIF" }
    @PatchMapping("/membres/{id}/statut")
    @ResponseStatus(HttpStatus.NO_CONTENT)                                // 204, ou 400 / 403 / 404 / 409
    public void changerStatut(@RequestAttribute(JwtInterceptor.UTILISATEUR) UtilisateurConnecte moi,
                              @PathVariable("id") Integer id,
                              @Valid @RequestBody ChangementStatutDto dto) {
        adminService.changerStatut(moi.userId(), id, dto.statut());
    }

    // Suppression logique d'un compte
    @DeleteMapping("/membres/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)                                // 204, ou 403 / 404 / 409
    public void supprimer(@RequestAttribute(JwtInterceptor.UTILISATEUR) UtilisateurConnecte moi,
                          @PathVariable("id") Integer id) {
        adminService.supprimerMembre(moi.userId(), id);
    }

    @GetMapping("/statistiques")                                          // 200, ou 403
    public StatistiquesDto statistiques(@RequestAttribute(JwtInterceptor.UTILISATEUR) UtilisateurConnecte moi) {
        return adminService.statistiques(moi.userId());
    }
}
