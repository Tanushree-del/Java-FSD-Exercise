package com.example.approval_workflow_jwt.model.enums;

/** requests.history[].action - what happened to the request. */
public enum HistoryAction {
    CREATED,
    SUBMITTED,
    ASSIGNED,
    APPROVED,
    REJECTED,
    ESCALATED,
    CLOSED,
    ARCHIVED,
    DELETED
}
