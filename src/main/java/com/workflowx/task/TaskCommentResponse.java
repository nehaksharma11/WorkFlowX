package com.workflowx.task;

import java.time.Instant;

public record TaskCommentResponse(
        Long id,
        Long taskId,
        String authorEmail,
        String content,
        Instant createdAt
) {
    public static TaskCommentResponse from(TaskComment comment, Long taskId) {
        return new TaskCommentResponse(comment.getId(), taskId, comment.getAuthor().getEmail(),
                comment.getContent(), comment.getCreatedAt());
    }
}
