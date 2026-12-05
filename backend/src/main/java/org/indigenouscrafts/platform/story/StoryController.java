package org.indigenouscrafts.platform.story;

import org.indigenouscrafts.platform.activity.ActivityLog;
import org.indigenouscrafts.platform.activity.ActivityLogService;
import java.util.List;

import org.indigenouscrafts.platform.security.CurrentUserConverter;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Stories (V11). Reading is open to guests (SecurityConfig), writing needs a login. */
@RestController
public class StoryController {

    /** Body of POST and PUT: { "title": "My grandmother's loom", "body": "…" } (title optional). */
    public record StoryRequest(String title, String body) {
    }

    private final StoryService storyService;
    private final ActivityLogService activityLog;   // #64

    public StoryController(StoryService storyService, ActivityLogService activityLog) {
        this.storyService = storyService;
        this.activityLog = activityLog;
    }

    @GetMapping("/api/crafts/{id}/stories")
    public List<StoryResponse> list(@PathVariable Long id) {
        return storyService.list(id);
    }

    @PostMapping("/api/crafts/{id}/stories")
    @ResponseStatus(HttpStatus.CREATED)
    public StoryResponse add(@PathVariable Long id, @RequestBody StoryRequest request, @AuthenticationPrincipal Jwt jwt) {
        StoryResponse added = storyService.add(id, Long.valueOf(jwt.getSubject()), request.title(), request.body());
        activityLog.log(Long.valueOf(jwt.getSubject()), ActivityLog.Action.STORY_ADDED, "CRAFT", id);
        return added;
    }

    @PutMapping("/api/stories/{id}")
    public StoryResponse edit(@PathVariable Long id, @RequestBody StoryRequest request, @AuthenticationPrincipal Jwt jwt) {
        return storyService.edit(id, Long.valueOf(jwt.getSubject()), request.title(), request.body());
    }

    @DeleteMapping("/api/stories/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        storyService.remove(id, Long.valueOf(jwt.getSubject()), CurrentUserConverter.isAdmin());
    }
}
