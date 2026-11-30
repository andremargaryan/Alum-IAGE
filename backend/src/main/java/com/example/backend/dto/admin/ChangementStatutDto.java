package com.example.backend.dto.admin;

import com.example.backend.entity.StatutUser;
import jakarta.validation.constraints.NotNull;

// Corps de PATCH /api/admin/membres/{id}/statut : { "statut": "SUSPENDU" } ou { "statut": "ACTIF" }
public record ChangementStatutDto(@NotNull StatutUser statut) {
}
