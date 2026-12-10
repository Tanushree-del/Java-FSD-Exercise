package com.company.approvalflow.controller;

import com.company.approvalflow.common.ApiResponse;
import com.company.approvalflow.dto.CreateRequestDto;
import com.company.approvalflow.dto.RequestDecisionDto;
import com.company.approvalflow.dto.RequestResponseDto;
import com.company.approvalflow.service.RequestService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/requests")
@Tag(name = "Approval Requests", description = "Endpoints for creating, submitting, and reviewing approval requests")
public class RequestController {

    private final RequestService requestService;

    public RequestController(RequestService requestService) {
        this.requestService = requestService;
    }

    @PostMapping
    @Operation(summary = "Create a new DRAFT request")
    public ResponseEntity<ApiResponse<RequestResponseDto>> createRequest(
            @Valid @RequestBody CreateRequestDto dto) {
        RequestResponseDto created = requestService.createRequest(dto);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Request created", created));
    }

    @GetMapping
    @Operation(summary = "List all non-deleted requests")
    public ResponseEntity<ApiResponse<List<RequestResponseDto>>> getAllRequests() {
        return ResponseEntity.ok(ApiResponse.success("Requests fetched", requestService.getAllRequests()));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get request by ID")
    public ResponseEntity<ApiResponse<RequestResponseDto>> getRequestById(@PathVariable String id) {
        return ResponseEntity.ok(ApiResponse.success("Request fetched", requestService.getRequestById(id)));
    }

    @GetMapping("/by-user/{userId}")
    @Operation(summary = "List requests created by a specific user")
    public ResponseEntity<ApiResponse<List<RequestResponseDto>>> getRequestsByUser(@PathVariable String userId) {
        return ResponseEntity.ok(ApiResponse.success("User requests fetched", requestService.getRequestsByUser(userId)));
    }

    @PostMapping("/{id}/submit")
    @Operation(summary = "Submit a DRAFT request")
    public ResponseEntity<ApiResponse<RequestResponseDto>> submitRequest(@PathVariable String id) {
        return ResponseEntity.ok(ApiResponse.success("Request submitted", requestService.submitRequest(id)));
    }

    @PostMapping("/{id}/approve")
    @Operation(summary = "Approve a PENDING or ESCALATED request")
    public ResponseEntity<ApiResponse<RequestResponseDto>> approveRequest(
            @PathVariable String id,
            @Valid @RequestBody RequestDecisionDto dto) {
        return ResponseEntity.ok(ApiResponse.success("Request approved", requestService.approveRequest(id, dto)));
    }

    @PostMapping("/{id}/reject")
    @Operation(summary = "Reject a PENDING or ESCALATED request")
    public ResponseEntity<ApiResponse<RequestResponseDto>> rejectRequest(
            @PathVariable String id,
            @Valid @RequestBody RequestDecisionDto dto) {
        return ResponseEntity.ok(ApiResponse.success("Request rejected", requestService.rejectRequest(id, dto)));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Soft delete a request")
    public ResponseEntity<ApiResponse<Void>> deleteRequest(@PathVariable String id) {
        requestService.softDeleteRequest(id);
        return ResponseEntity.ok(ApiResponse.success("Request deleted", null));
    }
}
