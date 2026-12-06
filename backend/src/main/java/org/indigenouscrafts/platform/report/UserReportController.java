package org.indigenouscrafts.platform.report;

import java.util.Map;

import org.indigenouscrafts.platform.activity.ActivityLog;
import org.indigenouscrafts.platform.activity.ActivityLogService;
import org.indigenouscrafts.platform.craft.dto.PageResponse;
import org.indigenouscrafts.platform.report.ReportDtos.ReportRequest;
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
 * Reporting users and comments (FR-7.8, V15). The two POST endpoints need a login (SecurityConfig: any other
 * request is authenticated); everything under /api/admin is for ROLE_ADMIN only.
 * The request body is the same as for craft reports: {"reason": "SPAM", "note": "..."}.
 */
@RestController
public class UserReportController {

    private final UserReportService reportService;
    private final ActivityLogService activityLog;   // #64

    public UserReportController(UserReportService reportService, ActivityLogService activityLog) {
        this.reportService = reportService;
        this.activityLog = activityLog;
    }

    @PostMapping("/api/users/{username}/reports")
    @ResponseStatus(HttpStatus.CREATED)
    public void reportUser(@PathVariable String username, @RequestBody ReportRequest request, @AuthenticationPrincipal Jwt jwt) {
        Long reportedId = reportService.reportUser(username, Long.valueOf(jwt.getSubject()), request.reason(), request.note());
        activityLog.log(Long.valueOf(jwt.getSubject()), ActivityLog.Action.REPORT_SENT, "USER", reportedId);
    }

    @PostMapping("/api/comments/{id}/reports")
    @ResponseStatus(HttpStatus.CREATED)
    public void reportComment(@PathVariable Long id, @RequestBody ReportRequest request, @AuthenticationPrincipal Jwt jwt) {
        reportService.reportComment(id, Long.valueOf(jwt.getSubject()), request.reason(), request.note());
        activityLog.log(Long.valueOf(jwt.getSubject()), ActivityLog.Action.REPORT_SENT, "COMMENT", id);
    }

    @GetMapping("/api/admin/user-reports")
    public PageResponse<UserReportRow> list(@RequestParam(defaultValue = "OPEN") Report.Status status,
                                            @RequestParam(defaultValue = "0") int page) {
        return reportService.list(status, page);
    }

    // For the number on the admin page's "Reports" tab (added to the craft reports' count there).
    @GetMapping("/api/admin/user-reports/open-count")
    public Map<String, Long> openCount() {
        return Map.of("count", reportService.openCount());
    }

    @PostMapping("/api/admin/user-reports/{id}/dismiss")
    public UserReportRow dismiss(@PathVariable Long id, @RequestBody(required = false) ReviewRequest request,
                                 @AuthenticationPrincipal Jwt jwt) {
        return reportService.dismiss(id, Long.valueOf(jwt.getSubject()), note(request));
    }

    @PostMapping("/api/admin/user-reports/{id}/remove-comment")
    public UserReportRow removeComment(@PathVariable Long id, @RequestBody(required = false) ReviewRequest request,
                                       @AuthenticationPrincipal Jwt jwt) {
        return reportService.removeComment(id, Long.valueOf(jwt.getSubject()), note(request));
    }

    @PostMapping("/api/admin/user-reports/{id}/suspend-user")
    public UserReportRow suspendUser(@PathVariable Long id, @RequestBody(required = false) ReviewRequest request,
                                     @AuthenticationPrincipal Jwt jwt) {
        return reportService.suspendUser(id, Long.valueOf(jwt.getSubject()), note(request));
    }

    private static String note(ReviewRequest request) {
        return request == null ? null : request.adminNote();
    }
}
