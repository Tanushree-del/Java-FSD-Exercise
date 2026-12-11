package com.example.approval_workflow_jwt.dto.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/** Body of POST /api/auth/login. */
public record LoginRequestDto(
        @NotBlank @Email String email,
        @NotBlank String password) {
}
