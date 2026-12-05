package org.indigenouscrafts.platform.report;

import org.indigenouscrafts.platform.activity.ActivityLog;
import org.indigenouscrafts.platform.activity.ActivityLogService;
import java.util.Map;

import org.indigenouscrafts.platform.craft.dto.PageResponse;
import org.indigenouscrafts.platform.report.ReportDtos.ReportRequest;
import org.indigenouscrafts.platform.report.ReportDtos.ReportRow;
import org.indigenouscrafts.platform.report.ReportDtos.ReviewRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Reports (#48). POST /api/crafts/{id}/reports needs a login (any user);
 * everything under /api/admin is for ROLE_ADMIN only (SecurityConfig).
 */
@RestController
public class ReportController {

    private final ReportService reportService;
    private final ActivityLogService activityLog;   // #64

    public ReportController(ReportService reportService, ActivityLogService activityLog) {
        this.reportService = reportService;
        this.activityLog = activityLog;
    }

    @PostMapping("/api/crafts/{id}/reports")
    @ResponseStatus(HttpStatus.CREATED)
    public void report(@PathVariable Long id, @RequestBody ReportRequest request, @AuthenticationPrincipal Jwt jwt) {
        reportService.report(id, Long.valueOf(jwt.getSubject()), request.reason(), request.note());
        activityLog.log(Long.valueOf(jwt.getSubject()), ActivityLog.Action.REPORT_SENT, "CRAFT", id);
    }

    @GetMapping("/api/admin/reports")
    public PageResponse<ReportRow> list(@RequestParam(defaultValue = "OPEN") Report.Status status,
                                        @RequestParam(defaultValue = "0") int page) {
        return reportService.list(status, page);
    }

    // For the number on the admin page's "Reports" tab.
    @GetMapping("/api/admin/reports/open-count")
    public Map<String, Long> openCount() {
        return Map.of("count", reportService.openCount());
    }

    @PostMapping("/api/admin/reports/{id}/dismiss")
    public ReportRow dismiss(@PathVariable Long id, @RequestBody(required = false) ReviewRequest request,
                             @AuthenticationPrincipal Jwt jwt) {
        return reportService.dismiss(id, Long.valueOf(jwt.getSubject()), note(request));
    }

    @PostMapping("/api/admin/reports/{id}/remove-craft")
    public ReportRow removeCraft(@PathVariable Long id, @RequestBody(required = false) ReviewRequest request,
                                 @AuthenticationPrincipal Jwt jwt) {
        return reportService.removeCraft(id, Long.valueOf(jwt.getSubject()), note(request));
    }

    @PostMapping("/api/admin/reports/{id}/suspend-author")
    public ReportRow suspendAuthor(@PathVariable Long id, @RequestBody(required = false) ReviewRequest request,
                                   @AuthenticationPrincipal Jwt jwt) {
        return reportService.suspendAuthor(id, Long.valueOf(jwt.getSubject()), note(request));
    }

    private static String note(ReviewRequest request) {
        return request == null ? null : request.adminNote();
    }
}
