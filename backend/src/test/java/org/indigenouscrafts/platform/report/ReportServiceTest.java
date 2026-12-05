package org.indigenouscrafts.platform.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.indigenouscrafts.platform.craft.Craft;
import org.indigenouscrafts.platform.craft.CraftRepository;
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
class ReportServiceTest {

    @Mock private ReportRepository reportRepository;
    @Mock private CraftRepository craftRepository;
    @Mock private UserRepository userRepository;
    @Mock private NotificationService notificationService;
    @InjectMocks private ReportService reportService;

    private final AppUser seda = user(42L, "seda");    // added the craft
    private final AppUser ayse = user(43L, "ayse");    // reports it
    private final AppUser mert = user(44L, "mert");    // reports it too
    private final AppUser admin = user(1L, "admin");
    private final Craft ebru = craft(7L, seda);

    // ---- reporting ----

    @Test
    void report_savesAnOpenReport() {
        when(craftRepository.findByIdAndStatus(7L, Craft.Status.PUBLISHED)).thenReturn(Optional.of(ebru));
        when(userRepository.getReferenceById(43L)).thenReturn(ayse);

        reportService.report(7L, 43L, Report.Reason.INACCURATE, "  The dates are wrong.  ");

        verify(reportRepository).save(org.mockito.ArgumentMatchers.argThat(r ->
                r.isOpen() && r.getReason() == Report.Reason.INACCURATE && "The dates are wrong.".equals(r.getNote())));
    }

    @Test
    void report_ownCraft_isRejected() {
        when(craftRepository.findByIdAndStatus(7L, Craft.Status.PUBLISHED)).thenReturn(Optional.of(ebru));

        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> reportService.report(7L, 42L, Report.Reason.SPAM, null)).getStatusCode());
        verify(reportRepository, never()).save(any());
    }

    @Test
    void report_twiceWhileOpen_isConflict() {
        when(craftRepository.findByIdAndStatus(7L, Craft.Status.PUBLISHED)).thenReturn(Optional.of(ebru));
        when(reportRepository.existsByCraftIdAndReporterIdAndStatus(7L, 43L, Report.Status.OPEN)).thenReturn(true);

        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> reportService.report(7L, 43L, Report.Reason.SPAM, null)).getStatusCode());
    }

    @Test
    void report_otherWithoutNote_isRejected_beforeAnyLookup() {
        assertThrows(ResponseStatusException.class, () -> reportService.report(7L, 43L, Report.Reason.OTHER, "  "));
        assertThrows(ResponseStatusException.class, () -> reportService.report(7L, 43L, null, "x"));
        verify(craftRepository, never()).findByIdAndStatus(any(), any());
    }

    // ---- admin decisions ----

    @Test
    void dismiss_closesReport_keepsCraft_andTellsOnlyTheReporter() {
        Report report = report(5L, ayse);
        when(reportRepository.findById(5L)).thenReturn(Optional.of(report));
        when(userRepository.getReferenceById(1L)).thenReturn(admin);

        reportService.dismiss(5L, 1L, "  ");

        assertFalse(report.isOpen());
        assertEquals(Report.Resolution.DISMISSED, report.getResolution());
        assertNull(report.getAdminNote());
        assertEquals(Craft.Status.PUBLISHED, ebru.getStatus());
        verify(notificationService).send(eq(ayse), eq(Notification.Type.REPORT_REVIEWED), anyString(), eq(7L));
        verify(notificationService, never()).send(eq(seda), any(), anyString(), any());
    }

    @Test
    void removeCraft_removesIt_closesAllOpenReports_andNotifiesEveryone() {
        Report first = report(5L, ayse);
        Report second = report(6L, mert);
        when(reportRepository.findById(5L)).thenReturn(Optional.of(first));
        when(userRepository.getReferenceById(1L)).thenReturn(admin);
        when(reportRepository.findByCraftIdAndStatus(7L, Report.Status.OPEN)).thenReturn(List.of(first, second));

        reportService.removeCraft(5L, 1L, "Photos are copied.");

        assertEquals(Craft.Status.REMOVED, ebru.getStatus());
        assertEquals(Report.Resolution.CRAFT_REMOVED, first.getResolution());
        assertEquals(Report.Resolution.CRAFT_REMOVED, second.getResolution());
        // the author: no link (the craft page is gone), the admin's note is included
        verify(notificationService).send(eq(seda), eq(Notification.Type.CRAFT_REMOVED), contains("Photos are copied."), isNull());
        verify(notificationService).send(eq(ayse), eq(Notification.Type.REPORT_REVIEWED), anyString(), isNull());
        verify(notificationService).send(eq(mert), eq(Notification.Type.REPORT_REVIEWED), anyString(), isNull());
    }

    @Test
    void suspendAuthor_blocksTheAuthor_craftStays() {
        Report report = report(5L, ayse);
        when(reportRepository.findById(5L)).thenReturn(Optional.of(report));
        when(userRepository.getReferenceById(1L)).thenReturn(admin);

        reportService.suspendAuthor(5L, 1L, null);

        assertEquals(UserStatus.SUSPENDED, seda.getStatus());
        assertEquals(Craft.Status.PUBLISHED, ebru.getStatus());
        assertEquals(Report.Resolution.USER_SUSPENDED, report.getResolution());
        verify(notificationService).send(eq(seda), eq(Notification.Type.ACCOUNT_SUSPENDED), anyString(), isNull());
    }

    @Test
    void decidingAClosedReportAgain_isConflict() {
        Report report = report(5L, ayse);
        report.close(admin, Report.Resolution.DISMISSED, null);
        when(reportRepository.findById(5L)).thenReturn(Optional.of(report));

        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> reportService.removeCraft(5L, 1L, null)).getStatusCode());
        assertEquals(Craft.Status.PUBLISHED, ebru.getStatus());
        assertTrue(report.getResolution() == Report.Resolution.DISMISSED);
    }

    // ---- helpers ----

    private Report report(Long id, AppUser reporter) {
        Report r = new Report(ebru, reporter, Report.Reason.COPYRIGHT, null);
        ReflectionTestUtils.setField(r, "id", id);
        return r;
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
