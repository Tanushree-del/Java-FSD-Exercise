package com.example.approval_workflow_jwt.dto.request;

import java.time.Instant;

public record SlaResponseDto(
        Instant dueAt,
        Boolean breached,
        Instant breachedAt) {
}
