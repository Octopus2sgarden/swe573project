package org.indigenouscrafts.platform.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.indigenouscrafts.platform.admin.AdminService;
import org.indigenouscrafts.platform.comment.Comment;
import org.indigenouscrafts.platform.comment.CommentRepository;
import org.indigenouscrafts.platform.comment.CommentService;
import org.indigenouscrafts.platform.craft.Craft;
import org.indigenouscrafts.platform.notification.Notification;
import org.indigenouscrafts.platform.notification.NotificationService;
import org.indigenouscrafts.platform.user.AppUser;
import org.indigenouscrafts.platform.user.UserRepository;
import org.indigenouscrafts.platform.user.UserStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class UserReportServiceTest {

    @Mock private UserReportRepository reportRepository;
    @Mock private UserRepository userRepository;
    @Mock private CommentRepository commentRepository;
    @Mock private CommentService commentService;
    @Mock private AdminService adminService;
    @Mock private NotificationService notificationService;
    @InjectMocks private UserReportService reportService;

    private final AppUser seda = user(42L, "seda");    // wrote the comment / is reported
    private final AppUser ayse = user(43L, "ayse");    // reports
    private final AppUser mert = user(44L, "mert");    // reports too
    private final AppUser admin = user(1L, "admin");
    private final Craft ebru = craft(7L, ayse);
    private final Comment rude = comment(9L, ebru, seda);

    // ---- reporting a user ----

    @Test
    void reportUser_savesAnOpenUserReport() {
        when(userRepository.findByUsernameIgnoreCase("seda")).thenReturn(Optional.of(seda));
        when(userRepository.getReferenceById(43L)).thenReturn(ayse);

        Long reportedId = reportService.reportUser(" seda ", 43L, Report.Reason.SPAM, "  Posts ads everywhere.  ");

        assertEquals(42L, reportedId);
        verify(reportRepository).save(argThat(r -> r.isOpen() && r.getTargetType() == UserReport.TargetType.USER
                && r.getReportedUser() == seda && r.getComment() == null && "Posts ads everywhere.".equals(r.getNote())));
    }

    @Test
    void reportUser_yourself_isRejected() {
        when(userRepository.findByUsernameIgnoreCase("ayse")).thenReturn(Optional.of(ayse));

        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> reportService.reportUser("ayse", 43L, Report.Reason.SPAM, null)).getStatusCode());
        verify(reportRepository, never()).save(any());
    }

    @Test
    void reportUser_twiceWhileOpen_isConflict_andOtherNeedsANote() {
        when(userRepository.findByUsernameIgnoreCase("seda")).thenReturn(Optional.of(seda));
        when(reportRepository.existsByTargetTypeAndReportedUserIdAndReporterIdAndStatus(
                UserReport.TargetType.USER, 42L, 43L, Report.Status.OPEN)).thenReturn(true);

        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> reportService.reportUser("seda", 43L, Report.Reason.SPAM, null)).getStatusCode());
        // "Other" without a note is refused before any lookup, as for crafts
        assertThrows(ResponseStatusException.class, () -> reportService.reportUser("seda", 43L, Report.Reason.OTHER, " "));
    }

    // ---- reporting a comment ----

    @Test
    void reportComment_savesReport_aboutTheCommentsAuthor() {
        when(commentRepository.findById(9L)).thenReturn(Optional.of(rude));
        when(userRepository.getReferenceById(43L)).thenReturn(ayse);

        reportService.reportComment(9L, 43L, Report.Reason.INAPPROPRIATE, null);

        verify(reportRepository).save(argThat(r -> r.getTargetType() == UserReport.TargetType.COMMENT
                && r.getComment() == rude && r.getReportedUser() == seda && r.getNote() == null));
    }

    @Test
    void reportComment_ownOrRemoved_isRejected() {
        when(commentRepository.findById(9L)).thenReturn(Optional.of(rude));
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> reportService.reportComment(9L, 42L, Report.Reason.SPAM, null)).getStatusCode());

        rude.markDeleted();
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> reportService.reportComment(9L, 43L, Report.Reason.SPAM, null)).getStatusCode());
        verify(reportRepository, never()).save(any());
    }

    // ---- admin decisions ----

    @Test
    void dismiss_closesReport_andTellsOnlyTheReporter() {
        UserReport report = commentReport(5L, ayse);
        when(reportRepository.findById(5L)).thenReturn(Optional.of(report));
        when(userRepository.getReferenceById(1L)).thenReturn(admin);

        reportService.dismiss(5L, 1L, null);

        assertFalse(report.isOpen());
        assertEquals(UserReport.Resolution.DISMISSED, report.getResolution());
        verify(commentService, never()).remove(anyLong(), anyLong(), anyBoolean());
        verify(notificationService).send(eq(ayse), eq(Notification.Type.REPORT_REVIEWED), anyString(), eq(7L));
        verify(notificationService, never()).send(eq(seda), any(), anyString(), any());
    }

    @Test
    void removeComment_usesTheNormalDelete_closesAllReportsOnIt_andNotifiesEveryone() {
        UserReport first = commentReport(5L, ayse);
        UserReport second = commentReport(6L, mert);
        when(reportRepository.findById(5L)).thenReturn(Optional.of(first));
        when(userRepository.getReferenceById(1L)).thenReturn(admin);
        when(reportRepository.findByCommentIdAndStatus(9L, Report.Status.OPEN)).thenReturn(List.of(first, second));

        reportService.removeComment(5L, 1L, "Insults are not allowed.");

        verify(commentService).remove(9L, 1L, true);
        assertEquals(UserReport.Resolution.COMMENT_REMOVED, first.getResolution());
        assertEquals(UserReport.Resolution.COMMENT_REMOVED, second.getResolution());
        verify(notificationService).send(eq(seda), eq(Notification.Type.COMMENT_REMOVED), contains("Insults are not allowed."), eq(7L));
        verify(notificationService).send(eq(ayse), eq(Notification.Type.REPORT_REVIEWED), anyString(), eq(7L));
        verify(notificationService).send(eq(mert), eq(Notification.Type.REPORT_REVIEWED), anyString(), eq(7L));
    }

    @Test
    void removeComment_onAUserReport_isRejected() {
        UserReport report = UserReport.aboutUser(seda, ayse, Report.Reason.SPAM, null);
        when(reportRepository.findById(5L)).thenReturn(Optional.of(report));

        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> reportService.removeComment(5L, 1L, null)).getStatusCode());
        assertEquals(Report.Status.OPEN, report.getStatus());
    }

    @Test
    void suspendUser_blocksWithTheAdminPagesBlock_andClosesAllReportsAboutThem() {
        UserReport userReport = UserReport.aboutUser(seda, ayse, Report.Reason.SPAM, null);
        UserReport commentReport = commentReport(6L, mert);
        ReflectionTestUtils.setField(userReport, "id", 5L);
        when(reportRepository.findById(5L)).thenReturn(Optional.of(userReport));
        when(userRepository.getReferenceById(1L)).thenReturn(admin);
        when(reportRepository.findByReportedUserIdAndStatus(42L, Report.Status.OPEN)).thenReturn(List.of(userReport, commentReport));

        reportService.suspendUser(5L, 1L, null);

        verify(adminService).setStatus(1L, 42L, UserStatus.SUSPENDED);
        assertEquals(UserReport.Resolution.USER_SUSPENDED, userReport.getResolution());
        assertEquals(UserReport.Resolution.USER_SUSPENDED, commentReport.getResolution());
        verify(notificationService).send(eq(seda), eq(Notification.Type.ACCOUNT_SUSPENDED), anyString(), isNull());
        verify(notificationService).send(eq(ayse), eq(Notification.Type.REPORT_REVIEWED), anyString(), isNull());
    }

    @Test
    void suspendUser_yourself_isRefusedByTheBlock_andTheReportStaysOpen() {
        UserReport report = UserReport.aboutUser(admin, ayse, Report.Reason.SPAM, null);
        when(reportRepository.findById(5L)).thenReturn(Optional.of(report));
        doThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot block yourself."))
                .when(adminService).setStatus(1L, 1L, UserStatus.SUSPENDED);

        assertThrows(ResponseStatusException.class, () -> reportService.suspendUser(5L, 1L, null));
        assertEquals(Report.Status.OPEN, report.getStatus());
    }

    @Test
    void decidingAClosedReportAgain_isConflict() {
        UserReport report = commentReport(5L, ayse);
        report.close(admin, UserReport.Resolution.DISMISSED, null);
        when(reportRepository.findById(5L)).thenReturn(Optional.of(report));

        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> reportService.suspendUser(5L, 1L, null)).getStatusCode());
        verify(adminService, never()).setStatus(anyLong(), anyLong(), any());
    }

    // ---- helpers ----

    private UserReport commentReport(Long id, AppUser reporter) {
        UserReport r = UserReport.aboutComment(rude, reporter, Report.Reason.INAPPROPRIATE, null);
        ReflectionTestUtils.setField(r, "id", id);
        return r;
    }

    private static Comment comment(Long id, Craft craft, AppUser author) {
        Comment c = new Comment(craft, author, "You know nothing about ebru.");
        ReflectionTestUtils.setField(c, "id", id);
        return c;
    }

    private static Craft craft(Long id, AppUser owner) {
        Craft c = new Craft(owner, "Ebru", "Marbling.");
        ReflectionTestUtils.setField(c, "id", id);
        return c;
    }

    private static AppUser user(Long id, String name) {
        AppUser u = AppUser.local(name, name + "@example.com", "hash");
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }
}
