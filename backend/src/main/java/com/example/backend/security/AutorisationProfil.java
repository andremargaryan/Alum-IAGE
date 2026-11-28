package com.example.backend.security;

import com.example.backend.entity.Role;
import com.example.backend.entity.StatutUser;
import com.example.backend.entity.User;
import com.example.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
@RequiredArgsConstructor
public class AutorisationProfil {

    private final UserRepository userRepository;

    // Le titulaire et les administrateurs actifs peuvent gérer un compte.
    public void verifierGestionCompte(Integer acteurId, Integer compteId) {
        User acteur = compteActif(acteurId);
        if (!acteurId.equals(compteId) && acteur.getRole() != Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Vous ne pouvez gérer que votre propre compte.");
        }
    }

    // Le parcours est renseigné par son titulaire, quel que soit son rôle.
    public User exigerTitulaireDuParcours(Integer acteurId, Integer profilId) {
        User acteur = compteActif(acteurId);
        if (!acteurId.equals(profilId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Vous ne pouvez compléter que votre propre parcours.");
        }
        return acteur;
    }

    private User compteActif(Integer acteurId) {
        // Le rôle et le statut peuvent avoir changé depuis l'émission du jeton.
        return userRepository.findById(acteurId)
                .filter(user -> user.getStatut() == StatutUser.ACTIF)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "Compte inconnu ou inactif."));
    }
}
