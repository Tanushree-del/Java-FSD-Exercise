package com.example.approval_workflow_jwt.dto.request;

import com.example.approval_workflow_jwt.model.enums.RequestCategory;
import com.example.approval_workflow_jwt.model.enums.RequestPriority;
import com.example.approval_workflow_jwt.model.enums.RequestStatus;

/** Filters for GET /api/requests. Every field is optional. */
public record RequestSearchDto(
        RequestStatus status,
        RequestPriority priority,
        RequestCategory category,
        String createdByUserId,
        String assignedReviewerId,
        Integer page,
        Integer size) {
}
