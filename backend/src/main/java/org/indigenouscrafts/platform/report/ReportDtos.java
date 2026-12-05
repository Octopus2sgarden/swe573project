package org.indigenouscrafts.platform.report;

import java.time.Instant;

/** What the report button sends and what the admin "Reports" tab shows. */
public final class ReportDtos {

    private ReportDtos() {
    }

    /** POST /api/crafts/{id}/reports. note is required only for OTHER. */
    public record ReportRequest(Report.Reason reason, String note) {
    }

    /** The admin's decision; the note is optional and is sent to the people involved. */
    public record ReviewRequest(String adminNote) {
    }

    /** One row in the admin list. craftAuthorId lets the admin page link to the author's profile. */
    public record ReportRow(Long id, Long craftId, String craftName, Long craftAuthorId, String craftAuthor,
                            String reporter, Report.Reason reason, String reasonLabel, String note,
                            Report.Status status, Instant createdAt,
                            String reviewedBy, Instant reviewedAt, Report.Resolution resolution, String adminNote) {

        static ReportRow from(Report r) {
            return new ReportRow(r.getId(), r.getCraft().getId(), r.getCraft().getName(),
                    r.getCraft().getCreatedBy().getId(), r.getCraft().getCreatedBy().getUsername(),
                    r.getReporter().getUsername(), r.getReason(), r.getReason().label(), r.getNote(),
                    r.getStatus(), r.getCreatedAt(),
                    r.getReviewedBy() == null ? null : r.getReviewedBy().getUsername(), r.getReviewedAt(),
                    r.getResolution(), r.getAdminNote());
        }
    }
}
