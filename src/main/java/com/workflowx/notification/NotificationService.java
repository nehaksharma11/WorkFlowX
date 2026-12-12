package com.workflowx.notification;

import com.workflowx.auth.UserAccount;
import com.workflowx.auth.UserAccountRepository;
import com.workflowx.common.exception.ResourceNotFoundException;
import com.workflowx.employee.Employee;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class NotificationService {
    private final NotificationRepository notifications;
    private final UserAccountRepository users;

    public NotificationService(NotificationRepository notifications, UserAccountRepository users) {
        this.notifications = notifications;
        this.users = users;
    }

    @Transactional
    public void notifyUser(UserAccount recipient, String title, String message,
                           String entityType, Long entityId) {
        notifications.save(new Notification(recipient, title, message, entityType, entityId));
    }

    @Transactional
    public void notifyEmployee(Employee recipient, String title, String message,
                               String entityType, Long entityId) {
        users.findByEmployee_Id(recipient.getId()).ifPresent(account ->
                notifyUser(account, title, message, entityType, entityId));
    }

    @Transactional(readOnly = true)
    public Page<NotificationResponse> findMine(String email, Pageable pageable) {
        UserAccount recipient = getUser(email);
        return notifications.findAllByRecipientIdOrderByCreatedAtDesc(recipient.getId(), pageable)
                .map(NotificationResponse::from);
    }

    @Transactional
    public NotificationResponse markRead(String email, Long notificationId) {
        UserAccount recipient = getUser(email);
        Notification notification = notifications.findByIdForUpdate(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Notification not found: " + notificationId));
        if (!notification.getRecipient().getId().equals(recipient.getId())) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "You are not authorized to update this notification");
        }
        notification.markRead();
        return NotificationResponse.from(notification);
    }

    @Transactional
    public int markAllRead(String email) {
        UserAccount recipient = getUser(email);
        return notifications.markAllRead(recipient.getId(), Instant.now());
    }

    private UserAccount getUser(String email) {
        return users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));
    }
}
