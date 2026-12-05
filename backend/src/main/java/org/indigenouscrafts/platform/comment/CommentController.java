package org.indigenouscrafts.platform.comment;

import org.indigenouscrafts.platform.activity.ActivityLog;
import org.indigenouscrafts.platform.activity.ActivityLogService;
import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

import org.indigenouscrafts.platform.security.CurrentUserConverter;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Comments (#45). Reading is open to guests (SecurityConfig), writing needs a login. */
@RestController
public class CommentController {

    /** The request body of POST: { "body": "Beautiful work!" } */
    public record NewComment(String body) {
    }

    private final CommentService commentService;
    private final ActivityLogService activityLog;   // #64

    public CommentController(CommentService commentService, ActivityLogService activityLog) {
        this.commentService = commentService;
        this.activityLog = activityLog;
    }

    @GetMapping("/api/crafts/{id}/comments")
    public List<CommentResponse> list(@PathVariable Long id) {
        return commentService.list(id);
    }

    // Example for the API documentation (Swagger UI). Swagger's own @RequestBody has the same name
    // as Spring's, so it is written with its full package name here.
    @Operation(summary = "Add a comment to a craft (login required)",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
                    examples = @ExampleObject(value = """
                            { "body": "Beautiful work! Which natural dyes were used for the blue?" }"""))),
            responses = {
                    @ApiResponse(responseCode = "201", description = "Comment saved", content = @Content(
                            examples = @ExampleObject(value = """
                                    { "id": 41, "body": "Beautiful work! Which natural dyes were used for the blue?",
                                      "author": "theresa_b74", "authorId": 7, "createdAt": "2026-11-30T09:15:02Z" }"""))),
                    @ApiResponse(responseCode = "401", description = "Not logged in", content = @Content),
                    @ApiResponse(responseCode = "404", description = "No craft with this id", content = @Content)})
    @PostMapping("/api/crafts/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public CommentResponse add(@PathVariable Long id, @RequestBody NewComment request, @AuthenticationPrincipal Jwt jwt) {
        CommentResponse added = commentService.add(id, Long.valueOf(jwt.getSubject()), request.body());
        activityLog.log(Long.valueOf(jwt.getSubject()), ActivityLog.Action.COMMENT_ADDED, "CRAFT", id);
        return added;
    }

    @DeleteMapping("/api/comments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        commentService.remove(id, Long.valueOf(jwt.getSubject()), CurrentUserConverter.isAdmin());
    }
}
