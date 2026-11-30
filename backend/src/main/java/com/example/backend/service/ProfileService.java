package com.example.backend.service;

import com.example.backend.dto.request.ExperienceDto;
import com.example.backend.dto.request.FormationDto;
import com.example.backend.dto.response.ApercuProfilDto;
import com.example.backend.dto.response.ExperienceResponseDto;
import com.example.backend.dto.response.FormationResponseDto;
import com.example.backend.entity.Etablissement;
import com.example.backend.entity.Experience;
import com.example.backend.entity.Formation;
import com.example.backend.entity.Parcours;
import com.example.backend.entity.StatutUser;
import com.example.backend.entity.User;
import com.example.backend.repository.EtablissementRepository;
import com.example.backend.repository.ExperienceRepository;
import com.example.backend.repository.FormationRepository;
import com.example.backend.repository.ParcoursRepository;
import com.example.backend.repository.UserRepository;
import com.example.backend.security.AutorisationProfil;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.List;

// Logique métier du profil alumni : expériences professionnelles et formations.
// Les erreurs sont levées avec ResponseStatusException : Spring les transforme en réponse HTTP (404, 400...).
@Service
@RequiredArgsConstructor   // Lombok : génère le constructeur qui injecte les champs final ci-dessous
public class ProfileService {

    private final UserRepository userRepository;
    private final ExperienceRepository experienceRepository;
    private final FormationRepository formationRepository;
    private final EtablissementRepository etablissementRepository;
    private final ParcoursRepository parcoursRepository;
    private final AutorisationProfil autorisationProfil;

    @Transactional(readOnly = true)
    public ApercuProfilDto apercu(Integer userId) {
        User membre = trouverUtilisateur(userId);
        String detail = experienceRepository.findByUserId(userId).stream()
                .filter(experience -> experience.getAnneeFin() == null)
                .max(Comparator.comparing(Experience::getAnneeDebut).thenComparing(Experience::getId))
                .map(experience -> experience.getPoste() + " chez " + experience.getEntreprise())
                .orElseGet(() -> formationRepository.findByUserId(userId).stream()
                        .max(Comparator.comparing((Formation formation) -> formation.getEtablissement() != null)
                                .thenComparing(Formation::getAnneeDebut).thenComparing(Formation::getId))
                        .map(FormationResponseDto::from)
                        .map(formation -> formation.getIntituleDiplome() + " · " + formation.getEtablissementNom())
                        .orElse(null));
        return new ApercuProfilDto(membre.getPrenom(), membre.getNom(), membre.getVille(), detail);
    }

    // ------------------------------------------------------------ Expériences

    @Transactional
    public ExperienceResponseDto addExperience(Integer acteurId, Integer userId, ExperienceDto dto) {
        User user = autorisationProfil.exigerTitulaireDuParcours(acteurId, userId);
        Experience experience = new Experience();
        experience.setUser(user);
        renseignerExperience(experience, dto);
        return ExperienceResponseDto.from(experienceRepository.save(experience));
    }

    @Transactional
    public ExperienceResponseDto updateExperience(Integer acteurId, Integer userId, Integer experienceId, ExperienceDto dto) {
        Experience experience = trouverExperienceModifiable(acteurId, userId, experienceId);
        renseignerExperience(experience, dto);
        return ExperienceResponseDto.from(experience);
    }

    @Transactional
    public void deleteExperience(Integer acteurId, Integer userId, Integer experienceId) {
        experienceRepository.delete(trouverExperienceModifiable(acteurId, userId, experienceId));
    }

