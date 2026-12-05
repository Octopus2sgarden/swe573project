package org.indigenouscrafts.platform.activity;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.PlatformTransactionManager;

@ExtendWith(MockitoExtension.class)
class ActivityLogServiceTest {

    @Mock private ActivityLogRepository repository;
    @Mock private PlatformTransactionManager transactionManager;   // a mock: no real database
    private ActivityLogService service;

    @BeforeEach
    void setUp() {
        service = new ActivityLogService(repository, transactionManager);
    }

    @Test
    void log_savesOneRow() {
        service.log(42L, ActivityLog.Action.CRAFT_CREATED, "CRAFT", 7L);

        ArgumentCaptor<ActivityLog> row = ArgumentCaptor.forClass(ActivityLog.class);
        verify(repository).save(row.capture());
        assertEquals(42L, row.getValue().getUserId());
        assertEquals(ActivityLog.Action.CRAFT_CREATED, row.getValue().getAction());
        assertEquals(7L, row.getValue().getTargetId());
    }

    @Test
    void log_whenTheDatabaseFails_doesNotBreakTheUsersAction() {
        when(repository.save(any())).thenThrow(new DataIntegrityViolationException("db down"));

        assertDoesNotThrow(() -> service.log(42L, ActivityLog.Action.LOGIN, "USER", 42L));
    }
}
