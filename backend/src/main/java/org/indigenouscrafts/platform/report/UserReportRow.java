package org.indigenouscrafts.platform.report;

import java.time.Instant;

import org.indigenouscrafts.platform.comment.Comment;

/**
 * One row in the admin list of user and comment reports (V15).
 * For a comment report it also carries the comment text and its craft, so the admin can judge without leaving the page.
 */
public record UserReportRow(Long id, UserReport.TargetType targetType,
                            Long reportedUserId, String reportedUser,
                            Long commentId, String commentBody, boolean commentRemoved, Long craftId, String craftName,
                            String reporter, Report.Reason reason, String reasonLabel, String note,
                            Report.Status status, Instant createdAt,
                            String reviewedBy, Instant reviewedAt, UserReport.Resolution resolution, String adminNote) {

    static UserReportRow from(UserReport r) {
        Comment c = r.getComment();
        return new UserReportRow(r.getId(), r.getTargetType(),
                r.getReportedUser().getId(), r.getReportedUser().getUsername(),
                c == null ? null : c.getId(), c == null ? null : c.getBody(), c != null && c.getDeletedAt() != null,
                c == null ? null : c.getCraft().getId(), c == null ? null : c.getCraft().getName(),
                r.getReporter().getUsername(), r.getReason(), r.getReason().label(), r.getNote(),
                r.getStatus(), r.getCreatedAt(),
                r.getReviewedBy() == null ? null : r.getReviewedBy().getUsername(), r.getReviewedAt(),
                r.getResolution(), r.getAdminNote());
    }
}
