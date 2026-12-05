package org.indigenouscrafts.platform.activity;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The admin "Activity" tab (#64). Under /api/admin, so ROLE_ADMIN only (SecurityConfig). */
@RestController
public class ActivityController {

    private final ActivityStatsService statsService;

    public ActivityController(ActivityStatsService statsService) {
        this.statsService = statsService;
    }

    @GetMapping("/api/admin/activity")
    public ActivityStats stats(@RequestParam(defaultValue = "30") int days) {
        return statsService.stats(days);
    }
}
