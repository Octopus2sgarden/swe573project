package org.indigenouscrafts.platform.story;

import java.time.Instant;

import org.indigenouscrafts.platform.craft.Craft;
import org.indigenouscrafts.platform.user.AppUser;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * A story about a craft, table {@code craft_story} (V11). Written by the person who added the
 * craft or by any other user. Removed = deletedAt is set (soft delete, like comments).
 */
@Entity
@Table(name = "craft_story")
public class Story {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "craft_id", nullable = false, updatable = false)
    private Craft craft;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id", nullable = false, updatable = false)
    private AppUser author;

    @Column(length = 120)
    private String title;

    @Column(nullable = false, columnDefinition = "text")
    private String body;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    /** Required by JPA. */
    protected Story() {
    }

    public Story(Craft craft, AppUser author, String title, String body) {
        this.craft = craft;
        this.author = author;
        this.title = title;
        this.body = body;
        this.createdAt = Instant.now();
        this.updatedAt = createdAt;
    }

    public boolean isWrittenBy(Long userId) {
        return author.getId().equals(userId);
    }

    /** True if the story's author is the person who added the craft ("Added this craft" badge). */
    public boolean isByCraftCreator() {
        return craft.isOwnedBy(author.getId());
    }

    public void edit(String title, String body) {
        this.title = title;
        this.body = body;
        this.updatedAt = Instant.now();
    }

    public void markDeleted() {
        this.deletedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Craft getCraft() { return craft; }
    public AppUser getAuthor() { return author; }
    public String getTitle() { return title; }
    public String getBody() { return body; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Instant getDeletedAt() { return deletedAt; }
}
