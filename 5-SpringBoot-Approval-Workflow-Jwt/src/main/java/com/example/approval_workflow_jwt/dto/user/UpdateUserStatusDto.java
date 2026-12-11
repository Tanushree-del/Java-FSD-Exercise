package com.example.approval_workflow_jwt.dto.user;

import jakarta.validation.constraints.NotNull;

/** Body of PATCH /api/users/{id}/active. */
public record UpdateUserStatusDto(@NotNull Boolean active) {
}
