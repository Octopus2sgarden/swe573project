package org.indigenouscrafts.platform.story;

import java.time.Instant;

/**
 * A story as the craft page shows it. byCreator = written by the person who added the craft
 * (shown first, with a badge). authorId lets the page show "Edit" / "Delete" on your own stories.
 */
public record StoryResponse(Long id, String title, String body, String author, Long authorId,
                            boolean byCreator, Instant createdAt, Instant updatedAt) {

    static StoryResponse from(Story s) {
        return new StoryResponse(s.getId(), s.getTitle(), s.getBody(), s.getAuthor().getUsername(),
                s.getAuthor().getId(), s.isByCraftCreator(), s.getCreatedAt(), s.getUpdatedAt());
    }
}
