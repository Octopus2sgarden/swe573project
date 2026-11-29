package org.indigenouscrafts.platform.comment;

import java.util.List;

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

    public CommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    @GetMapping("/api/crafts/{id}/comments")
    public List<CommentResponse> list(@PathVariable Long id) {
        return commentService.list(id);
    }

    @PostMapping("/api/crafts/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public CommentResponse add(@PathVariable Long id, @RequestBody NewComment request, @AuthenticationPrincipal Jwt jwt) {
        return commentService.add(id, Long.valueOf(jwt.getSubject()), request.body());
    }

    @DeleteMapping("/api/comments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        commentService.remove(id, Long.valueOf(jwt.getSubject()), CurrentUserConverter.isAdmin());
    }
}
