package org.indigenouscrafts.platform.activity;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Writes the activity log (#64, NFR-5.1). Two rules:
 * <ul>
 *   <li>Its own transaction (REQUIRES_NEW): the row is kept even when the caller's work fails
 *       (a failed login is worth logging), and it also works inside a read-only transaction.</li>
 *   <li>Logging never breaks the user's action: if writing the row fails, we write a warning to
 *       the server log and carry on.</li>
 * </ul>
 * Why TransactionTemplate and not @Transactional: with @Transactional, a failed save marks the
 * transaction "rollback only" and Spring throws an exception at commit, even if we caught the
 * first one. Here the try/catch is outside the transaction, so nothing can escape.
 */
@Service
public class ActivityLogService {

    private static final Logger log = LoggerFactory.getLogger(ActivityLogService.class);

    private final ActivityLogRepository activityRepository;
    private final TransactionTemplate newTransaction;

    public ActivityLogService(ActivityLogRepository activityRepository, PlatformTransactionManager transactionManager) {
        this.activityRepository = activityRepository;
        this.newTransaction = new TransactionTemplate(transactionManager);
        this.newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public void log(Long userId, ActivityLog.Action action, String targetType, Long targetId) {
        try {
            newTransaction.executeWithoutResult(status ->
                    activityRepository.save(new ActivityLog(userId, action, targetType, targetId)));
        } catch (RuntimeException e) {
            log.warn("Could not write activity log {} for user {}: {}", action, userId, e.getMessage());
        }
    }
}
