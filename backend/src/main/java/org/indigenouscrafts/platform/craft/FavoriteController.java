package org.indigenouscrafts.platform.craft;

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

/** Favorites (#46). PUT adds, DELETE removes: the URL is "my favorite mark on craft 7". */
@RestController
public class FavoriteController {

    private final FavoriteService favoriteService;
    private final ActivityLogService activityLog;   // #64

    public FavoriteController(FavoriteService favoriteService, ActivityLogService activityLog) {
        this.favoriteService = favoriteService;
        this.activityLog = activityLog;
    }

    // Open to guests (they see the count). jwt is null when nobody is logged in.
    @GetMapping("/api/crafts/{id}/favorite")
    public FavoriteService.Status status(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return favoriteService.status(id, jwt == null ? null : Long.valueOf(jwt.getSubject()));
    }

    @PutMapping("/api/crafts/{id}/favorite")
    public FavoriteService.Status add(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        FavoriteService.Status status = favoriteService.add(id, Long.valueOf(jwt.getSubject()));
        activityLog.log(Long.valueOf(jwt.getSubject()), ActivityLog.Action.FAVORITE_ADDED, "CRAFT", id);
        return status;
    }

    @DeleteMapping("/api/crafts/{id}/favorite")
    public FavoriteService.Status remove(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return favoriteService.remove(id, Long.valueOf(jwt.getSubject()));
    }

    @GetMapping("/api/me/favorites")
    public PageResponse<CraftSummary> mine(@AuthenticationPrincipal Jwt jwt,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "12") int size) {
        return favoriteService.list(Long.valueOf(jwt.getSubject()), page, size);
    }
}
