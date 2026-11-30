package com.example.backend.service;

import com.example.backend.config.Horaires;

import com.example.backend.dto.request.PostEvenementCreateDto;
import com.example.backend.dto.response.PostEvenementResponseDto;
import com.example.backend.entity.Categorie;
import com.example.backend.entity.EvenementInscription;
import com.example.backend.entity.PostEvenement;
import com.example.backend.entity.Role;
import com.example.backend.entity.StatutInscription;
import com.example.backend.entity.StatutPost;
import com.example.backend.entity.StatutUser;
import com.example.backend.entity.TypePost;
import com.example.backend.entity.User;
import com.example.backend.repository.CategorieRepository;
import com.example.backend.repository.EvenementInscriptionRepository;
import com.example.backend.repository.PostEvenementRepository;
import com.example.backend.repository.UserRepository;
import com.example.backend.security.AutorisationProfil;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

// Logique métier des événements : création (réservée aux organisateurs et admins),
// modification et annulation (auteur ou admin), recherche avec filtres, et calcul de la jauge de places.
@Service
@RequiredArgsConstructor
public class EvenementService {

    private final PostEvenementRepository postEvenementRepository;
    private final EvenementInscriptionRepository evenementInscriptionRepository;
    private final CategorieRepository categorieRepository;
    private final UserRepository userRepository;
    private final AutorisationProfil autorisationProfil;
    private final NotificationService notificationService;

    // ------------------------------------------------------------ Création

    @Transactional
    public PostEvenementResponseDto creerEvenement(Integer auteurId, PostEvenementCreateDto dto) {
        User auteur = trouverAuteurAutorise(auteurId);

        Categorie categorie = categorieEvenement(dto.getCategorieId());

        PostEvenement evenement = new PostEvenement();
        evenement.setUser(auteur);
        evenement.setCategorie(categorie);
        evenement.setTitre(dto.getTitre());
        evenement.setDescription(dto.getDescription());
        evenement.setDateEvenement(dto.getDateEvenement());
        evenement.setLieu(dto.getLieu());
        evenement.setAdresse(dto.getAdresse());
        evenement.setCapaciteMax(dto.getCapaciteMax());
        // statut = PUBLIE par défaut (voir Post), type_post = EVENEMENT écrit par Hibernate

        PostEvenement enregistre = postEvenementRepository.save(evenement);
        return PostEvenementResponseDto.from(enregistre, 0);   // personne n'est encore inscrit
    }

    // ------------------------------------------------------------ Consultation

