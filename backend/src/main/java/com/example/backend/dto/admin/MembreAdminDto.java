package com.example.backend.dto.admin;

import com.example.backend.entity.Role;
import com.example.backend.entity.StatutUser;

import java.time.LocalDateTime;

// Un membre vu par l'administrateur : son compte et un résumé de son activité.
// L'activité sert à l'audit des rôles (organisateur qui n'organise rien, étudiant très actif...).
public record MembreAdminDto(
        Integer id,
        String prenom,
        String nom,
        String email,
        String ville,
        Role role,
        StatutUser statut,
        LocalDateTime createdAt,
        long evenementsOrganises,   // événements publiés (non annulés)
        long sujetsPublies,         // sujets du forum publiés (non archivés)
        long commentaires,
        long inscriptions           // inscriptions en cours (inscrit ou en attente)
) {
}
