package com.example.approval_workflow_jwt.dto.user;

import com.example.approval_workflow_jwt.model.enums.Role;

/** Safe user view - passwordHash is intentionally NOT included. */
public record UserResponseDto(
        String id,
        String name,
        String email,
        Role role,
        boolean active,
        int activeRequestCount) {
}
