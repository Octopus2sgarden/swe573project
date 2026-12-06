package org.indigenouscrafts.platform.report;

import java.time.Instant;

import org.indigenouscrafts.platform.comment.Comment;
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

/**
 * A report about a user or a comment, table {@code user_report} (V15, FR-7.8).
 * Craft reports stay in {@link Report} (craft_report), so that working code did not change.
 * Reasons and statuses are the same as for crafts (Seda, 5 Dec 2026), so the enums of {@link Report} are reused.
 */
@Entity
@Table(name = "user_report")
public class UserReport {

    public enum TargetType { USER, COMMENT }

    /** What the admin decided. COMMENT_REMOVED only for comment reports. */
    public enum Resolution { DISMISSED, COMMENT_REMOVED, USER_SUSPENDED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, length = 10, updatable = false)
    private TargetType targetType;

    // For a comment report: the comment's author. So "suspend" works the same for both kinds.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reported_user_id", nullable = false, updatable = false)
    private AppUser reportedUser;

    // Only for comment reports (CHECK user_report_comment_check in V15).
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "comment_id", updatable = false)
    private Comment comment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reporter_id", nullable = false, updatable = false)
    private AppUser reporter;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Report.Reason reason;

    @Column(columnDefinition = "text")
    private String note;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Report.Status status = Report.Status.OPEN;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    private AppUser reviewedBy;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private Resolution resolution;

    @Column(name = "admin_note", columnDefinition = "text")
    private String adminNote;

    /** Required by JPA. */
    protected UserReport() {
    }

    private UserReport(TargetType targetType, AppUser reportedUser, Comment comment, AppUser reporter,
                       Report.Reason reason, String note) {
        this.targetType = targetType;
        this.reportedUser = reportedUser;
        this.comment = comment;
        this.reporter = reporter;
        this.reason = reason;
        this.note = note;
        this.createdAt = Instant.now();
    }

    /** A report about a person (from their profile page). */
    public static UserReport aboutUser(AppUser reportedUser, AppUser reporter, Report.Reason reason, String note) {
        return new UserReport(TargetType.USER, reportedUser, null, reporter, reason, note);
    }

    /** A report about a comment; the comment's author is the reported user. */
    public static UserReport aboutComment(Comment comment, AppUser reporter, Report.Reason reason, String note) {
        return new UserReport(TargetType.COMMENT, comment.getAuthor(), comment, reporter, reason, note);
    }

    /** Closes the report with the admin's decision. */
    public void close(AppUser admin, Resolution resolution, String adminNote) {
        this.status = Report.Status.CLOSED;
        this.reviewedBy = admin;
        this.reviewedAt = Instant.now();
        this.resolution = resolution;
        this.adminNote = adminNote;
    }

    public boolean isOpen() { return status == Report.Status.OPEN; }

    public Long getId() { return id; }
    public TargetType getTargetType() { return targetType; }
    public AppUser getReportedUser() { return reportedUser; }
    public Comment getComment() { return comment; }
    public AppUser getReporter() { return reporter; }
    public Report.Reason getReason() { return reason; }
    public String getNote() { return note; }
    public Report.Status getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public AppUser getReviewedBy() { return reviewedBy; }
    public Instant getReviewedAt() { return reviewedAt; }
    public Resolution getResolution() { return resolution; }
    public String getAdminNote() { return adminNote; }
}
