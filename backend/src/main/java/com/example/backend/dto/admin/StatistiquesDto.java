package com.example.backend.dto.admin;

import java.util.List;
import java.util.Map;

// Tableau de bord de l'administrateur : chiffres clés du site, calculés à la demande.
public record StatistiquesDto(Membres membres, Evenements evenements, Forum forum) {

    public record Membres(
            long actifs,
            long suspendus,
            long supprimes,
            long nouveauxCeMois,              // comptes créés ces 30 derniers jours
            Map<String, Long> parRole,         // comptes actifs : ETUDIANT, ORGANISATEUR, ADMIN
            Map<String, Long> parVille         // comptes actifs, de la ville la plus représentée à la moins
    ) {
    }

    public record Evenements(
            long aVenir,
            long passes,
            long annules,
            Map<String, Long> parCategorie,    // événements publiés
            long inscriptions,                 // places prises sur les événements à venir
            long enAttente,                    // personnes en liste d'attente sur les événements à venir
            Integer tauxRemplissageMoyen,      // en %, événements à venir avec capacité (null s'il n'y en a pas)
            List<Classement> plusPopulaires    // les 5 événements à venir avec le plus d'inscrits
    ) {
    }

    public record Forum(
            long sujets,
            long archives,
            Map<String, Long> parCategorie,
            long likes,
            long commentaires,
            List<Classement> plusAimes         // les 5 sujets publiés les plus likés
    ) {
    }

    // Une ligne de classement : le post et sa valeur (nombre d'inscrits ou de likes)
    public record Classement(Integer postId, String titre, long valeur) {
    }
}
