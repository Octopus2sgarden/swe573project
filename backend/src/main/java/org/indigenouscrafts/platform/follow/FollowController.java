package org.indigenouscrafts.platform.follow;

import org.indigenouscrafts.platform.activity.ActivityLog;
import org.indigenouscrafts.platform.activity.ActivityLogService;
import org.indigenouscrafts.platform.craft.dto.CraftSummary;
import org.indigenouscrafts.platform.craft.dto.PageResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Following users (#59). Same shape as favorites: PUT follows, DELETE unfollows. */
@RestController
public class FollowController {

    private final FollowService followService;
    private final ActivityLogService activityLog;   // #64

    public FollowController(FollowService followService, ActivityLogService activityLog) {
        this.followService = followService;
        this.activityLog = activityLog;
    }

    // Open to guests (SecurityConfig); jwt is null when nobody is logged in.
    @GetMapping("/api/users/{username}/follow")
    public FollowService.Status status(@PathVariable String username, @AuthenticationPrincipal Jwt jwt) {
        return followService.status(username, jwt == null ? null : Long.valueOf(jwt.getSubject()));
    }

    @PutMapping("/api/users/{username}/follow")
    public FollowService.Status follow(@PathVariable String username, @AuthenticationPrincipal Jwt jwt) {
        FollowService.Status status = followService.follow(username, Long.valueOf(jwt.getSubject()));
        activityLog.log(Long.valueOf(jwt.getSubject()), ActivityLog.Action.USER_FOLLOWED, "USER", null);
        return status;
    }

    @DeleteMapping("/api/users/{username}/follow")
    public FollowService.Status unfollow(@PathVariable String username, @AuthenticationPrincipal Jwt jwt) {
        return followService.unfollow(username, Long.valueOf(jwt.getSubject()));
    }

    @GetMapping("/api/me/feed")
    public PageResponse<CraftSummary> feed(@AuthenticationPrincipal Jwt jwt,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "6") int size) {
        return followService.feed(Long.valueOf(jwt.getSubject()), page, size);
    }
}
