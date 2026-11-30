package com.example.backend.service;

import com.example.backend.config.Horaires;
import com.example.backend.dto.admin.MembreAdminDto;
import com.example.backend.dto.admin.StatistiquesDto;
import com.example.backend.entity.Commentaire;
import com.example.backend.entity.EvenementInscription;
import com.example.backend.entity.PostEvenement;
import com.example.backend.entity.PostForum;
import com.example.backend.entity.PostLike;
import com.example.backend.entity.Role;
import com.example.backend.entity.StatutInscription;
import com.example.backend.entity.StatutPost;
import com.example.backend.entity.StatutUser;
import com.example.backend.entity.User;
import com.example.backend.repository.CommentaireRepository;
import com.example.backend.repository.EvenementInscriptionRepository;
import com.example.backend.repository.PostEvenementRepository;
import com.example.backend.repository.PostForumRepository;
import com.example.backend.repository.PostLikeRepository;
import com.example.backend.repository.UserRepository;
import com.example.backend.security.AutorisationProfil;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// Espace administrateur : gestion des membres (rôle, suspension, suppression) et statistiques du site.
// Chaque méthode commence par vérifier, en base, que la personne connectée est un admin actif.
//
// Règles de sécurité sur les rôles :
//  - un admin ne peut pas retirer son propre rôle, se suspendre ni se supprimer ici
//    (il passerait par une autre personne, ou par son profil pour la suppression) ;
//  - on ne peut jamais retirer le dernier administrateur actif : le site resterait sans admin.
@Service
@RequiredArgsConstructor
public class AdminService {

    public static final String ROLE_MODIFIE = "ROLE_MODIFIE";
    public static final String STATUT_MODIFIE = "STATUT_MODIFIE";
    public static final String COMPTE_SUPPRIME = "COMPTE_SUPPRIME";

    private final UserRepository userRepository;
    private final PostEvenementRepository postEvenementRepository;
    private final PostForumRepository postForumRepository;
    private final CommentaireRepository commentaireRepository;
    private final EvenementInscriptionRepository evenementInscriptionRepository;
    private final PostLikeRepository postLikeRepository;
    private final AutorisationProfil autorisationProfil;
    private final AuditService auditService;

    // ------------------------------------------------------------ Membres

    // Tous les comptes non supprimés (actifs et suspendus), avec leur activité.
    @Transactional(readOnly = true)
    public List<MembreAdminDto> listerMembres(Integer acteurId) {
        exigerAdmin(acteurId);

        // On compte l'activité de tout le monde en une seule lecture de chaque table,
        // plutôt que 4 requêtes par membre.
        Map<Integer, Long> evenements = compterParAuteur(postEvenementRepository.findAll().stream()
                .filter(e -> e.getStatut() == StatutPost.PUBLIE)
                .map(e -> e.getUser().getId()));
        Map<Integer, Long> sujets = compterParAuteur(postForumRepository.findAll().stream()
                .filter(p -> p.getStatut() == StatutPost.PUBLIE)
                .map(p -> p.getUser().getId()));
        Map<Integer, Long> commentaires = compterParAuteur(commentaireRepository.findAll().stream()
                .map(c -> c.getUser().getId()));
        Map<Integer, Long> inscriptions = compterParAuteur(evenementInscriptionRepository.findAll().stream()
                .filter(i -> i.getStatut() != StatutInscription.DESINSCRIT)
                .map(i -> i.getId().getUserId()));

        return userRepository.findAll(Sort.by("id")).stream()
                .filter(user -> user.getStatut() != StatutUser.SUPPRIME)
                .map(user -> new MembreAdminDto(
                        user.getId(), user.getPrenom(), user.getNom(), user.getEmail(), user.getVille(),
                        user.getRole(), user.getStatut(), user.getCreatedAt(),
                        evenements.getOrDefault(user.getId(), 0L),
                        sujets.getOrDefault(user.getId(), 0L),
                        commentaires.getOrDefault(user.getId(), 0L),
                        inscriptions.getOrDefault(user.getId(), 0L)))
                .toList();
    }

