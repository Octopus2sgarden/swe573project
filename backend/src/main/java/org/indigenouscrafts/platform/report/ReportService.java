package org.indigenouscrafts.platform.report;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.indigenouscrafts.platform.craft.Craft;
import org.indigenouscrafts.platform.craft.CraftRepository;
import org.indigenouscrafts.platform.craft.dto.PageResponse;
import org.indigenouscrafts.platform.notification.Notification;
import org.indigenouscrafts.platform.notification.NotificationService;
import org.indigenouscrafts.platform.report.ReportDtos.ReportRow;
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
 * Reports (#48). A logged-in user reports a craft; an admin reviews it with one of three decisions
 * (Seda, 3 Dec 2026): dismiss, remove the craft, or suspend the craft's author.
 * Each decision closes the report and sends in-app notifications to the people involved.
 */
@Service
public class ReportService {

    static final int MAX_NOTE = 1000;
    private static final int PAGE_SIZE = 20;

    private final ReportRepository reportRepository;
    private final CraftRepository craftRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    public ReportService(ReportRepository reportRepository, CraftRepository craftRepository,
                         UserRepository userRepository, NotificationService notificationService) {
        this.reportRepository = reportRepository;
        this.craftRepository = craftRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    // ---- users -----------------------------------------------------------------

    @Transactional
    public void report(Long craftId, Long userId, Report.Reason reason, String note) {
        if (reason == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a reason.");
        }
        String text = note == null ? "" : note.strip();
        if (text.length() > MAX_NOTE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The note can be at most " + MAX_NOTE + " characters.");
        }
        // "Other" alone tells the admin nothing.
        if (reason == Report.Reason.OTHER && text.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please explain the problem in the note.");
        }
        Craft craft = craftRepository.findByIdAndStatus(craftId, Craft.Status.PUBLISHED)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Craft not found."));
        if (craft.isOwnedBy(userId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot report your own craft. You can edit or remove it.");
        }
        // 409 Conflict: the request is fine, but it clashes with what is already there.
        if (reportRepository.existsByCraftIdAndReporterIdAndStatus(craftId, userId, Report.Status.OPEN)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already reported this craft. An admin will review it.");
        }
        reportRepository.save(new Report(craft, userRepository.getReferenceById(userId), reason,
                text.isEmpty() ? null : text));
    }

    // ---- admins ----------------------------------------------------------------

    @Transactional(readOnly = true)
    public PageResponse<ReportRow> list(Report.Status status, int page) {
        // Open: oldest first (first come, first served). Closed: newest decisions first.
        Sort sort = status == Report.Status.OPEN
                ? Sort.by(Sort.Direction.ASC, "createdAt")
                : Sort.by(Sort.Direction.DESC, "reviewedAt");
        return PageResponse.of(reportRepository.findByStatus(status, PageRequest.of(Math.max(page, 0), PAGE_SIZE, sort)),
                ReportRow::from);
    }

    @Transactional(readOnly = true)
    public long openCount() {
        return reportRepository.countByStatus(Report.Status.OPEN);
    }

    /** The report was not justified: the craft stays. Only the reporter hears about it. */
    @Transactional
    public ReportRow dismiss(Long reportId, Long adminId, String adminNote) {
        Report report = openReport(reportId);
        String note = checkedAdminNote(adminNote);
        report.close(userRepository.getReferenceById(adminId), Report.Resolution.DISMISSED, note);
        tellReporter(report, "was reviewed. The craft stays on the site.", note);
        return ReportRow.from(report);
    }

    /**
     * The craft breaks the rules: it is removed (soft delete, an admin can still restore it).
     * Every open report on that craft is closed too, so the admin does not review it again.
     */
    @Transactional
    public ReportRow removeCraft(Long reportId, Long adminId, String adminNote) {
        Report report = openReport(reportId);
        String note = checkedAdminNote(adminNote);
        Craft craft = report.getCraft();
        craft.setStatus(Craft.Status.REMOVED);

        AppUser admin = userRepository.getReferenceById(adminId);
        // This report first, then any other open report on the same craft (other reporters).
        List<Report> toClose = new ArrayList<>(List.of(report));
        for (Report other : reportRepository.findByCraftIdAndStatus(craft.getId(), Report.Status.OPEN)) {
            // Same row = same object in one transaction; Objects.equals is the null-safe id check.
            if (other != report && !Objects.equals(other.getId(), report.getId())) {
                toClose.add(other);
            }
        }
        for (Report r : toClose) {
            r.close(admin, Report.Resolution.CRAFT_REMOVED, note);
            tellReporter(r, "was reviewed. The craft was removed. Thank you for helping.", note);
        }
        // No craft id in the link: the craft page is gone for the author too.
        notificationService.send(craft.getCreatedBy(), Notification.Type.CRAFT_REMOVED,
                withNote("Your craft \"" + craft.getName() + "\" was removed by an admin after a report ("
                        + report.getReason().label().toLowerCase() + ").", note), null);
        return ReportRow.from(report);
    }

    /**
     * The author is suspended: they are logged out and cannot log in (CurrentUserConverter).
     * The craft stays as it is; the admin can also remove it with another decision.
     */
    @Transactional
    public ReportRow suspendAuthor(Long reportId, Long adminId, String adminNote) {
        Report report = openReport(reportId);
        String note = checkedAdminNote(adminNote);
        AppUser author = report.getCraft().getCreatedBy();
        if (author.getId().equals(adminId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot suspend yourself.");
        }
        author.setStatus(UserStatus.SUSPENDED);
        report.close(userRepository.getReferenceById(adminId), Report.Resolution.USER_SUSPENDED, note);
        tellReporter(report, "was reviewed. The author's account was suspended. Thank you for helping.", note);
        // They see this if an admin lets them back in (ACTIVE again).
        notificationService.send(author, Notification.Type.ACCOUNT_SUSPENDED,
                withNote("Your account was suspended by an admin after a report about \"" + report.getCraft().getName() + "\".", note),
                null);
        return ReportRow.from(report);
    }

    private void tellReporter(Report report, String outcome, String note) {
        Craft craft = report.getCraft();
        Long link = craft.getStatus() == Craft.Status.PUBLISHED ? craft.getId() : null;
        notificationService.send(report.getReporter(), Notification.Type.REPORT_REVIEWED,
                withNote("Your report about \"" + craft.getName() + "\" " + outcome, note), link);
    }

    private static String withNote(String message, String note) {
        return note == null ? message : message + " Admin's note: " + note;
    }

    private static String checkedAdminNote(String adminNote) {
        String text = adminNote == null ? "" : adminNote.strip();
        if (text.length() > MAX_NOTE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The note can be at most " + MAX_NOTE + " characters.");
        }
        return text.isEmpty() ? null : text;
    }

    // A closed report cannot be decided twice (e.g. two admins, or a double click).
    private Report openReport(Long reportId) {
        Report report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Report not found."));
        if (!report.isOpen()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This report has already been reviewed.");
        }
        return report;
    }
}
