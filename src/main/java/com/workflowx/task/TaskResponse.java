package com.workflowx.task;

import java.time.Instant;
import java.time.LocalDate;

public record TaskResponse(
        Long id,
        String title,
        String description,
        TaskPriority priority,
        TaskStatus status,
        LocalDate dueDate,
        Long creatorId,
        String creatorEmail,
        Long assigneeId,
        String assigneeName,
        Instant createdAt,
        Instant updatedAt
) {
    public static TaskResponse from(Task task) {
        return new TaskResponse(
                task.getId(),
                task.getTitle(),
                task.getDescription(),
                task.getPriority(),
                task.getStatus(),
                task.getDueDate(),
                task.getCreator().getId(),
                task.getCreator().getEmail(),
                task.getAssignee().getId(),
                task.getAssignee().getFirstName() + " " + task.getAssignee().getLastName(),
                task.getCreatedAt(),
                task.getUpdatedAt()
        );
    }
}
