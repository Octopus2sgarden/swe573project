package org.indigenouscrafts.platform.comment;

import java.time.Instant;

/** A comment as the craft page shows it. authorId lets the page show "Delete" on your own comments. */
public record CommentResponse(Long id, String body, String author, Long authorId, Instant createdAt) {

    static CommentResponse from(Comment c) {
        return new CommentResponse(c.getId(), c.getBody(), c.getAuthor().getUsername(), c.getAuthor().getId(),
                c.getCreatedAt());
    }
}
