package com.example.backend.dto;

import com.example.backend.entity.Role;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponseDto {
    // Jeton JWT à renvoyer dans l'en-tête "Authorization: Bearer <token>" de chaque requête suivante
    @ToString.Exclude
    private String token;
    // Durée de validité du jeton, en minutes
    private Long expireDansMinutes;
    private boolean resterConnecte;
    private Integer userId;
    private String nom;
    private String prenom;
    private String email;
    private Role role;
    private String ville;
}
