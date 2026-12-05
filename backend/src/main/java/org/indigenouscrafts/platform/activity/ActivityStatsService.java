package org.indigenouscrafts.platform.activity;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;

import org.indigenouscrafts.platform.activity.ActivityStats.Count;
import org.indigenouscrafts.platform.activity.ActivityStats.DayCount;
import org.indigenouscrafts.platform.activity.ActivityStats.Recent;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Builds the admin dashboard numbers from the logs (#64). */
@Service
public class ActivityStatsService {

    private final ActivityLogRepository activityRepository;

    public ActivityStatsService(ActivityLogRepository activityRepository) {
        this.activityRepository = activityRepository;
    }

    /** days is limited to 1–365, so a typo in the URL cannot ask for ten years of rows. */
    @Transactional(readOnly = true)
    public ActivityStats stats(int days) {
        int d = Math.clamp(days, 1, 365);
        Instant since = Instant.now().minus(Duration.ofDays(d));

        List<DayCount> perDay = activityRepository.craftsPerDay(since).stream()
                .map(r -> new DayCount((String) r[0], number(r[1]))).toList();

        return new ActivityStats(d, perDay,
                perDay.stream().mapToLong(DayCount::count).sum(),
                counts(activityRepository.actionCounts(since)),
                activityRepository.recent().stream()
                        .map(r -> new Recent((String) r[0], (String) r[1], (String) r[2],
                                r[3] == null ? null : number(r[3]), instant(r[4])))
                        .toList());
    }

    private static List<Count> counts(List<Object[]> rows) {
        return rows.stream().map(r -> new Count((String) r[0], number(r[1]))).toList();
    }

    // Native queries return numbers as Long, BigInteger or BigDecimal depending on the column: Number covers all.
    private static long number(Object value) {
        return ((Number) value).longValue();
    }

    // A timestamptz comes back as Instant, OffsetDateTime or Timestamp depending on the driver version.
    private static Instant instant(Object value) {
        return switch (value) {
            case Instant i -> i;
            case OffsetDateTime o -> o.toInstant();
            case Timestamp t -> t.toInstant();
            default -> null;
        };
    }
}
