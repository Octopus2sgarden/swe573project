package org.indigenouscrafts.platform.craft;

import java.io.Serializable;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** A craft in a user's favorites (#46), table {@code bookmark} (V9). */
@Entity
@Table(name = "bookmark")
public class Bookmark {

    /** The primary key is the pair (user, craft): a craft can be a favorite only once. */
    @Embeddable
    public record Key(@Column(name = "user_id") Long userId, @Column(name = "craft_id") Long craftId)
            implements Serializable {
    }

    @EmbeddedId
    private Key id;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** Required by JPA. */
    protected Bookmark() {
    }

    public Bookmark(Long userId, Long craftId) {
        this.id = new Key(userId, craftId);
        this.createdAt = Instant.now();
    }

    public Key getId() { return id; }
    public Instant getCreatedAt() { return createdAt; }
}