    // aVenir = true : seulement les événements à partir de maintenant (par défaut)
    @Transactional(readOnly = true)
    public List<PostEvenementResponseDto> rechercher(String motCle, String lieu, boolean aVenir) {
        LocalDateTime depuis = aVenir ? Horaires.maintenantParis() : null;
        return postEvenementRepository.rechercher(StatutPost.PUBLIE, videEnNull(motCle), videEnNull(lieu), depuis)
                .stream()
                .map(evenement -> PostEvenementResponseDto.from(evenement, compterInscrits(evenement.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public PostEvenementResponseDto getEvenement(Integer id) {
        PostEvenement evenement = postEvenementRepository.findById(id)
                .filter(e -> e.getStatut() == StatutPost.PUBLIE)          // un événement annulé n'est plus visible
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Événement introuvable : " + id));
        return PostEvenementResponseDto.from(evenement, compterInscrits(id));
    }

    // ------------------------------------------------------------ Modification (auteur ou admin)
    // Même contenu que la création. Règles sur la capacité :
    //  - on ne peut pas descendre sous le nombre de personnes déjà inscrites (409) ;
    //  - si des places s'ajoutent, la liste d'attente est servie automatiquement, dans l'ordre d'arrivée.
    @Transactional
    public PostEvenementResponseDto modifierEvenement(Integer acteurId, Integer id, PostEvenementCreateDto dto) {
        // Verrou : personne ne peut s'inscrire pendant qu'on change la capacité
        PostEvenement evenement = trouverEvenementPublieVerrouille(id);
        verifierAuteurOuAdmin(acteurId, evenement);

        long inscrits = compterInscrits(id);
        Integer nouvelleCapacite = dto.getCapaciteMax();
        if (nouvelleCapacite != null && nouvelleCapacite < inscrits) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Impossible de passer à " + nouvelleCapacite + " places : " + inscrits + " personnes sont déjà inscrites");
        }

        evenement.setCategorie(categorieEvenement(dto.getCategorieId()));
        evenement.setTitre(dto.getTitre());
        evenement.setDescription(dto.getDescription());
        evenement.setDateEvenement(dto.getDateEvenement());
        evenement.setLieu(dto.getLieu());
        evenement.setAdresse(dto.getAdresse());
        evenement.setCapaciteMax(nouvelleCapacite);

        // Places ajoutées : on fait monter la liste d'attente, dans l'ordre d'arrivée
        List<EvenementInscription> file = evenementInscriptionRepository
                .findByEvenementIdAndStatutOrderByDateInscriptionAscIdUserIdAsc(id, StatutInscription.EN_ATTENTE);
        long placesLibres = nouvelleCapacite == null ? file.size() : nouvelleCapacite - inscrits;
        for (EvenementInscription enAttente : file.stream().limit(Math.max(0, placesLibres)).toList()) {
            enAttente.setStatut(StatutInscription.INSCRIT);
            notificationService.notifierPlaceLiberee(evenement, enAttente.getUser());
        }
        evenementInscriptionRepository.flush();
        return PostEvenementResponseDto.from(evenement, compterInscrits(id));
    }

    // ------------------------------------------------------------ Annulation (auteur ou admin)
    // Suppression logique : le statut passe à ANNULE, l'événement disparaît des listes
    // mais les inscriptions restent en base pour l'historique. Les participants sont prévenus.
    @Transactional
    public void annulerEvenement(Integer acteurId, Integer id) {
        PostEvenement evenement = trouverEvenementPublieVerrouille(id);
        verifierAuteurOuAdmin(acteurId, evenement);
        evenement.setStatut(StatutPost.ANNULE);

        List<User> participants = evenementInscriptionRepository.findByEvenementId(id).stream()
                .filter(inscription -> inscription.getStatut() != StatutInscription.DESINSCRIT)
                .map(EvenementInscription::getUser)
                .filter(user -> !Objects.equals(user.getId(), acteurId))
                .toList();
        notificationService.notifierAnnulationEvenement(evenement, participants);
    }

    // ------------------------------------------------------------ Outils

    // Le nombre d'inscrits n'est jamais stocké : on le compte à chaque lecture, il ne peut donc pas être faux
    private long compterInscrits(Integer evenementId) {
        return evenementInscriptionRepository.countByEvenementIdAndStatut(evenementId, StatutInscription.INSCRIT);
    }

    // Seuls les comptes actifs ORGANISATEUR ou ADMIN peuvent créer un événement.
    // On relit le rôle en base (et pas dans le jeton) : un compte suspendu ou rétrogradé
    // depuis sa connexion perd ses droits tout de suite, sans attendre l'expiration du jeton.
    private User trouverAuteurAutorise(Integer auteurId) {
        User auteur = userRepository.findById(auteurId)
                .filter(user -> user.getStatut() == StatutUser.ACTIF)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "Utilisateur inconnu ou inactif : " + auteurId));
        if (auteur.getRole() != Role.ORGANISATEUR && auteur.getRole() != Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Seuls les organisateurs et les administrateurs peuvent créer un événement");
        }
        return auteur;
    }

    private PostEvenement trouverEvenementPublieVerrouille(Integer id) {
        return postEvenementRepository.findByIdForUpdate(id)
                .filter(e -> e.getStatut() == StatutPost.PUBLIE)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Événement introuvable : " + id));
    }

    // Seuls l'auteur de l'événement et les administrateurs peuvent le modifier ou l'annuler.
    // Le rôle est relu en base (AutorisationProfil.compteActif), pas dans le jeton.
    private void verifierAuteurOuAdmin(Integer acteurId, PostEvenement evenement) {
        User acteur = autorisationProfil.compteActif(acteurId);
        boolean estAuteur = evenement.getUser().getId().equals(acteurId);
        if (!estAuteur && acteur.getRole() != Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Seuls l'organisateur de l'événement et les administrateurs peuvent le modifier");
        }
    }

    private Categorie categorieEvenement(Integer categorieId) {
        Categorie categorie = categorieRepository.findById(categorieId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Catégorie inconnue : " + categorieId));
        // La base le refuserait aussi (clé étrangère composée), mais avec une erreur 500 : on vérifie avant
        if (categorie.getTypePost() != TypePost.EVENEMENT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La catégorie " + categorie.getLibelle() + " n'est pas une catégorie d'événement");
        }
        return categorie;
    }

    // "?motCle=" (vide) doit se comporter comme "pas de filtre"
    private String videEnNull(String texte) {
        return (texte == null || texte.isBlank()) ? null : texte.trim();
    }
}
