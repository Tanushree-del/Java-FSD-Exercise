package com.example.approval_workflow_jwt.dto.request;
import com.example.approval_workflow_jwt.model.enums.HistoryAction;
import com.example.approval_workflow_jwt.model.enums.RequestStatus;
import java.time.Instant;

public record HistoryEntryResponseDto(
        HistoryAction action,
        RequestStatus fromStatus,
        RequestStatus toStatus,
        RequestActorDto performedBy,
        String remarks,
        Instant at) {
}
