package com.example.backend.dto.request;

import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.NoArgsConstructor;

// Ce que le front envoie pour ajouter une expérience (POST /api/users/{userId}/experiences)
@Data
@NoArgsConstructor
public class ExperienceDto {
    @Size(max = 150)
    private String entreprise;      // obligatoire
    @Size(max = 150)
    private String poste;           // obligatoire
    private Short anneeDebut;       // obligatoire
    private Short anneeFin;         // facultatif : null = poste actuel
    private String commentaire;     // facultatif
}
