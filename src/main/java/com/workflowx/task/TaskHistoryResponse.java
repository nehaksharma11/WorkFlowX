package com.workflowx.task;

import java.time.Instant;

public record TaskHistoryResponse(
        Long id,
        String actorEmail,
        TaskStatus fromStatus,
        TaskStatus toStatus,
        Instant changedAt
) {
    public static TaskHistoryResponse from(TaskHistory history) {
        return new TaskHistoryResponse(history.getId(), history.getActor().getEmail(),
                history.getFromStatus(), history.getToStatus(), history.getChangedAt());
    }
}
