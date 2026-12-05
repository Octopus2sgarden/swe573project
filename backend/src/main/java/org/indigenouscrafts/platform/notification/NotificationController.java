package org.indigenouscrafts.platform.notification;

import java.util.Map;

import org.indigenouscrafts.platform.notification.NotificationService.NotificationList;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The logged-in user's own notifications (V12). Under /api/me, so only for the owner. */
@RestController
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    // Small and cheap: the header calls it on every page for the number on the bell.
    @GetMapping("/api/me/notifications/unread-count")
    public Map<String, Long> unreadCount(@AuthenticationPrincipal Jwt jwt) {
        return Map.of("count", notificationService.unreadCount(Long.valueOf(jwt.getSubject())));
    }

    @GetMapping("/api/me/notifications")
    public NotificationList list(@AuthenticationPrincipal Jwt jwt) {
        return notificationService.list(Long.valueOf(jwt.getSubject()));
    }

    @PostMapping("/api/me/notifications/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markAllRead(@AuthenticationPrincipal Jwt jwt) {
        notificationService.markAllRead(Long.valueOf(jwt.getSubject()));
    }
}
