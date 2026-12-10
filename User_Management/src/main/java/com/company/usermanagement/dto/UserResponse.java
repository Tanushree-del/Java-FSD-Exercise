package com.company.usermanagement.dto;

import com.company.usermanagement.model.Status;

public record UserResponse(
        String id,
        String firstName,
        String lastName,
        String email,
        String mobileNumber,
        Status status
) {
}