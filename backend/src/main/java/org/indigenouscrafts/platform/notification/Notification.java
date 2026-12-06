package org.indigenouscrafts.platform.notification;

import java.time.Instant;

import org.indigenouscrafts.platform.user.AppUser;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** An in-app message to one user, table {@code notification} (V12). Shown under the bell in the header. */
@Entity
@Table(name = "notification")
public class Notification {

    // NEW_CRAFT: someone you follow added a craft (#59, V13). COMMENT_REMOVED: an admin removed your comment after a report (V15).
    public enum Type { CRAFT_REMOVED, ACCOUNT_SUSPENDED, REPORT_REVIEWED, NEW_CRAFT, COMMENT_REMOVED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    private AppUser user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Type type;

    @Column(nullable = false, columnDefinition = "text")
    private String message;

    // Only the id: the page links to the craft; the craft itself is not needed here.
    @Column(name = "craft_id")
    private Long craftId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "read_at")
    private Instant readAt;

    /** Required by JPA. */
    protected Notification() {
    }

    public Notification(AppUser user, Type type, String message, Long craftId) {
        this.user = user;
        this.type = type;
        this.message = message;
        this.craftId = craftId;
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public AppUser getUser() { return user; }
    public Type getType() { return type; }
    public String getMessage() { return message; }
    public Long getCraftId() { return craftId; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getReadAt() { return readAt; }
}
