package com.example.approval_workflow_jwt.dto.request;

import com.example.approval_workflow_jwt.model.enums.ActorRole;

/** A person shown inside a request response (creator, reviewer, decider, history actor). */
public record RequestActorDto(
        String userId,
        String name,
        ActorRole role) {
}
