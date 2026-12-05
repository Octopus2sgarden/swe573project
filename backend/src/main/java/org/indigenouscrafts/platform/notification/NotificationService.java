package org.indigenouscrafts.platform.notification;

import java.time.Instant;
import java.util.List;

import org.indigenouscrafts.platform.user.AppUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * In-app notifications. Other services call {@link #send}; the user reads them under the bell.
 * Kept small on purpose: no e-mail (#61 stays future work), no push, no settings.
 */
@Service
public class NotificationService {

    /** What the header bell and the notifications page get. */
    public record NotificationResponse(Long id, Notification.Type type, String message, Long craftId,
                                       Instant createdAt, boolean read) {
    }

    public record NotificationList(long unread, List<NotificationResponse> items) {
    }

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    /** Runs inside the caller's transaction: if the admin action fails, no notification is left behind. */
    @Transactional
    public void send(AppUser to, Notification.Type type, String message, Long craftId) {
        notificationRepository.save(new Notification(to, type, message, craftId));
    }

    @Transactional(readOnly = true)
    public long unreadCount(Long userId) {
        return notificationRepository.countByUserIdAndReadAtIsNull(userId);
    }

    @Transactional(readOnly = true)
    public NotificationList list(Long userId) {
        List<NotificationResponse> items = notificationRepository.findTop50ByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(n -> new NotificationResponse(n.getId(), n.getType(), n.getMessage(), n.getCraftId(),
                        n.getCreatedAt(), n.getReadAt() != null))
                .toList();
        return new NotificationList(unreadCount(userId), items);
    }

    @Transactional
    public void markAllRead(Long userId) {
        notificationRepository.markAllRead(userId, Instant.now());
    }
}
