package com.example.backend.controller;

import com.example.backend.dto.request.ExperienceDto;
import com.example.backend.dto.request.FormationDto;
import com.example.backend.dto.response.ApercuProfilDto;
import com.example.backend.dto.response.ExperienceResponseDto;
import com.example.backend.dto.response.FormationResponseDto;
import com.example.backend.security.JwtInterceptor;
import com.example.backend.security.UtilisateurConnecte;
import com.example.backend.service.ProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// Profil alumni : expériences et formations d'un utilisateur.
// Le contrôleur ne contient aucune règle métier : il reçoit la requête et passe la main au service.
@RestController
@RequestMapping("/api/users/{userId}")
@RequiredArgsConstructor
public class ProfileController {

    private final ProfileService profileService;

    @GetMapping("/apercu")
    public ApercuProfilDto apercu(@PathVariable("userId") Integer userId) {
        return profileService.apercu(userId);
    }

    @PostMapping("/experiences")
    @ResponseStatus(HttpStatus.CREATED)                       // 201
    public ExperienceResponseDto addExperience(@RequestAttribute(JwtInterceptor.UTILISATEUR) UtilisateurConnecte moi,
                                               @PathVariable("userId") Integer userId,
                                               @Valid @RequestBody ExperienceDto dto) {
        return profileService.addExperience(moi.userId(), userId, dto);
    }

    @PutMapping("/experiences/{experienceId}")
    public ExperienceResponseDto updateExperience(
            @RequestAttribute(JwtInterceptor.UTILISATEUR) UtilisateurConnecte moi,
            @PathVariable("userId") Integer userId, @PathVariable("experienceId") Integer experienceId,
            @Valid @RequestBody ExperienceDto dto) {
        return profileService.updateExperience(moi.userId(), userId, experienceId, dto);
    }

    @DeleteMapping("/experiences/{experienceId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteExperience(
            @RequestAttribute(JwtInterceptor.UTILISATEUR) UtilisateurConnecte moi,
            @PathVariable("userId") Integer userId, @PathVariable("experienceId") Integer experienceId) {
        profileService.deleteExperience(moi.userId(), userId, experienceId);
    }

    @GetMapping("/experiences")                               // 200
    public List<ExperienceResponseDto> getExperiences(@PathVariable("userId") Integer userId) {
        return profileService.getExperiencesByUser(userId);
    }

    @PostMapping("/formations")
    @ResponseStatus(HttpStatus.CREATED)                       // 201
    public FormationResponseDto addFormation(@RequestAttribute(JwtInterceptor.UTILISATEUR) UtilisateurConnecte moi,
                                             @PathVariable("userId") Integer userId,
                                             @Valid @RequestBody FormationDto dto) {
        return profileService.addFormation(moi.userId(), userId, dto);
    }

    @PutMapping("/formations/{formationId}")
    public FormationResponseDto updateFormation(
            @RequestAttribute(JwtInterceptor.UTILISATEUR) UtilisateurConnecte moi,
            @PathVariable("userId") Integer userId, @PathVariable("formationId") Integer formationId,
            @Valid @RequestBody FormationDto dto) {
        return profileService.updateFormation(moi.userId(), userId, formationId, dto);
    }

    @DeleteMapping("/formations/{formationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteFormation(
            @RequestAttribute(JwtInterceptor.UTILISATEUR) UtilisateurConnecte moi,
            @PathVariable("userId") Integer userId, @PathVariable("formationId") Integer formationId) {
        profileService.deleteFormation(moi.userId(), userId, formationId);
    }

    @GetMapping("/formations")                                // 200
    public List<FormationResponseDto> getFormations(@PathVariable("userId") Integer userId) {
        return profileService.getFormationsByUser(userId);
    }
}
