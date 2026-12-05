package org.indigenouscrafts.platform.report;

import java.time.Instant;

import org.indigenouscrafts.platform.craft.Craft;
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

/** A user's report about a craft, table {@code craft_report} (V12, #48). OPEN until an admin closes it. */
@Entity
@Table(name = "craft_report")
public class Report {

    /** Why the craft was reported. CULTURAL: e.g. sacred or restricted knowledge shared without consent. */
    public enum Reason {
        INACCURATE("Wrong or misleading information"),
        CULTURAL("Culturally disrespectful or sacred knowledge"),
        INAPPROPRIATE("Offensive or inappropriate"),
        COPYRIGHT("Copied text or photos without permission"),
        SPAM("Spam or advertising"),
        OTHER("Other");

        private final String label;

        Reason(String label) { this.label = label; }

        public String label() { return label; }
    }

    public enum Status { OPEN, CLOSED }

    /** What the admin decided. Stored, so the report history shows it later. */
    public enum Resolution { DISMISSED, CRAFT_REMOVED, USER_SUSPENDED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "craft_id", nullable = false, updatable = false)
    private Craft craft;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reporter_id", nullable = false, updatable = false)
    private AppUser reporter;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Reason reason;

    @Column(columnDefinition = "text")
    private String note;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Status status = Status.OPEN;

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
    protected Report() {
    }

    public Report(Craft craft, AppUser reporter, Reason reason, String note) {
        this.craft = craft;
        this.reporter = reporter;
        this.reason = reason;
        this.note = note;
        this.createdAt = Instant.now();
    }

    /** Closes the report with the admin's decision. */
    public void close(AppUser admin, Resolution resolution, String adminNote) {
        this.status = Status.CLOSED;
        this.reviewedBy = admin;
        this.reviewedAt = Instant.now();
        this.resolution = resolution;
        this.adminNote = adminNote;
    }

    public boolean isOpen() { return status == Status.OPEN; }

    public Long getId() { return id; }
    public Craft getCraft() { return craft; }
    public AppUser getReporter() { return reporter; }
    public Reason getReason() { return reason; }
    public String getNote() { return note; }
    public Status getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public AppUser getReviewedBy() { return reviewedBy; }
    public Instant getReviewedAt() { return reviewedAt; }
    public Resolution getResolution() { return resolution; }
    public String getAdminNote() { return adminNote; }
}
