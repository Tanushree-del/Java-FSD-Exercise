package com.company.approvalflow.service;

import com.company.approvalflow.dto.CreateRequestDto;
import com.company.approvalflow.dto.RequestDecisionDto;
import com.company.approvalflow.dto.RequestResponseDto;
import com.company.approvalflow.enums.RequestPriority;
import com.company.approvalflow.enums.RequestStatus;
import com.company.approvalflow.enums.Role;
import com.company.approvalflow.exception.BadRequestException;
import com.company.approvalflow.exception.ResourceNotFoundException;
import com.company.approvalflow.model.ApprovalRequest;
import com.company.approvalflow.model.User;
import com.company.approvalflow.repository.RequestRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.Year;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class RequestService {

    private final RequestRepository requestRepository;
    private final UserService userService;
    private final AtomicLong sequenceCounter = new AtomicLong(0);

    public RequestService(RequestRepository requestRepository, UserService userService) {
        this.requestRepository = requestRepository;
        this.userService = userService;
    }

    public RequestResponseDto createRequest(CreateRequestDto dto) {
        User creator = userService.getActiveUserEntity(dto.createdByUserId());

        ApprovalRequest.UserSnapshot reviewerSnapshot = null;
        if (dto.assignedReviewerId() != null && !dto.assignedReviewerId().isBlank()) {
            User reviewer = userService.getActiveUserEntity(dto.assignedReviewerId());
            if (reviewer.getRole() == Role.USER) {
                throw new BadRequestException("Assigned reviewer cannot have role USER");
            }
            reviewerSnapshot = new ApprovalRequest.UserSnapshot(reviewer.getId(), reviewer.getName());
        }

        Instant now = Instant.now();
        ApprovalRequest request = new ApprovalRequest();
        request.setRequestNo(generateNextRequestNo());
        request.setTitle(dto.title());
        request.setDescription(dto.description());
        request.setCategory(dto.category());
        request.setPriority(dto.priority());
        request.setStatus(RequestStatus.DRAFT);
        request.setCreatedBy(new ApprovalRequest.UserSnapshot(creator.getId(), creator.getName()));
        request.setAssignedReviewer(reviewerSnapshot);
        request.setArchived(false);
        request.setDeleted(false);
        request.setCreatedAt(now);
        request.setUpdatedAt(now);
        request.setVersion(0);

        ApprovalRequest.DecisionActor actor = new ApprovalRequest.DecisionActor(
                creator.getId(), creator.getName(), creator.getRole().name()
        );
        request.getHistory().add(new ApprovalRequest.HistoryEntry(
                "CREATED", null, RequestStatus.DRAFT, actor, "Draft created", now
        ));

        return toDto(requestRepository.save(request));
    }

    public List<RequestResponseDto> getAllRequests() {
        return requestRepository.findByDeletedFalseOrderByCreatedAtDesc()
                .stream()
                .map(this::toDto)
                .toList();
    }

    public RequestResponseDto getRequestById(String id) {
        return toDto(findActiveRequest(id));
    }

    public List<RequestResponseDto> getRequestsByUser(String userId) {
        return requestRepository.findByCreatedByUserIdAndDeletedFalse(userId)
                .stream()
                .map(this::toDto)
                .toList();
    }

    public RequestResponseDto submitRequest(String id) {
        ApprovalRequest request = findActiveRequest(id);

        if (request.getStatus() != RequestStatus.DRAFT) {
            throw new BadRequestException("Only DRAFT requests can be submitted. Current status: " + request.getStatus());
        }

        Instant now = Instant.now();
        request.setStatus(RequestStatus.PENDING);
        request.setSubmittedAt(now);
        request.setSla(calculateSla(request.getPriority(), now));
        request.setUpdatedAt(now);

        ApprovalRequest.DecisionActor actor = new ApprovalRequest.DecisionActor(
                request.getCreatedBy().getUserId(), request.getCreatedBy().getName(), Role.USER.name()
        );
        request.getHistory().add(new ApprovalRequest.HistoryEntry(
                "SUBMITTED", RequestStatus.DRAFT, RequestStatus.PENDING, actor, "Submitted for review", now
        ));

        return toDto(requestRepository.save(request));
    }

    public RequestResponseDto approveRequest(String id, RequestDecisionDto dto) {
        return processDecision(id, dto, RequestStatus.APPROVED);
    }

    public RequestResponseDto rejectRequest(String id, RequestDecisionDto dto) {
        return processDecision(id, dto, RequestStatus.REJECTED);
    }

    public void softDeleteRequest(String id) {
        ApprovalRequest request = findActiveRequest(id);
        Instant now = Instant.now();
        request.setDeleted(true);
        request.setDeletedAt(now);
        request.setUpdatedAt(now);
        requestRepository.save(request);
    }

    private RequestResponseDto processDecision(String id, RequestDecisionDto dto, RequestStatus targetStatus) {
        ApprovalRequest request = findActiveRequest(id);

        if (request.getStatus() != RequestStatus.PENDING && request.getStatus() != RequestStatus.ESCALATED) {
            throw new BadRequestException("Cannot review request in status: " + request.getStatus());
        }

        User reviewer = userService.getActiveUserEntity(dto.reviewerUserId());
        if (reviewer.getRole() == Role.USER) {
            throw new BadRequestException("Users with role USER cannot approve or reject requests");
        }
        if (reviewer.getId().equals(request.getCreatedBy().getUserId())) {
            throw new BadRequestException("Creator cannot review their own request");
        }

        Instant now = Instant.now();
        RequestStatus previousStatus = request.getStatus();

        ApprovalRequest.DecisionActor actor = new ApprovalRequest.DecisionActor(
                reviewer.getId(), reviewer.getName(), reviewer.getRole().name()
        );

        request.setStatus(targetStatus);
        request.setDecision(new ApprovalRequest.Decision(targetStatus.name(), actor, dto.reason(), now));
        request.setUpdatedAt(now);

        if (request.getSla() != null && now.isAfter(request.getSla().getDueAt()) && !request.getSla().isBreached()) {
            request.getSla().setBreached(true);
            request.getSla().setBreachedAt(now);
        }

        request.getHistory().add(new ApprovalRequest.HistoryEntry(
                targetStatus.name(), previousStatus, targetStatus, actor, dto.reason(), now
        ));

        return toDto(requestRepository.save(request));
    }

    private ApprovalRequest findActiveRequest(String id) {
        return requestRepository.findByIdAndDeletedFalse(id)
                .orElseThrow(() -> new ResourceNotFoundException("ApprovalRequest", "id", id));
    }

    private synchronized String generateNextRequestNo() {
        if (sequenceCounter.get() == 0) {
            long maxExisting = requestRepository.findTopByOrderByRequestNoDesc()
                    .map(ApprovalRequest::getRequestNo)
                    .map(reqNo -> {
                        String[] parts = reqNo.split("-");
                        return parts.length == 3 ? Long.parseLong(parts[2]) : 0L;
                    })
                    .orElse(0L);
            sequenceCounter.set(maxExisting);
        }
        long nextVal = sequenceCounter.incrementAndGet();
        return String.format("REQ-%d-%06d", Year.now().getValue(), nextVal);
    }

    private ApprovalRequest.SlaInfo calculateSla(RequestPriority priority, Instant startTime) {
        long hours = switch (priority) {
            case CRITICAL -> 4;
            case HIGH -> 24;
            case MEDIUM -> 48;
            case LOW -> 72;
        };
        return new ApprovalRequest.SlaInfo(startTime.plus(hours, ChronoUnit.HOURS), false, null);
    }

    private RequestResponseDto toDto(ApprovalRequest request) {
        return new RequestResponseDto(
                request.getId(),
                request.getRequestNo(),
                request.getTitle(),
                request.getDescription(),
                request.getCategory(),
                request.getPriority(),
                request.getStatus(),
                request.getCreatedBy(),
                request.getAssignedReviewer(),
                request.getSubmittedAt(),
                request.getSla(),
                request.getEscalatedAt(),
                request.getDecision(),
                request.getClosedAt(),
                request.isArchived(),
                request.getHistory(),
                request.getCreatedAt(),
                request.getUpdatedAt()
        );
    }
}
