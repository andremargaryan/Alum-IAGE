package com.example.backend.dto.request;

import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.NoArgsConstructor;

// Un établissement du référentiel pour un cursus MIAGE, ou deux champs libres pour un autre diplôme.
@Data
@NoArgsConstructor
public class FormationDto {
    private Integer etablissementId;
    private Integer parcoursId;         // facultatif : doit appartenir à cette université
    @Size(max = 150)
    private String intituleDiplome;
    @Size(max = 150)
    private String etablissementLibre;
    private Short anneeDebut;           // obligatoire
    private Short anneeFin;             // facultatif : null = en cours
    private String commentaire;         // facultatif
}
