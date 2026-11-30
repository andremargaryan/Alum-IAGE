package com.example.backend;

import com.example.backend.controller.ProfileController;
import com.example.backend.controller.UserController;
import com.example.backend.entity.Etablissement;
import com.example.backend.entity.Experience;
import com.example.backend.entity.Formation;
import com.example.backend.entity.Role;
import com.example.backend.entity.StatutUser;
import com.example.backend.entity.User;
import com.example.backend.exception.GlobalExceptionHandler;
import com.example.backend.messaging.EventProducer;
import com.example.backend.repository.EtablissementRepository;
import com.example.backend.repository.ExperienceRepository;
import com.example.backend.repository.FormationRepository;
import com.example.backend.repository.ParcoursRepository;
import com.example.backend.repository.UserRepository;
import com.example.backend.security.AutorisationProfil;
import com.example.backend.security.JwtInterceptor;
import com.example.backend.security.JwtService;
import com.example.backend.security.UtilisateurConnecte;
import com.example.backend.service.ProfileService;
import com.example.backend.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

class AutorisationProfilMvcTest {

    private static final String COMPTE = """
            {"prenom":"Camille","nom":"Martin","ville":"Lille","notificationsActives":true}
            """;
    private static final String EXPERIENCE = """
            {"entreprise":"Atelier","poste":"Développement","anneeDebut":2025}
            """;
    private static final String FORMATION = """
            {"etablissementId":1,"anneeDebut":2025}
            """;

    private final UserRepository utilisateurs = mock(UserRepository.class);
    private final ExperienceRepository experiences = mock(ExperienceRepository.class);
    private final FormationRepository formations = mock(FormationRepository.class);
    private final EtablissementRepository etablissements = mock(EtablissementRepository.class);
    private final User membre = utilisateur(1, Role.ETUDIANT, StatutUser.ACTIF);
    private final User autreMembre = utilisateur(2, Role.ETUDIANT, StatutUser.ACTIF);
    private MockMvc mvc;

    @BeforeEach
    void preparer() {
        JwtService jwt = mock(JwtService.class);
        when(jwt.lireJeton("membre")).thenReturn(new UtilisateurConnecte(1, Role.ETUDIANT));
        when(jwt.lireJeton("ancien-admin")).thenReturn(new UtilisateurConnecte(1, Role.ADMIN));
        when(jwt.lireJeton("admin")).thenReturn(new UtilisateurConnecte(3, Role.ADMIN));
        when(jwt.lireJeton("inactif")).thenReturn(new UtilisateurConnecte(4, Role.ETUDIANT));

        when(utilisateurs.findById(1)).thenReturn(Optional.of(membre));
        when(utilisateurs.findById(2)).thenReturn(Optional.of(autreMembre));
        when(utilisateurs.findById(3)).thenReturn(Optional.of(utilisateur(3, Role.ADMIN, StatutUser.ACTIF)));
        when(utilisateurs.findById(4)).thenReturn(Optional.of(utilisateur(4, Role.ETUDIANT, StatutUser.SUSPENDU)));

        AutorisationProfil autorisation = new AutorisationProfil(utilisateurs);
        UserService comptes = new UserService(utilisateurs, mock(PasswordEncoder.class),
                mock(EventProducer.class), autorisation);
        ProfileService profils = new ProfileService(utilisateurs, experiences, formations, etablissements,
                mock(ParcoursRepository.class), autorisation);
        mvc = MockMvcBuilders.standaloneSetup(new UserController(comptes), new ProfileController(profils))
                .setControllerAdvice(new GlobalExceptionHandler())
                .addInterceptors(new JwtInterceptor(jwt))
                .build();
    }

