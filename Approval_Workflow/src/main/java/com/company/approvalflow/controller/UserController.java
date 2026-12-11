package com.company.approvalflow.controller;

import com.company.approvalflow.common.ApiResponse;
import com.company.approvalflow.dto.CreateUserRequestDto;
import com.company.approvalflow.dto.UserResponseDto;
import com.company.approvalflow.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.company.approvalflow.dto.UpdateUserRequestDto;
import com.company.approvalflow.dto.UpdateUserStatusDto;


import java.util.List;

@RestController
@RequestMapping("/api/users")
@Tag(name = "Users", description = "Endpoints for managing and retrieving system users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    @Operation(summary = "Get all active users")
    public ResponseEntity<ApiResponse<List<UserResponseDto>>> getAllUsers() {
        return ResponseEntity.ok(ApiResponse.success("Users fetched successfully", userService.getAllActiveUsers()));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get user by ID")
    public ResponseEntity<ApiResponse<UserResponseDto>> getUserById(
            @Parameter(description = "MongoDB ID of the user", example = "6744b0a1f1a2b3c4d5e6f004")
            @PathVariable String id) {
        return ResponseEntity.ok(ApiResponse.success("User fetched successfully", userService.getUserById(id)));
    }


    @PostMapping
    @Operation(summary = "Create a new user")
    public ResponseEntity<ApiResponse<UserResponseDto>> createUser(
            @Valid @RequestBody CreateUserRequestDto request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("User created successfully", userService.createUser(request)));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update user name and email")
    public ResponseEntity<ApiResponse<UserResponseDto>> updateUser(
            @Parameter(description = "MongoDB ID of the user", example = "6744b0a1f1a2b3c4d5e6f004")
            @PathVariable String id,
            @Valid @RequestBody UpdateUserRequestDto request) {
        return ResponseEntity.ok(ApiResponse.success("User updated successfully", userService.updateUser(id, request)));
    }

    @PatchMapping("/{id}/active")
    @Operation(summary = "Activate or deactivate a user")
    public ResponseEntity<ApiResponse<UserResponseDto>> updateUserStatus(
            @Parameter(description = "MongoDB ID of the user", example = "6744b0a1f1a2b3c4d5e6f007")
            @PathVariable String id,
            @Valid @RequestBody UpdateUserStatusDto request) {
        return ResponseEntity.ok(ApiResponse.success("User status updated successfully", userService.updateUserStatus(id, request)));
    }

}