    private Experience trouverExperienceModifiable(Integer acteurId, Integer userId, Integer experienceId) {
        autorisationProfil.exigerTitulaireDuParcours(acteurId, userId);
        return experienceRepository.findByIdAndUser_Id(experienceId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Expérience introuvable."));
    }

    private void renseignerExperience(Experience experience, ExperienceDto dto) {
        verifierTexteObligatoire(dto.getEntreprise(), "entreprise");
        verifierTexteObligatoire(dto.getPoste(), "poste");
        verifierAnnees(dto.getAnneeDebut(), dto.getAnneeFin());

        experience.setEntreprise(dto.getEntreprise());
        experience.setPoste(dto.getPoste());
        experience.setAnneeDebut(dto.getAnneeDebut());
        experience.setAnneeFin(dto.getAnneeFin());
        experience.setCommentaire(dto.getCommentaire());
    }

    @Transactional(readOnly = true)
    public List<ExperienceResponseDto> getExperiencesByUser(Integer userId) {
        trouverUtilisateur(userId);   // 404 si l'utilisateur n'existe pas
        return experienceRepository.findByUserId(userId).stream()
                .map(ExperienceResponseDto::from)
                .toList();
    }

    // ------------------------------------------------------------ Formations

    @Transactional
    public FormationResponseDto addFormation(Integer acteurId, Integer userId, FormationDto dto) {
        User user = autorisationProfil.exigerTitulaireDuParcours(acteurId, userId);
        Formation formation = new Formation();
        formation.setUser(user);
        renseignerFormation(formation, dto);
        return FormationResponseDto.from(formationRepository.save(formation));
    }

    @Transactional
    public FormationResponseDto updateFormation(Integer acteurId, Integer userId, Integer formationId, FormationDto dto) {
        Formation formation = trouverFormationModifiable(acteurId, userId, formationId);
        renseignerFormation(formation, dto);
        return FormationResponseDto.from(formation);
    }

    @Transactional
    public void deleteFormation(Integer acteurId, Integer userId, Integer formationId) {
        formationRepository.delete(trouverFormationModifiable(acteurId, userId, formationId));
    }

    private Formation trouverFormationModifiable(Integer acteurId, Integer userId, Integer formationId) {
        autorisationProfil.exigerTitulaireDuParcours(acteurId, userId);
        return formationRepository.findByIdAndUser_Id(formationId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Formation introuvable."));
    }

    private void renseignerFormation(Formation formation, FormationDto dto) {
        verifierAnnees(dto.getAnneeDebut(), dto.getAnneeFin());
        formation.setAnneeDebut(dto.getAnneeDebut());
        formation.setAnneeFin(dto.getAnneeFin());
        formation.setCommentaire(dto.getCommentaire());

        if (dto.getEtablissementId() != null) {
            renseignerCursusMiage(formation, dto);
            formation.setIntituleDiplome(null);
            formation.setEtablissementLibre(null);
        } else {
            if (dto.getParcoursId() != null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Choisissez une université du référentiel pour indiquer une spécialité MIAGE.");
            }
            verifierTexteObligatoire(dto.getIntituleDiplome(), "intitulé du diplôme");
            verifierTexteObligatoire(dto.getEtablissementLibre(), "école ou université");
            formation.setEtablissement(null);
            formation.setParcours(null);
            formation.setIntituleDiplome(dto.getIntituleDiplome().strip());
            formation.setEtablissementLibre(dto.getEtablissementLibre().strip());
        }
    }

    private void renseignerCursusMiage(Formation formation, FormationDto dto) {
        if (dto.getIntituleDiplome() != null || dto.getEtablissementLibre() != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Choisissez un cursus MIAGE ou renseignez un autre diplôme.");
        }

        Etablissement etablissement = etablissementRepository.findById(dto.getEtablissementId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Université introuvable : " + dto.getEtablissementId()));

        Parcours parcours = null;
        if (dto.getParcoursId() != null) {
            parcours = parcoursRepository.findById(dto.getParcoursId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                            "Parcours introuvable : " + dto.getParcoursId()));
            // La base le refuserait aussi, mais avec une erreur 500 illisible : on vérifie avant
            if (!parcours.getEtablissement().getId().equals(etablissement.getId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Le parcours " + parcours.getCode() + " n'existe pas dans " + etablissement.getNom());
            }
        }

        formation.setEtablissement(etablissement);
        formation.setParcours(parcours);
    }

    @Transactional(readOnly = true)
    public List<FormationResponseDto> getFormationsByUser(Integer userId) {
        trouverUtilisateur(userId);
        return formationRepository.findByUserId(userId).stream()
                .map(FormationResponseDto::from)
                .toList();
    }

    // ------------------------------------------------------------ Vérifications communes

    // Un compte supprimé (suppression logique) est traité comme introuvable
    private User trouverUtilisateur(Integer userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Utilisateur introuvable : " + userId));
        if (user.getStatut() == StatutUser.SUPPRIME) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Utilisateur introuvable : " + userId);
        }
        return user;
    }

    private void verifierTexteObligatoire(String valeur, String nomDuChamp) {
        if (valeur == null || valeur.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le champ " + nomDuChamp + " est obligatoire");
        }
    }

    private void verifierAnnees(Short anneeDebut, Short anneeFin) {
        if (anneeDebut == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le champ anneeDebut est obligatoire");
        }
        if (anneeFin != null && anneeFin < anneeDebut) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "anneeFin ne peut pas être avant anneeDebut");
        }
    }
}
