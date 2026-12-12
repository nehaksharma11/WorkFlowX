package com.workflowx.notification;

import java.time.Instant;

public record NotificationResponse(
        Long id,
        String title,
        String message,
        String entityType,
        Long entityId,
        Instant createdAt,
        Instant readAt,
        boolean read
) {
    public static NotificationResponse from(Notification notification) {
        return new NotificationResponse(notification.getId(), notification.getTitle(),
                notification.getMessage(), notification.getEntityType(), notification.getEntityId(),
                notification.getCreatedAt(), notification.getReadAt(),
                notification.getReadAt() != null);
    }
}
