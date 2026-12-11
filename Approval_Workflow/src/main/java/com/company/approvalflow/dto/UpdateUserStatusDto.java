package com.company.approvalflow.dto;

import jakarta.validation.constraints.NotNull;

public record UpdateUserStatusDto(
        @NotNull(message = "Active status is required")
        Boolean active
) {
}