    @Test
    void unMembreNePeutPasEcrireSurUnAutreProfil() throws Exception {
        mvc.perform(put("/users/2").header("Authorization", "Bearer ancien-admin")
                        .contentType(MediaType.APPLICATION_JSON).content(COMPTE))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/users/2").header("Authorization", "Bearer membre"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/users/2/experiences").header("Authorization", "Bearer membre")
                        .contentType(MediaType.APPLICATION_JSON).content(EXPERIENCE))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/users/2/formations").header("Authorization", "Bearer membre")
                        .contentType(MediaType.APPLICATION_JSON).content(FORMATION))
                .andExpect(status().isForbidden());
        verifyNoInteractions(experiences, formations, etablissements);
    }

    @Test
    void leTitulairePeutModifierSonCompteEtCompleterSonParcours() throws Exception {
        when(utilisateurs.findByIdAndStatutNot(1, StatutUser.SUPPRIME)).thenReturn(Optional.of(membre));
        when(experiences.save(any())).thenAnswer(requete -> requete.getArgument(0));
        when(formations.save(any())).thenAnswer(requete -> requete.getArgument(0));
        Etablissement etablissement = new Etablissement();
        etablissement.setId(1);
        when(etablissements.findById(1)).thenReturn(Optional.of(etablissement));

        mvc.perform(put("/users/1").header("Authorization", "Bearer membre")
                        .contentType(MediaType.APPLICATION_JSON).content(COMPTE))
                .andExpect(status().isOk());
        assertThat(membre.getVille()).isEqualTo("Lille");
        mvc.perform(post("/api/users/1/experiences").header("Authorization", "Bearer membre")
                        .contentType(MediaType.APPLICATION_JSON).content(EXPERIENCE))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/users/1/formations").header("Authorization", "Bearer membre")
                        .contentType(MediaType.APPLICATION_JSON).content(FORMATION))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.intituleDiplome").value("Master MIAGE"));
    }

    @Test
    void leFormulairePersonnelNAgitQueSurLeCompteConnecteEtSesInformations() throws Exception {
        membre.setDateNaissance(LocalDate.of(2000, 1, 2));
        membre.setNotificationsActives(false);
        String informations = """
                {"prenom":" Camille ","nom":"Martin","ville":" ","userId":2,
                 "dateNaissance":null,"notificationsActives":true}
                """;

        mvc.perform(patch("/users/me/profil").header("Authorization", "Bearer membre")
                        .contentType(MediaType.APPLICATION_JSON).content(informations))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.prenom").value("Camille"));
        assertThat(membre.getVille()).isNull();
        assertThat(membre.getDateNaissance()).isEqualTo(LocalDate.of(2000, 1, 2));
        assertThat(membre.isNotificationsActives()).isFalse();

        mvc.perform(patch("/users/me/profil").header("Authorization", "Bearer inactif")
                        .contentType(MediaType.APPLICATION_JSON).content(informations))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void lapercuPrefereLePosteActuelPuisLaMiage() throws Exception {
        Experience experience = new Experience();
        experience.setId(7);
        experience.setAnneeDebut((short) 2025);
        experience.setEntreprise("Atelier");
        experience.setPoste("Développement");
        when(experiences.findByUserId(1)).thenReturn(List.of(experience));

        mvc.perform(get("/api/users/1/apercu").header("Authorization", "Bearer membre"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.detail").value("Développement chez Atelier"))
                .andExpect(jsonPath("$.email").doesNotExist());
        verifyNoInteractions(formations);

        experience.setAnneeFin((short) 2026);
        Etablissement universite = new Etablissement();
        universite.setNom("Université de Lille");
        Formation miage = new Formation();
        miage.setId(8);
        miage.setAnneeDebut((short) 2024);
        miage.setEtablissement(universite);
        Formation autreDiplome = new Formation();
        autreDiplome.setId(9);
        autreDiplome.setAnneeDebut((short) 2026);
        when(formations.findByUserId(1)).thenReturn(List.of(autreDiplome, miage));

        mvc.perform(get("/api/users/1/apercu").header("Authorization", "Bearer membre"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.detail").value("Master MIAGE · Université de Lille"));
    }

    @Test
    void unAutreDiplomePeutEtreAjouteAvecSesLibelles() throws Exception {
        when(formations.save(any())).thenAnswer(requete -> requete.getArgument(0));
        String licence = """
                {"intituleDiplome":" Licence informatique ","etablissementLibre":" Université de Lille ",
                 "anneeDebut":2021,"anneeFin":2024}
                """;
        mvc.perform(post("/api/users/1/formations").header("Authorization", "Bearer membre")
                        .contentType(MediaType.APPLICATION_JSON).content(licence))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.intituleDiplome").value("Licence informatique"))
                .andExpect(jsonPath("$.etablissementNom").value("Université de Lille"));
        verifyNoInteractions(etablissements);
    }

    @Test
    void uneFormationIncompleteOuAmbigueEstRefusee() throws Exception {
        for (String formation : List.of(
                "{\"anneeDebut\":2021,\"intituleDiplome\":\"Licence\"}",
                "{\"anneeDebut\":2021,\"etablissementId\":1,\"intituleDiplome\":\"Licence\"}",
                "{\"anneeDebut\":2021,\"parcoursId\":1,\"intituleDiplome\":\"Licence\",\"etablissementLibre\":\"École\"}")) {
            mvc.perform(post("/api/users/1/formations").header("Authorization", "Bearer membre")
                            .contentType(MediaType.APPLICATION_JSON).content(formation))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(formations, etablissements);
    }

    @Test
    void leTitulairePeutModifierEtSupprimerUneExperience() throws Exception {
        Experience experience = new Experience();
        experience.setId(7);
        experience.setUser(membre);
        when(experiences.findByIdAndUser_Id(7, 1)).thenReturn(Optional.of(experience));

        mvc.perform(put("/api/users/1/experiences/7").header("Authorization", "Bearer membre")
                        .contentType(MediaType.APPLICATION_JSON).content(EXPERIENCE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.poste").value("Développement"));
        mvc.perform(delete("/api/users/1/experiences/7").header("Authorization", "Bearer membre"))
                .andExpect(status().isNoContent());
        verify(experiences).delete(experience);
    }

    @Test
    void leTitulairePeutChangerLeTypeDeFormationEtLaSupprimer() throws Exception {
        Formation formation = new Formation();
        formation.setId(8);
        formation.setUser(membre);
        Etablissement etablissement = new Etablissement();
        etablissement.setId(1);
        formation.setEtablissement(etablissement);
        when(formations.findByIdAndUser_Id(8, 1)).thenReturn(Optional.of(formation));
        when(etablissements.findById(1)).thenReturn(Optional.of(etablissement));

        String licence = """
                {"intituleDiplome":"Licence informatique","etablissementLibre":"Université de Lille",
                 "anneeDebut":2021,"anneeFin":2024}
                """;
        mvc.perform(put("/api/users/1/formations/8").header("Authorization", "Bearer membre")
                        .contentType(MediaType.APPLICATION_JSON).content(licence))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intituleDiplome").value("Licence informatique"));
        assertThat(formation.getEtablissement()).isNull();

        mvc.perform(put("/api/users/1/formations/8").header("Authorization", "Bearer membre")
                        .contentType(MediaType.APPLICATION_JSON).content(FORMATION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intituleDiplome").value("Master MIAGE"));
        assertThat(formation.getEtablissementLibre()).isNull();
        assertThat(formation.getIntituleDiplome()).isNull();

        mvc.perform(delete("/api/users/1/formations/8").header("Authorization", "Bearer membre"))
                .andExpect(status().isNoContent());
        verify(formations).delete(formation);
    }

    @Test
    void lesEcrituresSontLimiteesAuxElementsDuProfilConnecte() throws Exception {
        mvc.perform(put("/api/users/2/experiences/7").header("Authorization", "Bearer membre")
                        .contentType(MediaType.APPLICATION_JSON).content(EXPERIENCE))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/users/2/formations/8").header("Authorization", "Bearer membre"))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/users/1/experiences/7").header("Authorization", "Bearer membre"))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/users/1/formations/8").header("Authorization", "Bearer membre")
                        .contentType(MediaType.APPLICATION_JSON).content(FORMATION))
                .andExpect(status().isNotFound());
    }

    @Test
    void unAdminPeutGererUnCompteMaisLeParcoursResteAuTitulaire() throws Exception {
        when(utilisateurs.findByIdAndStatutNot(2, StatutUser.SUPPRIME)).thenReturn(Optional.of(autreMembre));

        mvc.perform(post("/api/users/2/experiences").header("Authorization", "Bearer admin")
                        .contentType(MediaType.APPLICATION_JSON).content(EXPERIENCE))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/users/2").header("Authorization", "Bearer admin"))
                .andExpect(status().isNoContent());
        assertThat(autreMembre.getStatut()).isEqualTo(StatutUser.SUPPRIME);
    }

    @Test
    void unCompteSuspenduOuNonConnecteNePeutPasEcrire() throws Exception {
        mvc.perform(delete("/users/4").header("Authorization", "Bearer inactif"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/users/1/experiences")
                        .contentType(MediaType.APPLICATION_JSON).content(EXPERIENCE))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void lAnnuaireResteLisibleParLesAutresMembres() throws Exception {
        mvc.perform(get("/users/2").header("Authorization", "Bearer membre")).andExpect(status().isOk());
        mvc.perform(get("/api/users/2/experiences").header("Authorization", "Bearer membre"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/users/2/formations").header("Authorization", "Bearer membre"))
                .andExpect(status().isOk());
    }

    @Test
    void lesPreferencesAppartiennentAuCompteConnecte() throws Exception {
        membre.setVille("Lille");
        when(utilisateurs.findByIdAndStatut(1, StatutUser.ACTIF)).thenReturn(Optional.of(membre));

        mvc.perform(get("/users/me/preferences").header("Authorization", "Bearer membre"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notificationsActives").value(true));
        mvc.perform(patch("/users/me/preferences").header("Authorization", "Bearer membre")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(patch("/users/me/preferences").header("Authorization", "Bearer membre")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"notificationsActives\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notificationsActives").value(false));
        mvc.perform(get("/users/me/preferences").header("Authorization", "Bearer membre"))
                .andExpect(jsonPath("$.notificationsActives").value(false));
        mvc.perform(get("/users/me/preferences").header("Authorization", "Bearer inactif"))
                .andExpect(status().isUnauthorized());
        assertThat(membre.getVille()).isEqualTo("Lille");
        assertThat(autreMembre.isNotificationsActives()).isTrue();
    }

    private static User utilisateur(int id, Role role, StatutUser statut) {
        User utilisateur = new User();
        utilisateur.setId(id);
        utilisateur.setRole(role);
        utilisateur.setStatut(statut);
        return utilisateur;
    }
}
