package com.workflowx.leave;

import java.time.Instant;

public record ApprovalHistoryResponse(
        Long id,
        String actorEmail,
        LeaveStatus decision,
        String comment,
        Instant createdAt
) {
    public static ApprovalHistoryResponse from(ApprovalHistory history) {
        return new ApprovalHistoryResponse(history.getId(), history.getActor().getEmail(),
                history.getDecision(), history.getComment(), history.getCreatedAt());
    }
}
