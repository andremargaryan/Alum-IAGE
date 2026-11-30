package com.example.backend.service;

import com.example.backend.config.Horaires;
import com.example.backend.dto.AuthResponseDto;
import com.example.backend.dto.LoginRequestDto;
import com.example.backend.entity.SessionRenouvelable;
import com.example.backend.entity.StatutUser;
import com.example.backend.entity.User;
import com.example.backend.repository.SessionRenouvelableRepository;
import com.example.backend.repository.UserRepository;
import com.example.backend.security.JwtService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class AuthService {

    private static final SecureRandom ALEATOIRE = new SecureRandom();

    private final UserRepository userRepository;
    private final SessionRenouvelableRepository sessions;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final Duration dureeRenouvellement;

    public AuthService(UserRepository userRepository, SessionRenouvelableRepository sessions,
                       PasswordEncoder passwordEncoder, JwtService jwtService,
                       @Value("${app.auth.renouvellement-jours}") int jours) {
        if (jours < 1) {
            throw new IllegalArgumentException("app.auth.renouvellement-jours doit être positif");
        }
        this.userRepository = userRepository;
        this.sessions = sessions;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.dureeRenouvellement = Duration.ofDays(jours);
    }

    @Transactional
    public Connexion connecter(LoginRequestDto loginDto, String ancienJeton) {
        // 1. Recherche par email
        User user = userRepository.findByEmail(loginDto.getEmail())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Identifiants invalides"));

        // 2. Seuls les comptes actifs peuvent se connecter
        if (user.getStatut() != StatutUser.ACTIF) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Ce compte est désactivé ou supprimé");
        }

        // 3. Vérification du mot de passe saisi avec BCrypt
        if (!passwordEncoder.matches(loginDto.getMotDePasse(), user.getMotDePasse())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Identifiants invalides");
        }

        deconnecter(ancienJeton);
        if (!Boolean.TRUE.equals(loginDto.getResterConnecte())) {
            return new Connexion(creerReponse(user, null), "", Duration.ZERO);
        }

        LocalDateTime maintenant = LocalDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.SECONDS);
        LocalDateTime expiration = maintenant.plus(dureeRenouvellement);
        byte[] octets = new byte[32];
        ALEATOIRE.nextBytes(octets);
        String jeton = Base64.getUrlEncoder().withoutPadding().encodeToString(octets);

        sessions.save(new SessionRenouvelable(calculerEmpreinte(jeton), user, expiration));
        return new Connexion(creerReponse(user, Horaires.instantUtc(expiration)), jeton, dureeRenouvellement);
    }

    @Transactional(readOnly = true)
    public AuthResponseDto renouveler(String jeton) {
        if (jetonValide(jeton)) {
            return sessions.findById(calculerEmpreinte(jeton))
                    .filter(session -> session.getExpireLe().isAfter(LocalDateTime.now(ZoneOffset.UTC)))
                    .filter(session -> session.getUtilisateur().getStatut() == StatutUser.ACTIF)
                    .map(session -> creerReponse(session.getUtilisateur(), Horaires.instantUtc(session.getExpireLe())))
                    .orElseThrow(AuthService::sessionInvalide);
        }
        throw sessionInvalide();
    }

    @Transactional
    public void deconnecter(String jeton) {
        if (jetonValide(jeton)) {
            sessions.revoquer(calculerEmpreinte(jeton));
        }
    }

    private AuthResponseDto creerReponse(User user, Instant expireAuPlusTard) {
        JwtService.JetonAcces jeton = jwtService.genererJeton(user, expireAuPlusTard);
        return AuthResponseDto.builder()
                .token(jeton.valeur())
                .expireDansMinutes(jeton.dureeMinutes())
                .resterConnecte(expireAuPlusTard != null)
                .userId(user.getId())
                .nom(user.getNom())
                .prenom(user.getPrenom())
                .email(user.getEmail())
                .role(user.getRole())
                .ville(user.getVille())
                .build();
    }

    private static boolean jetonValide(String jeton) {
        return jeton != null && jeton.length() == 43;
    }

    private static String calculerEmpreinte(String jeton) {
        try {
            byte[] empreinte = MessageDigest.getInstance("SHA-256").digest(jeton.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(empreinte);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponible", e);
        }
    }

    private static ResponseStatusException sessionInvalide() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Session expirée ou révoquée");
    }

    public record Connexion(AuthResponseDto session, String jeton, Duration duree) {
        @Override
        public String toString() {
            return "Connexion";
        }
    }
}
