package org.indigenouscrafts.platform.activity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * One thing a user did (#64, NFR-5.1), table {@code activity_log} (V14). Only ids are stored
 * (no @ManyToOne): a log row is written once and read for statistics, it never needs the user object.
 */
@Entity
@Table(name = "activity_log")
public class ActivityLog {

    public enum Action {
        REGISTERED, LOGIN, LOGIN_FAILED,
        CRAFT_CREATED, CRAFT_UPDATED, CRAFT_REMOVED, PHOTO_ADDED,
        COMMENT_ADDED, STORY_ADDED, FAVORITE_ADDED, USER_FOLLOWED, REPORT_SENT
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id")
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Action action;

    @Column(name = "target_type", length = 20)
    private String targetType;

    @Column(name = "target_id")
    private Long targetId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** Required by JPA. */
    protected ActivityLog() {
    }

    public ActivityLog(Long userId, Action action, String targetType, Long targetId) {
        this.userId = userId;
        this.action = action;
        this.targetType = targetType;
        this.targetId = targetId;
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public Action getAction() { return action; }
    public String getTargetType() { return targetType; }
    public Long getTargetId() { return targetId; }
    public Instant getCreatedAt() { return createdAt; }
}
