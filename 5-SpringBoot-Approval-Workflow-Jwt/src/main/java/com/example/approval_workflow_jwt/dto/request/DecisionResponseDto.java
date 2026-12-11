package com.example.approval_workflow_jwt.dto.request;

import com.example.approval_workflow_jwt.model.enums.DecisionOutcome;
import java.time.Instant;

public record DecisionResponseDto(
        DecisionOutcome outcome,
        RequestActorDto by,
        String reason,
        Instant at) {
}