    @Transactional
    public void changerRole(Integer acteurId, Integer membreId, Role nouveauRole) {
        exigerAdmin(acteurId);
        User membre = trouverMembre(membreId);
        if (membre.getRole() == nouveauRole) {
            return;
        }
        if (membre.getRole() == Role.ADMIN) {
            if (membre.getId().equals(acteurId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Vous ne pouvez pas retirer votre propre rôle d'administrateur");
            }
            verifierPasDernierAdmin(membre);
        }
        Role ancienRole = membre.getRole();
        membre.setRole(nouveauRole);
        auditService.enregistrer(ROLE_MODIFIE, acteurId, null, null, null,
                "Membre " + membreId + " : " + ancienRole + " -> " + nouveauRole);
    }

    // Suspendre (le compte ne peut plus se connecter ni agir) ou réactiver un compte.
    @Transactional
    public void changerStatut(Integer acteurId, Integer membreId, StatutUser nouveauStatut) {
        exigerAdmin(acteurId);
        if (nouveauStatut != StatutUser.ACTIF && nouveauStatut != StatutUser.SUSPENDU) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Le statut doit être ACTIF ou SUSPENDU (pour supprimer, utilisez DELETE)");
        }
        User membre = trouverMembre(membreId);
        if (membre.getStatut() == nouveauStatut) {
            return;
        }
        if (nouveauStatut == StatutUser.SUSPENDU) {
            if (membre.getId().equals(acteurId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Vous ne pouvez pas suspendre votre propre compte");
            }
            if (membre.getRole() == Role.ADMIN) {
                verifierPasDernierAdmin(membre);
            }
        }
        membre.setStatut(nouveauStatut);
        auditService.enregistrer(STATUT_MODIFIE, acteurId, null, null, null,
                "Membre " + membreId + " : " + nouveauStatut);
    }

    // Suppression logique, comme DELETE /users/{id} : le compte passe à SUPPRIME,
    // ses publications et commentaires restent visibles.
    @Transactional
    public void supprimerMembre(Integer acteurId, Integer membreId) {
        exigerAdmin(acteurId);
        User membre = trouverMembre(membreId);
        if (membre.getId().equals(acteurId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Vous ne pouvez pas supprimer votre propre compte depuis l'espace admin");
        }
        if (membre.getRole() == Role.ADMIN) {
            verifierPasDernierAdmin(membre);
        }
        membre.setStatut(StatutUser.SUPPRIME);
        membre.setDeletedAt(LocalDateTime.now());
        auditService.enregistrer(COMPTE_SUPPRIME, acteurId, null, null, null,
                "Membre " + membreId + " supprimé par l'administrateur");
    }

    // ------------------------------------------------------------ Statistiques

    @Transactional(readOnly = true)
    public StatistiquesDto statistiques(Integer acteurId) {
        exigerAdmin(acteurId);
        return new StatistiquesDto(statistiquesMembres(), statistiquesEvenements(), statistiquesForum());
    }

    private StatistiquesDto.Membres statistiquesMembres() {
        List<User> tous = userRepository.findAll();
        List<User> actifs = tous.stream().filter(u -> u.getStatut() == StatutUser.ACTIF).toList();
        LocalDateTime ilYa30Jours = LocalDateTime.now().minusDays(30);

        Map<String, Long> parRole = new LinkedHashMap<>();
        for (Role role : Role.values()) {
            parRole.put(role.name(), actifs.stream().filter(u -> u.getRole() == role).count());
        }

        return new StatistiquesDto.Membres(
                actifs.size(),
                tous.stream().filter(u -> u.getStatut() == StatutUser.SUSPENDU).count(),
                tous.stream().filter(u -> u.getStatut() == StatutUser.SUPPRIME).count(),
                actifs.stream().filter(u -> u.getCreatedAt() != null && u.getCreatedAt().isAfter(ilYa30Jours)).count(),
                parRole,
                trierParValeur(actifs.stream()
                        .filter(u -> u.getVille() != null && !u.getVille().isBlank())
                        .collect(Collectors.groupingBy(u -> u.getVille().trim(), Collectors.counting()))));
    }

    private StatistiquesDto.Evenements statistiquesEvenements() {
        LocalDateTime maintenant = Horaires.maintenantParis();
        List<PostEvenement> tous = postEvenementRepository.findAll();
        List<PostEvenement> publies = tous.stream().filter(e -> e.getStatut() == StatutPost.PUBLIE).toList();
        List<PostEvenement> aVenir = publies.stream().filter(e -> e.getDateEvenement().isAfter(maintenant)).toList();

        // Inscrits et personnes en attente par événement
        List<EvenementInscription> lignes = evenementInscriptionRepository.findAll();
        Map<Integer, Long> inscritsParEvenement = lignes.stream()
                .filter(i -> i.getStatut() == StatutInscription.INSCRIT)
                .collect(Collectors.groupingBy(i -> i.getId().getPostId(), Collectors.counting()));
        Map<Integer, Long> attenteParEvenement = lignes.stream()
                .filter(i -> i.getStatut() == StatutInscription.EN_ATTENTE)
                .collect(Collectors.groupingBy(i -> i.getId().getPostId(), Collectors.counting()));

        long inscriptions = aVenir.stream().mapToLong(e -> inscritsParEvenement.getOrDefault(e.getId(), 0L)).sum();
        long enAttente = aVenir.stream().mapToLong(e -> attenteParEvenement.getOrDefault(e.getId(), 0L)).sum();

        // Taux de remplissage moyen des événements à venir qui ont une capacité
        List<PostEvenement> avecCapacite = aVenir.stream().filter(e -> e.getCapaciteMax() != null).toList();
        Integer tauxMoyen = avecCapacite.isEmpty() ? null : (int) Math.round(avecCapacite.stream()
                .mapToDouble(e -> Math.min(100.0, inscritsParEvenement.getOrDefault(e.getId(), 0L) * 100.0 / e.getCapaciteMax()))
                .average()
                .orElse(0));

        List<StatistiquesDto.Classement> plusPopulaires = aVenir.stream()
                .sorted(Comparator.comparingLong((PostEvenement e) -> inscritsParEvenement.getOrDefault(e.getId(), 0L)).reversed())
                .limit(5)
                .map(e -> new StatistiquesDto.Classement(e.getId(), e.getTitre(), inscritsParEvenement.getOrDefault(e.getId(), 0L)))
                .toList();

        return new StatistiquesDto.Evenements(
                aVenir.size(),
                publies.size() - aVenir.size(),
                tous.stream().filter(e -> e.getStatut() == StatutPost.ANNULE).count(),
                trierParValeur(publies.stream()
                        .collect(Collectors.groupingBy(e -> e.getCategorie().getLibelle(), Collectors.counting()))),
                inscriptions,
                enAttente,
                tauxMoyen,
                plusPopulaires);
    }

    private StatistiquesDto.Forum statistiquesForum() {
        List<PostForum> tous = postForumRepository.findAll();
        List<PostForum> publies = tous.stream().filter(p -> p.getStatut() == StatutPost.PUBLIE).toList();
        List<PostLike> likes = postLikeRepository.findAll();
        List<Commentaire> commentaires = commentaireRepository.findAll();

        Map<Integer, Long> likesParSujet = likes.stream()
                .collect(Collectors.groupingBy(like -> like.getId().getPostId(), Collectors.counting()));

        List<StatistiquesDto.Classement> plusAimes = publies.stream()
                .sorted(Comparator.comparingLong((PostForum p) -> likesParSujet.getOrDefault(p.getId(), 0L)).reversed())
                .limit(5)
                .map(p -> new StatistiquesDto.Classement(p.getId(), p.getTitre(), likesParSujet.getOrDefault(p.getId(), 0L)))
                .toList();

        return new StatistiquesDto.Forum(
                publies.size(),
                tous.stream().filter(p -> p.getStatut() == StatutPost.ARCHIVE).count(),
                trierParValeur(publies.stream()
                        .collect(Collectors.groupingBy(p -> p.getCategorie().getLibelle(), Collectors.counting()))),
                likes.size(),
                commentaires.size(),
                plusAimes);
    }

    // ------------------------------------------------------------ Outils

    // Le rôle est relu en base : un admin rétrogradé perd l'accès tout de suite, sans attendre la fin de son jeton.
    private User exigerAdmin(Integer acteurId) {
        User acteur = autorisationProfil.compteActif(acteurId);
        if (acteur.getRole() != Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Espace réservé aux administrateurs");
        }
        return acteur;
    }

    // Un compte supprimé est traité comme introuvable. Verrou : deux admins ne modifient pas le même compte en même temps.
    private User trouverMembre(Integer membreId) {
        return userRepository.findByIdAndStatutNot(membreId, StatutUser.SUPPRIME)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Membre introuvable : " + membreId));
    }

    private void verifierPasDernierAdmin(User membre) {
        boolean estAdminActif = membre.getRole() == Role.ADMIN && membre.getStatut() == StatutUser.ACTIF;
        if (estAdminActif && userRepository.countByRoleAndStatut(Role.ADMIN, StatutUser.ACTIF) <= 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Impossible : c'est le dernier administrateur actif du site");
        }
    }

    private Map<Integer, Long> compterParAuteur(Stream<Integer> ids) {
        return ids.collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
    }

    // Du plus grand au plus petit, pour un affichage direct côté front
    private Map<String, Long> trierParValeur(Map<String, Long> valeurs) {
        return valeurs.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a, LinkedHashMap::new));
    }
}
