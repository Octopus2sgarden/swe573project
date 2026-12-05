package org.indigenouscrafts.platform.activity;

import java.time.Instant;
import java.util.List;

/** What the admin "Activity" tab shows (#64; FR-8.2). */
public record ActivityStats(
        int days,
        List<DayCount> craftsPerDay,
        long crafts,
        List<Count> actions,
        List<Recent> recent) {

    public record DayCount(String day, long count) {
    }

    public record Count(String name, long count) {
    }

    public record Recent(String username, String action, String targetType, Long targetId, Instant at) {
    }
}
