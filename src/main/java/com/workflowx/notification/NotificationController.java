package com.workflowx.notification;

import jakarta.validation.constraints.Positive;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
    private final NotificationService notifications;

    public NotificationController(NotificationService notifications) {
        this.notifications = notifications;
    }

    @GetMapping
    public Page<NotificationResponse> findMine(
            Authentication authentication,
            @PageableDefault(size = 20) Pageable pageable) {
        return notifications.findMine(authentication.getName(), pageable);
    }

    @PatchMapping("/{id}/read")
    public NotificationResponse markRead(Authentication authentication,
                                         @PathVariable @Positive Long id) {
        return notifications.markRead(authentication.getName(), id);
    }

    @PatchMapping("/read-all")
    public ResponseEntity<Void> markAllRead(Authentication authentication) {
        notifications.markAllRead(authentication.getName());
        return ResponseEntity.noContent().build();
    }
}
