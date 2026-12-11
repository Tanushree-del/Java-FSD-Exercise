package com.example.approval_workflow_jwt.dto.request;

import com.example.approval_workflow_jwt.model.enums.RequestCategory;
import com.example.approval_workflow_jwt.model.enums.RequestPriority;
import com.example.approval_workflow_jwt.model.enums.RequestStatus;
import java.time.Instant;
import java.util.List;

/** Full request view returned by every /api/requests endpoint. */
public record RequestResponseDto(
        String id,
        String requestNo,
        String title,
        String description,
        RequestCategory category,
        RequestPriority priority,
        RequestStatus status,
        RequestActorDto createdBy,
        RequestActorDto assignedReviewer,
        Instant submittedAt,
        SlaResponseDto sla,
        Instant escalatedAt,
        DecisionResponseDto decision,
        Instant closedAt,
        Boolean archived,
        Instant archivedAt,
        Boolean deleted,
        Instant deletedAt,
        List<HistoryEntryResponseDto> history,
        Instant createdAt,
        Instant updatedAt,
        Long version) {
}
