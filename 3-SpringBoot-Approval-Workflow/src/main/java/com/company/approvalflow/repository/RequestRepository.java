package com.company.approvalflow.repository;

import com.company.approvalflow.enums.RequestStatus;
import com.company.approvalflow.model.ApprovalRequest;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RequestRepository extends MongoRepository<ApprovalRequest, String> {

    List<ApprovalRequest> findByDeletedFalseOrderByCreatedAtDesc();

    Optional<ApprovalRequest> findByIdAndDeletedFalse(String id);

    Optional<ApprovalRequest> findByRequestNo(String requestNo);

    List<ApprovalRequest> findByCreatedByUserIdAndDeletedFalse(String userId);

    List<ApprovalRequest> findByAssignedReviewerUserIdAndStatusAndDeletedFalse(String reviewerId, RequestStatus status);

    Optional<ApprovalRequest> findTopByOrderByRequestNoDesc();
}
