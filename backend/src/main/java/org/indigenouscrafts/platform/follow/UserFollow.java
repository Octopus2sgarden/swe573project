package org.indigenouscrafts.platform.follow;

import java.io.Serializable;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** "follower follows followed" (#59), table {@code user_follow} (V13). Built like Bookmark (favorites). */
@Entity
@Table(name = "user_follow")
public class UserFollow {

    /** The primary key is the pair: you can follow someone only once. */
    @Embeddable
    public record Key(@Column(name = "follower_id") Long followerId, @Column(name = "followed_id") Long followedId)
            implements Serializable {
    }

    @EmbeddedId
    private Key id;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** Required by JPA. */
    protected UserFollow() {
    }

    public UserFollow(Long followerId, Long followedId) {
        this.id = new Key(followerId, followedId);
        this.createdAt = Instant.now();
    }

    public Key getId() { return id; }
    public Instant getCreatedAt() { return createdAt; }
}
