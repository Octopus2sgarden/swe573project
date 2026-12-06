package org.indigenouscrafts.platform.report;

import java.util.ArrayList;
import java.util.List;

import org.indigenouscrafts.platform.admin.AdminService;
import org.indigenouscrafts.platform.comment.Comment;
import org.indigenouscrafts.platform.comment.CommentRepository;
import org.indigenouscrafts.platform.comment.CommentService;
import org.indigenouscrafts.platform.craft.Craft;
import org.indigenouscrafts.platform.craft.dto.PageResponse;
import org.indigenouscrafts.platform.notification.Notification;
import org.indigenouscrafts.platform.notification.NotificationService;
import org.indigenouscrafts.platform.user.AppUser;
import org.indigenouscrafts.platform.user.UserRepository;
import org.indigenouscrafts.platform.user.UserStatus;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Reporting users and comments (FR-7.8, V15). Seda's decisions (5 Dec 2026): both users and comments can be reported,
 * with the same reasons as crafts; the admin can dismiss the report, remove the comment, or suspend (block) the user.
 * The actions reuse what already exists: blocking is {@link AdminService#setStatus} (the admin "Users" tab),
 * removing a comment is {@link CommentService#remove} (soft delete).
 */
@Service
public class UserReportService {

    private static final int PAGE_SIZE = 20;

    private final UserReportRepository reportRepository;
    private final UserRepository userRepository;
    private final CommentRepository commentRepository;
    private final CommentService commentService;
    private final AdminService adminService;
    private final NotificationService notificationService;

    public UserReportService(UserReportRepository reportRepository, UserRepository userRepository,
                             CommentRepository commentRepository, CommentService commentService,
                             AdminService adminService, NotificationService notificationService) {
        this.reportRepository = reportRepository;
        this.userRepository = userRepository;
        this.commentRepository = commentRepository;
        this.commentService = commentService;
        this.adminService = adminService;
        this.notificationService = notificationService;
    }

    // ---- users -----------------------------------------------------------------

    /** "Report user" on a profile page. Returns the reported user's id (for the activity log). */
    @Transactional
    public Long reportUser(String username, Long reporterId, Report.Reason reason, String note) {
        String text = checkedReport(reason, note);
        AppUser reported = userRepository.findByUsernameIgnoreCase(username == null ? "" : username.strip())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
        if (reported.getId().equals(reporterId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot report yourself.");
        }
        if (reportRepository.existsByTargetTypeAndReportedUserIdAndReporterIdAndStatus(
                UserReport.TargetType.USER, reported.getId(), reporterId, Report.Status.OPEN)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already reported this user. An admin will review it.");
        }
        reportRepository.save(UserReport.aboutUser(reported, userRepository.getReferenceById(reporterId), reason, text));
        return reported.getId();
    }

    /** "Report" next to a comment on a craft page. */
    @Transactional
    public void reportComment(Long commentId, Long reporterId, Report.Reason reason, String note) {
        String text = checkedReport(reason, note);
        // Only visible comments: not removed, and on a craft that is still on the site.
        Comment comment = commentRepository.findById(commentId)
                .filter(c -> c.getDeletedAt() == null && c.getCraft().getStatus() == Craft.Status.PUBLISHED)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Comment not found."));
        if (comment.isWrittenBy(reporterId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot report your own comment. You can delete it.");
        }
        if (reportRepository.existsByCommentIdAndReporterIdAndStatus(commentId, reporterId, Report.Status.OPEN)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already reported this comment. An admin will review it.");
        }
        reportRepository.save(UserReport.aboutComment(comment, userRepository.getReferenceById(reporterId), reason, text));
    }

    // ---- admins ----------------------------------------------------------------

    @Transactional(readOnly = true)
    public PageResponse<UserReportRow> list(Report.Status status, int page) {
        // Same order as craft reports: open ones first come, first served; reviewed ones newest first.
        Sort sort = status == Report.Status.OPEN
                ? Sort.by(Sort.Direction.ASC, "createdAt")
                : Sort.by(Sort.Direction.DESC, "reviewedAt");
        return PageResponse.of(reportRepository.findByStatus(status, PageRequest.of(Math.max(page, 0), PAGE_SIZE, sort)),
                UserReportRow::from);
    }

    @Transactional(readOnly = true)
    public long openCount() {
        return reportRepository.countByStatus(Report.Status.OPEN);
    }

    /** Not justified: nothing changes. Only the reporter hears about it. */
    @Transactional
    public UserReportRow dismiss(Long reportId, Long adminId, String adminNote) {
        UserReport report = openReport(reportId);
        String note = checkedAdminNote(adminNote);
        report.close(userRepository.getReferenceById(adminId), UserReport.Resolution.DISMISSED, note);
        tellReporter(report, "was reviewed. No action was needed.", note);
        return UserReportRow.from(report);
    }

    /**
     * Only for comment reports. The comment is removed with the same soft delete as the "Delete" button,
     * and every open report on that comment is closed, so the admin does not review it twice.
     */
    @Transactional
    public UserReportRow removeComment(Long reportId, Long adminId, String adminNote) {
        UserReport report = openReport(reportId);
        if (report.getTargetType() != UserReport.TargetType.COMMENT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This report is about a user, not a comment.");
        }
        String note = checkedAdminNote(adminNote);
        Comment comment = report.getComment();
        // The author may have deleted it already; then the reports are only closed.
        if (comment.getDeletedAt() == null) {
            commentService.remove(comment.getId(), adminId, true);
        }
        AppUser admin = userRepository.getReferenceById(adminId);
        for (UserReport r : withOthers(report, reportRepository.findByCommentIdAndStatus(comment.getId(), Report.Status.OPEN))) {
            r.close(admin, UserReport.Resolution.COMMENT_REMOVED, note);
            tellReporter(r, "was reviewed. The comment was removed. Thank you for helping.", note);
        }
        notificationService.send(comment.getAuthor(), Notification.Type.COMMENT_REMOVED,
                withNote("Your comment on \"" + comment.getCraft().getName() + "\" was removed by an admin after a report ("
                        + report.getReason().label().toLowerCase() + ").", note),
                craftLink(comment));
        return UserReportRow.from(report);
    }

    /**
     * Suspends (blocks) the reported user with the admin page's own "Block" ({@link AdminService#setStatus}):
     * they are logged out at their next request and cannot log in. Their crafts and comments stay.
     * Every open report about this person is closed.
     */
    @Transactional
    public UserReportRow suspendUser(Long reportId, Long adminId, String adminNote) {
        UserReport report = openReport(reportId);
        String note = checkedAdminNote(adminNote);
        AppUser reported = report.getReportedUser();
        // Also refuses to block yourself ("You cannot block yourself.").
        adminService.setStatus(adminId, reported.getId(), UserStatus.SUSPENDED);

        AppUser admin = userRepository.getReferenceById(adminId);
        for (UserReport r : withOthers(report, reportRepository.findByReportedUserIdAndStatus(reported.getId(), Report.Status.OPEN))) {
            r.close(admin, UserReport.Resolution.USER_SUSPENDED, note);
            tellReporter(r, "was reviewed. The user's account was suspended. Thank you for helping.", note);
        }
        // They see this if an admin lets them back in (Unblock on the Users tab).
        notificationService.send(reported, Notification.Type.ACCOUNT_SUSPENDED,
                withNote("Your account was suspended by an admin after a report ("
                        + report.getReason().label().toLowerCase() + ").", note), null);
        return UserReportRow.from(report);
    }

    // ---- helpers ---------------------------------------------------------------

    // The same rules as craft reports (ReportService.report).
    private static String checkedReport(Report.Reason reason, String note) {
        if (reason == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a reason.");
        }
        String text = note == null ? "" : note.strip();
        if (text.length() > ReportService.MAX_NOTE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "The note can be at most " + ReportService.MAX_NOTE + " characters.");
        }
        if (reason == Report.Reason.OTHER && text.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please explain the problem in the note.");
        }
        return text.isEmpty() ? null : text;
    }

    private static String checkedAdminNote(String adminNote) {
        String text = adminNote == null ? "" : adminNote.strip();
        if (text.length() > ReportService.MAX_NOTE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "The note can be at most " + ReportService.MAX_NOTE + " characters.");
        }
        return text.isEmpty() ? null : text;
    }

    // This report first, then the other open ones (same object or same id = same report).
    private static List<UserReport> withOthers(UserReport report, List<UserReport> open) {
        List<UserReport> all = new ArrayList<>(List.of(report));
        for (UserReport other : open) {
            if (other != report && (other.getId() == null || !other.getId().equals(report.getId()))) {
                all.add(other);
            }
        }
        return all;
    }

    private void tellReporter(UserReport report, String outcome, String note) {
        String about = report.getTargetType() == UserReport.TargetType.USER
                ? "Your report about the user \"" + report.getReportedUser().getUsername() + "\" "
                : "Your report about a comment by \"" + report.getReportedUser().getUsername() + "\" on \""
                        + report.getComment().getCraft().getName() + "\" ";
        notificationService.send(report.getReporter(), Notification.Type.REPORT_REVIEWED,
                withNote(about + outcome, note),
                report.getComment() == null ? null : craftLink(report.getComment()));
    }

    // Link to the craft page only while the craft is on the site.
    private static Long craftLink(Comment comment) {
        Craft craft = comment.getCraft();
        return craft.getStatus() == Craft.Status.PUBLISHED ? craft.getId() : null;
    }

    private static String withNote(String message, String note) {
        return note == null ? message : message + " Admin's note: " + note;
    }

    // A closed report cannot be decided twice (e.g. two admins, or a double click).
    private UserReport openReport(Long reportId) {
        UserReport report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Report not found."));
        if (!report.isOpen()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This report has already been reviewed.");
        }
        return report;
    }
}
