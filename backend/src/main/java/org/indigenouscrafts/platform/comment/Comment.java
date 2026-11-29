package org.indigenouscrafts.platform.comment;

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

/** A comment on a craft (#45), table {@code comment} (V9). Removed = deletedAt is set (soft delete). */
@Entity
@Table(name = "comment")
public class Comment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "craft_id", nullable = false, updatable = false)
    private Craft craft;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id", nullable = false, updatable = false)
    private AppUser author;

    @Column(nullable = false, columnDefinition = "text")
    private String body;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    /** Required by JPA. */
    protected Comment() {
    }

    public Comment(Craft craft, AppUser author, String body) {
        this.craft = craft;
        this.author = author;
        this.body = body;
        this.createdAt = Instant.now();
    }

    public boolean isWrittenBy(Long userId) {
        return author.getId().equals(userId);
    }

    public void markDeleted() {
        this.deletedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Craft getCraft() { return craft; }
    public AppUser getAuthor() { return author; }
    public String getBody() { return body; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getDeletedAt() { return deletedAt; }
}
