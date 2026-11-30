package com.example.backend.dto.admin;

import com.example.backend.entity.Role;
import jakarta.validation.constraints.NotNull;

// Corps de PATCH /api/admin/membres/{id}/role : { "role": "ORGANISATEUR" }
public record ChangementRoleDto(@NotNull Role role) {
}
