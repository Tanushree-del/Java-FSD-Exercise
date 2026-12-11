package com.company.approvalflow.dto;

import com.company.approvalflow.enums.Role;
import java.time.Instant;

public record UserResponseDto(
        String id,
        String name,
        String email,
        Role role,
        boolean active,
        int activeRequestCount,
        Instant lastLoginAt,
        Instant createdAt
) {
}
