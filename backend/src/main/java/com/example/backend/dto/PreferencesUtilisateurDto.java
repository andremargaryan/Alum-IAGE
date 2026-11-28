package com.example.backend.dto;

import jakarta.validation.constraints.NotNull;

public record PreferencesUtilisateurDto(@NotNull Boolean notificationsActives) {
}
