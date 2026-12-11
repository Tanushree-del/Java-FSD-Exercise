package com.example.approval_workflow_jwt.dto.request;

import com.example.approval_workflow_jwt.model.enums.RequestCategory;
import com.example.approval_workflow_jwt.model.enums.RequestPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Body of POST /api/requests. createdBy is taken from the logged-in user, never from the body. */
public record CreateRequestDto(
        @NotBlank @Size(max = 120) String title,
        @NotBlank @Size(max = 2000) String description,
        @NotNull RequestCategory category,
        @NotNull RequestPriority priority) {
}
