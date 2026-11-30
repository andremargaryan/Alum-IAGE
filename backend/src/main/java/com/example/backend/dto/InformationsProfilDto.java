package com.example.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record InformationsProfilDto(
        @NotBlank @Size(max = 80) String prenom,
        @NotBlank @Size(max = 80) String nom,
        @Size(max = 100) String ville
) {
}
